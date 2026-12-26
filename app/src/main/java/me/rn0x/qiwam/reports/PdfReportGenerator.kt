package me.rn0x.qiwam.reports

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.TextPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.rn0x.qiwam.core.util.ArabicDates
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.domain.body.WeightForecast
import me.rn0x.qiwam.domain.model.BodyMetric
import me.rn0x.qiwam.domain.model.DailyActivity
import me.rn0x.qiwam.domain.model.GamificationState
import me.rn0x.qiwam.domain.model.MealEntry
import me.rn0x.qiwam.domain.model.NutritionPlan
import me.rn0x.qiwam.domain.model.UserProfile
import me.rn0x.qiwam.domain.model.WorkoutLog
import me.rn0x.qiwam.domain.nutrition.DietPlan
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class ReportDay(
    val date: LocalDate,
    val kcal: Int,
    val protein: Double,
    val waterMl: Int,
    val steps: Int,
    val workouts: Int
)

data class PdfReportData(
    val profile: UserProfile,
    val plan: NutritionPlan,
    val generatedDate: LocalDate = LocalDate.now(),
    val days: List<ReportDay>,
    val todayMeals: List<MealEntry>,
    val waterTodayMl: Int,
    val latestBody: BodyMetric?,
    val bodyMetrics: List<BodyMetric>,
    val forecast: WeightForecast,
    val workoutLogs: List<WorkoutLog>,
    val activities: List<DailyActivity>,
    val dietPlan: DietPlan?,
    val gamification: GamificationState,
    val foodsCount: Int,
    val exercisesCount: Int
)

/**
 * مولّد تقارير PDF احترافية (4 صفحات A4) عبر PdfDocument الأصلي + StaticLayout للنصوص العربية.
 * لا مكتبات AGPL ولا اتصال بالشبكة. كل الرسم محلي.
 */
class PdfReportGenerator(private val context: Context) {

    private val appContext = context.applicationContext
    private val W = 1240f
    private val H = 1754f
    private val M = 64f
    private val contentW = W - M * 2

    private val C_BG = Color.rgb(244, 247, 242)
    private val C_WHITE = Color.WHITE
    private val C_INK = Color.rgb(11, 31, 26)
    private val C_MUTED = Color.rgb(94, 117, 107)
    private val C_EMERALD = Color.rgb(14, 143, 114)
    private val C_EMERALD_DARK = Color.rgb(7, 84, 69)
    private val C_LIME = Color.rgb(199, 243, 107)
    private val C_BORDER = Color.rgb(223, 234, 227)
    private val C_SOFT = Color.rgb(234, 244, 238)
    private val C_CALORIE = Color.rgb(255, 138, 91)
    private val C_WATER = Color.rgb(61, 155, 233)
    private val C_CARBS = Color.rgb(242, 184, 75)
    private val C_FAT = Color.rgb(142, 124, 245)
    private val C_PROTEIN = Color.rgb(14, 143, 114)

    private fun reportDir(): File = File(appContext.filesDir, "reports").apply { mkdirs() }

