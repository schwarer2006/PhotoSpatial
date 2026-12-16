# PS-REQ-001 – Konsolidierter Anforderungskatalog (Phase 0 / v0.0.1+)

**Dokument-ID:** PS-REQ-001  
**Version:** 1.0.0  

## 1. Kernanforderungen nach Version

| Req-ID | Bereich | Beschreibung | Herkunft | Zielversion | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| REQ-001 | Brand & App Icon | Eigenständige 7-Flächen-Blendenmarke, Adaptive/Monochrome/Splash-Icons | Brand Brief | v0.0.1 | Implementiert |
| REQ-002 | Offline-First Core | Vollständige Lauffähigkeit ohne Internet, Cloud-Konto oder Telemetrie | Master Spec | v0.0.1 | Implementiert |
| REQ-003 | Navigation & Screens | `Home`, `New Project`, `Library`, `Project Properties`, `Settings` | Ref + Spec | v0.0.1 | Implementiert |
| REQ-004 | Projektpersistenz | Room/SQLite (`Project`, `CaptureSession`, `AuditEvent`) + `manifest.json` + SHA-256 | Spec | v0.0.1 | Implementiert |
| REQ-005 | Einstellungen | `Capture Hints`, `Autosave`, `Location`, `Gyroscope`, `License`, `Quality`, `Theme`, `Language` | Ref + Spec | v0.0.1 | Implementiert |
| REQ-006 | CameraX Engine | Live Preview, manuelle/automatische Aufnahme, EXIF, Originalerhalt | Ref + Spec | v0.0.2 | Geplant |
| REQ-007 | Sensor Engine | Gyroskop, Beschleunigungssensor, Rotation Vector als Quaternionen | Ref + Spec | v0.0.2 | Geplant |
| REQ-008 | Freeform Capture & Ghosts | Freie Bildanordnung, Portrait/Landscape-Mix, Ghost-Overlay, Undo | Ref + Spec | v0.0.3 | Geplant |
| REQ-009 | CV & Spatial Graph | Feature Matching (ORB/AKAZE), geometrische Verifikation, Graph & Pose | Spec | v0.0.4–v0.0.6 | Geplant |
| REQ-010 | Spatial Viewer & Transitions | Begehbare Navigation, perspektivische Übergänge, Deep Zoom | Ref + Spec | v0.0.7–v0.0.9 | Geplant |
| REQ-011 | Hotspots, Audio & Annotationen | Multimedia-Hotspots, Layer-Manager, nicht-destruktive Annotationen | Spec | v0.0.10–v0.0.12 | Geplant |
| REQ-012 | Portabler Export / Import | Sicheres Projektarchiv mit Prüfsummen und ZIP-Slip-Schutz | Spec | v0.0.13 | Geplant |
