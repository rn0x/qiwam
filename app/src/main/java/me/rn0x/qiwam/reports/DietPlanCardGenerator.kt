package me.rn0x.qiwam.reports

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.TextPaint
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.rn0x.qiwam.R
import me.rn0x.qiwam.core.util.ArabicDates
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.domain.nutrition.DayPlan
import me.rn0x.qiwam.domain.nutrition.DietPlan
import me.rn0x.qiwam.domain.nutrition.PlannedMeal
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** أهداف الماكروز اليومية لعرض شرائط التقدّم في بطاقة اليوم (اختيارية). */
data class DayCardTargets(
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int
)

/**
 * مصدّر بطاقة يوم واحد من الخطة الغذائية كصورة احترافية جاهزة للمشاركة (4:5 — 1080×1350):
 *  - خلفية زمردية متدرجة مع توهّجات ناعمة وحلقات زخرفية.
 *  - رأس بهوية قِوام (الشعار + الاسم + التاريخ في كبسولة زجاجية) وفاصل متدرج.
 *  - عنوان «اليوم X من Y» + سطر الهدف + مؤشر أيام الأسبوع (كبسولات).
 *  - لوحة زجاجية للماكروز: حلقة تقدّم للسعرات مع النسبة من الهدف، وثلاثة صفوف
 *    (بروتين/كارب/دهون) بأيقونات واضحة وقيم وشرائط تقدّم ملوّنة.
 *  - بطاقات وجبات مستقلة: أيقونة نوع الوجبة، العنوان والوصف، كبسولة السعرات بأيقونة اللهب،
 *    والمكوّنات بكمياتها.
 *  - تذييل بالتوجيه الإرشادي ومصدر الأرقام.
 * كل الرسم محلي عبر Canvas دون إنترنت، وتُحذف الشارات الداخلية مثل «ذكي».
 */
class DietPlanCardGenerator(private val context: Context) {

    private val appContext = context.applicationContext
    private val W = 1080
    private val pad = 54f
    private val contentW = W - pad * 2f
    private val shareDir: File get() = File(appContext.cacheDir, "share").apply { mkdirs() }

    private val cardMinH = 1350
    private val footerH = 96f

    private data class MealPalette(val accent: Int, val iconOn: Int, val iconRes: Int)
    private data class MealLayout(val meal: PlannedMeal, val itemsText: String, val itemsHeight: Int)
    private data class MacroRow(
        val label: String,
        val value: Int,
        val target: Int?,
        val color: Int,
        val iconRes: Int,
        val iconOn: Int
    )

    /**
     * يصدّر يوماً واحداً من الخطة (dayIndex من 0). يعيد ملف PNG أو null عند الفشل/عدم وجود اليوم.
     * المقاس الأساسي 1080×1350 ويمتد تلقائياً إن زادت الوجبات/المكوّنات.
     */
    suspend fun createDayCard(
        plan: DietPlan,
        dayIndex: Int,
        targets: DayCardTargets? = null,
        dateLabel: String = ArabicDates.full(LocalDate.now())
    ): File? = withContext(Dispatchers.IO) {
        runCatching { renderDay(plan, dayIndex, targets, dateLabel) }.getOrNull()
    }

