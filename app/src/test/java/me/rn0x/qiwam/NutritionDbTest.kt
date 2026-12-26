package me.rn0x.qiwam

import me.rn0x.qiwam.domain.ai.ArabicText
import me.rn0x.qiwam.domain.ai.NutritionDb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionDbTest {
    private val db: NutritionDb by lazy { NutritionDb.fromJson(TestData.readAsset("data/nutrition/nutrition_db.json")) }

    @Test fun `unified database is large, merged from multiple sources and every item has Arabic name`() {
        assertTrue("عدد الأطعمة ${db.foods.size}", db.foods.size >= 8500)
        assertEquals(db.foods.size, db.foods.map { it.id }.toSet().size)
        val sources = db.foods.map { it.source }.toSet()
        listOf("usda_fdc", "uk_cofid_2021", "au_afcd_r3", "fao_wafct_2019", "kaggle_egyptian", "curated_core").forEach {
            assertTrue("مصدر مفقود: $it", it in sources)
        }
        db.foods.forEach { f ->
            assertTrue("اسم إنجليزي فارغ: ${f.id}", f.nameEn.isNotBlank())
            assertTrue("اسم عربي فارغ: ${f.id}", f.nameAr.isNotBlank())
            assertTrue("الاسم العربي ليس عربياً: ${f.id} => ${f.nameAr}", ArabicText.containsArabic(f.nameAr))
            assertTrue("سعرات غير منطقية: ${f.id} ${f.kcal100}", f.kcal100 in 0.0..950.0)
            assertTrue("ماكروز غير منطقية: ${f.id}", f.protein100 in 0.0..100.0 && f.carb100 in 0.0..100.0 && f.fat100 in 0.0..100.0)
        }
        assertTrue("المرادفات قليلة", db.aliasIndex.size >= 9000)
        assertTrue("فهرس الرموز صغير", db.tokenIndex.size >= 2000)
    }

    @Test fun `core dishes and hidden ingredients exist with Arabic names`() {
        fun must(query: String): me.rn0x.qiwam.domain.ai.NutritionFood {
            val f = db.exact(query).firstOrNull()
            assertNotNull("مفقود: $query", f)
            return f!!
        }
        listOf("white rice", "chicken breast", "burger bun", "pizza crust", "ketchup", "beef patty", "cheese", "tomato sauce", "egg", "olive oil", "oil", "butter", "ghee", "sugar", "salt", "spices").forEach {
            val f = must(it)
            assertTrue("عربي مفقود: $it", ArabicText.containsArabic(f.nameAr))
        }
        val rice = must("white rice")
        assertTrue(rice.kcal100 in 120.0..140.0)
        assertEquals(180.0, rice.servingG, 0.01)
        val oil = must("oil")
        assertTrue(oil.kcal100 in 880.0..900.0)
        val salt = must("salt")
        assertTrue(salt.nameAr.contains("ملح"))
    }

    @Test fun `facts are deterministic per 100 grams`() {
        val rice = db.foods.first { it.id == "curated_white_rice" || it.id == "curated_core_rice" }
        val f = rice.facts(180.0)
        assertEquals(rice.kcal100 * 1.8, f.kcal, 0.001)
        assertEquals(rice.protein100 * 1.8, f.protein, 0.001)
        assertEquals(0.0, db.factsForTestZero(), 0.001)
    }

    private fun NutritionDb.factsForTestZero(): Double {
        val any = foods.firstOrNull() ?: return 0.0
        return any.facts(0.0).kcal
    }
}
