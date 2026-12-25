#!/usr/bin/env python3
"""
Draws the site's icons: Pip, as toys/Pip.kt has him, on its grid of 40 by 40.

favicon.svg           the browser's tab
favicon.ico           the same at 16, 32 and 48 px, for browsers without SVG icons
apple-touch-icon.png  180 px, for a phone's home screen: he stands in the blue room of the loading screen

usage: python3 scripts/icons.py    (needs Pillow)
"""
from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path(__file__).parent.parent / "webApp/src/webMain/resources"
PERSIMMON, INK, WHITE, COBALT, SHADOW = "#FF5A36", "#17181C", "#FFFFFF", "#2347F5", "#1B36BF"
FINE = 16    # drawn this many times too large, and then made smaller

BALL = [(20, 20, 17, 17, PERSIMMON)]    # ellipses: middle, radii, colour
EYES = [(14.5, 17, 2.9, 4.9, INK), (25.5, 17, 2.9, 4.9, INK)]
GLINTS = [(15.4, 14.6, 1.15, 1.15, WHITE), (26.4, 14.6, 1.15, 1.15, WHITE)]
FEET = [(20, 40.6, 12.8, 2.6, SHADOW), (13.2, 37.6, 5, 2.6, INK), (26.8, 37.6, 5, 2.6, INK)]


def draw(px, shapes, scale, left, top, ground=(0, 0, 0, 0)):
    """[shapes] on an icon of [px]: [scale] is how many px one step of the grid is, [left] and [top] where the grid begins."""
    big = Image.new("RGBA", (px * FINE, px * FINE), ground)
    pen = ImageDraw.Draw(big)
    for x, y, rx, ry, color in shapes:
        x, y, rx, ry = ((left + x * scale) * FINE, (top + y * scale) * FINE, rx * scale * FINE, ry * scale * FINE)
        pen.ellipse((x - rx, y - ry, x + rx - 1, y + ry - 1), fill=color)
    return big.resize((px, px), Image.BOX)


def tab(px):
    scale = px / 34    # he fills it
    if px > 16:
        return draw(px, BALL + EYES, scale, -3 * scale, -3 * scale)
    # So small, an eye that begins in the middle of a pixel is a smudge. Each is three pixels wide here, and five high.
    icon = draw(px, BALL, scale, -3 * scale, -3 * scale)
    for left in (4, 9):
        eye = Image.new("RGBA", (3, 5), INK)
        for corner in ((0, 0), (2, 0), (0, 4), (2, 4)):
            eye.putpixel(corner, (0x17, 0x18, 0x1C, 110))
        icon.alpha_composite(eye, (left, 4))
    return icon


def svg():
    shapes = "".join(f'<ellipse cx="{x}" cy="{y}" rx="{rx}" ry="{ry}" fill="{color}"/>' for x, y, rx, ry, color in BALL + EYES)
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="3 3 34 34" width="64" height="64"><title>Pip</title>{shapes}</svg>\n'


(OUT / "favicon.svg").write_text(svg())
small, middle, large = tab(16), tab(32), tab(48)
large.save(OUT / "favicon.ico", sizes=[(16, 16), (32, 32), (48, 48)], append_images=[small, middle])
# A phone rounds the corners itself, and wants no holes.
home = draw(180, FEET + BALL + EYES + GLINTS, 3.2, 26, 19, COBALT)
home.convert("RGB").save(OUT / "apple-touch-icon.png", optimize=True)
