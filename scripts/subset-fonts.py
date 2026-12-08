#!/usr/bin/env python3
"""Cuts the page's fonts down to the characters a Latin-script page can use.

The full fonts (fonts/inter_tight_*.ttf) carry about 2,500 characters each, Cyrillic, Greek and
Vietnamese included, and the browser has to download all four weights before the page can draw.
This keeps the ranges below and writes the result where Compose loads the fonts from
(shared/src/commonMain/composeResources/font/). Layout features HarfBuzz turns on by default
(kerning, ligatures, contextual alternates) are kept, so text shapes exactly as before.

IBM Plex Mono stays whole: its licence reserves the name "Plex" for unmodified copies.

The manga look's fonts are cut the same way: Ma Shan Zheng (brush titles) and Shippori Mincho
(captions and smaller titles), both SIL OFL 1.1 with no reserved names. Their full files are
Chinese and Japanese fonts of 6 to 9 MB each, so they are not kept in git: MANGA_SOURCES says
where to download them into fonts/ before running this script.

usage: python3 scripts/subset-fonts.py           writes the subsets (needs fontTools: pip install fonttools)
       python3 scripts/subset-fonts.py --check   only checks that every character in the Kotlin
                                                 sources is in RANGES (no dependencies; deploy.sh runs it)
"""
import glob
import os
import sys
import unicodedata

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SOURCE = os.path.join(ROOT, 'fonts')
TARGET = os.path.join(ROOT, 'shared', 'src', 'commonMain', 'composeResources', 'font')
KOTLIN = os.path.join(ROOT, 'shared', 'src', '*Main', 'kotlin', '**', '*.kt')

# The manga fonts' full files, from Google Fonts' repository; fonts/ keeps them out of git.
MANGA_SOURCES = {
    'ma_shan_zheng_regular.ttf': 'https://raw.githubusercontent.com/google/fonts/main/ofl/mashanzheng/MaShanZheng-Regular.ttf',
    'shippori_mincho_medium.ttf': 'https://raw.githubusercontent.com/google/fonts/main/ofl/shipporimincho/ShipporiMincho-Medium.ttf',
    'shippori_mincho_extrabold.ttf': 'https://raw.githubusercontent.com/google/fonts/main/ofl/shipporimincho/ShipporiMincho-ExtraBold.ttf',
}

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


def subset():
    from fontTools import subset as ft
    from fontTools.ttLib import TTFont

    unicodes = [cp for low, high in RANGES for cp in range(low, high + 1)]
    sources = sorted(glob.glob(os.path.join(SOURCE, 'inter_tight_*.ttf')))
    for name, url in MANGA_SOURCES.items():
        path = os.path.join(SOURCE, name)
        if os.path.exists(path):
            sources.append(path)
        else:
            print(f'{name}: not in fonts/, kept as it is (download it from {url})', file=sys.stderr)
    for source in sources:
        options = ft.Options()
        options.name_IDs = ['*']           # keep copyright, licence and names as they are
        options.name_languages = ['*']
        options.notdef_outline = True
        options.drop_tables += ['DSIG']
        font = TTFont(source)
        subsetter = ft.Subsetter(options)
        subsetter.populate(unicodes=unicodes)
        subsetter.subset(font)
        target = os.path.join(TARGET, os.path.basename(source))
        font.save(target)
        print(f'{os.path.basename(source)}: {os.path.getsize(source) // 1024} KB -> {os.path.getsize(target) // 1024} KB, '
              f'{len(font.getBestCmap())} characters')


if __name__ == '__main__':
    if not check_sources():
        sys.exit(1)
    if '--check' not in sys.argv:
        subset()
