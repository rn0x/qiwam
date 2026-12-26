package me.rn0x.qiwam.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val gender: String = "MALE",
    val age: Int = 28,
    val heightCm: Double = 175.0,
    val weightKg: Double = 85.0,
    val targetWeightKg: Double = 75.0,
    val activityLevel: String = "LIGHT",
    val goal: String = "LOSE",
    val pace: String = "MODERATE",
    val mealsPerDay: Int = 4,
    val favorites: String = "",
    val workoutPlace: String = "BOTH",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "foods", indices = [Index("category"), Index("nameAr")])
data class FoodEntity(
    @PrimaryKey val id: String,
    val nameAr: String,
    val nameEn: String = "",
    val category: String,
    val mealTypes: String,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double = 0.0,
    val servingName: String,
    val servingGrams: Double,
    val priceTier: Int = 2,
    val allergens: String = "",
    val healthTags: String = "",
    val isSaudi: Boolean = false,
    val isCustom: Boolean = false
)

@Entity(tableName = "meal_entries", indices = [Index("date"), Index("mealType")])
data class MealEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val mealType: String,
    val foodId: String? = null,
    val name: String,
    val grams: Double,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val groupName: String? = null,
    val source: String = "manual",
    val imagePath: String? = null,
    val confidence: Double? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "exercises", indices = [Index("muscleGroup")])
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val nameAr: String,
    val muscleGroup: String,
    val place: String,
    val level: String,
    val equipment: String,
    val sets: Int,
    val reps: String,
    val restSec: Int,
    val met: Double,
    val instructions: String,
    val tips: String,
    val youtubeQuery: String,
    val illustrationKey: String
)

@Entity(tableName = "workout_plans")
data class WorkoutPlanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val place: String,
    val level: String,
    val goal: String,
    val daysPerWeek: Int,
    val durationMin: Int,
    val caloriesEst: Int,
    val daysJson: String
)

@Entity(tableName = "workout_logs", indices = [Index("date")])
data class WorkoutLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val planId: String? = null,
    val planName: String,
    val durationMin: Int,
    val caloriesBurned: Int,
    val exercisesCount: Int,
    val totalSets: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "workout_sets", indices = [Index("logId")])
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val logId: Long,
    val exerciseId: String,
    val exerciseName: String,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val completed: Boolean = true
)

@Entity(tableName = "body_metrics", indices = [Index("date")])
data class BodyMetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val weightKg: Double? = null,
    val waistCm: Double? = null,
    val chestCm: Double? = null,
    val armCm: Double? = null,
    val hipCm: Double? = null,
    val note: String = "",
    val photoPath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "water_logs", indices = [Index("date")])
data class WaterLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val amountMl: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "activity_daily")
data class ActivityEntity(
    @PrimaryKey val date: String,
    val steps: Int = 0,
    val distanceKm: Double = 0.0,
    val activeMinutes: Int = 0,
    val caloriesBurned: Int = 0,
    val source: String = "none",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "products", indices = [Index("name")])
data class ProductEntity(
    @PrimaryKey val barcode: String,
    val name: String,
    val brand: String = "",
    val origin: String = "SAUDI",
    val category: String = "عام",
    val servingSize: Double = 100.0,
    val servingUnit: String = "غ",
    val caloriesPer100: Double,
    val proteinPer100: Double,
    val carbsPer100: Double,
    val fatPer100: Double,
    val fiberPer100: Double = 0.0,
    val sugarPer100: Double = 0.0,
    val sodiumPer100: Double = 0.0,
    val ingredients: String = "",
    val allergens: String = "",
    val isCustom: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages", indices = [Index("createdAt")])
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String,
    val agent: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "diet_plans")
data class DietPlanEntity(
    @PrimaryKey val id: Int = 1,
    val planJson: String,
    val generatedAt: Long = System.currentTimeMillis()
)

/** سجل الوجبات المحلّلة: صورة الوجبة وتاريخها وقيمها الغذائية ومكوّناتها (JSON) ليرجع إليها المستخدم لاحقاً. */
@Entity(tableName = "analyzed_meals", indices = [Index("createdAt")])
data class AnalyzedMealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long,
    val dateKey: String,
    val mealType: String,
    val dishName: String,
    val imagePath: String? = null,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val confidence: Double? = null,
    val sourceLabel: String = "",
    val itemsJson: String = "",
    val savedToDiary: Boolean = false
)
