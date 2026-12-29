package me.rn0x.qiwam.ai

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.rn0x.qiwam.data.preferences.PreferencesManager
import me.rn0x.qiwam.services.ModelDownloadService
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class DownloadStatus(val labelAr: String) {
    NOT_DOWNLOADED("غير منزَّل"),
    QUEUED("في الانتظار"),
    PREPARING("جارٍ التجهيز"),
    DOWNLOADING("قيد التنزيل"),
    VERIFYING("جارٍ التحقق"),
    PAUSED("متوقف مؤقتاً"),
    WAITING_WIFI("بانتظار Wi-Fi"),
    COMPLETED("مكتمل ✓"),
    FAILED("فشل — أعد المحاولة")
}

data class ModelFileState(
    val spec: ModelFileSpec,
    val status: DownloadStatus = DownloadStatus.NOT_DOWNLOADED,
    val downloadedBytes: Long = 0L,
    val speedBps: Long = 0L,
    val etaSec: Int = -1,
    val error: String? = null
) {
    val totalBytes: Long get() = spec.sizeBytes
    val progress: Float get() = if (spec.sizeBytes <= 0) 0f else (downloadedBytes.toFloat() / spec.sizeBytes).coerceIn(0f, 1f)
    val percent: Int get() = (progress * 100).toInt()
    val downloadedLabel: String get() = mbLabel(downloadedBytes)
    val totalLabel: String get() = mbLabel(totalBytes)
    val speedLabel: String get() = if (speedBps > 0) "${mbLabel(speedBps)}/ث" else ""
    val etaLabel: String get() = when {
        etaSec < 0 -> ""
        etaSec < 60 -> "$etaSec ث"
        else -> "${etaSec / 60} د ${etaSec % 60} ث"
    }

    companion object {
        fun mbLabel(bytes: Long): String = when {
            bytes >= 1_000_000_000L -> String.format(Locale.US, "%.2f GB", bytes / 1_000_000_000.0)
            bytes >= 1_000_000L -> String.format(Locale.US, "%.0f MB", bytes / 1_000_000.0)
            else -> String.format(Locale.US, "%.0f KB", bytes / 1_000.0)
        }
    }
}

data class SetupState(
    val model: AnalysisModel = AnalysisModel.GEMMA4,
    val advice: AnalysisAdvice,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val speedBps: Long = 0L,
    val etaSec: Int = -1,
    val allDone: Boolean = false,
    val busy: Boolean = false,
    val waitingForWifi: Boolean = false,
    val wifiOnly: Boolean = true,
    val storageError: String? = null,
    val preparing: Boolean = false,
    val completedCount: Int = 0,
    val filesCount: Int = 0,
    val setupCompleted: Boolean = false,
    val setupSkipped: Boolean = false,
    val freeSpaceGb: Double = 0.0,
    val modelVersion: String = ""
) {
    val percent: Int get() = if (totalBytes <= 0L) 0 else ((downloadedBytes.toFloat() / totalBytes) * 100f).toInt().coerceIn(0, 100)
    val downloadedLabel: String get() = ModelFileState.mbLabel(downloadedBytes)
    val totalLabel: String get() = ModelFileState.mbLabel(totalBytes)
    val speedLabel: String get() = if (speedBps > 0) "${ModelFileState.mbLabel(speedBps)}/ث" else ""
    val etaLabel: String get() = when {
        !busy || etaSec < 0 -> ""
        etaSec < 60 -> "متبقٍ $etaSec ث"
        else -> "متبقٍ ${etaSec / 60} د ${etaSec % 60} ث"
    }
}

/**
 * مدير التنزيل الموحّد (Phase 23): نموذج واحد Gemma 4 E2B + نموذج تقسيم FoodSeg103 المدمج داخل APK.
 * - يقرأ data/model_manifest.json؛ ملفات Gemma في smart_models/gemma4/ والتقسيم في smart_models/shared/.
 * - يحذف عند الترقية كل ملفات/مجلدات النظام القديم (light/strong/pro، e5، Food-101، CalorieK).
 * - استئناف HTTP Range، تحقق SHA-256، «Wi-Fi فقط»، خدمة أمامية، ولا حذف للملفات المكتملة.
 */
