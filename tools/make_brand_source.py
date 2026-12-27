#!/usr/bin/env python3
"""Draw the 365 Connect logo and write the vector brand files.

Outputs:
  app/branding/logo.png                      lime tile with the black 365 mark
  shared/.../drawable/ic_zed_glyph.xml       white 365 mark (tintable)
  shared/.../drawable/ic_zed_mark.xml        lime tile with the black 365 mark
  desktop/icons/zedsecure.svg                same tile as SVG

Run from the repository root:  python3 tools/make_brand_source.py
"""
import re
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
FONT = Path("/tmp/fonts/Rajdhani-Bold.ttf")
LIME = (203, 242, 75, 255)
INK = (21, 23, 11, 255)
ZX, ZY, ZW, ZH = 98.5, 111.0, 315.0, 136.25

RES = ROOT / "app" / "src" / "main" / "res"
COMPOSE = ROOT / "shared" / "src" / "commonMain" / "composeResources" / "drawable"
DESKTOP = ROOT / "desktop" / "icons"
BRANDING = ROOT / "app" / "branding"


def build_path():
    from fontTools.pens.qu2cuPen import Qu2CuPen
    from fontTools.pens.recordingPen import RecordingPen
    from fontTools.ttLib import TTFont

    font = TTFont(FONT)
    glyph_set = font.getGlyphSet()
    cmap = font.getBestCmap()
    hmtx = font["hmtx"]
    ops = []
    x = 0.0
    for ch in "365":
        name = cmap[ord(ch)]
        pen = RecordingPen()
        glyph_set[name].draw(Qu2CuPen(pen, max_err=0.3, all_cubic=True))
        for op, args in pen.value:
            ops.append((op, [(px + x, py) for px, py in args]))
        x += hmtx[name][0] - 0.02 * font["head"].unitsPerEm

    shear = 0.16
    xs = [px - shear * py for _, pts in ops for px, py in pts]
    ys = [py for _, pts in ops for px, py in pts]
    x0, x1, y0, y1 = min(xs), max(xs), min(ys), max(ys)
    s = ZW / (x1 - x0)

    def pt(p):
        px, py = p
        return ((px - shear * py - x0) * s + ZX, (y1 - py) * s + ZY)

    subpaths, cur = [], []
    for op, pts in ops:
        if op == "moveTo":
            if cur:
                subpaths.append(cur)
            cur = [pt(pts[0])]
        elif op == "lineTo":
            cur.append(pt(pts[0]))
        elif op == "curveTo":
            p0 = cur[-1]
            c1, c2, p3 = (pt(p) for p in pts)
            for i in range(1, 13):
                t = i / 12
                u = 1 - t
                cur.append(
                    (
                        u * u * u * p0[0] + 3 * u * u * t * c1[0] + 3 * u * t * t * c2[0] + t * t * t * p3[0],
                        u * u * u * p0[1] + 3 * u * u * t * c1[1] + 3 * u * t * t * c2[1] + t * t * t * p3[1],
                    )
                )
        elif op == "closePath":
            if cur:
                subpaths.append(cur)
            cur = []
    if cur:
        subpaths.append(cur)
    return ops, subpaths, s


def vector_data(ops, scale, dx, dy):
    parts = []
    for op, pts in ops:
        if op == "moveTo":
            a = pts[0]
            parts.append(f"M{(a[0] - ZX) * scale + dx:.2f} {(a[1] - ZY) * scale + dy:.2f}")
        elif op == "lineTo":
            a = pts[0]
            parts.append(f"L{(a[0] - ZX) * scale + dx:.2f} {(a[1] - ZY) * scale + dy:.2f}")
        elif op == "curveTo":
            parts.append(
                "C"
                + " ".join(f"{(p[0] - ZX) * scale + dx:.2f} {(p[1] - ZY) * scale + dy:.2f}" for p in pts)
            )
        else:
            parts.append("Z")
    return " ".join(parts)


def mark_mask(subpaths, size, width_frac):
    ss = 4
    canvas = size * ss
    mark_w = width_frac * canvas
    s = mark_w / ZW
    off_x = (canvas - mark_w) / 2
    off_y = (canvas - ZH * s) / 2
    out = Image.new("1", (canvas, canvas), 0)
    for sp in subpaths:
        layer = Image.new("1", (canvas, canvas), 0)
        ImageDraw.Draw(layer).polygon(
            [((px - ZX) * s + off_x, (py - ZY) * s + off_y) for px, py in sp], fill=1
        )
        out = ImageChops.logical_xor(out, layer)
    return out.resize((size, size), Image.LANCZOS)


