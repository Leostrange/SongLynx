package app.songpress.android.service

import app.songpress.android.I18n
import app.songpress.android.R

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.songpress.android.MainActivity
import app.songpress.android.NativeStages
import app.songpress.android.data.Track
import app.songpress.android.data.ModelCatalog
import app.songpress.android.data.ModelKind
import app.songpress.android.data.ModelManager
import app.songpress.android.data.TrackLibrary
import app.songpress.android.engine.GenState
import app.songpress.android.engine.GenerationRequest
import app.songpress.android.engine.LoopEngine
import app.songpress.android.data.LoopDetails
import java.io.File
import app.songpress.android.engine.GenerationState
import app.songpress.android.engine.NativeEngine
import app.songpress.android.engine.OnlineEngine
import app.songpress.android.engine.VegaCoverPrompt
import app.songpress.android.engine.VegaEngine
import app.songpress.android.engine.WavPostProcess
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service генерации (реестр D1–D4, 0.2.2):
 * - работа живёт в scope сервиса, не в Activity/Compose: сворачивание и
 *   блокировка экрана её не отменяют;
 * - startForeground (mediaProcessing) до тяжёлой работы, PARTIAL_WAKE_LOCK
 *   на всю генерацию, release в finally;
 * - повторный старт при идущей генерации игнорируется (раньше второй старт
 *   получал «занято» и своим stopSelf снимал FGS первой генерации);
 * - отмена из уведомления/UI только ставит native-флаг и ждёт завершения
 *   корутины (раньше stopForeground/stopSelf вызывались сразу, процесс
 *   оставался без FGS и wake lock при ещё живом нативном потоке);
 * - тикер раз в секунду обновляет прошедшее время в уведомлении и кнопке
 *   (D3), стадии совпадают, т.к. источник один;
 * - всё пишется в файловый лог (D4, см. GenLog).
 */
