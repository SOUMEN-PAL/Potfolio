# The crumpled sheets in Writing and in Contact's box: a page that is really crushed, in a small cloth simulation of its own.
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/paper/crumple.py -- webApp/src/webMain/resources/stage/scenes/paper-shape.js
#
# The sheet has the page's own proportions and starts as it hangs in the air when it is torn out (notes.js, freePose). Paper hardly
# stretches, and where it was bent sharply it stays bent: that alone gives broad planes with hard ridges between them. Two hands,
# here a shrinking hollow with flat sides that turn, press it into a ball. Then all corners that lie in a plane are taken out, so
# that the few triangles left run along the folds. Every corner knows its place on the flat sheet, so the page can go through the
# moments of the crush, and what is printed on the sheet breaks at the folds.
import sys, json, heapq, pathlib, importlib.util
import numpy as np

SW, SH, KP, BR = 3.5, 1024 * 3.5 / 790, .055, .44   # the sheet, how it hangs, and the ball it ends as: all as in notes.js
NU, NV = 56, 72                                      # the grid it is crushed on
S = np.s_

# ---------------------------------------------------------------- the crush
def crush(seed, flap, stops, small=.62, hold=.045, stiff=1):
    """flap: which corner of the page gets away. stops: at which sizes of the hollow a moment is kept."""
    rnd = np.random.default_rng(seed); u, w = np.meshgrid(np.linspace(-.5, .5, NU + 1), np.linspace(.5, -.5, NV + 1)); a = KP * w * SH
    X = np.stack([u * SW, np.sin(a) / KP, -(1 - np.cos(a)) / KP], -1); P = X.copy(); n = X.shape[0] * X.shape[1]
    hx, hy = SW / NU, SH / NV; hd = np.hypot(hx, hy); ids = np.arange(n).reshape(X.shape[:2]); gj, gi = np.divmod(np.arange(n), NU + 1)
    rigid = [(S[:, s:NU:2], S[:, s + 1::2], hx) for s in (0, 1)] + [(S[s:NV:2, :], S[s + 1::2, :], hy) for s in (0, 1)]
    rigid += [(S[s:NV:2, :-1], S[s + 1::2, 1:], hd) for s in (0, 1)] + [(S[s:NV:2, 1:], S[s + 1::2, :-1], hd) for s in (0, 1)]
    bends = []
    for d, h in ((2, 0), (0, 2), (4, 0), (0, 4), (7, 0), (0, 7)):   # over two, four and seven corners
        m = max(d, h)
        for s in range(2 * m):
            if h: A = [q for q in range(NU + 1 - m) if q % (2 * m) == s]; pa, pb = S[:, A], S[:, [q + m for q in A]]
            else: A = [q for q in range(NV + 1 - m) if q % (2 * m) == s]; pa, pb = S[A, :], S[[q + m for q in A], :]
            if A: r = np.linalg.norm(X[pa] - X[pb], axis=-1); bends.append([pa, pb, r.copy(), r, {2: .3, 4: .22, 7: .1}[m] * stiff])
    far = np.hypot((u - flap[0] * .5) * SW, (w - flap[1] * .5) * SH); loose = np.clip(1.15 - far / .62, 0, 1)   # near that corner the hands don't close
    def press(k, R, N, off, soft):
        nonlocal X
        l = np.linalg.norm(X, axis=-1); lim = R * (1 + .3 * loose); over = np.maximum(l - lim, 0); X -= X / np.maximum(l, 1e-9)[..., None] * (over * soft)[..., None]
        for q, o in zip(N, off): d = np.maximum(X @ q - lim * o, 0) * soft; X -= d[..., None] * q
        for q in tips if R < 1.1 else (): d = X - q * R * .98; l = np.linalg.norm(d, axis=-1); X += d * (np.maximum(.4 * R - l, 0) / np.maximum(l, 1e-9) * soft)[..., None]   # finger tips
        return over
    def apart(th):                                   # layers keep a little distance: corners that are close now and far apart on the sheet
        nonlocal X
        x = X.reshape(-1, 3); c = np.floor((x - x.min(0)) / th).astype(np.int64); m = c.max(0) + 3; key = (c[:, 0] * m[1] + c[:, 1]) * m[2] + c[:, 2]; o = np.argsort(key); k = key[o]; A, B = [], []
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                for l in (-1, 0, 1):
                    t = (i * m[1] + j) * m[2] + l
                    if t < 0: continue
                    lo, hi = np.searchsorted(k, k + t), np.searchsorted(k, k + t, 'right'); c_ = hi - lo; e = np.nonzero(c_)[0]
                    if len(e): r = np.repeat(e, c_[e]); q = np.arange(len(r)) - np.repeat(np.cumsum(c_[e]) - c_[e], c_[e]) + np.repeat(lo[e], c_[e]); g = (r < q) if t == 0 else np.ones(len(r), bool); A.append(o[r[g]]); B.append(o[q[g]])
        if not A: return
        A, B = np.concatenate(A), np.concatenate(B); g = (abs(gj[A] - gj[B]) > 3) | (abs(gi[A] - gi[B]) > 3); A, B = A[g], B[g]
        d = x[B] - x[A]; l = np.linalg.norm(d, axis=1); g = l < th; A, B, d, l = A[g], B[g], d[g], np.maximum(l[g], 1e-6); f = d * ((th - l) / l * .5)[:, None]; cnt = np.bincount(np.concatenate([A, B]), minlength=n)
        y = np.zeros_like(x); np.add.at(y, A, -f); np.add.at(y, B, f); X = (x + y / np.maximum(cnt, 1)[:, None] * 1.4).reshape(X.shape)
    # A push here and there to begin with, or it would only be squeezed in its own plane.
    T = 1000; R0 = 2.95; moments = []; bump = np.zeros(X.shape)
    for _ in range(5): c = rnd.uniform(-.45, .45, 2); bump[..., 2] += rnd.choice([-1, 1]) * np.exp(-(((u - c[0]) * SW) ** 2 + ((w - c[1]) * SH) ** 2) / rnd.uniform(.3, 1.0))
    tips = rnd.normal(size=(4, 3)); tips /= np.linalg.norm(tips, axis=1, keepdims=True); V = bump * .012; N = off = None; left = list(stops)
    for t in range(T + 160):
        k = min(1, t / T); R = small + (R0 - small) * (1 - k) ** 1.7 if t < T else small * (1 + .05 * min(1, (t - T) / 60))
        if t % 125 == 0 and t < T: q = rnd.normal(size=(9, 3)); N = q / np.linalg.norm(q, axis=1, keepdims=True); off = rnd.uniform(.72, .96, 9) if t < T - 130 else rnd.uniform(.76, .95, 9)
        P = X.copy(); X = X + V
        for it in range(10):
            for pa, pb, r0, r, s in bends:
                d = X[pb] - X[pa]; l = np.maximum(np.linalg.norm(d, axis=-1), 1e-9); d *= (np.minimum(l - r, 0) / l * .5 * s)[..., None]; X[pa] += d; X[pb] -= d
            if it % 5 == 0: apart(hold)
            press(k, R, N, off, .5)
            for pa, pb, L in rigid:
                d = X[pb] - X[pa]; l = np.maximum(np.linalg.norm(d, axis=-1), 1e-9); d *= ((l - L) / l * .5)[..., None]; X[pa] += d; X[pb] -= d
        for b in bends:                              # a sharp fold stays
            l = np.linalg.norm(X[b[1]] - X[b[0]], axis=-1); y = l < .86 * b[2]; b[3][y] += (l[y] - b[3][y]) * .12
        V = (X - P) * .55; g = np.linalg.norm(V, axis=-1, keepdims=True); V *= np.minimum(1, .05 / np.maximum(g, 1e-9))
        if left and R <= left[0]: moments.append(X.copy()); left.pop(0)
    moments.append(X.copy()); st = np.concatenate([(np.linalg.norm(X[a] - X[b], axis=-1) / L).ravel() for a, b, L in rigid]); print('stretch', np.percentile(st, [1, 10, 50, 90, 99]).round(3), 'reach', np.percentile(np.linalg.norm(X, axis=-1), [50, 90, 100]).round(3))
    return moments

