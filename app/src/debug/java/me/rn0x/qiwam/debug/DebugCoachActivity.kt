package me.rn0x.qiwam.debug

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.text.method.ScrollingMovementMethod
import android.util.Log
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import me.rn0x.qiwam.QiwamApp
import me.rn0x.qiwam.ai.CoachReply
import me.rn0x.qiwam.ai.CoachSnapshot
import me.rn0x.qiwam.ai.CoachTextGenerator
import me.rn0x.qiwam.ai.SmartVlmAnalyzer
import me.rn0x.qiwam.ai.VlmBridge
import me.rn0x.qiwam.core.util.DateKeys
import me.rn0x.qiwam.data.preferences.ThemeMode
import me.rn0x.qiwam.domain.body.BodyAnalytics
import me.rn0x.qiwam.domain.nutrition.NutritionCalculator
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.screens.CoachScreen
import me.rn0x.qiwam.ui.theme.QiwamTheme
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/**
 * QA (بناء debug فقط) لاختبار المدرب الذكي بالكامل دون لمس محادثة المستخدم:
 *  - `am start -n me.rn0x.qiwam/.debug.DebugCoachActivity --es q "كم سعرة في كبسة؟" [--ez deep false]`
 *    يبني نفس لقطة بيانات المستخدم الحقيقية (للقراءة فقط) ويشغّل نفس GemmaCoach + Gemma 4 E2B ويكتب النتيجة في
 *    debug_coach_result.txt و logcat (QiwamDebugCoach) دون إضافة أي رسالة إلى قاعدة المحادثة.
 *  - `--ez ui true` يعرض CoachScreen الحقيقية للقطة شاشة.
 */
class DebugCoachActivity : ComponentActivity() {
    private val vm: QiwamViewModel by viewModels()
    private var tv: TextView? = null

