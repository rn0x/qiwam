package me.rn0x.qiwam

import me.rn0x.qiwam.domain.ai.MealTextParser
import me.rn0x.qiwam.domain.ai.NutritionDb
import me.rn0x.qiwam.domain.ai.ParsedMeal
import me.rn0x.qiwam.domain.model.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 41 — اختبارات فهم وصف الوجبة النصي/الصوتي (MealTextParser) على قاعدة الغذاء الحقيقية:
 * «رز 30 جرام دجاج مشوي 100 جرام» ← رز 30غ + دجاج مشوي 100غ بأرقام محسوبة من القاعدة.
 */
class MealTextParserTest {

    private val db: NutritionDb by lazy { TestData.nutritionDb }

    private fun parse(text: String): ParsedMeal = MealTextParser.parse(db, text)

    private fun ParsedMeal.one(id: String) = items.firstOrNull { it.food.id == id }

    private fun assertCalories(p: ParsedMeal) {
        p.items.forEach { item ->
            val facts = item.food.facts(item.grams)
            assertEquals("kcal ${item.food.id}", facts.kcal, item.kcal, 0.001)
            assertEquals("protein ${item.food.id}", facts.protein, item.protein, 0.001)
            assertEquals("carbs ${item.food.id}", facts.carb, item.carbs, 0.001)
            assertEquals("fat ${item.food.id}", facts.fat, item.fat, 0.001)
        }
    }

    @Test fun `owner example rice 30g grilled chicken 100g parses into two matched items`() {
        val p = parse("رز 30 جرام دجاج مشوي 100 جرام")
        assertEquals(2, p.items.size)
        val rice = p.one("curated_core_rice")!!
        val chicken = p.one("curated_core_chicken")!!
        assertEquals(30.0, rice.grams, 0.001)
        assertEquals(100.0, chicken.grams, 0.001)
        assertEquals("grilled", chicken.method)
        assertEquals(130.0 * 0.3, rice.kcal, 0.01)
        assertEquals(165.0 * 1.0, chicken.kcal, 0.01)
        assertEquals(204.0, p.totalKcal, 0.01)
        assertTrue(p.unmatched.isEmpty())
        assertCalories(p)
    }

    @Test fun `arabic-indic digits and qaram spelling parse identically`() {
        val a = parse("رز ٣٠ قرام و دجاج مشوي ١٠٠ قرام")
        val b = parse("رز 30 جرام دجاج مشوي 100 جرام")
        assertEquals(b.items.map { it.food.id to it.grams }, a.items.map { it.food.id to it.grams })
        assertEquals(b.totalKcal, a.totalKcal, 0.01)
    }

    @Test fun `number words hundred and thirty work with grams`() {
        val p = parse("مية جرام رز و ثلاثين جرام دجاج")
        val rice = p.one("curated_core_rice")!!
        val chicken = p.one("curated_core_chicken")!!
        assertEquals(100.0, rice.grams, 0.001)
        assertEquals(30.0, chicken.grams, 0.001)
        assertEquals(130.0 + 49.5, p.totalKcal, 0.01)
        assertCalories(p)
    }

    @Test fun `count before food uses standard piece weights`() {
        val p = parse("2 بيضة وكوب حليب")
        val egg = p.one("curated_egg_boiled")!!
        val milk = p.one("curated_core_milk")!!
        assertEquals(100.0, egg.grams, 0.001) // 2 × 50غ
        assertEquals(245.0, milk.grams, 0.001) // كوب حليب قياسي
        assertEquals(155.0, egg.kcal, 0.01)
        assertEquals(61.0 * 2.45, milk.kcal, 0.01)
        assertCalories(p)
    }

    @Test fun `dates banana avocado and toast common portions match`() {
        val p = parse("3 تمرات وموزة")
        assertEquals(2, p.items.size)
        val dates = p.items.first { it.food.id == "usda_168191" }
        val banana = p.one("usda_173944")!!
        assertEquals(45.0, dates.grams, 0.001) // 3 × 15غ
        assertEquals(126.0, banana.grams, 0.001) // حصة افتراضية = حصة الخدمة في القاعدة
        assertEquals(MealTextParser.GRAMS_DEFAULT, banana.gramsSource)
        assertEquals(277.0 * 0.45, dates.kcal, 0.01)
        assertEquals(89.0 * 1.26, banana.kcal, 0.01)

        val p2 = parse("نص أفوكادو و2 توست")
        val avo = p2.one("curated_avocado")!!
        val toast = p2.one("curated_core_bread")!!
        assertEquals(75.0, avo.grams, 0.001)
        assertEquals(70.0, toast.grams, 0.001)
        assertEquals(120.0, avo.kcal, 0.01)
        assertEquals(185.5, toast.kcal, 0.01)
        assertCalories(p2)
    }

    @Test fun `spoon and slice units and half kilo work`() {
        val oil = parse("ملعقة زيت زيتون").one("curated_core_olive_oil")!!
        assertEquals(15.0, oil.grams, 0.001)
        assertEquals(884.0 * 0.15, oil.kcal, 0.01)

        val slices = parse("3 شرائح توست").one("curated_core_bread")!!
        assertEquals(105.0, slices.grams, 0.001) // 3 × 35غ
        assertEquals(265.0 * 1.05, slices.kcal, 0.01)

        val half = parse("نص كيلو دجاج").one("curated_core_chicken")!!
        assertEquals(500.0, half.grams, 0.001)
        assertEquals(825.0, half.kcal, 0.01)

        // ملعقة صغيرة = 5غ
        val tsp = parse("ملعقة صغيرة زيت زيتون").one("curated_core_olive_oil")!!
        assertEquals(5.0, tsp.grams, 0.001)
    }

