package me.rn0x.qiwam.ai

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Phase 42 — مسجّل صوتي محلي قصير (PCM 16kHz أحادي) لتحويل الكلام إلى نص عبر Whisper.
 * يستخدم AudioRecord مباشرة (بلا ملفات مؤقتة) ويقصّ الصمت الطرفي قبل التحويل.
 * الصلاحية RECORD_AUDIO تُطلب من الواجهة في سياقها؛ أي فشل يعيد false دون تعطّل.
 */
class VoiceRecorder(private val sampleRate: Int = SAMPLE_RATE) {

    data class Recording(val pcm: FloatArray, val durationMs: Long, val peakRms: Int)

    private var record: AudioRecord? = null
    private var thread: Thread? = null
    @Volatile private var active = false
    @Volatile private var latestRms = 0
    @Volatile private var autoStopped = false
    private val chunks = ArrayList<ShortArray>()
    private var totalSamples = 0
    private var startedAt = 0L
    private var lastElapsedMs = 0L

    val isRecording: Boolean get() = active
    val didAutoStop: Boolean get() = autoStopped
    val elapsedMs: Long get() = if (active && startedAt > 0L) System.currentTimeMillis() - startedAt else lastElapsedMs
    /** مستوى الصوت الحالي 0..1 لعرض مؤشر التمثيل. */
    val level: Float get() = (latestRms / 4500f).coerceIn(0f, 1f)

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (active) return false
        val minBuf = runCatching {
            AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        }.getOrDefault(0)
        if (minBuf <= 0) return false
        val rec = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, sampleRate, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf * 2, sampleRate * 2)
            )
        }.getOrNull() ?: return false
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { rec.release() }
            return false
        }
        val started = runCatching { rec.startRecording(); true }.getOrDefault(false)
        if (!started || rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            runCatching { rec.release() }
            return false
        }
        chunks.clear()
        totalSamples = 0
        latestRms = 0
        autoStopped = false
        startedAt = System.currentTimeMillis()
        lastElapsedMs = 0L
        record = rec
        active = true
        thread = Thread {
            val buf = ShortArray(sampleRate / 10) // شريحة 100 مللي ثانية
            try {
                while (active) {
                    val n = rec.read(buf, 0, buf.size)
                    if (n > 0) {
                        val chunk = buf.copyOf(n)
                        synchronized(chunks) {
                            chunks.add(chunk)
                            totalSamples += n
                        }
                        latestRms = rms(chunk, n)
                        if (totalSamples >= MAX_SECONDS * sampleRate) {
                            autoStopped = true
                            active = false
                            break
                        }
                    } else if (n < 0) {
                        break
                    }
                }
            } catch (_: Throwable) {
                // يُعالج في stop()
            }
        }.apply { isDaemon = true; name = "qiwam-voice-recorder"; start() }
        return true
    }

    /** يوقف التسجيل ويعيد العيّنة (بعد قصّ الصمت الطرفي) أو null إن لم يكن هناك صوت. */
    fun stop(): Recording? {
        if (record == null && !active) return null
        active = false
        if (startedAt > 0L) lastElapsedMs = System.currentTimeMillis() - startedAt
        val rec = record
        record = null
        runCatching { rec?.stop() }
        runCatching { thread?.join(700) }
        thread = null
        runCatching { rec?.release() }
        val all: List<ShortArray>
        val count: Int
        synchronized(chunks) {
            all = chunks.toList()
            count = totalSamples
            chunks.clear()
        }
        if (count <= 0) return null
        var peak = 0
        var raw = FloatArray(count)
        var idx = 0
        for (c in all) {
            peak = maxOf(peak, rms(c, c.size))
            for (s in c) {
                if (idx < raw.size) raw[idx++] = s / 32768f
            }
        }
        val maxSamples = MAX_SECONDS * sampleRate
        if (raw.size > maxSamples) raw = raw.copyOfRange(raw.size - maxSamples, raw.size)
        val trimmed = trimSilence(raw, sampleRate)
        val durationMs = trimmed.size * 1000L / sampleRate
        startedAt = 0L
        return Recording(trimmed, durationMs, peak)
    }

    fun cancel() {
        active = false
        val rec = record
        record = null
        runCatching { rec?.stop() }
        runCatching { rec?.release() }
        thread = null
        synchronized(chunks) {
            chunks.clear()
            totalSamples = 0
        }
        startedAt = 0L
        lastElapsedMs = 0L
        latestRms = 0
    }

    companion object {
        const val SAMPLE_RATE = 16000
        const val MAX_SECONDS = 25
        const val MIN_SPEECH_MS = 500L
        private const val SILENCE_THRESHOLD = 0.012f
        private const val PAD_SAMPLES = 1600 // 100 مللي ثانية حول الكلام

        /** الجذر التربيعي لمتوسط المربعات (شدة الصوت) لعيّنة 16-bit. */
        fun rms(samples: ShortArray, n: Int): Int {
            if (n <= 0) return 0
            var sum = 0.0
            for (i in 0 until n) {
                val v = samples[i].toDouble()
                sum += v * v
            }
            return sqrt(sum / n).toInt()
        }

        /** قصّ الصمت الطرفي مع إبقاء هامش 100 مللي ثانية؛ يعيد مصفوفة فارغة إن كان التسجيل صامتاً. */
        fun trimSilence(pcm: FloatArray, sampleRate: Int = SAMPLE_RATE): FloatArray {
            if (pcm.isEmpty()) return pcm
            var first = -1
            var last = -1
            for (i in pcm.indices) {
                if (abs(pcm[i]) > SILENCE_THRESHOLD) {
                    if (first < 0) first = i
                    last = i
                }
            }
            if (first < 0 || last < first) return FloatArray(0)
            val from = (first - PAD_SAMPLES).coerceAtLeast(0)
            val to = (last + PAD_SAMPLES).coerceAtMost(pcm.size - 1)
            return pcm.copyOfRange(from, to + 1)
        }
    }
}
