package com.debugly.fsplayer.audio;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Private-file log of playback. Each synced line is flushed before the caller
 * returns, so a process death still leaves the last step on disk.
 *
 * The file is capped. Once it fills, older once-per-second snapshots are
 * dropped and the newest lines stay, along with the opening header and the
 * seek / flush / output lines. It does not grow without a limit.
 */
public final class FsPassthroughLog {
    public static final int MAX_BYTES = 800 * 1024;
    public static final int HEADER_BYTES = 32 * 1024;
    public static final String RING_MARK = "--- log ring dropped older lines ---";
    private static final Object LOCK = new Object();
    private static File file;
    private static int bytes;

    private FsPassthroughLog() {
    }

    public static void attach(Context context, String version) {
        if (context == null) {
            return;
        }
        synchronized (LOCK) {
            file = new File(context.getFilesDir(), "passthrough.log");
            bytes = file.exists() ? (int) Math.min(file.length(), Integer.MAX_VALUE) : 0;
        }
        note("version=" + (version == null ? "" : version));
    }

    public static void note(String line) {
        write(line, true);
    }

    /** Append and flush, without fsync. The next note() or sync() pushes it to disk. */
    public static void noteBuffered(String line) {
        write(line, false);
    }

    public static void sync() {
        synchronized (LOCK) {
            syncLocked();
        }
    }

    /** Fsync the live file and return its bytes. Empty when logging was not attached. */
    public static byte[] snapshot() {
        synchronized (LOCK) {
            syncLocked();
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

    private static void syncLocked() {
        if (file == null) {
            return;
        }
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(file, true);
            out.getFD().sync();
        } catch (Throwable ignored) {
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static void write(String line, boolean sync) {
        if (line == null) {
            return;
        }
        String text = line.endsWith("\n") ? line : line + "\n";
        synchronized (LOCK) {
            if (file == null) {
                return;
            }
            FileOutputStream out = null;
            try {
                byte[] data = (text + "\n").getBytes(StandardCharsets.UTF_8);
                if ((long) bytes + data.length > MAX_BYTES) {
                    byte[] kept = ringKeep(readFile(file), data, HEADER_BYTES, MAX_BYTES);
                    out = new FileOutputStream(file, false);
                    out.write(kept);
                    out.flush();
                    if (sync) {
                        out.getFD().sync();
                    }
                    bytes = kept.length;
                    return;
                }
                out = new FileOutputStream(file, true);
                out.write(data);
                out.flush();
                if (sync) {
                    out.getFD().sync();
                }
                bytes += data.length;
            } catch (Throwable ignored) {
                // A log failure must not take down playback.
            } finally {
                if (out != null) {
                    try {
                        out.close();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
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
