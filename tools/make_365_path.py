#!/usr/bin/env python3
"""Build the "365" vector path and every brand image for 365 Connect.

The path fits the same 315x290 box at (98.5, 111) that the old Z mark used,
so the glass and neon effects keep their geometry.

Run from the repository root:  python3 tools/make_365_path.py
Prints the path string that goes into GlassIcons.ZedMark.
"""
from pathlib import Path

from fontTools.pens.qu2cuPen import Qu2CuPen
from fontTools.pens.recordingPen import RecordingPen
from fontTools.ttLib import TTFont

ZX, ZY, ZW = 98.5, 111.0, 315.0
ZH = 0.0  # set from the glyph aspect at run time
SHEAR = 0.16  # italic lean
TRACK = -0.02  # tighten the gap between digits
FONT_PATH = Path("/tmp/fonts/Rajdhani-Bold.ttf")


def cubic_ops(font: TTFont, text: str):
    glyph_set = font.getGlyphSet()
    cmap = font.getBestCmap()
    hmtx = font["hmtx"]
    out = []
    x = 0.0
    for ch in text:
        name = cmap[ord(ch)]
        pen = RecordingPen()
        glyph_set[name].draw(Qu2CuPen(pen, max_err=0.3, all_cubic=True))
        for op, args in pen.value:
            out.append((op, [(px + x, py) for px, py in args]))
        x += hmtx[name][0] + TRACK * font["head"].unitsPerEm
    return out


def fit(ops):
    xs, ys = [], []
    for _, pts in ops:
        for px, py in pts:
            xs.append(px - SHEAR * py)
            ys.append(py)
    x0, x1 = min(xs), max(xs)
    y0, y1 = min(ys), max(ys)
    s = ZW / (x1 - x0)
    return x0, y1, s, ZX, ZY


def to_path(ops) -> str:
    x0, y1, s, ox, oy = fit(ops)

    def pt(p):
        px, py = p
        nx = (px - SHEAR * py - x0) * s + ox
        ny = (y1 - py) * s + oy
        return f"{round(nx, 2):.2f},{round(ny, 2):.2f}"

    parts = []
    for op, pts in ops:
        if op == "moveTo":
            parts.append("M" + pt(pts[0]))
        elif op == "lineTo":
            parts.append("L" + pt(pts[0]))
        elif op == "curveTo":
            parts.append("C" + " ".join(pt(p) for p in pts))
        elif op == "qCurveTo":
            raise SystemExit("quadratic left in the recording")
        elif op == "closePath":
            parts.append("Z")
    return " ".join(parts)


def main() -> None:
    font = TTFont(FONT_PATH)
    ops = cubic_ops(font, "365")
    xs, ys = [], []
    for _, pts in ops:
        for px, py in pts:
            xs.append(px - SHEAR * py)
            ys.append(py)
    height = ZW * (max(ys) - min(ys)) / (max(xs) - min(xs))
    print(to_path(ops))
    print(f"# ZX={ZX} ZY={ZY} ZW={ZW} ZH={round(height, 2)}")


if __name__ == "__main__":
    main()