# ---------------------------------------------------------------- the few triangles that matter
def thin(moments, tris, weights):
    """Takes corners out one by one, always the one that changes the shape least; weights: how much each moment counts."""
    n = (NU + 1) * (NV + 1); gj, gi = np.divmod(np.arange(n), NU + 1); F = {}; at = [set() for _ in range(n)]; k = 0
    for j in range(NV):
        for i in range(NU):
            a, b, c, d = j * (NU + 1) + i, j * (NU + 1) + i + 1, (j + 1) * (NU + 1) + i, (j + 1) * (NU + 1) + i + 1; m = moments[-1].reshape(-1, 3)
            for f in (((a, c, b), (b, c, d)) if np.linalg.norm(m[b] - m[c]) < np.linalg.norm(m[a] - m[d]) else ((a, c, d), (a, d, b))): F[k] = f; [at[q].add(k) for q in f]; k += 1
    P = [m.reshape(-1, 3) for m in moments]; Q = [np.zeros((n, 10)) for _ in P]
    def plane(Q, i, nrm, d, w): a, b, c = nrm; Q[i] += w * np.array([a * a, a * b, a * c, a * d, b * b, b * c, b * d, c * c, c * d, d * d])
    for f in F.values():
        for p, q, w in zip(P, Q, weights):
            x, y, z = p[list(f)]; c = np.cross(y - x, z - x); l = np.linalg.norm(c); nn = c / max(l, 1e-12)
            for i in f: plane(q, i, nn, -nn @ x, w * l)
    rim = lambda i: (gi[i] == 0) + 2 * (gi[i] == NU) + 4 * (gj[i] == 0) + 8 * (gj[i] == NV)
    for i in range(n):                               # the sheet's own edge keeps its shape too
        if rim(i):
            for j in (i + 1, i + NU + 1):
                if j < n and rim(i) & rim(j):
                    for p, q, w in zip(P, Q, weights):
                        e = p[j] - p[i]; f = next(iter(at[i] & at[j])); x, y, z = p[list(F[f])]; c = np.cross(np.cross(y - x, z - x), e); c /= max(np.linalg.norm(c), 1e-12); [plane(q, o, c, -c @ p[i], w * np.linalg.norm(e) ** 2 * 3) for o in (i, j)]
    Q = [q for q in Q]
    def cost(a, b):                                  # a goes into b
        s = 0
        for p, q in zip(P, Q): x, y, z = p[b]; m = q[a] + q[b]; s += m @ np.array([x * x, 2 * x * y, 2 * x * z, 2 * x, y * y, 2 * y * z, 2 * y, z * z, 2 * z, 1])
        return s + 2e-7 * ((gi[a] - gi[b]) ** 2 + (gj[a] - gj[b]) ** 2)
    ver = np.zeros(n, int); heap = []; near = lambda a: {q for f in at[a] for q in F[f]} - {a}
    def offer(a):
        for b in near(a):
            if not (rim(a) and (rim(a) & rim(b)) != rim(a)): heapq.heappush(heap, (cost(a, b), a, b, ver[a], ver[b]))
    for a in range(n): offer(a)
    area = lambda f: (gi[f[1]] - gi[f[0]]) * (gj[f[2]] - gj[f[0]]) - (gi[f[2]] - gi[f[0]]) * (gj[f[1]] - gj[f[0]]); sign = np.sign(area(F[0])); last = P[-1]
    way = lambda f: np.cross(last[f[1]] - last[f[0]], last[f[2]] - last[f[0]])
    while len(F) > tris and heap:
        c, a, b, va, vb = heapq.heappop(heap)
        if va != ver[a] or vb != ver[b] or not at[a]: continue
        both = at[a] & at[b]; ok = len(near(a) & near(b)) == len(both)
        for f in at[a] - both:                       # no triangle may turn over, on the sheet or on the ball, or become a sliver
            g = tuple(b if q == a else q for q in F[f]); s = area(g) * sign
            if s < 1: ok = False; break
            u, w = way(F[f]), way(g); e = max(np.linalg.norm(last[g[i]] - last[g[i - 1]]) for i in range(3)); lw = np.linalg.norm(w)
            if u @ w < .15 * np.linalg.norm(u) * lw or lw < .1 * e * e: ok = False; break
        if not ok: continue
        for f in both: [at[q].discard(f) for q in F[f]]; del F[f]
        for f in list(at[a]): F[f] = tuple(b if q == a else q for q in F[f]); at[b].add(f)
        at[a] = set()
        for q in Q: q[b] += q[a]
        ver[a] += 1; ver[b] += 1; offer(b)
        for o in near(b): [heapq.heappush(heap, (cost(o, b), o, b, ver[o], ver[b]))] if not (rim(o) and (rim(o) & rim(b)) != rim(o)) else None
    f = np.array(list(F.values())); keep = np.unique(f); new = np.full(n, -1); new[keep] = np.arange(len(keep)); print('thin', len(keep), len(f))
    return gi[keep], gj[keep], [p[keep] for p in P], new[f]

