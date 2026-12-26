package me.rn0x.qiwam

import com.google.gson.JsonParser
import me.rn0x.qiwam.ai.AnalysisItem
import me.rn0x.qiwam.ai.AnalysisMeta
import me.rn0x.qiwam.ai.HiddenAdjustment
import me.rn0x.qiwam.ai.MealAnalysisReport
import me.rn0x.qiwam.ai.MealReportMath
import me.rn0x.qiwam.ai.Range90
import me.rn0x.qiwam.ai.Totals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MealReportTest {
    private fun item(id: String, grams: Double, kcal: Double, p: Double, c: Double, f: Double) = AnalysisItem(
        nameEn = "food", nameAr = "طعام", ontologyId = id, cookingMethod = "cooked", grams = grams,
        gramsSource = "vlm_estimate", kcal = kcal, proteinG = p, carbG = c, fatG = f, confidence = 0.8
    )

    private val items = listOf(
        item("rice", 200.0, 260.0, 5.4, 56.0, 0.6),
        item("chicken", 150.0, 247.5, 46.5, 0.0, 5.4)
    )
    private val hidden = listOf(HiddenAdjustment("دهون مضافة (تقديري)", 8.0, 70.2, true))

    @Test fun `totals equal sum of items plus hidden adjustments`() {
        val t = MealReportMath.sums(items, hidden)
        assertEquals(358.0, t.grams, 0.01)
        assertEquals(260.0 + 247.5 + 70.2, t.kcal, 0.05)
        assertEquals(51.9, t.proteinG, 0.05)
        assertEquals(56.0, t.carbG, 0.05)
        assertEquals(6.0, t.fatG, 0.05)
        // كل تقدير مخفي موسوم is_estimated
        assertTrue(hidden.all { it.isEstimated })
    }

    @Test fun `range widens with hidden or ambiguous items and stays valid`() {
        val base = MealReportMath.range(600.0, MealAnalysisReport.ACTION_ACCEPT, false, false)
        val wide = MealReportMath.range(600.0, MealAnalysisReport.ACTION_ASK_USER_CHOICE, true, true)
        assertTrue(base.kcalLow < 600.0 && base.kcalHigh > 600.0)
        assertTrue(wide.kcalHigh - wide.kcalLow > base.kcalHigh - base.kcalLow)
        assertTrue(wide.kcalLow >= 0.0)
        val zero = MealReportMath.range(0.0, MealAnalysisReport.ACTION_ACCEPT, false, false)
        assertEquals(0.0, zero.kcalLow, 0.001)
    }

    @Test fun `json contract has required fields and invariant totals`() {
        val totals = MealReportMath.sums(items, hidden)
        val report = MealAnalysisReport(
            dishName = "أرز ودجاج", dishNameEn = "rice and chicken", items = items, hiddenAdjustments = hidden,
            totals = totals, range90 = Range90(500.0, 720.0),
            uncertaintyReasons = listOf("hidden_ingredients"), action = "accept", question = null,
            meta = AnalysisMeta("strong", "qwen3-vl-2b", 12345, listOf("usda_fdc"), true)
        )
        val root = JsonParser.parseString(report.toJson()).asJsonObject
        val required = listOf("dish_name", "dish_name_en", "items", "hidden_adjustments", "totals", "range_90", "uncertainty_reasons", "action", "question", "meta")
        assertFalse("CalorieK أُزيل نهائياً من العقد", root.has("caloriek_check"))
        required.forEach { assertTrue("حقل ناقص: $it", root.has(it)) }
        val jItems = root.getAsJsonArray("items")
        assertEquals(2, jItems.size())
        val it0 = jItems[0].asJsonObject
        listOf("name_en", "name_ar", "ontology_id", "cooking_method", "grams", "grams_source", "kcal", "protein_g", "carb_g", "fat_g", "confidence", "status", "source")
            .forEach { assertTrue("حقل عنصر ناقص: $it", it0.has(it)) }
        assertEquals("db_grounded", it0.get("source").asString)
        assertEquals("verified", it0.get("status").asString)
        val jTot = root.getAsJsonObject("totals")
        assertEquals(totals.kcal, jTot.get("kcal").asDouble, 0.05)
        val sumItems = jItems.sumOf { it.asJsonObject.get("kcal").asDouble } + root.getAsJsonArray("hidden_adjustments").sumOf { it.asJsonObject.get("kcal").asDouble }
        assertEquals("الإجمالي = مجموع العناصر + المخفي", sumItems, jTot.get("kcal").asDouble, 0.15)
        val adj = root.getAsJsonArray("hidden_adjustments")[0].asJsonObject
        assertTrue(adj.get("is_estimated").asBoolean)
        assertEquals("strong", root.getAsJsonObject("meta").get("tier").asString)
        assertTrue(root.get("question").isJsonNull)
    }

    @Test fun `estimate built from report keeps totals and includes hidden row`() {
        val totals = MealReportMath.sums(items, hidden)
        val report = MealAnalysisReport(
            dishName = "أرز ودجاج", dishNameEn = "", items = items, hiddenAdjustments = hidden, totals = totals,
            range90 = Range90(500.0, 720.0), uncertaintyReasons = emptyList(),
            action = "accept", question = null, meta = AnalysisMeta("light", "visionpsy2-850m", 11000, emptyList())
        )
        val est = MealReportMath.estimateFromReport(report, "تحليل")
        assertEquals(3, est.ingredients.size)
        assertEquals(totals.kcal, est.totalCalories, 0.05)
        assertEquals(totals.grams, est.totalGrams, 0.05)
        assertEquals(totals.proteinG, est.totalProtein, 0.05)
        assertFalse(est.ingredients.last().ontologyId.isNullOrBlank())
        // المكوّن المحتمل غير المرئي موسوم isEstimated باسم نظيف (بدون علامات استفهام)
        val hiddenRow = est.ingredients.last()
        assertTrue(hiddenRow.isEstimated)
        assertEquals("دهون مضافة (تقديري)", hiddenRow.nameAr)
        assertFalse(hiddenRow.nameAr.contains("?"))
        assertFalse(est.ingredients.first().isEstimated)
    }
}
