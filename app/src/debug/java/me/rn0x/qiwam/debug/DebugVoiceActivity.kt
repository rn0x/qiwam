package me.rn0x.qiwam.debug

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import me.rn0x.qiwam.QiwamApp
import me.rn0x.qiwam.ai.SpeechModelManager
import me.rn0x.qiwam.ai.WhisperBridge
import me.rn0x.qiwam.domain.ai.MealTextParser
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.roundToInt

/**
 * QA (بناء debug فقط) — التحقق الفعلي من تحويل الصوت العربي إلى نص محلياً (whisper.cpp) ثم تحليل الوصف:
 *   am start -n me.rn0x.qiwam/.debug.DebugVoiceActivity [--es asset voice_test_ar.wav] [--es out voice_test_result.txt]
 * يقرأ ملف WAV من debug assets (16kHz أحادي)، يشغّل الجسر الأصلي على النموذج المنزَّل، يمرّر الناتج على MealTextParser
 * ويكتب التقرير في filesDir/<out> + logcat (QiwamDebugVoice). لا يلمس أي بيانات مستخدم.
 */
class DebugVoiceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val assetName = intent.getStringExtra("asset") ?: "voice_test_ar.wav"
        val outName = intent.getStringExtra("out") ?: "voice_test_result.txt"
        val lang = intent.getStringExtra("lang") ?: "ar"
        val app = application as QiwamApp
        CoroutineScope(Dispatchers.IO).launch {
            val sb = StringBuilder()
            try {
                val t0 = System.currentTimeMillis()
                val container = app.container
                val modelDir = File(getExternalFilesDir(null) ?: filesDir, "smart_models/whisper")
                val model = File(modelDir, SpeechModelManager.FILE_NAME)
                sb.appendLine("model=${model.absolutePath}")
                sb.appendLine("modelExists=${model.exists()} size=${model.length()}")
                sb.appendLine("whisperAvailable=${WhisperBridge.isAvailable()} version=${WhisperBridge.version()} dotprod=${WhisperBridge.hasDotProdFp16} lib=${WhisperBridge.loadedLibrary()} threads=${WhisperBridge.defaultThreads()}")
                val bytes = assets.open(assetName).use { it.readBytes() }
                val pcm = me.rn0x.qiwam.ai.WavPcm.decodeWav16kMono(bytes)
                sb.appendLine("asset=$assetName wavBytes=${bytes.size} samples=${pcm.size} seconds=${String.format(Locale.US, "%.2f", pcm.size / 16000.0)}")
                val session = WhisperBridge.open(model.absolutePath)
                sb.appendLine("sessionOpen=${session != null}")
                var transcript: String? = null
                if (session != null) {
                    val t1 = System.currentTimeMillis()
                    val threads = intent.getIntExtra("threads", 0).takeIf { it > 0 } ?: WhisperBridge.defaultThreads()
                    val text = session.transcribe(pcm, language = lang, threads = threads)
                    val ms = System.currentTimeMillis() - t1
                    session.close()
                    sb.appendLine("transcribeMs=$ms")
                    sb.appendLine("transcript=${text.orEmpty()}")
                    transcript = text
                    val db = container.nutritionDb
                    val parsed = MealTextParser.parse(db, text.orEmpty())
                    sb.appendLine("parsedItems=${parsed.items.size} unmatched=${parsed.unmatched} totalKcal=${String.format(Locale.US, "%.1f", parsed.totalKcal)}")
                    for (it in parsed.items) {
                        sb.appendLine(
                            " - ${it.food.id} | ${it.food.displayAr} | ${String.format(Locale.US, "%.1f", it.grams)}g | " +
                                "${String.format(Locale.US, "%.1f", it.kcal)} kcal | P=${String.format(Locale.US, "%.1f", it.protein)} " +
                                "C=${String.format(Locale.US, "%.1f", it.carbs)} F=${String.format(Locale.US, "%.1f", it.fat)}"
                        )
                    }
                }
                // اختبار الفهم الأدق بـ Gemma (Phase 44) عند تمرير --ez gemma true أو نص صريح --es gemmatext
                val gemmaText = intent.getStringExtra("gemmatext")
                    ?: (if (intent.getBooleanExtra("gemma", false)) transcript else null)
                if (!gemmaText.isNullOrBlank()) {
                    val mgr = container.modelDownloadManager
                    mgr.refresh()
                    val ready = mgr.readyForAnalysis()
                    sb.appendLine("gemmaText=$gemmaText")
                    sb.appendLine("gemmaVlmAvailable=${me.rn0x.qiwam.ai.VlmBridge.isAvailable()} gemmaReady=${ready != null}")
                    if (ready != null && me.rn0x.qiwam.ai.VlmBridge.isAvailable()) {
                        val tg = System.currentTimeMillis()
                        val suggestion = container.gemmaMealTextAdvisor.suggest(ready, gemmaText)
                        val gms = System.currentTimeMillis() - tg
                        sb.appendLine("gemmaMs=$gms suggested=${suggestion.items.size} raw=${suggestion.raw.replace('\n', ' ').take(500)}")
                        val db2 = container.nutritionDb
                        var kcal = 0.0
                        val lines = ArrayList<String>()
                        for (s in suggestion.items) {
                            val vs = if (s.value % 1.0 == 0.0) s.value.toInt().toString() else s.value.toString()
                            val one = MealTextParser.parse(db2, "${s.name} $vs ${s.unit}")
                            val it = one.items.firstOrNull()
                            if (it != null) {
                                kcal += it.kcal
                                lines.add("${it.food.id} | ${it.food.displayAr} | ${String.format(Locale.US, "%.1f", it.grams)}g | ${String.format(Locale.US, "%.1f", it.kcal)} kcal")
                            } else lines.add("UNMATCHED: ${s.name}")
                        }
                        sb.appendLine("gemmaVerified=${lines.count { !it.startsWith("UNMATCHED") }} of ${suggestion.items.size} kcal=${String.format(Locale.US, "%.1f", kcal)}")
                        lines.forEach { sb.appendLine("  * $it") }
                    }
                }
                sb.appendLine("totalMs=${System.currentTimeMillis() - t0}")
            } catch (t: Throwable) {
                sb.appendLine("ERROR: ${t.stackTraceToString().take(1800)}")
            }
            runCatching { File(filesDir, outName).writeText(sb.toString()) }
            Log.i(TAG, sb.toString())
            finish()
        }
    }

    companion object {
        private const val TAG = "QiwamDebugVoice"
    }
}
