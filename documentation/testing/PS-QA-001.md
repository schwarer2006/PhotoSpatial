# PS-QA-001 – Teststrategie & Qualitätsnachweis (v0.0.1)

**Dokument-ID:** PS-QA-001  
**Version:** 1.0.0  

## 1. Mehrstufige Testarchitektur

1. **JVM Unit & Robolectric Persistence Tests (`PhotoSpatialPersistenceTest`, `ExampleRobolectricTest`, `ExampleUnitTest`):**
   - Verifizieren Room-SQLite-Transaktionen (`insert`, `update`, `archive`, `delete`), automatische `CaptureSession`-Anlage, `ProjectStorageManager`-Verzeichnisanlage, SHA-256-Prüfsummenverifikation, Pfad-Traversal-Schutz (`../`), DataStore-Persistenz sowie Werkseinstellung (`restoreDefaults()`).
2. **Robolectric Compose UI CUJ Tests (`PhotoSpatialUiTest`):**
   - Verifizieren die durchgängige Nutzerführung ohne Emulator: `Home` -> `New Project` -> Eingabe & Speicherung -> automatische Navigation in `Project Properties` -> Rückkehr -> `Library`-Anzeige des gespeicherten Projekts -> `Settings`.
3. **Android Instrumentation Tests (`androidTest`):**
   - In der aktuellen Cloud-Container-Umgebung ohne Emulator/ADB als **NOT RUN** gekennzeichnet; auf einem lokalen Entwicklerrechner per `./gradlew connectedDebugAndroidTest` ausführbar.

## 2. Vorläufige Quality Gates (Status v0.0.1)

| Gate | Zielwert | Status v0.0.1 |
| :--- | :--- | :--- |
| Offline-Betrieb | 100 % ohne Netzwerk | Erfüllt |
| Persistente Projekterstellung & Wiederöffnung | Kein Datenverlust | Verifiziert via Robolectric |
| Projektintegrität | SHA-256-Manifestprüfung | Verifiziert via Robolectric |
| Pfadsicherheit | Blockierung von Path Traversal | Verifiziert via Unit-Test |
| Kamera / CV / Viewer | Ab v0.0.2–v0.0.7 | Not Implemented (planmäßig) |
