package com.xxxx.emby_tv.data.remote

import com.debugly.fsplayer.audio.FsPassthroughLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ClientLogTextTest {
    @Test
    fun endpointStaysUnderApi() {
        assertEquals(
            "https://example.test/api/tv-client-logs",
            ClientLogText.endpoint("https://example.test/"),
        )
        assertFalse(ClientLogText.endpoint("https://example.test").contains("/emby/"))
    }

    @Test
    fun secretsAreRedacted() {
        val raw = "open X-Emby-Token: abcdef0123456789abcdef0123456789 Bearer secret-token api_key=abc password=hunter2"
        val cleaned = ClientLogText.redact(raw)
        assertFalse(cleaned.contains("abcdef0123456789abcdef0123456789"))
        assertFalse(cleaned.contains("secret-token"))
        assertFalse(cleaned.contains("hunter2"))
        assertTrue(cleaned.contains("[redacted]"))
    }

    @Test
    fun urlsAreRedacted() {
        val cleaned = ClientLogText.redact("play https://media.example/video.mkv?api_key=abc")
        assertFalse(cleaned.contains("media.example"))
        assertFalse(cleaned.contains("video.mkv"))
        assertTrue(cleaned.contains("[redacted-url]"))
    }

    @Test
    fun diagnosticNumbersAreNotRedacted() {
        val raw = "diag session=1 t=40931 raw_media_bytes=27525120 last_pts=1234567890 " +
            "last_serial=2 audio_qbytes=3080 " +
            "1234567890123456789012345678901234567890"
        val cleaned = ClientLogText.redact(raw)
        assertTrue(cleaned.contains("last_pts=1234567890"))
        assertTrue(cleaned.contains("raw_media_bytes=27525120"))
        assertTrue(cleaned.contains("1234567890123456789012345678901234567890"))
        assertFalse(cleaned.contains("[redacted]"))
    }

    @Test
    fun bodyStaysUnderOneMegabyte() {
        val huge = "x".repeat(2_000_000)
        val body = ClientLogText.jsonBody(huge, "logcat " + "y".repeat(200_000))
        assertTrue(body.toByteArray(Charsets.UTF_8).size <= ClientLogText.MAX_BODY_BYTES)
        assertTrue(body.startsWith("{\"log\":"))
        assertTrue(body.contains("[truncated]"))
    }

    @Test
    fun oversizedBodyKeepsTheNewestLines() {
        val body = ClientLogText.jsonBody("HEAD-START\n" + "x".repeat(2_000_000) + "TAIL-END-12345", null)
        assertTrue(body.contains("TAIL-END-12345"))
        assertFalse(body.contains("HEAD-START"))
        assertTrue(body.toByteArray(Charsets.UTF_8).size <= ClientLogText.MAX_BODY_BYTES)
    }

    @Test
    fun tombstoneFramesAfterBacktraceAreKept() {
        val raw = """
            I/FsPassthrough: opened encoded AudioTrack encoding=13
            F/libc: Fatal signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0
            F/DEBUG: signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0
            F/DEBUG: backtrace:
            F/DEBUG: #00 pc 000000000001234 libaudioclient.so (android::AudioTrack::start+32)
            F/DEBUG: #01 pc 00000000000abcd libfsplayer.so (aout_thread_n+80)
            I/Other: noise that is not a frame
        """.trimIndent()
        val slice = ClientLogText.sliceCrashLog(raw)
        assertTrue(slice.contains("#00 pc 000000000001234 libaudioclient.so"))
        assertTrue(slice.contains("#01 pc 00000000000abcd libfsplayer.so"))
        assertTrue(slice.contains("Fatal signal 11"))
        assertFalse(slice.contains("noise that is not a frame"))
    }

    @Test
    fun quotesAndNewlinesAreEscaped() {
        val body = ClientLogText.jsonBody("say \"hi\"\nnext", null)
        assertTrue(body.contains("\\\"hi\\\""))
        assertTrue(body.contains("\\n"))
        assertFalse(body.contains("\n"))
    }

    @Test
    fun queuedNoteDoesNotFsyncOnTheCaller() {
        val dir = java.nio.file.Files.createTempDirectory("passthrough-log").toFile()
        val log = File(dir, "passthrough.log")
        FsPassthroughLog.attachFile(log)
        assertEquals("av sync x\n", String(FsPassthroughLog.encodeLine("av sync x"), Charsets.UTF_8))
        assertEquals("audio seek apply\n", String(FsPassthroughLog.encodeLine("audio seek apply\n"), Charsets.UTF_8))
        val started = System.nanoTime()
        repeat(200) { index ->
            FsPassthroughLog.note("audio write begin n=$index")
            FsPassthroughLog.noteBuffered("av sync session=1 t=$index")
        }
        val queuedMs = (System.nanoTime() - started) / 1_000_000
        assertTrue("queuing a log line took ${queuedMs}ms", queuedMs < 250)
        FsPassthroughLog.note("audio seek apply id=7 target_ms=120000")
        FsPassthroughLog.note("video-flush t=8 serial=2 hw=1 target_ms=120000")
        val text = FsPassthroughLog.snapshot().toString(Charsets.UTF_8)
        assertTrue(text.contains("audio write begin n=0\n"))
        assertTrue(text.contains("audio write begin n=199\n"))
        assertTrue(text.contains("av sync session=1 t=0\n"))
        assertTrue(text.contains("audio seek apply id=7 target_ms=120000\n"))
        assertTrue(text.contains("video-flush t=8 serial=2 hw=1 target_ms=120000\n"))
        assertFalse(text.contains("\n\n"))
        assertTrue(text.indexOf("n=0\n") < text.indexOf("n=199\n"))
        assertTrue(text.indexOf("n=199\n") < text.indexOf("audio seek apply id=7"))
        val again = System.nanoTime()
        repeat(50) { FsPassthroughLog.note("av sync session=1 t=9") }
        assertTrue((System.nanoTime() - again) / 1_000_000 < 250)
        val full = "av sync " + "x".repeat(180) + "\n"
        repeat(5000) { FsPassthroughLog.noteBuffered(full.trimEnd('\n')) }
        val kept = FsPassthroughLog.snapshot().toString(Charsets.UTF_8)
        assertTrue(kept.toByteArray(Charsets.UTF_8).size <= FsPassthroughLog.MAX_BYTES)
        assertTrue(kept.contains("audio seek apply id=7 target_ms=120000"))
        assertTrue(kept.contains("video-flush t=8 serial=2 hw=1 target_ms=120000"))
        assertTrue(kept.contains(FsPassthroughLog.RING_MARK))
    }

    @Test
    fun ringKeepsTheHeaderSeeksAndTheNewestSnapshots() {
        val header = "version=1.0.35\n"
        val early = (1..40).joinToString("") { "av sync session=1 t=$it vid_pts_ms=$it\n" }
        val seek = "audio seek apply id=3 target_ms=5400000\n"
        val flush = "video-flush t=9 serial=2 hw=1 target_ms=5400000\n"
        val late = (100..140).joinToString("") { "av sync session=1 t=$it vid_pts_ms=$it\n" }
        val kept = FsPassthroughLog.ringKeep(
            (header + early + seek).toByteArray(),
            (flush + late).toByteArray(),
            64,
            700,
        ).toString(Charsets.UTF_8)
        assertTrue(kept.contains("version=1.0.35"))
        assertTrue(kept.contains("audio seek apply id=3"))
        assertTrue(kept.contains("video-flush t=9"))
        assertTrue(kept.contains("vid_pts_ms=140\n"))
        assertFalse(kept.contains("vid_pts_ms=20\n"))
        assertTrue(kept.toByteArray(Charsets.UTF_8).size <= 700)
        assertTrue(kept.contains(FsPassthroughLog.RING_MARK))
    }

    @Test
    fun diagnosticBuildWritesAndUploadsALogOnlyWhenAsked() {
        val roots = listOf(File("app/src/main"), File("src/main"), File("../app/src/main"))
        val root = roots.firstOrNull { it.isDirectory } ?: error("missing app sources")
        val kotlin = root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        val app = kotlin.first { it.name == "App.kt" }.readText()
        assertTrue(kotlin.any { it.name == "ClientLogUploader.kt" })
        assertTrue(app.contains("FsPassthroughLog.attach"))
        assertFalse(app.contains("uploadCurrentAsync"))
        assertFalse(app.contains("ClientLogUploader"))
        assertTrue(app.contains("setDefaultUncaughtExceptionHandler"))
        assertTrue(app.contains("error_proxy_connection"))
        val screen = File(root, "java/com/xxxx/emby_tv/ui/SettingsScreen.kt").readText()
        assertTrue(screen.contains("上传播放日志"))
        assertTrue(screen.contains("uploadCurrentAsync"))
        val player = File(root, "java/com/xxxx/emby_tv/ui/PlayerScreen.kt").readText()
        assertTrue(player.contains("PlaybackDiag.start"))
        assertTrue(player.contains("ui buffering") || player.contains("setUiBuffering"))
        val uploader = File(root, "java/com/xxxx/emby_tv/data/remote/ClientLogUploader.kt").readText()
        assertTrue(uploader.contains("version="))
        assertTrue(uploader.contains("BuildConfig.VERSION_NAME"))
        assertFalse(uploader.contains("fun uploadOnStartup"))
        val loggerRoots = listOf(
            File("third_party/fsplayer/android/fsplayer/src/main/java/com/debugly/fsplayer/audio/FsPassthroughLog.java"),
            File("../third_party/fsplayer/android/fsplayer/src/main/java/com/debugly/fsplayer/audio/FsPassthroughLog.java"),
        )
        val logger = loggerRoots.first { it.isFile }.readText()
        assertTrue(logger.contains("fs-passthrough-log"))
        val enqueue = logger.substring(logger.indexOf("void enqueue"), logger.indexOf("byte[] data"))
        assertTrue(enqueue.contains("if (file == null)"))
        val diag = File(root, "java/com/xxxx/emby_tv/ui/player/PlaybackDiag.kt").readText()
        val trackRoots = listOf(
            File("third_party/fsplayer/android/fsplayer/src/main/java/com/debugly/fsplayer/audio/FsEncodedAudioTrack.java"),
            File("../third_party/fsplayer/android/fsplayer/src/main/java/com/debugly/fsplayer/audio/FsEncodedAudioTrack.java"),
        )
        val track = trackRoots.first { it.isFile }.readText()
        assertTrue(track.contains("getUnderrunCount"))
        assertTrue(diag.contains("audio queue wait"))
        assertTrue(diag.contains("video queue wait"))
        assertTrue(diag.contains("av sync"))
    }
}
