# The gull of the lighthouse, sculpted in Blender.
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/gull/sculpt.py -- webApp/src/webMain/resources/stage/scenes/gull-shape.js
#
# Made with scripts/clay.py, like the duck. Head, neck, chest and tail are one skin, which the page bends at the neck; the grey mantle
# is painted onto it, and the bill is one piece with its mouth pressed into it. Both are the same on either side, so only the
# right half is written down. A wing is one plump paddle with a dark tip, as on a wind-up toy. It is known twice, spread and folded
# onto the flank. Units are the stage's: it stands on y = 0, faces +z and is 1.14 high.
import sys, json, gzip, importlib.util, pathlib
import numpy as np

sys.dont_write_bytecode = True
spec = importlib.util.spec_from_file_location('clay', pathlib.Path(__file__).resolve().parent.parent / 'clay.py')
clay = importlib.util.module_from_spec(spec); spec.loader.exec_module(clay)
V, lerp, unit, smooth, cone, egg, melt, carve, mirror, both, string, pack, shade, order, b64, steps, faces, octa, grad, OUT = (getattr(clay, k) for k in (
    'V', 'lerp', 'unit', 'smooth', 'cone', 'egg', 'melt', 'carve', 'mirror', 'both', 'string', 'pack', 'shade', 'order', 'b64', 'steps', 'faces', 'octa', 'grad', 'OUT'))
STEP = 1 / 1024
TRIS = dict(BODY=3200, BILL=2600, FOOT=700)

# ---------------------------------------------------------------- the body, from the tail to the crown
EYE = V(.112, .975, .385)  # where an eye sits in the head
def trunk(q):  # what the wings lie on
    d = egg(q, V(0, .447, .0), (.402, .358, .432)); d = melt(d, egg(q, V(0, .55, .14), (.31, .32, .29)), .16)
    return melt(d, cone(q, V(0, .5, -.2), V(0, .655, -.6), .285, .07), .14)
def torso(q): return melt(trunk(q), cone(q, V(0, .64, .12), V(0, .9, .25), .228, .156), .12)
def tail(q):  # a flat wedge that gets wider towards its end
    a = -.17; c, s = np.cos(a), np.sin(a); x, y, z = q[:, 0], q[:, 1] - .635, -(q[:, 2] + .46); t, h = z * c - y * s, y * c + z * s
    u = np.clip(t / .42, 0, 1); w = .075 + .1 * u; end = .42 - .06 * (x / .175) ** 2
    h = h - .05 * u * u + .5 * x * x; e = np.stack([(x - w) * .97 + .03, np.maximum(t - end, -.05 - t) + .03, np.abs(h) - lerp(.062, .031, u) + .03], 1)
    return np.linalg.norm(np.maximum(e, 0), axis=1) + np.minimum(e.max(1), 0) - .03
def body(p):
    q = mirror(p); d = torso(q)
    d = melt(d, egg(q, V(.125, .185, .035), (.09, .08, .1)), .1)                                       # short trousers
    d = melt(d, tail(q), .09)
    h = egg(q, V(0, .944, .262), (.197, .196, .213)); h = melt(h, egg(q, V(.07, .885, .33), (.115, .1, .115)), .07)   # full cheeks
    h = melt(h, egg(q, V(0, .905, .42), (.088, .088, .075)), .06)                                               # out of which the bill grows
    h = melt(h, egg(q, EYE + V(-.014, .024, -.03), (.083, .074, .079)), .05)                                    # and a mound for each eye
    return melt(d, h, .07)
def mantle(v):  # below 0 where he is grey: painted on, from between the shoulders to the tail
    x, y, z = np.abs(v[:, 0]), v[:, 1], v[:, 2]; k = (np.sqrt((x / .36) ** 2 + ((z + .2) / .325) ** 2) - 1) * .33; k = -melt(-k, y - .56 - .12 * smooth(-z, .2, .5), .12); return -melt(-k, .7 - y - .6 * (z - .25), .14)

# ---------------------------------------------------------------- the bill: plain, hooked and shut. The lower half is narrower, ends before the hook, and both come out of the cheeks
def mouth(z): return .868 - .9 * np.maximum(0, z - .56) ** 2
def bill(p):
    q = mirror(p); n = V(1.25, 1, 1); x, y, z = q.T
    d = string(q * n, [(0, .911, .38), (0, .911, .5), (0, .897, .59), (0, .867, .67), (0, .84, .706)], (.082, .073, .056, .034, .017), 15) / 1.1
    low = string(q * n, [(0, .886, .34), (0, .885, .48), (0, .875, .57), (0, .863, .63)], (.047, .043, .032, .016), 9) / 1.1
    return melt(both(d, mouth(z) - y, .02), low, .01)

