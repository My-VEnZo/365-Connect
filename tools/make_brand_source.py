#!/usr/bin/env python3
"""Draw the 365 Connect brand mark and write every brand file.

The mark is built from the flat, slanted "365" of the 365 Connect icon: bold
geometric digits with 45-degree cuts. The same geometry is used for the
launcher icon, the status-bar / notification icon, the in-app glass mark, the
TV banner and the desktop icons, so they all match.

Outputs:
  app/branding/logo.png                      lime tile with the black 365 mark
  app/branding/mark.path                     the mark path (unit space)
  shared/.../drawable/ic_zed_glyph.xml       white 365 mark (tintable)
  shared/.../drawable/ic_zed_mark.xml        lime tile with the black 365 mark
  app/.../drawable/ic_tile_zed.xml           white 365 mark (notification, tile)
  app/.../drawable/ic_launcher_foreground.xml
  app/.../drawable/ic_launcher_monochrome.xml
  app/.../drawable/tv_banner.xml
  desktop/icons/365connect.svg

Run from the repository root:  python3 tools/make_brand_source.py
Then run tools/make_brand_assets.py for the PNG launcher icons.
"""
import re
from pathlib import Path

from PIL import Image, ImageDraw
from shapely.geometry import Polygon
from shapely.ops import unary_union

ROOT = Path(__file__).resolve().parent.parent
LIME = (203, 242, 75, 255)
INK = (21, 23, 11, 255)

RES = ROOT / "app" / "src" / "main" / "res"
COMPOSE = ROOT / "shared" / "src" / "commonMain" / "composeResources" / "drawable"
DESKTOP = ROOT / "desktop" / "icons"
BRANDING = ROOT / "app" / "branding"
GLASS_Z = ROOT / "shared/src/commonMain/kotlin/dev/cluvex/zedsecure/ui/glass/GlassZ.kt"
GLASS_ICONS = ROOT / "shared/src/commonMain/kotlin/dev/cluvex/zedsecure/ui/glass/GlassIcons.kt"

UNIT_H = 110.0
UNIT_W = 100.0
STROKE = 26.0
GAP = 18.0
SHEAR = 0.22


def bars(ch: str):
    """Flat bars that make one digit, in unit space (top-left origin)."""
    w, t = UNIT_W, STROKE
    top = (0, 0, w, t)
    mid = (0, 42, w, 68)
    bot = (0, 84, w, 110)
    right_lo = (w - t, 68, w, 110)
    left = (0, 0, t, 110)
    left_hi = (0, 0, t, 68)
    if ch == "3":
        # The middle arm reaches past the other two, as in the 365 icon.
        reach = 14.0
        return [top, (w - t + reach, 0, w + reach, 44), (8, 40, w + reach, 70), (w - t, 66, w, 110), bot]
    if ch == "6":
        return [left, top, mid, (w - t, 42, w, 110), bot]
    if ch == "5":
        return [top, left_hi, mid, (w - t, 42, w, 110), bot]
    raise ValueError(ch)


def shear(px: float, py: float):
    return px + SHEAR * py, py


def digit_polygon(ch: str, offset: float) -> Polygon:
    parts = []
    for x0, y0, x1, y1 in bars(ch):
        pts = [shear(offset + x0, y0), shear(offset + x1, y0), shear(offset + x1, y1), shear(offset + x0, y1)]
        parts.append(Polygon(pts))
    return unary_union(parts)


def mark_geometry():
    shapes = []
    x = 0.0
    for ch in "365":
        shapes.append(digit_polygon(ch, x))
        x += UNIT_W + GAP
    shape = unary_union(shapes)
    minx, miny, maxx, maxy = shape.bounds
    return shape, minx, miny, maxx - minx, maxy - miny


def rings(shape, scale: float, dx: float, dy: float, ox: float, oy: float):
    polys = [shape] if shape.geom_type == "Polygon" else list(shape.geoms)
    out = []
    for poly in polys:
        for ring in [poly.exterior, *poly.interiors]:
            pts = list(ring.coords)[:-1]
            d = "M" + " ".join(
                ("L" if i else "") + f"{(px - ox) * scale + dx:.2f} {(py - oy) * scale + dy:.2f}"
                for i, (px, py) in enumerate(pts)
            ) + " Z"
            out.append(d)
    return " ".join(out)


