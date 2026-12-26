package me.rn0x.qiwam.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        FoodEntity::class,
        MealEntryEntity::class,
        ExerciseEntity::class,
        WorkoutPlanEntity::class,
        WorkoutLogEntity::class,
        WorkoutSetEntity::class,
        BodyMetricEntity::class,
        WaterLogEntity::class,
        ActivityEntity::class,
        ProductEntity::class,
        ChatMessageEntity::class,
        DietPlanEntity::class,
        AnalyzedMealEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class QiwamDatabase : RoomDatabase() {
    abstract fun qiwamDao(): QiwamDao

    companion object {
        /**
         * ترقية 1→2: حذف أعمدة الميزانية والحساسيات والحالات الصحية من جدول الملف الشخصي
         * مع الحفاظ على كل بيانات المستخدم الأخرى (الاسم، القياسات، الهدف، المفضلات...).
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `profile_new` (" +
                        "`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `gender` TEXT NOT NULL, " +
                        "`age` INTEGER NOT NULL, `heightCm` REAL NOT NULL, `weightKg` REAL NOT NULL, " +
                        "`targetWeightKg` REAL NOT NULL, `activityLevel` TEXT NOT NULL, `goal` TEXT NOT NULL, " +
                        "`pace` TEXT NOT NULL, `mealsPerDay` INTEGER NOT NULL, `favorites` TEXT NOT NULL, " +
                        "`workoutPlace` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "INSERT INTO `profile_new` (`id`, `name`, `gender`, `age`, `heightCm`, `weightKg`, " +
                        "`targetWeightKg`, `activityLevel`, `goal`, `pace`, `mealsPerDay`, `favorites`, " +
                        "`workoutPlace`, `createdAt`, `updatedAt`) " +
                        "SELECT `id`, `name`, `gender`, `age`, `heightCm`, `weightKg`, " +
                        "`targetWeightKg`, `activityLevel`, `goal`, `pace`, `mealsPerDay`, `favorites`, " +
                        "`workoutPlace`, `createdAt`, `updatedAt` FROM `profile`"
                )
                db.execSQL("DROP TABLE `profile`")
                db.execSQL("ALTER TABLE `profile_new` RENAME TO `profile`")
            }
        }

        /**
         * ترقية 2→3: إنشاء جدول «سجل الوجبات المحلّلة» (analyzed_meals) مع فهرسه الزمني
         * دون المساس بأي جدول أو بيانات موجودة.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `analyzed_meals` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "`dateKey` TEXT NOT NULL, `mealType` TEXT NOT NULL, `dishName` TEXT NOT NULL, " +
                        "`imagePath` TEXT, `calories` REAL NOT NULL, `protein` REAL NOT NULL, " +
                        "`carbs` REAL NOT NULL, `fat` REAL NOT NULL, `confidence` REAL, " +
                        "`sourceLabel` TEXT NOT NULL, `itemsJson` TEXT NOT NULL, `savedToDiary` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_analyzed_meals_createdAt` ON `analyzed_meals` (`createdAt`)")
            }
        }

        fun build(context: Context): QiwamDatabase =
            Room.databaseBuilder(context.applicationContext, QiwamDatabase::class.java, "qiwam.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .fallbackToDestructiveMigration(false)
                .build()
    }
}
