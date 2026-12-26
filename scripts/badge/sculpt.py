# The staff badge of Apps, modelled in Blender: its two shells and the core between them, card, plaque, letters, screws and the cat pin.
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/badge/sculpt.py -- webApp/src/webMain/resources/stage/scenes/badge-shape.js [a folder for pictures]
#
# Units are the stage's. The badge's middle is at 0, a side faces +z, and the other side is the same again, turned round.
# What is moulded is made of sheets: rows of corners around an outline, each a little further in and up than the one before. So it takes
# few triangles and its outline stays round. What closes a sheet is a net of triangles (Blender's Delaunay). The cat on the pin is the
# charging cat itself, from scripts/cat/sculpt.py. Blender's rays tell how dark each fold is.
import sys, json, re, base64, tempfile, importlib.util, pathlib
import numpy as np, bpy
from mathutils import Vector
from mathutils.bvhtree import BVHTree
from mathutils.geometry import delaunay_2d_cdt

sys.dont_write_bytecode = True; TEMP = tempfile.TemporaryDirectory()  # gone when Blender is
spec = importlib.util.spec_from_file_location('clay', pathlib.Path(__file__).resolve().parent.parent / 'clay.py')
clay = importlib.util.module_from_spec(spec); spec.loader.exec_module(clay); cat = clay._cat
V, unit, lerp = cat.V, cat.unit, cat.lerp; OUT = sys.argv[sys.argv.index('--') + 1:]

# ---------------------------------------------------------------- the sizes that stage/scenes/apps.js goes by
W, H, R = 2.62, 3.06, .42                              # the badge, and how round its corners are
CW, CH, CR, CY = W - .36, H - .62, .24, -.14           # the window for the card, a little below the middle
SLOT, SW, SH = H / 2 - .22, .66, .17                   # the slot the hook goes through: never smaller than this
BAR = .2146                                            # and the bar above it never thicker than this on either side
FACE, SEAM, FLOOR, CARD = .2, .056, .07, .115          # how high lie: the shell's face, where the shells end at the core, the recess, the card
PH = 1.02; PY = CY + CH / 2 - .12 - PH / 2; TOP = .165; BED = .137  # the plaque: its height, its middle, its top, and the bed for the letters
SCREW = [(-(W / 2 - .26), H / 2 - .24, -.5), (W / 2 - .26, H / 2 - .24, 1.1)]  # where, and how each happened to be turned
PIN, PIN_R, ROLL, TILT = V(CW / 2 - .2, PY - PH / 2 + .05, .2165), .3, -.16, .066  # it lies on the plaque and on the shell's rim, so it leans

