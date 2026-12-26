package me.rn0x.qiwam

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * اختبارات قاعدة بيانات التدريب الجديدة: العضلات، المعدات، مكتبة التمارين بصورها الحقيقية،
 * المصطلحات، الإحماء، النصائح، والبرامج (أول يوم، 3/4/5/6 أيام، منزل بدون أجهزة).
 */
class TrainingCatalogTest {

    private val gson = Gson()
    private val assetsDir = File("src/main/assets")

    data class Muscle(val id: String = "", val nameAr: String = "", val nameEn: String = "", val scientificName: String = "",
                      val summaryAr: String = "", val summaryEn: String = "", val functionAr: String = "", val functionEn: String = "",
                      val image: String = "", val accent: String = "", val tipsAr: List<String> = emptyList(), val aliases: List<String> = emptyList())
    data class MusclesFile(val muscles: List<Muscle> = emptyList())

    data class Equipment(val id: String = "", val nameAr: String = "", val nameEn: String = "", val summaryAr: String = "", val summaryEn: String = "",
                         val image: String = "", val usesAr: List<String> = emptyList(), val tipsAr: List<String> = emptyList(),
                         val aliases: List<String> = emptyList(), val highlight: List<String> = emptyList())
    data class EquipmentFile(val equipment: List<Equipment> = emptyList())

    data class Exercise(
        val id: String = "", val nameAr: String = "", val nameEn: String = "", val primaryMuscle: String = "",
        val secondaryMuscles: List<String> = emptyList(), val muscleGroup: String = "", val category: String = "",
        val equipment: String = "", val equipmentAr: String = "", val place: String = "", val level: String = "", val levelEn: String = "",
        val mechanic: String = "", val force: String = "", val sets: Int = 0, val reps: String = "", val restSec: Int = 0, val met: Double = 0.0,
        val instructions: List<String> = emptyList(), val instructionsEn: List<String> = emptyList(), val tips: String = "",
        val youtubeQuery: String = "", val images: List<String> = emptyList(), val illustrationKey: String = "", val sourceId: String = ""
    )
    data class ExercisesFile(val exercises: List<Exercise> = emptyList())

    data class GlossaryTerm(val id: String = "", val termAr: String = "", val termEn: String = "", val category: String = "",
                            val definitionAr: String = "", val definitionEn: String = "", val exampleAr: String = "", val exampleEn: String = "")
    data class GlossaryFile(val categories: List<Category> = emptyList(), val terms: List<GlossaryTerm> = emptyList())
    data class Category(val id: String = "", val nameAr: String = "", val nameEn: String = "")

    data class WarmupItem(val exerciseId: String = "", val phase: String = "", val durationSec: Int = 0, val reps: String = "", val noteAr: String = "")
    data class WarmupRoutine(val id: String = "", val nameAr: String = "", val nameEn: String = "", val minutes: Int = 0, val summaryAr: String = "", val items: List<WarmupItem> = emptyList())
    data class WarmupFile(val routines: List<WarmupRoutine> = emptyList())

    data class Tip(val id: String = "", val category: String = "", val titleAr: String = "", val titleEn: String = "", val bodyAr: String = "", val bodyEn: String = "", val icon: String = "")
    data class TipsFile(val categories: List<Category> = emptyList(), val tips: List<Tip> = emptyList())

    data class PlanItem(val exerciseId: String = "", val sets: Int = 0, val reps: String = "", val restSec: Int = 0, val note: String = "")
    data class PlanDay(val day: Int = 0, val title: String = "", val exerciseIds: List<String> = emptyList(), val rounds: Int = 0,
                       val focus: String = "", val weekday: String = "", val items: List<PlanItem> = emptyList())
    data class Plan(val id: String = "", val name: String = "", val nameEn: String = "", val description: String = "", val place: String = "",
                    val level: String = "", val goal: String = "", val daysPerWeek: Int = 0, val durationMin: Int = 0, val caloriesEst: Int = 0,
                    val category: String = "", val categoryAr: String = "", val tagline: String = "", val equipmentAr: String = "",
                    val schedule: List<ScheduleDay> = emptyList(), val tipsAr: List<String> = emptyList(), val days: List<PlanDay> = emptyList())
    data class ScheduleDay(val dayAr: String = "", val focusAr: String = "")
    data class PlansFile(val plans: List<Plan> = emptyList())

