#!/usr/bin/env python3
"""
PhotoSpatial Brand Identity Asset Generator (PS-BRAND-001)
Generates mathematically projected perspective photo-plane geometry (7 asymmetric
portrait & landscape quads around a central aperture negative opening),
editable SVG masters, Android Vector Drawables, Splash icon, Play Store 512px PNG,
2048px transparent master PNGs, and all Android density mipmaps.
"""

import math
import subprocess
from pathlib import Path

# Brand Color Palette (PS-BRAND-001)
DEEP_FOREST = "#104C39"
SPATIAL_GREEN = "#00875A"
CAPTURE_GREEN = "#72B62D"
LIME = "#C5DC36"
CARBON = "#121212"
WHITE = "#FFFFFF"

# 7 Asymmetric Perspective Rectangular Planes around (0, 0) in normalized [-1, 1] space
# (angle_deg, radial_dist, width, height, yaw_deg, pitch_deg, roll_deg, color)
# Alternating landscape (w > h) and portrait (h > w) photographic frames.
PLANE_SPECS = [
    (228, 0.50, 0.68, 0.44,  26, -20, -14, DEEP_FOREST),
    (284, 0.52, 0.42, 0.64, -18, -24,  12, SPATIAL_GREEN),
    (338, 0.54, 0.66, 0.42, -28, -10,  22, CAPTURE_GREEN),
    ( 34, 0.51, 0.40, 0.62, -24,  22,  -8, LIME),
    ( 92, 0.52, 0.68, 0.42,  10,  26,   8, SPATIAL_GREEN),
    (144, 0.53, 0.42, 0.62,  24,  18, -20, CAPTURE_GREEN),
    (188, 0.52, 0.58, 0.40,  28,  -6,  16, LIME),
]


def rot_matrix(yaw_deg, pitch_deg, roll_deg):
    y = math.radians(yaw_deg)
    p = math.radians(pitch_deg)
    r = math.radians(roll_deg)
    cy, sy = math.cos(y), math.sin(y)
    cp, sp = math.cos(p), math.sin(p)
    cr, sr = math.cos(r), math.sin(r)
    return [
        [cr * cy - sr * sp * sy, -sr * cp, cr * sy + sr * sp * cy],
        [sr * cy + cr * sp * sy,  cr * cp, sr * sy - cr * sp * cy],
        [-cp * sy,                sp,      cp * cy],
    ]


def project_plane(spec, scale=170.0, cx=256.0, cy=256.0, focal=3.2):
    angle_deg, dist, w, h, yaw, pitch, roll, color = spec
    rad = math.radians(angle_deg)
    tx = dist * math.cos(rad)
    ty = dist * math.sin(rad)

    R = rot_matrix(yaw, pitch, roll)
    hw, hh = w / 2.0, h / 2.0
    local_corners = [
        (-hw, -hh, 0.0),
        ( hw, -hh, 0.0),
        ( hw,  hh, 0.0),
        (-hw,  hh, 0.0),
    ]
    pts = []
    for lx, ly, lz in local_corners:
        rx = R[0][0] * lx + R[0][1] * ly + R[0][2] * lz + tx
        ry = R[1][0] * lx + R[1][1] * ly + R[1][2] * lz + ty
        rz = R[2][0] * lx + R[2][1] * ly + R[2][2] * lz
        persp = focal / (focal + rz * 0.55)
        pts.append((cx + rx * persp * scale, cy + ry * persp * scale))

    return {"pts": pts, "color": color}


def pts_to_svg_points(pts):
    return " ".join(f"{x:.2f},{y:.2f}" for x, y in pts)


def pts_to_path_data(pts):
    cmds = [f"M{pts[0][0]:.2f},{pts[0][1]:.2f}"]
    for x, y in pts[1:]:
        cmds.append(f"L{x:.2f},{y:.2f}")
    cmds.append("Z")
    return "".join(cmds)


def build_transparent_mark_svg(size=512, scale=228.0, mode="color"):
    cx = cy = size / 2.0
    planes = [project_plane(s, scale=scale, cx=cx, cy=cy) for s in PLANE_SPECS]
    seam_w = size * (6.0 / 512.0)

    svg = [
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size} {size}" width="{size}" height="{size}">',
        '  <title>PhotoSpatial Brand Mark</title>',
        '  <defs>',
    ]
    for i in range(len(planes)):
        svg.append(f'    <mask id="cut-{i}">')
        svg.append(f'      <rect width="{size}" height="{size}" fill="white" />')
        for j in range(i + 1, len(planes)):
            p_j = pts_to_svg_points(planes[j]["pts"])
            svg.append(f'      <polygon points="{p_j}" fill="black" stroke="black" stroke-width="{seam_w:.2f}" stroke-linejoin="miter" />')
        svg.append('    </mask>')
    svg.append('  </defs>')
    svg.append('  <g id="photospatial-mark">')
    for i, p in enumerate(planes):
        pts_str = pts_to_svg_points(p["pts"])
        fill = CARBON if mode == "mono_black" else (WHITE if mode == "mono_white" else p["color"])
        svg.append(f'    <g mask="url(#cut-{i})">')
        svg.append(f'      <polygon points="{pts_str}" fill="{fill}" />')
        svg.append('    </g>')
    svg.append('  </g>')
    svg.append('</svg>')
    return "\n".join(svg)


