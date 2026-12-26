package me.rn0x.qiwam

import me.rn0x.qiwam.domain.model.ActivityLevel
import me.rn0x.qiwam.domain.model.Gender
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.Pace
import me.rn0x.qiwam.domain.model.WorkoutPlace
import me.rn0x.qiwam.domain.onboarding.SetupDraft
import me.rn0x.qiwam.domain.onboarding.SetupDraftCodec
import me.rn0x.qiwam.domain.onboarding.SetupFlow
import me.rn0x.qiwam.domain.onboarding.SetupStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * المرحلة 52: اختبارات منطق رحلة التهيئة (خطوات، تحقق، استئناف، إكمال إجباري).
 * خالصة JVM — لا أدوات أندرويد.
 */
class OnboardingFlowTest {

    // ===== الخطوات =====

    @Test fun `steps are six visible stages with stable numbering`() {
        assertEquals(0, SetupStep.WELCOME)
        assertEquals(1, SetupStep.PERMISSIONS)
        assertEquals(2, SetupStep.PROFILE)
        assertEquals(3, SetupStep.LIFESTYLE)
        assertEquals(4, SetupStep.MODELS)
        assertEquals(5, SetupStep.FINISH)
        assertEquals(6, SetupStep.DONE)
        assertEquals(6, SetupStep.COUNT)
        assertTrue((SetupStep.WELCOME..SetupStep.FINISH).all { SetupStep.coerce(it) == it })
    }

    @Test fun `step coercion clamps out of range values`() {
        assertEquals(SetupStep.WELCOME, SetupStep.coerce(-10))
        assertEquals(SetupStep.WELCOME, SetupStep.coerce(0))
        assertEquals(SetupStep.DONE, SetupStep.coerce(7))
        assertEquals(SetupStep.DONE, SetupStep.coerce(999))
    }

    @Test fun `visible steps each have a distinct Arabic title`() {
        val titles = (0 until SetupStep.COUNT).map { SetupStep.title(it) }
        assertEquals(6, titles.size)
        assertTrue(titles.all { it.isNotBlank() })
        assertEquals(titles.size, titles.toSet().size)
        assertEquals("الاستقبال", SetupStep.title(SetupStep.WELCOME))
        assertEquals("الصلاحيات", SetupStep.title(SetupStep.PERMISSIONS))
        assertEquals("تجهيز الذكاء", SetupStep.title(SetupStep.MODELS))
        assertTrue(SetupStep.title(99).isNotBlank())
    }

    // ===== تحقق المسودة =====

    @Test fun `blank name is rejected with clear message`() {
        assertEquals("أدخل اسمك أولاً", SetupDraft().validateBasics())
        assertEquals("أدخل اسمك أولاً", SetupDraft(name = "   ").validateBasics())
        assertNull(SetupDraft(name = "ريان").validateBasics())
    }

    @Test fun `age range is validated 12 to 90`() {
        assertTrue(SetupDraft(name = "ريان", age = "11").validateBasics()!!.contains("العمر"))
        assertTrue(SetupDraft(name = "ريان", age = "91").validateBasics()!!.contains("العمر"))
        assertTrue(SetupDraft(name = "ريان", age = "abc").validateBasics()!!.contains("العمر"))
        assertNull(SetupDraft(name = "ريان", age = "12").validateBasics())
        assertNull(SetupDraft(name = "ريان", age = "90").validateBasics())
    }

    @Test fun `height range is validated 120 to 230 cm`() {
        assertTrue(SetupDraft(name = "ريان", height = "119").validateBasics()!!.contains("الطول"))
        assertTrue(SetupDraft(name = "ريان", height = "231").validateBasics()!!.contains("الطول"))
        assertNull(SetupDraft(name = "ريان", height = "120").validateBasics())
        assertNull(SetupDraft(name = "ريان", height = "230").validateBasics())
    }

    @Test fun `current and target weights are validated 35 to 300 kg`() {
        assertTrue(SetupDraft(name = "ريان", weight = "34").validateBasics()!!.contains("الوزن الحالي"))
        assertTrue(SetupDraft(name = "ريان", weight = "301").validateBasics()!!.contains("الوزن الحالي"))
        assertTrue(SetupDraft(name = "ريان", targetWeight = "34").validateBasics()!!.contains("الوزن المستهدف"))
        assertTrue(SetupDraft(name = "ريان", targetWeight = "301").validateBasics()!!.contains("الوزن المستهدف"))
        assertNull(SetupDraft(name = "ريان", weight = "35", targetWeight = "300").validateBasics())
    }

    @Test fun `validateAll catches meals per day outside 3 to 5`() {
        assertEquals("عدد الوجبات يجب أن يكون بين 3 و5", SetupDraft(name = "ريان", mealsPerDay = 2).validateAll())
        assertEquals("عدد الوجبات يجب أن يكون بين 3 و5", SetupDraft(name = "ريان", mealsPerDay = 6).validateAll())
        assertNull(SetupDraft(name = "ريان", mealsPerDay = 3).validateAll())
        assertNull(SetupDraft(name = "ريان", mealsPerDay = 5).validateAll())
        // خطأ البيانات الأساسية يسبق خطأ الوجبات
        assertTrue(SetupDraft(name = "", mealsPerDay = 9).validateAll()!!.contains("اسمك"))
    }