    private fun read(path: String): String = TestData.readAsset(path)
    private val muscles by lazy { gson.fromJson(read("data/training/muscles.json"), MusclesFile::class.java).muscles }
    private val equipment by lazy { gson.fromJson(read("data/training/equipment.json"), EquipmentFile::class.java).equipment }
    private val exercises by lazy { gson.fromJson(read("data/exercises.json"), ExercisesFile::class.java).exercises }
    private val glossary by lazy { gson.fromJson(read("data/training/glossary.json"), GlossaryFile::class.java) }
    private val warmup by lazy { gson.fromJson(read("data/training/warmup.json"), WarmupFile::class.java).routines }
    private val tips by lazy { gson.fromJson(read("data/training/tips.json"), TipsFile::class.java) }
    private val plans by lazy { gson.fromJson(read("data/workout_plans.json"), PlansFile::class.java).plans }

    private val arabicRegex = Regex("[\u0600-\u06FF]")

    @Test fun `muscle groups have arabic and english names anatomy images and tips`() {
        val list = muscles
        assertTrue("عدد العضلات ${list.size}", list.size >= 16)
        assertEquals(list.size, list.map { it.id }.toSet().size)
        list.forEach { m ->
            assertTrue("id ${m.id}", m.id.isNotBlank())
            assertTrue("اسم عربي ${m.id}", arabicRegex.containsMatchIn(m.nameAr))
            assertTrue("اسم إنجليزي ${m.id}", m.nameEn.isNotBlank())
            assertTrue("وصف عربي ${m.id}", m.summaryAr.length > 30 && m.functionAr.length > 20)
            assertTrue("وصف إنجليزي ${m.id}", m.summaryEn.length > 30 && m.functionEn.length > 20)
            assertTrue("لون ${m.id}", Regex("#[0-9A-Fa-f]{6}").matches(m.accent))
            assertTrue("نصائح ${m.id}", m.tipsAr.size >= 2)
            val img = File(assetsDir, m.image)
            assertTrue("صورة العضلة مفقودة ${m.image}", img.exists() && img.length() > 3000)
            assertTrue("صور png ${m.image}", img.extension == "png")
        }
        listOf("chest", "back", "shoulders", "biceps", "triceps", "abs", "glutes", "quads", "hamstrings", "calves", "forearms", "cardio").forEach { id ->
            assertTrue("عضلة أساسية مفقودة: $id", list.any { it.id == id })
        }
    }

    @Test fun `equipment has real photos arabic and english names and usage`() {
        val list = equipment
        assertTrue("عدد المعدات ${list.size}", list.size >= 20)
        assertEquals(list.size, list.map { it.id }.toSet().size)
        val exIds = exercises.map { it.id }.toSet()
        list.forEach { q ->
            assertTrue("اسم عربي ${q.id}", arabicRegex.containsMatchIn(q.nameAr))
            assertTrue("اسم إنجليزي ${q.id}", q.nameEn.isNotBlank())
            assertTrue("وصف ${q.id}", q.summaryAr.length > 25 && q.summaryEn.length > 25)
            assertTrue("استخدامات ${q.id}", q.usesAr.size >= 2)
            val img = File(assetsDir, q.image)
            assertTrue("صورة المعدة مفقودة ${q.image}", img.exists() && img.length() > 3000)
            q.highlight.forEach { assertTrue("تمرين highlight غير موجود $it في ${q.id}", it in exIds) }
        }
        listOf("dumbbell", "barbell", "cable", "machine", "kettlebell", "bodyweight", "bands", "treadmill", "leg_press").forEach { id ->
            assertTrue("معدة أساسية مفقودة: $id", list.any { it.id == id })
        }
    }

