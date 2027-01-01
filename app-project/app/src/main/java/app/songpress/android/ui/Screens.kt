package app.songpress.android.ui

import app.songpress.android.I18n
import app.songpress.android.R

import android.content.Context
import androidx.activity.compose.BackHandler
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material3.IconButton
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import androidx.core.content.FileProvider
import app.songpress.android.data.ComponentRole
import app.songpress.android.data.DownloadProgress
import app.songpress.android.service.GenLog
import app.songpress.android.service.VulkanTest
import app.songpress.android.service.VulkanTestState
import app.songpress.android.data.ModelCatalog
import app.songpress.android.data.ModelKind
import app.songpress.android.data.ModelManager
import app.songpress.android.data.ModelPack
import app.songpress.android.data.Track
import app.songpress.android.data.TrackExport
import app.songpress.android.data.TrackLibrary
import app.songpress.android.data.formatBytes
import app.songpress.android.engine.NativeEngine
import app.songpress.android.engine.VegaEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Селектор студии: подпись над полем (значение не обрезается многоточием,
 * дефект 0.2.5), само поле — мягкая заливка и тонкий контур, значение слева,
 * стрелка справа; выбранный пункт меню отмечен галочкой.
 */
/** Exact anchor sizing in physical pixels: no intrinsic/minimum menu width.
 * The placement prefers below, then above, and stays within the visible window. */
internal fun anchoredMenuPosition(anchor: IntRect, window: IntSize, menu: IntSize, gap: Int): IntOffset {
    val maxX = (window.width - menu.width).coerceAtLeast(0)
    val maxY = (window.height - menu.height).coerceAtLeast(0)
    val below = anchor.bottom + gap
    val above = anchor.top - menu.height - gap
    val y = when {
        below + menu.height <= window.height -> below
        above >= 0 -> above
        window.height - anchor.bottom >= anchor.top -> below
        else -> above
    }
    return IntOffset(anchor.left.coerceIn(0, maxX), y.coerceIn(0, maxY))
}