    @Test fun `valid draft converts to profile with exact values`() {
        val draft = SetupDraft(
            name = "  ريان المالكي  ", gender = Gender.FEMALE, age = "32", height = "170",
            weight = "80", targetWeight = "70", activity = ActivityLevel.ACTIVE,
            goal = Goal.GAIN, pace = Pace.FAST, mealsPerDay = 5, workoutPlace = WorkoutPlace.GYM
        )
        val p = draft.toProfileOrNull()
        assertNotNull(p)
        assertEquals("ريان المالكي", p!!.name)
        assertEquals(Gender.FEMALE, p.gender)
        assertEquals(32, p.age)
        assertEquals(170.0, p.heightCm, 0.0)
        assertEquals(80.0, p.weightKg, 0.0)
        assertEquals(70.0, p.targetWeightKg, 0.0)
        assertEquals(ActivityLevel.ACTIVE, p.activityLevel)
        assertEquals(Goal.GAIN, p.goal)
        assertEquals(Pace.FAST, p.pace)
        assertEquals(5, p.mealsPerDay)
        assertEquals(WorkoutPlace.GYM, p.workoutPlace)
    }

    @Test fun `invalid draft never produces a profile`() {
        assertNull(SetupDraft(name = "").toProfileOrNull())
        assertNull(SetupDraft(name = "ريان", mealsPerDay = 9).toProfileOrNull())
        assertNull(SetupDraft(name = "ريان", weight = "oops").toProfileOrNull())
    }

    @Test fun `draft round-trips from profile without trailing decimals`() {
        val p = SetupDraft(name = "ريان").toProfileOrNull()!!
        val back = SetupDraft.fromProfile(p)
        assertEquals("ريان", back.name)
        assertEquals("175", back.height)
        assertEquals("85", back.weight)
        assertEquals("75", back.targetWeight)
        assertEquals("28", back.age)
        assertEquals(back, SetupDraftCodec.decode(SetupDraftCodec.encode(back)))
    }

    @Test fun `bmi computed for positive numbers only`() {
        val bmi = SetupDraft(name = "ريان", weight = "85", height = "175").bmiOrNull()!!
        assertEquals(27.75, bmi, 0.02)
        assertNull(SetupDraft(weight = "0", height = "175").bmiOrNull())
        assertNull(SetupDraft(weight = "85", height = "0").bmiOrNull())
        assertNull(SetupDraft(weight = "abc", height = "175").bmiOrNull())
    }

    // ===== ترميز المسودة =====

    @Test fun `draft codec round-trips every field`() {
        val draft = SetupDraft(
            name = "سارة", gender = Gender.FEMALE, age = "41", height = "162",
            weight = "63.5", targetWeight = "58", activity = ActivityLevel.MODERATE,
            goal = Goal.MAINTAIN, pace = Pace.GENTLE, mealsPerDay = 3, workoutPlace = WorkoutPlace.HOME
        )
        assertEquals(draft, SetupDraftCodec.decode(SetupDraftCodec.encode(draft)))
    }

    @Test fun `draft codec tolerates null blank and corrupt values`() {
        assertNull(SetupDraftCodec.decode(null))
        assertNull(SetupDraftCodec.decode(""))
        assertNull(SetupDraftCodec.decode("not-json"))
        assertNull(SetupDraftCodec.decode("[1,2,3]"))
        val decoded = SetupDraftCodec.decode(
            """{"name":"${"ا".repeat(60)}","gender":"UNKNOWN","goal":"NOPE","pace":"X","activity":"Y","workoutPlace":"Z","age":"abc","height":"","weight":"-","targetWeight":"9999","mealsPerDay":99}"""
        )
        assertNotNull(decoded)
        assertEquals(40, decoded!!.name.length)
        assertEquals(Gender.MALE, decoded.gender)
        assertEquals(Goal.LOSE, decoded.goal)
        assertEquals(Pace.MODERATE, decoded.pace)
        assertEquals(ActivityLevel.LIGHT, decoded.activity)
        assertEquals(WorkoutPlace.BOTH, decoded.workoutPlace)
        assertEquals("28", decoded.age)
        assertEquals("175", decoded.height)
        assertEquals("85", decoded.weight)
        assertEquals("9999", decoded.targetWeight)
        assertEquals(5, decoded.mealsPerDay)
        assertEquals(SetupDraft(), SetupDraftCodec.decode("{}"))
    }

    // ===== منطق الاستئناف =====

    @Test fun `needs onboarding until both profile and setup are complete`() {
        assertTrue(SetupFlow.needsOnboarding(onboardingDone = false, setupCompleted = false))
        assertTrue(SetupFlow.needsOnboarding(onboardingDone = true, setupCompleted = false))
        assertTrue(SetupFlow.needsOnboarding(onboardingDone = false, setupCompleted = true))
        assertFalse(SetupFlow.needsOnboarding(onboardingDone = true, setupCompleted = true))
    }

