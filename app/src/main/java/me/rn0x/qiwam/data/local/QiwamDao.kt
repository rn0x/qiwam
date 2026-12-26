package me.rn0x.qiwam.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface QiwamDao {

    // ===== الملف الشخصي =====
    @Query("SELECT * FROM profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun getProfile(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("DELETE FROM profile")
    suspend fun clearProfile()

    // ===== الأطعمة =====
    @Query("SELECT * FROM foods ORDER BY isCustom DESC, nameAr ASC")
    fun observeFoods(): Flow<List<FoodEntity>>

    @Query("SELECT * FROM foods ORDER BY nameAr ASC")
    suspend fun getAllFoods(): List<FoodEntity>

    @Query("SELECT COUNT(*) FROM foods WHERE isCustom = 1")
    suspend fun countCustomFoods(): Int

    @Query("DELETE FROM foods WHERE isCustom = 0")
    suspend fun deleteBuiltInFoods()

    @Query("SELECT * FROM foods WHERE id = :id LIMIT 1")
    suspend fun getFood(id: String): FoodEntity?

    @Query("SELECT COUNT(*) FROM foods")
    suspend fun countFoods(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoods(foods: List<FoodEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFood(food: FoodEntity)

    @Query("DELETE FROM foods WHERE id = :id AND isCustom = 1")
    suspend fun deleteCustomFood(id: String)

    @Query("DELETE FROM foods")
    suspend fun clearFoods()

    // ===== التمارين =====
    @Query("SELECT * FROM exercises ORDER BY muscleGroup, level, nameAr")
    fun observeExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises ORDER BY nameAr")
    suspend fun getAllExercises(): List<ExerciseEntity>

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun countExercises(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(exercises: List<ExerciseEntity>)

    @Query("DELETE FROM exercises")
    suspend fun clearExercises()

    // ===== خطط التدريب =====
    @Query("SELECT * FROM workout_plans")
    fun observePlans(): Flow<List<WorkoutPlanEntity>>

    @Query("SELECT * FROM workout_plans")
    suspend fun getAllPlans(): List<WorkoutPlanEntity>

    @Query("SELECT COUNT(*) FROM workout_plans")
    suspend fun countPlans(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlans(plans: List<WorkoutPlanEntity>)

    @Query("DELETE FROM workout_plans")
    suspend fun clearPlans()

    // ===== المنتجات =====
    @Query("SELECT * FROM products ORDER BY CASE origin WHEN 'SAUDI' THEN 0 WHEN 'ARAB' THEN 1 ELSE 2 END, name")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products")
    suspend fun getAllProducts(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE barcode = :barcode LIMIT 1")
    suspend fun getProduct(barcode: String): ProductEntity?

    @Query("SELECT COUNT(*) FROM products")
    suspend fun countProducts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(products: List<ProductEntity>)

    @Query("DELETE FROM products WHERE barcode = :barcode AND isCustom = 1")
    suspend fun deleteCustomProduct(barcode: String)

    @Query("DELETE FROM products")
    suspend fun clearProducts()

    @Query("DELETE FROM foods WHERE isCustom = 1")
    suspend fun clearCustomFoods()

    @Query("DELETE FROM products WHERE isCustom = 0")
    suspend fun deleteBuiltInProducts()

    @Query("DELETE FROM products WHERE isCustom = 1")
    suspend fun clearCustomProducts()

    // ===== الوجبات =====
    @Query("SELECT * FROM meal_entries WHERE date = :date ORDER BY createdAt ASC")
    fun observeMealsByDate(date: String): Flow<List<MealEntryEntity>>

    @Query("SELECT * FROM meal_entries WHERE date = :date ORDER BY createdAt ASC")
    suspend fun getMealsByDate(date: String): List<MealEntryEntity>

    @Query("SELECT * FROM meal_entries ORDER BY date DESC, createdAt DESC")
    fun observeAllMeals(): Flow<List<MealEntryEntity>>

    @Query("SELECT * FROM meal_entries ORDER BY date DESC, createdAt DESC")
    suspend fun getAllMeals(): List<MealEntryEntity>

    @Query("SELECT * FROM meal_entries WHERE date BETWEEN :start AND :end ORDER BY date ASC, createdAt ASC")
    fun observeMealsInRange(start: String, end: String): Flow<List<MealEntryEntity>>

    @Query("SELECT * FROM meal_entries WHERE date BETWEEN :start AND :end ORDER BY date ASC, createdAt ASC")
    suspend fun getMealsInRange(start: String, end: String): List<MealEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeal(entry: MealEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeals(entries: List<MealEntryEntity>)

    @Query("SELECT * FROM meal_entries WHERE id = :id LIMIT 1")
    suspend fun getMeal(id: Long): MealEntryEntity?

    @Update
    suspend fun updateMeal(entry: MealEntryEntity)

    @Query("DELETE FROM meal_entries WHERE id = :id")
    suspend fun deleteMeal(id: Long)

    @Query("DELETE FROM meal_entries WHERE groupName = :groupName AND date = :date AND mealType = :mealType")
    suspend fun deleteMealGroup(groupName: String, date: String, mealType: String)

    /** حذف كل عناصر وجبة (فطور/غداء/عشاء/خفيفة) في يوم معيّن دفعة واحدة. */
    @Query("DELETE FROM meal_entries WHERE date = :date AND mealType = :mealType")
    suspend fun deleteMealsByDateAndType(date: String, mealType: String): Int

    @Query("DELETE FROM meal_entries")
    suspend fun clearMeals()

    // ===== الماء =====
    @Query("SELECT * FROM water_logs WHERE date = :date ORDER BY createdAt ASC")
    fun observeWaterByDate(date: String): Flow<List<WaterLogEntity>>

    @Query("SELECT * FROM water_logs WHERE date = :date ORDER BY createdAt ASC")
    suspend fun getWaterByDate(date: String): List<WaterLogEntity>

    @Query("SELECT * FROM water_logs ORDER BY date DESC, createdAt DESC")
    fun observeAllWater(): Flow<List<WaterLogEntity>>

    @Query("SELECT * FROM water_logs ORDER BY date ASC, createdAt ASC")
    suspend fun getAllWater(): List<WaterLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWater(log: WaterLogEntity): Long

    @Query("DELETE FROM water_logs WHERE id = :id")
    suspend fun deleteWater(id: Long)

    @Query("DELETE FROM water_logs")
    suspend fun clearWater()

    // ===== النشاط =====
    @Query("SELECT * FROM activity_daily WHERE date = :date LIMIT 1")
    fun observeActivity(date: String): Flow<ActivityEntity?>

    @Query("SELECT * FROM activity_daily WHERE date = :date LIMIT 1")
    suspend fun getActivity(date: String): ActivityEntity?

    @Query("SELECT * FROM activity_daily ORDER BY date ASC")
    fun observeActivities(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activity_daily ORDER BY date ASC")
    suspend fun getAllActivities(): List<ActivityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivity(activity: ActivityEntity)

    @Query("DELETE FROM activity_daily")
    suspend fun clearActivities()

    // ===== قياسات الجسم =====
    @Query("SELECT * FROM body_metrics ORDER BY date ASC, createdAt ASC")
    fun observeBodyMetrics(): Flow<List<BodyMetricEntity>>

    @Query("SELECT * FROM body_metrics ORDER BY date ASC, createdAt ASC")
    suspend fun getAllBodyMetrics(): List<BodyMetricEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBodyMetric(metric: BodyMetricEntity): Long

    @Query("DELETE FROM body_metrics WHERE id = :id")
    suspend fun deleteBodyMetric(id: Long)

    @Query("DELETE FROM body_metrics")
    suspend fun clearBodyMetrics()

    // ===== سجل التمارين =====
    @Query("SELECT * FROM workout_logs ORDER BY createdAt DESC")
    fun observeWorkoutLogs(): Flow<List<WorkoutLogEntity>>

    @Query("SELECT * FROM workout_logs ORDER BY createdAt DESC")
    suspend fun getAllWorkoutLogs(): List<WorkoutLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkoutLog(log: WorkoutLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkoutSets(sets: List<WorkoutSetEntity>)

    @Query("SELECT * FROM workout_sets ORDER BY logId DESC, exerciseId, setNumber")
    fun observeAllWorkoutSets(): Flow<List<WorkoutSetEntity>>

    @Query("SELECT * FROM workout_sets")
    suspend fun getAllWorkoutSets(): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_sets WHERE logId = :logId ORDER BY exerciseId, setNumber")
    suspend fun getWorkoutSets(logId: Long): List<WorkoutSetEntity>

    @Query("DELETE FROM workout_sets")
    suspend fun clearWorkoutSets()

    @Query("DELETE FROM workout_logs")
    suspend fun clearWorkoutLogs()

    // ===== المحادثة =====
    @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC, id ASC")
    fun observeChat(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC, id ASC")
    suspend fun getAllChat(): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChat(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearChat()

    // ===== الخطة الغذائية =====
    @Query("SELECT * FROM diet_plans WHERE id = 1 LIMIT 1")
    fun observeDietPlan(): Flow<DietPlanEntity?>

    @Query("SELECT * FROM diet_plans WHERE id = 1 LIMIT 1")
    suspend fun getDietPlan(): DietPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDietPlan(plan: DietPlanEntity)

    @Query("DELETE FROM diet_plans")
    suspend fun clearDietPlan()

    // ===== سجل الوجبات المحلّلة =====
    @Query("SELECT * FROM analyzed_meals ORDER BY createdAt DESC")
    fun observeAnalyzedMeals(): Flow<List<AnalyzedMealEntity>>

    @Query("SELECT * FROM analyzed_meals ORDER BY createdAt DESC")
    suspend fun getAllAnalyzedMeals(): List<AnalyzedMealEntity>

    @Query("SELECT * FROM analyzed_meals WHERE id = :id LIMIT 1")
    suspend fun getAnalyzedMeal(id: Long): AnalyzedMealEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnalyzedMeal(meal: AnalyzedMealEntity): Long

    @Update
    suspend fun updateAnalyzedMeal(meal: AnalyzedMealEntity)

    @Query("DELETE FROM analyzed_meals WHERE id = :id")
    suspend fun deleteAnalyzedMeal(id: Long)

    @Query("DELETE FROM analyzed_meals")
    suspend fun clearAnalyzedMeals()
}
