# QIWAM build helper: runs unit tests, builds debug APK, prints artifact info.
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
& .\gradlew.bat testDebugUnitTest assembleDebug --console=plain
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$apk = Join-Path $root "app\build\outputs\apk\debug\app-debug.apk"
if (Test-Path $apk) {
    $f = Get-Item $apk
    Write-Host ("APK: {0} ({1:N1} MB)" -f $f.FullName, ($f.Length / 1MB))
}
