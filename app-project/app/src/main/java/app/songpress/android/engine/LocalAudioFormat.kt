package app.songpress.android.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaFormat
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteOrder

/** Persisted preference; offline models always render PCM WAV before optional encoding. */
internal object LocalAudioFormat {
    private const val PREFS = "songlynx_output"
    fun get(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString("format", "wav")?.takeIf { it in setOf("wav", "flac", "mp3") } ?: "wav"
    fun set(context: Context, format: String) {
        require(format in setOf("wav", "flac", "mp3"))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("format", format).apply()
    }
    private external fun mp3Create(rate: Int, channels: Int): Long
    private external fun mp3Encode(handle: Long, pcm: FloatArray, frames: Int): ByteArray?
    private external fun mp3Flush(handle: Long): ByteArray?
    private external fun mp3Free(handle: Long)
    private val mp3Available by lazy { runCatching { System.loadLibrary("songlynx_mp3") }.isSuccess }

    /** Source WAV is never modified. The caller publishes output only after validating it. */
    fun encode(source: File, output: File, format: String, cancelled: () -> Boolean) {
        require(format == "mp3" || format == "flac")
        val wav = Mastering.inspect(source)
        require(wav.frames > 0)
        try {
            if (format == "mp3") encodeMp3(source, output, wav, cancelled)
            else encodeFlac(source, output, wav, cancelled)
        } catch (e: Throwable) {
            output.delete()
            throw e
        }
    }
    private fun encodeMp3(source: File, output: File, w: Mastering.Wav, cancelled: () -> Boolean) {
        check(mp3Available) { "MP3 encoder unavailable" }
        val handle = mp3Create(w.rate, w.channels)
        check(handle != 0L) { "MP3 encoder does not support this sample rate" }
        try {
            RandomAccessFile(source, "r").use { input -> output.outputStream().buffered().use { out ->
                input.seek(w.offset)
                var remaining = w.frames
                val bytes = ByteArray(4096 * w.channels * 2)
                while (remaining > 0) {
                    check(!cancelled()) { "cancelled" }
                    val frames = minOf(remaining, 4096L).toInt()
                    input.readFully(bytes, 0, frames * w.channels * 2)
                    val pcm = FloatArray(frames * w.channels)
                    for (i in 0 until frames) for (ch in 0 until w.channels) {
                        val p = (i * w.channels + ch) * 2
                        val sample = ((bytes[p].toInt() and 255) or (bytes[p + 1].toInt() shl 8)).toShort()
                        pcm[ch * frames + i] = sample / 32768.0f
                    }
                    out.write(mp3Encode(handle, pcm, frames) ?: error("MP3 encoding failed"))
                    remaining -= frames
                }
                out.write(mp3Flush(handle) ?: error("MP3 flush failed"))
            } }
        } finally { mp3Free(handle) }
    }
    private fun encodeFlac(source: File, output: File, w: Mastering.Wav, cancelled: () -> Boolean) {
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_FLAC)
        try {
            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_FLAC, w.rate, w.channels)
            format.setInteger(MediaFormat.KEY_FLAC_COMPRESSION_LEVEL, 5)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            RandomAccessFile(source, "r").use { input -> output.outputStream().buffered().use { out ->
                input.seek(w.offset)
                var framesLeft = w.frames
                var framesSent = 0L
                var inputDone = false
                var outputDone = false
                var headerWritten = false
                var csd: ByteArray? = null
                var idle = 0
                val info = MediaCodec.BufferInfo()
                while (!outputDone) {
                    check(!cancelled()) { "cancelled" }
                    var advanced = false
                    if (!inputDone) {
                        val index = codec.dequeueInputBuffer(10_000)
                        if (index >= 0) {
                            val buffer = codec.getInputBuffer(index) ?: error("FLAC input unavailable")
                            buffer.clear(); buffer.order(ByteOrder.LITTLE_ENDIAN)
                            val frameBytes = 2 * w.channels
                            val frames = minOf(framesLeft, (buffer.remaining() / frameBytes).toLong()).toInt()
                            check(frames > 0 || framesLeft == 0L) { "FLAC input buffer too small" }
                            val bytes = ByteArray(frames * frameBytes)
                            if (frames > 0) { input.readFully(bytes); buffer.put(bytes) }
                            val pts = framesSent * 1_000_000L / w.rate
                            framesSent += frames; framesLeft -= frames
                            val flags = if (framesLeft == 0L) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                            codec.queueInputBuffer(index, 0, bytes.size, pts, flags)
                            inputDone = flags != 0; advanced = true
                        }
                    }
                    val index = codec.dequeueOutputBuffer(info, 10_000)
                    if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        codec.outputFormat.getByteBuffer("csd-0")?.duplicate()?.let { b ->
                            csd = ByteArray(b.remaining()).also { b.get(it) }
                        }
                        advanced = true
                    } else if (index >= 0) {
                        val buffer = codec.getOutputBuffer(index) ?: error("FLAC output unavailable")
                        buffer.position(info.offset); buffer.limit(info.offset + info.size)
                        val bytes = ByteArray(info.size); buffer.get(bytes)
                        if (bytes.isNotEmpty()) {
                            val isHeader = bytes.size >= 4 && bytes.copyOfRange(0, 4).contentEquals(byteArrayOf(102, 76, 97, 67))
                            if (!headerWritten) {
                                if (isHeader) { out.write(bytes); headerWritten = true }
                                else {
                                    val header = csd ?: error("FLAC header unavailable")
                                    check(header.size >= 4 && header.copyOfRange(0, 4).contentEquals(byteArrayOf(102, 76, 97, 67)))
                                    out.write(header); headerWritten = true
                                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) out.write(bytes)
                                }
                            } else if (!isHeader && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) out.write(bytes)
                        }
                        outputDone = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        codec.releaseOutputBuffer(index, false); advanced = true
                    }
                    idle = if (advanced) 0 else idle + 1
                    check(idle < 3000) { "FLAC encoder timed out" }
                }
                check(headerWritten) { "FLAC stream empty" }
            } }
        } finally { runCatching { codec.stop() }; codec.release() }
    }
}
