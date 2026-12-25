# The cat of the charging stage, sculpted in Blender.
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/cat/sculpt.py -- webApp/src/webMain/resources/stage/scenes/cat-shape.js
#
# Its shape is a distance field: rounded cones and ellipsoids that melt into each other. OpenVDB turns the standing cat into one
# closed skin, and that same skin is laid onto the field of every other pose. So all poses share their triangles, and the page can
# blend between them. Units are the stage's: it stands on y = 0, faces +z and is about 0.87 high when it sits.
#
# It is the cat of the EV app's charging notification. Its character sheet counts in units of a skull 100 wide and 88 high (U here),
# and its house rules hold: lime is for its left eye and the collar, the other eye is white, nose and mouth are white, ears are fur.
import sys, json, base64
import numpy as np, openvdb, bpy, bmesh
from mathutils.bvhtree import BVHTree
from mathutils import Vector

OUT = sys.argv[sys.argv.index('--') + 1:]
V = lambda *a: np.array(a, float)
U = .0035
lerp = lambda a, b, t: a + (b - a) * t
unit = lambda v: v / np.maximum(np.linalg.norm(v, axis=-1, keepdims=True), 1e-9)
smooth = lambda x, a, b: (lambda t: t * t * (3 - 2 * t))(np.clip((x - a) / (b - a), 0, 1))

# ---------------------------------------------------------------- distance fields
def cone(p, a, b, r1, r2):  # a rounded cone from a (radius r1) to b (radius r2)
    ba = b - a; l2 = ba @ ba; rr = r1 - r2; a2 = l2 - rr * rr; il2 = 1 / l2
    pa = p - a; y = pa @ ba; z = y - l2; x2 = ((pa * l2 - y[:, None] * ba) ** 2).sum(1); y2 = y * y * l2; z2 = z * z * l2
    k = np.sign(rr) * rr * rr * x2
    d = (np.sqrt(np.maximum(x2 * a2 * il2, 0)) + y * rr) * il2 - r1
    d = np.where(np.sign(y) * a2 * y2 < k, np.sqrt(x2 + y2) * il2 - r1, d)
    return np.where(np.sign(z) * a2 * z2 > k, np.sqrt(x2 + z2) * il2 - r2, d)
def egg(p, c, r, rx=0, ry=0, rz=0):  # an ellipsoid, turned
    q = (p - c) @ rot(rx, ry, rz); r = np.asarray(r, float)
    k0 = np.linalg.norm(q / r, axis=1); k1 = np.linalg.norm(q / (r * r), axis=1)
    return np.where(k1 < 1e-6, -r.min(), k0 * (k0 - 1) / np.maximum(k1, 1e-6))
def rot(rx, ry, rz):
    c, s = np.cos, np.sin
    X = np.array([[1, 0, 0], [0, c(rx), -s(rx)], [0, s(rx), c(rx)]]); Y = np.array([[c(ry), 0, s(ry)], [0, 1, 0], [-s(ry), 0, c(ry)]]); Z = np.array([[c(rz), -s(rz), 0], [s(rz), c(rz), 0], [0, 0, 1]])
    return Y @ X @ Z
def melt(a, b, k):  # union with a soft seam
    h = np.maximum(k - np.abs(a - b), 0) / k; return np.minimum(a, b) - h * h * h * k / 6
def carve(a, b, k): return -melt(-a, b, k)  # a without b

def skin_of(field, lo, hi, voxel, tris):
    n = np.ceil((hi - lo) / voxel).astype(int); g = [lo[i] + np.arange(n[i]) * voxel for i in range(3)]
    P = np.stack(np.meshgrid(*g, indexing='ij'), -1).reshape(-1, 3)
    d = np.concatenate([field(P[i:i + 400000]) for i in range(0, len(P), 400000)]).reshape(n)
    grid = openvdb.FloatGrid(1.0); grid.copyFromArray(d.astype(np.float32)); pts, quads = grid.convertToQuads(0.0)
    pts = lo + np.asarray(pts, float) * voxel; me = bpy.data.meshes.new('skin'); me.from_pydata(pts.tolist(), [], np.asarray(quads).tolist()); me.update()
    ob = bpy.data.objects.new('skin', me); bpy.context.collection.objects.link(ob); bpy.context.view_layer.objects.active = ob
    m = ob.modifiers.new('fewer', 'DECIMATE'); m.ratio = min(1, tris / (2 * len(quads))); m.use_symmetry = False
    m2 = ob.modifiers.new('tri', 'TRIANGULATE'); me = ob.evaluated_get(bpy.context.evaluated_depsgraph_get()).to_mesh()
    v = np.array([q.co[:] for q in me.vertices], float); f = np.array([q.vertices[:] for q in me.polygons], int); bpy.data.objects.remove(ob)
    vol = (v[f[:, 0]] * np.cross(v[f[:, 1]], v[f[:, 2]])).sum()
    return v, (f if vol > 0 else f[:, ::-1])
