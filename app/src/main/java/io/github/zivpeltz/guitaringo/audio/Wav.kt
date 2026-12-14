package io.github.zivpeltz.guitaringo.audio

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Writes mono 16-bit PCM WAV files. Used only for the opt-in debug recordings. */
object Wav {
    fun write(file: File, samples: FloatArray, sampleRate: Int) {
        val data = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) data.putShort((s.coerceIn(-1f, 1f) * 32767).toInt().toShort())
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + data.capacity()); put("WAVE".toByteArray())
            put("fmt ".toByteArray()); putInt(16); putShort(1); putShort(1)
            putInt(sampleRate); putInt(sampleRate * 2); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(data.capacity())
        }
        file.parentFile?.mkdirs()
        file.outputStream().use {
            it.write(header.array())
            it.write(data.array())
        }
    }
}

/** Remembers the last few seconds of audio from a stream of overlapping frames. */
class ClipBuffer(private val hop: Int, seconds: Double, sampleRate: Int) {
    private val buffer = FloatArray((seconds * sampleRate).toInt())
    private var written = 0L

    /** Adds the newest [hop] samples of [frame]. */
    fun add(frame: FloatArray) {
        for (i in frame.size - hop until frame.size) {
            buffer[(written % buffer.size).toInt()] = frame[i]
            written++
        }
    }

    fun snapshot(): FloatArray {
        val n = minOf(written, buffer.size.toLong()).toInt()
        return FloatArray(n) { buffer[((written - n + it) % buffer.size).toInt()] }
    }
}
