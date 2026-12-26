[CmdletBinding()]
param(
    [string]$ApkPath = "",
    [switch]$Fresh
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($ApkPath)) {
    $ApkPath = Join-Path $repoRoot "dist\expense-tracker-1.0.0-debug.apk"
}
if (-not (Test-Path -LiteralPath $ApkPath)) {
    throw "APK not found: $ApkPath. Build it first with .\gradlew.bat :app:assembleDebug"
}
$resolvedApk = (Resolve-Path -LiteralPath $ApkPath).Path

function Resolve-Adb {
    $candidates = @()
    if ($env:ANDROID_HOME) { $candidates += Join-Path $env:ANDROID_HOME "platform-tools\adb.exe" }
    if ($env:ANDROID_SDK_ROOT) { $candidates += Join-Path $env:ANDROID_SDK_ROOT "platform-tools\adb.exe" }

    $localProperties = Join-Path $repoRoot "local.properties"
    if (Test-Path -LiteralPath $localProperties) {
        $sdkLine = Get-Content -LiteralPath $localProperties |
            Where-Object { $_ -match '^sdk\.dir=' } |
            Select-Object -First 1
        if ($sdkLine) {
            $sdkDir = $sdkLine.Substring("sdk.dir=".Length).Trim().Replace('\:', ':').Replace('\\', '\')
            $candidates += Join-Path $sdkDir "platform-tools\adb.exe"
        }
    }

    $adbCommand = Get-Command adb -ErrorAction SilentlyContinue
    if ($adbCommand) { $candidates += $adbCommand.Source }

    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path -LiteralPath $candidate)) { return $candidate }
    }
    throw "adb.exe was not found. Set ANDROID_HOME or add platform-tools to PATH."
}

$adb = Resolve-Adb
$devices = & $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match "`tdevice$" }
if (-not $devices) {
    Write-Host "No authorized Android device is connected." -ForegroundColor Yellow
    Write-Host "Connect a device over USB, enable USB debugging, accept the RSA prompt, then run 'adb devices'."
    & $adb devices
    exit 1
}

if ($Fresh) {
    Write-Host "Removing any existing installation (fresh-install test)..."
    & $adb uninstall com.example.expensetracker | Out-Null
}

Write-Host "Installing $resolvedApk ..."
& $adb install -r $resolvedApk
if ($LASTEXITCODE -ne 0) { throw "adb install failed with exit code $LASTEXITCODE" }

Write-Host "Launching Expense Tracker..."
& $adb shell am start -n com.example.expensetracker/.MainActivity
if ($LASTEXITCODE -ne 0) { throw "Could not launch the app (exit code $LASTEXITCODE)" }

Write-Host "Installed and launched. Follow docs/MANUAL_TESTING.md for the manual checklist." -ForegroundColor Green
