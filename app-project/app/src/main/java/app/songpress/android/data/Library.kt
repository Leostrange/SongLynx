package app.songpress.android.data

import android.content.Context
import android.util.AtomicFile
import java.util.UUID
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONObject
import org.json.JSONArray
import java.io.File

data class MasterDetails(
    val preset: String,
    val profile: String,
    val targetLufs: Double,
    val beforeLufs: Double,
    val afterLufs: Double,
    val beforeTruePeak: Double,
    val afterTruePeak: Double,
    val sourceId: String,
)

data class LoopDetails(val bars: Int, val crossfadeMs: Int, val startSec: Double, val sourceId: String = "")

data class Track(
    val id: String,
    val title: String,
    val file: File,
    val style: String = "",
    val lyrics: String = "",
    val seed: Long = -1L,
    /** Фактическая длительность файла, с (после обрезки тихого хвоста). */
    val durationSec: Double = 0.0,
    /** Длительность до обрезки тихого хвоста, с; 0 — хвост не резался. */
    val trimmedFromSec: Double = 0.0,
    val packId: String = "",
    val bpm: Int = 0,
    val musicalKey: String = "",
    val createdAt: Long = 0L,
    val imported: Boolean = false,
    /** Метаданные генерации для «три точки → информация о треке» (0.3.1). */
    val inferenceSteps: Int = 0,
    val backend: String = "",
    /** Сколько секунд заняла генерация на устройстве; 0 — неизвестно. */
    val generationSec: Long = 0L,
    val language: String = "",
    val instrumental: Boolean = false,
    val requestedDurationSec: Int = 0,
    /** Имя файла обложки рядом с аудио (<имя трека>.cover.png); пусто — обложки нет. */
    val coverFileName: String = "",
    val master: MasterDetails? = null,
    val loop: LoopDetails? = null,
    val tags: List<String> = emptyList(),
) {
    /** Сгенерированная обложка (Vega), если файл реально лежит рядом с треком. */
    val coverFile: File?
        get() = coverFileName.takeIf { it.isNotBlank() }
            ?.let { File(file.parentFile, it) }
            ?.takeIf { it.isFile && it.length() > 0L }
}

/**
 * Библиотека треков: аудиофайлы в filesDir/tracks + JSON-метаданные рядом
 * (<имя>.json). Без базы данных — на этом этапе хватает файловой системы.
 */
object TrackLibrary {
    private val audioExtensions = setOf("wav", "mp3", "m4a", "ogg", "flac", "aac")

    fun tracksDir(context: Context): File =
        File(context.filesDir, "tracks").apply { mkdirs() }

    fun list(context: Context): List<Track> {
        val dir = tracksDir(context)
        val files = dir.listFiles()
            ?.filter { it.isFile && it.extension.lowercase() in audioExtensions }
            ?: return emptyList()
        return files.map { file -> readTrack(file) }
            .sortedByDescending { it.createdAt }
    }

    /** Validate exact RIFF boundaries, including the complete PCM data chunk. */
    fun completeWavDuration(file: File): Double? = runCatching {
        java.io.RandomAccessFile(file, "r").use { input ->
            fun fourCC(): String = ByteArray(4).also(input::readFully).toString(Charsets.US_ASCII)
            fun u32(): Long = Integer.reverseBytes(input.readInt()).toLong() and 0xffffffffL
            fun u16(): Int = java.lang.Short.reverseBytes(input.readShort()).toInt() and 0xffff
            if (input.length() < 44 || fourCC() != "RIFF") return@use null
            val end = 8 + u32()
            if (end != input.length() || fourCC() != "WAVE") return@use null
            var rate = 0L
            var align = 0
            var data = 0L
            while (input.filePointer + 8 <= end) {
                val kind = fourCC()
                val size = u32()
                val start = input.filePointer
                if (size > end - start) return@use null
                if (kind == "fmt " && size >= 16) {
                    val format = u16()
                    val channels = u16()
                    rate = u32()
                    u32()
                    align = u16()
                    val bits = u16()
                    if (format != 1 || channels !in 1..2 || bits != 16 || align != channels * 2)
                        return@use null
                }
                if (kind == "data") data = size
                input.seek(start + size + (size and 1L))
            }
            if (input.filePointer != end || rate <= 0 || align <= 0 || data <= 0 || data % align != 0L)
                null else data.toDouble() / align / rate
        }
    }.getOrNull()

