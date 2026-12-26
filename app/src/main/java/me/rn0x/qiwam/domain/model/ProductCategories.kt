package me.rn0x.qiwam.domain.model

/** فئة من فئات مكتبة المنتجات الغذائية المدمجة (تصنيف حسب نوع المنتج لا حسب البلد). */
data class ProductCategory(val id: Int, val label: String)

/**
 * الفئات الموحّدة لمكتبة المنتجات بالباركود.
 * ترتيب المعرّفات (id) ثابت ويجب أن يطابق أداة بناء قاعدة المنتجات (tools/catalog/build_product_catalog.py)
 * وأن يطابق جدول categories داخل barcode_catalog.db.
 */
object ProductCategories {
    val ALL: List<ProductCategory> = listOf(
        ProductCategory(0, "ألبان وأجبان"),
        ProductCategory(1, "بيض"),
        ProductCategory(2, "مياه"),
        ProductCategory(3, "مشروبات غازية وطاقة"),
        ProductCategory(4, "عصائر ومشروبات"),
        ProductCategory(5, "قهوة وشاي"),
        ProductCategory(6, "مخبوزات"),
        ProductCategory(7, "حلويات وشوكولاتة"),
        ProductCategory(8, "بسكويت وكيك"),
        ProductCategory(9, "مثلجات"),
        ProductCategory(10, "وجبات خفيفة ومقرمشات"),
        ProductCategory(11, "مكسرات وبذور"),
        ProductCategory(12, "حبوب وإفطار"),
        ProductCategory(13, "أرز ومكرونة وحبوب"),
        ProductCategory(14, "زيوت وسمن"),
        ProductCategory(15, "صلصات وتوابل"),
        ProductCategory(16, "معلبات ومحفوظات"),
        ProductCategory(17, "لحوم ودواجن"),
        ProductCategory(18, "أسماك ومأكولات بحرية"),
        ProductCategory(19, "فواكه وخضروات"),
        ProductCategory(20, "تمور وعسل"),
        ProductCategory(21, "وجبات جاهزة ومجمدة"),
        ProductCategory(22, "أغذية الأطفال"),
        ProductCategory(23, "مكملات غذائية وبروتين"),
        ProductCategory(24, "بدائل نباتية"),
        ProductCategory(25, "منتجات أخرى")
    )

    const val OTHER_ID = 25
    const val DAIRY_ID = 0
    const val WATER_ID = 2
    const val SOFT_DRINKS_ID = 3
    const val JUICES_ID = 4
    const val COFFEE_TEA_ID = 5

    /** الفئات التي تُقاس عادةً بالملل (100 مل) بدل الغرامات. */
    val LIQUID_IDS = setOf(WATER_ID, SOFT_DRINKS_ID, JUICES_ID, COFFEE_TEA_ID)

    fun byId(id: Int): ProductCategory = ALL.firstOrNull { it.id == id } ?: ALL.last()

    fun byLabel(label: String): ProductCategory? {
        val target = label.trim()
        return ALL.firstOrNull { it.label == target }
    }

    fun label(id: Int): String = byId(id).label

    fun isLiquid(id: Int): Boolean = id in LIQUID_IDS
}
