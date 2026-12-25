#!/usr/bin/env python3
"""Packs the baked pictures (build/loader) into what the loading screen loads, twice: wide for landscape, tall for portrait.

  <view>-<layer>.webp  one for every layer of the phone, and one for what its screen shows
  <view>-parts.webp    everything loose and the toys, on one sheet
  <view>-shades.webp   what the toys throw on the floor, small, with many greys
  pieces.js            where each piece hangs from its origin and how large it is, in the order in which the pieces lie on their
                       sheets: loader/scene.js lays them out again by the same rule, so it needs no other numbers

bake.mjs runs it. It can also be run alone, after a change of sizes or qualities below.

usage: python3 scripts/loader/pack.py        (needs Pillow: pip install pillow, and cwebp: brew install webp, or set CWEBP)
"""
import json
import math
import os
import subprocess
import tempfile

from PIL import Image, ImageChops, ImageDraw, ImageFilter

REPO = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
BAKED = os.path.join(REPO, "build", "loader")
OUT = os.path.join(REPO, "webApp", "src", "webMain", "resources", "loader")
CWEBP = os.environ.get("CWEBP", "cwebp")

GRID = 25  # places and sizes are whole 25ths of an em

# Pixels to an em, for the layers, what is loose on them, the toys, and what is only seen in flight. shade: for the dark lines where
# the toys touch the floor, and for their soft shadows. quality: of the layers and the sheet, and of the lit screen.
VIEWS = {
    "wide": dict(layers=188, loose=165, toys=225, flying=125, shade=(46, 27), quality=48, lit=44),
    "tall": dict(layers=122, loose=106, toys=150, flying=78, shade=(31, 18), quality=41, lit=41),
}
ALPHA = 16  # the quality of all outlines
SHADE_ALPHA = 74  # a shadow is nothing but its alpha
SHADE_COLOR = (10, 18, 64)

LAYERS = ["back", "transport", "protocol", "domain", "state", "glass", "lit"]
# What is on the parts' sheet: groups of pieces with as many pixels to an em. Pieces that look the same share a picture.
LOOSE = ["battery", "coil", "radio-1", "radio-2", "chip", "chip-1", "cross", "fader-1", "fader-2", "fader-3", "knob-1", "knob-2", "spring-left", "tick-6"]
TOYS = ["duck", "bulge", "body", "shackle", "stand", "bell", "clapper", "gear", "foot", "sign", "yell"]
FLYING = ["pan"]
# Film strips: the pictures stand side by side, all hung from one point.
STRIPS = {"roll": ["roll-0", "roll-1", "roll-2", "rise"], "spin": [f"spin-{i}" for i in range(5)]}
NAMES = {"spring-left": "spring", "tick-6": "tick"}  # in the loader, where a dash would need quotes, too
SHADES = ["duck", "lock", "stand", "gear", "rim", "foot"]
# The loose parts of each layer, and the springs under all: whose seat it is, and whose picture sits there.
SEATS = {
    "transport": [("battery", "battery"), ("coil", "coil"), ("radio-1", "radio-1"), ("radio-2", "radio-2")],
    "protocol": [("chip-3", "chip-1"), ("chip", "chip"), ("chip-1", "chip-1"), ("chip-2", "chip-1")],
    "domain": [(f"tick-{i}", "tick-6") for i in range(1, 9)],
    "state": [("fader-1", "fader-1"), ("fader-2", "fader-2"), ("fader-3", "fader-3"), ("knob-1", "knob-1"), ("knob-2", "knob-2")],
    "springs": [("spring-left", "spring-left"), ("spring-right", "spring-left")],
}


def bleed(image, solid_from):
    """Runs the colour of every edge out under the clear border. Scaling would leave black there, and the encoder draw it as a rim."""
    alpha = image.getchannel("A")
    solid = alpha.point(lambda a: 255 if a > solid_from else 0)
    inside = Image.composite(image, Image.new("RGBA", image.size), solid)
    out = Image.new("RGB", image.size, (120, 120, 150))
    for reach in (12, 4, 1.5):
        blurred = inside.convert("RGBa").filter(ImageFilter.GaussianBlur(reach)).convert("RGBA")
        out.paste(blurred.convert("RGB"), (0, 0), blurred.getchannel("A").point(lambda a: 255 if a > 14 else 0))
    out.paste(image.convert("RGB"), (0, 0), solid)
    out.putalpha(alpha)
    return out