# ---------------------------------------------------------------- a foot: three toes, and the skin between them
def foot(p):
    x, y, z = p.T; d = string(p, [(0, .03, 0), (0, .1, -.012), (0, .23, -.012)], (.029, .024, .027), 7)
    for a in (-.56, 0, .56):
        l = .19 if a == 0 else .183; e = V(np.sin(a) * l, .021, np.cos(a) * l - .02); d = melt(d, cone(p, V(0, .03, 0), e, .025, .0165), .014)
    d = melt(d, cone(p, V(0, .026, -.02), V(0, .017, -.062), .02, .013), .02)
    r, a = np.hypot(x, z + .02), np.arctan2(x, z + .02); e = np.stack([r - .162 - .01 * np.cos(a * 2 * np.pi / .56) + .012, (np.abs(a) - .56) * .12 + .012, np.abs(y - .02) - .0155 + .012], 1)
    return melt(d, np.linalg.norm(np.maximum(e, 0), axis=1) + np.minimum(e.max(1), 0) - .012, .016)

# ---------------------------------------------------------------- the wing
def paddle(way, wide, high, dark, n=30, m=22):
    """The right wing, flat: x goes out, z forward. Along `way` it is so wide and so high at each point, and round at its ends. From `dark` on it is."""
    s = np.linspace(0, 1, len(way)); line = np.linspace(0, 1, 200); curve = lambda a: np.interp(t, line, smoothly(s, np.array(a, float)))
    t = np.sort(np.append((1 - np.cos(np.linspace(0, np.pi, n))) / 2, (dark - .0015, dark + .0015))); n += 2
    c = np.stack([curve([q[0] for q in way]), curve([q[1] for q in way])], 1); g = unit(np.gradient(c, t, axis=0)); a = np.arange(m) / m * 2 * np.pi; soft = lambda q: np.sign(q) * np.abs(q) ** .85
    end = np.sqrt(np.clip(1 - np.abs(2 * t - 1) ** 5, 0, 1)); w, h = curve(wide) * end, curve(high) * end ** .8; v, f = [], []
    for i in range(1, n - 1): o = soft(np.cos(a)) * w[i]; v += list(np.stack([c[i, 0] - g[i, 1] * o, soft(np.sin(a)) * h[i], c[i, 1] + g[i, 0] * o], 1))
    v += [(c[0, 0], 0, c[0, 1]), (c[-1, 0], 0, c[-1, 1])]; hue = np.append(np.repeat(t[1:-1] > dark, m), (False, True)).astype(int); p, q = len(v) - 2, len(v) - 1
    for i in range(n - 3):
        for k in range(m): b, d = i * m + k, i * m + (k + 1) % m; f += [(b, d, d + m), (b, d + m, b + m)]
    for k in range(m): f += [(p, (k + 1) % m, k), (q, (n - 3) * m + k, (n - 3) * m + (k + 1) % m)]
    v, f = np.array(v), np.array(f); r = v - v.mean(0); vol = (r[f[:, 0]] * np.cross(r[f[:, 1]], r[f[:, 2]])).sum(); return v, (f if vol > 0 else f[:, ::-1]), hue
def smoothly(s, a):  # a smooth line through a few numbers
    x = np.linspace(0, 1, 200); k = np.minimum((x * (len(a) - 1)).astype(int), len(a) - 2); f = x * (len(a) - 1) - k; q = lambda o: a[np.clip(k + o, 0, len(a) - 1)]
    return .5 * (2 * q(0) + (q(1) - q(-1)) * f + (2 * q(-1) - 5 * q(0) + 4 * q(1) - q(2)) * f * f + (3 * q(0) - q(-1) - 3 * q(1) + q(2)) * f ** 3)
def wing(): return paddle([(-.16, -.02), (.15, -.01), (.46, .005), (.77, -.02), (1.07, -.08)], (.165, .2, .215, .185, .125), (.056, .073, .07, .064, .056), .76)
def spread(v):  # a gull's wing: up from the shoulder, and down from the wrist
    x = v[:, 0]; u = np.clip((x + .16) / 1.23, 0, 1); return v + np.stack([0 * x, .15 * np.sin(np.minimum(u * 1.25, 1.15) * np.pi * .8) - .1 * u - .08 * u ** 4, .05 * np.sin(np.pi * np.clip(u / .75, 0, 1)) - .05 * u ** 2], 1)
