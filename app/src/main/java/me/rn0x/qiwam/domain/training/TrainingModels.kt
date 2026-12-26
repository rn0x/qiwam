package me.rn0x.qiwam.domain.training

import me.rn0x.qiwam.domain.model.PlanItem

/** مجموعة عضلية مع شرحها وصورتها التشريحية. */
data class MuscleInfo(
    val id: String = "",
    val nameAr: String = "",
    val nameEn: String = "",
    val scientificName: String = "",
    val summaryAr: String = "",
    val summaryEn: String = "",
    val functionAr: String = "",
    val functionEn: String = "",
    val image: String = "",
    val accent: String = "#0E8F72",
    val tipsAr: List<String> = emptyList(),
    val aliases: List<String> = emptyList()
)

/** أداة أو معدّة تدريب مع صورتها الحقيقية ووصفها. */
data class EquipmentInfo(
    val id: String = "",
    val nameAr: String = "",
    val nameEn: String = "",
    val summaryAr: String = "",
    val summaryEn: String = "",
    val image: String = "",
    val usesAr: List<String> = emptyList(),
    val tipsAr: List<String> = emptyList(),
    val aliases: List<String> = emptyList(),
    val highlight: List<String> = emptyList()
)

/** تمرين كامل من قاعدة بيانات التدريب (أسماء عربية/إنجليزية، عضلات، معدات، صور حقيقية، إرشادات). */
data class TrainingExercise(
    val id: String = "",
    val nameAr: String = "",
    val nameEn: String = "",
    val primaryMuscle: String = "",
    val secondaryMuscles: List<String> = emptyList(),
    val muscleGroup: String = "",
    val category: String = "strength",
    val equipment: String = "",
    val equipmentAr: String = "",
    val place: String = "both",
    val level: String = "مبتدئ",
    val levelEn: String = "beginner",
    val mechanic: String = "compound",
    val force: String = "push",
    val sets: Int = 3,
    val reps: String = "8–12 تكرار",
    val restSec: Int = 60,
    val met: Double = 4.0,
    val instructions: List<String> = emptyList(),
    val instructionsEn: List<String> = emptyList(),
    val tips: String = "",
    val youtubeQuery: String = "",
    val images: List<String> = emptyList(),
    val illustrationKey: String = "pushup",
    val sourceId: String = "",
    val isWarmup: Boolean = false
) {
    val firstImage: String get() = images.firstOrNull().orEmpty()
    val secondImage: String get() = images.getOrNull(1) ?: firstImage
}

/** مصطلح في قاموس التدريب. */
data class GlossaryTerm(
    val id: String = "",
    val termAr: String = "",
    val termEn: String = "",
    val category: String = "basics",
    val definitionAr: String = "",
    val definitionEn: String = "",
    val exampleAr: String = "",
    val exampleEn: String = ""
)

data class TrainingCategory(val id: String = "", val nameAr: String = "", val nameEn: String = "")

/** حركة في روتين إحماء. */
data class WarmupItem(
    val exerciseId: String = "",
    val phase: String = "",
    val durationSec: Int = 0,
    val reps: String = "",
    val noteAr: String = ""
) {
    val amountLabel: String
        get() = when {
            durationSec > 0 && reps.isNotBlank() -> "${durationSec} ثانية • $reps"
            durationSec > 0 -> "${durationSec} ثانية"
            reps.isNotBlank() -> reps
            else -> ""
        }
}

data class WarmupRoutine(
    val id: String = "",
    val nameAr: String = "",
    val nameEn: String = "",
    val minutes: Int = 5,
    val summaryAr: String = "",
    val items: List<WarmupItem> = emptyList()
)

/** نصيحة لبناء العضلات. */
data class WorkoutTip(
    val id: String = "",
    val category: String = "training",
    val titleAr: String = "",
    val titleEn: String = "",
    val bodyAr: String = "",
    val bodyEn: String = "",
    val icon: String = "tips"
)

data class PlanScheduleDay(val dayAr: String = "", val focusAr: String = "")

