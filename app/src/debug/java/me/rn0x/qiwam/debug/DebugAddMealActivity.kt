package me.rn0x.qiwam.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import me.rn0x.qiwam.data.preferences.ThemeMode
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.screens.MealScanScreen
import me.rn0x.qiwam.ui.theme.QiwamTheme

/**
 * QA (بناء debug فقط) لالتقاط لقطات شاشة «إضافة وجبة» (وصف نصي/صوت/Gemma) دون لمس بيانات المستخدم:
 *   intro:  am start -n me.rn0x.qiwam/.debug.DebugAddMealActivity                       (شاشة الإدخال)
 *           ... --es theme dark
 *   result: am start -n me.rn0x.qiwam/.debug.DebugAddMealActivity --es mode result \
 *               --es text "رز 30 جرام دجاج مشوي 100 جرام" --es meal lunch
 * لا يحفظ شيئاً في اليوميات؛ عرض قراءة فقط.
 */
class DebugAddMealActivity : ComponentActivity() {
    private val vm: QiwamViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        val mode = intent.getStringExtra("mode") ?: "intro"
        val text = intent.getStringExtra("text")
        val meal = intent.getStringExtra("meal")?.let { raw ->
            MealType.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        }
        val theme = intent.getStringExtra("theme")?.let { raw ->
            runCatching { ThemeMode.valueOf(raw.uppercase()) }.getOrNull()
        } ?: ThemeMode.LIGHT
        vm.prepareAddMeal(meal)
        if (mode == "result" && !text.isNullOrBlank()) {
            vm.analyzeMealText(text, mealTypeHint = meal)
        }
        setContent {
            QiwamTheme(theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MealScanScreen(
                        vm = vm, onBack = {}, onOpenSetup = {},
                        onOpenTables = {}, onOpenPlan = {}, onOpenHistory = {},
                        autoClear = false
                    )
                }
            }
        }
    }
}
