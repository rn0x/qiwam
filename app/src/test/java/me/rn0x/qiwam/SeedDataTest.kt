package me.rn0x.qiwam

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SeedDataTest {

    private val allowedCategories = setOf(
        "protein", "vegetable", "fruit", "dairy", "carb", "fat", "drink", "spice", "snack", "dessert", "dish", "other"
    )
    private val allowedPlanGroups = setOf("protein", "dish", "carb", "vegetable", "fruit", "dairy", "fat", "snack")
    private val allowedMealTypes = setOf("breakfast", "lunch", "dinner", "snack")
    private val allowedAllergens = setOf("gluten", "dairy", "nuts", "eggs", "fish", "sesame", "soy", "shellfish")
    private val allowedHealthTags = setOf("lowFodmap", "liverFriendly", "diabetesFriendly", "lowSodium")

    @Test fun `unified nutrition database has thousands of items with valid planner fields`() {
        val db = TestData.nutritionDb
        val foods = db.foods
        assertEquals(3, db.version)
        assertTrue("عدد الأطعمة ${foods.size}", foods.size >= 8500)
        assertEquals(foods.size, foods.map { it.id }.toSet().size)
        assertEquals(foods.size, foods.map { it.nameEn }.toSet().size)
        foods.forEach { f ->
            assertTrue("اسم عربي فارغ: ${f.id}", f.nameAr.isNotBlank() && Regex("[\u0600-\u06FF]").containsMatchIn(f.nameAr))
            assertTrue("اسم إنجليزي فارغ: ${f.id}", f.nameEn.isNotBlank())
            assertTrue("سعرات غير منطقية: ${f.id} ${f.kcal100}", f.kcal100 in 0.0..950.0)
            assertTrue("ماكروز غير منطقية: ${f.id}", f.protein100 in 0.0..100.0 && f.carb100 in 0.0..100.0 && f.fat100 in 0.0..100.0)
            assertTrue("حصة غير منطقية: ${f.id} ${f.servingG}", f.servingG in 1.0..600.0)
            assertTrue("تصنيف غير موحّد: ${f.id} => ${f.category}", f.category in allowedCategories)
            assertTrue("حقول الخطة ناقصة: ${f.id}", f.mealTypes.isNotEmpty())
            assertTrue("نوع وجبة غير معروف: ${f.id} ${f.mealTypes}", allowedMealTypes.containsAll(f.mealTypes))
            assertTrue("مسبب حساسية غير معروف: ${f.id} ${f.allergens}", allowedAllergens.containsAll(f.allergens))
            assertTrue("وسم صحي غير معروف: ${f.id} ${f.healthTags}", allowedHealthTags.containsAll(f.healthTags))
            assertTrue("مستوى سعر غير صالح: ${f.id}", f.priceTier in 1..3)
            assertTrue("اسم حصة فارغ: ${f.id}", f.servingName.isNotBlank())
            if (f.planEligible) {
                assertTrue("مجموعة خطة غير صالحة: ${f.id} ${f.effectivePlanGroup}", f.effectivePlanGroup in allowedPlanGroups)
                assertTrue("عنصر صالح للخطة بحصة صغيرة: ${f.id} ${f.servingG}", f.servingG >= 15.0)
                assertTrue("عنصر صالح للخطة بسعرات صفرية: ${f.id}", f.kcal100 >= 5.0)
                assertTrue("نوع وجبة فارغ: ${f.id}", f.mealTypes.isNotEmpty())
                assertTrue("دور وجبة فارغ: ${f.id}", f.mealRole.isNotBlank())
                if (f.effectivePlanGroup == "dish") {
                    assertTrue(
                        "نمط طبق غير معروف: ${f.id} ${f.dishStyle}",
                        f.dishStyle in setOf("soup", "salad", "rice_dish", "pasta_dish", "stew", "grill_dish", "breakfast_dish", "sandwich", "other")
                    )
                }
                if (f.effectivePlanGroup == "vegetable") {
                    assertTrue(
                        "دور خضار جانبي غير معروف: ${f.id} ${f.sideRole}",
                        f.sideRole in setOf("salad", "cooked", "aromatic")
                    )
                }
            }
        }
        val eligible = foods.filter { it.planEligible }
        assertTrue("العناصر الصالحة للخطة قليلة: ${eligible.size}", eligible.size >= 2000)
        allowedPlanGroups.forEach { g ->
            assertTrue("مجموعة الخطة فارغة: $g", eligible.any { it.effectivePlanGroup == g })
        }
        assertEquals(eligible.size, eligible.map { it.id }.toSet().size)
    }

    @Test fun `planner enrichment covers meals health tags allergens budgets and translations`() {
        val eligible = TestData.nutritionFoods.filter { it.planEligible }
        allowedMealTypes.forEach { meal ->
            assertTrue("نوع الوجبة غير مغطى: $meal", eligible.count { meal in it.mealTypes } >= 100)
        }
        allowedAllergens.forEach { allergen ->
            assertTrue("مسبب الحساسية غير مغطى: $allergen", eligible.count { allergen in it.allergens } >= 10)
        }
        allowedHealthTags.forEach { tag ->
            assertTrue("الوسم الصحي غير مغطى: $tag", eligible.count { tag in it.healthTags } >= 500)
        }
        assertTrue("الخطة الاقتصادية تحتاج خيارات كافية", eligible.count { it.priceTier == 1 } >= 1000)
        val allConditions = allowedHealthTags
        val strict = eligible.filter {
            it.priceTier == 1 && it.healthTags.containsAll(allConditions) && it.allergens.isEmpty()
        }
        assertTrue("خيارات جميع الحالات الصحية + الاقتصاد قليلة: ${strict.size}", strict.size >= 150)
        assertTrue("يجب توفر بروتين وكارب في القيود القصوى", strict.any { it.effectivePlanGroup == "protein" } && strict.any { it.effectivePlanGroup == "carb" })

        val raw = JsonParser.parseString(TestData.readAsset("data/nutrition/nutrition_db.json")).asJsonObject
        val counts = raw.getAsJsonObject("counts")
        assertEquals(eligible.size, counts.get("planEligible").asInt)
        assertTrue("يجب أن تكون التكرارات الحقيقية قد أزيلت", counts.get("trueDuplicatesRemoved").asInt >= 100)
        // تنظيف الترجمات الشائعة الخاطئة
        assertTrue(TestData.nutritionFoods.none { "لامب" in it.nameAr || "نفط" in it.nameAr })
        // عناصر أساسية منسّقة ما زالت موجودة
        listOf("curated_core_rice", "curated_core_chicken", "curated_core_milk", "curated_core_cheese", "curated_core_olive_oil").forEach {
            assertTrue("عنصر منسّق مفقود: $it", TestData.nutritionDb.food(it) != null)
        }
    }

    @Test fun `saudi and international dishes remain present in the unified database`() {
        val names = TestData.nutritionFoods.joinToString("\n") { it.nameAr }
        listOf(
            "كبسة", "شكشوكة", "شاورما", "فلافل", "كشري", "حمص", "تبولة", "كنافة", "سوشي", "بيتزا", "برجر",
            "شوفان", "تمر", "أرز", "دجاج", "حليب", "تفاح", "موز", "جبنة", "عدس", "خبز", "زيت زيتون", "زبادي",
            "مانجو", "سلمون", "تونة"
        ).forEach { assertTrue("طعام مفقود من القاعدة: $it", names.contains(it)) }
    }

    @Test fun `exercise library is complete and plans reference valid exercises`() {
        val exercises = TestData.exercises
        val planList = TestData.plans
        assertTrue("عدد التمارين ${exercises.size}", exercises.size >= 150)
        assertTrue("عدد الخطط ${planList.size}", planList.size >= 8)
        val ids = exercises.map { it.id }.toSet()
        assertEquals(exercises.size, ids.size)
        val muscles = exercises.map { it.muscleGroup }.toSet()
        listOf("الصدر", "الظهر", "الأكتاف", "البايسبس", "الترايسبس", "البطن", "الأرداف", "أمامية الفخذ", "خلفية الفخذ", "السمانة", "الكارديو والقلب").forEach {
            assertTrue("عضلة مفقودة: $it", it in muscles)
        }
        assertTrue(exercises.any { it.place == "home" } && exercises.any { it.place == "gym" })
        exercises.forEach { ex ->
            assertTrue("تعليمات ناقصة: ${ex.id}", ex.instructions.size >= 2)
            assertTrue("MET غير منطقي: ${ex.id}", ex.met in 1.0..15.0)
            assertTrue("مجموعات غير منطقية: ${ex.id}", ex.sets in 1..8)
            assertTrue("رابط يوتيوب فارغ: ${ex.id}", ex.youtubeQuery.isNotBlank())
            assertTrue("رسم فارغ: ${ex.id}", ex.illustrationKey.isNotBlank())
        }
        assertTrue(planList.any { it.place == "home" } && planList.any { it.place == "gym" })
        assertEquals(planList.size, planList.map { it.id }.toSet().size)
        planList.forEach { plan ->
            assertTrue("خطة ${plan.id} بلا أيام", plan.days.isNotEmpty())
            assertEquals("عدد أيام الخطة ${plan.id} يجب أن يطابق أيام الأسبوع", plan.daysPerWeek, plan.days.size)
            plan.days.forEach { day ->
                assertTrue("خطة ${plan.id} يوم ${day.day} بلا تمارين", day.exerciseIds.isNotEmpty())
                day.exerciseIds.forEach { assertTrue("تمرين مفقود $it في ${plan.id}", it in ids) }
            }
        }
    }

    @Test fun `knowledge base json is valid and rich`() {
        val root = JsonParser.parseString(TestData.kbJson).asJsonObject
        val entries = root.getAsJsonArray("entries")
        assertTrue("مواضيع قاعدة المعرفة ${entries.size()}", entries.size() >= 25)
        entries.forEach { el ->
            val obj = el.asJsonObject
            assertTrue(obj.get("title").asString.isNotBlank())
            assertTrue(obj.get("content").asString.length > 60)
            assertTrue(obj.getAsJsonArray("keywords").size() >= 2)
        }
    }

    @Test fun `phase23 assets use one unified nutrition database and old payloads are removed`() {
        val db = JsonParser.parseString(TestData.readAsset("data/nutrition/nutrition_db.json")).asJsonObject
        val counts = db.getAsJsonObject("counts")
        assertTrue("عدد الأطعمة أقل من المطلوب ${counts.get("foods").asInt}", counts.get("foods").asInt >= 8500)
        assertTrue("عدد العناصر المنسّقة أقل من المطلوب", counts.get("curatedCore").asInt >= 20)
        assertTrue("العناصر الصالحة للخطة أقل من المطلوب", counts.get("planEligible").asInt >= 2000)
        assertEquals(3, db.get("version").asInt)

        val assets = File("src/main/assets")
        assertFalse("foods.json القديم يجب أن يُحذف", File(assets, "data/foods.json").exists())
        assertTrue("قاعدة الغذاء الموحّدة مفقودة", File(assets, "data/nutrition/nutrition_db.json").exists())
        assertTrue("ملف أصناف التقسيم مفقود", File(assets, "data/ai/seg_classes.json").exists())
        assertTrue("ملف المانيفست مفقود", File(assets, "data/model_manifest.json").exists())

        val allowedBundled = setOf("models/foodseg_deeplab_r50_int8.onnx")
        val big = assets.walkTopDown()
            .filter { it.isFile && it.length() > 5_000_000L && it.extension.lowercase() in setOf("onnx", "gguf", "bin", "pt") }
            .map { it.relativeTo(assets).invariantSeparatorsPath }
            .toSet()
        assertTrue("نماذج كبيرة غير مسموحة في assets: ${big - allowedBundled}", big == allowedBundled)
        assertTrue("حجم نموذج التقسيم المدمج غير متوقع", File(assets, "models/foodseg_deeplab_r50_int8.onnx").length() == 27_553_815L)
        val modelsDir = File(assets, "models")
        assertEquals(setOf("foodseg_deeplab_r50_int8.onnx"), modelsDir.listFiles()?.map { it.name }?.toSet())
        // إزالة آثار النظام القديم
        assertFalse("مجلد قاعدة المعرفة القديم موجود", File(assets, "data/kb").exists())
        assertFalse("نموذج Food-101 موجود", File(assets, "models/food101_fp16.onnx").exists())
        assertFalse("ملفات Food-101 موجودة", File(assets, "data/food101_labels.json").exists())
    }
}
