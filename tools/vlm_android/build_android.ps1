# Builds libqiwam_vlm.so (llama.cpp b13435 + libmtmd + QIWAM JNI wrapper) for Android and copies it to jniLibs/.
# Requires: Android NDK 27.x + CMake 3.22 at C:\Android\sdk (or set $env:ANDROID_SDK_ROOT / $env:ANDROID_NDK_HOME).
# The llama.cpp source tree is NOT shipped in the repo: download
#   https://github.com/ggml-org/llama.cpp/archive/refs/tags/b13435.tar.gz
# and pass -LlamaSource <extracted llama.cpp-b13435 directory>.
param(
    [Parameter(Mandatory = $true)][string]$LlamaSource,
    [string]$Abi = "arm64-v8a",
    [string]$Sdk = "C:\Android\sdk",
    [string]$BuildRoot = "$env:TEMP\qiwam_vlm_build",
    # arm64-v8a: generic build (armv8-a, for older phones) + dotprod/fp16 build (modern phones, ~2.4x faster prefill)
    [string]$ArmArch = "",
    [string]$OutputName = "qiwam_vlm"
)
$ErrorActionPreference = "Stop"
$ndk = Get-ChildItem "$Sdk\ndk" | Sort-Object Name -Descending | Select-Object -First 1
$cmake = Get-ChildItem "$Sdk\cmake" | Sort-Object Name -Descending | Select-Object -First 1
$cmakeExe = Join-Path $cmake.FullName "bin\cmake.exe"
$toolchain = Join-Path $ndk.FullName "build\cmake\android.toolchain.cmake"
$src = $PSScriptRoot
$build = Join-Path $BuildRoot "build_$($Abi.Replace('-', '_'))"
New-Item -ItemType Directory -Force -Path $build | Out-Null
$env:ANDROID_NDK_HOME = $ndk.FullName
$extraArgs = @("-DLLAMA_DIR=$LlamaSource", "-DQIWAM_OUTPUT_NAME=$OutputName")
if ($ArmArch -ne "") { $extraArgs += "-DGGML_CPU_ARM_ARCH=$ArmArch" }
& $cmakeExe -G Ninja -S $src -B $build "-DCMAKE_TOOLCHAIN_FILE=$toolchain" "-DANDROID_ABI=$Abi" -DANDROID_PLATFORM=android-26 -DCMAKE_BUILD_TYPE=Release @extraArgs
if ($LASTEXITCODE -ne 0) { throw "cmake configure failed" }
& $cmakeExe --build $build --target qiwam_vlm -j 8
if ($LASTEXITCODE -ne 0) { throw "cmake build failed" }
$so = Join-Path $build "lib$OutputName.so"
$strip = Get-ChildItem (Join-Path $ndk.FullName "toolchains\llvm\prebuilt") -Recurse -Filter "llvm-strip.exe" | Select-Object -First 1
& $strip.FullName --strip-unneeded $so
$root = Split-Path -Parent (Split-Path -Parent $src)
$dest = Join-Path $root "app\src\main\jniLibs\$Abi"
New-Item -ItemType Directory -Force -Path $dest | Out-Null
Copy-Item $so (Join-Path $dest "lib$OutputName.so") -Force
Write-Host "Built and installed:" (Join-Path $dest "lib$OutputName.so") ((Get-Item (Join-Path $dest "lib$OutputName.so")).Length) "bytes"
