package me.rn0x.qiwam

import me.rn0x.qiwam.ai.AnalyzeOptions
import me.rn0x.qiwam.ai.PortionSizeChoice
import me.rn0x.qiwam.ai.SmartVlmAnalyzer
import me.rn0x.qiwam.ai.VlmModelCatalog
import me.rn0x.qiwam.ai.VlmPrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VlmContractTest {

    @Test fun `Gemma 4 E2B prompt contains new visible hidden and method schema rules`() {
        val prompt = VlmPrompt.systemPrompt(
            AnalyzeOptions(weightHintG = 250.0, sizeChoice = PortionSizeChoice.LARGE, userText = "بدون زيت", retryHint = "Fix JSON")
        )
        assertTrue(prompt.contains("food vision analyzer"))
        assertTrue(prompt.contains("ONE JSON object only"))
        listOf(
            "\"f\"", "\"d\"", "\"v\"", "\"h\"", "unit", "method",
            "piece", "slice", "cup", "bowl", "glass", "can", "bottle", "tbsp", "tsp",
            "raw", "boiled", "steamed", "grilled", "fried", "roasted", "baked", "toasted", "cooked", "unknown",
            "ONLY edible food components you can actually SEE",
            "Never use layers as items",
            "Do NOT list oil, butter, sugar, salt, spices or water in v",
            "cooking ingredients likely used but NOT visible",
            "method MUST be one of", "toasted for buns and bread", "oil and spices",
            "never used to calculate calories", "Do not include calories, grams or nutrition",
            "Examples:", "weight_g: 250", "portion: large", "بدون زيت", "Fix JSON"
        ).forEach { assertTrue("عنصر مفقود من مطالبة Gemma: $it", prompt.contains(it)) }
        assertFalse(prompt.contains("{user_text}"))
        assertFalse(prompt.contains("{weight_hint}"))
        assertFalse(prompt.contains("{size_choice}"))
        assertFalse(prompt.contains("grams_est"))
        assertTrue(SmartVlmAnalyzer.preferredThreads() in 2..4)
        assertEquals(1, VlmModelCatalog.all.size)
        assertEquals(280, SmartVlmAnalyzer.imageMaxTokens(VlmModelCatalog.GEMMA4))
        assertTrue(VlmPrompt.USER_DEFAULT.contains("JSON"))
    }

    @Test fun `parser reads valid visible and hidden schema`() {
        val raw = """{"f":1,"d":"burger","v":[["burger bun","piece",1,"toasted",0.95],["beef patty","piece",1,"grilled",0.9],["cheese","slice",1,"cooked",0.85],["ketchup","tbsp",1,"cooked",0.6]],"h":[["oil",0.3],["salt",1.4]]}"""
        val r = SmartVlmAnalyzer.parseRaw(raw, "Gemma 4 E2B")
        assertNotNull(r)
        assertTrue(r!!.jsonValid && r.isFood)
        assertEquals("burger", r.dishHint)
        assertEquals(4, r.visible.size)
        assertEquals("burger bun", r.visible[0].nameEn)
        assertEquals("piece", r.visible[0].unit)
        assertEquals(1.0, r.visible[0].count, 0.001)
        assertEquals("toasted", r.visible[0].method)
        assertEquals(0.95f, r.visible[0].confidence, 0.0001f)
        assertEquals(2, r.hidden.size)
        assertEquals("salt", r.hidden[0].nameEn)
        assertEquals(1.0f, r.hidden[0].confidence, 0.0001f)
        assertEquals("oil", r.hidden[1].nameEn)
        assertEquals(0.3f, r.hidden[1].confidence, 0.0001f)
        assertFalse(r.javaClass.declaredFields.any { it.name.contains("calor", true) })
    }

    @Test fun `parser merges duplicate visible items taking max count and drops invalid hidden names`() {
        val dup = SmartVlmAnalyzer.parseRaw(
            """{"f":1,"d":"kabsa","v":[["chicken","piece",1,"cooked",0.8],["chicken","piece",2,"cooked",0.9],["white rice","cup",1,"steamed",0.95]],"h":[["oil",0.3],["cooking wine",0.8],["salt",0.4],["oil",0.6]]}""",
            "Gemma 4 E2B"
        )
        assertNotNull(dup)
        assertTrue(dup!!.jsonValid)
        assertEquals(2, dup.visible.size)
        assertEquals(2.0, dup.visible[0].count, 0.001)
        assertEquals(0.9f, dup.visible[0].confidence, 0.0001f)
        // hidden: cooking wine غير مسموح، oil يدمج بأعلى ثقة
        assertEquals(2, dup.hidden.size)
        assertEquals(0.6f, dup.hidden[0].confidence, 0.0001f)
        assertEquals("oil", dup.hidden[0].nameEn)
        assertEquals("salt", dup.hidden[1].nameEn)
    }

    @Test fun `parser sanitizes invalid units methods and counts`() {
        val r = SmartVlmAnalyzer.parseRaw(
            """{"f":1,"d":"plate","v":[["rice","handful",99,"microwaved",-2],["egg","piece",0.2,"boiled",2.5]],"h":[]}""",
            "Gemma 4 E2B"
        )
        assertNotNull(r)
        assertTrue(r!!.jsonValid)
        assertEquals("piece", r.visible[0].unit)
        assertEquals(12.0, r.visible[0].count, 0.001)
        assertEquals("unknown", r.visible[0].method)
        assertEquals(0.0f, r.visible[0].confidence, 0.0001f)
        assertEquals("piece", r.visible[1].unit)
        assertEquals(0.5, r.visible[1].count, 0.001)
        assertEquals("boiled", r.visible[1].method)
        assertEquals(1.0f, r.visible[1].confidence, 0.0001f)
    }

    @Test fun `parser handles non food and rejects malformed or error output`() {
        val nonFood = SmartVlmAnalyzer.parseRaw("""{"f":0,"d":"","v":[],"h":[]}""", "Gemma 4 E2B")
        assertNotNull(nonFood)
        assertTrue(nonFood!!.jsonValid && !nonFood.isFood)
        assertTrue(nonFood.visible.isEmpty() && nonFood.hidden.isEmpty())

        // f=1 بلا مكوّنات → غير صالح ليُطلق إعادة التوليد
        val emptyFood = SmartVlmAnalyzer.parseRaw("""{"f":1,"d":"pizza","v":[],"h":[]}""", "Gemma 4 E2B")
        assertNotNull(emptyFood)
        assertFalse(emptyFood!!.jsonValid)

        // f=0 مع مكوّنات → غير صالح
        val weird = SmartVlmAnalyzer.parseRaw("""{"f":0,"d":"","v":[["rice","cup",1,"cooked",0.9]],"h":[]}""", "Gemma 4 E2B")
        assertNotNull(weird)
        assertFalse(weird!!.jsonValid)

        assertNull(SmartVlmAnalyzer.parseRaw("", "x"))
        assertNull(SmartVlmAnalyzer.parseRaw("ليس JSON إطلاقاً", "x"))
        assertNull(SmartVlmAnalyzer.parseRaw("""{"error":"failed to load model"}""", "x"))
        assertNull(SmartVlmAnalyzer.parseRaw("""{"d":"pizza","v":[]}""", "x"))
        assertNull(SmartVlmAnalyzer.parseRaw("{\"f\":1,\"v\":[[\"rice\"", "x"))
    }

    @Test fun `parser tolerates fenced json and salvage balanced object`() {
        val fenced = "```json\n{\"f\":1,\"d\":\"kabsa\",\"v\":[[\"white rice\",\"cup\",1,\"cooked\",0.9]],\"h\":[]}\n```"
        val r = SmartVlmAnalyzer.parseRaw(fenced, "Gemma 4 E2B")
        assertNotNull(r)
        assertTrue(r!!.jsonValid)
        assertEquals("kabsa", r.dishHint)
        val withProse = "Here is the analysis: {\"f\":1,\"d\":\"pizza\",\"v\":[[\"pizza crust\",\"slice\",2,\"baked\",0.9]],\"h\":[[\"olive oil\",0.3]]} done."
        val r2 = SmartVlmAnalyzer.parseRaw(withProse, "Gemma 4 E2B")
        assertNotNull(r2)
        assertTrue(r2!!.jsonValid)
        assertEquals(2.0, r2.visible[0].count, 0.001)
        assertEquals("olive oil", r2.hidden[0].nameEn)
    }
}
