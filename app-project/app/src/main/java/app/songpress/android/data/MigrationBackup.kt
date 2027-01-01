package app.songpress.android.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Portable, explicitly requested user backup. No credentials, URI grants or logs. */
object MigrationBackup {
    const val OLD_ID = "app.songpress.android"
    const val NEW_ID = "app.songlynx.android"
    private const val FORMAT = "songlynx-transfer-v1"
    private const val MANIFEST = "manifest.json"
    private const val MAX_MANIFEST = 8 * 1024 * 1024
    private val audio = setOf("wav", "mp3", "m4a", "ogg", "flac", "aac")
    private val allowedPrefs = mapOf(
        "songpress" to setOf("ui_language", "vega_cover_enabled"),
        "songpress_custom" to setOf("playerStyle", "themeMode", "accentId", "coverTheme", "fontFamily",
            "fontScale", "fontWeightDelta", "density", "corners", "uiScale", "visualization", "normalizeVolume"),
        "songpress_form" to setOf("title", "presetName", "style", "lyrics", "language", "instrumental",
            "durationSec", "loopBars", "loopFade", "bpm", "musicalKey", "seedText", "selectedPackId", "inferenceSteps", "onlineMode", "darkTheme"),
        "songpress_pins" to setOf("studio"),
        "songpress_llm" to setOf("style_genre", "style_mood", "style_instruments", "lyrics_theme", "lyrics_language",
            "lyrics_structure", "style_temperature", "lyrics_temperature", "style_length", "lyrics_length"),
        "songpress_online" to setOf("space_host", "provider"),
        "songlynx_output" to setOf("format")
    )

    internal fun validName(name: String): Boolean {
        if (name.length !in 1..220 || name.startsWith(".") || name.any { it == '/' || it == '\\' || it.code < 32 }) return false
        val audioName = name.removeSuffix(".cover.png").removeSuffix(".json")
        return audioName.substringAfterLast('.', "").lowercase() in audio
    }

    internal fun hashCopy(input: InputStream, output: OutputStream, limit: Long = Long.MAX_VALUE): Pair<Long, String> {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(128 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            check(total <= limit) { "Archive exceeds available space" }
            output.write(buffer, 0, n)
            digest.update(buffer, 0, n)
        }
        return total to digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
    }

    private fun hash(file: File): String = file.inputStream().use {
        hashCopy(it, object : OutputStream() { override fun write(b: Int) {} ; override fun write(b: ByteArray, off: Int, len: Int) {} }).second
    }

    private fun settings(context: Context): JSONObject = JSONObject().also { result ->
        for ((group, keys) in allowedPrefs) {
            val values = JSONObject()
            val prefs = context.getSharedPreferences(group, Context.MODE_PRIVATE)
            for ((k,v) in prefs.all) {
                if (k !in keys) continue
                val field = JSONObject()
                when (v) {
                    is String -> field.put("t", "s").put("v", v)
                    is Boolean -> field.put("t", "b").put("v", v)
                    is Int -> field.put("t", "i").put("v", v)
                    is Float -> field.put("t", "f").put("v", v.toDouble())
                    is Set<*> -> field.put("t", "set").put("v", JSONArray(v.filterIsInstance<String>()))
                    else -> continue
                }
                values.put(k, field)
            }
            result.put(group, values)
        }
    }

    /** Preference types used by the backup serializer and restore validator. */
    internal fun expectedType(key: String): String = when (key) {
        "coverTheme", "normalizeVolume", "instrumental", "onlineMode", "darkTheme", "vega_cover_enabled" -> "b"
        "fontWeightDelta", "durationSec", "bpm", "inferenceSteps", "loopBars", "loopFade" -> "i"
        "fontScale", "uiScale", "style_temperature", "lyrics_temperature" -> "f"
        "studio" -> "set"
        else -> "s"
    }

