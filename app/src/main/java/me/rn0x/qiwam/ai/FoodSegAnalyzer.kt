package me.rn0x.qiwam.ai

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import me.rn0x.qiwam.domain.ai.SegClassInfo
import me.rn0x.qiwam.domain.ai.SegClasses
import java.io.File
import java.nio.FloatBuffer

/** منطقة/صنف ظاهر من قناع FoodSeg103. */
data class SegRegion(
    val classId: Int,
    val labelEn: String,
    val nameAr: String,
    val query: String,
    val densityWeight: Double,
    /** نسبة مساحة الصنف من إجمالي بكسلات الطعام (بدون الخلفية). */
    val share: Double,
    val bbox: IntArray
)

data class SegmentationResult(val regions: List<SegRegion>, val ms: Long, val foodPixelShare: Double)

/**
 * طبقة التقسيم (L2): FoodSeg103 DeepLabV3+ ResNet50 (int8 ONNX، 104 صنفاً) عبر ONNX Runtime Android.
 * المدخل [1,3,320,320] RGB داخل [0,1] (التطبيع داخل الرسم البياني)، المخرج logits [1,104,160,160].
 * تُستخدم الأقنعة لاستخراج نسبة مساحة كل مكوّن (لاستخدامها في تقدير الكمية) ولتأكيد/اكتشاف المكوّنات.
 * أي فشل في التحميل/التشغيل يعيد null ليكمل المحرك بطبقة Gemma فقط (بلا تعطّل).
 */