def grad(field, p, e=0.0012):
    return np.stack([field(p + V(*(e * (i == j) for j in range(3)))) - field(p - V(*(e * (i == j) for j in range(3)))) for i in range(3)], 1) / (2 * e)
def neighbours(n, f):
    e = np.unique(np.sort(np.concatenate([f[:, [0, 1]], f[:, [1, 2]], f[:, [2, 0]]]), 1), axis=0); return np.concatenate([e, e[:, ::-1]])
def even(v, e):  # the mean of every corner's neighbours
    s = np.zeros_like(v); np.add.at(s, e[:, 0], v[e[:, 1]]); return s / np.bincount(e[:, 0], minlength=len(v))[:, None]
def settle(field, v, e, rounds=24, slide=0.35):  # onto the skin of the field, evenly spread
    for i in range(rounds):
        g = grad(field, v); n = unit(g); d = field(v); v = v - n * np.clip(d, -0.03, 0.03)[:, None]
        if i < rounds - 5: t = even(v, e) - v; v = v + slide * (t - (t * n).sum(1)[:, None] * n)
    return v, unit(grad(field, v))

def untangle(field, v, f, e, rounds=60):  # corners of triangles that look inwards, and their neighbours, are pulled apart until none is left
    for i in range(rounds):
        c = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]]); m = grad(field, v[f].mean(1)); bad = (unit(c) * unit(m)).sum(1) < .25
        if not bad.any(): break
        w = np.zeros(len(v)); w[f[bad].ravel()] = 1
        for _ in range(3): w = np.maximum(w, np.minimum(1, even(w[:, None], e)[:, 0] * 1.6))
        t = even(v, e) - v; v = v + (w * .6)[:, None] * t; v, _ = settle(field, v, e, 2, 0)
    return settle(field, v, e, 3, 0)

# ---------------------------------------------------------------- the body
SIDES = (-1, 1)
def pose_sit():
    j = dict(rhip=V(.165, .15, .15), rbelly=V(.16, .15, .12), head=V(0, .64, .062), hip=V(0, .152, -.08), belly=V(0, .25, -.045), chest=V(0, .372, .012), bib=V(0, .36, .05), neck=V(0, .55, .05))
    for s in SIDES:
        j |= {('shoulder', s): V(s * .068, .345, .06), ('wrist', s): V(s * .056, .085, .142), ('heel', s): V(s * .057, .042, .142), ('toe', s): V(s * .06, .036, .175),
              ('thigh', s): V(s * .118, .124, -.07), ('knee', s): V(s * .15, .14, .045), ('hock', s): V(s * .155, .052, -.03), ('hheel', s): V(s * .16, .042, .045), ('htoe', s): V(s * .17, .036, .125)}
    return j
def pose_stand(front=(0, 0), back=(0, 0), fl=(0, 0), bl=(0, 0)):
    j = dict(rhip=V(.12, .118, .122), rbelly=V(.12, .115, .108), head=V(0, .432, .25), hip=V(0, .268, -.17), belly=V(0, .262, -.03), chest=V(0, .282, .11), bib=V(0, .27, .145), neck=V(0, .392, .2))
    for i, s in enumerate(SIDES):
        a, b, u, w = front[i], back[i], fl[i], bl[i]
        j |= {('shoulder', s): V(s * .07, .25, .125), ('wrist', s): V(s * .068, .086 + u, .135 + a * .8 - u * .35), ('heel', s): V(s * .068, .042 + u * .8, .138 + a - u * .5), ('toe', s): V(s * .069, .036 + u * .5, .172 + a - u * .3),
              ('thigh', s): V(s * .074, .236, -.165), ('knee', s): V(s * .082, .155 + w * .4, -.135 + b * .5 + w * .5), ('hock', s): V(s * .082, .088 + w, -.2 + b * .85), ('hheel', s): V(s * .082, .042 + w * .9, -.185 + b), ('htoe', s): V(s * .084, .036 + w * .5, -.145 + b)}
    return j