def build_lockup_svg(layout="horizontal", theme="dark", with_claim=True, bg="none"):
    mark_mode = "color"
    text_color = WHITE if theme in ("dark", "mono_white") else CARBON
    sub_color = "#B8C4BE" if theme == "dark" else ("#4A5852" if theme == "light" else text_color)
    if theme == "mono_black":
        mark_mode = "mono_black"
    elif theme == "mono_white":
        mark_mode = "mono_white"

    if layout == "horizontal":
        w, h = 1200, 320
        m_scale = 138.0
        mcx, mcy = 160.0, 160.0
        tx, ty = 320, 174 if not with_claim else 156
        font_size = 104
        claim_x, claim_y = 324, 214
        anchor = "start"
    else:
        w, h = 640, 680
        m_scale = 188.0
        mcx, mcy = 320.0, 224.0
        tx, ty = 320, 496
        font_size = 82
        claim_x, claim_y = 320, 554
        anchor = "middle"

    planes = [project_plane(s, scale=m_scale, cx=mcx, cy=mcy) for s in PLANE_SPECS]
    seam_w = 4.6 if layout == "horizontal" else 5.2

    svg = [
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}">',
        f'  <title>PhotoSpatial Logo ({layout}, {theme})</title>',
        '  <defs>',
    ]
    for i in range(len(planes)):
        svg.append(f'    <mask id="cut-{i}">')
        svg.append(f'      <rect width="{w}" height="{h}" fill="white" />')
        for j in range(i + 1, len(planes)):
            p_j = pts_to_svg_points(planes[j]["pts"])
            svg.append(f'      <polygon points="{p_j}" fill="black" stroke="black" stroke-width="{seam_w:.2f}" stroke-linejoin="miter" />')
        svg.append('    </mask>')
    svg.append('  </defs>')

    if bg != "none":
        svg.append(f'  <rect width="{w}" height="{h}" fill="{bg}" />')

    svg.append('  <g id="photospatial-mark">')
    for i, p in enumerate(planes):
        pts_str = pts_to_svg_points(p["pts"])
        fill = CARBON if mark_mode == "mono_black" else (WHITE if mark_mode == "mono_white" else p["color"])
        svg.append(f'    <g mask="url(#cut-{i})">')
        svg.append(f'      <polygon points="{pts_str}" fill="{fill}" />')
        svg.append('    </g>')
    svg.append('  </g>')

    svg.append('  <g id="photospatial-wordmark">')
    svg.append(
        f'    <text x="{tx}" y="{ty}" text-anchor="{anchor}" '
        f'font-family="Outfit, Plus Jakarta Sans, Segoe UI, Helvetica Neue, Arial, sans-serif" '
        f'font-size="{font_size}" font-weight="600" letter-spacing="-1.5" fill="{text_color}">'
        f'Photo<tspan font-weight="300" fill="{SPATIAL_GREEN if mark_mode == "color" else text_color}">Spatial</tspan></text>'
    )
    if with_claim:
        svg.append(
            f'    <text x="{claim_x}" y="{claim_y}" text-anchor="{anchor}" '
            f'font-family="Plus Jakarta Sans, Outfit, Segoe UI, Arial, sans-serif" '
            f'font-size="24" font-weight="500" letter-spacing="5.5" fill="{sub_color}">'
            f'CAPTURE. CONNECT. EXPLORE.</text>'
        )
    svg.append('  </g>')
    svg.append('</svg>')
    return "\n".join(svg)


