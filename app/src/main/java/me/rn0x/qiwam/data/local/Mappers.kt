package me.rn0x.qiwam.data.local

import me.rn0x.qiwam.domain.model.ActivityLevel
import me.rn0x.qiwam.domain.model.AnalyzedMeal
import me.rn0x.qiwam.domain.model.AnalyzedMealItemsCodec
import me.rn0x.qiwam.domain.model.BodyMetric
import me.rn0x.qiwam.domain.model.ChatMessage
import me.rn0x.qiwam.domain.model.DailyActivity
import me.rn0x.qiwam.domain.model.Exercise
import me.rn0x.qiwam.domain.model.Food
import me.rn0x.qiwam.domain.model.Gender
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.MealEntry
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.domain.model.Pace
import me.rn0x.qiwam.domain.model.Product
import me.rn0x.qiwam.domain.model.ProductOrigin
import me.rn0x.qiwam.domain.model.UserProfile
import me.rn0x.qiwam.domain.model.WaterLog
import me.rn0x.qiwam.domain.model.WorkoutLog
import me.rn0x.qiwam.domain.model.WorkoutPlace
import me.rn0x.qiwam.domain.model.WorkoutPlan
import me.rn0x.qiwam.domain.model.WorkoutSet

private fun String.csv(): List<String> = split(",").map { it.trim() }.filter { it.isNotEmpty() }
private fun List<String>.csv(): String = filter { it.isNotBlank() }.distinct().joinToString(",")

