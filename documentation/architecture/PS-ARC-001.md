# PS-ARC-001 – Software-Architektur, Stack, ADRs & Phase-0-Analyse

**Dokument-ID:** PS-ARC-001  
**Version:** 1.0.0  

## 1. Executive Summary (Phase 0 / v0.0.1)

PhotoSpatial v0.0.1 legt das native, strikt offline-fähige Android-Fundament für ein räumliches Fotografie- und Spatial-Image-Graph-System. In v0.0.1 werden Markenidentität, Navigation, lokale Room-/SQLite-Persistenz, portables Projektdateiformat-Grundgerüst (`manifest.json` + SHA-256), DataStore-Einstellungen, strukturierte Fehler-/Log-Infrastruktur sowie automatisierte Robolectric-Tests ausgeliefert. Bewusst zurückgestellt bis v0.0.2+ sind CameraX, Sensorik und Computer-Vision-Pipelines.

## 2. Zielarchitektur (Schichtenmodell)

```text
Presentation (Jetpack Compose + ViewModels + StateFlow)
   └── Application / Domain (SpatialProject, CaptureSession, UserSettings, AppError)
          └── Data (ProjectRepository, SettingsRepository)
                 ├── Room / SQLite (PhotoSpatialDatabase v1)
                 ├── DataStore Preferences (photospatial_settings)
                 └── File Storage (ProjectStorageManager + SHA-256)
```

- **Strict Offline-First:** Keine Cloud-SDKs, kein Firebase, keine Gemini-Runtime-Aufrufe, keine Telemetrie, keine Internet-Berechtigung in v0.0.1.
- **Keine direkten UI-Zugriffe auf DAOs oder Dateisystem:** Sämtliche Zustandsänderungen laufen über ViewModels und Repository-Schnittstellen.

## 3. Technologiestack & Android-Kompatibilitätsmatrix

| Komponente | Auswahl (v0.0.1) | Begründung |
| :--- | :--- | :--- |
| Sprache / UI | Kotlin + Jetpack Compose (M3) | Deklarative, adaptive UI mit Edge-to-Edge |
| Navigation | `androidx.navigation:navigation-compose` | Bewährte Backstack-Steuerung ohne experimentelle Compiler-Plugins |
| Persistenz | Room (`2.7.0`) + KSP (`2.3.14`) | Typsichere SQLite-Abfragen, reaktive `Flow`-Updates, Transaktionen |
| Einstellungen | DataStore Preferences (`1.1.7`) | Asynchrone, typsichere Präferenzspeicherung |
| Tests | JUnit4 + Robolectric (`4.16.1`) + Compose Test | Deterministische lokale JVM-Tests ohne Emulator |
| Ziel-SDKs | `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1` | Breite Geräteabdeckung ab Android 7.0 bis Android 16 |

## 4. Architecture Decision Records (ADRs)

### ADR-001: Single-Module-App-Struktur in v0.0.1 mit sauberer Paket-Modularisierung
- **Kontext:** Die Zielspezifikation sieht zukünftig getrennte Gradle-Module (`core/*`, `features/*`, `native/*`) vor.
- **Entscheidung:** In v0.0.1 verbleibt der Quellcode im Modul `:app` unter klar getrennten Paketen (`core.common`, `core.domain`, `core.database`, `core.storage`, `core.data`, `ui.*`).
- **Alternativen:** Sofortige Aufteilung in 15+ Gradle-Submodule.
- **Begründung:** Schnelle Build-Zeiten (Quick-to-Market) bei klar definierten Interfaces für spätere Extraktion in v0.0.4+.
- **Konsequenzen / Risiken:** Geringer Refactoring-Aufwand bei späterer Modul-Extraktion, sofern Paketgrenzen strikt eingehalten werden.
- **Status:** Accepted.

