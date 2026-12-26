package me.rn0x.qiwam.data.training

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.rn0x.qiwam.domain.training.EquipmentInfo
import me.rn0x.qiwam.domain.training.GlossaryTerm
import me.rn0x.qiwam.domain.training.MuscleInfo
import me.rn0x.qiwam.domain.training.TrainingCatalogData
import me.rn0x.qiwam.domain.training.TrainingCategory
import me.rn0x.qiwam.domain.training.TrainingExercise
import me.rn0x.qiwam.domain.training.TrainingProgramInfo
import me.rn0x.qiwam.domain.training.WarmupRoutine
import me.rn0x.qiwam.domain.training.WorkoutTip

/**
 * تحميل مكتبة التدريب المرجعية من assets/data/training (بدون إنترنت):
 * العضلات، المعدات، التمارين، المصطلحات، الإحماء، النصائح، وبيانات البرامج الإضافية.
 */
object TrainingCatalog {
    private val gson = Gson()

    private data class MusclesFile(val muscles: List<MuscleInfo>? = null)
    private data class EquipmentFile(val equipment: List<EquipmentInfo>? = null)
    private data class ExercisesFile(val exercises: List<TrainingExercise>? = null)
    private data class GlossaryFile(val categories: List<TrainingCategory>? = null, val terms: List<GlossaryTerm>? = null)
    private data class WarmupFile(val routines: List<WarmupRoutine>? = null)
    private data class TipsFile(val categories: List<TrainingCategory>? = null, val tips: List<WorkoutTip>? = null)
    private data class ProgramsFile(val plans: List<TrainingProgramInfo>? = null)

    suspend fun load(context: Context): TrainingCatalogData = withContext(Dispatchers.IO) {
        val assets = context.applicationContext.assets
        fun read(path: String): String = assets.open(path).bufferedReader().use { it.readText() }

        val muscles = gson.fromJson(read("data/training/muscles.json"), MusclesFile::class.java).muscles.orEmpty()
        val equipment = gson.fromJson(read("data/training/equipment.json"), EquipmentFile::class.java).equipment.orEmpty()
        val exercises = gson.fromJson(read("data/exercises.json"), ExercisesFile::class.java).exercises.orEmpty()
        val glossary = gson.fromJson(read("data/training/glossary.json"), GlossaryFile::class.java)
        val warmup = gson.fromJson(read("data/training/warmup.json"), WarmupFile::class.java).routines.orEmpty()
        val tips = gson.fromJson(read("data/training/tips.json"), TipsFile::class.java)
        val programs = gson.fromJson(read("data/workout_plans.json"), ProgramsFile::class.java).plans.orEmpty()

        TrainingCatalogData(
            loaded = true,
            muscles = muscles,
            equipment = equipment,
            exercises = exercises,
            glossary = glossary.terms.orEmpty(),
            glossaryCategories = glossary.categories.orEmpty(),
            warmup = warmup,
            tips = tips.tips.orEmpty(),
            tipCategories = tips.categories.orEmpty(),
            programs = programs
        )
    }
}
