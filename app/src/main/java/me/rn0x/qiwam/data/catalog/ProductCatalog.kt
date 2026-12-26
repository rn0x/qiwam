package me.rn0x.qiwam.data.catalog

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.rn0x.qiwam.domain.model.Product
import me.rn0x.qiwam.domain.model.ProductCategories
import me.rn0x.qiwam.domain.model.ProductOrigin
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer

/** فئة كما هي مخزّنة في فهرس المكتبة المحلية. */
data class CatalogCategory(val id: Int, val label: String, val count: Int)

/** بيانات وصفية موجزة عن قاعدة المنتجات المدمجة. */
data class CatalogMeta(
    val total: Int = 0,
    val version: String = "",
    val builtAt: String = "",
    val sources: String = ""
)

/**
 * مكتبة المنتجات الغذائية المدمجة بالباركود — تعمل دون إنترنت بالكامل.
 * قاعدة SQLite جاهزة (barcode_catalog.db) تُنسخ مرة واحدة من assets إلى filesDir ثم تُقرأ للقراءة فقط:
 *  - بحث فوري بالباركود (مفاتيح أساسية)
 *  - تصفح حسب الفئة مع فهرسة (category, popularity, name)
 *  - بحث نصي عربي/إنجليزي مُطبَّع (يتجاهل الهمزات والتشكيل ويوحّد ى/ي وة/ه)
 * المتحكمات هنا آمنة للفصل: كل الدوال تُنفَّذ على Dispatchers.IO.
 */
class ProductCatalog(context: Context) {
    private val appContext = context.applicationContext
    private val lock = Any()

    @Volatile private var db: SQLiteDatabase? = null
    @Volatile private var categoriesCache: List<CatalogCategory>? = null
    @Volatile private var labelsCache: Map<Int, String>? = null

    private fun dbFile(): File = File(File(appContext.filesDir, CATALOG_DIR), DB_NAME)
    private fun markerFile(): File = File(File(appContext.filesDir, CATALOG_DIR), VERSION_MARKER)

    private fun ensureOpen(): SQLiteDatabase? {
        db?.let { if (it.isOpen) return it }
        synchronized(lock) {
            db?.let { if (it.isOpen) return it }
            return try {
                val dest = dbFile()
                val marker = markerFile()
                val started = System.currentTimeMillis()
                val upToDate = dest.exists() && dest.length() > 0L &&
                    marker.exists() && marker.readText().trim() == CATALOG_DB_VERSION
                if (!upToDate) copyAsset(dest, marker)
                val opened = SQLiteDatabase.openDatabase(dest.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
                Log.i("QiwamCatalog", "ready copied=${!upToDate} size=${dest.length()} in ${System.currentTimeMillis() - started}ms")
                opened.also { db = it }
            } catch (t: Throwable) {
                Log.w("QiwamCatalog", "open failed: ${t.message}")
                null
            }
        }
    }

    private fun copyAsset(dest: File, marker: File) {
        val dir = dest.parentFile ?: return
        if (!dir.exists()) dir.mkdirs()
        val tmp = File(dir, "$DB_NAME.tmp")
        appContext.assets.open(ASSET_PATH).use { input ->
            FileOutputStream(tmp).use { out ->
                val buffer = ByteArray(1 shl 20)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                }
                out.flush()
                runCatching { out.fd.sync() }
            }
        }
        if (dest.exists()) dest.delete()
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
        marker.writeText(CATALOG_DB_VERSION)
    }