AT = V(.375, .57, .05)  # the joint of a folded wing, and how it is turned there: out becomes back, forward becomes up
def rest():
    fx = unit(V(-.3, .12, -1)); fz = V(-.45, 1, 0); fz = unit(fz - fx * (fz @ fx)); return np.stack([fx, np.cross(fz, fx), fz], 1)
def saddle(q): return melt(torso(q), cone(q, V(0, .53, -.25), V(0, .735, -.98), .24, .05), .12)
def folded(v):  # laid along the flank: shorter, and low enough to stay below his head and off his tail. In the wing's own space, at its joint
    x, h, c = v.T; u = np.clip((x + .16) / 1.23, 0, 1); z = .22 - .77 * u; mid = np.stack([0 * u, .5 + .1 * u, z], 1); r = lerp(.4, .2, u); phi = lerp(1.4, 1.42, u) - c * lerp(.88, .68, u) / r
    way = np.stack([np.sin(phi), np.cos(phi), 0 * phi], 1); out = -h - .012; t = np.full(len(v), .75)
    for _ in range(60): t -= (saddle(mid + way * t[:, None]) - out) * .75
    return ((mid + way * t[:, None]) - AT) @ rest()

# ---------------------------------------------------------------- packing
def halve(v, n, f, near):  # what is right of the middle; the corners along the cut lie exactly on it
    v, n = v.copy(), n.copy(); on = np.abs(v[:, 0]) < near; v[on, 0] = 0; new, seen, out = [], {}, []
    def cut(a, b):
        k = (min(a, b), max(a, b))
        if k not in seen: t = v[k[0], 0] / (v[k[0], 0] - v[k[1], 0]); seen[k] = len(v) + len(new); new.append((lerp(v[k[0]], v[k[1]], t) * V(0, 1, 1), lerp(n[k[0]], n[k[1]], t)))
        return seen[k]
    for t in f.tolist():
        s = np.sign(v[t, 0]).astype(int)
        if s.max() <= 0: continue
        if s.min() >= 0: out.append(t); continue
        i = next(i for i in range(3) if s[i] != 0 and all(s[j] != s[i] for j in range(3) if j != i)) if 0 not in s else int(np.argmax(s)); a, b, c = t[i], t[(i + 1) % 3], t[(i + 2) % 3]
        if 0 in s: d = cut(a, b if s[(i + 1) % 3] < 0 else c); out.append([a, d, c] if s[(i + 1) % 3] < 0 else [a, b, d]); continue
        p, q = cut(a, b), cut(a, c); out += [[a, p, q]] if s[i] > 0 else [[p, b, c], [p, c, q]]
    if new: v = np.concatenate([v, [q[0] for q in new]]); n = np.concatenate([n, [q[1] for q in new]])
    n[v[:, 0] == 0, 0] = 0; return tidy(v, unit(n), np.array(out))
def tidy(v, n, f):  # without the corners that nothing uses
    use = np.unique(f); num = np.full(len(v), -1); num[use] = np.arange(len(use)); v, n, f = v[use], n[use], num[f]; f, o = order(f, len(v)); return v[o], n[o], f
def drop(part, field, depth):  # without what lies deeper than that in something else
    v, n, f = part; d = field(v); return tidy(v, n, f[~(d[f] < -depth).all(1)])
def sculpt():
    q = {}
    q['BODY'] = pack(body, V(-.42, .05, -.95), V(.42, 1.18, .53), .0135, TRIS['BODY'])
    q['BILL'] = drop(pack(bill, V(-.1, .72, .28), V(.1, 1.02, .76), .0052, TRIS['BILL']), body, .012)
    q['FOOT'] = pack(foot, V(-.14, -.01, -.1), V(.14, .28, .2), .0058, TRIS['FOOT'])
    for k, near in (('BODY', .009), ('BILL', .004)): q[k] = halve(*q[k], near)
    v, n, f = q['BODY']; f, o, grey, _ = clay._cat.cut(f, mantle(v), dict(v=v, n=n)); f, k = order(f, len(grey)); q['BODY'] = o['v'][k], unit(o['n'][k]), f; return q, grey[k]
def other(part): v, n, f = part; return v * V(-1, 1, 1), n * V(-1, 1, 1), f[:, ::-1]
def join(parts):
    at = 0; V_, N_, F_ = [], [], []
    for v, n, f in parts: V_.append(v); N_.append(n); F_.append(f + at); at += len(v)
    return np.concatenate(V_), np.concatenate(N_), np.concatenate(F_)
def pack_wing(): flat, f, hue = wing(); f, o = order(f, len(flat)); flat, hue = flat[o], hue[o]; return spread(flat), folded(flat), hue, f
def normals(v, f): n = np.zeros_like(v); c = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]]); [np.add.at(n, f[:, i], c) for i in range(3)]; return unit(n)

