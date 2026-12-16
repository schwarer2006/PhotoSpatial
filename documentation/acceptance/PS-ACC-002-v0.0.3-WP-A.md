# PS-ACC-002 – v0.0.3 Work Package A Acceptance & Test Report

**Dokument-ID:** PS-ACC-002-v0.0.3-WP-A  
**Basis:** PS-CR-001 (Work Package A – Functional Stitching)  
**Baseline -> Target:** `v0.0.2` (versionCode 2) -> `v0.0.3` (versionCode 3)  
**Status:** Arbeitspaket A abgeschlossen – **Bereit zur fachlichen Freigabe vor Arbeitspaket B**  
**Datum:** 2026-12-16

---

## 1. Ausgeführte Verifikationsbefehle & Reale Testergebnisse

Alle nachfolgenden Gradle-Befehle wurden tatsächlich im Workspace ausgeführt und nach den letzten Code-Änderungen vollständig wiederholt:

| Befehl | Ergebnis | Artefakt / Umfang |
|---|---|---|
| `./gradlew :app:assembleDebug` | **BUILD SUCCESSFUL** | `app/build/outputs/apk/debug/app-debug.apk` |
| `./gradlew :app:testDebugUnitTest` | **BUILD SUCCESSFUL** (**16/16 bestanden**, 0 Fehler, 0 übersprungen) | OpenCV C++ Engine + Room Migration v2->v3 + Storage/Integrity + Robolectric Compose UI |
| `./gradlew :app:lintDebug` | **BUILD SUCCESSFUL** (**0 Errors**, 65 Warnings) | `app/build/reports/lint-results-debug.html` |
| `./gradlew :app:connectedDebugAndroidTest` | **DEVICE VALIDATION PENDING** | In der Cloud-Container-Umgebung sind weder Android Emulator noch ADB-Geräte vorhanden. Physischer Gerätetest erforderlich nach APK-Installation (siehe `README.md`). |

---

## 2. Automatisierte Testergebnisse im Detail (JVM & OpenCV Native)

### 2.1 `OpenCVStitchingEngineTest` (5/5 bestanden – 23,089 s)
Echte native OpenCV-`4.9.0`-Ausführung (`ORB`, `BRUTEFORCE_HAMMING` `knnMatch`, Lowe Ratio `0.75`, `Calib3d.findHomography(..., RANSAC)`, `Imgproc.warpPerspective`, `Imgproc.distanceTransform`):

1. **`TC-001 two overlapping photographs stitch into transparent RGBA panorama with intact originals`** (3,626 s) — **PASSED**  
   - Registriert `2/2` Bilder, Canvas breiter als Einzelfoto, `RMSE < 4.5 px`, mindestens 5 echte Progress-Stages gemeldet.  
   - Ausgabe-PNG (`IMREAD_UNCHANGED`) besitzt 4 Kanäle (`RGBA`) mit undurchsichtiger fotografierter Fläche (`alpha = 255`) und transparenten unbenutzten Randbereichen (`alpha = 0`).  
   - Originalbilder in `originals/` bleiben per SHA-256 byte-identisch.
2. **`three mixed portrait and landscape EXIF-rotated photographs stitch accurately`** (1,415 s) — **PASSED**  
   - Mischt Querformat (`560×420`) mit hochkant via `ExifInterface.ORIENTATION_ROTATE_90` (`420×560` nach Read-only-Normalisierung) und oberer/rechter Überlappung.  
   - Alle `3/3` Frames registriert, `RMSE < 5.0 px`, Canvas vertikal und horizontal erweitert.
3. **`six overlapping freeform views stitch into irregular multi-row panorama`** (2,885 s) — **PASSED**  
   - Unregelmäßiges 6-Bild-Mosaik (Zentrum + links/links + rechts + oben + unten) komplett `6/6` registriert und geblendet inkl. RGBA-PNG und JPG-Vorschau.
4. **`TC-002 twelve mixed portrait and landscape freeform photographs stitch and preserve originals`** (14,306 s) — **PASSED**  
   - 12 gemischte Hoch- (`440×540`, `440×520`, `460×520`) und Querformat-Aufnahmen (`560×420`, `520×400`, `540×420`) werden über Referenzselektion & Spanning-Tree-Homographiekomposition (`>= 10/12`, Canvas `> 1200 px`) registriert und aktiv in Room persistiert; alle 12 Originaldateien unverändert (SHA-256 geprüft).
5. **`unreliable non-overlapping photographs are rejected cleanly with diagnostics`** (0,805 s) — **PASSED**  
   - Zwei nicht überlappende Szenen werden sauber abgelehnt (`Result.isFailure`), Laufstatus `FAILED` und abgelehnte Paar-Diagnose (`accepted = false`, `rejectionReason` befüllt) in `image_registrations` gespeichert; kein Schein-Panorama erzeugt.

