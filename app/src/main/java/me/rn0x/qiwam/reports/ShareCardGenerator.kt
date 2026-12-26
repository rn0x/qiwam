package me.rn0x.qiwam.reports

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.TextPaint
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.rn0x.qiwam.R
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.core.util.ImageStore
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** تصاميم بطاقة مشاركة وجبة تحليل الصورة (الصورة تظهر كاملة دون قص في كل التصاميم). */
enum class MealShareStyle(val label: String, val description: String) {
    FULL_PHOTO("الصورة كاملة (علامة مائية)", "الصورة الأصلية كاملة بأبعادها مع الشعار والسعرات والماكروز فقط"),
    SQUARE_CARD("مربعة أنيقة", "الصورة كاملة على خلفية أنيقة مع السعرات والماكروز"),
    DETAILED_CARD("بطاقة مفصّلة", "الصورة كاملة مع لوحة السعرات والماكروز وقائمة المكوّنات")
}

data class ShareMealItem(val name: String, val grams: Double, val calories: Double)

data class ShareMealData(
    val dishName: String,
    val items: List<ShareMealItem>,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val dateLabel: String,
    val imagePath: String? = null,
    val sourceLabel: String = ""
)

data class ShareStepsData(
    val steps: Int,
    val goal: Int,
    val distanceKm: Double,
    val activeMinutes: Int,
    val caloriesBurned: Int,
    val dateLabel: String,
    val hourly: List<Int> = emptyList()
)

data class ShareWeightData(
    val currentKg: Double,
    val targetKg: Double,
    val startKg: Double?,
    val points: List<Pair<String, Double>>,
    val forecastDateLabel: String?,
    val dateLabel: String
)

data class ShareAchievementData(
    val title: String,
    val description: String,
    val points: Int,
    val levelLabel: String,
    val streak: Int,
    val userName: String,
    val dateLabel: String
)

/**
 * يولّد بطاقات مشاركة (4:5) بشعار التطبيق وهوية قِوام:
 * وجبة، خطوات، وزن، إنجاز. كل الرسم محلي عبر Canvas دون أي خدمة خارجية.
 */
class ShareCardGenerator(private val context: Context) {

    private val W = 1080
    private val H = 1350
    private val appContext = context.applicationContext
    private val shareDir: File get() = File(appContext.cacheDir, "share").apply { mkdirs() }

