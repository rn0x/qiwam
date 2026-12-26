package me.rn0x.qiwam.debug

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import me.rn0x.qiwam.QiwamApp
import me.rn0x.qiwam.core.util.DateKeys
import me.rn0x.qiwam.data.preferences.ThemeMode
import me.rn0x.qiwam.domain.model.MealEntry
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.screens.NutritionScreen
import me.rn0x.qiwam.ui.theme.QiwamTheme
import java.io.File

/**
 * QA (بناء debug فقط): معاينة «تفريغ وجبة كاملة» في صفحة التغذية.
 * - افتراضياً: يعرض NutritionScreen ويضيف 3 عناصر تجريبية للوجبة الخفيفة إن لم توجد (لرؤية زر «تفريغ»).
 * - --es mode auto: يضيف 3 عناصر تجريبية ثم ينفّذ `deleteMealsByType(SNACK)` ويكتب النتائج في `files/clear_test.txt`.
 * - --ez cleanup true: يحذف العناصر التجريبية فقط (groupName = معاينة تفريغ).
 */
class DebugNutritionClearActivity : ComponentActivity() {
    private val vm: QiwamViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = (application as QiwamApp).container.repository
        val mode = intent.getStringExtra("mode") ?: "preview"
        val today = DateKeys.today()
        val sampleGroup = "معاينة تفريغ"

        if (intent.getBooleanExtra("cleanup", false)) {
            lifecycleScope.launch {
                repo.deleteMealGroup(today, MealType.SNACK.name, sampleGroup)
                finish()
            }
            return
        }

        setContent {
            QiwamTheme(ThemeMode.LIGHT) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    NutritionScreen(vm = vm, onNavigate = {})
                }
            }
        }

        lifecycleScope.launch {
            val todayList = repo.getMealsByDate(today)
            val existingSample = todayList.count { it.mealType == MealType.SNACK && it.groupName == sampleGroup }
            if (existingSample < 3) {
                repo.addMeals((existingSample until 3).map { i ->
                    MealEntry(
                        date = today, mealType = MealType.SNACK, name = "عنصر تجريبي ${i + 1}",
                        grams = 100.0, calories = 100.0 + i * 10, protein = 5.0, carbs = 12.0, fat = 2.0,
                        groupName = sampleGroup, source = "manual"
                    )
                })
            }
            if (mode == "auto") {
                val before = repo.getMealsByDate(today).count { it.mealType == MealType.SNACK }
                val deleted = repo.deleteMealsByType(today, MealType.SNACK)
                val after = repo.getMealsByDate(today).count { it.mealType == MealType.SNACK }
                val text = "before=$before\ndeleted=$deleted\nafter=$after"
                runCatching { File(filesDir, "clear_test.txt").writeText(text) }
                Log.i("QiwamDebugClear", text.replace("\n", " "))
            }
        }
    }
}
