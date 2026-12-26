package me.rn0x.qiwam

import me.rn0x.qiwam.domain.ai.IngredientLibrary
import me.rn0x.qiwam.domain.ai.NutritionDb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IngredientLibraryTest {
    private val db: NutritionDb by lazy { NutritionDb.fromJson(TestData.readAsset("data/nutrition/nutrition_db.json")) }

    private fun search(query: String, category: String? = null, limit: Int = 100) =
        IngredientLibrary.search(db, query, category, limit = limit)

    @Test fun `unified library exposes all thousands of foods with simple categories and no regional sections`() {
        val all = search("", limit = 200)
        assertTrue("المكتبة يجب أن تكون بالآلاف: ${all.totalLibrary}", all.totalLibrary >= 8500)
        assertTrue(all.items.isNotEmpty())
        assertTrue("التصفح الافتراضي لا يعرض الأطباق الجاهزة", all.items.none { it.category == "dish" })
        assertTrue("الأول يجب أن يكون من العناصر الشائعة (أرز): ${all.items.take(3).map { it.displayAr }}", all.items.first().displayAr.contains("أرز"))

        val keys = IngredientLibrary.categories.map { it.key }.toSet()
        assertEquals(12, keys.size)
        assertFalse("لا يوجد قسم سعودي/إقليمي", keys.any { it.contains("saudi") || it.contains("region") })
        db.foods.forEach { f ->
            assertTrue("تصنيف غير موحّد: ${f.id} => ${f.category}", f.category in keys)
        }
        // التصنيفات الأساسية موجودة وبها عناصر
        listOf("protein", "vegetable", "fruit", "dairy", "carb", "fat", "drink", "spice", "dessert", "dish").forEach { cat ->
            assertTrue("تصنيف فارغ: $cat", db.foods.any { it.category == cat })
        }
    }

    @Test fun `search covers thousands of items and supports arabic synonyms and english`() {
        assertTrue("البحث عن rice يجب أن يطابق مئات العناصر", search("rice", limit = 200).totalMatches > 100)
        assertTrue("البحث عن دجاج", search("دجاج", limit = 200).totalMatches > 50)
        assertTrue("مرادف فراخ", search("فراخ", limit = 50).items.any { it.nameEn.contains("chicken", true) })
        assertTrue("مرادف بندورة", search("بندورة", limit = 50).items.any { it.displayAr.contains("طماط") || it.nameEn.contains("tomato", true) })
        assertTrue("مرادف بطاطا", search("بطاطا", limit = 50).items.any { it.nameEn.contains("potato", true) })
        assertTrue("مرادف زبادي", search("زبادي", limit = 50).items.any { it.nameEn.contains("yogurt", true) })
        assertTrue("مرادف موية", search("موية", limit = 50).items.any { it.category == "drink" })
        assertTrue("بحث إنجليزي", search("chicken", limit = 50).items.isNotEmpty())
        assertTrue("البحث عن طبق سعودي من SFDA", search("كبسة", limit = 50).items.any { it.category == "dish" })
        // فلترة التصنيف الموحّد
        val dairy = search("", "dairy", limit = 100)
        assertTrue(dairy.items.isNotEmpty())
        assertTrue(dairy.items.all { it.category == "dairy" })
        val dishes = search("", "dish", limit = 100)
        assertTrue(dishes.items.isNotEmpty())
        assertTrue(dishes.items.all { it.category == "dish" })
        // لا تكرار في النتائج: كل اسم عربي معروض يظهر مرة واحدة فقط (حتى لو تعددت مصادره)
        val chicken = search("chicken", limit = 200)
        val names = chicken.items.map { it.displayAr }
        assertEquals("يجب ألا يتكرر اسم «دجاج» في النتائج", 1, names.count { it == "دجاج" })
        assertEquals("يجب ألا تتكرر أي أسماء معروضة", names.size, names.toSet().size)
        assertTrue("أول نتيجة لـ chicken يجب أن تكون عنصراً منسّقاً شائعاً", chicken.items.first().displayAr.contains("دجاج"))
        val arabicChicken = search("دجاج", limit = 200)
        val arNames = arabicChicken.items.map { it.displayAr }
        assertEquals(arNames.size, arNames.toSet().size)
        assertEquals(1, arNames.count { it == "دجاج" })
        // العناصر المخصّصة تُدمج في البحث
        val custom = IngredientLibrary.fromFood(
            TestData.foods.first().copy(id = "custom_test_unique", nameAr = "مكوّن اختبار فريد", nameEn = "Unique test food")
        )
        assertTrue(custom.planEligible)
        assertTrue(custom.mealTypes.isNotEmpty())
        val withCustom = IngredientLibrary.search(db, "مكوّن اختبار فريد", extras = listOf(custom), limit = 20)
        assertTrue(withCustom.totalLibrary == db.foods.size + 1)
        assertTrue(withCustom.items.any { it.id == custom.id })
    }

    @Test fun `display names are short and clean for library rows`() {
        val longOnes = db.foods.map { it.displayAr }.filter { it.length > 40 }
        assertTrue("ما زالت هناك أسماء طويلة جداً: ${longOnes.size} مثال=${longOnes.firstOrNull()}", longOnes.isEmpty())
        assertTrue(db.foods.all { it.displayAr.isNotBlank() })
    }
}
