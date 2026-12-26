package me.rn0x.qiwam

import com.google.gson.Gson
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.domain.nutrition.MealTableMeal
import me.rn0x.qiwam.domain.nutrition.MealTablesData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * اختبارات «جداول التغذية المحسوبة» (المرحلة 35):
 * 3 أهداف × 5 مستويات سعرات × 3 تشكيلات × 4 وجبات، وكل رقم محسوب من المكوّنات.
 */
class MealTablesTest {
    private val gson = Gson()
    private val data: MealTablesData by lazy {
        gson.fromJson(TestData.readAsset("data/nutrition/meal_tables.json"), MealTablesData::class.java)
    }
    private val assetsDir = File("src/main/assets")
    private val arabic = Regex("[\u0600-\u06FF]")

    @Test fun `tables structure has 3 goals x 5 calorie levels and 3 variations x 4 meals`() {
        assertEquals(1, data.version)
        assertEquals(listOf("cut", "maintain", "bulk"), data.goals.map { it.id })
        assertEquals(listOf("تنشيف", "محافظة", "تضخيم"), data.goals.map { it.name })
        assertEquals(listOf(1600, 2000, 2500, 3000, 3500), data.calorieLevels)
        assertEquals(15, data.cells.size)
        assertEquals(15, data.cells.map { it.id }.toSet().size)

        data.goals.forEach { g ->
            assertTrue("goal subtitle ${g.id}", g.subtitle.length > 5)
            assertTrue("goal description ${g.id}", g.description.length > 30)
            assertEquals(100, g.proteinRatio + g.carbsRatio + g.fatRatio)
            assertTrue("goal color ${g.id}", Regex("#[0-9A-Fa-f]{6}").matches(g.color))
            assertTrue("goal tips ${g.id}", g.tips.size >= 3)
            assertTrue("recommended cal ${g.id}", g.recommendedCalories.isNotEmpty())
            data.calorieLevels.forEach { cal ->
                val cell = data.cells.firstOrNull { it.goal == g.id && it.targetCalories == cal }
                assertNotNull("missing table ${g.id}_$cal", cell)
                assertEquals(cal in g.recommendedCalories, cell!!.recommended)
            }
        }

        var variations = 0
        var meals = 0
        data.cells.forEach { cell ->
            assertTrue("title ${cell.id}", arabic.containsMatchIn(cell.title) && cell.title.contains(cell.targetCalories.toString()))
            assertTrue("subtitle ${cell.id}", cell.subtitle.length > 5)
            assertTrue("level note ${cell.id}", cell.levelNote.length > 20)
            assertTrue("tips ${cell.id}", cell.tips.size >= 3)
            assertEquals("variations ${cell.id}", 3, cell.variations.size)
            assertEquals("variation ids ${cell.id}", 3, cell.variations.map { it.id }.toSet().size)
            cell.variations.forEach { v ->
                variations++
                assertTrue("variation name ${v.id}", v.name == "اليوم الأول" || v.name == "اليوم الثاني" || v.name == "اليوم الثالث")
                assertTrue("variation theme ${v.id}", v.theme.isNotBlank())
                assertTrue("plain theme ${v.id}", listOf("سريع", "عملية", "متوسطي").none { v.theme.contains(it) })
                assertTrue("variation desc ${v.id}", v.description.length > 30)
                assertEquals("4 meals ${v.id}", 4, v.meals.size)
                assertEquals(
                    listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER, MealType.SNACK),
                    v.meals.map { it.mealType }
                )
                assertEquals("meal ids ${v.id}", v.meals.map { it.id }.toSet().size, v.meals.size)
                v.meals.forEach { meal ->
                    meals++
                    assertTrue("meal name ${meal.id}", meal.name.length > 4 && arabic.containsMatchIn(meal.name))
                    assertTrue("meal desc ${meal.id}", meal.description.length > 20 && arabic.containsMatchIn(meal.description))
                    assertTrue("meal time ${meal.id}", meal.time.isNotBlank())
                    assertTrue("meal note ${meal.id}", meal.note.isNotBlank())
                    assertTrue("ingredients ${meal.id}", meal.ingredients.size in 3..14)
                    assertTrue("image path ${meal.id}", meal.image.startsWith("data/nutrition/meals/") && meal.image.endsWith(".webp"))
                    val img = File(assetsDir, meal.image)
                    assertTrue("meal image missing ${meal.image}", img.exists() && img.length() > 4000)
                }
            }
            // 3 تشكيلات مختلفة فعلاً (لا تكرار لنفس الوجبات)
            val signatures = cell.variations.map { v -> v.meals.map { it.name }.toSet() }
            assertEquals("distinct variations ${cell.id}", 3, signatures.toSet().size)
        }
        assertEquals(45, variations)
        assertEquals(180, meals)
        assertEquals("15 جدولاً × 3 تشكيلات", 45, data.cells.sumOf { it.variations.size })
    }

    @Test fun `calorie totals match the table level within tolerance for all 45 variations`() {
        data.cells.forEach { cell ->
            cell.variations.forEach { v ->
                val diff = abs(v.totals.kcal - cell.targetCalories)
                assertTrue("kcal ${v.id} = ${v.totals.kcal} vs ${cell.targetCalories}", diff <= 12)
                val targetPct = v.totals.kcal * 100.0 / cell.targetCalories
                assertTrue("pct ${v.id} = $targetPct", targetPct in 97.0..103.0)
            }
        }
    }

    @Test fun `goal macro ratios are respected in every variation`() {
        data.cells.forEach { cell ->
            val goal = data.goals.first { it.id == cell.goal }
            cell.variations.forEach { v ->
                val kcal = v.totals.kcal.toDouble()
                val pPct = v.totals.protein * 4 / kcal * 100
                val cPct = v.totals.carbs * 4 / kcal * 100
                val fPct = v.totals.fat * 9 / kcal * 100
                assertTrue("P% ${v.id} = $pPct vs ${goal.proteinRatio}", abs(pPct - goal.proteinRatio) <= 3.2)
                assertTrue("C% ${v.id} = $cPct vs ${goal.carbsRatio}", abs(cPct - goal.carbsRatio) <= 3.2)
                assertTrue("F% ${v.id} = $fPct vs ${goal.fatRatio}", abs(fPct - goal.fatRatio) <= 3.2)
                assertTrue("pct sum ${v.id}", abs((pPct + cPct + fPct) - 100.0) < 4.0)
            }
        }
    }

    @Test fun `reported totals equal sums of meals and ingredients`() {
        data.cells.forEach { cell ->
            assertEquals(cell.variations.first().totals.kcal, cell.variations.first().totals.kcal) // sanity
            cell.variations.forEach { v ->
                val sumKcal = v.meals.sumOf { it.nutrition.kcal }
                val sumP = v.meals.sumOf { it.nutrition.protein }
                val sumC = v.meals.sumOf { it.nutrition.carbs }
                val sumF = v.meals.sumOf { it.nutrition.fat }
                assertTrue("kcal sum ${v.id}: $sumKcal vs ${v.totals.kcal}", abs(sumKcal - v.totals.kcal) <= 2)
                assertTrue("P sum ${v.id}: $sumP vs ${v.totals.protein}", abs(sumP - v.totals.protein) <= 0.6)
                assertTrue("C sum ${v.id}: $sumC vs ${v.totals.carbs}", abs(sumC - v.totals.carbs) <= 0.6)
                assertTrue("F sum ${v.id}: $sumF vs ${v.totals.fat}", abs(sumF - v.totals.fat) <= 0.6)
                assertTrue("fiber sum ${v.id}", v.totals.fiber > 5.0)
                assertTrue("protein positive ${v.id}", v.totals.protein > 80.0)
            }
        }
    }

    @Test fun `each meal nutrition is computed from its ingredients`() {
        var checked = 0
        data.cells.forEach { cell ->
            cell.variations.forEach { v ->
                v.meals.forEach { meal ->
                    checked++
                    val ing = meal.ingredients
                    assertTrue("ingredient grams ${meal.id}", ing.all { it.grams > 0 })
                    assertTrue("ingredient kcal ${meal.id}", ing.all { it.kcal >= 0 })
                    assertTrue("ingredient names ${meal.id}", ing.all { it.name.isNotBlank() && it.amount.isNotBlank() })
                    assertTrue("ingredient amounts have digits ${meal.id}", ing.all { it.amount.any(Char::isDigit) })
                    assertEquals(meal.totalGrams, ing.sumOf { it.grams })
                    assertTrue("meal kcal ${meal.id}", meal.nutrition.kcal > 0)
                    assertTrue("kcal = sum ingredients ${meal.id}: ${ing.sumOf { it.kcal }} vs ${meal.nutrition.kcal}",
                        abs(ing.sumOf { it.kcal } - meal.nutrition.kcal) <= 4)
                    assertTrue("protein = sum ingredients ${meal.id}", abs(ing.sumOf { it.protein } - meal.nutrition.protein) <= 0.6)
                    assertTrue("carbs = sum ingredients ${meal.id}", abs(ing.sumOf { it.carbs } - meal.nutrition.carbs) <= 0.6)
                    assertTrue("fat = sum ingredients ${meal.id}", abs(ing.sumOf { it.fat } - meal.nutrition.fat) <= 0.6)
                    // أرقام معقولة
                    assertTrue("kcal <= 2000 ${meal.id}", meal.nutrition.kcal < 2000)
                    assertTrue("protein <= 120 ${meal.id}", meal.nutrition.protein in 0.0..140.0)
                    assertTrue("micros sanity ${meal.id}", meal.nutrition.sodium >= 0 && meal.nutrition.calcium >= 0 && meal.nutrition.iron >= 0)
                }
            }
        }
        assertEquals(180, checked)
    }

    @Test fun `variation and table target macros are consistent with goal ratios`() {
        data.cells.forEach { cell ->
            val t = cell.target
            assertEquals(cell.targetCalories, t.calories)
            assertTrue("fiber ${cell.id}", t.fiberG in 20..55)
            assertTrue("water ${cell.id}", t.waterMl in 1800..4200)
            assertTrue("target kcal sum ${cell.id}", abs(t.calories - (t.proteinG * 4 + t.carbsG * 4 + t.fatG * 9)) <= 45.0)
            assertEquals(100, t.proteinPct + t.carbsPct + t.fatPct)
            cell.variations.forEach { v ->
                assertTrue("variation target kcal ${v.id}", abs(v.target.calories - cell.targetCalories) <= 12)
                assertTrue("variation target pct ${v.id}", abs(v.target.proteinPct - t.proteinPct) <= 2)
            }
        }
    }

    @Test fun `micronutrients are present and non-negative`() {
        data.cells.take(3).forEach { cell ->
            cell.variations.first().totals.let { t ->
                assertTrue("potassium ${cell.id}", t.potassium > 800)
                assertTrue("calcium ${cell.id}", t.calcium > 200)
                assertTrue("iron ${cell.id}", t.iron > 5)
                assertTrue("vitC ${cell.id}", t.vitC > 10)
                assertTrue("sodium ${cell.id}", t.sodium in 500.0..6000.0)
                assertTrue("satFat ${cell.id}", t.satFat > 3 && t.satFat < t.fat)
                assertTrue("sugar ${cell.id}", t.sugar >= 0)
                assertTrue("magnesium ${cell.id}", t.magnesium > 100)
                assertTrue("zinc ${cell.id}", t.zinc > 3)
            }
        }
    }

    @Test fun `menu variety is real across tables and images`() {
        val allMeals = data.cells.flatMap { c -> c.variations.flatMap { it.meals } }
        val distinctNames = allMeals.map { it.name }.toSet()
        val distinctImages = allMeals.map { it.image }.toSet()
        assertTrue("distinct meals ${distinctNames.size}", distinctNames.size >= 28)
        assertTrue("distinct images ${distinctImages.size}", distinctImages.size >= 22)
        assertTrue("only webp images", distinctImages.all { it.endsWith(".webp") })
        // كل الصور المذكورة موجودة فعلاً
        distinctImages.forEach { path ->
            val f = File(assetsDir, path)
            assertTrue("missing image $path", f.exists() && f.length() > 4000)
        }
        // لكل هدف 3 تشكيلات بمواضيع مختلفة
        data.cells.forEach { cell ->
            assertEquals(3, cell.variations.map { it.theme }.toSet().size)
        }
        // النطاقات تختلف في السعرات لكل جدول
        data.cells.forEach { cell ->
            cell.variations.forEach { v -> assertTrue(v.totals.kcal in (cell.targetCalories - 15)..(cell.targetCalories + 15)) }
        }
    }

    @Test fun `meal photos are 512 square opaque webp files with sane size`() {
        // صور حقيقية مربعة 512×512 بلا شفافية (WebP lossy VP8) بحجم معقول (المرحلة 37)
        val distinctImages = data.cells.flatMap { c -> c.variations.flatMap { it.meals } }.map { it.image }.toSet()
        assertEquals(27, distinctImages.size)
        distinctImages.forEach { path ->
            val b = File(assetsDir, path).readBytes()
            assertTrue("webp container $path", b.size > 30 && String(b, 0, 4, Charsets.US_ASCII) == "RIFF" && String(b, 8, 4, Charsets.US_ASCII) == "WEBP")
            assertTrue("photo size sane $path (${b.size})", b.size in 5_000..250_000)
            val chunk = String(b, 12, 4, Charsets.US_ASCII)
            val w: Int
            val h: Int
            when (chunk) {
                "VP8 " -> {
                    w = ((b[26].toInt() and 0xFF) or ((b[27].toInt() and 0xFF) shl 8)) and 0x3FFF
                    h = ((b[28].toInt() and 0xFF) or ((b[29].toInt() and 0xFF) shl 8)) and 0x3FFF
                }
                "VP8X" -> {
                    assertFalse("no alpha flag $path", (b[20].toInt() and 0x10) != 0)
                    w = 1 + ((b[24].toInt() and 0xFF) or ((b[25].toInt() and 0xFF) shl 8) or ((b[26].toInt() and 0xFF) shl 16))
                    h = 1 + ((b[27].toInt() and 0xFF) or ((b[28].toInt() and 0xFF) shl 8) or ((b[29].toInt() and 0xFF) shl 16))
                }
                else -> { w = 0; h = 0 }
            }
            assertEquals("width $path ($chunk)", 512, w)
            assertEquals("height $path ($chunk)", 512, h)
        }
    }

    @Test fun `meal converts to diary entry with computed values`() {
        val meal: MealTableMeal = data.cells.first().variations.first().meals.first()
        val entry = meal.toDiaryEntry("2026-12-24")
        assertEquals("2026-12-24", entry.date)
        assertEquals(meal.mealType, entry.mealType)
        assertEquals(meal.name, entry.name)
        assertEquals(meal.totalGrams.toDouble(), entry.grams, 0.001)
        assertEquals(meal.nutrition.kcal.toDouble(), entry.calories, 0.001)
        assertEquals(meal.nutrition.protein, entry.protein, 0.001)
        assertEquals(meal.nutrition.carbs, entry.carbs, 0.001)
        assertEquals(meal.nutrition.fat, entry.fat, 0.001)
        assertEquals("table", entry.source)
        assertEquals("جدول تغذية", entry.groupName)

        val grouped = meal.toDiaryEntry("2026-12-24", "جدول تغذية • متوسطي")
        assertEquals("جدول تغذية • متوسطي", grouped.groupName)
        assertEquals(MealType.BREAKFAST, data.cells.first().variations.first().meals[0].mealType)
        assertFalse(entry.name.isBlank())
    }
}
