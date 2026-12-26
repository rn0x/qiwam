package me.rn0x.qiwam

import me.rn0x.qiwam.ai.MirrorConfig
import me.rn0x.qiwam.ai.ModelManifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * المرحلة 51 — اختبارات مرايا التنزيل: الروابط المدمجة أولاً (الأساسي ثم المرآة) ثم مرايا المستخدم من
 * smart_models/mirrors.txt بنطاق يعكس مسارات Hugging Face أو بروابط مباشرة لاسم الملف نفسه، بلا تكرار.
 */
class MirrorConfigTest {

    private val llm = "https://huggingface.co/google/gemma-4-E2B-it-qat-q4_0-gguf/resolve/main/gemma-4-E2B_q4_0-it.gguf"
    private val llmMirror = "https://hf-mirror.com/google/gemma-4-E2B-it-qat-q4_0-gguf/resolve/main/gemma-4-E2B_q4_0-it.gguf"
    private val llmFile = "gemma-4-E2B_q4_0-it.gguf"
    private val mm = "https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF/resolve/main/mmproj-gemma-4-E2B-it-Q8_0.gguf"
    private val mmMirror = "https://hf-mirror.com/ggml-org/gemma-4-E2B-it-GGUF/resolve/main/mmproj-gemma-4-E2B-it-Q8_0.gguf"
    private val mmFile = "mmproj-gemma-4-E2B-it-Q8_0.gguf"

    @Test fun `without user mirrors the built-in order is preserved`() {
        assertEquals(listOf(llm, llmMirror), MirrorConfig.expand(listOf(llm, llmMirror), llmFile, emptyList()))
        assertEquals(listOf(llm, llmMirror), MirrorConfig.expand(listOf(llm, llmMirror), llmFile, listOf("", "   ", "# تعليق")))
    }

    @Test fun `base domain mirror reflects the same Hugging Face paths after built-in urls`() {
        val result = MirrorConfig.expand(listOf(llm, llmMirror), llmFile, listOf("https://models.example.com/"))
        assertEquals(3, result.size)
        assertEquals(llm, result[0])
        assertEquals(llmMirror, result[1])
        assertEquals("https://models.example.com/google/gemma-4-E2B-it-qat-q4_0-gguf/resolve/main/gemma-4-E2B_q4_0-it.gguf", result[2])

        val mmResult = MirrorConfig.expand(listOf(mm, mmMirror), mmFile, listOf("https://models.example.com"))
        assertEquals("https://models.example.com/ggml-org/gemma-4-E2B-it-GGUF/resolve/main/mmproj-gemma-4-E2B-it-Q8_0.gguf", mmResult.last())
    }

    @Test fun `user mirror base with a path prefix keeps both prefix and model path`() {
        val result = MirrorConfig.expand(listOf(llm), llmFile, listOf("https://cdn.example.com/qiwam/models/"))
        assertEquals(
            "https://cdn.example.com/qiwam/models/google/gemma-4-E2B-it-qat-q4_0-gguf/resolve/main/gemma-4-E2B_q4_0-it.gguf",
            result[1]
        )
    }

    @Test fun `direct file urls apply only to the matching file name`() {
        val lines = listOf(
            "https://cdn.example.com/files/gemma-4-E2B_q4_0-it.gguf",
            "https://cdn.example.com/other/mmproj-gemma-4-E2B-it-Q8_0.gguf"
        )
        val llmResult = MirrorConfig.expand(listOf(llm), llmFile, lines)
        assertEquals(listOf(llm, "https://cdn.example.com/files/gemma-4-E2B_q4_0-it.gguf"), llmResult)
        // الرابط المباشر لملف mmproj لا يلوّث قائمة ملف llm، ولا يُعامل كنطاق قاعدة
        assertFalse(llmResult.any { it.contains("other/mmproj") })

        val mmResult = MirrorConfig.expand(listOf(mm), mmFile, lines)
        assertEquals(listOf(mm, "https://cdn.example.com/other/mmproj-gemma-4-E2B-it-Q8_0.gguf"), mmResult)
    }

    @Test fun `invalid non-http lines comments and duplicates are ignored`() {
        val lines = listOf(
            "# مرآة معطلة",
            "ftp://bad.example.com/model.gguf",
            "mirror.example.com",
            "https://models.example.com",
            "https://models.example.com",
            ""
        )
        val result = MirrorConfig.expand(listOf(llm, llm, llmMirror), llmFile, lines)
        assertEquals(listOf(llm, llmMirror, "https://models.example.com/google/gemma-4-E2B-it-qat-q4_0-gguf/resolve/main/gemma-4-E2B_q4_0-it.gguf"), result)
        assertEquals(result.size, result.toSet().size)
        assertFalse(result.any { it.startsWith("ftp://") })
        assertTrue(result.all { it.startsWith("https://") })
    }

    @Test fun `parseLines trims comments blank lines and caps entry count`() {
        val text = (0 until 30).joinToString("\n") { i -> if (i == 0) "# header" else if (i % 2 == 0) "  https://m$i.example.com  " else "   " }
        val parsed = MirrorConfig.parseLines(text)
        assertEquals(14, parsed.size)
        assertTrue(parsed.all { it.startsWith("https://m") && it.endsWith("example.com") })
        assertTrue(MirrorConfig.parseLines("  https://a.example.com  \n#x\n\n").single() == "https://a.example.com")
    }

    @Test fun `real gemma manifest urls expand with both built-in mirror and custom mirror`() {
        val manifest = ModelManifest.parse(TestData.readAsset("data/model_manifest.json"))
        val spec = manifest.byId("gemma4_llm")!!
        val result = MirrorConfig.expand(spec.urls, spec.fileName, listOf("https://own.example.com"))
        assertEquals(3, result.size)
        assertTrue(result[0].startsWith("https://huggingface.co/"))
        assertTrue(result[1].startsWith("https://hf-mirror.com/"))
        assertEquals("https://own.example.com/google/gemma-4-E2B-it-qat-q4_0-gguf/resolve/main/gemma-4-E2B_q4_0-it.gguf", result[2])
        assertTrue(result.all { it.endsWith("/" + spec.fileName) })
    }
}
