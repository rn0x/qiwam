package me.rn0x.qiwam.ai

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.android.play.core.assetpacks.AssetPackManager
import com.google.android.play.core.assetpacks.AssetPackManagerFactory
import com.google.android.play.core.assetpacks.AssetPackStateUpdateListener
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import me.rn0x.qiwam.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.coroutines.resume

/**
 * المرحلة 51 — توصيل النماذج الكبيرة عبر Play Asset Delivery (حِزَم أصول يستضيفها متجر جوجل بلاي):
 * - لا تُدمج أي نماذج GGUF/Whisper داخل APK؛ الحِزَم تُنزَّل من جوجل بلاي تلقائياً (fast-follow) أو عند الطلب (on-demand).
 * - حزمة Gemma LLM (3.35GB) أكبر من حد Play للحزمة الواحدة (1.5GB) فتُقسَّم 3 أجزاء بايتية تُجمَّع محلياً
 *   ثم تُتحقق بصمتها SHA-256 الكاملة وتُحذف الحِزَم لتحرير المساحة.
 * - إن لم يكن التطبيق مثبتاً من متجر Play (تثبيت يدوي/محاكي) أو فشل الجلب → يرجع المسار تلقائياً إلى
 *   روابط التنزيل المباشرة مع المرايا (model_manifest.json + SpeechModelManager.URLS).
 */
data class AssetPackSpec(
    val packName: String,
    val target: String,
    val delivery: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String = "",
    val partIndex: Int = 0,
    val titleAr: String = ""
)

object AssetPackCatalog {
    private const val ASSET = "data/asset_packs.json"
    const val TARGET_WHISPER = "whisper"
    const val TARGET_GEMMA_LLM = "gemma4_llm"
    const val TARGET_GEMMA_MMPROJ = "gemma4_mmproj"

    /** حد جوجل بلاي لحزمة الأصول الواحدة (1.5GB) — أجزاء Gemma LLM تحته بهامش. */
    const val PLAY_PACK_LIMIT_BYTES = 1_500_000_000L

    const val DELIVERY_FAST_FOLLOW = "fast-follow"
    const val DELIVERY_ON_DEMAND = "on-demand"

    fun load(context: Context): List<AssetPackSpec> {
        val parsed = runCatching {
            val json = context.applicationContext.assets.open(ASSET).bufferedReader().use { it.readText() }
            parse(json)
        }.getOrNull().orEmpty()
        return parsed.ifEmpty { defaults() }
    }

