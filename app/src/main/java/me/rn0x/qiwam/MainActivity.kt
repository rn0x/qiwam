package me.rn0x.qiwam

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import me.rn0x.qiwam.core.util.RateApp
import me.rn0x.qiwam.core.util.findActivity
import me.rn0x.qiwam.data.preferences.ThemeMode
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.UiEvent
import me.rn0x.qiwam.ui.components.ExitConfirmDialog
import me.rn0x.qiwam.ui.components.ExitDialogCopy
import me.rn0x.qiwam.ui.components.ModelDownloadPill
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.SharePreviewDialog
import me.rn0x.qiwam.ui.screens.AboutScreen
import me.rn0x.qiwam.ui.screens.AchievementsScreen
import me.rn0x.qiwam.ui.screens.BarcodeScreen
import me.rn0x.qiwam.ui.screens.CoachScreen
import me.rn0x.qiwam.ui.screens.DietPlanScreen
import me.rn0x.qiwam.ui.screens.EquipmentDetailScreen
import me.rn0x.qiwam.ui.screens.EquipmentScreen
import me.rn0x.qiwam.ui.screens.ExerciseDetailScreen
import me.rn0x.qiwam.ui.screens.ExerciseLibraryScreen
import me.rn0x.qiwam.ui.screens.FirstRunSetupScreen
import me.rn0x.qiwam.ui.screens.GlossaryScreen
import me.rn0x.qiwam.ui.screens.HomeScreen
import me.rn0x.qiwam.ui.screens.MuscleDetailScreen
import me.rn0x.qiwam.ui.screens.MuscleGroupsScreen
import me.rn0x.qiwam.ui.screens.ProgramDetailScreen
import me.rn0x.qiwam.ui.screens.ProgramsScreen
import me.rn0x.qiwam.ui.screens.TipsScreen
import me.rn0x.qiwam.ui.screens.WarmupScreen
import me.rn0x.qiwam.ui.screens.MealHistoryDetailScreen
import me.rn0x.qiwam.ui.screens.MealHistoryScreen
import me.rn0x.qiwam.ui.screens.MealScanScreen
import me.rn0x.qiwam.ui.screens.MealTablesScreen
import me.rn0x.qiwam.ui.screens.ModelsScreen
import me.rn0x.qiwam.ui.screens.MoreScreen
import me.rn0x.qiwam.ui.screens.NutritionScreen
import me.rn0x.qiwam.ui.screens.OnboardingScreen
import me.rn0x.qiwam.ui.screens.PrivacyPolicyScreen
import me.rn0x.qiwam.ui.screens.ProgressScreen
import me.rn0x.qiwam.ui.screens.LicensesScreen
import me.rn0x.qiwam.ui.screens.ReportsScreen
import me.rn0x.qiwam.ui.screens.SPLASH_DURATION_MS
import me.rn0x.qiwam.ui.screens.SettingsScreen
import me.rn0x.qiwam.ui.screens.SplashScreen
import me.rn0x.qiwam.ui.screens.TrainingScreen
import me.rn0x.qiwam.ui.screens.WorkoutSessionScreen
import me.rn0x.qiwam.ui.theme.QiwamTheme

class MainActivity : ComponentActivity() {
    private val rationaleRequest = kotlinx.coroutines.flow.MutableStateFlow(false)

    /** مسار مطلوب فتحه من إشعار (مثل «progress» من الإشعار الدائم لنشاط اليوم) أو من أمر adb للاختبار. */
    private val routeRequest = MutableStateFlow<String?>(null)

    private fun isRationaleIntent(intent: Intent?): Boolean =
        intent?.action == "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE" ||
            intent?.action == "android.intent.action.VIEW_PERMISSION_USAGE"

