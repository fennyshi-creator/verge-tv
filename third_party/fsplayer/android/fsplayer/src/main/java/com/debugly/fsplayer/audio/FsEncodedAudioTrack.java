package com.debugly.fsplayer.audio;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTimestamp;
import android.media.AudioTrack;
import android.os.Build;
import android.util.Log;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Opens an AudioTrack that writes compressed AC-3 / E-AC-3 / E-AC-3 JOC
 * packets. The stock FSPlayer wrapper only knows the PCM constructor.
 *
 * ENCODING_AC3 = 5, ENCODING_E_AC3 = 6, ENCODING_E_AC3_JOC = 18.
 * A failed open returns null so native code can fall back to PCM decode.
 */
public final class FsEncodedAudioTrack {
    private static final String TAG = "FsPassthrough";

    public static final int ENCODING_PCM_16BIT = 2;
    public static final int ENCODING_AC3 = 5;
    public static final int ENCODING_E_AC3 = 6;
    public static final int ENCODING_IEC61937 = 13;
    public static final int ENCODING_E_AC3_JOC = 18;
    public static final int IEC_BURST_BYTES = 24576;
    /** Four bursts. 2.0.50's 65568 was not a multiple of the burst. */
    public static final int IEC_BUFFER_BYTES = IEC_BURST_BYTES * 4;

    private static short[] burstShorts;
    private static volatile AudioTrack liveTrack;

    private FsEncodedAudioTrack() {
    }

    /** Snapshot of the encoded track. Read-only; does not pause, flush, or write. */
    public static final class LiveSample {
        public final int playState;
        public final int head;
        public final int underrun;
        public final String line;

        LiveSample(int playState, int head, int underrun, String line) {
            this.playState = playState;
            this.head = head;
            this.underrun = underrun;
            this.line = line;
        }
    }

    public static LiveSample liveSample() {
        AudioTrack track = liveTrack;
        if (track == null) {
            return new LiveSample(Integer.MIN_VALUE, Integer.MIN_VALUE, -1, "track=none");
        }
        try {
            int playState = track.getPlayState();
            int head = track.getPlaybackHeadPosition();
            int underrun = -1;
            if (Build.VERSION.SDK_INT >= 24) {
                underrun = track.getUnderrunCount();
            }
            int encoding = 0;
            int rate = 0;
            try {
                encoding = track.getFormat().getEncoding();
                rate = track.getSampleRate();
            } catch (Throwable ignored) {
            }
            long tsFrame = -1L;
            long tsNano = -1L;
            int tsValid = 0;
            try {
                AudioTimestamp stamp = new AudioTimestamp();
                if (track.getTimestamp(stamp)) {
                    tsValid = 1;
                    tsFrame = stamp.framePosition;
                    tsNano = stamp.nanoTime;
                }
            } catch (Throwable ignored) {
            }
            String line = "audiotrack clock play_state=" + playState
                    + " head=" + head
                    + " underrun=" + underrun
                    + " encoding=" + encoding
                    + " rate=" + rate
                    + " ts_valid=" + tsValid
                    + " ts_frame=" + tsFrame
                    + " ts_nano=" + tsNano
                    + " accepted_bytes=-1";
            return new LiveSample(playState, head, underrun, line);
        } catch (Throwable error) {
            return new LiveSample(Integer.MIN_VALUE, Integer.MIN_VALUE, -1,
                    "track=unreadable " + failureDetail(error));
        }
    }

    /** Round up to a whole number of 24576-byte bursts, at least four. */
    public static int alignedBurstBuffer(int minBytes) {
        int base = Math.max(minBytes, IEC_BUFFER_BYTES);
        int periods = (base + IEC_BURST_BYTES - 1) / IEC_BURST_BYTES;
        return periods * IEC_BURST_BYTES;
    }

    /**
     * IEC 61937 is 16-bit little-endian. write(byte[]) on some HALs converts
     * or rejects that and has faulted inside the client. write(short[]) does not.
     * @return samples written, or a negative error. Callers compare against byte size / 2.
     */
    public static synchronized int writeBurst(AudioTrack track, byte[] data, int sizeBytes) {
        if (track == null || data == null || sizeBytes < 2 || sizeBytes > data.length)
            return -1;
        int samples = sizeBytes / 2;
        if (burstShorts == null || burstShorts.length < samples)
            burstShorts = new short[samples];
        ByteBuffer.wrap(data, 0, samples * 2)
                .order(ByteOrder.LITTLE_ENDIAN)
                .asShortBuffer()
                .get(burstShorts, 0, samples);
        try {
            long started = System.nanoTime();
            int written = track.write(burstShorts, 0, samples);
            long blockedMs = (System.nanoTime() - started) / 1_000_000L;
            if (blockedMs >= 20L) {
                FsPassthroughLog.note("audio write blocked ms=" + blockedMs
                        + " samples=" + samples + " written=" + written);
            }
            return written;
        } catch (Throwable error) {
            Log.w(TAG, "short write failed", error);
            return -1;
        }
    }