    /** تجهيز المكتبة مبكراً (نسخ الملف أول مرة) دون حجب الواجهة. */
    suspend fun warmUp() = withContext(Dispatchers.IO) {
        val database = ensureOpen() ?: return@withContext false
        // فحص ذاتي خفيف (نسخة التطوير فقط): يثبت أن البحث العربي والباركود يعملان على الجهاز ويسجّل زمن البحث
        if (me.rn0x.qiwam.BuildConfig.DEBUG) runCatching {
            val started = System.currentTimeMillis()
            val hits = search(null, "حليب", 0, 3)
            val first = hits.firstOrNull()
            val found = if (first != null) lookup(first.barcode) else null
            val lookupOk = first != null && found?.barcode == first.barcode
            val total = categories().sumOf { it.count }
            Log.i(
                "QiwamCatalog",
                "selfcheck search(حليب)=${count(null, "حليب")} first=${first?.name?.take(28)} lookupOk=$lookupOk catsSum=$total in ${System.currentTimeMillis() - started}ms"
            )
        }
        database.isOpen
    }

    /** هل المكتبة متاحة (نجح نسخ/فتح قاعدة البيانات)؟ */
    suspend fun isAvailable(): Boolean = withContext(Dispatchers.IO) { ensureOpen() != null }

    /** قراءة البيانات الوصفية (الإجمالي، تاريخ البناء، المصادر). */
    suspend fun meta(): CatalogMeta = withContext(Dispatchers.IO) {
        val database = ensureOpen() ?: return@withContext CatalogMeta()
        runCatching {
            val values = HashMap<String, String>()
            database.rawQuery("SELECT key, value FROM meta", null).use { c ->
                while (c.moveToNext()) values[c.getString(0)] = c.getString(1)
            }
            CatalogMeta(
                total = values["total"]?.toIntOrNull() ?: 0,
                version = values["version"].orEmpty(),
                builtAt = values["built_at"].orEmpty(),
                sources = values["sources"].orEmpty()
            )
        }.getOrDefault(CatalogMeta())
    }

    /** الفئات مع عدد المنتجات في كل فئة (مرتبة بالمعرّف). */
    suspend fun categories(): List<CatalogCategory> = withContext(Dispatchers.IO) {
        categoriesCache?.let { return@withContext it }
        val database = ensureOpen() ?: return@withContext emptyList()
        val list = runCatching {
            val result = ArrayList<CatalogCategory>()
            database.rawQuery("SELECT id, label, cnt FROM categories ORDER BY id", null).use { c ->
                while (c.moveToNext()) result.add(CatalogCategory(c.getInt(0), c.getString(1), c.getInt(2)))
            }
            result
        }.getOrDefault(emptyList())
        if (list.isNotEmpty()) {
            categoriesCache = list
            labelsCache = list.associate { it.id to it.label }
        }
        list
    }

    /** البحث عن منتج بباركوده (مع تطبيع 12/13/14 رقماً). */
    suspend fun lookup(barcode: String): Product? = withContext(Dispatchers.IO) {
        val database = ensureOpen() ?: return@withContext null
        val raw = barcode.trim().filter { it in '0'..'9' }
        if (raw.isEmpty()) return@withContext null
        val labels = labelsMap(database)
        val candidates = LinkedHashSet<String>()
        normalizeBarcode(raw)?.let { candidates.add(it) }
        candidates.add(raw)
        if (raw.length == 14 && raw.startsWith("0")) candidates.add(raw.substring(1))
        if (raw.length == 12) candidates.add("0$raw")
        if (raw.length == 13 && raw.startsWith("0")) candidates.add(raw.substring(1))
        candidates.forEach { code ->
            if (code.length !in setOf(8, 12, 13, 14)) return@forEach
            runCatching {
                database.rawQuery("SELECT $COLUMNS FROM products WHERE barcode = ? LIMIT 1", arrayOf(code)).use { c ->
                    if (c.moveToFirst()) {
                        val product = c.toProduct(labels)
                        Log.i("QiwamCatalog", "lookup $raw -> $code (${product.name.take(40)})")
                        return@withContext product
                    }
                }
            }
        }
        Log.i("QiwamCatalog", "lookup $raw -> none")
        null
    }