# ---------------------------------------------------------------- how it looks and lies, and the packing
def packed(name, seed, flap, stiff, stops, tris, fh):
    """Written: the triangles, every corner's place on the grid of the flat sheet, where it is at each moment, how much light gets there, and the sides the ball can lie on."""
    import bmesh; from mathutils.bvhtree import BVHTree; from mathutils import Vector
    # Crushed less tightly than it has to look, and made smaller on the way: broader planes, smaller print.
    m = crush(seed, flap, stops, stiff=stiff); k = .42 / np.percentile(np.linalg.norm(m[-1], axis=-1), 90); m = [q * k ** e for q, e in zip(m, (.3, .7, 1) if len(m) > 1 else (1,))]; i, j, P, f = thin(m, tris, [.02] * (len(m) - 1) + [1])
    f, o = clay.order(f, len(i)); i, j, P = i[o], j[o], [p[o] for p in P]; ball = P[-1]
    # Both sides of the sheet are seen, so a corner is as light as the lighter of the two.
    tree = BVHTree.FromPolygons(ball.tolist(), f.tolist()); n = np.zeros_like(ball); c = np.cross(ball[f[:, 1]] - ball[f[:, 0]], ball[f[:, 2]] - ball[f[:, 0]]); [np.add.at(n, f[:, k], c) for k in range(3)]; n /= np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-9)
    r = np.random.default_rng(5).normal(size=(140, 3)); r /= np.linalg.norm(r, axis=1, keepdims=True); light = np.zeros(len(ball))
    for k, (p, q) in enumerate(zip(ball, n)):
        for s in (q, -q):
            d = r[r @ s > .1]; light[k] = max(light[k], np.mean([tree.ray_cast(Vector(p + s * .014), Vector(e), 1.0)[0] is None for e in d]))
    bm = bmesh.new(); [bm.verts.new(p) for p in ball]; bmesh.ops.convex_hull(bm, input=bm.verts); core = ball[np.linalg.norm(ball, axis=1) < .5].mean(0); sides = []
    for t in bm.faces:
        a, b, c = (np.array(v.co) for v in t.verts[:3]); q = np.cross(b - a, c - a); l = np.linalg.norm(q)
        if l < 1e-6: continue
        q /= l; q *= np.sign(q @ (a - core)); h = q @ a; x = core + q * (h - q @ core); w = [np.cross(v - u, x - u) @ q for u, v in ((a, b), (b, c), (c, a))]
        if h < .46 and (min(w) > -.004 or max(w) < .004): sides.append((float(h), q))
    few = []; [few.append((h, q)) for h, q in sorted(sides, key=lambda s: s[0]) if all(q @ w < .93 for _, w in few)]; sides = [[*q.round(2).tolist(), round(h, 3)] for h, q in few]
    d = dict(corners=len(i), faces=clay.faces(f), on=clay.steps(np.stack([i, j], 1)), moments=[clay.steps(np.round(p * 32).astype(int)) for p in P[:-1]], ball=clay.steps(np.round(ball * 256).astype(int)), light=clay.b64(np.round(np.clip(light, 0, 1) * 31) * 8), sides=sides)
    fh.write(f'export const {name} = {json.dumps(d)};\n'); print(name, len(i), 'corners', len(f), 'triangles', len(sides), 'sides', 'light', light.min().round(2), light.mean().round(2), 'JS', len(json.dumps(d)))

if __name__ == '__main__':
    sys.dont_write_bytecode = True; spec = importlib.util.spec_from_file_location('clay', pathlib.Path(__file__).resolve().parent.parent / 'clay.py'); clay = importlib.util.module_from_spec(spec); spec.loader.exec_module(clay)
    with open(clay.OUT[0], 'w') as fh:
        fh.write('// Two crumpled sheets of paper. Written by scripts/paper/crumple.py, which crushes them: change them there, not here.\n')
        packed('CRUSH', 2, (1, 1), .5, (1.6, 1.0), 880, fh); packed('BALL', 3, (1, 1), .5, (), 820, fh)
    import gzip; raw = open(clay.OUT[0], 'rb').read(); print('BYTES', len(raw), 'GZ', len(gzip.compress(raw, 9)))