    private fun renderDay(plan: DietPlan, dayIndex: Int, targets: DayCardTargets?, dateLabel: String): File? {
        if (plan.days.isEmpty()) return null
        val idx = dayIndex.coerceIn(0, plan.days.lastIndex)
        val day = plan.days[idx]

        // ===== قياس الوجبات =====
        val itemsPaint = BrandDraw.textPaint(appContext, 21f, Color.argb(226, 255, 255, 255), "medium")
        val mealLayouts = day.meals.map { meal ->
            val text = meal.items.joinToString(" • ") { "${it.nameAr} ${gramsLabel(it.grams)}" }
            val h = BrandDraw.measureTextHeight(text, itemsPaint, contentW - 44f, Layout.Alignment.ALIGN_NORMAL, maxLines = 4, ellipsize = true)
                .coerceAtLeast((itemsPaint.textSize * 1.4f).roundToInt())
            MealLayout(meal, text, h)
        }
        val mealPadTop = 18f
        val mealHeaderH = 50f
        val mealItemGap = 10f
        val mealPadBottom = 16f
        val mealGap = 12f
        val mealHeights = mealLayouts.map { mealPadTop + mealHeaderH + mealItemGap + it.itemsHeight + mealPadBottom }

        // ===== تخطيط عمودي =====
        val headerDividerY = 140f
        val overlineY = 158f
        val titleY = 188f
        val subtitleY = 272f
        val heroTop = 334f
        val heroH = 262f
        val sectionTitleY = heroTop + heroH + 22f
        val mealsTop = sectionTitleY + 44f
        val mealsBottom = mealsTop + mealHeights.sum() + mealGap * (mealLayouts.size - 1).coerceAtLeast(0)
        val needed = (mealsBottom + 28f + footerH + 22f).roundToInt()
        val H = maxOf(cardMinH, needed)
        val footerTop = H - footerH - 22f

        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            drawBackground(canvas, H)
            drawHeader(canvas, dateLabel, headerDividerY)
            drawTitleBlock(canvas, idx, plan, day.meals.size, overlineY, titleY, subtitleY)
            drawHero(canvas, heroTop, heroH, day, plan.targetCalories, targets)
            drawSectionTitle(canvas, sectionTitleY)
            var y = mealsTop
            mealLayouts.forEachIndexed { i, ml ->
                drawMealCard(canvas, pad, y, contentW, mealHeights[i], ml, itemsPaint)
                y += mealHeights[i] + mealGap
            }
            drawFooter(canvas, footerTop)
            return save(bitmap, idx + 1)
        } finally {
            bitmap.recycle()
        }
    }

    // ===================== الخلفية =====================

    private fun drawBackground(canvas: Canvas, H: Int) {
        val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, W * 0.55f, H.toFloat(),
                intArrayOf(0xFF0E9B7C.toInt(), 0xFF0A745D.toInt(), 0xFF06483B.toInt(), 0xFF032E27.toInt()),
                floatArrayOf(0f, 0.32f, 0.72f, 1f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), base)

        // توهّج ليموني أعلى اليمين
        val glowTop = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                W - 60f, 20f, 440f,
                intArrayOf(Color.argb(86, 199, 243, 107), Color.argb(0, 199, 243, 107)), null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(W - 60f, 20f, 440f, glowTop)

        // توهّج فيروزي أسفل اليسار
        val glowBottom = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                40f, H * 0.80f, 480f,
                intArrayOf(Color.argb(60, 92, 225, 205), Color.argb(0, 92, 225, 205)), null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(40f, H * 0.80f, 480f, glowBottom)

        // حلقات زخرفية ناعمة أسفل اليمين
        canvas.drawCircle(W + 70f, H - 60f, 300f, stroke(Color.argb(18, 255, 255, 255), 2.2f))
        canvas.drawCircle(W + 20f, H - 100f, 215f, stroke(Color.argb(13, 255, 255, 255), 1.8f))
        canvas.drawCircle(W - 120f, H - 40f, 130f, stroke(Color.argb(16, 199, 243, 107), 1.8f))

        // تعتيم خفيف أسفل البطاقة
        val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, H * 0.72f, 0f, H.toFloat(),
                intArrayOf(Color.TRANSPARENT, Color.argb(92, 0, 20, 17)), null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, H * 0.72f, W.toFloat(), H.toFloat(), shade)
    }

    // ===================== الرأس =====================

    private fun drawHeader(canvas: Canvas, dateLabel: String, dividerY: Float) {
        val markSize = 78f
        val markRight = W - pad
        val markTop = 44f
        BrandDraw.drawMark(canvas, markRight - markSize, markTop, markSize, withBackground = true)
        val brandRight = markRight - markSize - 14f
        drawRightText(canvas, "قِوام", BrandDraw.textPaint(appContext, 48f, Color.WHITE, "extrabold"), brandRight, 42f, 176f)
        val latin = BrandDraw.textPaint(appContext, 18f, BrandDraw.LIME, "bold").apply { letterSpacing = 0.16f }
        drawRightText(canvas, "QIWAM", latin, brandRight, 93f, 170f)

        // كبسولة التاريخ يساراً
        val datePaint = BrandDraw.textPaint(appContext, 21f, Color.argb(236, 255, 255, 255), "medium")
        val textW = datePaint.measureText(dateLabel)
        val pillH = 46f
        val pillTop = 60f
        val pillW = 20f + 22f + 12f + textW + 20f
        val pillRect = RectF(pad, pillTop, pad + pillW, pillTop + pillH)
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, fill(Color.argb(26, 255, 255, 255)))
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, stroke(Color.argb(54, 255, 255, 255), 1.3f))
        drawVectorIcon(canvas, R.drawable.ic_card_calendar, pillRect.left + 32f, pillRect.centerY(), 20f, BrandDraw.LIME)
        drawRightText(canvas, dateLabel, datePaint, pillRect.right - 18f, pillTop + 9f, textW + 8f)

        // فاصل متدرج
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                pad, 0f, W - pad, 0f,
                intArrayOf(Color.argb(0, 255, 255, 255), Color.argb(54, 255, 255, 255), Color.argb(0, 255, 255, 255)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        canvas.drawLine(pad, dividerY, W - pad, dividerY, divider)
    }

    // ===================== العنوان =====================

    private fun drawTitleBlock(canvas: Canvas, idx: Int, plan: DietPlan, mealCount: Int, overlineY: Float, titleY: Float, subtitleY: Float) {
        val right = W - pad
        drawRightText(canvas, "خطتي الغذائية", BrandDraw.textPaint(appContext, 25f, BrandDraw.LIME, "bold"), right, overlineY, 420f)
        drawRightText(
            canvas, "اليوم ${fmtNum(idx + 1)} من ${fmtNum(plan.days.size)}",
            BrandDraw.textPaint(appContext, 62f, Color.WHITE, "extrabold"), right, titleY, 680f
        )
        val subtitle = "هدف ${fmtNum(plan.targetCalories)} سعرة يومياً  •  بروتين ${fmtNum(plan.targetProtein)} غ  •  $mealCount وجبات"
        drawRightText(canvas, subtitle, BrandDraw.textPaint(appContext, 24f, Color.argb(214, 255, 255, 255), "medium"), right, subtitleY, contentW)

        // مؤشر أيام الخطة (كبسولات) يساراً — اليوم الحالي أكبر وأفتح
        val total = plan.days.size.coerceAtLeast(1)
        val idleW = 12f
        val activeW = 34f
        val gap = 9f
        val totalW = (total - 1) * (idleW + gap) + activeW
        var x = pad + totalW
        val cy = titleY + 40f
        for (i in 0 until total) {
            val w = if (i == idx) activeW else idleW
            val rect = RectF(x - w, cy - 5f, x, cy + 5f)
            if (i == idx) {
                canvas.drawRoundRect(RectF(rect.left - 4f, rect.top - 4f, rect.right + 4f, rect.bottom + 4f), 9f, 9f, fill(Color.argb(46, 199, 243, 107)))
                canvas.drawRoundRect(rect, 5f, 5f, fill(BrandDraw.LIME))
            } else {
                canvas.drawRoundRect(rect, 5f, 5f, fill(Color.argb(64, 255, 255, 255)))
            }
            x -= w + gap
        }
    }

    // ===================== لوحة الماكروز =====================

    private fun drawHero(canvas: Canvas, top: Float, height: Float, day: DayPlan, targetCalories: Int, targets: DayCardTargets?) {
        val rect = RectF(pad, top, W - pad, top + height)
        val radius = 34f
        drawSoftShadow(canvas, rect, radius, 12f, 0x59001A15)
        val glass = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                pad, top, W - pad, top + height,
                intArrayOf(Color.argb(46, 255, 255, 255), Color.argb(20, 255, 255, 255), Color.argb(12, 255, 255, 255)),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, glass)
        canvas.drawRoundRect(rect, radius, radius, stroke(Color.argb(66, 255, 255, 255), 1.6f))
        // لمعة علوية رقيقة
        val shine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                pad + 44f, 0f, W - pad - 44f, 0f,
                intArrayOf(Color.argb(0, 255, 255, 255), Color.argb(88, 255, 255, 255), Color.argb(0, 255, 255, 255)),
                null, Shader.TileMode.CLAMP
            )
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(pad + 44f, top + 2.6f, W - pad - 44f, top + 2.6f, shine)

        // ===== حلقة السعرات يميناً =====
        val ringStroke = 14f
        val ringR = 88f
        val ringCx = W - pad - 134f
        val ringCy = top + height / 2f
        val ringRect = RectF(ringCx - ringR, ringCy - ringR, ringCx + ringR, ringCy + ringR)
        val ratio = if (targetCalories > 0) day.calories / targetCalories else 0.0
        val off = targetCalories > 0 && abs(day.calories - targetCalories) > targetCalories * 0.12
        val ringColor = if (off) BrandDraw.CARBS else BrandDraw.LIME
        canvas.drawCircle(ringCx, ringCy, ringR, stroke(Color.argb(42, 255, 255, 255), ringStroke))
        val sweep = (ratio.coerceIn(0.0, 1.0) * 360.0).toFloat()
        if (sweep > 0.5f) {
            val glow = stroke(withAlpha(ringColor, 48), ringStroke + 10f).apply { strokeCap = Paint.Cap.ROUND }
            canvas.drawArc(ringRect, -90f, sweep, false, glow)
            val arc = stroke(ringColor, ringStroke).apply { strokeCap = Paint.Cap.ROUND }
            canvas.drawArc(ringRect, -90f, sweep, false, arc)
        }

        // محتوى الحلقة: يُوسَّط رأسياً داخل نصف القطر الداخلي بهامش آمن (لا يلامس الحلقة)
        val innerRadius = ringR - ringStroke / 2f
        val innerW = innerRadius * 2f - 14f
        val numberText = fmtNum(day.calories.roundToInt())
        val numberPaint = BrandDraw.textPaint(appContext, 42f, Color.WHITE, "extrabold")
        val unitPaint = BrandDraw.textPaint(appContext, 19f, Color.argb(210, 255, 255, 255), "medium")
        val pctLabel = "${(ratio * 100).roundToInt()}% من الهدف"
        val pctPaint = BrandDraw.textPaint(appContext, 15f, BrandDraw.LIME, "bold")
        val numberH = BrandDraw.measureTextHeight(numberText, numberPaint, innerW, Layout.Alignment.ALIGN_CENTER, maxLines = 1)
        val unitH = BrandDraw.measureTextHeight("سعرة", unitPaint, innerW, Layout.Alignment.ALIGN_CENTER, maxLines = 1)
        val pctH = 24f
        val pctTw = pctPaint.measureText(pctLabel)
        val pctW = (pctTw + 22f).coerceAtMost(innerW - 4f)
        val gap1 = 2f
        val gap2 = 7f
        val blockH = numberH + gap1 + unitH + gap2 + pctH
        var cy = ringCy - blockH / 2f
        BrandDraw.drawTextCentered(canvas, numberText, numberPaint, ringCx, cy, innerW, maxLines = 1)
        cy += numberH + gap1
        BrandDraw.drawTextCentered(canvas, "سعرة", unitPaint, ringCx, cy, innerW, maxLines = 1)
        cy += unitH + gap2
        val pctRect = RectF(ringCx - pctW / 2f, cy, ringCx + pctW / 2f, cy + pctH)
        canvas.drawRoundRect(pctRect, pctH / 2f, pctH / 2f, fill(Color.argb(46, 199, 243, 107)))
        val pctTextW = pctW - 12f
        val pctTextH = BrandDraw.measureTextHeight(pctLabel, pctPaint, pctTextW, Layout.Alignment.ALIGN_CENTER, maxLines = 1)
        BrandDraw.drawTextCentered(canvas, pctLabel, pctPaint, ringCx, cy + (pctH - pctTextH) / 2f, pctTextW, maxLines = 1)

        // ===== صفوف الماكروز يساراً =====
        val rowRight = ringCx - ringR - ringStroke / 2f - 38f
        val rowLeft = pad + 30f
        val badgeSize = 48f
        val textRight = rowRight - badgeSize - 14f
        val textW = textRight - rowLeft
        val rowH = 54f
        val rowGap = 16f
        val rows = listOf(
            MacroRow("بروتين", day.protein.roundToInt(), targets?.proteinG, BrandDraw.LIME, R.drawable.ic_macro_protein, 0xFF063B31.toInt()),
            MacroRow("كارب", day.carbs.roundToInt(), targets?.carbsG, BrandDraw.CARBS, R.drawable.ic_macro_carbs, 0xFF3A2A00.toInt()),
            MacroRow("دهون", day.fat.roundToInt(), targets?.fatG, BrandDraw.FAT, R.drawable.ic_macro_fat, Color.WHITE)
        )
        val stackH = rows.size * rowH + (rows.size - 1) * rowGap
        var y = top + (height - stackH) / 2f
        rows.forEach { row ->
            val badgeLeft = rowRight - badgeSize
            val badgeTop = y + (rowH - badgeSize) / 2f
            val badgeRect = RectF(badgeLeft, badgeTop, rowRight, badgeTop + badgeSize)
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    badgeLeft, badgeTop, rowRight, badgeTop + badgeSize,
                    intArrayOf(lighten(row.color, 0.16f), row.color), null, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(badgeRect, 15f, 15f, badgePaint)
            canvas.drawRoundRect(RectF(badgeLeft + 1f, badgeTop + 1f, rowRight - 1f, badgeTop + badgeSize - 1f), 14f, 14f, stroke(Color.argb(56, 255, 255, 255), 1.1f))
            drawVectorIcon(canvas, row.iconRes, badgeRect.centerX(), badgeRect.centerY(), 30f, row.iconOn)

            val labelPaint = BrandDraw.textPaint(appContext, 24f, Color.WHITE, "bold")
            val amountPaint = BrandDraw.textPaint(appContext, 19f, Color.argb(212, 255, 255, 255), "medium")
            val labelH = BrandDraw.measureTextHeight(row.label, labelPaint, 220f, Layout.Alignment.ALIGN_NORMAL, maxLines = 1)
            drawRightText(canvas, row.label, labelPaint, textRight, y + 1f, 220f)
            val amount = if (row.target != null) "${fmtNum(row.value)} من ${fmtNum(row.target)} غ" else "${fmtNum(row.value)} غ"
            val amountH = BrandDraw.measureTextHeight(amount, amountPaint, 230f, Layout.Alignment.ALIGN_NORMAL, maxLines = 1)
            drawLeftText(canvas, amount, amountPaint, rowLeft, y + 1f + (labelH - amountH) / 2f, 230f)

            val barTop = y + 40f
            val barH = 9f
            val track = RectF(rowLeft, barTop, textRight, barTop + barH)
            canvas.drawRoundRect(track, barH / 2f, barH / 2f, fill(Color.argb(40, 255, 255, 255)))
            val target = row.target
            if (target != null && target > 0 && row.value > 0) {
                val frac = (row.value.toDouble() / target).coerceIn(0.0, 1.0).toFloat()
                val fillW = maxOf(barH, textW * frac)
                val barRect = RectF(textRight - fillW, barTop, textRight, barTop + barH)
                val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        barRect.right, 0f, barRect.left, 0f,
                        intArrayOf(row.color, lighten(row.color, 0.32f)), null, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(barRect, barH / 2f, barH / 2f, barPaint)
            }
            y += rowH + rowGap
        }
    }

    // ===================== عنوان قسم الوجبات =====================

    private fun drawSectionTitle(canvas: Canvas, y: Float) {
        val right = W - pad
        val barW = 6f
        val barH = 30f
        canvas.drawRoundRect(RectF(right - barW, y + 5f, right, y + 5f + barH), 3f, 3f, fill(BrandDraw.LIME))
        drawRightText(canvas, "وجبات اليوم", BrandDraw.textPaint(appContext, 28f, Color.WHITE, "extrabold"), right - barW - 12f, y, 420f)
    }

    // ===================== بطاقة وجبة =====================

    private fun drawMealCard(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        layout: MealLayout,
        itemsPaint: TextPaint
    ) {
        val right = left + width
        val pal = palette(layout.meal.type)
        val rect = RectF(left, top, right, top + height)
        val radius = 28f
        drawSoftShadow(canvas, rect, radius, 8f, 0x42001A15)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                right, top, left, top,
                intArrayOf(withAlpha(pal.accent, 48), Color.argb(22, 255, 255, 255), Color.argb(15, 255, 255, 255)),
                floatArrayOf(0f, 0.44f, 1f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, bg)
        canvas.drawRoundRect(rect, radius, radius, stroke(Color.argb(54, 255, 255, 255), 1.4f))

        // شارة أيقونة الوجبة يميناً
        val badgeSize = 50f
        val badgeRight = right - 20f
        val badgeLeft = badgeRight - badgeSize
        val badgeTop = top + 18f
        val badgeRect = RectF(badgeLeft, badgeTop, badgeRight, badgeTop + badgeSize)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                badgeLeft, badgeTop, badgeRight, badgeTop + badgeSize,
                intArrayOf(lighten(pal.accent, 0.16f), pal.accent), null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(badgeRect, 16f, 16f, badgePaint)
        canvas.drawRoundRect(RectF(badgeLeft + 1f, badgeTop + 1f, badgeRight - 1f, badgeTop + badgeSize - 1f), 15f, 15f, stroke(Color.argb(66, 255, 255, 255), 1.1f))
        drawVectorIcon(canvas, pal.iconRes, badgeRect.centerX(), badgeRect.centerY(), 27f, pal.iconOn)

        // كبسولة السعرات يساراً — تخطيط متماثل: أيقونة + فراغ + نص في المنتصف الرأسي تماماً
        val kcalText = "${fmtNum(layout.meal.calories.roundToInt())} سعرة"
        val kcalPaint = BrandDraw.textPaint(appContext, 20f, 0xFFFFC9B2.toInt(), "extrabold")
        val kTw = kcalPaint.measureText(kcalText)
        val kcalIconSize = 18f
        val pillPadLeft = 14f
        val pillPadRight = 14f
        val iconGap = 7f
        val pillH = 40f
        val pillW = pillPadLeft + kcalIconSize + iconGap + kTw + pillPadRight
        val pillLeft = left + 20f
        val pillTop = top + 21f
        val pillRect = RectF(pillLeft, pillTop, pillLeft + pillW, pillTop + pillH)
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, fill(Color.argb(34, 255, 138, 91)))
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, stroke(Color.argb(104, 255, 138, 91), 1.3f))
        drawVectorIcon(
            canvas, R.drawable.ic_macro_calories,
            pillLeft + pillPadLeft + kcalIconSize / 2f, pillTop + pillH / 2f, kcalIconSize, 0xFFFF9C74.toInt()
        )
        val textLeft = pillLeft + pillPadLeft + kcalIconSize + iconGap
        val textBoxW = kTw + 6f
        val kcalH = BrandDraw.measureTextHeight(kcalText, kcalPaint, textBoxW, Layout.Alignment.ALIGN_CENTER, maxLines = 1)
        BrandDraw.drawTextCentered(canvas, kcalText, kcalPaint, textLeft + kTw / 2f, pillTop + (pillH - kcalH) / 2f, textBoxW, maxLines = 1)

        // العنوان والوصف
        val titleRight = badgeLeft - 14f
        val titleLeftLimit = pillLeft + pillW + 16f
        val titleW = (titleRight - titleLeftLimit).coerceAtLeast(140f)
        drawRightText(canvas, layout.meal.title, BrandDraw.textPaint(appContext, 27f, Color.WHITE, "extrabold"), titleRight, top + 16f, titleW)
        drawRightText(
            canvas, layout.meal.subtitle,
            BrandDraw.textPaint(appContext, 18f, Color.argb(184, 255, 255, 255), "medium"), titleRight, top + 51f, titleW
        )

        // المكوّنات بكمياتها
        val itemsTop = top + 18f + 50f + 10f
        BrandDraw.drawText(
            canvas, layout.itemsText, itemsPaint, left + 22f, itemsTop, width - 44f,
            Layout.Alignment.ALIGN_NORMAL, maxLines = 4, ellipsize = true
        )
    }

    // ===================== التذييل =====================

    private fun drawFooter(canvas: Canvas, top: Float) {
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                pad, 0f, W - pad, 0f,
                intArrayOf(Color.argb(0, 255, 255, 255), Color.argb(48, 255, 255, 255), Color.argb(0, 255, 255, 255)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
        }
        canvas.drawLine(pad, top, W - pad, top, line)
        BrandDraw.drawTextCentered(
            canvas, "قِوام  •  جسمك… في أفضل قِوام",
            BrandDraw.textPaint(appContext, 25f, Color.argb(240, 255, 255, 255), "extrabold"), W / 2f, top + 18f, contentW
        )
        BrandDraw.drawTextCentered(
            canvas, "الأرقام محسوبة من قاعدة الغذاء الموحّدة  •  الخطة إرشادية وليست بديلاً عن استشارة طبيب أو أخصائي تغذية",
            BrandDraw.textPaint(appContext, 19f, Color.argb(192, 255, 255, 255), "medium"), W / 2f, top + 54f, contentW - 16f, maxLines = 1
        )
    }

    // ===================== أدوات مساعدة =====================

    private fun palette(type: MealType): MealPalette = when (type) {
        MealType.BREAKFAST -> MealPalette(0xFFE39A2F.toInt(), Color.WHITE, R.drawable.ic_meal_breakfast)
        MealType.LUNCH -> MealPalette(0xFFE36A41.toInt(), Color.WHITE, R.drawable.ic_meal_lunch)
        MealType.DINNER -> MealPalette(0xFF7C6DE6.toInt(), Color.WHITE, R.drawable.ic_meal_dinner)
        MealType.SNACK -> MealPalette(0xFF75A83E.toInt(), Color.WHITE, R.drawable.ic_meal_snack)
    }

    private fun drawRightText(canvas: Canvas, text: String, paint: TextPaint, right: Float, y: Float, width: Float, maxLines: Int = 1) {
        BrandDraw.drawText(canvas, text, paint, right - width, y, width, Layout.Alignment.ALIGN_NORMAL, maxLines = maxLines)
    }

    private fun drawLeftText(canvas: Canvas, text: String, paint: TextPaint, left: Float, y: Float, width: Float, maxLines: Int = 1) {
        BrandDraw.drawText(canvas, text, paint, left, y, width, Layout.Alignment.ALIGN_OPPOSITE, maxLines = maxLines)
    }

    private fun drawVectorIcon(canvas: Canvas, iconRes: Int, cx: Float, cy: Float, size: Float, tint: Int) {
        val d = runCatching { ContextCompat.getDrawable(appContext, iconRes)?.mutate() }.getOrNull() ?: return
        d.setTint(tint)
        val half = (size / 2f).roundToInt()
        d.setBounds(cx.roundToInt() - half, cy.roundToInt() - half, cx.roundToInt() + half, cy.roundToInt() + half)
        d.draw(canvas)
    }

    private fun drawSoftShadow(canvas: Canvas, rect: RectF, radius: Float, dy: Float, color: Int) {
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            maskFilter = BlurMaskFilter(26f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRoundRect(RectF(rect.left + 8f, rect.top + dy, rect.right - 8f, rect.bottom + dy), radius, radius, shadow)
    }

    private fun fmtNum(value: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(value)

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

    private fun lighten(color: Int, amount: Float): Int {
        val f = amount.coerceIn(0f, 1f)
        val r = (Color.red(color) + (255 - Color.red(color)) * f).roundToInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * f).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * f).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun gramsLabel(grams: Double): String {
        val v = when {
            grams >= 10.0 -> grams.roundToInt().toString()
            abs(grams - grams.roundToInt()) < 0.05 -> grams.roundToInt().toString()
            else -> String.format(Locale.US, "%.1f", grams)
        }
        return "$v غ"
    }

    private fun save(bitmap: Bitmap, dayNumber: Int): File {
        val dir = shareDir
        val cutoff = System.currentTimeMillis() - 24 * 3600 * 1000L
        dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
        val file = File(dir, "qiwam_diet_plan_day${dayNumber}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        return file
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
    private fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; style = Paint.Style.STROKE; strokeWidth = width
    }
}
