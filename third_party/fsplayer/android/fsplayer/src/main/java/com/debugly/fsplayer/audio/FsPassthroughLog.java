package com.debugly.fsplayer.audio;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;

/**
 * Private-file log of playback. A playback, audio, or read thread only queues
 * the line and returns. A single background thread appends, fsyncs, and rewrites
 * the ring when the file is over the cap, so those callers do not open the file.
 *
 * The file is capped. Once it fills, older once-per-second snapshots are
 * dropped and the newest lines stay, along with the opening header and the
 * seek / flush / output lines. It does not grow without a limit.
 */
public final class FsPassthroughLog {
    public static final int MAX_BYTES = 800 * 1024;
    public static final int HEADER_BYTES = 32 * 1024;
    public static final String RING_MARK = "--- log ring dropped older lines ---";
    private static final Object QUEUE = new Object();
    private static final Object WRITE = new Object();
    private static final ArrayDeque<byte[]> pending = new ArrayDeque<>();
    private static volatile File file;
    private static int bytes;
    private static long seq;
    private static long durableSeq;
    private static Thread writer;
    private static FileOutputStream open;

    private FsPassthroughLog() {
    }

    public static void attach(Context context, String version) {
        if (context == null) {
            return;
        }
        attachFile(new File(context.getFilesDir(), "passthrough.log"));
        note("version=" + (version == null ? "" : version));
    }

    /** Point the logger at a file. Tests use this; playback uses {@link #attach}. */
    public static void attachFile(File target) {
        if (target == null) {
            return;
        }
        synchronized (WRITE) {
            closeOpen();
            file = target;
            bytes = target.exists() ? (int) Math.min(target.length(), Integer.MAX_VALUE) : 0;
        }
    }

    public static void note(String line) {
        enqueue(line);
    }

    /** Queue a line. Disk work happens on the writer thread, same as {@link #note}. */
    public static void noteBuffered(String line) {
        enqueue(line);
    }

    /**
     * Wait until every line queued so far has been fsynced by the writer thread.
     * Playback threads do not call this on the hot path. Upload and shutdown do.
     */
    public static void sync() {
        awaitDurable();
    }

    /** Fsync the queued lines on the writer thread and return the file bytes. */
    public static byte[] snapshot() {
        awaitDurable();
        synchronized (WRITE) {
            if (file == null || !file.exists()) {
                return new byte[0];
            }
            return readFile(file);
        }
    }

    /**
     * Keep the opening header and every non-snapshot line. Drop the oldest
     * once-per-second lines until the result fits in maxBytes.
     */
    public static byte[] ringKeep(byte[] existing, byte[] incoming, int headerBytes, int maxBytes) {
        if (maxBytes <= 0) {
            return new byte[0];
        }
        if (existing == null) {
            existing = new byte[0];
        }
        if (incoming == null) {
            incoming = new byte[0];
        }
        if ((long) existing.length + incoming.length <= maxBytes) {
            byte[] all = new byte[existing.length + incoming.length];
            System.arraycopy(existing, 0, all, 0, existing.length);
            System.arraycopy(incoming, 0, all, existing.length, incoming.length);
            return all;
        }
        String text = new String(existing, StandardCharsets.UTF_8) + new String(incoming, StandardCharsets.UTF_8);
        return ringKeepText(text, headerBytes, maxBytes).getBytes(StandardCharsets.UTF_8);
    }

    static boolean snapshotLine(String line) {
        return line.startsWith("av sync ")
                || line.startsWith("diag ")
                || line.startsWith("aac-ac3 display ")
                || line.startsWith("aac-ac3 clock ")
                || line.startsWith("iec clock ");
    }

    static boolean keptLine(String line) {
        return line.startsWith("version=")
                || line.startsWith("audio seek")
                || line.startsWith("video-flush")
                || line.startsWith("video-output")
                || line.startsWith("video-decoder")
                || line.startsWith("gles-oes")
                || line.startsWith("hdr-output")
                || line.startsWith("audio passthrough")
                || line.startsWith("audio format")
                || line.equals(RING_MARK);
    }