# ---------------------------------------------------------------- sheets
class Part:
    """Corners, the rows they come in, triangles that are no rows, and what each corner is painted with."""
    def __init__(s): s.v, s.rows, s.net, s.paint, s.n, s.way = [], [], [], [], 0, []
    def add(s, v, paint=0): v = np.asarray(v, float); s.v.append(v); s.paint.append((len(v), paint)); a = s.n; s.n += len(v); return a
    def sheet(s, rows, paint=0):
        """Rows of as many corners each, closed to rings: (k, m, 3). Gives where its first row and its last begin."""
        rows = np.asarray(rows, float); k, m = rows.shape[:2]; a = s.add(rows.reshape(-1, 3), paint); s.rows.append((a, k, m)); return a, a + (k - 1) * m
    def tris(s, f): s.net.append(np.asarray(f, int))
    def tube(s, v, m, paint, ends=()):  # rings of m corners that the cat's script made; they may run either way round
        v = np.asarray(v, float).reshape(-1, m, 3); r = v[len(v) // 2 - 1:]
        if np.cross(r[0, 1] - r[0, 0], r[1, 0] - r[0, 0]) @ (r[0, 0] - r[0].mean(0)) < 0: v = v[:, ::-1]
        a, b = s.sheet(v, paint)
        if 0 in ends: s.tris([[a, a + i + 1, a + i] for i in range(1, m - 1)])
        if 1 in ends: s.cap(b, m)
    def cap(s, a, m):  # a small round end
        s.tris([[a, a + i, a + i + 1] for i in range(1, m - 1)])
    @property
    def corners(s): return np.concatenate(s.v)
    @property
    def faces(s):
        f = [np.concatenate([[[a + r * m + i, a + r * m + (i + 1) % m, a + (r + 1) * m + i], [a + r * m + (i + 1) % m, a + (r + 1) * m + (i + 1) % m, a + (r + 1) * m + i]] for r in range(k - 1) for i in range(m)]) for a, k, m in s.rows]
        return np.concatenate(f + s.net)

def rr(hx, hy, r, segs, cuts=1, at=(0, 0)):  # a rounded rectangle, against the clock; its sides are cut in `cuts`
    p = []
    for c, (sx, sy) in enumerate(((1, 1), (-1, 1), (-1, -1), (1, -1))):
        q = [V(sx * (hx - r) + np.cos(a) * r, sy * (hy - r) + np.sin(a) * r) for a in (c + np.arange(segs + 1) / segs) * np.pi / 2]; side = (hy if c % 2 else hx) - r  # the side that comes after this corner
        if side < 1e-9: p += q[:-1]; continue  # it has none: the next corner starts there
        p += q; e = q[-1] * ((1, -1) if c % 2 else (-1, 1)); p += [lerp(q[-1], e, k / cuts) for k in range(1, cuts)]
    return np.array(p) + np.array(at)
def disc(r, m, at=(0, 0), turn=0): a = np.arange(m) / m * 2 * np.pi + turn; return np.stack([np.cos(a) * r, np.sin(a) * r], 1) + np.array(at)
def lift(xy, z): return np.column_stack([xy, np.broadcast_to(z, len(xy))])
def bow(w, h, n, p=2.0, first=0, last=1.0):  # a quarter of an oval, from standing up to lying flat: (how far in, how far up)
    t = np.linspace(first, last, n) * np.pi / 2; return [(w * (1 - np.cos(a) ** (2 / p)), h * np.sin(a) ** (2 / p)) for a in t]
def net(loops, inside, extra=()):
    """Triangles between loops of points (n, 2) and the points in `extra`; `inside(xy)` says which stay. Numbers run through the loops, then the extra ones."""
    pts = np.concatenate([*loops, *([np.asarray(extra)] if len(extra) else [])]); edges = []; a = 0
    for l in loops: edges += [(a + i, a + (i + 1) % len(l)) for i in range(len(l))]; a += len(l)
    v, _, f, orig, _, _ = delaunay_2d_cdt([Vector(p) for p in pts], edges, [], 0, 1e-7); assert len(v) == len(pts) and all(o == [i] for i, o in enumerate(orig)), 'points fell together'
    f = np.array(f); c = pts[f]; area = np.cross(np.column_stack([c[:, 1] - c[:, 0], np.zeros(len(f))]), np.column_stack([c[:, 2] - c[:, 0], np.zeros(len(f))]))[:, 2]; f = np.where(area[:, None] > 0, f, f[:, ::-1])
    return f[inside(c.mean(1)) & (np.abs(area) > 1e-9)]
def within(p, loop):  # is it inside a closed line?
    a, b = loop, np.roll(loop, -1, 0); x, y = p[:, :1], p[:, 1:]; up = (a[:, 1] <= y) != (b[:, 1] <= y); return (up & (x < (b[:, 0] - a[:, 0]) * (y - a[:, 1]) / np.where(a[:, 1] == b[:, 1], 1, b[:, 1] - a[:, 1]) + a[:, 0])).sum(1) % 2 == 1
def away(p, loop):  # how far from the line
    best = np.full(len(p), 9.0)
    for a, b in zip(loop, np.roll(loop, -1, 0)): e = b - a; w = p - a; t = np.clip(w @ e / (e @ e), 0, 1); best = np.minimum(best, ((w - t[:, None] * e) ** 2).sum(1))
    return np.sqrt(best)
def box(p, hx, hy, r, at=(0, 0)): d = np.abs(p - np.array(at)) - np.array([hx - r, hy - r]); return np.linalg.norm(np.maximum(d, 0), axis=1) + np.minimum(d.max(1), 0) - r

# ---------------------------------------------------------------- the shell: a frame as round as a cushion, and open at its back
def shell():
    s = Part(); segs, cuts = 20, 3; w = .098
    def at(i, z): return lift(rr(W / 2 - i, H / 2 - i, R - i, segs, cuts), z)
    rows = [at(.06, SEAM), at(.018, SEAM), at(.006, SEAM + .0045), at(0, SEAM + .016)] + [at(i, FACE - .125 + z) for i, z in bow(w, .125, 8, 2.35, 0, .8)]
    a, outer = s.sheet(rows); outer_xy = rows[-1][:, :2]; m = len(outer_xy)
    def win(o, z): return lift(rr(CW / 2 + o, CH / 2 + o, CR + o, 10, cuts, (0, CY)), z)
    lip = [win(i, FACE - .06 + z) for i, z in reversed(bow(.055, .06, 6, 2.2))]
    b, _ = s.sheet(lip + [win(0, FLOOR + .012), win(-.012, FLOOR), win(-.07, FLOOR)][:3])
    halo = lift(rr(SW / 2 + .067, SH / 2 + .067, SH / 2 + .067, 7, 4, (0, SLOT)), FACE); hole = lift(rr(SW / 2 + .034, SH / 2 + .034, SH / 2 + .034, 7, 4, (0, SLOT)), FACE)
    c, h = s.sheet([halo, hole]); bores = []
    for x, y, _ in SCREW: bores.append((s.sheet([lift(disc(r, 24, (x, y)), z) for r, z in ((.096, FACE), (.0885, FACE - .0025), (.083, FACE - .011), (.0815, FACE - .024), (.0815, .128), (.05, .125))])[0], x, y))
    loops = [outer_xy, lip[0][:, :2], halo[:, :2]] + [disc(.096, 24, (x, y)) for _, x, y in bores]
    f = net(loops, lambda p: (box(p, CW / 2 + .055, CH / 2 + .055, CR + .055, (0, CY)) > 0) & (box(p, SW / 2 + .067, SH / 2 + .067, SH / 2 + .067, (0, SLOT)) > 0) & np.all([np.hypot(p[:, 0] - x, p[:, 1] - y) > .095 for _, x, y in bores], 0))
    s.tris(np.concatenate([np.arange(st, st + len(l)) for st, l in zip([outer, b, c] + [q[0] for q in bores], loops)])[f]); return s

# ---------------------------------------------------------------- the core: a chalk band that shows between the shells, and comes out round the slot as a collar for the hook to rub on
def core():
    s = Part(); e = SEAM - .009
    row = ((.009, e - .02), (.014, e - .007), (.026, e), (.066, e), (.075, SEAM + .015))  # the last one stands up behind the shell's edge, or one could look in through the groove
    s.sheet([lift(rr(W / 2 - i, H / 2 - i, R - i, 20, 3), z) for i, z in [(i, -z) for i, z in row[::-1]] + list(row)])
    half = [(.058, FACE - .02), (.0575, FACE - .002), (.053, BAR - .005), (.044, BAR), (.032, BAR - .003), (.019, BAR - .011), (.009, BAR - .022), (.0035, BAR - .036), (.002, BAR - .055)]  # the inner lip is rounder: the link goes round it
    s.sheet([lift(rr(SW / 2 + o, SH / 2 + o, SH / 2 + o, 7, 4, (0, SLOT)), z) for o, z in half + [(o, -z) for o, z in half[::-1]]]); return s

# ---------------------------------------------------------------- a screw: a low dome with a slot, sunk in its hole. The page puts it wherever one is needed, as SCREW tells for the badge
def screw(x=0, y=0, turn=0, low=0.0):
    s = Part(); r = .067; dome = lambda q: .186 - low - .012 * (np.hypot(*q.T) / r) ** 2; c, k = np.cos(turn), np.sin(turn); M = np.array([[c, k], [-k, c]]); put = lambda q, z: lift(q @ M + V(x, y), z)
    over = lambda q: unit(lift(q @ M * (.024 / r ** 2), 1))  # the light runs over the dome as if it were one, whatever its triangles
    rim = [put(disc(r - i, 24), z - low) for i, z in ((0, .126), (0, .158), (.0025, .166), (.009, .172))]; q = disc(r - .0135, 24); rim.append(put(q, dome(q))); _, a = s.sheet(rim)
    cut = lambda o: rr(.044 + o, .0115 + o, .0115 + o, 3, 1); lip = cut(.0045); b, floor = s.sheet([put(lip, dome(lip)), put(cut(.0008), dome(cut(0)) - .004), put(cut(0), .152 - low)]); n = len(lip)
    f = net([q, lip], lambda p: box(p, .0485, .016, .016) > 0); s.tris(np.concatenate([np.arange(a, a + 24), np.arange(b, b + n)])[f]); s.cap(floor, n)
    way = clay.facing(s.corners, s.faces); way[a:a + 24] = over(q); way[b:b + n] = over(lip); s.way = [way]; return s

# ---------------------------------------------------------------- the card
def card(g=-.01):
    s = Part()  # its side and most of its round edge are behind the shell's wall: a gap or an edge would only be a pixel wide, and flicker
    _, a = s.sheet([lift(rr(CW / 2 - g - i, CH / 2 - g - i, CR - g - i, 9, 1, (0, CY)), z) for i, z in ((0, FLOOR), (0, CARD - .013), (.0045, CARD - .004), (.014, CARD))]); s.cap(a, 40); return s

# ---------------------------------------------------------------- the letters S and P: the outline of the page's wide face, which was traced from it
LETTERS = 'M409 210L471 211L508 214L543 219L597 231L624 240L647 250L682 269L707 287L720 298L735 314L750 333L763 353L777 380L624 428L612 410L600 395L583 380L571 372L557 365L534 357L490 348L457 345L420 344L386 345L356 348L326 354L303 362L289 370L278 380L275 387L273 398L275 410L279 419L285 426L294 433L317 443L340 449L365 453L591 482L639 493L681 508L699 517L715 527L732 540L742 549L754 564L762 576L769 590L775 606L781 632L783 659L780 693L776 711L766 737L752 761L739 777L715 799L690 816L663 830L636 841L599 852L556 861L527 865L484 869L439 870L414 870L365 867L301 858L278 853L244 843L198 824L170 808L153 796L134 780L120 766L97 736L85 716L73 693L74 692L234 645L246 663L263 684L277 697L290 706L305 714L323 721L365 731L395 734L446 736L493 734L519 731L543 726L567 718L584 709L595 700L599 695L605 681L605 670L603 661L594 647L587 641L575 634L550 626L522 621L307 593L267 585L232 575L190 558L170 547L153 535L137 521L127 509L117 494L109 478L101 452L98 427L98 399L103 368L108 352L121 325L138 302L150 290L174 271L199 256L220 246L256 233L295 223L323 218L363 213zM884 221L1262 221L1319 224L1364 232L1389 239L1407 246L1442 264L1458 275L1475 290L1490 307L1507 334L1519 364L1526 394L1530 427L1528 471L1523 502L1513 532L1502 554L1487 575L1465 597L1443 613L1420 626L1387 639L1358 647L1324 653L1288 656L1260 657L1064 657L1064 859L884 859zM1064 354L1064 528L1251 528L1273 527L1292 524L1306 520L1319 514L1330 506L1343 490L1349 475L1352 458L1352 428L1349 409L1342 392L1334 380L1317 367L1295 359L1263 354z'
WIDE, FAT = 1.62, .028  # how wide they are, and by how much they are bolder than the face: as they always were here
def traced(p, turn):  # as traced() in stage/kit.js: the curve between the traced points is put back, straight pieces and corners stay
    n = len(p); d = np.roll(p, -1, 0) - p; L = np.linalg.norm(d, axis=1); d = d / L[:, None]; way = []
    for i in range(n):
        j = i - 1; u, v = d[j], d[i]
        if u @ v < (.6 if max(L[i], L[j]) < 12 else .78): way.append((u, v)); continue
        t = u if L[j] > L[i] * 2.4 else v if L[i] > L[j] * 2.4 else unit(u * L[i] + v * L[j]); way.append((t, t))
    out = []
    for i in range(n):
        a, b, s, e = p[i], p[(i + 1) % n], way[i][1], way[(i + 1) % n][0]; m = max(1, int(np.ceil((np.arccos(np.clip(s @ d[i], -1, 1)) + np.arccos(np.clip(e @ d[i], -1, 1))) / turn)))
        for q in range(m): t = q / m; out.append(a * (2 * t ** 3 - 3 * t * t + 1) + s * (t ** 3 - 2 * t * t + t) * L[i] + b * (3 * t * t - 2 * t ** 3) + e * (t ** 3 - t * t) * L[i])
    return np.array(out)
class Field:
    """A number for every point of a sheet, on a fine grid."""
    def __init__(s, lo, step, a): s.lo, s.step, s.a = np.array(lo), step, a; s.gx, s.gy = np.gradient(a, step)
    def at(s, p, a=None):
        a = s.a if a is None else a; q = (p - s.lo) / s.step; i = np.clip(np.floor(q).astype(int), 0, np.array(a.shape) - 2); f = q - i; x, y = i.T; u, v = f.T
        return a[x, y] * (1 - u) * (1 - v) + a[x + 1, y] * u * (1 - v) + a[x, y + 1] * (1 - u) * v + a[x + 1, y + 1] * u * v
    def way(s, p): return np.stack([s.at(p, s.gx), s.at(p, s.gy)], 1)
    def to(s, p, level, rounds=60, reach=.004):  # walks to where it has that value, straight up or down its slope
        p = p.copy()
        for _ in range(rounds): g = s.way(p); d = (level - s.at(p)) / np.maximum((g * g).sum(1), 1e-6); m = d[:, None] * g; l = np.linalg.norm(m, axis=1, keepdims=True); p += m * np.minimum(1, reach / np.maximum(l, 1e-9))
        return p
    def loops(s, level):  # the lines along which it has that value
        a = s.a - level; nx, ny = a.shape; pts = {}; to = {}
        def edge(x, y, d):
            k = (x, y, d)
            if k not in pts: x2, y2 = (x + 1, y) if d == 0 else (x, y + 1); t = a[x, y] / (a[x, y] - a[x2, y2]); pts[k] = s.lo + s.step * V(lerp(x, x2, t), lerp(y, y2, t))
            return k
        S = a < 0; mixed = np.argwhere((S[:-1, :-1].astype(int) + S[1:, :-1] + S[:-1, 1:] + S[1:, 1:]) % 4 != 0)
        for x, y in mixed:
            c = [S[x, y], S[x + 1, y], S[x + 1, y + 1], S[x, y + 1]]; e = [(x, y, 0), (x + 1, y, 1), (x, y + 1, 0), (x, y, 1)]  # against the clock
            enter = [i for i in range(4) if not c[i] and c[(i + 1) % 4]]; leave = [i for i in range(4) if c[i] and not c[(i + 1) % 4]]
            for i in leave: j = min(enter, key=lambda q: (i - q) % 4); to[edge(*e[i])] = edge(*e[j])
        out = []
        while to:
            k = first = next(iter(to)); l = []
            while k in to: l.append(pts[k]); k = to.pop(k)
            assert k == first; l = np.array(l); area = (l[:, 0] * np.roll(l[:, 1], -1) - np.roll(l[:, 0], -1) * l[:, 1]).sum() / 2; out.append((l, area))
        return out
def beads(l, off, lo, hi, soft=3):  # as few points as leave the line within `off`: many where it bends, few where it is straight
    q = np.concatenate([l[-1:], l, l[:1]]); d = np.linalg.norm(np.diff(q, axis=0), axis=1); s = np.concatenate([[0], d.cumsum()])[1:]; total = s[-1]; n = max(400, int(total / .003)); u = np.linspace(0, total, n, endpoint=False)
    c = np.concatenate([l, l[:1]]); p = np.stack([np.interp(u, s - s[0], c[:, i]) for i in (0, 1)], 1)
    blur = lambda x, k: np.real(np.fft.ifft(np.fft.fft(x, axis=0) * np.exp(-2 * (np.pi * np.fft.fftfreq(n) * k)[:, None] ** 2), axis=0)); g = blur(p, soft); t = unit(np.roll(g, -1, 0) - np.roll(g, 1, 0)); bend = np.abs(np.cross(np.column_stack([t, np.zeros(n)]), np.column_stack([np.roll(t, -1, 0), np.zeros(n)]))[:, 2]) / (total / n)
    want = 1 / np.clip(np.sqrt(8 * off / np.maximum(bend, 1e-3)), lo, hi); want = np.maximum(want, blur(want[:, None], 6)[:, 0]); k = np.concatenate([[0], want.cumsum()]) * total / n; m = int(np.ceil(k[-1])); at = np.interp(np.arange(m) / m * k[-1], k, np.arange(n + 1)) % n
    i = at.astype(int); f = (at - i)[:, None]; return p[i] * (1 - f) + p[(i + 1) % n] * f
STEP = .004
def outline():  # how far every point is from the letters' edge; below 0 inside
    k = WIDE / 1457; polys = []
    for d in LETTERS.split('z')[:-1]: polys.append(traced(np.array([[float(q) for q in s.split()] for s in re.split('[ML]', d)[1:]]), .06) * V(k, -k) + V(-801.5 * k, 540 * k))
    lo = V(-1.02, -.56); n = (int(2.04 / STEP) + 1, int(1.12 / STEP) + 1); P = np.stack(np.meshgrid(lo[0] + np.arange(n[0]) * STEP, lo[1] + np.arange(n[1]) * STEP, indexing='ij'), -1).reshape(-1, 2); best = np.full(len(P), 9.0); odd = np.zeros(len(P), bool)
    for q in polys:
        for a, b in zip(q, np.roll(q, -1, 0)):
            e = b - a; w = P - a; t = np.clip(w @ e / (e @ e), 0, 1); best = np.minimum(best, ((w - t[:, None] * e) ** 2).sum(1))
            up = (a[1] <= P[:, 1]) != (b[1] <= P[:, 1])
            if a[1] != b[1]: odd ^= up & (P[:, 0] < (b[0] - a[0]) * (P[:, 1] - a[1]) / (b[1] - a[1]) + a[0])
    return Field(lo, STEP, (np.sqrt(best) * np.where(odd, -1, 1)).reshape(n) - FAT)
def cushion(D, soft):
    """1 on the letters' edge and less and less further in, without a crease anywhere: v - soft² ∇²v = 0, by conjugate gradients. The edge lies between the grid's points, where it really is."""
    d = D.a; IN = d < 0; k = (soft / D.step) ** 2; diag = np.ones_like(d); rhs = np.zeros_like(d); links = []
    for ax, o in ((0, 1), (0, -1), (1, 1), (1, -1)):
        nb = np.roll(d, -o, ax); both = IN & (nb < 0); cut = IN & (nb >= 0); th = np.clip(d / np.minimum(d - nb, -1e-9), .05, 1); diag += np.where(both, k, 0) + np.where(cut, k / th, 0); rhs += np.where(cut, k / th, 0); links.append((both, o, ax))
    A = lambda x: np.where(IN, diag * x - k * sum(np.where(b, np.roll(x, -o, ax), 0) for b, o, ax in links), 0)
    x = np.where(IN, .5, 0); r = np.where(IN, rhs, 0) - A(x); z = r / diag; p = z; g = (r * z).sum()
    for i in range(900):
        q = A(p); a = g / (p * q).sum(); x = x + a * p; r = r - a * q; z = r / diag; g2 = (r * z).sum()
        if g2 < 1e-12: break
        p = z + g2 / g * p; g = g2
    return Field(D.lo, D.step, np.where(IN, x, np.exp(np.minimum(d, .1) / soft)))
def letters(D):
    s = Part(); v = cushion(D, .052); wall, high = .208, .112; up = lambda c: wall + high * np.sqrt(np.maximum(0, 1 - np.minimum(c, 1) ** 2)); at = lambda q, z: lift(q + V(0, PY), z); starts, lines = [], []; face = lambda q: (lambda c: unit(np.column_stack([v.way(q) * (c * high)[:, None], np.sqrt(np.maximum(1 - c * c, 0))])))(np.minimum(v.at(q), 1))
    for l, area in D.loops(0):
        q = beads(l, .00055, .009, .11); rows = [at(q, BED - .012), at(q, wall)]; s.way += [face(q)] * 2
        for a in (13, 27, 42, 56): c = np.cos(np.radians(a)); q = v.to(q, c); rows.append(at(q, up(c))); s.way.append(face(q))
        starts.append(s.sheet(rows)[1]); lines.append(q)
    # on top the lines of equal height go on for as long as there are any, so the light runs along the strokes
    crown = [beads(l, .0014, .02, .06) for c in (.46, .375, .3, .24) for l, _ in v.loops(c) if len(l) * STEP > .12]; e = np.concatenate(crown); print('LOW', v.a.min(), len(e))
    a = s.add(at(e, up(v.at(e)))); s.way.append(face(e)); f = net(lines + crown, lambda p: (D.at(p) < 0) & (v.at(p) < np.cos(np.radians(56)) + .012))
    s.tris(np.concatenate([np.arange(st, st + len(l)) for st, l in zip(starts, lines)] + [np.arange(a, a + len(e))])[f]); return s, v

# ---------------------------------------------------------------- the plaque: a soft tile with a bed pressed into it, a little wider than the letters that lie there
def blurred(a, sigma):
    k = np.exp(-.5 * (np.arange(-3 * int(np.ceil(sigma)), 3 * int(np.ceil(sigma)) + 1) / sigma) ** 2); k /= k.sum(); h = len(k) // 2
    for ax in (0, 1): a = np.apply_along_axis(lambda r: np.convolve(np.pad(r, h, 'edge'), k, 'valid'), ax, a)
    return a
def plaque(D):
    s = Part(); hx, hy, r = (CW - .24) / 2, PH / 2, .17; far = beads(max(D.loops(.12), key=lambda q: q[1])[0], .0003, .01, .04); n = D.a.shape; G = np.stack(np.meshgrid(D.lo[0] + np.arange(n[0]) * STEP, D.lo[1] + np.arange(n[1]) * STEP, indexing='ij'), -1).reshape(-1, 2); near = Field(D.lo, D.step, blurred((.12 - away(G, far) * np.where(within(G, far), 1, -1)).reshape(n), 3)); at = lambda q, z: lift(q + V(0, PY), z)
    rows = [lift(rr(hx - i, hy - i, r - i, 9, 2, (0, PY)), z) for i, z in [(0, CARD - .004)] + [(i, TOP - .036 + z) for i, z in bow(.044, .036, 6, 2.2)]]; _, a = s.sheet(rows)
    l = max(near.loops(.0545), key=lambda q: q[1])[0]; q0 = q = beads(l, .0008, .014, .09); bed = [at(q, TOP)]
    for lev, z in ((.048, TOP - .0022), (.0405, TOP - .0095), (.034, BED + .0055), (.027, BED + .0008), (.02, BED)): q = near.to(q, lev); bed.append(at(q, z))
    b, c = s.sheet(bed); f = net([rows[-1][:, :2] - V(0, PY), q0], lambda p: ~within(p, q0)); s.tris(np.concatenate([np.arange(a, a + len(rows[-1])), np.arange(b, b + len(q0))])[f])
    foot = [beads(l, .0012, .02, .12) for l, area in D.loops(-.008)]; k = [s.add(at(l, BED)) for l in foot]; f = net([q, *foot], lambda p: within(p, q) & (D.at(p) > -.008))
    s.tris(np.concatenate([np.arange(c, c + len(q))] + [np.arange(i, i + len(l)) for i, l in zip(k, foot)])[f]); return s

# ---------------------------------------------------------------- the pin: a button badge with the charging cat's face, in half relief
FUR, SOFT, LIME, INK, WHITE, FELT = 1, 2, 3, 4, 0, 5
def lean(s):  # it leans on the rim, and hangs askew
    c, k = np.cos(ROLL), np.sin(ROLL); Rz = np.array([[c, -k, 0], [k, c, 0], [0, 0, 1]]); c, k = np.cos(-TILT), np.sin(-TILT); Ry = np.array([[c, 0, k], [0, 1, 0], [-k, 0, c]]); s.v = [q @ (Ry @ Rz).T + PIN for q in s.v]; return s
def rim(m=56):  # what holds it: a rolled edge of steel
    s = Part(); r = PIN_R; s.sheet([lift(disc(q, m), z) for q, z in ((r - .05, -.03), (r - .013, -.03), (r - .003, -.0235), (r, -.01), (r - .001, .004), (r - .006, .015), (r - .0145, .02), (r - .023, .0165), (r - .027, .008))]); return lean(s)
def pin(m=56):
    s = Part(); r = PIN_R
    _, a = s.sheet([lift(disc(r - i, m), z) for i, z in ((.014, .0095), (.027, .0115), (.034, .0138), (.044, .0145))], FELT)  # it begins inside the steel, so no slit is left between them
    k = np.arange(-9, 10); q = np.stack(np.meshgrid(k, k), -1).reshape(-1, 2) @ np.array([[1, 0], [.5, .75 ** .5]]) * .031; q = q[np.hypot(*q.T) < r - .058]; b = s.add(lift(q, .0145), FELT)  # corners all over it, for the shade of the head to lie on
    s.tris(np.concatenate([np.arange(a, a + m), np.arange(b, b + len(q))])[net([disc(r - .044, m)], lambda p: np.hypot(*p.T) < r - .044, q)])
    U, k, flat, back = cat.U, 1.06, .74, -.03; H = cat.head(); put0 = lambda v: (v - V(0, 0, back)) * V(k, k, k * flat) + V(0, .028, .0105)
    def put(v): q = put0(v); far = np.clip((np.hypot(q[..., 0], q[..., 1]) - .2) / .075, 0, 1); q[..., 2] += EAR * far * far * (3 - 2 * far) * (q[..., 1] > .1); return q  # the ears lean forward, over the steel
    def skin(v, f, c): v = put(v); a = s.add(v, c); s.tris(np.asarray(f) + a)
    # the head: only what shows above the button, and fur, ears and muzzle parted along clean lines
    v, f = cat.skin_of(H, V(-.26, -.16, -.2), V(.26, .33, .21), .0058, TRIS); e = cat.neighbours(len(v), f); v, _ = cat.settle(H, v, e, 8, .12); f = f[(v[f][:, :, 2] > back - .02).any(1)]; HV = {'v': v, 'paint': np.full((len(v), 1), FUR)}
    for g in (lambda q: cat.cup(H, q), cat.snout): f, HV, inside, (a, b) = cat.cut(f, g(HV['v']), HV); HV['paint'][inside] = SOFT; HV['paint'][a:a + b] = FUR
    used = np.unique(f); num = np.full(len(HV['v']), -1); num[used] = np.arange(len(used)); f, v, c = num[f], HV['v'][used], HV['paint'][used, 0]; f = f[np.argsort(c[f[:, 0]], kind='stable')]
    for paint in (FUR, SOFT): g = f[c[f[:, 0]] == paint]; g, o = tidy(g, len(v)); skin(v[o], g, paint)
    # the eyes: its left one is lime. A pupil and a glint lie on each
    E, ER = cat.EYE, cat.EYE_R
    for i, sx in enumerate((-1, 1)):
        c = V(sx * E[0], E[1], E[2] + .007); ball = lambda x, y, q: V(x * .86, y, np.sqrt(max(0, (ER * q) ** 2 - x * x - y * y))) + c
        rows = [[ball(np.cos(t) * np.sin(a) * ER, np.sin(t) * np.sin(a) * ER, 1) - V(0, 0, deep) for t in np.arange(30) / 30 * 2 * np.pi] for a, deep in ((.98, .04), (.98, .004), (.95, 0), (.7, 0), (.36, 0))]; _, a = s.sheet(put(np.array(rows).reshape(-1, 3)).reshape(5, 30, 3), LIME if i else WHITE); s.cap(a, 30)
        for x, y, w, h, q, p in ((0, -.004, 6.8 * U, 11.2 * U, 1.028, INK), (3.7 * U, 6 * U, 3.5 * U, 3.5 * U, 1.05, WHITE)):
            _, a = s.sheet(put(np.array([[ball(x + np.cos(t) * w * g, y + np.sin(t) * h * g, z) for t in np.arange(24) / 24 * 2 * np.pi] for g, z in ((1, .985), (1, q - .006), (.93, q), (.5, q))]).reshape(-1, 3)).reshape(4, 24, 3), p); s.cap(a, 24)
    # nose, mouth and whiskers, a little bolder than on the big cat: they are read from further away
    fwd = lambda xy, dz=0.0: cat.hit(H, np.array([[x, y, .3] for x, y in xy]), np.repeat(V(0, 0, -1)[None], len(xy), 0)) + V(0, 0, dz)
    v, _ = cat.button(V(0, 0, 0), (9.6 * U, 6.6 * U, .015), .48, 6, 14); s.tube(put(v @ cat.rot(-.42, 0, 0).T + fwd([(0, -10 * U)])[0] + V(0, 0, .001)), 14, WHITE)
    for sx in (-1, 1):
        t = np.linspace(0, 1, 8); v, _ = cat.tube(fwd(cat.curve((0, -15.5), (sx * 7, -25), (sx * 14, -18), 8) * U, .0015), .0072 * np.sqrt(np.clip(1 - np.maximum(0, (t - .84) / .17) ** 2, .02, 1)), 6); s.tube(put(v), 6, WHITE, [1])
        for y, tip in ((-10, (66, -3)), (-18.5, (70, -13)), (-27, (64, -23))):
            root = cat.hit(H, np.array([[sx * .3, y * U, .24]]), unit(V(-sx * .2, 0, -.2))[None])[0]; end = V(sx * tip[0] * U, tip[1] * U, root[2] - .055); q = np.linspace(0, 1, 6)[:, None]; root = root - V(sx * .012, 0, .008); path = lerp(root, end, q) + V(0, .006, .02) * np.sin(np.pi * q); v, _ = cat.tube(path, .0102 * (1 - .36 * q[:, 0]), 6); s.tube(put(v), 6, WHITE, [1])
    # its collar and the tag with the bolt
    t = np.linspace(-1, 1, 11); v, _ = cat.tube(np.stack([t * .098, -.106 - .068 * (1 - t * t), .024 * (1 - t * t) - .014], 1), .0165, 8); s.tube(put(v), 8, LIME, [0, 1])
    u = .0043; plate = lambda i: rr(8.2 * u - i, 9.7 * u - i, 4.6 * u - i, 4); o = V(0, -.222)
    _, a = s.sheet([put(lift(plate(i) + o, z)) for i, z in ((0, back + .002), (0, .014), (.0025, .0195), (.008, .022))], LIME); s.cap(a, 20)
    bolt = V([2, 7.5], [-6, -2.5], [-1, -2.5], [-2, -8.5], [6, 1.5], [1, 1.5]).reshape(6, 2) * u; _, a = s.sheet([put(lift(bolt + o, .02)), put(lift(bolt * .94 + o, .0255))], WHITE); s.tris(np.array([[0, 1, 2], [0, 2, 5], [2, 3, 4], [2, 4, 5]]) + a)
    return lean(s)
TRIS, EAR = 1500, .02
def tidy(f, n):  # only the corners in use, numbered as they come
    u = np.unique(f); num = np.full(n, -1); num[u] = np.arange(len(u)); g, o = cat.order(num[f], len(u)); return g, u[o]

# ---------------------------------------------------------------- how much light gets into the folds
def normals(v, f):
    c = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]]); n = np.zeros_like(v)
    for i in range(3): np.add.at(n, f[:, i], c)
    return unit(n)