def main() -> None:
    shape, ox, oy, mark_w, mark_h = mark_geometry()

    BRANDING.mkdir(parents=True, exist_ok=True)
    COMPOSE.mkdir(parents=True, exist_ok=True)
    DESKTOP.mkdir(parents=True, exist_ok=True)

    # Launcher tile: lime rounded square with the black mark, as in the icon.
    size = 1024
    tile = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(tile).rounded_rectangle((0, 0, size - 1, size - 1), radius=int(size * 0.22), fill=LIME)
    art_w = int(size * 0.86)
    art_h = int(art_w * mark_h / mark_w)
    mask = Image.new("L", (art_w, art_h), 0)
    mdraw = ImageDraw.Draw(mask)
    s = art_w / mark_w
    for poly in ([shape] if shape.geom_type == "Polygon" else list(shape.geoms)):
        for index, ring in enumerate([poly.exterior, *poly.interiors]):
            pts = [((px - ox) * s, (py - oy) * s) for px, py in list(ring.coords)[:-1]]
            mdraw.polygon(pts, fill=255 if index == 0 else 0)
    ink = Image.new("RGBA", (art_w, art_h), INK)
    tile.paste(ink, ((size - art_w) // 2, (size - art_h) // 2), mask)
    tile.save(BRANDING / "logo.png")
    tile.resize((512, 512), Image.LANCZOS).save(COMPOSE / "brand_logo.png")

    # Unit-space path (matches the GlassZ constants).
    unit_path = rings(shape, 1.0, 0.0, 0.0, ox, oy)
    (BRANDING / "mark.path").write_text(unit_path + "\n")

    def glyph(size_px: float, pad: float, fill: str, width: int = 0, height: int = 0) -> str:
        scale = size_px * (1 - 2 * pad) / mark_w
        dx = (size_px - mark_w * scale) / 2
        dy = (size_px - mark_h * scale) / 2
        return (
            '<?xml version="1.0" encoding="utf-8"?>\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{width or size_px:.0f}dp"\n'
            f'    android:height="{height or width or size_px:.0f}dp"\n'
            f'    android:viewportWidth="{size_px:.0f}"\n'
            f'    android:viewportHeight="{size_px:.0f}">\n'
            f'    <path android:fillColor="{fill}" android:pathData="{rings(shape, scale, dx, dy, ox, oy)}" />\n'
            "</vector>\n"
        )

    (COMPOSE / "ic_zed_glyph.xml").write_text(glyph(512, 0.06, "#FFFFFFFF", 24))
    (RES / "drawable" / "ic_tile_zed.xml").write_text(glyph(512, 0.04, "#FFFFFFFF", 24))
    (RES / "drawable" / "ic_launcher_foreground.xml").write_text(glyph(512, 0.19, "#FF15170B", 108))
    (RES / "drawable" / "ic_launcher_monochrome.xml").write_text(glyph(512, 0.19, "#FFFFFFFF", 108))

    # Lime tile with the black mark (in-app brand image).
    mark = rings(shape, 512 * 0.68 / mark_w, 512 * 0.16, 512 * 0.16 + (512 - 512 * 0.68 * mark_h / mark_w) / 2, ox, oy)
    (COMPOSE / "ic_zed_mark.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="512dp"\n'
        '    android:height="512dp"\n'
        '    android:viewportWidth="512"\n'
        '    android:viewportHeight="512">\n'
        '    <path android:fillColor="#FFCBF24B" android:pathData="M112,0 L400,0 A112,112 0 0 1 512,112 '
        'L512,400 A112,112 0 0 1 400,512 L112,512 A112,112 0 0 1 0,400 L0,112 A112,112 0 0 1 112,0 Z" />\n'
        f'    <path android:fillColor="#FF15170B" android:pathData="{mark}" />\n'
        "</vector>\n"
    )

    # TV banner.
    bw, bh = 320.0, 180.0
    bscale = (bw * 0.78) / mark_w
    (RES / "drawable" / "tv_banner.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="320dp"\n'
        '    android:height="180dp"\n'
        '    android:viewportWidth="320"\n'
        '    android:viewportHeight="180">\n'
        '    <path android:fillColor="#CBF24B" android:pathData="M0,0h320v180h-320z" />\n'
        f'    <path android:fillColor="#15170B" android:pathData="'
        f'{rings(shape, bscale, (bw - mark_w * bscale) / 2, (bh - mark_h * bscale) / 2, ox, oy)}" />\n'
        "</vector>\n"
    )

    # Desktop icon: same tile, as SVG and PNG.
    svg = (
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">\n'
        '  <path fill="#CBF24B" d="M112,0 L400,0 A112,112 0 0 1 512,112 L512,400 A112,112 0 0 1 400,512 '
        'L112,512 A112,112 0 0 1 0,400 L0,112 A112,112 0 0 1 112,0 Z"/>\n'
        f'  <path fill="#15170B" d="{mark}"/>\n'
        "</svg>\n"
    )
    (DESKTOP / "365connect.svg").write_text(svg)
    shutil_copy = tile.resize((512, 512), Image.LANCZOS)
    shutil_copy.save(DESKTOP / "365connect.png")

    # Patch the shared vector constant.
    icons = GLASS_ICONS.read_text()
    icons = re.sub(r'    const val ZedMark = "[^"]*"', '    const val ZedMark = "' + unit_path + '"', icons)
    GLASS_ICONS.write_text(icons)

    # Patch the GlassZ mark box so the glyph fills its frame exactly.
    gz = GLASS_Z.read_text()
    gz = re.sub(r"private const val ZX = [-0-9.]+f", f"private const val ZX = {ox:.2f}f", gz)
    gz = re.sub(r"private const val ZY = [-0-9.]+f", f"private const val ZY = {oy:.2f}f", gz)
    gz = re.sub(r"private const val ZW = [-0-9.]+f", f"private const val ZW = {mark_w:.2f}f", gz)
    gz = re.sub(r"private const val ZH = [-0-9.]+f", f"private const val ZH = {mark_h:.2f}f", gz)
    GLASS_Z.write_text(gz)

    print(f"brand source written: mark {mark_w:.2f} x {mark_h:.2f} at {ox:.2f},{oy:.2f}")


if __name__ == "__main__":
    main()
