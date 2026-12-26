package me.rn0x.qiwam.core.brand

/**
 * هندسة شعار «قِوام» 3.0 — المصدر الواحد لرسم الشعار في Compose وCanvas (PDF وبطاقات المشاركة).
 * جميع الإحداثيات على شبكة 1024×1024 مطابقة للملف docs/brand/logo.svg (المولّد: tools/build_brand_assets.py).
 */
object QiwamMark {
    const val VIEW = 1024f

    // ── البلاطة والخلفية ──
    const val TILE_X = 28f
    const val TILE_Y = 28f
    const val TILE_SIZE = 968f
    const val TILE_RADIUS = 211f
    const val TILE_PATH = "M239,28 H785 A211,211 0 0,1 996,239 V785 A211,211 0 0,1 785,996 H239 A211,211 0 0,1 28,785 V239 A211,211 0 0,1 239,28 Z"
    const val RECT_PATH = "M28,28 H996 V996 H28 Z"
    const val BAND_1_PATH = "M28 620 C92 382 257 171 467 77 C604 16 790 19 996 64 L996 996 L28 996 Z"
    const val BAND_2_PATH = "M28 28 H996 V116 C807 91 628 125 470 205 C269 307 128 474 28 665 Z"
    const val BAND_3_PATH = "M28 996 C190 846 350 773 522 745 C690 718 837 754 996 817 V996 Z"
    val TILE_STOPS = floatArrayOf(0f, 0.2f, 0.48f, 0.76f, 1f)
    val TILE_COLORS = intArrayOf(0xFF12C987.toInt(), 0xFF0AAB78.toInt(), 0xFF087B60.toInt(), 0xFF055B49.toInt(), 0xFF003F34.toInt())
    const val TILE_GRAD_X0 = 105.44f
    const val TILE_GRAD_Y0 = 47.36f
    const val TILE_GRAD_X1 = 937.92f
    const val TILE_GRAD_Y1 = 976.64f
    val GLOW_STOPS = floatArrayOf(0f, 0.55f, 1f)
    val GLOW_COLORS = intArrayOf(0x3839E6A7, 0x0F1AC48F, 0x000E8F72)
    const val GLOW_CX = 124.8f
    const val GLOW_CY = 47.36f
    const val GLOW_R = 871.2f
    const val BAND_1_COLOR = 0x17003F34
    const val BAND_2_COLOR = 0x1128D79B
    const val BAND_3_COLOR = 0x1A002F29