def tree(parts): v, f, a = [], [], 0; [(v.append(q), f.append(t + a), a := a + len(q)) for q, t in parts]; return BVHTree.FromPolygons([Vector(q) for q in np.concatenate(v)], np.concatenate(f).tolist())
def light(T, p, n, rays=160, far=.34, off=.003):  # 0..1
    k = np.arange(rays) + .5; ph = k * np.pi * (3 - 5 ** .5); z = 1 - 2 * k / rays; S = np.stack([np.sqrt(1 - z * z) * np.cos(ph), np.sqrt(1 - z * z) * np.sin(ph), z], 1); out = np.zeros(len(p))
    for i in range(len(p)):
        c = S @ n[i]; o = Vector(p[i] + n[i] * off); a = b = 0.0
        for r, w in zip(S, c):
            if w <= .05: continue
            h = T.ray_cast(o, Vector(r), far); b += w; a += w * (1 if h[0] is None else (h[3] / far) ** .7)
        out[i] = a / b
    return out
def sun(T, p, wide=.26, rays=72, far=.5, off=.004):  # 0..1: how much of a soft lamp, up on the left where the page has its own, is not hidden
    k = np.arange(rays) + .5; a = k * np.pi * (3 - 5 ** .5); r = np.sqrt(k / rays) * wide; S = unit(np.stack([-.66 + r * np.cos(a), .82 + r * np.sin(a), np.ones(rays)], 1)); return np.array([np.mean([T.ray_cast(Vector(q + V(0, 0, off)), Vector(d), far)[0] is None for d in S]) for q in p])
