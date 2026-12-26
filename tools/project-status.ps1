# Prints a compact status report for the QIWAM project (files, tests, APK, models, docs).
$ErrorActionPreference = "SilentlyContinue"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
Write-Host "== QIWAM project status =="
$kt = (Get-ChildItem app\src\main\java -Recurse -Filter *.kt).Count
$ktLines = (Get-ChildItem app\src\main\java -Recurse -Filter *.kt | Get-Content | Measure-Object -Line).Lines
$testFiles = (Get-ChildItem app\src\test\java -Recurse -Filter *.kt).Count
Write-Host "Kotlin main files: $kt ($ktLines lines) | test files: $testFiles"
$results = Get-ChildItem app\build\test-results\testDebugUnitTest\*.xml
if ($results) {
    $total = 0; $fail = 0
    foreach ($r in $results) {
        [xml]$x = Get-Content $r.FullName -Encoding UTF8
        $total += [int]$x.testsuite.tests
        $fail += [int]$x.testsuite.failures + [int]$x.testsuite.errors
    }
    Write-Host "Unit tests: $total total, $fail failed"
}
$apk = "app\build\outputs\apk\debug\app-debug.apk"
if (Test-Path $apk) {
    $f = Get-Item $apk
    Write-Host ("APK: {0:N1} MB ({1})" -f ($f.Length / 1MB), $f.LastWriteTime)
} else { Write-Host "APK: not built yet" }
$screens = (Get-ChildItem docs\screens -Filter *.png -ErrorAction SilentlyContinue).Count
Write-Host "Screenshots: $screens"
foreach ($d in @("app\src\main\assets\data\nutrition\nutrition_db.json","app\src\main\assets\data\exercises.json","app\src\main\assets\data\workout_plans.json","app\src\main\assets\data\products.json","app\src\main\assets\data\nutrition_kb.json")) {
    if (Test-Path $d) {
        $json = Get-Content $d -Raw -Encoding UTF8 | ConvertFrom-Json
        $count = if ($json.foods) { $json.foods.Count } elseif ($json.exercises) { $json.exercises.Count } elseif ($json.plans) { $json.plans.Count } elseif ($json.products) { $json.products.Count } else { $json.entries.Count }
        Write-Host ("  {0}: {1}" -f $d, $count)
    }
}
if (Test-Path "app\src\main\assets\models\food_convnext_int8.onnx") {
    $h = (Get-FileHash "app\src\main\assets\models\food_convnext_int8.onnx" -Algorithm SHA256).Hash
    Write-Host "Bundled ONNX model: 34.3 MB | SHA256 $($h.Substring(0,16))..."
}
