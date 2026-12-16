# PS-REF-001 – Analyse der Originalreferenzen & Abgrenzung

**Dokument-ID:** PS-REF-001  
**Version:** 1.0.0  

## 1. Analyse der beigefügten Microsoft-Photosynth-Mobile-Screenshots

Aus den acht beigefügten Referenzbildern (Windows Phone / Nokia Lumia 920 sowie visuelle Icon-Referenz) lassen sich folgende belegte UI- und Funktionsmerkmale ableiten:

| Ref-ID | Beobachtetes Merkmal | Quelle | Umsetzung in PhotoSpatial |
| :--- | :--- | :--- | :--- |
| REF-01 | Großformatige, puristische Typografie auf schwarzem Hintergrund | Hub & Settings Screenshots | Übernommen als dunkles Carbon-Design (`#121212`) mit geometrischer `Outfit`-Typografie |
| REF-02 | Drei primäre Einstiegsbereiche (`capture`, `library`, `featured`) | Panorama-Hub-Screenshot | Adaptiert auf `Home` (mit Capture/New Project + Recent), `Library` und `Settings` (ohne Cloud-`featured`-Feed) |
| REF-03 | Grüner Zielrahmen mit Mittelpunkt und weißen Bildgrenzen während Aufnahme | Live-Capture-Screenshots | Eingeplant für v0.0.2–v0.0.3 (CameraX + Spatial Capture Canvas) |
| REF-04 | Undo- und Finish-Aktionen am unteren Bildschirmrand | Capture-Screenshot | Eingeplant für v0.0.3 |
| REF-05 | Projekt-Eigenschaften mit `place`, `name` und `capture date` | Edit-Properties-Screenshot | Implementiert in `NewProjectScreen` und `ProjectDetailScreen` (v0.0.1) |
| REF-06 | Zweispaltige Projektbibliothek (`library`) | Library-Screenshot | Implementiert als durchsuchbare, filterbare Projektliste in `LibraryScreen` (v0.0.1) |
| REF-07 | Einstellungsoptionen (`capture hints`, `autosave`, `location services`, `gyroscope`, `sharing license`, `restore defaults`) | Settings-Screenshot | Vollständig persistent über DataStore in `SettingsScreen` (v0.0.1) |
| REF-08 | Fortschrittsanzeige während Stitching mit Skip/Edit-Option | Stitching-Screenshots | Eingeplant für v0.0.5–v0.0.9 (mit realem Job-Fortschritt) |

## 2. Abgrenzung: Originalfunktionen vs. neu spezifizierte Anforderungen

- **Belegte Originalfunktionen (Photosynth Mobile):** Freie räumliche Aufnahme ohne starres Raster, Live-Overlay registrierter Bildgrenzen, grüner Qualitätsrahmen, Portrait-/Landscape-/Spherical-Aufnahme, Nachbearbeitung von Ort/Name/Datum, lokale Bibliothek, Kamera-/Sensor-/Lizenz-Einstellungen.
- **Neu spezifizierte PhotoSpatial-Anforderungen:** Offline-First-Architektur ohne Microsoft-Cloud, Spatial Image Graph als primäres Datenmodell, Spatial Walk (Standortwechsel), Loop Closure, Deep Zoom, Multimedia-Hotspots & Layer-Manager, nicht-destruktive Annotationen, portables ZIP/Manifest-Format mit SHA-256.
- **Nicht überprüfbare proprietäre Details:** Interne proprietäre Matching-, Bundle-Adjustment- und Cloud-Stitching-Parameter der ursprünglichen App sind `Unknown` und werden durch offene, dokumentierte Computer-Vision-Verfahren in v0.0.4+ ersetzt.
