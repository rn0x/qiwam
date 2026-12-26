package me.rn0x.qiwam.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import me.rn0x.qiwam.ai.AnalyzeOptions
import me.rn0x.qiwam.ai.MealAnalysisReport
import me.rn0x.qiwam.ai.PortionSizeChoice
import me.rn0x.qiwam.ai.SetupState
import me.rn0x.qiwam.ai.SpeechModelManager
import me.rn0x.qiwam.ai.SpeechModelState
import me.rn0x.qiwam.ai.SpeechModelStatus
import me.rn0x.qiwam.ai.VisionResult
import me.rn0x.qiwam.ai.VisionStatus
import me.rn0x.qiwam.core.util.ImageStore
import me.rn0x.qiwam.domain.ai.EstimatedIngredient
import me.rn0x.qiwam.domain.ai.FoodDisplayNames
import me.rn0x.qiwam.domain.ai.IngredientLibrary
import me.rn0x.qiwam.domain.ai.MealEstimate
import me.rn0x.qiwam.domain.ai.MealTextParser
import me.rn0x.qiwam.domain.ai.NutritionDb
import me.rn0x.qiwam.domain.ai.NutritionFood
import me.rn0x.qiwam.domain.ai.PortionEstimator
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.reports.MealShareStyle
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.SpeechUiState
import me.rn0x.qiwam.ui.TextRefineUiState
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTextField
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.components.SecondaryButton
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.io.File
import java.time.LocalTime
import kotlin.math.roundToInt

private fun defaultMealType(): MealType {
    val h = LocalTime.now().hour
    return when {
        h < 11 -> MealType.BREAKFAST
        h < 16 -> MealType.LUNCH
        h < 21 -> MealType.DINNER
        else -> MealType.SNACK
    }
}