    /** Recover fully written tracks after interruption, even before post-processing. */
    @Synchronized
    fun recoverCommitted(context: Context): Int {
        val dir = tracksDir(context)
        var recovered = 0
        File(dir, ".pending").listFiles()?.forEach { pending ->
            val final = File(dir, pending.name)
            val metadata = File(dir, pending.name + ".json")
            if (!final.exists() && metadata.isFile && pending.isFile &&
                pending.extension.lowercase() in audioExtensions && pending.length() > 0L) {
                val duration = if (pending.extension.equals("wav", true))
                    completeWavDuration(pending)
                else runCatching {
                    android.media.MediaMetadataRetriever().use { retriever ->
                        retriever.setDataSource(pending.absolutePath)
                        (retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                            ?.toLongOrNull() ?: 0L) / 1000.0
                    }
                }.getOrNull()
                if (duration != null && duration > 0) {
                    runCatching {
                        val track = readTrack(final).copy(durationSec = duration)
                        saveMetadata(track)
                        if (pending.renameTo(final)) recovered++
                    }
                }
            }
        }
        return recovered
    }

    fun discardUnfinished(finalFile: File) {
        pendingTrackFile(finalFile).delete()
        if (!finalFile.exists()) File(finalFile.parentFile, finalFile.name + ".json").delete()
    }

    private fun readTrack(file: File): Track {
        val metaFile = File(file.parentFile, file.name + ".json")
        if (!metaFile.isFile) {
            return Track(
                id = file.name,
                title = file.nameWithoutExtension,
                file = file,
                createdAt = file.lastModified(),
                imported = true,
            )
        }
        return try {
            val json = JSONObject(metaFile.readText())
            Track(
                id = file.name,
                title = json.optString("title", file.nameWithoutExtension),
                file = file,
                style = json.optString("style"),
                lyrics = json.optString("lyrics"),
                seed = json.optLong("seed", -1L),
                durationSec = json.optDouble("durationSec", 0.0),
                trimmedFromSec = json.optDouble("trimmedFromSec", 0.0),
                packId = json.optString("packId"),
                bpm = json.optInt("bpm"),
                musicalKey = json.optString("musicalKey"),
                createdAt = json.optLong("createdAt", file.lastModified()),
                imported = json.optBoolean("imported"),
                inferenceSteps = json.optInt("inferenceSteps"),
                backend = json.optString("backend"),
                generationSec = json.optLong("generationSec"),
                language = json.optString("language"),
                instrumental = json.optBoolean("instrumental"),
                requestedDurationSec = json.optInt("requestedDurationSec"),
                coverFileName = json.optString("coverFileName"),
                tags = json.optJSONArray("tags")?.let { arr ->
                    TrackTags.normalize((0 until minOf(arr.length(), 100)).mapNotNull { arr.opt(it) as? String })
                } ?: emptyList(),
                loop = json.optJSONObject("loop")?.let { l ->
                    val bars = l.optInt("bars"); val fade = l.optInt("crossfadeMs"); val start = l.optDouble("startSec")
                    if (bars in listOf(1,2,4,8,16) && fade in 50..200 && start.isFinite() && start >= 0) LoopDetails(bars, fade, start, l.optString("sourceId")) else null
                },
                master = json.optJSONObject("master")?.let { m ->
                    val numbers = listOf("targetLufs", "beforeLufs", "afterLufs", "beforeTruePeak", "afterTruePeak").map { m.optDouble(it) }
                    if (numbers.all { it.isFinite() }) MasterDetails(m.optString("preset"), m.optString("profile"),
                        numbers[0], numbers[1], numbers[2], numbers[3], numbers[4], m.optString("sourceId")) else null
                },
            )
        } catch (e: Exception) {
            Track(
                id = file.name,
                title = file.nameWithoutExtension,
                file = file,
                createdAt = file.lastModified(),
                imported = true,
            )
        }
    }

