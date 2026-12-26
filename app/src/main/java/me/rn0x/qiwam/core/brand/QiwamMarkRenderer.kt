package me.rn0x.qiwam.core.brand

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.PathParser

/**
 * يرسم شعار «قِوام» 3.0 على Canvas أندرويد الأصلي.
 * مصدر واحد للرسم في Compose (Splash/About/الرئيسية) وPDF وبطاقات المشاركة،
 * بالإحداثيات نفسها الموجودة في docs/brand/logo.svg (شبكة 1024×1024).
 */
object QiwamMarkRenderer {

    private object Paths {
        private fun path(d: String): Path = PathParser.createPathFromPathData(d) ?: Path()
        val tile: Path = path(QiwamMark.TILE_PATH)
        val band1: Path = path(QiwamMark.BAND_1_PATH)
        val band2: Path = path(QiwamMark.BAND_2_PATH)
        val band3: Path = path(QiwamMark.BAND_3_PATH)
        val glyph: Path = path(QiwamMark.GLYPH_PATH)
        val leaf: Path = path(QiwamMark.LEAF_PATH)
        val vein: Path = path(QiwamMark.VEIN_PATH)
    }

    fun draw(canvas: Canvas, x: Float, y: Float, size: Float, withBackground: Boolean = true) {
        val p = Paths
        canvas.save()
        canvas.translate(x, y)
        val k = size / QiwamMark.VIEW
        canvas.scale(k, k)
        if (withBackground) {
            canvas.save()
            canvas.clipPath(p.tile)
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    QiwamMark.TILE_GRAD_X0, QiwamMark.TILE_GRAD_Y0,
                    QiwamMark.TILE_GRAD_X1, QiwamMark.TILE_GRAD_Y1,
                    QiwamMark.TILE_COLORS, QiwamMark.TILE_STOPS, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(
                QiwamMark.TILE_X, QiwamMark.TILE_Y,
                QiwamMark.TILE_X + QiwamMark.TILE_SIZE, QiwamMark.TILE_Y + QiwamMark.TILE_SIZE, bg
            )
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    QiwamMark.GLOW_CX, QiwamMark.GLOW_CY, QiwamMark.GLOW_R,
                    QiwamMark.GLOW_COLORS, QiwamMark.GLOW_STOPS, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(
                QiwamMark.TILE_X, QiwamMark.TILE_Y,
                QiwamMark.TILE_X + QiwamMark.TILE_SIZE, QiwamMark.TILE_Y + QiwamMark.TILE_SIZE, glow
            )
            canvas.drawPath(p.band1, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = QiwamMark.BAND_1_COLOR })
            canvas.drawPath(p.band2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = QiwamMark.BAND_2_COLOR })
            canvas.drawPath(p.band3, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = QiwamMark.BAND_3_COLOR })
            canvas.restore()
        }
        // العلامة البيضاء بروح «ق» العربية
        val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                QiwamMark.GLYPH_GRAD_X0, QiwamMark.GLYPH_GRAD_Y0,
                QiwamMark.GLYPH_GRAD_X1, QiwamMark.GLYPH_GRAD_Y1,
                QiwamMark.GLYPH_COLORS, QiwamMark.GLYPH_STOPS, Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(p.glyph, glyphPaint)
        // النقطتان الليمونيتان (نقطتا القاف)
        canvas.drawCircle(
            QiwamMark.DOT_LEFT_CX, QiwamMark.DOT_LEFT_CY, QiwamMark.DOT_LEFT_R,
            limePaint(
                QiwamMark.DOT_LEFT_GRAD_X0, QiwamMark.DOT_LEFT_GRAD_Y0,
                QiwamMark.DOT_LEFT_GRAD_X1, QiwamMark.DOT_LEFT_GRAD_Y1
            )
        )
        canvas.drawCircle(
            QiwamMark.DOT_RIGHT_CX, QiwamMark.DOT_RIGHT_CY, QiwamMark.DOT_RIGHT_R,
            limePaint(
                QiwamMark.DOT_RIGHT_GRAD_X0, QiwamMark.DOT_RIGHT_GRAD_Y0,
                QiwamMark.DOT_RIGHT_GRAD_X1, QiwamMark.DOT_RIGHT_GRAD_Y1
            )
        )
        // الورقة الليمونية وعرقها الداكن
        canvas.drawPath(
            p.leaf,
            limePaint(
                QiwamMark.LEAF_GRAD_X0, QiwamMark.LEAF_GRAD_Y0,
                QiwamMark.LEAF_GRAD_X1, QiwamMark.LEAF_GRAD_Y1
            )
        )
        canvas.drawPath(p.vein, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = QiwamMark.VEIN_COLOR })
        canvas.restore()
    }

    private fun limePaint(x0: Float, y0: Float, x1: Float, y1: Float): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(x0, y0, x1, y1, QiwamMark.LIME_COLORS, QiwamMark.LIME_STOPS, Shader.TileMode.CLAMP)
        }
}
