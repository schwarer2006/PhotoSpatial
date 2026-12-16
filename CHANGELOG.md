# Changelog

All notable changes to **PhotoSpatial for Android** are documented in this file.

## [0.0.1] - 2026-12-15
### Added
- **Brand Identity (`PS-BRAND-001`)**: Asymmetric 7-plane perspective aperture brand mark, 15 SVG/PNG/VectorDrawable brand assets, adaptive launcher icons, monochrome themed icon, mipmaps, and Android 12+ splash screen.
- **Foundation Architecture (`PS-ARC-001`)**: Offline-first MVVM + Repository architecture with `AppContainer`, `AppLogger`, and `ErrorCode` taxonomy.
- **Local Persistence (`PS-DAT-001`)**: Room database (`PhotoSpatialDatabase` v1 with `projects`, `capture_sessions`, `audit_events`), `ProjectStorageManager` with portable project directory scaffold and SHA-256 `manifest.json` integrity verification, and `DataStoreSettingsRepository`.
- **UI & Localization**: Jetpack Compose Material 3 Carbon Dark & Light themes with bundled `Outfit`, `Plus Jakarta Sans`, and `JetBrains Mono` fonts; English and German (`values-de`) string resources; `Home`, `Library`, `New Project`, `Project Properties`, and `Settings` screens.
- **Verification**: Robolectric unit, persistence, path-traversal security, and Compose UI navigation tests.
