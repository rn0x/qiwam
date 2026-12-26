package me.rn0x.qiwam

import me.rn0x.qiwam.domain.ai.FoodMatcher
import me.rn0x.qiwam.domain.ai.NutritionDb
import me.rn0x.qiwam.domain.ai.QuantityEstimator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuantityEstimatorTest {
    private val db: NutritionDb by lazy { NutritionDb.fromJson(TestData.readAsset("data/nutrition/nutrition_db.json")) }
    private fun food(q: String) = FoodMatcher.match(db, q, "", "")!!.food

    @Test fun `canonical units accept plurals and abbreviations`() {
        assertEquals("piece", QuantityEstimator.canonicalUnit("pieces"))
        assertEquals("piece", QuantityEstimator.canonicalUnit("pcs"))
        assertEquals("slice", QuantityEstimator.canonicalUnit("slices"))
        assertEquals("cup", QuantityEstimator.canonicalUnit("cups"))
        assertEquals("tbsp", QuantityEstimator.canonicalUnit("tablespoons"))
        assertEquals("tsp", QuantityEstimator.canonicalUnit("tsp"))
        assertEquals("g", QuantityEstimator.canonicalUnit("grams"))
        assertEquals("g", QuantityEstimator.canonicalUnit("unknown_unit"))
    }

    @Test fun `unit plus count produce realistic grams with caps`() {
        assertEquals(180.0, QuantityEstimator.gramsFor(food("white rice"), "cup", 1.0), 0.001)
        assertEquals(75.0, QuantityEstimator.gramsFor(food("burger bun"), "piece", 1.0), 0.001)
        assertEquals(20.0, QuantityEstimator.gramsFor(food("cheese"), "slice", 1.0), 0.001)
        assertEquals(15.0, QuantityEstimator.gramsFor(food("ketchup"), "tbsp", 1.0), 0.001)
        assertEquals(120.0, QuantityEstimator.gramsFor(food("chicken"), "piece", 1.0), 0.001)
        assertEquals(240.0, QuantityEstimator.gramsFor(food("chicken"), "piece", 2.0), 0.001)
        // السقوف: 5 قطع دجاج لا تتجاوز 350غ، و8 شرائح بيتزا لا تتجاوز 480غ، و20 ملعقة كاتشب لا تتجاوز 120غ
        assertEquals(350.0, QuantityEstimator.gramsFor(food("chicken"), "piece", 5.0), 0.001)
        assertEquals(480.0, QuantityEstimator.gramsFor(food("pizza crust"), "slice", 8.0), 0.001)
        assertEquals(120.0, QuantityEstimator.gramsFor(food("ketchup"), "tbsp", 20.0), 0.001)
        assertEquals(150.0, QuantityEstimator.gramsFor(food("white rice"), "g", 0.0, 150.0), 0.001)
    }

    @Test fun `segmentation fusion preserves group mass and moves shares toward visual masks`() {
        val base = listOf(180.0, 120.0, 15.0)
        val shares = listOf(0.40, 0.45, 0.15)
        val weights = listOf(1.1, 1.15, 0.55)
        val fused = QuantityEstimator.fuseWithSegmentation(base, shares, weights, alpha = 0.30)
        assertEquals(base.sum(), fused.sum(), 0.01)
        assertTrue("نسبة الأرز يجب أن تنخفض بصرياً", fused[0] < base[0])
        assertTrue("نسبة الدجاج يجب أن ترتفع بصرياً", fused[1] > base[1])
        // عنصر واحد فقط له قناع → لا تغيير
        val one = QuantityEstimator.fuseWithSegmentation(base, listOf(0.5, null, null), weights, 0.3)
        assertEquals(base, one)
    }

    @Test fun `hidden ingredients get small bounded estimates by type and confidence`() {
        val oil5 = QuantityEstimator.hiddenGrams(food("oil"), "oil", 0.4f)
        val oilHi = QuantityEstimator.hiddenGrams(food("oil"), "oil", 0.95f)
        val salt = QuantityEstimator.hiddenGrams(food("salt"), "salt", 0.5f)
        val sugar = QuantityEstimator.hiddenGrams(food("sugar"), "sugar", 0.5f)
        assertTrue(oil5 in 2.0..6.0)
        assertTrue(oilHi > oil5 && oilHi <= 12.0)
        assertEquals(1.0, salt, 0.001)
        assertTrue(sugar in 4.0..10.0)
    }
}