def build_app_icon_svg(size=512, rounded=False):
    cx = cy = size / 2.0
    scale = size * (228.0 / 512.0)
    planes = [project_plane(s, scale=scale, cx=cx, cy=cy) for s in PLANE_SPECS]
    seam_w = size * (6.0 / 512.0)

    svg = [
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size} {size}" width="{size}" height="{size}">',
        '  <title>PhotoSpatial App Icon</title>',
        '  <defs>',
    ]
    for i in range(len(planes)):
        svg.append(f'    <mask id="cut-{i}">')
        svg.append(f'      <rect width="{size}" height="{size}" fill="white" />')
        for j in range(i + 1, len(planes)):
            p_j = pts_to_svg_points(planes[j]["pts"])
            svg.append(f'      <polygon points="{p_j}" fill="black" stroke="black" stroke-width="{seam_w:.2f}" stroke-linejoin="miter" />')
        svg.append('    </mask>')
    svg.append('  </defs>')
    rx = f' rx="{size * 0.22:.1f}"' if rounded else ""
    svg.append(f'  <rect width="{size}" height="{size}"{rx} fill="{CARBON}" />')
    svg.append('  <g id="photospatial-mark">')
    for i, p in enumerate(planes):
        pts_str = pts_to_svg_points(p["pts"])
        svg.append(f'    <g mask="url(#cut-{i})">')
        svg.append(f'      <polygon points="{pts_str}" fill="{p["color"]}" />')
        svg.append('    </g>')
    svg.append('  </g>')
    svg.append('</svg>')
    return "\n".join(svg)


def build_android_vector_drawable(
    viewport=108.0,
    dp_size=108,
    scale=32.5,
    monochrome=False,
    seam_bg=CARBON,
    seam_width=1.4,
):
    cx = cy = viewport / 2.0
    planes = [project_plane(s, scale=scale, cx=cx, cy=cy) for s in PLANE_SPECS]

    xs = [x for p in planes for x, _ in p["pts"]]
    ys = [y for p in planes for _, y in p["pts"]]
    print(
        f"VectorDrawable viewport={viewport} scale={scale}: "
        f"x=[{min(xs):.2f}, {max(xs):.2f}], y=[{min(ys):.2f}, {max(ys):.2f}]"
    )

    xml = [
        '<?xml version="1.0" encoding="utf-8"?>',
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        f'    android:width="{dp_size}dp"',
        f'    android:height="{dp_size}dp"',
        f'    android:viewportWidth="{viewport:g}"',
        f'    android:viewportHeight="{viewport:g}">',
    ]

    if monochrome:
        for p in planes:
            mx = sum(x for x, _ in p["pts"]) / 4.0
            my = sum(y for _, y in p["pts"]) / 4.0
            shrunk = [(mx + (x - mx) * 0.90, my + (y - my) * 0.90) for x, y in p["pts"]]
            xml.append('    <path')
            xml.append('        android:fillColor="#FFFFFFFF"')
            xml.append(f'        android:pathData="{pts_to_path_data(shrunk)}" />')
    else:
        for p in planes:
            mx = sum(x for x, _ in p["pts"]) / 4.0
            my = sum(y for _, y in p["pts"]) / 4.0
            shrunk = [(mx + (x - mx) * 0.95, my + (y - my) * 0.95) for x, y in p["pts"]]
            xml.append('    <path')
            xml.append(f'        android:fillColor="{p["color"]}"')
            xml.append(f'        android:strokeColor="{seam_bg}"')
            xml.append(f'        android:strokeWidth="{seam_width:.2f}"')
            xml.append('        android:strokeLineJoin="miter"')
            xml.append(f'        android:pathData="{pts_to_path_data(shrunk)}" />')

    xml.append('</vector>')
    return "\n".join(xml)