    // ── العلامة البيضاء (ق/ورقة) ──
    const val GLYPH_PATH = "M 774.8,410.8 Q 771.9,400.7 764.9,387.6 Q 757.8,374.5 747.8,363.8 Q 737.9,353.0 730.2,347.7 Q 722.6,342.3 715.6,338.8 Q 708.5,335.2 690.9,329.8 Q 673.3,324.5 656.9,322.7 Q 640.5,320.9 616.4,322.1 Q 592.4,323.3 571.8,326.9 Q 551.3,330.4 520.2,340.0 Q 489.1,349.5 473.9,356.0 Q 458.6,362.6 439.8,372.7 Q 421.1,382.8 408.7,391.1 Q 396.4,399.5 383.5,410.2 Q 370.6,420.9 360.1,431.6 Q 349.5,442.3 335.4,460.2 Q 321.3,478.1 " +
        "311.4,494.1 Q 301.4,510.2 296.7,520.9 L 292.0,531.6 L 310.8,514.4 Q 329.5,497.1 342.5,487.0 Q 355.4,476.9 376.5,463.2 Q 397.6,449.5 427.5,434.6 Q 457.4,419.7 478.0,412.6 Q 498.5,405.4 519.0,400.7 Q 539.6,395.9 550.1,394.7 Q 560.7,393.5 575.4,393.5 Q 590.0,393.5 598.2,394.7 Q 606.5,395.9 620.5,401.3 Q 634.6,406.6 640.5,410.8 Q 646.3,415.0 652.2,420.9 Q 658.1,426.9 663.4,435.8 Q 668.6,444.7 671.6,457.2 Q 674.5,469.7 " +
        "673.9,482.8 Q 673.3,495.9 668.1,513.2 Q 662.8,530.5 658.7,538.8 Q 654.6,547.1 647.5,557.8 Q 640.5,568.6 624.6,585.8 Q 608.8,603.1 597.1,612.6 Q 585.3,622.1 574.8,629.3 Q 564.2,636.4 539.0,649.5 Q 513.8,662.6 483.8,673.3 Q 453.9,684.0 428.1,690.0 Q 402.3,696.0 374.7,698.9 Q 347.1,701.9 327.8,701.9 Q 308.4,701.9 294.3,700.7 Q 280.3,699.5 262.7,696.6 Q 245.1,693.6 231.6,690.0 Q 218.1,686.4 200.5,679.9 Q 182.9,673.3 " +
        "162.9,662.6 L 143.0,651.9 L 147.7,659.0 Q 152.4,666.2 160.0,675.1 Q 167.6,684.0 178.2,694.2 Q 188.7,704.3 199.3,712.6 Q 209.9,721.0 233.9,735.2 Q 258.0,749.5 284.4,759.7 Q 310.8,769.8 331.3,773.9 Q 351.8,778.1 374.7,779.3 Q 397.6,780.5 424.0,777.5 Q 450.4,774.5 475.0,767.4 Q 499.7,760.3 524.9,748.3 Q 550.1,736.4 562.5,728.7 Q 574.8,721.0 589.4,709.6 Q 604.1,698.3 622.3,681.1 Q 640.5,663.8 648.1,653.7 Q 655.7,643.6 " +
        "667.5,630.5 Q 679.2,617.4 702.1,595.9 Q 725.0,574.5 734.9,563.8 Q 744.9,553.1 754.9,535.8 Q 764.9,518.5 768.4,509.6 Q 771.9,500.7 774.8,489.4 Q 777.8,478.1 778.9,469.7 Q 780.1,461.4 780.1,448.9 Q 780.1,436.4 778.9,428.7 Q 777.8,420.9 774.8,410.8 Z"
    val GLYPH_STOPS = floatArrayOf(0f, 1f)
    val GLYPH_COLORS = intArrayOf(0xFFFFFFFF.toInt(), 0xFFF7F8F5.toInt())
    const val GLYPH_GRAD_X0 = 219.452f
    const val GLYPH_GRAD_Y0 = 320.9f
    const val GLYPH_GRAD_X1 = 665.422f
    const val GLYPH_GRAD_Y1 = 780.5f

    // ── النقطتان الليمونيتان (تدرّج مشترك) ──
    val LIME_STOPS = floatArrayOf(0f, 0.52f, 1f)
    val LIME_COLORS = intArrayOf(0xFFE0FF87.toInt(), 0xFFC7F36B.toInt(), 0xFFA8EA3D.toInt())
    const val DOT_LEFT_CX = 479.1f
    const val DOT_LEFT_CY = 280.4f
    const val DOT_LEFT_R = 51.1f
    const val DOT_LEFT_GRAD_X0 = 444.352f
    const val DOT_LEFT_GRAD_Y0 = 233.388f
    const val DOT_LEFT_GRAD_X1 = 515.892f
    const val DOT_LEFT_GRAD_Y1 = 329.456f
    const val DOT_RIGHT_CX = 613.5f
    const val DOT_RIGHT_CY = 247.1f
    const val DOT_RIGHT_R = 51.4f
    const val DOT_RIGHT_GRAD_X0 = 578.548f
    const val DOT_RIGHT_GRAD_Y0 = 199.812f
    const val DOT_RIGHT_GRAD_X1 = 650.508f
    const val DOT_RIGHT_GRAD_Y1 = 296.444f

    // ── الورقة الليمونية والعرق الداكن ──
    const val LEAF_PATH = "M 919,508 C 870,552 805,559 747,591 C 677,625 642,683 623,747 C 615,770 614,800 619,821 C 653,778 710,758 762,744 C 836,720 888,672 909,612 C 918,580 922,542 919,508 Z"
    const val LEAF_GRAD_X0 = 663.28f
    const val LEAF_GRAD_Y0 = 520.52f
    const val LEAF_GRAD_X1 = 878.88f
    const val LEAF_GRAD_Y1 = 814.74f
    const val VEIN_PATH = "M 619,769 C 665,691 747,635 839,614 C 761,651 670,715 619,769 C 631,744 650,723 673,701 Z"
    const val VEIN_COLOR = 0xFF064A3C.toInt()
}