class FoodSegAnalyzer(context: Context) {
    private val appContext = context.applicationContext
    private val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }
    private val classes: SegClasses by lazy {
        runCatching {
            appContext.assets.open("data/ai/seg_classes.json").bufferedReader().use { SegClasses.fromJson(it.readText()) }
        }.getOrDefault(SegClasses.empty())
    }
    @Volatile private var session: OrtSession? = null
    @Volatile private var loadedPath: String = ""

    fun segClasses(): SegClasses = classes

    private fun sessionFor(file: File): OrtSession? {
        val path = file.absolutePath
        session?.let { if (loadedPath == path) return it }
        synchronized(this) {
            session?.let { if (loadedPath == path) return it }
            runCatching { session?.close() }.onFailure { }
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(4)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            val s = env.createSession(path, opts)
            session = s
            loadedPath = path
            return s
        }
    }

    fun analyze(bitmap: Bitmap, modelFile: File?): SegmentationResult? {
        if (modelFile == null || !modelFile.exists() || modelFile.length() < 1000L) return null
        val t0 = SystemClock.elapsedRealtime()
        var scaled: Bitmap? = null
        var inputTensor: OnnxTensor? = null
        return try {
            val s = sessionFor(modelFile) ?: return null
            val size = INPUT_SIZE
            scaled = Bitmap.createScaledBitmap(bitmap, size, size, true)
            val pixels = IntArray(size * size)
            scaled.getPixels(pixels, 0, size, 0, 0, size, size)
            val plane = size * size
            val data = FloatArray(3 * plane)
            for (i in 0 until plane) {
                val p = pixels[i]
                data[i] = ((p shr 16) and 0xFF) / 255f
                data[plane + i] = ((p shr 8) and 0xFF) / 255f
                data[2 * plane + i] = (p and 0xFF) / 255f
            }
            val shape = longArrayOf(1, 3, size.toLong(), size.toLong())
            inputTensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(data), shape)
            val inputName = s.inputNames.firstOrNull() ?: "pixel_values"
            val outputName = s.outputNames.firstOrNull() ?: "logits"
            s.run(mapOf(inputName to inputTensor)).use { result ->
                val outTensor = result.get(outputName).orElse(result.get(0)) as OnnxTensor
                val buf = outTensor.floatBuffer ?: return null
                val nClasses = 104
                val outSide = OUT_SIZE
                val outPixels = outSide * outSide
                val counts = IntArray(nClasses)
                val minX = IntArray(nClasses) { outSide }
                val minY = IntArray(nClasses) { outSide }
                val maxX = IntArray(nClasses) { -1 }
                val maxY = IntArray(nClasses) { -1 }
                val stride = outPixels
                // argmax لكل بكسل على الإخراج 160×160
                for (y in 0 until outSide) {
                    for (x in 0 until outSide) {
                        val p = y * outSide + x
                        var best = 0
                        var bestV = Float.NEGATIVE_INFINITY
                        // القيم مخزّنة [C][H][W] → الفهرس c*stride + p
                        for (c in 0 until nClasses) {
                            val v = buf.get(c * stride + p)
                            if (v > bestV) { bestV = v; best = c }
                        }
                        if (best == 0) continue
                        counts[best]++
                        if (x < minX[best]) minX[best] = x
                        if (x > maxX[best]) maxX[best] = x
                        if (y < minY[best]) minY[best] = y
                        if (y > maxY[best]) maxY[best] = y
                    }
                }
                var foodPixels = 0
                for (c in 1 until nClasses) foodPixels += counts[c]
                val regions = ArrayList<SegRegion>()
                if (foodPixels > 0) {
                    for (c in 1 until nClasses) {
                        val cnt = counts[c]
                        if (cnt <= 0) continue
                        val share = cnt.toDouble() / foodPixels
                        if (share < MIN_SHARE) continue
                        val info: SegClassInfo? = classes.get(c)
                        val label = info?.labelEn?.ifBlank { null } ?: SEG_LABELS[c] ?: "food"
                        val ar = info?.nameAr?.ifBlank { null } ?: label
                        val q = info?.query?.ifBlank { null } ?: label
                        val w = info?.densityWeight?.takeIf { it > 0.0 } ?: 0.7
                        regions.add(
                            SegRegion(
                                classId = c, labelEn = label, nameAr = ar, query = q, densityWeight = w, share = share,
                                bbox = intArrayOf(minX[c], minY[c], maxX[c], maxY[c])
                            )
                        )
                    }
                }
                regions.sortByDescending { it.share }
                SegmentationResult(
                    regions = regions.take(10),
                    ms = SystemClock.elapsedRealtime() - t0,
                    foodPixelShare = foodPixels.toDouble() / outPixels
                )
            }
        } catch (t: Throwable) {
            Log.w("QiwamFoodSeg", "segmentation failed: ${t.javaClass.simpleName}: ${t.message}")
            null
        } finally {
            runCatching { inputTensor?.close() }
            runCatching { if (scaled != null && scaled !== bitmap) scaled.recycle() }
        }
    }

    fun close() {
        runCatching { session?.close() }
        session = null
        loadedPath = ""
    }

    companion object {
        const val INPUT_SIZE = 320
        const val OUT_SIZE = 160
        const val MIN_SHARE = 0.004

        private val SEG_LABELS = arrayOf(
            "background", "candy", "egg tart", "french fries", "chocolate", "biscuit", "popcorn", "pudding",
            "ice cream", "cheese butter", "cake", "wine", "milkshake", "coffee", "juice", "milk", "tea", "almond",
            "red beans", "cashew", "dried cranberries", "soy", "walnut", "peanut", "egg", "apple", "date", "apricot",
            "avocado", "banana", "strawberry", "cherry", "blueberry", "raspberry", "mango", "olives", "peach", "lemon",
            "pear", "fig", "pineapple", "grape", "kiwi", "melon", "orange", "watermelon", "steak", "pork",
            "chicken duck", "sausage", "fried meat", "lamb", "sauce", "crab", "fish", "shellfish", "shrimp", "soup",
            "bread", "corn", "hamburg", "pizza", "hanamaki baozi", "wonton dumplings", "pasta", "noodles", "rice", "pie",
            "tofu", "eggplant", "potato", "garlic", "cauliflower", "tomato", "kelp", "seaweed", "spring onion", "rape",
            "ginger", "okra", "lettuce", "pumpkin", "cucumber", "white radish", "carrot", "asparagus", "bamboo shoots",
            "broccoli", "celery stick", "cilantro mint", "snow peas", "cabbage", "bean sprouts", "onion", "pepper",
            "green beans", "French beans", "king oyster mushroom", "shiitake", "enoki mushroom", "oyster mushroom",
            "white button mushroom", "salad", "other ingredients"
        )
    }
}
