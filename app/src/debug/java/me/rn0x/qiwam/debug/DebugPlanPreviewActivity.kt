package me.rn0x.qiwam.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.screens.DietPlanScreen
import me.rn0x.qiwam.ui.theme.QiwamTheme

/**
 * معاينة QA (بناء debug فقط) لشاشة الخطة الغذائية:
 * am start -n me.rn0x.qiwam/.debug.DebugPlanPreviewActivity [--ez regenerate false]
 * تُعيد توليد الخطة من قاعدة الغذاء الموحّدة (nutrition_db.json) وفق ملف المستخدم المحفوظ.
 */
class DebugPlanPreviewActivity : ComponentActivity() {
    private val vm: QiwamViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val regenerate = intent.getBooleanExtra("regenerate", true)
        val hybrid = intent.getBooleanExtra("hybrid", false)
        val exportImage = intent.getBooleanExtra("export", false)
        val exportDay = (intent.getIntExtra("day", 1) - 1).coerceAtLeast(0)
        lifecycleScope.launch {
            delay(1500)
            if (hybrid) vm.improveDietPlanWithGemma() else if (regenerate) vm.generateDietPlan()
            if (exportImage) {
                // في وضع الاختبار السريع: تصدير صورة اليوم المحدد بعد اكتمال التوليد الحتمي
                delay(if (hybrid) 75000 else 2500)
                vm.exportDietPlanImage(exportDay)
            }
        }
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            QiwamTheme(settings.themeMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    DietPlanScreen(vm, onBack = { finish() }, onOpenDiary = { finish() })
                }
            }
        }
    }
}
