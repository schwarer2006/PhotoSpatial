# PhotoSpatial for Android (`v0.0.3`)

**Capture. Connect. Explore.**

Native, offline-first Android application built with Kotlin, Jetpack Compose (Material 3), CameraX, OpenCV, Room, and DataStore for capturing freeform spatial photographs and stitching irregular multi-orientation panoramas directly on device.

> PhotoSpatial is an independent native Android project inspired by freeform spatial photography workflows. It contains no proprietary Microsoft code or branding and requires no cloud backend or account.

---

## Implemented Scope (`v0.0.3 – Work Package A: Functional Stitching`)

- **Brand Identity & Launcher Integration (`PS-BRAND-001`)**: Custom geometric 7-plane aperture mark across SVG masters, 512px Play Store PNG, 2048px transparent master PNG, Android Adaptive Icons (including Android 13+ monochrome themed icon), mipmaps, and Android 12+ Splash Screen.
- **CameraX Spatial Capture (`SpatialCameraView`, `SpatialCaptureScreen`)**: Live `PreviewView` + `ImageCapture`, touch-to-focus metering, front/back lens switching, flash mode cycling, adjustable previous-frame Ghost Image overlay, and display-rotation-remapped IMU quaternion + nanosecond timestamp tracking (`SpatialSensorTracker`).
- **On-Device OpenCV Stitching Pipeline (`com.example.core.vision`)**:
  - OpenCV `4.9.0` native runtime (`OpenCVInitializer`).
  - Read-only 8-tag EXIF orientation normalization (`ExifNormalizedMatLoader`) keeping originals in `originals/` byte-for-byte intact (SHA-256 verified).
  - CLAHE contrast enhancement + ORB feature extraction, Hamming-distance KNN (`k = 2`) matching, Lowe ratio test (`0.75`), RANSAC homography estimation, and strict geometric validation (`OpenCVFeatureMatcher`).
  - Central reference image selection, max-confidence spanning-tree homography composition, and memory-bounded canvas estimation (`HomographyGraphSolver`).
  - Perspective warping, distance-transform feather blending, transparent (`alpha = 0`) unphotographed regions, lossless RGBA PNG output + `#121212` preview JPEG, and JSON/SQLite registration diagnostics (`PanoramaStitchingEngine`).
- **Interactive Panorama Processing & Viewer (`ProcessingScreen`, `PanoramaViewerScreen`)**: Real stage-by-stage progress, quality profiles (`Economy` / `Balanced` / `High`), pairwise diagnostics, pinch-to-zoom, pan, double-tap zoom, fit/reset, fullscreen mode, checkerboard transparency backing, wireframe frame boundary overlays, and original photo inspector.
- **Offline Persistence & Integrity (`PhotoSpatialDatabase` v3)**: Non-destructive Room migrations (`1 -> 2 -> 3`) covering projects, sessions, originals, registrations, transformations, stitching results, panoramas, and forward-compatible schema tables for Work Packages B–D (`spatial_nodes`, `camera_poses`, `navigation_edges`, `hotspots`, `hotspot_contents`, `hotspot_anchors`, `media_assets`), project duplication with originals copy, and orphan/checksum reconciliation.

Multi-standpoint Spatial Image Graph capture/walk (Work Package B) and Multimedia Hotspots (Work Package C) are scheduled for subsequent work packages upon Work Package A domain acceptance.

---

## Build, Lint & Test Instructions

1. Open the repository in **Android Studio** (or use the included Gradle wrapper with JDK 17+).
2. Build the debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```
   Output APK path: `app/build/outputs/apk/debug/app-debug.apk`
3. Run all local JVM unit, OpenCV stitching, persistence/migration, and Robolectric Compose UI tests:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
4. Run Android Lint:
   ```bash
   ./gradlew :app:lintDebug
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
- `documentation/acceptance/PS-ACC-002-v0.0.3-WP-A.md` – v0.0.3 Work Package A Acceptance & Test Report

