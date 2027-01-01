package app.songpress.android.ui

import app.songpress.android.I18n
import app.songpress.android.R

import android.content.Intent
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.core.app.NotificationCompat
import androidx.activity.compose.BackHandler
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.core.view.WindowCompat
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import app.songpress.android.data.DeviceInfo
import app.songpress.android.data.DownloadProgress
import app.songpress.android.data.ModelCatalog
import app.songpress.android.data.ModelKind
import app.songpress.android.data.ModelManager
import app.songpress.android.data.ModelPack
import app.songpress.android.data.Track
import app.songpress.android.data.TrackExport
import app.songpress.android.data.TrackLibrary
import app.songpress.android.data.formatBytes
import app.songpress.android.engine.GenState
import app.songpress.android.engine.LlamaEngine
import app.songpress.android.engine.LlamaPrompts
import app.songpress.android.engine.GenerationRequest
import app.songpress.android.engine.LoopEngine
import app.songpress.android.engine.GenerationState
import app.songpress.android.service.CrashLog
import app.songpress.android.service.EtaEstimator
import app.songpress.android.service.GenerationService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.random.Random
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

private enum class Tab { STUDIO, COLLECTION, LEARN, SETTINGS }

private val LANGUAGES = listOf(
    "ru" to "Русский",
    "en" to "English",
    "zh" to "中文",
    "ja" to "日本語",
    "ko" to "한국어",
    "es" to "Español",
    "de" to "Deutsch",
    "fr" to "Français",
    "pt" to "Português",
    "it" to "Italiano",
)

private val KEYS = listOf(
    "C major", "G major", "D major", "A major", "E major", "F major",
    "Bb major", "Eb major", "A minor", "E minor", "B minor", "D minor",
    "G minor", "C minor", "F minor",
    "B major", "F# major", "Db major", "Ab major",
    "C# minor", "F# minor", "G# minor", "Bb minor", "Eb minor",
)

// Движок допускает до 600 с (MAX_LATENT_FRAMES=15000 при 25 fps);
// лимит 180 был только UI. Длинные треки — с честным предупреждением ниже.
private val DURATIONS = listOf(15, 20, 30, 45, 60, 90, 120, 180, 240, 300, 360, 420, 480, 540, 600)

private fun durationLabel(sec: Int): String =
    if (sec >= 240) I18n.str(R.string.s147, sec, sec / 60) else I18n.str(R.string.s148, sec)
private val TEMPOS = (40..180 step 4).toList()

/** Подсказка над селектором Tempo: что генерируют в этом темпе (0.3.0). */
internal fun bpmHint(bpm: Int): String = when {
    bpm < 60 -> I18n.str(R.string.s149, bpm)
    bpm < 80 -> I18n.str(R.string.s150, bpm)
    bpm < 100 -> I18n.str(R.string.s151, bpm)
    bpm < 120 -> I18n.str(R.string.s152, bpm)
    bpm < 130 -> I18n.str(R.string.s153, bpm)
    bpm < 150 -> I18n.str(R.string.s154, bpm)
    else -> I18n.str(R.string.s155, bpm)
}

/** Подсказка над селектором Key: характер тональности (0.3.0). */
internal fun keyHint(key: String): String = when (key) {
    "C major" -> I18n.str(R.string.s156)
    "G major" -> I18n.str(R.string.s157)
    "D major" -> I18n.str(R.string.s158)
    "A major" -> I18n.str(R.string.s159)
    "E major" -> I18n.str(R.string.s160)
    "F major" -> I18n.str(R.string.s161)
    "Bb major" -> I18n.str(R.string.s162)
    "Eb major" -> I18n.str(R.string.s163)
    "A minor" -> I18n.str(R.string.s164)
    "E minor" -> I18n.str(R.string.s165)
    "B minor" -> I18n.str(R.string.s166)
    "D minor" -> I18n.str(R.string.s167)
    "G minor" -> I18n.str(R.string.s168)
    "C minor" -> I18n.str(R.string.s169)
    "F minor" -> I18n.str(R.string.s170)
    else -> key
}

/** Подсказка над селектором Duration: строки текста и цена времени (0.3.0). */
internal fun durationHint(sec: Int): String {
    val lines = sec / 3
    val gen = when {
        sec <= 30 -> I18n.str(R.string.s171)
        sec <= 60 -> I18n.str(R.string.s172)
        sec <= 120 -> I18n.str(R.string.s173)
        sec <= 180 -> I18n.str(R.string.s174)
        else -> I18n.str(R.string.s175)
    }
    return I18n.str(R.string.s176, sec, lines, gen)
}