### ADR-002: Room + Dateisystem statt SQLite-BLOBs
- **Kontext:** Spätere Versionen speichern hochauflösende Originalfotos, Pyramidenkacheln und Multimedia-Assets.
- **Entscheidung:** Strukturierte Metadaten in Room (`PhotoSpatialDatabase`), Dateien im App-internen Dateisystem unter `files/projects/<uuid>/` mit `manifest.json` und SHA-256-Prüfsummen.
- **Alternativen:** Speicherung aller Binärdaten als SQLite-BLOBs.
- **Begründung:** Vermeidet SQLite-CursorWindow-Limits und ermöglicht portablen Export.
- **Status:** Accepted.

### ADR-003: Striktes Offline-First ohne Cloud- oder KI-Abhängigkeiten
- **Kontext:** Das Projekt-Template enthält optionale Firebase-/Netzwerkabhängigkeiten.
- **Entscheidung:** Ungenutzte Firebase-, Retrofit-, OkHttp- und Moshi-Abhängigkeiten werden in `app/build.gradle.kts` auskommentiert.
- **Konsequenzen:** Kleinere APK, keine unbeabsichtigte Netzwerkkommunikation, 100 % Offline-Betrieb.
- **Status:** Accepted.

### ADR-004: Manuelle Constructor Injection (`AppContainer`) statt Hilt
- **Kontext:** Geringe Abhängigkeitskomplexität in v0.0.1.
- **Entscheidung:** `AppContainer` in `PhotoSpatialApplication` liefert Singletons per Konstruktor-Injektion.
- **Status:** Accepted (Re-Evaluation ab v0.0.4).

## 5. Konsolidierter Anforderungskatalog & Machbarkeitsbewertung

- **Machbarkeit auf realen Android-Geräten:**
  - *Hoch (v0.0.1–v0.0.3):* Room-Persistenz, CameraX-Erfassung, Sensor-Quaternionen, Live-Canvas-Approximation.
  - *Mittel bis anspruchsvoll (v0.0.4–v0.0.8):* Native OpenCV/C++-Feature-Pipeline und inkrementelle Pose-Estimation erfordern NDK/CMake-Integration, Downsampling-Profile (`Economy`, `Balanced`, `High Quality`) und strikte Speicherbegrenzung.
  - *Bewusste Risikominderung:* Keine erzwungenen globalen Homographien bei starker Translation; transparente Qualitätsprofile und abbrechbare WorkManager-Jobs.

## 6. Risikoregister (Initial)

| ID | Risiko | Wahrscheinlichkeit | Auswirkung | Gegenmaßnahme |
| :--- | :--- | :--- | :--- | :--- |
| RSK-01 | OOM durch hochauflösende Bilder in späteren Versionen | Hoch | Kritisch | Strikte Dateisystem-Speicherung, Tile-Pyramiden, Downsampling |
| RSK-02 | Path Traversal / ZIP Slip bei Projektimport (v0.0.13) | Mittel | Kritisch | Kanonische Pfadprüfung bereits in `ProjectStorageManager` implementiert |
| RSK-03 | Sensor-Drift bei Gyroskop/Magnetometer | Hoch | Mittel | Sensoren nur als Initialisierung; visuelle CV-Verifikation ab v0.0.4 |
| RSK-04 | Schema-Migrationen bei wachsendem Datenmodell | Mittel | Hoch | Explizite `SCHEMA_VERSION`, keine destruktiven Migrationen |

## 7. Initialer Product Backlog & Roadmap

- **v0.0.1 (Aktuell):** Foundation, Brand Identity, Home/Library/NewProject/Detail/Settings, Room + DataStore, SHA-256-Manifest, Tests.
- **v0.0.2 (Nächster Schritt):** CameraX Live Preview, manuelle Aufnahme, Originalbildspeicherung, EXIF-Verarbeitung, IMU-Sensor-Engine (Gyroskop/RotationVector).
- **v0.0.3:** Freeform Capture Canvas, Ghost Image Overlay, Capture Hints, Qualitätsprüfung (Unschärfe/Belichtung), Undo.
- **v0.0.4+:** OpenCV NDK Integration, ORB/AKAZE Matching, Spatial Image Graph, Pose Estimation, Spatial Viewer, Hotspots, Export/Import.
