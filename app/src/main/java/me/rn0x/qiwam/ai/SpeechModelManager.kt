package me.rn0x.qiwam.ai

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.Locale
import kotlin.math.roundToInt
import me.rn0x.qiwam.services.ModelDownloadService

enum class SpeechModelStatus { NOT_DOWNLOADED, DOWNLOADING, READY, ERROR, PAUSED }

data class SpeechModelState(
    val status: SpeechModelStatus = SpeechModelStatus.NOT_DOWNLOADED,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = SpeechModelManager.SIZE_BYTES,
    val speedBps: Long = 0L,
    val error: String? = null
) {
    val progress: Float get() = if (totalBytes <= 0L) 0f else (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
    val percent: Int get() = (progress * 100f).roundToInt().coerceIn(0, 100)
    val downloadedLabel: String get() = mbLabel(downloadedBytes)
    val totalLabel: String get() = mbLabel(totalBytes)
    val speedLabel: String get() = if (speedBps > 0) "${mbLabel(speedBps)}/ث" else ""
    val ready: Boolean get() = status == SpeechModelStatus.READY
}

internal fun mbLabel(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> String.format(Locale.US, "%.2f GB", bytes / 1_000_000_000.0)
    bytes >= 1_000_000L -> String.format(Locale.US, "%.0f MB", bytes / 1_000_000.0)
    bytes >= 1_000L -> String.format(Locale.US, "%.0f KB", bytes / 1_000.0)
    else -> "$bytes B"
}

/**
 * مدير تجهيز نموذج تحويل الصوت المحلي (whisper.cpp ggml-small-q5_1، ~190MB، MIT).
 * المرحلة 51:
 * - على نسخ متجر Play تُنسخ الحزمة تلقائياً من Play Asset Delivery (`whisper_small` — fast-follow) بلا إنترنت
 *   إن كانت مثبتة، أو تُجلب من المتجر عند الطلب؛ ثم تُحذف الحزمة.
 * - على التثبيت اليدوي (أو عند فشل الحزم) يُنزَّل من روابط متعددة بالترتيب: Hugging Face ثم المرآة،
 *   مع استئناف Range والتحقق من الحجم وبصمة SHA-256، ويعمل بعدها دون إنترنت بالكامل.
 * - النموذج اختياري: بدونه يبقى الوصف النصي والصور والجداول تعمل.
 */
class SpeechModelManager(context: Context) {

    private val appContext = context.applicationContext
    private val root: File = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "smart_models/whisper").apply { mkdirs() }
    private val finalFile: File = File(root, FILE_NAME)
    private val partFile: File = File(root, "$FILE_NAME.part")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val meta = appContext.getSharedPreferences("qiwam_speech_meta", Context.MODE_PRIVATE)
    private val assetDelivery: AssetPackDelivery = AssetPackDelivery.forPlay(appContext)

    private val _state = MutableStateFlow(computeInitialState())
    val state: StateFlow<SpeechModelState> = _state.asStateFlow()

    private val lock = Any()
    @Volatile private var running = false
    private var downloadJob: Job? = null
    @Volatile private var activeCancel: AtomicBoolean? = null
    @Volatile private var activeConn: HttpURLConnection? = null
    @Volatile private var activeConnFlag: AtomicBoolean? = null

    init {
        // نسخ Play: حزمة Whisper (fast-follow) تكون منزَّلة مسبقاً؛ ننسخها في الخلفية بلا إنترنت لتصبح جاهزة تلقائياً.
        if (!_state.value.ready && assetDelivery.hasTarget(AssetPackCatalog.TARGET_WHISPER)) {
            scope.launch {
                var start = false
                synchronized(lock) {
                    if (!running && !_state.value.ready) {
                        running = true
                        start = true
                    }
                }
                if (!start) return@launch
                var ok = false
                try {
                    ok = deliverFromPacks(fetchIfMissing = false)
                } catch (_: Throwable) {
                    ok = false
                } finally {
                    synchronized(lock) { running = false }
                }
                if (ok) {
                    _state.value = SpeechModelState(SpeechModelStatus.READY, SIZE_BYTES, SIZE_BYTES)
                } else if (!_state.value.ready) {
                    refresh()
                }
            }
        }
    }

    private fun computeInitialState(): SpeechModelState {
        if (isModelValid(finalFile)) return SpeechModelState(SpeechModelStatus.READY, SIZE_BYTES, SIZE_BYTES)
        val part = if (partFile.exists()) partFile.length().coerceIn(0L, SIZE_BYTES) else 0L
        return SpeechModelState(SpeechModelStatus.NOT_DOWNLOADED, part, SIZE_BYTES)
    }

    private fun isModelValid(file: File): Boolean {
        if (!file.exists() || file.length() != SIZE_BYTES) return false
        // بعد أول تحقق ناجح للبصمة نخزّن علامة مع تاريخ تعديل الملف لنعتمد عليها في الإقلاعات التالية
        val stamp = "${file.length()}:${file.lastModified()}"
        if (meta.getString(KEY_VERIFIED, null) == stamp) return true
        val ok = runCatching { sha256(file) == SHA256 }.getOrDefault(false)
        if (ok) meta.edit().putString(KEY_VERIFIED, stamp).apply()
        return ok
    }

    fun refresh() {
        if (running) return
        _state.value = computeInitialState()
    }

    /** ملف النموذج الصالح أو null. */
    fun readyModelFile(): File? = finalFile.takeIf { it.exists() && it.length() == SIZE_BYTES && _state.value.ready }

    private suspend fun deliverFromPacks(fetchIfMissing: Boolean, onProgress: (Long, Long) -> Unit = { _, _ -> }): Boolean {
        if (!assetDelivery.hasTarget(AssetPackCatalog.TARGET_WHISPER)) return false
        val ok = assetDelivery.deliver(
            target = AssetPackCatalog.TARGET_WHISPER,
            destDir = root,
            destFileName = FILE_NAME,
            expectedSize = SIZE_BYTES,
            expectedSha256 = SHA256,
            fetchIfMissing = fetchIfMissing,
            onProgress = onProgress
        )
        if (ok) {
            meta.edit().putString(KEY_VERIFIED, "${finalFile.length()}:${finalFile.lastModified()}").apply()
        }
        return ok
    }

    /** إيقاف مؤقت للتنزيل مع الاحتفاظ بالجزء المنزَّل للاستئناف لاحقاً بـ Range. */
    fun pauseDownload() {
        synchronized(lock) {
            if (!running) return
            val flag = activeCancel ?: return
            flag.set(true)
            // نحرّر القفل فوراً حتى يمكن للمستخدم الاستئناف مباشرة دون انتظار انتهاء المهمة القديمة
            running = false
            activeCancel = null
        }
        val st = _state.value
        if (!st.ready) {
            _state.value = st.copy(
                status = SpeechModelStatus.PAUSED,
                speedBps = 0L,
                downloadedBytes = if (partFile.exists()) partFile.length().coerceIn(0L, SIZE_BYTES) else st.downloadedBytes
            )
        }
        runCatching { activeConn?.disconnect() }
        downloadJob?.cancel()
        downloadJob = null
    }

    /** يبدأ/يستكمل تجهيز النموذج في الخلفية (لا يُنشئ نسخة ثانية). */
    fun startDownload() {
        if (_state.value.ready) return
        val flag = AtomicBoolean(false)
        var previous: Job? = null
        synchronized(lock) {
            if (running) return
            previous = downloadJob
            running = true
            activeCancel = flag
        }
        previous?.cancel()
        _state.value = _state.value.copy(status = SpeechModelStatus.DOWNLOADING, error = null, speedBps = 0L)
        val startPct = _state.value.percent
        ModelDownloadService.startTask(
            appContext, ModelDownloadService.TASK_SPEECH, startPct,
            "جارٍ تنزيل نموذج الصوت Whisper… $startPct%"
        )
        downloadJob = scope.launch {
            try {
                val free = runCatching { root.usableSpace }.getOrDefault(Long.MAX_VALUE)
                val need = SIZE_BYTES - (if (partFile.exists()) partFile.length() else 0L)
                if (free in 0 until need + MIN_FREE_AFTER) {
                    if (!flag.get()) {
                        _state.value = _state.value.copy(
                            status = SpeechModelStatus.ERROR,
                            error = "المساحة الحرة غير كافية لتنزيل نموذج الصوت (يلزم ~${mbLabel(SIZE_BYTES)})."
                        )
                    }
                    return@launch
                }
                // 1) حِزَم أصول Play (نسخ فوري إن كانت الحزمة مثبتة، أو جلب من المتجر) — بلا حاجة لرابط خارجي.
                var lastPackEmit = 0L
                val packed = runCatching {
                    deliverFromPacks(fetchIfMissing = true) { done, total ->
                        val now = System.currentTimeMillis()
                        if (!flag.get() && (now - lastPackEmit >= 300L || done >= total)) {
                            lastPackEmit = now
                            emitProgress(done, 0L)
                        }
                    }
                }.getOrDefault(false)
                if (packed) {
                    if (!flag.get()) _state.value = SpeechModelState(SpeechModelStatus.READY, SIZE_BYTES, SIZE_BYTES)
                    return@launch
                }
                // 2) مسار HTTP المباشر: الرابط الأساسي ثم المرايا بالترتيب.
                downloadLoop(flag)
                if (flag.get()) return@launch
                if (partFile.exists() && partFile.length() == SIZE_BYTES) {
                    val hash = sha256(partFile)
                    if (flag.get()) return@launch
                    if (hash == SHA256) {
                        if (finalFile.exists()) finalFile.delete()
                        if (!partFile.renameTo(finalFile)) {
                            partFile.copyTo(finalFile, overwrite = true)
                            partFile.delete()
                        }
                        meta.edit().putString(KEY_VERIFIED, "${finalFile.length()}:${finalFile.lastModified()}").apply()
                        _state.value = SpeechModelState(SpeechModelStatus.READY, SIZE_BYTES, SIZE_BYTES)
                    } else {
                        partFile.delete()
                        _state.value = SpeechModelState(
                            SpeechModelStatus.ERROR, 0L, SIZE_BYTES,
                            error = "فشل التحقق من ملف النموذج (بصمة غير مطابقة). أعد المحاولة."
                        )
                    }
                } else if (!flag.get()) {
                    _state.value = _state.value.copy(
                        status = SpeechModelStatus.ERROR,
                        error = _state.value.error ?: "انقطع التنزيل — اضغط «متابعة التنزيل»."
                    )
                }
            } catch (ce: CancellationException) {
                if (!flag.get()) {
                    val st = _state.value
                    if (!st.ready) _state.value = st.copy(status = SpeechModelStatus.PAUSED, speedBps = 0L)
                }
                throw ce
            } catch (t: Throwable) {
                if (flag.get()) return@launch
                _state.value = _state.value.copy(
                    status = SpeechModelStatus.ERROR,
                    speedBps = 0L,
                    error = "تعذّر تنزيل النموذج: ${t.message ?: "تحقّق من الاتصال"}"
                )
            } finally {
                val wasCurrent = synchronized(lock) {
                    if (activeConnFlag === flag) {
                        activeConn = null
                        activeConnFlag = null
                    }
                    if (activeCancel === flag) {
                        running = false
                        activeCancel = null
                        downloadJob = null
                        true
                    } else false
                }
                if (wasCurrent) ModelDownloadService.stopTask(appContext, ModelDownloadService.TASK_SPEECH)
            }
        }
    }

    /** تحديث حالة التنزيل + إشعار التقدّم الموحّد (يُستدعى من مساري Play Asset Delivery وHTTP). */
    private fun emitProgress(downloaded: Long, speedBps: Long) {
        val bounded = downloaded.coerceIn(0L, SIZE_BYTES)
        _state.value = _state.value.copy(
            status = SpeechModelStatus.DOWNLOADING,
            downloadedBytes = bounded,
            speedBps = speedBps,
            error = null
        )
        val pct = _state.value.percent
        val remaining = (SIZE_BYTES - bounded).coerceAtLeast(0L)
        ModelDownloadService.updateTask(
            appContext, ModelDownloadService.TASK_SPEECH, pct,
            "جارٍ تنزيل نموذج الصوت Whisper… $pct% • متبقٍ ${mbLabel(remaining)}"
        )
    }

    /**
     * تنزيل مباشر مع استئناف Range عبر قائمة الروابط (الأساسي ثم المرايا):
     * عند فشل الرابط (404/403/401) ننتقل فوراً للرابط التالي، ومع أخطاء الشبكة المؤقتة نعيد المحاولة.
     */
    private suspend fun downloadLoop(flag: AtomicBoolean) {
        if (partFile.exists() && partFile.length() >= SIZE_BYTES) return
        var lastError: String? = null
        val urls = MirrorConfig.expand(URLS, FILE_NAME, MirrorConfig.readEntries(appContext))
        for (url in urls) {
            var skipUrl = false
            for (attempt in 1..MAX_ATTEMPTS_PER_URL) {
                if (partFile.exists() && partFile.length() >= SIZE_BYTES) return
                var conn: HttpURLConnection? = null
                try {
                    if (flag.get()) throw CancellationException("paused")
                    val existing = if (partFile.exists()) partFile.length() else 0L
                    if (existing >= SIZE_BYTES) return
                    conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 30_000
                        readTimeout = 45_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Qiwam/1.0 (Android; local speech model download)")
                        if (existing > 0L) setRequestProperty("Range", "bytes=$existing-")
                    }
                        if (flag.get()) throw CancellationException("paused")
                        activeConn = conn
                        activeConnFlag = flag
                        val code = conn.responseCode
                        if (code == HttpURLConnection.HTTP_PARTIAL || code == HttpURLConnection.HTTP_OK) {
                        val append = code == HttpURLConnection.HTTP_PARTIAL && partFile.exists() && partFile.length() > 0L
                        if (!append && partFile.exists()) partFile.delete()
                        val baseTotal = if (append) partFile.length() else 0L
                        FileOutputStream(partFile, append).use { out ->
                            conn.inputStream.use { ins ->
                                val buf = ByteArray(64 * 1024)
                                var total = baseTotal
                                var lastEmit = 0L
                                var lastBytes = total
                                var lastTime = System.currentTimeMillis()
                                emitProgress(total, 0L)
                                while (true) {
                                    if (flag.get()) throw CancellationException("paused")
                                    val n = ins.read(buf)
                                    if (n < 0) break
                                    out.write(buf, 0, n)
                                    total += n
                                    val now = System.currentTimeMillis()
                                    if (now - lastEmit >= 400L) {
                                        val dt = (now - lastTime).coerceAtLeast(1L)
                                        val speed = ((total - lastBytes) * 1000L / dt).coerceAtLeast(0L)
                                        if (!flag.get()) emitProgress(total.toLong(), speed)
                                        lastEmit = now
                                        lastBytes = total
                                        lastTime = now
                                    }
                                }
                                if (!flag.get()) emitProgress(total.toLong(), 0L)
                            }
                        }
                        if (flag.get()) throw CancellationException("paused")
                        if (partFile.length() >= SIZE_BYTES) return
                        // اكتمل الاتصال قبل اكتمال الملف → نحاول الاستئناف
                        lastError = "انقطع التنزيل — جارٍ المتابعة…"
                        _state.value = _state.value.copy(error = lastError)
                    } else if (code == 416) {
                        // Range غير مقبول (الملف مكتمل غالباً)
                        return
                    } else {
                        val msg = "HTTP $code"
                        if (code == 404 || code == 403 || code == 401) {
                            lastError = "رابط الخادم غير متاح (HTTP $code)"
                            skipUrl = true
                        } else {
                            lastError = "خطأ من الخادم ($code) — جارٍ إعادة المحاولة…"
                        }
                        _state.value = _state.value.copy(error = lastError)
                    }
                } catch (t: Throwable) {
                    if (t is CancellationException || flag.get()) throw CancellationException("paused")
                    val msg = t.message.orEmpty()
                    lastError = when {
                        msg.startsWith("timeout", true) || msg.contains("timed out", true) ->
                            "انتهت مهلة الاتصال بالخادم — تحقّق من الشبكة وأعد المحاولة"
                        else -> "تعذّر التنزيل: ${t.message ?: "تحقّق من الاتصال"} — جارٍ إعادة المحاولة…"
                    }
                    _state.value = _state.value.copy(
                        status = SpeechModelStatus.DOWNLOADING,
                        error = lastError
                    )
                } finally {
                    if (activeConnFlag === flag && activeConn === conn) {
                        activeConn = null
                        activeConnFlag = null
                    }
                    runCatching { conn?.disconnect() }
                }
                if (partFile.exists() && partFile.length() >= SIZE_BYTES) return
                if (skipUrl) break
                if (attempt < MAX_ATTEMPTS_PER_URL) delay(1200L)
            }
            if (partFile.exists() && partFile.length() >= SIZE_BYTES) return
        }
        if (lastError != null && !(partFile.exists() && partFile.length() >= SIZE_BYTES)) {
            _state.value = _state.value.copy(error = lastError)
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { ins ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val FILE_NAME = "ggml-small-q5_1.bin"
        const val SIZE_BYTES = 190_085_487L
        const val SHA256 = "ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb"
        const val URL_MAIN = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/$FILE_NAME"
        /** مرآة عامة لـ Hugging Face تُجرَّب تلقائياً إذا فشل الرابط الأساسي. */
        const val URL_MIRROR = "https://hf-mirror.com/ggerganov/whisper.cpp/resolve/main/$FILE_NAME"
        /** قائمة الروابط بالترتيب: الأساسي ثم المرايا. */
        val URLS: List<String> = listOf(URL_MAIN, URL_MIRROR)
        const val TITLE_AR = "نموذج تحويل الصوت إلى نص — Whisper Small"
        const val SUBTITLE_AR = "عربي/متعدد اللغات • ggml-small-q5_1 • MIT • يُنزَّل مرة واحدة"
        const val LICENSE = "MIT"
        const val SIZE_LABEL = "190 MB"
        private const val KEY_VERIFIED = "whisper_small_q5_1_verified"
        private const val MIN_FREE_AFTER = 150L * 1024 * 1024
        private const val MAX_ATTEMPTS_PER_URL = 2
    }
}