    /**
     * @return an initialized track, or null if this output cannot carry the encoding
     */
    public static AudioTrack open(int encoding, int sampleRate, int channelMask) {
        if (!isOpenable(encoding) || sampleRate <= 0 || channelMask == 0) {
            Log.w(TAG, "refuse encoded open encoding=" + encoding + " rate=" + sampleRate);
            FsPassthroughLog.note("audio open refuse encoding=" + encoding
                    + " rate=" + sampleRate + " mask=0x" + Integer.toHexString(channelMask));
            return null;
        }
        if (encoding == ENCODING_IEC61937 && Build.VERSION.SDK_INT < 24) {
            FsPassthroughLog.note("audio open encoding=13 needs api 24");
            return null;
        }
        AudioFormat format;
        AudioAttributes attributes;
        try {
            format = new AudioFormat.Builder()
                    .setEncoding(encoding)
                    .setSampleRate(sampleRate)
                    .setChannelMask(channelMask)
                    .build();
            attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build();
        } catch (Throwable error) {
            Log.w(TAG, "AudioFormat rejected encoding=" + encoding, error);
            FsPassthroughLog.note("audio open encoding=" + encoding
                    + " rate=" + sampleRate + " mask=0x" + Integer.toHexString(channelMask)
                    + " format-rejected");
            return null;
        }

        if (Build.VERSION.SDK_INT >= 29) {
            boolean direct = AudioTrack.isDirectPlaybackSupported(format, attributes);
            Log.i(TAG, "isDirectPlaybackSupported encoding=" + encoding + " -> " + direct);
            /*
             * Do not refuse the open here. On HDMI devices this query often
             * reports false for E-AC-3 / JOC even when the AVR accepts the
             * bitstream. A failed Builder returns null and the caller falls
             * through to the next encoding, then to PCM.
             */
        }

        int min = AudioTrack.getMinBufferSize(sampleRate, channelMask, encoding);
        if (min <= 0) {
            Log.w(TAG, "getMinBufferSize failed encoding=" + encoding + " -> " + min);
            FsPassthroughLog.note("audio open encoding=" + encoding
                    + " rate=" + sampleRate + " mask=0x" + Integer.toHexString(channelMask)
                    + " minBuffer=" + min + " fail");
            return null;
        }
        boolean burst = encoding == ENCODING_IEC61937
                || (encoding == ENCODING_PCM_16BIT && sampleRate >= 128000);
        int buffer = burst ? alignedBurstBuffer(min) : Math.max(min, 65536);
        try {
            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(buffer)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            if (track.getState() != AudioTrack.STATE_INITIALIZED) {
                Log.w(TAG, "AudioTrack not initialized encoding=" + encoding);
                track.release();
                FsPassthroughLog.note("audio open encoding=" + encoding
                        + " rate=" + sampleRate + " mask=0x" + Integer.toHexString(channelMask)
                        + " buffer=" + buffer + " not-initialized");
                return null;
            }
            if (!confirmOpened(track, encoding, sampleRate, channelMask)) {
                track.release();
                FsPassthroughLog.note("audio open encoding=" + encoding
                        + " rate=" + sampleRate + " mask=0x" + Integer.toHexString(channelMask)
                        + " obtained-mismatch");
                return null;
            }
            Log.i(TAG, "opened encoded AudioTrack encoding=" + encoding
                    + " rate=" + sampleRate + " mask=0x" + Integer.toHexString(channelMask)
                    + " buffer=" + buffer);
            FsPassthroughLog.note("audio open encoding=" + encoding
                    + " rate=" + sampleRate + " mask=0x" + Integer.toHexString(channelMask)
                    + " buffer=" + buffer + " ok");
            liveTrack = track;
            return track;
        } catch (Throwable error) {
            Log.w(TAG, "AudioTrack.Builder failed encoding=" + encoding, error);
            FsPassthroughLog.note("audio open encoding=" + encoding
                    + " rate=" + sampleRate + " mask=0x" + Integer.toHexString(channelMask)
                    + " builder-failed " + failureDetail(error));
            return null;
        }
    }

    /** Class name and one short message. No stack and no secrets. */
    static String failureDetail(Throwable error) {
        if (error == null)
            return "unknown";
        String name = error.getClass().getSimpleName();
        String message = error.getMessage();
        if (message == null || message.isEmpty())
            return name;
        message = message.replace('\n', ' ').replace('\r', ' ');
        if (message.length() > 80)
            message = message.substring(0, 80);
        return name + ":" + message;
    }

    /**
     * @return false when this IEC track did not come back as the encoding we asked for
     */
    static boolean confirmOpened(AudioTrack track, int encoding, int sampleRate, int channelMask) {
        AudioFormat got;
        try {
            got = track.getFormat();
        } catch (Throwable error) {
            FsPassthroughLog.note("audio open encoding=" + encoding
                    + " obtained-unreadable " + failureDetail(error));
            return encoding != ENCODING_IEC61937;
        }
        if (got == null) {
            FsPassthroughLog.note("audio open encoding=" + encoding + " obtained-unreadable");
            return encoding != ENCODING_IEC61937;
        }
        FsPassthroughLog.note("audio open requested encoding=" + encoding
                + " rate=" + sampleRate + " mask=0x" + Integer.toHexString(channelMask)
                + " obtained encoding=" + got.getEncoding()
                + " rate=" + got.getSampleRate()
                + " mask=0x" + Integer.toHexString(got.getChannelMask()));
        if (encoding != ENCODING_IEC61937)
            return true;
        return got.getEncoding() == encoding
                && (got.getSampleRate() == 0 || got.getSampleRate() == sampleRate);
    }

    private static boolean isOpenable(int encoding) {
        return encoding == ENCODING_PCM_16BIT || encoding == ENCODING_AC3
                || encoding == ENCODING_E_AC3 || encoding == ENCODING_E_AC3_JOC
                || encoding == ENCODING_IEC61937;
    }
}
