package app.songpress.android.engine

import android.content.Context
import android.os.SystemClock
import app.songpress.android.I18n
import app.songpress.android.R
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** ModelScope's documented async audio API. Do not retry POST: it may consume credits. */
internal object ModelScopeEngine {
    const val PACK_ID = "modelscope-ace-step-xl-sft"
    private const val BASE = "https://api-inference.modelscope.ai"
    private const val MODEL = "ACE-Step/acestep-v15-xl-sft"
    @Volatile private var cancelled = false
    @Volatile private var connection: HttpURLConnection? = null
    fun cancel() { cancelled = true; runCatching { connection?.disconnect() } }

    private fun open(url: String, token: String? = null): HttpURLConnection {
        val parsed = URL(url)
        require(parsed.protocol == "https" && parsed.userInfo == null) { "Invalid HTTPS URL" }
        if (token != null) require(parsed.host == "api-inference.modelscope.ai" && (parsed.port == -1 || parsed.port == 443))
        return (parsed.openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 30_000
            readTimeout = 60_000
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            connection = this
        }
    }
    private fun json(conn: HttpURLConnection): JSONObject {
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("ModelScope HTTP $code")
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(262145)
                var length = 0
                while (length < buffer.size) {
                    val count = reader.read(buffer, length, buffer.size - length)
                    if (count < 0) break
                    length += count
                }
                check(length <= 262144) { "ModelScope response too large" }
                String(buffer, 0, length)
            }
            return JSONObject(text)
        } finally { conn.disconnect(); connection = null }
    }
    fun generate(context: Context, request: GenerationRequest, output: File, progress: (String, Float) -> Unit): EngineResult {
        cancelled = false
        try {
            val token = ModelScopeSecrets.get(context).trim()
            check(token.isNotBlank()) { I18n.str(R.string.modelscope_token_missing) }
            progress(I18n.str(R.string.online_stage_connect), .02f)
            val payload = JSONObject().put("model", MODEL).put("prompt", request.style)
                .put("lyrics", if (request.instrumental) "[Instrumental]" else request.lyrics)
                .put("duration", request.durationSec.coerceIn(10, 300))
            val submit = open("$BASE/v1/audios/generations", token).apply {
                requestMethod = "POST"; doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("X-ModelScope-Async-Mode", "true")
            }
            submit.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val accepted = json(submit)
            check(accepted.optString("status") != "FAILED") { I18n.str(R.string.modelscope_failed) }
            val id = accepted.optString("task_id")
            require(id.matches(Regex("[A-Za-z0-9_-]{1,200}"))) { "Invalid ModelScope task ID" }
            val deadline = SystemClock.elapsedRealtime() + 30 * 60_000L
            var audioUrl: String? = null
            while (!cancelled && SystemClock.elapsedRealtime() < deadline) {
                progress(I18n.str(R.string.online_stage_generating), .1f)
                val poll = open("$BASE/v1/tasks/$id", token).apply {
                    setRequestProperty("X-ModelScope-Task-Type", "audio_generation")
                }
                val state = json(poll)
                when (state.optString("task_status")) {
                    "SUCCEED" -> { audioUrl = state.optJSONObject("outputs")?.optString("url"); break }
                    "FAILED" -> error(I18n.str(R.string.modelscope_failed))
                }
                repeat(50) { if (cancelled) throw InterruptedException(); Thread.sleep(100) }
            }
            if (cancelled) throw InterruptedException()
            check(!audioUrl.isNullOrBlank()) { I18n.str(R.string.modelscope_timeout) }
            progress(I18n.str(R.string.online_stage_download), .92f)
            var url = audioUrl!!
            var downloaded = false
            for (redirect in 0..4) {
                val download = open(url)
                try {
                    val status = download.responseCode
                    if (status in 300..399) {
                        val next = download.getHeaderField("Location") ?: error("Invalid redirect")
                        url = URL(URL(url), next).toString()
                        continue
                    }
                    check(status in 200..299) { "Download HTTP $status" }
                    output.parentFile?.mkdirs()
                    download.inputStream.use { input -> output.outputStream().use { out ->
                        val buffer = ByteArray(65536); var total = 0L
                        while (true) {
                            if (cancelled) throw InterruptedException()
                            val n = input.read(buffer); if (n < 0) break
                            total += n; check(total <= 512L * 1024 * 1024) { "Audio file too large" }
                            out.write(buffer, 0, n)
                        }
                    } }
                    downloaded = true; break
                } finally { download.disconnect(); connection = null }
            }
            check(downloaded && output.length() > 10_000) { I18n.str(R.string.online_error_no_audio) }
            return EngineResult(true, 0, I18n.str(R.string.modelscope_done), output, "modelscope")
        } catch (e: Exception) {
            output.delete()
            val message = if (cancelled || e is InterruptedException) I18n.str(R.string.modelscope_cancelled)
                else if (e.message?.matches(Regex("(ModelScope|Download) HTTP [0-9]{3}")) == true) e.message!!
                else I18n.str(R.string.modelscope_failed)
            return EngineResult(false, -301, message, null, "modelscope")
        } finally { connection?.disconnect(); connection = null }
    }
}