    /** One trailing newline. The writer used to append a second one. */
    public static byte[] encodeLine(String line) {
        if (line == null) {
            return new byte[0];
        }
        String text = line.endsWith("\n") ? line : line + "\n";
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static void enqueue(String line) {
        if (file == null) {
            return;
        }
        byte[] data = encodeLine(line);
        if (data.length == 0) {
            return;
        }
        synchronized (QUEUE) {
            if (file == null) {
                return;
            }
            pending.addLast(data);
            seq++;
            ensureWriterLocked();
            QUEUE.notifyAll();
        }
    }

    private static void ensureWriterLocked() {
        if (writer != null && writer.isAlive()) {
            return;
        }
        writer = new Thread(FsPassthroughLog::writerLoop, "fs-passthrough-log");
        writer.setDaemon(true);
        writer.start();
    }

    private static void awaitDurable() {
        synchronized (QUEUE) {
            long need = seq;
            while (durableSeq < need) {
                ensureWriterLocked();
                try {
                    QUEUE.wait();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    private static void writerLoop() {
        for (;;) {
            ArrayList<byte[]> batch = new ArrayList<>();
            long target;
            synchronized (QUEUE) {
                while (pending.isEmpty()) {
                    try {
                        QUEUE.wait();
                    } catch (InterruptedException interrupted) {
                        // Stay alive. A dead writer would leave snapshot() waiting.
                    }
                }
                batch.addAll(pending);
                pending.clear();
                target = seq;
            }
            try {
                writeBatch(batch);
            } catch (Throwable ignored) {
                // A log failure must not take down playback.
            } finally {
                synchronized (QUEUE) {
                    if (target > durableSeq) {
                        durableSeq = target;
                    }
                    QUEUE.notifyAll();
                }
            }
        }
    }

    private static void writeBatch(ArrayList<byte[]> batch) {
        synchronized (WRITE) {
            if (file == null || batch.isEmpty()) {
                return;
            }
            int add = 0;
            for (byte[] data : batch) {
                add += data.length;
            }
            try {
                if ((long) bytes + add > MAX_BYTES) {
                    closeOpen();
                    byte[] incoming = new byte[add];
                    int offset = 0;
                    for (byte[] data : batch) {
                        System.arraycopy(data, 0, incoming, offset, data.length);
                        offset += data.length;
                    }
                    byte[] kept = ringKeep(readFile(file), incoming, HEADER_BYTES, MAX_BYTES);
                    FileOutputStream out = new FileOutputStream(file, false);
                    try {
                        out.write(kept);
                        out.flush();
                        out.getFD().sync();
                    } finally {
                        out.close();
                    }
                    bytes = kept.length;
                    return;
                }
                if (open == null) {
                    open = new FileOutputStream(file, true);
                }
                for (byte[] data : batch) {
                    open.write(data);
                }
                open.flush();
                open.getFD().sync();
                bytes += add;
            } catch (Throwable ignored) {
                closeOpen();
            }
        }
    }

    private static void closeOpen() {
        if (open == null) {
            return;
        }
        try {
            open.close();
        } catch (Throwable ignored) {
        }
        open = null;
    }

    private static String ringKeepText(String text, int headerBytes, int maxBytes) {
        boolean trailingNl = text.endsWith("\n");
        String[] lines = text.split("\n", -1);
        int count = lines.length;
        if (trailingNl && count > 0 && lines[count - 1].isEmpty()) {
            count--;
        }
        int[] weight = new int[count];
        int total = 0;
        int headerEnd = 0;
        int headerSize = 0;
        for (int i = 0; i < count; i++) {
            weight[i] = lines[i].getBytes(StandardCharsets.UTF_8).length + 1;
            total += weight[i];
        }
        for (int i = 0; i < count; i++) {
            if (headerSize + weight[i] > headerBytes) {
                break;
            }
            headerSize += weight[i];
            headerEnd = i + 1;
        }
        boolean[] drop = new boolean[count];
        for (int i = headerEnd; i < count && total > maxBytes; i++) {
            if (!snapshotLine(lines[i]) || drop[i]) {
                continue;
            }
            drop[i] = true;
            total -= weight[i];
            if (i + 1 < count && lines[i + 1].isEmpty() && !drop[i + 1]) {
                drop[i + 1] = true;
                total -= weight[i + 1];
            }
        }
        for (int i = headerEnd; i < count && total > maxBytes; i++) {
            if (drop[i] || keptLine(lines[i])) {
                continue;
            }
            drop[i] = true;
            total -= weight[i];
        }
        for (int i = headerEnd; i < count && total > maxBytes; i++) {
            if (drop[i]) {
                continue;
            }
            drop[i] = true;
            total -= weight[i];
        }
        boolean dropped = false;
        for (int i = headerEnd; i < count; i++) {
            if (drop[i] && !lines[i].isEmpty()) {
                dropped = true;
                break;
            }
        }
        boolean mark = dropped && !text.contains(RING_MARK);
        int markWeight = mark ? (RING_MARK.getBytes(StandardCharsets.UTF_8).length + 1) : 0;
        if (mark) {
            total += markWeight;
            for (int pass = 0; pass < 2 && total > maxBytes; pass++) {
                for (int i = headerEnd; i < count && total > maxBytes; i++) {
                    if (drop[i] || (pass == 0 && keptLine(lines[i]))) {
                        continue;
                    }
                    drop[i] = true;
                    total -= weight[i];
                }
            }
        }
        StringBuilder out = new StringBuilder(Math.max(0, total));
        for (int i = 0; i < headerEnd; i++) {
            if (!drop[i]) {
                out.append(lines[i]).append('\n');
            }
        }
        if (mark) {
            out.append(RING_MARK).append('\n');
        }
        for (int i = headerEnd; i < count; i++) {
            if (!drop[i]) {
                out.append(lines[i]).append('\n');
            }
        }
        return out.toString();
    }

    private static byte[] readFile(File source) {
        if (source == null || !source.exists()) {
            return new byte[0];
        }
        FileInputStream in = null;
        try {
            in = new FileInputStream(source);
            ByteArrayOutputStream buf = new ByteArrayOutputStream((int) Math.min(source.length(), MAX_BYTES + 65536));
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) >= 0) {
                if (n > 0) {
                    buf.write(chunk, 0, n);
                }
            }
            return buf.toByteArray();
        } catch (Throwable ignored) {
            return new byte[0];
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }
}
