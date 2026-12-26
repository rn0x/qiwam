package me.rn0x.qiwam.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import me.rn0x.qiwam.domain.onboarding.SetupDraft
import me.rn0x.qiwam.domain.onboarding.SetupDraftCodec
import me.rn0x.qiwam.domain.onboarding.SetupStep

private val Context.qiwamDataStore: DataStore<Preferences> by preferencesDataStore(name = "qiwam_prefs")

enum class ThemeMode(val label: String) { SYSTEM("تلقائي"), LIGHT("نهاري"), DARK("ليلي") }

data class ReminderSettings(
    val masterEnabled: Boolean = true,
    val waterEnabled: Boolean = true,
    val waterStartMin: Int = 8 * 60,
    val waterEndMin: Int = 22 * 60,
    val waterIntervalHours: Int = 2,
    val mealsEnabled: Boolean = true,
    val breakfastMin: Int = 7 * 60 + 30,
    val lunchMin: Int = 13 * 60,
    val dinnerMin: Int = 19 * 60 + 30,
    val movementEnabled: Boolean = true,
    val movementMin: Int = 10 * 60 + 30,
    val workoutEnabled: Boolean = true,
    val workoutMin: Int = 17 * 60,
    val sleepEnabled: Boolean = true,
    val sleepMin: Int = 22 * 60 + 30,
    val adherenceEnabled: Boolean = true,
    val adherenceMin: Int = 20 * 60 + 30
)

data class AppSettings(
    val onboardingDone: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** عرض شاشة البداية (الشعار) عند تشغيل التطبيق — قابل للتحكم من الإعدادات. */
    val showSplash: Boolean = true,
    val stepsTrackingEnabled: Boolean = true,
    /** هدف الخطوات اليومي (قابل للتعديل من صفحة «تقدّمي»). */
    val stepGoal: Int = 8000,
    val reminders: ReminderSettings = ReminderSettings(),
    val setupCompleted: Boolean = false,
    val setupSkipped: Boolean = false,
    /** خطوة رحلة التهيئة المحفوظة (SetupStep) للاستئناف بعد إغلاق التطبيق. */
    val setupStep: Int = SetupStep.WELCOME,
    /** مسودة إدخال المستخدم أثناء التهيئة (تُحفظ تلقائياً). */
    val setupDraft: SetupDraft? = null,
    val selectedTier: String = "",
    val wifiOnlyDownloads: Boolean = true,
    val llmEnabled: Boolean = false,
    val lastSeedVersion: Int = 1
)

class PreferencesManager(context: Context) {

    private val appContext = context.applicationContext
    private val store = appContext.qiwamDataStore

    private object Keys {
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val themeMode = stringPreferencesKey("theme_mode")
        val showSplash = booleanPreferencesKey("show_splash")
        val stepsTracking = booleanPreferencesKey("steps_tracking_enabled")
        val stepGoal = intPreferencesKey("step_goal")
        val setupCompleted = booleanPreferencesKey("setup_completed")
        val setupSkipped = booleanPreferencesKey("setup_skipped")
        val setupStep = intPreferencesKey("setup_step")
        val setupDraft = stringPreferencesKey("setup_draft")
        val selectedTier = stringPreferencesKey("selected_tier")
        val wifiOnlyDownloads = booleanPreferencesKey("wifi_only_downloads")
        val llmEnabled = booleanPreferencesKey("llm_enabled")
        val lastSeedVersion = intPreferencesKey("seed_version")

        val master = booleanPreferencesKey("rem_master")
        val waterEnabled = booleanPreferencesKey("rem_water_enabled")
        val waterStart = intPreferencesKey("rem_water_start")
        val waterEnd = intPreferencesKey("rem_water_end")
        val waterInterval = intPreferencesKey("rem_water_interval")
        val mealsEnabled = booleanPreferencesKey("rem_meals_enabled")
        val breakfastTime = intPreferencesKey("rem_breakfast")
        val lunchTime = intPreferencesKey("rem_lunch")
        val dinnerTime = intPreferencesKey("rem_dinner")
        val movementEnabled = booleanPreferencesKey("rem_movement_enabled")
        val movementTime = intPreferencesKey("rem_movement")
        val workoutEnabled = booleanPreferencesKey("rem_workout_enabled")
        val workoutTime = intPreferencesKey("rem_workout")
        val sleepEnabled = booleanPreferencesKey("rem_sleep_enabled")
        val sleepTime = intPreferencesKey("rem_sleep")
        val adherenceEnabled = booleanPreferencesKey("rem_adherence_enabled")
        val adherenceTime = intPreferencesKey("rem_adherence")
    }