    @Test fun `exercise library is large fully localized with two real photos each`() {
        val list = exercises
        assertTrue("عدد التمارين ${list.size}", list.size >= 170)
        assertEquals(list.size, list.map { it.id }.toSet().size)
        val muscleIds = muscles.map { it.id }.toSet()
        val equipIds = equipment.map { it.id }.toSet()
        val muscleAr = muscles.associate { it.id to it.nameAr }
        val levels = setOf("مبتدئ", "متوسط", "متقدم")
        val places = setOf("home", "gym", "both")
        list.forEach { e ->
            assertTrue("id ${e.id}", e.id.matches(Regex("[a-z0-9_]+")))
            assertTrue("اسم عربي ${e.id}", e.nameAr.isNotBlank() && arabicRegex.containsMatchIn(e.nameAr))
            assertTrue("اسم إنجليزي ${e.id}", e.nameEn.isNotBlank())
            assertFalse("اسم عربي يحتوي إنجليزي: ${e.id}", Regex("[A-Za-z]").containsMatchIn(e.nameAr))
            assertTrue("عضلة أساسية غير معروفة ${e.id}: ${e.primaryMuscle}", e.primaryMuscle in muscleIds)
            assertTrue("عضلة أساسية لا تطابق التسمية ${e.id}", e.muscleGroup == muscleAr[e.primaryMuscle])
            assertTrue("عضلة ثانوية مكررة/غير معروفة ${e.id}", e.secondaryMuscles.all { it in muscleIds && it != e.primaryMuscle })
            assertTrue("معدة غير معروفة ${e.id}: ${e.equipment}", e.equipment in equipIds)
            assertTrue("اسم معدة عربي ${e.id}", e.equipmentAr.isNotBlank() && arabicRegex.containsMatchIn(e.equipmentAr))
            assertTrue("مكان ${e.id}", e.place in places)
            assertTrue("مستوى ${e.id}", e.level in levels)
            assertTrue("مجموعات ${e.id}", e.sets in 1..8)
            assertTrue("تكرارات ${e.id}", e.reps.isNotBlank() && Regex("\\d").containsMatchIn(e.reps))
            assertTrue("راحة ${e.id}", e.restSec in 0..300)
            assertTrue("MET ${e.id}", e.met in 1.0..15.0)
            assertTrue("خطوات عربية ${e.id}", e.instructions.size >= 2 && e.instructions.all { arabicRegex.containsMatchIn(it) })
            assertTrue("خطوات إنجليزية ${e.id}", e.instructionsEn.isNotEmpty())
            assertTrue("نصيحة ${e.id}", e.tips.isNotBlank() && arabicRegex.containsMatchIn(e.tips))
            assertTrue("يوتيوب ${e.id}", e.youtubeQuery.isNotBlank())
            assertTrue("رسم احتياطي ${e.id}", e.illustrationKey.isNotBlank())
            assertEquals("صورتان لكل تمرين ${e.id}", 2, e.images.size)
            e.images.forEach { path ->
                val f = File(assetsDir, path)
                assertTrue("صورة التمرين مفقودة $path", f.exists() && f.length() > 2500)
                assertTrue("ليست jpg: $path", f.extension == "jpg")
            }
            assertTrue("إطارا التمرين مختلفان المسار ${e.id}", e.images[0] != e.images[1])
        }
        // تغطية مجموعات العضلات الرئيسية بعدد كافٍ من التمارين
        listOf("chest", "back", "shoulders", "biceps", "triceps", "abs", "glutes", "quads", "hamstrings", "calves").forEach { m ->
            assertTrue("تمارين $m قليلة: ${list.count { it.primaryMuscle == m }}", list.count { it.primaryMuscle == m } >= 5)
        }
        assertTrue("تمارين منزلية ${list.count { it.place == "home" }}", list.count { it.place == "home" } >= 35)
        assertTrue("تمارين جيم ${list.count { it.place == "gym" }}", list.count { it.place == "gym" } >= 60)
        assertTrue("تمارين وزن الجسم ${list.count { it.equipment == "bodyweight" }}", list.count { it.equipment == "bodyweight" } >= 35)
        assertTrue("تمارين كارديو ${list.count { it.category == "cardio" }}", list.count { it.category == "cardio" } >= 10)
        assertTrue("تمارين إطالة ${list.count { it.category == "stretching" }}", list.count { it.category == "stretching" } >= 14)
        listOf("barbell_bench_press", "barbell_squat", "deadlift", "pullup", "lat_pulldown", "dumbbell_shoulder_press",
            "dumbbell_bicep_curl", "triceps_rope_pushdown", "plank", "barbell_hip_thrust", "romanian_deadlift",
            "jumping_jacks", "burpees", "inchworm", "cat_cow", "childs_pose").forEach { id ->
            assertTrue("تمرين أساسي مفقود: $id", list.any { it.id == id })
        }
    }

