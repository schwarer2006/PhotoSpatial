# Changelog

All notable changes to **PhotoSpatial for Android** are documented in this file.

## [0.0.3] - 2026-12-16
### Added
- **Work Package A – Functional Stitching (`PS-CR-001`)**:
  - Integrated OpenCV `4.9.0` (`org.opencv:opencv:4.9.0` + `OpenCVInitializer`).
  - Implemented read-only 8-tag EXIF orientation normalization (`ExifNormalizedMatLoader`), CLAHE + ORB feature extraction, Hamming-distance KNN matching, Lowe ratio test, RANSAC homography estimation, and geometric validation (`OpenCVFeatureMatcher`).
  - Implemented central reference selection, spanning-tree homography composition, and bounded output canvas estimation (`HomographyGraphSolver`).
  - Implemented perspective warping, validity masks, distance-transform feather blending, transparent unphotographed areas (`alpha = 0` RGBA PNG), dark Carbon `#121212` JPEG preview, and diagnostic JSON output (`PanoramaStitchingEngine`).
  - Added `ProcessingScreen`/`ProcessingViewModel` (real stage progress, quality profiles, pairwise diagnostics) and `PanoramaViewerScreen`/`PanoramaViewerViewModel` (zoom, pan, double-tap, fit/reset, fullscreen, boundary wireframe overlays, original photo inspector).
  - Updated capture finish navigation to route into `ProcessingScreen` and enhanced `ProjectDetailScreen` with `Create Panorama`, `Open Panorama`, `Recalculate Panorama`, `Add More Photos`, and registration summary diagnostics.
- **Database Migration & Stability Fixes**:
  - Upgraded `PhotoSpatialDatabase` to schema `v3` with non-destructive `MIGRATION_2_3` adding all 13 stitching, spatial-graph, and hotspot tables plus `sha256`, `exif_tag_orientation`, `focal_length_mm`, and `sensor_timestamp_ns` on `image_assets`.
  - Fixed `duplicateProject` to copy original files/records and added `reconcileAndVerifyOriginals` for orphan recovery and tamper detection.
  - Added display-rotation coordinate remapping and nanosecond `event.timestamp` capture in `SpatialSensorTracker`.

## [0.0.2] - 2026-12-15
### Added
- **CameraX Spatial Capture (`SpatialCameraView`, `SpatialCaptureScreen`, `SpatialCaptureViewModel`)**: Live `PreviewView` + `ImageCapture` pipeline, touch-to-focus metering, front/back lens switching, flash mode cycling, previous-frame Ghost Image overlay with adjustable opacity, Photosynth-inspired spatial alignment frame, and runtime `CAMERA` permission handling.
- **IMU Sensor Registration Aid (`SpatialSensorTracker`)**: Live `TYPE_ROTATION_VECTOR` / `TYPE_GAME_ROTATION_VECTOR` quaternion and Yaw/Pitch/Roll orientation tracking stored per captured frame.
- **Original Photo Storage & Room v2 (`ImageAssetEntity`, `MIGRATION_1_2`)**: Full-resolution uncropped JPEGs saved locally under `originals/` with EXIF orientation, dimensions, undo/delete support, captured photo strip in `ProjectDetailScreen`, and updated SHA-256 `manifest.json` checksums.

## [0.0.1] - 2026-12-15
### Added
- **Brand Identity (`PS-BRAND-001`)**: Asymmetric 7-plane perspective aperture brand mark, 15 SVG/PNG/VectorDrawable brand assets, adaptive launcher icons, monochrome themed icon, mipmaps, and Android 12+ splash screen.
- **Foundation Architecture (`PS-ARC-001`)**: Offline-first MVVM + Repository architecture with `AppContainer`, `AppLogger`, and `ErrorCode` taxonomy.
- **Local Persistence (`PS-DAT-001`)**: Room database (`PhotoSpatialDatabase` v1 with `projects`, `capture_sessions`, `audit_events`), `ProjectStorageManager` with portable project directory scaffold and SHA-256 `manifest.json` integrity verification, and `DataStoreSettingsRepository`.
- **UI & Localization**: Jetpack Compose Material 3 Carbon Dark & Light themes with bundled `Outfit`, `Plus Jakarta Sans`, and `JetBrains Mono` fonts; English and German (`values-de`) string resources; `Home`, `Library`, `New Project`, `Project Properties`, and `Settings` screens.
- **Verification**: Robolectric unit, persistence, path-traversal security, and Compose UI navigation tests.
