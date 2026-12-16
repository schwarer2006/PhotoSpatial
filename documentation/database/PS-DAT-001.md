# PS-DAT-001 – Datenbank- & Dateisystemmodell (v0.0.1)

**Dokument-ID:** PS-DAT-001  
**Version:** 1.0.0  
**Datenbank:** `photospatial.db` (Room / SQLite, `SCHEMA_VERSION = 1`)

## 1. Entitäten in v0.0.1

### `projects` (`ProjectEntity`)
- **Primärschlüssel:** `id: TEXT` (UUID v4)
- **Pflichtfelder:** `name`, `description`, `location_name`, `author`, `license_key`, `tags_csv`, `status`, `node_count`, `edge_count`, `session_count`, `storage_bytes`, `schema_version`, `app_version`, `created_at`, `updated_at`
- **Optionale Felder:** `latitude: REAL?`, `longitude: REAL?`
- **Indizes:** `updated_at`, `status`, `name`

### `capture_sessions` (`CaptureSessionEntity`)
- **Primärschlüssel:** `id: TEXT` (UUID v4)
- **Fremdschlüssel:** `project_id -> projects.id` (`ON DELETE CASCADE`)
- **Indizes:** `project_id`, `created_at`

### `audit_events` (`AuditEventEntity`)
- **Primärschlüssel:** `id: TEXT` (UUID v4)
- **Fremdschlüssel:** `project_id -> projects.id` (`ON DELETE CASCADE`)
- **Indizes:** `project_id`, `timestamp`

## 2. Dateisystem-Layout (`filesDir/projects/<uuid>/`)

Jedes neu erstellte Projekt initialisiert atomar das portable Verzeichnisgerüst mit `manifest.json` sowie `checksums/manifest.sha256` und den vorbereiteten Unterordnern (`originals/`, `previews/`, `thumbnails/`, `features/`, `reconstruction/`, `camera-poses/`, `navigation/`, `panoramas/`, `tiles/`, `hotspots/`, `annotations/`, `media/{images,audio,video,documents}/`, `diagnostics/`).
