#!/usr/bin/env python3
"""Generate every Android icon bitmap from the chosen source tile.

Source: docs/assets/icon-lab-phone/phone-icon-25-phone-fan-viewfinder.png
Produces:
  - mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png        48/72/96/144/192 px, opaque
  - mipmap-{...}/ic_launcher_round.png                             48/72/96/144/192 px, circle mask
  - drawable-nodpi/ic_launcher_background.png                      432 px (108dp @ xxxhdpi) gradient
  - drawable-nodpi/ic_launcher_foreground.png                      432 px artwork inside 66dp safe zone
  - drawable-nodpi/app_logo.png                                    512 px, clean squircle splash tile

Safe-zone math:
  Android adaptive icons use a 108dp canvas (432px @ xxxhdpi) where the circular
  launcher mask exposes only the central 66dp (264px) safe zone. The source tile's
  white viewfinder brackets extend close to the edge of the original squircle, so
  we trim the outer ~3.2% squircle outline artifact and scale the artwork to
  248x248 px centered inside the 432x432 foreground canvas (and 74% inside the
  round legacy icon) so all 4 viewfinder brackets stay crisp and unclipped.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

REPO = Path(__file__).resolve().parents[2]
SOURCE = REPO / "docs/assets/icon-lab-phone/phone-icon-25-phone-fan-viewfinder.png"
RES = Path(__file__).resolve().parents[1] / "app/src/main/res"

DENSITIES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
ADAPTIVE_PX = 432
SAFE_ZONE_ART_PX = 224  # clear margin inside 66dp (264px) circular launcher mask
LOGO_PX = 512


def prepare_clean_tile() -> tuple[Image.Image, tuple[tuple[int, int, int], ...]]:
    """Crop source to square and mask out the outer squircle outline artifact."""
    img = Image.open(SOURCE).convert("RGBA")
    img = img.crop(img.getbbox())
    w, h = img.size
    side = min(w, h)
    left, top = (w - side) // 2, (h - side) // 2
    sq = img.crop((left, top, left + side, top + side))

    # Sample corner gradient colors safely inside the squircle (8% inset)
    k = int(side * 0.08)
    corners = (
        sq.getpixel((k, k))[:3],
        sq.getpixel((side - k, k))[:3],
        sq.getpixel((k, side - k))[:3],
        sq.getpixel((side - k, side - k))[:3],
    )

    # Mask out the outer 3.2% border where the original generated squircle rim lives
    # while keeping all viewfinder brackets (which start around 5-8% inset).
    inset = int(side * 0.032)
    radius = int(side * 0.21)
    mask = Image.new("L", (side, side), 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        (inset, inset, side - inset, side - inset),
        radius=radius,
        fill=255,
    )
    mask = mask.filter(ImageFilter.GaussianBlur(radius=1.5))

    clean = sq.copy()
    # Combine existing alpha with clean squircle interior mask
    orig_alpha = clean.getchannel("A")
    combined_alpha = Image.composite(mask, Image.new("L", (side, side), 0), orig_alpha)
    clean.putalpha(combined_alpha)
    return clean, corners


def gradient_background(corners, size: int) -> Image.Image:
    """Bilinear 4-corner gradient upscaled to `size`."""
    tl, tr, bl, br = corners
    small = Image.new("RGB", (2, 2))
    small.putpixel((0, 0), tl)
    small.putpixel((1, 0), tr)
    small.putpixel((0, 1), bl)
    small.putpixel((1, 1), br)
    return small.resize((size, size), Image.BILINEAR).convert("RGBA")


def centered_composite(
    tile: Image.Image,
    corners,
    canvas_px: int,
    art_px: int,
    with_background: bool,
) -> Image.Image:
    """Place `tile` scaled to `art_px` centered on either gradient or transparent canvas."""
    base = gradient_background(corners, canvas_px) if with_background else Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    scaled = tile.resize((art_px, art_px), Image.LANCZOS)
    offset = (canvas_px - art_px) // 2
    base.alpha_composite(scaled, dest=(offset, offset))
    return base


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


def main():
    tile, corners = prepare_clean_tile()
    saved = []

    for bucket, px in DENSITIES.items():
        # Legacy square launcher: full-bleed gradient + 88% centered artwork
        square = centered_composite(
            tile, corners, canvas_px=px, art_px=max(1, int(round(px * 0.88))), with_background=True
        ).convert("RGB")
        path = RES / f"mipmap-{bucket}" / "ic_launcher.png"
        square.save(path)
        saved.append((path, square.size))

        # Round launcher: full-bleed gradient + 68% centered artwork so brackets stay inside circle
        round_icon = circle_masked(
            centered_composite(
                tile, corners, canvas_px=px, art_px=max(1, int(round(px * 0.68))), with_background=True
            )
        )
        path = RES / f"mipmap-{bucket}" / "ic_launcher_round.png"
        round_icon.save(path)
        saved.append((path, round_icon.size))

    # Adaptive foreground: transparent canvas, artwork centered inside 66dp safe zone
    foreground = centered_composite(
        tile, corners, canvas_px=ADAPTIVE_PX, art_px=SAFE_ZONE_ART_PX, with_background=False
    )
    path = RES / "drawable-nodpi" / "ic_launcher_foreground.png"
    foreground.save(path)
    saved.append((path, foreground.size))

    # Adaptive background: smooth 4-corner indigo->violet gradient
    background = gradient_background(corners, ADAPTIVE_PX).convert("RGB")
    path = RES / "drawable-nodpi" / "ic_launcher_background.png"
    background.save(path)
    saved.append((path, background.size))

    # Splash logo: clean full-bleed square tile composited over gradient (clipped in Compose)
    logo = centered_composite(
        tile, corners, canvas_px=LOGO_PX, art_px=int(LOGO_PX * 0.90), with_background=True
    ).convert("RGB")
    path = RES / "drawable-nodpi" / "app_logo.png"
    logo.save(path)
    saved.append((path, logo.size))

    print(f"source: {SOURCE.name} {Image.open(SOURCE).size[0]}x{Image.open(SOURCE).size[1]}")
    print(f"corners: TL{corners[0]} TR{corners[1]} BL{corners[2]} BR{corners[3]}")
    for p, size in saved:
        print(f"{p.relative_to(REPO)}  {size[0]}x{size[1]}")


if __name__ == "__main__":
    main()
