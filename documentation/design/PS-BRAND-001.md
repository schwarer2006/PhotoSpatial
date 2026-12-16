# PS-BRAND-001 – PhotoSpatial Corporate Design & Brand Identity

**Dokument-ID:** PS-BRAND-001  
**Version:** 1.0.0  
**Projekt:** PhotoSpatial for Android  
**Claim (optional):** `Capture. Connect. Explore.`  
**Abgrenzung:** Eigenständige Markenidentität ohne Microsoft-Markenelemente oder -Zugehörigkeit.

---

## 1. Designkonzept & Bildmarken-Geometrie

Die Bildmarke von **PhotoSpatial** besteht aus **sieben asymmetrischen, perspektivisch projizierten rechteckigen Bildflächen**, die abwechselnd Hochformat- (Portrait) und Querformat-Proportionen (Landscape) kombinieren.

- **Zentrale Öffnung (Aperture):** Die sieben Flächen gruppieren sich spiralförmig um eine asymmetrische, siebeneckige Negativöffnung, die an eine abstrahierte Kamerablende erinnert.
- **Konstruktive Logik:** Jede Fläche entsteht durch eine echte 3D-Rotation (Yaw, Pitch, Roll) und Pinhole-Projektion eines rechteckigen Bildrahmens (keine botanischen Blätter, keine klassische Kamera-Silhouette, keine übermäßigen 3D-Schlagschatten).
- **Wiedererkennbarkeit:** Klare Konturkanten und geometrische Überlappungsspalte sorgen dafür, dass die sieben Flächen sowohl farbig als auch einfarbig (Schwarz, Weiß, Android-Themed-Icon) bei 24 dp bis 2048 px eindeutig lesbar bleiben.

---

## 2. Verbindliche Farbpalette

| Token | Hex | Verwendung |
| :--- | :--- | :--- |
| **Deep Forest** | `#104C39` | Strukturelle Container, primäre Tiefenfläche |
| **Spatial Green** | `#00875A` | Primärer Markenakzent, `Spatial`-Wortmarkenanteil, primäre Aktionen |
| **Capture Green** | `#72B62D` | Aktive Aufnahme- und Erfassungsbereitschaft |
| **Lime** | `#C5DC36` | Sekundäre Akzente, selektierte Indikatoren, Kontrastkanten |
| **Carbon** | `#121212` | Primärer Dunkelmodus- und Icon-Hintergrund |
| **White** | `#FFFFFF` | Primärer Text im Dark Mode, Light-Mode-Hintergrund |

---

## 3. Typografie

- **Produktname (exakt):** `PhotoSpatial` (`Photo` in SemiBold `#FFFFFF` bzw. `#121212`; `Spatial` in Light `#00875A`).
- **Display & Headlines:** `Outfit` (geometrische Sans-Serif, gebündelt in `app/src/main/res/font/outfit.ttf`).
- **UI & Fließtext:** `Plus Jakarta Sans` (`app/src/main/res/font/plus_jakarta_sans.ttf`).
- **Technische Metadaten / UUIDs:** `JetBrains Mono` (`app/src/main/res/font/jetbrains_mono.ttf`).

---

## 4. Asset-Inventar (15 verbindliche Varianten)

Alle Vektor- und Raster-Assets werden reproduzierbar durch `scripts/generate_brand_assets.py` erzeugt:

| # | Asset | Dateipfad | Format |
| :--- | :--- | :--- | :--- |
| 1 | Primäres Logo mit Schriftzug | `brand/svg/photospatial_logo_primary.svg` / `brand/png/photospatial_logo_primary_dark.png` | SVG / PNG |
| 2 | Eigenständiges App Icon ohne Schriftzug | `brand/svg/photospatial_icon.svg` / `brand/png/photospatial_icon_1024.png` | SVG / PNG |
| 3 | Horizontale Logo-Variante | `brand/svg/photospatial_logo_horizontal.svg` / `brand/png/photospatial_logo_horizontal_transparent.png` | SVG / PNG |
| 4 | Vertikale Logo-Variante | `brand/svg/photospatial_logo_vertical.svg` / `brand/png/photospatial_logo_vertical_dark.png` | SVG / PNG |
| 5 | Monochrome schwarze Variante | `brand/svg/photospatial_logo_mono_black.svg` / `brand/png/photospatial_logo_mono_black.png` | SVG / PNG |
| 6 | Monochrome weiße Variante | `brand/svg/photospatial_logo_mono_white.svg` / `brand/png/photospatial_logo_mono_white.png` | SVG / PNG |
| 7 | Dark-Mode-Variante | `brand/svg/photospatial_logo_dark.svg` / `brand/png/photospatial_logo_primary_dark.png` | SVG / PNG |
| 8 | Light-Mode-Variante | `brand/svg/photospatial_logo_light.svg` / `brand/png/photospatial_logo_primary_light.png` | SVG / PNG |
| 9 | Android Adaptive Icon Foreground | `app/src/main/res/drawable/ic_launcher_foreground.xml` | Android VectorDrawable |
| 10 | Android Adaptive Icon Background | `app/src/main/res/drawable/ic_launcher_background.xml` | Android VectorDrawable |
| 11 | Android Monochrome Themed Icon | `app/src/main/res/drawable/ic_launcher_monochrome.xml` | Android VectorDrawable |
| 12 | Splash-Screen-Logo | `app/src/main/res/drawable/ic_splash_logo.xml` / `brand/png/photospatial_splash_logo_512.png` | VectorDrawable / PNG |
| 13 | Google Play Store Icon (512 × 512) | `brand/png/photospatial_play_store_512.png` | PNG32 (512×512) |
| 14 | Hochauflösende Mastergrafik (transparent) | `brand/png/photospatial_mark_master_2048.png` | PNG32 (2048×2048) |
| 15 | Editierbare SVG-Vektorgrafik (Master) | `brand/svg/photospatial_mark_master.svg` | SVG |

Hinweis: Alle generierten PNG-Dateien sind echte, aus der mathematischen SVG-Geometrie gerenderte Rasterexporte; alle SVG-Dateien liegen zusätzlich direkt editierbar unter `brand/svg/` vor.

---

## 5. Android Adaptive Icon & Safe Zone

- Canvas: `108 dp × 108 dp`
- Safe Zone (garantiert sichtbar bei Kreis-, Squircle-, Tropfen- und abgerundeten Quadrat-Masken): `66 dp × 66 dp` (Koordinatenbereich `[21, 87]`).
- Tatsächliche Bildmarken-Ausdehnung in `ic_launcher_foreground.xml` und `ic_launcher_monochrome.xml`: `x ∈ [27.87, 80.39]`, `y ∈ [26.46, 79.14]` (~`52.5 dp × 52.7 dp`, rundum > 6 dp Puffer innerhalb der 66-dp-Safe-Zone).
- Mipmap-Fallbacks (`mdpi` 48 px bis `xxxhdpi` 192 px) sind als `ic_launcher.png` und kreismaskierte `ic_launcher_round.png` hinterlegt.
- Splash-Screen-Konfiguration: `values-v31/themes.xml` (`windowSplashScreenBackground = #121212`, `windowSplashScreenAnimatedIcon = @drawable/ic_splash_logo`) sowie `values/themes.xml` + `drawable/splash_background.xml` für API 24–30.