    @Test fun `glossary covers training terms in arabic and english`() {
        val terms = glossary.terms
        assertTrue("عدد المصطلحات ${terms.size}", terms.size >= 32)
        assertEquals(terms.size, terms.map { it.id }.toSet().size)
        val cats = glossary.categories.map { it.id }.toSet()
        assertTrue(glossary.categories.size >= 5)
        terms.forEach { t ->
            assertTrue("مصطلح عربي ${t.id}", arabicRegex.containsMatchIn(t.termAr))
            assertTrue("مصطلح إنجليزي ${t.id}", t.termEn.isNotBlank())
            assertTrue("فئة ${t.id}", t.category in cats)
            assertTrue("تعريف عربي ${t.id}", t.definitionAr.length > 25 && arabicRegex.containsMatchIn(t.definitionAr))
            assertTrue("تعريف إنجليزي ${t.id}", t.definitionEn.length > 25)
        }
        listOf("Set", "Rep", "1RM", "Progressive Overload", "Hypertrophy", "RPE", "ROM (Range of Motion)", "Protein", "DOMS").forEach { term ->
            assertTrue("مصطلح مفقود: $term", terms.any { it.termEn.equals(term, ignoreCase = true) })
        }
    }

    @Test fun `warmup routines reference real exercises with images`() {
        assertTrue("روتينات الإحماء ${warmup.size}", warmup.size >= 4)
        val exById = exercises.associateBy { it.id }
        val ids = warmup.map { it.id }.toSet()
        listOf("general_warmup", "upper_warmup", "lower_warmup", "cool_down").forEach { assertTrue("روتين مفقود: $it", it in ids) }
        warmup.forEach { r ->
            assertTrue("عنوان ${r.id}", r.nameAr.isNotBlank() && r.nameEn.isNotBlank())
            assertTrue("مدة ${r.id}", r.minutes in 3..15)
            assertTrue("حركات ${r.id}", r.items.size >= 5)
            r.items.forEach { it ->
                val ex = exById[it.exerciseId]
                assertTrue("تمرين إحماء غير موجود ${it.exerciseId} في ${r.id}", ex != null)
                assertTrue("جرعة الحركة ${it.exerciseId} في ${r.id}", it.durationSec > 0 || it.reps.isNotBlank())
                assertTrue("مرحلة الحركة ${it.exerciseId}", it.phase.isNotBlank())
                assertTrue("صورة حقيقية للحركة ${it.exerciseId}", ex!!.images.size == 2 && File(assetsDir, ex.images[0]).exists())
            }
        }
        assertTrue("إحماء شامل ${warmup.first { it.id == "general_warmup" }.items.size}", warmup.first { it.id == "general_warmup" }.items.size >= 10)
    }

    @Test fun `tips are bilingual with categories`() {
        val list = tips.tips
        assertTrue("عدد النصائح ${list.size}", list.size >= 20)
        assertEquals(list.size, list.map { it.id }.toSet().size)
        val cats = tips.categories.map { it.id }.toSet()
        assertTrue(cats.containsAll(listOf("training", "nutrition", "recovery", "mindset")))
        list.forEach { t ->
            assertTrue("فئة ${t.id}", t.category in cats)
            assertTrue("عنوان ${t.id}", arabicRegex.containsMatchIn(t.titleAr) && t.titleEn.isNotBlank())
            assertTrue("نص ${t.id}", t.bodyAr.length > 80 && arabicRegex.containsMatchIn(t.bodyAr))
            assertTrue("نص إنجليزي ${t.id}", t.bodyEn.length > 60)
        }
        assertTrue("نصيحة الإحماء موجودة", list.any { it.id == "warmup" && it.bodyAr.contains("الإحماء") })
    }

