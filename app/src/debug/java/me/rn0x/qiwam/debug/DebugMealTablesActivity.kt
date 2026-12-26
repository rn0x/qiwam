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
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.screens.MealTablesScreen
import me.rn0x.qiwam.ui.screens.NutritionScreen
import me.rn0x.qiwam.ui.theme.QiwamTheme

/**
 * QA (بناء debug فقط) لالتقاط لقطات شاشة «جداول التغذية» وصفحة التغذية الجديدة دون لمس بيانات المستخدم:
 *   am start -n me.rn0x.qiwam/.debug.DebugMealTablesActivity --es goal cut --ei cal 2000 --ei var 0
 *   ... --ei dialog 0 (يفتح تفاصيل الوجبة الأولى)  |  --ez method true (يفتح نافذة المنهجية)
 *   ... --es screen nutrition (يعرض صفحة التغذية المُعاد تصميمها)  |  --es theme dark
 * كل شيء قراءة فقط: لا يضيف أي وجبة أو رسالة إلى قاعدة المستخدم.
 */
class DebugMealTablesActivity : ComponentActivity() {
    private val vm: QiwamViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        val screen = intent.getStringExtra("screen") ?: "tables"
        val goal = intent.getStringExtra("goal")
        val cal = intent.getIntExtra("cal", 0).takeIf { it > 0 }
        val varIndex = intent.getIntExtra("var", 0)
        val dialog = intent.getIntExtra("dialog", -1)
        val method = intent.getBooleanExtra("method", false)
        val theme = intent.getStringExtra("theme")?.let { raw ->
            runCatching { ThemeMode.valueOf(raw.uppercase()) }.getOrNull()
        } ?: ThemeMode.LIGHT
        setContent {
            QiwamTheme(theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (screen == "nutrition") {
                        NutritionScreen(vm = vm, onNavigate = {})
                    } else {
                        MealTablesScreen(
                            vm = vm, onBack = {},
                            initialGoal = goal, initialCalories = cal, initialVariation = varIndex,
                            initialMealDialog = dialog, initialShowMethod = method
                        )
                    }
                }
            }
        }
    }
}