@Composable
internal fun DropdownField(
    label: String,
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    hintFor: ((String) -> String?)? = null,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    var anchorWidthPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val choices = options.distinct()
    val gap = with(density) { 4.dp.roundToPx() }
    LaunchedEffect(enabled) { if (!enabled) expanded = false }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label.isNotBlank()) Text(label, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = enabled && choices.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .onSizeChanged { anchorWidthPx = it.width },
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                border = BorderStroke(1.dp, if (expanded) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(value, style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    RotatingChevron(expanded, MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp)
                }
            }
            if (expanded && enabled && anchorWidthPx > 0 && choices.isNotEmpty()) {
                val exact = choices.indexOf(value)
                val nearby = if (exact < 0) value.filter(Char::isDigit).toIntOrNull()?.let { v ->
                    choices.indices.minByOrNull { i ->
                        kotlin.math.abs((choices[i].filter(Char::isDigit).toLongOrNull() ?: 0L) - v)
                    }
                } else exact
                val listState = rememberLazyListState(
                    initialFirstVisibleItemIndex = ((nearby ?: 0) - 2).coerceAtLeast(0),
                )
                val positionProvider = remember(gap) {
                    object : PopupPositionProvider {
                        override fun calculatePosition(
                            anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection,
                            popupContentSize: IntSize,
                        ): IntOffset = anchoredMenuPosition(anchorBounds, windowSize, popupContentSize, gap)
                    }
                }
                Popup(popupPositionProvider = positionProvider,
                    onDismissRequest = { expanded = false },
                    properties = PopupProperties(focusable = true, clippingEnabled = true)) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.width(with(density) { anchorWidthPx.toDp() }),
                    ) {
                        LazyColumn(state = listState, modifier = Modifier.heightIn(max = 288.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)) {
                            itemsIndexed(choices) { index, option ->
                                val checked = index == exact
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .background(if (checked) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                        .semantics { selected = checked }
                                        .clickable(role = Role.RadioButton) { onSelect(option); expanded = false }
                                        .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(option, modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (checked) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurface)
                                    if (checked) AppIcon(AppIconKind.Check, MaterialTheme.colorScheme.onPrimaryContainer, size = 18.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
        hintFor?.invoke(value)?.let { Text(it, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
internal fun StatusCard(title: String, body: String, fraction: Float?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (fraction != null) {
                LinearProgressIndicator(
                    progress = { fraction.coerceIn(0f, 1f) },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * Карточка секции настроек: единый контейнер музыкального сервиса —
 * мягкая заливка, тонкий контур, крупное скругление, ровный внутренний ритм.
 */
@Composable
internal fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            content()
        }
    }
}

/** Маленький статус-пилюля: «готов», «докачать …» и т.п. */
@Composable
internal fun StatusPill(text: String, accent: Boolean) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (accent) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = if (accent) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/**
 * Collection как в видео: заголовок курсивным серифом, Import audio,
 * сетка обложек (2 колонки смартфон, 3–4 планшет).
 */
@Composable
internal fun CollectionScreen(
    player: PlayerController,
    tracks: List<Track>?,
    saveFolderLabel: String,
    onChanged: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onReuseTrack: (Track) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var actionTrack by remember { mutableStateOf<Track?>(null) }
    var infoTrack by remember { mutableStateOf<Track?>(null) }
    var masterTrack by remember { mutableStateOf<Track?>(null) }
    var loopTrack by remember { mutableStateOf<Track?>(null) }
    var deleteTrack by remember { mutableStateOf<Track?>(null) }
    var renameTrack by remember { mutableStateOf<Track?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var tagsTrack by remember { mutableStateOf<Track?>(null) }
    var tagsValue by remember { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(0) }
    var byTitle by rememberSaveable { mutableStateOf(false) }
    var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }


    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { TrackLibrary.importAudio(context, uri) } }
            if (result.getOrNull() != null) onChanged()
            else message = I18n.str(R.string.collection_import_failed)
        }
    }

    actionTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { actionTrack = null },
            title = { Text(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TrackAction(AppIconKind.Info, I18n.str(R.string.restyle_track_info)) { actionTrack = null; infoTrack = track }
                    TrackAction(AppIconKind.Tune, I18n.str(R.string.master_title)) {
                        actionTrack = null
                        if (app.songpress.android.engine.GenerationState.state.value is app.songpress.android.engine.GenState.Running)
                            message = I18n.str(R.string.master_generation_busy)
                        else {
                            player.currentTrack?.let { player.stopIfPlaying(it.file) }
                            masterTrack = track
                        }
                    }
                    TrackAction(AppIconKind.Tune, I18n.str(R.string.loop_create)) {
                        actionTrack = null
                        if (app.songpress.android.engine.GenerationState.state.value is app.songpress.android.engine.GenState.Running) message = I18n.str(R.string.master_generation_busy)
                        else { player.currentTrack?.let { player.stopIfPlaying(it.file) }; loopTrack = track }
                    }
                    if (!track.imported && track.style.isNotBlank()) TrackAction(AppIconKind.Tune, I18n.str(R.string.collection_reuse)) {
                        actionTrack = null; onReuseTrack(track)
                    }
                    TrackAction(AppIconKind.Tune, I18n.str(R.string.collection_tags)) {
                        actionTrack = null; tagsValue = track.tags.joinToString(", "); tagsTrack = track
                    }
                    TrackAction(AppIconKind.Edit, I18n.str(R.string.collection_rename)) {
                        actionTrack = null; renameValue = track.title; renameTrack = track
                    }
                    TrackAction(AppIconKind.Download, I18n.str(R.string.s234)) { actionTrack = null; saveTrackToFolder(context, scope, track) }
                    TrackAction(AppIconKind.Share, I18n.str(R.string.s220)) { actionTrack = null; shareTrack(context, track) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    TrackAction(AppIconKind.Trash, I18n.str(R.string.s235), destructive = true) { actionTrack = null; deleteTrack = track }
                }
            },
            confirmButton = { TextButton(onClick = { actionTrack = null }) { Text(I18n.str(R.string.s187)) } },
        )
    }

    masterTrack?.let { track ->
        MasteringDialog(track, onDismiss = { masterTrack = null }, onSaved = { masterTrack = null; onChanged() })
    }
    loopTrack?.let { track -> LoopDialog(track, onDismiss={loopTrack=null}, onSaved={loopTrack=null;onChanged()}) }
    infoTrack?.let { track -> TrackInfoDialog(track, onDismiss = { infoTrack = null }) }
    deleteTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { deleteTrack = null },
            title = { Text(I18n.str(R.string.collection_delete_title)) },
            text = { Text(I18n.str(R.string.collection_delete_body, track.title)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteTrack = null
                    player.stopIfPlaying(track.file)
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { runCatching { TrackLibrary.delete(track) }.isSuccess }
                        if (ok) onChanged() else message = I18n.str(R.string.collection_delete_failed)
                    }
                }) { Text(I18n.str(R.string.s235), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteTrack = null }) { Text(I18n.str(R.string.s105)) } },
        )
    }
    renameTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { renameTrack = null },
            title = { Text(I18n.str(R.string.collection_rename)) },
            text = {
                OutlinedTextField(value = renameValue, onValueChange = { renameValue = it.take(100) },
                    singleLine = true, colors = studioTextFieldColors(), shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(enabled = renameValue.isNotBlank(), onClick = {
                    val updated = track.copy(title = renameValue.trim())
                    renameTrack = null
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { runCatching { TrackLibrary.saveMetadata(updated) }.isSuccess }
                        if (ok) {
                            player.updateMetadata(updated)
                            onChanged()
                        } else message = I18n.str(R.string.collection_rename_failed)
                    }
                }) { Text(I18n.str(R.string.collection_rename)) }
            },
            dismissButton = { TextButton(onClick = { renameTrack = null }) { Text(I18n.str(R.string.s105)) } },
        )
    }

    tagsTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { tagsTrack = null },
            title = { Text(I18n.str(R.string.collection_tags)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(I18n.str(R.string.collection_tags_hint), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = tagsValue, onValueChange = { tagsValue = it.take(700) },
                        singleLine = false, colors = studioTextFieldColors(), shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val updated = track.copy(tags = app.songpress.android.data.TrackTags.parse(tagsValue))
                    tagsTrack = null
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { runCatching { TrackLibrary.saveMetadata(updated) }.isSuccess }
                        if (ok) { player.updateMetadata(updated); onChanged() }
                        else message = I18n.str(R.string.collection_tags_failed)
                    }
                }) { Text(I18n.str(R.string.collection_tags_save)) }
            },
            dismissButton = { TextButton(onClick = { tagsTrack = null }) { Text(I18n.str(R.string.s105)) } },
        )
    }

    val all = tracks.orEmpty()
    val availableTags = remember(all) { app.songpress.android.data.TrackTags.available(all.map { it.tags }) }
    LaunchedEffect(tracks, availableTags) {
        if (tracks != null && selectedTag != null && availableTags.none { it.equals(selectedTag, ignoreCase = true) })
            selectedTag = null
    }
    val visible = remember(all, query, filter, byTitle, selectedTag) {
        all.filter { track ->
            app.songpress.android.data.TrackTags.matches(track.tags, selectedTag) &&
            (filter == 0 || (filter == 1 && !track.imported) || (filter == 2 && track.imported) || (filter == 3 && track.loop != null)) &&
                app.songpress.android.data.TrackSearch.matches(
                    query,
                    if (track.packId == ModelCatalog.magenta.id && track.loop == null) 0 else track.bpm,
                    listOf(track.title, track.style, track.lyrics,
                        if (track.bpm > 0 && (track.packId != ModelCatalog.magenta.id || track.loop != null)) "${track.bpm} BPM" else "",
                        track.musicalKey).plus(track.tags),
                )
        }.let { list -> if (byTitle) list.sortedBy { it.title.lowercase() } else list.sortedByDescending { it.createdAt } }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 840.dp) 2 else 1
        LazyVerticalGrid(columns = GridCells.Fixed(columns), modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(I18n.str(R.string.ui_collection), style = MaterialTheme.typography.headlineMedium)
                    Text(I18n.str(R.string.s229, all.size), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalButton(onClick = { importLauncher.launch(arrayOf("audio/*")) }) {
                    Text(I18n.str(R.string.s230), maxLines = 1)
                }
            }
            OutlinedTextField(value = query, onValueChange = { query = it.take(150) },
                label = { Text(I18n.str(R.string.collection_search)) },
                singleLine = true, colors = studioTextFieldColors(), shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth(),
                leadingIcon = { AppIcon(AppIconKind.Search, MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp) },
                trailingIcon = if (query.isNotBlank()) { { TextButton(onClick = { query = "" }) { Text("×") } } } else null)
            Text(I18n.str(R.string.collection_bpm_range_hint), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(R.string.collection_all, R.string.collection_filter_generated, R.string.collection_filter_imported, R.string.collection_filter_loops)
                    .forEachIndexed { index, label ->
                        androidx.compose.material3.FilterChip(
                            selected = filter == index, onClick = { filter = index },
                            label = { Text(I18n.str(label), maxLines = 1) },
                        )
                    }
            }
            if (availableTags.isNotEmpty()) {
                val allTags = I18n.str(R.string.collection_all_tags)
                // Prefix real tags to avoid a collision with the translated “all tags” label.
                val tagOptions = listOf(allTags) + availableTags.map { "#" + it }
                DropdownField(
                    label = I18n.str(R.string.collection_filter_tag),
                    value = selectedTag?.let { "#" + it } ?: allTags,
                    options = tagOptions,
                    onSelect = { chosen -> selectedTag = if (chosen == allTags) null else chosen.removePrefix("#") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            DropdownField(
                label = I18n.str(R.string.collection_sort),
                value = I18n.str(if (byTitle) R.string.collection_sort_title else R.string.collection_sort_recent),
                options = listOf(I18n.str(R.string.collection_sort_recent), I18n.str(R.string.collection_sort_title)),
                onSelect = { byTitle = it == I18n.str(R.string.collection_sort_title) },
                modifier = Modifier.fillMaxWidth(),
            )
            message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (tracks == null) {
                Text(I18n.str(R.string.collection_loading), style = MaterialTheme.typography.bodyMedium)
            } else if (visible.isEmpty()) {
                Surface(Modifier.fillMaxWidth().padding(vertical = 8.dp), shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppIcon(AppIconKind.Collection, MaterialTheme.colorScheme.primary, size = 36.dp)
                        Text(I18n.str(if (all.isEmpty()) R.string.s231 else R.string.collection_no_results),
                            style = MaterialTheme.typography.titleMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        if (all.isEmpty()) FilledTonalButton(onClick = { importLauncher.launch(arrayOf("audio/*")) }) {
                            Text(I18n.str(R.string.s230))
                        } else TextButton(onClick = { query = ""; filter = 0; selectedTag = null }) { Text(I18n.str(R.string.collection_clear_filters)) }
                    }
                }
            }
                }
            }
            if (visible.isNotEmpty()) {
                    items(visible, key = { it.id }) { track ->
                        val current = player.currentTrack?.id == track.id
                        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, if (current) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CoverArt(track.title, Modifier.size(58.dp).clickable { onPlayTrack(track) }, coverFile = track.coverFile)
                                Column(Modifier.weight(1f).clickable { onPlayTrack(track) }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                    Text(buildString {
                                        append(I18n.str(if (track.imported) R.string.ui_import else R.string.ui_generated))
                                        if (track.durationSec > 0) append(" · " + formatTime((track.durationSec * 1000).toInt()))
                                        if (track.bpm > 0 && (track.packId != ModelCatalog.magenta.id || track.loop != null)) append(" · ${track.bpm} BPM")
                                        track.loop?.let { append(" · " + I18n.str(R.string.loop_bars,it.bars)) }
                                    }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (track.tags.isNotEmpty()) Text(track.tags.joinToString(" · "), maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary)
                                    if (track.style.isNotBlank()) Text(track.style, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                androidx.compose.material3.IconButton(onClick = { onPlayTrack(track) }) {
                                    PlayPauseIcon(current && player.isPlaying, MaterialTheme.colorScheme.primary, size = 24.dp)
                                }
                                IconButton(onClick = { actionTrack = track },
                                    modifier = Modifier.semantics { contentDescription = I18n.str(R.string.collection_actions) }) {
                                    AppIcon(AppIconKind.Dots, MaterialTheme.colorScheme.onSurfaceVariant, size = 22.dp)
                                }
                            }
                        }
                    }
            }
        }
    }
}

