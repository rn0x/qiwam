package me.rn0x.qiwam.debug

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import me.rn0x.qiwam.core.util.ArabicDates
import me.rn0x.qiwam.reports.MealShareStyle
import me.rn0x.qiwam.reports.ShareCardGenerator
import me.rn0x.qiwam.reports.ShareMealData
import me.rn0x.qiwam.reports.ShareMealItem
import java.time.LocalDate

/** QA (debug فقط): توليد بطاقة مشاركة وجبة (نتيجة تحليل الصورة) بأي تصميم: photo / square / detailed. */
class DebugShareCardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val imagePath = intent.getStringExtra("imagePath")
        val style = when (intent.getStringExtra("style")) {
            "square" -> MealShareStyle.SQUARE_CARD
            "detailed" -> MealShareStyle.DETAILED_CARD
            else -> MealShareStyle.FULL_PHOTO
        }
        val items = listOf(
            ShareMealItem("لبنة", 100.0, 160.0),
            ShareMealItem("لوز", 10.0, 60.0),
            ShareMealItem("مانجو", 185.0, 111.0),
            ShareMealItem("خبز أبيض", 60.0, 159.0)
        )
        lifecycleScope.launch {
            val data = ShareMealData(
                dishName = "فطور صحي",
                items = items,
                calories = items.sumOf { it.calories },
                protein = 42.0,
                carbs = 65.0,
                fat = 38.0,
                dateLabel = ArabicDates.full(LocalDate.now()),
                imagePath = imagePath,
                sourceLabel = "تحليل ذكي محلي • 95%"
            )
            val file = ShareCardGenerator(applicationContext).createMealCard(data, style)
            Log.i("QiwamDebugShare", "style=$style card=${file?.absolutePath} size=${file?.length()}")
            finish()
        }
    }
}
