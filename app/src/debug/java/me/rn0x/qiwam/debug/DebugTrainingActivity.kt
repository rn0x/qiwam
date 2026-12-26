package me.rn0x.qiwam.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.data.preferences.ThemeMode
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.LoadingScreen
import me.rn0x.qiwam.ui.screens.EquipmentDetailScreen
import me.rn0x.qiwam.ui.screens.EquipmentScreen
import me.rn0x.qiwam.ui.screens.ExerciseDetailScreen
import me.rn0x.qiwam.ui.screens.ExerciseLibraryScreen
import me.rn0x.qiwam.ui.screens.GlossaryScreen
import me.rn0x.qiwam.ui.screens.MuscleDetailScreen
import me.rn0x.qiwam.ui.screens.MuscleGroupsScreen
import me.rn0x.qiwam.ui.screens.ProgramDetailScreen
import me.rn0x.qiwam.ui.screens.ProgramsScreen
import me.rn0x.qiwam.ui.screens.TipsScreen
import me.rn0x.qiwam.ui.screens.TrainingScreen
import me.rn0x.qiwam.ui.screens.WarmupScreen
import me.rn0x.qiwam.ui.screens.WorkoutSessionScreen
import me.rn0x.qiwam.ui.theme.QiwamTheme

/**
 * QA (بناء debug فقط): يعرض أي شاشة من شاشات التدريب الجديدة لالتقاط لقطات شاشة عبر adb دون لمس الواجهة.
 * am start -n me.rn0x.qiwam/.debug.DebugTrainingActivity --es screen hub|library|muscles|muscle|equipment|equipment_detail|programs|program|warmup|glossary|tips|exercise|session [--es arg xxx]
 */
class DebugTrainingActivity : ComponentActivity() {
    private val vm: QiwamViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val screen = intent.getStringExtra("screen") ?: "hub"
        val arg = intent.getStringExtra("arg")
        setContent {
            val catalog by vm.training.collectAsStateWithLifecycle()
            val plans by vm.plans.collectAsStateWithLifecycle()
            QiwamTheme(ThemeMode.LIGHT) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val needsPlans = screen == "programs" || screen == "program" || screen == "session" || screen == "hub"
                    val ready = catalog.loaded && (!needsPlans || plans.isNotEmpty())
                    if (!ready) {
                        LoadingScreen("جارٍ تجهيز شاشة التدريب…")
                    } else {
                        DebugTrainingContent(vm, screen, arg)
                    }
                }
            }
        }
    }
}

@Composable
private fun DebugTrainingContent(vm: QiwamViewModel, screen: String, arg: String?) {
    when (screen) {
        "hub" -> TrainingScreen(vm, onNavigate = {})
        "library" -> ExerciseLibraryScreen(vm, initialMuscle = arg, onBack = {}, onOpenExercise = {})
        "muscles" -> MuscleGroupsScreen(vm, onBack = {}, onOpenMuscle = {})
        "muscle" -> MuscleDetailScreen(vm, muscleId = arg ?: "chest", onBack = {}, onOpenExercise = {})
        "equipment" -> EquipmentScreen(vm, onBack = {}, onOpenEquipment = {})
        "equipment_detail" -> EquipmentDetailScreen(vm, equipmentId = arg ?: "dumbbell", onBack = {}, onOpenExercise = {})
        "programs" -> ProgramsScreen(vm, initialCategory = arg, onBack = {}, onOpenProgram = {})
        "program" -> ProgramDetailScreen(vm, planId = arg ?: "gym_first_day", onBack = {}, onOpenExercise = {}, onStartSession = {})
        "warmup" -> WarmupScreen(vm, onBack = {}, onOpenExercise = {})
        "glossary" -> GlossaryScreen(vm, onBack = {})
        "tips" -> TipsScreen(vm, onBack = {})
        "exercise" -> ExerciseDetailScreen(vm, exerciseId = arg ?: "barbell_bench_press", onBack = {}, onStart = {}, onOpenExercise = {})
        "session" -> WorkoutSessionScreen(vm, planId = arg ?: "gym_first_day", dayIndex = 0, singleExerciseId = null, onBack = {})
        else -> TrainingScreen(vm, onNavigate = {})
    }
}
