"""Generate legacy launcher icons for 墨记 (MoJi Notes).

The adaptive icon (API 26+) lives in res/drawable + res/mipmap-anydpi-v26 and is hand-written
vector XML. This script only produces the raster fallbacks used on API 24-25 and by launchers
that ignore adaptive icons. Run with the bundled Python + Pillow:

    python tools/generate_icons.py
"""

from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"

BLUE = (65, 118, 230, 255)
BLUE_DARK = (47, 95, 208, 255)
BLUE_LIGHT = (109, 151, 243, 255)
WHITE = (255, 255, 255, 255)
FOLD = (201, 219, 255, 255)

DENSITIES = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}


def _mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


def _gradient(size):
    """Subtle diagonal DSH-blue gradient."""
    img = Image.new("RGBA", (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            t = (x + y) / (2 * (size - 1))
            px[x, y] = _mix(BLUE_LIGHT, BLUE_DARK, t)
    return img


def _draw_glyph(base, scale, page_w=46, page_h=66, radius=9.0, fold=15.0, line_w=4.0):
    """Draw glyph at 108-space scale onto a supersampled base image."""
    draw = ImageDraw.Draw(base)

    def p(x, y):
        return (round(x * scale), round(y * scale))

    left, top = 54 - page_w / 2, 54 - page_h / 2
    right, bottom = 54 + page_w / 2, 54 + page_h / 2
    r = round(radius * scale)

    # Mask for the page with a diagonal top-right cut.
    page_mask = Image.new("L", base.size, 0)
    md = ImageDraw.Draw(page_mask)
    md.rounded_rectangle([p(left, top), p(right, bottom)], radius=r, fill=255)
    cut_poly = [(right - fold, top - 1), (right + 1, top - 1), (right + 1, top + fold)]
    md.polygon([p(x, y) for x, y in cut_poly], fill=0)
    base.paste(Image.new("RGBA", base.size, WHITE), mask=page_mask)

    # Folded flap: triangle below the diagonal cut.
    flap = [(right - fold, top), (right, top + fold), (right - fold, top + fold)]
    draw.polygon([p(x, y) for x, y in flap], fill=FOLD)

    # Ink lines + ink dot, aligned with the page's left padding.
    x0 = left + 9.0
    lines = [
        (top + 22.0, x0, right - 11.0),
        (top + 34.0, x0, right - 8.0),
        (top + 46.0, x0, right - 21.0),
    ]
    width = max(2, round(line_w * scale))
    for y, xa, xb in lines:
        draw.line([p(xa, y), p(xb, y)], fill=BLUE, width=width)
        cap = width / 2
        for cx in (xa, xb):
            draw.ellipse(
                [round(cx * scale - cap), round(y * scale - cap),
                 round(cx * scale + cap), round(y * scale + cap)],
                fill=BLUE,
            )

    dot_x, dot_y = right - 10.0, top + 46.0
    dot_r = line_w * 0.78 * scale
    draw.ellipse(
        [round(dot_x * scale - dot_r), round(dot_y * scale - dot_r),
         round(dot_x * scale + dot_r), round(dot_y * scale + dot_r)],
        fill=BLUE,
    )


def render(size, round_icon=False):
    """Render one icon at the requested pixel size with 4x supersampling."""
    ss = 4
    big = size * ss
    scale = big / 108.0
    canvas = _gradient(big)
    mask = Image.new("L", (big, big), 0)
    md = ImageDraw.Draw(mask)
    if round_icon:
        md.ellipse([0, 0, big - 1, big - 1], fill=255)
    else:
        md.rounded_rectangle([0, 0, big - 1, big - 1], radius=round(big * 0.225), fill=255)

    icon = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    icon.paste(canvas, mask=mask)

    # Subtle top-right highlight, clipped to the icon mask.
    shine = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shine)
    sd.ellipse([round(big * 0.58), round(-big * 0.22), round(big * 1.28), round(big * 0.48)], fill=(255, 255, 255, 26))
    shine.putalpha(Image.composite(shine.getchannel("A"), Image.new("L", (big, big), 0), mask))
    icon.alpha_composite(shine)

    # Glyph layer, clipped to the icon mask.
    glyph = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    _draw_glyph(glyph, scale, page_w=45, page_h=64, radius=9.0, fold=14.5, line_w=4.0)
    clipped = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    clipped.paste(glyph, mask=mask)
    icon.alpha_composite(clipped)

    return icon.resize((size, size), Image.LANCZOS)


def main():
    for density, size in DENSITIES.items():
        target = RES / f"mipmap-{density}"
        square = render(size, round_icon=False)
        circle = render(size, round_icon=True)
        square.save(target / "ic_launcher.webp", "WEBP", lossless=True, quality=100, method=6)
        circle.save(target / "ic_launcher_round.webp", "WEBP", lossless=True, quality=100, method=6)
        print(f"{density}: {size}x{size} -> ic_launcher.webp, ic_launcher_round.webp")


if __name__ == "__main__":
    main()