    fun parse(json: String): List<AssetPackSpec> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val arr = runCatching { root.getAsJsonArray("packs") }.getOrNull() ?: return emptyList()
        val out = ArrayList<AssetPackSpec>()
        for (el in arr) {
            val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val packName = str(o, "packName")
            val target = str(o, "target")
            val fileName = str(o, "fileName")
            val size = long(o, "sizeBytes")
            if (packName.isBlank() || target.isBlank() || fileName.isBlank() || size <= 0L) continue
            out.add(
                AssetPackSpec(
                    packName = packName,
                    target = target,
                    delivery = str(o, "delivery").ifBlank { DELIVERY_ON_DEMAND },
                    fileName = fileName,
                    sizeBytes = size,
                    sha256 = str(o, "sha256"),
                    partIndex = int(o, "partIndex"),
                    titleAr = str(o, "titleAr")
                )
            )
        }
        return out
    }

    /** احتياط مطابق لملف data/asset_packs.json إن غاب الأصل (لا يحدث في البناء الطبيعي). */
    fun defaults(): List<AssetPackSpec> = listOf(
        AssetPackSpec(
            "whisper_small", TARGET_WHISPER, DELIVERY_FAST_FOLLOW, "ggml-small-q5_1.bin",
            190_085_487L, "ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb",
            titleAr = "Whisper Small — تحويل الصوت إلى نص"
        ),
        AssetPackSpec(
            "gemma_mmproj", TARGET_GEMMA_MMPROJ, DELIVERY_ON_DEMAND, "mmproj-gemma-4-E2B-it-Q8_0.gguf",
            557_368_096L, "042cc2561806cd3b5cb5efb25cab76911e3100c43cc09d854904f921924b1429",
            titleAr = "Gemma 4 E2B — الإسقاط البصري"
        ),
        AssetPackSpec(
            "gemma_llm_1", TARGET_GEMMA_LLM, DELIVERY_ON_DEMAND, "gemma-4-E2B_q4_0-it.gguf.part1",
            1_400_000_000L, "", partIndex = 1, titleAr = "Gemma 4 E2B — النموذج (الجزء 1 من 3)"
        ),
        AssetPackSpec(
            "gemma_llm_2", TARGET_GEMMA_LLM, DELIVERY_ON_DEMAND, "gemma-4-E2B_q4_0-it.gguf.part2",
            1_400_000_000L, "", partIndex = 2, titleAr = "Gemma 4 E2B — النموذج (الجزء 2 من 3)"
        ),
        AssetPackSpec(
            "gemma_llm_3", TARGET_GEMMA_LLM, DELIVERY_ON_DEMAND, "gemma-4-E2B_q4_0-it.gguf.part3",
            549_516_256L, "", partIndex = 3, titleAr = "Gemma 4 E2B — النموذج (الجزء 3 من 3)"
        )
    )

    private fun str(o: JsonObject, key: String): String {
        val e = o.get(key) ?: return ""
        return if (!e.isJsonNull && e.isJsonPrimitive) runCatching { e.asString }.getOrDefault("") else ""
    }

    private fun long(o: JsonObject, key: String): Long {
        val e = o.get(key) ?: return 0L
        return if (!e.isJsonNull && e.isJsonPrimitive) runCatching { e.asLong }.getOrDefault(0L) else 0L
    }

    private fun int(o: JsonObject, key: String): Int {
        val e = o.get(key) ?: return 0
        return if (!e.isJsonNull && e.isJsonPrimitive) runCatching { e.asInt }.getOrDefault(0) else 0
    }
}

/** بوابة قرار خالصة (قابلة للاختبار) متى نستخدم حِزَم Play Asset Delivery. */
object AssetPackPolicy {
    const val PLAY_STORE_PACKAGE = "com.android.vending"
    const val DEBUG_FORCE_KEY = "force_asset_packs"
    private const val DEBUG_PREFS = "qiwam_debug_asset_packs"

    /** تُستخدم الحِزَم فقط إذا ثُبّت التطبيق من متجر Play، أو عبر مفتاح تجريبي في نسخ debug (لاختبار bundletool). */
    fun shouldEnable(installerPackage: String?, forceDebug: Boolean): Boolean =
        installerPackage == PLAY_STORE_PACKAGE || forceDebug

    fun installerPackage(context: Context): String? = runCatching {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(context.packageName)
        }
    }.getOrNull()

    fun debugForceEnabled(context: Context): Boolean = BuildConfig.DEBUG && runCatching {
        context.applicationContext.getSharedPreferences(DEBUG_PREFS, Context.MODE_PRIVATE)
            .getBoolean(DEBUG_FORCE_KEY, false)
    }.getOrDefault(false)
}

/** مصدر ملفات حِزَم الأصول — تنفيذ Play الفعلي أو مصدر وهمي للاختبارات. */
interface AssetPackSource {
    /** ملف جاهز من حزمة مثبتة مسبقاً دون أي طلب شبكة، أو null. */
    fun installedFile(packName: String, fileName: String): File?

    /** يجلب الحزمة من متجر Play (أو يعيد الملف إن كانت مثبتة)، ويبلّغ عن التقدّم بايت/إجمالي. */
    suspend fun fetchFile(packName: String, fileName: String, onProgress: (Long, Long) -> Unit): File?

    /** يحذف الحزمة من تخزين Play بعد نسخها لتحرير المساحة. */
    suspend fun removePack(packName: String)
}

/** تنفيذ Play Asset Delivery عبر مكتبة asset-delivery الرسمية. */
class PlayAssetPackSource(context: Context) : AssetPackSource {
    private val appContext = context.applicationContext
    private val manager: AssetPackManager by lazy { AssetPackManagerFactory.getInstance(appContext) }