def encode(image, name, quality, alpha):
    path = os.path.join(OUT, f"{name}.webp")
    with tempfile.NamedTemporaryFile(suffix=".png") as file:
        image.save(file.name)
        subprocess.run([CWEBP, "-quiet", "-q", str(quality), "-alpha_q", str(alpha), "-m", "6", "-sns", "70", "-sharp_yuv", "-alpha_filter", "best",
                        file.name, "-o", path], check=True)
    return os.path.getsize(path)


def pixels(size, unit):
    """A size in 25ths of an em, in pixels: rounded as loader/scene.js rounds."""
    return max(1, math.floor(size * unit / GRID + .5))


def settle(image, x, y, now, unit):
    """Puts a picture, with its corner at x, y (ems) and `now` pixels to an em, on whole 25ths of an em, with `unit` pixels to an em.

    Returns the new picture and its [x, y, w, h], in 25ths."""
    left, top = math.floor(x * GRID + 1e-6), math.floor(y * GRID + 1e-6)
    w = math.ceil((x + image.width / now) * GRID - 1e-6) - left
    h = math.ceil((y + image.height / now) * GRID - 1e-6) - top
    border = math.ceil(now / GRID) + 1
    room = Image.new("RGBA", (image.width + 2 * border, image.height + 2 * border))
    room.paste(image, (border, border))
    x0, y0 = (left / GRID - x) * now + border, (top / GRID - y) * now + border
    area = (x0, y0, x0 + w / GRID * now, y0 + h / GRID * now)
    return room.resize((pixels(w, unit), pixels(h, unit)), Image.LANCZOS, box=area), [left, top, w, h]


def patch(image, box, area, unit):
    """Cuts an area (in pixels) out of a settled picture, on the same grid, so that it lies exactly on what it was cut from."""
    step = unit // GRID
    x0, y0, x1, y1 = (math.floor(area[0] / step), math.floor(area[1] / step), math.ceil(area[2] / step), math.ceil(area[3] / step))
    return image.crop([n * step for n in (x0, y0, x1, y1)]), [box[0] + x0, box[1] + y0, x1 - x0, y1 - y0]


def fade_out(image, margin):
    """Its edges fade out over about so many pixels."""
    fade = Image.new("L", image.size, 0)
    fade.paste(255, (margin, margin, image.width - margin, image.height - margin))
    image = image.copy()
    image.putalpha(ImageChops.multiply(image.getchannel("A"), fade.filter(ImageFilter.GaussianBlur(margin * .45))))
    return image


def lay_out(groups, width):
    """Fills a sheet in rows, a new one for each [unit, [[name, picture, box, views], ...]], the tallest first in each.

    Returns the sheet, and for each group its unit and {name: box}, where a strip's box also says how many views it has."""
    sheet, y, row, table = Image.new("RGBA", (width, 6000)), 0, 0, []
    for unit, pieces in groups:
        x, boxes = width + 1, {}
        for name, image, box, views in sorted(pieces, key=lambda piece: -pixels(piece[2][3], unit)):
            if x + image.width > width:
                x, y, row = 0, y + row, 0
            sheet.paste(image, (x, y))
            boxes[NAMES.get(name, name.replace("-", ""))] = box + ([views] if views > 1 else [])
            x, row = x + image.width + 4, max(row, image.height + 4)
        table.append([unit, boxes])
    return sheet.crop((0, 0, width, y + row)), table


