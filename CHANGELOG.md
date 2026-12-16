# Changelog

All notable changes to **PhotoSpatial for Android** are documented in this file.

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
