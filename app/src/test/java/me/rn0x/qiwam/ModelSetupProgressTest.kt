package me.rn0x.qiwam

import me.rn0x.qiwam.ai.AnalysisAdvice
import me.rn0x.qiwam.ai.ModelFileSpec
import me.rn0x.qiwam.ai.ModelFileState
import me.rn0x.qiwam.ai.ModelSetupProgress
import me.rn0x.qiwam.ai.SetupState
import me.rn0x.qiwam.ai.SpeechModelManager
import me.rn0x.qiwam.ai.SpeechModelState
import me.rn0x.qiwam.ai.SpeechModelStatus
import me.rn0x.qiwam.ai.DownloadStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** اختبارات ملخّص تجهيز النماذج (المؤشر العائم ولوحة التجهيز وشريط الرئيسية). */
class ModelSetupProgressTest {

    private fun spec(
        id: String,
        model: me.rn0x.qiwam.ai.AnalysisModel?,
        size: Long,
        kind: String = if (model == null) "segmentation" else "vlm_llm"
    ) = ModelFileSpec(
        id = id,
        fileName = "$id.bin",
        kind = kind,
        model = model,
        sizeBytes = size,
        sha256 = "",
        titleAr = id,
        subtitleAr = id,
        licenseAr = "MIT",
        required = true,
        autoDownload = true,
        urls = listOf("https://example.invalid/$id")
    )

    private val segSpec = spec("seg", null, 27_600_000L)
    private val gemmaSpec = spec("gemma", me.rn0x.qiwam.ai.AnalysisModel.GEMMA4, 3_910_000_000L)
    private val speechSize = SpeechModelManager.SIZE_BYTES

    private fun advice(supported: Boolean) = AnalysisAdvice(
        recommended = if (supported) me.rn0x.qiwam.ai.AnalysisModel.GEMMA4 else null,
        supported = supported,
        nativeAvailable = supported,
        realRamGb = if (supported) 8.0 else 2.4,
        warningsAr = emptyList(),
        summaryAr = ""
    )

    private fun segDone() = ModelFileState(segSpec, DownloadStatus.COMPLETED, segSpec.sizeBytes)

    @Test fun `downloading whisper on low-ram device shows floating pill and computes remaining`() {
        val files = listOf(segDone())
        val speech = SpeechModelState(
            status = SpeechModelStatus.DOWNLOADING,
            downloadedBytes = speechSize / 2,
            totalBytes = speechSize,
            speedBps = 2_000_000L
        )
        val setup = SetupState(advice = advice(false))
        val s = ModelSetupProgress.summarize(setup, files, speech)

        assertFalse(s.modelsReady)
        assertTrue(s.active)
        assertTrue(s.speechDownloading)
        assertFalse(s.gemmaSupported)
        assertTrue(s.segReady)
        assertTrue(s.shouldShowFloating)
        val expectedTotal = segSpec.sizeBytes + speechSize
        val expectedDone = segSpec.sizeBytes + speechSize / 2
        assertEquals(expectedTotal, s.totalBytes)
        assertEquals(speechSize - speechSize / 2, s.remainingBytes)
        assertEquals(((expectedDone * 100) / expectedTotal).toInt(), s.percent)
        assertTrue(s.etaSec > 0)
        assertEquals("متبقٍ ${ModelFileState.mbLabel(speechSize / 2)}", "متبقٍ ${s.remainingLabel}")
        assertEquals(2, s.neededCount)
        assertEquals(1, s.doneNeeded)
    }

    @Test fun `all required models ready hides floating pill`() {
        val speech = SpeechModelState(SpeechModelStatus.READY, speechSize, speechSize)
        val setup = SetupState(
            advice = advice(true),
            totalBytes = gemmaSpec.sizeBytes + segSpec.sizeBytes,
            downloadedBytes = gemmaSpec.sizeBytes + segSpec.sizeBytes,
            allDone = true
        )
        val files = listOf(
            segDone(),
            ModelFileState(gemmaSpec, DownloadStatus.COMPLETED, gemmaSpec.sizeBytes)
        )
        val s = ModelSetupProgress.summarize(setup, files, speech)

        assertTrue(s.modelsReady)
        assertFalse(s.active)
        assertFalse(s.shouldShowFloating)
        assertEquals(100, s.percent)
        assertEquals(0L, s.remainingBytes)
        assertEquals(3, s.neededCount)
        assertEquals(3, s.doneNeeded)
        assertEquals("اكتمل تجهيز النماذج المحلية", s.statusLabelAr)
    }

    @Test fun `paused partial download keeps pill visible with paused label`() {
        val files = listOf(segDone())
        val speech = SpeechModelState(SpeechModelStatus.PAUSED, speechSize / 4, speechSize)
        val s = ModelSetupProgress.summarize(SetupState(advice = advice(false)), files, speech)

        assertFalse(s.modelsReady)
        assertFalse(s.active)
        assertTrue(s.paused)
        assertTrue(s.shouldShowFloating)
        assertEquals("التجهيز متوقف مؤقتاً", s.statusLabelAr)
        val expectedTotal = segSpec.sizeBytes + speechSize
        val expectedDone = segSpec.sizeBytes + speechSize / 4
        assertEquals(((expectedDone * 100) / expectedTotal).toInt(), s.percent)
    }

    @Test fun `waiting for wifi is surfaced in summary`() {
        val files = listOf(
            segDone(),
            ModelFileState(gemmaSpec, DownloadStatus.WAITING_WIFI)
        )
        val speech = SpeechModelState(SpeechModelStatus.NOT_DOWNLOADED)
        val s = ModelSetupProgress.summarize(
            SetupState(advice = advice(true), waitingForWifi = true),
            files,
            speech
        )

        assertTrue(s.waitingWifi)
        assertTrue(s.shouldShowFloating)
        assertEquals("بانتظار اتصال Wi-Fi", s.statusLabelAr)
    }

    @Test fun `failed speech download is marked failed and retryable`() {
        val files = listOf(segDone())
        val speech = SpeechModelState(SpeechModelStatus.ERROR, 1024L, speechSize, error = "خطأ")
        val s = ModelSetupProgress.summarize(SetupState(advice = advice(false)), files, speech)

        assertTrue(s.failed)
        assertFalse(s.paused)
        assertTrue(s.shouldShowFloating)
        assertEquals("تعذّر إكمال التنزيل", s.statusLabelAr)
        assertTrue(s.remainingBytes > 0L)
    }

}