    internal fun validLoopPreference(key: String, value: Int): Boolean = when (key) {
        "loopBars" -> value in listOf(0, 1, 2, 4, 8, 16)
        "loopFade" -> value in 50..200
        else -> true
    }

    private fun validatedSettings(json: JSONObject): Map<String, Map<String, Any>> {
        val out = mutableMapOf<String, Map<String, Any>>()
        for ((group, keys) in allowedPrefs) {
            val values = json.optJSONObject(group) ?: continue
            val map = mutableMapOf<String, Any>()
            for (key in keys) {
                val field = values.optJSONObject(key) ?: continue
                // Expected types are explicit to reject malformed preference restores.
                val type = expectedType(key)
                check(field.getString("t") == type) { "Invalid setting type" }
                val value: Any = when (type) {
                    "s" -> field.getString("v").also { check(it.length <= 1_000_000) }
                    "b" -> field.getBoolean("v")
                    "i" -> field.getInt("v")
                    "f" -> field.getDouble("v").toFloat().also { check(it.isFinite()) }
                    else -> field.getJSONArray("v").let { arr ->
                        check(arr.length() <= 100)
                        (0 until arr.length()).map { arr.getString(it) }.toSet()
                    }
                }
                // Validate values that directly control engine resources or destinations.
                if (group == "songlynx_output" && key == "format") check(value in listOf("wav", "flac", "mp3"))
                if (group == "songpress_online" && key == "provider") check(value in listOf("huggingface", "modelscope"))
                if (key == "durationSec") check((value as Int) in 1..600)
                if (key == "bpm") check((value as Int) in 1..400)
                if (key == "inferenceSteps") check(value in listOf(4,6,8))
                if (key == "loopBars" || key == "loopFade") check(validLoopPreference(key, value as Int))
                map[key] = value
            }
            out[group] = map
        }
        return out
    }