    @Test fun `programs cover first day 3 4 5 6 day splits and home without equipment`() {
        val list = plans
        assertTrue("عدد البرامج ${list.size}", list.size >= 8)
        assertEquals(list.size, list.map { it.id }.toSet().size)
        val exIds = exercises.map { it.id }.toSet()
        val exById = exercises.associateBy { it.id }
        val cats = list.map { it.category }.toSet()
        listOf("first_day", "split_3", "split_4", "split_5", "split_6", "home").forEach { assertTrue("فئة برنامج مفقودة: $it", it in cats) }

        list.forEach { p ->
            assertTrue("اسم ${p.id}", p.name.isNotBlank() && p.nameEn.isNotBlank())
            assertTrue("وصف ${p.id}", p.description.length > 40)
            assertTrue("مكان ${p.id}", p.place in setOf("home", "gym"))
            assertTrue("أيام الأسبوع ${p.id}", p.daysPerWeek in 1..6)
            assertEquals("عدد الجلسات ${p.id}", p.daysPerWeek, p.days.size)
            assertTrue("مدة ${p.id}", p.durationMin in 20..120)
            assertTrue("سعرات ${p.id}", p.caloriesEst in 100..900)
            assertTrue("أيام ${p.id}", p.days.isNotEmpty())
            assertTrue("جدول ${p.id}", p.schedule.size == p.days.size)
            assertTrue("نصائح ${p.id}", p.tipsAr.size >= 3)
            p.days.forEachIndexed { idx, d ->
                assertEquals(idx + 1, d.day)
                assertTrue("عنوان اليوم ${p.id}/${d.day}", d.title.isNotBlank())
                assertTrue("عدد تمارين اليوم ${p.id}/${d.day}", d.items.size >= 4)
                assertEquals("exerciseIds ${p.id}/${d.day}", d.items.map { it.exerciseId }, d.exerciseIds)
                d.items.forEach { it ->
                    assertTrue("تمرين مفقود ${it.exerciseId} في ${p.id}", it.exerciseId in exIds)
                    assertTrue("مجموعات ${p.id}/${it.exerciseId}", it.sets in 1..8)
                    assertTrue("تكرارات ${p.id}/${it.exerciseId}", it.reps.isNotBlank())
                    assertTrue("راحة ${p.id}/${it.exerciseId}", it.restSec in 0..300)
                }
            }
        }
        // أول يوم في النادي: جلسة واحدة شاملة
        val firstDay = list.first { it.id == "gym_first_day" }
        assertEquals(1, firstDay.daysPerWeek)
        assertTrue("تمارين أول يوم ${firstDay.days[0].items.size}", firstDay.days[0].items.size >= 8)
        assertTrue("أول يوم يشمل عضلات مختلفة", firstDay.days[0].items.mapNotNull { exById[it.exerciseId]?.primaryMuscle }.toSet().size >= 5)
        // تقسيمات 3/4/5/6 أيام
        assertEquals(3, list.first { it.category == "split_3" }.daysPerWeek)
        assertEquals(4, list.first { it.category == "split_4" }.daysPerWeek)
        assertEquals(5, list.first { it.category == "split_5" }.daysPerWeek)
        val six = list.first { it.category == "split_6" }
        assertEquals(6, six.daysPerWeek)
        assertTrue("أيام برنامج 6 أيام", six.days.all { it.items.size >= 5 })
        assertTrue("برنامج 3 أيام يغطي دفع/سحب/أرجل", list.first { it.category == "split_3" }.days.map { it.focus }.toSet().size == 3)
        // المنزل بدون أجهزة
        val home = list.filter { it.id.startsWith("home_no_equipment") }
        assertTrue("برامج منزل بدون أجهزة ${home.size}", home.size >= 2)
        home.forEach { p ->
            assertEquals("home", p.place)
            p.days.forEach { d -> d.items.forEach { it ->
                val eq = exById[it.exerciseId]?.equipment
                assertTrue("تمرين ${it.exerciseId} في ${p.id} يحتاج معدات: $eq", eq in setOf("bodyweight", "bands", "other"))
            } }
        }
    }

    @Test fun `training data sources and credits are documented`() {
        val credits = File(assetsDir, "licenses/TRAINING_DATA_CREDITS.md")
        assertTrue("ملف الإسناد مفقود", credits.exists() && credits.length() > 1500)
        val text = credits.readText(Charsets.UTF_8)
        assertTrue("إسناد free-exercise-db", text.contains("free-exercise-db") && text.contains("Unlicense"))
        assertTrue("إسناد ويكيميديا كومنز", text.contains("Wikimedia Commons"))
        assertTrue("تراخيص الصور", text.contains("CC BY-SA") || text.contains("CC BY"))
        assertTrue("صور التمارين موجودة", File(assetsDir, "data/training/images/exercises").listFiles()?.size ?: 0 >= 340)
        assertTrue("صور العضلات موجودة", File(assetsDir, "data/training/images/muscles").listFiles()?.size ?: 0 >= 16)
        assertTrue("صور المعدات موجودة", File(assetsDir, "data/training/images/equipment").listFiles()?.size ?: 0 >= 20)
    }
}
