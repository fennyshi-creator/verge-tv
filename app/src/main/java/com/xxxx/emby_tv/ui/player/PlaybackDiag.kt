package com.xxxx.emby_tv.ui.player

import android.os.Build
import com.debugly.fsplayer.audio.FsEncodedAudioTrack
import com.debugly.fsplayer.audio.FsPassthroughLog
import com.xxxx.emby_tv.BuildConfig
import com.xxxx.emby_tv.data.remote.ClientLogText
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Background sampler for the 1.0.55.1 diagnostic build.
 * Reads clocks, queues, AudioTrack counters, and displayed frames.
 * It does not pause, seek, flush, or change the audio output.
 */
object PlaybackDiag {
    private const val SAMPLE_MS = 1000L
    private const val FREEZE_SAMPLE_MS = 200L
    private const val FREEZE_AFTER_MS = 400L

    private val running = AtomicBoolean(false)
    @Volatile private var uiBuffering = false
    @Volatile private var userPaused = false
    @Volatile private var worker: Thread? = null

    fun note(line: String) {
        FsPassthroughLog.note(ClientLogText.redact(line))
    }

    fun setUiBuffering(buffering: Boolean) {
        if (uiBuffering == buffering) return
        uiBuffering = buffering
        note("ui buffering=${if (buffering) 1 else 0}")
    }

    fun setUserPaused(paused: Boolean) {
        if (userPaused == paused) return
        userPaused = paused
        note("user pause=${if (paused) 1 else 0}")
    }

    fun start(player: FsPlayback) {
        stop()
        running.set(true)
        note(
            "diag start version=${BuildConfig.VERSION_NAME} manufacturer=${Build.MANUFACTURER} " +
                "model=${Build.MODEL} hardware=${Build.HARDWARE} board=${Build.BOARD} " +
                "sdk=${Build.VERSION.SDK_INT}",
        )
        val thread = Thread({ loop(player) }, "verge-playback-diag")
        thread.isDaemon = true
        worker = thread
        thread.start()
    }

    fun stop() {
        running.set(false)
        worker?.interrupt()
        worker = null
    }