def pose_air():
    j = dict(rhip=V(.112, .11, .122), rbelly=V(.112, .106, .102), head=V(0, .456, .245), hip=V(0, .28, -.18), belly=V(0, .295, -.03), chest=V(0, .31, .12), bib=V(0, .294, .155), neck=V(0, .418, .2))
    for s in SIDES:
        j |= {('shoulder', s): V(s * .076, .29, .13), ('wrist', s): V(s * .14, .278, .29), ('heel', s): V(s * .15, .285, .325), ('toe', s): V(s * .158, .294, .358),
              ('thigh', s): V(s * .074, .245, -.185), ('knee', s): V(s * .102, .16, -.215), ('hock', s): V(s * .126, .138, -.312), ('hheel', s): V(s * .136, .112, -.348), ('htoe', s): V(s * .146, .086, -.38)}
    return j
def pose_loaf():  # asleep on its paws
    j = dict(collar=.8, rhip=V(.178, .145, .165), rbelly=V(.172, .16, .135), head=V(0, .222, .235), hip=V(0, .14, -.145), belly=V(0, .152, -.03), chest=V(0, .15, .085), bib=V(0, .13, .12), neck=V(0, .215, .175))
    for s in SIDES:
        j |= {('shoulder', s): V(s * .088, .13, .1), ('wrist', s): V(s * .092, .05, .19), ('heel', s): V(s * .078, .042, .235), ('toe', s): V(s * .062, .036, .272),
              ('thigh', s): V(s * .118, .12, -.14), ('knee', s): V(s * .152, .115, -.02), ('hock', s): V(s * .152, .05, -.09), ('hheel', s): V(s * .162, .042, -.03), ('htoe', s): V(s * .168, .036, .04)}
    return j
def pose_half():
    a, b = pose_sit(), pose_stand(); j = {k: lerp(a[k], b[k], .5) for k in a}
    for s in SIDES: j[('thigh', s)] = V(s * .098, .182, -.112); j[('knee', s)] = V(s * .122, .172, -.015); j[('hock', s)] = V(s * .122, .066, -.11)
    return j

def parts(j):  # (which bone, distance) for every part; the order is how they melt
    P = lambda k, s: j[(k, s)]
    trunk = [(('hip', 'belly'), lambda p: egg(p, j['hip'], j['rhip'])), (('hip', 'belly'), lambda p: cone(p, j['hip'], j['belly'], j['rbelly'][0], j['rbelly'][0] * .95)), (('belly', 'chest'), lambda p: cone(p, j['belly'], j['chest'], j['rbelly'][1], j['rbelly'][2])),
             (('chest', 'neck'), lambda p: cone(p, j['chest'], j['neck'], j['rbelly'][2] * .97, .07)), (('chest', 'neck'), lambda p: egg(p, j['bib'], (.078, .085, .066)))]
    hams = [(((('thigh', s)), ('knee', s)), lambda p, s=s: cone(p * V(1.18, 1, 1), P('thigh', s) * V(1.18, 1, 1), P('knee', s) * V(1.18, 1, 1), .094, .064) / 1.05) for s in SIDES]
    def limb(s, top, mid, heel, toe, r):
        x = V(1, 0, 0); f = unit(P(toe, s) - P(heel, s)); up = np.cross(f, x)
        a = [((top, s), (mid, s)), lambda p: cone(p, P(top, s), P(mid, s), r[0], r[1])], [((mid, s), (heel, s)), lambda p: cone(p, P(mid, s), P(heel, s), r[1], r[1] * 1.02)]
        paw = [((heel, s), (toe, s)), lambda p: cone(p * V(.86, 1, 1), P(heel, s) * V(.86, 1, 1), P(toe, s) * V(.86, 1, 1), .041, .038)]
        toes = [((heel, s), (toe, s)), lambda p: np.min([egg(p, P(toe, s) + x * o + f * (.025 - abs(o) * .34) - up * .003, (.0195, .0275, .026)) for o in (-.031, 0, .031)], 0)]
        return a, paw, toes
    return trunk, hams, [limb(s, 'shoulder', 'wrist', 'heel', 'toe', (.06, .038)) for s in SIDES], [limb(s, 'knee', 'hock', 'hheel', 'htoe', (.05, .038)) for s in SIDES]
def body(j):
    trunk, hams, fore, hind = parts(j)
    def leg(p, l):
        (a, b), paw, toes = l; d = melt(a[1](p), b[1](p), .02); d = melt(d, paw[1](p), .022); return melt(d, toes[1](p), .0085)
    def field(p):
        d = trunk[0][1](p)
        for t in trunk[1:]: d = melt(d, t[1](p), .07)
        h = np.minimum(hams[0][1](p), hams[1][1](p)); d = melt(d, h, .034)
        hl = np.minimum(leg(p, hind[0]), leg(p, hind[1])); d = melt(d, hl, .022)
        fl = np.minimum(leg(p, fore[0]), leg(p, fore[1])); return melt(d, fl, .034)
    return field