    fun export(context: Context, uri: Uri): Int {
        val tracks = TrackLibrary.tracksDir(context)
        val all = tracks.listFiles().orEmpty().filter { it.isFile && validName(it.name) }
        val audioNames = all.filter { it.extension.lowercase() in audio }.map { it.name }.toSet()
        val files = all.filter { it.name.removeSuffix(".json").removeSuffix(".cover.png") in audioNames }
        val manifest = JSONArray()
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: error("Cannot open backup")
        ZipOutputStream(out).use { zip ->
            zip.setLevel(0)
            for (file in files.sortedBy { it.name }) {
                zip.putNextEntry(ZipEntry("tracks/" + file.name))
                val (size, sha) = file.inputStream().use { hashCopy(it, zip) }
                zip.closeEntry()
                check(size == file.length()) { "Track changed during export" }
                manifest.put(JSONObject().put("name", file.name).put("size", size).put("sha256", sha))
            }
            val info = JSONObject().put("format", FORMAT).put("files", manifest).put("settings", settings(context))
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(info.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return files.count { it.extension.lowercase() in audio }
    }

    /** Stage and verify the whole archive before publishing. Never replace a different existing file. */
    @Synchronized
    fun restore(context: Context, uri: Uri): Int {
        val tracks = TrackLibrary.tracksDir(context)
        val staging = File(context.filesDir, "migration-staging-" + UUID.randomUUID())
        check(staging.mkdir())
        val published = mutableListOf<File>()
        val previousSettings = mutableMapOf<String, Map<String, Any?>>()
        try {
            val actual = mutableMapOf<String, Pair<Long,String>>()
            var manifest: JSONObject? = null
            var remaining = (staging.usableSpace - 16L * 1024 * 1024).coerceAtLeast(0)
            val input = context.contentResolver.openInputStream(uri) ?: error("Cannot read backup")
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    check(!entry.isDirectory && manifest == null) { "Unexpected archive entry" }
                    if (entry.name == MANIFEST) {
                        val buffer = java.io.ByteArrayOutputStream()
                        hashCopy(zip, buffer, MAX_MANIFEST.toLong())
                        val bytes = buffer.toByteArray()
                        manifest = JSONObject(bytes.toString(Charsets.UTF_8))
                    } else {
                        check(entry.name.startsWith("tracks/")) { "Invalid path" }
                        val name = entry.name.removePrefix("tracks/")
                        check(validName(name) && name !in actual && actual.size < 10000) { "Invalid or duplicated file" }
                        val entryLimit = if (name.endsWith(".json")) minOf(remaining, 8L * 1024 * 1024) else remaining
                        val result = File(staging, name).outputStream().use { hashCopy(zip, it, entryLimit) }
                        remaining -= result.first
                        actual[name] = result
                    }
                    zip.closeEntry()
                }
            }
            val info = manifest ?: error("Incomplete backup")
            check(info.getString("format") == FORMAT)
            val declared = info.getJSONArray("files")
            check(declared.length() == actual.size)
            val seen = mutableSetOf<String>()
            for (i in 0 until declared.length()) {
                val record = declared.getJSONObject(i)
                val name = record.getString("name")
                check(seen.add(name) && actual[name] == (record.getLong("size") to record.getString("sha256"))) { "Checksum mismatch" }
                val target = File(tracks, name)
                check(!target.exists() || (target.isFile && target.length() == record.getLong("size") &&
                    hash(target) == record.getString("sha256"))) { "A different file with the same name already exists" }
            }
            val prefs = validatedSettings(info.getJSONObject("settings"))
            // Metadata and artwork accompany only files from the same backup.
            for (name in actual.keys) {
                if (name.endsWith(".json") || name.endsWith(".cover.png")) {
                    check(name.removeSuffix(".json").removeSuffix(".cover.png") in actual) { "Orphan sidecar" }
                    if (name.endsWith(".json")) {
                        val m = JSONObject(File(staging, name).readText())
                        val cover = m.optString("coverFileName")
                        check(cover.isEmpty() || (validName(cover) && cover.endsWith(".cover.png") ))
                    }
                }
            }
            // Publish sidecars first, then audio, so an incomplete import cannot appear as a track.
            for (name in actual.keys.sortedBy { if (it.endsWith(".json") || it.endsWith(".cover.png")) 0 else 1 }) {
                val target = File(tracks, name)
                if (target.exists()) continue
                check(File(staging, name).renameTo(target)) { "Cannot restore file" }
                published.add(target)
            }
            // Prefer a stable CPU backend and re-request URI permissions; never restore a secret.
            for ((group, values) in prefs) {
                val targetPrefs = context.getSharedPreferences(group, Context.MODE_PRIVATE)
                previousSettings[group] = values.keys.associateWith { targetPrefs.all[it] }
                val editor = targetPrefs.edit()
                for ((key, value) in values) {
                    when(value) {
                        is String -> editor.putString(key, value)
                        is Boolean -> editor.putBoolean(key, value)
                        is Int -> editor.putInt(key, value)
                        is Float -> editor.putFloat(key, value)
                        is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                    }
                }
                check(editor.commit()) { "Cannot restore settings" }
            }
            return actual.keys.count { it.substringAfterLast('.').lowercase() in audio }
        } catch (e: Exception) {
            published.asReversed().forEach { it.delete() }
            for ((group, snapshot) in previousSettings) {
                runCatching {
                    val editor = context.getSharedPreferences(group, Context.MODE_PRIVATE).edit()
                    for ((key, value) in snapshot) when (value) {
                        null -> editor.remove(key)
                        is String -> editor.putString(key, value)
                        is Boolean -> editor.putBoolean(key, value)
                        is Int -> editor.putInt(key, value)
                        is Long -> editor.putLong(key, value)
                        is Float -> editor.putFloat(key, value)
                        is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                    }
                    editor.commit()
                }
            }
            throw e
        } finally {
            staging.deleteRecursively()
        }
    }
}