    suspend fun createMealCard(
        data: ShareMealData,
        style: MealShareStyle = MealShareStyle.FULL_PHOTO
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            when (style) {
                MealShareStyle.FULL_PHOTO -> renderFullPhotoMealCard(data)
                MealShareStyle.SQUARE_CARD -> renderSquareMealCard(data)
                MealShareStyle.DETAILED_CARD -> renderDetailedMealCard(data)
            }
        }.getOrNull()
    }

    private fun decodeMealBitmap(imagePath: String?, maxDim: Int): Bitmap? =
        imagePath?.takeIf { it.isNotBlank() }?.let { ImageStore.decodeFile(File(it), maxDim) }

    /** خلفية من الصورة نفسها (تعبئة للشاشة مع بقاء الصورة الأصلية كاملة في المقدمة). */
    private fun drawCover(canvas: Canvas, bmp: Bitmap, rect: RectF) {
        val srcRatio = bmp.width.toFloat() / bmp.height
        val dstRatio = rect.width() / rect.height()
        val src: RectF
        if (srcRatio > dstRatio) {
            val cw = bmp.height * dstRatio
            val l = (bmp.width - cw) / 2f
            src = RectF(l, 0f, l + cw, bmp.height.toFloat())
        } else {
            val ch = bmp.width / dstRatio
            val t = (bmp.height - ch) / 2f
            src = RectF(0f, t, bmp.width.toFloat(), t + ch)
        }
        val srcInt = android.graphics.Rect(src.left.toInt(), src.top.toInt(), src.right.toInt(), src.bottom.toInt())
        canvas.drawBitmap(bmp, srcInt, rect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }

    /** الصورة كاملة (Fit) دون أي قص، بزوايا دائرية وظل خفيف داخل المساحة المحددة. */
    private fun drawFramedPhoto(canvas: Canvas, bmp: Bitmap, area: RectF, radius: Float) {
        val scale = minOf(area.width() / bmp.width, area.height() / bmp.height)
        val dw = bmp.width * scale
        val dh = bmp.height * scale
        val dst = RectF(
            area.centerX() - dw / 2f, area.centerY() - dh / 2f,
            area.centerX() + dw / 2f, area.centerY() + dh / 2f
        )
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x66001A15
            maskFilter = BlurMaskFilter(26f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRoundRect(RectF(dst.left + 6f, dst.top + 10f, dst.right - 6f, dst.bottom + 10f), radius, radius, shadow)
        val clip = Path().apply { addRoundRect(dst, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)
        canvas.drawBitmap(bmp, null, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        canvas.restore()
        canvas.drawRoundRect(dst, radius, radius, stroke(Color.argb(120, 255, 255, 255), 2.2f))
    }

    /** لوحة الصورة في البطاقة المفصّلة: خلفية داكنة من الصورة نفسها + الصورة كاملة موسّطة. */
    private fun drawContainedPhoto(canvas: Canvas, bmp: Bitmap, rect: RectF) {
        val panelRadius = 30f
        val panel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(0xFF124B40.toInt(), 0xFF082F27.toInt()), null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, panelRadius, panelRadius, panel)
        val clip = Path().apply { addRoundRect(rect, panelRadius, panelRadius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)
        drawCover(canvas, bmp, rect)
        canvas.drawRect(rect, fill(Color.argb(130, 3, 24, 19)))
        canvas.restore()
        canvas.drawRoundRect(rect, panelRadius, panelRadius, stroke(Color.argb(60, 255, 255, 255), 1.5f))
        val area = RectF(rect.left + 10f, rect.top + 10f, rect.right - 10f, rect.bottom - 10f)
        drawFramedPhoto(canvas, bmp, area, 22f)
    }

    private fun drawPhotoBrandMark(canvas: Canvas, right: Float, top: Float, u: Float) {
        val markSize = 64f * u
        val pillH = markSize + 16f * u
        val pillW = markSize + 12f * u + 140f * u + 24f * u
        val rect = RectF(right - pillW, top, right, top + pillH)
        val r = pillH / 2f
        canvas.drawRoundRect(rect, r, r, fill(Color.argb(112, 4, 28, 23)))
        canvas.drawRoundRect(rect, r, r, stroke(Color.argb(70, 255, 255, 255), 1.2f * u))
        BrandDraw.drawMark(canvas, rect.left + 8f * u, top + 8f * u, markSize, withBackground = true)
        drawRightText(canvas, "قِوام", BrandDraw.textPaint(appContext, 34f * u, Color.WHITE, "extrabold"), right - 16f * u, top + 11f * u, 140f * u, maxLines = 1)
        val latin = BrandDraw.textPaint(appContext, 14f * u, BrandDraw.LIME, "bold").apply { letterSpacing = 0.16f }
        drawRightText(canvas, "QIWAM", latin, right - 16f * u, top + 50f * u, 140f * u, maxLines = 1)
    }

    /** شريط زجاجي داكن فوق الصورة: السعرات + البروتين + الكارب + الدهون فقط (علامة مائية). */
    private fun drawPhotoStatsBar(canvas: Canvas, left: Float, top: Float, width: Float, height: Float, data: ShareMealData, u: Float) {
        val rect = RectF(left, top, left + width, top + height)
        val r = minOf(34f * u, height / 2f)
        canvas.drawRoundRect(rect, r, r, fill(Color.argb(138, 4, 28, 23)))
        canvas.drawRoundRect(rect, r, r, stroke(Color.argb(80, 255, 255, 255), 1.4f * u))
        val cells = listOf(
            MacroCell(Fmt.int(data.calories.roundToInt()), "سعرة", BrandDraw.CALORIE, R.drawable.ic_macro_calories, Color.WHITE),
            MacroCell("${Fmt.int(data.protein.roundToInt())} غ", "بروتين", BrandDraw.LIME, R.drawable.ic_macro_protein, 0xFF063B31.toInt()),
            MacroCell("${Fmt.int(data.carbs.roundToInt())} غ", "كارب", BrandDraw.CARBS, R.drawable.ic_macro_carbs, 0xFF3A2A00.toInt()),
            MacroCell("${Fmt.int(data.fat.roundToInt())} غ", "دهون", BrandDraw.FAT, R.drawable.ic_macro_fat, Color.WHITE)
        )
        val cellW = width / 4f
        val badgeSize = minOf(38f * u, height * 0.32f)
        val badgeTop = top + height * 0.11f
        val valuePaint = BrandDraw.textPaint(appContext, 30f * u, Color.WHITE, "extrabold")
        val labelPaint = BrandDraw.textPaint(appContext, 17f * u, Color.argb(208, 255, 255, 255), "medium")
        cells.forEachIndexed { i, cell ->
            val right = rect.right - i * cellW
            val cx = right - cellW / 2f
            val badgeRect = RectF(cx - badgeSize / 2f, badgeTop, cx + badgeSize / 2f, badgeTop + badgeSize)
            canvas.drawRoundRect(badgeRect, badgeSize * 0.3f, badgeSize * 0.3f, fill(cell.color))
            drawMacroIcon(canvas, cell.iconRes, cx, badgeRect.centerY(), badgeSize * 0.58f, cell.iconOn)
            BrandDraw.drawTextCentered(canvas, cell.value, valuePaint, cx, top + height * 0.44f, cellW - 10f * u, maxLines = 1)
            BrandDraw.drawTextCentered(canvas, cell.label, labelPaint, cx, top + height * 0.74f, cellW - 10f * u, maxLines = 1)
            if (i < 3) {
                val x = right - cellW
                canvas.drawLine(x, top + height * 0.24f, x, top + height * 0.76f, stroke(Color.argb(44, 255, 255, 255), 1.2f * u))
            }
        }
    }

    /** النمط 1: الصورة الأصلية كاملة بأبعادها + علامة مائية فقط (الشعار والسعرات والماكروز). */
    private fun renderFullPhotoMealCard(data: ShareMealData): File? {
        val src = decodeMealBitmap(data.imagePath, 2560) ?: return renderDetailedMealCard(data)
        val w = src.width
        val h = src.height
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawBitmap(src, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            val u = (maxOf(w, h) / 1600f).coerceIn(0.5f, 1.6f)
            val pad = 36f * u
            val scrimH = 240f * u
            val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, h - scrimH, 0f, h.toFloat(),
                    intArrayOf(Color.TRANSPARENT, Color.argb(140, 2, 20, 16), Color.argb(224, 2, 20, 16)),
                    floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, h - scrimH, w.toFloat(), h.toFloat(), scrim)
            val topScrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, 130f * u,
                    intArrayOf(Color.argb(120, 2, 20, 16), Color.TRANSPARENT), null, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), 130f * u, topScrim)
            drawPhotoBrandMark(canvas, w - pad, 28f * u, u)
            val barH = 126f * u
            drawPhotoStatsBar(canvas, pad, h - 30f * u - barH, w - pad * 2f, barH, data, u)
            return save(bitmap, "meal_photo", jpeg = true)
        } finally {
            src.recycle()
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    /** النمط 2: بطاقة مربعة 1080×1080 — الصورة كاملة على خلفية أنيقة + شريط السعرات والماكروز. */
    private fun renderSquareMealCard(data: ShareMealData): File? {
        val size = 1080
        val src = decodeMealBitmap(data.imagePath, 2200)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            if (src != null) {
                drawCover(canvas, src, RectF(0f, 0f, size.toFloat(), size.toFloat()))
                canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), fill(Color.argb(152, 2, 22, 17)))
                val topScrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, 180f,
                        intArrayOf(Color.argb(170, 2, 20, 16), Color.TRANSPARENT), null, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, size.toFloat(), 180f, topScrim)
                drawPhotoBrandMark(canvas, size - 40f, 34f, 1f)
                drawFramedPhoto(canvas, src, RectF(32f, 128f, size - 32f, 868f), 30f)
                drawPhotoStatsBar(canvas, 40f, 894f, size - 80f, 142f, data, 1f)
            } else {
                drawMealCardBackground(canvas, size)
                drawPhotoBrandMark(canvas, size - 40f, 34f, 1f)
                drawMealArtPanel(canvas, RectF(60f, 140f, size - 60f, 860f))
                drawPhotoStatsBar(canvas, 40f, 894f, size - 80f, 142f, data, 1f)
            }
            return save(bitmap, "meal_square", jpeg = src != null)
        } finally {
            src?.recycle()
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    /** النمط 3: البطاقة المفصّلة (1080×1350 أو أطول حسب الصورة) بالصورة كاملة + الملخص + المكوّنات. */
    private fun renderDetailedMealCard(data: ShareMealData): File? {
        val src = decodeMealBitmap(data.imagePath, 2000)
        try {
            val left = 72f
            val right = W - 72f
            val contentW = right - left
            val name = data.dishName.trim().ifBlank { "وجبتي" }
            val namePaint = BrandDraw.textPaint(appContext, 54f, Color.WHITE, "extrabold")
            val nameH = BrandDraw.measureTextHeight(name, namePaint, contentW, Layout.Alignment.ALIGN_NORMAL, maxLines = 2, ellipsize = true).coerceAtLeast(66)
            val summaryTop = 202f + nameH + 22f
            val visualTop = summaryTop + 142f + 18f
            val visualH = if (src != null) (contentW * src.height / src.width).coerceIn(300f, 760f) else 320f
            val items = data.items
            val showMore = items.size > 8
            val visible = if (showMore) items.take(7) else items
            val rowsCount = visible.size + if (showMore) 1 else 0
            val cardPad = 20f
            val headingH = 42f
            val rowH = 50f
            val bottomPad = 14f
            val itemsCardH = cardPad + headingH + rowsCount * rowH + bottomPad
            val itemsCardTop = visualTop + visualH + 16f
            val needed = (itemsCardTop + itemsCardH + 40f + 132f + 22f).toInt()
            val cardHeight = maxOf(1350, needed)

            val bitmap = Bitmap.createBitmap(W, cardHeight, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                drawMealCardBackground(canvas, cardHeight)
                drawMealCardHeader(canvas, data.dateLabel)
                drawRightText(canvas, "مشاركة وجبة", BrandDraw.textPaint(appContext, 24f, BrandDraw.LIME, "bold"), right, 164f, contentW, maxLines = 1)
                BrandDraw.drawText(canvas, name, namePaint, right - contentW, 202f, contentW, Layout.Alignment.ALIGN_NORMAL, maxLines = 2, ellipsize = true)
                drawMealSummary(canvas, left, summaryTop, contentW, data)

                val visualRect = RectF(left, visualTop, right, visualTop + visualH)
                if (src != null) drawContainedPhoto(canvas, src, visualRect) else drawMealArtPanel(canvas, visualRect)

                val cardRect = RectF(left, itemsCardTop, right, itemsCardTop + itemsCardH)
                drawGlass(canvas, cardRect, 28f)
                val barW = 6f
                canvas.drawRoundRect(RectF(right - 22f - barW, itemsCardTop + cardPad + 4f, right - 22f, itemsCardTop + cardPad + 32f), 3f, 3f, fill(BrandDraw.LIME))
                drawRightText(canvas, "المكوّنات", BrandDraw.textPaint(appContext, 27f, Color.WHITE, "extrabold"), right - 22f - barW - 12f, itemsCardTop + cardPad - 2f, contentW - 70f, maxLines = 1)
                drawLeftText(canvas, "${items.size} مكوّن", BrandDraw.textPaint(appContext, 19f, Color.argb(188, 255, 255, 255), "medium"), left + 22f, itemsCardTop + cardPad + 2f, 190f, maxLines = 1)

                var ry = itemsCardTop + cardPad + headingH
                visible.forEachIndexed { i, item ->
                    if (i > 0) canvas.drawLine(left + 22f, ry, right - 22f, ry, stroke(Color.argb(30, 255, 255, 255), 1.2f))
                    val rowTop = ry + 5f
                    drawRightText(canvas, item.name, BrandDraw.textPaint(appContext, 22f, Color.WHITE, "bold"), right - 22f, rowTop, contentW - 44f - 160f, maxLines = 1)
                    drawRightText(canvas, gramsLabel(item.grams), BrandDraw.textPaint(appContext, 16f, Color.argb(182, 255, 255, 255), "medium"), right - 22f, rowTop + 26f, 220f, maxLines = 1)
                    drawLeftText(canvas, "${Fmt.int(item.calories.roundToInt())} سعرة", BrandDraw.textPaint(appContext, 20f, 0xFFFFC9B2.toInt(), "extrabold"), left + 22f, rowTop + 8f, 180f, maxLines = 1)
                    ry += rowH
                }
                if (showMore) {
                    if (visible.isNotEmpty()) canvas.drawLine(left + 22f, ry, right - 22f, ry, stroke(Color.argb(30, 255, 255, 255), 1.2f))
                    val more = items.size - visible.size
                    BrandDraw.drawTextCentered(canvas, "+ $more مكوّنات أخرى", BrandDraw.textPaint(appContext, 20f, BrandDraw.LIME, "bold"), (left + right) / 2f, ry + 13f, contentW - 44f, maxLines = 1)
                }
                drawFooter(canvas, cardHeight)
                return save(bitmap, "meal", jpeg = src != null)
            } finally {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        } finally {
            src?.recycle()
        }
    }

    private fun gramsLabel(grams: Double): String {
        val v = when {
            grams >= 10.0 -> grams.roundToInt().toString()
            kotlin.math.abs(grams - grams.roundToInt()) < 0.05 -> grams.roundToInt().toString()
            else -> String.format(Locale.US, "%.1f", grams)
        }
        return "$v غ"
    }

    private fun drawMealArtPanel(canvas: Canvas, rect: RectF) {
        drawGlass(canvas, rect, 30f)
        val cx = rect.centerX()
        val cy = rect.centerY()
        val r = minOf(rect.height() * 0.34f, rect.width() * 0.3f, 132f)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, r * 1.9f, intArrayOf(Color.argb(52, 199, 243, 107), Color.argb(0, 199, 243, 107)), null, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy, r * 1.9f, glow)
        canvas.drawCircle(cx, cy + r * 0.07f, r * 1.03f, fill(Color.argb(70, 0, 20, 17)))
        canvas.drawCircle(cx, cy, r, fill(Color.argb(34, 255, 255, 255)))
        canvas.drawCircle(cx, cy, r * 0.9f, fill(0xFFF8F4E8.toInt()))
        canvas.drawCircle(cx, cy, r * 0.9f, stroke(Color.argb(60, 255, 255, 255), 2f))
        canvas.drawCircle(cx, cy, r * 0.72f, stroke(Color.argb(38, 11, 76, 62), r * 0.028f))
        canvas.drawCircle(cx - r * 0.24f, cy - r * 0.12f, r * 0.25f, fill(0xFF8BC34A.toInt()))
        canvas.drawCircle(cx + r * 0.21f, cy + r * 0.12f, r * 0.22f, fill(0xFFF59E56.toInt()))
        canvas.drawCircle(cx + r * 0.03f, cy - r * 0.29f, r * 0.17f, fill(0xFFC7F36B.toInt()))
        canvas.drawCircle(cx + r * 0.17f, cy - r * 0.16f, r * 0.11f, fill(0xFFE76F45.toInt()))
        canvas.drawCircle(cx - r * 0.13f, cy + r * 0.24f, r * 0.15f, fill(0xFFF2C14E.toInt()))
        val spark = fill(Color.argb(150, 199, 243, 107))
        canvas.drawCircle(rect.left + 52f, rect.top + 50f, 5f, spark)
        canvas.drawCircle(rect.left + 78f, rect.top + 34f, 3f, spark)
        canvas.drawCircle(rect.right - 58f, rect.bottom - 46f, 5f, spark)
        canvas.drawCircle(rect.right - 86f, rect.bottom - 30f, 3f, spark)
    }

    private fun drawMealCardBackground(canvas: Canvas, height: Int = H) {
        val hf = height.toFloat()
        val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, W * 0.55f, hf,
                intArrayOf(0xFF0E9B7C.toInt(), 0xFF0A745D.toInt(), 0xFF06483B.toInt(), 0xFF032E27.toInt()),
                floatArrayOf(0f, 0.32f, 0.72f, 1f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, W.toFloat(), hf, base)
        val glowTop = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(W - 60f, 20f, 440f, intArrayOf(Color.argb(86, 199, 243, 107), Color.argb(0, 199, 243, 107)), null, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(W - 60f, 20f, 440f, glowTop)
        val glowBottom = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(40f, hf * 0.80f, 480f, intArrayOf(Color.argb(60, 92, 225, 205), Color.argb(0, 92, 225, 205)), null, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(40f, hf * 0.80f, 480f, glowBottom)
        canvas.drawCircle(W + 70f, hf - 60f, 300f, stroke(Color.argb(18, 255, 255, 255), 2.2f))
        canvas.drawCircle(W + 20f, hf - 100f, 215f, stroke(Color.argb(13, 255, 255, 255), 1.8f))
        val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, hf * 0.72f, 0f, hf, intArrayOf(Color.TRANSPARENT, Color.argb(92, 0, 20, 17)), null, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, hf * 0.72f, W.toFloat(), hf, shade)
    }

    private fun drawMealCardHeader(canvas: Canvas, dateLabel: String) {
        val padX = 72f
        val markSize = 78f
        val markRight = W - padX
        val markTop = 44f
        BrandDraw.drawMark(canvas, markRight - markSize, markTop, markSize, withBackground = true)
        val brandRight = markRight - markSize - 14f
        drawRightText(canvas, "قِوام", BrandDraw.textPaint(appContext, 48f, Color.WHITE, "extrabold"), brandRight, 42f, 176f, maxLines = 1)
        val latin = BrandDraw.textPaint(appContext, 18f, BrandDraw.LIME, "bold").apply { letterSpacing = 0.16f }
        drawRightText(canvas, "QIWAM", latin, brandRight, 93f, 170f, maxLines = 1)

        val datePaint = BrandDraw.textPaint(appContext, 21f, Color.argb(236, 255, 255, 255), "medium")
        val textW = datePaint.measureText(dateLabel)
        val pillH = 46f
        val pillTop = 60f
        val pillW = 20f + 22f + 12f + textW + 20f
        val pillRect = RectF(padX, pillTop, padX + pillW, pillTop + pillH)
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, fill(Color.argb(26, 255, 255, 255)))
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, stroke(Color.argb(54, 255, 255, 255), 1.3f))
        drawMacroIcon(canvas, R.drawable.ic_card_calendar, pillRect.left + 32f, pillRect.centerY(), 20f, BrandDraw.LIME)
        drawRightText(canvas, dateLabel, datePaint, pillRect.right - 18f, pillTop + 9f, textW + 8f, maxLines = 1)

        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                padX, 0f, W - padX, 0f,
                intArrayOf(Color.argb(0, 255, 255, 255), Color.argb(54, 255, 255, 255), Color.argb(0, 255, 255, 255)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        canvas.drawLine(padX, 140f, W - padX, 140f, divider)
    }

    private fun drawMealSummary(canvas: Canvas, left: Float, top: Float, width: Float, data: ShareMealData) {
        val rect = RectF(left, top, left + width, top + 142f)
        drawGlass(canvas, rect, 30f)
        val cells = listOf(
            MacroCell(Fmt.int(data.calories.roundToInt()), "سعرة", BrandDraw.CALORIE, R.drawable.ic_macro_calories, Color.WHITE),
            MacroCell("${Fmt.int(data.protein.roundToInt())} غ", "بروتين", BrandDraw.LIME, R.drawable.ic_macro_protein, 0xFF063B31.toInt()),
            MacroCell("${Fmt.int(data.carbs.roundToInt())} غ", "كارب", BrandDraw.CARBS, R.drawable.ic_macro_carbs, 0xFF3A2A00.toInt()),
            MacroCell("${Fmt.int(data.fat.roundToInt())} غ", "دهون", BrandDraw.FAT, R.drawable.ic_macro_fat, Color.WHITE)
        )
        val cellW = width / 4f
        cells.forEachIndexed { i, cell ->
            val right = rect.right - i * cellW
            val cx = right - cellW / 2f
            val badgeSize = 38f
            val badgeRect = RectF(cx - badgeSize / 2f, top + 16f, cx + badgeSize / 2f, top + 16f + badgeSize)
            canvas.drawRoundRect(badgeRect, 12f, 12f, fill(cell.color))
            drawMacroIcon(canvas, cell.iconRes, cx, badgeRect.centerY(), 22f, cell.iconOn)
            BrandDraw.drawTextCentered(canvas, cell.value, BrandDraw.textPaint(appContext, 29f, Color.WHITE, "extrabold"), cx, top + 62f, cellW - 14f, maxLines = 1)
            BrandDraw.drawTextCentered(canvas, cell.label, BrandDraw.textPaint(appContext, 18f, Color.argb(200, 255, 255, 255), "medium"), cx, top + 102f, cellW - 14f, maxLines = 1)
            if (i < 3) {
                val x = right - cellW
                canvas.drawLine(x, top + 26f, x, top + 116f, stroke(Color.argb(32, 255, 255, 255), 1.2f))
            }
        }
    }

    private fun drawGlass(canvas: Canvas, rect: RectF, radius: Float) {
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x55001A15
            maskFilter = BlurMaskFilter(24f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRoundRect(RectF(rect.left + 8f, rect.top + 10f, rect.right - 8f, rect.bottom + 10f), radius, radius, shadow)
        val g = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(Color.argb(44, 255, 255, 255), Color.argb(20, 255, 255, 255), Color.argb(12, 255, 255, 255)),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, g)
        canvas.drawRoundRect(rect, radius, radius, stroke(Color.argb(64, 255, 255, 255), 1.5f))
    }

    private fun drawRightText(canvas: Canvas, text: String, paint: TextPaint, right: Float, y: Float, width: Float, maxLines: Int = 1) {
        BrandDraw.drawText(canvas, text, paint, right - width, y, width, Layout.Alignment.ALIGN_NORMAL, maxLines = maxLines)
    }

    private fun drawLeftText(canvas: Canvas, text: String, paint: TextPaint, left: Float, y: Float, width: Float, maxLines: Int = 1) {
        BrandDraw.drawText(canvas, text, paint, left, y, width, Layout.Alignment.ALIGN_OPPOSITE, maxLines = maxLines)
    }

    private data class MacroCell(val value: String, val label: String, val color: Int, val iconRes: Int, val iconOn: Int)

    private fun drawMacroIcon(canvas: Canvas, iconRes: Int, cx: Float, cy: Float, size: Float, color: Int) {
        val d = runCatching { ContextCompat.getDrawable(appContext, iconRes)?.mutate() }.getOrNull() ?: return
        d.setTint(color)
        val half = (size / 2f).toInt()
        d.setBounds(cx.toInt() - half, cy.toInt() - half, cx.toInt() + half, cy.toInt() + half)
        d.draw(canvas)
    }

    suspend fun createStepsCard(data: ShareStepsData): File? = withContext(Dispatchers.IO) {
        runCatching {
            val (bitmap, canvas) = newBaseCanvas()
            drawHeader(canvas, data.dateLabel)
            BrandDraw.drawTextCentered(canvas, "خطواتي اليوم", BrandDraw.textPaint(appContext, 62f, Color.WHITE, "extrabold"), W / 2f, 190f, 900f)
            val goal = data.goal.coerceAtLeast(1)
            val progress = (data.steps.toFloat() / goal).coerceIn(0f, 1f)
            val cx = W / 2f; val cy = 520f; val radius = 156f
            val track = stroke(Color.argb(40, 255, 255, 255), 30f)
            val arcRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            canvas.drawArc(arcRect, 0f, 360f, false, track)
            val progPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 30f; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(cx - radius, cy - radius, cx + radius, cy + radius,
                    intArrayOf(BrandDraw.LIME, 0xFF6FE3BB.toInt()), null, Shader.TileMode.CLAMP)
            }
            canvas.drawArc(arcRect, -90f, 360f * progress, false, progPaint)
            BrandDraw.drawTextCentered(canvas, Fmt.int(data.steps), BrandDraw.textPaint(appContext, 88f, Color.WHITE, "extrabold"), cx, cy - 62f, 300f)
            BrandDraw.drawTextCentered(canvas, "خطوة", BrandDraw.textPaint(appContext, 28f, Color.argb(190, 255, 255, 255), "medium"), cx, cy + 38f, 240f)
            val remainingSteps = (goal - data.steps).coerceAtLeast(0)
            val goalText = if (data.steps >= goal) "الهدف ${Fmt.int(goal)} خطوة  •  أنجزت 100% — أحسنت!"
            else "الهدف ${Fmt.int(goal)} خطوة  •  أنجزت ${(progress * 100).roundToInt()}%  •  المتبقي ${Fmt.int(remainingSteps)}"
            BrandDraw.drawTextCentered(canvas, goalText, BrandDraw.textPaint(appContext, 27f, BrandDraw.LIME, "bold"), W / 2f, 716f, 900f)

            // ثلاث بطاقات
            val stats = listOf(
                Triple("المسافة", String.format(Locale.US, "%.2f كم", data.distanceKm), BrandDraw.WATER),
                Triple("وقت الحركة", "${data.activeMinutes} دقيقة", BrandDraw.LIME),
                Triple("الطاقة", "${Fmt.int(data.caloriesBurned)} سعرة", BrandDraw.CALORIE)
            )
            val gap = 18f; val cardW = (W - 144f - gap * 2) / 3f
            stats.forEachIndexed { i, (label, value, color) ->
                val right = W - 72f - i * (cardW + gap); val left = right - cardW
                val rect = RectF(left, 792f, right, 930f)
                canvas.drawRoundRect(rect, 28f, 28f, fill(Color.argb(26, 255, 255, 255)))
                canvas.drawRoundRect(rect, 28f, 28f, stroke(Color.argb(36, 255, 255, 255), 2f))
                BrandDraw.drawTextCentered(canvas, value, BrandDraw.textPaint(appContext, 36f, color, "extrabold"), (left + right) / 2f, 818f, cardW - 24f, maxLines = 1)
                BrandDraw.drawTextCentered(canvas, label, BrandDraw.textPaint(appContext, 25f, Color.argb(185, 255, 255, 255), "medium"), (left + right) / 2f, 876f, cardW - 24f)
            }

            // رسم أعمدة النشاط (12 فترة)
            val chartRect = RectF(72f, 962f, W - 72f, 1146f)
            canvas.drawRoundRect(chartRect, 30f, 30f, fill(Color.argb(20, 255, 255, 255)))
            val values: List<Int> = if (data.hourly.isNotEmpty()) data.hourly else syntheticHourly(data.steps)
            drawBars(canvas, chartRect, values.takeLast(12))
            drawFooter(canvas)
            save(bitmap, "steps")
        }.getOrNull()
    }

    private fun syntheticHourly(steps: Int): List<Int> {
        val weights = listOf(0.02, 0.03, 0.08, 0.11, 0.07, 0.04, 0.05, 0.09, 0.14, 0.12, 0.10, 0.15)
        return weights.map { (steps * it).roundToInt() }
    }

    private fun drawBars(canvas: Canvas, rect: RectF, values: List<Int>) {
        if (values.isEmpty()) return
        val maxV = values.maxOrNull()?.coerceAtLeast(1) ?: 1
        val barGap = 12f
        val innerLeft = rect.left + 28f; val innerRight = rect.right - 28f
        val barW = (innerRight - innerLeft - barGap * (values.size - 1)) / values.size
        val baseY = rect.bottom - 30f
        val maxH = rect.height() - 60f
        values.forEachIndexed { i, v ->
            val left = innerLeft + i * (barW + barGap)
            val h = (v.toFloat() / maxV * maxH).coerceAtLeast(6f)
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(left, baseY - h, left, baseY,
                    intArrayOf(BrandDraw.LIME, 0xFF46C7A2.toInt()), null, Shader.TileMode.CLAMP)
            }
            canvas.drawRoundRect(RectF(left, baseY - h, left + barW, baseY), barW / 2f, barW / 2f, barPaint)
        }
    }

    suspend fun createWeightCard(data: ShareWeightData): File? = withContext(Dispatchers.IO) {
        runCatching {
            val (bitmap, canvas) = newBaseCanvas()
            drawHeader(canvas, data.dateLabel)
            BrandDraw.drawTextCentered(canvas, "تقدّمي في الوزن", BrandDraw.textPaint(appContext, 60f, Color.WHITE, "extrabold"), W / 2f, 186f, 900f)

            // الوزن الحالي والهدف
            BrandDraw.drawTextCentered(canvas, Fmt.double(data.currentKg, 1), BrandDraw.textPaint(appContext, 104f, BrandDraw.LIME, "extrabold"), W * 0.68f, 280f, 380f)
            BrandDraw.drawTextCentered(canvas, "الوزن الحالي (كغ)", BrandDraw.textPaint(appContext, 28f, Color.argb(190, 255, 255, 255), "medium"), W * 0.68f, 418f, 360f)
            BrandDraw.drawTextCentered(canvas, Fmt.double(data.targetKg, 1), BrandDraw.textPaint(appContext, 72f, Color.WHITE, "extrabold"), W * 0.28f, 318f, 320f)
            BrandDraw.drawTextCentered(canvas, "الهدف (كغ)", BrandDraw.textPaint(appContext, 26f, Color.argb(180, 255, 255, 255), "medium"), W * 0.28f, 418f, 320f)

            // شريط التقدم
            val start = data.startKg ?: data.currentKg
            val denom = kotlin.math.abs(start - data.targetKg)
            val achieved: Float = if (denom < 0.05) 1f else (1.0 - kotlin.math.abs(data.currentKg - data.targetKg) / denom).coerceIn(0.0, 1.0).toFloat()
            val barRect = RectF(120f, 488f, W - 120f, 514f)
            canvas.drawRoundRect(barRect, 13f, 13f, fill(Color.argb(40, 255, 255, 255)))
            canvas.drawRoundRect(RectF(barRect.right - barRect.width() * achieved, barRect.top, barRect.right, barRect.bottom), 13f, 13f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(barRect.left, 0f, barRect.right, 0f, intArrayOf(0xFF46C7A2.toInt(), BrandDraw.LIME), null, Shader.TileMode.CLAMP) })
            val delta = data.currentKg - start
            val progressLabel = buildString {
                append("أنجزت ${(achieved * 100).roundToInt()}% من رحلتك")
                if (kotlin.math.abs(delta) >= 0.05) append("  •  ${if (delta < 0) "نزلت" else "زدت"} ${Fmt.double(kotlin.math.abs(delta), 1)} كغ")
            }
            BrandDraw.drawTextCentered(canvas, progressLabel, BrandDraw.textPaint(appContext, 28f, BrandDraw.LIME, "bold"), W / 2f, 540f, 880f)
            if (data.forecastDateLabel != null) {
                BrandDraw.drawTextCentered(canvas, "الوصول المتوقع للهدف: ${data.forecastDateLabel}", BrandDraw.textPaint(appContext, 28f, Color.argb(200, 255, 255, 255), "medium"), W / 2f, 588f, 880f)
            }

            // مخطط الوزن
            val chartRect = RectF(72f, 650f, W - 72f, 1140f)
            canvas.drawRoundRect(chartRect, 32f, 32f, fill(Color.argb(22, 255, 255, 255)))
            canvas.drawRoundRect(chartRect, 32f, 32f, stroke(Color.argb(36, 255, 255, 255), 2f))
            BrandDraw.drawText(canvas, "مسار الوزن", BrandDraw.textPaint(appContext, 30f, Color.WHITE, "bold"), chartRect.right - 44f - 300f, chartRect.top + 26f, 300f)
            BrandDraw.drawText(canvas, "الهدف ${Fmt.double(data.targetKg, 1)} كغ", BrandDraw.textPaint(appContext, 24f, BrandDraw.LIME, "medium"), chartRect.left + 44f, chartRect.top + 30f, 280f, Layout.Alignment.ALIGN_OPPOSITE)
            drawWeightChart(canvas, RectF(chartRect.left + 48f, chartRect.top + 100f, chartRect.right - 48f, chartRect.bottom - 48f), data.points, data.targetKg)
            drawFooter(canvas)
            save(bitmap, "weight")
        }.getOrNull()
    }

    private fun drawWeightChart(canvas: Canvas, rect: RectF, points: List<Pair<String, Double>>, targetKg: Double) {
        if (points.size < 2) {
            BrandDraw.drawTextCentered(canvas, "أضف قياسين على الأقل للوزن لعرض منحنى تقدمك", BrandDraw.textPaint(appContext, 28f, Color.argb(180, 255, 255, 255), "medium"), rect.centerX(), rect.centerY() - 20f, rect.width() - 60f)
            return
        }
        val values = points.map { it.second } + targetKg
        val minV = (values.minOrNull() ?: 0.0) - 1.5
        val maxV = (values.maxOrNull() ?: 1.0) + 1.5
        val span = (maxV - minV).coerceAtLeast(1.0)
        // خطوط إرشادية
        val grid = stroke(Color.argb(24, 255, 255, 255), 1.6f)
        for (i in 0..3) {
            val y = rect.top + rect.height() * i / 3f
            canvas.drawLine(rect.left, y, rect.right, y, grid)
        }
        // خط الهدف
        val targetY = rect.bottom - ((targetKg - minV) / span * rect.height()).toFloat()
        val dash = stroke(BrandDraw.LIME, 2.5f).apply { pathEffect = android.graphics.DashPathEffect(floatArrayOf(12f, 10f), 0f) }
        canvas.drawLine(rect.left, targetY, rect.right, targetY, dash)

        val n = points.size
        val stepX = if (n <= 1) 0f else rect.width() / (n - 1)
        val coords = points.mapIndexed { i, (_, v) ->
            val x = rect.left + i * stepX
            val y = rect.bottom - ((v - minV) / span * rect.height()).toFloat()
            x to y
        }
        // تعبئة تحت الخط
        val fillPath = Path().apply {
            moveTo(coords.first().first, rect.bottom)
            coords.forEach { (x, y) -> lineTo(x, y) }
            lineTo(coords.last().first, rect.bottom)
            close()
        }
        canvas.drawPath(fillPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, rect.top, 0f, rect.bottom, Color.argb(90, 199, 243, 107), Color.argb(0, 199, 243, 107), Shader.TileMode.CLAMP)
        })
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 6f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val linePath = Path().apply {
            moveTo(coords.first().first, coords.first().second)
            coords.drop(1).forEach { (x, y) -> lineTo(x, y) }
        }
        canvas.drawPath(linePath, linePaint)
        coords.forEach { (x, y) ->
            canvas.drawCircle(x, y, 10f, fill(Color.WHITE))
            canvas.drawCircle(x, y, 5f, fill(BrandDraw.EMERALD))
        }
        // تسمية أعلى وآخر نقطة
        val first = points.first(); val last = points.last()
        BrandDraw.drawText(canvas, "${Fmt.double(first.second, 1)} كغ", BrandDraw.textPaint(appContext, 24f, Color.argb(200, 255, 255, 255), "bold"), rect.left, rect.bottom + 2f, 180f)
        BrandDraw.drawText(canvas, "${Fmt.double(last.second, 1)} كغ", BrandDraw.textPaint(appContext, 24f, BrandDraw.LIME, "bold"), rect.right - 180f, rect.bottom + 2f, 180f, Layout.Alignment.ALIGN_OPPOSITE)
    }

    suspend fun createAchievementCard(data: ShareAchievementData): File? = withContext(Dispatchers.IO) {
        runCatching {
            val (bitmap, canvas) = newBaseCanvas()
            drawHeader(canvas, data.dateLabel)
            drawPill(canvas, "إنجاز جديد في قِوام", W / 2f - 190f, 190f, 380f, 52f, Color.argb(34, 255, 255, 255), BrandDraw.LIME)

            // شارة الإنجاز
            val cx = W / 2f; val cy = 432f
            canvas.drawCircle(cx, cy, 168f, fill(Color.argb(22, 255, 255, 255)))
            canvas.drawCircle(cx, cy, 140f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx - 40f, cy - 50f, 210f, intArrayOf(BrandDraw.LIME, 0xFF79C84A.toInt()), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(cx, cy, 140f, stroke(Color.argb(150, 255, 255, 255), 4f))
            drawTrophy(canvas, cx, cy + 4f, 76f, BrandDraw.EMERALD_DARK)

            BrandDraw.drawTextCentered(canvas, data.title, BrandDraw.textPaint(appContext, 66f, Color.WHITE, "extrabold"), W / 2f, 636f, 920f, maxLines = 2)
            BrandDraw.drawTextCentered(canvas, data.description, BrandDraw.textPaint(appContext, 32f, Color.argb(205, 255, 255, 255), "medium"), W / 2f, 790f, 820f, maxLines = 2)

            // بطاقة التفاصيل
            val card = RectF(120f, 892f, W - 120f, 1146f)
            canvas.drawRoundRect(card, 32f, 32f, fill(Color.argb(26, 255, 255, 255)))
            canvas.drawRoundRect(card, 32f, 32f, stroke(Color.argb(36, 255, 255, 255), 2f))
            val cols = listOf(
                Triple("النقاط", "+${data.points}", BrandDraw.LIME),
                Triple("المستوى", data.levelLabel, Color.WHITE),
                Triple("سلسلة الالتزام", "${data.streak} يوم", BrandDraw.LIME)
            )
            val colW = card.width() / 3f
            cols.forEachIndexed { i, (label, value, color) ->
                val centerX = card.right - colW * i - colW / 2f
                BrandDraw.drawTextCentered(canvas, value, BrandDraw.textPaint(appContext, if (i == 0) 50f else 34f, color, "extrabold"), centerX, 944f, colW - 20f, maxLines = 1)
                BrandDraw.drawTextCentered(canvas, label, BrandDraw.textPaint(appContext, 25f, Color.argb(185, 255, 255, 255), "medium"), centerX, 1046f, colW - 20f)
                if (i < 2) {
                    val x = card.right - colW * (i + 1)
                    canvas.drawLine(x, 930f, x, 1110f, stroke(Color.argb(34, 255, 255, 255), 2f))
                }
            }
            drawFooter(canvas)
            save(bitmap, "achievement")
        }.getOrNull()
    }

    private fun drawTrophy(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val p = fill(color)
        val s = size
        // الكوب
        val bowl = Path().apply {
            moveTo(cx - 0.46f * s, cy - 0.46f * s)
            lineTo(cx + 0.46f * s, cy - 0.46f * s)
            cubicTo(cx + 0.46f * s, cy - 0.02f * s, cx + 0.24f * s, cy + 0.16f * s, cx, cy + 0.16f * s)
            cubicTo(cx - 0.24f * s, cy + 0.16f * s, cx - 0.46f * s, cy - 0.02f * s, cx - 0.46f * s, cy - 0.46f * s)
            close()
        }
        canvas.drawPath(bowl, p)
        // المقبضان
        val h = stroke(color, 0.09f * s).apply { strokeCap = Paint.Cap.ROUND }
        canvas.drawArc(RectF(cx - 0.68f * s, cy - 0.38f * s, cx - 0.28f * s, cy + 0.02f * s), 90f, 180f, false, h)
        canvas.drawArc(RectF(cx + 0.28f * s, cy - 0.38f * s, cx + 0.68f * s, cy + 0.02f * s), -90f, 180f, false, h)
        // الساق والقاعدة
        canvas.drawRoundRect(RectF(cx - 0.09f * s, cy + 0.14f * s, cx + 0.09f * s, cy + 0.48f * s), 0.08f * s, 0.08f * s, p)
        canvas.drawRoundRect(RectF(cx - 0.34f * s, cy + 0.44f * s, cx + 0.34f * s, cy + 0.62f * s), 0.10f * s, 0.10f * s, p)
    }

    // ===== عناصر مشتركة =====
    private fun newBaseCanvas(): Pair<Bitmap, Canvas> {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bg = Paint().apply {
            shader = LinearGradient(0f, 0f, W * 0.25f, H.toFloat(),
                intArrayOf(0xFF0F9A7B.toInt(), 0xFF0A6B56.toInt(), 0xFF063B31.toInt()), floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), bg)
        // دوائر زخرفية
        canvas.drawCircle(W - 60f, -40f, 330f, fill(Color.argb(16, 199, 243, 107)))
        canvas.drawCircle(W - 190f, 180f, 170f, fill(Color.argb(12, 255, 255, 255)))
        canvas.drawCircle(-80f, H * 0.72f, 260f, fill(Color.argb(16, 255, 255, 255)))
        canvas.drawCircle(70f, H - 40f, 150f, fill(Color.argb(20, 199, 243, 107)))
        // شبكة نقاط خفيفة
        val dot = fill(Color.argb(18, 255, 255, 255))
        for (r in 0..3) for (c in 0..4) {
            canvas.drawCircle(W - 52f - c * 26f, 250f + r * 26f, 2.4f, dot)
        }
        return bitmap to canvas
    }

    private fun drawHeader(canvas: Canvas, dateLabel: String) {
        // الشعار أعلى اليمين
        val markSize = 86f
        val markRight = W - 72f
        BrandDraw.drawMark(canvas, markRight - markSize, 58f, markSize, withBackground = true)
        BrandDraw.drawText(canvas, "قِوام", BrandDraw.textPaint(appContext, 56f, Color.WHITE, "extrabold"), markRight - markSize - 236f, 58f, 216f, Layout.Alignment.ALIGN_NORMAL)
        BrandDraw.drawText(canvas, "QIWAM", BrandDraw.textPaint(appContext, 22f, BrandDraw.LIME, "bold"), markRight - markSize - 236f, 118f, 216f, Layout.Alignment.ALIGN_NORMAL)
        // التاريخ أعلى اليسار
        val datePaint = BrandDraw.textPaint(appContext, 24f, Color.argb(200, 255, 255, 255), "medium")
        BrandDraw.drawText(canvas, dateLabel, datePaint, 72f, 82f, 420f, Layout.Alignment.ALIGN_OPPOSITE, maxLines = 1)
        canvas.drawLine(72f, 162f, W - 72f, 162f, stroke(Color.argb(36, 255, 255, 255), 2f))
    }

    private fun drawFooter(canvas: Canvas, height: Int = H) {
        canvas.drawLine(72f, height - 132f, W - 72f, height - 132f, stroke(Color.argb(42, 255, 255, 255), 2f))
        BrandDraw.drawTextCentered(canvas, "قِوام  •  جسمك… في أفضل قِوام  •  يعمل دون إنترنت", BrandDraw.textPaint(appContext, 28f, Color.argb(240, 255, 255, 255), "bold"), W / 2f, height - 104f, W - 120f)
        BrandDraw.drawTextCentered(canvas, "المعلومات إرشادية وليست بديلاً عن استشارة طبيب أو أخصائي تغذية", BrandDraw.textPaint(appContext, 18f, Color.argb(172, 255, 255, 255), "medium"), W / 2f, height - 54f, W - 140f, maxLines = 1)
    }

    private fun drawPill(canvas: Canvas, text: String, left: Float, top: Float, width: Float, height: Float, bg: Int, textColor: Int) {
        val rect = RectF(left, top, left + width, top + height)
        canvas.drawRoundRect(rect, height / 2f, height / 2f, fill(bg))
        BrandDraw.drawTextCentered(canvas, text, BrandDraw.textPaint(appContext, 25f, textColor, "bold"), left + width / 2f, top + 11f, width - 24f, maxLines = 1)
    }

    private fun save(bitmap: Bitmap, type: String, jpeg: Boolean = false): File? {
        return try {
            val dir = shareDir
            val cutoff = System.currentTimeMillis() - 24 * 3600 * 1000L
            dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
            val ext = if (jpeg) "jpg" else "png"
            val file = File(dir, "qiwam_${type}_${System.currentTimeMillis()}.$ext")
            FileOutputStream(file).use { out ->
                if (jpeg) bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                else bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            file
        } finally {
            bitmap.recycle()
        }
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
    private fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; style = Paint.Style.STROKE; strokeWidth = width
    }
}
