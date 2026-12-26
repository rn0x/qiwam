package me.rn0x.qiwam

import me.rn0x.qiwam.ai.LocalModelCatalog
import me.rn0x.qiwam.ai.LocalModelGuide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalModelGuideTest {

    @Test fun `three unified local models are described`() {
        assertEquals(3, LocalModelCatalog.all.size)
        assertEquals(listOf("gemma", "foodseg", "whisper"), LocalModelCatalog.all.map { it.id })
        assertEquals(
            listOf(LocalModelCatalog.ID_GEMMA, LocalModelCatalog.ID_FOODSEG, LocalModelCatalog.ID_WHISPER),
            LocalModelCatalog.all.map { it.id }
        )
    }

    @Test fun `gemma is one model composed of two manifest files`() {
        val g = LocalModelCatalog.GEMMA
        assertEquals(listOf("vlm_llm", "vlm_mmproj"), g.manifestKinds)
        assertFalse(g.bundled)
        assertEquals("Apache-2.0", g.licenseAr)
        assertEquals("3.91 GB", g.sizeLabelAr)
    }

    @Test fun `foodseg is bundled and ready without download`() {
        val f = LocalModelCatalog.FOODSEG
        assertTrue(f.bundled)
        assertEquals(listOf("segmentation"), f.manifestKinds)
        assertEquals("MIT", f.licenseAr)
        assertTrue(f.requirementsAr.contains("مدمج"))
    }

    @Test fun `whisper is optional download outside model manifest`() {
        val w = LocalModelCatalog.WHISPER
        assertFalse(w.bundled)
        assertTrue(w.manifestKinds.isEmpty())
        assertEquals("MIT", w.licenseAr)
        assertEquals("190 MB", w.sizeLabelAr)
    }

    @Test fun `every manifest kind maps to exactly one model`() {
        assertEquals(LocalModelCatalog.GEMMA, LocalModelCatalog.byKind("vlm_llm"))
        assertEquals(LocalModelCatalog.GEMMA, LocalModelCatalog.byKind("vlm_mmproj"))
        assertEquals(LocalModelCatalog.FOODSEG, LocalModelCatalog.byKind("segmentation"))
        assertNull(LocalModelCatalog.byKind("unknown_kind"))
        val kinds = LocalModelCatalog.all.flatMap { it.manifestKinds }
        assertEquals(kinds.size, kinds.toSet().size)
    }

    @Test fun `all models explain enabled features and requirements in Arabic`() {
        val arabic = Regex("[\\u0600-\\u06FF]")
        for (m in LocalModelCatalog.all) {
            assertTrue("title: ${m.titleAr}", arabic.containsMatchIn(m.titleAr))
            assertTrue("summary: ${m.id}", arabic.containsMatchIn(m.summaryAr))
            assertTrue("requirements: ${m.id}", arabic.containsMatchIn(m.requirementsAr))
            assertTrue("enables: ${m.id}", m.enablesAr.isNotEmpty())
            assertTrue("enables arabic: ${m.id}", m.enablesAr.all { arabic.containsMatchIn(it) })
            assertTrue("license: ${m.id}", m.licenseAr.isNotBlank())
            assertTrue("size: ${m.id}", m.sizeLabelAr.contains("MB") || m.sizeLabelAr.contains("GB"))
        }
    }

    @Test fun `byId resolves guides and rejects unknown ids`() {
        assertEquals(LocalModelCatalog.FOODSEG, LocalModelCatalog.byId(LocalModelCatalog.ID_FOODSEG))
        assertNull(LocalModelCatalog.byId("nope"))
    }

    @Test fun `features available without any download are listed`() {
        assertTrue(LocalModelCatalog.alwaysAvailableAr.size >= 5)
        val arabic = Regex("[\\u0600-\\u06FF]")
        assertTrue(LocalModelCatalog.alwaysAvailableAr.all { arabic.containsMatchIn(it) })
    }
}
