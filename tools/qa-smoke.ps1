# QIWAM smoke check: captures a screenshot + UI hierarchy and checks logcat for crashes.
param(
    [string]$Adb = "C:\Android\sdk\platform-tools\adb.exe",
    [string]$Name = "smoke"
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$screens = Join-Path $root "docs\screens"
New-Item -ItemType Directory -Force -Path $screens | Out-Null
$devices = & $Adb devices
if ($devices -notmatch "emulator-\d+\s+device") { throw "No emulator/device connected." }
& $Adb shell am start -n me.rn0x.qiwam/.MainActivity | Out-Null
Start-Sleep -Seconds 4
$png = Join-Path $screens "$Name.png"
$proc = Start-Process -FilePath $Adb -ArgumentList "exec-out","screencap","-p" -RedirectStandardOutput $png -NoNewWindow -PassThru -Wait
& $Adb shell uiautomator dump /sdcard/ui.xml | Out-Null
& $Adb shell cat /sdcard/ui.xml | Out-File -Encoding utf8 (Join-Path $root "docs\ui_$Name.xml")
$fatal = & $Adb logcat -d -t 500 | Select-String -Pattern "FATAL EXCEPTION"
$xml = [xml](Get-Content (Join-Path $root "docs\ui_$Name.xml") -Encoding UTF8)
$texts = @($xml.SelectNodes('//node[@text!=""]') | ForEach-Object { $_.text })
Write-Host "Screenshot: $png"
Write-Host "Visible text nodes: $($texts.Count)"
$texts | Select-Object -First 8 | ForEach-Object { Write-Host " - $_" }
if ($fatal) { Write-Host "FATAL EXCEPTION detected in logcat!" -ForegroundColor Red; exit 1 } else { Write-Host "Logcat: clean (no FATAL)." -ForegroundColor Green }
