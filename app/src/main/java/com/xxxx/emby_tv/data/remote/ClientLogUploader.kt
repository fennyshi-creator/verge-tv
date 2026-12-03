package com.xxxx.emby_tv.data.remote

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.debugly.fsplayer.audio.FsPassthroughLog
import com.xxxx.emby_tv.BuildConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * On the next cold start, POST the previous passthrough log. Playback does
 * not wait on this. After a few failures the file is dropped so it is not
 * sent forever.
 *
 * This is the uploader removed in 1.0.20, restored for field diagnosis until
 * the client is called stable. It does not read Dolby, sync, or HDR settings.
 */
enum class ClientLogUploadResult {
    UPLOADED,
    NEED_LOGIN,
    NO_LOG,
    FAILED,
}

object ClientLogUploader {
    private const val PREFS = "emby_tv"
    private const val LIVE = "passthrough.log"
    private const val PENDING = "passthrough-pending.log"
    private const val ATTEMPTS = "passthrough-pending.attempts"
    private const val MAX_ATTEMPTS = 3

    fun rotate(context: Context) {
        val dir = context.filesDir
        val live = File(dir, LIVE)
        if (!live.exists() || live.length() <= 0L) return
        val pending = File(dir, PENDING)
        val text = buildString {
            if (pending.exists() && pending.length() > 0L) {
                append(pending.readText())
                append("\n---\n")
            }
            append(live.readText())
        }
        pending.writeText(text)
        live.delete()
    }

    /**
     * Flush the live log and POST it, plus any pending file from the last
     * cold start. The live file stays in place so playback can keep writing.
     */
    fun uploadCurrentAsync(context: Context, onDone: (ClientLogUploadResult) -> Unit) {
        val app = context.applicationContext
        Thread {
            val result = uploadCurrent(app)
            Handler(Looper.getMainLooper()).post { onDone(result) }
        }.start()
    }

    fun uploadPendingAsync(context: Context) {
        val app = context.applicationContext
        Thread {
            val sent = uploadOnce(app)
            if (!sent && File(app.filesDir, PENDING).exists()) {
                Handler(Looper.getMainLooper()).postDelayed({
                    Thread { uploadOnce(app) }.start()
                }, 20_000L)
            }
        }.start()
    }

    private fun uploadCurrent(context: Context): ClientLogUploadResult {
        val account = account(context) ?: return ClientLogUploadResult.NEED_LOGIN
        val liveText = FsPassthroughLog.snapshot().toString(Charsets.UTF_8)
        val pending = File(context.filesDir, PENDING)
        val pendingText = if (pending.exists() && pending.length() > 0L) pending.readText() else ""
        if (liveText.isEmpty() && pendingText.isEmpty()) return ClientLogUploadResult.NO_LOG
        val text = buildString {
            if (pendingText.isNotEmpty()) {
                append(pendingText)
                if (liveText.isNotEmpty()) append("\n---\n")
            }
            append(liveText)
        }
        return try {
            if (postLog(context, account, text)) {
                if (pending.exists()) pending.delete()
                writeAttempts(context, 0)
                ClientLogUploadResult.UPLOADED
            } else {
                ClientLogUploadResult.FAILED
            }
        } catch (_: Throwable) {
            ClientLogUploadResult.FAILED
        }
    }

    private fun uploadOnce(context: Context): Boolean {
        val pending = File(context.filesDir, PENDING)
        if (!pending.exists() || pending.length() <= 0L) return true
        val attempts = readAttempts(context)
        if (attempts >= MAX_ATTEMPTS) {
            pending.delete()
            writeAttempts(context, 0)
            return true
        }
        val account = account(context) ?: return false
        return try {
            if (postLog(context, account, pending.readText())) {
                pending.delete()
                writeAttempts(context, 0)
                true
            } else {
                fail(context, attempts)
                false
            }
        } catch (_: Throwable) {
            fail(context, attempts)
            false
        }
    }

    private class Account(val server: String, val token: String, val deviceId: String)

    private fun account(context: Context): Account? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val server = prefs.getString("serverUrl", null)?.trim().orEmpty()
        val token = prefs.getString("apiKey", null)?.trim().orEmpty()
        if (server.isEmpty() || token.isEmpty()) return null
        return Account(server, token, prefs.getString("deviceId", null).orEmpty())
    }

    private fun postLog(context: Context, account: Account, text: String): Boolean {
        val logcat = if (BuildConfig.DEBUG) readLogcat() else null
        val body = ClientLogText.jsonBody(text, logcat)
        val request = Request.Builder()
            .url(ClientLogText.endpoint(account.server))
            .addHeader("X-Emby-Token", account.token)
            .addHeader("X-Emby-Client", EmbyApi.CLIENT)
            .addHeader("X-Emby-Client-Version", EmbyApi.CLIENT_VERSION)
            .addHeader("X-Emby-Device-Name", EmbyApi.DEVICE_NAME)
            .addHeader("X-Emby-Device-Id", account.deviceId)
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        HttpClient.getClient(context).newCall(request).execute().use { response ->
            return response.isSuccessful
        }
    }

    private fun fail(context: Context, attempts: Int) {
        val next = attempts + 1
        writeAttempts(context, next)
        if (next >= MAX_ATTEMPTS) {
            File(context.filesDir, PENDING).delete()
            writeAttempts(context, 0)
        }
    }

    private fun readAttempts(context: Context): Int {
        val file = File(context.filesDir, ATTEMPTS)
        return file.takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull() ?: 0
    }

    private fun writeAttempts(context: Context, value: Int) {
        File(context.filesDir, ATTEMPTS).writeText(value.toString())
    }

    private fun readLogcat(): String? {
        val crash = dumpLogcat("crash")
        val main = dumpLogcat("main")
        val combined = listOf(crash, main).filter { it.isNotEmpty() }.joinToString("\n")
        if (combined.isEmpty()) return null
        val sliced = ClientLogText.sliceCrashLog(combined)
        return sliced.ifEmpty { null }
    }

    private fun dumpLogcat(buffer: String): String {
        return try {
            val process = ProcessBuilder("logcat", "-d", "-b", buffer, "-v", "time", "-t", "800")
                .redirectErrorStream(true)
                .start()
            val text = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor(2, TimeUnit.SECONDS)
            text
        } catch (_: Throwable) {
            ""
        }
    }
}
