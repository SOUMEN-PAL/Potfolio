#!/usr/bin/env python3
"""How far the outline of a still, laid as the page lays it, is from the outline of the scene itself, in px, by the size of the window.

First photograph the windows to try without !, for example: node scripts/unpainted/bake.mjs shelf,1440x789,430x932
usage: /Applications/Blender.app/Contents/Resources/5.2/python/bin/python3.13 scripts/unpainted/misfit.py
"""
import glob, json, math, os, subprocess, sys
import numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE); from pics import load
raw = os.path.dirname(os.path.dirname(HERE)) + '/build/unpainted/'
def edges(m):
    m = m > .5; e = np.zeros_like(m); e[1:-1, 1:-1] = m[1:-1, 1:-1] & ~(m[:-2, 1:-1] & m[2:, 1:-1] & m[1:-1, :-2] & m[1:-1, 2:]); return np.argwhere(e)
def far(a, b):
    d = np.empty(len(a))
    for i in range(0, len(a), 400): d[i:i + 400] = np.sqrt((((a[i:i + 400, None, :] - b[None]) ** 2).sum(-1)).min(1))
    return d
scenes = {p['file']: p for p in json.loads(subprocess.run(['node', HERE + '/table.mjs', '--list'], capture_output=True, check=True, text=True).stdout)}; clays = {}
for f in glob.glob(raw + '*-clay.json'): id = os.path.basename(f).rsplit('-', 2)[0]; clays.setdefault(id, []).append((f[:-5], json.load(open(f))))
def off(c, j):
    """As off() in unpainted.js: how much a still differs from what is needed."""
    f, g, w = j['fit'], c['fit'], j['win']['w']; phone = c['width'] < 700; further = math.log(g['far'] / f['far'])
    if f.get('within') and further > .035 or f.get('narrow', phone) != phone: return 9 + abs(further)
    return abs(further) + sum(abs(a - b) for a, b in zip(f.get('view', []), g.get('view', []))) + abs(math.log(c['width'] / j['width'])) * .01
print('scene         window       still        far   median  90%   99%  (px)   solid px that differ')
for f in sorted(glob.glob(raw + '*.json')):
    n = os.path.basename(f)[:-5]
    if n.endswith('-clay') or '-' not in n: continue
    j = json.load(open(f)); id = n.rsplit('-', 1)[0]
    if id not in clays: continue
    base, c = min(clays[id], key=lambda c: off(c[1], j)); live = load(raw + n + '-shape.png')[..., 3] / 255; h, w = live.shape
    u, ax, ay = (j['fit'][k] for k in 'uxy'); u0, bx, by = c['at']; q = u / u0; k = c['size'][0] / (c['box'][2] - c['box'][0]); im = load(base + '-shape.png')[..., 3] / 255
    # window px (x, y) -> still px
    s = k / q; tx = (bx - c['box'][0]) * k - ax * s; ty = (by - c['box'][1]) * k - ay * s
    laid = np.zeros((h, w)); n4 = 3  # the middle of every pixel and its neighbours, a small box filter
    for dy in range(n4):
        for dx in range(n4):
            X = (np.arange(w) + (dx + .5) / n4) * s + tx - .5; Y = (np.arange(h) + (dy + .5) / n4) * s + ty - .5; xi, yi = np.round(X).astype(int), np.round(Y).astype(int); ox, oy = (xi >= 0) & (xi < im.shape[1]), (yi >= 0) & (yi < im.shape[0]); laid[np.ix_(oy, ox)] += im[np.ix_(yi[oy], xi[ox])] / n4 ** 2
    if 'sill' in scenes[id]: live, laid = live[:int(ay)], laid[:int(ay)]
    a, b = edges(live), edges(laid)
    if not len(a) or not len(b): print(n, 'nothing there', len(a), len(b)); continue
    d = np.concatenate([far(a, b), far(b, a)]); print(f"{id:14}{n[len(id) + 1:]:12} {os.path.basename(base)[len(id) + 1:]:16} {j['fit']['far']:5.2f}  {np.median(d):5.2f} {np.percentile(d, 90):6.2f} {np.percentile(d, 99):6.2f}         {(np.abs(live - laid) > .5).sum() / max(1, (live > .5).sum()) * 100:5.2f} %")