@Composable
fun MealScanScreen(
    vm: QiwamViewModel,
    onBack: () -> Unit,
    onOpenSetup: () -> Unit = {},
    onOpenTables: () -> Unit = {},
    onOpenPlan: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    startAddIngredientDialog: Boolean = false,
    initialIngredientQuery: String = "",
    /** للاختبارات (debug) فقط: إبقاء النتيجة المحمّلة مسبقاً دون تصفير عند الدخول. */
    autoClear: Boolean = true
) {
    val state by vm.analysisState.collectAsStateWithLifecycle()
    val foods by vm.foods.collectAsStateWithLifecycle()
    val nutritionDb by vm.nutritionDb.collectAsStateWithLifecycle()
    val customFoods = remember(foods) { foods.filter { it.isCustom }.map { IngredientLibrary.fromFood(it) } }
    val setup by vm.setupState.collectAsStateWithLifecycle()
    val analysisOptions by vm.analysisOptions.collectAsStateWithLifecycle()
    val speechState by vm.speechState.collectAsStateWithLifecycle()
    val speechModel by vm.speechModelState.collectAsStateWithLifecycle()
    val textRefine by vm.textRefineState.collectAsStateWithLifecycle()
    val lastMealText by vm.lastMealText.collectAsStateWithLifecycle()
    val gemmaReady by vm.coachGemmaReady.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pendingMeal = remember { vm.consumePendingAddMeal() }
    var saveMealType by remember { mutableStateOf(pendingMeal ?: defaultMealType()) }
    var mealText by remember { mutableStateOf("") }
    var editIngredientIndex by remember { mutableStateOf<Int?>(null) }
    var showAddIngredient by remember { mutableStateOf(startAddIngredientDialog) }
    var showRenameMeal by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var attachPhotoOnly by remember { mutableStateOf(false) }
    var showShareStyleDialog by remember { mutableStateOf(false) }

    // كل دخول لشاشة «إضافة وجبة» يبدأ من جديد، وأي مغادرة تلغي التحليل/التسجيل الجاري وتمسح النتيجة القديمة
    LaunchedEffect(Unit) { if (autoClear) vm.clearAnalysis() }
    DisposableEffect(Unit) { onDispose { if (autoClear) vm.clearAnalysis() } }
    LaunchedEffect(state.mealTypeHint) {
        val hint = state.mealTypeHint
        if (hint != null && pendingMeal == null) saveMealType = hint
    }

    // صلاحية الميكروفون تُطلب في سياقها عند أول استخدام صوتي؛ الرفض يبقي الوصف النصي متاحاً
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.startVoiceRecording()
        else vm.showMessage("بدون صلاحية الميكروفون يمكنك كتابة وصف الوجبة نصاً")
    }
    fun onMicClick() {
        when {
            speechState.recording -> vm.stopVoiceRecording()
            speechState.transcribing -> {}
            speechModel.status != SpeechModelStatus.READY ->
                vm.showMessage("نزّل نموذج الصوت أولاً (${SpeechModelManager.SIZE_LABEL}) ثم اضغط الميكروفون")
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ->
                vm.startVoiceRecording()
            else -> micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val attach = attachPhotoOnly
        attachPhotoOnly = false
        if (uri != null) {
            scope.launch {
                val path = ImageStore.importUri(context, uri, "meal")
                if (path != null) {
                    if (attach) vm.setAnalysisImage(path) else vm.analyzeMealImage(path)
                } else vm.showMessage("تعذّر قراءة الصورة المختارة")
            }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingCameraFile
        val attach = attachPhotoOnly
        pendingCameraFile = null
        attachPhotoOnly = false
        if (success && file != null) {
            scope.launch {
                val path = ImageStore.importFile(context, file, "meal")
                runCatching { file.delete() }
                if (path != null) {
                    if (attach) vm.setAnalysisImage(path) else vm.analyzeMealImage(path)
                } else vm.showMessage("تعذّر قراءة الصورة الملتقطة")
            }
        } else {
            runCatching { file?.delete() }
        }
    }
    fun launchCamera(attachOnly: Boolean = false) {
        attachPhotoOnly = attachOnly
        runCatching {
            val file = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
            pendingCameraFile = file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraLauncher.launch(uri)
        }.onFailure {
            attachPhotoOnly = false
            vm.showMessage("لا تتوفر كاميرا — استخدم المعرض")
        }
    }
    fun launchGallery(attachOnly: Boolean = false) {
        attachPhotoOnly = attachOnly
        runCatching { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            .onFailure { attachPhotoOnly = false; vm.showMessage("تعذّر فتح المعرض") }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "إضافة وجبة",
            subtitle = "صورة • وصف نصي • صوت — محلياً دون إنترنت",
            onBack = onBack,
            actions = {
                if (state.analysis != null && !state.analyzing) {
                    IconButton(onClick = { vm.clearAnalysis() }) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = "وجبة جديدة", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when {
                state.analyzing -> {
                    item { AnalyzingCard(state.imagePath, state.stage, state.elapsedMs) }
                }
                state.error != null || state.needsSetup -> {
                    item {
                        ScanErrorCard(
                            state.error ?: "خطأ",
                            onRetry = { state.imagePath?.let { vm.analyzeMealImage(it) } },
                            onNew = { vm.clearAnalysis() },
                            needsSetup = state.needsSetup,
                            onOpenSetup = onOpenSetup,
                            onManual = { vm.startManualMeal() }
                        )
                    }
                }
                state.analysis == null -> {
                    item { ScanIntroCard(onCamera = { launchCamera() }, onGallery = { launchGallery() }, onManual = { vm.startManualMeal() }) }
                    item {
                        TextMealEntryCard(
                            text = mealText, onTextChange = { mealText = it.take(300) },
                            onParse = { vm.analyzeMealText(mealText) },
                            speechState = speechState, modelState = speechModel,
                            gemmaReady = gemmaReady, refineState = textRefine,
                            onMicClick = { onMicClick() },
                            onDownloadModel = { vm.downloadSpeechModel() },
                            onDismissError = { vm.dismissSpeechError() },
                            onRefineGemma = { vm.refineMealTextWithGemma(mealText) }
                        )
                    }
                    item {
                        QuickAddLinks(
                            onOpenPlan = onOpenPlan, onOpenTables = onOpenTables, onOpenHistory = onOpenHistory,
                            onSearchFoods = { vm.startManualMeal(); showAddIngredient = true }
                        )
                    }
                    item { AnalysisOptionsCard(analysisOptions) { w, sz, txt -> vm.updateAnalysisOptions(w, sz, txt) } }
                    item { ActiveModelCard(setup, onOpenSetup) }
                }
                else -> {
                    val analysis = state.analysis!!
                    val vision = analysis.vision
                    val est = analysis.estimate
                    when {
                        vision.status == VisionStatus.NOT_FOOD -> {
                            item { MealPhoto(state.imagePath) }
                            item {
                                NotFoodResultCard(
                                    reason = vision.rejectionReasonAr ?: "لم نكتشف طعاماً واضحاً في الصورة.",
                                    onCreateManual = { vm.startManualMeal() },
                                    onNew = { vm.clearAnalysis() }
                                )
                            }
                        }
                        vision.status == VisionStatus.UNCERTAIN || est == null -> {
                            item { MealPhoto(state.imagePath) }
                            item {
                                UncertainResultCard(
                                    vision = vision,
                                    onCreateManual = { vm.startManualMeal() },
                                    onNew = { vm.clearAnalysis() }
                                )
                            }
                        }
                        else -> {
                            val isManualMeal = vision.source == "إنشاء يدوي"
                            if (state.imagePath != null) {
                                item { MealPhoto(state.imagePath) }
                            } else if (isManualMeal) {
                                item {
                                    ManualPhotoCard(
                                        onCamera = { launchCamera(true) },
                                        onGallery = { launchGallery(true) }
                                    )
                                }
                            }
                            item {
                                DishHeaderCard(
                                    est = est,
                                    saved = state.saved,
                                    onRename = { showRenameMeal = true }
                                )
                            }
                            val isTextOrVoice = vision.source == MealTextParser.SOURCE_TEXT || vision.source == MealTextParser.SOURCE_VOICE
                            if (isTextOrVoice && !state.saved) {
                                item {
                                    TextRefineNotice(
                                        state = textRefine, gemmaReady = gemmaReady,
                                        canRefine = lastMealText.isNotBlank(),
                                        onRefine = {
                                            vm.refineMealTextWithGemma(
                                                lastMealText, baseAnalysis = analysis, source = vision.source, auto = false
                                            )
                                        }
                                    )
                                }
                            }
                            item { NutritionSummaryCard(est, analysis.report) }
                            item {
                                IngredientsHeader(
                                    count = est.ingredients.size,
                                    hiddenCount = est.ingredients.count { it.isEstimated },
                                    onAdd = { showAddIngredient = true }
                                )
                            }
                            if (est.ingredients.isEmpty()) {
                                item { EmptyIngredientsCard(onAdd = { showAddIngredient = true }) }
                            } else {
                                itemsIndexed(
                                    est.ingredients,
                                    key = { idx, ing -> "ing_${idx}_${ing.ontologyId ?: ing.nameAr}" }
                                ) { index, ing ->
                                    IngredientCard(
                                        ing = ing,
                                        modifier = Modifier.animateItem(),
                                        onMinus = { vm.rescaleIngredient(index, (ing.grams - if (ing.grams > 25) 10.0 else 5.0).coerceAtLeast(1.0)) },
                                        onPlus = { vm.rescaleIngredient(index, (ing.grams + if (ing.grams >= 25) 10.0 else 5.0).coerceAtMost(2000.0)) },
                                        onEdit = { editIngredientIndex = index },
                                        onRemove = { vm.removeAnalysisIngredient(index) }
                                    )
                                }
                            }
                            item {
                                SaveMealCard(
                                    est = est,
                                    saveMealType = saveMealType,
                                    saved = state.saved,
                                    onSelectType = { saveMealType = it },
                                    onSave = { vm.saveAnalysisToDiary(saveMealType) },
                                    onShare = { showShareStyleDialog = true },
                                    onNew = { vm.clearAnalysis(); mealText = "" }
                                )
                            }
                            item {
                                Text(
                                    "التقدير آلي وقد يختلف عن الوزن الفعلي. التطبيق إرشادي وليس بديلاً عن استشارة أخصائي تغذية.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editIngredientIndex?.let { idx ->
        val ing = state.analysis?.estimate?.ingredients?.getOrNull(idx)
        if (ing != null) {
            IngredientEditDialog(ing.nameAr, ing.grams, onDismiss = { editIngredientIndex = null }) { newGrams ->
                vm.rescaleIngredient(idx, newGrams)
                editIngredientIndex = null
            }
        }
    }
    if (showAddIngredient) {
        AddIngredientDialog(
            db = nutritionDb,
            customFoods = customFoods,
            initialQuery = initialIngredientQuery,
            onDismiss = { showAddIngredient = false },
            onAddFood = { food, grams -> vm.addAnalysisIngredient(food, grams); showAddIngredient = false },
            onAddCustom = { name, grams, k, p, c, f -> vm.addCustomAnalysisIngredient(name, grams, k, p, c, f); showAddIngredient = false }
        )
    }
    if (showRenameMeal) {
        val current = state.analysis?.estimate?.dishNameAr.orEmpty()
        RenameMealDialog(current = current, onDismiss = { showRenameMeal = false }) { name ->
            vm.renameAnalysisMeal(name); showRenameMeal = false
        }
    }
    if (showShareStyleDialog) {
        MealShareStyleDialog(
            onDismiss = { showShareStyleDialog = false },
            onSelect = { style ->
                showShareStyleDialog = false
                vm.shareAnalysisCard(style)
            }
        )
    }
}

@Composable
internal fun MealShareStyleDialog(onDismiss: () -> Unit, onSelect: (MealShareStyle) -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        QiwamCard(
            Modifier.fillMaxWidth(0.93f),
            containerColor = MaterialTheme.colorScheme.surface,
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("اختر تصميم بطاقة المشاركة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("الصورة تظهر كاملة دون قص في جميع التصاميم", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق") }
                }
                MealShareStyleOption(
                    icon = Icons.Rounded.PhotoCamera,
                    title = MealShareStyle.FULL_PHOTO.label,
                    desc = "الصورة الأصلية كاملة بأبعادها مع الشعار والسعرات والماكروز فقط كعلامة مائية",
                    onClick = { onSelect(MealShareStyle.FULL_PHOTO) }
                )
                MealShareStyleOption(
                    icon = Icons.Rounded.Restaurant,
                    title = "${MealShareStyle.SQUARE_CARD.label} (1080×1080)",
                    desc = "الصورة كاملة على خلفية أنيقة مع السعرات والماكروز — مناسبة للانستقرام",
                    onClick = { onSelect(MealShareStyle.SQUARE_CARD) }
                )
                MealShareStyleOption(
                    icon = Icons.Rounded.Description,
                    title = "${MealShareStyle.DETAILED_CARD.label} (1080×1350)",
                    desc = "الصورة كاملة مع لوحة السعرات والماكروز وقائمة المكوّنات",
                    onClick = { onSelect(MealShareStyle.DETAILED_CARD) }
                )
            }
        }
    }
}

@Composable
private fun MealShareStyleOption(icon: ImageVector, title: String, desc: String, onClick: () -> Unit) {
    val extra = QiwamColors.extra
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = extra.softSurface,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconBadge(icon, MaterialTheme.colorScheme.primary, extra.softSurface, size = 40.dp, iconSize = 20.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ===== صورة الوجبة =====

@Composable
private fun MealPhoto(imagePath: String?) {
    if (imagePath == null) return
    Box(Modifier.fillMaxWidth().height(252.dp).clip(RoundedCornerShape(28.dp))) {
        AsyncImage(
            model = File(imagePath), contentDescription = "صورة الوجبة",
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
        )
    }
}

// ===== البطاقات الرئيسية للنتيجة =====

@Composable
private fun DishHeaderCard(est: MealEstimate, saved: Boolean, onRename: () -> Unit) {
    val extra = QiwamColors.extra
    val unnamed = est.dishNameAr.isBlank() || est.dishNameAr == "وجبة"
    val title = if (unnamed) "وجبة جديدة" else est.dishNameAr
    val visible = est.ingredients.filter { !it.isEstimated }
    val hiddenCount = est.ingredients.size - visible.size
    // وصف الوجبة = أسماء المكوّنات الظاهرة الفعلية فقط (يتحدّث تلقائياً عند تعديل المكوّنات) — لا يدخل في الحساب.
    val description = remember(est.ingredients) {
        FoodDisplayNames.composeDishTitle(visible.map { it.nameAr to it.grams })
    }
    val countLabel = when (est.ingredients.size) {
        0 -> "لا مكوّنات بعد"
        1 -> "مكوّن واحد"
        2 -> "مكوّنان"
        else -> "${est.ingredients.size} مكوّنات"
    }
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Rounded.Restaurant, MaterialTheme.colorScheme.primary, extra.softSurface, size = 46.dp, iconSize = 23.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("اسم الوجبة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
                if (!saved) {
                    Surface(shape = CircleShape, color = extra.softSurface, onClick = onRename) {
                        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Edit, contentDescription = "تعديل اسم الوجبة", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
            if (est.ingredients.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetaChip(PortionEstimator.displayGrams(est.totalGrams))
                    MetaChip(countLabel)
                    if (hiddenCount > 0) {
                        MetaChip(
                            "منها $hiddenCount محتمل",
                            contentColor = extra.warning,
                            container = extra.warning.copy(alpha = 0.14f)
                        )
                    }
                }
            }
            if (visible.size >= 2 && description.isNotBlank()) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(extra.softSurfaceAlt)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("وصف الوجبة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun MetaChip(
    text: String,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    container: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    Surface(shape = RoundedCornerShape(50), color = container) {
        Text(
            text, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall, color = contentColor, fontWeight = FontWeight.Medium, maxLines = 1
        )
    }
}

@Composable
private fun NutritionSummaryCard(est: MealEstimate, report: MealAnalysisReport?) {
    val extra = QiwamColors.extra
    val proteinKcal = est.totalProtein * 4.0
    val carbKcal = est.totalCarbs * 4.0
    val fatKcal = est.totalFat * 9.0
    val macrosKcal = proteinKcal + carbKcal + fatKcal
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp), containerColor = extra.softSurface, border = false) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Rounded.LocalFireDepartment, extra.calorie, extra.calorie.copy(alpha = 0.16f), size = 48.dp, iconSize = 26.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("السعرات التقديرية", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${est.totalCalories.roundToInt()}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.width(6.dp))
                        Text("سعرة", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
                    }
                }
                val range = report?.range90
                if (range != null && range.kcalHigh > range.kcalLow) {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
                        Column(
                            Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text("النطاق التقريبي", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${range.kcalLow.roundToInt()}–${range.kcalHigh.roundToInt()}",
                                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            if (macrosKcal > 0.5) {
                Row(
                    Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surface)
                ) {
                    if (proteinKcal > 0.0) Box(Modifier.weight(proteinKcal.toFloat()).height(8.dp).background(extra.protein))
                    if (carbKcal > 0.0) Box(Modifier.weight(carbKcal.toFloat()).height(8.dp).background(extra.carbs))
                    if (fatKcal > 0.0) Box(Modifier.weight(fatKcal.toFloat()).height(8.dp).background(extra.fat))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MacroStat("بروتين", "${est.totalProtein.roundToInt()} غ", Icons.Rounded.FitnessCenter, extra.protein, Modifier.weight(1f))
                MacroStat("كارب", "${est.totalCarbs.roundToInt()} غ", Icons.Rounded.Grain, extra.carbs, Modifier.weight(1f))
                MacroStat("دهون", "${est.totalFat.roundToInt()} غ", Icons.Rounded.WaterDrop, extra.fat, Modifier.weight(1f))
            }
            if (report != null && report.hiddenAdjustments.isNotEmpty()) {
                EstimateNotice(
                    "المكوّنات المحتملة غير الظاهرة في الصورة (مثل الزيت أو الملح) أُضيفت بكميات تقديرية صغيرة. يمكنك تعديل أوزانها أو حذفها.",
                    extra.warning
                )
            }
            if (report != null && report.uncertaintyReasons.contains(MealAnalysisReport.REASON_DATABASE_MATCH_LOW)) {
                EstimateNotice("بعض المكوّنات غير معروفة — يمكنك إضافتها يدوياً.", extra.warning)
            }
        }
    }
}

@Composable
private fun EstimateNotice(text: String, accent: Color) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Rounded.Info, null, tint = accent, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun MacroStat(label: String, value: String, icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun IngredientsHeader(count: Int, hiddenCount: Int, onAdd: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("المكوّنات", style = MaterialTheme.typography.titleLarge)
            val base = when (count) {
                0 -> "أضف مكوّنات الوجبة"
                1 -> "مكوّن واحد"
                2 -> "مكوّنان"
                else -> "$count مكوّنات"
            }
            val subtitle = if (count == 0) base else buildString {
                append(base)
                if (hiddenCount > 0) append(" • منها $hiddenCount محتمل")
                append(" • اضغط على الوزن لتعديله")
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary, onClick = onAdd) {
            Row(
                Modifier.heightIn(min = 40.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                Text("إضافة", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EmptyIngredientsCard(onAdd: () -> Unit) {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp), onClick = onAdd) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Rounded.RestaurantMenu, MaterialTheme.colorScheme.primary, extra.softSurface, size = 44.dp, iconSize = 22.dp)
            Text("لا توجد مكوّنات بعد — اضغط لإضافة مكوّن من المكتبة أو مخصّص.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun IngredientCard(
    ing: EstimatedIngredient,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = QiwamColors.extra
    val estimated = ing.isEstimated
    val accent = if (estimated) extra.warning else MaterialTheme.colorScheme.primary
    QiwamCard(modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp), shape = RoundedCornerShape(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                IconBadge(
                    if (estimated) Icons.Rounded.Info else Icons.Rounded.RestaurantMenu,
                    accent, accent.copy(alpha = 0.14f), size = 38.dp, iconSize = 19.dp
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            ing.nameAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
                        )
                        if (estimated) {
                            Surface(shape = RoundedCornerShape(50), color = extra.warning.copy(alpha = 0.16f)) {
                                Text(
                                    "محتمل", modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall, color = extra.warning,
                                    fontWeight = FontWeight.Bold, maxLines = 1
                                )
                            }
                        }
                    }
                    Text(
                        (if (estimated) "كمية تقديرية • " else "") +
                            "بروتين ${ing.protein.roundToInt()} غ • كارب ${ing.carbs.roundToInt()} غ • دهون ${ing.fat.roundToInt()} غ",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${ing.calories.roundToInt()}", style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    Text("سعرة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StepButton(Icons.Rounded.Remove, "تقليل الوزن", onMinus)
                Surface(shape = RoundedCornerShape(50), color = extra.softSurface, onClick = onEdit) {
                    Row(
                        Modifier.heightIn(min = 40.dp).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(PortionEstimator.displayGrams(ing.grams), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Icon(Icons.Rounded.Edit, contentDescription = "تعديل الوزن", tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), modifier = Modifier.size(13.dp))
                    }
                }
                StepButton(Icons.Rounded.Add, "زيادة الوزن", onPlus)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف المكوّن", tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun StepButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Surface(shape = CircleShape, color = QiwamColors.extra.softSurface, onClick = onClick) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(icon, desc, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SaveMealCard(
    est: MealEstimate,
    saveMealType: MealType,
    saved: Boolean,
    onSelectType: (MealType) -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onNew: () -> Unit
) {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val accent = if (saved) extra.success else MaterialTheme.colorScheme.primary
                IconBadge(
                    if (saved) Icons.Rounded.Check else Icons.Rounded.Restaurant,
                    accent, accent.copy(alpha = 0.14f), size = 38.dp, iconSize = 19.dp
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        if (saved) "تم حفظ الوجبة" else "أضف الوجبة إلى يومياتك",
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (saved) "حُفظت في ${saveMealType.label}" else "اختر الوجبة ثم احفظها لمتابعة يومك",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!saved) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MealType.entries.chunked(2).forEach { rowTypes ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowTypes.forEach { type ->
                                PillChip(type.label, saveMealType == type, { onSelectType(type) }, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (saved) {
                    MealResultActionButton(
                        text = "إضافة وجبة جديدة", icon = Icons.Rounded.Refresh,
                        primary = true, onClick = onNew, modifier = Modifier.weight(1f)
                    )
                } else {
                    MealResultActionButton(
                        text = "احفظ في اليوميات", icon = Icons.Rounded.Check,
                        primary = true, onClick = onSave, modifier = Modifier.weight(1f),
                        enabled = est.ingredients.isNotEmpty()
                    )
                }
                // مشاركة بطاقة الوجبة متاحة فقط لنتيجة تحليل الصورة (الذكاء الاصطناعي)
                MealResultActionButton(
                    text = "مشاركة", icon = Icons.Rounded.Share,
                    primary = false, onClick = onShare, modifier = Modifier.weight(1f),
                    enabled = est.ingredients.isNotEmpty()
                )
            }
        }
    }
}

/**
 * زر إجراء موحّد لنتيجة التحليل: نفس الحجم والشكل والمسافات للأساسي والثانوي،
 * مع شارة أيقونة دائرية وظل خفيف للزر الأساسي.
 */
@Composable
internal fun MealResultActionButton(
    text: String,
    icon: ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
    val content: @Composable () -> Unit = {
        val tint = LocalContentColor.current
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
    if (primary) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.height(56.dp),
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                disabledContainerColor = colors.primary.copy(alpha = 0.35f),
                disabledContentColor = colors.onPrimary.copy(alpha = 0.7f)
            ),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 3.dp,
                pressedElevation = 0.dp,
                focusedElevation = 3.dp,
                hoveredElevation = 4.dp,
                disabledElevation = 0.dp
            ),
            contentPadding = contentPadding
        ) { content() }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.height(56.dp),
            shape = shape,
            border = BorderStroke(1.4.dp, colors.primary.copy(alpha = if (enabled) 0.6f else 0.25f)),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = colors.primary,
                disabledContentColor = colors.primary.copy(alpha = 0.4f)
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp, pressedElevation = 0.dp, disabledElevation = 0.dp),
            contentPadding = contentPadding
        ) { content() }
    }
}

// ===== حالات الانتظار والخطأ والمقدمة =====

@Composable
private fun AnalyzingCard(imagePath: String?, stage: String, elapsedMs: Long) {
    val primary = MaterialTheme.colorScheme.primary
    val seconds = (elapsedMs / 1000L).toInt()
    val timeLabel = if (seconds < 60) "$seconds" else "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
    val unitLabel = if (seconds < 60) "ث" else "د"
    val pulse by rememberInfiniteTransition(label = "analysisPulse").animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "pulseAlpha"
    )
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        MealPhoto(imagePath)
        QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(22.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(100.dp), color = primary, strokeWidth = 6.dp,
                        trackColor = primary.copy(alpha = 0.12f)
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(timeLabel, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = primary.copy(alpha = 0.55f + 0.45f * pulse))
                        Text(unitLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text("جارٍ تحليل وجبتك محلياً…", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Surface(shape = RoundedCornerShape(50), color = primary.copy(alpha = 0.10f)) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Psychology, null, tint = primary, modifier = Modifier.size(15.dp))
                        Text(
                            stage.ifBlank { "جارٍ التحليل…" },
                            style = MaterialTheme.typography.labelMedium, color = primary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                    color = primary, trackColor = primary.copy(alpha = 0.12f)
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                    Text("صورتك تبقى على جهازك", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ScanErrorCard(
    message: String, onRetry: () -> Unit, onNew: () -> Unit,
    needsSetup: Boolean = false, onOpenSetup: () -> Unit = {}, onManual: () -> Unit = {}
) {
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            IconBadge(
                if (needsSetup) Icons.Rounded.Psychology else Icons.Rounded.ErrorOutline,
                if (needsSetup) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                if (needsSetup) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                size = 58.dp, iconSize = 30.dp
            )
            Text(if (needsSetup) "نماذج التحليل غير مكتملة" else "تعذّر تحليل الصورة", style = MaterialTheme.typography.titleMedium)
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (needsSetup) {
                PrimaryButton("فتح إعداد الذكاء المحلي", onOpenSetup, Modifier.fillMaxWidth(), icon = Icons.Rounded.Psychology)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("صورة جديدة", onNew, icon = Icons.Rounded.Refresh)
                    PrimaryButton("إعادة المحاولة", onRetry)
                }
            }
            if (needsSetup) {
                SecondaryButton("الإدخال اليدوي بدلاً من الصورة", onManual, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
            }
        }
    }
}

@Composable
private fun AnalysisOptionsCard(options: AnalyzeOptions, onApply: (Double?, PortionSizeChoice, String) -> Unit) {
    val extra = QiwamColors.extra
    var expanded by remember { mutableStateOf(false) }
    var weightText by remember { mutableStateOf(options.weightHintG?.let { it.toInt().toString() } ?: "") }
    var note by remember { mutableStateOf(options.userText) }
    var size by remember { mutableStateOf(options.sizeChoice) }
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp), containerColor = extra.softSurface, border = false) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.Tune, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surface, size = 40.dp, iconSize = 20.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("خيارات إضافية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("وزن • حجم الحصة • ملاحظة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface, onClick = { expanded = !expanded }) {
                    Text(
                        if (expanded) "إخفاء" else "تعديل",
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold
                    )
                }
            }
            AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QiwamTextField(weightText, { weightText = it.filter { c -> c.isDigit() }.take(4) }, "وزن الطعام بالغرام (اختياري)", Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PortionSizeChoice.entries.forEach { s ->
                            PillChip(s.labelAr, size == s, { size = s }, Modifier.weight(1f))
                        }
                    }
                    QiwamTextField(note, { note = it.take(100) }, "ملاحظة (مثل: بدون زيت)", Modifier.fillMaxWidth())
                    PrimaryButton("تطبيق", {
                        onApply(weightText.toDoubleOrNull(), size, note.trim()); expanded = false
                    }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun ManualPhotoCard(onCamera: () -> Unit, onGallery: () -> Unit) {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp), containerColor = extra.softSurface, border = false) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Rounded.PhotoCamera, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surface, size = 42.dp, iconSize = 21.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("صورة الوجبة (اختياري)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("أضف صورة للطبق أو الوجبة لتبقى في اليوميات والمشاركة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("الكاميرا", onCamera, Modifier.weight(1f), icon = Icons.Rounded.CameraAlt)
                SecondaryButton("المعرض", onGallery, Modifier.weight(1f), icon = Icons.Rounded.PhotoLibrary)
            }
        }
    }
}

@Composable
private fun ScanIntroCard(onCamera: () -> Unit, onGallery: () -> Unit, onManual: () -> Unit) {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp), border = false, shape = RoundedCornerShape(28.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier.fillMaxWidth().height(178.dp)
                    .background(Brush.linearGradient(listOf(extra.heroStart, extra.heroEnd))),
                contentAlignment = Alignment.Center
            ) {
                // لمسات زخرفية هادئة
                Box(Modifier.size(150.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.05f)).align(Alignment.TopStart).padding(0.dp))
                Box(Modifier.size(90.dp).clip(CircleShape).background(extra.lime.copy(alpha = 0.10f)).align(Alignment.BottomEnd))
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.CameraAlt, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Text("أضف وجبتك", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text("صورة أو وصف نصي أو تسجيل صوتي — محلياً دون إنترنت", color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.bodySmall)
                }
            }
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("التقاط صورة للوجبة", onCamera, Modifier.fillMaxWidth(), icon = Icons.Rounded.CameraAlt)
                SecondaryButton("اختيار صورة من المعرض", onGallery, Modifier.fillMaxWidth(), icon = Icons.Rounded.PhotoLibrary)
                SecondaryButton("إنشاء وجبة يدوياً (بحث الأطعمة)", onManual, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("صورك تبقى على جهازك", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ActiveModelCard(setup: SetupState, onOpenSetup: () -> Unit) {
    val spec = me.rn0x.qiwam.ai.VlmModelCatalog.GEMMA4
    val ready = setup.allDone
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp), onClick = onOpenSetup) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Rounded.Psychology, if (ready) extra.success else extra.warning, (if (ready) extra.success else extra.warning).copy(alpha = 0.14f), size = 42.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("نموذج التحليل", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    if (ready) "${spec.familyAr} • جاهز دون إنترنت" else "الإعداد غير مكتمل (${setup.percent}%)",
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun NotFoodResultCard(reason: String, onCreateManual: () -> Unit, onNew: () -> Unit) {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            IconBadge(Icons.Rounded.Restaurant, extra.warning, extra.warning.copy(alpha = 0.14f), size = 56.dp, iconSize = 28.dp)
            Text("لم نعثر على وجبة حقيقية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            SecondaryButton("إنشاء وجبة يدوياً", onCreateManual, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
            PrimaryButton("صورة جديدة", onNew, Modifier.fillMaxWidth(), icon = Icons.Rounded.Refresh)
        }
    }
}

@Composable
private fun UncertainResultCard(
    vision: VisionResult,
    onCreateManual: () -> Unit,
    onNew: () -> Unit
) {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.ErrorOutline, extra.warning, extra.warning.copy(alpha = 0.14f), size = 44.dp, iconSize = 22.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("لم نتعرف على المكوّنات بثقة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val msg = vision.note.takeIf { it.isNotBlank() } ?: "أعد تصوير الطبق أو أنشئ وجبة جديدة وأضف مكوّناتها يدوياً."
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SecondaryButton("إنشاء وجبة يدوياً", onCreateManual, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
            SecondaryButton("صورة جديدة", onNew, Modifier.fillMaxWidth(), icon = Icons.Rounded.Refresh)
        }
    }
}

// ===== النوافذ الحوارية =====

@Composable
private fun IngredientEditDialog(name: String, currentGrams: Double, onDismiss: () -> Unit, onApply: (Double) -> Unit) {
    var gramsText by remember { mutableStateOf(if (currentGrams % 1.0 == 0.0) currentGrams.toInt().toString() else currentGrams.toString()) }
    val grams = gramsText.toDoubleOrNull()
    Dialog(onDismissRequest = onDismiss) {
        QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("تعديل الوزن", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                QiwamTextField(gramsText, { gramsText = filterDecimal(it, 6) }, "الوزن", Modifier.fillMaxWidth(), KeyboardType.Decimal, suffix = "غرام")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(50, 100, 150, 200).forEach { preset ->
                        PillChip("$preset", gramsText.toDoubleOrNull() == preset.toDouble(), { gramsText = preset.toString() }, Modifier.weight(1f))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("إلغاء", onDismiss, Modifier.weight(1f))
                    PrimaryButton("تطبيق", { if (grams != null && grams > 0) onApply(grams) }, Modifier.weight(1f), enabled = grams != null && grams > 0)
                }
            }
        }
    }
}

@Composable
private fun AddIngredientDialog(
    db: NutritionDb?,
    customFoods: List<NutritionFood>,
    initialQuery: String = "",
    onDismiss: () -> Unit,
    onAddFood: (NutritionFood, Double) -> Unit,
    onAddCustom: (String, Double, Double, Double, Double, Double) -> Unit
) {
    var mode by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf(initialQuery) }
    var category by remember { mutableStateOf<String?>(null) }
    var selectedFood by remember { mutableStateOf<NutritionFood?>(null) }
    var gramsText by remember { mutableStateOf("100") }
    var customName by remember { mutableStateOf("") }
    var customGrams by remember { mutableStateOf("100") }
    var customKcal by remember { mutableStateOf("") }
    var customProtein by remember { mutableStateOf("") }
    var customCarbs by remember { mutableStateOf("") }
    var customFat by remember { mutableStateOf("") }
    val result = remember(db, customFoods, query, category) {
        db?.let { IngredientLibrary.search(it, query, category, customFoods, limit = 200) }
    }
    val displayItems = result?.items.orEmpty()
    val totalLibrary = result?.totalLibrary ?: 0
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        QiwamCard(Modifier.fillMaxWidth(0.94f), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(16.dp)) {
            Column(Modifier.heightIn(max = 700.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("إضافة مكوّن", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillChip("من المكتبة", mode == 0, { mode = 0 }, Modifier.weight(1f))
                    PillChip("مكوّن مخصص", mode == 1, { mode = 1 }, Modifier.weight(1f))
                }
                if (mode == 0) {
                    QiwamTextField(query, { query = it; selectedFood = null }, "ابحث في المكتبة (أرز، دجاج، طماطم، فاصوليا…)", Modifier.fillMaxWidth())
                    Text(
                        when {
                            db == null -> "جارٍ تحميل قاعدة الغذاء الموحّدة…"
                            query.isBlank() && category == null -> "$totalLibrary عنصراً في قاعدة الغذاء الموحّدة • الأكثر استخداماً"
                            query.isBlank() -> "$totalLibrary عنصراً • ${displayItems.size} من ${result?.totalMatches ?: 0} في التصنيف"
                            else -> "عرض ${displayItems.size} من ${result?.totalMatches ?: 0} نتيجة • المكتبة $totalLibrary عنصراً"
                        },
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PillChip("الكل", category == null, { category = null; selectedFood = null })
                        IngredientLibrary.categories.forEach { cat ->
                            PillChip(cat.labelAr, category == cat.key, { category = cat.key; selectedFood = null })
                        }
                    }
                    if (db == null) {
                        Box(Modifier.fillMaxWidth().heightIn(min = 140.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        LazyColumn(
                            Modifier.fillMaxWidth().heightIn(max = if (selectedFood != null) 140.dp else 270.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (displayItems.isEmpty()) {
                                item {
                                    Text("لا توجد نتائج مطابقة — جرّب اسماً آخر أو «مكوّن مخصص».", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(12.dp))
                                }
                            }
                            itemsIndexed(displayItems, key = { _, food -> food.id }) { _, food ->
                                val selected = selectedFood?.id == food.id
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface)
                                        .clickable {
                                            selectedFood = food
                                            gramsText = food.servingG.roundToInt().coerceAtLeast(1).toString()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(food.displayAr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${food.kcal100.roundToInt()} سعرة/100غ • بروتين ${food.protein100.roundToInt()} غ • ${IngredientLibrary.categoryLabel(food.category)}",
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                                        )
                                    }
                                    if (selected) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    selectedFood?.let { food ->
                        val grams = gramsText.toDoubleOrNull() ?: 0.0
                        val facts = food.facts(grams)
                        QiwamCard(Modifier.fillMaxWidth(), containerColor = QiwamColors.extra.softSurface, border = false, contentPadding = PaddingValues(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${food.displayAr} — ${facts.kcal.roundToInt()} سعرة", style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("الحصة النموذجية ≈ ${food.servingG.roundToInt()} غ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                QiwamTextField(gramsText, { gramsText = filterDecimal(it, 6) }, "الوزن", Modifier.fillMaxWidth(), KeyboardType.Decimal, suffix = "غ")
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(0.5, 1.0, 1.5, 2.0).forEach { f ->
                                        PillChip("×${if (f == f.toInt().toDouble()) f.toInt() else f}", false, { gramsText = (food.servingG * f).roundToInt().coerceAtLeast(1).toString() }, Modifier.weight(1f))
                                    }
                                }
                                PrimaryButton("أضف المكوّن", { if (grams > 0) onAddFood(food, grams) }, Modifier.fillMaxWidth(), enabled = grams > 0, icon = Icons.Rounded.Add)
                            }
                        }
                    }
                } else {
                    QiwamTextField(customName, { customName = it.take(40) }, "اسم المكوّن", Modifier.fillMaxWidth())
                    QiwamTextField(customGrams, { customGrams = filterDecimal(it, 6) }, "الوزن", Modifier.fillMaxWidth(), KeyboardType.Decimal, suffix = "غرام")
                    Text("القيم لكل 100 غرام:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QiwamTextField(customKcal, { customKcal = filterDecimal(it, 5) }, "سعرات", Modifier.weight(1f), KeyboardType.Decimal)
                        QiwamTextField(customProtein, { customProtein = filterDecimal(it, 5) }, "بروتين", Modifier.weight(1f), KeyboardType.Decimal)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QiwamTextField(customCarbs, { customCarbs = filterDecimal(it, 5) }, "كارب", Modifier.weight(1f), KeyboardType.Decimal)
                        QiwamTextField(customFat, { customFat = filterDecimal(it, 5) }, "دهون", Modifier.weight(1f), KeyboardType.Decimal)
                    }
                    PrimaryButton(
                        "أضف المكوّن المخصص",
                        {
                            onAddCustom(
                                customName.trim(), customGrams.toDoubleOrNull() ?: 0.0,
                                customKcal.toDoubleOrNull() ?: 0.0, customProtein.toDoubleOrNull() ?: 0.0,
                                customCarbs.toDoubleOrNull() ?: 0.0, customFat.toDoubleOrNull() ?: 0.0
                            )
                        },
                        Modifier.fillMaxWidth(),
                        enabled = customName.isNotBlank() && (customGrams.toDoubleOrNull() ?: 0.0) > 0 && customKcal.toDoubleOrNull() != null,
                        icon = Icons.Rounded.Add
                    )
                }
            }
        }
    }
}

@Composable
private fun RenameMealDialog(current: String, onDismiss: () -> Unit, onApply: (String) -> Unit) {
    var name by remember { mutableStateOf(current) }
    Dialog(onDismissRequest = onDismiss) {
        QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("اسم الطبق", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("يظهر في اليوميات وعند المشاركة.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                QiwamTextField(name, { name = it.take(60) }, "اسم الوجبة", Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("إلغاء", onDismiss, Modifier.weight(1f))
                    PrimaryButton("حفظ الاسم", { onApply(name.trim()) }, Modifier.weight(1f), enabled = name.isNotBlank())
                }
            }
        }
    }
}

// ===== Phase 41/42/44 — إدخال الوجبة بالوصف النصي والصوت والفهم الأدق بـ Gemma =====

@Composable
private fun TextMealEntryCard(
    text: String,
    onTextChange: (String) -> Unit,
    onParse: () -> Unit,
    speechState: SpeechUiState,
    modelState: SpeechModelState,
    gemmaReady: Boolean,
    refineState: TextRefineUiState,
    onMicClick: () -> Unit,
    onDownloadModel: () -> Unit,
    onDismissError: () -> Unit,
    onRefineGemma: () -> Unit
) {
    val extra = QiwamColors.extra
    val examples = listOf("رز 30 جرام دجاج مشوي 100 جرام", "2 بيضة وكوب حليب", "كوب رز 150 جرام وسلطة")
    val busy = speechState.recording || speechState.transcribing || refineState.running
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Rounded.Keyboard, MaterialTheme.colorScheme.primary, extra.softSurface, size = 44.dp, iconSize = 22.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("وصف الوجبة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "اكتب المكوّنات وكمياتها — أو اضغط الميكروفون وتحدّث",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                examples.forEach { ex ->
                    Surface(shape = RoundedCornerShape(50), color = extra.softSurface, onClick = { if (!busy) onTextChange(ex) }) {
                        Text(
                            ex, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold, maxLines = 1
                        )
                    }
                }
            }
            QiwamTextField(
                value = text,
                onValueChange = onTextChange,
                label = "مثال: رز 30 جرام دجاج مشوي 100 جرام",
                modifier = Modifier.fillMaxWidth(),
                singleLine = false,
                enabled = !busy
            )

            // ===== التسجيل الصوتي المحلي (Whisper) =====
            when {
                speechState.transcribing -> Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(extra.softSurface).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                    Text("جارٍ تحويل الصوت إلى نص محلياً…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
                modelState.ready -> Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (speechState.recording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        onClick = onMicClick,
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (speechState.recording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = if (speechState.recording) "إيقاف التسجيل" else "تسجيل صوتي",
                                tint = Color.White, modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            if (speechState.recording) "جارٍ التسجيل… اضغط للإيقاف" else "تسجيل صوتي (Whisper محلي)",
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold
                        )
                        if (speechState.recording) {
                            val secs = (speechState.elapsedMs / 1000).toInt().coerceAtMost(25)
                            Text(
                                "0:${String.format(java.util.Locale.US, "%02d", secs)} • حتى 25 ثانية",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold
                            )
                            LinearProgressIndicator(
                                progress = { speechState.level.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                                color = MaterialTheme.colorScheme.error, trackColor = MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                            )
                        } else {
                            Text(
                                "اضغط الميكروفون وتحدّث بوصف وجبتك",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "التسجيل الصوتي يحتاج تنزيل نموذج تحويل الكلام مرة واحدة (${SpeechModelManager.SIZE_LABEL}) — بعده يعمل محلياً دون إنترنت.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp
                    )
                    if (modelState.status == SpeechModelStatus.DOWNLOADING) {
                        LinearProgressIndicator(
                            progress = { modelState.progress },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                            color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        )
                        Text(
                            "${modelState.percent}% • ${modelState.downloadedLabel} من ${modelState.totalLabel}" +
                                (if (modelState.speedLabel.isNotBlank()) " • ${modelState.speedLabel}" else ""),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        SecondaryButton(
                            if (modelState.downloadedBytes > 0L) "متابعة تنزيل نموذج الصوت (${SpeechModelManager.SIZE_LABEL})"
                            else "تنزيل نموذج الصوت (${SpeechModelManager.SIZE_LABEL})",
                            onDownloadModel, Modifier.fillMaxWidth(), icon = Icons.Rounded.Mic
                        )
                        modelState.error?.let { err ->
                            Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            speechState.error?.let { err ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismissError, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, "إغلاق", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                    }
                }
            }
            PrimaryButton(
                "حلّل الوصف", onParse, Modifier.fillMaxWidth(),
                enabled = text.isNotBlank() && !busy, icon = Icons.Rounded.Search
            )

            // ===== الفهم الأدق بـ Gemma المحلي (هجين مع قاعدة الغذاء) =====
            if (refineState.running) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(extra.softSurface).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                    Text(
                        refineState.stage.ifBlank { "يفهم Gemma وصف الوجبة…" },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface
                    )
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        Icons.Rounded.Psychology, null,
                        tint = if (gemmaReady) extra.protein else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        if (gemmaReady) "Gemma 4 E2B جاهز — فهم أدق للوصف مع تحقق من قاعدة الغذاء"
                        else "الفهم الحتمي من قاعدة الغذاء يعمل دائماً • Gemma غير جاهز",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f)
                    )
                }
                if (gemmaReady) {
                    SecondaryButton(
                        "فهم أدق بالذكاء المحلي (Gemma)", onRefineGemma, Modifier.fillMaxWidth(),
                        enabled = text.isNotBlank() && !busy, icon = Icons.Rounded.Psychology
                    )
                }
                if (refineState.lastInfo.isNotBlank()) {
                    Text(refineState.lastInfo, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun QuickAddLinks(
    onOpenPlan: () -> Unit,
    onOpenTables: () -> Unit,
    onOpenHistory: () -> Unit,
    onSearchFoods: () -> Unit
) {
    val extra = QiwamColors.extra
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "طرق إضافة أخرى", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(start = 2.dp)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickLinkCard("خطتي الغذائية", "7 أيام جاهزة", Icons.Rounded.CalendarMonth, extra.protein, Modifier.weight(1f), onOpenPlan)
            QuickLinkCard("جداول التغذية", "45 قائمة يومية", Icons.Rounded.RestaurantMenu, extra.gold, Modifier.weight(1f), onOpenTables)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickLinkCard("سجل الوجبات", "المحلّلة والمحفوظة", Icons.Rounded.History, extra.water, Modifier.weight(1f), onOpenHistory)
            QuickLinkCard("بحث الأطعمة", "قاعدة الغذاء", Icons.Rounded.Search, extra.fat, Modifier.weight(1f), onSearchFoods)
        }
    }
}

@Composable
private fun QuickLinkCard(
    title: String, subtitle: String, icon: ImageVector, color: Color,
    modifier: Modifier = Modifier, onClick: () -> Unit
) {
    QiwamCard(modifier, onClick = onClick, contentPadding = PaddingValues(11.dp), shape = RoundedCornerShape(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconBadge(icon, color, color.copy(alpha = 0.13f), size = 34.dp, iconSize = 17.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun TextRefineNotice(
    state: TextRefineUiState,
    gemmaReady: Boolean = false,
    canRefine: Boolean = false,
    onRefine: () -> Unit = {}
) {
    val extra = QiwamColors.extra
    QiwamCard(
        Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false,
        contentPadding = PaddingValues(12.dp), shape = RoundedCornerShape(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.running) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                    Text(
                        state.stage.ifBlank { "يفهم Gemma وصف الوجبة…" },
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold
                    )
                } else {
                    IconBadge(Icons.Rounded.Psychology, extra.protein, extra.protein.copy(alpha = 0.14f), size = 30.dp, iconSize = 16.dp)
                    Text(
                        state.lastInfo.ifBlank { "القيم محسوبة من قاعدة الغذاء — يمكنك تحسين فهم الوصف بـ Gemma المحلي" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f)
                    )
                }
            }
            if (!state.running && gemmaReady && canRefine) {
                SecondaryButton(
                    "فهم أدق بالذكاء المحلي (Gemma)", onRefine, Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.Psychology
                )
            }
        }
    }
}