    suspend fun generate(data: PdfReportData): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = PdfDocument()
            try {
                drawPage1(doc, data)
                drawPage2(doc, data)
                drawPage3(doc, data)
                drawPage4(doc, data)
                finishCurrentPage()
                val dateKey = data.generatedDate.format(DateTimeFormatter.BASIC_ISO_DATE)
                val outFile = File(reportDir(), "Qiwam_Report_$dateKey.pdf")
                FileOutputStream(outFile).use { doc.writeTo(it) }
                // الاحتفاظ بآخر 5 تقارير فقط
                reportDir().listFiles()?.filter { it.isFile && it.name.endsWith(".pdf") }?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach { it.delete() }
                outFile
            } finally {
                doc.close()
            }
        }
    }

    private var currentPage: PdfDocument.Page? = null

    private fun finishCurrentPage() {
        val page = currentPage ?: return
        pdfDoc?.finishPage(page)
        currentPage = null
    }

    private var pdfDoc: PdfDocument? = null

    private fun pageCanvas(doc: PdfDocument, pageNumber: Int, background: Int = C_BG): Canvas {
        currentPage?.let { doc.finishPage(it) }
        pdfDoc = doc
        val page = doc.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), pageNumber).create())
        currentPage = page
        val canvas = page.canvas
        canvas.drawColor(background)
        return canvas
    }

    // ============ الصفحة 1: الغلاف والملخص ============
    private fun drawPage1(doc: PdfDocument, d: PdfReportData) {
        val canvas = pageCanvas(doc, 1, C_BG)
        val dateLabel = ArabicDates.full(d.generatedDate)

        // الغلاف الزمردي
        val hero = RectF(52f, 52f, W - 52f, 470f)
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(hero.right, hero.top, hero.left, hero.bottom,
                intArrayOf(Color.rgb(15, 154, 123), Color.rgb(10, 107, 86), Color.rgb(6, 59, 49)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(hero, 40f, 40f, heroPaint)
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(hero, 40f, 40f, Path.Direction.CW) })
        canvas.drawCircle(W - 100f, 60f, 240f, fill(Color.argb(20, 199, 243, 107)))
        canvas.drawCircle(W - 240f, 220f, 120f, fill(Color.argb(16, 255, 255, 255)))
        canvas.drawCircle(90f, 450f, 180f, fill(Color.argb(18, 255, 255, 255)))
        canvas.restore()

        BrandDraw.drawMark(canvas, W - 76f - 104f, 84f, 104f, withBackground = true)
        BrandDraw.drawText(canvas, "قِوام", paint(62f, Color.WHITE, "extrabold"), W - 76f - 104f - 250f, 88f, 230f)
        BrandDraw.drawText(canvas, "QIWAM  •  تقرير التقدم الصحي", paint(24f, C_LIME, "bold"), W - 76f - 104f - 420f, 166f, 400f)
        BrandDraw.drawText(canvas, "تقرير التقدم الصحي", paint(52f, Color.WHITE, "extrabold"), M + 24f, 268f, 780f)
        BrandDraw.drawText(canvas, "${d.profile.name.ifBlank { "صديق قِوام" }}  •  $dateLabel", paint(27f, Color.argb(225, 255, 255, 255), "medium"), M + 24f, 344f, 820f)
        val pill = RectF(M + 24f, 396f, M + 24f + 490f, 444f)
        canvas.drawRoundRect(pill, 24f, 24f, fill(Color.argb(32, 255, 255, 255)))
        BrandDraw.drawText(canvas, "أُنشئ محلياً على جهازك دون إرسال أي بيانات", paint(21f, C_LIME, "bold"), M + 44f, 406f, 450f)

        val today = d.days.lastOrNull()
        val stepsToday = d.activities.lastOrNull { it.date == fmtDate(d.generatedDate) }?.steps ?: today?.steps ?: 0
        val distance = d.activities.lastOrNull { it.date == fmtDate(d.generatedDate) }?.distanceKm ?: 0.0
        val activeMin = d.activities.lastOrNull { it.date == fmtDate(d.generatedDate) }?.activeMinutes ?: 0
        val burn = d.activities.lastOrNull { it.date == fmtDate(d.generatedDate) }?.caloriesBurned ?: 0
        val latestWeight = d.latestBody?.weightKg ?: d.profile.weightKg

        // 4 بطاقات رئيسية 2×2
        val gap = 22f
        val cardW = (contentW - gap) / 2f
        val cardH = 140f
        val y1 = 500f
        statCard(canvas, RectF(W - M - cardW, y1, W - M, y1 + cardH), "الوزن الحالي والهدف",
            "${Fmt.double(latestWeight, 1)} كغ", "الهدف ${Fmt.double(d.profile.targetWeightKg, 1)} كغ  •  مؤشر الكتلة ${Fmt.double(d.plan.bmi, 1)} (${d.plan.bmiLabel})", C_EMERALD)
        statCard(canvas, RectF(M, y1, M + cardW, y1 + cardH), "السعرات اليومية",
            "${Fmt.int(d.plan.targetCalories)} سعرة", "TDEE ${Fmt.int(d.plan.tdee)}  •  ${if (d.plan.calorieDelta >= 0) "عجز" else "فائض"} ${Fmt.int(abs(d.plan.calorieDelta))} سعرة", C_CALORIE)
        val y2 = y1 + cardH + gap
        statCard(canvas, RectF(W - M - cardW, y2, W - M, y2 + cardH), "الالتزام والتحفيز",
            "${d.gamification.streak} يوم متتالي", "المستوى ${d.gamification.level}: ${d.gamification.levelTitle}  •  ${Fmt.int(d.gamification.points)} نقطة", C_EMERALD)
        statCard(canvas, RectF(M, y2, M + cardW, y2 + cardH), "نشاط اليوم",
            "${Fmt.int(stepsToday)} خطوة", "${Fmt.double(distance, 2)} كم  •  $activeMin دقيقة حركة  •  ${Fmt.int(burn)} سعرة", C_WATER)

        // خطة الماكروز
        var y = y2 + cardH + 44f
        y = sectionTitle(canvas, "خطة السعرات والماكروز", y)
        y += 16f
        val macros = listOf(
            Triple("بروتين", "${d.plan.proteinG} غ", C_PROTEIN),
            Triple("كربوهيدرات", "${d.plan.carbsG} غ", C_CARBS),
            Triple("دهون", "${d.plan.fatG} غ", C_FAT),
            Triple("ألياف", "${d.plan.fiberG} غ", C_EMERALD),
            Triple("ماء", "${Fmt.int(d.plan.waterMl)} مل", C_WATER)
        )
        val mGap = 14f
        val mW = (contentW - mGap * 4) / 5f
        macros.forEachIndexed { i, (label, value, color) ->
            val right = W - M - i * (mW + mGap)
            val rect = RectF(right - mW, y, right, y + 104f)
            cardBg(canvas, rect, C_WHITE, 24f)
            canvas.drawRoundRect(RectF(rect.right - 12f, rect.top + 22f, rect.right - 6f, rect.bottom - 22f), 3f, 3f, fill(color))
            BrandDraw.drawText(canvas, label, paint(19f, C_MUTED, "medium"), rect.left + 18f, rect.top + 18f, rect.width() - 38f)
            BrandDraw.drawText(canvas, value, paint(30f, C_INK, "extrabold"), rect.left + 18f, rect.top + 50f, rect.width() - 36f, maxLines = 1)
        }
        y += 104f + 44f

        // مخطط الوزن
        val chartH = 340f
        val chartRect = RectF(M, y, W - M, y + chartH)
        cardBg(canvas, chartRect, C_WHITE, 30f)
        BrandDraw.drawText(canvas, "مسار الوزن والتوقع", paint(27f, C_INK, "bold"), chartRect.right - 34f - 420f, y + 24f, 420f)
        BrandDraw.drawText(canvas, d.forecast.message, paint(18f, C_MUTED, "medium"), chartRect.left + 34f, y + 28f, 580f, Layout.Alignment.ALIGN_OPPOSITE, maxLines = 2)
        val points = d.bodyMetrics.mapNotNull { m -> m.weightKg?.let { kg -> runCatching { LocalDate.parse(m.date) }.getOrNull()?.let { it to kg } } }
            .sortedBy { it.first }.takeLast(14)
        drawWeightLineChart(canvas, RectF(chartRect.left + 42f, y + 104f, chartRect.right - 42f, chartRect.bottom - 54f), points, d.profile.targetWeightKg)
        y += chartH + 30f

        // ملاحظات الخطة
        val notesRect = RectF(M, y, W - M, 1592f)
        cardBg(canvas, notesRect, C_SOFT, 28f, border = 0)
        BrandDraw.drawText(canvas, "ملاحظات خطتك", paint(25f, C_EMERALD_DARK, "bold"), notesRect.right - 32f - 300f, y + 22f, 300f)
        var ny = y + 66f
        val notePaint = paint(20f, C_INK, "regular")
        d.plan.notes.take(3).forEach { note ->
            ny += BrandDraw.drawText(canvas, "• $note", notePaint, notesRect.right - 32f - (notesRect.width() - 64f), ny, notesRect.width() - 64f) + 6f
        }
        BrandDraw.drawText(canvas, "تنبيه: هذا التقرير إرشادي لأغراض المتابعة الشخصية وليس تشخيصاً طبياً ولا بديلاً عن استشارة طبيب أو أخصائي تغذية.", paint(17f, C_MUTED, "medium"), notesRect.left + 32f, maxOf(ny + 4f, notesRect.bottom - 56f), notesRect.width() - 64f, Layout.Alignment.ALIGN_OPPOSITE)
        drawPdfFooter(canvas, 1, 4)
    }

    // ============ الصفحة 2: التغذية ============
    private fun drawPage2(doc: PdfDocument, d: PdfReportData) {
        val canvas = pageCanvas(doc, 2)
        var y = pageHeader(canvas, "التغذية والخطة الغذائية", d)

        // مخطط السعرات 7 أيام
        val chartRect = RectF(M, y, W - M, y + 356f)
        cardBg(canvas, chartRect, C_WHITE, 30f)
        val avgKcal = if (d.days.isNotEmpty()) d.days.map { it.kcal }.average().roundToInt() else 0
        BrandDraw.drawText(canvas, "السعرات اليومية — آخر 7 أيام", paint(26f, C_INK, "bold"), chartRect.right - 32f - 460f, y + 22f, 460f)
        BrandDraw.drawText(canvas, "المتوسط ${Fmt.int(avgKcal)} سعرة  •  الهدف ${Fmt.int(d.plan.targetCalories)} سعرة", paint(19f, C_MUTED, "medium"), chartRect.left + 32f, y + 26f, 440f, Layout.Alignment.ALIGN_OPPOSITE)
        drawBarChart(
            canvas, RectF(chartRect.left + 34f, y + 82f, chartRect.right - 34f, chartRect.bottom - 22f),
            d.days.map { it.kcal.toFloat() }, d.plan.targetCalories.toFloat(),
            d.days.map { ArabicDates.weekdayShort(it.date) }, C_CALORIE, showTargetLabel = true
        )
        y += 356f + 24f

        // 4 بطاقات مقارنة
        val todayMeals = d.todayMeals
        val todayStats = todayMeals.sumOf { it.calories } to todayMeals.sumOf { it.protein }
        val gap = 14f
        val w4 = (contentW - gap * 3) / 4f
        val comps = listOf(
            Triple("سعرات اليوم", "${Fmt.kcal(todayStats.first)} / ${Fmt.int(d.plan.targetCalories)}", C_CALORIE),
            Triple("بروتين اليوم", "${todayStats.second.roundToInt()} / ${d.plan.proteinG} غ", C_PROTEIN),
            Triple("ماء اليوم", "${Fmt.int(d.waterTodayMl)} / ${Fmt.int(d.plan.waterMl)} مل", C_WATER),
            Triple("ألياف (هدف)", "${d.plan.fiberG} غ يومياً", C_EMERALD)
        )
        comps.forEachIndexed { i, (label, value, color) ->
            val right = W - M - i * (w4 + gap)
            val rect = RectF(right - w4, y, right, y + 112f)
            cardBg(canvas, rect, C_WHITE, 24f)
            canvas.drawRoundRect(RectF(rect.right - 12f, rect.top + 24f, rect.right - 6f, rect.bottom - 24f), 3f, 3f, fill(color))
            BrandDraw.drawText(canvas, label, paint(19f, C_MUTED, "medium"), rect.left + 18f, rect.top + 20f, rect.width() - 36f)
            BrandDraw.drawText(canvas, value, paint(25f, C_INK, "extrabold"), rect.left + 18f, rect.top + 56f, rect.width() - 30f, maxLines = 1)
        }
        y += 112f + 26f

        // عمودان: وجبات اليوم والخطة المقترحة
        val colGap = 22f
        val colW = (contentW - colGap) / 2f
        val colH = 590f
        val rightCol = RectF(W - M - colW, y, W - M, y + colH)
        val leftCol = RectF(M, y, M + colW, y + colH)
        cardBg(canvas, rightCol, C_WHITE, 28f)
        cardBg(canvas, leftCol, C_WHITE, 28f)

        BrandDraw.drawText(canvas, "وجبات اليوم المسجلة (${todayMeals.size})", paint(25f, C_INK, "bold"), rightCol.right - 28f - 460f, y + 22f, 460f)
        var ry = y + 74f
        val rowH = 44f
        if (todayMeals.isEmpty()) {
            BrandDraw.drawText(canvas, "لم تُسجّل وجبات اليوم بعد. ابدأ بتسجيل فطورك أو استخدم الخطة المقترحة.", paint(20f, C_MUTED, "medium"), rightCol.right - 28f - (rightCol.width() - 56f), ry, rightCol.width() - 56f)
        } else {
            val maxRows = 10
            todayMeals.take(maxRows).forEachIndexed { idx, meal ->
                if (idx % 2 == 0) {
                    canvas.drawRoundRect(RectF(rightCol.left + 16f, ry - 5f, rightCol.right - 16f, ry + rowH - 10f), 12f, 12f, fill(Color.rgb(246, 250, 247)))
                }
                BrandDraw.drawText(canvas, meal.mealType.label + " • " + meal.name, paint(20f, C_INK, "medium"), rightCol.right - 28f - 380f, ry + 1f, 380f, maxLines = 1, ellipsize = true, align = Layout.Alignment.ALIGN_NORMAL)
                BrandDraw.drawText(canvas, "${Fmt.int(meal.calories.roundToInt())} سعرة", paint(19f, C_MUTED, "medium"), rightCol.left + 28f, ry + 2f, 150f, align = Layout.Alignment.ALIGN_OPPOSITE, maxLines = 1)
                ry += rowH
            }
            if (todayMeals.size > maxRows) {
                BrandDraw.drawText(canvas, "و${todayMeals.size - maxRows} عناصر أخرى في اليوميات", paint(18f, C_MUTED, "medium"), rightCol.right - 28f - 360f, ry, 360f)
            }
        }
        // ملخص الماكروز أسفل عمود الوجبات
        val macroY = rightCol.bottom - 150f
        canvas.drawLine(rightCol.left + 28f, macroY - 14f, rightCol.right - 28f, macroY - 14f, strokeLine(C_BORDER, 2f))
        val totP = todayMeals.sumOf { it.protein }; val totC = todayMeals.sumOf { it.carbs }; val totF = todayMeals.sumOf { it.fat }
        BrandDraw.drawText(canvas, "ملخص اليوم", paint(22f, C_EMERALD_DARK, "bold"), rightCol.right - 28f - 300f, macroY, 300f)
        BrandDraw.drawText(canvas, "بروتين ${totP.roundToInt()} غ  •  كارب ${totC.roundToInt()} غ  •  دهون ${totF.roundToInt()} غ", paint(20f, C_INK, "medium"), rightCol.right - 28f - 460f, macroY + 40f, 460f, maxLines = 1)
        BrandDraw.drawText(canvas, "المتبقي من السعرات: ${Fmt.kcal(d.plan.targetCalories - todayStats.first)} سعرة", paint(20f, C_MUTED, "medium"), rightCol.right - 28f - 460f, macroY + 78f, 460f, maxLines = 1)

        BrandDraw.drawText(canvas, "خطة اليوم المقترحة", paint(25f, C_INK, "bold"), leftCol.right - 28f - 360f, y + 22f, 360f)
        var ly = y + 74f
        val planDay = d.dietPlan?.days?.firstOrNull()
        if (planDay == null) {
            BrandDraw.drawText(canvas, "لم تُولّد خطة غذائية بعد. افتح شاشة الخطة الغذائية في التطبيق واضغط «توليد الخطة» لتحصل على خطة 7 أيام تراعي هدفك وتفضيلاتك.", paint(20f, C_MUTED, "medium"), leftCol.right - 28f - (leftCol.width() - 56f), ly, leftCol.width() - 56f)
        } else {
            planDay.meals.forEach { meal ->
                if (ly > leftCol.bottom - 110f) return@forEach
                val mealHeader = "${meal.title}  •  ${Fmt.kcal(meal.calories)} سعرة"
                BrandDraw.drawText(canvas, mealHeader, paint(22f, C_EMERALD_DARK, "bold"), leftCol.right - 28f - 420f, ly, 420f, maxLines = 1)
                BrandDraw.drawText(canvas, meal.note, paint(17f, C_MUTED, "medium"), leftCol.left + 28f, ly + 3f, 190f, align = Layout.Alignment.ALIGN_OPPOSITE, maxLines = 1, ellipsize = true)
                ly += 34f
                val items = meal.items.joinToString("، ") { "${it.nameAr} ${it.grams.roundToInt()}غ" }
                ly += BrandDraw.drawText(canvas, items, paint(18f, C_INK, "regular"), leftCol.right - 28f - (leftCol.width() - 56f), ly, leftCol.width() - 56f, maxLines = 2, ellipsize = true) + 12f
            }
            BrandDraw.drawText(canvas, "إجمالي الخطة: ${Fmt.kcal(planDay.calories)} سعرة  •  بروتين ${planDay.protein.roundToInt()} غ", paint(19f, C_INK, "bold"), leftCol.right - 28f - 460f, leftCol.bottom - 76f, 460f, maxLines = 1)
            BrandDraw.drawText(canvas, "خطة ${d.dietPlan.days.size} أيام محفوظة محلياً — قابلة لإعادة التوليد", paint(17f, C_MUTED, "medium"), leftCol.right - 28f - 460f, leftCol.bottom - 44f, 460f, maxLines = 1)
        }
        y += colH + 24f

        // القيود والتفضيلات
        val prefRect = RectF(M, y, W - M, 1592f)
        cardBg(canvas, prefRect, C_SOFT, 28f, border = 0)
        BrandDraw.drawText(canvas, "ملف التغذية الشخصي", paint(25f, C_EMERALD_DARK, "bold"), prefRect.right - 32f - 360f, y + 20f, 360f)
        val prefText = "الهدف: ${d.plan.effectiveGoal.label} (${d.profile.pace.label})  •  عدد الوجبات: ${d.profile.mealsPerDay}\n" +
            "الخطة الغذائية مبنية على قاعدة الغذاء الموحّدة وتراعي هدفك وتفضيلاتك."
        BrandDraw.drawText(canvas, prefText, paint(20f, C_INK, "regular"), prefRect.right - 32f - (prefRect.width() - 64f), y + 64f, prefRect.width() - 64f)
        BrandDraw.drawText(canvas, "قاعدة الغذاء الموحّدة: ${d.foodsCount} عنصراً  •  المكتبة الرياضية: ${d.exercisesCount} تمريناً", paint(18f, C_MUTED, "medium"), prefRect.right - 32f - (prefRect.width() - 64f), prefRect.bottom - 46f, prefRect.width() - 64f, maxLines = 1)
        drawPdfFooter(canvas, 2, 4)
    }

    // ============ الصفحة 3: النشاط والجسم ============
    private fun drawPage3(doc: PdfDocument, d: PdfReportData) {
        val canvas = pageCanvas(doc, 3)
        var y = pageHeader(canvas, "النشاط والتمارين والقياسات", d)

        val chartRect = RectF(M, y, W - M, y + 350f)
        cardBg(canvas, chartRect, C_WHITE, 30f)
        val avgSteps = if (d.days.isNotEmpty()) d.days.sumOf { it.steps } / d.days.size else 0
        BrandDraw.drawText(canvas, "الخطوات اليومية — آخر 7 أيام", paint(26f, C_INK, "bold"), chartRect.right - 32f - 460f, y + 22f, 460f)
        BrandDraw.drawText(canvas, "المتوسط ${Fmt.int(avgSteps)} خطوة  •  الهدف 8,000", paint(19f, C_MUTED, "medium"), chartRect.left + 32f, y + 26f, 440f, Layout.Alignment.ALIGN_OPPOSITE)
        drawBarChart(
            canvas, RectF(chartRect.left + 34f, y + 82f, chartRect.right - 34f, chartRect.bottom - 22f),
            d.days.map { it.steps.toFloat() }, 8000f, d.days.map { ArabicDates.weekdayShort(it.date) }, C_WATER, showTargetLabel = false
        )
        y += 350f + 24f

        val weekLogs = d.workoutLogs.take(7)
        val weekStart = d.generatedDate.minusDays(6)
        val logsThisWeek = d.workoutLogs.filter { runCatching { LocalDate.parse(it.date) }.getOrNull()?.let { !it.isBefore(weekStart) } == true }
        val gap = 14f
        val w4 = (contentW - gap * 3) / 4f
        val avgMinutes = d.activities.takeLast(7).map { it.activeMinutes }.let { if (it.isEmpty()) 0 else it.average().roundToInt() }
        val stats = listOf(
            Triple("جلسات هذا الأسبوع", "${logsThisWeek.size} جلسة", C_EMERALD),
            Triple("دقائق التمرين", "${Fmt.int(logsThisWeek.sumOf { it.durationMin })} دقيقة", C_EMERALD),
            Triple("سعرات التمارين", "${Fmt.int(logsThisWeek.sumOf { it.caloriesBurned })} سعرة", C_CALORIE),
            Triple("متوسط الحركة اليومي", "$avgMinutes دقيقة", C_WATER)
        )
        stats.forEachIndexed { i, (label, value, color) ->
            val right = W - M - i * (w4 + gap)
            val rect = RectF(right - w4, y, right, y + 112f)
            cardBg(canvas, rect, C_WHITE, 24f)
            canvas.drawRoundRect(RectF(rect.right - 12f, rect.top + 24f, rect.right - 6f, rect.bottom - 24f), 3f, 3f, fill(color))
            BrandDraw.drawText(canvas, label, paint(19f, C_MUTED, "medium"), rect.left + 18f, rect.top + 20f, rect.width() - 36f)
            BrandDraw.drawText(canvas, value, paint(26f, C_INK, "extrabold"), rect.left + 18f, rect.top + 56f, rect.width() - 30f, maxLines = 1)
        }
        y += 112f + 24f

        // القياسات
        val bodyRect = RectF(M, y, W - M, y + 236f)
        cardBg(canvas, bodyRect, C_WHITE, 28f)
        BrandDraw.drawText(canvas, "قياسات الجسم", paint(25f, C_INK, "bold"), bodyRect.right - 30f - 300f, y + 20f, 300f)
        val metrics = d.bodyMetrics
        val first = metrics.firstOrNull(); val latest = metrics.lastOrNull()
        val fields = listOf(
            Triple("الوزن (كغ)", latest?.weightKg, first?.weightKg?.takeIf { latest?.weightKg != null }),
            Triple("الخصر (سم)", latest?.waistCm, first?.waistCm?.takeIf { latest?.waistCm != null }),
            Triple("الصدر (سم)", latest?.chestCm, first?.chestCm?.takeIf { latest?.chestCm != null }),
            Triple("الذراع (سم)", latest?.armCm, first?.armCm?.takeIf { latest?.armCm != null }),
            Triple("الأرداف (سم)", latest?.hipCm, first?.hipCm?.takeIf { latest?.hipCm != null })
        )
        val fw = (bodyRect.width() - 60f) / 5f
        fields.forEachIndexed { i, (label, value, startValue) ->
            val centerX = bodyRect.right - 30f - fw * i - fw / 2f
            BrandDraw.drawTextCentered(canvas, label, paint(18f, C_MUTED, "medium"), centerX, y + 72f, fw - 12f)
            BrandDraw.drawTextCentered(canvas, value?.let { Fmt.double(it, 1) } ?: "—", paint(32f, C_INK, "extrabold"), centerX, y + 104f, fw - 12f, maxLines = 1)
            val change = if (value != null && startValue != null && metrics.size > 1) value - startValue else null
            val changeText = when {
                change == null -> "أول قياس"
                abs(change) < 0.05 -> "بدون تغيير"
                else -> (if (change > 0) "▲ +" else "▼ ") + Fmt.double(change, 1)
            }
            BrandDraw.drawTextCentered(canvas, changeText, paint(17f, if (change != null && change < 0) C_EMERALD else C_MUTED, "bold"), centerX, y + 152f, fw - 12f, maxLines = 1)
        }
        BrandDraw.drawText(canvas, "التوقع: ${d.forecast.message}  (${d.forecast.method})", paint(18f, C_EMERALD_DARK, "medium"), bodyRect.right - 30f - (bodyRect.width() - 60f), y + 190f, bodyRect.width() - 60f, maxLines = 1, ellipsize = true)
        y += 236f + 24f

        // سجل التمارين
        val logsRect = RectF(M, y, W - M, y + 304f)
        cardBg(canvas, logsRect, C_WHITE, 28f)
        BrandDraw.drawText(canvas, "آخر جلسات التمرين", paint(25f, C_INK, "bold"), logsRect.right - 30f - 300f, y + 20f, 300f)
        var ly = y + 72f
        if (d.workoutLogs.isEmpty()) {
            BrandDraw.drawText(canvas, "لا توجد جلسات مسجلة بعد. ابدأ بأول تمرين من تبويب «التدريب» — 10 دقائق تكفي للبداية.", paint(20f, C_MUTED, "medium"), logsRect.right - 30f - (logsRect.width() - 60f), ly, logsRect.width() - 60f)
        } else {
            d.workoutLogs.take(5).forEachIndexed { i, log ->
                if (i % 2 == 0) canvas.drawRoundRect(RectF(logsRect.left + 18f, ly - 4f, logsRect.right - 18f, ly + 40f), 12f, 12f, fill(Color.rgb(246, 250, 247)))
                BrandDraw.drawText(canvas, log.planName, paint(21f, C_INK, "bold"), logsRect.right - 30f - 460f, ly + 2f, 460f, maxLines = 1, ellipsize = true)
                BrandDraw.drawText(canvas, "${log.date}  •  ${log.durationMin} دقيقة  •  ${log.totalSets} مجموعة  •  ${Fmt.int(log.caloriesBurned)} سعرة", paint(19f, C_MUTED, "medium"), logsRect.left + 30f, ly + 3f, 560f, align = Layout.Alignment.ALIGN_OPPOSITE, maxLines = 1)
                ly += 44f
            }
        }
        y += 304f + 24f

        // قراءة النتائج
        val insightRect = RectF(M, y, W - M, 1592f)
        cardBg(canvas, insightRect, C_SOFT, 28f, border = 0)
        BrandDraw.drawText(canvas, "قراءة سريعة لنتائجك", paint(25f, C_EMERALD_DARK, "bold"), insightRect.right - 32f - 360f, y + 20f, 360f)
        val stepLine = if (avgSteps >= 8000) "متوسط خطواتك ($avgSteps) يتجاوز الهدف — حافظ على هذا الإيقاع." else "متوسط خطواتك ($avgSteps) أقل من هدف 8,000؛ أضف مشياً 15 دقيقة بعد وجبة."
        val workoutLine = if (logsThisWeek.size >= 3) "أنجزت ${logsThisWeek.size} جلسات هذا الأسبوع؛ التزم بالراحة 48 ساعة للعضلة نفسها." else "أنجزت ${logsThisWeek.size} جلسة هذا الأسبوع؛ استهدف 3 جلسات على الأقل."
        val weightLine = if (d.forecast.estimatedDate != null) "بمعدل ${Fmt.double(d.forecast.weeklyRateKg, 2)} كغ أسبوعياً، الوصول المتوقع للوزن المستهدف بتاريخ ${d.forecast.estimatedDate}." else d.forecast.message
        val tips = listOf(stepLine, workoutLine, weightLine)
        var ty = y + 66f
        tips.forEach { tip ->
            ty += BrandDraw.drawText(canvas, "• $tip", paint(20f, C_INK, "regular"), insightRect.right - 32f - (insightRect.width() - 64f), ty, insightRect.width() - 64f) + 8f
        }
        drawPdfFooter(canvas, 3, 4)
    }

    // ============ الصفحة 4: الإنجازات والتوصيات ============
    private fun drawPage4(doc: PdfDocument, d: PdfReportData) {
        val canvas = pageCanvas(doc, 4)
        var y = pageHeader(canvas, "الإنجازات والتوصيات", d)
        val g = d.gamification

        // بطاقة المستوى
        val levelRect = RectF(M, y, W - M, y + 180f)
        cardBg(canvas, levelRect, C_EMERALD_DARK, 30f, border = 0)
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(levelRect, 30f, 30f, Path.Direction.CW) })
        canvas.drawCircle(W - 120f, y + 10f, 150f, fill(Color.argb(24, 199, 243, 107)))
        canvas.drawCircle(M + 80f, y + 170f, 110f, fill(Color.argb(18, 255, 255, 255)))
        canvas.restore()
        BrandDraw.drawText(canvas, "المستوى ${g.level}  •  ${g.levelTitle}", paint(36f, Color.WHITE, "extrabold"), levelRect.right - 36f - 600f, y + 28f, 600f, maxLines = 1)
        BrandDraw.drawText(canvas, "${Fmt.int(g.points)} نقطة  •  سلسلة التزام ${g.streak} يوم  •  ${g.unlockedCount} إنجازاً مفتوحاً", paint(22f, C_LIME, "bold"), levelRect.right - 36f - 600f, y + 86f, 600f, maxLines = 1)
        val barRect = RectF(levelRect.left + 36f, y + 132f, levelRect.right - 36f, y + 152f)
        canvas.drawRoundRect(barRect, 10f, 10f, fill(Color.argb(42, 255, 255, 255)))
        val fillW = barRect.width() * g.levelProgress.coerceIn(0f, 1f)
        canvas.drawRoundRect(RectF(barRect.right - fillW, barRect.top, barRect.right, barRect.bottom), 10f, 10f, fill(C_LIME))
        BrandDraw.drawText(canvas, if (g.pointsToNext > 0) "متبقٍ ${Fmt.int(g.pointsToNext)} نقطة للمستوى التالي" else "وصلت لأعلى مستوى — أسطورة قِوام!", paint(18f, Color.argb(215, 255, 255, 255), "medium"), levelRect.right - 36f - 460f, y + 156f, 460f, maxLines = 1)
        y += 180f + 24f

        // الإنجازات
        val achRect = RectF(M, y, W - M, y + 536f)
        cardBg(canvas, achRect, C_WHITE, 28f)
        BrandDraw.drawText(canvas, "الإنجازات (${g.unlockedCount} من ${g.achievements.size})", paint(25f, C_INK, "bold"), achRect.right - 30f - 420f, y + 20f, 420f)
        val colW = (achRect.width() - 76f) / 2f
        val rowH = 54f
        g.achievements.forEachIndexed { i, ach ->
            val col = i % 2
            val row = i / 2
            val right = achRect.right - 30f - col * (colW + 16f)
            val left = right - colW
            val top = y + 72f + row * rowH
            val bg = if (ach.unlocked) Color.rgb(234, 246, 240) else Color.rgb(246, 248, 246)
            canvas.drawRoundRect(RectF(left, top, right, top + rowH - 8f), 14f, 14f, fill(bg))
            val badgeColor = if (ach.unlocked) C_EMERALD else Color.rgb(176, 190, 183)
            canvas.drawCircle(right - 26f, top + (rowH - 8f) / 2f, 14f, fill(badgeColor))
            if (ach.unlocked) {
                val check = strokeLine(Color.WHITE, 3f)
                canvas.drawLine(right - 32f, top + 23f, right - 27f, top + 28f, check)
                canvas.drawLine(right - 27f, top + 28f, right - 19f, top + 18f, check)
            }
            BrandDraw.drawText(canvas, ach.title, paint(20f, if (ach.unlocked) C_INK else C_MUTED, if (ach.unlocked) "bold" else "medium"), left + 16f, top + 6f, colW - 62f, maxLines = 1, ellipsize = true)
            BrandDraw.drawText(canvas, if (ach.unlocked) "مفتوح  •  +${ach.points} نقطة" else "التقدم ${ach.progress.coerceAtMost(ach.target)}/${ach.target}", paint(16f, if (ach.unlocked) C_EMERALD_DARK else C_MUTED, "medium"), left + 16f, top + 29f, colW - 62f, maxLines = 1)
        }
        y += 536f + 24f

        // تحديات الأسبوع
        val chRect = RectF(M, y, W - M, y + 328f)
        cardBg(canvas, chRect, C_WHITE, 28f)
        BrandDraw.drawText(canvas, "تحديات الأسبوع", paint(25f, C_INK, "bold"), chRect.right - 30f - 300f, y + 18f, 300f)
        g.challenges.forEachIndexed { i, ch ->
            val top = y + 66f + i * 50f
            BrandDraw.drawText(canvas, ch.title, paint(20f, C_INK, "bold"), chRect.right - 30f - 240f, top, 240f, maxLines = 1)
            val centerBar = RectF((chRect.left + chRect.right) / 2f - 170f, top + 14f, (chRect.left + chRect.right) / 2f + 170f, top + 28f)
            canvas.drawRoundRect(centerBar, 7f, 7f, fill(Color.rgb(232, 239, 234)))
            val w = centerBar.width() * ch.fraction
            canvas.drawRoundRect(RectF(centerBar.right - w, centerBar.top, centerBar.right, centerBar.bottom), 7f, 7f, fill(if (ch.completed) C_EMERALD else C_CARBS))
            BrandDraw.drawText(canvas, "${ch.progress.coerceAtMost(ch.target)}/${ch.target} ${ch.unit}  •  +${ch.rewardPoints} نقطة", paint(18f, if (ch.completed) C_EMERALD_DARK else C_MUTED, "medium"), chRect.left + 30f, top + 4f, 300f, align = Layout.Alignment.ALIGN_OPPOSITE, maxLines = 1)
        }
        y += 328f + 24f

        // التوصيات والتواصل
        val tipsRect = RectF(M, y, W - M, 1592f)
        cardBg(canvas, tipsRect, C_SOFT, 28f, border = 0)
        BrandDraw.drawText(canvas, "توصيات مخصصة لك", paint(25f, C_EMERALD_DARK, "bold"), tipsRect.right - 32f - 360f, y + 18f, 360f)
        val recs = buildRecommendations(d)
        var ty = y + 62f
        recs.take(3).forEach { line ->
            ty += BrandDraw.drawText(canvas, "• $line", paint(20f, C_INK, "regular"), tipsRect.right - 32f - (tipsRect.width() - 64f), ty, tipsRect.width() - 64f, maxLines = 2, ellipsize = true) + 8f
        }
        canvas.drawLine(tipsRect.left + 32f, tipsRect.bottom - 66f, tipsRect.right - 32f, tipsRect.bottom - 66f, strokeLine(Color.argb(50, 14, 143, 114), 2f))
        BrandDraw.drawTextCentered(canvas, "قِوام — جسمك… في أفضل قِوام  |  تطبيق لياقة وتغذية ذكي يعمل محلياً دون إنترنت", paint(20f, C_EMERALD_DARK, "bold"), W / 2f, tipsRect.bottom - 48f, tipsRect.width() - 64f, maxLines = 1)
        drawPdfFooter(canvas, 4, 4)
    }

    private fun buildRecommendations(d: PdfReportData): List<String> {
        val recs = mutableListOf<String>()
        val todayKcal = d.todayMeals.sumOf { it.calories }
        if (todayKcal <= 0.001) recs += "سجّل وجباتك اليومية بانتظام؛ التسجيل يضاعف فرص الالتزام ويجعل الخطة أدق."
        else if (todayKcal < d.plan.targetCalories * 0.6) recs += "استهلكت ${Fmt.kcal(todayKcal)} سعرة فقط اليوم؛ أكمل وجباتك ببروتين وخضار للوصول إلى هدف ${Fmt.int(d.plan.targetCalories)} سعرة دون حرمان."
        else recs += "التزم بوجبة فطور غنية بالبروتين (20–30غ) لتقليل الجوع وتحسين توزيع السعرات على اليوم."
        if (d.waterTodayMl < d.plan.waterMl) recs += "اشرب ${Fmt.int(d.plan.waterMl - d.waterTodayMl)} مل إضافية من الماء اليوم؛ وزّعها على أكواب 250 مل."
        else recs += "أكملت هدف الماء اليوم؛ حافظ على نمط الترطيب نفسه غداً."
        recs += "استهدف 7–9 ساعات نوم يومياً؛ قلة النوم ترفع الشهية وتضعف أداء التمارين."
        recs += "راجع خطتك الغذائية كل أسبوعين وعدّلها حسب تغيّر وزنك ومستوى نشاطك."
        return recs
    }

    // ============ عناصر مساعدة ============
    private fun pageHeader(canvas: Canvas, title: String, d: PdfReportData): Float {
        BrandDraw.drawMark(canvas, W - M - 62f, 44f, 62f, withBackground = true)
        BrandDraw.drawText(canvas, "قِوام", paint(38f, C_INK, "extrabold"), W - M - 62f - 160f, 46f, 150f)
        BrandDraw.drawText(canvas, "تقرير التقدم الصحي  •  ${ArabicDates.full(d.generatedDate)}", paint(20f, C_MUTED, "medium"), M, 64f, 720f, Layout.Alignment.ALIGN_OPPOSITE, maxLines = 1)
        canvas.drawLine(M, 122f, W - M, 122f, strokeLine(C_BORDER, 2f))
        BrandDraw.drawText(canvas, title, paint(38f, C_INK, "extrabold"), W - M - 760f, 144f, 760f)
        return 216f
    }

    private fun drawPdfFooter(canvas: Canvas, page: Int, total: Int) {
        val lineY = H - 98f
        canvas.drawLine(M, lineY, W - M, lineY, strokeLine(C_BORDER, 2f))
        BrandDraw.drawTextCentered(canvas, "قِوام  •  تقرير التقدم الصحي  •  أُنشئ محلياً دون إنترنت", paint(17f, C_MUTED, "medium"), W / 2f - 40f, lineY + 20f, contentW - 260f)
        BrandDraw.drawText(canvas, "صفحة $page من $total", paint(16f, C_EMERALD_DARK, "bold"), M, lineY + 21f, 150f, Layout.Alignment.ALIGN_OPPOSITE)
    }

    private fun sectionTitle(canvas: Canvas, title: String, y: Float): Float {
        canvas.drawRoundRect(RectF(W - M - 8f, y + 4f, W - M, y + 34f), 4f, 4f, fill(C_EMERALD))
        BrandDraw.drawText(canvas, title, paint(30f, C_INK, "extrabold"), W - M - 24f - 800f, y, 800f)
        return y + 44f
    }

    private fun statCard(canvas: Canvas, rect: RectF, label: String, value: String, sub: String, color: Int) {
        cardBg(canvas, rect, C_WHITE, 26f)
        canvas.drawRoundRect(RectF(rect.right - 14f, rect.top + 24f, rect.right - 7f, rect.bottom - 24f), 3.5f, 3.5f, fill(color))
        BrandDraw.drawText(canvas, label, paint(20f, C_MUTED, "medium"), rect.left + 24f, rect.top + 18f, rect.width() - 50f)
        BrandDraw.drawText(canvas, value, paint(36f, C_INK, "extrabold"), rect.left + 24f, rect.top + 50f, rect.width() - 46f, maxLines = 1)
        BrandDraw.drawText(canvas, sub, paint(18f, C_MUTED, "medium"), rect.left + 24f, rect.top + 100f, rect.width() - 46f, maxLines = 1, ellipsize = true)
    }

    private fun cardBg(canvas: Canvas, rect: RectF, color: Int, radius: Float, border: Int = C_BORDER) {
        canvas.drawRoundRect(rect, radius, radius, fill(color))
        if (border != 0) canvas.drawRoundRect(rect, radius, radius, strokeLine(border, 2f))
    }

    private fun drawBarChart(
        canvas: Canvas, rect: RectF, values: List<Float>, target: Float?, labels: List<String>, color: Int, showTargetLabel: Boolean
    ) {
        val maxValue = max(values.maxOrNull() ?: 1f, (target ?: 0f) * 1.12f).coerceAtLeast(1f)
        val baseY = rect.bottom - 44f
        val topY = rect.top + 12f
        val chartH = baseY - topY
        // خطوط إرشادية
        val grid = strokeLine(Color.rgb(236, 242, 238), 1.6f)
        for (i in 0..3) {
            val gy = baseY - chartH * i / 3f
            canvas.drawLine(rect.left, gy, rect.right, gy, grid)
            val v = maxValue * i / 3f
            BrandDraw.drawText(canvas, Fmt.int(v.roundToInt()), paint(15f, C_MUTED, "medium"), rect.right - 4f, gy - 18f, 90f, Layout.Alignment.ALIGN_OPPOSITE)
        }
        // خط الهدف
        if (target != null) {
            val ty = baseY - (target / maxValue) * chartH
            val dash = strokeLine(C_EMERALD, 2.4f).apply { pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f) }
            canvas.drawLine(rect.left + 46f, ty, rect.right - 48f, ty, dash)
            if (showTargetLabel) {
                BrandDraw.drawText(canvas, "الهدف", paint(15f, C_EMERALD_DARK, "bold"), rect.left + 42f, ty - 22f, 90f, Layout.Alignment.ALIGN_NORMAL)
            }
        }
        val chartLeft = rect.left + 52f
        val chartRight = rect.right - 54f
        val n = values.size.coerceAtLeast(1)
        val slot = (chartRight - chartLeft) / n
        val barWidth = (slot * 0.5f).coerceAtMost(58f)
        values.forEachIndexed { i, value ->
            val centerX = chartRight - slot * i - slot / 2f
            val h = (value / maxValue * chartH).coerceAtLeast(if (value > 0) 6f else 2f)
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (value <= 0f) Color.rgb(226, 235, 230) else color
            }
            canvas.drawRoundRect(RectF(centerX - barWidth / 2f, baseY - h, centerX + barWidth / 2f, baseY), 12f, 12f, barPaint)
            if (value > 0f) {
                BrandDraw.drawTextCentered(canvas, Fmt.int(value.roundToInt()), paint(15f, C_INK, "bold"), centerX, baseY - h - 21f, slot - 6f, maxLines = 1)
            }
            val label = labels.getOrElse(i) { "" }
            BrandDraw.drawTextCentered(canvas, label, paint(17f, C_MUTED, "medium"), centerX, baseY + 12f, slot - 4f, maxLines = 1)
        }
        canvas.drawLine(rect.left + 20f, baseY, rect.right - 20f, baseY, strokeLine(Color.rgb(214, 226, 219), 2f))
    }

    private fun drawWeightLineChart(canvas: Canvas, rect: RectF, points: List<Pair<LocalDate, Double>>, targetKg: Double) {
        if (points.size < 2) {
            BrandDraw.drawTextCentered(canvas, "أضف قياسين للوزن على الأقل (تواريخ مختلفة) لعرض منحنى تقدمك هنا.", paint(21f, C_MUTED, "medium"), rect.centerX(), rect.centerY() - 12f, rect.width() - 80f)
            return
        }
        val values = points.map { it.second } + targetKg
        val minV = (values.minOrNull() ?: 0.0) - 1.2
        val maxV = (values.maxOrNull() ?: 1.0) + 1.2
        val span = (maxV - minV).coerceAtLeast(1.0)
        val grid = strokeLine(Color.rgb(236, 242, 238), 1.5f)
        for (i in 0..2) {
            val gy = rect.top + rect.height() * i / 2f
            canvas.drawLine(rect.left, gy, rect.right, gy, grid)
        }
        val targetY = rect.bottom - ((targetKg - minV) / span * rect.height()).toFloat()
        val dash = strokeLine(C_EMERALD, 2.2f).apply { pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f) }
        canvas.drawLine(rect.left, targetY, rect.right, targetY, dash)
        BrandDraw.drawText(canvas, "الهدف ${Fmt.double(targetKg, 1)}", paint(16f, C_EMERALD_DARK, "bold"), rect.left + 4f, targetY - 22f, 160f)
        val n = points.size
        val stepX = if (n <= 1) 0f else rect.width() / (n - 1)
        val coords = points.mapIndexed { i, (_, v) ->
            val x = rect.left + i * stepX
            val y = rect.bottom - ((v - minV) / span * rect.height()).toFloat()
            x to y
        }
        val fillPath = Path().apply {
            moveTo(coords.first().first, rect.bottom)
            coords.forEach { (x, y) -> lineTo(x, y) }
            lineTo(coords.last().first, rect.bottom)
            close()
        }
        canvas.drawPath(fillPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, rect.top, 0f, rect.bottom, Color.argb(70, 14, 143, 114), Color.argb(0, 14, 143, 114), Shader.TileMode.CLAMP)
        })
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = C_EMERALD; style = Paint.Style.STROKE; strokeWidth = 5f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val path = Path().apply {
            moveTo(coords.first().first, coords.first().second)
            coords.drop(1).forEach { (x, y) -> lineTo(x, y) }
        }
        canvas.drawPath(path, line)
        coords.forEach { (x, y) ->
            canvas.drawCircle(x, y, 8f, fill(C_WHITE))
            canvas.drawCircle(x, y, 5f, fill(C_EMERALD))
        }
        val first = points.first(); val last = points.last()
        BrandDraw.drawText(canvas, "${ArabicDates.medium(first.first)}  •  ${Fmt.double(first.second, 1)} كغ", paint(17f, C_MUTED, "medium"), rect.left, rect.bottom + 8f, 270f)
        BrandDraw.drawText(canvas, "${ArabicDates.medium(last.first)}  •  ${Fmt.double(last.second, 1)} كغ", paint(17f, C_EMERALD_DARK, "bold"), rect.right - 270f, rect.bottom + 8f, 270f, Layout.Alignment.ALIGN_OPPOSITE)
    }

    private fun paint(size: Float, color: Int, weight: String): TextPaint = BrandDraw.textPaint(appContext, size, color, weight)
    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
    private fun strokeLine(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private fun fmtDate(date: LocalDate): String = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
}
