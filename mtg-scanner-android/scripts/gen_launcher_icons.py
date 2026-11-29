#!/usr/bin/env python3
"""Generate every Android icon bitmap from the chosen source tile.

Source: docs/assets/icon-lab-phone/phone-icon-25-phone-fan-viewfinder.png
(the owner-chosen identity tile: indigo->violet gradient, viewfinder brackets,
card fan). This script produces the complete expected-dimension set:

  mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png        48/72/96/144/192 px, opaque
  mipmap-{...}/ic_launcher_round.png                             48/72/96/144/192 px, circle mask
  drawable-nodpi/ic_launcher_background.png                      432 px (108dp @ xxxhdpi) gradient sampled from source
  drawable-nodpi/ic_launcher_foreground.png                      432 px artwork, edge to edge, alpha kept
  drawable-nodpi/app_logo.png                                    512 px, splash tile

Prep: crop to the alpha bbox, square it, trim ~1.2% of the edge (kills stray
specks the icon lab left outside the squircle). Legacy squares are flattened
onto the average corner color; round variants get a 4x supersampled circle.

Usage:
  python3 -m venv /tmp/opencode/icons-venv && /tmp/opencode/icons-venv/bin/pip install pillow
  /tmp/opencode/icons-venv/bin/python scripts/gen_launcher_icons.py
"""
from pathlib import Path

from PIL import Image, ImageDraw

REPO = Path(__file__).resolve().parents[2]
SOURCE = REPO / "docs/assets/icon-lab-phone/phone-icon-25-phone-fan-viewfinder.png"
RES = Path(__file__).resolve().parents[1] / "app/src/main/res"

DENSITIES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
ADAPTIVE_PX = 432  # 108dp canvas at xxxhdpi, matching the existing nodpi convention
LOGO_PX = 512


def prepare_tile() -> Image.Image:
    """Alpha bbox crop -> centered square -> 1.2% edge trim."""
    img = Image.open(SOURCE).convert("RGBA")
    box = img.getbbox()
    img = img.crop(box)
    w, h = img.size
    side = min(w, h)
    left, top = (w - side) // 2, (h - side) // 2
    img = img.crop((left, top, left + side, top + side))
    inset = int(side * 0.012)
    img = img.crop((inset, inset, side - inset, side - inset))
    return img


def corner_colors(tile: Image.Image):
    """Sample the gradient near the four corners (inset 6%: inside the squircle)."""
    s = tile.size[0]
    k = int(s * 0.06)
    pts = [(k, k), (s - k, k), (k, s - k), (s - k, s - k)]
    rgb = [tile.getpixel(p)[:3] for p in pts]
    tl, tr, bl, br = rgb
    return tl, tr, bl, br


def flattened(tile: Image.Image, size: int, bgcolor) -> Image.Image:
    """Resize to `size`, composite onto the opaque background (legacy square)."""
    resized = tile.resize((size, size), Image.LANCZOS)
    base = Image.new("RGBA", (size, size), (*bgcolor, 255))
    return Image.alpha_composite(base, resized)


def circle_masked(art: Image.Image) -> Image.Image:
    """4x supersampled circle mask, downsampled with LANCZOS for a clean AA edge."""
    s = art.size[0]
    big = s * 4
    mask = Image.new("L", (big, big), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, big - 1, big - 1), fill=255)
    mask = mask.resize((s, s), Image.LANCZOS)
    out = art.copy()
    out.putalpha(mask)
    return out


def gradient_background(tl, tr, bl, br) -> Image.Image:
    """Bilinear 4-corner gradient: 2x2 swatch upscaled to the adaptive canvas."""
    small = Image.new("RGB", (2, 2))
    small.putpixel((0, 0), tl)
    small.putpixel((1, 0), tr)
    small.putpixel((0, 1), bl)
    small.putpixel((1, 1), br)
    return small.resize((ADAPTIVE_PX, ADAPTIVE_PX), Image.BILINEAR)


def main():
    tile = prepare_tile()
    tl, tr, bl, br = corner_colors(tile)
    flat_bg = tuple(sum(c[i] for c in (tl, tr, bl, br)) // 4 for i in range(3))

    saved = []
    for bucket, px in DENSITIES.items():
        square = flattened(tile, px, flat_bg).convert("RGB")
        path = RES / f"mipmap-{bucket}" / "ic_launcher.png"
        square.save(path)
        saved.append((path, square.size))

        round_icon = circle_masked(flattened(tile, px, flat_bg))
        path = RES / f"mipmap-{bucket}" / "ic_launcher_round.png"
        round_icon.save(path)
        saved.append((path, round_icon.size))

    foreground = tile.resize((ADAPTIVE_PX, ADAPTIVE_PX), Image.LANCZOS)
    path = RES / "drawable-nodpi" / "ic_launcher_foreground.png"
    foreground.save(path)
    saved.append((path, foreground.size))

    background = gradient_background(tl, tr, bl, br)
    path = RES / "drawable-nodpi" / "ic_launcher_background.png"
    background.save(path)
    saved.append((path, background.size))

    logo = flattened(tile, LOGO_PX, (255, 255, 255)).convert("RGB")
    path = RES / "drawable-nodpi" / "app_logo.png"
    logo.save(path)
    saved.append((path, logo.size))

    print(f"source: {SOURCE.name} {Image.open(SOURCE).size[0]}x{Image.open(SOURCE).size[1]}")
    print(f"corner colors rgba: TL{tl} TR{tr} BL{bl} BR{br} -> flat bg {flat_bg}")
    for p, size in saved:
        print(f"{p.relative_to(REPO)}  {size[0]}x{size[1]}")


if __name__ == "__main__":
    main()
