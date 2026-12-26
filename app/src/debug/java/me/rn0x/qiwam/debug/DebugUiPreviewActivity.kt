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
import me.rn0x.qiwam.ai.AnalysisItem
import me.rn0x.qiwam.ai.AnalysisMeta
import me.rn0x.qiwam.ai.FoodAnalysis
import me.rn0x.qiwam.ai.HiddenAdjustment
import me.rn0x.qiwam.ai.MealAnalysisReport
import me.rn0x.qiwam.ai.MealReportMath
import me.rn0x.qiwam.ai.Range90
import me.rn0x.qiwam.ai.VisionResult
import me.rn0x.qiwam.ai.VisionStatus
import me.rn0x.qiwam.ui.MealAnalysisUiState
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.screens.MealScanScreen
import me.rn0x.qiwam.ui.theme.QiwamTheme
import java.io.File

/**
 * معاينة QA (بناء debug فقط) لشاشة نتيجة تحليل الوجبة دون انتظار النموذج:
 * am start -n me.rn0x.qiwam/.debug.DebugUiPreviewActivity
 * تعرض بيانات تجريبية مطابقة لسيناريو (أرز + دجاج + فاصوليا + زيت/ملح محتملين) لفحص التصميم بصرياً.
 */
class DebugUiPreviewActivity : ComponentActivity() {
    private val vm: QiwamViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val openAddDialog = intent.getStringExtra("dialog") == "add"
        val ingredientQuery = intent.getStringExtra("query") ?: ""
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            QiwamTheme(settings.themeMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MealScanScreen(
                        vm, onBack = { finish() },
                        startAddIngredientDialog = openAddDialog,
                        initialIngredientQuery = ingredientQuery
                    )
                }
            }
        }
        // MealScanScreen يمسح الحالة عند أول تركيب؛ نضع حالة المعاينة بعده (مهلة كافية للأجهزة البطيئة).
        lifecycleScope.launch {
            delay(2500)
            val img = File(getExternalFilesDir(null), "preview_meal.jpg").takeIf { it.exists() }?.absolutePath
            vm.analysisState.value = MealAnalysisUiState(imagePath = img, analysis = previewAnalysis())
        }
    }

    private fun previewAnalysis(): FoodAnalysis {
        val items = listOf(
            AnalysisItem(
                nameEn = "white rice", nameAr = "أرز أبيض مطبوخ", ontologyId = "curated_core_rice",
                cookingMethod = "cooked", grams = 230.0, gramsSource = "unit_estimate",
                kcal = 299.0, proteinG = 6.2, carbG = 64.9, fatG = 0.7, confidence = 0.95,
                source = "db_grounded+seg", segmentShare = 0.46, segmentClass = "rice"
            ),
            AnalysisItem(
                nameEn = "chicken", nameAr = "صدر دجاج مشوي", ontologyId = "curated_chicken_breast",
                cookingMethod = "cooked", grams = 300.0, gramsSource = "unit_estimate",
                kcal = 495.0, proteinG = 93.0, carbG = 0.0, fatG = 10.8, confidence = 0.92,
                source = "db_grounded+seg", segmentShare = 0.38, segmentClass = "chicken"
            ),
            AnalysisItem(
                nameEn = "baked beans", nameAr = "فاصوليا مطبوخة", ontologyId = "curated_baked_beans",
                cookingMethod = "cooked", grams = 90.0, gramsSource = "unit_estimate",
                kcal = 84.6, proteinG = 4.3, carbG = 15.3, fatG = 0.4, confidence = 0.84,
                source = "db_grounded+seg", segmentShare = 0.16, segmentClass = "beans"
            )
        )
        val hidden = listOf(
            HiddenAdjustment("زيت نباتي", 4.0, 35.4, true, 0.0, 0.0, 4.0),
            HiddenAdjustment("ملح", 1.0, 0.0, true, 0.0, 0.0, 0.0)
        )
        val totals = MealReportMath.sums(items, hidden)
        val range = MealReportMath.range(totals.kcal, MealAnalysisReport.ACTION_ACCEPT, true, false)
        val report = MealAnalysisReport(
            dishName = "كبسة دجاج", dishNameEn = "rice, grilled chicken and baked beans",
            items = items, hiddenAdjustments = hidden, totals = totals, range90 = range,
            uncertaintyReasons = listOf(MealAnalysisReport.REASON_HIDDEN_INGREDIENTS),
            action = MealAnalysisReport.ACTION_ACCEPT, question = null,
            meta = AnalysisMeta(
                tier = "gemma4", vlm = "gemma4_e2b_qat", latencyMs = 19850, dbSources = listOf("curated_core", "curated_common"),
                segmentation = "FoodSeg103 DeepLabV3+ ResNet50 int8 (3 regions)",
                segClasses = listOf("rice 46%", "chicken 38%", "beans 16%"), segMs = 420,
                dishHint = "rice, grilled chicken and baked beans",
                layers = linkedMapOf("gemma_ms" to 19430, "seg_ms" to 420, "total_ms" to 19850)
            )
        )
        val est = MealReportMath.estimateFromReport(report, "تحليل ذكي محلي").copy(
            dishNameAr = report.dishName,
            note = "تحليل محلي بالذكاء الاصطناعي: Gemma 4 E2B + FoodSeg103 + قاعدة غذائية موحّدة."
        )
        val vision = VisionResult(
            status = VisionStatus.RECOGNIZED, dishNameAr = report.dishName, confidence = 0.9f,
            source = "تحليل ذكي محلي (Gemma 4 E2B)", usedOnnx = true, inferenceMs = 19850,
            note = est.note, modelId = "gemma4_e2b_qat"
        )
        return FoodAnalysis(vision = vision, estimate = est, report = report)
    }
}