@Composable
private fun TrackAction(icon: AppIconKind, label: String, destructive: Boolean = false, onClick: () -> Unit) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 48.dp).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        AppIcon(icon, tint, size = 20.dp)
        Text(label, color = tint, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/**
 * Информация о треке по кнопке «три точки» (0.3.1): формат/битрейт,
 * название, лирика, стиль, модель, шаги, BPM, тональность, seed,
 * длительность и время генерации. Метаданные сохраняются с треком
 * в Collection (JSON рядом с файлом); у старых треков часть полей
 * честно показывается как «не записано».
 */
@Composable
internal fun TrackInfoDialog(track: Track, onDismiss: () -> Unit) {
    val sizeBytes = track.file.length()
    val duration = track.durationSec
    val bitrateKbps = if (duration > 0) {
        (sizeBytes * 8 / duration / 1000).toInt()
    } else 0
    val modelName = when (track.packId) {
        "turbo-2b-q4" -> "ACE-Step 1.5 Turbo 2B Q4_K_M"
        "xl-turbo-q4" -> "ACE-Step 1.5 XL Turbo Q4_K_M"
        "sftturbo50-q4" -> "ACE-Step 1.5 SFT Turbo 50 Q4_K_M"
        "magenta-rt2-small-q8" -> "Magenta RealTime 2 Small Q8_0"
        "ace-step-xl-turbo-online" -> I18n.str(R.string.online_model_name)
        "modelscope-ace-step-xl-sft" -> "ACE-Step 1.5 XL SFT (ModelScope)"
        "" -> if (track.imported) I18n.str(R.string.s236) else I18n.str(R.string.s237)
        else -> track.packId
    }
    val magenta = track.packId == ModelCatalog.magenta.id
    fun orUnknown(value: String) = value.ifBlank { I18n.str(R.string.s237) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(track.title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val format = track.file.extension.uppercase().ifBlank { "?" }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CoverArt(track.title, Modifier.size(64.dp), coverFile = track.coverFile)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(I18n.str(R.string.s238, format) +
                            (if (bitrateKbps > 0) I18n.str(R.string.s239, bitrateKbps) else "") +
                            " · ${formatBytes(sizeBytes)}", style = MaterialTheme.typography.bodyMedium)
                        Text(I18n.str(R.string.s240) +
                            (if (duration > 0) formatTime((duration * 1000).toInt()) else I18n.str(R.string.s237)) +
                            (if (track.requestedDurationSec > 0) I18n.str(R.string.s241, track.requestedDurationSec) else ""))
                    }
                }
                if (!track.imported) {
                HorizontalDivider()
                Text(I18n.str(R.string.s242, modelName), style = MaterialTheme.typography.titleSmall)
                Text(I18n.str(R.string.s244) + orUnknown(track.backend.uppercase()))
                if (!magenta) {
                    Text(I18n.str(R.string.s243) + if (track.inferenceSteps > 0) "${track.inferenceSteps}" else I18n.str(R.string.s237))
                    Text("BPM: " + if (track.bpm > 0) "${track.bpm}" else I18n.str(R.string.s237))
                    Text(I18n.str(R.string.s245) + orUnknown(track.musicalKey))
                } else Text(I18n.str(R.string.pin_not_used_magenta), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Seed: " + if (track.seed >= 0) "${track.seed}" else I18n.str(R.string.s246))
                Text(I18n.str(R.string.s247) +
                    if (track.generationSec > 0) {
                        val m = track.generationSec / 60
                        val sec = track.generationSec % 60
                        if (m > 0) I18n.str(R.string.s248, m, sec) else I18n.str(R.string.s148, sec)
                    } else I18n.str(R.string.s237))
                if (track.instrumental) Text(I18n.str(R.string.s249))
                if (!track.instrumental && !magenta && track.language.isNotBlank()) Text(I18n.str(R.string.s250, track.language))
                }
                track.loop?.let { l ->
                    HorizontalDivider()
                    Text(I18n.str(R.string.loop_suffix), style = MaterialTheme.typography.titleSmall)
                    Text(I18n.str(R.string.loop_details,l.bars,track.bpm,track.musicalKey,l.crossfadeMs,l.startSec))
                }
                track.master?.let { m ->
                    HorizontalDivider()
                    Text(I18n.str(R.string.master_title), style = MaterialTheme.typography.titleSmall)
                    val target = runCatching { app.songpress.android.engine.Mastering.Target.valueOf(m.preset) }.getOrNull()
                    val profile = runCatching { app.songpress.android.engine.Mastering.Profile.valueOf(m.profile) }.getOrNull()
                    if (target != null) Text(masterTargetLabel(target))
                    if (profile != null) Text(masterProfileLabel(profile))
                    Text(masterSummary(m))
                }
                if (track.style.isNotBlank()) {
                    Text(I18n.str(R.string.s251), style = MaterialTheme.typography.titleSmall)
                    Text(track.style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!track.instrumental && !magenta && track.lyrics.isNotBlank()) {
                    Text(I18n.str(R.string.s252), style = MaterialTheme.typography.titleSmall)
                    Text(track.lyrics, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(I18n.str(R.string.s187)) }
        },
    )
}

/**
 * Островок настроек (0.3.6): заголовок над блоком, сам блок — одна
 * карточка, без карточки внутри карточки. Компактно, как просил
 * пользователь: заголовок, блок, следующий заголовок, блок.
 */
@Composable
internal fun SettingsIsland(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp),
        )
        content()
    }
}

/**
 * Пункт корня настроек — как в Leostryx: плоская строка списка,
 * название слева, шеврон справа. Без карточки, иконки, подзаголовка,
 * булавок и «Всех разделов»: каждый раздел в списке ровно один раз.
 */
@Composable
internal fun SettingsListRow(
    title: String,
    icon: AppIconKind,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            AppIcon(icon, MaterialTheme.colorScheme.onPrimaryContainer, size = 22.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        AppIcon(
            AppIconKind.ChevronRight,
            MaterialTheme.colorScheme.onSurfaceVariant,
            size = 20.dp,
        )
    }
}

