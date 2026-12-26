package me.rn0x.qiwam

import me.rn0x.qiwam.domain.ai.FoodMatcher
import me.rn0x.qiwam.domain.ai.NutritionDb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodMatcherTest {
    private val db: NutritionDb by lazy { NutritionDb.fromJson(TestData.readAsset("data/nutrition/nutrition_db.json")) }

    private fun match(en: String, method: String = "") = FoodMatcher.match(db, en, "", method)

    @Test fun `exact aliases resolve common components and hidden ingredients with curated priority`() {
        assertEquals("curated_core_oil", match("oil")!!.food.id)
        assertEquals("curated_core_salt", match("salt")!!.food.id)
        assertEquals("curated_core_sugar", match("sugar")!!.food.id)
        assertEquals("curated_core_olive_oil", match("olive oil")!!.food.id)
        assertEquals("curated_core_sauce".replace("sauce", "tomato_sauce"), match("tomato sauce")!!.food.id)
        assertEquals("curated_core_ghee", match("ghee")!!.food.id)
        assertEquals("curated_baked_beans", match("beans")!!.food.id)
        assertEquals("curated_baked_beans", match("baked beans")!!.food.id)
        assertEquals("فاصوليا مطبوخة", match("beans")!!.food.displayAr)
        listOf("white rice", "chicken breast", "burger bun", "pizza crust", "ketchup", "beef patty", "cheese", "tomato", "egg", "banana").forEach { q ->
            val m = match(q)
            assertNotNull("لم يُطابق: $q", m)
            assertTrue("تطابق مباشر متوقع: $q => ${m!!.food.id}", m.exact)
            assertTrue(m.score >= 0.99f)
        }
        assertTrue(match("cheese")!!.food.kcal100 in 300.0..450.0)
        assertTrue(match("white rice")!!.food.kcal100 in 110.0..150.0)
    }

    @Test fun `arabic names and plural cleanup match the same foods`() {
        assertNotNull(match("أرز"))
        assertTrue(match("أرز")!!.food.nameEn.contains("rice", true))
        assertTrue(match("tomatoes")!!.food.nameEn.contains("tomato", true))
        assertTrue(match("eggs")!!.food.nameEn.contains("egg", true))
        assertTrue(match("french fries")!!.food.nameEn.contains("fries", true))
        assertTrue(match("chicken")!!.food.nameEn.contains("chicken", true))
    }

    @Test fun `method words guide selection without requiring them as food tokens`() {
        val plain = match("egg", "boiled")
        assertNotNull(plain)
        assertTrue(plain!!.food.nameEn.contains("egg", true))
        val chicken = match("chicken breast", "grilled")
        assertNotNull(chicken)
        assertTrue(chicken!!.food.nameEn.contains("chicken", true))
        val tomato = match("tomato slices", "")
        assertNotNull(tomato)
        assertTrue(tomato!!.food.nameEn.contains("tomato", true))
    }

    @Test fun `unknown non-food and tableware names are rejected`() {
        assertNull(match("zzzx qqqv"))
        assertNull(match("fork"))
        assertNull(match(""))
        assertNull(match("   "))
    }

    @Test fun `search returns bilingual candidates`() {
        val hits = db.search("rice", 5)
        assertTrue(hits.isNotEmpty())
        assertTrue(hits.any { it.nameEn.contains("rice", true) })
        val arHits = db.search("جبنة", 5)
        assertTrue(arHits.any { it.nameAr.contains("جبن") })
    }
}
