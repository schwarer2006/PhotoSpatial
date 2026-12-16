# PhotoSpatial for Android (`v0.0.1`)

**Capture. Connect. Explore.**

Native, offline-first Android application built with Kotlin, Jetpack Compose (Material 3), Room, and DataStore for creating and managing freeform spatial photography workspaces.

> PhotoSpatial is an independent native Android project inspired conceptually by freeform spatial photography workflows. It contains no proprietary Microsoft code or branding and requires no cloud backend or account.

---

## Implemented Scope (`v0.0.1 – Android Foundation`)

- **Brand Identity & Launcher Integration (`PS-BRAND-001`)**: Custom geometric 7-plane aperture mark across SVG masters, 512px Play Store PNG, 2048px transparent master PNG, Android Adaptive Icons (including Android 13+ monochrome themed icon), mipmaps, and Android 12+ Splash Screen.
- **Navigation & Screens**: `Home`, `New Project`, `Library` (search, filter, sort), `Project Properties` (reopen, inspect SHA-256 manifest integrity, edit, duplicate, archive, delete), and `Settings` (Dark/Light/System theme, EN/DE localization, quality profile, license defaults, local log viewer).
- **Offline-First Local Persistence**: Room SQLite (`photospatial.db`) + portable project directory structure (`files/projects/<uuid>/manifest.json` + SHA-256 checksums) + Jetpack DataStore Preferences.

CameraX capture, IMU sensor tracking, OpenCV registration, and the Spatial Viewer are intentionally **Not Implemented** in `v0.0.1` and scheduled for `v0.0.2+`.

---

## Build Instructions

1. Open the repository in **Android Studio** (or use the included Gradle wrapper with JDK 17+).
2. Build the debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```
3. Output APK path:
   `app/build/outputs/apk/debug/app-debug.apk`

## Test Instructions

Run all local JVM unit and Robolectric Compose UI tests (no emulator required):

```bash
./gradlew :app:testDebugUnitTest
```

## Physical Android Device Installation

1. Enable **Developer options** and **USB debugging** on your Android device (Android 7.0 / API 24 or higher).
2. Connect via USB and verify device visibility:
   ```bash
   adb devices
   ```
3. Install and launch the debug build:
   ```bash
   ./gradlew :app:installDebug
   ```
   Or install the APK directly:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

## Documentation Index

- `documentation/design/PS-BRAND-001.md` – Corporate Design, Palette, Typography, and 15 Brand Assets
- `documentation/reference/PS-REF-001.md` – Original Reference Analysis & Feature Boundary
- `documentation/architecture/PS-ARC-001.md` – Target Architecture, Stack, ADRs, Risk Register, Backlog
- `documentation/database/PS-DAT-001.md` – Room Schema & Portable Project Directory Layout
- `documentation/acceptance/PS-ACC-001-v0.0.1.md` – v0.0.1 Acceptance & Status Report