    /** صفحة من نتائج البحث/التصفح. categoryId = null يعني كل الفئات. */
    suspend fun search(categoryId: Int?, query: String, offset: Int, limit: Int): List<Product> =
        withContext(Dispatchers.IO) {
            val database = ensureOpen() ?: return@withContext emptyList()
            val labels = labelsMap(database)
            val (where, args) = buildWhere(categoryId, query)
            val safeLimit = limit.coerceIn(1, 200)
            val safeOffset = offset.coerceAtLeast(0)
            val sql = "SELECT $COLUMNS FROM products $where ORDER BY $ORDER_CLAUSE LIMIT ? OFFSET ?"
            val started = System.currentTimeMillis()
            runCatching {
                database.rawQuery(sql, args + arrayOf(safeLimit.toString(), safeOffset.toString())).use { c ->
                    val out = ArrayList<Product>(minOf(safeLimit, 64))
                    while (c.moveToNext()) out.add(c.toProduct(labels))
                    if (safeOffset == 0) {
                        Log.i("QiwamCatalog", "search cat=$categoryId q='${query.take(24)}' -> ${out.size}+ in ${System.currentTimeMillis() - started}ms")
                    }
                    out
                }
            }.getOrDefault(emptyList())
        }

    /** عدد النتائج المطابقة للفئة/البحث. */
    suspend fun count(categoryId: Int?, query: String): Int = withContext(Dispatchers.IO) {
        val database = ensureOpen() ?: return@withContext 0
        val (where, args) = buildWhere(categoryId, query)
        runCatching {
            database.rawQuery("SELECT COUNT(*) FROM products $where", args).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
        }.getOrDefault(0)
    }

    private fun labelsMap(database: SQLiteDatabase): Map<Int, String> {
        labelsCache?.let { return it }
        val map = HashMap<Int, String>()
        runCatching {
            database.rawQuery("SELECT id, label FROM categories", null).use { c ->
                while (c.moveToNext()) map[c.getInt(0)] = c.getString(1)
            }
        }
        if (map.isNotEmpty()) labelsCache = map
        return map
    }

    private fun buildWhere(categoryId: Int?, query: String): Pair<String, Array<String>> {
        val clauses = ArrayList<String>()
        val args = ArrayList<String>()
        if (categoryId != null) {
            clauses.add("category = ?")
            args.add(categoryId.toString())
        }
        val normalized = normalizeQuery(query)
        if (normalized.isNotEmpty()) {
            val tokens = normalized.split(' ').filter { it.isNotBlank() }.take(5)
            tokens.forEach { token ->
                clauses.add("search LIKE ? ESCAPE '\\'")
                args.add("%" + escapeLike(token) + "%")
            }
        }
        val where = if (clauses.isEmpty()) "" else "WHERE " + clauses.joinToString(" AND ")
        return where to args.toTypedArray()
    }

    private fun Cursor.toProduct(labels: Map<Int, String>): Product {
        val categoryId = getInt(getColumnIndexOrThrow("category"))
        val allergensRaw = getString(getColumnIndexOrThrow("allergens"))
        return Product(
            barcode = getString(getColumnIndexOrThrow("barcode")),
            name = getString(getColumnIndexOrThrow("name")),
            brand = getString(getColumnIndexOrThrow("brand")),
            origin = ProductOrigin.GLOBAL,
            category = labels[categoryId] ?: ProductCategories.byId(categoryId).label,
            servingSize = getDouble(getColumnIndexOrThrow("serving_size")),
            servingUnit = getString(getColumnIndexOrThrow("serving_unit")),
            caloriesPer100 = getDouble(getColumnIndexOrThrow("kcal")),
            proteinPer100 = getDouble(getColumnIndexOrThrow("protein")),
            carbsPer100 = getDouble(getColumnIndexOrThrow("carbs")),
            fatPer100 = getDouble(getColumnIndexOrThrow("fat")),
            fiberPer100 = getDouble(getColumnIndexOrThrow("fiber")),
            sugarPer100 = getDouble(getColumnIndexOrThrow("sugar")),
            sodiumPer100 = getDouble(getColumnIndexOrThrow("sodium")),
            ingredients = getString(getColumnIndexOrThrow("ingredients")),
            allergens = if (allergensRaw.isBlank()) emptySet()
            else allergensRaw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
            isCustom = false,
            createdAt = 0L
        )
    }

