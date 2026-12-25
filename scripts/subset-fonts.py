#!/usr/bin/env python3
"""Cuts the page's fonts down to the characters a Latin-script page can use.

The browser has to download them before the page can draw. This keeps the ranges below and writes
the result where Compose loads the fonts from (shared/src/commonMain/composeResources/font/). Layout
features HarfBuzz turns on by default (kerning, ligatures, contextual alternates) are kept, so text
shapes exactly as with the full fonts, which are in fonts/.

They are Special Gothic, Special Gothic Expanded One and Spline Sans Mono, all SIL OFL 1.1 with no
reserved names (fonts/licences/). Special Gothic and Spline Sans Mono are variable fonts, one file
for every weight; Special Gothic's width is fixed at normal.

usage: python3 scripts/subset-fonts.py           writes the subsets (needs fontTools: pip install fonttools)
       python3 scripts/subset-fonts.py NAME.ttf  writes only the ones named
       python3 scripts/subset-fonts.py --check   only checks that every character in the Kotlin
                                                 sources is in RANGES (no dependencies; deploy.sh runs it)
"""
import glob
import io
import os
import sys
import unicodedata

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SOURCE = os.path.join(ROOT, 'fonts')
TARGET = os.path.join(ROOT, 'shared', 'src', 'commonMain', 'composeResources', 'font')
KOTLIN = os.path.join(ROOT, 'shared', 'src', '*Main', 'kotlin', '**', '*.kt')

# Wide enough for names and words with accents; add a range here before writing in another script.
RANGES = [
    (0x0020, 0x007E),  # Basic Latin
    (0x00A0, 0x00FF),  # Latin-1 Supplement: accents, ©, ·, ×, ÷
    (0x0100, 0x017F),  # Latin Extended-A: ā, č, ł, ő, ś, ž …
    (0x0300, 0x036F),  # Combining accents, for text that arrives decomposed
    (0x2000, 0x206F),  # General Punctuation: dashes, curly quotes, …, •
    (0x20AC, 0x20AC),  # €
    (0x20B9, 0x20B9),  # ₹
    (0x2122, 0x2122),  # ™
    (0x2190, 0x21FF),  # Arrows: → ↓ ↔ ↗
    (0x2200, 0x22FF),  # Mathematical Operators: − ≈ ≠ ≤ ≥
    (0x25A0, 0x25FF),  # Geometric Shapes: ● ◐ ▲
]

# The fonts, and the range each axis of a variable one is cut down to.
FONTS = {
    'special_gothic.ttf': {'wdth': 100},
    'special_gothic_expanded_one.ttf': {},
    'spline_sans_mono.ttf': {'wght': (400, 700)},
}


def in_ranges(code_point):
    return any(low <= code_point <= high for low, high in RANGES)


def check_sources():
    """Every character the Kotlin sources use must be kept, or Compose would draw a blank box."""
    missing = {}
    for path in glob.glob(KOTLIN, recursive=True):
        with open(path, encoding='utf-8') as f:
            for ch in f.read():
                if ch not in '\n\t\r' and not in_ranges(ord(ch)):
                    missing.setdefault(ch, os.path.relpath(path, ROOT))
    for ch, path in sorted(missing.items()):
        print(f'U+{ord(ch):04X} {ch} ({unicodedata.name(ch, "?")}) in {path} is not in RANGES', file=sys.stderr)
    return not missing


def subset(only):
    from fontTools import subset as ft
    from fontTools.ttLib import TTFont
    from fontTools.varLib import instancer

    unicodes = [cp for low, high in RANGES for cp in range(low, high + 1)]
    for name, axes in FONTS.items():
        if only and name not in only:
            continue
        source = os.path.join(SOURCE, name)
        options = ft.Options()
        options.name_IDs = ['*']           # keep copyright, licence and names as they are
        options.name_languages = ['*']
        options.notdef_outline = True
        options.drop_tables += ['DSIG']
        font = TTFont(source)
        subsetter = ft.Subsetter(options)
        subsetter.populate(unicodes=unicodes)
        subsetter.subset(font)
        if axes:
            # Read back from its own bytes: the subsetter leaves tables half-loaded, which the instancer can't take.
            cut = io.BytesIO()
            font.save(cut)
            cut.seek(0)
            font = instancer.instantiateVariableFont(TTFont(cut), axes)
        target = os.path.join(TARGET, name)
        font.save(target)
        print(f'{name}: {os.path.getsize(source) // 1024} KB -> {os.path.getsize(target) // 1024} KB, '
              f'{len(font.getBestCmap())} characters')


if __name__ == '__main__':
    if not check_sources():
        sys.exit(1)
    if '--check' not in sys.argv:
        subset(only=sys.argv[1:])
