package me.rn0x.qiwam.reports

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import me.rn0x.qiwam.R
import me.rn0x.qiwam.core.brand.QiwamMarkRenderer

/** أدوات رسم الهوية العربية (الشعار، النصوص المشكّلة RTL) لبطاقات المشاركة وتقارير PDF */
object BrandDraw {

    const val EMERALD = 0xFF0E8F72.toInt()
    const val EMERALD_DARK = 0xFF075445.toInt()
    const val NIGHT = 0xFF071613.toInt()
    const val LIME = 0xFFC7F36B.toInt()
    const val CREAM = 0xFFF4F7F2.toInt()
    const val INK = 0xFF0B1F1A.toInt()
    const val MUTED = 0xFF6E857B.toInt()
    const val LIGHT_CARD = 0xFFFFFFFF.toInt()
    const val CALORIE = 0xFFFF8A5B.toInt()
    const val WATER = 0xFF3D9BE9.toInt()
    const val CARBS = 0xFFF2B84B.toInt()
    const val FAT = 0xFF8E7CF5.toInt()

    fun typeface(context: Context, weight: String = "regular"): Typeface {
        val res = when (weight) {
            "bold" -> R.font.tajawal_bold
            "extrabold" -> R.font.tajawal_extrabold
            "medium" -> R.font.tajawal_medium
            else -> R.font.tajawal_regular
        }
        return runCatching { ResourcesCompat.getFont(context, res) }.getOrNull() ?: Typeface.DEFAULT
    }

    fun textPaint(context: Context, size: Float, color: Int, weight: String = "regular"): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = typeface(context, weight)
            letterSpacing = 0f
        }

    /**
     * يرسم نصاً عربياً مشكّلاً وملتفاً مع دعم RTL وBidi.
     * @return الارتفاع المرسوم
     */
    fun drawText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Float,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        maxLines: Int = Int.MAX_VALUE,
        ellipsize: Boolean = false,
        lineSpacingMultiplier: Float = 1.08f
    ): Int {
        if (text.isEmpty() || width <= 1f) return 0
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .setLineSpacing(0f, lineSpacingMultiplier)
            .setMaxLines(maxLines)
        if (ellipsize) builder.setEllipsize(TextUtils.TruncateAt.END)
        val layout = builder.build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height
    }

    fun drawTextCentered(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        centerX: Float,
        y: Float,
        width: Float,
        maxLines: Int = Int.MAX_VALUE,
        lineSpacingMultiplier: Float = 1.08f
    ): Int = drawText(
        canvas, text, paint, centerX - width / 2f, y, width,
        Layout.Alignment.ALIGN_CENTER, maxLines, false, lineSpacingMultiplier
    )

    fun measureTextHeight(
        text: String, paint: TextPaint, width: Float,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        maxLines: Int = Int.MAX_VALUE,
        ellipsize: Boolean = false
    ): Int {
        if (text.isEmpty() || width <= 1f) return 0
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.08f)
            .setMaxLines(maxLines)
        if (ellipsize) builder.setEllipsize(TextUtils.TruncateAt.END)
        return builder.build().height
    }

    /**
     * شعار «قِوام» 3.0 — يرسم العلامة كاملةً (بلاطة زمردية متدرجة + علامة بيضاء بروح «ق»
     * + نقطتان ليمونيتان + ورقة ليمونية بعرق داكن) عبر [QiwamMarkRenderer].
     * الإحداثيات مطابقة لـ docs/brand/logo.svg (شبكة 1024×1024). (اختياري بدون خلفية)
     */
    fun drawMark(canvas: Canvas, x: Float, y: Float, size: Float, withBackground: Boolean = true) {
        QiwamMarkRenderer.draw(canvas, x, y, size, withBackground)
    }

}
