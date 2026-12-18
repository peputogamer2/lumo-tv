# Compila tests + APK debug usando el toolchain local del repo.
$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root
$jdk = Get-ChildItem ".tools\jdk" -Directory -ErrorAction SilentlyContinue | Select-Object -First 1
if ($jdk) { $env:JAVA_HOME = $jdk.FullName }
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA "Android\Sdk" }
& ".\gradlew.bat" :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host ""
Write-Host "APK listo: app\build\outputs\apk\debug\app-debug.apk" -ForegroundColor Green