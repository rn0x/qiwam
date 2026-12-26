package me.rn0x.qiwam.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** اختبارات المرحلة 42 و44: تنظيف نص Whisper، قصّ الصمت، حالة نموذج الصوت، وقراءة مكوّنات Gemma. */
class SpeechToolsTest {

    @Test fun `cleanTranscript removes whisper cues parentheses and junk`() {
        assertEquals("", WhisperBridge.cleanTranscript("[BLANK_AUDIO]"))
        assertEquals("", WhisperBridge.cleanTranscript("  شكراً  "))
        assertEquals("رز ثلاثين جرام دجاج مشوي", WhisperBridge.cleanTranscript("  رز ثلاثين جرام   دجاج مشوي  "))
        assertEquals("رز 100 جرام", WhisperBridge.cleanTranscript("(موسيقى) رز 100 جرام [تصفيق]"))
    }

    @Test fun `cleanTranscript collapses repeated word loops`() {
        assertEquals("رز جرام", WhisperBridge.cleanTranscript("رز جرام رز جرام رز جرام"))
        assertEquals("رز", WhisperBridge.cleanTranscript("رز رز رز رز"))
        // لا يمسّ النص الطبيعي
        assertEquals("رز ثلاثين جرام و دجاج مشوي مية جرام", WhisperBridge.cleanTranscript("رز ثلاثين جرام و دجاج مشوي مية جرام"))
    }

    @Test fun `trimSilence keeps speech with padding and drops pure silence`() {
        val pcm = FloatArray(16000)
        for (i in 5000..6000) pcm[i] = 0.2f
        val trimmed = VoiceRecorder.trimSilence(pcm)
        // 100 مللي ثانية هامش صامت قبل وبعد الكلام
        assertEquals((6000 + 1600) - (5000 - 1600) + 1, trimmed.size)
        assertEquals(0f, trimmed.first(), 0.0001f)
        assertEquals(0.2f, trimmed[1600], 0.0001f) // أول عيّنة كلام بعد هامش 1600 عيّنة
        assertEquals(0.2f, trimmed[1600 + 1000], 0.0001f) // آخر عيّنة كلام
        assertEquals(0f, trimmed.last(), 0.0001f)
        assertTrue(VoiceRecorder.trimSilence(FloatArray(8000)).isEmpty())
    }

    @Test fun `rms measures sample energy`() {
        assertEquals(0, VoiceRecorder.rms(ShortArray(100), 100))
        val loud = ShortArray(100) { 1000 }
        assertEquals(1000, VoiceRecorder.rms(loud, 100))
    }

    @Test fun `speech model state percent and labels`() {
        val half = SpeechModelState(SpeechModelStatus.DOWNLOADING, SpeechModelManager.SIZE_BYTES / 2, SpeechModelManager.SIZE_BYTES)
        assertEquals(50, half.percent)
        assertEquals(0.5f, half.progress, 0.001f)
        assertEquals("190 MB", half.totalLabel)
        assertTrue(half.speedLabel.isEmpty())
        val ready = SpeechModelState(SpeechModelStatus.READY, SpeechModelManager.SIZE_BYTES, SpeechModelManager.SIZE_BYTES)
        assertEquals(100, ready.percent)
        assertTrue(ready.ready)
        assertEquals("190 MB", SpeechModelManager.SIZE_LABEL)
        assertEquals(190_085_487L, SpeechModelManager.SIZE_BYTES)
        assertEquals(64, SpeechModelManager.SHA256.length)
        assertTrue(SpeechModelManager.URL_MAIN.startsWith("https://huggingface.co/"))
    }