class View:
    """The baked pictures of one view, and what bake.mjs wrote down about them."""

    def __init__(self, name, baked):
        self.name, self.images, self.camera, self.sizes = name, baked["images"], baked["views"][name], VIEWS[name]

    def about(self, piece):
        return self.images[f"{self.name}-{piece}"]

    def picture(self, piece):
        return Image.open(os.path.join(BAKED, f"{self.name}-{piece}.png")).convert("RGBA")

    def settled(self, piece, unit):
        """Its outline is a little dark, as the camera saw it: that colour is replaced, too."""
        about = self.about(piece)
        return settle(bleed(self.picture(piece), 250), about["x"] / about["unit"], about["y"] / about["unit"], about["unit"], unit)

    def pivot(self, piece, name):
        """In ems, from the piece's origin."""
        about = self.about(piece)
        return [n / about["unit"] for n in about["pivots"][name]]

    def front_of_lock(self, image, box, unit):
        """What is in front of the shackle's legs: the body again, from the near lip of each hole down.

        The lip is sharp, the other sides melt into the body."""
        lip, fine = .142 * unit, 4
        squash = math.sin(math.radians(self.camera["tilt"]))
        mask, holes = (Image.new("L", (image.width * fine, image.height * fine), fill) for fill in (0, 255))
        for hole, deep in (("long", .68), ("short", .5)):
            x, y = ((at - corner / GRID) * unit for at, corner in zip(self.pivot("body", hole), box))
            below = (x - lip - 3, y, x + lip + 3, y + deep * unit)
            ImageDraw.Draw(mask).rectangle([n * fine for n in below], fill=255)
            around = (x - lip - 1, y - lip * squash, x + lip + 1, y + lip * squash)
            ImageDraw.Draw(holes).ellipse([n * fine for n in around], fill=0)
        soft = ImageChops.multiply(mask.filter(ImageFilter.GaussianBlur(1.5 * fine)), holes).resize(image.size, Image.BOX)
        front = image.copy()
        front.putalpha(ImageChops.multiply(image.getchannel("A"), soft))
        return ["front", *patch(front, box, front.getchannel("A").getbbox(), unit), 1]

    def wince(self, unit):
        """The squeezed duck shuts his eyes: only what is different then, to be laid over his other face."""
        (face, box), (shut, _) = self.settled("bulge", unit), self.settled("wince", unit)
        area = ImageChops.difference(face.convert("RGB"), shut.convert("RGB")).point(lambda d: 255 if d > 24 else 0).getbbox()
        image, box = patch(shut, box, [n + more for n, more in zip(area, (-5, -5, 5, 5))], unit)
        return ["wince", fade_out(image, 4), box, 1]

    def strip(self, name, unit):
        views = [self.about(piece) for piece in STRIPS[name]]
        left, top = min(v["x"] for v in views), min(v["y"] for v in views)
        size = math.ceil(max(v["x"] + v["w"] for v in views) - left), math.ceil(max(v["y"] + v["h"] for v in views) - top)
        cells = []
        for piece, view in zip(STRIPS[name], views):
            cell = Image.new("RGBA", size)
            cell.paste(bleed(self.picture(piece), 250), (round(view["x"] - left), round(view["y"] - top)))
            cell, box = settle(cell, left / view["unit"], top / view["unit"], view["unit"], unit)
            cells.append(cell)
        w, h = cells[0].size
        row = Image.new("RGBA", (w * len(cells), h))
        for i, cell in enumerate(cells):
            row.paste(cell, (i * w, 0))
        return [name, row, box, len(cells)]

    def parts(self):
        """The sheet of everything loose, the toys, and what is only seen in flight."""
        toys, loose, flying = (self.sizes[size] for size in ("toys", "loose", "flying"))
        groups = [[toys, [[piece, *self.settled(piece, toys), 1] for piece in TOYS]],
                  [loose, [[piece, *self.settled(piece, loose), 1] for piece in LOOSE]],
                  [flying, [[piece, *self.settled(piece, flying), 1] for piece in FLYING] + [self.strip(name, flying) for name in STRIPS]]]
        groups[0][1] += [self.front_of_lock(*self.settled("body", toys), toys), self.wince(toys)]
        return lay_out(groups, max(image.width for _, pieces in groups for _, image, _, _ in pieces))

    def shades(self):
        """The sheet of shadows. The darkest veil of each is left out: it takes much room, and nobody sees it."""
        groups = []
        for i, kind in enumerate(("touch", "cast")):
            unit, pieces = self.sizes["shade"][i], []
            for toy in SHADES:
                about, image = self.about(f"{toy}-{kind}"), self.picture(f"{toy}-{kind}")
                image.putalpha(image.getchannel("A").point(lambda a: max(0, min(255, round((a - 9) * 1.05)))))
                image = fade_out(image, round(min(image.size) * .09))
                area = image.getbbox()
                # The toy may have been held above the floor, but its shadow has to hang from the floor.
                held = about["up"] * math.cos(math.radians(self.camera["tilt"]))
                x, y = (about["x"] + area[0]) / about["unit"], (about["y"] + area[1]) / about["unit"] - held
                pieces.append([f"{toy}{i}", *settle(image.crop(area), x, y, about["unit"], unit), 1])
            groups.append([unit, pieces])
        sheet, table = lay_out(groups, 260)
        flat = Image.new("RGBA", sheet.size, SHADE_COLOR)
        flat.putalpha(sheet.getchannel("A").filter(ImageFilter.GaussianBlur(.7)))
        return flat, table

    def seat(self, seat, taken):
        """How far a seat is from the one that the picture was taken in, in hundredths of an em."""
        (x, y), (x0, y0) = self.pivot(seat, seat), self.pivot(taken, taken)
        return [NAMES.get(taken, taken.replace("-", "")), round((x - x0) * 100), round((y - y0) * 100)]