turned = lambda v: v * V(-1, 1, -1)

# ---------------------------------------------------------------- packing: scripts/clay.py's roll()
GRID = dict(PIN=1 / 1024, LETTERS=1 / 1024, SCREW=1 / 4096, RIM=1 / 4096)  # as coarse as the light on them allows
def packed(s, dark, step):
    dark = dark.copy()
    for a, k, m in s.rows:
        if m > 30: l = dark[a:a + k * m].reshape(k, m); dark[a:a + k * m] = (l * .5 + np.roll(l, 1, 1) * .25 + np.roll(l, -1, 1) * .25).ravel()
    paint = np.concatenate([np.full(n, c) for n, c in s.paint]); return clay.roll(s.corners, s.faces, dark, step, way=np.concatenate(s.way) if s.way else None, paint=paint if len(set(paint)) > 1 else None)

# ---------------------------------------------------------------- pictures: the soft shade on each card
def webp(a, quality):  # (h, w, 1 or 3), 0..1, the first row at the top
    h, w, n = a.shape; im = bpy.data.images.new('out', w, h, is_data=True); p = np.ones((h, w, 4), np.float32); p[:, :, :3] = np.clip(a[::-1], 0, 1); im.pixels = p.ravel().tolist(); f = pathlib.Path(TEMP.name) / 'out.webp'; S = bpy.context.scene
    S.render.image_settings.file_format = 'WEBP'; S.render.image_settings.color_mode = 'RGB'; S.render.image_settings.quality = quality; S.view_settings.view_transform = 'Raw'; im.save_render(str(f), scene=S); raw = f.read_bytes(); print('PICTURE', w, h, len(raw)); return 'data:image/webp;base64,' + base64.b64encode(raw).decode()