    override fun installedFile(packName: String, fileName: String): File? = runCatching {
        val loc = manager.getPackLocation(packName) ?: return null
        val assetsPath = loc.assetsPath() ?: return null
        val f = File(assetsPath, fileName)
        if (f.isFile) f else null
    }.getOrNull()

    override suspend fun fetchFile(packName: String, fileName: String, onProgress: (Long, Long) -> Unit): File? {
        installedFile(packName, fileName)?.let { return it }
        val listener = AssetPackStateUpdateListener { state ->
            runCatching {
                if (state.name() == packName) {
                    onProgress(state.bytesDownloaded().coerceAtLeast(0L), state.totalBytesToDownload().coerceAtLeast(0L))
                }
            }
        }
        runCatching { manager.registerListener(listener) }
        val fetched = try {
            awaitTask(manager.fetch(listOf(packName)))
        } catch (t: Throwable) {
            logW("play asset pack fetch failed: $packName (${t.message})")
            null
        } finally {
            runCatching { manager.unregisterListener(listener) }
        }
        if (fetched == null) return null
        // قد يكتمل تنزيل الحزمة قبل اكتمال فكّها/تثبيتها لحظياً — ننتظر ظهورها في getPackLocation.
        repeat(100) {
            installedFile(packName, fileName)?.let { return it }
            delay(200L)
        }
        logW("play asset pack not located after fetch: $packName")
        return null
    }

    override suspend fun removePack(packName: String) {
        runCatching { awaitTask(manager.removePack(packName)) }
    }

    private suspend fun <T> awaitTask(task: Task<T>): T? = suspendCancellableCoroutine { cont ->
        task.addOnSuccessListener { value -> if (cont.isActive) cont.resume(value) }
        task.addOnFailureListener { error ->
            logW("play asset pack task failed: ${error.message}")
            if (cont.isActive) cont.resume(null)
        }
    }

    companion object {
        private const val TAG = "QiwamModels"
    }
}

/**
 * يسلّم ملفات النماذج من حِزَم Play إلى مسارها المحلي المعتاد (نفس مسارات التنزيل المباشر)
 * بحيث لا تتغير بقية المنظومة: يتحقق من الحجم والبصمة، ويجمّع أجزاء Gemma LLM بالترتيب،
 * ثم يحذف الحِزَم. أي فشل/غياب Play = false ليرجع المتصل إلى روابط HTTP والمرايا.
 */