class ModelDownloadManager(
    context: Context,
    private val prefs: PreferencesManager
) {
    private val appContext = context.applicationContext
    val manifest: ModelManifest = ModelManifest.load(appContext)
    /** المرحلة 51: حِزَم أصول Play (fast-follow/on-demand) تُجرَّب أولاً؛ ثم HTTP مع المرايا. */
    private val assetDelivery: AssetPackDelivery = AssetPackDelivery.forPlay(appContext)
    private val root: File = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "smart_models").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val prog = ConcurrentHashMap<String, Prog>()
    private var downloadJob: Job? = null
    private var bundledJob: Job? = null
    private var waitingForWifi = false
    private var storageError: String? = null
    private var setupCompleted = false
    private var setupSkipped = false
    private var wifiOnly = true
    private val advice: AnalysisAdvice by lazy { computeAdvice() }

    private data class Prog(
        var status: DownloadStatus = DownloadStatus.NOT_DOWNLOADED,
        var downloaded: Long = 0L,
        var speed: Long = 0L,
        var eta: Int = -1,
        var error: String? = null
    )

    private val _fileStates = MutableStateFlow<List<ModelFileState>>(emptyList())
    val fileStates: StateFlow<List<ModelFileState>> = _fileStates.asStateFlow()

    private val _setup = MutableStateFlow(SetupState(advice = AnalysisAdvice(null, false, false, 0.0, emptyList(), "")))
    val setup: StateFlow<SetupState> = _setup.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: android.net.Network) {
            scope.launch {
                if (waitingForWifi && isNetworkOk()) {
                    waitingForWifi = false
                    startDownloads()
                }
            }
        }
    }

    init {
        cleanupObsoleteModels()
        refreshInstalled()
        ensureBundledModels()
        scope.launch {
            runCatching {
                prefs.settings.collect { s ->
                    wifiOnly = s.wifiOnlyDownloads
                    setupCompleted = s.setupCompleted
                    setupSkipped = s.setupSkipped
                    publish()
                }
            }
        }
        scope.launch {
            runCatching {
                val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                cm.registerDefaultNetworkCallback(networkCallback)
            }
        }
        publish()
    }

    /** إزالة كل آثار النظام القديم (نماذج/فئات/فهارس) حتى لا تختلط مع النظام الجديد ولا تهدر مساحة. */
    private fun cleanupObsoleteModels() {
        runCatching {
            for (d in listOf("light", "strong", "pro")) {
                val dir = File(root, d)
                if (dir.exists()) dir.deleteRecursively()
            }
            val shared = File(root, "shared")
            for (name in listOf(
                "e5_model.onnx", "e5_model.onnx.part", "food101_fp16.onnx", "food101_fp16.onnx.part",
                "caloriek_fp16.onnx", "caloriek_fp16.onnx.part"
            )) {
                val f = File(shared, name)
                if (f.exists()) f.delete()
            }
        }
    }

    private fun computeAdvice(): AnalysisAdvice {
        val ram = runCatching {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            mi.totalMem
        }.getOrDefault(0L)
        val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        return DeviceAdvisor.advise(ram, abi, VlmBridge.isAvailable())
    }

    private fun isNetworkOk(): Boolean {
        return runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
            if (!wifiOnly) return true
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        }.getOrDefault(false)
    }

    fun targetFile(spec: ModelFileSpec): File = ModelManifest.targetFile(root, spec)

    private fun isInstalledOnDisk(spec: ModelFileSpec): Boolean {
        val f = targetFile(spec)
        return f.exists() && f.length() == spec.sizeBytes && spec.sizeBytes > 0
    }

    private fun fileCompleted(id: String): Boolean = prog[id]?.status == DownloadStatus.COMPLETED

    private fun bundledInProgress(): Boolean =
        bundledJob?.isActive == true || BUNDLED_ASSETS.keys.any { kind ->
            manifest.byKind(kind)?.let { prog[it.id]?.status == DownloadStatus.PREPARING } == true
        }

    /** تجهيز النماذج المدمجة داخل APK (تقسيم FoodSeg103) إلى smart_models/shared بلا إنترنت. */
    private fun ensureBundledModels() {
        if (bundledJob?.isActive == true) return
        bundledJob = scope.launch {
            for (spec in manifest.files) {
                val assetPath = BUNDLED_ASSETS[spec.kind] ?: continue
                if (isInstalledOnDisk(spec)) {
                    synchronized(lock) {
                        prog.getOrPut(spec.id) { Prog() }.apply {
                            status = DownloadStatus.COMPLETED; downloaded = spec.sizeBytes; speed = 0; eta = 0; error = null
                        }
                    }
                    publish()
                    continue
                }
                copyBundledAsset(spec, assetPath)
            }
            refresh()
        }
    }

    private suspend fun copyBundledAsset(spec: ModelFileSpec, assetPath: String) {
        val dir = ModelManifest.targetDir(root, spec)
        val target = File(dir, spec.fileName)
        val part = File(dir, spec.fileName + ".part")
        val input = runCatching { appContext.assets.open(assetPath) }.getOrNull() ?: return
        synchronized(lock) {
            prog.getOrPut(spec.id) { Prog() }.apply {
                status = DownloadStatus.PREPARING; downloaded = 0L; speed = 0L; eta = 0; error = null
            }
        }
        publish()
        try {
            val md = MessageDigest.getInstance("SHA-256")
            var total = 0L
            var lastPublish = 0L
            input.use { ins ->
                FileOutputStream(part).use { out ->
                    val buf = ByteArray(512 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = ins.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        md.update(buf, 0, n)
                        total += n
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastPublish >= 150L) {
                            synchronized(lock) {
                                prog.getOrPut(spec.id) { Prog() }.apply { status = DownloadStatus.PREPARING; downloaded = total }
                            }
                            publish()
                            lastPublish = now
                        }
                    }
                    out.flush()
                }
            }
            val hash = md.digest().joinToString("") { "%02x".format(it) }
            if (spec.sha256.isNotBlank() && !hash.equals(spec.sha256, ignoreCase = true)) {
                runCatching { part.delete() }
                throw IOException("بصمة نموذج التقسيم المدمج غير مطابقة")
            }
            if (part.length() != spec.sizeBytes) {
                runCatching { part.delete() }
                throw IOException("حجم نموذج التقسيم المدمج غير مكتمل (${part.length()} من ${spec.sizeBytes})")
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            synchronized(lock) {
                prog.getOrPut(spec.id) { Prog() }.apply {
                    status = DownloadStatus.COMPLETED; downloaded = spec.sizeBytes; speed = 0; eta = 0; error = null
                }
            }
            publish()
        } catch (ce: CancellationException) {
            runCatching { part.delete() }
            throw ce
        } catch (t: Throwable) {
            runCatching { part.delete() }
            synchronized(lock) {
                prog.getOrPut(spec.id) { Prog() }.apply {
                    status = DownloadStatus.FAILED; downloaded = 0L; speed = 0; eta = -1
                    error = "تعذّر تجهيز ملف التقسيم المدمج (${spec.titleAr}): ${t.message ?: "خطأ غير معروف"}. تأكد من توفر مساحة كافية."
                }
            }
            publish()
        }
    }

    private fun refreshInstalled() {
        synchronized(lock) {
            for (spec in manifest.files) {
                val p = prog.getOrPut(spec.id) { Prog() }
                if (p.status == DownloadStatus.DOWNLOADING || p.status == DownloadStatus.VERIFYING || p.status == DownloadStatus.PREPARING) continue
                if (isInstalledOnDisk(spec)) {
                    p.status = DownloadStatus.COMPLETED
                    p.downloaded = spec.sizeBytes
                    p.speed = 0L
                    p.eta = 0
                    p.error = null
                } else if (p.status == DownloadStatus.COMPLETED) {
                    p.status = DownloadStatus.NOT_DOWNLOADED
                    p.downloaded = 0L
                    p.eta = -1
                }
            }
        }
        publish()
    }

    fun refresh() {
        refreshInstalled()
        val all = synchronized(lock) { manifest.setupFiles().all { fileCompleted(it.id) } }
        if (all) finishGemmaSetup()
        publish()
    }

    /** إعادة محاولة تجهيز النموذج المدمج داخل APK (FoodSeg103) إن فشل نسخه لأي سبب. */
    fun retryBundled() {
        if (bundledJob?.isActive == true) return
        refreshInstalled()
        val bundled = manifest.files.filter { BUNDLED_ASSETS.containsKey(it.kind) }
        val failed = bundled.any { prog[it.id]?.status == DownloadStatus.FAILED }
        if (failed) {
            synchronized(lock) {
                bundled.forEach { spec ->
                    val p = prog.getOrPut(spec.id) { Prog() }
                    if (p.status != DownloadStatus.COMPLETED) {
                        p.status = DownloadStatus.NOT_DOWNLOADED
                        p.downloaded = 0L; p.speed = 0L; p.eta = -1; p.error = null
                    }
                }
            }
        }
        bundledJob = null
        ensureBundledModels()
        publish()
    }

    fun advice(): AnalysisAdvice = advice

    fun setWifiOnly(enabled: Boolean) {
        wifiOnly = enabled
        scope.launch { runCatching { prefs.setWifiOnlyDownloads(enabled) } }
        if (!enabled && waitingForWifi && isNetworkOk()) {
            waitingForWifi = false
            startDownloads()
        } else if (enabled && downloadJob?.isActive == true && !isNetworkOk()) {
            pauseAll()
            synchronized(lock) {
                manifest.setupFiles().filter { !fileCompleted(it.id) }.forEach { spec ->
                    prog.getOrPut(spec.id) { Prog() }.apply { status = DownloadStatus.WAITING_WIFI; speed = 0; eta = -1 }
                }
            }
            waitingForWifi = true
            publish()
        } else publish()
    }

    /** بدء/استكمال تنزيل Gemma 4 E2B + تجهيز التقسيم. يعيد false إن كان الجهاز غير مدعوم أو المساحة غير كافية. */
    fun startSetup(): Boolean {
        if (!advice.supported) return false
        refreshInstalled()
        val files = manifest.setupFiles()
        if (files.all { fileCompleted(it.id) }) {
            finishGemmaSetup()
            return true
        }
        val missing = files.filter { !fileCompleted(it.id) }.sumOf { it.sizeBytes }
        val free = root.usableSpace
        val needed = missing + 300L * 1024 * 1024
        if (free < needed) {
            storageError = "المساحة الحرة غير كافية: يلزم ${ModelFileState.mbLabel(missing)} للتنزيل + 300MB هامش. المساحة المتاحة ${ModelFileState.mbLabel(free)}. احذف ملفات غير ضرورية ثم أعد المحاولة."
            publish()
            return false
        }
        storageError = null
        startDownloads()
        return true
    }

    fun resume() { startSetup() }

    fun pauseAll() {
        downloadJob?.cancel()
        downloadJob = null
        synchronized(lock) {
            for (spec in manifest.files) {
                val p = prog[spec.id] ?: continue
                if (p.status in listOf(DownloadStatus.DOWNLOADING, DownloadStatus.VERIFYING, DownloadStatus.QUEUED, DownloadStatus.WAITING_WIFI)) {
                    p.status = DownloadStatus.PAUSED
                    p.speed = 0; p.eta = -1
                }
            }
            waitingForWifi = false
        }
        ModelDownloadService.stopTask(appContext, ModelDownloadService.TASK_MODELS)
        publish()
    }

    fun skipSetup() {
        pauseAll()
        setupSkipped = true
        scope.launch { runCatching { prefs.setSetupSkipped(true) } }
        publish()
    }

    fun clearSkip() {
        setupSkipped = false
        scope.launch { runCatching { prefs.setSetupSkipped(false) } }
        publish()
    }

    /** النموذج الفعّال الجاهز للتحليل: Gemma 4 E2B مكتمل (بصماته محققة) + تقسيم FoodSeg إن وُجد. */
    fun readyForAnalysis(): AnalysisReady? {
        val llmSpec = manifest.byKind("vlm_llm") ?: return null
        val mmSpec = manifest.byKind("vlm_mmproj") ?: return null
        if (!fileCompleted(llmSpec.id) || !fileCompleted(mmSpec.id)) return null
        val llm = targetFile(llmSpec)
        val mm = targetFile(mmSpec)
        if (!llm.exists() || !mm.exists()) return null
        if (llm.length() != llmSpec.sizeBytes || mm.length() != mmSpec.sizeBytes) return null
        val segSpec = manifest.byKind("segmentation")
        val segFile = segSpec?.takeIf { fileCompleted(it.id) }?.let { targetFile(it) }?.takeIf { it.exists() }
        return AnalysisReady(VlmModelCatalog.GEMMA4, llm, mm, segFile)
    }

    fun setupCompletedNow(): Boolean = setupCompleted
    fun setupSkippedNow(): Boolean = setupSkipped
    fun isAllDone(): Boolean = manifest.setupFiles().all { fileCompleted(it.id) }

    /** ملف منزَّل ومكتمل حسب نوعه (segmentation / vlm_llm / vlm_mmproj) أو null. */
    fun downloadedFile(kind: String): File? {
        val spec = manifest.byKind(kind) ?: return null
        if (!fileCompleted(spec.id)) return null
        val f = targetFile(spec)
        return if (f.exists() && f.length() == spec.sizeBytes) f else null
    }

    /**
     * انتهاء تنزيل ملفات Gemma (مع FoodSeg المدمج). لا يُعلن اكتمال الإعداد الكامل هنا:
     * الإعداد لا يكتمل إلا بوجود نموذج الصوت Whisper أيضاً، ويتولّى ViewModel حفظ ذلك عند خطوة الجاهزية.
     */
    private fun finishGemmaSetup() {
        setupSkipped = false
        synchronized(lock) { waitingForWifi = false; storageError = null }
        ModelDownloadService.stopTask(appContext, ModelDownloadService.TASK_MODELS)
        publish()
    }

    private fun startDownloads() {
        if (!advice.supported) return
        if (downloadJob?.isActive == true) return
        if (isAllDone()) {
            finishGemmaSetup()
            return
        }
        if (!isNetworkOk() && !bundledInProgress()) {
            waitingForWifi = true
            synchronized(lock) {
                manifest.setupFiles().filter { !fileCompleted(it.id) }.forEach { spec ->
                    val p = prog.getOrPut(spec.id) { Prog() }
                    if (p.status != DownloadStatus.COMPLETED) {
                        p.status = DownloadStatus.WAITING_WIFI
                        p.speed = 0; p.eta = -1; p.error = null
                    }
                }
            }
            publish()
            return
        }
        waitingForWifi = false
        downloadJob = scope.launch { runQueue() }
    }

    private sealed class FileOutcome {
        object Done : FileOutcome()
        object Waiting : FileOutcome()
        data class Failed(val message: String) : FileOutcome()
    }

    private suspend fun runQueue() {
        bundledJob?.join()
        val files = manifest.setupFiles()
        val totalAll = files.sumOf { it.sizeBytes }.coerceAtLeast(1L)
        ModelDownloadService.startTask(
            appContext, ModelDownloadService.TASK_MODELS,
            aggregatePercent(files), "جارٍ تنزيل نموذج Gemma 4 E2B…"
        )
        try {
            for (spec in files) {
                currentCoroutineContext().ensureActive()
                if (fileCompleted(spec.id)) continue
                if (BUNDLED_ASSETS.containsKey(spec.kind) && !fileCompleted(spec.id)) {
                    copyBundledAsset(spec, BUNDLED_ASSETS[spec.kind]!!)
                    if (fileCompleted(spec.id)) { publish(); continue }
                }
                // المرحلة 51: قبل أي طلب HTTP نجرب حِزَم أصول Play (إن كان التطبيق من متجر Play).
                val assetTarget = assetTargetFor(spec)
                if (assetTarget != null && !fileCompleted(spec.id) && assetDelivery.hasTarget(assetTarget)) {
                    if (tryAssetPack(spec, assetTarget)) { publish(); continue }
                }
                if (!isNetworkOk()) {
                    markWaiting(files)
                    return
                }
                val outcome = downloadAndVerify(spec, files, totalAll)
                when (outcome) {
                    is FileOutcome.Done -> { publish(); continue }
                    is FileOutcome.Waiting -> {
                        synchronized(lock) {
                            waitingForWifi = true
                            prog.getOrPut(spec.id) { Prog() }.apply { status = DownloadStatus.WAITING_WIFI; speed = 0; eta = -1 }
                        }
                        publish()
                        ModelDownloadService.updateTask(
                            appContext, ModelDownloadService.TASK_MODELS,
                            aggregatePercent(files), "بانتظار اتصال Wi-Fi لإكمال التنزيل…"
                        )
                        return
                    }
                    is FileOutcome.Failed -> {
                        synchronized(lock) {
                            prog.getOrPut(spec.id) { Prog() }.apply {
                                status = DownloadStatus.FAILED; speed = 0; eta = -1; error = outcome.message
                            }
                        }
                        publish()
                        // لا تُترك خدمة أمامية/إشعار تقدّم معلّقاً بعد الفشل — التفاصيل تظهر داخل التطبيق.
                        ModelDownloadService.stopTask(appContext, ModelDownloadService.TASK_MODELS)
                        return
                    }
                }
            }
            if (manifest.setupFiles().all { fileCompleted(it.id) }) finishGemmaSetup()
        } catch (ce: CancellationException) {
            synchronized(lock) {
                for (spec in files) {
                    val p = prog[spec.id] ?: continue
                    if (p.status == DownloadStatus.DOWNLOADING || p.status == DownloadStatus.VERIFYING || p.status == DownloadStatus.QUEUED) {
                        p.status = DownloadStatus.PAUSED
                        p.speed = 0; p.eta = -1
                    }
                }
            }
            publish()
            throw ce
        } finally {
            if (downloadJob === currentCoroutineContext()[Job]) downloadJob = null
        }
    }

    private fun assetTargetFor(spec: ModelFileSpec): String? = when (spec.kind) {
        "vlm_llm" -> AssetPackCatalog.TARGET_GEMMA_LLM
        "vlm_mmproj" -> AssetPackCatalog.TARGET_GEMMA_MMPROJ
        else -> null
    }

    /**
     * تجهيز ملف Gemma من حِزَم أصول Play (أولوية على روابط HTTP):
     * - على تثبيت Play تُجلب الحزمة تلقائياً (on-demand) ثم تُنسخ/تُجمَّع في مسارها المعتاد وتُتحقق بصمتها.
     * - على التثبيت اليدوي (بلا متجر) أو عند الفشل/ضيق المساحة → false فيكمل المتصل إلى روابط HTTP والمرايا.
     */
    private suspend fun tryAssetPack(spec: ModelFileSpec, target: String): Boolean {
        val dir = ModelManifest.targetDir(root, spec)
        synchronized(lock) {
            prog.getOrPut(spec.id) { Prog() }.apply {
                status = DownloadStatus.PREPARING; downloaded = 0L; speed = 0L; eta = -1; error = null
            }
        }
        publish()
        var lastPublish = 0L
        val ok = assetDelivery.deliver(
            target = target,
            destDir = dir,
            destFileName = spec.fileName,
            expectedSize = spec.sizeBytes,
            expectedSha256 = spec.sha256,
            fetchIfMissing = isNetworkOk()
        ) { done, total ->
            val now = SystemClock.elapsedRealtime()
            if (now - lastPublish >= 400L || done >= total) {
                lastPublish = now
                synchronized(lock) {
                    prog.getOrPut(spec.id) { Prog() }.apply {
                        status = DownloadStatus.DOWNLOADING
                        downloaded = done.coerceIn(0L, spec.sizeBytes)
                        speed = 0L; eta = -1
                    }
                }
                publish()
                val pct = aggregatePercent(manifest.setupFiles())
                ModelDownloadService.updateTask(
                    appContext, ModelDownloadService.TASK_MODELS,
                    pct, "جارٍ تجهيز النموذج من حِزَم متجر جوجل بلاي… $pct%"
                )
            }
        }
        if (ok) {
            synchronized(lock) {
                prog.getOrPut(spec.id) { Prog() }.apply {
                    status = DownloadStatus.COMPLETED; downloaded = spec.sizeBytes; speed = 0L; eta = 0; error = null
                }
            }
            Log.i(TAG_MODELS, "asset pack delivered ${spec.id} via Play Asset Delivery")
        } else {
            synchronized(lock) {
                prog.getOrPut(spec.id) { Prog() }.apply {
                    if (status != DownloadStatus.COMPLETED) { status = DownloadStatus.NOT_DOWNLOADED; downloaded = 0L; speed = 0L; eta = -1 }
                }
            }
            publish()
        }
        return ok
    }

    private fun markWaiting(files: List<ModelFileSpec>) {
        synchronized(lock) {
            waitingForWifi = true
            files.filter { !fileCompleted(it.id) }.forEach { spec ->
                val p = prog.getOrPut(spec.id) { Prog() }
                if (p.status != DownloadStatus.COMPLETED && p.status != DownloadStatus.PREPARING) {
                    p.status = DownloadStatus.WAITING_WIFI; p.speed = 0; p.eta = -1
                }
            }
        }
        publish()
    }

    private suspend fun downloadAndVerify(spec: ModelFileSpec, allFiles: List<ModelFileSpec>, totalAll: Long): FileOutcome {
        val dir = ModelManifest.targetDir(root, spec)
        val target = File(dir, spec.fileName)
        val part = File(dir, spec.fileName + ".part")
        if (isInstalledOnDisk(spec)) {
            synchronized(lock) { prog.getOrPut(spec.id) { Prog() }.apply { status = DownloadStatus.COMPLETED; downloaded = spec.sizeBytes; speed = 0; eta = 0; error = null } }
            return FileOutcome.Done
        }
        val urls = MirrorConfig.expand(spec.urls, spec.fileName, MirrorConfig.readEntries(appContext))
        if (urls.isEmpty()) return FileOutcome.Failed("لا يوجد رابط تنزيل لهذا الملف (${spec.titleAr})")
        var lastError = "تعذّر التنزيل"
        var waitingNetwork = false
        for (url in urls) {
            for (attempt in 1..2) {
                currentCoroutineContext().ensureActive()
                if (!isNetworkOk()) {
                    markWaiting(allFiles)
                    return FileOutcome.Waiting
                }
                try {
                    downloadOnce(spec, url, part, allFiles, totalAll)
                    lastError = ""
                    break
                } catch (ce: CancellationException) {
                    throw ce
                } catch (io: IOException) {
                    val msg = io.message.orEmpty()
                    if (!isNetworkOk()) {
                        waitingNetwork = true
                        break
                    }
                    if (msg.startsWith("HTTP 416")) {
                        runCatching { part.delete() }
                        if (attempt < 2) continue
                    }
                    if (msg.startsWith("HTTP 404") || msg.startsWith("HTTP 403") || msg.startsWith("HTTP 401")) {
                        lastError = "رابط التنزيل غير متاح (HTTP ${msg.removePrefix("HTTP ").take(3)})"
                        break
                    }
                    lastError = when {
                        msg.contains("بصمة") -> msg
                        msg.contains("حجم") -> msg
                        msg.contains("timeout", true) || msg.contains("timed out", true) -> "انتهت مهلة الاتصال بالخادم — تحقق من الشبكة وأعد المحاولة"
                        msg.startsWith("HTTP ") -> "استجابة الخادم: $msg"
                        else -> "تعذّر الاتصال بالخادم — تحقق من الشبكة وأعد المحاولة"
                    }
                    if (attempt < 2) {
                        delay(700)
                        continue
                    }
                }
            }
            if (lastError.isEmpty()) break
            if (waitingNetwork) break
        }
        if (waitingNetwork) {
            synchronized(lock) { prog.getOrPut(spec.id) { Prog() }.apply { status = DownloadStatus.WAITING_WIFI; speed = 0; eta = -1 } }
            markWaiting(allFiles)
            return FileOutcome.Waiting
        }
        if (lastError.isNotEmpty()) {
            runCatching { part.delete() }
            return FileOutcome.Failed(lastError)
        }
        synchronized(lock) { prog[spec.id]?.apply { status = DownloadStatus.VERIFYING; speed = 0; eta = 0 } }
        publish()
        val actual = sha256(part)
        if (spec.sha256.isNotBlank() && !actual.equals(spec.sha256, ignoreCase = true)) {
            runCatching { part.delete() }
            return FileOutcome.Failed("بصمة الملف غير مطابقة (SHA-256) — حُذف الملف المؤقت، أعد المحاولة")
        }
        if (part.length() != spec.sizeBytes) {
            runCatching { part.delete() }
            return FileOutcome.Failed("حجم غير مكتمل (${part.length()} من ${spec.sizeBytes}) — حُذف الملف المؤقت، أعد المحاولة")
        }
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) {
            part.copyTo(target, overwrite = true)
            part.delete()
        }
        synchronized(lock) {
            prog.getOrPut(spec.id) { Prog() }.apply {
                status = DownloadStatus.COMPLETED; downloaded = spec.sizeBytes; speed = 0; eta = 0; error = null
            }
        }
        return FileOutcome.Done
    }

    private suspend fun downloadOnce(spec: ModelFileSpec, url: String, part: File, allFiles: List<ModelFileSpec>, totalAll: Long) {
        var have = if (part.exists()) part.length() else 0L
        if (have > spec.sizeBytes) {
            part.delete(); have = 0L
        }
        if (have == spec.sizeBytes && spec.sizeBytes > 0) return
        synchronized(lock) {
            prog.getOrPut(spec.id) { Prog() }.apply {
                status = DownloadStatus.DOWNLOADING; downloaded = have; speed = 0; eta = -1; error = null
            }
        }
        publish()
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Qiwam/1.0 (Android; local model download)")
            if (have > 0) setRequestProperty("Range", "bytes=$have-")
        }
        try {
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) throw IOException("HTTP $code")
            val append = code == HttpURLConnection.HTTP_PARTIAL && have > 0
            if (!append) have = 0L
            val contentLength = conn.contentLengthLong
            if (contentLength > 0 && append && have + contentLength != spec.sizeBytes) {
                conn.disconnect()
                part.delete()
                throw IOException("HTTP 416")
            }
            conn.inputStream.use { input ->
                FileOutputStream(part, append).use { out ->
                    val buf = ByteArray(128 * 1024)
                    var total = have
                    var speed = prog[spec.id]?.speed ?: 0L
                    var lastTime = SystemClock.elapsedRealtime()
                    var lastBytes = total
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        total += n
                        val now = SystemClock.elapsedRealtime()
                        val dt = now - lastTime
                        if (dt >= 400L) {
                            val inst = ((total - lastBytes) * 1000L) / dt
                            speed = if (speed <= 0) inst else (speed * 3 + inst) / 4
                            val remaining = (spec.sizeBytes - total).coerceAtLeast(0L)
                            val eta = if (speed > 1024) (remaining / speed).coerceAtMost(86_400L).toInt() else -1
                            lastTime = now; lastBytes = total
                            synchronized(lock) {
                                prog.getOrPut(spec.id) { Prog() }.apply {
                                    this.downloaded = total; this.speed = speed; this.eta = eta
                                }
                            }
                            publish()
                            updateServiceProgress(allFiles)
                        }
                    }
                    out.flush()
                    synchronized(lock) {
                        prog.getOrPut(spec.id) { Prog() }.apply { downloaded = total; this.speed = 0; eta = 0 }
                    }
                    publish()
                }
            }
            if (part.length() != spec.sizeBytes) throw IOException("حجم غير مكتمل (${part.length()} من ${spec.sizeBytes})")
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    private fun updateServiceProgress(files: List<ModelFileSpec>) {
        val pct = aggregatePercent(files)
        val remaining = synchronized(lock) {
            files.sumOf { spec ->
                val p = prog[spec.id] ?: return@sumOf spec.sizeBytes
                if (p.status == DownloadStatus.COMPLETED) 0L
                else (spec.sizeBytes - p.downloaded.coerceIn(0L, spec.sizeBytes)).coerceAtLeast(0L)
            }
        }
        val text = if (remaining > 0L) {
            "جارٍ تنزيل نموذج Gemma 4 E2B… $pct% • متبقٍ ${ModelFileState.mbLabel(remaining)}"
        } else {
            "جارٍ التحقق من نموذج Gemma 4 E2B… $pct%"
        }
        ModelDownloadService.updateTask(appContext, ModelDownloadService.TASK_MODELS, pct, text)
    }

    private fun aggregatePercent(files: List<ModelFileSpec>): Int {
        val total = files.sumOf { it.sizeBytes }.coerceAtLeast(1L)
        var done = 0L
        for (spec in files) {
            val p = prog[spec.id] ?: continue
            done += when (p.status) {
                DownloadStatus.COMPLETED -> spec.sizeBytes
                DownloadStatus.PREPARING, DownloadStatus.DOWNLOADING, DownloadStatus.VERIFYING, DownloadStatus.PAUSED -> p.downloaded.coerceIn(0, spec.sizeBytes)
                else -> 0L
            }
        }
        return ((done * 100) / total).toInt().coerceIn(0, 100)
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(512 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun publish() {
        val states: List<ModelFileState>
        val setup: SetupState
        synchronized(lock) {
            states = manifest.files.map { spec ->
                val p = prog[spec.id] ?: Prog()
                ModelFileState(
                    spec = spec, status = p.status,
                    downloadedBytes = if (p.status == DownloadStatus.COMPLETED) spec.sizeBytes else p.downloaded.coerceIn(0, spec.sizeBytes),
                    speedBps = p.speed, etaSec = p.eta, error = p.error
                )
            }
            val files = manifest.setupFiles()
            val total = files.sumOf { it.sizeBytes }
            var downloaded = 0L
            var speed = 0L
            var allDone = true
            var busy = false
            var preparing = false
            var completed = 0
            var anyWaiting = false
            for (spec in files) {
                val p = prog[spec.id] ?: Prog()
                when (p.status) {
                    DownloadStatus.COMPLETED -> { downloaded += spec.sizeBytes; completed++ }
                    DownloadStatus.PREPARING -> { downloaded += p.downloaded.coerceIn(0, spec.sizeBytes); allDone = false; busy = true; preparing = true }
                    DownloadStatus.DOWNLOADING, DownloadStatus.VERIFYING -> { downloaded += p.downloaded.coerceIn(0, spec.sizeBytes); speed += p.speed; allDone = false; busy = true }
                    DownloadStatus.PAUSED -> { downloaded += p.downloaded.coerceIn(0, spec.sizeBytes); allDone = false }
                    DownloadStatus.WAITING_WIFI -> { allDone = false; anyWaiting = true }
                    else -> allDone = false
                }
            }
            val jobBusy = downloadJob?.isActive == true
            if (jobBusy && !anyWaiting) busy = busy || states.any { it.status == DownloadStatus.PREPARING || it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.VERIFYING }
            val eta = if (speed > 2048 && total > downloaded) ((total - downloaded) / speed).coerceAtMost(86_400L).toInt() else -1
            setup = SetupState(
                model = AnalysisModel.GEMMA4,
                advice = advice,
                totalBytes = total, downloadedBytes = downloaded, speedBps = speed, etaSec = eta,
                allDone = allDone && total > 0, busy = busy,
                waitingForWifi = (waitingForWifi || anyWaiting) && !allDone,
                wifiOnly = wifiOnly, storageError = storageError, preparing = preparing,
                completedCount = completed, filesCount = files.size,
                setupCompleted = setupCompleted, setupSkipped = setupSkipped,
                freeSpaceGb = runCatching { root.usableSpace / (1024.0 * 1024.0 * 1024.0) }.getOrDefault(0.0),
                modelVersion = MODEL_VERSION
            )
        }
        _fileStates.value = states
        _setup.value = setup
    }

    companion object {
        private const val TAG_MODELS = "QiwamModels"
        const val MODEL_VERSION = "2026-12-22-r5"
        /** ملفات ONNX مدمجة داخل APK (assets/models) تُجهَّز محلياً إلى smart_models/shared بلا إنترنت. */
        val BUNDLED_ASSETS: Map<String, String> = mapOf(
            "segmentation" to "models/foodseg_deeplab_r50_int8.onnx"
        )
    }
}
