package me.rn0x.qiwam.ai

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** قراءة ملف WAV PCM16 (أحادي/ستيريو) وتحويله إلى عيّنات float 16kHz أحادي لـ Whisper. خالص JVM. */
object WavPcm {

    fun decodeWav16kMono(bytes: ByteArray): FloatArray {
        if (bytes.size < 44) return FloatArray(0)
        var pos = 12
        var channels = 1
        var sampleRate = 16000
        var bits = 16
        var dataStart = -1
        var dataLen = 0
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.US_ASCII)
            val size = ByteBuffer.wrap(bytes, pos + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (id == "fmt ") {
                val b = ByteBuffer.wrap(bytes, pos + 8, minOf(16, size).coerceAtLeast(0)).order(ByteOrder.LITTLE_ENDIAN)
                if (b.remaining() >= 14) {
                    b.short // audio format
                    channels = b.short.toInt().coerceAtLeast(1)
                    sampleRate = b.int.coerceAtLeast(1000)
                    b.int
                    b.short
                    bits = b.short.toInt()
                }
            } else if (id == "data") {
                dataStart = pos + 8
                dataLen = minOf(size, bytes.size - dataStart).coerceAtLeast(0)
                break
            }
            if (size < 0) break
            pos += 8 + size + (size and 1)
        }
        if (dataStart < 0 || bits != 16 || dataLen <= 0) return FloatArray(0)
        val frame = 2 * channels
        val frames = dataLen / frame
        val mono = FloatArray(frames)
        var p = dataStart
        for (i in 0 until frames) {
            val v = ((bytes[p + 1].toInt() shl 8) or (bytes[p].toInt() and 0xFF)).toShort()
            mono[i] = v / 32768f
            p += frame
        }
        if (sampleRate == 16000) return mono
        val outLen = (frames.toLong() * 16000 / sampleRate).toInt().coerceAtLeast(1)
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val src = i.toDouble() * sampleRate / 16000.0
            val i0 = src.toInt().coerceIn(0, frames - 1)
            val i1 = (i0 + 1).coerceAtMost(frames - 1)
            val f = (src - i0).toFloat()
            out[i] = mono[i0] * (1 - f) + mono[i1] * f
        }
        return out
    }
}