    @Test fun `meal type hint is detected and removed from food phrase`() {
        val p = parse("فطوري كان 2 بيضة وكوب حليب")
        assertEquals(MealType.BREAKFAST, p.mealTypeHint)
        assertEquals(2, p.items.size)
        assertEquals(2, parse("الغداء رز 150 جرام وصدر دجاج 120 جرام").items.size)
        assertEquals(MealType.LUNCH, parse("الغداء رز 150 جرام وصدر دجاج 120 جرام").mealTypeHint)
        assertEquals(MealType.DINNER, parse("العشاء سلطة").mealTypeHint)
        assertEquals(MealType.SNACK, parse("وجبة خفيفة موزة").mealTypeHint)
    }

    @Test fun `explicit meal with rice chicken salad calculates deterministic totals`() {
        val p = parse("رز أبيض 150 جرام مع صدر دجاج مشوي 120 جرام وسلطة")
        assertEquals(3, p.items.size)
        val rice = p.one("curated_core_rice")!!
        val chicken = p.one("curated_core_chicken")!!
        val salad = p.one("curated_salad_green")!!
        assertEquals(150.0, rice.grams, 0.001)
        assertEquals(120.0, chicken.grams, 0.001)
        assertEquals(150.0, salad.grams, 0.001) // حصة افتراضية = 150غ
        assertEquals(195.0 + 198.0 + 37.5, p.totalKcal, 0.01)
        assertCalories(p)
    }

    @Test fun `waw separated order and digits-only shorthand work`() {
        val p = parse("دجاج مشوي 100 جرام و رز 50 جرام")
        assertEquals(2, p.items.size)
        assertEquals(100.0, p.one("curated_core_chicken")!!.grams, 0.001)
        assertEquals(50.0, p.one("curated_core_rice")!!.grams, 0.001)

        // «رز 30» بلا وحدة = 30 غراماً (اختصار شائع في الكلام)
        val shorthand = parse("رز 30 دجاج 100")
        assertEquals(30.0, shorthand.one("curated_core_rice")!!.grams, 0.001)
        assertEquals(100.0, shorthand.one("curated_core_chicken")!!.grams, 0.001)
    }

    @Test fun `water is water not a hundred number when not followed by a mass unit`() {
        val p = parse("كوب ميه")
        assertEquals(1, p.items.size)
        assertEquals("afcd_F008377", p.items[0].food.id)
        assertEquals(0.0, p.totalKcal, 0.001)

        val water100 = parse("كوب ميه و ميه جرام رز")
        val rice = water100.one("curated_core_rice")
        assertNotNull(rice)
        assertEquals(100.0, rice!!.grams, 0.001)
    }

    @Test fun `unknown phrase is reported in unmatched without inventing calories`() {
        val p = parse("رز 30 جرام زقزوق 20 جرام")
        assertNotNull(p.one("curated_core_rice"))
        assertEquals(30.0, p.one("curated_core_rice")!!.grams, 0.001)
        assertTrue("غير المعروف يجب أن يُذكر", p.unmatched.isNotEmpty())
        assertEquals(1, p.items.size)
        assertEquals(39.0, p.totalKcal, 0.01)
        assertCalories(p)
    }

    @Test fun `empty or filler-only text returns empty result safely`() {
        val empty = parse("")
        assertTrue(empty.isEmpty)
        assertNull(empty.mealTypeHint)
        val filler = parse("اكلت اليوم بس")
        assertTrue(filler.isEmpty)
        assertTrue(filler.unmatched.isEmpty())
        assertFalse(parse("رز").isEmpty)
    }

    @Test fun `gemma style arabic and english names resolve to database foods`() {
        val ar = parse("أرز أبيض 30 g و دجاج مشوي 100 g")
        assertEquals(2, ar.items.size)
        val arRice = ar.one("curated_core_rice")!!
        val arChicken = ar.one("curated_core_chicken")!!
        assertEquals(30.0, arRice.grams, 0.001)
        assertEquals(100.0, arChicken.grams, 0.001)
        assertEquals("grilled", arChicken.method)

        val en = parse("grilled chicken 100 g و white rice 30 g")
        assertEquals(2, en.items.size)
        assertEquals(100.0, en.one("curated_core_chicken")!!.grams, 0.001)
        assertEquals(30.0, en.one("curated_core_rice")!!.grams, 0.001)

        // «بيض مقلي» يُطابق المقلي و«بيض مسلوق» المسلوق (لا يُستبدل بالمسلوق تلقائياً)
        assertEquals("curated_egg_fried", parse("بيض مقلي 2").items[0].food.id)
        assertEquals("curated_egg_boiled", parse("بيض مسلوق 2").items[0].food.id)
        assertEquals("curated_egg_fried", parse("fried egg 2").items[0].food.id)
    }

    @Test fun `exact dish names from the database still match`() {
        val p = parse("كبسة 250 جرام")
        assertEquals(1, p.items.size)
        assertEquals(250.0, p.items[0].grams, 0.001)
        assertTrue(p.items[0].food.nameAr.contains("كبس"))
        assertCalories(p)

        val sh = parse("شاورما 200 جرام")
        assertEquals(1, sh.items.size)
        assertTrue(sh.items[0].food.nameAr.contains("شاورما"))
    }
}
