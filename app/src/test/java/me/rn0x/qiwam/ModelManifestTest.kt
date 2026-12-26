package me.rn0x.qiwam

import me.rn0x.qiwam.ai.AnalysisModel
import me.rn0x.qiwam.ai.DeviceAdvisor
import me.rn0x.qiwam.ai.ModelManifest
import me.rn0x.qiwam.ai.VlmModelCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelManifestTest {
    private val manifest = ModelManifest.parse(TestData.readAsset("data/model_manifest.json"))
    private val gb = 1024L * 1024L * 1024L

    @Test fun `manifest has only Gemma 4 E2B and bundled FoodSeg103 segmentation`() {
        assertEquals(3, manifest.files.size)
        assertEquals(setOf("foodseg_model"), manifest.shared(includeOptional = false).map { it.id }.toSet())
        assertEquals(setOf("gemma4_llm", "gemma4_mmproj"), manifest.modelFiles().map { it.id }.toSet())
        assertEquals(3, manifest.setupFiles().size)
        assertTrue(manifest.setupFiles().none { it.id == "gemma4_llm" && it.urls.isEmpty() })
        val seg = manifest.byKind("segmentation")!!
        assertEquals("foodseg_deeplab_r50_int8.onnx", seg.fileName)
        assertEquals(27_553_815L, seg.sizeBytes)
        assertEquals(64, seg.sha256.length)
        assertTrue(seg.urls.isEmpty())
        assertTrue(FileChecks.exists("src/main/assets/models/foodseg_deeplab_r50_int8.onnx"))
        assertEquals(seg.sizeBytes, java.io.File("src/main/assets/models/foodseg_deeplab_r50_int8.onnx").length())
    }

    @Test fun `old models and assets were removed completely`() {
        listOf("visionpsy2", "qwen3vl", "qwen3.5", "qwen35", "e5", "food101", "caloriek", "multilingual").forEach { needle ->
            assertTrue("بقايا نظام قديم: $needle", manifest.files.none {
                it.id.contains(needle, true) || it.fileName.contains(needle, true) || it.kind.contains(needle, true)
            })
        }
        assertTrue(manifest.files.all { it.model == null || it.model == AnalysisModel.GEMMA4 })
        assertFalse(java.io.File("app/src/main/assets/models/food101_fp16.onnx").exists())
        assertFalse(java.io.File("app/src/main/assets/data/kb").exists())
        assertEquals(1, VlmModelCatalog.all.size)
        assertEquals("gemma4", VlmModelCatalog.GEMMA4.model.key)
    }

    @Test fun `Gemma 4 E2B catalog matches manifest hashes sizes and URLs`() {
        val spec = VlmModelCatalog.GEMMA4
        val llm = manifest.byId("gemma4_llm")!!
        val mm = manifest.byId("gemma4_mmproj")!!
        assertEquals(spec.llm.size, llm.sizeBytes)
        assertEquals(spec.llm.sha256, llm.sha256)
        assertEquals(spec.llm.url, llm.primaryUrl)
        assertEquals(spec.mmproj.size, mm.sizeBytes)
        assertEquals(spec.mmproj.sha256, mm.sha256)
        assertEquals(spec.mmproj.url, mm.primaryUrl)
        assertEquals(3_349_516_256L, spec.llm.size)
        assertEquals(557_368_096L, spec.mmproj.size)
        assertEquals("fa401b55b07ee70a54c6dae3903c783a6e65064312529ea57175cb5f8dec6634", spec.llm.sha256)
        assertEquals("042cc2561806cd3b5cb5efb25cab76911e3100c43cc09d854904f921924b1429", spec.mmproj.sha256)
        assertEquals("gemma-4-E2B_q4_0-it.gguf", spec.llm.name)
        assertEquals("mmproj-gemma-4-E2B-it-Q8_0.gguf", spec.mmproj.name)
        assertTrue(spec.llm.url.startsWith("https://huggingface.co/google/"))
        assertTrue(spec.mmproj.url.startsWith("https://huggingface.co/ggml-org/"))
        assertEquals("Apache-2.0", spec.licenseAr)
        assertEquals(230, spec.maxTokens)
        assertEquals(280, spec.imageMaxTokens)
        assertEquals("gemma4_e2b_qat", spec.modelId)
        assertEquals(3_906_884_352L, spec.totalBytes)
        assertEquals(spec.totalBytes + 27_553_815L, manifest.setupTotalBytes())
        assertTrue(spec.descriptionAr.isNotBlank())
        assertTrue(spec.minRamGb >= 6)
    }

    @Test fun `device advisor requires native bridge abi and 6GB RAM`() {
        val flagship = DeviceAdvisor.advise(15L * gb, "arm64-v8a", true)
        assertTrue(flagship.supported)
        assertEquals(AnalysisModel.GEMMA4, flagship.recommended)
        assertTrue(flagship.warningsAr.isEmpty())

        val minPhone = DeviceAdvisor.advise(6L * gb, "arm64-v8a", true)
        assertTrue(minPhone.supported)
        assertTrue("يجب التحذير من أقل من 8GB", minPhone.warningsAr.isNotEmpty())

        val midPhone = DeviceAdvisor.advise((4.5 * gb).toLong(), "arm64-v8a", true)
        assertFalse(midPhone.supported)
        assertNull(midPhone.recommended)
        assertTrue(midPhone.warningsAr.any { it.contains("6GB") })

        val emulator = DeviceAdvisor.advise((2.5 * gb).toLong(), "x86_64", true)
        assertFalse(emulator.supported)
        assertNull(emulator.recommended)

        val unsupportedAbi = DeviceAdvisor.advise(12L * gb, "armeabi-v7a", true)
        assertFalse(unsupportedAbi.supported)
        assertNull(unsupportedAbi.recommended)

        val noNative = DeviceAdvisor.advise(12L * gb, "arm64-v8a", false)
        assertFalse(noNative.supported)
        assertNull(noNative.recommended)
        assertTrue(noNative.warningsAr.isNotEmpty())
    }

    @Test fun `manifest parser falls back safely and tolerates unknown json`() {
        val bad = ModelManifest.parse("{not json")
        assertNotNull(bad.byKind("vlm_llm"))
        assertEquals(3, bad.files.size)
        val empty = ModelManifest.parse("{}")
        assertEquals(3, empty.files.size)
    }

    private object FileChecks {
        fun exists(path: String) = java.io.File(path).exists()
    }
}
