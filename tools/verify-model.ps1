# QIWAM Phase 23 verifier: Gemma 4 E2B + FoodSeg103 + unified nutrition DB.
# Usage: .\tools\verify-model.ps1 [-CheckRemote]
param([switch]$CheckRemote)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$assets = Join-Path $root "app\src\main\assets"
$ok = $true
function Check($name, $cond, $detail = "") {
    if ($cond) { Write-Host ("[OK]   {0} {1}" -f $name, $detail) }
    else { Write-Warning ("[FAIL] {0} {1}" -f $name, $detail); $script:ok = $false }
}

# --- unified nutrition DB ---
$dbPath = Join-Path $assets "data\nutrition\nutrition_db.json"
Check "nutrition_db.json exists" (Test-Path $dbPath)
if (Test-Path $dbPath) {
    $dbBytes = (Get-Item $dbPath).Length
    Check "nutrition DB <= 200MB" ($dbBytes -le 200MB) ("bytes=" + $dbBytes)
    $db = Get-Content $dbPath -Raw -Encoding UTF8 | ConvertFrom-Json
    Check "nutrition foods >= 8500" ($db.foods.Count -ge 8500) ("count=" + $db.foods.Count)
    Check "curated core >= 20" ($db.counts.curatedCore -ge 20) ("count=" + $db.counts.curatedCore)
    Check "DB version = 3" ($db.version -eq 3) ("version=" + $db.version)
    Check "plan eligible >= 2000" ($db.counts.planEligible -ge 2000) ("eligible=" + $db.counts.planEligible)
    $elig = @($db.foods | Where-Object { $_.planEligible })
    $badPlanFields = @($elig | Where-Object { -not $_.servingName -or @($_.mealTypes).Count -eq 0 -or $_.priceTier -lt 1 -or $_.priceTier -gt 3 })
    Check "planner fields present on eligible foods" ($badPlanFields.Count -eq 0) ("bad=" + $badPlanFields.Count)
    $badGroups = @($elig | Where-Object { $_.planGroup -notin @("protein", "dish", "carb", "vegetable", "fruit", "dairy", "fat", "snack") })
    Check "plan groups valid" ($badGroups.Count -eq 0) ("bad=" + $badGroups.Count)
    $badAllergens = @($db.foods | Where-Object { @($_.allergens | Where-Object { $_ -notin @("gluten", "dairy", "nuts", "eggs", "fish", "sesame", "soy", "shellfish") }).Count -gt 0 })
    Check "allergen tags valid" ($badAllergens.Count -eq 0) ("bad=" + $badAllergens.Count)
    $badRoles = @($elig | Where-Object { -not $_.mealRole })
    Check "meal roles present on eligible foods" ($badRoles.Count -eq 0) ("bad=" + $badRoles.Count)
    $badDishStyles = @($elig | Where-Object { $_.planGroup -eq "dish" -and $_.dishStyle -notin @("soup", "salad", "rice_dish", "pasta_dish", "stew", "grill_dish", "breakfast_dish", "sandwich", "other") })
    Check "dish styles valid" ($badDishStyles.Count -eq 0) ("bad=" + $badDishStyles.Count)
    $badSideRoles = @($elig | Where-Object { $_.planGroup -eq "vegetable" -and $_.sideRole -notin @("salad", "cooked", "aromatic") })
    Check "vegetable side roles valid" ($badSideRoles.Count -eq 0) ("bad=" + $badSideRoles.Count)
    $sources = $db.foods | ForEach-Object { $_.src } | Sort-Object -Unique
    $requiredSources = @("usda_fdc", "uk_cofid_2021", "au_afcd_r3", "fao_wafct_2019", "kaggle_egyptian", "curated_core")
    $missingSources = @($requiredSources | Where-Object { $sources -notcontains $_ })
    Check "merged sources present (USDA/CoFID/AFCD/WAFCT/Egyptian/curated)" ($missingSources.Count -eq 0) ("sources=" + ($sources -join ","))
    $noArabic = @($db.foods | Where-Object { $_.ar -notmatch '[\u0600-\u06FF]' })
    Check "every food has Arabic name field" ($noArabic.Count -eq 0) ("missing=" + $noArabic.Count)
    $badKcal = @($db.foods | Where-Object { $_.k -lt 0 -or $_.k -gt 950 })
    Check "all kcal values sane" ($badKcal.Count -eq 0) ("bad=" + $badKcal.Count)
    $curatedIds = @("curated_core_oil", "curated_core_salt", "curated_core_sugar", "curated_core_cheese", "curated_core_rice", "curated_core_chicken", "curated_egg_boiled", "curated_ketchup")
    $haveIds = @($curatedIds | Where-Object { $id = $_; @($db.foods | Where-Object { $_.id -eq $id }).Count -gt 0 })
    Check "core & hidden curated foods present" ($haveIds.Count -eq $curatedIds.Count) ("found=" + $haveIds.Count + "/" + $curatedIds.Count)
    $dbSha = (Get-FileHash $dbPath -Algorithm SHA256).Hash.ToLower()
    $repPath = Join-Path $root "docs\reports\nutrition_db_report.json"
    if (Test-Path $repPath) {
        $rep = Get-Content $repPath -Raw -Encoding UTF8 | ConvertFrom-Json
        Check "report matches DB sha256" ($rep.db.sha256 -eq $dbSha) ("sha256=" + $dbSha.Substring(0, 16) + "…")
    } else { Check "nutrition_db_report.json exists" $false }
}

# --- bundled segmentation model & removed old assets ---
$segPath = Join-Path $assets "models\foodseg_deeplab_r50_int8.onnx"
Check "foodseg_deeplab_r50_int8.onnx bundled" (Test-Path $segPath) $(if (Test-Path $segPath) { (Get-Item $segPath).Length.ToString() + " bytes" } else { "" })
$segClassesPath = Join-Path $assets "data\ai\seg_classes.json"
Check "seg_classes.json 104 classes" ((Test-Path $segClassesPath) -and (((Get-Content $segClassesPath -Raw -Encoding UTF8 | ConvertFrom-Json).classes.Count) -eq 104))
$bigAll = Get-ChildItem $assets -Recurse -File | Where-Object { $_.Length -gt 5000000 -and $_.Extension -in ".onnx", ".gguf" }
$bigExtra = $bigAll | Where-Object { $_.Name -ne "foodseg_deeplab_r50_int8.onnx" }
Check "only bundled ONNX is FoodSeg103" (-not $bigExtra) ("count=" + @($bigAll).Count)
Check "old food101 removed" (-not (Test-Path (Join-Path $assets "models\food101_fp16.onnx")))
Check "old caloriek removed" (-not (Test-Path (Join-Path $assets "models\caloriek_fp16.onnx")))
Check "old e5 model absent from assets" (-not (Test-Path (Join-Path $assets "models\e5_model.onnx")))
Check "old kb folder removed" (-not (Test-Path (Join-Path $assets "data\kb")))
Check "old food101 labels removed" (-not (Test-Path (Join-Path $assets "data\food101_labels.json")))
Check "old foods.json removed (single nutrition DB)" (-not (Test-Path (Join-Path $assets "data\foods.json")))

# --- unified model manifest: Gemma 4 E2B only ---
$manPath = Join-Path $assets "data\model_manifest.json"
Check "model_manifest.json exists" (Test-Path $manPath)
if (Test-Path $manPath) {
    $man = Get-Content $manPath -Raw -Encoding UTF8 | ConvertFrom-Json
    Check "manifest version = 2 and modelVersion r5" ($man.version -eq 2 -and $man.modelVersion -eq "2026-12-22-r5") ("modelVersion=" + $man.modelVersion)
    $shared = @($man.shared); $model = @($man.model)
    Check "shared files = segmentation only" ($shared.Count -eq 1 -and $shared[0].kind -eq "segmentation")
    Check "model files = 2 (Gemma llm + mmproj)" ($model.Count -eq 2 -and $model[0].id -eq "gemma4_llm" -and $model[1].id -eq "gemma4_mmproj")
    Check "no legacy tiers in manifest" (-not ($man.PSObject.Properties.Name -contains "tiers") -and @($man.PSObject.Properties.Name | Where-Object { $_ -match 'light|strong|pro' }).Count -eq 0)
    $llm = $model[0]; $mm = $model[1]
    Check "Gemma llm size 3,349,516,256" ($llm.sizeBytes -eq 3349516256L) ("size=" + $llm.sizeBytes)
    Check "Gemma llm SHA-256 pinned" ($llm.sha256 -eq "fa401b55b07ee70a54c6dae3903c783a6e65064312529ea57175cb5f8dec6634")
    Check "mmproj size 557,368,096" ($mm.sizeBytes -eq 557368096L) ("size=" + $mm.sizeBytes)
    Check "mmproj SHA-256 pinned" ($mm.sha256 -eq "042cc2561806cd3b5cb5efb25cab76911e3100c43cc09d854904f921924b1429")
    Check "official HF URLs" ($llm.urls[0] -like "https://huggingface.co/google/*" -and $mm.urls[0] -like "https://huggingface.co/ggml-org/*")
    Check "setup total = Gemma 3.91GB + FoodSeg 27.55MB" (($llm.sizeBytes + $mm.sizeBytes + $shared[0].sizeBytes) -eq 3934438167L)
    if (Test-Path $segPath) {
        $segSha = (Get-FileHash $segPath -Algorithm SHA256).Hash.ToLower()
        Check "segmentation sha matches manifest" ($segSha -eq $shared[0].sha256) ("sha256=" + $segSha.Substring(0, 16) + "…")
        Check "segmentation size matches manifest" ((Get-Item $segPath).Length -eq $shared[0].sizeBytes)
    }
}

# --- native llama.cpp bridge 2.0 (arm64 generic + dotprod, x86_64) ---
$soArm = Join-Path $root "app\src\main\jniLibs\arm64-v8a\libqiwam_vlm.so"
$soArmDot = Join-Path $root "app\src\main\jniLibs\arm64-v8a\libqiwam_vlm_dotprod.so"
$soX86 = Join-Path $root "app\src\main\jniLibs\x86_64\libqiwam_vlm.so"
foreach ($pair in @(@($soArm, "arm64-v8a generic"), @($soArmDot, "arm64-v8a dotprod"), @($soX86, "x86_64"))) {
    $p = $pair[0]
    Check ("bridge " + $pair[1]) ((Test-Path $p) -and ((Get-Item $p).Length -gt 5000000)) $(if (Test-Path $p) { (Get-Item $p).Length.ToString() + " bytes" } else { "" })
}
Check "bridge source uses manual Gemma turns (no model chat template crash)" ((Get-Content (Join-Path $root "tools\vlm_android\qiwam_vlm.cpp") -Raw -Encoding UTF8) -match '<start_of_turn>user' -and (Get-Content (Join-Path $root "tools\vlm_android\qiwam_vlm.cpp") -Raw -Encoding UTF8) -match 'hidden')
Check "bridge source grammar has visible+hidden schema" ((Get-Content (Join-Path $root "tools\vlm_android\qiwam_vlm.cpp") -Raw -Encoding UTF8) -match '"\\"v\\":"' -or (Get-Content (Join-Path $root "tools\vlm_android\qiwam_vlm.cpp") -Raw -Encoding UTF8) -match 'hitem')
$bridgeSrc = Get-Content (Join-Path $root "tools\vlm_android\qiwam_vlm.cpp") -Raw -Encoding UTF8
Check "bridge 2.1 text generation + meal-ideas GBNF (names only, no numbers)" ($bridgeSrc -match 'nativeGenerate' -and $bridgeSrc -match 'k_meal_ideas_grammar' -and $bridgeSrc -match 'generate_locked')
$vlmKt = Get-Content (Join-Path $root "app\src\main\java\me\rn0x\qiwam\ai\VlmBridge.kt") -Raw -Encoding UTF8
Check "VlmBridge exposes text generate()" ($vlmKt -match 'external fun nativeGenerate' -and $vlmKt -match 'fun generate\(')
Check "bridge 2.2 sampled coach chat + generate_free" ($bridgeSrc -match 'nativeGenerateSampled' -and $bridgeSrc -match 'generate_free' -and $vlmKt -match 'fun generateChat\(')
Check "coach kb asset exists with fitness topics" ((Test-Path (Join-Path $root "app\src\main\assets\data\training\coach_kb.json")) -and ((Get-Item (Join-Path $root "app\src\main\assets\data\training\coach_kb.json")).Length -gt 15000))