@Composable
fun SongPressApp() {
    // Тема (0.3.6): системная/тёмная/светлая из кастомизации; старый
    // bool darkTheme мигрирует внутри Customization.init.
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (Customization.themeMode) {
        Customization.THEME_DARK -> true
        Customization.THEME_LIGHT -> false
        else -> systemDark
    }

    val activity = LocalContext.current as? android.app.Activity
    SideEffect {
        activity?.window?.let { window ->
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    SongPressTheme(darkTheme = darkTheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            SongPressContent(
                darkTheme = darkTheme,
                onToggleTheme = {
                    // Переключатель в шапке — явный выбор тёмная/светлая;
                    // «системная» возвращается в кастомизации.
                    Customization.updateThemeMode(
                        if (darkTheme) Customization.THEME_LIGHT
                        else Customization.THEME_DARK,
                    )
                },
            )
        }
    }
}

@Composable
private fun SongPressContent(
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
) {
    val context = LocalContext.current
    val player = rememberPlayerController()
    val modelManager = remember { ModelManager(context) }
    val scope = rememberCoroutineScope()

    var tab by rememberSaveable { mutableStateOf(Tab.STUDIO) }
    var previousTab by rememberSaveable { mutableStateOf(Tab.STUDIO) }
    var settingsTarget by rememberSaveable { mutableStateOf<String?>(null) }
    val screenState = rememberSaveableStateHolder()
    fun navigate(next: Tab) {
        if (next != tab) {
            previousTab = tab
            tab = next
        }
    }
    var refreshKey by remember { mutableIntStateOf(0) }
    // Папка сохранения треков (0.2.9): подпись для кнопок плеера/Collection,
    // обновляется при выборе папки в настройках.
    var saveFolderLabel by remember {
        mutableStateOf(TrackExport.folderLabel(context))
    }
    var fullscreen by remember { mutableStateOf(false) }
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var libraryLoaded by remember { mutableStateOf(false) }
    BackHandler(enabled = fullscreen || tab != Tab.STUDIO) {
        if (fullscreen) fullscreen = false else {
            tab = if (tab == Tab.SETTINGS || tab == Tab.LEARN) previousTab.takeIf { it != tab && it != Tab.SETTINGS && it != Tab.LEARN } ?: Tab.STUDIO else Tab.STUDIO
        }
    }

    // Форма генерации (0.2.7): значения переживают сворачивание, пересоздание
    // Activity и убийство процесса — хранятся в SharedPreferences, а не только
    // в remember (раньше введённый текст стирался при сворачивании).
    val formPrefs = remember {
        context.getSharedPreferences("songpress_form", android.content.Context.MODE_PRIVATE)
    }
    var title by remember { mutableStateOf(formPrefs.getString("title", "") ?: "") }
    var presetName by remember { mutableStateOf(formPrefs.getString("presetName", null)) }
    var style by remember { mutableStateOf(formPrefs.getString("style", "") ?: "") }
    var lyrics by remember { mutableStateOf(formPrefs.getString("lyrics", "") ?: "") }
    var language by remember { mutableStateOf(formPrefs.getString("language", "ru") ?: "ru") }
    var instrumental by remember { mutableStateOf(formPrefs.getBoolean("instrumental", false)) }
    var loopBars by remember { mutableIntStateOf(formPrefs.getInt("loopBars", 0).takeIf { it == 0 || it in LoopEngine.barsOptions } ?: 0) }
    var loopFade by remember { mutableIntStateOf(formPrefs.getInt("loopFade", 100).coerceIn(50,200)) }
    var durationSec by remember { mutableIntStateOf(formPrefs.getInt("durationSec", 60)) }
    var bpm by remember { mutableIntStateOf(formPrefs.getInt("bpm", 120)) }
    var musicalKey by remember { mutableStateOf(formPrefs.getString("musicalKey", "C major") ?: "C major") }
    var seedText by remember { mutableStateOf(formPrefs.getString("seedText", "") ?: "") }
    var selectedPackId by remember {
        mutableStateOf(formPrefs.getString("selectedPackId", ModelCatalog.turbo2b.id) ?: ModelCatalog.turbo2b.id)
    }
    var backend by remember { mutableStateOf(formPrefs.getString("backend", "cpu") ?: "cpu") }
    var onlineMode by remember { mutableStateOf(formPrefs.getBoolean("onlineMode", false)) }
    var inferenceSteps by remember { mutableIntStateOf(formPrefs.getInt("inferenceSteps", 8).takeIf { it in listOf(4, 6, 8) } ?: 8) }
    var xlOverride by remember { mutableStateOf(formPrefs.getBoolean("xlOverride", false)) }

    // Сохраняем каждое изменение формы и настроек.
    LaunchedEffect(
        title, presetName, style, lyrics, language, instrumental,
        durationSec, bpm, musicalKey, seedText, selectedPackId, backend, xlOverride, inferenceSteps, onlineMode, loopBars, loopFade,
    ) {
        formPrefs.edit()
            .putString("title", title)
            .putString("presetName", presetName)
            .putString("style", style)
            .putString("lyrics", lyrics)
            .putString("language", language)
            .putBoolean("instrumental", instrumental)
            .putInt("durationSec", durationSec)
            .putInt("loopBars", loopBars)
            .putInt("loopFade", loopFade)
            .putInt("bpm", bpm)
            .putString("musicalKey", musicalKey)
            .putString("seedText", seedText)
            .putString("selectedPackId", selectedPackId)
            .putString("backend", backend)
            .putBoolean("xlOverride", xlOverride)
            .putInt("inferenceSteps", inferenceSteps)
            .putBoolean("onlineMode", onlineMode)
            .apply()
    }

    // Фокус (0.2.7): клавиатура не должна висеть после ввода и сворачивания.
    // Фокус — только по явному тапу в поле; убираем по Done, тапу вне поля
    // (см. pointerInput на корне) и при ON_PAUSE (сворачивание приложения).
    val focusManager = LocalFocusManager.current
    DisposableEffect(context, focusManager) {
        val activity = context as? ComponentActivity
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) focusManager.clearFocus()
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }
    val deviceRamBytes = remember { DeviceInfo.totalRamBytes(context) }

    // Скачивание моделей
    var downloadingPackId by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableStateOf<DownloadProgress?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var showBatteryDialog by remember { mutableStateOf(false) }
    var pendingCrash by remember { mutableStateOf(CrashLog.pending(context)) }

    val genState by GenerationState.state.collectAsState()
    val isGenerating = genState is GenState.Running
    // 0.4.2: никакого автопроигрывания после генерации (был баг двойного
    // аудио). Готовый трек только показывает плашку «Задача завершена»
    // с кнопкой «Проиграть» внизу экрана.
    var readyTrack by remember { mutableStateOf<Track?>(null) }
    var handledDoneKey by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val recovered = if (GenerationState.state.value !is GenState.Running)
            withContext(Dispatchers.IO) { TrackLibrary.recoverCommitted(context) } else 0
        if (recovered > 0) refreshKey++
        // 0.2.6: главный экран — только генерация. Если модели нет, один раз
        // при первом запуске открываем настройки (там скачивание и импорт),
        // дальше пользователь сам решает через кнопку генерации.
        val prefs = context.getSharedPreferences("songpress", android.content.Context.MODE_PRIVATE)
        if (!prefs.getBoolean("settingsOfferedNoModel", false) &&
            !modelManager.isPackDownloaded(ModelCatalog.pack(selectedPackId))
        ) {
            prefs.edit().putBoolean("settingsOfferedNoModel", true).apply()
            tab = Tab.SETTINGS
            message = I18n.str(R.string.s177)
        }
        // 0.2.5: модели из старого app-пути переезжают в Download/SongPress/models,
        // чтобы переживать удаление приложения.
        val migrated = modelManager.migrateLegacyToShared() + modelManager.importFromSavedTree()
        if (migrated > 0) {
            message = I18n.str(R.string.s178)
            refreshKey++
        }
    }
    LaunchedEffect(refreshKey) {
        tracks = withContext(Dispatchers.IO) { TrackLibrary.list(context) }
        libraryLoaded = true
    }
    LaunchedEffect(genState) {
        val state = genState
        if (state is GenState.Done || state is GenState.Error) refreshKey++
        if (state is GenState.Done) {
            val doneKey = state.trackTitle + "|" + state.note
            if (doneKey != handledDoneKey) {
                handledDoneKey = doneKey
                readyTrack = withContext(Dispatchers.IO) { TrackLibrary.list(context) }
                    .firstOrNull { it.title == state.trackTitle }
            }
            refreshKey++
        }
    }

    fun applyPreset(preset: Preset) {
        loopBars = 0
        presetName = preset.title
        title = preset.title
        style = preset.style
        lyrics = preset.lyrics
        language = preset.language
        // Magenta — только инструментал, пресет вокал не включит.
        instrumental = preset.instrumental ||
            (!onlineMode && ModelCatalog.pack(selectedPackId).kind == ModelKind.MAGENTA)
        durationSec = preset.durationSec
        bpm = preset.bpm
        musicalKey = preset.key
        seedText = preset.seed.toString()
        // A preset changes the creation form, not what is already playing.
        tab = Tab.STUDIO
    }

    fun startDownload(pack: ModelPack) {
        if (downloadingPackId != null) return
        if (!DeviceInfo.canRunPack(context, pack) && !xlOverride) {
            message = I18n.str(R.string.s179, pack.title, formatBytes(pack.minRamBytes), formatBytes(deviceRamBytes))
            return
        }
        downloadingPackId = pack.id
        downloadProgress = null
        message = null
        downloadJob = scope.launch {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(NotificationChannel(
                "downloads", "Downloads", NotificationManager.IMPORTANCE_LOW))
            var lastPct = -1
            try {
                modelManager.downloadPack(pack) { progress ->
                    downloadProgress = progress
                    val pct = (progress.fraction * 100).toInt().coerceIn(0, 100)
                    if (pct != lastPct) {
                        lastPct = pct
                        nm?.notify(7001, NotificationCompat.Builder(context, "downloads")
                            .setSmallIcon(android.R.drawable.stat_sys_download)
                            .setContentTitle(pack.title)
                            .setContentText("$pct% · ${progress.componentName}")
                            .setProgress(100, pct, false)
                            .setOngoing(true)
                            .setOnlyAlertOnce(true)
                            .build())
                    }
                }
                message = I18n.str(R.string.s180, pack.title)
            } catch (e: kotlinx.coroutines.CancellationException) {
                message = I18n.str(R.string.download_cancelled)
                throw e
            } catch (e: Exception) {
                message = I18n.str(R.string.s181, e.message ?: e.javaClass.simpleName)
            } finally {
                nm?.cancel(7001)
                downloadingPackId = null
                downloadProgress = null
                refreshKey++
            }
        }
    }

    fun startGeneration(force: Boolean = false) {
        if (GenerationState.state.value is GenState.Running || downloadingPackId != null) return
        if (seedText.isNotBlank() && seedText.toLongOrNull()?.let { it in 0L..4_294_967_295L } != true) {
            message = I18n.str(R.string.studio_invalid_seed)
            return
        }
        val pack = ModelCatalog.pack(selectedPackId)
        if (style.isBlank()) {
            message = I18n.str(R.string.s182)
            return
        }
        val spec = if (loopBars > 0) LoopEngine.Spec(loopBars, bpm.coerceIn(40,240), musicalKey, loopFade) else null
        if (spec != null && onlineMode) { message = I18n.str(R.string.loop_local_only); return }
        val effectiveInstrumental = spec != null || instrumental || (!onlineMode && pack.kind == ModelKind.MAGENTA)
        if (!effectiveInstrumental && lyrics.isBlank()) {
            message = I18n.str(R.string.s183)
            return
        }
        if (!onlineMode && !DeviceInfo.canRunPack(context, pack) && !xlOverride) {
            message = I18n.str(R.string.s184, pack.title, formatBytes(pack.minRamBytes), formatBytes(deviceRamBytes))
            return
        }
        if (!onlineMode && !modelManager.isPackDownloaded(pack)) {
            startDownload(pack)
            return
        }
        // D1: видимый запрос до генерации. Раньше отключение оптимизации
        // батареи жило только карточкой в настройках моделей, и пользователь
        // его не видел; HyperOS при блокировке экрана останавливал генерацию.
        val pm = context.getSystemService(PowerManager::class.java)
        if (!force && pm?.isIgnoringBatteryOptimizations(context.packageName) != true) {
            showBatteryDialog = true
            return
        }
        val seed = seedText.toLongOrNull()?.coerceIn(0, 4_294_967_295L)
            ?: Random.nextLong(0, 4_294_967_296L)
        val trackTitle = title.trim().ifBlank {
            style.trim().split(Regex("\\s+")).take(4).joinToString(" ")
                .replaceFirstChar { it.uppercase() }
                .ifBlank { I18n.str(R.string.s107) }
        }
        message = null
        GenerationService.start(
            context,
            GenerationRequest(
                title = trackTitle,
                style = style.trim(),
                lyrics = if (effectiveInstrumental) "" else lyrics.trim(),
                language = language,
                instrumental = effectiveInstrumental,
                durationSec = spec?.renderSeconds() ?: if (onlineMode) durationSec.coerceIn(10, 300) else durationSec,
                bpm = spec?.bpm ?: bpm,
                key = musicalKey,
                seed = seed,
                packId = if (onlineMode) app.songpress.android.engine.OnlineEngine.packId(context) else pack.id,
                backend = if (onlineMode) "online" else backend,
                inferenceSteps = inferenceSteps,
                online = onlineMode,
                loopBars = spec?.bars ?: 0,
                loopCrossfadeMs = loopFade,
            ),
        )
    }

    fun playNeighbor(delta: Int) {
        val current = player.currentTrack
        if (current != null && tracks.isNotEmpty()) {
            val index = tracks.indexOfFirst { it.id == current.id }
            if (index >= 0) {
                val next = tracks[(index + delta).mod(tracks.size)]
                player.play(next)
                return
            }
        }
        val preset = player.previewPreset
        if (preset != null) {
            val index = Presets.all.indexOf(preset)
            if (index >= 0) {
                applyPreset(Presets.all[(index + delta).mod(Presets.all.size)])
            }
        }
    }

    pendingCrash?.let { crash ->
        AlertDialog(
            onDismissRequest = {
                CrashLog.clear(context)
                pendingCrash = null
            },
            title = { Text(I18n.str(R.string.s185)) },
            text = { Text(crash) },
            confirmButton = {
                Button(onClick = { shareLog(context) }) {
                    Text(I18n.str(R.string.s186))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    CrashLog.clear(context)
                    pendingCrash = null
                }) { Text(I18n.str(R.string.s187)) }
            },
        )
    }

    if (showBatteryDialog) {
        AlertDialog(
            onDismissRequest = { showBatteryDialog = false },
            title = { Text(I18n.str(R.string.s188)) },
            text = {
                Text(
                    I18n.str(R.string.s189)
                )
            },
            confirmButton = {
                Button(onClick = {
                    showBatteryDialog = false
                    try {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}"),
                            )
                        )
                    } catch (e: Exception) {
                        context.startActivity(
                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        )
                    }
                }) { Text(I18n.str(R.string.s190)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBatteryDialog = false
                    startGeneration(force = true)
                }) { Text(I18n.str(R.string.s191)) }
            },
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Тап вне поля ввода убирает фокус и клавиатуру (0.2.7).
            .pointerInput(focusManager) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            },
    ) {
        val expanded = maxWidth >= 840.dp
        val medium = maxWidth in 700.dp..839.dp

        if (fullscreen) {
            FullscreenPlayer(
                player = player,
                expanded = expanded,
                onClose = { fullscreen = false },
                onSave = { player.currentTrack?.let { saveTrackToFolder(context, scope, it) } },
                onShare = { player.currentTrack?.let { shareTrack(context, it) } },
                onPrev = { playNeighbor(-1) },
                onNext = { playNeighbor(1) },
            )
            return@BoxWithConstraints
        }

        Scaffold(
            topBar = {
                Header(
                    tab = tab,
                    onTabChange = { navigate(it) },
                    showTabs = medium || expanded,
                    isGenerating = isGenerating,
                    darkTheme = darkTheme,
                    onToggleTheme = onToggleTheme,
                    onOpenSettings = { navigate(Tab.SETTINGS) },
                )
            },
            bottomBar = {
                Column {
                    readyTrack?.let { ready ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(I18n.str(R.string.task_done),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    Text(ready.title, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                Button(onClick = {
                                    // Один явный запуск по нажатию; если этот
                                    // трек уже играет вручную — не дёргаем плеер.
                                    if (!(player.currentTrack?.id == ready.id && player.isPlaying)) {
                                        player.play(ready)
                                    }
                                    readyTrack = null
                                }) { Text(I18n.str(R.string.task_done_play)) }
                                TextButton(onClick = { readyTrack = null }) {
                                    Text(I18n.str(R.string.task_done_dismiss))
                                }
                            }
                        }
                    }
                    if (player.currentTrack != null && (!expanded || tab != Tab.STUDIO)) {
                        MiniPlayer(player = player, onOpen = { fullscreen = true })
                    }
                    if (!medium && !expanded) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 0.dp,
                        ) {
                            val entries = listOf(
                                Triple(Tab.STUDIO, R.string.nav_create, AppIconKind.MusicNote),
                                Triple(Tab.COLLECTION, R.string.ui_collection, AppIconKind.Collection),
                                Triple(Tab.LEARN, R.string.nav_learn, AppIconKind.Book),
                                Triple(Tab.SETTINGS, R.string.nav_settings, AppIconKind.Settings),
                            )
                            entries.forEach { (item, label, icon) ->
                                NavigationBarItem(
                                    selected = tab == item,
                                    onClick = { navigate(item) },
                                    icon = { AppIcon(icon, if (tab == item) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant, size = 24.dp) },
                                    label = { Text(I18n.str(label), maxLines = 1,
                                        style = MaterialTheme.typography.labelMedium) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    } else if (player.currentTrack != null && (!expanded || tab != Tab.STUDIO)) {
                        Spacer(Modifier.navigationBarsPadding())
                    }
                }
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .imePadding(),
            ) {
                screenState.SaveableStateProvider(tab.name) {
                when (tab) {
                    Tab.STUDIO -> StudioScreen(
                        expanded = expanded,
                        player = player,
                        title = title, onTitleChange = { title = it },
                        presetName = presetName,
                        style = style, onStyleChange = { style = it.take(1600) },
                        lyrics = lyrics, onLyricsChange = { lyrics = it.take(8000) },
                        language = language, onLanguageChange = { language = it },
                        instrumental = instrumental,
                        onInstrumentalChange = { instrumental = it; if (!it) loopBars = 0 },
                        loopBars = loopBars, loopFade = loopFade,
                        onLoopBarsChange = { loopBars = it; if (it > 0) { instrumental = true; onlineMode = false; bpm = bpm.coerceIn(40,240) } },
                        onLoopFadeChange = { loopFade = it },
                        durationSec = durationSec, onDurationChange = { durationSec = it },
                        bpm = bpm, onBpmChange = { bpm = it },
                        musicalKey = musicalKey, onKeyChange = { musicalKey = it },
                        seedText = seedText,
                        onSeedChange = { seedText = it.filter { c -> c.isDigit() }.take(10) },
                        onReuseSeed = {
                            player.currentTrack?.seed?.takeIf { it >= 0 }
                                ?.let { seedText = it.toString() }
                        },
                        selectedPackId = selectedPackId,
                        onPackChange = {
                            selectedPackId = it
                            if (!onlineMode && ModelCatalog.pack(it).kind == ModelKind.MAGENTA) {
                                instrumental = true
                            }
                        },
                        backend = backend, onBackendChange = { backend = it },
                        onlineMode = onlineMode, onOnlineModeChange = { onlineMode = it; if (it) loopBars = 0 },
                        deviceRamBytes = deviceRamBytes,
                        xlOverride = xlOverride,
                        onXlOverrideChange = { xlOverride = it },
                        modelManager = modelManager,
                        refreshKey = refreshKey,
                        downloadingPackId = downloadingPackId,
                        downloadProgress = downloadProgress,
                        onCancelDownload = { downloadJob?.cancel() },
                        llmDownloading = downloadingPackId == ModelCatalog.llmPack.id,
                        llmDownloadProgress = downloadProgress?.takeIf { downloadingPackId == ModelCatalog.llmPack.id },
                        onDownloadLlm = { startDownload(ModelCatalog.llmPack) },
                        onCancelLlmDownload = { downloadJob?.cancel() },
                        genState = genState,
                        message = message,
                        onGenerate = { startGeneration() },
                        onCancelGeneration = { GenerationService.cancel(context) },
                        onApplyPreset = { applyPreset(it) },
                        onRandomPreset = { applyPreset(Presets.all.random()) },
                        onFullscreen = { fullscreen = true },
                        saveFolderLabel = saveFolderLabel,
                        onSaveTrack = {
                            player.currentTrack?.let {
                                saveTrackToFolder(context, scope, it)
                            }
                        },
                        onShareTrack = {
                            player.currentTrack?.let { shareTrack(context, it) }
                        },
                        onPrev = { playNeighbor(-1) },
                        onNext = { playNeighbor(1) },
                        onOpenSettings = { settingsTarget = if (onlineMode) "generation" else "models"; navigate(Tab.SETTINGS) },
                        onOpenCollection = { navigate(Tab.COLLECTION) },
                    )

                    Tab.COLLECTION -> CollectionScreen(
                        player = player,
                        tracks = if (libraryLoaded) tracks else null,
                        saveFolderLabel = saveFolderLabel,
                        onChanged = { refreshKey++ },
                        onPlayTrack = { player.play(it) },
                        onReuseTrack = { track ->
                            title = track.title
                            style = track.style
                            lyrics = track.lyrics
                            language = track.language.ifBlank { language }
                            loopBars = track.loop?.bars ?: 0
                            loopFade = track.loop?.crossfadeMs ?: 100
                            instrumental = track.instrumental || loopBars > 0
                            onlineMode = app.songpress.android.engine.OnlineEngine.isOnlinePack(track.packId)
                            if (onlineMode) app.songpress.android.engine.OnlineEngine.setProvider(context,
                                if (track.packId == app.songpress.android.engine.ModelScopeEngine.PACK_ID)
                                    app.songpress.android.engine.OnlineEngine.PROVIDER_MODELSCOPE
                                else app.songpress.android.engine.OnlineEngine.PROVIDER_HF)
                            if (!onlineMode && track.packId.isNotBlank()) selectedPackId = ModelCatalog.pack(track.packId).id
                            if (track.bpm > 0 && (track.packId != ModelCatalog.magenta.id || track.loop != null)) bpm = track.bpm
                            if (track.musicalKey.isNotBlank() && (track.packId != ModelCatalog.magenta.id || track.loop != null)) musicalKey = track.musicalKey
                            if (track.requestedDurationSec > 0) durationSec = track.requestedDurationSec
                            seedText = track.seed.takeIf { it >= 0 }?.toString().orEmpty()
                            if (track.backend in listOf("cpu", "vulkan")) backend = track.backend
                            if (track.inferenceSteps in listOf(4, 6, 8)) inferenceSteps = track.inferenceSteps
                            presetName = null
                            navigate(Tab.STUDIO)
                        },
                    )

                    Tab.LEARN -> LearningScreen()
                    Tab.SETTINGS -> SettingsScreen(
                        requestedSection = settingsTarget,
                        onSectionOpened = { settingsTarget = null },
                        player = player,
                        selectedPackId = selectedPackId,
                        onPackChange = {
                            selectedPackId = it
                            if (!onlineMode && ModelCatalog.pack(it).kind == ModelKind.MAGENTA) {
                                instrumental = true
                            }
                        },
                        backend = backend,
                        onBackendChange = { backend = it },
                        inferenceSteps = inferenceSteps,
                        onInferenceStepsChange = { inferenceSteps = it },
                        modelManager = modelManager,
                        deviceRamBytes = deviceRamBytes,
                        xlOverride = xlOverride,
                        onXlOverrideChange = { xlOverride = it },
                        refreshKey = refreshKey,
                        downloadingPackId = downloadingPackId,
                        downloadProgress = downloadProgress,
                        message = message,
                        onDownload = { startDownload(it) },
                        onCancelDownload = { downloadJob?.cancel() },
                        onDelete = { pack ->
                            if (GenerationState.state.value is GenState.Running || downloadingPackId != null) {
                                message = I18n.str(R.string.models_busy)
                            } else scope.launch {
                                val result = withContext(Dispatchers.IO) { runCatching { modelManager.deletePack(pack) } }
                                if (result.isFailure) message = I18n.str(R.string.model_delete_failed)
                                refreshKey++
                            }
                        },
                        onSaveFolderChanged = {
                            saveFolderLabel = TrackExport.folderLabel(context)
                        },
                        onModelsChanged = { refreshKey++ },
                    )
                }
                }
            }
        }
    }
}

/** Шапка как в видео: логотип, вкладки, статус движка, тема, настройки. */
@Composable
private fun Header(
    tab: Tab,
    onTabChange: (Tab) -> Unit,
    showTabs: Boolean,
    isGenerating: Boolean,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(painterResource(R.drawable.songlynx_logo), contentDescription = "SongLynx",
                modifier = Modifier.size(38.dp).clip(MaterialTheme.shapes.medium))
            Column(Modifier.weight(1f)) {
                Text("SongLynx", style = MaterialTheme.typography.titleLarge.copy(fontFamily = StudioSans),
                    fontWeight = FontWeight.Bold, maxLines = 1)
                if (isGenerating) Text(I18n.str(R.string.ui_generating),
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                else Text(I18n.str(R.string.brand_offline), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            androidx.compose.material3.IconButton(onClick = onToggleTheme,
                modifier = Modifier.semantics { contentDescription = I18n.str(R.string.a11y_theme) }) {
                AppIcon(if (darkTheme) AppIconKind.Sun else AppIconKind.Moon,
                    MaterialTheme.colorScheme.onSurface, size = 22.dp)
            }
        }
        if (showTabs) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(Tab.STUDIO, R.string.nav_create, AppIconKind.MusicNote),
                Triple(Tab.COLLECTION, R.string.ui_collection, AppIconKind.Collection),
                Triple(Tab.LEARN, R.string.nav_learn, AppIconKind.Book),
                Triple(Tab.SETTINGS, R.string.nav_settings, AppIconKind.Settings),
            ).forEach { (item, label, icon) ->
                HeaderTab(I18n.str(label), icon, tab == item) { onTabChange(item) }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun HeaderTab(label: String, icon: AppIconKind, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            val content = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            AppIcon(icon, content, size = 19.dp)
            Text(label, style = MaterialTheme.typography.titleMedium, color = content)
        }
    }
}

@Composable
private fun StudioScreen(
    expanded: Boolean,
    player: PlayerController,
    title: String, onTitleChange: (String) -> Unit,
    presetName: String?,
    style: String, onStyleChange: (String) -> Unit,
    lyrics: String, onLyricsChange: (String) -> Unit,
    language: String, onLanguageChange: (String) -> Unit,
    instrumental: Boolean, onInstrumentalChange: (Boolean) -> Unit,
    loopBars: Int, loopFade: Int, onLoopBarsChange: (Int) -> Unit, onLoopFadeChange: (Int) -> Unit,
    durationSec: Int, onDurationChange: (Int) -> Unit,
    bpm: Int, onBpmChange: (Int) -> Unit,
    musicalKey: String, onKeyChange: (String) -> Unit,
    seedText: String, onSeedChange: (String) -> Unit,
    onReuseSeed: () -> Unit,
    selectedPackId: String, onPackChange: (String) -> Unit,
    backend: String, onBackendChange: (String) -> Unit,
    onlineMode: Boolean, onOnlineModeChange: (Boolean) -> Unit,
    deviceRamBytes: Long,
    xlOverride: Boolean, onXlOverrideChange: (Boolean) -> Unit,
    modelManager: ModelManager,
    refreshKey: Int,
    downloadingPackId: String?,
    downloadProgress: DownloadProgress?,
    onCancelDownload: () -> Unit,
    llmDownloading: Boolean,
    llmDownloadProgress: DownloadProgress?,
    onDownloadLlm: () -> Unit,
    onCancelLlmDownload: () -> Unit,
    genState: GenState,
    message: String?,
    onGenerate: () -> Unit,
    onCancelGeneration: () -> Unit,
    onApplyPreset: (Preset) -> Unit,
    onRandomPreset: () -> Unit,
    onFullscreen: () -> Unit,
    saveFolderLabel: String,
    onSaveTrack: () -> Unit,
    onShareTrack: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCollection: () -> Unit,
) {
    val pack = ModelCatalog.pack(selectedPackId)
    val packDownloaded = remember(refreshKey, selectedPackId, downloadingPackId) {
        modelManager.isPackDownloaded(pack)
    }
    val missingBytes = remember(refreshKey, selectedPackId, downloadingPackId) {
        modelManager.missingBytes(pack)
    }

    val studioContext = LocalContext.current
    val onlineNoToken = onlineMode &&
        app.songpress.android.engine.OnlineEngine.token(studioContext).isBlank()
    val generateButton: @Composable () -> Unit = {
        GenerateButton(
            pack = pack,
            packDownloaded = packDownloaded || onlineMode,
            onlineNoToken = onlineNoToken,
            missingBytes = missingBytes,
            downloading = downloadingPackId != null,
            downloadProgress = downloadProgress,
            genState = genState,
            onGenerate = onGenerate,
            onCancelDownload = onCancelDownload,
            onCancelGeneration = onCancelGeneration,
            onOpenSettings = onOpenSettings,
        )
    }

    val composeForm: @Composable () -> Unit = {
        ComposeForm(
            title = title, onTitleChange = onTitleChange,
            presetName = presetName,
            style = style, onStyleChange = onStyleChange,
            lyrics = lyrics, onLyricsChange = onLyricsChange,
            language = language, onLanguageChange = onLanguageChange,
            instrumental = instrumental, onInstrumentalChange = onInstrumentalChange,
            loopBars = loopBars, loopFade = loopFade, onLoopBarsChange = onLoopBarsChange, onLoopFadeChange = onLoopFadeChange,
            durationSec = durationSec, onDurationChange = onDurationChange,
            bpm = bpm, onBpmChange = onBpmChange,
            musicalKey = musicalKey, onKeyChange = onKeyChange,
            seedText = seedText, onSeedChange = onSeedChange,
            onReuseSeed = onReuseSeed,
            selectedPackId = selectedPackId, onPackChange = onPackChange,
            backend = backend, onBackendChange = onBackendChange,
            onlineMode = onlineMode, onOnlineModeChange = onOnlineModeChange,
            deviceRamBytes = deviceRamBytes,
            xlOverride = xlOverride, onXlOverrideChange = onXlOverrideChange,
            modelManager = modelManager,
            genState = genState,
            message = message,
            onApplyPreset = onApplyPreset,
            onRandomPreset = onRandomPreset,
            player = player,
            llmDownloading = llmDownloading,
            llmDownloadProgress = llmDownloadProgress,
            onDownloadLlm = onDownloadLlm,
            onCancelLlmDownload = onCancelLlmDownload,
        )
    }

    // 0.2.6 (поправка пользователя): главный экран — чисто генерация.
    // Никаких карточек модели и кнопок скачивания здесь; все настройки
    // моделей только в «Настройках» в верхнем правом углу.
    if (expanded) {
        // Планшет альбом: две панели как в видео.
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PlayerSection(
                    player = player,
                    onSave = if (player.currentTrack != null) onSaveTrack else null,
                    onShare = if (player.currentTrack != null) onShareTrack else null,
                    saveFolderLabel = saveFolderLabel,
                    onFullscreen = onFullscreen,
                    onPrev = onPrev,
                    onNext = onNext,
                )
                Spacer(Modifier.height(24.dp))
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
            Column(
                modifier = Modifier
                    .weight(1.15f)
                    .fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    composeForm()
                    Spacer(Modifier.height(24.dp))
                }
                BottomActionBar(horizontalPadding = 24.dp) { generateButton() }
            }
        }
    } else {
        // Смартфон и портрет планшета: одна колонка, кнопка закреплена внизу
        // отдельной панелью и не перекрывает прокручиваемый контент.
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 0.4.2: на смартфоне большой плеер с «Создать» убран —
                // внизу мини-плеер, экран только про создание трека.
                composeForm()
                Spacer(Modifier.height(8.dp))
            }
            BottomActionBar { generateButton() }
        }
    }
}