def bones(j):
    trunk, hams, fore, hind = parts(j); out = list(trunk) + list(hams)
    for l in fore + hind: out += [tuple(l[0][0]), tuple(l[0][1]), tuple(l[1]), tuple(l[2])]
    return out
def carry(v, a, b):  # the skin of pose a, taken along by its bones to pose b
    A, B = bones(a), bones(b); D = np.stack([d(v) for _, d in A], 1); w = np.exp(-(D - D.min(1, keepdims=True)) / .012); w /= w.sum(1, keepdims=True); out = np.zeros_like(v)
    for i, ((ka, kb), _) in enumerate(A):
        a0, a1, b0, b1 = a[ka], a[kb], b[ka], b[kb]; u, t = unit(a1 - a0), unit(b1 - b0); c = u @ t; x = np.cross(u, t); K = np.array([[0, -x[2], x[1]], [x[2], 0, -x[0]], [-x[1], x[0], 0]]); R = np.eye(3) + K + K @ K / (1 + c) if c > -.99 else np.eye(3)
        q = v - a0; along = (q @ u)[:, None]; k = np.linalg.norm(b1 - b0) / np.linalg.norm(a1 - a0); q = q + u * along * (np.clip(k, .6, 1.6) - 1); out += w[:, i:i + 1] * (b0 + q @ R.T)
    return out

# ---------------------------------------------------------------- the head, around its own middle
EYE, EYE_R = V(.058, 2 * U, .078), .074
EAR = .148
def ear_root(s, f, t): return V(s * (.09 + f * .022), .083 - f * .02, -.012 - f * .018), rot(-.08 - f * .5, 0, 0) @ rot(0, 0, -s * (.33 + f * .74 + t * .36))
def head(flat=(0, 0), turn=(0, 0)):
    def ear(p, i):
        s = SIDES[i]; f = flat[i]; t = turn[i]
        base, R = ear_root(s, f, t); tip = base + R @ V(0, EAR, 0)
        ax = unit(tip - base); fwd = unit(V(s * (.42 + f * .5), .05, 1)); fwd = unit(fwd - ax * (fwd @ ax)); side = np.cross(ax, fwd); M = np.stack([side, ax, fwd], 1)
        q = (p - base) @ M; sq = V(1, 1, 1.9); d = cone(q * sq, V(0, 0, 0), V(0, EAR, 0), .087, .0135) / 1.5
        hole = cone((q - V(s * -.004, .05, .0485)) * V(1, 1, .9), V(0, 0, 0), V(0, .068, -.016), .043, .011)
        return d, hole
    def field(p):
        d = egg(p, V(0, 1.5 * U, -.012), (.17, .147, .15)); d = melt(d, egg(p, V(0, -.04, .028), (.13, .088, .11)), .05)
        for s in SIDES: d = melt(d, egg(p, V(s * .09, -.028, .02), (.078, .074, .082)), .05)  # cheeks
        for i in (0, 1): e, h = ear(p, i); d = melt(d, e, .03); d = carve(d, h, .012)
        d = melt(d, egg(p, V(0, -.022, .118), (.03, .044, .03), rx=-.3), .04)  # the bridge of the nose
        m = np.min([egg(p, V(s * 11 * U, -19 * U, .112), (16 * U, 12 * U, .046)) for s in SIDES], 0); d = melt(d, m, .013)
        return d
    field.ear = ear
    return field

# ---------------------------------------------------------------- light that does not reach the folds
def shade(v, n, f, more=(), rays=96, far=.3, floor=True):
    tree = BVHTree.FromPolygons([Vector(q) for q in v], f.tolist()); trees = [tree] + [BVHTree.FromPolygons([Vector(q) for q in a], b.tolist()) for a, b in more]
    k = np.arange(rays) + .5; ph = k * np.pi * (3 - 5 ** .5); z = 1 - 2 * k / rays; R = np.stack([np.sqrt(1 - z * z) * np.cos(ph), z, np.sqrt(1 - z * z) * np.sin(ph)], 1); out = np.zeros(len(v))
    for i in range(len(v)):
        c = R @ n[i]; o = Vector(v[i] + n[i] * .004); free = tot = 0.0
        for r, w in zip(R, c):
            if w <= .05: continue
            tot += w; hit = far
            for t in trees:
                h = t.ray_cast(o, Vector(r), far)
                if h[0] is not None: hit = min(hit, h[3])
            if floor and r[1] < 0: hit = min(hit, max(o[1], 0) / -r[1] * 1.6)
            free += w * (hit / far) ** .6
        out[i] = free / tot
    return out

