package me.rn0x.qiwam.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.random.Random

/**
 * إدارة الصور الداخلية: استيراد من المعرض/الكاميرا بضغط آمن، قراءة بأحجام مناسبة،
 * وإنشاء صورة وجبة تجريبية مرسومة محلياً (بدون حقوق خارجية).
 */
object ImageStore {

    fun imagesDir(context: Context): File = File(context.applicationContext.filesDir, "images").apply { mkdirs() }

    suspend fun importUri(context: Context, uri: Uri, prefix: String = "img", maxDim: Int = 1600): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.applicationContext.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                val (w, h) = bounds.outWidth to bounds.outHeight
                if (w <= 0 || h <= 0) return@runCatching null
                var sample = 1
                while (maxOf(w, h) / sample > maxDim * 2) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    ?: return@runCatching null
                val scaled = scaleDown(decoded, maxDim)
                val file = saveBitmap(context, scaled, prefix)
                if (scaled !== decoded) scaled.recycle()
                decoded.recycle()
                file.absolutePath
            }.getOrNull()
        }

    suspend fun importFile(context: Context, source: File, prefix: String = "img", maxDim: Int = 1600): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val decoded = decodeSampled(source, maxDim * 2) ?: return@runCatching null
                val scaled = scaleDown(decoded, maxDim)
                val file = saveBitmap(context, scaled, prefix)
                if (scaled !== decoded) scaled.recycle()
                decoded.recycle()
                file.absolutePath
            }.getOrNull()
        }

    fun decodeSampled(file: File, maxDim: Int): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }.getOrNull()
    }

    fun decodeFile(file: File, maxDim: Int = 1600): Bitmap? = decodeSampled(file, maxDim)

    private fun scaleDown(source: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(source.width, source.height)
        if (maxSide <= maxDim) return source
        val ratio = maxDim.toFloat() / maxSide
        val w = (source.width * ratio).toInt().coerceAtLeast(1)
        val h = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    private fun saveBitmap(context: Context, bitmap: Bitmap, prefix: String): File {
        val dir = imagesDir(context)
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        return file
    }

    fun deleteFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).takeIf { it.exists() && it.isFile }?.delete() }
    }
}
