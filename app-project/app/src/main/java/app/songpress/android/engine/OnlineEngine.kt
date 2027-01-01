package app.songpress.android.engine

import android.content.Context
import app.songpress.android.I18n
import app.songpress.android.R
import app.songpress.android.service.GenLog
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Онлайн-генерация (0.3.9): тот же ACE-Step, но аудио считается на
 * бесплатном Hugging Face Space (ZeroGPU), а не на процессоре телефона.
 * По умолчанию официальный публичный Space ACE-Music/Ace-Step-v1.5
 * (модель acestep-v15-xl-turbo). Свой Space не создан: у приложения нет
 * HF-аккаунта владельца, поэтому честно используем публичный, а квоту
 * ZeroGPU даёт бесплатный токен пользователя из настроек
 * (Настройки → Генерация → Онлайн). Без токена Space обычно возвращает
 * error — проверено 2026-12-22 на официальном и двух зеркалах.
 *
 * Протокол — Gradio API: POST /gradio_api/call/generation_wrapper,
 * затем SSE GET .../{event_id} до complete/error, затем скачивание
 * аудиофайла из результата. Стиль/текст (Qwen) и обложка (Vega)
 * остаются локальными, онлайн только аудио.
 */
object OnlineEngine {
    const val PACK_ID = "ace-step-xl-turbo-online"
    const val PROVIDER_HF = "huggingface"
    const val PROVIDER_MODELSCOPE = "modelscope"
    fun provider(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString("provider", PROVIDER_HF) ?: PROVIDER_HF
    fun setProvider(context: Context, value: String) {
        require(value == PROVIDER_HF || value == PROVIDER_MODELSCOPE)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("provider", value).apply()
    }
    fun packId(context: Context): String = if (provider(context) == PROVIDER_MODELSCOPE) ModelScopeEngine.PACK_ID else PACK_ID
    fun isOnlinePack(id: String) = id == PACK_ID || id == ModelScopeEngine.PACK_ID
    fun hfToken(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_TOKEN, "")?.trim().orEmpty()
    fun modelScopeToken(context: Context): String = ModelScopeSecrets.get(context)
    fun saveModelScopeToken(context: Context, token: String) = ModelScopeSecrets.save(context, token)
    const val DEFAULT_HOST = "ace-music-ace-step-v1-5.hf.space"
    private const val PREFS = "songpress_online"
    private const val KEY_TOKEN = "hf_token"
    private const val KEY_HOST = "space_host"

    @Volatile private var cancelled = false
    @Volatile private var activeConnection: HttpURLConnection? = null

    fun token(context: Context): String = if (provider(context) == PROVIDER_MODELSCOPE)
        runCatching { modelScopeToken(context) }.getOrDefault("") else hfToken(context)

    fun host(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_HOST, DEFAULT_HOST)?.trim()
            ?.removePrefix("https://")?.removePrefix("http://")
            ?.trimEnd('/')?.ifBlank { DEFAULT_HOST } ?: DEFAULT_HOST

    fun saveSettings(context: Context, token: String, host: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_TOKEN, token.trim())
            .putString(KEY_HOST, host.trim().ifBlank { DEFAULT_HOST })
            .apply()
    }

    fun cancel() {
        cancelled = true
        ModelScopeEngine.cancel()
        runCatching { activeConnection?.disconnect() }
    }

    private fun open(url: String, token: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 30 * 60_000
            setRequestProperty("User-Agent", "SongLynx/0.4.2 (Android)")
            if (token.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("X-HF-Authorization", "Bearer $token")
            }
            activeConnection = this
        }

