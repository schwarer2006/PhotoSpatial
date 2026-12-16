# PS-UI-001 – GUI-Navigationskonzept & Screen-Spezifikation (v0.0.1)

**Dokument-ID:** PS-UI-001  
**Version:** 1.0.0  

## 1. Navigationsgraph

```text
Home (route: "home")
 ├──> New Project (route: "new_project") ──[Create & Open]──> Project Properties (route: "project/{projectId}")
 ├──> Library (route: "library") ──────────[Select Card]────> Project Properties (route: "project/{projectId}")
 └──> Settings (route: "settings")
```

- **Adaptive Navigation:** Auf kompakten Bildschirmen (`width < 600 dp`) wird eine Material-3-`NavigationBar` am unteren Rand verwendet; ab `600 dp` wechselt das Layout auf eine `NavigationRail` am linken Rand mit maximal zentrierter Inhaltsbreite (`720–840 dp`).
- **Edge-to-Edge & Safe Areas:** `enableEdgeToEdge()` mit `WindowInsets.safeDrawing` im Root-`Scaffold`.

## 2. Screen-Inventar v0.0.1

- **SCR-001 Home:** Markenheader (`ic_brand_mark` + `PhotoSpatial`), Offline-Status-Badge, primäre Capture-/Projekt-Erstellungs-Kachel, Liste der zuletzt bearbeiteten Projekte, ehrlicher v0.0.1-Statushinweis.
- **SCR-002 New Project:** Validiertes Eingabeformular (Projektname Pflicht, Beschreibung, Ort, Autor, Tags, Lizenzwahl), atomare Erstellung in Room + Dateisystem.
- **SCR-007 Library:** Echtzeit-Suche über Name/Ort/Beschreibung/Tags, Status-Filter (`Active`, `All`, `Archived`), Sortierung (`Recent`, `A–Z`), Floating Action Button für neue Projekte.
- **SCR-008 Project Properties:** Anzeige von SHA-256-Manifeststatus, UUID, Erstellungs-/Änderungsdatum, Speicherbedarf und Sitzungsanzahl; Inline-Bearbeitung und Speicherung, Duplizieren, Archivieren/Wiederherstellen, Löschen mit Bestätigungsdialog.
- **SCR-012 Settings:** Persistente Schalter und Auswahldialoge (`Capture Hints`, `Autosave Originals`, `Location Services`, `Gyroscope`, `Quality Profile`, `Sharing License`, `Theme Dark/Light/System`, `Language System/EN/DE`), In-Memory-Log-Viewer und `Restore defaults`.