def main() -> None:
    ops, subpaths, _ = build_path()

    BRANDING.mkdir(parents=True, exist_ok=True)
    tile = Image.new("RGBA", (1024, 1024), (0, 0, 0, 0))
    ImageDraw.Draw(tile).rounded_rectangle((0, 0, 1023, 1023), radius=228, fill=LIME)
    mask = mark_mask(subpaths, 1024, 0.68)
    ink = Image.new("RGBA", (1024, 1024), INK)
    tile.paste(ink, (0, 0), mask)
    tile.save(BRANDING / "logo.png")

    COMPOSE.mkdir(parents=True, exist_ok=True)
    glyph_scale = 512 / ZW
    Compose_path = vector_data(ops, glyph_scale, 0.0, (512 - ZH * glyph_scale) / 2)
    (COMPOSE / "ic_zed_glyph.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="24dp"\n'
        '    android:height="24dp"\n'
        '    android:viewportWidth="512"\n'
        '    android:viewportHeight="512">\n'
        f'    <path android:fillColor="#FFFFFFFF" android:pathData="{Compose_path}" />\n'
        "</vector>\n"
    )
    (COMPOSE / "ic_zed_mark.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="512dp"\n'
        '    android:height="512dp"\n'
        '    android:viewportWidth="512"\n'
        '    android:viewportHeight="512">\n'
        '    <path android:fillColor="#FFCBF24B" android:pathData="M112,0 L400,0 A112,112 0 0 1 512,112 '
        'L512,400 A112,112 0 0 1 400,512 L112,512 A112,112 0 0 1 0,400 L0,112 A112,112 0 0 1 112,0 Z" />\n'
        f'    <path android:fillColor="#FF15170B" android:pathData="{vector_data(ops, 512 * 0.68 / ZW, 512 * 0.16, 512 * 0.16 + (512 - 512 * 0.68 * ZH / ZW) / 2)}" />\n'
        "</vector>\n"
    )

    DESKTOP.mkdir(parents=True, exist_ok=True)
    svg_mark = vector_data(ops, 512 * 0.68 / ZW, 512 * 0.16, 512 * 0.16 + (512 - 512 * 0.68 * ZH / ZW) / 2)
    (DESKTOP / "zedsecure.svg").write_text(
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">\n'
        f'  <path fill="#CBF24B" d="M112,0 L400,0 A112,112 0 0 1 512,112 L512,400 A112,112 0 0 1 400,512 '
        'L112,512 A112,112 0 0 1 0,400 L0,112 A112,112 0 0 1 112,0 Z"/>\n'
        f'  <path fill="#15170B" d="{svg_mark}"/>\n'
        "</svg>\n"
    )

    (BRANDING / "mark.path").write_text(vector_data(ops, 1.0, 0.0, 0.0) + "\n")

    banner_scale = 0.78
    banner_dx = (320 - ZW * banner_scale) / 2
    banner_dy = (180 - ZH * banner_scale) / 2
    (RES / "drawable" / "tv_banner.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="320dp"\n'
        '    android:height="180dp"\n'
        '    android:viewportWidth="320"\n'
        '    android:viewportHeight="180">\n'
        '    <path android:fillColor="#CBF24B" android:pathData="M0,0h320v180h-320z" />\n'
        f'    <path android:fillColor="#15170B" android:pathData="{vector_data(ops, banner_scale, banner_dx, banner_dy)}" />\n'
        "</vector>\n"
    )

    # Patch the shared vector constant.
    icons = ROOT / "shared/src/commonMain/kotlin/dev/cluvex/zedsecure/ui/glass/GlassIcons.kt"
    src = icons.read_text()
    src = re.sub(
        r'    const val ZedMark = "[^"]*"',
        '    const val ZedMark = "' + vector_data(ops, 1.0, 0.0, 0.0) + '"',
        src,
    )
    icons.write_text(src)
    print("brand source written")


if __name__ == "__main__":
    main()