/** Нижняя панель действия: сплошной фон, разделитель, контент не перекрывает. */
@Composable
private fun BottomActionBar(
    horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 12.dp),
        ) {
            content()
        }
    }
}

/**
 * Главная кнопка генерации. Состояния: обычная — фирменный градиент;
 * генерация — нейтральная панель с акцентной обводкой, стадией, таймером,
 * отменой по тапу, ETA под кнопкой и сегментами прогресса; скачивание —
 * тональная с прогрессом; нет модели — тональная, ведёт в настройки.
 */
@Composable
private fun GenerateButton(
    pack: ModelPack,
    packDownloaded: Boolean,
    onlineNoToken: Boolean = false,
    missingBytes: Long,
    downloading: Boolean,
    downloadProgress: DownloadProgress?,
    genState: GenState,
    onGenerate: () -> Unit,
    onCancelDownload: () -> Unit,
    onCancelGeneration: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val buttonShape = MaterialTheme.shapes.large
    when {
        genState is GenState.Running -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(genState.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium)
                        Text(I18n.localizeStage(genState.stage),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (genState.canCancel) TextButton(onClick = onCancelGeneration) { Text(I18n.str(R.string.s288)) }
                }
                LinearProgressIndicator(progress = { genState.fraction.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(20.dp)),
                    color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.outlineVariant)
                Text(if (genState.etaSec != null) I18n.str(R.string.s194,
                    GenerationService.formatClock(genState.elapsedSec), EtaEstimator.formatEta(genState.etaSec))
                    else I18n.str(R.string.s195, GenerationService.formatClock(genState.elapsedSec)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!genState.canCancel) Text(I18n.str(R.string.magenta_cannot_cancel), style = MaterialTheme.typography.bodySmall)
            }
        }
        downloading -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(I18n.str(R.string.s196) + (downloadProgress?.let {
                        " ${formatBytes(it.downloadedBytes)} / ${formatBytes(it.totalBytes)}"
                    } ?: ""), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onCancelDownload) { Text(I18n.str(R.string.s288)) }
                }
                LinearProgressIndicator(progress = { downloadProgress?.fraction?.coerceIn(0f, 1f) ?: 0f },
                    modifier = Modifier.fillMaxWidth())
            }
        }

        // Онлайн без HF-токена: честно предупреждаем до нажатия и ведём
        // в настройки, а не отказываем после запуска генерации.
        onlineNoToken -> FilledTonalButton(
            onClick = onOpenSettings,
            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
            shape = buttonShape,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                I18n.str(R.string.online_any_no_token_button),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }

        // Нет модели: честно ведём в настройки, скачивания на главном экране нет.
        !packDownloaded -> FilledTonalButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp),
            shape = buttonShape,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                I18n.str(R.string.s197),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }

        else -> Button(
            onClick = onGenerate,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = buttonShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            AppIcon(AppIconKind.MusicNote, MaterialTheme.colorScheme.onPrimary, size = 21.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                I18n.str(R.string.s198),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun CreationModeCard(label: String, description: String, selected: Boolean,
                             modifier: Modifier = Modifier, onClick: () -> Unit) {
    // 0.4.2: компактный сегмент в одну строку вместо высокой карточки
    // с описанием — экран «Создать» был перегружен.
    Surface(modifier = modifier.heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium).semantics { this.selected = selected; contentDescription = "$label. $description" }.clickable(role = Role.RadioButton, onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 2,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComposeForm(
    title: String, onTitleChange: (String) -> Unit,
    presetName: String?,
    style: String, onStyleChange: (String) -> Unit,
    lyrics: String, onLyricsChange: (String) -> Unit,
    language: String, onLanguageChange: (String) -> Unit,
    instrumental: Boolean, onInstrumentalChange: (Boolean) -> Unit,
    loopBars: Int, loopFade: Int, onLoopBarsChange: (Int) -> Unit, onLoopFadeChange: (Int) -> Unit,
    durationSec: Int, onDurationChange: (Int) -> Unit,
    bpm: Int, onBpmChange: (Int) -> Unit,
    musicalKey: String, onKeyChange: (String) -> Unit,
    seedText: String, onSeedChange: (String) -> Unit,
    onReuseSeed: () -> Unit,
    selectedPackId: String, onPackChange: (String) -> Unit,
    backend: String, onBackendChange: (String) -> Unit,
    onlineMode: Boolean, onOnlineModeChange: (Boolean) -> Unit,
    deviceRamBytes: Long,
    xlOverride: Boolean, onXlOverrideChange: (Boolean) -> Unit,
    modelManager: ModelManager,
    genState: GenState,
    message: String?,
    onApplyPreset: (Preset) -> Unit,
    onRandomPreset: () -> Unit,
    player: PlayerController,
    llmDownloading: Boolean,
    llmDownloadProgress: DownloadProgress?,
    onDownloadLlm: () -> Unit,
    onCancelLlmDownload: () -> Unit,
) {
    var showPresets by remember { mutableStateOf(false) }
    var llmTarget by remember { mutableStateOf<LlmTarget?>(null) }
    // 0.3.9 (тестеры): на главном экране только главное. Вторичное —
    // под «Ещё»; любое можно закрепить спереди, изначально ничего
    // не закреплено.
    val pinContext = androidx.compose.ui.platform.LocalContext.current
    val pinPrefs = remember {
        pinContext.getSharedPreferences("songpress_pins", android.content.Context.MODE_PRIVATE)
    }
    var pinned by remember {
        mutableStateOf(pinPrefs.getStringSet("studio", emptySet())?.toSet() ?: emptySet())
    }
    var showMore by rememberSaveable { mutableStateOf(false) }
    fun visible(item: String) = showMore || item in pinned
    fun togglePin(item: String) {
        pinned = if (item in pinned) pinned - item else pinned + item
        pinPrefs.edit().putStringSet("studio", pinned).apply()
    }
    val pack = ModelCatalog.pack(selectedPackId)
    val magenta = !onlineMode && pack.kind == ModelKind.MAGENTA
    val hasVocals = loopBars == 0 && !instrumental && !magenta
    val durations = (DURATIONS + if (magenta || onlineMode || durationSec == 10) listOf(10) else emptyList())
        .distinct().filter { !onlineMode || it <= 300 }.sorted()
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(I18n.str(R.string.nav_create), style = MaterialTheme.typography.headlineMedium)
        if (presetName != null) {
            Text(I18n.str(R.string.studio_preset_name, presetName),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CreationModeCard(
                label = I18n.str(R.string.online_local),
                description = I18n.str(R.string.online_local_hint),
                selected = !onlineMode,
                modifier = Modifier.weight(1f),
                onClick = { onOnlineModeChange(false) },
            )
            CreationModeCard(
                label = I18n.str(R.string.online_online),
                description = I18n.str(R.string.online_online_hint),
                selected = onlineMode,
                modifier = Modifier.weight(1f),
                onClick = { onOnlineModeChange(true) },
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val isInstrumental = loopBars > 0 || instrumental || (!onlineMode && pack.kind == ModelKind.MAGENTA)
            CreationModeCard(
                label = I18n.str(R.string.studio_song),
                description = I18n.str(R.string.studio_song_hint),
                selected = !isInstrumental,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (!onlineMode && pack.kind == ModelKind.MAGENTA) onPackChange(ModelCatalog.turbo2b.id)
                    onInstrumentalChange(false)
                },
            )
            CreationModeCard(
                label = I18n.str(R.string.ui_instrumental),
                description = I18n.str(R.string.studio_instrumental_hint),
                selected = isInstrumental,
                modifier = Modifier.weight(1f),
                onClick = { onInstrumentalChange(true) },
            )
        }
        if (onlineMode && app.songpress.android.engine.OnlineEngine
                .token(pinContext).isBlank()) {
            Text(
                I18n.str(R.string.online_any_no_token),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            label = { Text(I18n.str(R.string.s201)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            colors = studioTextFieldColors(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = style,
            onValueChange = onStyleChange,
            label = { Text(I18n.str(R.string.ui_sound)) },
            placeholder = {
                Text(I18n.str(R.string.s202))
            },
            textStyle = MaterialTheme.typography.bodyLarge,
            colors = studioTextFieldColors(),
            minLines = 3,
            maxLines = 6,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )

        if (visible("qwen")) {
            FilledTonalButton(
                onClick = { llmTarget = LlmTarget.STYLE },
                enabled = genState !is GenState.Running,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(I18n.str(R.string.llm_generate_style)) }
        }

        if (hasVocals) {
            LyricsField(
                value = lyrics,
                onValueChange = onLyricsChange,
            )
            if (visible("qwen")) FilledTonalButton(
                onClick = { llmTarget = LlmTarget.LYRICS },
                enabled = genState !is GenState.Running,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(I18n.str(R.string.llm_generate_lyrics)) }
            val longLines = lyrics.lines().count { line ->
                val clean = line.replace(Regex("\\[[^\\]]*\\]"), "").trim()
                clean.length > 42
            }
            if (longLines > 0) {
                Text(
                    I18n.str(R.string.quality_lyrics_long, longLines),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        } else {
            Text(
                if (magenta) {
                    I18n.str(R.string.magenta_hint)
                } else {
                    I18n.str(R.string.s205)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { showMore = !showMore },
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(AppIconKind.Tune, MaterialTheme.colorScheme.primary, size = 19.dp)
                Spacer(Modifier.width(8.dp))
                Text(I18n.str(R.string.ui_more), modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall)
                if (pinned.isNotEmpty()) {
                    Surface(shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AppIcon(AppIconKind.Pin, MaterialTheme.colorScheme.onPrimaryContainer, size = 13.dp)
                            Text(pinned.size.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                }
                AppIcon(if (showMore) AppIconKind.ChevronDown else AppIconKind.ChevronRight,
                    MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp)
            }
        }
        if (showMore) {
            Text(
                I18n.str(R.string.ui_more_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val pinItems = listOf(
                "presets" to I18n.str(R.string.s199),
                "qwen" to I18n.str(R.string.llm_generate_style),
                "language" to I18n.str(R.string.s203),
                "duration" to I18n.str(R.string.ui_duration),
                "tempo" to I18n.str(R.string.ui_tempo),
                "seed" to "Seed",
                "engine" to I18n.str(R.string.studio_engine),
                "examples" to I18n.str(R.string.ui_examples),
            )
            // Закрепление — компактные чипы с булавкой, без текстовых
            // кнопок «Закрепить спереди» на всю ширину.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                pinItems.forEach { (item, label) ->
                    val isPinned = item in pinned
                    FilterChip(
                        selected = isPinned,
                        onClick = { togglePin(item) },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                        leadingIcon = {
                            AppIcon(
                                AppIconKind.Pin,
                                if (isPinned) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                size = 14.dp,
                            )
                        },
                        modifier = Modifier.semantics {
                            contentDescription = I18n.str(
                                if (isPinned) R.string.ui_unpin else R.string.ui_pin) + ": " + label
                        },
                    )
                }
            }
        }
        if (visible("presets")) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = { showPresets = true },
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                AppIcon(AppIconKind.Grid,
                    MaterialTheme.colorScheme.onSecondaryContainer, size = 18.dp)
                Spacer(Modifier.width(6.dp))
                Text(I18n.str(R.string.s199), maxLines = 1)
            }
            OutlinedButton(
                onClick = onRandomPreset,
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                AppIcon(AppIconKind.Dice,
                    MaterialTheme.colorScheme.onSurface, size = 18.dp)
                Spacer(Modifier.width(6.dp))
                Text(I18n.str(R.string.s200), maxLines = 1)
            }
        }

        if (visible("language")) {
            DropdownField(
                label = I18n.str(R.string.s203),
                value = LANGUAGES.firstOrNull { it.first == language }?.second
                    ?: language,
                options = LANGUAGES.map { it.second },
                onSelect = { label ->
                    LANGUAGES.firstOrNull { it.second == label }
                        ?.let { onLanguageChange(it.first) }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = hasVocals,
            )
        }
        if (showMore || loopBars > 0) {
            val choices = listOf(0) + LoopEngine.barsOptions
            fun label(bars: Int) = if (bars == 0) I18n.str(R.string.loop_off) else I18n.str(R.string.loop_bars, bars)
            DropdownField(I18n.str(R.string.loop_mode), label(loopBars), choices.map { label(it) },
                { chosen -> choices.firstOrNull { label(it) == chosen }?.let(onLoopBarsChange) }, Modifier.fillMaxWidth())
            if (loopBars > 0) {
                val spec = LoopEngine.Spec(loopBars,bpm.coerceIn(40,240),musicalKey,loopFade)
                Text(I18n.str(R.string.loop_duration_info, spec.seconds, spec.renderSeconds()), style = MaterialTheme.typography.bodySmall)
                DropdownField(I18n.str(R.string.loop_crossfade), "$loopFade ms", listOf(50,100,150,200).map { "$it ms" },
                    { it.removeSuffix(" ms").toIntOrNull()?.let(onLoopFadeChange) }, Modifier.fillMaxWidth())
                Text(I18n.str(R.string.loop_grid_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (loopBars == 0 && visible("duration")) DropdownField(
            label = I18n.str(R.string.ui_duration), value = durationLabel(if (onlineMode) durationSec.coerceIn(10, 300) else durationSec),
            options = durations.map { durationLabel(it) },
            onSelect = { label -> durations.firstOrNull { durationLabel(it) == label }?.let(onDurationChange) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (loopBars > 0 || visible("tempo") || visible("seed")) {
            if (loopBars > 0 || visible("tempo")) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DropdownField(label = I18n.str(R.string.ui_tempo), value = "$bpm BPM",
                        options = (TEMPOS + bpm).distinct().sorted().map { "$it BPM" },
                        onSelect = { it.removeSuffix(" BPM").toIntOrNull()?.let(onBpmChange) },
                        enabled = !magenta || loopBars > 0, modifier = Modifier.weight(1f))
                    DropdownField(label = I18n.str(R.string.ui_key), value = musicalKey,
                        options = (KEYS + musicalKey).distinct(), onSelect = onKeyChange, enabled = !magenta || loopBars > 0, modifier = Modifier.weight(1f))
                }
            }
        if (visible("seed")) Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Seed",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = seedText,
                onValueChange = onSeedChange,
                placeholder = { Text(I18n.str(R.string.s200)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                colors = studioTextFieldColors(),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onReuseSeed) { Text(I18n.str(R.string.studio_reuse_seed)) }
        }
        }
        val availablePacks = ModelCatalog.packs
        if (visible("engine")) DropdownField(label = I18n.str(R.string.studio_engine), value = pack.title,
            options = availablePacks.map { it.title }, onSelect = { chosen ->
                availablePacks.firstOrNull { it.title == chosen }?.let { onPackChange(it.id) }
            }, enabled = !onlineMode, modifier = Modifier.fillMaxWidth())

        if (visible("engine")) Text(I18n.str(if (magenta) R.string.model_rights_magenta else R.string.model_rights_ace),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (visible("engine") && onlineMode) {
            Text(I18n.str(R.string.pin_engine_online),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (loopBars == 0 && durationSec > 180 && !onlineMode) {
            // Честно про цену длинного трека, а не молчаливый запрет (0.2.7):
            // VAE декодирует частями (chunk 256) и по памяти ограничен,
            // но DiT-активации и итоговый WAV растут пропорционально длине.
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
            Text(
                I18n.str(R.string.s206, durationSec / 60, durationSec / 60, durationSec) +
                    if (instrumental) "" else
                        I18n.str(R.string.s207, durationSec / 3),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
            }
        }

        // Подсказка: текста может не хватить на выбранную длительность
        if (hasVocals) {
            DurationHint(
                lyrics = lyrics,
                durationSec = if (onlineMode) durationSec.coerceIn(10, 300) else durationSec,
                bpm = bpm,
                allowedDurations = durations,
                onApplyDuration = onDurationChange,
            )
        }

        if (visible("examples")) ExamplesRow(onApplyPreset = onApplyPreset)
        if (genState is GenState.Error) {
            StatusCard(I18n.str(R.string.s208), genState.message, null)
        }
        if (message != null) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }

    if (showPresets) {
        AlertDialog(
            onDismissRequest = { showPresets = false },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text(I18n.str(R.string.s199), style = MaterialTheme.typography.headlineMedium) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Presets.all) { preset ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable {
                                    onApplyPreset(preset)
                                    showPresets = false
                                },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CoverArt(
                                    title = preset.title,
                                    modifier = Modifier.size(56.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        preset.title,
                                        fontFamily = StudioSans,
                                        fontStyle = FontStyle.Normal,
                                        fontSize = 20.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        preset.cardMeta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${formatTime(preset.durationSec * 1000)} · " +
                                            if (preset.instrumental) {
                                                I18n.str(R.string.ui_instrumental)
                                            } else {
                                                preset.language.uppercase()
                                            },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant,
                                    )
                                }
                                Text(
                                    "›",
                                    fontSize = 22.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPresets = false }) { Text(I18n.str(R.string.s187)) }
            },
        )
    }

    llmTarget?.let { target ->
        LlmGenerateDialog(
            target = target,
            modelManager = modelManager,
            musicGenerating = genState is GenState.Running,
            existingText = if (target == LlmTarget.STYLE) style else lyrics,
            formLanguageCode = language,
            bpm = bpm,
            musicalKey = musicalKey,
            llmDownloading = llmDownloading,
            llmDownloadProgress = llmDownloadProgress,
            onDownloadLlm = onDownloadLlm,
            onCancelLlmDownload = onCancelLlmDownload,
            onDismiss = { llmTarget = null },
            onResult = { text, chosenLanguageCode ->
                // Результат — в своё поле: стиль в Sound, текст в Lyrics.
                // Язык сгенерированного текста становится языком вокала,
                // иначе форма пела бы его с чужим языком.
                if (target == LlmTarget.STYLE) {
                    onStyleChange(text)
                } else {
                    onLyricsChange(text)
                    chosenLanguageCode?.let(onLanguageChange)
                }
                llmTarget = null
            },
        )
    }
}

/**
 * Подсказка длительности по числу строк текста.
 *
 * DiT-only модель заканчивает песню, когда кончился текст, и не заполняет
 * запрошенную длительность: активная часть ~3 с на строку + ~3 с аутро
 * при ~100 BPM (host-прогоны 2026-12-20). Если выбранная Duration заметно
 * больше оценки — предупреждаем и предлагаем авто-длительность одним тапом.
 * Генерацию не блокируем: тихий хвост потом обрежется, но время генерации
 * лишних секунд всё равно потратится.
 */
@Composable
private fun DurationHint(
    lyrics: String,
    durationSec: Int,
    bpm: Int,
    allowedDurations: List<Int>,
    onApplyDuration: (Int) -> Unit,
) {
    val lineCount = remember(lyrics) { countLyricLines(lyrics) }
    if (lineCount == 0) return
    // 0.4.2: подсказка только когда длительность реально не сходится
    // с текстом, а не карточкой на каждый ввод.

    val scale = 100.0 / bpm.coerceIn(40, 240)
    val secPerLine = 3.0 * scale
    val outroSec = 3.0 * scale
    val estimateSec = lineCount * secPerLine + outroSec
    // 0.4.0: авто-длительность под текст видна всегда, не только при переборе.

    val linesNeeded = ceil((durationSec - outroSec) / secPerLine).toInt()
        .coerceAtLeast(lineCount + 1)
    val autoDuration = allowedDurations.firstOrNull { it >= estimateSec } ?: allowedDurations.last()
    if (durationSec <= estimateSec + 5.0) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                I18n.str(R.string.s210, estimateSec.roundToInt()),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            if (durationSec > estimateSec + 5.0) {
                Text(
                    I18n.str(R.string.s211, lineCount, linesWord(lineCount), bpm, durationSec, linesNeeded, linesWord(linesNeeded), estimateSec.roundToInt()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            if (autoDuration != durationSec) {
                FilledTonalButton(
                    onClick = { onApplyDuration(autoDuration) },
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(I18n.str(R.string.s212, autoDuration))
                }
            }
        }
    }
}

/** Непустые строки текста без тегов секций [Verse]/[Chorus] и т.п. */
private fun countLyricLines(lyrics: String): Int =
    lyrics.lines().count { line ->
        line.replace(Regex("\\[[^\\]]*\\]"), "").isNotBlank()
    }

private fun linesWord(count: Int): String =
    I18n.pluralWord(R.plurals.lines_word, count)

/** Поле текста песни с акцентной подсветкой тегов [Verse]/[Chorus]. */
@Composable
private fun LyricsField(
    value: String,
    onValueChange: (String) -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val transformation = remember(accent) {
        VisualTransformation { text ->
            val annotated = buildAnnotatedString {
                val regex = Regex("\\[[^\\]]+\\]")
                var last = 0
                for (match in regex.findAll(text.text)) {
                    append(text.text.substring(last, match.range.first))
                    withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) {
                        append(match.value)
                    }
                    last = match.range.last + 1
                }
                append(text.text.substring(last))
            }
            TransformedText(annotated, OffsetMapping.Identity)
        }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(I18n.str(R.string.ui_lyrics_label)) },
        placeholder = { Text("[Verse]\n…\n[Chorus]\n…") },
        visualTransformation = transformation,
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = studioTextFieldColors(),
        minLines = 4,
        maxLines = 8,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Караоке: строки текста, текущая подсвечена синим, автоскролл. */
@Composable
private fun KaraokeView(lyrics: String, fraction: Float) {
    val lines = remember(lyrics) {
        lyrics.lines().map { it.trim() }.filter { it.isNotEmpty() }
    }
    if (lines.isEmpty()) return
    val currentIndex = (fraction.coerceIn(0f, 0.999f) * lines.size).toInt()
    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex) {
        listState.animateScrollToItem(
            (currentIndex - 1).coerceAtLeast(0),
        )
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            itemsIndexed(lines) { index, line ->
                val isTag = line.startsWith("[")
                val isCurrent = index == currentIndex
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyLarge,
                    color = when {
                        isTag -> MaterialTheme.colorScheme.primary
                        isCurrent -> Color.White
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = if (isTag || isCurrent) {
                        FontWeight.Bold
                    } else {
                        FontWeight.Normal
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isCurrent && !isTag) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Transparent
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** Полка Examples: горизонтальная лента карточек как в музыкальных сервисах. */
@Composable
private fun ExamplesRow(onApplyPreset: (Preset) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(I18n.str(R.string.ui_examples), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Text(
                    I18n.plural(R.plurals.tracks_count, Presets.all.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Presets.all) { preset ->
                Card(
                    modifier = Modifier
                        .width(128.dp)
                        .clip(MaterialTheme.shapes.large)
                        .clickable { onApplyPreset(preset) },
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        CoverArt(
                            title = preset.title,
                            modifier = Modifier.size(108.dp),
                        )
                        Text(
                            preset.title,
                            fontFamily = StudioSans,
                            fontStyle = FontStyle.Normal,
                            fontSize = 15.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            preset.genreTag,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${preset.bpm} BPM · " +
                                formatTime(preset.durationSec * 1000),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private enum class LlmTarget { STYLE, LYRICS }

/**
 * Настройка длины генерации Qwen: для стиля — слова тегов, для текста —
 * строки; maxTokens с запасом под токенизацию (кириллица дороже).
 */
private enum class LlmLength(
    val labelRes: Int,
    val styleWords: Int,
    val styleTokens: Int,
    val lyricsLines: Int,
    val lyricsTokens: Int,
) {
    SHORT(R.string.llm_length_short, 15, 90, 12, 380),
    MEDIUM(R.string.llm_length_medium, 30, 160, 24, 700),
    LONG(R.string.llm_length_long, 45, 240, 40, 1100),
}

/** Структура текста песни: подпись в UI + английская инструкция промпта. */
private enum class LlmLyricsStructure(val labelRes: Int, val prompt: String) {
    VERSE_CHORUS(
        R.string.llm_structure_verse_chorus,
        "exactly two sections in this order: [Verse], then [Chorus].",
    ),
    VERSE_CHORUS_X2(
        R.string.llm_structure_verse_chorus_x2,
        "exactly four sections in this order: [Verse], [Chorus], " +
            "[Verse], [Chorus]. The second verse continues the story, " +
            "the chorus repeats with at most small changes.",
    ),
    FULL(
        R.string.llm_structure_full,
        "exactly these sections in this order: [Verse], [Pre-Chorus], " +
            "[Chorus], [Verse], [Pre-Chorus], [Chorus], [Bridge], " +
            "[Final Chorus].",
    ),
    CHORUS_ONLY(
        R.string.llm_structure_chorus_only,
        "exactly one section: [Chorus]. A short, catchy hook only.",
    ),
}

/**
 * Диалоги LLM-ассистентки: у стиля и текста РАЗНЫЕ поля и настройки.
 * Стиль — жанр/настроение/инструменты, результат в поле Sound.
 * Текст — тема/язык/структура, результат в поле Lyrics, а выбранный
 * язык становится языком вокала в форме. Общие настройки обоих
 * диалогов — температура и длина. Все поля и настройки сохраняются
 * в SharedPreferences "songpress_llm" отдельно для стиля и текста
 * (ключи style_/lyrics_) и восстанавливаются при следующем открытии.
 *
 * Стриминг Qwen на устройстве; отмена — флагом в LlamaEngine (callback
 * вернёт false в native), частичный текст в поле НЕ пишется. Пока
 * модель не скачана, диалог предлагает скачать её тут же тем же
 * механизмом, что и в настройках моделей. Диалог модальный: генерацию
 * музыки поверх него не запустить, а кнопки ✦ дополнительно
 * заблокированы при GenState.Running.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LlmGenerateDialog(
    target: LlmTarget,
    modelManager: ModelManager,
    musicGenerating: Boolean,
    existingText: String,
    formLanguageCode: String,
    bpm: Int,
    musicalKey: String,
    llmDownloading: Boolean,
    llmDownloadProgress: DownloadProgress?,
    onDownloadLlm: () -> Unit,
    onCancelLlmDownload: () -> Unit,
    onDismiss: () -> Unit,
    /** Текст результата и, для Lyrics, выбранный язык текста. */
    onResult: (String, String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val llmPrefs = remember {
        context.getSharedPreferences("songpress_llm", android.content.Context.MODE_PRIVATE)
    }
    val prefix = if (target == LlmTarget.STYLE) "style" else "lyrics"
    // Поля стиля.
    var genre by remember(target) {
        mutableStateOf(llmPrefs.getString("style_genre", "") ?: "")
    }
    var mood by remember(target) {
        mutableStateOf(llmPrefs.getString("style_mood", "") ?: "")
    }
    var instruments by remember(target) {
        mutableStateOf(llmPrefs.getString("style_instruments", "") ?: "")
    }
    // Поля текста. Язык по умолчанию — язык вокала из формы, пока
    // пользователь не выбрал свой в этом диалоге.
    var theme by remember(target) {
        mutableStateOf(llmPrefs.getString("lyrics_theme", "") ?: "")
    }
    var languageCode by remember(target) {
        mutableStateOf(
            llmPrefs.getString("lyrics_language", null)
                ?.takeIf { code -> LANGUAGES.any { it.first == code } }
                ?: formLanguageCode,
        )
    }
    var structure by remember(target) {
        mutableStateOf(
            LlmLyricsStructure.entries.firstOrNull {
                it.name == llmPrefs.getString("lyrics_structure", null)
            } ?: LlmLyricsStructure.VERSE_CHORUS_X2,
        )
    }
    // Общие настройки: температура и длина, свои у каждого диалога.
    // Минимум температуры 0.1: native трактует temp <= 0 как 0.7.
    var temperature by remember(target) {
        mutableFloatStateOf(
            llmPrefs.getFloat(
                "${prefix}_temperature",
                if (target == LlmTarget.STYLE) 0.7f else 0.8f,
            ).coerceIn(0.1f, 1.5f),
        )
    }
    var length by remember(target) {
        mutableStateOf(
            LlmLength.entries.firstOrNull {
                it.name == llmPrefs.getString("${prefix}_length", null)
            } ?: LlmLength.MEDIUM,
        )
    }
    var generating by remember { mutableStateOf(false) }
    var cancelling by remember { mutableStateOf(false) }
    var streamed by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    // Пересчитывается при завершении скачивания (llmDownloading false).
    val modelDownloaded = remember(llmDownloading) {
        modelManager.isPackDownloaded(ModelCatalog.llmPack)
    }

    // Сохранение полей и настроек при каждом изменении. Первый запуск
    // эффекта пропускаем: открытие диалога без правок не должно
    // закреплять значения по умолчанию (например, язык из формы).
    var firstSave by remember(target) { mutableStateOf(true) }
    LaunchedEffect(
        genre, mood, instruments, theme, languageCode, structure,
        temperature, length,
    ) {
        if (firstSave) {
            firstSave = false
            return@LaunchedEffect
        }
        val editor = llmPrefs.edit()
            .putFloat("${prefix}_temperature", temperature)
            .putString("${prefix}_length", length.name)
        if (target == LlmTarget.STYLE) {
            editor.putString("style_genre", genre)
                .putString("style_mood", mood)
                .putString("style_instruments", instruments)
        } else {
            editor.putString("lyrics_theme", theme)
                .putString("lyrics_language", languageCode)
                .putString("lyrics_structure", structure.name)
        }
        editor.apply()
    }

    fun startLlm() {
        if (generating || musicGenerating) return
        generating = true
        cancelling = false
        streamed = ""
        error = null
        // Снимок настроек на момент запуска: поля на время генерации
        // заблокированы, но промпт не должен зависеть от рекомпозиций.
        val reqGenre = genre.trim()
        val reqMood = mood.trim()
        val reqInstruments = instruments.trim()
        val reqTheme = theme.trim()
        val reqLanguageCode = languageCode
        // В промпт — английское имя языка: инструкцию Qwen понимает
        // надёжнее, чем нативное название из селектора.
        val reqLanguageName = when (languageCode) {
            "ru" -> "Russian"
            "en" -> "English"
            "zh" -> "Chinese"
            "ja" -> "Japanese"
            "ko" -> "Korean"
            "es" -> "Spanish"
            "de" -> "German"
            "fr" -> "French"
            "pt" -> "Portuguese"
            "it" -> "Italian"
            else -> LANGUAGES.firstOrNull { it.first == languageCode }
                ?.second ?: languageCode
        }
        val reqStructure = structure
        val reqLength = length
        val reqTemperature = temperature
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val prompt = if (target == LlmTarget.STYLE) {
                    LlamaPrompts.stylePrompt(
                        reqGenre, reqMood, reqInstruments, bpm, musicalKey,
                        maxWords = reqLength.styleWords,
                    )
                } else {
                    LlamaPrompts.lyricsPrompt(
                        reqTheme, reqLanguageName,
                        targetLines = reqLength.lyricsLines,
                        structure = reqStructure.prompt,
                    )
                }
                LlamaEngine.shared.generate(
                    modelFile = modelManager.fileFor(ModelCatalog.llmPack.dit),
                    prompt = prompt,
                    maxTokens = if (target == LlmTarget.STYLE) {
                        reqLength.styleTokens
                    } else {
                        reqLength.lyricsTokens
                    },
                    temp = reqTemperature,
                ) { token ->
                    // Callback с native-потока; snapshot-state это допускает.
                    streamed += token
                }
            }
            generating = false
            cancelling = false
            if (result.success) {
                val text = if (target == LlmTarget.STYLE) {
                    LlamaPrompts.cleanStyle(result.text)
                } else {
                    result.text.trim()
                }
                if (text.isBlank()) {
                    error = I18n.str(R.string.llm_empty_result)
                } else {
                    onResult(
                        text,
                        if (target == LlmTarget.LYRICS) reqLanguageCode else null,
                    )
                }
            } else {
                error = result.errorMessage
            }
        }
    }

    AlertDialog(
        // Во время генерации диалог не закрывается свайпом/тапом мимо:
        // сначала отмена, иначе native продолжит считать в фоне.
        onDismissRequest = { if (!generating) onDismiss() },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                I18n.str(
                    if (target == LlmTarget.STYLE) R.string.llm_dialog_title_style
                    else R.string.llm_dialog_title_lyrics
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    I18n.str(
                        if (target == LlmTarget.STYLE) R.string.llm_dialog_hint_style
                        else R.string.llm_dialog_hint_lyrics
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!modelDownloaded) {
                    Text(
                        I18n.str(
                            R.string.llm_model_missing,
                            formatBytes(ModelCatalog.llmPack.totalBytes),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (llmDownloading) {
                        if (llmDownloadProgress != null) {
                            LinearProgressIndicator(
                                progress = {
                                    llmDownloadProgress.fraction.coerceIn(0f, 1f)
                                },
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                "${llmDownloadProgress.componentName} · " +
                                    "${formatBytes(llmDownloadProgress.downloadedBytes)} / " +
                                    formatBytes(llmDownloadProgress.totalBytes),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        OutlinedButton(
                            onClick = onCancelLlmDownload,
                            shape = MaterialTheme.shapes.medium,
                        ) { Text(I18n.str(R.string.s288)) }
                    } else {
                        FilledTonalButton(
                            onClick = onDownloadLlm,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(
                                I18n.str(
                                    R.string.s291,
                                    formatBytes(ModelCatalog.llmPack.totalBytes),
                                )
                            )
                        }
                    }
                } else {
                    // Поля диалога: у стиля жанр/настроение/инструменты,
                    // у текста тема/язык/структура.
                    if (target == LlmTarget.STYLE) {
                        OutlinedTextField(
                            value = genre,
                            onValueChange = { genre = it.take(200) },
                            label = { Text(I18n.str(R.string.llm_genre_label)) },
                            placeholder = { Text(I18n.str(R.string.llm_genre_placeholder)) },
                            singleLine = true,
                            enabled = !generating,
                            colors = studioTextFieldColors(),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = mood,
                            onValueChange = { mood = it.take(200) },
                            label = { Text(I18n.str(R.string.llm_mood_label)) },
                            placeholder = { Text(I18n.str(R.string.llm_mood_placeholder)) },
                            singleLine = true,
                            enabled = !generating,
                            colors = studioTextFieldColors(),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = instruments,
                            onValueChange = { instruments = it.take(200) },
                            label = { Text(I18n.str(R.string.llm_instruments_label)) },
                            placeholder = {
                                Text(I18n.str(R.string.llm_instruments_placeholder))
                            },
                            singleLine = true,
                            enabled = !generating,
                            colors = studioTextFieldColors(),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        OutlinedTextField(
                            value = theme,
                            onValueChange = { theme = it.take(200) },
                            label = { Text(I18n.str(R.string.llm_theme_label)) },
                            placeholder = { Text(I18n.str(R.string.llm_theme_placeholder)) },
                            singleLine = true,
                            enabled = !generating,
                            colors = studioTextFieldColors(),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        DropdownField(
                            label = I18n.str(R.string.llm_language_label),
                            value = LANGUAGES.firstOrNull { it.first == languageCode }
                                ?.second ?: languageCode,
                            options = LANGUAGES.map { it.second },
                            onSelect = { label ->
                                LANGUAGES.firstOrNull { it.second == label }
                                    ?.let { languageCode = it.first }
                            },
                            enabled = !generating,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        DropdownField(
                            label = I18n.str(R.string.llm_structure_label),
                            value = I18n.str(structure.labelRes),
                            options = LlmLyricsStructure.entries.map {
                                I18n.str(it.labelRes)
                            },
                            onSelect = { label ->
                                LlmLyricsStructure.entries.firstOrNull {
                                    I18n.str(it.labelRes) == label
                                }?.let { structure = it }
                            },
                            enabled = !generating,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    // Общие настройки генерации: длина и температура.
                    Text(
                        I18n.str(R.string.llm_length_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LlmLength.entries.forEach { option ->
                            FilterChip(
                                selected = length == option,
                                onClick = { length = option },
                                enabled = !generating,
                                label = { Text(I18n.str(option.labelRes)) },
                            )
                        }
                    }
                    Text(
                        if (target == LlmTarget.STYLE) {
                            I18n.str(R.string.llm_length_hint_style, length.styleWords)
                        } else {
                            I18n.str(R.string.llm_length_hint_lyrics, length.lyricsLines)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        I18n.str(
                            R.string.llm_temperature_label,
                            "%.2f".format(temperature),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = temperature,
                        onValueChange = { temperature = it },
                        valueRange = 0.1f..1.5f,
                        // Шаг 0.05 на диапазоне 0.1..1.5.
                        steps = 0,
                        enabled = !generating,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        I18n.str(R.string.llm_temperature_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (existingText.isNotBlank() && !generating) {
                        Text(
                            I18n.str(R.string.llm_overwrite_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (musicGenerating) {
                        Text(
                            I18n.str(R.string.llm_blocked_music),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (generating || streamed.isNotEmpty()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (generating) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                        )
                                        Text(
                                            I18n.str(
                                                if (cancelling) R.string.llm_cancelling
                                                else R.string.llm_generating
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                                if (streamed.isNotEmpty()) {
                                    Text(
                                        streamed,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier
                                            .height(160.dp)
                                            .verticalScroll(rememberScrollState()),
                                    )
                                }
                            }
                        }
                    }
                    if (error != null) {
                        Text(
                            error!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (modelDownloaded && !generating) {
                Button(
                    onClick = { startLlm() },
                    enabled = !musicGenerating && if (target == LlmTarget.STYLE) {
                        genre.isNotBlank() || mood.isNotBlank() ||
                            instruments.isNotBlank()
                    } else {
                        theme.isNotBlank()
                    },
                    shape = MaterialTheme.shapes.medium,
                ) { Text(I18n.str(R.string.llm_generate)) }
            }
        },
        dismissButton = {
            if (generating) {
                OutlinedButton(
                    onClick = {
                        cancelling = true
                        LlamaEngine.shared.cancel()
                    },
                    enabled = !cancelling,
                    shape = MaterialTheme.shapes.medium,
                ) { Text(I18n.str(R.string.s288)) }
            } else {
                TextButton(onClick = onDismiss) { Text(I18n.str(R.string.s187)) }
            }
        },
    )
}