if __name__ == '__main__':
    q, grey = sculpt(); S = .65; W, F, hue, wf = pack_wing(); whole = {k: join([q[k], other(q[k])]) for k in ('BODY', 'BILL')}; foot_at = V(.12, 0, .05); fv = q['FOOT'][0] + foot_at
    near = dict(BODY=[], BILL=[], FOOT=[whole['BODY']])  # no shade where the bill leaves the head: it would draw ticks there
    with open(OUT[0], 'w') as fh:
        fh.write("// The gull's shape. Written by scripts/gull/sculpt.py, which sculpts it in Blender: change it there, not here.\n")
        for k, (v, n, f) in q.items():
            w = v + (foot_at if k == 'FOOT' else 0); more = [(b * S, c) for b, _, c in near[k]] + ([] if k == 'FOOT' else [(other(q[k])[0] * S, other(q[k])[2])])
            dark = shade(w * S, n, f, more, rays=72, floor=k != 'BILL')
            fh.write(f'export const {k} = {json.dumps(dict(corners=len(v), faces=faces(f), at=steps(np.round(v / STEP).astype(int)), way=steps(octa(n)), dark=b64(np.round(np.clip(dark, 0, 1) * 63) * 4), step=STEP, **(dict(hue=b64(grey)) if k == 'BODY' else {})))};\n'); print(k, len(v), len(f), v.min(0).round(3), v.max(0).round(3), 'dark', dark.min().round(2), dark.mean().round(2))
        dark = shade(W * S, normals(W, wf), wf, rays=72, floor=False)
        fh.write(f'export const WING = {json.dumps(dict(corners=len(W), faces=faces(wf), at=steps(np.round(W / STEP).astype(int)), fold=steps(np.round(F / STEP).astype(int)), dark=b64(np.round(np.clip(dark, 0, 1) * 63) * 4), hue=b64(hue), step=STEP))};\n'); print('WING', len(W), len(wf), W.min(0).round(3), W.max(0).round(3), 'dark', dark.min().round(2), dark.mean().round(2))
        m = rest(); fh.write(f'/** Where a folded wing has its joint, and how it is turned there: the ways its own x, y and z go. */\nexport const JOINT = {json.dumps(dict(at=AT.tolist(), x=m[:, 0].round(5).tolist(), y=m[:, 1].round(5).tolist(), z=m[:, 2].round(5).tolist()))};\n')
    raw = open(OUT[0], 'rb').read(); print('BYTES', len(raw), 'GZ', len(gzip.compress(raw, 9)))
    if len(OUT) > 1:  # to look at with view.py: put together, folded and spread
        turn = lambda v: v @ rest().T + AT; R = {**{k: whole[k] for k in whole}, 'FEET': join([(fv, q['FOOT'][1], q['FOOT'][2]), other((fv, q['FOOT'][1], q['FOOT'][2]))])}
        for name, w in (('FOLD', turn(F)), ('SPREAD', W + V(.25, .62, .05))):
            for i, h in enumerate(('GREY', 'DARK')): fi = wf[(hue[wf] == i).any(1)]; a = tidy(w, normals(w, wf), fi); R[f'{name}{h}'] = join([a, other(a)])
        import math
        def globe(c, r, cut=None, n=16, m=24):
            v = [c + r * V(math.sin(i / n * math.pi) * math.cos(k / m * 2 * math.pi), math.cos(i / n * math.pi), math.sin(i / n * math.pi) * math.sin(k / m * 2 * math.pi)) for i in range(n + 1) for k in range(m)]
            f = [t for i in range(n if not cut else n // 2) for k in range(m) for t in ((i * m + k, i * m + (k + 1) % m, (i + 1) * m + k), (i * m + (k + 1) % m, (i + 1) * m + (k + 1) % m, (i + 1) * m + k))]; v, f = np.array(v), np.array(f); return v, unit(v - c), f
        R['EYES'] = join([globe(EYE * V(s, 1, 1), .067) for s in (-1, 1)]); R['LIDS'] = join([globe(EYE * V(s, 1, 1), .0745, True) for s in (-1, 1)]); R['PUPILS'] = join([globe(EYE * V(s, 1, 1) + unit(V(s * .3, -.02, 1)) * .036, .042) for s in (-1, 1)])
        with open(OUT[1], 'w') as fh:
            for k, (v, n, f) in R.items(): fh.write(f'export const {k} = {json.dumps(dict(corners=len(v), faces=faces(f), at=steps(np.round(v / STEP).astype(int)), step=STEP))};\n')
