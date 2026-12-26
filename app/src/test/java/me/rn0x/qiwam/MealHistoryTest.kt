package me.rn0x.qiwam

import me.rn0x.qiwam.ai.FoodAnalysis
import me.rn0x.qiwam.ai.VisionResult
import me.rn0x.qiwam.ai.VisionStatus
import me.rn0x.qiwam.core.util.ArabicDates
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.data.local.toDomain
import me.rn0x.qiwam.data.local.toEntity
import me.rn0x.qiwam.domain.ai.EstimatedIngredient
import me.rn0x.qiwam.domain.ai.MealEstimate
import me.rn0x.qiwam.domain.model.AnalyzedMeal
import me.rn0x.qiwam.domain.model.AnalyzedMealItem
import me.rn0x.qiwam.domain.model.AnalyzedMealItemsCodec
import me.rn0x.qiwam.domain.model.MealHistory
import me.rn0x.qiwam.domain.model.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MealHistoryTest {

    private val egg = EstimatedIngredient("egg", "بيضة مسلوقة", 60.0, 90.0, 7.5, 0.6, 6.0)
    private val oil = EstimatedIngredient(null, "زيت", 5.0, 44.0, 0.0, 0.0, 5.0, isEstimated = true)

    private fun estimate(vararg items: EstimatedIngredient, dish: String = "فطور صحي") = MealEstimate(
        dishKey = "dish", dishNameAr = dish, confidence = 0.9f, ingredients = items.toList(), source = "test"
    )

    private fun analysis(
        status: VisionStatus = VisionStatus.RECOGNIZED,
        source: String = "تحليل ذكي محلي (Gemma 4 E2B)",
        confidence: Float = 0.87f,
        est: MealEstimate? = estimate(egg, oil)
    ) = FoodAnalysis(vision = VisionResult(status = status, confidence = confidence, source = source), estimate = est)

    @Test fun `record built from successful analysis keeps photo date totals and items`() {
        val record = MealHistory.recordFromAnalysis(
            analysis = analysis(),
            imagePath = "/data/meal.jpg",
            dateKey = "2026-12-24",
            createdAt = 1_700_000_000_000L,
            mealType = MealType.BREAKFAST
        )
        assertNotNull(record)
        val meal = record!!
        assertEquals("فطور صحي", meal.dishName)
        assertEquals("/data/meal.jpg", meal.imagePath)
        assertEquals("2026-12-24", meal.dateKey)
        assertEquals(1_700_000_000_000L, meal.createdAt)
        assertEquals(MealType.BREAKFAST, meal.mealType)
        assertFalse(meal.savedToDiary)
        assertEquals(134.0, meal.calories, 0.001)
        assertEquals(7.5, meal.protein, 0.001)
        assertEquals(0.6, meal.carbs, 0.001)
        assertEquals(11.0, meal.fat, 0.001)
        assertEquals(2, meal.items.size)
        assertEquals("بيضة مسلوقة", meal.items[0].nameAr)
        assertFalse(meal.items[0].isEstimated)
        assertTrue(meal.items[1].isEstimated)
        assertEquals("تحليل ذكي محلي • 87%", meal.sourceLabel)
    }

    @Test fun `not food and uncertain results are not saved in history`() {
        assertNull(MealHistory.recordFromAnalysis(analysis(status = VisionStatus.NOT_FOOD), "/a.jpg", "2026-12-24", 1L, MealType.LUNCH))
        assertNull(MealHistory.recordFromAnalysis(analysis(status = VisionStatus.UNCERTAIN), "/a.jpg", "2026-12-24", 1L, MealType.LUNCH))
    }

    @Test fun `analysis without ingredients is not saved`() {
        val empty = FoodAnalysis(
            vision = VisionResult(status = VisionStatus.RECOGNIZED, confidence = 0.5f, source = "test"),
            estimate = estimate()
        )
        assertNull(MealHistory.recordFromAnalysis(empty, "/a.jpg", "2026-12-24", 1L, MealType.DINNER))
    }

    @Test fun `manual source is labeled as manual and blank dish gets fallback name`() {
        val meal = MealHistory.recordFromAnalysis(
            analysis = analysis(source = MealHistory.MANUAL_SOURCE, est = estimate(egg, dish = "   ")),
            imagePath = null, dateKey = "2026-12-24", createdAt = 5L, mealType = MealType.SNACK
        )
        assertNotNull(meal)
        assertEquals("إنشاء يدوي", meal!!.sourceLabel)
        assertEquals("وجبة مخصصة", meal.dishName)
        assertNull(meal.imagePath)
    }

    @Test fun `items json round trips and tolerates invalid input`() {
        val items = listOf(
            AnalyzedMealItem("egg", "بيضة مسلوقة", 60.0, 90.0, 7.5, 0.6, 6.0, false),
            AnalyzedMealItem(null, "زيت", 5.0, 44.0, 0.0, 0.0, 5.0, true)
        )
        val json = AnalyzedMealItemsCodec.encode(items)
        assertEquals(items, AnalyzedMealItemsCodec.decode(json))
        assertTrue(AnalyzedMealItemsCodec.decode(null).isEmpty())
        assertTrue(AnalyzedMealItemsCodec.decode("").isEmpty())
        assertTrue(AnalyzedMealItemsCodec.decode("{ليست json").isEmpty())
        assertTrue(AnalyzedMealItemsCodec.decode("null").isEmpty())
    }

    @Test fun `entity mapping preserves saved meal fields`() {
        val meal = AnalyzedMeal(
            id = 7L, createdAt = 123456789L, dateKey = "2026-12-24", mealType = MealType.LUNCH,
            dishName = "كبسة دجاج", imagePath = "/data/images/meal_1.jpg", calories = 622.0,
            protein = 62.0, carbs = 64.9, fat = 10.2, confidence = 0.91,
            sourceLabel = "تحليل ذكي محلي • 91%",
            items = listOf(AnalyzedMealItem("rice", "أرز أبيض", 230.0, 299.0, 6.2, 64.9, 0.7)),
            savedToDiary = true
        )
        assertEquals(meal, meal.toEntity().toDomain())
    }

    @Test fun `diary entries from history keep totals and estimated suffix`() {
        val meal = MealHistory.recordFromAnalysis(analysis(), "/data/meal.jpg", "2026-12-24", 10L, MealType.BREAKFAST)!!
            .copy(id = 3L)
        val entries = MealHistory.diaryEntries(meal, dateKey = "2026-12-25", mealType = MealType.DINNER, createdAt = 99L)
        assertEquals(2, entries.size)
        val first = entries[0]
        assertEquals("2026-12-25", first.date)
        assertEquals(MealType.DINNER, first.mealType)
        assertEquals("بيضة مسلوقة", first.name)
        assertEquals("egg", first.foodId)
        assertEquals(90.0, first.calories, 0.001)
        assertEquals("ai", first.source)
        assertEquals("فطور صحي", first.groupName)
        assertEquals("/data/meal.jpg", first.imagePath)
        assertEquals(0.87, first.confidence!!, 0.001)
        assertEquals(99L, first.createdAt)
        val second = entries[1]
        assertEquals("زيت (محتمل)", second.name)
        assertNull(second.foodId)
        assertEquals(44.0, second.calories, 0.001)
    }

    @Test fun `relative day label and time formatting`() {
        val today = LocalDate.of(2026, 12, 24)
        assertEquals("اليوم", ArabicDates.relativeDay(today, today))
        assertEquals("أمس", ArabicDates.relativeDay(today.minusDays(1), today))
        assertEquals(ArabicDates.full(today.minusDays(5)), ArabicDates.relativeDay(today.minusDays(5), today))

        val ts = LocalDate.of(2026, 12, 24).atTime(13, 5)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals("1:05 م", Fmt.timeOfDay(ts))
    }
}