def render_png_with_convert(out_path, size_w, size_h, bg, mode="color", scale_factor=1.32, layout="mark", with_claim=True, rounded=False):
    ss = 2
    W, H = size_w * ss, size_h * ss

    cmd = ["convert", "-size", f"{W}x{H}", "xc:none" if bg == "none" else f"xc:{bg}"]

    if rounded and bg != "none":
        r = int(min(W, H) * 0.22)
        cmd = [
            "convert", "-size", f"{W}x{H}", "xc:none",
            "-fill", bg, "-draw", f"roundrectangle 0,0 {W-1},{H-1} {r},{r}"
        ]

    if layout == "mark":
        cx, cy = W / 2.0, H / 2.0
        m_scale = (min(W, H) * (174.0 / 512.0)) * scale_factor
        seam_w = max(2.0, min(W, H) * (6.2 / 512.0))
    elif layout == "horizontal":
        cx, cy = (W * 0.145), H / 2.0
        m_scale = H * 0.42
        seam_w = max(2.0, H * 0.015)
    else:
        cx, cy = W / 2.0, H * 0.34
        m_scale = W * 0.30
        seam_w = max(2.0, W * 0.012)

    planes = [project_plane(s, scale=m_scale, cx=cx, cy=cy) for s in PLANE_SPECS]

    for p in planes:
        pts = p["pts"]
        if bg == "none":
            mx = sum(x for x, _ in pts) / 4.0
            my = sum(y for _, y in pts) / 4.0
            pts = [(mx + (x - mx) * 0.92, my + (y - my) * 0.92) for x, y in pts]

        poly_str = " ".join(f"{x:.2f},{y:.2f}" for x, y in pts)
        fill = CARBON if mode == "mono_black" else (WHITE if mode == "mono_white" else p["color"])
        if bg != "none":
            stroke = WHITE if mode == "mono_black" else (CARBON if mode == "mono_white" else bg)
            cmd.extend(["-fill", fill, "-stroke", stroke, "-strokewidth", f"{seam_w:.1f}", "-draw", f"polygon {poly_str}"])
        else:
            cmd.extend(["-fill", fill, "-stroke", "none", "-draw", f"polygon {poly_str}"])

    font_outfit = "app/src/main/res/font/outfit.ttf"
    font_jakarta = "app/src/main/res/font/plus_jakarta_sans.ttf"
    text_color = WHITE if mode in ("color_dark", "mono_white") or bg == CARBON else CARBON
    if mode == "mono_black":
        text_color = CARBON
    elif mode == "mono_white":
        text_color = WHITE
    accent_color = SPATIAL_GREEN if mode in ("color", "color_dark", "color_light") else text_color
    sub_color = "#B8C4BE" if (bg == CARBON or mode == "color_dark") else ("#4A5852" if mode in ("color", "color_light") else text_color)

    if layout == "horizontal":
        ps = int(H * 0.31)
        tx = int(W * 0.285)
        ty = int(H * 0.50) if with_claim else int(H * 0.56)
        cmd.extend([
            "-font", font_outfit, "-pointsize", str(ps), "-stroke", "none",
            "-fill", text_color, "-annotate", f"+{tx}+{ty}", "Photo",
        ])
        tx2 = int(tx + ps * 2.60)
        cmd.extend([
            "-fill", accent_color, "-annotate", f"+{tx2}+{ty}", "Spatial",
        ])
        if with_claim:
            cs = int(H * 0.082)
            cy_txt = int(H * 0.67)
            cmd.extend([
                "-font", font_jakarta, "-pointsize", str(cs),
                "-kerning", f"{cs * 0.18:.1f}",
                "-fill", sub_color, "-annotate", f"+{tx + 4}+{cy_txt}", "CAPTURE. CONNECT. EXPLORE.",
            ])
    elif layout == "vertical":
        ps = int(W * 0.125)
        cmd.extend([
            "-font", font_outfit, "-pointsize", str(ps), "-stroke", "none",
            "-gravity", "North",
            "-fill", text_color, "-annotate", f"+0+{int(H * 0.64)}", "PhotoSpatial",
        ])
        if with_claim:
            cs = int(W * 0.038)
            cmd.extend([
                "-font", font_jakarta, "-pointsize", str(cs),
                "-kerning", f"{cs * 0.18:.1f}",
                "-fill", sub_color, "-annotate", f"+0+{int(H * 0.80)}", "CAPTURE. CONNECT. EXPLORE.",
            ])

    cmd.extend(["-resize", f"{size_w}x{size_h}", f"PNG32:{out_path}"])
    subprocess.run(cmd, check=True)


