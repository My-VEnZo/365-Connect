#!/usr/bin/env python3
"""Build every 365 Connect image from the uploaded art.

Inputs (replace these files to change the brand):
  app/branding/logo.png    the app icon: lime tile with the black 365 mark
  app/branding/mark.png    the 365 mark used on the connect screen (neon art)

Outputs:
  app/src/main/res/mipmap-*/ic_launcher*.png   launcher icons
  app/src/main/res/drawable-nodpi/ic_mark_365.png  white mark for the status bar
  shared/.../composeResources/drawable/brand_logo.png   in-app logo
  shared/.../composeResources/drawable/brand_mark.png   in-app 365 mark (transparent)
  desktop/icons/365connect.png|.ico|.icns       desktop icons

Run from the repository root:  python3 tools/make_brand_assets.py
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
BRAND = ROOT / "app" / "branding"
RES = ROOT / "app" / "src" / "main" / "res"
NODPI = RES / "drawable-nodpi"
COMPOSE = ROOT / "shared" / "src" / "commonMain" / "composeResources" / "drawable"
DESKTOP = ROOT / "desktop" / "icons"

DENSITIES = {
    "mdpi": (48, 108),
    "hdpi": (72, 162),
    "xhdpi": (96, 216),
    "xxhdpi": (144, 324),
    "xxxhdpi": (192, 432),
}


def square(img: Image.Image) -> Image.Image:
    if img.width == img.height:
        return img
    side = min(img.width, img.height)
    return img.crop(
        (
            (img.width - side) // 2,
            (img.height - side) // 2,
            (img.width + side) // 2,
            (img.height + side) // 2,
        )
    )


def trim(img: Image.Image) -> Image.Image:
    """Cut the transparent border so the art fills the square edge to edge."""
    box = img.getchannel("A").getbbox()
    art = img.crop(box) if box else img
    return square(art)


def round_mask(size: int) -> Image.Image:
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size - 1, size - 1), fill=255)
    return mask


def scaled(img: Image.Image, size: int) -> Image.Image:
    return img.resize((size, size), Image.LANCZOS)


def keyed(img: Image.Image) -> Image.Image:
    """Neon art on black: use brightness as alpha so the black drops out."""
    img = img.convert("RGBA")
    rgb = img.convert("RGB")
    alpha = rgb.convert("L")
    out = rgb.convert("RGBA")
    out.putalpha(alpha)
    # Trim the empty border.
    box = out.getbbox()
    return out.crop(box) if box else out


def mark_alpha(mark: Image.Image, size: int, color: tuple[int, int, int, int]) -> Image.Image:
    art = mark.copy()
    art.thumbnail((size, size), Image.LANCZOS)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    solid = Image.new("RGBA", art.size, color)
    out.paste(solid, ((size - art.width) // 2, (size - art.height) // 2), art.getchannel("A"))
    return out


FONT = RES / "font" / "interdisplay_bold.ttf"


def wordmark(size: int) -> Image.Image:
    """Plain white "365" used as the status-bar / notification icon."""
    font = ImageFont.truetype(str(FONT), int(size * 0.86))
    probe = Image.new("L", (size * 4, size * 2), 0)
    ImageDraw.Draw(probe).text((size, size), "365", font=font, fill=255)
    box = probe.getbbox()
    art = probe.crop(box)
    art.thumbnail((int(size * 0.92), int(size * 0.7)), Image.LANCZOS)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    solid = Image.new("RGBA", art.size, (255, 255, 255, 255))
    out.paste(solid, ((size - art.width) // 2, (size - art.height) // 2), art)
    return out


def main() -> None:
    logo = trim(Image.open(BRAND / "logo.png").convert("RGBA"))
    mark = keyed(Image.open(BRAND / "mark.png"))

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

        # Full-bleed foreground: the logo fills the whole adaptive canvas,
        # so the launcher never shows a dark plate around it.
        canvas = Image.new("RGBA", (fg, fg), (0, 0, 0, 0))
        canvas.paste(scaled(logo, fg), (0, 0), scaled(logo, fg))
        canvas.save(folder / "ic_launcher_fg.png")

        mark_alpha(mark, int(fg * 0.72), (255, 255, 255, 255)).save(folder / "ic_launcher_mono.png")

    NODPI.mkdir(parents=True, exist_ok=True)
    wordmark(144).save(NODPI / "ic_mark_365.png")

    COMPOSE.mkdir(parents=True, exist_ok=True)
    scaled(logo, 512).save(COMPOSE / "brand_logo.png")
    big = mark.copy()
    if big.width > 1200:
        big.thumbnail((1200, 1200), Image.LANCZOS)
    big.save(COMPOSE / "brand_mark.png")

    DESKTOP.mkdir(parents=True, exist_ok=True)
    scaled(logo, 512).save(DESKTOP / "365connect.png")
    scaled(logo, 256).save(
        DESKTOP / "365connect.ico",
        sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)],
    )
    try:
        scaled(logo, 1024).save(
            DESKTOP / "365connect.icns",
            append_images=[scaled(logo, s) for s in (16, 32, 64, 128, 256, 512)],
        )
    except Exception as exc:  # pragma: no cover - platform dependent
        print("icns skipped:", exc)

    print("brand assets written")


if __name__ == "__main__":
    main()
