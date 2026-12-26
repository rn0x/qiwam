package me.rn0x.qiwam.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Blender
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.EggAlt
import androidx.compose.material.icons.rounded.EmojiFoodBeverage
import androidx.compose.material.icons.rounded.EmojiNature
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Grass
import androidx.compose.material.icons.rounded.Icecream
import androidx.compose.material.icons.rounded.KebabDining
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RiceBowl
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.data.catalog.ProductCatalog
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.domain.model.Product
import me.rn0x.qiwam.domain.model.ProductCategories
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.EmptyState
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTextField
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.components.SecondaryButton
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.util.concurrent.Executors
import kotlin.math.roundToInt

private fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun productMealType(): MealType {
    val h = java.time.LocalTime.now().hour
    return when { h < 11 -> MealType.BREAKFAST; h < 16 -> MealType.LUNCH; h < 21 -> MealType.DINNER; else -> MealType.SNACK }
}

private const val LIBRARY_PAGE_SIZE = 60

private data class CategoryVisual(val icon: ImageVector, val color: Color)

/** أيقونة ولون مميز لكل فئة منتجات (تصنيف حسب نوع المنتج لا حسب البلد). */
private fun categoryVisual(categoryId: Int): CategoryVisual = when (categoryId) {
    0 -> CategoryVisual(Icons.Rounded.Blender, Color(0xFF2F80ED))
    1 -> CategoryVisual(Icons.Rounded.EggAlt, Color(0xFFD99A00))
    2 -> CategoryVisual(Icons.Rounded.WaterDrop, Color(0xFF1E9BD7))
    3 -> CategoryVisual(Icons.Rounded.EmojiFoodBeverage, Color(0xFFD64545))
    4 -> CategoryVisual(Icons.Rounded.LocalDrink, Color(0xFFE07B1A))
    5 -> CategoryVisual(Icons.Rounded.Coffee, Color(0xFF8D6E63))
    6 -> CategoryVisual(Icons.Rounded.BakeryDining, Color(0xFFB47B2A))
    7 -> CategoryVisual(Icons.Rounded.Cake, Color(0xFF8E44AD))
    8 -> CategoryVisual(Icons.Rounded.Cookie, Color(0xFFC27C0E))
    9 -> CategoryVisual(Icons.Rounded.Icecream, Color(0xFFE05A87))
    10 -> CategoryVisual(Icons.Rounded.Fastfood, Color(0xFFD9534F))
    11 -> CategoryVisual(Icons.Rounded.Spa, Color(0xFF6D8B3A))
    12 -> CategoryVisual(Icons.Rounded.Grain, Color(0xFFB58900))
    13 -> CategoryVisual(Icons.Rounded.RiceBowl, Color(0xFF2E8B57))
    14 -> CategoryVisual(Icons.Rounded.Opacity, Color(0xFFC9A227))
    15 -> CategoryVisual(Icons.Rounded.Restaurant, Color(0xFFCB4335))
    16 -> CategoryVisual(Icons.Rounded.ShoppingBasket, Color(0xFF2E86C1))
    17 -> CategoryVisual(Icons.Rounded.KebabDining, Color(0xFFA04000))
    18 -> CategoryVisual(Icons.Rounded.SetMeal, Color(0xFF2471A3))
    19 -> CategoryVisual(Icons.Rounded.Eco, Color(0xFF1E8449))
    20 -> CategoryVisual(Icons.Rounded.EmojiNature, Color(0xFF9C640C))
    21 -> CategoryVisual(Icons.Rounded.LunchDining, Color(0xFFB03A2E))
    22 -> CategoryVisual(Icons.Rounded.ChildCare, Color(0xFFD68910))
    23 -> CategoryVisual(Icons.Rounded.FitnessCenter, Color(0xFF5B2C6F))
    24 -> CategoryVisual(Icons.Rounded.Grass, Color(0xFF2E7D32))
    else -> CategoryVisual(Icons.Rounded.Category, Color(0xFF667085))
}

private fun categoryIdOf(product: Product): Int =
    ProductCategories.byLabel(product.category)?.id ?: ProductCategories.OTHER_ID

/** مطابقة منتج مخصص لنص بحث مُطبَّع (كل الكلمات يجب أن تظهر في الاسم/العلامة/الباركود/الفئة). */
private fun productMatchesQuery(product: Product, normalizedQuery: String): Boolean {
    if (normalizedQuery.isBlank()) return true
    val haystack = ProductCatalog.normalizeQuery(
        "${product.name} ${product.brand} ${product.category} ${product.barcode}"
    )
    return normalizedQuery.split(' ').filter { it.isNotBlank() }.all { haystack.contains(it) }
}

