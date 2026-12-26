#!/usr/bin/env python3
"""Makes the stills of unpainted clay (stage/clay/*.avif) out of what bake.mjs photographed, writes where they stand into scenes/<file>.json,
and has table.mjs put that into unpainted.js.

Above in each file: how light the clay is with the lamp on its left, and how solid. Below: how light it is with the lamp on its right. What scenes/<file>.mjs says for each scene is explained in table.mjs.

usage: /Applications/Blender.app/Contents/Resources/5.2/python/bin/python3.13 scripts/unpainted/stills.py [file …]      e.g. shelf notes-stamp
Needs numpy, which Blender's Python has, and Pillow in python3 (see pics.py). Without a name it takes all that are in build/unpainted;
those that aren't keep what they have.
"""
import glob, json, os, subprocess, sys, tempfile
import numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE); from pics import load, save
REPO = os.path.dirname(os.path.dirname(HERE)); raw, STAGE = REPO + '/build/unpainted/', REPO + '/webApp/src/webMain/resources/stage/'; out = STAGE + 'clay/'; os.makedirs(out, exist_ok=True)
table = lambda *how: subprocess.run(['node', HERE + '/table.mjs', *how], capture_output=True, check=True, text=True).stdout
parts = {p['file']: p for p in json.loads(table('--list'))}; only = sys.argv[1:]; stills = {}; piles = {}; bad = 0
smooth = lambda t: (lambda t: t * t * (3 - 2 * t))(np.clip(t, 0, 1))
def spread(v, cov, n=6):
    """Carries the tones of what is solid a few pixels out over its edge, so the edge has no dark or light seam."""
    v = np.where(cov > .5, v, 0); w = (cov > .5).astype(float)
    for _ in range(n):
        vs, ws = np.zeros_like(v), np.zeros_like(w)
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1): vs += np.roll(np.roll(v * w, dy, 0), dx, 1); ws += np.roll(np.roll(w, dy, 0), dx, 1)
        fill = (w == 0) & (ws > 0); v[fill] = (vs / np.maximum(ws, 1))[fill]; w[fill] = 1
    return v
# How light the clay is on the still (0.5: the ground's own colour) by how much light falls on it. Smooth, or every bend in it would draw a line on what is round.
# Little of the clay is as light as the ground: what faces the lamp goes past that quickly, or it would melt into it.
CURVE = np.array([[0, .10], [.1, .19], [.2, .262], [.3, .345], [.38, .44], [.44, .55], [.5, .62], [.6, .695], [.72, .80], [1, .93]])
def curve(x, y):
    """Through all the points, and never back (a monotone cubic, after Fritsch and Carlson)."""
    h = np.diff(x); d = np.diff(y) / h; m = np.concatenate([[d[0]], np.where(d[1:] * d[:-1] > 0, 3 * (h[1:] + h[:-1]) / ((2 * h[1:] + h[:-1]) / d[:-1] + (h[1:] + 2 * h[:-1]) / d[1:]), 0), [d[-1]]])
    def f(v): i = np.clip(np.searchsorted(x, v, 'right') - 1, 0, len(h) - 1); t = (v - x[i]) / h[i]; return (2 * t ** 3 - 3 * t ** 2 + 1) * y[i] + (t ** 3 - 2 * t ** 2 + t) * h[i] * m[i] + (3 * t ** 2 - 2 * t ** 3) * y[i + 1] + (t ** 3 - t ** 2) * h[i] * m[i + 1]
    return f
bend = curve(*CURVE.T); GROUND = round(float(np.interp(.5, bend(np.linspace(0, 1, 2001)), np.linspace(0, 1, 2001))), 3); LOOK = {'mid': GROUND, 'dark': CURVE[0, 1], 'light': CURVE[-1, 1], 'shade': .62, 'ink': .16}
# A shadow fainter than this is left out, and all others are as much fainter: cut off where it still had a tone, it would end in a straight line at the still's edge.
FAINT = .02
def even(v, r=16, e=1.5 / 255):
    """Takes away what is hardly uneven, as the edges of single lamps' shadows on a large face, and leaves all that is more (a guided filter)."""
    def mean(m):
        for ax in (0, 1):
            n = m.shape[ax]; s = np.insert(np.cumsum(m, ax), 0, 0, ax); a, b = np.maximum(np.arange(n) - r, 0), np.minimum(np.arange(n) + r + 1, n); m = (s.take(b, ax) - s.take(a, ax)) / (b - a).reshape((-1, 1) if ax == 0 else (1, -1))
        return m
    m = mean(v); k = mean(v * v) - m * m; k = k / (k + e * e); return mean(k) * v + mean((1 - k) * m)