class GenerationService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile private var job: Job? = null
    @Volatile private var ticker: Job? = null
    @Volatile private var currentTitle: String = ""
    @Volatile private var currentStage: String = I18n.str(R.string.s060)
    @Volatile private var currentFraction: Float = 0f
    @Volatile private var startedAtMs: Long = 0L
    @Volatile private var stageStartedAtMs: Long = 0L
    @Volatile private var cancelling: Boolean = false
    @Volatile private var canCancel = true
    /** Текущая работа — тест Vulkan, а не генерация трека (0.2.8). */
    @Volatile private var jobIsVulkanTest: Boolean = false
    /** VAE chunk текущей генерации — для лога памяти вокруг VAE. */
    @Volatile private var currentVaeChunk: Int = NativeEngine.VAE_CHUNK
    /** Длительности завершённых шагов DiT текущей работы, секунды (0.2.8). */
    private val stepDurationsSec = mutableListOf<Double>()
    /** Пик памяти на стадии VAE по секундному тикеру (0.2.8). */
    @Volatile private var inVaeStage: Boolean = false
    @Volatile private var vaePeakNativeHeapMb: Long = 0L
    @Volatile private var vaePeakPssMb: Long = 0L
    /** Оценка остатка по измеренным шагам/частям (0.2.7, см. EtaEstimator). */
    private val etaEstimator = EtaEstimator()
    /**
     * Текст финального уведомления (0.2.9). Раньше финал постился вторым ID,
     * а прогресс-уведомление с кнопкой «Отмена» оставалось висеть после
     * detach foreground — на устройстве было два уведомления SongPress,
     * в готовом висела «Отмена». Теперь финал постится в finally после
     * STOP_FOREGROUND_REMOVE тем же ID: одно уведомление, без «Отмены».
     */
    @Volatile private var pendingFinalText: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            if (job?.isActive == true) {
                if (!canCancel) return START_NOT_STICKY
                cancelling = true
                if (jobIsVulkanTest) VulkanTest.requestCancel()
                GenLog.log(this, I18n.str(R.string.s061))
                NativeEngine.cancel()
                OnlineEngine.cancel()
                VegaEngine.shared.cancel()
                updateProgress(I18n.str(R.string.s062), currentFraction, force = true)
            } else {
                GenLog.log(this, I18n.str(R.string.s063))
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            return START_NOT_STICKY
        }

        if (job?.isActive == true) {
            // Не трогаем идущую генерацию: её FGS/wake lock должны жить.
            GenLog.log(this, I18n.str(R.string.s064))
            return START_NOT_STICKY
        }

        // Маркеры прошлого процесса (0.2.8): упавший тест Vulkan и смерть
        // на VAE с chunk 512 должны примениться до любой новой работы.
        VulkanTest.reconcileOnAppStart(this)
        if (NativeEngine.reconcileVaeCrashMarker(this)) {
            GenLog.log(
                this,
                I18n.str(R.string.s045, NativeEngine.VAE_CHUNK, NativeEngine.VAE_CHUNK_FALLBACK),
            )
        }

        if (intent?.action == ACTION_VULKAN_TEST) {
            return startVulkanTestJob(intent)
        }

        if (VulkanTest.isRunning()) {
            // Тест занимает движок (native-занятость дала бы ошибку -109 и
            // пустой файл трека); честно отказываем до создания трека.
            GenLog.log(this, I18n.str(R.string.s065))
            createChannel()
            currentTitle = I18n.str(R.string.s066)
            currentStage = I18n.str(R.string.s067)
            currentFraction = 0f
            startedAtMs = SystemClock.elapsedRealtime()
            stageStartedAtMs = startedAtMs
            runCatching { startForegroundCompat(buildNotification()) }
            GenerationState.state.value =
                GenState.Error(I18n.str(R.string.s068))
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val parsedRequest = requestFromIntent(intent) ?: run {
            GenLog.log(this, I18n.str(R.string.s069, intent, flags))
            stopSelf()
            return START_NOT_STICKY
        }

        // Автооткат Vulkan (0.2.8): если тест на этом устройстве упал,
        // обычная генерация на Vulkan не запускается, что бы ни стояло в
        // форме UI, — принудительно CPU до успешного перетеста. Vulkan
        // при этом никогда не становится бэкендом по умолчанию.
        val request = if (parsedRequest.online) {
            parsedRequest.copy(backend = "online", packId = if (OnlineEngine.isOnlinePack(parsedRequest.packId)) parsedRequest.packId else OnlineEngine.PACK_ID)
        } else if (
            parsedRequest.backend == "vulkan" &&
            VulkanTest.status(this).state == VulkanTestState.FAILED
        ) {
            GenLog.log(
                this,
                I18n.str(R.string.s070),
            )
            VulkanTest.forceCpuBackend(this, I18n.str(R.string.s071))
            parsedRequest.copy(backend = "cpu")
        } else {
            parsedRequest
        }.let { req ->
            // Magenta — только инструментал, что бы ни стояло в форме.
            if (!req.online && ModelCatalog.pack(req.packId).kind == ModelKind.MAGENTA) {
                req.copy(instrumental = true, lyrics = "", backend = "cpu")
            } else {
                req
            }
        }
        currentVaeChunk = request.vaeChunk ?: NativeEngine.effectiveVaeChunk(this)
        jobIsVulkanTest = false
        canCancel = request.online ||
            ModelCatalog.pack(request.packId).kind != ModelKind.MAGENTA ||
            app.songpress.android.engine.MagentaNativeEngine.prepareCancellation()
        pendingFinalText = null
        stepDurationsSec.clear()
        inVaeStage = false
        vaePeakNativeHeapMb = 0L
        vaePeakPssMb = 0L

        createChannel()
        currentTitle = request.title
        currentStage = I18n.str(R.string.s060)
        currentFraction = 0f
        cancelling = false
        etaEstimator.reset()
        startedAtMs = SystemClock.elapsedRealtime()
        stageStartedAtMs = startedAtMs

        val pm = getSystemService(PowerManager::class.java)
        val ignoringBattery = pm?.isIgnoringBatteryOptimizations(packageName) == true
        val notifGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        GenLog.log(
            this,
            I18n.str(R.string.s072, request.packId, request.backend, request.durationSec, request.bpm, request.key, request.inferenceSteps, request.instrumental, request.style.length, request.lyrics.length, currentVaeChunk, NativeEngine.VAE_OVERLAP, NativeEngine.isVaeChunkFallbackActive(this), request.durationSec * 25, ignoringBattery, notifGranted) +
                NativeEngine.affinityInfo(),
        )
        GenLog.logMemory(this, I18n.str(R.string.s073))

        try {
            startForegroundCompat(buildNotification())
            GenLog.log(this, I18n.str(R.string.s074))
        } catch (e: Exception) {
            // Честно падаем, а не «работаем» в фоне без FGS, где HyperOS убьёт.
            GenLog.log(this, I18n.str(R.string.s075, e.javaClass.simpleName, e.message))
            GenerationState.state.value =
                GenState.Error(I18n.str(R.string.s076, e.message))
            stopSelf()
            return START_NOT_STICKY
        }
        acquireWakeLock()
        publishState(initial = true)
        startTicker()

        job = scope.launch {
            Process.setThreadPriority(Process.THREAD_PRIORITY_FOREGROUND)
            val finalFile = TrackLibrary.newTrackFile(this@GenerationService, request.title, if (request.online) "mp3" else "wav")
            val pending = TrackLibrary.pendingTrackFile(finalFile)
            val loopSpec = if (request.loopBars != 0) LoopEngine.Spec(request.loopBars, request.bpm, request.key, request.loopCrossfadeMs) else null
            val outputFile = if (loopSpec != null) File(cacheDir, pending.name + ".raw.wav") else pending
            var generationSucceeded = false
            val offlineFormat = if (request.online) "wav" else app.songpress.android.engine.LocalAudioFormat.get(this@GenerationService)
            var encodedPending: File? = null
            try {
                // Journal metadata before native writes. If the process dies after a complete
                // WAV was written, startup can recover the title, prompt, seed and model.
                if (loopSpec == null && !request.online) TrackLibrary.saveMetadata(Track(
                    id = finalFile.name, title = request.title, file = finalFile,
                    style = request.style, lyrics = request.lyrics, seed = request.seed,
                    packId = request.packId, bpm = request.bpm, musicalKey = request.key,
                    createdAt = System.currentTimeMillis(), inferenceSteps = request.inferenceSteps,
                    backend = request.backend, language = request.language,
                    instrumental = request.instrumental, requestedDurationSec = request.durationSec,
                ))
                val result = try {
                    if (request.online) {
                        OnlineEngine.generate(this@GenerationService, request, outputFile) { stage, fraction ->
                            updateProgress(stage, fraction)
                        }
                    } else {
                        val engineRequest = if (loopSpec != null) request.copy(instrumental = true, lyrics = "",
                            style = "${request.style} | instrumental loop, ${loopSpec.bpm} BPM, ${loopSpec.key}, steady 4/4, no intro or outro, repeating groove") else request
                        NativeEngine.generate(this@GenerationService, engineRequest, outputFile) { stage, fraction ->
                            updateProgress(stage, fraction)
                        }
                    }
                } catch (e: Exception) {
                    GenLog.log(
                        this@GenerationService,
                        I18n.str(R.string.s077, elapsedSec(), e.javaClass.simpleName, e.message),
                    )
                    finishState(GenState.Error(I18n.str(R.string.s078, e.message ?: e.javaClass.simpleName)))
                    pendingFinalText = I18n.str(R.string.s085, request.title)
                    null
                }

                if (result != null) {
                    GenLog.log(
                        this@GenerationService,
                        I18n.str(R.string.s079, elapsedSec(), result.success, result.errorCode, result.message, request.backend, result.actualBackend, result.vaeChunkUsed, result.vaeRetriedWithFallback, NativeEngine.isVaeChunkFallbackActive(this@GenerationService)),
                    )
                    GenLog.logMemory(this@GenerationService, I18n.str(R.string.s080))
                    if (vaePeakNativeHeapMb > 0 || vaePeakPssMb > 0) {
                        GenLog.log(
                            this@GenerationService,
                            I18n.str(R.string.s081, currentVaeChunk, vaePeakNativeHeapMb, vaePeakPssMb),
                        )
                    }
                    // Замер шага DiT по реальному бэкенду (0.2.8): только
                    // завершённые шаги; не было шагов — замера нет, не выдумываем.
                    if (stepDurationsSec.isNotEmpty()) {
                        BackendStepTimings.record(
                            this@GenerationService,
                            result.actualBackend,
                            stepDurationsSec.average(),
                            request.durationSec,
                        )
                    }
                    if (cancelling) {
                        finishState(GenState.Error(I18n.str(R.string.native_error_cancelled)))
                        pendingFinalText = I18n.str(R.string.native_error_cancelled)
                    } else if (result.success && result.outputFile != null) {
                        val verifiedDuration = if (request.online) {
                            TrackLibrary.audioDurationSec(result.outputFile)
                                ?: error("Online engine returned unreadable audio")
                        } else {
                            TrackLibrary.completeWavDuration(result.outputFile)
                                ?: error("Native engine returned an incomplete WAV")
                        }
                        generationSucceeded = false
                        val loopResult = loopSpec?.let { spec ->
                            LoopEngine.render(result.outputFile, pending, spec, requestedStart = 240.0 / spec.bpm) {
                                if (cancelling) error(I18n.str(R.string.native_error_cancelled))
                                updateProgress(I18n.str(R.string.loop_processing), it.toFloat())
                            }
                        }
                        val post = if (request.online || loopSpec != null) null else WavPostProcess.process(result.outputFile)
                        val actualSec = loopResult?.let { it.frames.toDouble()/it.rate } ?: post?.finalSec ?: verifiedDuration
                        val trimmedFromSec =
                            if (post != null && post.removedSec >= WavPostProcess.MIN_TRIM_SEC) {
                                post.originalSec
                            } else {
                                0.0
                            }
                        val sourceWav = if (loopResult != null) pending else result.outputFile
                        var formatFallback = false
                        var publishedAudio = sourceWav
                        var publishedFile = if (request.online && request.packId != OnlineEngine.PACK_ID) {
                            val ext = TrackLibrary.detectAudioExtension(result.outputFile)
                                ?: error("Unsupported audio format from ModelScope")
                            File(finalFile.parentFile, finalFile.nameWithoutExtension + "." + ext)
                        } else finalFile
                        if (!request.online && offlineFormat != "wav") {
                            val compressedFinal = File(finalFile.parentFile, finalFile.nameWithoutExtension + "." + offlineFormat)
                            val compressedPending = TrackLibrary.pendingTrackFile(compressedFinal)
                            encodedPending = compressedPending
                            try {
                                updateProgress(I18n.str(R.string.offline_format_encoding), 0.96f)
                                app.songpress.android.engine.LocalAudioFormat.encode(sourceWav, compressedPending, offlineFormat) { cancelling }
                                check(compressedPending.length() > 10_000) { "Encoded audio is too small to publish" }
                                check(TrackLibrary.detectAudioExtension(compressedPending) == offlineFormat) { "Incorrect encoded format" }
                                check(TrackLibrary.audioDurationSec(compressedPending) != null) { "Encoded audio is unreadable" }
                                publishedAudio = compressedPending
                                publishedFile = compressedFinal
                            } catch (e: Exception) {
                                compressedPending.delete()
                                if (cancelling) throw e
                                formatFallback = true
                                GenLog.log(this@GenerationService, "Audio encoding failed: ${e.javaClass.simpleName}")
                            } catch (e: LinkageError) {
                                compressedPending.delete()
                                formatFallback = true
                                GenLog.log(this@GenerationService, "Audio encoder unavailable")
                            }
                        }
                        val committedTrack = Track(
                            id = publishedFile.name,
                            title = request.title,
                            file = publishedFile,
                            style = request.style,
                            lyrics = request.lyrics,
                            seed = if (request.packId == app.songpress.android.engine.ModelScopeEngine.PACK_ID) -1 else request.seed,
                            durationSec = actualSec,
                            trimmedFromSec = trimmedFromSec,
                            packId = request.packId,
                            bpm = if (request.packId == app.songpress.android.engine.ModelScopeEngine.PACK_ID) 0 else request.bpm,
                            musicalKey = if (request.packId == app.songpress.android.engine.ModelScopeEngine.PACK_ID) "" else request.key,
                            createdAt = System.currentTimeMillis(),
                            inferenceSteps = if (request.packId == app.songpress.android.engine.ModelScopeEngine.PACK_ID) 0 else request.inferenceSteps,
                            backend = result.actualBackend,
                            generationSec = elapsedSec().toLong(),
                            language = request.language,
                            instrumental = request.instrumental,
                            requestedDurationSec = request.durationSec,
                            loop = loopResult?.let { LoopDetails(request.loopBars, it.crossfadeMs, it.startSec) },
                        )
                        if (request.online || publishedAudio != sourceWav) {
                            TrackLibrary.commitPendingAudio(publishedAudio, committedTrack)
                        } else {
                            TrackLibrary.commitPendingTrack(sourceWav, committedTrack)
                        }
                        generationSucceeded = true
                        if (publishedFile != finalFile) {
                            if (!request.online) sourceWav.delete()
                            File(finalFile.parentFile, finalFile.name + ".json").delete()
                        }
                        GenLog.log(this@GenerationService, "Track committed: ${publishedFile.name}, ${publishedFile.length()} bytes")
                        var note = if (loopResult != null) {
                            I18n.str(R.string.loop_done, request.loopBars, request.bpm)
                        } else if (request.online) {
                            result.message
                        } else if (trimmedFromSec > 0.0) {
                            I18n.str(R.string.s082, formatSec(trimmedFromSec), formatSec(actualSec))
                        } else {
                            I18n.str(R.string.s026)
                        }
                        if (formatFallback) note += I18n.str(R.string.offline_format_fallback_note)
                        if (result.vaeRetriedWithFallback) {
                            note += I18n.str(R.string.s083, NativeEngine.VAE_CHUNK_FALLBACK)
                        }
                        if (post != null && post.limiterGain < 1.0) {
                            GenLog.log(
                                this@GenerationService,
                                I18n.str(
                                    R.string.log_peak_limited,
                                    formatSec(post.peakBeforeDb),
                                    formatSec(post.limiterGain),
                                ),
                            )
                            note += I18n.str(R.string.note_peak_limited)
                        }
                        // Обложка Vega (0.3.7): строго после аудио и коммита
                        // трека, в той же работе сервиса (FGS/wake lock живут).
                        // Ошибка обложки трек не роняет и фейком не маскируется:
                        // честный текст в note и в лог, cover.png просто нет.
                        val coverNote = generateCoverIfEnabled(request, committedTrack)
                        if (coverNote != null) note += coverNote
                        finishState(GenState.Done(request.title, note))
                        pendingFinalText = I18n.str(R.string.s084, request.title)
                    } else {
                        outputFile.delete()
                        finishState(GenState.Error(result.message))
                        pendingFinalText = I18n.str(R.string.s085, request.title)
                    }
                }
            } catch (e: Exception) {
                GenLog.log(this@GenerationService, "Track processing failed: ${e.message}")
                finishState(GenState.Error(I18n.str(R.string.s078, e.message ?: e.javaClass.simpleName)))
                pendingFinalText = I18n.str(R.string.s085, request.title)
            } finally {
                if (loopSpec != null) outputFile.delete()
                encodedPending?.delete()
                if (!generationSucceeded) TrackLibrary.discardUnfinished(finalFile)
                ticker?.cancel()
                ticker = null
                GenLog.log(
                    this@GenerationService,
                    I18n.str(R.string.s086, elapsedSec(), cancelling, wakeLock?.isHeld),
                )
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                pendingFinalText?.let { notifyFinal(it) }
                pendingFinalText = null
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    /**
     * Обложка трека моделью Segmind Vega, если модель скачана и включена
     * тумблером в Настройки → Модели. Возвращает добавку к note Done:
     * null — обложка не запрашивалась (модели нет/выключена) или готова;
     * текст — честная ошибка. Промпт — из стиля и названия, seed трека.
     * Пишет во временный .part и переименовывает в <трек>.cover.png
     * только при успехе; имя файла фиксируется в метаданных трека.
     */
    private fun generateCoverIfEnabled(request: GenerationRequest, track: Track): String? {
        if (cancelling) return null
        if (!VegaEngine.isEnabled(this)) {
            GenLog.log(this, "Vega cover: disabled in settings, skipped")
            return null
        }
        val modelManager = ModelManager(this)
        if (!modelManager.isPackDownloaded(ModelCatalog.vegaPack)) {
            GenLog.log(this, "Vega cover: model not downloaded, skipped")
            return null
        }
        val coverFile = TrackLibrary.coverFileFor(track.file)
        val partFile = java.io.File(coverFile.parentFile, coverFile.name + ".part")
        return try {
            val modelFile = modelManager.fileFor(ModelCatalog.vegaPack.dit)
            updateProgress(I18n.str(R.string.vega_stage), 0.97f, force = true)
            val prompt = VegaCoverPrompt.build(request.title, request.style)
            GenLog.log(this, "Vega cover: prompt=$prompt seed=${request.seed}")
            val coverStartedMs = SystemClock.elapsedRealtime()
            val result = VegaEngine.shared.generateCover(
                modelFile = modelFile,
                prompt = prompt,
                seed = request.seed,
                outPngFile = partFile,
            ) { step, totalSteps ->
                val fraction = if (totalSteps > 0) {
                    0.97f + 0.03f * (step.toFloat() / totalSteps).coerceIn(0f, 1f)
                } else {
                    0.97f
                }
                updateProgress(I18n.str(R.string.vega_stage), fraction, force = true)
            }
            if (result.success) {
                coverFile.delete()
                check(partFile.renameTo(coverFile)) { "Cannot publish cover: ${coverFile.absolutePath}" }
                TrackLibrary.saveMetadata(track.copy(coverFileName = coverFile.name))
                GenLog.log(
                    this,
                    "Vega cover: saved ${coverFile.name}, ${coverFile.length()} bytes, " +
                        "elapsedSec=${(SystemClock.elapsedRealtime() - coverStartedMs) / 1000}",
                )
                null
            } else {
                partFile.delete()
                val message = result.errorMessage ?: I18n.str(R.string.vega_native_error, result.errorCode)
                GenLog.log(this, "Vega cover failed (${result.errorCode}): $message")
                I18n.str(R.string.vega_failed_note, message)
            }
        } catch (e: Exception) {
            partFile.delete()
            val message = e.message ?: e.javaClass.simpleName
            GenLog.log(this, "Vega cover failed: $message")
            I18n.str(R.string.vega_failed_note, message)
        }
    }

    /**
     * Тест Vulkan как работа сервиса (0.2.8): тот же foreground + wake lock,
     * что у генерации, но трек в Collection не создаётся — тело теста и все
     * вердикты в [VulkanTest.runBlocking]. Прогресс идёт в то же уведомление
     * и GenState.Running (кнопка генерации честно занята), по завершении —
     * GenState.Idle, а не Done: трека нет.
     */
    private fun startVulkanTestJob(intent: Intent): Int {
        val packId = intent.getStringExtra(EXTRA_PACK) ?: "turbo-2b-q4"
        createChannel()
        currentTitle = I18n.str(R.string.s066)
        currentStage = I18n.str(R.string.s087)
        currentFraction = 0f
        cancelling = false
        jobIsVulkanTest = true
        canCancel = true
        pendingFinalText = null
        currentVaeChunk = NativeEngine.VAE_CHUNK_FALLBACK
        stepDurationsSec.clear()
        inVaeStage = false
        vaePeakNativeHeapMb = 0L
        vaePeakPssMb = 0L
        etaEstimator.reset()
        startedAtMs = SystemClock.elapsedRealtime()
        stageStartedAtMs = startedAtMs
        GenLog.log(this, I18n.str(R.string.s088, packId))
        try {
            startForegroundCompat(buildNotification())
        } catch (e: Exception) {
            GenLog.log(
                this,
                I18n.str(R.string.s089, e.javaClass.simpleName, e.message),
            )
            jobIsVulkanTest = false
            stopSelf()
            return START_NOT_STICKY
        }
        acquireWakeLock()
        publishState(initial = true)
        startTicker()
        job = scope.launch {
            Process.setThreadPriority(Process.THREAD_PRIORITY_FOREGROUND)
            try {
                val status = VulkanTest.runBlocking(this@GenerationService, packId) { stage, fraction ->
                    updateProgress(stage, fraction)
                }
                GenLog.log(
                    this@GenerationService,
                    I18n.str(R.string.s090, status.state, status.message),
                )
                finishState(GenState.Idle)
                pendingFinalText = status.message
            } catch (e: Exception) {
                GenLog.log(
                    this@GenerationService,
                    I18n.str(R.string.s091, e.javaClass.simpleName, e.message),
                )
                finishState(GenState.Idle)
            } finally {
                ticker?.cancel()
                ticker = null
                jobIsVulkanTest = false
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                pendingFinalText?.let { notifyFinal(it) }
                pendingFinalText = null
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Свайп из недавних не должен останавливать генерацию: FGS живёт дальше.
        GenLog.log(this, I18n.str(R.string.s092))
        super.onTaskRemoved(rootIntent)
    }

    /** Android 15: таймаут FGS mediaProcessing (6 ч/сутки) — честно останавливаемся. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        GenLog.log(this, I18n.str(R.string.s093, startId, fgsType))
        if (jobIsVulkanTest) VulkanTest.requestCancel()
        NativeEngine.cancel()
        GenerationState.state.value =
            GenState.Error(I18n.str(R.string.s094))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    override fun onDestroy() {
        if (job?.isActive == true) {
            GenLog.log(
                this,
                I18n.str(R.string.s095, elapsedSec(), currentStage),
            )
        }
        ticker?.cancel()
        scope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    private fun elapsedSec(): Int =
        ((SystemClock.elapsedRealtime() - startedAtMs) / 1000).toInt().coerceAtLeast(0)

    private fun stageElapsedSec(): Int =
        ((SystemClock.elapsedRealtime() - stageStartedAtMs) / 1000).toInt().coerceAtLeast(0)

    private fun updateProgress(stage: String, fraction: Float, force: Boolean = false) {
        if (!force && cancelling) return
        if (stage != currentStage) {
            val prevStage = currentStage
            val prevDurationSec =
                (SystemClock.elapsedRealtime() - stageStartedAtMs) / 1000.0
            GenLog.log(
                this,
                I18n.str(R.string.s096, stage, elapsedSec(), prevStage, stageElapsedSec(), fraction),
            )
            // Замер шага DiT (0.2.8): завершённый шаг = переход от
            // «Шаг N из M» к следующей стадии.
            if (prevStage.startsWith(NativeStages.STEP_PREFIX) && prevDurationSec > 0) {
                stepDurationsSec += prevDurationSec
            }
            // Память вокруг VAE (0.2.8): до первой части и после последней,
            // пик между ними снимает тикер.
            val wasVae = prevStage.startsWith(NativeStages.VAE_PREFIX)
            val isVae = stage.startsWith(NativeStages.VAE_PREFIX)
            if (isVae && !wasVae && !inVaeStage) {
                inVaeStage = true
                vaePeakNativeHeapMb = 0L
                vaePeakPssMb = 0L
                GenLog.logMemory(this, I18n.str(R.string.s098, currentVaeChunk))
            } else if (wasVae && !isVae && inVaeStage) {
                inVaeStage = false
                val after = GenLog.logMemory(this, I18n.str(R.string.s099, currentVaeChunk))
                GenLog.log(
                    this,
                    I18n.str(R.string.s100, currentVaeChunk, maxOf(vaePeakNativeHeapMb, after.nativeHeapMb), maxOf(vaePeakPssMb, after.pssMb)),
                )
            }
            currentStage = stage
            stageStartedAtMs = SystemClock.elapsedRealtime()
            etaEstimator.onStage(stage, elapsedSec())
        }
        currentFraction = fraction
        publishState()
        notifyProgress()
    }

    @Synchronized
    private fun finishState(state: GenState) {
        ticker?.cancel()
        GenerationState.state.value = state
    }

    @Synchronized
    private fun publishState(initial: Boolean = false) {
        if (!initial && GenerationState.state.value !is GenState.Running) return
        GenerationState.state.value = GenState.Running(
            stage = currentStage,
            fraction = currentFraction,
            title = currentTitle,
            elapsedSec = elapsedSec(),
            stageElapsedSec = stageElapsedSec(),
            canCancel = canCancel,
            etaSec = etaEstimator.etaSec(currentStage, elapsedSec()),
        )
    }

    private fun notifyProgress() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    /** D3: раз в секунду — прошедшее время, чтобы было видно, что процесс жив. */
    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive && job?.isActive != false) {
                delay(1000)
                if (job?.isActive != true) break
                if (inVaeStage) {
                    // Пик памяти VAE (0.2.8): секундный сэмпл на стадии.
                    val snap = GenLog.memorySnapshot(this@GenerationService)
                    if (snap.nativeHeapMb > vaePeakNativeHeapMb) {
                        vaePeakNativeHeapMb = snap.nativeHeapMb
                    }
                    if (snap.pssMb > vaePeakPssMb) vaePeakPssMb = snap.pssMb
                }
                publishState()
                notifyProgress()
            }
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        // Повторный create с тем же ID обновляет имя канала (язык UI).
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                I18n.str(R.string.s101),
                NotificationManager.IMPORTANCE_LOW,
            )
        )
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val cancelIntent = PendingIntent.getService(
            this, 1,
            Intent(this, GenerationService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val eta = etaEstimator.etaSec(currentStage, elapsedSec())
        val etaText = if (eta != null) {
            I18n.str(R.string.s102, EtaEstimator.formatEta(eta))
        } else {
            I18n.str(R.string.s103)
        }
        val text = I18n.str(R.string.s104, I18n.localizeStage(currentStage), formatClock(stageElapsedSec()), formatClock(elapsedSec()), etaText)
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("SongLynx: $currentTitle")
            .setContentText(text)
            .setProgress(
                100,
                (currentFraction * 100).toInt().coerceIn(0, 100),
                currentFraction <= 0f,
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openIntent)
        if (canCancel) builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, I18n.str(R.string.s105), cancelIntent)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Уведомление сразу, без системной задержки показа FGS.
            builder.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        }
        return builder.build()
    }

    private fun notifyFinal(text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("SongLynx")
            .setContentText(text)
            .setOngoing(false)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        // Тот же ID, что у прогресса: финальное уведомление заменяет его,
        // дублей и устаревшей «Отмены» не остаётся (0.2.9).
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SongPress:Generation")
            .apply {
                setReferenceCounted(false)
                // Длинная генерация (180 с аудио) может идти дольше часа на CPU.
                acquire(3 * 60 * 60 * 1000L)
            }
        GenLog.log(this, I18n.str(R.string.s106, wakeLock?.isHeld))
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun requestFromIntent(intent: Intent?): GenerationRequest? {
        intent ?: return null
        if (!intent.hasExtra(EXTRA_TITLE)) return null
        return GenerationRequest(
            title = intent.getStringExtra(EXTRA_TITLE) ?: I18n.str(R.string.s107),
            style = intent.getStringExtra(EXTRA_STYLE) ?: "",
            lyrics = intent.getStringExtra(EXTRA_LYRICS) ?: "",
            language = intent.getStringExtra(EXTRA_LANGUAGE) ?: "ru",
            instrumental = intent.getBooleanExtra(EXTRA_INSTRUMENTAL, false),
            durationSec = intent.getIntExtra(EXTRA_DURATION, 60),
            bpm = intent.getIntExtra(EXTRA_BPM, 120),
            key = intent.getStringExtra(EXTRA_KEY) ?: "C major",
            seed = intent.getLongExtra(EXTRA_SEED, -1L),
            packId = intent.getStringExtra(EXTRA_PACK) ?: "turbo-2b-q4",
            backend = intent.getStringExtra(EXTRA_BACKEND) ?: "cpu",
            inferenceSteps = intent.getIntExtra(EXTRA_STEPS, 8).takeIf { it in listOf(4,6,8) } ?: 8,
            online = intent.getBooleanExtra(EXTRA_ONLINE, false),
            loopBars = intent.getIntExtra(EXTRA_LOOP_BARS,0),
            loopCrossfadeMs = intent.getIntExtra(EXTRA_LOOP_FADE,100),
        )
    }

    private fun formatSec(sec: Double): String =
        String.format(Locale.US, "%.1f", sec)

    companion object {
        private const val CHANNEL_ID = "generation"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_CANCEL = "app.songpress.android.action.CANCEL_GENERATION"
        const val ACTION_VULKAN_TEST = "app.songpress.android.action.VULKAN_TEST"

        private const val EXTRA_TITLE = "title"
        private const val EXTRA_STYLE = "style"
        private const val EXTRA_LYRICS = "lyrics"
        private const val EXTRA_LANGUAGE = "language"
        private const val EXTRA_INSTRUMENTAL = "instrumental"
        private const val EXTRA_DURATION = "durationSec"
        private const val EXTRA_BPM = "bpm"
        private const val EXTRA_KEY = "key"
        private const val EXTRA_SEED = "seed"
        private const val EXTRA_PACK = "packId"
        private const val EXTRA_BACKEND = "backend"
        private const val EXTRA_STEPS = "inferenceSteps"
        private const val EXTRA_ONLINE = "online"
        private const val EXTRA_LOOP_BARS = "loopBars"
        private const val EXTRA_LOOP_FADE = "loopCrossfadeMs"

        fun formatClock(totalSec: Int): String {
            val h = totalSec / 3600
            val m = (totalSec % 3600) / 60
            val s = totalSec % 60
            // После часа — ч:мм:сс, чтобы 134:44 не читалось как мм:сс.
            return if (h > 0) {
                String.format(Locale.US, "%d:%02d:%02d", h, m, s)
            } else {
                String.format(Locale.US, "%d:%02d", m, s)
            }
        }

        fun start(context: Context, request: GenerationRequest) {
            val intent = Intent(context, GenerationService::class.java).apply {
                putExtra(EXTRA_TITLE, request.title)
                putExtra(EXTRA_STYLE, request.style)
                putExtra(EXTRA_LYRICS, request.lyrics)
                putExtra(EXTRA_LANGUAGE, request.language)
                putExtra(EXTRA_INSTRUMENTAL, request.instrumental)
                putExtra(EXTRA_DURATION, request.durationSec)
                putExtra(EXTRA_BPM, request.bpm)
                putExtra(EXTRA_KEY, request.key)
                putExtra(EXTRA_SEED, request.seed)
                putExtra(EXTRA_PACK, request.packId)
                putExtra(EXTRA_BACKEND, request.backend)
                putExtra(EXTRA_STEPS, request.inferenceSteps)
                putExtra(EXTRA_ONLINE, request.online)
                putExtra(EXTRA_LOOP_BARS, request.loopBars)
                putExtra(EXTRA_LOOP_FADE, request.loopCrossfadeMs)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, GenerationService::class.java)
                .setAction(ACTION_CANCEL)
            context.startService(intent)
        }

        /** Тест Vulkan в том же foreground-сервисе; UI ходит через VulkanTest.start. */
        fun startVulkanTest(context: Context, packId: String) {
            val intent = Intent(context, GenerationService::class.java)
                .setAction(ACTION_VULKAN_TEST)
                .putExtra(EXTRA_PACK, packId)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