/**
 * Экран настроек (0.2.4): раньше это был экран «Модели» за безымянной
 * шестерёнкой, и пользователь не мог найти ни настройки, ни лог.
 * Теперь: лог и краш сверху, бэкенд, батарея, модели, версия.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsScreen(
    requestedSection: String?,
    onSectionOpened: () -> Unit,
    player: PlayerController,
    selectedPackId: String,
    onPackChange: (String) -> Unit,
    backend: String,
    onBackendChange: (String) -> Unit,
    inferenceSteps: Int,
    onInferenceStepsChange: (Int) -> Unit,
    modelManager: ModelManager,
    deviceRamBytes: Long,
    xlOverride: Boolean,
    onXlOverrideChange: (Boolean) -> Unit,
    refreshKey: Int,
    downloadingPackId: String?,
    downloadProgress: DownloadProgress?,
    message: String?,
    onDownload: (ModelPack) -> Unit,
    onCancelDownload: () -> Unit,
    onDelete: (ModelPack) -> Unit,
    onSaveFolderChanged: () -> Unit,
    onModelsChanged: () -> Unit,
) {
    var deleteCandidate by remember { mutableStateOf<ModelPack?>(null) }
    deleteCandidate?.let { pack ->
        AlertDialog(onDismissRequest = { deleteCandidate = null },
            title = { Text(I18n.str(R.string.restyle_delete_model)) },
            text = { Text(I18n.str(R.string.restyle_delete_model_body, pack.title)) },
            confirmButton = { TextButton(onClick = { deleteCandidate = null; onDelete(pack) }) {
                Text(I18n.str(R.string.s235), color = MaterialTheme.colorScheme.error)
            } },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text(I18n.str(R.string.s105)) } })
    }
    val freeBytes = remember(refreshKey, downloadingPackId) { modelManager.freeSpaceBytes() }
    val usedBytes = remember(refreshKey, downloadingPackId) {
        modelManager.downloadedBytesOnDisk()
    }

    // 0.3.1 (видео пользователя): настройки разделены по блокам, каждый
    // открывается отдельным экраном: Генерация / Модели / Сохранение и
    // резервное копирование / Обучение. Раньше всё было одной лентой.
    var section by rememberSaveable { mutableStateOf<String?>(null) }
    val sectionScroll = rememberScrollState()
    LaunchedEffect(requestedSection) {
        requestedSection?.let {
            section = it
            onSectionOpened()
        }
    }
    LaunchedEffect(section) {
        if (section == "help") section = null
        sectionScroll.scrollTo(0)
    }
    BackHandler(enabled = section != null) { section = null }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(sectionScroll)
            // Нижний отступ: заголовки и карточки не уходят под навигацию
            // (в видео «Модели» были обрезаны нижней панелью).
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        androidx.compose.runtime.key(section) {
            val sec = section?.takeUnless { it == "help" }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (sec == null) {
                    // Корень настроек — как в Leostryx: серая подпись
                    // «Настройки», дальше плоский список разделов, каждый
                    // один раз, тап открывает подэкран, назад — на один
                    // уровень. «О приложении» отделено линией внизу,
                    // обновления и кофе только внутри него. Обучение —
                    // отдельная вкладка, в настройках не дублируется.
                    Text(
                        I18n.str(R.string.s193),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
                    )
                    Column {
                        SettingsListRow(I18n.str(R.string.s254), AppIconKind.Tune, I18n.str(R.string.restyle_generation_sub)) { section = "generation" }
                        SettingsListRow(I18n.str(R.string.s256), AppIconKind.Grid, I18n.str(R.string.restyle_models_sub)) { section = "models" }
                        SettingsListRow(I18n.str(R.string.cust_title), AppIconKind.Settings, I18n.str(R.string.restyle_custom_sub)) { section = "customization" }
                        SettingsListRow(I18n.str(R.string.s258), AppIconKind.Folder, I18n.str(R.string.restyle_save_sub)) { section = "save" }
                        SettingsListRow(I18n.str(R.string.s262), AppIconKind.Book, I18n.str(R.string.restyle_licenses_sub)) { section = "licenses" }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                        SettingsListRow(I18n.str(R.string.about_title), AppIconKind.Info, I18n.str(R.string.restyle_about_sub)) { section = "about" }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { section = null }
                                .semantics {
                                    contentDescription = I18n.str(R.string.a11y_back)
                                    role = Role.Button
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(AppIconKind.Back, MaterialTheme.colorScheme.onSurface, size = 22.dp)
                        }
                        Text(
                            when (sec) {
                                "generation" -> I18n.str(R.string.s254)
                                "models" -> I18n.str(R.string.s256)
                                "customization" -> I18n.str(R.string.cust_title)
                                "save" -> I18n.str(R.string.s258)
                                "learn" -> I18n.str(R.string.nav_learn)
                                "licenses" -> I18n.str(R.string.s262)
                                "about" -> I18n.str(R.string.about_title)
                                else -> I18n.str(R.string.s193)
                            },
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                    when (sec) {
                        "generation" -> {
                OnlineSettingsCard()
                OfflineFormatSettingsCard()
                // 0.4.1: отключение генерации обложек Vega прямо в
                // настройках генерации (раньше тумблер был только в
                // карточке модели в «Моделях» и его не находили).
                // Выключено — трек сразу готов, обложка процедурная.
                SettingsCard {
                    Text(I18n.str(R.string.vega_card_title), style = MaterialTheme.typography.titleMedium)
                    val coverContext = LocalContext.current
                    var coversEnabled by remember {
                        mutableStateOf(VegaEngine.isEnabled(coverContext))
                    }
                    SwitchRow(
                        title = I18n.str(R.string.vega_enable_title),
                        subtitle = I18n.str(R.string.vega_card_sub),
                        checked = coversEnabled,
                        onCheckedChange = { enabled ->
                            coversEnabled = enabled
                            VegaEngine.setEnabled(coverContext, enabled)
                        },
                    )
                }
                SettingsCard {
                    Text(I18n.str(R.string.s263), style = MaterialTheme.typography.titleMedium)
                    // Выбранный вариант — акцентная заливка и галочка; невыбранный —
                    // нейтральный контур. Раньше было наоборот: выбранный CPU был
                    // серым disabled и выглядел залоченным, а Vulkan подсвечен.
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BackendOption(
                                label = "CPU",
                                hint = I18n.str(R.string.s264),
                                selected = backend == "cpu",
                                modifier = Modifier.weight(1f),
                                onClick = { onBackendChange("cpu") },
                            )
                            BackendOption(
                                label = "Vulkan",
                                hint = I18n.str(R.string.s265),
                                selected = backend == "vulkan",
                                modifier = Modifier.weight(1f),
                                onClick = { onBackendChange("vulkan") },
                            )
                        }
                        Text(
                            if (backend == "vulkan") {
                                I18n.str(R.string.s266)
                            } else {
                                I18n.str(R.string.s267)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        VulkanTestBlock(
                            onFailed = { if (backend == "vulkan") onBackendChange("cpu") },
                        )
                        Text(
                            I18n.str(R.string.vulkan_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            I18n.str(R.string.npu_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            I18n.str(R.string.npu_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                }

                SettingsCard {
                    Text(I18n.str(R.string.s268), style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BackendOption(
                            label = I18n.str(R.string.s269),
                            hint = I18n.str(R.string.s270),
                            selected = inferenceSteps == 8,
                            modifier = Modifier.weight(1f),
                            onClick = { onInferenceStepsChange(8) },
                        )
                        BackendOption(
                            label = I18n.str(R.string.s271),
                            hint = I18n.str(R.string.s272),
                            selected = inferenceSteps == 6,
                            modifier = Modifier.weight(1f),
                            onClick = { onInferenceStepsChange(6) },
                        )
                        BackendOption(
                            label = I18n.str(R.string.s273),
                            hint = I18n.str(R.string.s274),
                            selected = inferenceSteps == 4,
                            modifier = Modifier.weight(1f),
                            onClick = { onInferenceStepsChange(4) },
                        )
                    }
                    Text(
                        I18n.str(R.string.s275),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SettingsCard {
                    Text(I18n.str(R.string.s276), style = MaterialTheme.typography.titleMedium)
                    val soc = if (android.os.Build.VERSION.SDK_INT >= 31)
                        android.os.Build.SOC_MANUFACTURER + " " + android.os.Build.SOC_MODEL
                    else android.os.Build.HARDWARE
                    Text(soc + " · " + formatBytes(deviceRamBytes), style = MaterialTheme.typography.bodyMedium)
                    Text(I18n.str(R.string.restyle_backend_device), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    var showTechnical by rememberSaveable { mutableStateOf(false) }
                    TextButton(onClick = { showTechnical = !showTechnical }) {
                        Text(I18n.str(if (showTechnical) R.string.s295 else R.string.restyle_technical))
                        Spacer(Modifier.width(6.dp))
                        RotatingChevron(showTechnical, MaterialTheme.colorScheme.primary, size = 16.dp)
                    }
                    if (showTechnical) {
                        Text(
                            NativeEngine.info(),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            NativeEngine.cpuFeatures() + " · " + NativeEngine.affinityInfo(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            I18n.str(R.string.s277),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                            SettingsIsland(I18n.str(R.string.diagnostics_title)) {
                                GenerationLogCard()
                            }
                        }
                        "models" -> {
                Text(
                    I18n.str(R.string.s278, formatBytes(deviceRamBytes), formatBytes(usedBytes), formatBytes(freeBytes), modelManager.storageDescription),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Чужие файлы в Download приложение может не видеть через MediaStore:
                // надёжный путь — пользователь сам выбирает папку с .gguf (SAF).
                val settingsContext = LocalContext.current
                val settingsScope = rememberCoroutineScope()
                var importMessage by remember { mutableStateOf<String?>(null) }
                val treeLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocumentTree()
                ) { uri ->
                    if (uri != null) {
                        try {
                            settingsContext.contentResolver.takePersistableUriPermission(
                                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        } catch (e: Exception) { }
                        importMessage = I18n.str(R.string.s279)
                        settingsScope.launch {
                            val result = runCatching { modelManager.importFromTree(uri) }
                            importMessage = result.fold(
                                onSuccess = { count -> if (count > 0) I18n.str(R.string.s280, count) else I18n.str(R.string.s281) },
                                onFailure = { I18n.str(R.string.model_import_failed) + ": " + it.message },
                            )
                            onModelsChanged()
                        }
                    }
                }
                FilledTonalButton(
                    onClick = { treeLauncher.launch(null) },
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(I18n.str(R.string.s282))
                }
                if (importMessage != null) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            importMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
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

                ModelCatalog.allPacks.forEach { pack ->
                    if (pack.id == ModelCatalog.packs.first().id || pack.kind == ModelKind.LLM) {
                        Text(I18n.str(if (pack.kind == ModelKind.LLM) R.string.restyle_models_assist else R.string.restyle_models_audio),
                            style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
                    }
                    val downloaded = remember(refreshKey, downloadingPackId) {
                        modelManager.isPackDownloaded(pack)
                    }
                    val missing = remember(refreshKey, downloadingPackId) {
                        modelManager.missingBytes(pack)
                    }
                    val isDownloading = downloadingPackId == pack.id
                    val ramTooSmall = deviceRamBytes in 1 until pack.minRamBytes
                    SettingsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    pack.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(6.dp))
                                StatusPill(
                                    text = if (downloaded) {
                                        I18n.str(R.string.s283, formatBytes(pack.totalBytes))
                                    } else {
                                        I18n.str(R.string.s284, formatBytes(missing))
                                    },
                                    accent = downloaded,
                                )
                            }
                            Text(
                                I18n.str(pack.subtitleRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            // Компоненты одной компактной строкой вместо трёх строк,
                            // в мягком контейнере внутри карточки.
                            Text(
                                pack.components.joinToString("  ·  ") { component ->
                                    val role = when (component.role) {
                                        ComponentRole.DIT -> "DiT"
                                        ComponentRole.TEXT_ENCODER -> I18n.str(R.string.s285)
                                        ComponentRole.VAE -> "VAE"
                                        ComponentRole.MAGENTA -> I18n.str(R.string.role_magenta)
                                        ComponentRole.LLM -> I18n.str(R.string.role_llm)
                                        ComponentRole.VEGA -> I18n.str(R.string.role_vega)
                                    }
                                    "${if (modelManager.isDownloaded(component)) "✓" else "○"} " +
                                        "$role ${formatBytes(component.sizeBytes)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                            if (pack.components.any { it.role == ComponentRole.TEXT_ENCODER }) {
                                Text(
                                    I18n.str(R.string.model_shared_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (pack.kind == ModelKind.VEGA || pack.kind == ModelKind.LLM) {
                                Text(
                                    I18n.str(
                                        if (pack.kind == ModelKind.VEGA) {
                                            if (downloaded) R.string.vega_ready_hint
                                            else R.string.vega_not_ready_hint
                                        } else {
                                            if (downloaded) R.string.llm_ready_hint
                                            else R.string.llm_not_ready_hint
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (ramTooSmall) {
                                Text(
                                    I18n.str(R.string.s286, formatBytes(pack.minRamBytes), formatBytes(deviceRamBytes)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = xlOverride,
                                        onCheckedChange = onXlOverrideChange,
                                    )
                                    Text(
                                        I18n.str(R.string.s287),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            if (isDownloading && downloadProgress != null) {
                                LinearProgressIndicator(
                                    progress = { downloadProgress.fraction.coerceIn(0f, 1f) },
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        "${(downloadProgress.fraction * 100).toInt()}% · ${downloadProgress.componentName} · " +
                                            "${formatBytes(downloadProgress.downloadedBytes)} / " +
                                            formatBytes(downloadProgress.totalBytes),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedButton(
                                        onClick = onCancelDownload,
                                        shape = MaterialTheme.shapes.medium,
                                    ) {
                                        Text(I18n.str(R.string.s288))
                                    }
                                }
                            } else {
                                // Симметрично у обеих моделей: выбранная — «✓ Используется»
                                // акцентной заливкой, невыбранная — «Использовать» контуром.
                                // Раньше у выбранной Turbo кнопки не было вовсе, только
                                // «Удалить», и логика читалась странно.
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (pack.kind == ModelKind.VEGA || pack.kind == ModelKind.LLM) {
                                        // An assistant is ready or downloadable, but not a music engine.
                                    } else if (pack.id == selectedPackId && !downloaded) {
                                        Text(
                                            I18n.str(R.string.model_selected_download),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else if (pack.id == selectedPackId) {
                                        StatusPill(I18n.str(R.string.s289), accent = true)
                                    } else if (downloaded) {
                                        OutlinedButton(
                                            onClick = { onPackChange(pack.id) },
                                            shape = MaterialTheme.shapes.medium,
                                        ) {
                                            Text(I18n.str(R.string.s290))
                                        }
                                    }
                                    if (!downloaded) {
                                        FilledTonalButton(
                                            onClick = { onDownload(pack) },
                                            enabled = downloadingPackId == null &&
                                                (!ramTooSmall || xlOverride),
                                            shape = MaterialTheme.shapes.medium,
                                        ) { Text(I18n.str(R.string.s291, formatBytes(missing))) }
                                    }
                                    if (modelManager.isDownloaded(pack.dit)) {
                                        TextButton(onClick = { deleteCandidate = pack }) {
                                            Text(
                                                I18n.str(R.string.s235),
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }

                    }
                }

                        }
                        "save" -> {
                            SaveFolderCard(onSaveFolderChanged = onSaveFolderChanged)
                            MigrationCard(modelManager, downloadingPackId != null, onModelsChanged)
                BatteryOptimizationCard()

                        }
                        "customization" -> CustomizationSection(player)
                        "learn" -> HelpCard() // legacy, из настроек убран (вкладка Learn)
                        "licenses" -> {
                            LicensesCard()
                        }
                        "about" -> {
                            AboutSection()
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}


/**
 * Вариант бэкенда: выбранный — акцентная заливка и галочка, невыбранный —
 * нейтральный контур (0.2.7; раньше выбранный был серым disabled).
 */