/** بيانات إضافية للبرنامج التدريبي (الخطة نفسها مخزّنة في Room وتُقرأ عبر vm.plans). */
data class TrainingProgramInfo(
    val id: String = "",
    val nameEn: String = "",
    val category: String = "split_3",
    val categoryAr: String = "",
    val tagline: String = "",
    val equipmentAr: String = "",
    val schedule: List<PlanScheduleDay> = emptyList(),
    val tipsAr: List<String> = emptyList()
)

/** كل بيانات التدريب المرجعية محمّلة من assets (بدون إنترنت). */
data class TrainingCatalogData(
    val loaded: Boolean = false,
    val muscles: List<MuscleInfo> = emptyList(),
    val equipment: List<EquipmentInfo> = emptyList(),
    val exercises: List<TrainingExercise> = emptyList(),
    val glossary: List<GlossaryTerm> = emptyList(),
    val glossaryCategories: List<TrainingCategory> = emptyList(),
    val warmup: List<WarmupRoutine> = emptyList(),
    val tips: List<WorkoutTip> = emptyList(),
    val tipCategories: List<TrainingCategory> = emptyList(),
    val programs: List<TrainingProgramInfo> = emptyList()
) {
    private val muscleById: Map<String, MuscleInfo> by lazy { muscles.associateBy { it.id } }
    private val equipmentById: Map<String, EquipmentInfo> by lazy { equipment.associateBy { it.id } }
    private val exerciseById: Map<String, TrainingExercise> by lazy { exercises.associateBy { it.id } }

    fun muscle(id: String): MuscleInfo? = muscleById[id]
    fun equipment(id: String): EquipmentInfo? = equipmentById[id]
    fun exercise(id: String): TrainingExercise? = exerciseById[id]
    fun muscleName(id: String): String = muscleById[id]?.nameAr ?: id
    fun muscleAccent(id: String): String = muscleById[id]?.accent ?: "#0E8F72"
    fun equipmentName(id: String): String = equipmentById[id]?.nameAr ?: id
    fun program(id: String?): TrainingProgramInfo? = programs.firstOrNull { it.id == id }

    /** تمارين عضلة معيّنة (أساسية أولاً ثم المساعدة). */
    fun exercisesForMuscle(muscleId: String): List<TrainingExercise> {
        val primary = exercises.filter { it.primaryMuscle == muscleId }
        val secondary = exercises.filter { it.primaryMuscle != muscleId && muscleId in it.secondaryMuscles }
        return primary + secondary
    }

    /** تمارين مرتبطة بمعدّة (بالمعرّف أو بقائمة highlight). */
    fun exercisesForEquipment(equipmentId: String): List<TrainingExercise> {
        val info = equipmentById[equipmentId]
        val highlight = info?.highlight.orEmpty().toSet()
        return exercises.filter { it.equipment == equipmentId || it.id in highlight }
    }

    fun warmupItemCount(): Int = warmup.sumOf { it.items.size }
}

/** أنماط تمارين مساعدة للـ UI (خلفيات/أيقونات). */
object TrainingExtras {
    fun placeLabel(place: String): String = when (place.lowercase()) {
        "home" -> "منزل"
        "gym" -> "جيم"
        else -> "منزل وجيم"
    }

    fun categoryLabel(category: String): String = when (category.lowercase()) {
        "strength" -> "قوة"
        "cardio" -> "كارديو"
        "stretching" -> "إطالة وإحماء"
        "plyometrics" -> "قفز وانفجار"
        "powerlifting" -> "قوة"
        "olympic weightlifting" -> "رفع أثقال"
        else -> "لياقة"
    }

    fun programCategoryLabel(category: String): String = when (category) {
        "first_day" -> "أول يوم في النادي"
        "split_3" -> "3 أيام أسبوعياً"
        "split_4" -> "4 أيام أسبوعياً"
        "split_5" -> "5 أيام أسبوعياً"
        "split_6" -> "6 أيام أسبوعياً"
        "home" -> "تدريب منزلي"
        else -> "برنامج"
    }
}
