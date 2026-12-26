# Persistent Android Virtual Testing Environment Report

This report evaluates establishing a persistent, snapshot-capable Android virtual testing environment on this host without depending on a physical Android phone. No BIOS settings, Windows features, partitions, or boot configurations were modified during this investigation.

## 1. Environment Capability Report

All values below were measured directly on the host on 2026-12-26:

| Component | Observed Value | Assessment |
|---|---|---|
| **CPU** | `Intel(R) Core(TM) i5-4590S CPU @ 3.00GHz` (4 cores) | Capable of hardware virtualization |
| **VT-x / Firmware** | `VirtualizationFirmwareEnabled = True` | Enabled in BIOS/UEFI |
| **SLAT / EPT** | `SecondLevelAddressTranslationExtensions = True`, `VMMonitorModeExtensions = True` | Supported |
| **RAM** | `6.96 GB` total (`~1.38 GB` free during Gradle/IDE load; `7131 MiB` reported by emulator) | Tight for 4 GB AVD + Gradle daemon + Android Studio simultaneously; 2 GB AVD RAM is recommended |
| **GPU** | `Intel(R) HD Graphics 4600` | Older integrated GPU; emulator selected `swiftshader` (`ForceSwiftshader`) |
| **OS** | `Microsoft Windows 11 Pro` (`10.0.26200`) | Supports WHPX and AEHD |
| **Windows Hypervisor** | `HypervisorPresent = False`; `Microsoft-Hyper-V-All = Disabled`; `HypervisorPlatform = Disabled`; `VirtualMachinePlatform = Disabled` | No Windows hypervisor active |
| **Android Emulator Accel** | `emulator.exe -accel-check` → `accel: 6` (*Android Emulator hypervisor driver is not installed*) | Hardware acceleration unavailable |
| **Existing SDK / AVD** | Emulator `37.3.10.0`, `system-images\android-37.0\google_apis_playstore\x86_64`, AVD `Medium_Phone_API_37.0` | Already installed in `H:\Android\sdk` |

### Software Rendering / TCG Evaluation

- Booting `Medium_Phone_API_37.0` with `-accel off -gpu swiftshader_indirect` is blocked by default (`Software CPU emulation (-accel off) is not supported`).
- Forcing QEMU TCG (`ANDROID_I_WANT_MY_TCG=yes`) launched `qemu-system-x86_64-headless`, but after ~9 minutes the device remained stuck at `emulator-5554 offline` with minimal CPU progress (`0.52s` CPU time).
- **Conclusion:** Software CPU emulation (TCG) of an x86_64 API 37 Google Play system image is not viable on this host. Hardware acceleration (AEHD or WHPX) is required.

## 2. Recommended Virtualization Approach

### Option Comparison

| Option | Snapshot Support | Hardware Accel Needed | Footprint on 7 GB RAM Host | Verdict |
|---|---|---|---|---|
| **Android Studio Emulator + AEHD** | Built-in QuickBoot & named snapshots (`-snapshot`) | AEHD (`aehd.sys`) — works because Hyper-V is disabled | Lowest overhead; uses existing `H:\Android\sdk` | **Recommended** |
| **Android Studio Emulator + WHPX** | Built-in QuickBoot & named snapshots | Windows Hypervisor Platform (`HypervisorPlatform`) | Slightly higher overhead than AEHD; requires reboot to enable Windows feature | Viable alternative if Hyper-V/WSL2 is also needed |
| **Genymotion Desktop (VirtualBox)** | VirtualBox snapshots (paid/licensed for full automation) | VirtualBox VT-x (conflicts if Hyper-V enabled) | Heavy (VirtualBox + separate Android images + separate ADB setup) | Not recommended (duplicates SDK, licensing limits, extra RAM) |
| **Software TCG / ARM64 Emulation** | Slow | None | Extremely slow / stalls on API 37 | Not viable |