    @Test fun `fresh install starts at welcome`() {
        assertEquals(
            SetupStep.WELCOME,
            SetupFlow.resolveStartStep(0, onboardingDone = false, setupCompleted = false, modelsReady = false, hasDraftProfile = false)
        )
    }

    @Test fun `saved step is resumed exactly while profile is not done`() {
        for (step in 0..SetupStep.LIFESTYLE) {
            assertEquals(
                step,
                SetupFlow.resolveStartStep(step, onboardingDone = false, setupCompleted = false, modelsReady = false, hasDraftProfile = false)
            )
        }
        assertEquals(
            SetupStep.LIFESTYLE,
            SetupFlow.resolveStartStep(SetupStep.LIFESTYLE, onboardingDone = false, setupCompleted = false, modelsReady = false, hasDraftProfile = true)
        )
    }

    @Test fun `profile done resumes at models or finish depending on readiness`() {
        assertEquals(
            SetupStep.MODELS,
            SetupFlow.resolveStartStep(SetupStep.MODELS, onboardingDone = true, setupCompleted = false, modelsReady = false, hasDraftProfile = true)
        )
        assertEquals(
            SetupStep.FINISH,
            SetupFlow.resolveStartStep(SetupStep.MODELS, onboardingDone = true, setupCompleted = false, modelsReady = true, hasDraftProfile = true)
        )
        assertEquals(
            SetupStep.MODELS,
            SetupFlow.resolveStartStep(SetupStep.FINISH, onboardingDone = true, setupCompleted = false, modelsReady = false, hasDraftProfile = true)
        )
        assertEquals(
            SetupStep.FINISH,
            SetupFlow.resolveStartStep(SetupStep.FINISH, onboardingDone = true, setupCompleted = false, modelsReady = true, hasDraftProfile = true)
        )
        // حتى لو كانت الخطوة المحفوظة قديمة أو تالفة مع اكتمال الملف الشخصي: نعود لخطوة النماذج
        assertEquals(
            SetupStep.MODELS,
            SetupFlow.resolveStartStep(SetupStep.WELCOME, onboardingDone = true, setupCompleted = false, modelsReady = false, hasDraftProfile = true)
        )
        assertEquals(
            SetupStep.MODELS,
            SetupFlow.resolveStartStep(999, onboardingDone = true, setupCompleted = false, modelsReady = false, hasDraftProfile = false)
        )
    }

    @Test fun `completed install returns null so main app opens directly`() {
        assertNull(
            SetupFlow.resolveStartStep(SetupStep.FINISH, onboardingDone = true, setupCompleted = true, modelsReady = true, hasDraftProfile = true)
        )
        assertNull(
            SetupFlow.resolveStartStep(0, onboardingDone = true, setupCompleted = true, modelsReady = false, hasDraftProfile = false)
        )
    }

    @Test fun `corrupt progress never skips profile step`() {
        assertEquals(
            SetupStep.PROFILE,
            SetupFlow.resolveStartStep(SetupStep.MODELS, onboardingDone = false, setupCompleted = false, modelsReady = true, hasDraftProfile = false)
        )
        assertEquals(
            SetupStep.PROFILE,
            SetupFlow.resolveStartStep(999, onboardingDone = false, setupCompleted = false, modelsReady = true, hasDraftProfile = false)
        )
        assertEquals(
            SetupStep.LIFESTYLE,
            SetupFlow.resolveStartStep(SetupStep.FINISH, onboardingDone = false, setupCompleted = false, modelsReady = true, hasDraftProfile = true)
        )
    }

    // ===== اكتمال النماذج والإنهاء =====

    @Test fun `required models include whisper and gemma when supported`() {
        assertTrue(SetupFlow.requiredModelsReady(gemmaSupported = true, gemmaFilesReady = true, whisperReady = true))
        assertFalse(SetupFlow.requiredModelsReady(gemmaSupported = true, gemmaFilesReady = true, whisperReady = false))
        assertFalse(SetupFlow.requiredModelsReady(gemmaSupported = true, gemmaFilesReady = false, whisperReady = true))
        assertFalse(SetupFlow.requiredModelsReady(gemmaSupported = true, gemmaFilesReady = false, whisperReady = false))
        assertTrue(SetupFlow.requiredModelsReady(gemmaSupported = false, gemmaFilesReady = false, whisperReady = true))
        assertFalse(SetupFlow.requiredModelsReady(gemmaSupported = false, gemmaFilesReady = false, whisperReady = false))
    }

    @Test fun `finishing requires both a profile and ready models`() {
        assertTrue(SetupFlow.canFinish(hasProfile = true, modelsReady = true))
        assertFalse(SetupFlow.canFinish(hasProfile = false, modelsReady = true))
        assertFalse(SetupFlow.canFinish(hasProfile = true, modelsReady = false))
        assertFalse(SetupFlow.canFinish(hasProfile = false, modelsReady = false))
    }
}