    /**
     * Блокирующая генерация; вызывать с IO-потока сервиса.
     * outputFile — pending-файл трека (.mp3), пишется только при успехе.
     */
    fun generate(
        context: Context,
        request: GenerationRequest,
        outputFile: File,
        onProgress: (stage: String, fraction: Float) -> Unit,
    ): EngineResult {
        cancelled = false
        if (request.packId == ModelScopeEngine.PACK_ID)
            return ModelScopeEngine.generate(context, request, outputFile, onProgress)
        val token = hfToken(context)
        val host = host(context)
        lastHost = host
        val base = "https://$host/gradio_api"
        // ZeroGPU: длинные треки едят квоту и могут не влезть в лимит
        // сессии Space; честный потолок онлайн — 300 с.
        val duration = request.durationSec.coerceIn(10, 300)
        GenLog.log(
            context,
            "Online: host=$host token=${if (token.isBlank()) "absent" else "present"} " +
                "duration=$duration bpm=${request.bpm} key=${request.key} " +
                "seed=${request.seed} steps=${request.inferenceSteps} instrumental=${request.instrumental}",
        )
        return try {
            onProgress(I18n.str(R.string.online_stage_connect), 0.02f)
            val eventId = submit(base, token, request, duration)
            val audioUrl = awaitResult(context, base, token, eventId, onProgress)
            if (cancelled) return cancelledResult()
            if (audioUrl == null) {
                return EngineResult(false, -201, I18n.str(R.string.online_error_no_audio), null, "online")
            }
            onProgress(I18n.str(R.string.online_stage_download), 0.92f)
            download(token, audioUrl, outputFile)
            if (cancelled) {
                outputFile.delete()
                return cancelledResult()
            }
            check(outputFile.length() > 10_000) { "downloaded file too small: ${outputFile.length()}" }
            GenLog.log(context, "Online: downloaded ${outputFile.length()} bytes")
            EngineResult(true, 0, I18n.str(R.string.online_done_note), outputFile, "online")
        } catch (e: OnlineException) {
            GenLog.log(context, "Online failed: ${e.message}")
            if (cancelled) cancelledResult()
            else EngineResult(false, e.code, e.message ?: "online error", null, "online")
        } catch (e: Exception) {
            GenLog.log(context, "Online failed: ${e.javaClass.simpleName}: ${e.message}")
            if (cancelled) cancelledResult()
            else EngineResult(
                false, -202,
                I18n.str(R.string.online_error_network, e.message ?: e.javaClass.simpleName),
                null, "online",
            )
        } finally {
            activeConnection = null
        }
    }

    private fun cancelledResult() =
        EngineResult(false, NativeEngine.ERR_CANCELLED, I18n.str(R.string.online_cancelled), null, "online")

    private class OnlineException(val code: Int, message: String) : Exception(message)

    private fun submit(base: String, token: String, request: GenerationRequest, duration: Int): String {
        // Порядок и значения по умолчанию — /gradio_api/info официального
        // Space (generation_wrapper, 49 параметров), проверено 2026-12-22.
        val data = JSONArray()
            .put("acestep-v15-xl-turbo") // model
            .put("custom") // generation_mode
            .put("") // simple query
            .put("unknown") // simple vocal language
            .put(request.style) // prompt / caption
            .put(if (request.instrumental) "[Instrumental]" else request.lyrics)
            .put(request.bpm)
            .put(request.key)
            .put("4/4") // time signature
            .put(if (request.instrumental) "unknown" else request.language)
            .put(request.inferenceSteps)
            .put(7.0) // guidance (default of the Space)
            .put(false) // random seed off: seed из формы
            .put(request.seed.toString())
            .put(JSONObject.NULL) // reference audio
            .put(duration)
            .put(1) // batch size: один трек, не два
            .put(JSONObject.NULL) // source audio
            .put(JSONObject.NULL) // audio codes
            .put(0.0) // repaint start
            .put(-1) // repaint end
            .put("Fill the audio semantic mask based on the given conditions:")
            .put(1.0) // audio cover strength
            .put("text2music")
            .put(false) // use ADG
            .put(0.0) // cfg interval start
            .put(1.0) // cfg interval end
            .put(3.0) // shift
            .put("ode")
            .put("") // custom timesteps
            .put("mp3")
            .put(0.85) // LM temperature (LM выключен ниже)
            .put(false) // thinking: LM-планировщик не нужен, текст свой
            .put(2.0) // LM CFG
            .put(0) // LM top-k
            .put(0.9) // LM top-p
            .put("NO USER INPUT")
            .put(true)
            .put(true)
            .put(true)
            .put(false)
            .put(true)
            .put(false) // get scores
            .put(false) // get LRC
            .put(0.5)
            .put(8)
            .put(JSONObject.NULL)
            .put(JSONArray())
            .put(false)
        val conn = open("$base/call/generation_wrapper", token).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        val body = JSONObject().put("data", data).toString().toByteArray(Charsets.UTF_8)
        conn.outputStream.use { it.write(body) }
        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.readText().orEmpty()
        if (code !in 200..299) {
            throw OnlineException(
                -203,
                I18n.str(R.string.online_error_http, code, text.take(200)) +
                    if (code == 401 || code == 403) " " + I18n.str(R.string.online_error_quota) else "",
            )
        }
        val eventId = runCatching { JSONObject(text).optString("event_id") }.getOrNull()
        if (eventId.isNullOrBlank()) {
            throw OnlineException(-204, I18n.str(R.string.online_error_quota))
        }
        return eventId
    }