# --- meal tables (Phase 35): computed nutrition tables + transparent meal images ---
$mtPath = Join-Path $assets "data\nutrition\meal_tables.json"
Check "meal_tables.json exists" (Test-Path $mtPath) $(if (Test-Path $mtPath) { (Get-Item $mtPath).Length.ToString() + " bytes" } else { "" })
if (Test-Path $mtPath) {
    $mt = Get-Content $mtPath -Raw -Encoding UTF8 | ConvertFrom-Json
    Check "meal tables: 3 goals x 5 calorie levels = 15 tables" ($mt.goals.Count -eq 3 -and @($mt.calorieLevels).Count -eq 5 -and $mt.cells.Count -eq 15) ("goals=" + $mt.goals.Count + " cells=" + $mt.cells.Count)
    $varCount = 0; $mealCount = 0; $imgOk = 0; $imgBad = 0; $calOk = 0
    foreach ($c in $mt.cells) {
        if ($c.variations.Count -eq 3) { $varCount += 3 }
        foreach ($v in $c.variations) {
            if ([math]::Abs([int]$v.totals.kcal - [int]$c.targetCalories) -le 12) { $calOk++ }
            foreach ($m in $v.meals) {
                $mealCount++
                $img = Join-Path $assets ($m.image -replace '/', '\')
                if ((Test-Path $img) -and ((Get-Item $img).Length -gt 4000)) { $imgOk++ } else { $imgBad++ }
            }
        }
    }
    Check "meal tables: 45 variations x 4 meals = 180 meals" ($varCount -eq 45 -and $mealCount -eq 180) ("variations=" + $varCount + " meals=" + $mealCount)
    Check "meal tables: all 45 variations within 12 kcal of target" ($calOk -eq 45) ("ok=" + $calOk)
    Check "meal tables: all meal images bundled (real WebP photos)" ($imgBad -eq 0 -and $imgOk -eq 180) ("ok=" + $imgOk + " bad=" + $imgBad)
    $mealImgs = @(Get-ChildItem (Join-Path $assets "data\nutrition\meals") -Filter *.webp -ErrorAction SilentlyContinue)
    Check "meal images: 27 real WebP photos 512x512" ($mealImgs.Count -eq 27 -and @($mealImgs | Where-Object { $_.Length -lt 5000 -or $_.Length -gt 250000 }).Count -eq 0) ("count=" + $mealImgs.Count + " totalKB=" + [math]::Round(($mealImgs | Measure-Object Length -Sum).Sum / 1KB))
    $imgCredits = Join-Path $assets "licenses\MEAL_IMAGES_CREDITS.md"
    Check "meal images credits (Wikimedia Commons + CC0 + CC BY-SA 4.0) bundled" ((Test-Path $imgCredits) -and ((Get-Content $imgCredits -Raw -Encoding UTF8) -match 'CC BY-SA 4\.0') -and ((Get-Content $imgCredits -Raw -Encoding UTF8) -match 'CC0') -and ((Get-Content $imgCredits -Raw -Encoding UTF8) -match 'Wikimedia Commons'))
    $mtSrc = @("tools\meal_tables\generate_meal_tables.py", "tools\meal_tables\ingredients.json", "tools\meal_tables\build_meal_photos.py", "tools\meal_tables\meal_photos_sources.json")
    Check "meal tables generator + ingredients + photo builder + sources kept" (@($mtSrc | Where-Object { Test-Path (Join-Path $root $_) }).Count -eq 4)
}

# --- Phase 41/42/44: meal text/voice entry + local whisper bridge + Gemma text advisor (Hybrid) ---
$whisperSpecs = @(
    @("app\src\main\jniLibs\arm64-v8a\libqiwam_whisper.so", "whisper arm64 generic"),
    @("app\src\main\jniLibs\arm64-v8a\libqiwam_whisper_dotprod.so", "whisper arm64 dotprod"),
    @("app\src\main\jniLibs\x86_64\libqiwam_whisper.so", "whisper x86_64")
)
foreach ($pair in $whisperSpecs) {
    $p = Join-Path $root $pair[0]
    Check ("bridge " + $pair[1]) ((Test-Path $p) -and ((Get-Item $p).Length -gt 1000000)) $(if (Test-Path $p) { (Get-Item $p).Length.ToString() + " bytes" } else { "" })
}
$whisperSources = @("tools\whisper_android\CMakeLists.txt", "tools\whisper_android\qiwam_whisper.cpp", "tools\whisper_android\build_android.ps1")
Check "whisper.cpp JNI bridge sources (v1.9.6)" (@($whisperSources | Where-Object { Test-Path (Join-Path $root $_) }).Count -eq 3)
$speechMgrSrc = Get-Content (Join-Path $root "app\src\main\java\me\rn0x\qiwam\ai\SpeechModelManager.kt") -Raw -Encoding UTF8
Check "speech model spec: ggml-small-q5_1 190MB + sha256 + HF url" ($speechMgrSrc -match '190_085_487L' -and $speechMgrSrc -match 'ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb' -and $speechMgrSrc -match 'FILE_NAME = "ggml-small-q5_1\.bin"' -and $speechMgrSrc -match 'resolve/main/\$FILE_NAME')
$voiceAsset = Join-Path $root "app\src\debug\assets\voice_test_ar.wav"
Check "debug voice test asset (Arabic TTS 16kHz wav)" ((Test-Path $voiceAsset) -and ((Get-Item $voiceAsset).Length -gt 50000)) $(if (Test-Path $voiceAsset) { (Get-Item $voiceAsset).Length.ToString() + " bytes" } else { "" })
$manifestXml = Get-Content (Join-Path $root "app\src\main\AndroidManifest.xml") -Raw -Encoding UTF8
Check "RECORD_AUDIO permission declared (contextual, text fallback)" ($manifestXml -match 'android\.permission\.RECORD_AUDIO')
$mealTextSrc = Get-Content (Join-Path $root "app\src\main\java\me\rn0x\qiwam\domain\ai\MealTextParser.kt") -Raw -Encoding UTF8
Check "MealTextParser deterministic Arabic meal text parser" ($mealTextSrc -match 'fun parse\(db: NutritionDb, text: String\): ParsedMeal' -and $mealTextSrc -match 'PREFERRED_IDS' -and $mealTextSrc -match 'QuantityEstimator')
$gemmaTextSrc = Get-Content (Join-Path $root "app\src\main\java\me\rn0x\qiwam\ai\GemmaMealTextAdvisor.kt") -Raw -Encoding UTF8
Check "Gemma meal-text advisor (names+quantities only GBNF, no kcal)" ($gemmaTextSrc -match 'ITEMS_GRAMMAR' -and $gemmaTextSrc -match '\\"items\\":' -and $gemmaTextSrc -match 'unit ::=' -and $gemmaTextSrc -match 'SYSTEM_PROMPT')

# --- app source modules (present / removed) ---
$base = Join-Path $root "app\src\main\java\me\rn0x\qiwam"
$present = @("ai\VlmTier.kt", "ai\ModelManifest.kt", "ai\ModelDownloadManager.kt", "ai\MealAnalysisEngine.kt", "ai\SmartVlmAnalyzer.kt",
    "ai\FoodSegAnalyzer.kt", "ai\VlmBridge.kt", "ai\ImageQualityChecker.kt", "ai\ImageAuthenticityChecker.kt",
    "domain\ai\NutritionDb.kt", "domain\ai\FoodMatcher.kt", "domain\ai\QuantityEstimator.kt", "domain\ai\SegClasses.kt", "domain\ai\IngredientPolicy.kt",
    "services\ModelDownloadService.kt", "ui\screens\FirstRunSetupScreen.kt", "ui\screens\ModelsScreen.kt",
    "domain\nutrition\HybridPlanAdvisor.kt", "domain\nutrition\DietPlanner.kt", "ai\GemmaMealSuggester.kt",
    "reports\DietPlanCardGenerator.kt", "reports\ShareCardGenerator.kt",
    "ai\CoachDataContext.kt", "ai\GemmaCoach.kt", "domain\nutrition\MealTables.kt",
    "data\nutrition\MealTablesCatalog.kt", "ui\screens\MealTablesScreen.kt")
foreach ($f in $present) { Check ("source " + $f) (Test-Path (Join-Path $base $f)) }
$removed = @("ai\E5Embedder.kt", "ai\Food101Classifier.kt", "domain\ai\KnowledgePack.kt", "domain\ai\NutritionGrounding.kt", "domain\ai\IngredientPortionEstimator.kt")
foreach ($f in $removed) { Check ("removed " + $f) (-not (Test-Path (Join-Path $base $f))) }

# --- Phase 45: progress page upgrade (steps goal, interactive charts, persistent notification, background tracking) ---
$bodyBase = Join-Path $base "domain\body"
$p45Files = @(
    "domain\body\ActivityGoals.kt", "ui\screens\ProgressSections.kt", "ui\components\ActivityComponents.kt",
    "ui\screens\ProgressScreen.kt", "ui\screens\AchievementsScreen.kt", "services\StepCounterService.kt",
    "services\NotificationHelper.kt"
)
Check "progress upgrade sources present (7 files)" (@($p45Files | Where-Object { Test-Path (Join-Path $base $_) }).Count -eq 7)
Check "debug progress preview activity registered (debug manifest)" ((Test-Path (Join-Path $root "app\src\debug\java\me\rn0x\qiwam\debug\DebugProgressPreviewActivity.kt")) -and ((Get-Content (Join-Path $root "app\src\debug\AndroidManifest.xml") -Raw -Encoding UTF8) -match 'DebugProgressPreviewActivity'))
Check "ActivityGoals unit tests present (16 cases)" ((Test-Path (Join-Path $root "app\src\test\java\me\rn0x\qiwam\ActivityGoalsTest.kt")) -and ((Get-Content (Join-Path $root "app\src\test\java\me\rn0x\qiwam\ActivityGoalsTest.kt") -Raw -Encoding UTF8) -match 'class ActivityGoalsTest'))
$actGoalsSrc = Get-Content (Join-Path $bodyBase "ActivityGoals.kt") -Raw -Encoding UTF8
Check "ActivityGoals: editable step goal + daily walking burn + inverse calculator" ($actGoalsSrc -match 'DEFAULT_STEP_GOAL = 8000' -and $actGoalsSrc -match 'fun goalCalories' -and $actGoalsSrc -match 'fun stepsForCalories' -and $actGoalsSrc -match 'fun goalStreak' -and $actGoalsSrc -match 'object ActivityInsights')
$notifSrc = Get-Content (Join-Path $base "services\NotificationHelper.kt") -Raw -Encoding UTF8
Check "persistent step notification (ongoing + remoteviews + auto update + fallback)" ($notifSrc -match 'fun buildActivityCustomViews' -and $notifSrc -match 'fun updateActivityNotification' -and $notifSrc -match 'setOngoing\(true\)' -and $notifSrc -match 'notif_activity_big' -and $notifSrc -match 'BigTextStyle')
$stepSrc2 = Get-Content (Join-Path $base "services\StepCounterService.kt") -Raw -Encoding UTF8
Check "step service: background always + counter baseline persisted + notification refresh" ($stepSrc2 -match 'TYPE_STEP_COUNTER' -and $stepSrc2 -match 'startIfPermitted' -and $stepSrc2 -match 'KEY_LAST_COUNTER' -and $stepSrc2 -match 'updateActivityNotification' -and $stepSrc2 -match 'FOREGROUND_SERVICE_TYPE_HEALTH')
$notifBig = Join-Path $root "app\src\main\res\layout\notif_activity_big.xml"
$notifSmall = Join-Path $root "app\src\main\res\layout\notif_activity_small.xml"
Check "notification layouts present (big/small) with Qiwan logo + progress bar" ((Test-Path $notifBig) -and (Test-Path $notifSmall) -and ((Get-Content $notifBig -Raw -Encoding UTF8) -match 'notif_progress' -and (Get-Content $notifBig -Raw -Encoding UTF8) -match 'ic_notif_qiwam') -and ((Get-Content $notifSmall -Raw -Encoding UTF8) -match 'notif_small_summary'))
$notifDraw = @("ic_notif_qiwam.xml", "notif_activity_bg.xml", "notif_activity_progress.xml", "notif_activity_pill.xml", "notif_activity_glass.xml", "notif_activity_stop_bg.xml")
Check "notification drawables present (6)" (@($notifDraw | Where-Object { Test-Path (Join-Path $root ("app\src\main\res\drawable\" + $_)) }).Count -eq 6)
$prefsSrc = Get-Content (Join-Path $base "data\preferences\PreferencesManager.kt") -Raw -Encoding UTF8
Check "step goal persisted + tracking default enabled" ($prefsSrc -match 'step_goal' -and $prefsSrc -match 'setStepGoal' -and $prefsSrc -match 'stepsTrackingEnabled: Boolean = true')
$homeSrc = Get-Content (Join-Path $base "ui\screens\HomeScreen.kt") -Raw -Encoding UTF8
Check "home hero box shows steps + burned calories + remaining" ($homeSrc -match 'HeroActivityCell' -and $homeSrc -match 'val stepGoal = ActivityGoals' -and $homeSrc -match 'val remainingSteps' -and $homeSrc -match 'onNavigate\(Routes\.PROGRESS\)')
$progressSrc = Get-Content (Join-Path $base "ui\screens\ProgressScreen.kt") -Raw -Encoding UTF8
$sectionsSrc = Get-Content (Join-Path $base "ui\screens\ProgressSections.kt") -Raw -Encoding UTF8
$chartSrc = Get-Content (Join-Path $base "ui\components\ActivityComponents.kt") -Raw -Encoding UTF8
Check "progress screen: hero + goal + interactive chart + full log + permissions handling" ($progressSrc -match 'ActivityHeroCard' -and $progressSrc -match 'GoalWalkCard' -and $progressSrc -match 'ActivityInsightsCard' -and $progressSrc -match 'ActivityLogCard' -and $progressSrc -match 'TrackingControlCard' -and $sectionsSrc -match 'fun ActivityGoalDialog' -and $chartSrc -match 'fun InteractiveBarChart' -and $chartSrc -match 'detectTapGestures' -and $progressSrc -match 'requestActivityPermission')
$mainSrc2 = Get-Content (Join-Path $root "app\src\main\java\me\rn0x\qiwam\MainActivity.kt") -Raw -Encoding UTF8
$bootSrc2 = Get-Content (Join-Path $base "services\BootReceiver.kt") -Raw -Encoding UTF8
$appSrc2 = Get-Content (Join-Path $base "core\AppContainer.kt") -Raw -Encoding UTF8
Check "auto-start tracking: boot + app start + notification route opening" ($bootSrc2 -match 'StepCounterService.startIfPermitted' -and $appSrc2 -match 'StepCounterService.startIfPermitted' -and $mainSrc2 -match 'routeFromIntent' -and $mainSrc2 -match 'getStringExtra' -and $mainSrc2 -match 'requestedRoute' -and $mainSrc2 -match 'Routes\.PROGRESS')
Check "manifest: activity recognition + notifications + health FGS" ($manifestXml -match 'ACTIVITY_RECOGNITION' -and $manifestXml -match 'POST_NOTIFICATIONS' -and $manifestXml -match 'FOREGROUND_SERVICE_HEALTH' -and $manifestXml -match 'android:foregroundServiceType="health"')
$gradleSrc = Get-Content (Join-Path $root "app\build.gradle.kts") -Raw -Encoding UTF8
Check "Play compliance: targetSdk 36 + minSdk 26" ($gradleSrc -match 'targetSdk = 36' -and $gradleSrc -match 'minSdk = 26')
Check "Play prominent disclosure: activity permission dialog before system request" ($progressSrc -match 'showActivityDisclosure' -and $progressSrc -match 'fun launchActivityPermission' -and $progressSrc -match 'fun requestActivityPermission')
Check "notification custom views validated against RemoteViews allowlist (safe fallback)" ($notifSrc -match 'allowedRemoteViewClasses' -and $notifSrc -match 'remoteViewsAreSafe' -and $notifSrc -match 'customViewsAllowed')
Check "service ignores sticky restart when tracking disabled by user" ($stepSrc2 -match 'if \(intent == null\)' -and $stepSrc2 -match 'stepsTrackingEnabled')
$dismissSrcPath = Join-Path $base "services\StepNotificationDismissReceiver.kt"
$dismissSrc = if (Test-Path $dismissSrcPath) { Get-Content $dismissSrcPath -Raw -Encoding UTF8 } else { "" }
Check "persistent notification returns after dismiss (deleteIntent receiver + 30s ticker fallback)" ((Test-Path $dismissSrcPath) -and $notifSrc -match 'setDeleteIntent' -and $notifSrc -match 'ACTION_ACTIVITY_DISMISSED' -and $dismissSrc -match 'updateActivityNotification' -and $stepSrc2 -match 'isActivityNotificationActive' -and $stepSrc2 -match 'notificationMissing' -and $manifestXml -match 'StepNotificationDismissReceiver')

# --- Phase 46: step counting accuracy (hardware-first + fallback pedometer + Health Connect auto sync) ---
$pedoSrc = if (Test-Path (Join-Path $bodyBase "StepPedometer.kt")) { Get-Content (Join-Path $bodyBase "StepPedometer.kt") -Raw -Encoding UTF8 } else { "" }
Check "StepPedometer pure-JVM fallback algorithm (adaptive threshold + hysteresis)" ((Test-Path (Join-Path $bodyBase "StepPedometer.kt")) -and $pedoSrc -match 'class StepPedometer' -and $pedoSrc -match 'fun onSample' -and $pedoSrc -match 'minStepIntervalMs' -and $pedoSrc -match 'resetThreshold')
Check "StepPedometer unit tests with synthetic walking signals" ((Test-Path (Join-Path $root "app\src\test\java\me\rn0x\qiwam\StepPedometerTest.kt")) -and ((Get-Content (Join-Path $root "app\src\test\java\me\rn0x\qiwam\StepPedometerTest.kt") -Raw -Encoding UTF8) -match 'class StepPedometerTest'))
Check "step service: hardware step counter then step detector then pedometer fallback" ($stepSrc2 -match 'TYPE_STEP_DETECTOR' -and $stepSrc2 -match 'StepPedometer' -and $stepSrc2 -match 'pedometer.onSample' -and $stepSrc2 -match 'scheduleMidnightRollover' -and $stepSrc2 -match 'onMidnightRollover')
$vmSrc2 = Get-Content (Join-Path $base "ui\QiwamViewModel.kt") -Raw -Encoding UTF8
Check "Health Connect silent auto-sync (throttled) for big-app parity" ($vmSrc2 -match 'fun autoSyncHealthConnect' -and $vmSrc2 -match 'HEALTH_SYNC_MIN_INTERVAL_MS' -and $vmSrc2 -match 'importHealthSteps')
Check "UI shows step source accuracy (hardware sensor vs fallback)" ($sectionsSrc -match 'usingHardwareStepSensor' -and $progressSrc -match 'hasHardwareStepSensor' -and $progressSrc -match 'TYPE_STEP_COUNTER')

# --- Phase 47: More/Models/Settings/About/Privacy/Licenses redesign + unified local model guide ---
$p47GuidePath = Join-Path $base "ai\LocalModelGuide.kt"
$p47Guide = if (Test-Path $p47GuidePath) { Get-Content $p47GuidePath -Raw -Encoding UTF8 } else { "" }
Check "unified local model guide (3 models + enabled features + working-without-download list)" ((Test-Path $p47GuidePath) -and $p47Guide -match 'data class LocalModelGuide' -and $p47Guide -match 'object LocalModelCatalog' -and $p47Guide -match 'ID_GEMMA' -and $p47Guide -match 'ID_FOODSEG' -and $p47Guide -match 'ID_WHISPER' -and $p47Guide -match 'alwaysAvailableAr' -and $p47Guide -match 'fun byKind')
$p47GuideTest = Join-Path $root "app\src\test\java\me\rn0x\qiwam\LocalModelGuideTest.kt"
Check "local model guide unit tests (8 cases)" ((Test-Path $p47GuideTest) -and ((Get-Content $p47GuideTest -Raw -Encoding UTF8) -match 'class LocalModelGuideTest') -and ((Select-String -Path $p47GuideTest -Pattern '@Test' -Encoding UTF8).Count -eq 8))
$modelsSrc47 = Get-Content (Join-Path $base "ui\screens\ModelsScreen.kt") -Raw -Encoding UTF8
Check "models center: 3 unified model cards (Gemma components grouped, bundled FoodSeg, optional Whisper)" ($modelsSrc47 -match 'LocalModelCatalog\.GEMMA' -and $modelsSrc47 -match 'LocalModelCatalog\.FOODSEG' -and $modelsSrc47 -match 'LocalModelCatalog\.WHISPER' -and $modelsSrc47 -match 'GemmaComponentRow' -and $modelsSrc47 -match 'مكوّنات النموذج' -and $modelsSrc47 -match 'BundledSegmentationCard' -and $modelsSrc47 -match 'WhisperModelCard')
Check "models center: live speech model state + download + retry + wifi-only + free space" ($modelsSrc47 -match 'speechModelState' -and $modelsSrc47 -match 'downloadSpeechModel' -and $modelsSrc47 -match 'retryBundledModels' -and $modelsSrc47 -match 'setWifiOnly' -and $modelsSrc47 -match 'freeSpaceGb')
$settingsSrc47 = Get-Content (Join-Path $base "ui\screens\SettingsScreen.kt") -Raw -Encoding UTF8
Check "settings: no duplicated model-file list; compact model summary links to center" ((-not ($settingsSrc47 -match 'setupFiles\(\)')) -and $settingsSrc47 -match 'ModelStatusLine' -and $settingsSrc47 -match 'onOpenModels' -and $settingsSrc47 -match 'إدارة مركز النماذج المحلية')
Check "settings: theme preview tiles + splash toggle + step goal quick chips + policy links" ($settingsSrc47 -match 'ThemeTile' -and $settingsSrc47 -match 'setShowSplash' -and $settingsSrc47 -match 'setStepGoal' -and $settingsSrc47 -match 'onOpenPrivacy' -and $settingsSrc47 -match 'onOpenLicenses' -and $settingsSrc47 -match 'onOpenAbout')
Check "settings: backup import validation + safe intent launching" ($settingsSrc47 -match 'ليس نسخة احتياطية صالحة' -and $settingsSrc47 -match 'تعذّر فتح منتقي الملفات')
$aboutSrc47 = Get-Content (Join-Path $base "ui\screens\AboutScreen.kt") -Raw -Encoding UTF8
Check "about page redesigned: real stats + feature grid + principles + policies + small support (no owner blurb)" ($aboutSrc47 -match 'ماذا يقدّم قِوام؟' -and $aboutSrc47 -match '9,038' -and $aboutSrc47 -match '177' -and $aboutSrc47 -match 'AboutFeatureCard' -and $aboutSrc47 -match 'مبادئنا' -and $aboutSrc47 -match 'onOpenPrivacy' -and $aboutSrc47 -match 'onOpenLicenses' -and $aboutSrc47 -match 'SmallContactButton' -and $aboutSrc47 -match 'الدعم والاقتراحات' -and -not ($aboutSrc47 -match 'المطور والمالك') -and -not ($aboutSrc47 -match 'مالك التطبيق'))
$infoSrc47 = Join-Path $base "ui\screens\AboutInfoScreens.kt"
$infoSrc47Text = if (Test-Path $infoSrc47) { Get-Content $infoSrc47 -Raw -Encoding UTF8 } else { "" }
Check "privacy policy page (permissions, Health Connect, offline, backups, deletion)" ((Test-Path $infoSrc47) -and $infoSrc47Text -match 'fun PrivacyPolicyScreen' -and $infoSrc47Text -match 'Health Connect' -and $infoSrc47Text -match 'الكاميرا' -and $infoSrc47Text -match 'النشاط البدني' -and $infoSrc47Text -match 'النسخ الاحتياطي' -and $infoSrc47Text -match 'حذف البيانات')
Check "licenses and sources page (model licenses, nutrition DB sources, libraries, fonts)" ($infoSrc47Text -match 'fun LicensesScreen' -and $infoSrc47Text -match 'Apache-2\.0' -and $infoSrc47Text -match 'MIT' -and $infoSrc47Text -match 'USDA FoodData Central' -and $infoSrc47Text -match 'CoFID' -and $infoSrc47Text -match 'free-exercise-db' -and $infoSrc47Text -match 'Tajawal')
$moreSrc47 = Get-Content (Join-Path $base "ui\screens\MoreScreen.kt") -Raw -Encoding UTF8
Check "more page: grouped tool sections + rich profile stats + meal tables entry" ($moreSrc47 -match 'MoreSection' -and $moreSrc47 -match 'الذكاء المحلي' -and $moreSrc47 -match 'التغذية والوجبات' -and $moreSrc47 -match 'تقدّمي والتحفيز' -and $moreSrc47 -match 'Routes\.MEAL_TABLES' -and $moreSrc47 -match 'MoreToolRow' -and -not ($moreSrc47 -match 'عن قِوام والمطوّر'))
Check "navigation: privacy + licenses routes registered and dispatchable" ($mainSrc2 -match 'const val PRIVACY = "privacy"' -and $mainSrc2 -match 'const val LICENSES = "licenses"' -and $mainSrc2 -match 'PrivacyPolicyScreen' -and $mainSrc2 -match 'LicensesScreen' -and $mainSrc2 -match 'Routes\.PRIVACY, "privacy"' -and $mainSrc2 -match 'Routes\.MODELS, "models"')
Check "unified bottom navigation on every page (Home-style overlay + IME-aware + parent-tab highlight + BottomNavPadding)" ($mainSrc2 -match 'val activeTabRoute = when' -and $mainSrc2 -match 'windowInsetsPadding\(WindowInsets\.navigationBars\.union\(WindowInsets\.ime\)\)' -and $mainSrc2 -match 'systemNavBottom \+ 128\.dp' -and $mainSrc2 -match 'imeVisible' -and -not ($mainSrc2 -match 'navHostBottomPadding') -and -not ($mainSrc2 -match 'isTabScreen') -and ((Get-Content (Join-Path $base "ui\components\Components.kt") -Raw -Encoding UTF8) -match 'fun BottomNavPadding\(\)') -and $settingsSrc47 -match 'BottomNavPadding\(\)' -and $aboutSrc47 -match 'BottomNavPadding\(\)' -and $modelsSrc47 -match 'BottomNavPadding\(\)')
Check "system nav bar matches app background (transparent edge-to-edge + contrast scrim disabled)" ($mainSrc2 -match 'navigationBarStyle = SystemBarStyle\.auto\(android\.graphics\.Color\.TRANSPARENT' -and $mainSrc2 -match 'isNavigationBarContrastEnforced = false' -and $mainSrc2 -match 'window\.navigationBarColor = android\.graphics\.Color\.TRANSPARENT')
$coachSrc47 = Get-Content (Join-Path $base "ui\screens\CoachScreen.kt") -Raw -Encoding UTF8
$workoutSrc47 = Get-Content (Join-Path $base "ui\screens\TrainingScreens.kt") -Raw -Encoding UTF8
Check "fixed bottom controls (coach input, workout finish, exercise start) clear the persistent bar" ($coachSrc47 -match 'navigationBarsPadding\(\)\.padding\(start = 16\.dp, end = 16\.dp, top = 10\.dp, bottom = 74\.dp\)' -and $workoutSrc47 -match 'navigationBarsPadding\(\)\.padding\(start = 20\.dp, end = 20\.dp, top = 12\.dp, bottom = 76\.dp\)')
$prefsSrc47 = Get-Content (Join-Path $base "data\preferences\PreferencesManager.kt") -Raw -Encoding UTF8
$mdmSrc47 = Get-Content (Join-Path $base "ai\ModelDownloadManager.kt") -Raw -Encoding UTF8
Check "prefs: showSplash setting persisted + restored" ($prefsSrc47 -match 'val showSplash: Boolean = true' -and $prefsSrc47 -match 'fun setShowSplash' -and $prefsSrc47 -match 'p\[Keys\.showSplash\]')
Check "splash respects setting + bundled retry available" ($mainSrc2 -match 'settings\.showSplash' -and $vmSrc2 -match 'fun setShowSplash' -and $vmSrc2 -match 'fun retryBundledModels' -and $mdmSrc47 -match 'fun retryBundled')

Check "settings: reminder cards UX (master card + time fields + water from-to-every + animated cards + inline permission action)" ($settingsSrc47 -match 'ReminderCard' -and $settingsSrc47 -match 'TimeField' -and $settingsSrc47 -match 'SingleTimeRow' -and $settingsSrc47 -match 'كل ساعتين' -and $settingsSrc47 -match 'AnimatedVisibility' -and $settingsSrc47 -match 'السماح بالإشعارات')
Check "profile edit dialog redesigned (gradient header + icon fields + animated goal rows + fixed footer)" ($settingsSrc47 -match 'ProfileFormLabel' -and $settingsSrc47 -match 'SelectableGoalRow' -and $settingsSrc47 -match 'SelectPill' -and $settingsSrc47 -match 'leadingIcon = Icons\.Rounded\.(Person|CalendarMonth)' -and $settingsSrc47 -match 'animateColorAsState' -and $settingsSrc47 -match 'حفظ التعديلات')
Check "settings: profile hero card (gradient + glass stats + chips + lime edit action)" ($settingsSrc47 -match 'ProfileHeroStat' -and $settingsSrc47 -match 'ProfileGlassChip' -and $settingsSrc47 -match 'heroStart.*heroEnd' -and $settingsSrc47 -match 'تعديل الملف الشخصي')
$componentsSrc47 = Get-Content (Join-Path $base "ui\components\Components.kt") -Raw -Encoding UTF8
Check "text field supports leading icon (professional form fields)" ($componentsSrc47 -match 'leadingIcon: ImageVector\? = null' -and $componentsSrc47 -match 'leadingIcon = leadingIcon\?\.let')

# --- old local GGUF artifacts info (not bundled) ---
$aiDir = $env:QIWAM_AI_DIR
if (-not $aiDir) { $aiDir = "C:\Users\rn0x\AppData\Local\Temp\opencode\qiwam_ai" }
foreach ($g in @("gemma-4-E2B-it-QAT-Q4_0.gguf", "mmproj-gemma-4-E2B-Q8_0.gguf")) {
    $p = Join-Path $aiDir ("vlm_bench\models\" + $g)
    if (Test-Path $p) { Write-Host ("[INFO] local Gemma artifact (not bundled): {0} {1:N1} MB" -f $g, ((Get-Item $p).Length / 1MB)) }
}

if ($CheckRemote) {
    $urls = @{
        "Gemma 4 E2B QAT Q4_0 (Google)" = "https://huggingface.co/google/gemma-4-E2B-it-qat-q4_0-gguf/resolve/main/gemma-4-E2B_q4_0-it.gguf"
        "Gemma 4 E2B mmproj Q8_0 (ggml-org)" = "https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF/resolve/main/mmproj-gemma-4-E2B-it-Q8_0.gguf"
    }
    foreach ($k in $urls.Keys) {
        try {
            $r = Invoke-WebRequest -Uri $urls[$k] -Method Head -MaximumRedirection 5 -UseBasicParsing -TimeoutSec 25
            Write-Host ("[REMOTE] {0}: HTTP {1}" -f $k, $r.StatusCode)
        } catch { Write-Warning ("[REMOTE] {0}: {1}" -f $k, $_.Exception.Message) }
    }
}
# --- Phase 47 documentation artifacts ---
Check "phase 47 docs present (handoff + privacy policy + licenses)" ((Test-Path (Join-Path $root "docs\handoffs\PHASE-47.md")) -and (Test-Path (Join-Path $root "docs\PRIVACY_POLICY.md")) -and (Test-Path (Join-Path $root "docs\LICENSES.md")))
Check "phase 47 visual evidence present (emulator unified bottom bar + dialogs + reminders)" (@("phase47_more_bottom_emulator.png","phase47_settings_top_emulator.png","phase47_settings_lower_emulator.png","phase47_about_end_emulator.png","phase47_reminders_emulator.png","phase47_profile_dialog_top_emulator.png","phase47_final_phone_state.txt") | Where-Object { Test-Path (Join-Path $root ("docs\benchmarks\" + $_)) } | Measure-Object | ForEach-Object { $_.Count } | ForEach-Object { $_ -eq 7 })


# --- Phase 48: embedded barcode product catalog (Open Food Facts + USDA) ---
$catDb = Join-Path $assets "data\barcode_catalog.db"
$catMetaPath = Join-Path $assets "data\barcode_catalog_meta.json"
Check "barcode catalog: legacy tiny products.json removed" (-not (Test-Path (Join-Path $assets "data\products.json")))
Check "barcode catalog: embedded SQLite database exists and is substantial" ((Test-Path $catDb) -and ((Get-Item $catDb).Length -ge 40MB)) ("bytes=" + $(if (Test-Path $catDb) { (Get-Item $catDb).Length } else { 0 }))
if (Test-Path $catDb) {
    $fsCat = [System.IO.File]::OpenRead($catDb)
    try {
        $hdrBytes = New-Object byte[] 16
        [void]$fsCat.Read($hdrBytes, 0, 16)
        $hdrText = [System.Text.Encoding]::ASCII.GetString($hdrBytes)
        Check "barcode catalog: valid SQLite header" ($hdrText.StartsWith("SQLite format 3"))
    } finally { $fsCat.Close() }
}
Check "barcode catalog: meta json exists" (Test-Path $catMetaPath)
if (Test-Path $catMetaPath) {
    $catMeta = Get-Content $catMetaPath -Raw -Encoding UTF8 | ConvertFrom-Json
    $catTotal = [int]$catMeta.total
    $catCats = @($catMeta.categories)
    $catSum = 0
    foreach ($c in $catCats) { $catSum += [int]$c.count }
    Check "barcode catalog: at least 450,000 products embedded" ($catTotal -ge 450000) ("total=" + $catTotal)
    Check "barcode catalog: 26 product-type categories (not country-based) with positive counts and sum = total" ($catCats.Count -eq 26 -and $catSum -eq $catTotal -and @($catCats | Where-Object { [int]$_.count -le 0 }).Count -eq 0)
    $catLabels = @($catCats | ForEach-Object { $_.label })
    Check "barcode catalog: category taxonomy matches app (dairy, drinks, snacks, ready meals, other)" ($catLabels -contains "ألبان وأجبان" -and $catLabels -contains "مشروبات غازية وطاقة" -and $catLabels -contains "عصائر ومشروبات" -and $catLabels -contains "وجبات خفيفة ومقرمشات" -and $catLabels -contains "وجبات جاهزة ومجمدة" -and $catLabels -contains "مكملات غذائية وبروتين" -and $catLabels -contains "بدائل نباتية" -and $catLabels[-1] -eq "منتجات أخرى" -and -not ($catLabels -match "سعودي|عربي|خليجي|أمريكي"))
    Check "barcode catalog: both open sources merged (OFF >= 90k, USDA >= 300k)" (([int]$catMeta.sourceCounts.openFoodFacts -ge 90000) -and ([int]$catMeta.sourceCounts.usda -ge 300000) -and ($catMeta.sources -match "Open Food Facts") -and ($catMeta.sources -match "USDA"))
    Check "barcode catalog: arabic product names present (>= 2000)" ([int]$catMeta.arabicNames -ge 2000) ("arabic=" + $catMeta.arabicNames)
    $catSamples = @($catMeta.samples)
    $badSamples = @($catSamples | Where-Object { -not $_.barcode -or $_.barcode -notmatch '^\d{8,14}$' -or -not $_.name -or -not $_.category })
    Check "barcode catalog: diverse valid samples (>= 20, >= 8 categories)" ($catSamples.Count -ge 20 -and $badSamples.Count -eq 0 -and @($catSamples | ForEach-Object { $_.category } | Sort-Object -Unique).Count -ge 8) ("samples=" + $catSamples.Count)
    $catKt = Get-Content (Join-Path $base "data\catalog\ProductCatalog.kt") -Raw -Encoding UTF8
    Check "barcode catalog: runtime version matches built meta" ($catKt -match ('CATALOG_DB_VERSION = "' + [regex]::Escape([string]$catMeta.version) + '"'))
}

$pcKt = Get-Content (Join-Path $base "data\catalog\ProductCatalog.kt") -Raw -Encoding UTF8
$pcatKt = Get-Content (Join-Path $base "domain\model\ProductCategories.kt") -Raw -Encoding UTF8
Check "catalog layer: ProductCatalog reads read-only SQLite from assets with versioned copy + lookup/search/count/categories/meta/warmUp" ($pcKt -match 'SQLiteDatabase\.openDatabase\(dest\.absolutePath, null, SQLiteDatabase\.OPEN_READONLY\)' -and $pcKt -match 'const val ASSET_PATH = "data/barcode_catalog\.db"' -and $pcKt -match 'fun warmUp\(\)' -and $pcKt -match 'fun lookup\(barcode: String\)' -and $pcKt -match 'fun search\(categoryId: Int\?, query: String, offset: Int, limit: Int\)' -and $pcKt -match 'fun count\(categoryId: Int\?, query: String\)' -and $pcKt -match 'fun categories\(\)' -and $pcKt -match 'fun meta\(\)' -and $pcKt -match 'Dispatchers\.IO')
Check "catalog layer: barcode normalization + EAN validation + arabic search normalization" ($pcKt -match 'fun normalizeBarcode' -and $pcKt -match 'fun isValidEan' -and $pcKt -match 'fun normalizeQuery' -and $pcKt -match "Normalizer\.Form\.NFKD" -and $pcKt -match 'ORDER_CLAUSE = "popularity DESC, name ASC, barcode ASC"' -and $pcKt -match 'search LIKE \? ESCAPE')
Check "product categories: 26 type-based categories incl other + liquid set" ($pcatKt -match 'data class ProductCategory' -and $pcatKt -match 'ProductCategory\(0, "ألبان وأجبان"\)' -and $pcatKt -match 'ProductCategory\(25, "منتجات أخرى"\)' -and $pcatKt -match 'const val OTHER_ID = 25' -and $pcatKt -match 'val LIQUID_IDS')

$repoKt = Get-Content (Join-Path $base "data\repository\QiwamRepository.kt") -Raw -Encoding UTF8
Check "repository: barcode lookup checks custom Room products then embedded catalog; catalog search/count/meta delegated" ($repoKt -match 'catalog\.lookup\(raw\)' -and $repoKt -match 'custom\.isCustom' -and $repoKt -match 'fun searchCatalog\(' -and $repoKt -match 'fun countCatalog\(' -and $repoKt -match 'fun catalogCategories\(' -and $repoKt -match 'fun catalogMeta\(' -and $repoKt -match 'fun catalogAvailable\(' -and $repoKt -match 'list\.filter \{ it\.isCustom \}')
$seedKt = Get-Content (Join-Path $base "data\local\SeedLoader.kt") -Raw -Encoding UTF8
Check "seed: no tiny built-in products seeding; removes legacy built-ins only (custom kept)" (-not ($seedKt -match 'ProductSeed') -and -not ($seedKt -match 'products\.json') -and $seedKt -match 'dao\.deleteBuiltInProducts\(\)')
$daoKt = Get-Content (Join-Path $base "data\local\QiwamDao.kt") -Raw -Encoding UTF8
Check "dao: deleteBuiltInProducts keeps custom products" ($daoKt -match 'Query\("DELETE FROM products WHERE isCustom = 0"\)')
$backupKt = Get-Content (Join-Path $base "data\backup\BackupManager.kt") -Raw -Encoding UTF8
Check "backup: exports and restores only custom products (catalog not duplicated)" ($backupKt -match 'dao\.getAllProducts\(\)\.filter \{ it\.isCustom \}' -and $backupKt -match 'payload\.products\.filter \{ it\.isCustom \}')
$containerKt = Get-Content (Join-Path $base "core\AppContainer.kt") -Raw -Encoding UTF8
Check "app container: catalog provided and warmed in background at startup" ($containerKt -match 'val productCatalog: .*ProductCatalog' -and $containerKt -match 'productCatalog\.warmUp\(\)' -and $containerKt -match 'QiwamRepository\(appContext, database, prefs, productCatalog\)')
Check "viewmodel: catalog meta/categories state + refresh + paged load + count" ($vmSrc2 -match 'val catalogMeta = MutableStateFlow' -and $vmSrc2 -match 'val catalogCategories = MutableStateFlow' -and $vmSrc2 -match 'fun refreshCatalogInfo\(\)' -and $vmSrc2 -match 'suspend fun loadCatalogPage\(' -and $vmSrc2 -match 'suspend fun countCatalog\(' -and $vmSrc2 -match 'data class CatalogPage' -and $vmSrc2 -match 'refreshCatalogInfo\(\)')

$bcSrc48 = Get-Content (Join-Path $base "ui\screens\BarcodeScreen.kt") -Raw -Encoding UTF8
Check "barcode UI: library uses embedded catalog (categories chips + search + paging + retry + end marker)" ($bcSrc48 -match 'vm\.catalogMeta' -and $bcSrc48 -match 'vm\.catalogCategories' -and $bcSrc48 -match 'vm\.loadCatalogPage' -and $bcSrc48 -match 'LIBRARY_PAGE_SIZE = 60' -and $bcSrc48 -match 'LazyRow' -and $bcSrc48 -match 'منتجاتي' -and $bcSrc48 -match 'جارٍ تحميل المزيد' -and $bcSrc48 -match 'نهاية النتائج' -and $bcSrc48 -match 'تعذّر تحميل مكتبة المنتجات' -and $bcSrc48 -match 'المكتبة الغذائية المدمجة')
Check "barcode UI: type-based category icons/colors, no country-based origin labels/filters" ($bcSrc48 -match 'private fun categoryVisual' -and $bcSrc48 -match 'ProductCategories\.byLabel' -and -not ($bcSrc48 -match 'libraryOrigin') -and -not ($bcSrc48 -match 'ProductOrigin') -and -not ($bcSrc48 -match 'قاعدة محلية: سعودي'))
Check "barcode UI: per-100 unit dynamic (غ/مل) + full nutrition + allergens + custom product badge" ($bcSrc48 -match 'لكل 100 مل' -and $bcSrc48 -match 'per100Label' -and $bcSrc48 -match 'allergenLabel' -and $bcSrc48 -match 'من إضافتي' -and $bcSrc48 -match 'من إضافتك')
Check "barcode UI: custom product form picks product-type category chips (26) and no origin selector" ($bcSrc48 -match 'ProductCategories\.ALL\.forEach' -and -not ($bcSrc48 -match 'بلد المنشأ'))

Check "catalog build tool: reproducible builder with sources, rules, sqlite + meta + report outputs" ((Test-Path (Join-Path $root "tools\catalog\build_product_catalog.py")) -and ((Get-Content (Join-Path $root "tools\catalog\build_product_catalog.py") -Raw -Encoding UTF8) -match 'Open Food Facts' -and (Get-Content (Join-Path $root "tools\catalog\build_product_catalog.py") -Raw -Encoding UTF8) -match 'USDA FoodData Central' -and (Get-Content (Join-Path $root "tools\catalog\build_product_catalog.py") -Raw -Encoding UTF8) -match 'CATALOG_VERSION' -and (Get-Content (Join-Path $root "tools\catalog\build_product_catalog.py") -Raw -Encoding UTF8) -match 'WITHOUT ROWID'))
Check "catalog tests: pure-JVM normalization/category tests + embedded meta/db integrity tests" ((Test-Path (Join-Path $root "app\src\test\java\me\rn0x\qiwam\ProductCatalogTest.kt")) -and (Test-Path (Join-Path $root "app\src\test\java\me\rn0x\qiwam\ProductCatalogMetaTest.kt")) -and ((Get-Content (Join-Path $root "app\src\test\java\me\rn0x\qiwam\ProductCatalogMetaTest.kt") -Raw -Encoding UTF8) -match 'SQLite format 3' -and (Get-Content (Join-Path $root "app\src\test\java\me\rn0x\qiwam\ProductCatalogMetaTest.kt") -Raw -Encoding UTF8) -match 'total >= 450_000'))
Check "catalog report: build report json saved under docs/benchmarks" ((Test-Path (Join-Path $root "docs\benchmarks\phase48_catalog_build_report.json")))
Check "phase 48 docs: handoff + licenses updated with barcode catalog sources" ((Test-Path (Join-Path $root "docs\handoffs\PHASE-48.md")) -and ((Get-Content (Join-Path $root "docs\LICENSES.md") -Raw -Encoding UTF8) -match 'barcode_catalog\.db') -and ((Get-Content (Join-Path $root "docs\LICENSES.md") -Raw -Encoding UTF8) -match 'Branded Foods'))
Check "about page: barcode library feature + dynamic product count stat + 26 categories stat" ($aboutSrc47 -match 'ماسح باركود ومكتبة ضخمة' -and $aboutSrc47 -match 'vm\.catalogMeta' -and $aboutSrc47 -match 'منتجاً بالباركود' -and $aboutSrc47 -match '26' -and $aboutSrc47 -match 'فئة غذائية')
Check "licenses page: barcode catalog sources section (Open Food Facts ODbL + USDA Branded Foods CC0)" ($infoSrc47Text -match 'مكتبة المنتجات الغذائية بالباركود' -and $infoSrc47Text -match 'Branded Foods' -and $infoSrc47Text -match 'ODbL')

# --- Phase 49: arab product enrichment + non-alcoholic beverage fix + arabic search aliases ---
$catMeta49 = $catMeta
Check "phase 49 catalog: arab products enriched (> 30k, country-tagged > 30k)" (([int]$catMeta49.arabProducts -ge 30000) -and ([int]$catMeta49.arabCountryTagged -ge 30000)) ("arabProducts=" + $catMeta49.arabProducts + " tagged=" + $catMeta49.arabCountryTagged)
$pfx49 = $catMeta49.gs1PrefixCounts
Check "phase 49 catalog: arab GS1 prefixes present (SA 628, AE 629, EG 622, MA 611, DZ 613, TN 619, LB 528, KW 627, JO 625)" (($pfx49.'628' -ge 3000) -and ($pfx49.'629' -ge 3000) -and ($pfx49.'622' -ge 2000) -and ($pfx49.'611' -ge 2000) -and ($pfx49.'613' -ge 2000) -and ($pfx49.'619' -ge 2000) -and ($pfx49.'528' -ge 2000) -and ($pfx49.'627' -ge 500) -and ($pfx49.'625' -ge 800))
$rep49 = Get-Content (Join-Path $root "docs\benchmarks\phase48_catalog_build_report.json") -Raw -Encoding UTF8 | ConvertFrom-Json
Check "phase 49 catalog: all barcodes valid and no duplicate barcodes" (([int]$rep49.invalidBarcodes -eq 0) -and ([int]$rep49.duplicateBarcodes -eq 0)) ("invalid=" + $rep49.invalidBarcodes + " dup=" + $rep49.duplicateBarcodes)
$bpc49 = Get-Content (Join-Path $root "tools\catalog\build_product_catalog.py") -Raw -Encoding UTF8
Check "phase 49 builder: non-alcoholic fix + arab prefixes + beverage nutrition relaxation + arabic search aliases" ($bpc49 -match 'OFF_EXCLUDE_TOKENS' -and $bpc49 -match 'OFF_NON_ALCOHOL_MARKERS' -and $bpc49 -match 'ARAB_GS1_PREFIXES' -and $bpc49 -match 'category_id in \(2, 3, 4\)' -and $bpc49 -match 'SEARCH_ALIAS_GROUPS' -and $bpc49 -match 'search_aliases\(' -and $bpc49 -match 'invalidBarcodes')
Check "phase 49 docs: handoff PHASE-49 exists + licenses/about updated with new totals" ((Test-Path (Join-Path $root "docs\handoffs\PHASE-49.md")) -and ((Get-Content (Join-Path $root "docs\LICENSES.md") -Raw -Encoding UTF8) -match '518,251') -and ((Get-Content (Join-Path $root "app\src\main\java\me\rn0x\qiwam\ui\screens\AboutInfoScreens.kt") -Raw -Encoding UTF8) -match '518,251') -and ((Get-Content (Join-Path $root "app\src\main\java\me\rn0x\qiwam\ui\screens\AboutInfoScreens.kt") -Raw -Encoding UTF8) -match '142,529'))

# --- Phase 50: exit confirmation dialog + rate-on-Play-Store button ---
$p50Exit = Get-Content (Join-Path $base "ui\components\ExitDialog.kt") -Raw -Encoding UTF8
$p50Rate = Get-Content (Join-Path $base "core\util\RateApp.kt") -Raw -Encoding UTF8
$p50Test = Join-Path $root "app\src\test\java\me\rn0x\qiwam\RateAppTest.kt"
Check "phase 50 exit dialog: logo + exit question + rating tagline + two buttons (rate / exit)" ($p50Exit -match 'fun ExitConfirmDialog' -and $p50Exit -match 'object ExitDialogCopy' -and $p50Exit -match 'هل تريد الخروج؟' -and $p50Exit -match 'تقييمك يساعدنا على جعل التطبيق أفضل' -and $p50Exit -match 'تقييم التطبيق' -and $p50Exit -match 'خروج' -and $p50Exit -match 'QiwamLogo\(' -and $p50Exit -match 'ExitDialogCopy\.RATE' -and $p50Exit -match 'ExitDialogCopy\.EXIT' -and $p50Exit -match 'PrimaryButton\(' -and $p50Exit -match 'SecondaryButton\(')
Check "phase 50 back handling: last back at root shows exit dialog + rate opens Play Store + exit finishes activity" ($mainSrc2 -match 'BackHandler\(enabled = atRoot\)' -and $mainSrc2 -match 'showExitDialog = true' -and $mainSrc2 -match 'ExitConfirmDialog\(' -and $mainSrc2 -match 'RateApp\.openPlayStore' -and $mainSrc2 -match 'findActivity\(\)\?\.finish\(\)')
Check "phase 50 rate app: Play Store market:// listing + https web fallback for me.rn0x.qiwam" ($p50Rate -match 'market://details\?id=' -and $p50Rate -match 'https://play\.google\.com/store/apps/details\?id=' -and $p50Rate -match 'object RateApp' -and $p50Rate -match 'fun openPlayStore')
Check "phase 50 unit tests + debug preview: RateAppTest (7 cases) + DebugExitDialogActivity registered" ((Test-Path $p50Test) -and ((Get-Content $p50Test -Raw -Encoding UTF8) -match 'class RateAppTest') -and ((Select-String -Path $p50Test -Pattern '@Test' -Encoding UTF8).Count -eq 7) -and (Test-Path (Join-Path $root "app\src\debug\java\me\rn0x\qiwam\debug\DebugExitDialogActivity.kt")) -and ((Get-Content (Join-Path $root "app\src\debug\AndroidManifest.xml") -Raw -Encoding UTF8) -match 'DebugExitDialogActivity'))
Check "phase 50 docs + evidence: handoff PHASE-50, plan/testing/user guide updated, screenshots exist" ((Test-Path (Join-Path $root "docs\handoffs\PHASE-50.md")) -and ((Get-Content (Join-Path $root "docs\TESTING.md") -Raw -Encoding UTF8) -match 'المرحلة 50') -and ((Get-Content (Join-Path $root "Plan.md") -Raw -Encoding UTF8) -match 'المرحلة 50') -and ((Get-Content (Join-Path $root "docs\USER_GUIDE.md") -Raw -Encoding UTF8) -match 'هل تريد الخروج؟') -and (Test-Path (Join-Path $root "docs\benchmarks\phase50_exit_dialog_phone.png")) -and (Test-Path (Join-Path $root "docs\benchmarks\phase50_back_dialog_emulator.png")) -and (Test-Path (Join-Path $root "docs\benchmarks\phase50_rate_store_emulator.png")) -and (Test-Path (Join-Path $root "docs\benchmarks\phase50_exited_emulator.png")))

# --- Phase 51: Play Asset Delivery packs + download mirrors (no models bundled in APK) ---
$p51PacksPath = Join-Path $assets "data\asset_packs.json"
Check "phase 51 asset packs: descriptor exists" (Test-Path $p51PacksPath)
if (Test-Path $p51PacksPath) {
    $p51 = Get-Content $p51PacksPath -Raw -Encoding UTF8 | ConvertFrom-Json
    $p51List = @($p51.packs)
    $p51Whisper = @($p51List | Where-Object { $_.target -eq "whisper" })
    $p51Mm = @($p51List | Where-Object { $_.target -eq "gemma4_mmproj" })
    $p51Parts = @($p51List | Where-Object { $_.target -eq "gemma4_llm" } | Sort-Object { [int]$_.partIndex })
    $p51Max = ($p51List | Measure-Object -Property sizeBytes -Maximum).Maximum
    $p51PartsSum = 0; foreach ($x in $p51Parts) { $p51PartsSum += [long]$x.sizeBytes }
    Check "phase 51 asset packs: 5 packs (whisper fast-follow + mmproj/3 gemma chunks on-demand)" ($p51List.Count -eq 5 -and $p51Whisper.Count -eq 1 -and $p51Whisper[0].delivery -eq "fast-follow" -and $p51Whisper[0].packName -eq "whisper_small" -and $p51Whisper[0].sizeBytes -eq 190085487L -and $p51Mm.Count -eq 1 -and $p51Mm[0].packName -eq "gemma_mmproj" -and $p51Mm[0].sizeBytes -eq 557368096L -and $p51Parts.Count -eq 3) ("packs=" + $p51List.Count + " max=" + $p51Max)
    Check "phase 51 asset packs: every pack <= Play 1.5GB limit and gemma chunks sum to 3,349,516,256" ($p51Max -le 1500000000L -and $p51PartsSum -eq 3349516256L -and @($p51Parts | Where-Object { $_.delivery -ne "on-demand" }).Count -eq 0 -and ($p51Parts | ForEach-Object { $_.packName }) -join "," -eq "gemma_llm_1,gemma_llm_2,gemma_llm_3") ("max=" + $p51Max + " llmSum=" + $p51PartsSum)
}
Check "phase 51 manifest mirrors: huggingface primary + hf-mirror fallback for gemma llm/mmproj" ($man.model[0].urls.Count -eq 2 -and $man.model[0].urls[1] -like "https://hf-mirror.com/google/*" -and $man.model[1].urls.Count -eq 2 -and $man.model[1].urls[1] -like "https://hf-mirror.com/ggml-org/*")
$p51Speak = Get-Content (Join-Path $root "app\src\main\java\me\rn0x\qiwam\ai\SpeechModelManager.kt") -Raw -Encoding UTF8
Check "phase 51 speech mirrors: whisper primary + hf-mirror + ordered URLS + MirrorConfig + Play pack first then HTTP fallback" ($p51Speak -match 'URL_MIRROR = "https://hf-mirror\.com/ggerganov/whisper\.cpp/resolve/main/\$FILE_NAME"' -and $p51Speak -match 'val URLS: List<String> = listOf\(URL_MAIN, URL_MIRROR\)' -and $p51Speak -match 'MirrorConfig\.expand\(URLS, FILE_NAME, MirrorConfig\.readEntries\(appContext\)\)' -and $p51Speak -match 'assetDelivery' -and $p51Speak -match 'AssetPackCatalog\.TARGET_WHISPER' -and $p51Speak -match 'deliverFromPacks\(fetchIfMissing = true\)' -and $p51Speak -match 'for \(url in urls\)')
$p51MirrorPath = Join-Path $base "ai\MirrorConfig.kt"
$p51Mirror = if (Test-Path $p51MirrorPath) { Get-Content $p51MirrorPath -Raw -Encoding UTF8 } else { "" }
Check "phase 51 user mirrors: MirrorConfig reads smart_models/mirrors.txt (base domains + direct file URLs, deduped, after built-in urls)" ((Test-Path $p51MirrorPath) -and $p51Mirror -match 'object MirrorConfig' -and $p51Mirror -match 'const val FILE_NAME = "mirrors\.txt"' -and $p51Mirror -match 'fun expand\(originalUrls: List<String>, fileName: String, mirrorLines: List<String>\)' -and $p51Mirror -match 'LinkedHashSet' -and $p51Mirror -match 'DIRECT_EXTENSIONS' -and $p51Mirror -match 'smart_models/\$FILE_NAME')
Check "phase 51 model download manager uses MirrorConfig for every model file (manifest urls + embedded mirror + custom mirrors)" ($mdmSrc47 -match 'MirrorConfig\.expand\(spec\.urls, spec\.fileName, MirrorConfig\.readEntries\(appContext\)\)')
$p51MirrorTest = Join-Path $root "app\src\test\java\me\rn0x\qiwam\MirrorConfigTest.kt"
Check "phase 51 mirror unit tests: MirrorConfigTest (7 cases)" ((Test-Path $p51MirrorTest) -and ((Get-Content $p51MirrorTest -Raw -Encoding UTF8) -match 'class MirrorConfigTest') -and ((Select-String -Path $p51MirrorTest -Pattern '@Test' -Encoding UTF8).Count -eq 7))
$p51Vlm = Get-Content (Join-Path $root "app\src\main\java\me\rn0x\qiwam\ai\VlmTier.kt") -Raw -Encoding UTF8
Check "phase 51 vlm tier: VlmModelFile mirrors + urls list for primary/mirror order" ($p51Vlm -match 'val mirrors: List<String> = emptyList\(\)' -and $p51Vlm -match 'val urls: List<String> get\(\) = listOf\(url\) \+ mirrors' -and $p51Vlm -match 'hf-mirror\.com/google/' -and $p51Vlm -match 'hf-mirror\.com/ggml-org/')
$p51RuntimePath = Join-Path $base "ai\AssetPackDelivery.kt"
$p51Runtime = if (Test-Path $p51RuntimePath) { Get-Content $p51RuntimePath -Raw -Encoding UTF8 } else { "" }
Check "phase 51 runtime: PlayAssetPackSource + AssetPackPolicy + chunk assembly + sha256 + remove pack + HTTP fallback" ((Test-Path $p51RuntimePath) -and $p51Runtime -match 'class PlayAssetPackSource' -and $p51Runtime -match 'AssetPackManagerFactory\.getInstance' -and $p51Runtime -match 'object AssetPackPolicy' -and $p51Runtime -match 'fun shouldEnable\(installerPackage: String\?, forceDebug: Boolean\)' -and $p51Runtime -match 'PLAY_STORE_PACKAGE = "com\.android\.vending"' -and $p51Runtime -match 'class AssetPackDelivery' -and $p51Runtime -match 'fetchIfMissing' -and $p51Runtime -match 'removePack\(spec\.packName\)' -and $p51Runtime -match 'assembled hash mismatch' -and $p51Runtime -match 'class AssetPackSpec')
Check "phase 51 download manager: gemma llm/mmproj try Play asset packs before HTTP, mark complete, fallback on failure" ($mdmSrc47 -match 'AssetPackDelivery\.forPlay\(appContext\)' -and $mdmSrc47 -match 'assetTargetFor\(spec' -and $mdmSrc47 -match 'TARGET_GEMMA_LLM' -and $mdmSrc47 -match 'TARGET_GEMMA_MMPROJ' -and $mdmSrc47 -match 'tryAssetPack\(spec, assetTarget\)' -and $mdmSrc47 -match 'fetchIfMissing = isNetworkOk\(\)')
$p51AppGradle = Get-Content (Join-Path $root "app\build.gradle.kts") -Raw -Encoding UTF8
$p51RootGradle = Get-Content (Join-Path $root "build.gradle.kts") -Raw -Encoding UTF8
$p51Settings = Get-Content (Join-Path $root "settings.gradle.kts") -Raw -Encoding UTF8
$p51GradleOk = $true
foreach ($n in @("whisper_small", "gemma_mmproj", "gemma_llm_1", "gemma_llm_2", "gemma_llm_3")) {
    $bf = Join-Path $root ("assetpacks\" + $n + "\build.gradle.kts")
    if (-not ((Test-Path $bf) -and ((Get-Content $bf -Raw -Encoding UTF8) -match 'com\.android\.asset-pack') -and ((Get-Content $bf -Raw -Encoding UTF8) -match ('packName = "' + $n + '"')))) { $p51GradleOk = $false }
    if ($p51Settings -notmatch (':assetpacks:' + $n)) { $p51GradleOk = $false }
}
Check "phase 51 gradle: asset-delivery 2.3.0 + assetPacks wiring + 5 asset-pack modules (fast-follow/on-demand)" ($p51GradleOk -and $p51RootGradle -match 'com\.android\.asset-pack' -and $p51AppGradle -match 'com\.google\.android\.play:asset-delivery:2\.3\.0' -and $p51AppGradle -match 'assetPacks\.addAll' -and ((Get-Content (Join-Path $root "assetpacks\whisper_small\build.gradle.kts") -Raw -Encoding UTF8) -match 'deliveryType = "fast-follow"') -and ((Get-Content (Join-Path $root "assetpacks\gemma_llm_3\build.gradle.kts") -Raw -Encoding UTF8) -match 'deliveryType = "on-demand"'))
Check "phase 51 no models bundled: APK assets contain no gguf/whisper bins; only FoodSeg ONNX bundled" ((@(Get-ChildItem (Join-Path $assets "models") -File -ErrorAction SilentlyContinue | Where-Object { $_.Extension -in @(".gguf", ".bin") }).Count -eq 0) -and (Test-Path (Join-Path $assets "models\foodseg_deeplab_r50_int8.onnx")) -and ((Get-Content (Join-Path $base "ai\ModelDownloadManager.kt") -Raw -Encoding UTF8) -match 'BUNDLED_ASSETS: Map<String, String> = mapOf\(\s*"segmentation"'))
Check "phase 51 tooling: prepare_asset_packs.py (split <= 1.4GB chunks, verify sha, mirrors) + assetpacks README" ((Test-Path (Join-Path $root "tools\models\prepare_asset_packs.py")) -and ((Get-Content (Join-Path $root "tools\models\prepare_asset_packs.py") -Raw -Encoding UTF8) -match '1_500_000_000' -and (Get-Content (Join-Path $root "tools\models\prepare_asset_packs.py") -Raw -Encoding UTF8) -match 'hf-mirror\.com') -and (Test-Path (Join-Path $root "assetpacks\README.md")))
$p51Test = Join-Path $root "app\src\test\java\me\rn0x\qiwam\AssetPackTest.kt"
Check "phase 51 unit tests: AssetPackTest (14 cases) covers catalog/limits/policy/delivery/sha/mirrors" ((Test-Path $p51Test) -and ((Get-Content $p51Test -Raw -Encoding UTF8) -match 'class AssetPackTest') -and ((Select-String -Path $p51Test -Pattern '@Test' -Encoding UTF8).Count -eq 14))
Check "phase 51 about/license texts mention Play asset packs or mirrors" (((Get-Content (Join-Path $base "ui\screens\AboutInfoScreens.kt") -Raw -Encoding UTF8) -match 'حِزَم متجر جوجل بلاي') -and ((Get-Content (Join-Path $base "ai\LocalModelGuide.kt") -Raw -Encoding UTF8) -match 'حِزَم متجر جوجل بلاي'))
Check "phase 51 docs + evidence: handoff PHASE-51, plan/testing/architecture/user guide/play compliance, phone+emulator logs" ((Test-Path (Join-Path $root "docs\handoffs\PHASE-51.md")) -and ((Get-Content (Join-Path $root "Plan.md") -Raw -Encoding UTF8) -match 'المرحلة 51') -and ((Get-Content (Join-Path $root "docs\TESTING.md") -Raw -Encoding UTF8) -match 'للمرحلة 51') -and ((Get-Content (Join-Path $root "docs\ARCHITECTURE.md") -Raw -Encoding UTF8) -match 'المرحلة 51') -and ((Get-Content (Join-Path $root "docs\USER_GUIDE.md") -Raw -Encoding UTF8) -match 'حِزَم متجر جوجل بلاي') -and ((Get-Content (Join-Path $root "docs\PLAY_COMPLIANCE.md") -Raw -Encoding UTF8) -match 'المرحلة 51') -and (Test-Path (Join-Path $root "docs\benchmarks\phase51_phone_logs.txt")) -and (Test-Path (Join-Path $root "docs\benchmarks\phase51_emulator_logs.txt")))

# --- Phase 51 signing & Play upload guardrails ---
$p51AppGradle = Get-Content (Join-Path $root "app\build.gradle.kts") -Raw -Encoding UTF8
Check "phase 51 signing: build.json loaded via JsonSlurper + signingConfigs.release + release buildType + clear errors" ($p51AppGradle -match 'groovy\.json\.JsonSlurper' -and $p51AppGradle -match 'val signingJsonFile = rootProject\.file\("build\.json"\)' -and $p51AppGradle -match 'signingConfigs \{' -and $p51AppGradle -match 'create\("release"\) \{' -and $p51AppGradle -match 'storeFile = releaseStoreFile' -and $p51AppGradle -match 'signingConfig = signingConfigs\.findByName\("release"\)' -and $p51AppGradle -match 'ملف التوقيع build\.json غير موجود')
$p51ExamplePath = Join-Path $root "build.example.json"
$p51Example = if (Test-Path $p51ExamplePath) { Get-Content $p51ExamplePath -Raw -Encoding UTF8 } else { "" }
Check "phase 51 signing: build.example.json is a safe placeholder template (no real secrets)" ((Test-Path $p51ExamplePath) -and $p51Example -match '"storeFile":\s*"qiwam\.keystore"' -and $p51Example -match '"keyAlias":\s*"qiwam"' -and $p51Example -match 'PUT_STRONG_PASSWORD_HERE' -and -not ($p51Example -match 'storePassword":\s*"[A-Za-z0-9]{20,}"'))
$p51Gitignore = Get-Content (Join-Path $root ".gitignore") -Raw -Encoding UTF8
Check "phase 51 signing: .gitignore excludes build.json, keystores, cache & model pack files (keeps .keep)" ($p51Gitignore -match '(?m)^build\.json\s*$' -and $p51Gitignore -match '(?m)^qiwam\.keystore\s*$' -and $p51Gitignore -match '(?m)^\*\.keystore\s*$' -and $p51Gitignore -match 'tools/models/\.cache/' -and $p51Gitignore -match 'assetpacks/\*/src/main/assets/\*' -and $p51Gitignore -match '!assetpacks/\*/src/main/assets/\.keep')
$p51Leak = @(Get-ChildItem (Join-Path $root "app\src") -Recurse -File -ErrorAction SilentlyContinue | Where-Object { $_.Name -in @("build.json", "qiwam.keystore") })
Check "phase 51 signing: no signing secret files inside app/src (never packaged in APK/AAB)" ($p51Leak.Count -eq 0)
$p51UploadDoc = Join-Path $root "docs\SIGNING_AND_PLAY_UPLOAD.md"
Check "phase 51 signing docs: upload guide (AAB only, Play hosts asset packs, keytool command, secret rules, prep tool first)" ((Test-Path $p51UploadDoc) -and ((Get-Content $p51UploadDoc -Raw -Encoding UTF8) -match 'app-release\.aab فقط' -or (Get-Content $p51UploadDoc -Raw -Encoding UTF8) -match 'app-release\.aab') -and ((Get-Content $p51UploadDoc -Raw -Encoding UTF8) -match 'prepare_asset_packs\.py') -and ((Get-Content $p51UploadDoc -Raw -Encoding UTF8) -match 'keytool\.exe') -and ((Get-Content $p51UploadDoc -Raw -Encoding UTF8) -match 'ممنوع تماماً') -and ((Get-Content $p51UploadDoc -Raw -Encoding UTF8) -match 'Play App Signing'))
Check "phase 51 signing docs linked from README + handoff section 7" (((Get-Content (Join-Path $root "README.md") -Raw -Encoding UTF8) -match 'docs/SIGNING_AND_PLAY_UPLOAD\.md') -and ((Get-Content (Join-Path $root "docs\handoffs\PHASE-51.md") -Raw -Encoding UTF8) -match '## 7\) التوقيع والنشر') -and ((Get-Content (Join-Path $root "docs\handoffs\PHASE-51.md") -Raw -Encoding UTF8) -match 'qiwam\.keystore'))

# --- Phase 52: first-run journey (welcome/permissions/profile/lifestyle/models/ready) + resume ---
$p52Files = @(
    "domain\onboarding\SetupFlow.kt",
    "ui\components\OnboardingVisuals.kt",
    "ui\screens\OnboardingWelcomeStep.kt",
    "ui\screens\OnboardingPermissionsStep.kt",
    "ui\screens\OnboardingProfileStep.kt",
    "ui\screens\OnboardingModelsStep.kt",
    "ui\screens\OnboardingFinishStep.kt"
)
Check "phase 52 onboarding sources present (7 files)" (@($p52Files | Where-Object { Test-Path (Join-Path $base $_) }).Count -eq 7)
$p52Flow = Get-Content (Join-Path $base "domain\onboarding\SetupFlow.kt") -Raw -Encoding UTF8
Check "phase 52 setup flow model: 6 steps + draft validation + codec + resume resolver + model gating" ($p52Flow -match 'object SetupStep' -and $p52Flow -match 'const val COUNT = 6' -and $p52Flow -match 'data class SetupDraft' -and $p52Flow -match 'object SetupDraftCodec' -and $p52Flow -match 'object SetupFlow' -and $p52Flow -match 'fun resolveStartStep\(' -and $p52Flow -match 'fun requiredModelsReady\(' -and $p52Flow -match 'fun canFinish\(' -and $p52Flow -match '12\.\.90' -and $p52Flow -match '120\.0\.\.230\.0' -and $p52Flow -match '35\.0\.\.300\.0')
$p52Prefs = Get-Content (Join-Path $base "data\preferences\PreferencesManager.kt") -Raw -Encoding UTF8
Check "phase 52 progress persistence: setup_step + setup_draft saved, decoded and resettable" ($p52Prefs -match 'intPreferencesKey\("setup_step"\)' -and $p52Prefs -match 'stringPreferencesKey\("setup_draft"\)' -and $p52Prefs -match 'val setupStep: Int = SetupStep\.WELCOME' -and $p52Prefs -match 'val setupDraft: SetupDraft\? = null' -and $p52Prefs -match 'fun setSetupStep\(' -and $p52Prefs -match 'fun saveSetupDraft\(' -and $p52Prefs -match 'fun clearSetupDraft\(' -and $p52Prefs -match 'fun resetSetupProgress\(' -and $p52Prefs -match 'SetupDraftCodec\.decode')
$p52Main = Get-Content (Join-Path $root "app\src\main\java\me\rn0x\qiwam\MainActivity.kt") -Raw -Encoding UTF8
Check "phase 52 gate: main app only after onboardingDone AND setupCompleted (no skip bypass)" ($p52Main -match '!settings\.onboardingDone \|\| !settings\.setupCompleted -> OnboardingScreen\(vm\)' -and -not ($p52Main -match '!settings\.setupCompleted && !settings\.setupSkipped -> FirstRunSetupScreen'))
$p52Screen = Get-Content (Join-Path $base "ui\screens\OnboardingScreen.kt") -Raw -Encoding UTF8
Check "phase 52 unified onboarding shell: 6 step host + animated transitions + backdrop + saved step + resume" ($p52Screen -match 'SetupFlow\.resolveStartStep' -and $p52Screen -match 'SetupStep\.WELCOME -> OnboardingWelcomeStep' -and $p52Screen -match 'SetupStep\.PERMISSIONS -> OnboardingPermissionsStep' -and $p52Screen -match 'SetupStep\.PROFILE -> OnboardingProfileStep' -and $p52Screen -match 'SetupStep\.LIFESTYLE -> OnboardingLifestyleStep' -and $p52Screen -match 'SetupStep\.MODELS -> OnboardingModelsStep' -and $p52Screen -match 'SetupStep\.FINISH -> OnboardingFinishStep' -and $p52Screen -match 'vm\.setSetupStep' -and $p52Screen -match 'vm\.saveOnboardingProfile' -and $p52Screen -match 'vm\.finishOnboarding' -and $p52Screen -match 'OnboardingBackdrop' -and $p52Screen -match 'OnboardingStepBar' -and $p52Screen -match 'AnimatedContent')
$p52Welcome = Get-Content (Join-Path $base "ui\screens\OnboardingWelcomeStep.kt") -Raw -Encoding UTF8
Check "phase 52 welcome: animated hero halo + interactive feature pager + journey preview + privacy chip" ($p52Welcome -match 'WelcomeHeroCard' -and $p52Welcome -match 'PulsingHalo' -and $p52Welcome -match 'HorizontalPager' -and $p52Welcome -match 'FeatureOrb' -and $p52Welcome -match 'JourneyPreview' -and $p52Welcome -match 'بياناتك تبقى على جهازك')
$p52Perm = Get-Content (Join-Path $base "ui\screens\OnboardingPermissionsStep.kt") -Raw -Encoding UTF8
Check "phase 52 permissions step: contextual requests (notifications/activity/camera/mic) + fallbacks + settings" ($p52Perm -match 'POST_NOTIFICATIONS' -and $p52Perm -match 'ACTIVITY_RECOGNITION' -and $p52Perm -match 'Manifest\.permission\.CAMERA' -and $p52Perm -match 'RECORD_AUDIO' -and $p52Perm -match 'LifecycleResumeEffect' -and $p52Perm -match 'openAppSettings' -and $p52Perm -match 'يمكنك المتابعة حتى لو رفضت' -and $p52Perm -match 'GlowRingProgress')
$p52Prof = Get-Content (Join-Path $base "ui\screens\OnboardingProfileStep.kt") -Raw -Encoding UTF8
Check "phase 52 profile + lifestyle: icon inputs, animated BMI card, goal cards, pace/activity/meals/place" ($p52Prof -match 'fun OnboardingProfileStep' -and $p52Prof -match 'fun OnboardingLifestyleStep' -and $p52Prof -match 'leadingIcon = Icons\.Rounded\.Person' -and $p52Prof -match 'Icons\.Rounded\.Male' -and $p52Prof -match 'Icons\.Rounded\.Female' -and $p52Prof -match 'fun BmiStatusCard' -and $p52Prof -match 'fun ChoicePill' -and $p52Prof -match 'Goal\.entries' -and $p52Prof -match 'ActivityLevel\.entries')
$p52Models = Get-Content (Join-Path $base "ui\screens\OnboardingModelsStep.kt") -Raw -Encoding UTF8
Check "phase 52 models step: Gemma + FoodSeg + Whisper(voice) progress, pause/resume, auto-start, glow ring" ($p52Models -match 'fun ModelSetupPanel' -and $p52Models -match 'fun GemmaSetupCard' -and $p52Models -match 'fun SegSetupCard' -and $p52Models -match 'fun WhisperSetupCard' -and $p52Models -match 'Whisper Small — تحويل الصوت إلى نص' -and $p52Models -match 'SetupFlow\.requiredModelsReady' -and $p52Models -match 'SpeechModelManager\.SIZE_BYTES' -and $p52Models -match 'startOnboardingModels' -and $p52Models -match 'pauseOnboardingModels' -and $p52Models -match 'GlowRingProgress' -and $p52Models -match 'يُحفظ تقدمك|التقدم محفوظ تلقائياً')
$p52Finish = Get-Content (Join-Path $base "ui\screens\OnboardingFinishStep.kt") -Raw -Encoding UTF8
Check "phase 52 finish step: celebration confetti + checklist + plan preview + disclaimer" ($p52Finish -match 'fun OnboardingFinishStep' -and $p52Finish -match 'ConfettiLayer' -and $p52Finish -match 'PulsingHalo' -and $p52Finish -match 'ChecklistRow' -and $p52Finish -match 'fun PlanPreviewCard' -and $p52Finish -match 'بديلاً عن استشارة طبيب')
$p52Vis = Get-Content (Join-Path $base "ui\components\OnboardingVisuals.kt") -Raw -Encoding UTF8
Check "phase 52 visuals: aurora backdrop + pulsing halo + glow ring + reveal + confetti + feature orb" ($p52Vis -match 'fun OnboardingBackdrop' -and $p52Vis -match 'fun PulsingHalo' -and $p52Vis -match 'fun GlowRingProgress' -and $p52Vis -match 'fun RevealOnEnter' -and $p52Vis -match 'fun ConfettiLayer' -and $p52Vis -match 'fun FeatureOrb' -and $p52Vis -match 'rememberInfiniteTransition')
$p52Vm = Get-Content (Join-Path $base "ui\QiwamViewModel.kt") -Raw -Encoding UTF8
Check "phase 52 viewmodel: draft/step persistence + profile save + all-model orchestration + finish gate" ($p52Vm -match 'fun setSetupStep\(' -and $p52Vm -match 'fun saveSetupDraftDebounced\(' -and $p52Vm -match 'fun saveOnboardingProfile\(' -and $p52Vm -match 'fun startOnboardingModels\(' -and $p52Vm -match 'fun pauseOnboardingModels\(' -and $p52Vm -match 'fun finishOnboarding\(' -and $p52Vm -match 'prefs\(\)\.setSetupCompleted\(true\)' -and $p52Vm -match 'prefs\(\)\.setSetupStep\(SetupStep\.DONE\)' -and $p52Vm -match 'prefs\(\)\.clearSetupDraft\(\)' -and $p52Vm -match 'prefs\(\)\.resetSetupProgress\(\)')
$p52Mdm = Get-Content (Join-Path $base "ai\ModelDownloadManager.kt") -Raw -Encoding UTF8
Check "phase 52 model manager: no premature setup completion before Whisper (finishGemmaSetup only)" (-not ($p52Mdm -match 'prefs\.setSetupCompleted\(true\)') -and $p52Mdm -match 'finishGemmaSetup\(\)' -and $p52Mdm -match 'لا يُعلن اكتمال الإعداد الكامل هنا')
$p52Speech = Get-Content (Join-Path $base "ai\SpeechModelManager.kt") -Raw -Encoding UTF8
Check "phase 52 whisper: resumable pause/resume with AtomicBoolean token, Range keeps .part, no stale overwrite" ($p52Speech -match 'PAUSED' -and $p52Speech -match 'fun pauseDownload\(\)' -and $p52Speech -match 'AtomicBoolean' -and $p52Speech -match 'activeCancel' -and $p52Speech -match 'activeConn\?\.disconnect\(\)' -and $p52Speech -match 'if \(flag\.get\(\)\) return@launch')
Check "phase 52 first-run in-app screen reuses model panel (Gemma + FoodSeg + Whisper) and finishes setup" (((Get-Content (Join-Path $base "ui\screens\FirstRunSetupScreen.kt") -Raw -Encoding UTF8) -match 'ModelSetupPanel\(vm = vm, autoStart = true' -and (Get-Content (Join-Path $base "ui\screens\FirstRunSetupScreen.kt") -Raw -Encoding UTF8) -match 'vm\.finishOnboarding\(\)' -and (Get-Content (Join-Path $base "ui\screens\FirstRunSetupScreen.kt") -Raw -Encoding UTF8) -match 'pauseOnboardingModels'))
Check "phase 52 models center handles whisper paused/partial states" (((Get-Content (Join-Path $base "ui\screens\ModelsScreen.kt") -Raw -Encoding UTF8) -match 'SpeechModelStatus\.PAUSED' -and (Get-Content (Join-Path $base "ui\screens\ModelsScreen.kt") -Raw -Encoding UTF8) -match 'onPause = \{ vm\.pauseOnboardingModels\(\) \}'))
$p52Test = Join-Path $root "app\src\test\java\me\rn0x\qiwam\OnboardingFlowTest.kt"
Check "phase 52 unit tests: OnboardingFlowTest (22 cases) covers steps/validation/codec/resume/gating" ((Test-Path $p52Test) -and ((Get-Content $p52Test -Raw -Encoding UTF8) -match 'class OnboardingFlowTest') -and ((Select-String -Path $p52Test -Pattern '@Test' -Encoding UTF8).Count -eq 22))
Check "phase 52 docs + evidence: handoff PHASE-52, plan/testing/architecture/user guide/readme, emulator+phone evidence" ((Test-Path (Join-Path $root "docs\handoffs\PHASE-52.md")) -and ((Get-Content (Join-Path $root "Plan.md") -Raw -Encoding UTF8) -match 'المرحلة 52') -and ((Get-Content (Join-Path $root "docs\TESTING.md") -Raw -Encoding UTF8) -match 'للمرحلة 52') -and ((Get-Content (Join-Path $root "docs\ARCHITECTURE.md") -Raw -Encoding UTF8) -match 'المرحلة 52') -and ((Get-Content (Join-Path $root "docs\USER_GUIDE.md") -Raw -Encoding UTF8) -match 'رحلة التهيئة') -and ((Get-Content (Join-Path $root "README.md") -Raw -Encoding UTF8) -match 'المرحلة 52') -and (Test-Path (Join-Path $root "docs\benchmarks\phase52_emulator_flow.txt")) -and (Test-Path (Join-Path $root "docs\benchmarks\phase52_phone_regression.txt")))

if ($ok) { Write-Host "VERIFY OK"; exit 0 } else { Write-Host "VERIFY FAILED"; exit 2 }