    @Volatile private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        if (intent.getBooleanExtra("ui", false)) {
            setContent {
                QiwamTheme(ThemeMode.LIGHT) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        CoachScreen(vm, onBack = {}, onOpenSetup = {})
                    }
                }
            }
        } else {
            tv = TextView(this).apply {
                setPadding(36, 72, 36, 36)
                textSize = 15f
                setTextIsSelectable(true)
                movementMethod = ScrollingMovementMethod()
                text = "QIWAM debug coach…"
            }
            setContentView(tv)
        }
        runIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runIntent(intent)
    }

    private fun runIntent(intent: Intent) {
        val q = intent.getStringExtra("q") ?: return
        val deep = intent.getBooleanExtra("deep", true)
        if (busy) return
        busy = true
        Thread {
            try {
                val result = runQuestion(q, deep) { stage -> updateText("[$stage]\n" + (tv?.text?.toString()?.substringAfter('\n') ?: "")) }
                val out = File(getExternalFilesDir(null), "debug_coach_result.txt")
                out.writeText(result)
                updateText(result)
                Log.i("QiwamDebugCoach", result)
            } catch (t: Throwable) {
                val msg = "ERROR: ${t.javaClass.name}: ${t.message}\n${t.stackTraceToString().take(1500)}"
                updateText(msg)
                Log.e("QiwamDebugCoach", msg, t)
            } finally {
                busy = false
            }
        }.start()
    }

    private fun updateText(s: String) {
        runOnUiThread { tv?.text = s }
    }

    private fun waitReady(timeoutMs: Long = 12_000L) {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (vm.profile.value != null && vm.nutritionDb.value != null && vm.training.value.loaded) return
            Thread.sleep(150)
        }
    }

    private fun buildSnapshot(): CoachSnapshot? {
        val p = vm.profile.value ?: return null
        val key = DateKeys.today()
        val date = DateKeys.parse(key) ?: LocalDate.now()
        val allWorkouts = vm.workoutLogs.value
        val todayWorkouts = allWorkouts.filter { it.date == key }
        val bonus = NutritionCalculator.exerciseWaterBonus(todayWorkouts.sumOf { it.durationMin.coerceAtLeast(0) })
        val basePlan = NutritionCalculator.calculate(p)
        val plan = basePlan.copy(waterMl = basePlan.waterMl + bonus)
        val metrics = vm.bodyMetrics.value
        val g = vm.gamification.value
        val mealsAll = vm.meals.value
        val todayMeals = mealsAll.filter { it.date == key }
        val weekStart = date.minusDays(6).toString()
        return CoachSnapshot(
            profile = p, plan = plan, date = date, hour = LocalTime.now().hour,
            meals = todayMeals,
            waterMl = vm.waterLogs.value.filter { it.date == key }.sumOf { it.amountMl },
            activity = vm.activities.value.firstOrNull { it.date == key },
            latestBody = metrics.lastOrNull(),
            forecast = BodyAnalytics.forecast(metrics, p, plan),
            dietPlan = vm.dietPlan.value,
            exercises = vm.exercises.value,
            plans = vm.plans.value,
            foods = vm.nutritionDb.value?.foods.orEmpty(),
            streak = g?.streak ?: 0, points = g?.points ?: 0,
            todayWorkouts = todayWorkouts,
            training = vm.training.value,
            workoutHistory = allWorkouts,
            bodyHistory = metrics,
            recentMeals = mealsAll.filter { it.date >= weekStart && it.date != key },
            chatHistory = vm.chat.value.takeLast(6),
            recentAnalyzedTitles = vm.analyzedMeals.value.sortedByDescending { it.createdAt }.take(4)
                .map { "${it.dishName} (${it.calories.toInt()} سعرة)" }
        )
    }

    private fun runQuestion(q: String, deep: Boolean, onStage: (String) -> Unit): String {
        waitReady()
        val container = (application as QiwamApp).container
        val snapshot = buildSnapshot()
        val stages = ArrayList<String>()
        val sb = StringBuilder()
        sb.appendLine("version=${VlmBridge.version()}")
        sb.appendLine("bridgeAvailable=${VlmBridge.isAvailable()}")
        val ready = container.modelDownloadManager.readyForAnalysis()
        sb.appendLine("gemmaReady=${ready != null} llm=${ready?.modelFile?.length() ?: 0} mmproj=${ready?.mmprojFile?.length() ?: 0}")
        sb.appendLine("question=$q")
        sb.appendLine("deep=$deep")
        if (snapshot == null) {
            sb.appendLine("snapshot=null (profile not loaded)")
            return sb.toString()
        }
        sb.appendLine("userProfile=${snapshot.profile.name} goal=${snapshot.profile.goal.label} target=${snapshot.plan.targetCalories} meals=${snapshot.meals.size} water=${snapshot.waterMl} exercises=${snapshot.training.exercises.size} plans=${snapshot.plans.size}")
        val t0 = SystemClock.elapsedRealtime()
        val reply: CoachReply
        if (ready != null && VlmBridge.isAvailable()) {
            val threads = SmartVlmAnalyzer.preferredThreads()
            val generator = CoachTextGenerator { sys, user, maxTokens, temperature, topK ->
                Log.i("QiwamDebugCoach", "call gen sysChars=${sys.length} userChars=${user.length} maxTokens=$maxTokens temp=$temperature topK=$topK threads=$threads")
                VlmBridge.generateChat(
                    modelPath = ready.modelFile.absolutePath,
                    mmprojPath = ready.mmprojFile.absolutePath,
                    systemPrompt = sys,
                    userPrompt = user,
                    maxTokens = maxTokens,
                    threads = threads,
                    temperature = temperature,
                    topP = 0.9f,
                    topK = topK
                )
            }
            reply = container.gemmaCoach.reply(q, snapshot, generator, deepThinking = deep) { st ->
                stages += st
                onStage(st)
            }
        } else {
            reply = container.coachEngine.reply(q, snapshot)
        }
        val dt = SystemClock.elapsedRealtime() - t0
        sb.appendLine("source=${reply.source} agent=${reply.agent} elapsedMs=$dt replyLatencyMs=${reply.latencyMs}")
        sb.appendLine("stages=${stages.joinToString(" | ")}")
        sb.appendLine("suggestions=${reply.suggestions.joinToString(" | ")}")
        sb.appendLine("thinking=${reply.thinking.replace('\n', ' ')}")
        sb.appendLine("answerChars=${reply.text.length}")
        sb.appendLine("answerStart")
        sb.appendLine(reply.text)
        sb.appendLine("answerEnd")
        return sb.toString()
    }
}