private inline fun <reified T : Enum<T>> enumOr(name: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default

fun UserProfileEntity.toDomain() = UserProfile(
    name = name,
    gender = enumOr(gender, Gender.MALE),
    age = age,
    heightCm = heightCm,
    weightKg = weightKg,
    targetWeightKg = targetWeightKg,
    activityLevel = enumOr(activityLevel, ActivityLevel.LIGHT),
    goal = enumOr(goal, Goal.LOSE),
    pace = enumOr(pace, Pace.MODERATE),
    mealsPerDay = mealsPerDay.coerceIn(3, 5),
    favorites = favorites.csv().toSet(),
    workoutPlace = enumOr(workoutPlace, WorkoutPlace.BOTH)
)

fun UserProfile.toEntity() = UserProfileEntity(
    id = 1,
    name = name.trim().ifEmpty { "صديق قِوام" },
    gender = gender.name,
    age = age.coerceIn(12, 100),
    heightCm = heightCm,
    weightKg = weightKg,
    targetWeightKg = targetWeightKg,
    activityLevel = activityLevel.name,
    goal = goal.name,
    pace = pace.name,
    mealsPerDay = mealsPerDay.coerceIn(3, 5),
    favorites = favorites.toList().csv(),
    workoutPlace = workoutPlace.name,
    updatedAt = System.currentTimeMillis()
)

fun FoodEntity.toDomain() = Food(
    id = id, nameAr = nameAr, nameEn = nameEn, category = category,
    mealTypes = mealTypes.csv().mapNotNull { n -> MealType.entries.firstOrNull { it.name.equals(n, true) } }.toSet(),
    calories = calories, protein = protein, carbs = carbs, fat = fat, fiber = fiber,
    servingName = servingName, servingGrams = servingGrams, priceTier = priceTier,
    allergens = allergens.csv().map { it.lowercase() }.toSet(),
    healthTags = healthTags.csv().toSet(), isSaudi = isSaudi, isCustom = isCustom
)

fun Food.toEntity() = FoodEntity(
    id = id, nameAr = nameAr, nameEn = nameEn, category = category,
    mealTypes = mealTypes.joinToString(",") { it.name.lowercase() },
    calories = calories, protein = protein, carbs = carbs, fat = fat, fiber = fiber,
    servingName = servingName, servingGrams = servingGrams, priceTier = priceTier,
    allergens = allergens.joinToString(","), healthTags = healthTags.joinToString(","),
    isSaudi = isSaudi, isCustom = isCustom
)

fun MealEntryEntity.toDomain() = MealEntry(
    id = id, date = date, mealType = enumOr(mealType, MealType.SNACK), foodId = foodId, name = name,
    grams = grams, calories = calories, protein = protein, carbs = carbs, fat = fat,
    groupName = groupName, source = source, imagePath = imagePath, confidence = confidence, createdAt = createdAt
)

fun MealEntry.toEntity() = MealEntryEntity(
    id = id, date = date, mealType = mealType.name, foodId = foodId, name = name, grams = grams,
    calories = calories, protein = protein, carbs = carbs, fat = fat, groupName = groupName,
    source = source, imagePath = imagePath, confidence = confidence, createdAt = createdAt
)

fun ExerciseEntity.toDomain() = Exercise(
    id = id, nameAr = nameAr, muscleGroup = muscleGroup,
    place = enumOr(place, WorkoutPlace.BOTH), level = level, equipment = equipment,
    sets = sets, reps = reps, restSec = restSec, met = met,
    instructions = instructions.split("\n").filter { it.isNotBlank() }, tips = tips,
    youtubeQuery = youtubeQuery, illustrationKey = illustrationKey
)

fun WorkoutPlanEntity.toDomain(days: List<me.rn0x.qiwam.domain.model.PlanDay>) = WorkoutPlan(
    id = id, name = name, description = description, place = enumOr(place, WorkoutPlace.BOTH),
    level = level, goal = goal, daysPerWeek = daysPerWeek, durationMin = durationMin,
    caloriesEst = caloriesEst, days = days
)

fun WorkoutLogEntity.toDomain() = WorkoutLog(
    id = id, date = date, planId = planId, planName = planName, durationMin = durationMin,
    caloriesBurned = caloriesBurned, exercisesCount = exercisesCount, totalSets = totalSets, createdAt = createdAt
)

fun WorkoutSetEntity.toDomain() = WorkoutSet(
    id = id, logId = logId, exerciseId = exerciseId, exerciseName = exerciseName,
    setNumber = setNumber, weightKg = weightKg, reps = reps, completed = completed
)

fun BodyMetricEntity.toDomain() = BodyMetric(
    id = id, date = date, weightKg = weightKg, waistCm = waistCm, chestCm = chestCm,
    armCm = armCm, hipCm = hipCm, note = note, photoPath = photoPath, createdAt = createdAt
)

fun BodyMetric.toEntity() = BodyMetricEntity(
    id = id, date = date, weightKg = weightKg, waistCm = waistCm, chestCm = chestCm,
    armCm = armCm, hipCm = hipCm, note = note, photoPath = photoPath, createdAt = createdAt
)

fun WaterLogEntity.toDomain() = WaterLog(id = id, date = date, amountMl = amountMl, createdAt = createdAt)

fun ActivityEntity.toDomain() = DailyActivity(
    date = date, steps = steps, distanceKm = distanceKm, activeMinutes = activeMinutes,
    caloriesBurned = caloriesBurned, source = source
)

fun ProductEntity.toDomain() = Product(
    barcode = barcode, name = name, brand = brand, origin = enumOr(origin, ProductOrigin.SAUDI),
    category = category, servingSize = servingSize, servingUnit = servingUnit,
    caloriesPer100 = caloriesPer100, proteinPer100 = proteinPer100, carbsPer100 = carbsPer100,
    fatPer100 = fatPer100, fiberPer100 = fiberPer100, sugarPer100 = sugarPer100,
    sodiumPer100 = sodiumPer100, ingredients = ingredients,
    allergens = allergens.csv().map { it.lowercase() }.toSet(), isCustom = isCustom, createdAt = createdAt
)

fun Product.toEntity() = ProductEntity(
    barcode = barcode, name = name, brand = brand, origin = origin.name, category = category,
    servingSize = servingSize, servingUnit = servingUnit, caloriesPer100 = caloriesPer100,
    proteinPer100 = proteinPer100, carbsPer100 = carbsPer100, fatPer100 = fatPer100,
    fiberPer100 = fiberPer100, sugarPer100 = sugarPer100, sodiumPer100 = sodiumPer100,
    ingredients = ingredients, allergens = allergens.joinToString(","), isCustom = isCustom, createdAt = createdAt
)

fun ChatMessageEntity.toDomain() = ChatMessage(id = id, role = role, agent = agent, text = text, createdAt = createdAt)

fun AnalyzedMealEntity.toDomain() = AnalyzedMeal(
    id = id, createdAt = createdAt, dateKey = dateKey,
    mealType = enumOr(mealType, MealType.SNACK), dishName = dishName, imagePath = imagePath,
    calories = calories, protein = protein, carbs = carbs, fat = fat, confidence = confidence,
    sourceLabel = sourceLabel, items = AnalyzedMealItemsCodec.decode(itemsJson), savedToDiary = savedToDiary
)

fun AnalyzedMeal.toEntity() = AnalyzedMealEntity(
    id = id, createdAt = createdAt, dateKey = dateKey, mealType = mealType.name, dishName = dishName,
    imagePath = imagePath, calories = calories, protein = protein, carbs = carbs, fat = fat,
    confidence = confidence, sourceLabel = sourceLabel, itemsJson = AnalyzedMealItemsCodec.encode(items),
    savedToDiary = savedToDiary
)