@Composable
internal fun BackendOption(
    label: String,
    hint: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier
                .heightIn(min = 56.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        ) {
            AppIcon(AppIconKind.Check, MaterialTheme.colorScheme.onPrimaryContainer, size = 16.dp)
            Spacer(Modifier.size(4.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                Text(hint, maxLines = 2, style = MaterialTheme.typography.labelSmall)
            }
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 56.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                Text(hint, maxLines = 2, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** D4: лог генерации — посмотреть последние строки и отправить файл. */
@Composable
internal fun GenerationLogCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var exportError by remember { mutableStateOf(false) }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            saving = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = diagnosticReport(context).toByteArray(Charsets.UTF_8)
                    val resolver = context.contentResolver
                    val output = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
                        ?: resolver.openOutputStream(uri, "w") ?: error("No output stream")
                    output.use { it.write(bytes); it.flush() }
                }
            }
            saving = false
            exportError = result.isFailure
            exportStatus = if (result.isSuccess) I18n.str(R.string.diagnostics_saved)
                else I18n.str(R.string.diagnostics_failed) + ": " + result.exceptionOrNull()?.message
        } else { exportError = false; exportStatus = I18n.str(R.string.diagnostics_cancelled) }
    }
    SettingsCard {
        Text(I18n.str(R.string.s292), style = MaterialTheme.typography.titleMedium)
        Text(I18n.str(R.string.s293), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(I18n.str(R.string.diagnostics_privacy), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
            if (shown != null) shown = null else scope.launch {
                shown = withContext(Dispatchers.IO) { diagnosticReport(context) }
            }
        }) { Text(I18n.str(if (shown == null) R.string.s294 else R.string.s295)) }
        shown?.let {
            SelectionContainer {
                Text(it.takeLast(12000), style = MaterialTheme.typography.bodySmall,
                    fontFamily = StudioMono,
                    modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainer).padding(10.dp))
            }
        }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !saving, onClick = {
            saving = true
            scope.launch {
                val result = withContext(Dispatchers.IO) { runCatching { saveDiagnosticToDownloads(context) } }
                saving = false
                exportError = result.isFailure
                exportStatus = result.fold(
                    onSuccess = { I18n.str(R.string.diagnostics_saved_path, it) },
                    onFailure = {
                        GenLog.log(context, "Diagnostic export failed: ${it.javaClass.simpleName}: ${it.message}")
                        I18n.str(R.string.diagnostics_failed) + ": " + (it.message ?: it.javaClass.simpleName)
                    },
                )
                if (result.isFailure) {
                    // HyperOS and other providers may reject arbitrary text in MediaStore.
                    // SAF lets the user explicitly choose a writable destination.
                    runCatching { saveLauncher.launch("SongLynx-diagnostics-" + System.currentTimeMillis() + ".txt") }
                        .onFailure { exportStatus = I18n.str(R.string.diagnostics_failed) + ": " + it.message }
                }
            }
        }) { Text(I18n.str(R.string.diagnostics_save)) }
        TextButton(modifier = Modifier.fillMaxWidth(), enabled = !saving, onClick = {
            runCatching { saveLauncher.launch("SongLynx-diagnostics-" + System.currentTimeMillis() + ".txt") }
                .onFailure { exportStatus = I18n.str(R.string.diagnostics_failed) + ": " + it.message }
        }) { Text(I18n.str(R.string.diagnostics_choose)) }
        exportStatus?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = if (exportError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) }
        FilledTonalButton(modifier = Modifier.fillMaxWidth(), onClick = { shareLog(context) }) {
            Text(I18n.str(R.string.diagnostics_share))
        }
    }
}

/**
 * HyperOS агрессивно убивает фон: генерация идёт в foreground service,
 * но без исключения из оптимизации батареи система может её прибить.
 */
@Composable
internal fun BatteryOptimizationCard() {
    val context = LocalContext.current
    var ignoring by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    SettingsCard {
        Text(I18n.str(R.string.s296), style = MaterialTheme.typography.titleMedium)
            Text(
                if (ignoring) {
                    I18n.str(R.string.s297)
                } else {
                    I18n.str(R.string.s298)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!ignoring) {
                Button(
                    shape = MaterialTheme.shapes.medium,
                    onClick = {
                    val intent = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}"),
                    )
                    try {
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        context.startActivity(
                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        )
                    }
                    },
                ) { Text(I18n.str(R.string.s299)) }
                TextButton(onClick = {
                    ignoring = isIgnoringBatteryOptimizations(context)
                }) { Text(I18n.str(R.string.s300)) }
            }
    }
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(PowerManager::class.java) ?: return false
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

/**
 * Отправить лог генерации (и краш, если был) одним файлом.
 * Вызывается из настроек и из диалога прошлого краша.
 */
private fun saveDiagnosticToDownloads(context: Context): String {
    val resolver = context.contentResolver
    val store = android.provider.MediaStore.Downloads.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val name = "SongLynx-diagnostics-" + System.currentTimeMillis() + ".txt"
    val bytes = diagnosticReport(context).toByteArray(Charsets.UTF_8)
    val values = android.content.ContentValues().apply {
        put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name)
        put(android.provider.MediaStore.Downloads.MIME_TYPE, "text/plain")
        put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/SongLynx/Logs/")
        put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
    }
    val uri = resolver.insert(store, values) ?: error("Downloads storage unavailable")
    try {
        resolver.openOutputStream(uri, "w")?.use { it.write(bytes) } ?: error("No output stream")
        val reportedSize = runCatching { resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull()
        if (reportedSize != null && reportedSize >= 0L) check(reportedSize == bytes.size.toLong()) { "Incomplete diagnostic file" }
        val complete = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
        }
        check(resolver.update(uri, complete, null, null) == 1) { "Could not publish diagnostic file" }
        val actual = runCatching {
            resolver.query(uri, arrayOf(android.provider.MediaStore.Downloads.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else name }
        }.getOrNull() ?: name
        return "Download/SongLynx/Logs/$actual"
    } catch (e: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        throw e
    }
}

