package me.rn0x.qiwam

import me.rn0x.qiwam.data.catalog.ProductCatalog
import me.rn0x.qiwam.domain.model.ProductCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** اختبارات خالصة لـ JVM: تطبيع الباركود والبحث العربي وتصنيف الفئات. */
class ProductCatalogTest {

    @Test fun `barcode normalization handles EAN UPC-A GTIN-14 and separators`() {
        assertEquals("4006381333931", ProductCatalog.normalizeBarcode("4006381333931"))
        // UPC-A (12 رقماً) ← EAN-13 بصفر بادئ
        assertEquals("0036000291452", ProductCatalog.normalizeBarcode("036000291452"))
        // GTIN-14 بصفر بادئ ← 13 رقماً (نفس UPC-A)
        assertEquals("0036000291452", ProductCatalog.normalizeBarcode("00036000291452"))
        // EAN-8 يبقى كما هو
        assertEquals("96385074", ProductCatalog.normalizeBarcode("96385074"))
        // فواصل ومسافات تُنظّف
        assertEquals("4006381333931", ProductCatalog.normalizeBarcode(" 400-6381-333931 "))
        // أطوال غير مدعومة أو فراغ
        assertNull(ProductCatalog.normalizeBarcode(""))
        assertNull(ProductCatalog.normalizeBarcode("12345"))
        assertNull(ProductCatalog.normalizeBarcode("abcdef"))
    }

    @Test fun `ean check digit validation accepts real codes and rejects wrong ones`() {
        assertTrue(ProductCatalog.isValidEan("4006381333931"))
        assertTrue(ProductCatalog.isValidEan("036000291452"))
        assertTrue(ProductCatalog.isValidEan("96385074"))
        assertTrue(ProductCatalog.isValidEan("00036000291452"))
        assertFalse(ProductCatalog.isValidEan("4006381333932"))
        assertFalse(ProductCatalog.isValidEan("036000291453"))
        assertFalse(ProductCatalog.isValidEan("12345678"))
        assertFalse(ProductCatalog.isValidEan("40063813339"))
        assertFalse(ProductCatalog.isValidEan("400638133393X"))
    }

    @Test fun `arabic search normalization unifies hamza ta marbuta alef maqsura and strips diacritics`() {
        assertEquals("زبادي", ProductCatalog.normalizeQuery("زَبَادِي"))
        assertEquals("جبنه", ProductCatalog.normalizeQuery("جبنة"))
        assertEquals("البان", ProductCatalog.normalizeQuery("أَلْبَان"))
        assertEquals("ارز", ProductCatalog.normalizeQuery("إرز"))
        assertEquals("مشروبات", ProductCatalog.normalizeQuery("مَشْرُوبَات"))
        assertEquals("عصير", ProductCatalog.normalizeQuery("عصير"))
        assertEquals("مياه", ProductCatalog.normalizeQuery("مياة"))
        assertEquals("زبادي", ProductCatalog.normalizeQuery("زبادى"))
        assertEquals("الوان", ProductCatalog.normalizeQuery("ألوان"))
        assertEquals("فواكه", ProductCatalog.normalizeQuery("فواكة"))
        // اللاتينية: توحيد حالة الأحرف وعلامات الترقيم
        assertEquals("coca cola", ProductCatalog.normalizeQuery("Coca-Cola"))
        assertEquals("coca cola zero", ProductCatalog.normalizeQuery("  COCA   cola, zero!! "))
        // العربية واللاتينية معاً والجمع بين الفراغات
        assertEquals("nestle nescafe classic", ProductCatalog.normalizeQuery("Nestlé  Nescafé Classic"))
        assertEquals("", ProductCatalog.normalizeQuery("   "))
    }

    @Test fun `search normalization is stable for arabic numerals and mixed text`() {
        assertEquals("6281007000016", ProductCatalog.normalizeQuery("6281007000016"))
        assertNotEquals("", ProductCatalog.normalizeQuery("حليب المراعي كامل الدسم"))
        assertEquals("حليب المراعي كامل الدسم", ProductCatalog.normalizeQuery("حَلِيبُ المَرَاعِي كَامِل الدَّسَم"))
    }

    @Test fun `category taxonomy is contiguous unique and includes all 26 product categories`() {
        val all = ProductCategories.ALL
        assertEquals(26, all.size)
        assertEquals((0 until 26).toList(), all.map { it.id })
        assertEquals(all.size, all.map { it.label }.toSet().size)
        assertTrue(all.all { it.label.isNotBlank() })
        assertEquals("منتجات أخرى", ProductCategories.label(ProductCategories.OTHER_ID))
        assertEquals(ProductCategories.OTHER_ID, ProductCategories.byId(1000).id)
        assertTrue(ProductCategories.isLiquid(ProductCategories.WATER_ID))
        assertTrue(ProductCategories.isLiquid(ProductCategories.SOFT_DRINKS_ID))
        assertTrue(ProductCategories.isLiquid(ProductCategories.JUICES_ID))
        assertFalse(ProductCategories.isLiquid(ProductCategories.DAIRY_ID))
        assertFalse(ProductCategories.isLiquid(ProductCategories.OTHER_ID))
        assertEquals(ProductCategories.DAIRY_ID, ProductCategories.byLabel("ألبان وأجبان")?.id)
        assertNull(ProductCategories.byLabel("فئة غير موجودة"))
    }
}