    private fun routeFromIntent(intent: Intent?): String? {
        if (isRationaleIntent(intent)) return null
        return runCatching { intent?.getStringExtra("route") }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        rationaleRequest.value = isRationaleIntent(intent)
        routeRequest.value = routeFromIntent(intent)
        android.util.Log.i("QiwamNav", "onCreate route=${routeRequest.value}")
        // شريطا النظام شفافان تماماً بلا أي سكريم أبيض/رمادي — يظهر لون خلفية التطبيق (النهاري/الليلي) خلفهما
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val vm: QiwamViewModel = viewModel()
            val showRationale by rationaleRequest.collectAsStateWithLifecycle()
            QiwamRoot(
                vm = vm,
                showHealthRationale = showRationale,
                onDismissHealthRationale = { rationaleRequest.value = false },
                routeRequest = routeRequest,
                onRouteHandled = { routeRequest.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        rationaleRequest.value = isRationaleIntent(intent)
        routeFromIntent(intent)?.let { routeRequest.value = it }
        android.util.Log.i("QiwamNav", "onNewIntent route=${routeFromIntent(intent)}")
    }
}

object Routes {
    const val HOME = "home"
    const val NUTRITION = "nutrition"
    const val TRAINING = "training"
    const val PROGRESS = "progress"
    const val MORE = "more"
    const val COACH = "coach"
    const val MEAL_SCAN = "meal_scan"
    const val MEAL_HISTORY = "meal_history"
    const val MEAL_HISTORY_DETAIL = "meal_history/{mealId}"
    const val BARCODE = "barcode"
    const val DIET_PLAN = "diet_plan"
    const val MEAL_TABLES = "meal_tables"
    const val ACHIEVEMENTS = "achievements"
    const val REPORTS = "reports"
    const val MODELS = "models"
    const val SETUP = "setup"
    const val SETTINGS = "settings"
    const val SETTINGS_EDIT = "settings_edit"
    const val ABOUT = "about"
    const val PRIVACY = "privacy"
    const val LICENSES = "licenses"
    const val EXERCISE = "exercise/{exerciseId}"
    const val SESSION = "session?planId={planId}&dayIndex={dayIndex}&exerciseId={exerciseId}"
    const val TRAINING_LIBRARY = "training/library?muscle={muscle}"
    const val TRAINING_MUSCLES = "training/muscles"
    const val TRAINING_MUSCLE = "training/muscle/{muscleId}"
    const val TRAINING_EQUIPMENT = "training/equipment"
    const val TRAINING_EQUIPMENT_DETAIL = "training/equipment/{equipmentId}"
    const val TRAINING_PROGRAMS = "training/programs?category={category}"
    const val TRAINING_PROGRAM = "training/program/{planId}"
    const val TRAINING_WARMUP = "training/warmup"
    const val TRAINING_GLOSSARY = "training/glossary"
    const val TRAINING_TIPS = "training/tips"

    fun exercise(id: String) = "exercise/$id"
    fun trainingLibrary(muscle: String? = null) = "training/library?muscle=${muscle ?: ""}"
    fun trainingMuscle(id: String) = "training/muscle/$id"
    fun trainingEquipmentDetail(id: String) = "training/equipment/$id"
    fun trainingProgram(planId: String) = "training/program/$planId"
    fun trainingPrograms(category: String? = null) = "training/programs?category=${category ?: ""}"
    fun mealHistoryDetail(id: Long) = "meal_history/$id"
    fun session(planId: String? = null, dayIndex: Int = 0, exerciseId: String? = null) =
        "session?planId=${planId ?: ""}&dayIndex=$dayIndex&exerciseId=${exerciseId ?: ""}"
}

private data class TabItem(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabItem(Routes.HOME, "الرئيسية", Icons.Rounded.Home),
    TabItem(Routes.NUTRITION, "التغذية", Icons.Rounded.Restaurant),
    TabItem(Routes.TRAINING, "التدريب", Icons.Rounded.FitnessCenter),
    TabItem(Routes.PROGRESS, "تقدّمي", Icons.Rounded.Insights),
    TabItem(Routes.MORE, "المزيد", Icons.Rounded.GridView)
)

@Composable
fun QiwamRoot(
    vm: QiwamViewModel,
    showHealthRationale: Boolean = false,
    onDismissHealthRationale: () -> Unit = {},
    routeRequest: StateFlow<String?>? = null,
    onRouteHandled: () -> Unit = {}
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val share by vm.shareCard.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    var splashDone by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(settings.showSplash) {
        if (!settings.showSplash) splashDone = true
    }
    LaunchedEffect(Unit) {
        delay(SPLASH_DURATION_MS)
        splashDone = true
    }
    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            when (event) {
                is UiEvent.Message -> {
                    snackbarHost.currentSnackbarData?.dismiss()
                    snackbarHost.showSnackbar(event.text, withDismissAction = true)
                }
            }
        }
    }

    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        // لون شريط التنقل (أزرار الرجوع/الرئيسية/المهام أو الإيماءة) = نفس خلفية التطبيق دائماً
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
        }
    }

    QiwamTheme(settings.themeMode) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
            when {
                !splashDone -> SplashScreen()
                // لا يدخل المستخدم التطبيق الرئيسي إلا بعد اكتمال رحلة التهيئة كاملة
                // (الملف الشخصي + الصلاحيات + تجهيز النماذج بما فيها نموذج الصوت). تُستأنف من حيث توقف.
                !settings.onboardingDone || !settings.setupCompleted -> OnboardingScreen(vm)
                else -> MainScaffold(vm, routeRequest = routeRequest, onRouteHandled = onRouteHandled)
            }
            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = if (settings.onboardingDone) 96.dp else 86.dp)
            )
            share?.let { card ->
                SharePreviewDialog(file = card.file, title = card.title, onDismiss = { vm.dismissShareCard() })
            }
            if (showHealthRationale) {
                Dialog(onDismissRequest = onDismissHealthRationale) {
                    QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("خصوصية بيانات Health Connect", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "يستخدم قِوام صلاحية قراءة الخطوات من Health Connect لمزامنة نشاطك اليومي داخل التطبيق فقط. لا نرسل بياناتك الصحية لأي خادم، ولا نشاركها مع أي طرف ثالث، ولا نستخدمها للإعلان. يمكنك سحب الصلاحية في أي وقت من إعدادات Health Connect أو إعدادات التطبيق، ويبقى تسجيل المشي اليدوي متاحاً دائماً.",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            PrimaryButton("حسناً", onDismissHealthRationale, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun MainScaffold(vm: QiwamViewModel, routeRequest: StateFlow<String?>? = null, onRouteHandled: () -> Unit = {}) {
    val navController = rememberNavController()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    val context = LocalContext.current
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    // «آخر زر رجوع»: عند جذر التطبيق (لا توجد صفحة سابقة في المكدس) لا نخرج مباشرة،
    // بل نعرض نافذة «هل تريد الخروج؟» مع زر تقييم التطبيق على متجر Play.
    val atRoot = currentBackStackEntry != null && navController.previousBackStackEntry == null
    BackHandler(enabled = atRoot) { showExitDialog = true }
    // الشريط السفلي ثابت في كل صفحات التطبيق؛ تُضاء فيه أيقونة التبويب الأب للصفحة الفرعية.
    val activeTabRoute = when (currentRoute) {
        Routes.NUTRITION, Routes.MEAL_SCAN, Routes.MEAL_HISTORY, Routes.MEAL_HISTORY_DETAIL,
        Routes.BARCODE, Routes.DIET_PLAN, Routes.MEAL_TABLES -> Routes.NUTRITION
        Routes.TRAINING, Routes.TRAINING_LIBRARY, Routes.TRAINING_MUSCLES, Routes.TRAINING_MUSCLE,
        Routes.TRAINING_EQUIPMENT, Routes.TRAINING_EQUIPMENT_DETAIL, Routes.TRAINING_PROGRAMS,
        Routes.TRAINING_PROGRAM, Routes.TRAINING_WARMUP, Routes.TRAINING_GLOSSARY, Routes.TRAINING_TIPS,
        Routes.EXERCISE, Routes.SESSION -> Routes.TRAINING
        Routes.PROGRESS, Routes.ACHIEVEMENTS, Routes.REPORTS -> Routes.PROGRESS
        Routes.MORE, Routes.MODELS, Routes.SETTINGS, Routes.SETTINGS_EDIT, Routes.ABOUT,
        Routes.PRIVACY, Routes.LICENSES -> Routes.MORE
        else -> currentRoute
    }
    val requestedRoute by (routeRequest ?: remember { MutableStateFlow<String?>(null) }).collectAsStateWithLifecycle()

    fun open(route: String) { navController.navigate(route) }
    fun switchTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // فتح المسار المطلوب من الإشعار الدائم (مثل «نشاط اليوم» → تبويب تقدّمي) أو من أمر اختبار
    LaunchedEffect(requestedRoute) {
        val route = requestedRoute ?: return@LaunchedEffect
        android.util.Log.i("QiwamNav", "handle route=$route")
        onRouteHandled()
        when (route) {
            Routes.HOME, "home" -> switchTab(Routes.HOME)
            Routes.NUTRITION, "nutrition" -> switchTab(Routes.NUTRITION)
            Routes.TRAINING, "training" -> switchTab(Routes.TRAINING)
            Routes.PROGRESS, "progress" -> switchTab(Routes.PROGRESS)
            Routes.MORE, "more" -> switchTab(Routes.MORE)
            Routes.ACHIEVEMENTS, "achievements" -> open(Routes.ACHIEVEMENTS)
            Routes.MEAL_HISTORY, "meal_history" -> open(Routes.MEAL_HISTORY)
            Routes.DIET_PLAN, "diet_plan" -> open(Routes.DIET_PLAN)
            Routes.MEAL_TABLES, "meal_tables" -> open(Routes.MEAL_TABLES)
            Routes.REPORTS, "reports" -> open(Routes.REPORTS)
            Routes.MEAL_SCAN, "meal_scan" -> open(Routes.MEAL_SCAN)
            Routes.BARCODE, "barcode" -> open(Routes.BARCODE)
            Routes.MODELS, "models" -> open(Routes.MODELS)
            Routes.SETTINGS, "settings" -> open(Routes.SETTINGS)
            Routes.SETTINGS_EDIT, "settings_edit" -> open(Routes.SETTINGS_EDIT)
            Routes.ABOUT, "about" -> open(Routes.ABOUT)
            Routes.PRIVACY, "privacy" -> open(Routes.PRIVACY)
            Routes.LICENSES, "licenses" -> open(Routes.LICENSES)
            else -> Unit
        }
    }

    // شريط تنقل سفلي شفاف الخلفية: المحتوى يمرّ خلفه مع تدرّج خفيف من لون الخلفية لضمان وضوح الأيقونات،
    // وتُضاف حشوة سفلية كافية داخل تبويبات الرئيسية (انظر الشاشات) حتى يبقى آخر عنصر فوق الشريط وأزرار النظام.
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // المحتوى يمتد دائماً خلف الشريط الشفاف (مثل الرئيسية) وكل قائمة تضيف BottomNavPadding لآخر عناصرها
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(Routes.HOME) { HomeScreen(vm, onNavigate = ::open) }
            composable(Routes.NUTRITION) { NutritionScreen(vm, onNavigate = ::open) }
            composable(Routes.TRAINING) {
                TrainingScreen(vm, onNavigate = ::open)
            }
            composable(
                route = Routes.TRAINING_LIBRARY,
                arguments = listOf(navArgument("muscle") { type = NavType.StringType; defaultValue = "" })
            ) { entry ->
                val muscle = entry.arguments?.getString("muscle").orEmpty().ifBlank { null }
                ExerciseLibraryScreen(
                    vm = vm, initialMuscle = muscle,
                    onBack = { navController.popBackStack() },
                    onOpenExercise = { open(Routes.exercise(it)) }
                )
            }
            composable(Routes.TRAINING_MUSCLES) {
                MuscleGroupsScreen(
                    vm = vm, onBack = { navController.popBackStack() },
                    onOpenMuscle = { open(Routes.trainingMuscle(it)) }
                )
            }
            composable(
                route = Routes.TRAINING_MUSCLE,
                arguments = listOf(navArgument("muscleId") { type = NavType.StringType })
            ) { entry ->
                val muscleId = entry.arguments?.getString("muscleId").orEmpty()
                MuscleDetailScreen(
                    vm = vm, muscleId = muscleId,
                    onBack = { navController.popBackStack() },
                    onOpenExercise = { open(Routes.exercise(it)) }
                )
            }
            composable(Routes.TRAINING_EQUIPMENT) {
                EquipmentScreen(
                    vm = vm, onBack = { navController.popBackStack() },
                    onOpenEquipment = { open(Routes.trainingEquipmentDetail(it)) }
                )
            }
            composable(
                route = Routes.TRAINING_EQUIPMENT_DETAIL,
                arguments = listOf(navArgument("equipmentId") { type = NavType.StringType })
            ) { entry ->
                val equipmentId = entry.arguments?.getString("equipmentId").orEmpty()
                EquipmentDetailScreen(
                    vm = vm, equipmentId = equipmentId,
                    onBack = { navController.popBackStack() },
                    onOpenExercise = { open(Routes.exercise(it)) }
                )
            }
            composable(
                route = Routes.TRAINING_PROGRAMS,
                arguments = listOf(navArgument("category") { type = NavType.StringType; defaultValue = "" })
            ) { entry ->
                val category = entry.arguments?.getString("category").orEmpty().ifBlank { null }
                ProgramsScreen(
                    vm = vm, initialCategory = category,
                    onBack = { navController.popBackStack() },
                    onOpenProgram = { open(Routes.trainingProgram(it)) }
                )
            }
            composable(
                route = Routes.TRAINING_PROGRAM,
                arguments = listOf(navArgument("planId") { type = NavType.StringType })
            ) { entry ->
                val planId = entry.arguments?.getString("planId").orEmpty()
                ProgramDetailScreen(
                    vm = vm, planId = planId,
                    onBack = { navController.popBackStack() },
                    onOpenExercise = { open(Routes.exercise(it)) },
                    onStartSession = { dayIdx -> open(Routes.session(planId = planId, dayIndex = dayIdx)) }
                )
            }
            composable(Routes.TRAINING_WARMUP) {
                WarmupScreen(
                    vm = vm, onBack = { navController.popBackStack() },
                    onOpenExercise = { open(Routes.exercise(it)) }
                )
            }
            composable(Routes.TRAINING_GLOSSARY) {
                GlossaryScreen(vm = vm, onBack = { navController.popBackStack() })
            }
            composable(Routes.TRAINING_TIPS) {
                TipsScreen(vm = vm, onBack = { navController.popBackStack() })
            }
            composable(Routes.PROGRESS) { ProgressScreen(vm, onNavigate = ::open) }
            composable(Routes.MORE) { MoreScreen(vm, onNavigate = ::open) }
            composable(Routes.COACH) {
                CoachScreen(vm, onBack = { navController.popBackStack() }, onOpenSetup = { open(Routes.SETUP) })
            }
            composable(Routes.MEAL_SCAN) {
                MealScanScreen(
                    vm, onBack = { navController.popBackStack() }, onOpenSetup = { open(Routes.SETUP) },
                    onOpenTables = { open(Routes.MEAL_TABLES) },
                    onOpenPlan = { open(Routes.DIET_PLAN) },
                    onOpenHistory = { open(Routes.MEAL_HISTORY) }
                )
            }
            composable(Routes.MEAL_HISTORY) {
                MealHistoryScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onOpenMeal = { id -> open(Routes.mealHistoryDetail(id)) },
                    onNewAnalysis = { open(Routes.MEAL_SCAN) }
                )
            }
            composable(
                route = Routes.MEAL_HISTORY_DETAIL,
                arguments = listOf(navArgument("mealId") { type = NavType.LongType })
            ) { entry ->
                val mealId = entry.arguments?.getLong("mealId") ?: 0L
                MealHistoryDetailScreen(vm = vm, mealId = mealId, onBack = { navController.popBackStack() })
            }
            composable(Routes.SETUP) {
                FirstRunSetupScreen(
                    vm = vm,
                    onDone = { navController.popBackStack(); switchTab(Routes.HOME) },
                    onSkip = null,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.BARCODE) { BarcodeScreen(vm, onBack = { navController.popBackStack() }) }
            composable(Routes.DIET_PLAN) {
                DietPlanScreen(
                    vm, onBack = { navController.popBackStack() }, onOpenDiary = { switchTab(Routes.NUTRITION) },
                    onEditConstraints = { open(Routes.SETTINGS_EDIT) }
                )
            }
            composable(Routes.MEAL_TABLES) {
                MealTablesScreen(vm = vm, onBack = { navController.popBackStack() })
            }
            composable(Routes.ACHIEVEMENTS) { AchievementsScreen(vm, onBack = { navController.popBackStack() }) }
            composable(Routes.REPORTS) { ReportsScreen(vm, onBack = { navController.popBackStack() }) }
            composable(Routes.MODELS) { ModelsScreen(vm, onBack = { navController.popBackStack() }) }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    vm, onBack = { navController.popBackStack() },
                    onOpenModels = { open(Routes.MODELS) },
                    onOpenAbout = { open(Routes.ABOUT) },
                    onOpenPrivacy = { open(Routes.PRIVACY) },
                    onOpenLicenses = { open(Routes.LICENSES) }
                )
            }
            composable(Routes.SETTINGS_EDIT) {
                SettingsScreen(
                    vm, onBack = { navController.popBackStack() },
                    autoOpenEdit = true,
                    onOpenModels = { open(Routes.MODELS) },
                    onOpenAbout = { open(Routes.ABOUT) },
                    onOpenPrivacy = { open(Routes.PRIVACY) },
                    onOpenLicenses = { open(Routes.LICENSES) }
                )
            }
            composable(Routes.ABOUT) {
                AboutScreen(
                    vm, onBack = { navController.popBackStack() },
                    onOpenPrivacy = { open(Routes.PRIVACY) },
                    onOpenLicenses = { open(Routes.LICENSES) }
                )
            }
            composable(Routes.PRIVACY) { PrivacyPolicyScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.LICENSES) { LicensesScreen(onBack = { navController.popBackStack() }) }
            composable(
                route = Routes.EXERCISE,
                arguments = listOf(navArgument("exerciseId") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("exerciseId").orEmpty()
                ExerciseDetailScreen(
                    vm = vm, exerciseId = id,
                    onBack = { navController.popBackStack() },
                    onStart = { navController.navigate(Routes.session(exerciseId = id)) },
                    onOpenExercise = { open(Routes.exercise(it)) }
                )
            }
            composable(
                route = Routes.SESSION,
                arguments = listOf(
                    navArgument("planId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("dayIndex") { type = NavType.IntType; defaultValue = 0 },
                    navArgument("exerciseId") { type = NavType.StringType; defaultValue = "" }
                )
            ) { entry ->
                val planId = entry.arguments?.getString("planId").orEmpty().ifBlank { null }
                val dayIndex = entry.arguments?.getInt("dayIndex") ?: 0
                val exerciseId = entry.arguments?.getString("exerciseId").orEmpty().ifBlank { null }
                WorkoutSessionScreen(
                    vm = vm, planId = planId, dayIndex = dayIndex, singleExerciseId = exerciseId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
        // تدرّج خفيف يمتد خلف المحتوى وخلف أزرار النظام (مثل الرئيسية) حتى تبقى أزرار النظام واضحة دائماً على خلفية صلبة
        val systemNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(systemNavBottom + 128.dp)
                .background(
                    Brush.verticalGradient(
                        0f to MaterialTheme.colorScheme.background.copy(alpha = 0f),
                        0.34f to MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                        0.56f to MaterialTheme.colorScheme.background,
                        1f to MaterialTheme.colorScheme.background
                    )
                )
        )
        // الشريط السفلي الدائم الموحّد في كل الصفحات + يصعد فوق لوحة المفاتيح عند فتحها مع تدرّج خلفه
        val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        ) {
            if (imeVisible) {
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(128.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to MaterialTheme.colorScheme.background.copy(alpha = 0f),
                                0.34f to MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                                0.56f to MaterialTheme.colorScheme.background,
                                1f to MaterialTheme.colorScheme.background
                            )
                        )
                )
            }
            QiwamBottomBar(
                currentRoute = activeTabRoute,
                onSelect = ::switchTab,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        // مؤشر عائم صغير أعلى الشاشة أثناء تجهيز النماذج المحلية في الخلفية (يظهر في كل صفحات التطبيق)
        ModelDownloadPill(
            vm = vm,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                .padding(start = 12.dp, end = 12.dp, top = 2.dp)
        )
        if (showExitDialog) {
            ExitConfirmDialog(
                onDismiss = { showExitDialog = false },
                onRate = {
                    showExitDialog = false
                    if (!RateApp.openPlayStore(context)) vm.showMessage(ExitDialogCopy.RATE_FAILED)
                },
                onExit = {
                    showExitDialog = false
                    context.findActivity()?.finish()
                }
            )
        }
    }
}

@Composable
private fun QiwamBottomBar(currentRoute: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // خلفية شفافة تماماً: الأيقونات فقط تطفو فوق تدرّج خفيف من لون الشاشة، دون بطاقة بيضاء أو ظل أو حدود
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 4.dp).height(64.dp),
        shape = RoundedCornerShape(32.dp),
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
            tabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable(
                        interactionSource = interaction, indication = null
                    ) { if (!selected) onSelect(tab.route) }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        Modifier.size(width = 38.dp, height = 28.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (selected) primary else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(tab.icon, contentDescription = tab.label, tint = if (selected) MaterialTheme.colorScheme.onPrimary else muted, modifier = Modifier.size(19.dp))
                    }
                    Text(
                        tab.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                        color = if (selected) primary else muted, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center, maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun QiwamColorsBorder(): Color = me.rn0x.qiwam.ui.theme.QiwamColors.extra.cardBorder