    @Synchronized
    fun saveMetadata(track: Track) {
        val json = JSONObject()
            .put("title", track.title)
            .put("style", track.style)
            .put("lyrics", track.lyrics)
            .put("seed", track.seed)
            .put("durationSec", track.durationSec)
            .put("trimmedFromSec", track.trimmedFromSec)
            .put("packId", track.packId)
            .put("bpm", track.bpm)
            .put("musicalKey", track.musicalKey)
            .put("createdAt", track.createdAt)
            .put("imported", track.imported)
            .put("inferenceSteps", track.inferenceSteps)
            .put("backend", track.backend)
            .put("generationSec", track.generationSec)
            .put("language", track.language)
            .put("instrumental", track.instrumental)
            .put("requestedDurationSec", track.requestedDurationSec)
            .put("coverFileName", track.coverFileName)
            .put("tags", JSONArray(TrackTags.normalize(track.tags)))
        track.loop?.let { l -> json.put("loop", JSONObject().put("bars", l.bars).put("crossfadeMs", l.crossfadeMs).put("startSec", l.startSec).put("sourceId", l.sourceId)) }
        track.master?.let { m ->
            json.put("master", JSONObject().put("preset", m.preset).put("profile", m.profile)
                .put("targetLufs", m.targetLufs).put("beforeLufs", m.beforeLufs).put("afterLufs", m.afterLufs)
                .put("beforeTruePeak", m.beforeTruePeak).put("afterTruePeak", m.afterTruePeak).put("sourceId", m.sourceId))
        }
        val atomic = AtomicFile(File(track.file.parentFile, track.file.name + ".json"))
        val stream = atomic.startWrite()
        try {
            stream.write(json.toString().toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
        } catch (e: Exception) {
            atomic.failWrite(stream)
            throw e
        }
    }

    /** Файл для нового сгенерированного трека (WAV 48 кГц). */
    fun newTrackFile(context: Context, title: String, extension: String = "wav"): File {
        val safe = title.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim()
            .ifBlank { "track" }
            .take(60)
        val stamp = "${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(8)}"
        return File(tracksDir(context), "$safe-$stamp.$extension")
    }

    /** Обложка трека: cover.png-компаньон рядом с аудио, как .json-метаданные. */
    fun coverFileFor(trackFile: File): File =
        File(trackFile.parentFile, trackFile.name + ".cover.png")

    /** Pending audio is deliberately outside the visible collection. */
    fun pendingTrackFile(finalFile: File): File =
        File(File(finalFile.parentFile, ".pending").apply { mkdirs() }, finalFile.name)

    @Synchronized
    fun commitPendingTrack(pending: File, track: Track) {
        check(completeWavDuration(pending) != null) { "Incomplete WAV" }
        saveMetadata(track)
        check(pending.renameTo(track.file)) { "Cannot publish track: ${pending.absolutePath}" }
    }

    /** Identify the actual audio, not the extension or untrusted server filename. */
    fun detectAudioExtension(file: File): String? = runCatching {
        val header = ByteArray(12)
        file.inputStream().use { if (it.read(header) < 12) return@runCatching null }
        val head = header.toString(Charsets.ISO_8859_1)
        when {
            head.startsWith("RIFF") && head.substring(8, 12) == "WAVE" -> "wav"
            head.startsWith("fLaC") -> "flac"
            head.startsWith("OggS") -> "ogg"
            head.startsWith("ID3") || ((header[0].toInt() and 255) == 255 && (header[1].toInt() and 224) == 224) -> "mp3"
            head.substring(4, 8) == "ftyp" -> "m4a"
            else -> null
        }
    }.getOrNull()

    /** Длительность любого аудиофайла (mp3 онлайн-трека) через retriever. */
    fun audioDurationSec(file: File): Double? = runCatching {
        android.media.MediaMetadataRetriever().use { retriever ->
            retriever.setDataSource(file.absolutePath)
            (retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L) / 1000.0
        }.takeIf { it > 0 }
    }.getOrNull()

    /** Публикация онлайн-трека (mp3): WAV-проверка к нему не относится. */
    @Synchronized
    fun commitPendingAudio(pending: File, track: Track) {
        check(pending.isFile && pending.length() > 10_000) { "Incomplete audio" }
        check(audioDurationSec(pending) != null) { "Unreadable audio" }
        saveMetadata(track)
        check(pending.renameTo(track.file)) { "Cannot publish track: ${pending.absolutePath}" }
    }

    @Synchronized
    fun delete(track: Track) {
        check(!track.file.exists() || track.file.delete()) { "Cannot delete audio" }
        File(track.file.parentFile, track.file.name + ".json").delete()
        coverFileFor(track.file).delete()
        track.coverFile?.delete()
    }

    /** Импорт своего аудио в библиотеку (копия в tracks/). */
    @Synchronized
    fun importAudio(context: Context, uri: Uri): Track? {
        var displayName = "imported-${System.currentTimeMillis()}.mp3"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                cursor.getString(idx)?.let { displayName = it }
            }
        }
        val safeName = displayName.replace(Regex("[^\\p{L}\\p{N} ._()-]"), "_")
        var target = File(tracksDir(context), safeName)
        if (target.exists()) {
            target = File(
                tracksDir(context),
                "${target.nameWithoutExtension}-${System.currentTimeMillis()}.${target.extension}"
            )
        }
        require(target.extension.lowercase() in audioExtensions) { "Unsupported audio format" }
        val pending = pendingTrackFile(target)
        var committed = false
        try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                pending.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            check(copied > 0L) { "Empty audio file" }
            val durationSec = android.media.MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(pending.absolutePath)
                val millis = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                check(millis > 0L) { "Invalid audio" }
                millis / 1000.0
            }
            val track = Track(
                id = target.name, title = target.nameWithoutExtension,
                file = target, durationSec = durationSec,
                createdAt = System.currentTimeMillis(), imported = true,
            )
            saveMetadata(track)
            check(pending.renameTo(target)) { "Cannot publish audio" }
            committed = true
            return track
        } finally {
            if (!committed) discardUnfinished(target)
        }
    }
}