class AssetPackDelivery(
    private val source: AssetPackSource?,
    val packs: List<AssetPackSpec>
) {
    val available: Boolean get() = source != null && packs.isNotEmpty()

    fun hasTarget(target: String): Boolean = packs.any { it.target == target }

    fun specsFor(target: String): List<AssetPackSpec> =
        packs.filter { it.target == target }.sortedBy { it.partIndex }

    suspend fun deliver(
        target: String,
        destDir: File,
        destFileName: String,
        expectedSize: Long,
        expectedSha256: String,
        fetchIfMissing: Boolean = true,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): Boolean = withContext(Dispatchers.IO) {
        val src = source ?: return@withContext false
        val specs = specsFor(target)
        if (specs.isEmpty()) return@withContext false
        val total = specs.sumOf { it.sizeBytes }
        if (total != expectedSize || specs.any { it.sizeBytes <= 0L }) {
            logW("asset pack size mismatch for $target: total=$total expected=$expectedSize")
            return@withContext false
        }
        destDir.mkdirs()
        val targetFile = File(destDir, destFileName)
        val tmp = File(destDir, "$destFileName.packpart")
        try {
            // فحص المساحة وفق الذروة الفعلية: نسخة الهدف كاملة + أكبر حزمة ستُنزَّل الآن (تُحذف كل حزمة فور نسخها) + هامش.
            var biggestPending = 0L
            for (spec in specs) {
                if (src.installedFile(spec.packName, spec.fileName) == null) {
                    biggestPending = maxOf(biggestPending, spec.sizeBytes)
                }
            }
            val need = total + biggestPending + 150L * 1024 * 1024
            if (destDir.usableSpace in 1 until need) {
                logW("not enough space for asset packs of $target: need=$need free=${destDir.usableSpace}")
                return@withContext false
            }
            if (tmp.exists()) tmp.delete()
            val md = MessageDigest.getInstance("SHA-256")
            var written = 0L
            var ok = false
            try {
                FileOutputStream(tmp, false).use { out ->
                    for (spec in specs) {
                        currentCoroutineContext().ensureActive()
                        var packFile = src.installedFile(spec.packName, spec.fileName)
                        if (packFile == null) {
                            if (!fetchIfMissing) return@withContext false
                            val base = written
                            packFile = src.fetchFile(spec.packName, spec.fileName) { done, _ ->
                                val v = (base + done.coerceIn(0L, spec.sizeBytes)).coerceAtMost(total)
                                onProgress(v, total)
                            }
                            if (packFile == null) {
                                logW("asset pack unavailable: ${spec.packName}")
                                return@withContext false
                            }
                            currentCoroutineContext().ensureActive()
                        }
                        if (packFile.length() != spec.sizeBytes) {
                            logW("asset pack file size mismatch: ${spec.fileName} (${packFile.length()} != ${spec.sizeBytes})")
                            return@withContext false
                        }
                        if (spec.sha256.isNotBlank() && !sha256Of(packFile).equals(spec.sha256, ignoreCase = true)) {
                            logW("asset pack file hash mismatch: ${spec.packName}")
                            return@withContext false
                        }
                        packFile.inputStream().use { ins ->
                            val buf = ByteArray(512 * 1024)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val n = ins.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                md.update(buf, 0, n)
                                written += n
                                if (written > total) {
                                    logW("asset pack content exceeds expected size for $target")
                                    return@withContext false
                                }
                                onProgress(written, total)
                            }
                        }
                        out.flush()
                        // تحرير مساحة الحزمة فوراً بعد نسخها (خصوصاً أجزاء Gemma الثلاثة).
                        src.removePack(spec.packName)
                    }
                }
                ok = true
            } finally {
                if (!ok) runCatching { tmp.delete() }
            }
            if (written != expectedSize) {
                logW("assembled size mismatch for $target: $written != $expectedSize")
                runCatching { tmp.delete() }
                return@withContext false
            }
            val actual = md.digest().joinToString("") { "%02x".format(it) }
            if (expectedSha256.isNotBlank() && !actual.equals(expectedSha256, ignoreCase = true)) {
                logW("assembled hash mismatch for $target")
                runCatching { tmp.delete() }
                return@withContext false
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tmp.renameTo(targetFile)) {
                tmp.copyTo(targetFile, overwrite = true)
                tmp.delete()
            }
            onProgress(total, total)
            logI("asset pack delivered target=$target size=$total")
            true
        } catch (ce: CancellationException) {
            runCatching { tmp.delete() }
            throw ce
        } catch (t: Throwable) {
            logW("asset pack delivery failed for $target: ${t.message}")
            runCatching { tmp.delete() }
            false
        }
    }

    private fun sha256Of(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { ins ->
            val buf = ByteArray(512 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG = "QiwamModels"

        /** يبني المدير لأجهزة Play؛ على التثبيت اليدوي (أو إن غاب المتجر) يعود بمصدر null وبلا أي محاولة شبكة. */
        fun forPlay(context: Context, packs: List<AssetPackSpec> = AssetPackCatalog.load(context)): AssetPackDelivery {
            val app = context.applicationContext
            val installer = AssetPackPolicy.installerPackage(app)
            val force = AssetPackPolicy.debugForceEnabled(app)
            val enabled = AssetPackPolicy.shouldEnable(installer, force)
            Log.i(
                TAG,
                "play asset packs: enabled=$enabled installer=$installer forceDebug=$force packs=${packs.size}"
            )
            return AssetPackDelivery(if (enabled) PlayAssetPackSource(app) else null, packs)
        }
    }
}


private const val TAG_MODELS = "QiwamModels"

/** تسجيل آمن: لا يُسقط الاختبارات المحلية (JVM) حيث android.util.Log غير مُنفَّذ. */
private fun logI(msg: String) {
    runCatching { Log.i(TAG_MODELS, msg) }
}

private fun logW(msg: String) {
    runCatching { Log.w(TAG_MODELS, msg) }
}