def shades(trees, pin, n=88):  # what the rim, the plaque and the pin keep from the card, both sides next to each other. The page's own shadows are too coarse for the pin, so its shadow is in here
    m = round(n * CH / CW); x = (np.arange(n) + .5) / n * CW - CW / 2; y = CY + CH / 2 - (np.arange(m) + .5) / m * CH; P = np.stack(np.meshgrid(y, x, indexing='ij'), -1).reshape(-1, 2)[:, ::-1]; q = lift(P, CARD); up = np.tile(V(0, 0, 1), (len(q), 1)); out = []
    for T in trees: l = light(T, q, up, 128, .3).reshape(m, n); l = np.where((box(q[:, :2], (CW - .24) / 2 - .03, PH / 2 - .03, .15, (0, PY)) < 0).reshape(m, n), .4, l); d = blurred(np.clip((l - .16) / .78, 0, 1) ** .8, .7)[..., None]; d = d * (.05 + .95 * blurred(sun(pin, q).reshape(m, n), .6)[..., None] ** 1.5) if T is trees[1] else d; out.append(np.repeat(.58 * (1 - d) + d, 3, 2))  # grey: in so small a file every colour becomes blotches
    return webp(np.concatenate(out, 1), 82)

def build():
    D = outline(); L, _ = letters(D); return dict(SHELL=shell(), CORE=core(), CARD=card(), PLAQUE=plaque(D), LETTERS=L, PIN=pin(), RIM=rim())