def grained(sd):
    """For the encoder: fine grain that the browser adds to the greys itself, sd: how much, in 1/255. It takes no room in the file, and the alpha stays as it is."""
    if not sd: return {}
    f = os.path.join(tempfile.gettempdir(), f'grain-{os.getpid()}.tbl'); n = round(sd * 60); open(f, 'w').write(f'filmgrn1\nE 0 9223372036854775807 1 7391 1\n\tp 0 7 0 11 0 0 0 0 0 0 0 0\n\tsY 2  0 {n} 255 {n}\n\tsCb 0\n\tsCr 0\n\tcY\n\tcCb 0\n\tcCr 0\n')
    return {'advanced': {'color:film-grain-table': f}}
def filled(v, there):
    """Where nothing is, what is round about, softly: an edge there would only cost bytes."""
    v = np.where(there, v, 0); w = there.astype(float); steps = []
    while max(v.shape) > 2:
        steps.append((v, w)); h, l = v.shape; add = lambda m: np.pad(m, ((0, h % 2), (0, l % 2))).reshape((h + 1) // 2, 2, (l + 1) // 2, 2).sum((1, 3)); v, w = add(v * w), add(w); v /= np.maximum(w, 1e-9); w = np.minimum(w, 1)
    for a, w in reversed(steps): v = a * w + larger(v, *a.shape) * (1 - w)
    return v
def larger(m, h, w):
    def way(n, to): p = (np.arange(to) + .5) / 2 - .5; i = np.clip(np.floor(p).astype(int), 0, max(0, n - 2)); return i, np.minimum(i + 1, n - 1), np.clip(p - i, 0, 1)
    (y, y1, fy), (x, x1, fx) = way(m.shape[0], h), way(m.shape[1], w); fy = fy[:, None]; return (m[y][:, x] * (1 - fx) + m[y][:, x1] * fx) * (1 - fy) + (m[y1][:, x] * (1 - fx) + m[y1][:, x1] * fx) * fy
def tones(light, cov, look):
    C, A = (light[..., 0] + light[..., 2] / 256) / 256, light[..., 1] / 255; V = np.clip(spread(C / np.maximum(cov, .02), cov), 0, 1); g = bend(np.clip(V * GROUND / look['mid'], 0, 1)) - .5; g = .5 + g * np.where(g < 0, (.5 - look['dark']) / (.5 - LOOK['dark']), (look['light'] - .5) / (LOOK['light'] - .5))
    shade = np.clip((A - cov) / np.maximum(1 - cov, .02), 0, 1) * (cov < .98); shade = np.clip((shade - .09) / .91, 0, 1) ** 1.1 * look['shade']
    # Where this lamp throws no shadow the other one may, and it needs the shadow's tone too, or it would end in a ragged line.
    a = cov + (1 - cov) * shade; g = (g * cov + look['ink'] * (1 - cov) * shade) / np.maximum(a, 1e-3); return np.where(a > .004, g, look['ink']), a
for f in sorted(glob.glob(raw + '*-clay.json')):
    base = f[:-5]; id, size, _ = os.path.basename(base).rsplit('-', 2)
    if (only and id not in only) or id not in parts or size not in parts[id]['sizes']: continue
    j = json.load(open(f)); w = int(size.split('x')[0]); p = parts[id]; look = {**LOOK, **p.get('look', {}), **p['tall' if w < 700 else 'wide'].get('look', {})}
    if set(look) != set(LOOK): sys.exit(f'{id}: its look may only have {", ".join(LOOK)}, see table.mjs')
    solid = load(base + '-solid.png') / 255; lit = [load(f'{base}-{n}.png').astype(float) for n in ('light', 'light2')]; cov = solid[..., :2].mean(-1)
    if min(l[..., 1][cov > .98].mean() for l in lit) < 250: print(base, 'IS NOT WHOLE: some of its lamps were lost, bake it again'); bad = 1; continue
    pics = [tones(l, solid[..., i], look) for i, l in enumerate(lit)]
    if 'sill' in p:  # what is under it is painted from the start
        n = round((j['at'][2] + p['sill'] * j['at'][0] - j['box'][1]) * j['size'][0] / (j['box'][2] - j['box'][0])); cov = cov[:n]; pics = [(g[:n], al[:n]) for g, al in pics]
    # A shadow that goes on over the edge of the picture runs out before it.
    n = max(2, round(.35 * j['at'][0] * j['size'][0] / (j['box'][2] - j['box'][0]))); ramp = lambda size: smooth(np.minimum(np.arange(size), np.arange(size)[::-1]) / n); run = np.maximum(ramp(cov.shape[0])[:, None], 1 if 'sill' in p else 0) * ramp(cov.shape[1])[None]; pics = [(g, np.where(cov > .02, al, al * run)) for g, al in pics]
    a = (pics[0][1] + pics[1][1]) / 2; ys, xs = np.where(a > FAINT); y0, y1, x0, x1 = ys.min(), ys.max() + 1, xs.min(), xs.max() + 1; a = np.clip((a - FAINT) / (1 - FAINT), 0, 1)
    u, ax, ay = j['at']; k = j['size'][0] / (j['box'][2] - j['box'][0]); bx, by = j['box'][:2]; H = y1 - y0; W = x1 - x0; H += H % 2; W += W % 2; y1, x1 = y0 + H, x0 + W
    cut = lambda m, v: np.pad(m, ((0, max(0, y1 - m.shape[0])), (0, max(0, x1 - m.shape[1]))), constant_values=v)[y0:y1, x0:x1]
    # The second as it is, and not as a difference from the first: two pictures rounded each for itself add up to faint stripes on large even faces.
    g, al, g2, firm = cut(pics[0][0], .5), cut(a, 0), cut(pics[1][0], .5), cut(cov, 0); both = np.zeros((H * 2, W, 2), np.uint8); both[H:, :, 1] = 255
    g, g2 = filled(g, al > .004), filled(g2, firm > .5); g, g2 = (even(g), even(g2)) if p.get('grain') else (g, g2)
    both[:H, :, 0] = np.round(np.clip(g, 0, 1) * 255); both[:H, :, 1] = np.round(al * 255); both[H:, :, 0] = np.round(np.clip(g2, 0, 1) * 255)
    name = f'{id}-{size}'; save(f'{out}{name}.avif', both, quality=p.get('quality', 78), speed=2, **grained(p.get('grain')))
    box = [round(float(v), 4) for v in ((bx + x0 / k - ax) / u, (by + y0 / k - ay) / u, (bx + x1 / k - ax) / u, (by + y1 / k - ay) / u)]
    # far and view: from where it is seen, see off() in unpainted.js.
    s = {'file': name, 'size': [int(n) for n in size.split('x')], 'box': box, 'far': round(j['fit']['far'], 3), **({'view': [round(v, 4) for v in j['fit']['view']]} if 'view' in j['fit'] else {})}
    if 'pose' in j: piles.setdefault(id, {})[name] = j['pose']
    stills.setdefault(id, []).append((w, s)); print(name, (int(W), int(H * 2)), os.path.getsize(f'{out}{name}.avif'), 'bytes', s)
if bad: sys.exit('Where they stand is not written.')
for id, all in stills.items():
    missing = len(parts[id]['sizes']) - len(all)
    if missing: sys.exit(f'{id}: {missing} of its sizes have no photograph in build/unpainted. Where they stand is not written.')
    all = [s for _, s in sorted(all, key=lambda t: t[0])]; open(f'{HERE}/scenes/{id}.json', 'w').write('[\n' + ',\n'.join('  ' + json.dumps(s) for s in all) + '\n]\n')
    for f in glob.glob(f'{out}{id}-*.avif'):
        size = os.path.basename(f)[len(id) + 1:-5]  # "stamp-412x823" is another scene's
        if '-' not in size and size not in parts[id]['sizes']: os.remove(f); print(f, 'is not used any more')
    if id in piles: open(f'{STAGE}scenes/{id}-piles.js', 'w').write("// Written by scripts/unpainted/stills.py: where the parts lie on the stills of this scene, see its `pose` in scripts/unpainted/scenes. For the toy box: [part, x, y, z (hundredths), its turn as a quaternion (thousandths), 1 if it is held in place]\nexport const PILES = " + json.dumps(piles[id], separators=(',', ':')) + ';\n')
if stills: table()
