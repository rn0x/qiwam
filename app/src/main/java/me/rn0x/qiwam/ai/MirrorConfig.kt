package me.rn0x.qiwam.ai

import android.content.Context
import java.io.File
import java.net.URI

/**
 * المرحلة 51 — مرايا التنزيل:
 * - المرايا المدمجة تأتي من `model_manifest.json` (`urls[]`) ومن `SpeechModelManager.URLS`.
 * - بجانبها يمكن للمالك/المستخدم إضافة مرايا خاصة به **بلا إعادة بناء التطبيق** عبر ملف نصي:
 *   `smart_models/mirrors.txt` في مجلد التطبيق على الذاكرة (سطر لكل مدخل):
 *     - `https://mirror.example.com` ← نطاق مرآة يعكس مسارات Hugging Face نفسها
 *       (مثال: `https://mirror.example.com/google/gemma-4-E2B-it-qat-q4_0-gguf/resolve/main/gemma-4-E2B_q4_0-it.gguf`).
 *     - `https://mirror.example.com/files/model.gguf` ← رابط مباشر لملف محدد يُستخدم فقط عند تنزيل الملف نفسه.
 * - الأسطر الفارغة والمبدوءة بـ `#` تُتجاهل. الترتيب: الروابط الأصلية (الأساسي ثم المرآة المدمجة) ثم مرايا الملف، بلا تكرار.
 * - كل الروابط تُفحص بالحجم والبصمة SHA-256 نفسها، فالمرآة الخاطئة لا تُقبل أبداً.
 */
object MirrorConfig {
    const val FILE_NAME = "mirrors.txt"
    private const val MAX_ENTRIES = 20
    private val DIRECT_EXTENSIONS = listOf(".gguf", ".bin", ".onnx")

    /** مسار الملف القابل للتحرير: Android/data/me.rn0x.qiwam/files/smart_models/mirrors.txt */
    fun file(context: Context): File {
        val app = context.applicationContext
        val base = app.getExternalFilesDir(null) ?: app.filesDir
        return File(base, "smart_models/$FILE_NAME")
    }

    /** يقرأ المدخلات المخصصة من الملف (فارغ إن لم يوجد). */
    fun readEntries(context: Context): List<String> = runCatching {
        val f = file(context)
        if (!f.isFile) emptyList() else f.readLines(Charsets.UTF_8)
    }.getOrDefault(emptyList())

    fun parseLines(text: String): List<String> =
        text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.take(MAX_ENTRIES)

    /**
     * يوسّع قائمة روابط ملف واحد: الأصلية أولاً ثم مرايا المستخدم المناسبة لهذا الملف.
     * دالة نقية قابلة للاختبار على JVM.
     */
    fun expand(originalUrls: List<String>, fileName: String, mirrorLines: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        for (u in originalUrls) {
            val t = u.trim()
            if (t.isNotEmpty()) out.add(t)
        }
        if (fileName.isBlank()) return out.toList()
        for (line in parseLines(mirrorLines.joinToString("\n"))) {
            if (!line.startsWith("https://") && !line.startsWith("http://")) continue
            val path = runCatching { URI(line).rawPath }.getOrNull().orEmpty()
            val looksDirect = DIRECT_EXTENSIONS.any { path.endsWith(it, ignoreCase = true) }
            if (looksDirect) {
                // رابط مباشر لملف محدد: يُستخدم فقط مع نفس اسم الملف
                if (path.substringAfterLast('/').equals(fileName, ignoreCase = true)) out.add(line)
                continue
            }
            // نطاق مرآة/قاعدة: يعكس مسارات الروابط الأصلية نفسها
            val base = line.trimEnd('/')
            for (u in originalUrls) {
                val rawPath = runCatching { URI(u.trim()).rawPath }.getOrNull().orEmpty()
                if (rawPath.isBlank() || rawPath == "/") continue
                out.add(base + rawPath)
            }
        }
        return out.toList()
    }
}