def main():
    svg_dir = Path("brand/svg")
    png_dir = Path("brand/png")
    svg_dir.mkdir(parents=True, exist_ok=True)
    png_dir.mkdir(parents=True, exist_ok=True)

    svgs = {
        "photospatial_mark_master.svg": build_transparent_mark_svg(512, 228.0, "color"),
        "photospatial_icon.svg": build_app_icon_svg(512, rounded=False),
        "photospatial_icon_rounded.svg": build_app_icon_svg(512, rounded=True),
        "photospatial_logo_primary.svg": build_lockup_svg("horizontal", "dark", with_claim=True, bg="none"),
        "photospatial_logo_horizontal.svg": build_lockup_svg("horizontal", "dark", with_claim=False, bg="none"),
        "photospatial_logo_vertical.svg": build_lockup_svg("vertical", "dark", with_claim=True, bg="none"),
        "photospatial_logo_mono_black.svg": build_lockup_svg("horizontal", "mono_black", with_claim=False, bg="none"),
        "photospatial_logo_mono_white.svg": build_lockup_svg("horizontal", "mono_white", with_claim=False, bg="none"),
        "photospatial_mark_mono_black.svg": build_transparent_mark_svg(512, 228.0, "mono_black"),
        "photospatial_mark_mono_white.svg": build_transparent_mark_svg(512, 228.0, "mono_white"),
        "photospatial_logo_dark.svg": build_lockup_svg("horizontal", "dark", with_claim=True, bg=CARBON),
        "photospatial_logo_light.svg": build_lockup_svg("horizontal", "light", with_claim=True, bg=WHITE),
    }
    for name, content in svgs.items():
        (svg_dir / name).write_text(content, encoding="utf-8")

    drawable_dir = Path("app/src/main/res/drawable")
    drawable_dir.mkdir(parents=True, exist_ok=True)

    (drawable_dir / "ic_launcher_foreground.xml").write_text(
        build_android_vector_drawable(108.0, 108, scale=32.5, monochrome=False, seam_bg=CARBON, seam_width=1.4),
        encoding="utf-8",
    )
    (drawable_dir / "ic_launcher_monochrome.xml").write_text(
        build_android_vector_drawable(108.0, 108, scale=32.5, monochrome=True),
        encoding="utf-8",
    )
    (drawable_dir / "ic_launcher_background.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="108dp"\n'
        '    android:height="108dp"\n'
        '    android:viewportWidth="108"\n'
        '    android:viewportHeight="108">\n'
        '    <path\n'
        '        android:fillColor="#FF121212"\n'
        '        android:pathData="M0,0h108v108h-108z" />\n'
        '</vector>\n',
        encoding="utf-8",
    )
    (drawable_dir / "ic_splash_logo.xml").write_text(
        build_android_vector_drawable(288.0, 288, scale=86.0, monochrome=False, seam_bg=CARBON, seam_width=3.2),
        encoding="utf-8",
    )
    (drawable_dir / "ic_brand_mark.xml").write_text(
        build_android_vector_drawable(48.0, 48, scale=20.0, monochrome=False, seam_bg=CARBON, seam_width=0.9),
        encoding="utf-8",
    )

    render_png_with_convert(png_dir / "photospatial_mark_master_2048.png", 2048, 2048, "none", mode="color", scale_factor=1.36)
    render_png_with_convert(png_dir / "photospatial_play_store_512.png", 512, 512, CARBON, mode="color", scale_factor=1.32)
    render_png_with_convert(png_dir / "photospatial_icon_1024.png", 1024, 1024, CARBON, mode="color", scale_factor=1.32, rounded=True)
    render_png_with_convert(png_dir / "photospatial_splash_logo_512.png", 512, 512, "none", mode="color", scale_factor=0.95)
    render_png_with_convert(png_dir / "photospatial_logo_primary_dark.png", 1600, 440, CARBON, mode="color_dark", layout="horizontal", with_claim=True)
    render_png_with_convert(png_dir / "photospatial_logo_primary_light.png", 1600, 440, WHITE, mode="color_light", layout="horizontal", with_claim=True)
    render_png_with_convert(png_dir / "photospatial_logo_horizontal_transparent.png", 1600, 400, "none", mode="color_dark", layout="horizontal", with_claim=False)
    render_png_with_convert(png_dir / "photospatial_logo_vertical_dark.png", 900, 960, CARBON, mode="color_dark", layout="vertical", with_claim=True)
    render_png_with_convert(png_dir / "photospatial_logo_mono_black.png", 1600, 400, "none", mode="mono_black", layout="horizontal", with_claim=False)
    render_png_with_convert(png_dir / "photospatial_logo_mono_white.png", 1600, 400, "none", mode="mono_white", layout="horizontal", with_claim=False)

    src_icon = str(png_dir / "photospatial_play_store_512.png")
    res_dir = Path("app/src/main/res")
    for density, px in [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)]:
        mdir = res_dir / f"mipmap-{density}"
        mdir.mkdir(parents=True, exist_ok=True)
        out_sq = mdir / "ic_launcher.png"
        out_rd = mdir / "ic_launcher_round.png"
        subprocess.run([
            "convert", src_icon, "-resize", f"{px}x{px}!", f"PNG32:{out_sq}"
        ], check=True)
        radius = px // 2
        subprocess.run([
            "convert", src_icon, "-resize", f"{px}x{px}!",
            "(", "-size", f"{px}x{px}", "xc:none", "-fill", "white",
            "-draw", f"circle {radius},{radius} {radius},0", ")",
            "-alpha", "set", "-compose", "DstIn", "-composite",
            f"PNG32:{out_rd}",
        ], check=True)
        for old_webp in ["ic_launcher.webp", "ic_launcher_round.webp"]:
            wp = mdir / old_webp
            if wp.exists():
                wp.unlink()

    print("All 15 PhotoSpatial brand assets and Android launcher resources regenerated successfully.")


if __name__ == "__main__":
    main()
