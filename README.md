# Antidoomscrolling

An offline-first Android app for curbing doomscrolling with a shared daily app pool, per-domain browser tracking, and tamper protection against impulsive bypassing.

* **Package ID:** `app.antidoomscrolling`
* **Current Version:** `0.1.0`
* **Platform:** Android 13+ (`minSdk 33`, `targetSdk 36`, `compileSdk 36`)
* **Network Access:** None by design (no `INTERNET` permission in the manifest)

## Features

* **Shared Daily App Pool** — selected apps (social media, short-form video, browsers, etc.) share a single daily minute limit.
* **Per-App & Per-Site Breakdown** — separate usage tracking for apps and target browser domains with visual progress indicators.
* **6 Supported Browsers** (`adapters/platform-system/src/main/assets/browsers.json`): Chrome, Firefox, Microsoft Edge, Brave, Opera, and Samsung Internet.
* **Asymmetric Limit Rules** — lowering the daily limit takes effect immediately; increasing it requires an open Access Window.
* **Blocking & Anti-Tamper Protection** — once onboarding is completed, the accessibility guard blocks exhausted apps/domains and prevents disabling protection settings without permission.
* **Two Offline Unlock Flows (15-min Access Window):**
  * **Timer + Biometrics** — 10-minute wait → 5-minute confirmation window → 15-minute Access Window.
  * **Partner QR Exchange** — bind a partner key, generate a QR unlock request (5-minute TTL), sign with biometrics on the partner's device, and verify offline.
* **Event Journal** — localized audit log (`EN` / `UK`) with human-readable app labels and event descriptions.
* **In-App Localization** — English and Ukrainian via Android 13+ per-app locale APIs.

## Architecture & Modules

Multi-module Kotlin / Gradle project built with Jetpack Compose and Room (`v4`, migrations `1→2→3→4`):

| Module | Responsibility |
| --- | --- |
| `:app` | Entry point (`App`, `AppContainer`), DI, build config, and ProGuard/R8 rules |
| `:application` | Rules engine (`ProtectionEngine`), `BlockPolicy`, and ports |
| `:core-common` | Shared types, `AuditEvent`, `BlockReason`, time primitives (`UptimeMs`, `WallMs`) |
| `:core-time` | Trusted clock (`TrustedClockState`) and day boundary (`DayBoundary`) |
| `:core-pool` | Shared time pool, package and domain classification (`DomainClassifier`) |
| `:core-guard` | Protection state and environment integrity checks |
| `:core-unlock` | Unlock timer, QR request lifecycle, and `AccessWindow` logic |
| `:core-crypto` | Message codec (`DsBind`, `DsReq`, `DsAck`), signature and nonce validation |
| `:data` | Room database (`AppDatabase`), event log, state and partner crypto storage |
| `:platform-system` | Android adapters: usage stats, app catalog, browser profiles |
| `:platform-crypto` | Android Keystore key generation, signing, and verification |
| `:service-accessibility` | `GuardAccessibilityService`, `BrowserContentReader`, `SettingsInterceptor`, `BlockOverlay` |
| `:service-watchdog` | Background `WatchdogService`, `AppDeviceAdminReceiver`, `PackageAddedReceiver`, notifications |
| `:ui` | Compose screens (`Dashboard`, `Unlock`, `Journal`, `Settings`), navigation, `EN`/`UK` strings |
| `:architecture-tests` | Automated architectural boundary checks between modules |

## Required Permissions

1. **Usage Access** (`USAGE_STATS`) — tracks screen time across apps.
2. **Accessibility Service** (`AccessibilityService`) — enforces app/domain blocks and protects settings from tampering.
3. **Display Over Other Apps** (`SYSTEM_ALERT_WINDOW`) — renders the blocking overlay.
4. **Device Admin** (`DeviceAdminReceiver`) — prevents impulsive uninstallation and activates protection.
5. **Unrestricted Battery Usage** (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) — keeps the protection service running in the background.

> **Note:** Blocking activates **only after** all 5 permissions are granted and you tap **Complete setup** (transitioning phase from `ONBOARDING` to `ACTIVE`).

## Build & Tests

### Requirements

* JDK **21**
* Android SDK with **API 36** and `build-tools` **36.0.0**

### Commands (Windows PowerShell)

```powershell
$env:JAVA_HOME = '<PATH_TO_JDK_21>'
$env:ANDROID_HOME = '<PATH_TO_ANDROID_SDK>'

# Run pool & architecture tests
.\gradlew.bat :core-pool:test :architecture-tests:test --no-watch-fs --console=plain

# Debug APK
.\gradlew.bat :app:assembleDebug --no-watch-fs --console=plain

# Unsigned Release APK
.\gradlew.bat :app:assembleRelease --no-watch-fs --console=plain
```

### Signing the Release APK

```powershell
$bt = Join-Path $env:ANDROID_HOME 'build-tools\36.0.0'
$rel = 'app\build\outputs\apk\release'
$unsigned = Join-Path $rel 'app-release-unsigned.apk'
$aligned  = Join-Path $rel 'app-release-aligned.apk'
$signed   = Join-Path $rel 'antidoomscrolling-0.1.0-release-signed.apk'

& "$bt\zipalign.exe" -f -P 16 4 $unsigned $aligned
& "$bt\apksigner.bat" sign `
    --ks '<PATH_TO_KEYSTORE.jks>' `
    --ks-key-alias 'antidoomscrolling' `
    --out $signed $aligned
& "$bt\apksigner.bat" verify $signed
```

> **Security:** Keep `.jks` / `.keystore` files and password files outside the repository.

## Installation & Troubleshooting (Android 13–16)

* **Which APK to install:** Install only the **signed** APK (`antidoomscrolling-0.1.0-release-signed.apk`). If `app-debug.apk` was installed previously, uninstall it first.
* **Restricted settings:** For sideloaded APKs, Android blocks *Usage Access* and *Accessibility* by default. Enable them via **Settings → Apps → Antidoomscrolling → `⋮` → Allow restricted settings**.
* **Floating accessibility button:** Inside Accessibility settings, enable only the **main toggle** (*Use Antidoomscrolling*), not the shortcut toggle below it.
* **Greyed-out battery toggle (Nothing OS / Android 14–16):** Enabling Device Admin first may lock the battery toggle in App Info. Use the **Open settings** button inside Antidoomscrolling (it invokes the direct `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` dialog).
* **How to uninstall:**
  1. **Standard:** Open an **Access Window** from the Unlock tab (timer or partner QR), then go to **Settings → Security → Device admin apps**, disable Antidoomscrolling, and uninstall it.
  2. **Emergency (Safe Mode):** Hold the power menu's **Power off** button → reboot into **Safe Mode** → disable Antidoomscrolling in **Device admin apps** → uninstall → reboot normally.

## Status

MVP ready for manual testing on physical devices (verified on Android 16 emulator and tested on Nothing Phone (3a) Pro).

## License

Licensed under the **[PolyForm Noncommercial License 1.0.0](LICENSE)** (`Copyright (c) 2026 00AyanamiRei`).

* **Permitted:** Install, use, study, and modify the software for free for noncommercial purposes.
* **Not permitted:** Selling or commercial use without a separate license from the author.
* **No warranty:** Provided "as is" without warranties or liability — install and use at your own risk.
