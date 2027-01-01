package app.songpress.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.songpress.android.I18n
import app.songpress.android.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import androidx.compose.material3.LinearProgressIndicator
import androidx.core.content.FileProvider

/**
 * Раздел «О приложении» (0.3.4), по аналогии с Leostryx:
 * приложение и ссылки, разработчик с контактами и кнопкой «Купить кофе»,
 * проверка обновлений через GitHub Releases.
 */

private const val REPO_URL = "https://github.com/Leostrange/SongLynx"
private const val RELEASES_URL = "$REPO_URL/releases"
private const val API_LATEST = "https://api.github.com/repos/Leostrange/SongLynx/releases/latest"
private const val API_RELEASES = "https://api.github.com/repos/Leostrange/SongLynx/releases?per_page=30"

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

private fun appVersionName(context: Context): String =
    runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "?"

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AboutSection() {
    val context = LocalContext.current
    val version = remember { appVersionName(context) }
    var showSupport by remember { mutableStateOf(false) }

    if (showSupport) {
        SupportDialog(onDismiss = { showSupport = false })
    }

    // Карточка 1: приложение.
    SettingsCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(R.drawable.songlynx_logo), contentDescription = "SongLynx",
                modifier = Modifier.size(64.dp).clip(MaterialTheme.shapes.large))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("SongLynx", style = MaterialTheme.typography.titleLarge.copy(fontFamily = StudioSans))
                StatusPill(I18n.str(R.string.about_version, version), accent = false)
            }
        }
        Text(I18n.str(R.string.about_app_desc), style = MaterialTheme.typography.bodyMedium)
        Text(
            I18n.str(R.string.about_app_desc2),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { openUrl(context, REPO_URL) }, shape = MaterialTheme.shapes.medium) {
                Text(I18n.str(R.string.about_source_code))
            }
        }
    }

    // Карточка 2: разработчик, поддержка, контакты.
    SettingsCard {
        Text(I18n.str(R.string.about_developer_title), style = MaterialTheme.typography.titleMedium)
        Text("Leostrange", style = MaterialTheme.typography.titleSmall)
        Text(I18n.str(R.string.about_developer_bio), style = MaterialTheme.typography.bodyMedium)
        Button(
            onClick = { showSupport = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Text(I18n.str(R.string.about_buy_coffee), fontWeight = FontWeight.SemiBold)
        }
        ContactRow("GitHub · Leostrange") { openUrl(context, "https://github.com/Leostrange") }
        ContactRow(I18n.str(R.string.about_telegram_group)) {
            openUrl(context, "https://t.me/+qji9jQ68cWRmZDky")
        }
        ContactRow("xmetalcore@outlook.com") {
            openUrl(context, "mailto:xmetalcore@outlook.com")
        }
        ContactRow("chester.god.alive@gmail.com") {
            openUrl(context, "mailto:chester.god.alive@gmail.com")
        }
    }

    // Карточка 3: обновления (0.3.6: в 0.3.5 UpdatesCard существовала,
    // но не вызывалась — проверки обновлений в «О приложении» не было).
    UpdatesCard(version)
}

@Composable
private fun ContactRow(text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        AppIcon(AppIconKind.ChevronRight, MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp)
    }
}