### 2.2 `PhotoSpatialPersistenceTest` (7/7 bestanden – 2,902 s)
- **`room v2 to v3 migration preserves existing projects and creates all 13 new tables`** (0,586 s) — **PASSED**: Reale SQLite-v2-Datenbank mit vorhandenem Projekt, Session und `image_assets`-Datensatz wird nicht-destruktiv über `MIGRATION_2_3` auf v3 migriert; alle bestehenden Daten bleiben erhalten und alle 13 neuen Tabellen (`image_registrations`, `image_transformations`, `stitching_runs`, `stitching_results`, `panoramas`, `processing_jobs`, `spatial_nodes`, `camera_poses`, `navigation_edges`, `hotspots`, `hotspot_contents`, `hotspot_anchors`, `media_assets`) existieren schema-konform.
- **`duplicate project preserves original images and sha256 checksums`** (0,334 s) — **PASSED**: Kopiert physische Dateien aus `originals/` + DB-Records inkl. SHA-256.
- **`storage reconciliation recovers orphaned originals and detects tampering`** (0,371 s) — **PASSED**: Erfasst verwaiste Originalbilder im Projektordner und erkennt veränderte Dateien via SHA-256-Prüfsumme.
- Projekt-CRUD + Manifest-Integrität, IMU-Fallback, Path-Traversal-Schutz und DataStore-Einstellungen ebenfalls alle **PASSED**.

### 2.3 `PhotoSpatialUiTest` (2/2 bestanden – 23,417 s)
- **`processing screen stitches real photos and opens interactive panorama viewer`** (18,169 s) — **PASSED**: Öffnet echtes Projekt aus `Library`, startet Stitching auf `ProcessingScreen` über den nativen OpenCV-Engine-Pipeline-Button, wartet auf reales Ergebnis, öffnet `PanoramaViewerScreen` und testet `viewer_canvas`, `viewer_fit_button`, `viewer_reset_button`, `viewer_boundaries_button`, `viewer_originals_button`, `viewer_fullscreen_button`, `viewer_exit_fullscreen_button` und Rücknavigation.
- **`navigate home new project detail processing capture library and settings`** (5,239 s) — **PASSED**: Prüft komplette Navigation inkl. Routing von `Capture` -> `ProcessingScreen` (`capture_finish_button`) ohne doppelte Backstack-Einträge.

---

## 3. Umgesetzter Leistungsumfang Arbeitspaket A & Stabilitäts-Fixes

- **A1 OpenCV (`OpenCVInitializer`)**: `org.opencv:opencv:4.9.0` (Android ABI) + `org.openpnp:opencv:4.9.0-0` (JVM-Testkompatibilität), Thread-sichere Initialisierung und `Mat`-Allokationsprüfung.
- **A2 Feature Detection & Matching (`OpenCVFeatureMatcher`)**: CLAHE + ORB-Keypoints/Deskriptoren, Hamming-Distanz `knnMatch(k=2)`, Lowe Ratio Test (`0.75f`), RANSAC Homographie, deterministische Geometrieprüfung (2x2/3x3-Determinanten, Tiefe `w`, Konvexität, Shoelace-Flächenverhältnis, Kantenlängen, RMSE).
- **A3 Geometrische Registrierung (`ExifNormalizedMatLoader`, `HomographyGraphSolver`)**: Read-only 8-Tag-EXIF-Normalisierung, komponentenbasierte Referenzselektion (minimale Exzentrizität + Kantengewicht), Spanning-Tree-Komposition, globale Eckpunktprüfung und speicherbegrenzte Canvas-Berechnung.
- **A4 Stitching (`PanoramaStitchingEngine`)**: Perspektivisches Warping, Binärmasken, Distance-Transform Feather Blending, echte Transparenz (`alpha = 0`) in unphotografierten Regionen als verlustfreies RGBA-PNG sowie Carbon-`#121212`-Vorschau-JPEG; Diagnosedaten (`run_<id>.json` + SQLite).
- **A5 & A6 UI & Navigation (`ProcessingScreen`, `PanoramaViewerScreen`, `ProjectDetailScreen`, `PhotoSpatialApp`)**: Reale Fortschrittsanzeige, Profilwahl (`Economy`/`Balanced`/`High`), Diagnose-Anzeige, interaktiver Viewer mit Zoom/Pan/Doppeltipp/Fit/Reset/Vollbild/Bildgrenzen/Original-Inspektor.
- **DB- & Core-Fixes**: `MIGRATION_2_3`, `@Upsert` in `StitchingDao` zur Vermeidung versehentlicher `ON DELETE CASCADE`-Löschungen bei Run-Status-Updates, Display-Rotation-Remapping + Nanosekunden-Timestamps in `SpatialSensorTracker`, vollständige EN/DE-Lokalisierung.

---

## 4. Bekannte Einschränkungen & Nächste Schritte (Gate vor Arbeitspaket B)

- **Physischer Kameratest:** `DEVICE VALIDATION PENDING` (CameraX-Live-Aufnahme, Hardware-IMU und reale Smartphone-Fotomengen auf physischem Gerät prüfen nach `adb install -r app/build/outputs/apk/debug/app-debug.apk`).
- **Scope-Stopp gemäß `PS-CR-001` Abschnitt 13:** Arbeitspaket B (Multi-Standpunkt Spatial Graph & Spatial Walk), Arbeitspaket C (Multimedia-Hotspots) und Arbeitspaket D (Export/Import & Erweiterte Diagnostik) wurden noch **nicht** begonnen und warten auf **fachliche Freigabe von Arbeitspaket A**.