private fun diagnosticReport(context: Context): String = buildString {
    val build = android.os.Build.VERSION.SDK_INT
    val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
    appendLine("SongLynx " + pkg.versionName)
    appendLine("Device: " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL)
    if (build >= 31) appendLine("SoC: " + android.os.Build.SOC_MANUFACTURER + " " + android.os.Build.SOC_MODEL)
    appendLine("Android " + android.os.Build.VERSION.RELEASE + " / API " + build)
    appendLine("ABI: " + android.os.Build.SUPPORTED_ABIS.joinToString())
    appendLine(NativeEngine.cpuFeatures())
    appendLine(NativeEngine.affinityInfo())
    appendLine(GenLog.memorySnapshot(context).format())
    appendLine()
    if (build >= 30) {
        appendLine("=== ANDROID PROCESS EXIT HISTORY ===")
        runCatching {
            val am = context.getSystemService(android.app.ActivityManager::class.java)
            am?.getHistoricalProcessExitReasons(context.packageName, 0, 5)?.forEach { info ->
                val reason = when (info.reason) {
                    android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
                    android.app.ApplicationExitInfo.REASON_CRASH -> "JAVA_CRASH"
                    android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "NATIVE_CRASH"
                    android.app.ApplicationExitInfo.REASON_ANR -> "ANR"
                    android.app.ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
                    android.app.ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
                    android.app.ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
                    android.app.ApplicationExitInfo.REASON_OTHER -> "OTHER"
                    android.app.ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
                    else -> "UNKNOWN"
                }
                appendLine("time=${info.timestamp} reason=$reason (${info.reason}) status=${info.status} importance=${info.importance} pss=${info.pss}kB rss=${info.rss}kB")
            }
        }.onFailure { appendLine("Exit history unavailable: ${it.javaClass.simpleName}") }
        appendLine()
    }
    val crash = app.songpress.android.service.CrashLog.file(context)
    if (crash.isFile) {
        appendLine(I18n.str(R.string.s302))
        appendLine(runCatching { crash.readText().takeLast(131072) }.getOrDefault(""))
    }
    appendLine(I18n.str(R.string.s303))
    val log = GenLog.file(context)
    appendLine(if (log.isFile) runCatching { log.readText().takeLast(524288) }.getOrDefault("")
        else I18n.str(R.string.s304))
}

internal fun shareLog(context: Context) {
    try {
        val combined = java.io.File(context.cacheDir, "SongLynx-diagnostics-" + System.currentTimeMillis() + ".txt")
        context.cacheDir.listFiles()?.filter { it.name.startsWith("SongLynx-diagnostics-") &&
            System.currentTimeMillis() - it.lastModified() > 86400000L }?.forEach { it.delete() }
        combined.writeText(diagnosticReport(context))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", combined)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri("SongLynx diagnostics", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, I18n.str(R.string.s305)))
    } catch (e: Exception) {
        Toast.makeText(context, I18n.str(R.string.diagnostics_failed), Toast.LENGTH_LONG).show()
    }
}

internal fun shareTrack(context: Context, track: Track) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        track.file,
    )
    val mime = when (track.file.extension.lowercase()) {
        "wav" -> "audio/wav"
        "mp3" -> "audio/mpeg"
        "m4a", "aac" -> "audio/mp4"
        "ogg" -> "audio/ogg"
        "flac" -> "audio/flac"
        else -> "audio/*"
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TITLE, track.title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, I18n.str(R.string.s306)))
}

/**
 * Сохранить трек в папку на накопителе (0.2.9): по умолчанию
 * Download/SongPress, либо папка из настроек (SAF). Подтверждение —
 * тост с фактическим путём; шаринг отдельной кнопкой (shareTrack).
 */
internal fun saveTrackToFolder(
    context: Context,
    scope: CoroutineScope,
    track: Track,
) {
    Toast.makeText(
        context,
        I18n.str(R.string.s307, TrackExport.folderLabel(context)),
        Toast.LENGTH_SHORT,
    ).show()
    scope.launch(Dispatchers.IO) {
        val result = TrackExport.save(context, track)
        withContext(Dispatchers.Main) {
            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
        }
    }
}

/**
 * Папка сохранения треков (0.2.9): по умолчанию Download/SongPress,
 * можно выбрать свою через SAF (разрешение persistable read+write).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SaveFolderCard(onSaveFolderChanged: () -> Unit) {
    val context = LocalContext.current
    var label by remember { mutableStateOf(TrackExport.folderLabel(context)) }
    var custom by remember { mutableStateOf(TrackExport.hasCustomFolder(context)) }
    var error by remember { mutableStateOf<String?>(null) }
    val treeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            if (TrackExport.rememberFolder(context, uri)) {
                label = TrackExport.folderLabel(context)
                custom = TrackExport.hasCustomFolder(context)
                error = null
                onSaveFolderChanged()
            } else {
                error = I18n.str(R.string.s308)
            }
        }
    }
    SettingsCard {
        Text(I18n.str(R.string.s309), style = MaterialTheme.typography.titleMedium)
        Text(
            I18n.str(R.string.s310, label),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (error != null) {
            Text(
                error!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilledTonalButton(
                onClick = { treeLauncher.launch(null) },
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(I18n.str(R.string.s311))
            }
            if (custom) {
                OutlinedButton(
                    onClick = {
                        TrackExport.resetFolder(context)
                        label = TrackExport.folderLabel(context)
                        custom = false
                        error = null
                        onSaveFolderChanged()
                    },
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(I18n.str(R.string.s312))
                }
            }
        }
    }
}


/**
 * Обучение/справка: что значит каждый компонент Compose и настроек
 * и как он влияет на звучание. Пункт — длинная полоска-заголовок на всю
 * ширину; по нажатию разворачивается: под заголовком иллюстрация
 * (0.3.2, растровые learn_* без текста, Canvas-диаграммы убраны),
 * под ней описание.
 */
private data class HelpItem(val titleRes: Int, val bodyRes: Int, val imageRes: Int, val practiceRes: Int)

@Composable
internal fun LearningScreen() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(I18n.str(R.string.nav_learn), style = MaterialTheme.typography.headlineLarge)
        Image(painterResource(R.drawable.songlynx_banner), "SongLynx",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().aspectRatio(8f / 3f).clip(MaterialTheme.shapes.large))
        HelpCard()
    }
}

