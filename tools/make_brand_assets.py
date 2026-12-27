#!/usr/bin/env python3
"""Build every 365 Connect launcher and in-app image from app/branding/logo.png.

Run from the repository root:  python3 tools/make_brand_assets.py
"""
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "app" / "branding" / "logo.png"
RES = ROOT / "app" / "src" / "main" / "res"
COMPOSE = ROOT / "shared" / "src" / "commonMain" / "composeResources" / "drawable"

# density -> legacy icon px, adaptive foreground px (108dp canvas, art at 72%)
DENSITIES = {
    "mdpi": (48, 108),
    "hdpi": (72, 162),
    "xhdpi": (96, 216),
    "xxhdpi": (144, 324),
    "xxxhdpi": (192, 432),
}


def round_mask(size: int) -> Image.Image:
    mask = Image.new("L", (size, size), 0)
    from PIL import ImageDraw

    ImageDraw.Draw(mask).ellipse((0, 0, size - 1, size - 1), fill=255)
    return mask


def scaled(img: Image.Image, size: int) -> Image.Image:
    return img.resize((size, size), Image.LANCZOS)


def main() -> None:
    logo = Image.open(SRC).convert("RGBA")
    if logo.width != logo.height:
        side = min(logo.width, logo.height)
        logo = logo.crop(
            (
                (logo.width - side) // 2,
                (logo.height - side) // 2,
                (logo.width + side) // 2,
                (logo.height + side) // 2,
            )
        )

    for density, (legacy, fg) in DENSITIES.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)
        for old in folder.glob("ic_launcher*"):
            old.unlink()

        icon = scaled(logo, legacy)
        icon.save(folder / "ic_launcher.png")

        rounded = icon.copy()
        rounded.putalpha(round_mask(legacy))
        rounded.save(folder / "ic_launcher_round.png")

        canvas = Image.new("RGBA", (fg, fg), (0, 0, 0, 0))
        art = scaled(logo, int(fg * 0.72))
        offset = (fg - art.width) // 2
        canvas.paste(art, (offset, offset), art)
        canvas.save(folder / "ic_launcher_fg.png")

        mono = Image.new("RGBA", (fg, fg), (0, 0, 0, 0))
        silhouette = Image.new("RGBA", art.size, (255, 255, 255, 0))
        silhouette.putalpha(art.getchannel("A"))
        mono.paste(silhouette, (offset, offset), silhouette)
        mono.save(folder / "ic_launcher_mono.png")

    COMPOSE.mkdir(parents=True, exist_ok=True)
    scaled(logo, 512).save(COMPOSE / "brand_logo.png")
    print("brand assets written")


if __name__ == "__main__":
    main()
