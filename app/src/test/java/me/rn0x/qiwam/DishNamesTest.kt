package me.rn0x.qiwam

import me.rn0x.qiwam.domain.ai.FoodDisplayNames

import org.junit.Assert.assertEquals
import org.junit.Test

class DishNamesTest {

    @Test fun `food display names are short single coherent arabic names`() {
        assertEquals("أرز أبيض", FoodDisplayNames.shortAr("أرز أبيض، لزج، غير مخصب، مطبوخ"))
        assertEquals("طماط", FoodDisplayNames.shortAr("طماطم، حمراء، ناضجة، مطبوخة"))
        assertEquals("طماط", FoodDisplayNames.shortAr("طماط، أحمر، ناضج"))
        assertEquals("طماط", FoodDisplayNames.shortAr("طماطم"))
        assertEquals("فشار", FoodDisplayNames.shortAr("الوجبات الخفيفة، فشار، زيت، ميكروويف"))
        assertEquals("خبز", FoodDisplayNames.shortAr("الخبز"))
        assertEquals("دجاج", FoodDisplayNames.shortAr("فراخ"))
        assertEquals("بطاطس محمرة", FoodDisplayNames.shortAr("بطاطس محمرة"))
        assertEquals("زيت", FoodDisplayNames.shortAr("الزيت والذرة والفول السوداني والزيتون"))
        assertEquals("سكر", FoodDisplayNames.shortAr("سكريات، حبيبات"))
        assertEquals("مايونيز قليل الدسم", FoodDisplayNames.shortAr("مايونيز قليل الدسم مع زيت الزيتون والذرة البيضاء على البخار"))
        // تطبيق متكرر لا يغيّر النتيجة
        val once = FoodDisplayNames.shortAr("طماطم، حمراء، ناضجة، مطبوخة")
        assertEquals(once, FoodDisplayNames.shortAr(once))
        assertEquals("", FoodDisplayNames.shortAr("   "))
        assertEquals("خيار", FoodDisplayNames.shortAr("خيار ("))
    }

    @Test fun `dish title is composed deterministically from actual components only`() {
        assertEquals("وجبة", FoodDisplayNames.composeDishTitle(emptyList()))
        assertEquals("أرز أبيض", FoodDisplayNames.composeDishTitle(listOf("أرز أبيض، لزج، غير مخصب، مطبوخ" to 150.0)))
        // الأكبر وزناً أولاً: أرز 150 ثم فاصوليا 110 ثم دجاج 100
        val title = FoodDisplayNames.composeDishTitle(
            listOf("صدر دجاج، رول" to 100.0, "أرز أبيض، لزج" to 150.0, "فاصوليا" to 110.0)
        )
        assertEquals("أرز أبيض وفاصوليا وصدر دجاج", title)
        // نفس الاسم يتكرر فيُجمع وزنه في مكوّن واحد
        assertEquals(
            "طماط",
            FoodDisplayNames.composeDishTitle(listOf("طماطم، حمراء" to 30.0, "طماط، ناضج" to 20.0))
        )
    }

    @Test fun `dish name uses Arabic dish hint for display only and falls back to top components`() {
        val kabsa = listOf("أرز أبيض، لزج" to 180.0, "صدر دجاج، مشوي" to 120.0)
        assertEquals("كبسة دجاج", FoodDisplayNames.composeDishName("chicken kabsa", kabsa))
        assertEquals("كبسة دجاج", FoodDisplayNames.composeDishName("Chicken Kabsa", kabsa))
        assertEquals("برجر", FoodDisplayNames.composeDishName("burger", listOf("خبز برجر" to 75.0)))
        assertEquals("كبسة دجاج", FoodDisplayNames.composeDishName("كبسة دجاج", kabsa))
        // اسم طبق إنجليزي غير معروف → اسم مختصر من أكبر مكوّنين (لا يُعرض النص الإنجليزي)
        assertEquals("أرز أبيض وصدر دجاج", FoodDisplayNames.composeDishName("mystery platter", kabsa))
        assertEquals("أرز أبيض", FoodDisplayNames.composeDishName("", listOf("أرز أبيض، لزج" to 180.0)))
        assertEquals("وجبة", FoodDisplayNames.composeDishName("", emptyList()))
        assertEquals(null, FoodDisplayNames.mapDishHint("mystery platter"))
        // كلمة داخل كلمة أطول لا تُطابق (eggplant ليست egg)
        assertEquals("باذنجان", FoodDisplayNames.mapDishHint("grilled eggplant"))
        assertEquals("فاصوليا مطبوخة", FoodDisplayNames.mapDishHint("baked beans"))
        assertEquals("أرز ودجاج مشوي", FoodDisplayNames.mapDishHint("rice, grilled chicken and baked beans"))
        assertEquals("أرز وفاصوليا", FoodDisplayNames.mapDishHint("rice and beans"))
        assertEquals("أرز ودجاج", FoodDisplayNames.mapDishHint("white rice with chicken"))
    }
}
