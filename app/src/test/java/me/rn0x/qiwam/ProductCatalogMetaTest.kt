package me.rn0x.qiwam

import com.google.gson.JsonParser
import me.rn0x.qiwam.data.catalog.ProductCatalog
import me.rn0x.qiwam.domain.model.ProductCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * التحقق من بيانات مكتبة المنتجات الغذائية المدمجة:
 *  - وجود قاعدة SQLite الضخمة داخل assets وحجمها
 *  - تطابق البيانات الوصفية (barcode_catalog_meta.json) مع تصنيف التطبيق
 *  - سلامة الباركودات والعينات وقاعدة المنتجات القديمة المحذوفة
 */
class ProductCatalogMetaTest {

    private val meta by lazy {
        JsonParser.parseString(TestData.readAsset("data/barcode_catalog_meta.json")).asJsonObject
    }
    private val dbFile = File("src/main/assets/data/barcode_catalog.db")

    @Test fun `embedded catalog database asset exists and is large`() {
        assertTrue("barcode_catalog.db غير موجود", dbFile.exists())
        assertTrue("حجم قاعدة المنتجات صغير جداً: ${dbFile.length()}", dbFile.length() >= 40L * 1024 * 1024)
        // رأس SQLite
        dbFile.inputStream().use { input ->
            val header = ByteArray(16)
            assertEquals(16, input.read(header))
            assertEquals("SQLite format 3", String(header, 0, 15, Charsets.US_ASCII))
        }
    }

    @Test fun `catalog metadata version matches runtime and totals are correct`() {
        assertEquals(ProductCatalog.CATALOG_DB_VERSION, meta.get("version").asString)
        assertTrue(meta.get("builtAt").asString.isNotBlank())
        val total = meta.get("total").asInt
        assertTrue("إجمالي المنتجات $total", total >= 450_000)
        val cats = meta.getAsJsonArray("categories")
        val sum = (0 until cats.size()).sumOf { cats[it].asJsonObject.get("count").asInt }
        assertEquals("مجموع الفئات يجب أن يساوي الإجمالي", total, sum)
        val sourceCounts = meta.getAsJsonObject("sourceCounts")
        assertTrue(sourceCounts.get("openFoodFacts").asInt >= 90_000)
        assertTrue(sourceCounts.get("usda").asInt >= 300_000)
    }

    @Test fun `catalog categories match the app taxonomy exactly`() {
        val cats = meta.getAsJsonArray("categories").map { it.asJsonObject }
        assertEquals(ProductCategories.ALL.size, cats.size)
        ProductCategories.ALL.forEachIndexed { index, expected ->
            val actual = cats[index]
            assertEquals(expected.id, actual.get("id").asInt)
            assertEquals(expected.label, actual.get("label").asString)
            assertTrue("فئة ${expected.label} فارغة", actual.get("count").asInt > 0)
        }
    }

    @Test fun `catalog samples are valid lookupable barcodes with known categories`() {
        val samples = meta.getAsJsonArray("samples").map { it.asJsonObject }
        assertTrue("عينات قليلة: ${samples.size}", samples.size >= 20)
        val labels = ProductCategories.ALL.map { it.label }.toSet()
        samples.forEach { s ->
            val barcode = s.get("barcode").asString
            assertTrue("باركود عينة غير صالح: $barcode", ProductCatalog.normalizeBarcode(barcode) != null)
            assertTrue("تحقق EAN فاشل: $barcode", ProductCatalog.isValidEan(barcode))
            assertTrue(s.get("name").asString.isNotBlank())
            assertTrue("فئة عينة غير معروفة: ${s.get("category")}", s.get("category").asString in labels)
            assertTrue(s.get("kcal").asDouble >= 0.0 && s.get("kcal").asDouble <= 950.0)
        }
        // تنوع الفئات في العينات
        assertTrue(samples.map { it.get("category").asString }.toSet().size >= 8)
    }

    @Test fun `catalog includes arabic names and arabic gulf and global products`() {
        assertTrue("عدد الأسماء العربية قليل", meta.get("arabicNames").asInt >= 2_000)
        // إثراء المنتجات العربية: منتجات الدول العربية + المنتجات ذات الباركود العربي (GS1)
        val arabProducts = meta.get("arabProducts")?.asInt ?: 0
        assertTrue("عدد المنتجات العربية قليل: $arabProducts", arabProducts >= 30_000)
        val prefixes = meta.getAsJsonObject("gs1PrefixCounts")
        assertNotNull("إحصاءات بادئات GS1 العربية مفقودة", prefixes)
        val prefixCounts = prefixes.entrySet().associate { it.key to it.value.asInt }
        assertTrue("بادئة السعودية 628 قليلة", (prefixCounts["628"] ?: 0) >= 3_000)
        assertTrue("بادئة الإمارات 629 قليلة", (prefixCounts["629"] ?: 0) >= 3_000)
        assertTrue("بادئة مصر 622 قليلة", (prefixCounts["622"] ?: 0) >= 2_000)
        assertTrue("بادئة المغرب 611 قليلة", (prefixCounts["611"] ?: 0) >= 2_000)
        assertTrue("بادئة الجزائر 613 قليلة", (prefixCounts["613"] ?: 0) >= 2_000)
        assertTrue("بادئة تونس 619 قليلة", (prefixCounts["619"] ?: 0) >= 2_000)
        assertTrue("بادئة لبنان 528 قليلة", (prefixCounts["528"] ?: 0) >= 2_000)
        assertTrue("بادئة الكويت 627 قليلة", (prefixCounts["627"] ?: 0) >= 500)
        assertTrue("بادئة الأردن 625 قليلة", (prefixCounts["625"] ?: 0) >= 800)
        val samples = meta.getAsJsonArray("samples").map { it.asJsonObject }
        assertTrue(samples.any { it.get("name").asString.any { ch -> ch in '\u0600'..'\u06FF' } })
        val topBrands = meta.getAsJsonArray("topBrands").map { it.asJsonObject.get("brand").asString }
        assertTrue(topBrands.isNotEmpty())
        val sources = meta.get("sources").asString
        assertTrue(sources.contains("Open Food Facts"))
        assertTrue(sources.contains("USDA"))
    }

    @Test fun `legacy tiny products seed file was removed`() {
        assertFalse("products.json القديم ما زال موجوداً", File("src/main/assets/data/products.json").exists())
        assertTrue("ملف بيانات المكتبة الوصفية مفقود", File("src/main/assets/data/barcode_catalog_meta.json").exists())
        assertNotNull(meta.get("topBrands"))
    }
}
