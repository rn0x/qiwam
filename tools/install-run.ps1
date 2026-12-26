# QIWAM install & launch on the connected emulator/device, then check for fatal errors.
param([string]$Adb = "C:\Android\sdk\platform-tools\adb.exe")
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$apk = Join-Path $root "app\build\outputs\apk\debug\app-debug.apk"
if (-not (Test-Path $apk)) { throw "APK not found. Run tools/build.ps1 first." }
& $Adb install -r $apk
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $Adb logcat -c
& $Adb shell am force-stop me.rn0x.qiwam
& $Adb shell am start -n me.rn0x.qiwam/.MainActivity
Start-Sleep -Seconds 6
& $Adb shell uiautomator dump /sdcard/ui.xml | Out-Null
$fatal = & $Adb logcat -d -t 400 | Select-String -Pattern "FATAL EXCEPTION"
if ($fatal) { Write-Host "FATAL detected:" -ForegroundColor Red; $fatal | ForEach-Object { Write-Host $_ } } else { Write-Host "No FATAL EXCEPTION detected." -ForegroundColor Green }