/** Диалог «Поддержать разработку»: карточки реквизитов копируют номер/кошелёк. */
@Composable
private fun SupportDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copiedNumber by remember { mutableStateOf<String?>(null) }

    val methods = listOf(
        Triple(I18n.str(R.string.support_sber), "2202205368121221", false),
        Triple(I18n.str(R.string.support_ozon), "2204320148219787", false),
        Triple("WebMoney", "Z234711855752", true),
    )

    fun copy(number: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("SongLynx support", number))
        copiedNumber = number
        Toast.makeText(context, I18n.str(R.string.support_copied), Toast.LENGTH_SHORT).show()
        scope.launch {
            delay(1800)
            if (copiedNumber == number) copiedNumber = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(I18n.str(R.string.support_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(I18n.str(R.string.support_text), style = MaterialTheme.typography.bodyMedium)
                methods.forEach { (name, number, wallet) ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { copy(number) },
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "$name · $number",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            OutlinedButton(
                                onClick = { copy(number) },
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    when {
                                        copiedNumber == number -> I18n.str(R.string.support_copied)
                                        wallet -> I18n.str(R.string.support_copy_wallet)
                                        else -> I18n.str(R.string.support_copy_number)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(I18n.str(R.string.support_close)) }
        },
    )
}

private sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data object NoAppRelease : UpdateState
    data class Available(val version: String, val releaseUrl: String, val apkUrl: String?) : UpdateState
    data class Failed(val message: String) : UpdateState
}

@Composable
private fun UpdatesCard(currentVersion: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var downloadPct by remember { mutableStateOf<Int?>(null) }

    SettingsCard {
        Text(I18n.str(R.string.updates_title), style = MaterialTheme.typography.titleMedium)
        Text(
            I18n.str(R.string.updates_current, currentVersion),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when (val s = state) {
            UpdateState.Checking -> Text(
                I18n.str(R.string.updates_checking),
                style = MaterialTheme.typography.bodyMedium,
            )
            UpdateState.UpToDate -> Text(
                I18n.str(R.string.updates_up_to_date),
                style = MaterialTheme.typography.bodyMedium,
            )
            UpdateState.NoAppRelease -> Text(
                I18n.str(R.string.updates_no_app_release),
                style = MaterialTheme.typography.bodyMedium,
            )
            is UpdateState.Available -> {
                Text(
                    I18n.str(R.string.updates_available, s.version),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (s.apkUrl != null) {
                        Button(
                            enabled = downloadPct == null,
                            onClick = {
                                // Как в Leostryx: скачивание APK из приложения
                                // с прогрессом и установка через FileProvider.
                                downloadPct = 0
                                scope.launch {
                                    val file = withContext(Dispatchers.IO) {
                                        runCatching {
                                            downloadApk(context, s.apkUrl) { pct ->
                                                scope.launch { downloadPct = pct }
                                            }
                                        }.getOrNull()
                                    }
                                    downloadPct = null
                                    if (file != null) installApk(context, file)
                                    else openUrl(context, s.apkUrl)
                                }
                            },
                        ) {
                            Text(
                                if (downloadPct != null)
                                    I18n.str(R.string.updates_downloading, downloadPct ?: 0)
                                else I18n.str(R.string.updates_download_apk)
                            )
                        }
                    }
                    OutlinedButton(onClick = { openUrl(context, s.releaseUrl) }) {
                        Text(I18n.str(R.string.updates_open_release))
                    }
                }
            }
            is UpdateState.Failed -> {
                Text(
                    I18n.str(R.string.updates_error, s.message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    I18n.str(R.string.updates_network_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            UpdateState.Idle -> Unit
        }
        downloadPct?.let { pct ->
            LinearProgressIndicator(
                progress = { pct / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        var showChangelog by remember { mutableStateOf(false) }
        if (showChangelog) ChangelogDialog(onDismiss = { showChangelog = false })
        Button(
            onClick = {
                if (state == UpdateState.Checking) return@Button
                state = UpdateState.Checking
                scope.launch {
                    state = withContext(Dispatchers.IO) { checkForUpdate(currentVersion) }
                }
            },
            enabled = state != UpdateState.Checking,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(I18n.str(R.string.updates_check), fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(
            onClick = { showChangelog = true },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(I18n.str(R.string.about_changelog))
        }
    }
}

/** "v0.3.4" / "0.3.4" -> [0,3,4]; null, если тег не версия приложения (например models-v1). */
private fun parseVersion(tag: String): List<Int>? {
    val clean = tag.trim().removePrefix("v").removePrefix("V")
    if (!clean.matches(Regex("""\d+(\.\d+){1,3}"""))) return null
    return clean.split('.').map { it.toInt() }
}

private fun compareVersions(a: List<Int>, b: List<Int>): Int {
    val n = maxOf(a.size, b.size)
    for (i in 0 until n) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x.compareTo(y)
    }
    return 0
}

private fun fetchJson(url: String): String {
    val conn = URL(url).openConnection() as HttpURLConnection
    try {
        conn.connectTimeout = 15_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "SongLynx-Android")
        val code = conn.responseCode
        if (code !in 200..299) throw IllegalStateException("GitHub HTTP $code")
        return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    } finally {
        conn.disconnect()
    }
}

private fun releaseToState(release: JSONObject, current: List<Int>): UpdateState? {
    val tag = release.optString("tag_name")
    val version = parseVersion(tag) ?: return null
    if (compareVersions(version, current) <= 0) return UpdateState.UpToDate
    val assets: JSONArray = release.optJSONArray("assets") ?: JSONArray()
    var apkUrl: String? = null
    for (i in 0 until assets.length()) {
        val asset = assets.optJSONObject(i) ?: continue
        if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
            apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
            break
        }
    }
    return UpdateState.Available(
        version = tag.removePrefix("v").removePrefix("V"),
        releaseUrl = release.optString("html_url").takeIf { it.isNotBlank() } ?: RELEASES_URL,
        apkUrl = apkUrl,
    )
}

private fun checkForUpdate(currentVersion: String): UpdateState {
    val current = parseVersion(currentVersion) ?: return UpdateState.Failed(currentVersion)
    return try {
        val latest = JSONObject(fetchJson(API_LATEST))
        releaseToState(latest, current)?.let { return it }
        // Последний релиз репозитория может быть не версией приложения
        // (например models-v1 с весами моделей): ищем первый релиз
        // с версионным тегом среди последних.
        val releases = JSONArray(fetchJson(API_RELEASES))
        for (i in 0 until releases.length()) {
            val release = releases.optJSONObject(i) ?: continue
            if (release.optBoolean("draft") || release.optBoolean("prerelease")) continue
            releaseToState(release, current)?.let { return it }
        }
        UpdateState.NoAppRelease
    } catch (e: Exception) {
        UpdateState.Failed(e.message ?: e.javaClass.simpleName)
    }
}

/** Очистка markdown тела релиза: заголовки, жирный, код, ссылки, таблицы. */
private fun cleanChangelogBody(body: String): String =
    body.lines()
        .map { line ->
            line.trim()
                .removePrefix("##").removePrefix("#").trim()
                .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
                .replace(Regex("`([^`]+)`"), "$1")
                .replace(Regex("\\[([^\\]]+)\\]\\([^)]+\\)"), "$1")
        }
        .filter { line ->
            line.isNotBlank() && !line.startsWith("|") &&
                !line.matches(Regex("[0-9a-f]{32,}.*")) &&
                !line.contains("SHA-256", ignoreCase = true)
        }
        .take(12)
        .joinToString("\n") { if (it.startsWith("-") || it.startsWith("•")) it else "• $it" }

/** История изменений: встроенные 0.4.3/0.4.2.1/0.4.2/0.4.1 сверху, дальше только
 *  версионные релизы приложения с GitHub (без models-v1 и alpha),
 *  тело очищено от сырого markdown и хэшей. */
@Composable
private fun ChangelogDialog(onDismiss: () -> Unit) {
    var text by remember { mutableStateOf<String?>(null) }
    val builtin = I18n.str(R.string.changelog_043) + "\n\n" +
        I18n.str(R.string.changelog_0421) + "\n\n" +
        I18n.str(R.string.changelog_042) + "\n\n" +
        I18n.str(R.string.changelog_041)
    LaunchedEffect(Unit) {
        text = withContext(Dispatchers.IO) {
            try {
                val releases = JSONArray(fetchJson(API_RELEASES))
                val remote = buildString {
                    for (i in 0 until releases.length()) {
                        val r = releases.optJSONObject(i) ?: continue
                        if (r.optBoolean("draft") || r.optBoolean("prerelease")) continue
                        val tag = r.optString("tag_name")
                        val version = parseVersion(tag) ?: continue
                        if (compareVersions(version, listOf(0, 4, 1)) >= 0) continue
                        appendLine(tag.removePrefix("v"))
                        // Тела релизов на GitHub по-русски: в EN-интерфейсе
                        // показываем только версии, без русского текста.
                        if (I18n.lang == "ru") {
                            val body = cleanChangelogBody(r.optString("body"))
                            if (body.isNotBlank()) appendLine(body)
                        }
                        appendLine()
                    }
                }.trim()
                if (remote.isBlank()) builtin else builtin + "\n\n" + remote
            } catch (e: Exception) {
                builtin
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(I18n.str(R.string.about_changelog)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(text ?: builtin, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(I18n.str(R.string.support_close)) }
        },
    )
}

/** Скачивание APK обновления в cache/updates с прогрессом в процентах. */
private fun downloadApk(context: Context, url: String, onPct: (Int) -> Unit): File {
    val dir = File(context.cacheDir, "updates").apply { mkdirs() }
    val out = File(dir, "songlynx-update.apk")
    var conn = URL(url).openConnection() as HttpURLConnection
    conn.instanceFollowRedirects = true
    conn.connectTimeout = 30000; conn.readTimeout = 60000
    conn.setRequestProperty("User-Agent", "SongLynx")
    val total = conn.contentLengthLong
    conn.inputStream.use { input ->
        out.outputStream().use { output ->
            val buf = ByteArray(64 * 1024); var done = 0L; var lastPct = -1
            while (true) {
                val n = input.read(buf); if (n < 0) break
                output.write(buf, 0, n); done += n
                if (total > 0) {
                    val pct = (done * 100 / total).toInt()
                    if (pct != lastPct) { lastPct = pct; onPct(pct) }
                }
            }
        }
    }
    check(out.length() > 0) { "empty apk" }
    return out
}

/** Установка скачанного APK системным установщиком. */
private fun installApk(context: Context, file: File) {
    // Как в Leostryx: без разрешения на установку из этого приложения
    // установщик молча игнорирует APK — сначала экран разрешения.
    if (android.os.Build.VERSION.SDK_INT >= 26 &&
        !context.packageManager.canRequestPackageInstalls()
    ) {
        val settings = Intent(
            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:" + context.packageName),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(settings) }
        return
    }
    val uri = FileProvider.getUriForFile(
        context, context.packageName + ".fileprovider", file,
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
