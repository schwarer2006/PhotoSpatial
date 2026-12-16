# PS-ACC-001 – Phase 0 & v0.0.1 Acceptance, Test & Status Report

**Dokument-ID:** PS-ACC-001-v0.0.1  
**Version:** 0.0.1  
**Status:** Implementierung abgeschlossen, Build & Robolectric-Testausführung in Verifikation

## 1. Funktionsumfang v0.0.1 (Implementierungsplan & Abgrenzung)

### Implementierte Funktionen (Real, persistent, offline)
- Native Android-App (`PhotoSpatial`, `applicationId = com.aistudio.photospatial.k7m9px`, `minSdk = 24`, `targetSdk = 36`).
- Vollständige Markenidentität (`PS-BRAND-001`): 15 SVG/PNG/VectorDrawable-Assets, Adaptive Icon (`ic_launcher_foreground`, `ic_launcher_background`, `ic_launcher_monochrome`), Mipmaps (`mdpi`–`xxxhdpi`), Android 12+ Splash Screen.
- Navigation zwischen `Home` (`SCR-001`), `New Project` (`SCR-002`), `Library` (`SCR-007`), `Project Properties` (`SCR-008`) und `Settings` (`SCR-012`) mit adaptiver `NavigationBar` / `NavigationRail`.
- Lokale Projekterstellung, Speicherung in Room (`PhotoSpatialDatabase`), atomare Dateisystem-Initialisierung inkl. `manifest.json` und SHA-256-Prüfsumme (`ProjectStorageManager`), Projekt-Wiederöffnung, Bearbeitung, Duplizierung, Archivierung und Löschung.
- Persistente App-Einstellungen über DataStore (`captureHints`, `autosaveOriginals`, `locationServices`, `gyroscope`, `sharingLicense`, `qualityProfile`, `themeMode`, `language` EN/DE) inkl. Factory Reset (`Restore defaults`) und lokalem In-Memory-Diagnoseprotokoll.

### Bewusst `Not Implemented` in v0.0.1 (keine Fakes/Mocks)
- CameraX-Live-Aufnahme (`v0.0.2`), IMU-Sensor-Engine (`v0.0.2`), Ghost Image Engine (`v0.0.3`), OpenCV Feature Matching & Spatial Graph (`v0.0.4–v0.0.5`), Pose Estimation (`v0.0.6`), Spatial Viewer (`v0.0.7`), Hotspots (`v0.0.10`), Export/Import-Archive (`v0.0.13`).

## 2. Teststrategie & Ausführungsstatus

- **Automatisierte JVM-/Robolectric-Tests:**
  - `ExampleRobolectricTest`: App-Ressourcen- & Manifest-Name (`PhotoSpatial`).
  - `PhotoSpatialPersistenceTest`: Room-CRUD, SHA-256-Manifest-Integrität, Pfad-Traversal-Schutz, DataStore-Persistenz & Reset.
  - `PhotoSpatialUiTest`: Compose-UI-Navigation über Home -> New Project -> Save -> Project Detail -> Library -> Settings.
- **Nicht ausgeführte Tests (Umgebungseinschränkung):**
  - Physische Gerätetests / Android Instrumentation Tests (`androidTest` / `adb`) sind in der Cloud-Container-Umgebung ohne angeschlossenen Emulator/ADB **NOT RUN** (siehe Anleitung in `README.md` für lokale Geräteinstallation).

## 3. Vorgeschlagene nächste Schritte für v0.0.2 (Freigabe erforderlich)
1. CameraX-Integration (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`) mit Runtime-`CAMERA`-Berechtigung.
2. Unveränderte Speicherung hochauflösender Originalbilder in `originals/` inkl. EXIF-Orientierung und `ImageAsset`-Room-Entität.
3. Sensor-Engine (Gyroskop / Rotation Vector als Quaternionen) mit Hardware-Capability-Detection.
4. Übergang zu `Live Capture` direkt aus geöffneten Projekten.