    /** SSE до complete; возвращает URL первого аудиофайла или null. */
    private fun awaitResult(
        context: Context,
        base: String,
        token: String,
        eventId: String,
        onProgress: (String, Float) -> Unit,
    ): String? {
        val conn = open("$base/call/generation_wrapper/$eventId", token).apply {
            setRequestProperty("Accept", "text/event-stream")
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            val text = conn.errorStream?.bufferedReader()?.readText().orEmpty()
            throw OnlineException(-205, I18n.str(R.string.online_error_http, code, text.take(200)))
        }
        onProgress(I18n.str(R.string.online_stage_queue), 0.05f)
        val started = System.currentTimeMillis()
        var event = ""
        conn.inputStream.bufferedReader().useLines { lines ->
            for (line in lines) {
                if (cancelled) throw OnlineException(NativeEngine.ERR_CANCELLED, "cancelled")
                when {
                    line.startsWith("event:") -> event = line.removePrefix("event:").trim()
                    line.startsWith("data:") -> {
                        val payload = line.removePrefix("data:").trim()
                        when (event) {
                            "error" -> throw OnlineException(
                                -206, I18n.str(R.string.online_error_quota),
                            )
                            "generating", "heartbeat" -> {
                                val elapsedSec = (System.currentTimeMillis() - started) / 1000.0
                                // Честно: точного процента у Space нет,
                                // оценка по времени, потолок 0.85 до complete.
                                val fraction = (0.08 + elapsedSec / 240.0).coerceAtMost(0.85).toFloat()
                                onProgress(I18n.str(R.string.online_stage_generating), fraction)
                                if (event == "generating") {
                                    GenLog.log(context, "Online: generating ${payload.take(300)}")
                                }
                            }
                            "complete" -> {
                                GenLog.log(context, "Online: complete ${payload.take(500)}")
                                return extractAudioUrl(payload)
                            }
                        }
                    }
                }
            }
        }
        if (cancelled) throw OnlineException(NativeEngine.ERR_CANCELLED, "cancelled")
        throw OnlineException(-207, I18n.str(R.string.online_error_quota))
    }

    private fun extractAudioUrl(payload: String): String? {
        val array = runCatching { JSONArray(payload) }.getOrNull() ?: return null
        for (i in 0 until array.length()) {
            val item = array.opt(i)
            val url = when (item) {
                is JSONObject -> item.optString("url").ifBlank {
                    item.optString("path").takeIf { it.isNotBlank() }
                        ?.let { "https://${hostFromPayload()}/gradio_api/file=$it" }
                }
                is String -> item.takeIf { it.startsWith("http") }
                else -> null
            }
            if (!url.isNullOrBlank()) return url
        }
        return null
    }

    @Volatile private var lastHost: String = DEFAULT_HOST
    private fun hostFromPayload(): String = lastHost

    private fun download(token: String, url: String, outputFile: File) {
        val conn = open(url, token)
        val code = conn.responseCode
        if (code !in 200..299) {
            throw OnlineException(-208, I18n.str(R.string.online_error_http, code, url.take(120)))
        }
        outputFile.parentFile?.mkdirs()
        conn.inputStream.use { input ->
            outputFile.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
        }
    }
}