@Composable
fun BarcodeScreen(vm: QiwamViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val customProducts by vm.products.collectAsStateWithLifecycle()
    val catalogMeta by vm.catalogMeta.collectAsStateWithLifecycle()
    val catalogCategories by vm.catalogCategories.collectAsStateWithLifecycle()
    val catalogAvailable by vm.catalogAvailable.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var activeProduct by remember { mutableStateOf<Product?>(null) }
    var unknownBarcode by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var scannedOnce by remember { mutableStateOf<String?>(null) }
    var manualCode by remember { mutableStateOf("") }
    var hasPermission by remember { mutableStateOf(hasCameraPermission(context)) }
    var permissionDenied by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    // ===== حالة مكتبة المنتجات المدمجة =====
    var libraryQuery by rememberSaveable { mutableStateOf("") }
    // null = كل الفئات، -1 = منتجاتي المخصصة، >= 0 = فئة من المكتبة
    var selectedCategory by rememberSaveable { mutableStateOf<Int?>(null) }
    var catalogItems by remember { mutableStateOf<List<Product>>(emptyList()) }
    var totalResults by remember { mutableStateOf(0) }
    var hasMore by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var reloadTick by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    val catalogTotal = catalogMeta.total
    val libraryTotal = catalogTotal + customProducts.size

    LifecycleResumeEffect(Unit) {
        hasPermission = hasCameraPermission(context)
        onPauseOrDispose { }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        permissionDenied = !granted
    }

    fun handleCode(raw: String) {
        val code = raw.trim().filter { it.isDigit() }
        if (code.length < 4) {
            if (raw.isNotBlank()) vm.showMessage("أدخل باركوداً صحيحاً (4 أرقام على الأقل)")
            return
        }
        scannedOnce = code
        busy = true
        vm.lookupBarcode(code) { product ->
            busy = false
            if (product != null) {
                unknownBarcode = null
                activeProduct = product
            } else {
                activeProduct = null
                unknownBarcode = code
            }
        }
    }

    // إعادة تحميل أول صفحة عند تغيير البحث أو الفئة (مع مهلة قصيرة للكتابة)
    LaunchedEffect(tab, libraryQuery, selectedCategory, reloadTick) {
        if (tab != 1) return@LaunchedEffect
        if (libraryQuery.isNotBlank()) delay(260)
        if (selectedCategory == -1) {
            catalogItems = emptyList()
            totalResults = 0
            hasMore = false
            loading = false
            loadingMore = false
            loadFailed = false
            return@LaunchedEffect
        }
        loading = true
        loadingMore = false
        loadFailed = false
        catalogItems = emptyList()
        totalResults = 0
        hasMore = false
        val page = vm.loadCatalogPage(selectedCategory, libraryQuery, 0, LIBRARY_PAGE_SIZE)
        catalogItems = page.items
        val total = if (page.total >= 0) page.total else page.items.size
        totalResults = total
        hasMore = !page.failed && page.items.size == LIBRARY_PAGE_SIZE && page.items.size < total
        loadFailed = page.failed
        loading = false
    }

    val normalizedQuery = remember(libraryQuery) { ProductCatalog.normalizeQuery(libraryQuery) }

    val customMatched = remember(customProducts, selectedCategory, normalizedQuery) {
        when {
            selectedCategory == -1 || selectedCategory == null ->
                customProducts.filter { productMatchesQuery(it, normalizedQuery) }
            else -> {
                val label = ProductCategories.byId(selectedCategory ?: ProductCategories.OTHER_ID).label
                customProducts.filter { it.category == label && productMatchesQuery(it, normalizedQuery) }
            }
        }
    }

    val displayItems = remember(catalogItems, customMatched, selectedCategory) {
        if (selectedCategory == -1) customMatched
        else {
            val customCodes = customMatched.mapTo(HashSet()) { it.barcode }
            customMatched + catalogItems.filter { it.barcode !in customCodes }
        }
    }
    val displayTotal = if (selectedCategory == -1) customMatched.size else totalResults + customMatched.size

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "ماسح المنتجات الغذائية",
            subtitle = if (libraryTotal > 0) "قاعدة محلية مدمجة: ${Fmt.int(libraryTotal)} منتج • دون إنترنت" else "قاعدة محلية مدمجة تعمل دون إنترنت",
            onBack = onBack
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillChip("الماسح الضوئي", tab == 0, { tab = 0 }, Modifier.weight(1f), leading = Icons.Rounded.QrCodeScanner)
            PillChip(
                if (libraryTotal > 0) "المكتبة (${Fmt.int(libraryTotal)})" else "المكتبة",
                tab == 1, { tab = 1 }, Modifier.weight(1f), leading = Icons.Rounded.MenuBook
            )
        }

        if (tab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = BottomNavPadding()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp), border = false, shape = RoundedCornerShape(28.dp)) {
                        Box(Modifier.fillMaxWidth().height(270.dp).background(Color(0xFF071613))) {
                            if (hasPermission) {
                                if (activeProduct == null && unknownBarcode == null && !busy) {
                                    CameraScannerPreview(
                                        onBarcode = { code -> handleCode(code) },
                                        onError = { cameraError = it },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    ScannerFrameOverlay(Modifier.fillMaxSize())
                                } else {
                                    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                        Icon(Icons.Rounded.QrCodeScanner, null, tint = extra.lime, modifier = Modifier.size(42.dp))
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            if (busy) "جارٍ البحث في المكتبة المحلية…" else "تم إيقاف المسح مؤقتاً — أكمل الإجراء الظاهر ثم عد للمسح",
                                            color = Color.White, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                if (cameraError != null) {
                                    Box(Modifier.fillMaxSize().background(Color(0xCC071613)), contentAlignment = Alignment.Center) {
                                        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("تعذّر تشغيل الكاميرا", color = Color.White, style = MaterialTheme.typography.titleSmall)
                                            Spacer(Modifier.height(4.dp))
                                            Text(cameraError ?: "", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                                            Spacer(Modifier.height(8.dp))
                                            Text("يمكنك إدخال الباركود يدوياً بالأسفل.", color = extra.lime, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            } else {
                                Column(Modifier.fillMaxSize().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    IconBadge(Icons.Rounded.CameraAlt, extra.lime, Color.White.copy(alpha = 0.10f), size = 58.dp, iconSize = 30.dp)
                                    Spacer(Modifier.height(10.dp))
                                    Text("نحتاج صلاحية الكاميرا لمسح الباركود", color = Color.White, style = MaterialTheme.typography.titleSmall)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        if (permissionDenied) "تم رفض الصلاحية. يمكنك إدخال الباركود يدوياً بالأسفل، أو المحاولة مرة أخرى."
                                        else "تُستخدم الكاميرا للمسح فقط، ولا تُحفظ أي صور. يمكنك دائماً الإدخال يدوياً.",
                                        color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    PrimaryButton("السماح بالكاميرا", { permissionLauncher.launch(Manifest.permission.CAMERA) }, icon = Icons.Rounded.CameraAlt, container = extra.lime, contentColor = extra.onLime)
                                }
                            }
                        }
                    }
                }
                item {
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("أو أدخل الباركود يدوياً", style = MaterialTheme.typography.titleMedium)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QiwamTextField(manualCode, { manualCode = it.filter(Char::isDigit).take(14) }, "باركود المنتج", Modifier.weight(1f), KeyboardType.Number)
                                PrimaryButton("بحث", { handleCode(manualCode) }, enabled = manualCode.length >= 4, icon = Icons.Rounded.Search)
                            }
                            if (scannedOnce != null) {
                                Text("آخر باركود: $scannedOnce", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                if (libraryTotal > 0) "جرّب مسح أي منتج غذائي — المكتبة تضم ${Fmt.int(libraryTotal)} منتجاً مقسّمة إلى ${catalogCategories.size} فئة."
                                else "جرّب مسح باركود أي منتج غذائي — أو اكتبه يدوياً.",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (unknownBarcode != null) {
                    item {
                        AddProductForm(
                            barcode = unknownBarcode ?: "",
                            onCancel = { unknownBarcode = null },
                            onSaved = { product ->
                                vm.saveProduct(product)
                                unknownBarcode = null
                                activeProduct = product
                            }
                        )
                    }
                }
                item {
                    InfoBanner(
                        if (libraryTotal > 0) "المكتبة الغذائية المدمجة تضم ${Fmt.int(libraryTotal)} منتجاً من السعودية والخليج والدول العربية والعالم، مقسّمة حسب نوع المنتج. أي باركود غير موجود يمكنك حفظه محلياً مرة واحدة ليُتعرّف عليه لاحقاً دون إنترنت."
                        else "قاعدة المنتجات المحلية مدمجة داخل التطبيق. أي باركود غير موجود يمكنك حفظه محلياً مرة واحدة ليُتعرّف عليه لاحقاً دون إنترنت.",
                        icon = Icons.Rounded.QrCodeScanner
                    )
                }
            }
        } else {
            // ===== مكتبة المنتجات =====
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = BottomNavPadding()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp), border = false, shape = RoundedCornerShape(24.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconBadge(Icons.Rounded.MenuBook, extra.lime, Color(0xFF0B3328), size = 50.dp, iconSize = 26.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("المكتبة الغذائية المدمجة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    if (catalogTotal > 0) "${Fmt.int(catalogTotal)} منتج • ${catalogCategories.size} فئة غذائية • تعمل دون إنترنت"
                                    else "تصفّح المنتجات حسب الفئة دون إنترنت",
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "تصنيف حسب نوع المنتج — ألبان، مشروبات، حلويات، وجبات جاهزة وغيرها",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                item {
                    QiwamTextField(
                        libraryQuery, { libraryQuery = it.take(60) },
                        "ابحث بالاسم أو العلامة أو الباركود…",
                        Modifier.fillMaxWidth(), leadingIcon = Icons.Rounded.Search
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
                        item {
                            PillChip(
                                "الكل${if (catalogTotal > 0) " (${Fmt.int(catalogTotal + customProducts.size)})" else ""}",
                                selectedCategory == null, { selectedCategory = null }, leading = Icons.Rounded.Apps
                            )
                        }
                        if (customProducts.isNotEmpty()) {
                            item {
                                PillChip("منتجاتي (${customProducts.size})", selectedCategory == -1, { selectedCategory = -1 }, leading = Icons.Rounded.Bookmark)
                            }
                        }
                        items(catalogCategories, key = { it.id }) { category ->
                            PillChip(
                                "${category.label} (${Fmt.int(category.count)})",
                                selectedCategory == category.id,
                                { selectedCategory = category.id },
                                leading = categoryVisual(category.id).icon
                            )
                        }
                    }
                }
                item {
                    val queryText = libraryQuery.trim()
                    Text(
                        when {
                            loading -> "جارٍ البحث في المكتبة المحلية…"
                            loadFailed -> "تعذّر تحميل المكتبة"
                            queryText.isNotEmpty() -> "${Fmt.int(displayTotal)} نتيجة لـ «$queryText»"
                            selectedCategory == -1 -> "منتجاتك المحفوظة على جهازك (${customMatched.size})"
                            selectedCategory == null -> "${Fmt.int(displayTotal)} منتجاً في المكتبة — الأكثر شيوعاً أولاً"
                            else -> "${Fmt.int(displayTotal)} منتجاً في فئة ${ProductCategories.byId(selectedCategory ?: 0).label}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                when {
                    loading && displayItems.isEmpty() -> {
                        item {
                            Box(Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                            }
                        }
                    }
                    loadFailed && displayItems.isEmpty() -> {
                        item {
                            EmptyState(
                                Icons.Rounded.MenuBook, "تعذّر تحميل مكتبة المنتجات",
                                "حدث خطأ أثناء قراءة المكتبة المحلية. أعد المحاولة، وإن استمرت المشكلة أعد فتح التطبيق.",
                                actionLabel = "إعادة المحاولة",
                                onAction = { vm.refreshCatalogInfo(); reloadTick++ }
                            )
                        }
                    }
                    !loading && displayItems.isEmpty() -> {
                        item {
                            if (selectedCategory == -1) {
                                EmptyState(
                                    Icons.Rounded.Bookmark, "لا توجد منتجات محفوظة بعد",
                                    "عند مسح باركود غير موجود في المكتبة يمكنك حفظ المنتج محلياً وسيظهر هنا.",
                                    actionLabel = "العودة إلى الماسح الضوئي",
                                    onAction = { tab = 0 }
                                )
                            } else if (!catalogAvailable && catalogTotal == 0) {
                                EmptyState(
                                    Icons.Rounded.MenuBook, "مكتبة المنتجات غير متاحة",
                                    "تعذّر تجهيز المكتبة المحلية على هذا الجهاز. أعد فتح التطبيق للمحاولة مرة أخرى.",
                                    actionLabel = "إعادة المحاولة",
                                    onAction = { vm.refreshCatalogInfo(); reloadTick++ }
                                )
                            } else {
                                EmptyState(
                                    Icons.Rounded.Search, "لا توجد منتجات مطابقة",
                                    "جرّب كلمة أخرى أو اختر فئة مختلفة، أو أضف المنتج عبر الماسح الضوئي.",
                                    actionLabel = "عرض كل المنتجات",
                                    onAction = { libraryQuery = ""; selectedCategory = null }
                                )
                            }
                        }
                    }
                    else -> {
                        items(displayItems, key = { (if (it.isCustom) "c_" else "k_") + it.barcode }) { product ->
                            ProductListCard(product, onClick = { activeProduct = product })
                        }
                        if (hasMore && selectedCategory != -1) {
                            item(key = "load_more") {
                                LaunchedEffect(catalogItems.size, libraryQuery, selectedCategory, reloadTick) {
                                    if (loading || loadingMore || !hasMore) return@LaunchedEffect
                                    loadingMore = true
                                    val page = vm.loadCatalogPage(selectedCategory, libraryQuery, catalogItems.size, LIBRARY_PAGE_SIZE)
                                    loadingMore = false
                                    if (page.failed) {
                                        loadFailed = true
                                    } else {
                                        val existing = catalogItems.mapTo(HashSet()) { it.barcode }
                                        val more = page.items.filter { it.barcode !in existing }
                                        catalogItems = catalogItems + more
                                        if (page.items.size < LIBRARY_PAGE_SIZE || more.isEmpty()) hasMore = false
                                    }
                                }
                                Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                                    if (loadFailed) {
                                        SecondaryButton("تعذّر تحميل المزيد — إعادة المحاولة", { loadFailed = false; reloadTick++ }, icon = Icons.Rounded.Refresh)
                                    } else {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                            Text("جارٍ تحميل المزيد…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        } else if (displayItems.isNotEmpty() && selectedCategory != -1 && !loadFailed) {
                            item(key = "end_marker") {
                                Text(
                                    "نهاية النتائج — ${Fmt.int(displayTotal)} منتج",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                                )
                            }
                        } else if (loadFailed && displayItems.isNotEmpty()) {
                            item(key = "more_failed") {
                                Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    SecondaryButton("تعذّر تحميل المزيد — إعادة المحاولة", { loadFailed = false; reloadTick++ }, icon = Icons.Rounded.Refresh)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeProduct?.let { product ->
        ProductDetailSheet(
            product = product,
            onDismiss = { activeProduct = null },
            onAdd = { grams, meal -> vm.addProductToDiary(product, grams, meal) },
            onDelete = if (product.isCustom) ({ vm.deleteCustomProduct(product.barcode); activeProduct = null }) else null
        )
    }
}

// ================= الكاميرا =================
@Composable
private fun CameraScannerPreview(onBarcode: (String) -> Unit, onError: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnBarcode = rememberUpdatedState(onBarcode)
    val currentOnError = rememberUpdatedState(onError)
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val analysis = remember {
        ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
    }
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    LaunchedEffect(lifecycleOwner) {
        try {
            val cameraProvider = ProcessCameraProvider.awaitInstance(context)
            provider = cameraProvider
            val analyzer = BarcodeAnalyzer { code -> previewView.post { currentOnBarcode.value(code) } }
            analysis.setAnalyzer(executor, analyzer)
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val selector = CameraSelector.Builder().requireLensFacing(CameraSelector.LENS_FACING_BACK).build()
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
        } catch (t: Throwable) {
            currentOnError.value(t.message ?: "الكاميرا غير متاحة")
        }
    }
    DisposableEffect(lifecycleOwner) {
        onDispose {
            runCatching { provider?.unbindAll() }
            runCatching { analysis.clearAnalyzer() }
            runCatching { executor.shutdown() }
        }
    }
    AndroidView(factory = { previewView }, modifier = modifier)
}

private class BarcodeAnalyzer(private val onResult: (String) -> Unit) : ImageAnalysis.Analyzer {
    private val reader = MultiFormatReader().apply {
        val hints = mapOf(
            DecodeHintType.POSSIBLE_FORMATS to listOf(
                com.google.zxing.BarcodeFormat.EAN_13, com.google.zxing.BarcodeFormat.EAN_8,
                com.google.zxing.BarcodeFormat.CODE_128, com.google.zxing.BarcodeFormat.CODE_39,
                com.google.zxing.BarcodeFormat.UPC_A, com.google.zxing.BarcodeFormat.UPC_E,
                com.google.zxing.BarcodeFormat.QR_CODE
            ),
            DecodeHintType.TRY_HARDER to true
        )
        setHints(hints)
    }
    private var lastTime = 0L
    private var lastCode = ""

    override fun analyze(image: ImageProxy) {
        try {
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - lastTime < 650L && lastCode.isNotEmpty()) return
            val plane = image.planes[0]
            val buffer = plane.buffer
            val rowStride = plane.rowStride
            val w = image.width
            val h = image.height
            if (w <= 0 || h <= 0) return
            val y = ByteArray(w * h)
            buffer.rewind()
            if (rowStride == w || plane.pixelStride != 1) {
                val need = w * h
                buffer.get(y, 0, minOf(need, buffer.remaining()))
            } else {
                val row = ByteArray(w)
                for (r in 0 until h) {
                    buffer.position(r * rowStride)
                    buffer.get(row, 0, minOf(w, buffer.remaining()))
                    System.arraycopy(row, 0, y, r * w, w)
                }
            }
            var code: String? = decode(y, w, h)
            if (code == null) {
                val rotation = image.imageInfo.rotationDegrees
                if (rotation == 90 || rotation == 270) {
                    val rotated = ByteArray(w * h)
                    if (rotation == 90) {
                        for (yy in 0 until h) for (xx in 0 until w) rotated[xx * h + (h - 1 - yy)] = y[yy * w + xx]
                    } else {
                        for (yy in 0 until h) for (xx in 0 until w) rotated[(w - 1 - xx) * h + yy] = y[yy * w + xx]
                    }
                    code = decode(rotated, h, w)
                }
            }
            if (code != null && (code != lastCode || now - lastTime > 2500)) {
                lastCode = code
                lastTime = now
                onResult(code)
            }
        } catch (_: Throwable) {
        } finally {
            reader.reset()
            runCatching { image.close() }
        }
    }

    private fun decode(luminance: ByteArray, width: Int, height: Int): String? {
        return try {
            val source = PlanarYUVLuminanceSource(luminance, width, height, 0, 0, width, height, false)
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            reader.decodeWithState(bitmap).text
        } catch (_: NotFoundException) {
            null
        } catch (_: Throwable) {
            null
        }
    }
}

@Composable
private fun ScannerFrameOverlay(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "scan")
    val offset by transition.animateFloat(0.2f, 0.8f, infiniteRepeatable(tween(1700), RepeatMode.Reverse), label = "scanLine")
    val lime = Color(0xFFC7F36B)
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val frameW = size.minDimension * 0.78f
            val frameH = frameW * 0.56f
            val left = (size.width - frameW) / 2f
            val top = (size.height - frameH) / 2f - 8.dp.toPx()
            val corner = 30.dp.toPx()
            val stroke = 4.5.dp.toPx()
            val c = lime
            // الزوايا
            drawLine(c, Offset(left, top + corner), Offset(left, top), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(c, Offset(left, top), Offset(left + corner, top), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(c, Offset(left + frameW - corner, top), Offset(left + frameW, top), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(c, Offset(left + frameW, top), Offset(left + frameW, top + corner), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(c, Offset(left, top + frameH - corner), Offset(left, top + frameH), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(c, Offset(left, top + frameH), Offset(left + corner, top + frameH), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(c, Offset(left + frameW - corner, top + frameH), Offset(left + frameW, top + frameH), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(c, Offset(left + frameW, top + frameH - corner), Offset(left + frameW, top + frameH), strokeWidth = stroke, cap = StrokeCap.Round)
            // خط المسح المتحرك
            val lineY = top + frameH * offset
            drawLine(c.copy(alpha = 0.85f), Offset(left + 16.dp.toPx(), lineY), Offset(left + frameW - 16.dp.toPx(), lineY), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            drawRoundRect(c.copy(alpha = 0.10f), Offset(left, top), Size(frameW, frameH), CornerRadius(18.dp.toPx(), 18.dp.toPx()))
        }
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
            shape = RoundedCornerShape(50), color = Color(0xCC0B1F1A)
        ) {
            Text("وجّه الباركود داخل الإطار", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
        }
    }
}

// ================= عناصر العرض =================
private fun allergenLabel(code: String): String = when (code.lowercase()) {
    "gluten" -> "الجلوتين"
    "dairy" -> "الألبان"
    "nuts" -> "المكسرات"
    "peanut" -> "الفول السوداني"
    "eggs" -> "البيض"
    "fish" -> "الأسماك"
    "sesame" -> "السمسم"
    "soy" -> "الصويا"
    "shellfish" -> "القشريات"
    "molluscs" -> "الرخويات"
    "mustard" -> "الخردل"
    "celery" -> "الكرفس"
    "sulphites" -> "الكبريتيت"
    "lupin" -> "الترمس"
    else -> code
}

@Composable
private fun ProductListCard(product: Product, onClick: () -> Unit) {
    val categoryId = categoryIdOf(product)
    val visual = categoryVisual(categoryId)
    val color = visual.color
    QiwamCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(12.dp), shape = RoundedCornerShape(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(visual.icon, null, tint = color, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(product.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    if (product.brand.isBlank()) product.category else "${product.brand} • ${product.category}",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${product.caloriesPer100.roundToInt()} سعرة/100${product.servingUnit} • تنقيط ${product.nutritionScore}/100",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                    )
                    if (product.isCustom) {
                        Surface(shape = RoundedCornerShape(50), color = QiwamColors.extra.lime.copy(alpha = 0.40f)) {
                            Text(
                                "من إضافتي", modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = QiwamColors.extra.onLime, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductDetailSheet(product: Product, onDismiss: () -> Unit, onAdd: (Double, MealType) -> Unit, onDelete: (() -> Unit)?) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extra = QiwamColors.extra
    var gramsText by remember(product.barcode) { mutableStateOf(product.servingSize.roundToInt().coerceAtLeast(1).toString()) }
    var mealType by remember { mutableStateOf(productMealType()) }
    val grams = gramsText.toDoubleOrNull() ?: 0.0
    val facts = product.nutritionFor(grams)
    val categoryId = categoryIdOf(product)
    val visual = categoryVisual(categoryId)
    val color = visual.color
    val liquid = product.servingUnit == "مل"
    val unitLabel = if (liquid) "مل" else "غرام"
    val per100Label = if (liquid) "لكل 100 مل" else "لكل 100 غرام"

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 690.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(50.dp).clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    Icon(visual.icon, null, tint = color, modifier = Modifier.size(26.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(product.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        buildString {
                            if (product.brand.isNotBlank()) append(product.brand).append(" • ")
                            append(product.category).append(" • ").append(product.barcode)
                        },
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, "حذف المنتج", tint = MaterialTheme.colorScheme.error) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.14f)) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(visual.icon, null, tint = color, modifier = Modifier.size(14.dp))
                        Text(product.category, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(shape = RoundedCornerShape(50), color = extra.softSurface) {
                    Text("التنقيط الغذائي ${product.nutritionScore}/100", modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                }
                if (product.isCustom) {
                    Surface(shape = RoundedCornerShape(50), color = extra.lime.copy(alpha = 0.35f)) {
                        Text("من إضافتك", modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, color = extra.onLime, fontWeight = FontWeight.Bold)
                    }
                }
            }
            // القيم لكل 100
            QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("القيم الغذائية $per100Label", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProductNutrient("سعرات", "${product.caloriesPer100.roundToInt()}", extra.calorie, Modifier.weight(1f))
                        ProductNutrient("بروتين", "${Fmt.double(product.proteinPer100, 1)} غ", extra.protein, Modifier.weight(1f))
                        ProductNutrient("كارب", "${Fmt.double(product.carbsPer100, 1)} غ", extra.carbs, Modifier.weight(1f))
                        ProductNutrient("دهون", "${Fmt.double(product.fatPer100, 1)} غ", extra.fat, Modifier.weight(1f))
                    }
                    Text(
                        "ألياف ${Fmt.double(product.fiberPer100, 1)} غ • سكر ${Fmt.double(product.sugarPer100, 1)} غ • صوديوم ${product.sodiumPer100.roundToInt()} ملغ",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "قيم تقريبية من قاعدة المنتجات المدمجة (حسب ملصق المنتج) — راجع الملصق عند الحساسية أو الحالات الصحية.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (product.ingredients.isNotBlank()) {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("المكوّنات", style = MaterialTheme.typography.titleSmall)
                        Text(product.ingredients, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (product.allergens.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("مسببات الحساسية:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    product.allergens.take(4).forEach { a ->
                        Surface(shape = RoundedCornerShape(50), color = extra.calorie.copy(alpha = 0.14f)) {
                            Text(allergenLabel(a), modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, color = extra.calorie, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            // الإضافة إلى اليوميات
            QiwamCard(Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("أضف إلى يومياتك", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        QiwamTextField(gramsText, { gramsText = filterDecimal(it, 6) }, "الكمية", Modifier.weight(1f), KeyboardType.Decimal, suffix = unitLabel)
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${facts.calories.roundToInt()} سعرة", style = MaterialTheme.typography.titleMedium, color = extra.protein, fontWeight = FontWeight.ExtraBold)
                            Text("بروتين ${facts.protein.roundToInt()} غ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.5, 1.0, 1.5, 2.0).forEach { f ->
                            PillChip(
                                "×${if (f == f.toInt().toDouble()) f.toInt() else f}",
                                grams == product.servingSize * f, { gramsText = (product.servingSize * f).roundToInt().toString() }, Modifier.weight(1f)
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MealType.entries.forEach { type -> PillChip(type.label, mealType == type, { mealType = type }, Modifier.weight(1f)) }
                    }
                    PrimaryButton("أضف إلى ${mealType.label}", { if (grams > 0) onAdd(grams, mealType) }, Modifier.fillMaxWidth(), enabled = grams > 0, icon = Icons.Rounded.Check)
                }
            }
        }
    }
}

@Composable
private fun ProductNutrient(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AddProductForm(barcode: String, onCancel: () -> Unit, onSaved: (Product) -> Unit) {
    val extra = QiwamColors.extra
    var name by remember(barcode) { mutableStateOf("") }
    var brand by remember(barcode) { mutableStateOf("") }
    var category by remember(barcode) { mutableStateOf(ProductCategories.byId(ProductCategories.OTHER_ID).label) }
    var servingSize by remember(barcode) { mutableStateOf("100") }
    var servingUnit by remember(barcode) { mutableStateOf("غ") }
    var kcal by remember(barcode) { mutableStateOf("") }
    var protein by remember(barcode) { mutableStateOf("") }
    var carbs by remember(barcode) { mutableStateOf("") }
    var fat by remember(barcode) { mutableStateOf("") }
    var fiber by remember(barcode) { mutableStateOf("") }
    var sugar by remember(barcode) { mutableStateOf("") }
    var sodium by remember(barcode) { mutableStateOf("") }
    var ingredients by remember(barcode) { mutableStateOf("") }

    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("منتج جديد غير موجود في المكتبة", style = MaterialTheme.typography.titleMedium)
                    Text("الباركود: $barcode — سيُحفظ محلياً على جهازك", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onCancel) { Icon(Icons.Rounded.Close, "إلغاء") }
            }
            QiwamTextField(name, { name = it.take(60) }, "اسم المنتج *", Modifier.fillMaxWidth())
            QiwamTextField(brand, { brand = it.take(40) }, "العلامة التجارية", Modifier.fillMaxWidth())
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("فئة المنتج", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProductCategories.ALL.forEach { c ->
                        val visual = categoryVisual(c.id)
                        PillChip(c.label, category == c.label, { category = c.label }, leading = visual.icon)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QiwamTextField(servingSize, { servingSize = filterDecimal(it, 6) }, "حجم الحصة", Modifier.weight(1f), KeyboardType.Decimal)
                QiwamTextField(servingUnit, { servingUnit = it.take(8) }, "الوحدة", Modifier.weight(1f))
            }
            Text("القيم الغذائية لكل 100 من الوحدة:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QiwamTextField(kcal, { kcal = filterDecimal(it, 6) }, "سعرات *", Modifier.weight(1f), KeyboardType.Decimal)
                QiwamTextField(protein, { protein = filterDecimal(it, 5) }, "بروتين", Modifier.weight(1f), KeyboardType.Decimal)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QiwamTextField(carbs, { carbs = filterDecimal(it, 5) }, "كارب", Modifier.weight(1f), KeyboardType.Decimal)
                QiwamTextField(fat, { fat = filterDecimal(it, 5) }, "دهون", Modifier.weight(1f), KeyboardType.Decimal)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QiwamTextField(fiber, { fiber = filterDecimal(it, 5) }, "ألياف", Modifier.weight(1f), KeyboardType.Decimal)
                QiwamTextField(sugar, { sugar = filterDecimal(it, 5) }, "سكر", Modifier.weight(1f), KeyboardType.Decimal)
            }
            QiwamTextField(sodium, { sodium = filterDecimal(it, 6) }, "صوديوم (ملغ)", Modifier.fillMaxWidth(), KeyboardType.Decimal)
            QiwamTextField(ingredients, { ingredients = it.take(400) }, "المكوّنات", Modifier.fillMaxWidth(), singleLine = false, minLines = 2)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("إلغاء", onCancel, Modifier.weight(0.45f))
                PrimaryButton(
                    "احفظ المنتج محلياً",
                    {
                        val product = Product(
                            barcode = barcode, name = name.trim(), brand = brand.trim(),
                            category = category, servingSize = servingSize.toDoubleOrNull() ?: 100.0,
                            servingUnit = servingUnit.ifBlank { "غ" }, caloriesPer100 = kcal.toDoubleOrNull() ?: 0.0,
                            proteinPer100 = protein.toDoubleOrNull() ?: 0.0, carbsPer100 = carbs.toDoubleOrNull() ?: 0.0,
                            fatPer100 = fat.toDoubleOrNull() ?: 0.0, fiberPer100 = fiber.toDoubleOrNull() ?: 0.0,
                            sugarPer100 = sugar.toDoubleOrNull() ?: 0.0, sodiumPer100 = sodium.toDoubleOrNull() ?: 0.0,
                            ingredients = ingredients.trim(),
                            isCustom = true
                        )
                        onSaved(product)
                    },
                    Modifier.weight(0.75f),
                    enabled = name.isNotBlank() && kcal.toDoubleOrNull() != null,
                    icon = Icons.Rounded.Check
                )
            }
        }
    }
}