def table_of(name, view, places, sheets):
    """One view's part of pieces.js."""
    def box_list(boxes):
        lines, line = [], ""
        for piece, box in boxes.items():
            item = f"{piece}: {box}"
            if line and len(line) + len(item) > 112:
                lines.append(line)
                line = ""
            line += (" " if line else "") + item + ","
        return "\n".join(" " * 20 + text for text in lines + [line[:-1]])

    def record(entries):
        return "{" + ", ".join(f"{key}: {value}" for key, value in entries.items()) + "}"

    hinge = {toy: [round(n * GRID) for n in view.pivot(toy, pivot)] for toy, pivot in (("shackle", "long"), ("bell", "hinge"))}
    at = {layer: places[layer] for layer in ("back", "glass", "lit")}
    text = [f"    {name}: {{", f"        yaw: {view.camera['yaw']}, tilt: {view.camera['tilt']}, hinge: {record(hinge)}, at: {record(at)},", "        sheets: ["]
    for sheet, width, groups in sheets:
        text += [f"            ['{sheet}', {width}, ["]
        for unit, boxes in groups:
            text += [f"                [{unit}, {{", box_list(boxes), "                }],"]
        text += ["            ]],"]
    text += ["        ],", "        loose: {"]
    text += [f"            {layer}: {[view.seat(*seat) for seat in seats]}," for layer, seats in SEATS.items()]
    return "\n".join(text + ["        },", "    },"])


def main():
    with open(os.path.join(BAKED, "bake.json")) as file:
        baked = json.load(file)
    tables = []
    for name, sizes in VIEWS.items():
        view, places, total = View(name, baked), {}, 0
        for layer in LAYERS:
            image, places[layer] = view.settled(layer, sizes["layers"])
            total += encode(bleed(image, 140), f"{name}-{layer}", sizes["lit" if layer == "lit" else "quality"], ALPHA)
        (parts, parts_table), (shades, shades_table) = view.parts(), view.shades()
        total += encode(bleed(parts, 140), f"{name}-parts", sizes["quality"], ALPHA)
        total += encode(shades, f"{name}-shades", 1, SHADE_ALPHA)
        tables.append(table_of(name, view, places, [["parts", parts.width, parts_table], ["shades", shades.width, shades_table]]))
        print(f"{name}: {total} bytes")
    with open(os.path.join(OUT, "pieces.js"), "w") as file:
        file.write("/* Written by scripts/loader/pack.py: where every piece hangs from its origin, and how large it is, in 25ths of an em. scene.js reads it.\n"
                   "   loader.css repeats the place of the phone's back: after a change, scripts/loader/first-frame.mjs writes it there. */\n"
                   "export default {\n" + "\n".join(tables) + "\n};\n")


if __name__ == "__main__":
    main()