if __name__ == '__main__':
    P = build(); G = {k: (s.corners, s.faces) for k, s in P.items()}; there = [screw(*q) for q in SCREW]; G['SCREWS'] = (np.concatenate([s.corners for s in there]), np.concatenate([there[0].faces, there[1].faces + len(there[0].corners)]))
    if len(OUT) > 1 and OUT[1] == 'raw': np.savez(OUT[2], **{f'{k}_{x}': g for k, (v, f) in G.items() for x, g in (('v', v), ('f', f))}, paint=json.dumps({k: s.paint for k, s in P.items()})); sys.exit()
    side = [G[k] for k in ('SHELL', 'SCREWS', 'CARD', 'PLAQUE', 'LETTERS')]; other = (turned(G['SHELL'][0]), G['SHELL'][1]); T = tree(side + [G['CORE'], other]); TP = tree(side + [G['CORE'], other, G['PIN'], G['RIM']])
    out = {}
    for k, s in P.items():
        v, f = G[k]; dark = light(TP if k in ('PIN', 'RIM') else T, v, normals(v, f))
        if k == 'PLAQUE': low = np.flatnonzero(v[:, 2] < BED + .001) ; low = low[v[low, 2] > BED - .001]; w = np.exp(-((v[low, None, :2] - v[None, low, :2]) ** 2).sum(2) / .05 ** 2); dark[low] = w @ dark[low] / w.sum(1)  # the narrow gap round the letters is evenly dark
        if k == 'CARD': w = card(-.002); dark = light(T, w.corners, normals(w.corners, w.faces))  # lit as if it ended at the wall: the dark behind it would spread over the whole face
        if k == 'RIM': dark[-112:] = np.maximum(dark[-112:], .5)  # where it meets the felt: a fold so narrow would only be dots
        if k == 'PIN': c = np.concatenate([np.full(n, c) for n, c in s.paint]) == FELT; dark[c] *= .2 + .8 * sun(tree([G['PIN']]), v[c])  # the head's shadow on the felt
        out[k] = packed(s, dark, GRID.get(k, 1 / 2048)); print(f'{k:8} corners {len(v):5} triangles {len(f):5} box {v.min(0).round(3)} {v.max(0).round(3)} light {dark.min():.2f} {dark.mean():.2f}')
    s = there[0]; out['SCREW'] = packed(screw(low=.126), light(T, s.corners, normals(s.corners, s.faces)), GRID['SCREW'])
    clay.told(out, "The staff badge's parts. Written by scripts/badge/sculpt.py, which models them in Blender: change them there, not here.", OUT[0], f"/** The shade on the two cards, next to each other. */\nexport const SHADE = '{shades((T, TP), tree([G['PIN'], G['RIM']]))}';\n")