    val settings: Flow<AppSettings> = store.data.map { p ->
        val defaults = ReminderSettings()
        AppSettings(
            onboardingDone = p[Keys.onboardingDone] ?: false,
            themeMode = runCatching { ThemeMode.valueOf(p[Keys.themeMode] ?: ThemeMode.SYSTEM.name) }.getOrDefault(ThemeMode.SYSTEM),
            showSplash = p[Keys.showSplash] ?: true,
            stepsTrackingEnabled = p[Keys.stepsTracking] ?: true,
            stepGoal = p[Keys.stepGoal] ?: 8000,
            setupCompleted = p[Keys.setupCompleted] ?: false,
            setupSkipped = p[Keys.setupSkipped] ?: false,
            setupStep = SetupStep.coerce(p[Keys.setupStep] ?: SetupStep.WELCOME),
            setupDraft = SetupDraftCodec.decode(p[Keys.setupDraft]),
            selectedTier = p[Keys.selectedTier] ?: "",
            wifiOnlyDownloads = p[Keys.wifiOnlyDownloads] ?: true,
            llmEnabled = p[Keys.llmEnabled] ?: false,
            lastSeedVersion = p[Keys.lastSeedVersion] ?: 1,
            reminders = ReminderSettings(
                masterEnabled = p[Keys.master] ?: defaults.masterEnabled,
                waterEnabled = p[Keys.waterEnabled] ?: defaults.waterEnabled,
                waterStartMin = p[Keys.waterStart] ?: defaults.waterStartMin,
                waterEndMin = p[Keys.waterEnd] ?: defaults.waterEndMin,
                waterIntervalHours = p[Keys.waterInterval] ?: defaults.waterIntervalHours,
                mealsEnabled = p[Keys.mealsEnabled] ?: defaults.mealsEnabled,
                breakfastMin = p[Keys.breakfastTime] ?: defaults.breakfastMin,
                lunchMin = p[Keys.lunchTime] ?: defaults.lunchMin,
                dinnerMin = p[Keys.dinnerTime] ?: defaults.dinnerMin,
                movementEnabled = p[Keys.movementEnabled] ?: defaults.movementEnabled,
                movementMin = p[Keys.movementTime] ?: defaults.movementMin,
                workoutEnabled = p[Keys.workoutEnabled] ?: defaults.workoutEnabled,
                workoutMin = p[Keys.workoutTime] ?: defaults.workoutMin,
                sleepEnabled = p[Keys.sleepEnabled] ?: defaults.sleepEnabled,
                sleepMin = p[Keys.sleepTime] ?: defaults.sleepMin,
                adherenceEnabled = p[Keys.adherenceEnabled] ?: defaults.adherenceEnabled,
                adherenceMin = p[Keys.adherenceTime] ?: defaults.adherenceMin
            )
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setOnboardingDone(done: Boolean) {
        store.edit { it[Keys.onboardingDone] = done }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[Keys.themeMode] = mode.name }
    }

    suspend fun setShowSplash(enabled: Boolean) {
        store.edit { it[Keys.showSplash] = enabled }
    }

    suspend fun setStepsTrackingEnabled(enabled: Boolean) {
        store.edit { it[Keys.stepsTracking] = enabled }
    }

    suspend fun setStepGoal(goal: Int) {
        store.edit { it[Keys.stepGoal] = goal.coerceIn(1000, 50000) }
    }

    suspend fun setSetupCompleted(done: Boolean) {
        store.edit { it[Keys.setupCompleted] = done }
    }

    suspend fun setSetupSkipped(skipped: Boolean) {
        store.edit { it[Keys.setupSkipped] = skipped }
    }

    suspend fun setSetupStep(step: Int) {
        store.edit { it[Keys.setupStep] = SetupStep.coerce(step) }
    }

    suspend fun saveSetupDraft(draft: SetupDraft) {
        store.edit { it[Keys.setupDraft] = SetupDraftCodec.encode(draft) }
    }

    suspend fun clearSetupDraft() {
        store.edit { it.remove(Keys.setupDraft) }
    }

    /** إعادة ضبط رحلة التهيئة بالكامل (تُستخدم عند حذف كل البيانات). */
    suspend fun resetSetupProgress() {
        store.edit { p ->
            p[Keys.onboardingDone] = false
            p[Keys.setupCompleted] = false
            p[Keys.setupSkipped] = false
            p[Keys.setupStep] = SetupStep.WELCOME
            p.remove(Keys.setupDraft)
        }
    }

    suspend fun setSelectedTier(tier: String) {
        store.edit { it[Keys.selectedTier] = tier }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        store.edit { it[Keys.wifiOnlyDownloads] = enabled }
    }

    suspend fun setLlmEnabled(enabled: Boolean) {
        store.edit { it[Keys.llmEnabled] = enabled }
    }

    suspend fun updateReminders(transform: (ReminderSettings) -> ReminderSettings) {
        // نقرأ القيمة الحالية خارج edit لتجنّب إعادة الدخول على DataStore أثناء الكتابة
        val new = transform(settings.first().reminders)
        store.edit { p ->
            p[Keys.master] = new.masterEnabled
            p[Keys.waterEnabled] = new.waterEnabled
            p[Keys.waterStart] = new.waterStartMin
            p[Keys.waterEnd] = new.waterEndMin
            p[Keys.waterInterval] = new.waterIntervalHours
            p[Keys.mealsEnabled] = new.mealsEnabled
            p[Keys.breakfastTime] = new.breakfastMin
            p[Keys.lunchTime] = new.lunchMin
            p[Keys.dinnerTime] = new.dinnerMin
            p[Keys.movementEnabled] = new.movementEnabled
            p[Keys.movementTime] = new.movementMin
            p[Keys.workoutEnabled] = new.workoutEnabled
            p[Keys.workoutTime] = new.workoutMin
            p[Keys.sleepEnabled] = new.sleepEnabled
            p[Keys.sleepTime] = new.sleepMin
            p[Keys.adherenceEnabled] = new.adherenceEnabled
            p[Keys.adherenceTime] = new.adherenceMin
        }
    }

    suspend fun restore(settings: AppSettings) {
        store.edit { p ->
            p[Keys.onboardingDone] = settings.onboardingDone
            p[Keys.themeMode] = settings.themeMode.name
            p[Keys.showSplash] = settings.showSplash
            p[Keys.stepsTracking] = settings.stepsTrackingEnabled
            p[Keys.setupCompleted] = settings.setupCompleted
            p[Keys.setupSkipped] = settings.setupSkipped
            p[Keys.setupStep] = SetupStep.coerce(settings.setupStep)
            val draft = settings.setupDraft
            if (draft != null) p[Keys.setupDraft] = SetupDraftCodec.encode(draft) else p.remove(Keys.setupDraft)
            p[Keys.selectedTier] = settings.selectedTier
            p[Keys.wifiOnlyDownloads] = settings.wifiOnlyDownloads
            p[Keys.llmEnabled] = settings.llmEnabled
            p[Keys.master] = settings.reminders.masterEnabled
            p[Keys.waterEnabled] = settings.reminders.waterEnabled
            p[Keys.waterStart] = settings.reminders.waterStartMin
            p[Keys.waterEnd] = settings.reminders.waterEndMin
            p[Keys.waterInterval] = settings.reminders.waterIntervalHours
            p[Keys.mealsEnabled] = settings.reminders.mealsEnabled
            p[Keys.breakfastTime] = settings.reminders.breakfastMin
            p[Keys.lunchTime] = settings.reminders.lunchMin
            p[Keys.dinnerTime] = settings.reminders.dinnerMin
            p[Keys.movementEnabled] = settings.reminders.movementEnabled
            p[Keys.movementTime] = settings.reminders.movementMin
            p[Keys.workoutEnabled] = settings.reminders.workoutEnabled
            p[Keys.workoutTime] = settings.reminders.workoutMin
            p[Keys.sleepEnabled] = settings.reminders.sleepEnabled
            p[Keys.sleepTime] = settings.reminders.sleepMin
            p[Keys.adherenceEnabled] = settings.reminders.adherenceEnabled
            p[Keys.adherenceTime] = settings.reminders.adherenceMin
        }
    }
}
