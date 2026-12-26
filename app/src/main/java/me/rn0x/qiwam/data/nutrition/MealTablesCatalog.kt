package me.rn0x.qiwam.data.nutrition

import android.content.Context
import com.google.gson.Gson
import me.rn0x.qiwam.domain.nutrition.MealTablesData

/** تحميل جداول التغذية المحسوبة المضمّنة في assets (تعمل دون إنترنت). */
object MealTablesCatalog {
    private const val ASSET = "data/nutrition/meal_tables.json"

    fun load(context: Context): MealTablesData = runCatching {
        val json = context.applicationContext.assets.open(ASSET).bufferedReader().use { it.readText() }
        Gson().fromJson(json, MealTablesData::class.java)
    }.getOrNull() ?: MealTablesData()
}