    @Test fun `gemma advisor parses only valid allowed items`() {
        val raw = """
            {"items":[["أرز أبيض",30,"g"],["دجاج مشوي",100,"grams"],["ماء",0,"g"],["",5,"g"],["شيء",6000,"g"],["موز",2,"PIECE"],["زيت",1,"cup"]]}
        """.trimIndent()
        val items = GemmaMealTextAdvisor.parseItems(raw)
        assertEquals(4, items.size)
        assertEquals(SuggestedMealItem("أرز أبيض", 30.0, "g"), items[0])
        assertEquals("g", items[1].unit)
        assertEquals("piece", items[2].unit)
        assertEquals("cup", items[3].unit)
        // نص حول JSON (بعض النماذج تضيف شرحاً) ما زال يُقرأ
        val wrapped = "هذه النتيجة: {\"items\":[[\"رز\",30,\"g\"]]} انتهى"
        assertEquals(1, GemmaMealTextAdvisor.parseItems(wrapped).size)
        assertTrue(GemmaMealTextAdvisor.parseItems("لا شيء").isEmpty())
        assertTrue(GemmaMealTextAdvisor.parseItems("{\"items\":[]}").isEmpty())
        assertTrue(GemmaMealTextAdvisor.parseItems(null).isEmpty())
    }

    @Test fun `gemma advisor normalizes units and builds safe prompt`() {
        assertEquals("g", GemmaMealTextAdvisor.normalizeUnit("GRAMS"))
        assertEquals("kg", GemmaMealTextAdvisor.normalizeUnit("kilo"))
        assertEquals("tbsp", GemmaMealTextAdvisor.normalizeUnit("Tablespoon"))
        assertEquals("slice", GemmaMealTextAdvisor.normalizeUnit("slices"))
        assertNull(GemmaMealTextAdvisor.normalizeUnit("bowlful"))
        assertTrue(GemmaMealTextAdvisor.ITEMS_GRAMMAR.contains("items"))
        assertTrue(GemmaMealTextAdvisor.ITEMS_GRAMMAR.contains("unit"))
        assertTrue(GemmaMealTextAdvisor.SYSTEM_PROMPT.contains("لا تكتب السعرات"))
        val prompt = GemmaMealTextAdvisor.buildUserPrompt("رز \"30\" جرام\nدجاج 100 جرام")
        assertTrue(prompt.startsWith("النص: «"))
        assertTrue(!prompt.contains("\"30\""))
        assertTrue(prompt.length < 340)
    }

    @Test fun `debug wav decoder handles pcm16 header and samples`() {
        // WAV 16kHz أحادي: 4 عيّنات صغيرة
        val data = shortArrayOf(0, 16384, -16384, 0)
        val wav = ByteArray(44 + data.size * 2)
        fun putStr(offset: Int, s: String) { s.toByteArray(Charsets.US_ASCII).copyInto(wav, offset) }
        fun putIntLE(offset: Int, v: Int) {
            wav[offset] = (v and 0xFF).toByte(); wav[offset + 1] = ((v shr 8) and 0xFF).toByte()
            wav[offset + 2] = ((v shr 16) and 0xFF).toByte(); wav[offset + 3] = ((v shr 24) and 0xFF).toByte()
        }
        fun putShortLE(offset: Int, v: Int) {
            wav[offset] = (v and 0xFF).toByte(); wav[offset + 1] = ((v shr 8) and 0xFF).toByte()
        }
        putStr(0, "RIFF"); putIntLE(4, 36 + data.size * 2); putStr(8, "WAVE")
        putStr(12, "fmt "); putIntLE(16, 16); putShortLE(20, 1); putShortLE(22, 1)
        putIntLE(24, 16000); putIntLE(28, 32000); putShortLE(32, 2); putShortLE(34, 16)
        putStr(36, "data"); putIntLE(40, data.size * 2)
        for (i in data.indices) putShortLE(44 + i * 2, data[i].toInt())
        val pcm = WavPcm.decodeWav16kMono(wav)
        assertEquals(4, pcm.size)
        assertEquals(0.5f, pcm[1], 0.001f)
        assertEquals(-0.5f, pcm[2], 0.001f)
        assertNotNull(VoiceRecorder.SAMPLE_RATE)
        assertEquals(16000, VoiceRecorder.SAMPLE_RATE)
    }
}