    companion object {
        const val ASSET_PATH = "data/barcode_catalog.db"
        const val DB_NAME = "barcode_catalog.db"
        const val CATALOG_DIR = "catalog"
        const val VERSION_MARKER = "barcode_catalog.version"
        /** يجب أن يطابق حقل version في meta JSON وmeta table المولّدين بأداة البناء. */
        const val CATALOG_DB_VERSION = "2026-12-26.2"

        private const val COLUMNS =
            "barcode, name, brand, category, kcal, protein, carbs, fat, fiber, sugar, sodium, " +
                "serving_size, serving_unit, ingredients, allergens"
        private const val ORDER_CLAUSE = "popularity DESC, name ASC, barcode ASC"

        /** تطبيع الباركود: أرقام فقط، UPC-A (12) ← EAN-13 (13)، GTIN-14 بصفر بادئ ← 13. */
        fun normalizeBarcode(raw: String): String? {
            val digits = raw.trim().filter { it in '0'..'9' }
            if (digits.isEmpty()) return null
            return when {
                digits.length == 14 && digits.startsWith("0") -> digits.substring(1)
                digits.length == 12 -> "0$digits"
                digits.length == 13 -> digits
                digits.length == 8 -> digits
                else -> null
            }
        }

        /** تحقق من رقم التحقق لـ EAN-8 / UPC-A / EAN-13 / GTIN-14. */
        fun isValidEan(raw: String): Boolean {
            val digits = raw.trim().filter { it in '0'..'9' }
            if (digits.length !in setOf(8, 12, 13, 14)) return false
            var sum = 0
            val n = digits.length
            for (i in 0 until n - 1) {
                val d = digits[i] - '0'
                sum += if ((n - 1 - i) % 2 == 1) d * 3 else d
            }
            val check = (10 - sum % 10) % 10
            return check == digits[n - 1] - '0'
        }

        /**
         * تطبيع نص البحث: حروف صغيرة + توحيد الهمزات (أإآٱ←ا) و(ى/ئ←ي) و(ؤ←و) و(ة←ه)
         * + إزالة التشكيل والتطويل + دمج الفراغات. مطابق لدالة normalize_search في أداة البناء.
         */
        fun normalizeQuery(raw: String): String {
            if (raw.isBlank()) return ""
            val decomposed = runCatching { Normalizer.normalize(raw, Normalizer.Form.NFKD) }.getOrDefault(raw)
            val sb = StringBuilder(decomposed.length)
            var lastSpace = true
            for (ch in decomposed) {
                // تجاهل علامات التشكيل العربية (NFKD يفصل بعضها) وحركات اللاتينية
                if (ch in '\u064B'..'\u065F' || ch == '\u0670' || ch == '\u0640' || ch in '\u06D6'..'\u06ED') continue
                if (Character.getType(ch) == Character.NON_SPACING_MARK.toInt()) continue
                val mapped = when (ch) {
                    'أ', 'إ', 'آ', 'ٱ', 'ٲ', 'ٳ' -> 'ا'
                    'ى', 'ئ', 'ۍ' -> 'ي'
                    'ؤ' -> 'و'
                    'ة' -> 'ه'
                    'گ' -> 'ك'
                    'پ' -> 'ب'
                    'چ' -> 'ج'
                    'ژ' -> 'ز'
                    'ڤ' -> 'ف'
                    else -> ch
                }
                if (!mapped.isLetterOrDigit()) {
                    if (!lastSpace) { sb.append(' '); lastSpace = true }
                } else {
                    sb.append(mapped.lowercaseChar())
                    lastSpace = false
                }
            }
            return sb.toString().trim()
        }

        private fun escapeLike(q: String): String =
            q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
    }
}
