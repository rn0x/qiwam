package me.rn0x.qiwam.debug

import android.content.Context
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import me.rn0x.qiwam.ai.AnalyzeOptions
import me.rn0x.qiwam.ai.MealAnalysisEngine
import me.rn0x.qiwam.ai.ModelDownloadManager
import me.rn0x.qiwam.ai.ModelManifest
import me.rn0x.qiwam.ai.VlmBridge
import me.rn0x.qiwam.ai.VlmModelCatalog
import me.rn0x.qiwam.core.AppContainer
import me.rn0x.qiwam.data.preferences.PreferencesManager
import java.io.File

/** منطق QA المشترك (بناء debug فقط) — يختبر المحرك الجديد L0–L5 ويكتب النتيجة في debug_vlm_result.txt وlogcat. */
internal object DebugVlmRunner {
    @Volatile var lastLog: String = ""

    fun run(
        appContext: Context, img: String, mode: String, fakeExtra: Boolean, repeat: Int = 1,
        tierKey: String = "light", weightG: Double? = null,
        threads: Int = 0, imgTokens: Int = 0, onDone: (String) -> Unit = {}
    ) {
        val out = File(appContext.getExternalFilesDir(null), "debug_vlm_result.txt")
        val sb = StringBuilder()
        try {
            val spec = VlmModelCatalog.GEMMA4
            sb.appendLine("start image=$img mode=$mode model=gemma4 family=${spec.familyAr}")
            sb.appendLine("bridgeAvailable=${VlmBridge.isAvailable()} version=${VlmBridge.version()}")
            val root = File(appContext.getExternalFilesDir(null), "smart_models")
            val manifest = ModelManifest.load(appContext)
            val llmSpec = manifest.byKind("vlm_llm")
            val mmSpec = manifest.byKind("vlm_mmproj")
            val llm = llmSpec?.let { ModelManifest.targetFile(root, it) }
            val mm = mmSpec?.let { ModelManifest.targetFile(root, it) }
            sb.appendLine("llm=${llm?.length()} mmproj=${mm?.length()} seg=${manifest.byKind("segmentation")?.let { ModelManifest.targetFile(root, it).length() } ?: 0}")
            if (mode == "vlmraw") {
                val th = if (threads > 0) threads else me.rn0x.qiwam.ai.SmartVlmAnalyzer.preferredThreads()
                val itok = if (imgTokens > 0) imgTokens else me.rn0x.qiwam.ai.SmartVlmAnalyzer.imageMaxTokens(spec)
                for (r in 1..repeat.coerceAtLeast(1)) {
                    val t0 = SystemClock.elapsedRealtime()
                    val raw = VlmBridge.analyze(
                        llm?.absolutePath.orEmpty(), mm?.absolutePath.orEmpty(), img,
                        me.rn0x.qiwam.ai.VlmPrompt.systemPrompt(AnalyzeOptions()),
                        me.rn0x.qiwam.ai.VlmPrompt.USER_DEFAULT, spec.maxTokens, th, itok
                    )
                    sb.appendLine("raw$r ms=${SystemClock.elapsedRealtime() - t0} threads=$th img_tokens=$itok max_tokens=${spec.maxTokens}")
                    sb.appendLine("raw$r=$raw")
                }
            } else if (mode == "seg") {
                val bmp = BitmapFactory.decodeFile(img) ?: error("decode failed: $img")
                val segSpec = manifest.byKind("segmentation")
                val segFile = segSpec?.let { ModelManifest.targetFile(root, it) }?.takeIf { it.exists() }
                val analyzer = me.rn0x.qiwam.ai.FoodSegAnalyzer(appContext)
                val t0 = SystemClock.elapsedRealtime()
                val res = analyzer.analyze(bmp, segFile)
                sb.appendLine("seg ms=${SystemClock.elapsedRealtime() - t0} file=${segFile?.length() ?: 0}")
                if (res == null) sb.appendLine("seg_result=null")
                else {
                    sb.appendLine("seg_food_px=${res.foodPixelShare} regions=${res.regions.size}")
                    res.regions.forEach { r ->
                        sb.appendLine("region id=${r.classId} label=${r.labelEn} ar=${r.nameAr} share=${r.share} w=${r.densityWeight} bbox=${r.bbox.joinToString(",")}")
                    }
                }
                sb.appendLine("db_foods=${AppContainer.loadNutritionDb(appContext).foods.size}")
                bmp.recycle()
            } else {
                val bmp = BitmapFactory.decodeFile(img) ?: error("decode failed: $img")
                val prefs = PreferencesManager(appContext)
                val mgr = ModelDownloadManager(appContext, prefs)
                val db = AppContainer.loadNutritionDb(appContext)
                val engine = MealAnalysisEngine(appContext, db, mgr)
                val opts = AnalyzeOptions(weightHintG = weightG, userText = if (fakeExtra) "اختبار" else "")
                for (it in 1..repeat.coerceAtLeast(1)) {
                    val t0 = SystemClock.elapsedRealtime()
                    val res = kotlinx.coroutines.runBlocking { engine.analyze(bmp, opts) }
                    val dt = SystemClock.elapsedRealtime() - t0
                    sb.appendLine("run$it ms=$dt")
                    sb.appendLine("status=${res.vision.status} dish=${res.vision.dishNameAr} conf=${res.vision.confidence}")
                    val rep = res.report
                    if (rep != null) {
                        sb.appendLine("action=${rep.action} reasons=${rep.uncertaintyReasons} model=${rep.meta.tier} vlm=${rep.meta.vlm} latency=${rep.meta.latencyMs} seg_ms=${rep.meta.segMs} layers=${rep.meta.layers}")
                        sb.appendLine("segmentation=${rep.meta.segmentation} seg_classes=${rep.meta.segClasses} dish_hint=${rep.meta.dishHint}")
                        sb.appendLine("totals_g=${rep.totals.grams} kcal=${rep.totals.kcal} protein=${rep.totals.proteinG} carb=${rep.totals.carbG} fat=${rep.totals.fatG}")
                        sb.appendLine("range90=${rep.range90.kcalLow}..${rep.range90.kcalHigh}")
                        sb.appendLine("question=${rep.question}")
                        sb.appendLine("JSON=" + rep.toJson())
                        res.estimate?.ingredients?.forEach { sb.appendLine("ing=${it.nameAr} | ${it.grams}g | ${it.calories} kcal | ont=${it.ontologyId}") }
                    } else sb.appendLine("report=null note=${res.vision.note}")
                }
                bmp.recycle()
            }
            out.writeText(sb.toString())
            Log.i("QiwamDebugVlm", sb.toString())
        } catch (t: Throwable) {
            sb.appendLine("ERROR: ${t.javaClass.name}: ${t.message}")
            runCatching { out.writeText(sb.toString() + "\n" + t.stackTraceToString().take(1500)) }
            Log.e("QiwamDebugVlm", sb.toString(), t)
        } finally {
            lastLog = sb.toString()
            onDone(sb.toString())
        }
    }
}
