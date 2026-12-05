#!/usr/bin/env python3
"""Cuts the phone screens Fig. 0 shows out of each project's creative, light and dark.

Fig. 0 draws each project as a small phone of its own and fills it with one screen from the
project's creative (project_<name>_light.webp / _dark.webp). This cuts that screen out, without
the creative's phone frame, at 180 px wide, as project_<name>_screen_light.webp / _dark.webp.
Run it again whenever a creative changes.

Every creative uses the same 1200 x 900 sheet, with three phones (the middle one is the main
screen) or, for Calculator and Tip Calculator, two (the first is). This website's dark screen
comes from its third phone instead, which shows the site itself in dark mode; its middle phone
shows the light page in both versions.

usage: python3 scripts/cut-glance-screens.py        (needs Pillow: pip install pillow)
"""
import glob
import os

from PIL import Image

DRAWABLE = os.path.join(os.path.dirname(__file__), "..", "shared", "content", "src", "commonMain", "composeResources", "drawable")

# The screen inside each phone frame, as (left, top, right, bottom) on the 1200 x 900 sheet.
MIDDLE_OF_THREE = (468, 188, 737, 788)
FIRST_OF_TWO = (310, 198, 574, 788)
THIRD_OF_THREE = (818, 248, 1051, 768)

TWO_PHONES = {"calculator", "tip_calculator"}
# A different phone for one palette: (project, palette) -> screen.
OVERRIDES = {("this_website", "dark"): THIRD_OF_THREE}

WIDTH = 180


def main():
    for path in sorted(glob.glob(os.path.join(DRAWABLE, "project_*_*.webp"))):
        base = os.path.basename(path)
        if "_screen_" in base:
            continue
        name, palette = base[len("project_"):-len(".webp")].rsplit("_", 1)
        if palette not in ("light", "dark"):
            continue
        box = OVERRIDES.get((name, palette), FIRST_OF_TWO if name in TWO_PHONES else MIDDLE_OF_THREE)
        screen = Image.open(path).convert("RGB").crop(box)
        screen = screen.resize((WIDTH, round(screen.height * WIDTH / screen.width)), Image.LANCZOS)
        out = os.path.join(DRAWABLE, f"project_{name}_screen_{palette}.webp")
        screen.save(out, "WEBP", quality=86, method=6)
        print(f"{os.path.relpath(out)}  {screen.width} x {screen.height}")


if __name__ == "__main__":
    main()