# ---------------------------------------------------------------- what is painted or put on: a number per corner
# 0..200 is fur, from dark to light. The page knows the colours of the others.
EAR_IN, LIME, INK, CHALK = 251, 252, 253, 254
def tube(path, r, sides=6, closed=False, flat=1.0, out=None):
    """A string along a path. `out` tells for every point where its outside is, and `flat` thins it that way."""
    path = np.asarray(path, float); n = len(path); r = np.broadcast_to(r, n); t = unit(np.roll(path, -1, 0) - np.roll(path, 1, 0)) if closed else unit(np.gradient(path, axis=0)); v = []
    for i in range(n):
        o = out[i] if out is not None else unit(np.cross(t[i], V(.31, .2, .93))); o = unit(o - t[i] * (o @ t[i])); b = np.cross(t[i], o)
        for k in range(sides): a = k / sides * 2 * np.pi; v.append(path[i] + r[i] * (np.cos(a) * o * flat + np.sin(a) * b))
    f = []
    for i in range(n if closed else n - 1):
        for k in range(sides): a, b, c, d = i * sides + k, i * sides + (k + 1) % sides, ((i + 1) % n) * sides + (k + 1) % sides, ((i + 1) % n) * sides + k; f += [[a, d, c], [a, c, b]]
    if not closed: f += [[0, k, k + 1] for k in range(1, sides - 1)] + [[(n - 1) * sides, (n - 1) * sides + k + 1, (n - 1) * sides + k] for k in range(1, sides - 1)]
    f = np.array(f); v = np.array(v); q = f[len(f) // 2] if not closed else f[0]; c = path[np.argmin(((path - v[q].mean(0)) ** 2).sum(1))]
    if np.cross(v[q[1]] - v[q[0]], v[q[2]] - v[q[0]]) @ (v[q].mean(0) - c) < 0: f = f[:, ::-1]
    return v, f
def hit(field, o, d, far=.4):  # where a ray meets the skin
    t = np.zeros(len(o))
    for _ in range(90): t = np.minimum(t + field(o + d * t[:, None]) * .8, far)
    return o + d * t[:, None]
def collar(j, F, n=26):  # a band that lies on the neck, wherever the neck is
    at = j.get('collar', .62); a, b = j['chest'], j['neck']; c = lerp(a, b, at); up = unit(b - a); up = unit(up + V(0, .0, -.12) * (up[1])); x = V(1, 0, 0); z = np.cross(x, up)
    th = np.arange(n) / n * 2 * np.pi; d = np.cos(th)[:, None] * z + np.sin(th)[:, None] * x; p = hit(lambda q: -F(q), np.repeat(c[None], n, 0), d, .125) + d * .004
    v, f = tube(p, .0185, 8, True, .6, d); o = p[0] + d[0] * .012; low = o + V(0, -.06, 0)
    q = hit(F, np.array([[0, low[1], .6]]), V(0, 0, -1)[None], .9)[0]; return v, f, o, float(np.clip(np.arctan2(q[2] + .012 - o[2], .06), 0, .9))  # and how far the tag lies back on the chest
def button(at, r, corner=0.0, n=9, m=18):  # a flat pebble: an ellipse, or with `corner` a triangle that stands on its tip
    v = []
    for i in range(n):
        for k in range(m): la, lo = np.pi * i / (n - 1), 2 * np.pi * k / m; x, y, z = np.sin(la) * np.cos(lo), np.sin(la) * np.sin(lo), np.cos(la); w = 1 + corner * y; v.append(V(x * r[0] * w, y * r[1], z * r[2]))
    f = np.array([q for i in range(n - 1) for k in range(m) for q in ([i * m + k, (i + 1) * m + k, (i + 1) * m + (k + 1) % m], [i * m + k, (i + 1) * m + (k + 1) % m, i * m + (k + 1) % m])]); return np.array(v) + at, f
def curve(a, b, c, n=9): t = np.linspace(0, 1, n)[:, None]; return (1 - t) ** 2 * np.array(a) + 2 * t * (1 - t) * np.array(b) + t * t * np.array(c)
def face(H):  # nose, mouth and whiskers, laid onto the head. The mouth has poses: calm, `cross` a straight line, `gape` wide open
    fwd = lambda xy, dz=0.0: hit(H, np.array([[x, y, .3] for x, y in xy]), np.repeat(V(0, 0, -1)[None], len(xy), 0)) + V(0, 0, dz); out = []; same = lambda v: dict(calm=v)
    v, f = button(V(0, 0, 0), (8.6 * U, 5.9 * U, .013), .48); out.append((same(v @ rot(-.42, 0, 0).T + fwd([(0, -10.5 * U)])[0] + V(0, 0, .001)), f, CHALK))
    for s in SIDES:
        t = np.linspace(0, 1, 9); r = .0052 * np.sqrt(np.clip(1 - np.maximum(0, (t - .86) / .15) ** 2, .02, 1)); w = lambda q: tube(fwd(q * U, .0012), r, 6)
        a, f = w(curve((0, -15.5), (s * 7, -24.5), (s * 13.5, -18.2))); b, _ = w(np.linspace((0, -20), (s * 9.5, -20), 9)); c, _ = w(np.linspace((0, -14), (s * 1.5, -14), 9)); out.append((dict(calm=a, cross=b, gape=c - V(0, 0, .02)), f, CHALK))
        for i, (y, tip) in enumerate(((-10, (68, -3)), (-18, (72, -11.5)), (-26, (66, -20)))):
            root = hit(H, np.array([[s * .3, y * U, .24]]), unit(V(-s * .2, 0, -.2))[None])[0]; end = V(s * tip[0] * U, tip[1] * U, root[2] - .035); q = np.linspace(0, 1, 7)[:, None]; path = lerp(root, end, q) + V(0, .007, .012) * np.sin(np.pi * q); out.append((same(tube(path, .0046 * (1 - .55 * q[:, 0]), 5)[0]), tube(path, .0046, 5)[1], CHALK))
    at = V(0, -22.5 * U, fwd([(.02, -19 * U)])[0][2] - .004); big, f = button(at + V(0, -.004, .0), (.0265, .031, .0135)); small, _ = button(at + V(0, .02, -.03), (.002, .002, .002)); out.append((dict(calm=small, gape=big), f, INK))
    big, f = button(at + V(0, -.018, .0065), (.0155, .012, .0085), n=6, m=12); small, _ = button(at + V(0, .02, -.03), (.002, .002, .002), n=6, m=12); out.append((dict(calm=small, gape=big), f, EAR_IN)); return out
def paint_body(j, v, F):
    P = lambda k, s: j[(k, s)]; soft = smooth(-cone(v, j['bib'] + V(0, -.12, .05), j['neck'] + V(0, -.02, .06), .05, .045), -.03, .012) * .5
    for s in SIDES:
        soft = np.maximum(soft, smooth(-cone(v, P('wrist', s) + V(0, .05, 0), P('toe', s), .05, .052), -.05, .0)); soft = np.maximum(soft, smooth(-cone(v, P('hheel', s), P('htoe', s), .046, .052), -.028, .0))
    return np.round(soft * 200)
def cut(f, g, poses):
    """Cuts the skin along g = 0, so that a colour can end in a clean line. Gives the triangles and tells which corners are inside."""
    n = len(g); new, mid = [], {}; inside = g < 0; F = []
    def cross(a, b):
        k = (min(a, b), max(a, b))
        if k not in mid: mid[k] = n + len(new); new.append((k[0], k[1], g[k[0]] / (g[k[0]] - g[k[1]])))
        return mid[k]
    for t in f:
        c = inside[t]
        if c.all() or not c.any(): F.append((*t, c[0])); continue
        i = int(np.argmax(c == (c.sum() == 1))); a, b, d = t[i], t[(i + 1) % 3], t[(i + 2) % 3]; p, q = cross(a, b), cross(a, d); F += [(a, p, q, inside[a]), (p, b, d, inside[b]), (p, d, q, inside[b])]
    I, J, W = (np.array(q) for q in zip(*new)); W = W[:, None]; m = n + len(new); out = {k: np.concatenate([v, v[I] * (1 - W) + v[J] * W, v[I] * (1 - W) + v[J] * W]) for k, v in poses.items()}
    f = np.array([[(q + len(new) if q >= n and c else q) for q in (a, b, d)] for a, b, d, c in F]); return f, out, np.concatenate([inside, np.zeros(len(new), bool), np.ones(len(new), bool)]), (n, len(new))
def snout(v):  # below 0 on the light part around the mouth: two ellipses, as on the sheet
    return np.where(v[:, 2] > .05, np.min([np.hypot((v[:, 0] - s * 11 * U) / (16.4 * U), (v[:, 1] + 19 * U) / (12.4 * U)) for s in SIDES], 0) - 1, 1) * 13 * U
def cup(H, v):  # below 0 inside the ears
    return np.where(v[:, 0] < 0, H.ear(v, 0)[1], H.ear(v, 1)[1]) - .0032

# ---------------------------------------------------------------- packing: small steps from corner to corner, low and high bytes apart
STEP = 1 / 2048
def order(f, n):  # triangles next to each other follow each other, corners are numbered as they come
    at = [[] for _ in range(n)]
    for i, t in enumerate(f):
        for k in t: at[k].append(i)
    seen = np.zeros(len(f), bool); out = []
    for s in range(len(f)):
        if seen[s]: continue
        todo = [s]
        while todo:
            i = todo.pop()
            if seen[i]: continue
            seen[i] = True; out.append(i); todo += [q for k in f[i] for q in at[k] if not seen[q]]
    f = f[out]; num = np.full(n, -1); c = 0
    for t in f:
        for k in t:
            if num[k] < 0: num[k] = c; c += 1
    assert c == n, (c, n); return num[f], np.argsort(num)
b64 = lambda a: base64.b64encode(np.asarray(a, np.uint8).tobytes()).decode()
def zig(a): a = np.asarray(a, np.int64); return np.where(a < 0, -2 * a - 1, 2 * a).astype(np.uint32)
def planes(a): a = zig(a).ravel(); assert a.max() < 65536; return b64(np.concatenate([a & 255, a >> 8]))
steps = lambda q: planes(np.diff(q, axis=0, prepend=np.zeros((1, q.shape[1]), int)).T)
def faces(f):
    top = 0; out = []
    for i in f.ravel(): out.append(top - i); top = max(top, i + 1)
    return planes(np.array(out))

def between(a, b, t): return {k: lerp(a[k], b[k], t) for k in a if k in b and not isinstance(a[k], float)}
def sculpt():
    stand = pose_stand(); poses = dict(sit=pose_sit(), half=pose_half(), stand=stand, air=pose_air(), loaf=pose_loaf(), swing=pose_stand((.085, -.085), (-.085, .085)), liftA=pose_stand(fl=(.06, 0), bl=(0, .05)), liftB=pose_stand(fl=(0, .06), bl=(.05, 0)))
    F = {k: body(j) for k, j in poses.items()}
    v0, f = skin_of(F['stand'], V(-.2, -.03, -.36), V(.2, .47, .3), .0062, TRIS[0]); e = neighbours(len(v0), f); B = {}
    for k, j in poses.items():
        far = k in ('sit', 'loaf'); v, was = v0, stand  # it folds its legs in small steps, or the skin would get tangled
        for t in (np.linspace(0, 1, 11)[1:-1] if far else ()): now = between(stand, poses['half'], t * 2) if t <= .5 else between(poses['half'], j, t * 2 - 1); v, _ = untangle(body(now), settle(body(now), carry(v, was, now), e, 9, .5)[0], f, e, 12); was = now
        v, n = settle(F[k], v if was is j or k == 'stand' else carry(v, was, j), e, 30 if far else 24, .5 if far else .35)
        v, n = untangle(F[k], v, f, e); B[k] = (v, n)
    H = {k: head(*a) for k, a in dict(calm=((0, 0), (0, 0)), flat=((1, 1), (0, 0)), twitch=((0, 0), (0, 1))).items()}
    h0, hf = skin_of(H['calm'], V(-.26, -.16, -.2), V(.26, .33, .21), .0058, TRIS[1]); he = neighbours(len(h0), hf); HV = {}
    for k in H:
        q = h0.copy()
        if k != 'calm':  # the ears are turned at their roots, all in small steps
            for t in np.linspace(.1, 1, 10): fd = head((t, t), (0, 0)) if k == 'flat' else head((0, 0), (0, t)); q, n = settle(fd, turn_ears(q, t, t - .1, k), he, 6, .3)
        q, n = settle(H[k], q, he, 14); HV[k] = (q, n)
    return poses, B, f, HV, hf
def turn_ears(q, t, was, k):
    out = q.copy()
    for i, s in enumerate(SIDES):
        if k == 'twitch' and i == 0: continue
        def frame(u): return ear_root(s, u, 0) if k == 'flat' else ear_root(s, 0, u)
        (b0, R0), (b1, R1) = frame(was), frame(t); ax = R0 @ V(0, 1, 0); w = smooth((q - b0) @ ax, .02, .09)[:, None] * (np.sign(q[:, 0]) == s)[:, None]; out = out + w * (b1 + (q - b0) @ R0 @ R1.T - q)
    return out
TRIS = (4400, 4000)

if __name__ == '__main__':
    poses, B, f, HV, hf = sculpt(); F = {k: body(j) for k, j in poses.items()}; calm = head()
    seams = []; HC = {k: v for k, (v, n) in HV.items()} | {k + 'N': n for k, (v, n) in HV.items()} | {'paint': np.zeros((len(HV['calm'][0]), 1))}
    for g, c in ((lambda v: cup(calm, v), EAR_IN), (snout, 200)): hf, HC, inside, (a, b) = cut(hf, g(HC['calm']), HC); HC['paint'][inside] = c; HC['paint'][a:a + b] = 0; seams += [(a + i, a + b + i) for i in range(b)]
    HV = {k: (HC[k], unit(HC[k + 'N'])) for k in HV}
    names = ['sit', 'half', 'stand', 'air', 'loaf', 'swing', 'liftA', 'liftB']; anchors = {k: poses[k]['head'] for k in names}
    tone = paint_body(poses['stand'], B['stand'][0], F['stand']); htone = HC['paint'][:, 0]
    dark = sum(w * shade(*B[k], f, [(HV['calm'][0] + anchors[k], hf)]) for k, w in (('sit', .75), ('stand', .25))); hdark = shade(*HV['calm'], hf, [(B['sit'][0] - anchors['sit'], f)], floor=False)
    C = {k: collar(poses[k], F[k]) for k in names}; nb = len(B['sit'][0]); body_v = {k: np.concatenate([B[k][0], C[k][0]]) for k in names}; body_f = np.concatenate([f, C['sit'][1] + nb])
    tone = np.concatenate([tone, np.full(len(C['sit'][0]), LIME)]); dark = np.concatenate([dark, np.full(len(C['sit'][0]), .95)])
    hn = ['calm', 'flat', 'twitch', 'cross', 'gape']; head_v = {k: HV[k if k in HV else 'calm'][0] for k in hn}; head_f = hf
    for v, q, c in face(calm):
        head_f = np.concatenate([head_f, q + len(htone)]); head_v = {k: np.concatenate([head_v[k], v.get(k, v['calm'])]) for k in hn}; m = len(v['calm']); htone = np.concatenate([htone, np.full(m, c)]); hdark = np.concatenate([hdark, np.ones(m)])
    data = {}
    for key, V_, f_, t_, d_, base, near in (('BODY', body_v, body_f, tone, dark, {'half': 'sit', 'stand': 'half', 'air': 'stand', 'loaf': 'sit', 'swing': 'stand', 'liftA': 'stand', 'liftB': 'stand'}, .0014), ('HEAD', head_v, head_f, htone, hdark, {k: 'calm' for k in ('flat', 'twitch', 'cross', 'gape')}, .0008)):
        f_, o = order(f_, len(t_)); q = {}
        for k in V_:
            v = V_[k][o].copy()
            if k in base and near:
                same = np.abs(v - V_[base[k]][o]).max(1) < near; v[same] = 0; q[k] = np.round(v / STEP).astype(int); q[k][same] = q[base[k]][same]
            else: q[k] = np.round(v / STEP).astype(int)
        data[key] = dict(corners=len(o), seam=b64(np.argsort(o)[np.array(seams)].astype(np.uint16).view(np.uint8)) if key == 'HEAD' else '', faces=faces(f_), tone=b64(t_[o]), dark=b64(np.round(np.clip(d_[o], 0, 1) * 255)), poses={k: steps(q[k] - (q[base[k]] if k in base else 0)) for k in V_}, on={k: base[k] for k in base})
    R = lambda a: [round(float(x), 4) for x in a]
    data['TAG'] = {k: R([*C[k][2], C[k][3]]) for k in names[:5]}; data['NECK'] = {k: R(anchors[k]) for k in names[:5]}; data['EYE'] = dict(at=R(EYE), r=EYE_R)
    with open(OUT[0], 'w') as fh:
        fh.write("// The charging cat's shape. Written by scripts/cat/sculpt.py, which sculpts it in Blender: change it there, not here.\n")
        for k, d in data.items(): fh.write(f'export const {k} = {json.dumps(d)};\n')
    import gzip; raw = open(OUT[0], 'rb').read(); print('BODY', len(tone), len(body_f), 'HEAD', len(htone), len(head_f), 'BYTES', len(raw), 'GZ', len(gzip.compress(raw, 9)))