    private fun loop(player: FsPlayback) {
        var lastFrames = -1L
        var lastPos = -1L
        var lastHead = Int.MIN_VALUE
        var freezeSince = 0L
        var audioEmptySince = 0L
        var videoEmptySince = 0L
        var lastSampleAt = 0L
        var lastUnderrun = -1
        var lastPlayState = Int.MIN_VALUE
        while (running.get()) {
            try {
                val now = System.currentTimeMillis()
                val frames = player.displayedFrameCount()
                val pos = player.currentPosition
                val audioPkts = player.audioCachedPackets()
                val videoPkts = player.videoCachedPackets()
                val track = FsEncodedAudioTrack.liveSample()
                val playing = player.playWhenReady && !userPaused && !player.isReleased
                val framesMoved = lastFrames >= 0L && frames != lastFrames
                val posMoved = lastPos >= 0L && pos != lastPos
                if (playing && lastFrames >= 0L && !framesMoved && !uiBuffering) {
                    if (freezeSince == 0L) freezeSince = now
                } else {
                    if (freezeSince != 0L && now - freezeSince >= FREEZE_AFTER_MS) {
                        note(
                            "picture resume t=$now frozen_ms=${now - freezeSince} frames=$frames " +
                                "pos_ms=$pos ui_buffering=${if (uiBuffering) 1 else 0}",
                        )
                    }
                    freezeSince = 0L
                }
                if (playing && audioPkts == 0L) {
                    if (audioEmptySince == 0L) audioEmptySince = now
                } else if (audioEmptySince != 0L) {
                    note("audio queue wait end waited_ms=${now - audioEmptySince} packets=$audioPkts")
                    audioEmptySince = 0L
                }
                if (playing && videoPkts == 0L) {
                    if (videoEmptySince == 0L) videoEmptySince = now
                } else if (videoEmptySince != 0L) {
                    note("video queue wait end waited_ms=${now - videoEmptySince} packets=$videoPkts")
                    videoEmptySince = 0L
                }
                val frozen = freezeSince != 0L && now - freezeSince >= FREEZE_AFTER_MS
                val due = lastSampleAt == 0L || now - lastSampleAt >= SAMPLE_MS ||
                    (frozen && now - lastSampleAt >= FREEZE_SAMPLE_MS)
                if (due) {
                    lastSampleAt = now
                    val path = audioPath(player)
                    note(
                        "av sync t=$now path=$path model=${Build.MODEL} codec=${player.diagCodec()} " +
                            "channels=${player.diagChannels()} encoding=${player.passthroughEncoding()} " +
                            "client_ac3=${if (player.clientAc3()) 1 else 0} fallback=${if (player.passthroughFallback()) 1 else 0} " +
                            "pos_ms=$pos frames=$frames frames_moved=${if (framesMoved) 1 else 0} " +
                            "pos_moved=${if (posMoved) 1 else 0} avdelay_ms=${player.avDelayMs()} " +
                            "vmdiff_ms=${player.vmDiffMs()} audio_pkts=$audioPkts audio_bytes=${player.audioCachedBytes()} " +
                            "video_pkts=$videoPkts video_bytes=${player.videoCachedBytes()} " +
                            "engine_state=${player.playbackState} ui_buffering=${if (uiBuffering) 1 else 0} " +
                            "paused=${if (userPaused) 1 else 0} seeking=${if (player.seeking) 1 else 0} " +
                            "freeze_ms=${if (frozen) now - freezeSince else 0} ${track.line}",
                    )
                    if (audioEmptySince != 0L && now - audioEmptySince >= SAMPLE_MS) {
                        note("audio queue wait packets=0 waited_ms=${now - audioEmptySince} pos_ms=$pos frames=$frames")
                    }
                    if (videoEmptySince != 0L && now - videoEmptySince >= SAMPLE_MS) {
                        note("video queue wait packets=0 waited_ms=${now - videoEmptySince} pos_ms=$pos frames=$frames")
                    }
                    if (track.underrun >= 0 && track.underrun != lastUnderrun) {
                        note("audio underrun count=${track.underrun} prev=$lastUnderrun path=$path")
                        lastUnderrun = track.underrun
                    }
                    if (track.playState != Int.MIN_VALUE && track.playState != lastPlayState) {
                        note("audio track play_state=${track.playState} prev=$lastPlayState head=${track.head}")
                        lastPlayState = track.playState
                    }
                    if (playing && lastHead != Int.MIN_VALUE && track.head == lastHead && track.playState == 3) {
                        note("audio write blocked head_stalled head=${track.head} pos_ms=$pos frames=$frames")
                    }
                    lastHead = track.head
                }
                lastFrames = frames
                lastPos = pos
                Thread.sleep(if (frozen) FREEZE_SAMPLE_MS else SAMPLE_MS)
            } catch (_: InterruptedException) {
                return
            } catch (_: Throwable) {
                try {
                    Thread.sleep(SAMPLE_MS)
                } catch (_: InterruptedException) {
                    return
                }
            }
        }
    }

    fun audioPath(player: FsPlayback): String {
        return when {
            player.clientAc3() -> "aac-ac3"
            player.passthroughEncoding() == FsEncodedAudioTrack.ENCODING_IEC61937 -> "iec"
            player.passthroughEncoding() == FsEncodedAudioTrack.ENCODING_AC3 -> "ac3"
            player.passthroughEncoding() == FsEncodedAudioTrack.ENCODING_E_AC3 ||
                player.passthroughEncoding() == FsEncodedAudioTrack.ENCODING_E_AC3_JOC -> "eac3"
            player.passthroughFallback() -> "pcm-fallback"
            else -> "pcm"
        }
    }
}