**Recommendation:** Use the **existing Android Studio Emulator** (`H:\Android\sdk\emulator\emulator.exe`) with **Android Emulator Hypervisor Driver (AEHD)** and a **2 GB RAM, AOSP/Google APIs (non-Play Store) or existing API 37 AVD** using `-gpu swiftshader_indirect` (or `host` if Intel HD 4600 drivers behave cleanly) and named snapshots (`clean-baseline`) for fast, reproducible resets.

## 3. Installation and Configuration Plan (Requires User/Admin Approval)

Because installing kernel drivers or enabling Windows optional features requires Administrator elevation, **no changes were made**. To enable the recommended setup:

1. **Install AEHD (preferred when Hyper-V is not needed):**
   - In Android Studio: **Settings → Languages & Frameworks → Android SDK → SDK Tools → Android Emulator hypervisor driver (installer)** → Apply (prompts for UAC Admin elevation).
   - Verify with:
     ```powershell
     H:\Android\sdk\emulator\emulator.exe -accel-check
     ```
     Expected: `AEHD (version ...) is installed and usable.`
   - *(Alternative if you use WSL2/Docker/Hyper-V)*: Enable `HypervisorPlatform` via Elevated PowerShell (`Enable-WindowsOptionalFeature -Online -FeatureName HypervisorPlatform`) and reboot.
2. **Tune AVD for 7 GB host RAM:**
   - Keep AVD RAM at `2048 MB` (instead of `4096 MB`) so Gradle + emulator fit in 7 GB without swapping.
   - Disable animations in the guest for reliable Compose/Espresso tests:
     ```powershell
     adb shell settings put global window_animation_scale 0
     adb shell settings put global transition_animation_scale 0
     adb shell settings put global animator_duration_scale 0
     ```
3. **Create a reproducible snapshot:**
   - Cold-boot once, wait for `sys.boot_completed=1`, configure English/dark-mode/animation scales, and save a named snapshot (`clean-baseline`).

## 4. Automated APK Installation and Test Execution Workflow

Once AEHD or WHPX is active, the following reproducible workflow runs end-to-end without a physical phone:

```powershell
$env:JAVA_HOME = 'H:\Android\Android Studio\jbr'
$env:ANDROID_HOME = 'H:\Android\sdk'

# 1. Start emulator headlessly from clean snapshot
Start-Process -FilePath "$env:ANDROID_HOME\emulator\emulator.exe" -ArgumentList @(
    '-avd', 'Medium_Phone_API_37.0',
    '-no-window', '-no-audio', '-no-boot-anim',
    '-snapshot', 'clean-baseline', '-no-snapshot-save',
    '-gpu', 'swiftshader_indirect'
)

# 2. Wait for full Android boot
adb wait-for-device
while ((adb shell getprop sys.boot_completed).Trim() -ne '1') { Start-Sleep -Seconds 2 }

# 3. Run instrumentation suite
.\gradlew.bat :app:connectedDebugAndroidTest --console=plain

# 4. Install debug APK and launch
.\scripts\install-debug.ps1 -Fresh
```

## 5. Known Limitations Compared with Physical-Device Testing

- **OEM skins & permissions behavior:** Stock AOSP/Google APIs images do not reproduce Xiaomi HyperOS/MIUI behaviors (e.g., `AdbInstallActivity` USB-install prompts, aggressive background kill policies, or vendor-specific keyboard Telex IME behavior).
- **Performance & timing:** On a 4-core i5-4590S with 7 GB RAM and SwiftShader GPU rendering, Compose animations and Room cold starts run slower than on physical hardware; `waitUntil` timeouts and cold-start metrics are not representative of real-device latency.
- **Widget & launcher differences:** Stock Pixel Launcher widget resizing/pinning behavior may differ from third-party OEM launchers.
- **API level coverage:** A single API 37 AVD does not verify `minSdk 26`–`36` behavior without creating additional AVD system images (each requiring ~2–4 GB disk space).