@Composable
internal fun HelpCard() {
    val items = listOf(
        HelpItem(R.string.s313, R.string.s314, R.drawable.learn_sound, R.string.practice_sound),
        HelpItem(R.string.s317, R.string.s318, R.drawable.learn_lyrics, R.string.practice_lyrics),
        HelpItem(R.string.s203, R.string.s319, R.drawable.learn_language, R.string.practice_language),
        HelpItem(R.string.ui_instrumental, R.string.s320, R.drawable.learn_instrumental, R.string.practice_instrumental),
        HelpItem(R.string.s321, R.string.s322, R.drawable.learn_duration, R.string.practice_duration),
        HelpItem(R.string.s323, R.string.s324, R.drawable.learn_tempo, R.string.practice_tempo),
        HelpItem(R.string.s325, R.string.s326, R.drawable.learn_key, R.string.practice_key),
        HelpItem(R.string.s315, R.string.s316, R.drawable.learn_seed, R.string.practice_seed),
        HelpItem(R.string.s327, R.string.s328, R.drawable.learn_model, R.string.practice_model),
        HelpItem(R.string.s329, R.string.s330, R.drawable.learn_backend, R.string.practice_backend),
        HelpItem(R.string.s331, R.string.s332, R.drawable.learn_steps, R.string.practice_steps),
        HelpItem(R.string.s333, R.string.s334, R.drawable.learn_example, R.string.practice_example),
    )
    var expanded by rememberSaveable { mutableStateOf(-1) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(I18n.str(R.string.learn_intro), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        items.forEachIndexed { index, item ->
            if (index == 0 || index == 5 || index == 8) Text(
                I18n.str(if (index == 0) R.string.learn_group_creative else if (index == 5) R.string.learn_group_music else R.string.learn_group_engine),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 8.dp, bottom = 3.dp))
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, if (expanded == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(Modifier.fillMaxWidth().clickable { expanded = if (expanded == index) -1 else index }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (expanded != index) Image(painterResource(item.imageRes), contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(66.dp, 44.dp).clip(MaterialTheme.shapes.small))
                        Text(I18n.str(item.titleRes), style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f))
                        RotatingChevron(expanded == index, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (expanded == index) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Image(painterResource(item.imageRes), I18n.str(item.titleRes), contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp)))
                        Text(I18n.str(item.bodyRes), style = MaterialTheme.typography.bodyMedium)
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(I18n.str(R.string.learn_try), style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(I18n.str(item.practiceRes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Лицензии движков и весов (0.3.1): только свободные, с атрибуцией. */
@Composable
internal fun LicensesCard() {
    SettingsCard {
        Text(I18n.str(R.string.s342), style = MaterialTheme.typography.titleMedium)
        Text(
            I18n.str(R.string.s343),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("ACE-Step 1.5 — MIT", style = MaterialTheme.typography.titleSmall)
        Text(
            I18n.str(R.string.s344),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("acestep.cpp — MIT", style = MaterialTheme.typography.titleSmall)
        Text(
            I18n.str(R.string.s345),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Qwen3-Embedding-0.6B — Apache 2.0", style = MaterialTheme.typography.titleSmall)
        Text(
            I18n.str(R.string.s346),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Magenta RealTime 2 — CC BY 4.0", style = MaterialTheme.typography.titleSmall)
        Text(
            I18n.str(R.string.s347),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Qwen2.5-1.5B-Instruct — Apache 2.0", style = MaterialTheme.typography.titleSmall)
        Text(I18n.str(R.string.llm_license_qwen), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("llama.cpp — MIT", style = MaterialTheme.typography.titleSmall)
        Text(I18n.str(R.string.llm_license_llamacpp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Segmind Vega — Apache 2.0", style = MaterialTheme.typography.titleSmall)
        Text(I18n.str(R.string.vega_license), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("stable-diffusion.cpp — MIT", style = MaterialTheme.typography.titleSmall)
        Text(I18n.str(R.string.vega_license_sd), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider()
        Text(I18n.str(R.string.restyle_fonts_license), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            I18n.str(R.string.s348),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Безопасный тест Vulkan (0.2.8): генерация 10 с одной кнопкой,
 * coopmat отключён для Mali, при краше/таймауте автооткат на CPU.
 * Vulkan бэкендом по умолчанию не становится.
 */
@Composable
internal fun VulkanTestBlock(onFailed: () -> Unit) {
    val context = LocalContext.current
    val status by VulkanTest.statusFlow.collectAsState()
    var startError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(status.state) {
        if (status.state == VulkanTestState.FAILED) onFailed()
    }
    Spacer(Modifier.height(4.dp))
    Text(
        if (status.state == VulkanTestState.NOT_TESTED) I18n.str(R.string.s109)
        else status.message,
        style = MaterialTheme.typography.bodySmall,
        color = if (status.state == VulkanTestState.FAILED) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
    val cpu = status.cpuStep
    val vk = status.vulkanStep
    if (cpu != null || vk != null) {
        Text(
            I18n.str(R.string.s349) +
                (cpu?.let { I18n.str(R.string.s350, it.stepSecPer10SecAudio) } ?: I18n.str(R.string.s351)) +
                " · " +
                (vk?.let { I18n.str(R.string.s352, it.stepSecPer10SecAudio) }
                    ?: I18n.str(R.string.s353)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (startError != null) {
        Text(
            startError!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (status.state == VulkanTestState.RUNNING) {
            OutlinedButton(
                onClick = { VulkanTest.cancel(context) },
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(I18n.str(R.string.s354))
            }
        } else {
            FilledTonalButton(
                onClick = {
                    startError = VulkanTest.start(context)
                },
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(
                    if (status.state == VulkanTestState.NOT_TESTED) {
                        I18n.str(R.string.s355)
                    } else {
                        I18n.str(R.string.s356)
                    }
                )
            }
        }
    }
    Text(
        I18n.str(R.string.s357),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Кастомизация (0.3.6): островки с заголовками над блоками. Каждый
 * выбор применяется сразу ко всему приложению и сохраняется
 * (Customization). Язык интерфейса переехал сюда из главного списка.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomizationSection(player: PlayerController) {
    val context = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text(I18n.str(R.string.cust_reset)) },
        text = { Text(I18n.str(R.string.cust_reset_sub)) },
        confirmButton = { TextButton(onClick = {
            confirmReset = false
            Customization.resetAll()
            player.refreshNormalization()
        }) { Text(I18n.str(R.string.cust_reset)) } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(I18n.str(R.string.s105)) } },
    )
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsIsland(I18n.str(R.string.settings_language_title)) {
            SettingsCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BackendOption(
                        label = "Русский",
                        hint = "RU",
                        selected = I18n.lang == "ru",
                        modifier = Modifier.weight(1f),
                        onClick = { I18n.setLanguage(context, "ru") },
                    )
                    BackendOption(
                        label = "English",
                        hint = "EN",
                        selected = I18n.lang == "en",
                        modifier = Modifier.weight(1f),
                        onClick = { I18n.setLanguage(context, "en") },
                    )
                }
            }
        }

        SettingsIsland(I18n.str(R.string.cust_player)) {
            SettingsCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PlayerStylePreview(
                        dark = true,
                        label = I18n.str(R.string.cust_player_dark),
                        subtitle = I18n.str(R.string.cust_player_dark_sub),
                        selected = Customization.playerStyle ==
                            Customization.PLAYER_DARK,
                        modifier = Modifier.weight(1f),
                    ) { Customization.updatePlayerStyle(Customization.PLAYER_DARK) }
                    PlayerStylePreview(
                        dark = false,
                        label = I18n.str(R.string.cust_player_light),
                        subtitle = I18n.str(R.string.cust_player_light_sub),
                        selected = Customization.playerStyle ==
                            Customization.PLAYER_LIGHT,
                        modifier = Modifier.weight(1f),
                    ) { Customization.updatePlayerStyle(Customization.PLAYER_LIGHT) }
                }
                Text(
                    I18n.str(R.string.cust_viz),
                    style = MaterialTheme.typography.titleSmall,
                )
                ChoiceChips(
                    options = listOf(
                        Customization.VIZ_WAVEFORM to I18n.str(R.string.cust_viz_waveform),
                        Customization.VIZ_SPECTRUM to I18n.str(R.string.cust_viz_spectrum),
                        Customization.VIZ_SLIDER to I18n.str(R.string.cust_viz_slider),
                    ),
                    selected = Customization.visualization,
                    onSelect = { Customization.updateVisualization(it) },
                )
                Text(
                    I18n.str(R.string.cust_viz_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SettingsIsland(I18n.str(R.string.cust_theme)) {
            SettingsCard {
                ChoiceChips(
                    options = listOf(
                        Customization.THEME_SYSTEM to I18n.str(R.string.cust_theme_system),
                        Customization.THEME_DARK to I18n.str(R.string.cust_theme_dark),
                        Customization.THEME_LIGHT to I18n.str(R.string.cust_theme_light),
                    ),
                    selected = Customization.themeMode,
                    onSelect = { Customization.updateThemeMode(it) },
                )
                Text(
                    I18n.str(R.string.cust_accent),
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AccentPalettes.forEach { palette ->
                        val selected = Customization.accentId == palette.id &&
                            !Customization.coverTheme
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(palette.primary, palette.secondary),
                                    ),
                                )
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = CircleShape,
                                )
                                .semantics { this.selected = selected; contentDescription = palette.id }
                                .clickable(role = Role.RadioButton) {
                                    Customization.updateAccentId(palette.id)
                                    Customization.updateCoverTheme(false)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                AppIcon(AppIconKind.Check, if (colorLuminance(palette.secondary) > 0.55f) Color.Black else Color.White, size = 20.dp)
                            }
                        }
                    }
                }
                SwitchRow(
                    title = I18n.str(R.string.cust_cover_theme),
                    subtitle = I18n.str(R.string.cust_cover_theme_sub),
                    checked = Customization.coverTheme,
                    onCheckedChange = { Customization.updateCoverTheme(it) },
                )
            }
        }

        SettingsIsland(I18n.str(R.string.cust_font)) {
            SettingsCard {
                ChoiceChips(
                    options = listOf(
                        Customization.FONT_SANS to I18n.str(R.string.cust_font_sans),
                        Customization.FONT_SERIF to I18n.str(R.string.cust_font_serif),
                        Customization.FONT_MONO to I18n.str(R.string.cust_font_mono),
                    ),
                    selected = Customization.fontFamily,
                    onSelect = { Customization.updateFontFamily(it) },
                )
                SliderRow(
                    label = I18n.str(R.string.cust_font_size),
                    value = Customization.fontScale,
                    range = 0.85f..1.30f,
                    onChange = { Customization.updateFontScale(it) },
                )
                Text(
                    I18n.str(R.string.cust_font_weight),
                    style = MaterialTheme.typography.titleSmall,
                )
                ChoiceChips(
                    options = listOf(
                        "-1" to I18n.str(R.string.cust_weight_light),
                        "0" to I18n.str(R.string.cust_weight_normal),
                        "1" to I18n.str(R.string.cust_weight_bold),
                    ),
                    selected = Customization.fontWeightDelta.toString(),
                    onSelect = { Customization.updateFontWeightDelta(it.toInt()) },
                )
            }
        }

        SettingsIsland(I18n.str(R.string.cust_interface)) {
            SettingsCard {
                Text(
                    I18n.str(R.string.cust_density),
                    style = MaterialTheme.typography.titleSmall,
                )
                ChoiceChips(
                    options = listOf(
                        Customization.DENSITY_COMPACT to
                            I18n.str(R.string.cust_density_compact),
                        Customization.DENSITY_STANDARD to
                            I18n.str(R.string.cust_density_standard),
                        Customization.DENSITY_COMFORTABLE to
                            I18n.str(R.string.cust_density_comfortable),
                    ),
                    selected = Customization.density,
                    onSelect = { Customization.updateDensity(it) },
                )
                Text(
                    I18n.str(R.string.cust_corners),
                    style = MaterialTheme.typography.titleSmall,
                )
                ChoiceChips(
                    options = listOf(
                        Customization.CORNERS_SHARP to I18n.str(R.string.cust_corners_sharp),
                        Customization.CORNERS_SOFT to I18n.str(R.string.cust_corners_soft),
                        Customization.CORNERS_ROUND to I18n.str(R.string.cust_corners_round),
                    ),
                    selected = Customization.corners,
                    onSelect = { Customization.updateCorners(it) },
                )
                SliderRow(
                    label = I18n.str(R.string.cust_ui_scale),
                    value = Customization.uiScale,
                    range = 0.85f..1.15f,
                    onChange = { Customization.updateUiScale(it) },
                )
                HorizontalDivider()
                Text(I18n.str(R.string.restyle_preview), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CoverArt("SongLynx", Modifier.size(44.dp))
                        Column(Modifier.weight(1f)) {
                            Text("SongLynx", style = MaterialTheme.typography.titleLarge)
                            Text("120 BPM · C major", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(I18n.str(R.string.ui_generated), accent = true)
                    }
                }
            }
        }

        SettingsIsland(I18n.str(R.string.cust_sound)) {
            SettingsCard {
                SwitchRow(
                    title = I18n.str(R.string.cust_normalize),
                    subtitle = I18n.str(R.string.cust_normalize_sub),
                    checked = Customization.normalizeVolume,
                    onCheckedChange = {
                        Customization.updateNormalizeVolume(it)
                        player.refreshNormalization()
                    },
                )
                Text(
                    I18n.str(R.string.cust_sleep),
                    style = MaterialTheme.typography.titleSmall,
                )
                ChoiceChips(
                    options = listOf(0, 5, 10, 15, 30, 60).map { minutes ->
                        minutes.toString() to if (minutes == 0) {
                            I18n.str(R.string.cust_sleep_off)
                        } else {
                            I18n.str(R.string.cust_sleep_min, minutes)
                        }
                    },
                    selected = player.sleepMinutes.toString(),
                    onSelect = { player.setSleepTimer(it.toInt()) },
                )
                val endsAt = player.sleepEndsAtMs
                if (endsAt != null) {
                    var remainingMs by remember(endsAt) {
                        mutableStateOf(
                            (endsAt - System.currentTimeMillis()).coerceAtLeast(0L),
                        )
                    }
                    LaunchedEffect(endsAt) {
                        while (true) {
                            remainingMs =
                                (endsAt - System.currentTimeMillis()).coerceAtLeast(0L)
                            delay(1000)
                        }
                    }
                    Text(
                        I18n.str(
                            R.string.cust_sleep_remaining,
                            formatTime(remainingMs.toInt()),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    I18n.str(R.string.cust_sleep_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        OutlinedButton(
            onClick = { confirmReset = true },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(I18n.str(R.string.cust_reset))
        }
        Text(
            I18n.str(R.string.cust_reset_sub),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Мини-превью стиля плеера: тёмная волна или светлая карточка с лирикой. */
@Composable
private fun PlayerStylePreview(
    dark: Boolean,
    label: String,
    subtitle: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val fg = if (dark) Color.White else Color(0xFF17141F)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(
                    if (dark) {
                        Brush.verticalGradient(
                            listOf(Color(0xFF241A3E), Color(0xFF0D0A14)),
                        )
                    } else {
                        Brush.verticalGradient(listOf(Color.White, Color.White))
                    },
                )
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = MaterialTheme.shapes.medium,
                )
                .clickable { onClick() }
                .padding(10.dp),
        ) {
            if (dark) {
                Canvas(Modifier.fillMaxSize()) {
                    val bars = listOf(
                        0.3f, 0.55f, 0.8f, 0.45f, 0.95f, 0.6f, 0.35f,
                        0.75f, 0.5f, 0.9f, 0.4f, 0.65f, 0.3f, 0.55f,
                    )
                    val slot = size.width / bars.size
                    bars.forEachIndexed { index, fraction ->
                        val h = size.height * 0.62f * fraction
                        drawRoundRect(
                            color = if (index < 6) {
                                Color(0xFFB32AC1)
                            } else {
                                Color.White.copy(alpha = 0.3f)
                            },
                            topLeft = androidx.compose.ui.geometry.Offset(
                                index * slot + slot * 0.2f,
                                size.height * 0.72f - h / 2,
                            ),
                            size = androidx.compose.ui.geometry.Size(slot * 0.6f, h),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                                slot * 0.3f,
                            ),
                        )
                    }
                    drawCircle(
                        Color(0xFF7536E8),
                        radius = size.minDimension * 0.16f,
                        center = androidx.compose.ui.geometry.Offset(
                            size.width * 0.22f, size.height * 0.24f,
                        ),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF7536E8), Color(0xFFB32AC1)),
                                    ),
                                ),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(fg.copy(alpha = 0.75f)),
                            )
                            Box(
                                Modifier
                                    .fillMaxWidth(0.5f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(fg.copy(alpha = 0.35f)),
                            )
                        }
                    }
                    repeat(3) { line ->
                        Box(
                            Modifier
                                .fillMaxWidth(if (line == 2) 0.55f else 0.92f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(fg.copy(alpha = 0.28f)),
                        )
                    }
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        AppIconKind.Check,
                        MaterialTheme.colorScheme.onPrimary,
                        size = 14.dp,
                    )
                }
            }
        }
        Text(label, style = MaterialTheme.typography.titleSmall)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceChips(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            androidx.compose.material3.FilterChip(
                shape = MaterialTheme.shapes.small,
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label, maxLines = 2) },
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        Text(
            "${(value * 100).toInt()}%",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    Slider(
        value = value,
        onValueChange = onChange,
        valueRange = range,
        modifier = Modifier.fillMaxWidth(),
    )
}


@Composable
private fun OfflineFormatSettingsCard() {
    val context = LocalContext.current
    var format by remember { mutableStateOf(app.songpress.android.engine.LocalAudioFormat.get(context)) }
    SettingsCard {
        Text(I18n.str(R.string.offline_format_title), style = MaterialTheme.typography.titleMedium)
        Text(I18n.str(R.string.offline_format_hint), style = MaterialTheme.typography.bodySmall)
        ChoiceChips(options = listOf("wav" to "WAV", "flac" to "FLAC", "mp3" to "MP3 320 kbps"),
            selected = format, onSelect = {
                app.songpress.android.engine.LocalAudioFormat.set(context, it)
                format = it
            })
        Text(I18n.str(R.string.offline_format_fallback), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun OnlineSettingsCard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val engine = app.songpress.android.engine.OnlineEngine
    var provider by remember { mutableStateOf(engine.provider(context)) }
    var hfToken by remember { mutableStateOf(engine.hfToken(context)) }
    var modelScopeToken by remember { mutableStateOf("") }
    var host by remember { mutableStateOf(engine.host(context)) }
    var saved by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf(false) }
    val isModelScope = provider == engine.PROVIDER_MODELSCOPE
    SettingsCard {
        Text(I18n.str(R.string.online_settings_title), style = MaterialTheme.typography.titleMedium)
        Text(I18n.str(R.string.online_provider), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !isModelScope, onClick = {
                provider = engine.PROVIDER_HF; engine.setProvider(context, provider); saved = false
            }, label = { Text("Hugging Face") })
            FilterChip(selected = isModelScope, onClick = {
                provider = engine.PROVIDER_MODELSCOPE; engine.setProvider(context, provider); saved = false
            }, label = { Text("ModelScope") })
        }
        if (isModelScope) {
            Text(I18n.str(R.string.modelscope_description), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                value = modelScopeToken, onValueChange = { modelScopeToken = it.trim(); saved = false },
                label = { Text(I18n.str(R.string.modelscope_token_label)) }, singleLine = true,
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                colors = studioTextFieldColors(), shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(I18n.str(if (runCatching { engine.modelScopeToken(context).isNotBlank() }.getOrDefault(false))
                R.string.modelscope_token_present else R.string.modelscope_token_missing), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    saveError = runCatching { require(modelScopeToken.isNotBlank()); engine.saveModelScopeToken(context, modelScopeToken) }.isFailure
                    if (!saveError) { modelScopeToken = ""; saved = true }
                }) { Text(I18n.str(R.string.modelscope_save_token)) }
                OutlinedButton(onClick = {
                    saveError = runCatching { engine.saveModelScopeToken(context, "") }.isFailure
                    if (!saveError) { modelScopeToken = ""; saved = true }
                }) { Text(I18n.str(R.string.modelscope_delete_token)) }
            }
        } else {
            Text(I18n.str(R.string.online_note), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = hfToken, onValueChange = { hfToken = it.trim(); saved = false },
                label = { Text(I18n.str(R.string.online_token_label)) }, singleLine = true,
                colors = studioTextFieldColors(), shape = MaterialTheme.shapes.medium,
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            Text(I18n.str(R.string.online_token_hint), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = host, onValueChange = { host = it.trim(); saved = false },
                label = { Text(I18n.str(R.string.online_space_label)) }, colors = studioTextFieldColors(),
                shape = MaterialTheme.shapes.medium, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text(I18n.str(R.string.online_space_hint), style = MaterialTheme.typography.bodySmall)
            Button(onClick = { engine.saveSettings(context, hfToken, host); host = engine.host(context); saved = true }) {
                Text(I18n.str(R.string.online_saved))
            }
        }
        if (saved) Text(I18n.str(R.string.online_saved), color = MaterialTheme.colorScheme.primary)
        if (saveError) Text(I18n.str(R.string.modelscope_token_error), color = MaterialTheme.colorScheme.error)
    }
}
