package me.rn0x.qiwam.debug

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import me.rn0x.qiwam.QiwamApp
import me.rn0x.qiwam.core.util.DateKeys
import me.rn0x.qiwam.data.preferences.ThemeMode
import me.rn0x.qiwam.domain.model.AnalyzedMeal
import me.rn0x.qiwam.domain.model.AnalyzedMealItem
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.reports.MealShareStyle
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.SharePreviewDialog
import me.rn0x.qiwam.ui.screens.MealHistoryDetailScreen
import me.rn0x.qiwam.ui.screens.MealHistoryScreen
import me.rn0x.qiwam.ui.theme.QiwamTheme
import java.io.File
import java.time.LocalDate

/**
 * QA (بناء debug فقط): معاينة «سجل الوجبات» وتفاصيل الوجبة المحفوظة ببيانات تجريبية
 * تُزرع مرة واحدة فقط إن كان السجل فارغاً (لا تمسّ بيانات المستخدم الموجود).
 * am start -n me.rn0x.qiwam/.debug.DebugMealHistoryActivity [--es mode detail] [--el id 9]
 */
class DebugMealHistoryActivity : ComponentActivity() {
    private val vm: QiwamViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // تنظيف بيانات المعاينة التجريبية من السجل (--ez clean true) بعد التقاط اللقطات
        if (intent.getBooleanExtra("clean", false)) {
            val repo = (application as QiwamApp).container.repository
            lifecycleScope.launch {
                repo.getAllAnalyzedMeals()
                    .filter { it.dishName in SAMPLE_DISHES }
                    .forEach { repo.deleteAnalyzedMeal(it.id) }
                finish()
            }
            return
        }
        val mode = intent.getStringExtra("mode") ?: "list"
        val wantedId = intent.getLongExtra("id", 0L)
        setContent {
            var ready by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                val repo = (application as QiwamApp).container.repository
                if (repo.getAllAnalyzedMeals().isEmpty()) {
                    val photo = File(getExternalFilesDir(null)?.absolutePath, "preview_meal.jpg").takeIf { it.exists() }?.absolutePath
                    val now = System.currentTimeMillis()
                    repo.addAnalyzedMeal(
                        AnalyzedMeal(
                            createdAt = now - 3_600_000L, dateKey = DateKeys.today(), mealType = MealType.BREAKFAST,
                            dishName = SAMPLE_BREAKFAST, imagePath = photo, calories = 534.0, protein = 42.0, carbs = 65.0, fat = 38.0,
                            confidence = 0.94, sourceLabel = "تحليل ذكي محلي • 94%",
                            items = listOf(
                                AnalyzedMealItem("lbneh", "لبنة", 100.0, 160.0, 11.0, 6.0, 10.0),
                                AnalyzedMealItem("almonds", "لوز", 10.0, 60.0, 2.0, 2.0, 5.0),
                                AnalyzedMealItem("mango", "مانجو", 185.0, 111.0, 0.8, 28.0, 0.4),
                                AnalyzedMealItem("bread", "خبز أبيض", 60.0, 159.0, 5.0, 31.0, 1.0),
                                AnalyzedMealItem(null, "زيت زيتون", 5.0, 44.0, 0.0, 0.0, 5.0, isEstimated = true)
                            )
                        )
                    )
                    repo.addAnalyzedMeal(
                        AnalyzedMeal(
                            createdAt = now - 26 * 3_600_000L, dateKey = DateKeys.of(LocalDate.now().minusDays(1)),
                            mealType = MealType.LUNCH, dishName = SAMPLE_LUNCH, imagePath = null,
                            calories = 622.0, protein = 62.0, carbs = 64.9, fat = 10.2,
                            confidence = 0.91, sourceLabel = "تحليل ذكي محلي • 91%",
                            items = listOf(
                                AnalyzedMealItem("rice", "أرز أبيض مطبوخ", 230.0, 299.0, 6.2, 64.9, 0.7),
                                AnalyzedMealItem("chicken", "صدر دجاج مشوي", 180.0, 297.0, 55.8, 0.0, 6.5),
                                AnalyzedMealItem(null, "زيت نباتي", 3.0, 26.0, 0.0, 0.0, 3.0, isEstimated = true)
                            ),
                            savedToDiary = true
                        )
                    )
                }
                ready = true
            }
            QiwamTheme(ThemeMode.LIGHT) {
                val meals by vm.analyzedMeals.collectAsStateWithLifecycle()
                val share by vm.shareCard.collectAsStateWithLifecycle()
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (!ready) {
                        Column(
                            Modifier.fillMaxSize().padding(24.dp),
                            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Text(
                                "تجهيز معاينة سجل الوجبات…",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    } else if (mode == "detail") {
                        val target = meals.firstOrNull { it.id == wantedId } ?: meals.firstOrNull()
                        if (target != null) {
                            MealHistoryDetailScreen(vm = vm, mealId = target.id, onBack = { finish() })
                        }
                    } else if (mode == "share") {
                        // اختبار مسار المشاركة من السجل: يولّد بطاقة الوجبة المحفوظة الأولى ثم يعرض معاينتها
                        var requested by remember { mutableStateOf(false) }
                        LaunchedEffect(meals.isNotEmpty()) {
                            if (!requested && meals.isNotEmpty()) {
                                requested = true
                                vm.shareAnalyzedMeal(meals.first().id, MealShareStyle.FULL_PHOTO)
                            }
                        }
                        MealHistoryScreen(vm = vm, onBack = { finish() }, onOpenMeal = {}, onNewAnalysis = {})
                        share?.let { card ->
                            SharePreviewDialog(file = card.file, title = card.title, onDismiss = { vm.dismissShareCard() })
                        }
                    } else {
                        MealHistoryScreen(
                            vm = vm,
                            onBack = { finish() },
                            onOpenMeal = { id ->
                                startActivity(
                                    Intent(this@DebugMealHistoryActivity, DebugMealHistoryActivity::class.java)
                                        .putExtra("mode", "detail")
                                        .putExtra("id", id)
                                )
                            },
                            onNewAnalysis = {}
                        )
                    }
                }
            }
        }
    }

    private companion object {
        const val SAMPLE_BREAKFAST = "فطور صحي"
        const val SAMPLE_LUNCH = "كبسة دجاج"
        val SAMPLE_DISHES = setOf(SAMPLE_BREAKFAST, SAMPLE_LUNCH)
    }
}
