# The little car on the charging stage in Apps, which also stands on two blocks in Contact's box, sculpted in Blender.
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/car/sculpt.py -- webApp/src/webMain/resources/stage/scenes/car-shape.js
#
# Made with scripts/clay.py, like the cat and the duck, but it is one half of a car: the page mirrors it, so it costs half.
# Units are the stage's: it drives towards +x, its wheels stand on y = 0, z is its left and right. It is 2.25 long and 1.17 high.
# The cat sits on its bonnet: the top of that lies at y = .672 and is level from x = .6 to .9. Wheels, lamps and plug are made in the page.
import sys, json, gzip, importlib.util, pathlib
import numpy as np, openvdb, bpy, bmesh

sys.dont_write_bytecode = True
spec = importlib.util.spec_from_file_location('clay', pathlib.Path(__file__).resolve().parent.parent / 'clay.py')
clay = importlib.util.module_from_spec(spec); spec.loader.exec_module(clay)
V, unit, smooth, cone, egg, melt, carve, both, block, neighbours, even, grad, shade, octa, OUT = (getattr(clay, k, None) or getattr(clay._cat, k) for k in (
    'V', 'unit', 'smooth', 'cone', 'egg', 'melt', 'carve', 'both', 'block', 'neighbours', 'even', 'grad', 'shade', 'octa', 'OUT'))
TRIS = dict(BODY=4800, ROOF=340, GLASS=520, TRIM=520)

# ---------------------------------------------------------------- where things are. The page has the same numbers
AXLES, AXLE_Y, ARCH = (.66, -.64), .235, .276            # the wheels, and how far their arches stand off
LAMP = V(1.075, .468, .285)                              # the middle of a front lamp
PORT = V(.36, .56, .455)                                 # where the charging plug goes in
HOOD = .672
HANDLE = V(-.115, .6)

# ---------------------------------------------------------------- the body, seen as a few walls that round off into each other
X, Y, Z = (lambda p: p[:, 0]), (lambda p: p[:, 1]), (lambda p: p[:, 2])
bell = lambda x, at, w: np.exp(-((x - at) / w) ** 2)
def side_of(x, y): return .458 - .34 * (y - .40) ** 2 - .035 * smooth(np.abs(x), .65, 1.12) + .026 * (bell(x, AXLES[0], .27) + bell(x, AXLES[1], .27)) * (1 - smooth(y, .44, .66))  # it swells over the wheels
def under(x): return .165 + .056 * smooth(np.abs(x), .8, .9)  # how low it hangs
def hull(p):  # without the cabin and the wheel arches
    x, y, z = X(p), Y(p), Z(p); top = HOOD + .034 * smooth(-x, -.3, .6)
    d = both(y - top, z - side_of(x, y), .24)
    d = both(d, x - (1.105 - .30 * z * z - .55 * np.maximum(0, y - .42) ** 2), .27); d = both(d, -1.1 + .28 * z * z + .5 * np.maximum(0, y - .42) ** 2 - x, .24)
    return both(d, under(x) - y, .1)
def cabin(p):
    x, y, z = X(p), Y(p), Z(p)
    d = both(y - (1.155 - .09 * (x + .28) ** 2 - .22 * z * z), z - (.402 - .17 * (y - .66)), .2)
    d = both(d, (x - .59 + .34 * z * z) * .752 + (y - .66) * .658, .15); return both(both(d, (x + 1.0 - .3 * z * z) * -.923 + (y - .66) * .385, .15), .52 - y, .05)
def plain(p): return melt(hull(p), cabin(p), .05)  # the two together
def arches(p):  # below 0 in the two wells
    return np.min([both(np.hypot(X(p) - a, Y(p) - AXLE_Y) - ARCH, .165 - Z(p), .03) for a in AXLES], 0)
def well(p, n):  # 1 on the walls of the wells, all the way out to where they roll over into the lip
    a = np.array(AXLES)[np.argmin([np.abs(X(p) - a) for a in AXLES], 0)]; d = np.stack([a - X(p), AXLE_Y - Y(p)], 1); r = np.linalg.norm(d, axis=1); return smooth((unit(d) * n[:, :2]).sum(1), .25, .7) * (r < ARCH + .03) * (r > .1)
def lips(p):  # the rolled edge around them
    w = side_of(X(p), Y(p)); return np.min([np.hypot(np.hypot(X(p) - a, Y(p) - AXLE_Y) - ARCH - .022, Z(p) - w + .008) - .034 for a in AXLES], 0)

# ---------------------------------------------------------------- windows: outlines seen from the side, from the front and from behind
def four(a, b, c, d, k): return both(both(a, b, k), both(c, d, k), k)
def panes(p, grow=0.0):
    x, y, z = X(p), Y(p), Z(p); lo, hi = .742 - y, y - 1.04
    back = four(lo, hi, x + .262, (-.80 + .34 * (y - .742) - x) * .947, .075); front = four(lo, hi, -.178 - x, (x - .365 + .86 * (y - .742)) * .758, .075)
    screen = four(lo + .024, hi, z - (.302 - .13 * (y - .74)), .2 - x, .15); rear = four(lo + .02, hi + .015, z - (.285 - .1 * (y - .74)), x + .72, .09)
    out = .2 - z  # the side windows are on the side only
    return np.min([both(back, out, .02), both(front, out, .02), screen, rear], 0) - grow
def dish(p):  # what is pressed into the shell: a well for the glass, 0.024 deep
    return both(panes(p), -(cabin(p) + .024), .008)

# ---------------------------------------------------------------- the parts
def turned(p, at, yaw):  # as seen from a lamp: forward, and how far from its middle
    c, s = np.cos(yaw), np.sin(yaw); q = p - at; return q[:, 0] * c + q[:, 2] * s, np.hypot(q[:, 1], q[:, 2] * c - q[:, 0] * s)
YAW = .16
def mouth(p):  # the grille smiles
    y, z = Y(p), Z(p); m = .358 + 1.35 * z * z; return both(np.abs(y - m) - .027, z - .148, .03) - .004
def door(p):  # the outline of the door
    x, y = X(p), Y(p); return four(.232 - y, y - 1.5, x - .212, -.222 - x, .11)
def gaps(p):  # a pressed line around the door, as deep as it is wide
    d = np.abs(door(p)) - .0075; return np.maximum(np.maximum(d, Y(p) - .735), .25 - Z(p))
def shell(p):
    d = hull(p); d = melt(d, both(lips(p), under(X(p)) + .005 - Y(p), .03), .05); d = melt(d, cabin(p), .05)
    d = carve(d, arches(p), .022); d = carve(d, dish(p), .012)
    f, r = turned(p, LAMP, YAW); way = V(np.cos(YAW), 0, np.sin(YAW)); d = melt(d, cone(p, LAMP - way * .075, LAMP - way * .3, .118, .075), .12)      # a pod that grows out of the wing
    d = melt(d, np.hypot(r - .121, f + .006) - .024, .035); d = carve(d, both(r - .108, -.07 - f, .01), .012)                                      # with a round socket and its rim
    d = carve(d, both(np.maximum(mouth(p), .9 - X(p)), -(hull(p) + .03), .012), .016)
    w = side_of(X(p), Y(p)); q = p - PORT; r = np.hypot(q[:, 0], q[:, 1]); d = melt(d, np.hypot(r - .125, Z(p) - w + .012) - .022, .04); d = carve(d, both(r - .108, w - .035 - Z(p), .02), .014)  # the socket for the plug
    d = carve(d, both(gaps(p), -(plain(p) + .014), .004), .009)
    d = carve(d, egg(p, V(HANDLE[0], HANDLE[1] - .006, side_of(*HANDLE[:, None])[0] + .014), (.092, .046, .034)), .025)  # a hollow behind the handle
    m = V(.375, .79, .478); d = melt(d, cone(p, V(.38, .735, .37), m, .03, .024), .03); return melt(d, egg(p, m + V(0, .01, .01), (.036, .05, .064), ry=.22), .02)                                    # a mirror
def roof(p): return both(cabin(p) - .02, 1.066 + .02 * smooth(np.abs(X(p) + .28), .2, .6) - Y(p), .034)  # one plain cushion
def glass(p):  # it lies in its wells
    w = panes(p); return both(both(cabin(p) + .0105, w - .006, .003), -(cabin(p) + .05), .01)
def trim(p):
    x, y, z = X(p), Y(p), Z(p); h = hull(p)
    b = both(h - .042, np.abs(y - .238) - .05, .05); arch = ARCH + .02 - np.min([np.hypot(x - a, y - AXLE_Y) for a in AXLES], 0); d = both(both(b, arch, .04), .9 - np.abs(x), .01)                             # two bumpers around the corners, up to the arches
    pan = both(both(np.abs(x) - .92, np.abs(y - .165) - .045, .03), z - (.405 - .1 * smooth(np.abs(x), .4, .9)), .04); d = np.minimum(d, carve(pan, arches(p) - .012, .02))  # what is below the doors
    return np.minimum(d, np.maximum(both(mouth(p) - .006, h + .016, .012), .9 - x))

# ---------------------------------------------------------------- one closed skin becomes half of one
def half_skin(field, lo, hi, voxel, tris):
    n = np.ceil((hi - lo) / voxel).astype(int); n += -n % 4; axes = [lo[i] + np.arange(n[i]) * voxel for i in range(3)]
    # First roughly, then finely where the skin is.
    c = [a[::4] + voxel * 1.5 for a in axes]; P = np.stack(np.meshgrid(*c, indexing='ij'), -1).reshape(-1, 3); rough = field(P).reshape([len(a) for a in c])
    d = np.repeat(np.repeat(np.repeat(rough, 4, 0), 4, 1), 4, 2).astype(np.float32); near = np.argwhere(np.abs(d) < voxel * 9)
    for i in range(0, len(near), 300000): q = near[i:i + 300000]; d[tuple(q.T)] = field(np.stack([axes[k][q[:, k]] for k in range(3)], 1))
    grid = openvdb.FloatGrid(1.0); grid.copyFromArray(np.ascontiguousarray(d)); pts, quads = grid.convertToQuads(0.0); pts = lo + np.asarray(pts, float) * voxel
    me = bpy.data.meshes.new('skin'); me.from_pydata(pts.tolist(), [], np.asarray(quads).tolist()); me.update()
    bm = bmesh.new(); bm.from_mesh(me); bmesh.ops.bisect_plane(bm, geom=bm.verts[:] + bm.edges[:] + bm.faces[:], dist=1e-5, plane_co=(0, 0, 0), plane_no=(0, 0, 1), clear_inner=True); bm.to_mesh(me); bm.free()
    return me
def hidden(me, by):  # takes away what lies inside other parts
    v = np.array([q.co[:] for q in me.vertices]); gone = by(v); bm = bmesh.new(); bm.from_mesh(me); bm.faces.ensure_lookup_table(); bmesh.ops.delete(bm, geom=[f for f in bm.faces if all(gone[q.index] for q in f.verts)], context='FACES'); bm.to_mesh(me); bm.free()
def fewer(me, tris, keep=None):  # `keep`: 0 to 1, where they stay smaller than their curve asks for
    ob = bpy.data.objects.new('skin', me); bpy.context.collection.objects.link(ob); bpy.context.view_layer.objects.active = ob; now = sum(len(p.vertices) - 2 for p in me.polygons)
    m = ob.modifiers.new('fewer', 'DECIMATE'); m.ratio = min(1, tris / now)
    if keep:
        g = ob.vertex_groups.new(name='keep'); m.vertex_group = 'keep'; m.vertex_group_factor = .05
        for i, w in enumerate(keep(np.array([q.co[:] for q in me.vertices]))): g.add([i], 1 - .5 * w, 'REPLACE')
    ob.modifiers.new('tri', 'TRIANGULATE'); m = ob.evaluated_get(bpy.context.evaluated_depsgraph_get()).to_mesh()
    v = np.array([q.co[:] for q in m.vertices], float); f = np.array([q.vertices[:] for q in m.polygons], int); bpy.data.objects.remove(ob); return v, f, now
def SIGN(v, f, field): c = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]]); return np.sign((c * grad(field, v[f].mean(1))).sum())
def lay(field, v, f, rounds=10, slide=.06):  # onto the skin of the field. The corners in the middle of the car stay there, and those on an open edge stay in line
    e = neighbours(len(v), f); count = {}
    for t in f:
        for a, b in ((t[0], t[1]), (t[1], t[2]), (t[2], t[0])): k = (min(a, b), max(a, b)); count[k] = count.get(k, 0) + 1
    edge = np.zeros(len(v), bool); edge[[q for k, c in count.items() if c == 1 for q in k]] = True; mid = edge & (np.abs(v[:, 2]) < .004); v[mid, 2] = 0
    for i in range(rounds):
        g = grad(field, v, .0008); n = unit(g); v = v - n * np.clip(field(v), -.01, .01)[:, None] / np.maximum(np.linalg.norm(g, axis=1), .5)[:, None]
        if i < rounds - 3: t = even(v, e) - v; v = v + slide * (t - (t * n).sum(1)[:, None] * n) * ~edge[:, None]
        v[mid, 2] = 0
    for i in range(40):  # corners of triangles that look inwards are pulled apart
        c = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]]); bad = (unit(c) * unit(grad(field, v[f].mean(1), .0008))).sum(1) * SIGN(v, f, field) < .3
        if not bad.any(): break
        w = np.zeros(len(v)); w[f[bad].ravel()] = .5; w[edge] = 0; v = v + w[:, None] * (even(v, e) - v)
        g = grad(field, v, .0008); v = v - unit(g) * (np.clip(field(v), -.01, .01) / np.maximum(np.linalg.norm(g, axis=1), .5))[:, None]; v[mid, 2] = 0
    n = unit(grad(field, v, .0008)); c = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]]); s = np.zeros_like(v)
    if (c * n[f[:, 0]]).sum() < 0: f = f[:, ::-1]; c = -c
    for k in range(3): np.add.at(s, f[:, k], c)
    s[mid, 2] = 0; s = unit(s); n[mid, 2] = 0; n = unit(n); off = np.arccos(np.clip((n * s).sum(1), -1, 1)); w = smooth(off, .12, .4)[:, None]; n = unit(n * (1 - w) + s * w)  # beside a sharp fold the large faces win, or their light would bend
    bad = ((unit(c)[:, None] * n[f]).sum(2) < .1).any(1); print('   turned away', bad.sum(), 'of', len(f), 'off by', np.degrees(off).mean().round(1), np.degrees(off).max().round(1)); return v, n, f

# ---------------------------------------------------------------- packing: triangles grow from edge to edge, so that most need one small number, and a corner is told by how far it lies from the middle of the edge it grew from
def weave(f):
    side = {}; [side.setdefault((t[k], t[(k + 1) % 3]), (i, t[(k + 2) % 3])) for i, t in enumerate(f.tolist()) for k in range(3)]; left = set(range(len(f))); sym, src, grew, num, F = [], [], [], {}, []
    def fresh(q, u, v): num[q] = len(src); src.append(q); grew.append((u, v)); return num[q]
    for s in range(len(f)):
        if s not in left: continue
        a, b, c = f[s].tolist(); left.discard(s); p = max(0, len(src) - 1); a = fresh(a, p, p); b = fresh(b, a, a); c = fresh(c, a, b); F.append((a, b, c)); todo = [(b, a), (a, c), (c, b)]; done = {(a, b), (b, c), (c, a)}; after = dict(todo); before = {v: u for u, v in todo}
        while todo:
            u, v = todo.pop(0)
            if (u, v) in done: continue
            i, w = side.get((src[u], src[v]), (-1, 0))
            if i not in left: sym.append(3); done.add((u, v)); continue
            left.discard(i); old = num.get(w, -1); right, back = after.get(v, -1), before.get(u, -1)
            if old < 0: sym.append(0); w = fresh(w, u, v)
            else: w = old; sym.append(1 if w == right else 2 if w == back else 4 + len(src) - 1 - w)
            F.append((u, v, w)); done |= {(u, v), (v, w), (w, u)}
            if sym[-1] != 2: after[u] = w; before[w] = u; todo.append((u, w))
            if sym[-1] != 1: after[w] = v; before[v] = w; todo.append((w, v))
    return np.array(sym), np.array(src), np.array(grew), np.array(F)
planes = clay._cat.planes
def told(a, grew): return planes(np.array([a[i] - ((a[u] + a[v]) >> 1) if i else a[i] for i, (u, v) in enumerate(grew)]).T)  # whole numbers, a row per corner

if __name__ == '__main__':
    lo, hi, parts = V(-1.24, .06, -.03), V(1.24, 1.24, .6), {}
    BY = dict(BODY=lambda v: (roof(v) < -.012) | (glass(v) < -.009), ROOF=lambda v: np.minimum(cabin(v), shell(v)) < -.008, GLASS=lambda v: shell(v) < -.007, TRIM=lambda v: shell(v) < -.012)
    KEEP = dict(BODY=lambda v: (np.abs(panes(v)) < .011) * (X(v) > .36) * (Y(v) < .9) * (Z(v) < .34))  # the edge of the windscreen is seen against the dark glass
    for k, field, voxel in (('BODY', shell, .0062), ('ROOF', roof, .012), ('GLASS', glass, .008), ('TRIM', trim, .009)):
        me = half_skin(field, lo, hi, voxel, TRIS[k]); hidden(me, BY[k]); v, f, was = fewer(me, TRIS[k], KEEP.get(k)); print(k, was, '->', len(f)); used = np.unique(f); num = np.full(len(v), -1); num[used] = np.arange(len(used)); v, n, f = lay(field, v[used], num[f]); parts[k] = (v, n, f)
    small, step = .6, 1 / 768
    if len(OUT) > 1: np.savez(OUT[1], **{f'{k}_{i}': a for k, q in parts.items() for i, a in zip('vnf', q)})
    with open(OUT[0], 'w') as fh:
        fh.write("// One half of the little car. Written by scripts/car/sculpt.py, which sculpts it in Blender: change it there, not here.\n")
        flip = lambda v: v * V(1, 1, -1)
        for k, (v, n, f) in parts.items():
            more = [(flip(b) * small, c[:, ::-1]) for b, _, c in parts.values()] + [(b * small, c) for q, (b, _, c) in parts.items() if q != k]
            dark = shade(v * small, n, f, more, rays=60, floor=k == 'BODY')
            if k == 'BODY': dark = (.3 + .7 * smooth(dark, .06, .86) * (.7 + .3 * smooth(n[:, 1], -.35, .45))) * (1 - np.maximum(smooth(-arches(v), -.03, -.004) * smooth(side_of(X(v), Y(v)) - Z(v), .012, .05), well(v, n)))  # white takes little shade, a little more where it looks down; only the wheel wells go dark
            if k == 'GLASS': n = unit(grad(cabin, v)); dark = dark * 0
            sym, src, grew, F = weave(f); assert len(F) == len(f) and len(src) < 65536
            fh.write(f'export const {k} = {json.dumps(dict(corners=len(src), faces=len(F), step=step, grow=planes(sym), at=told(np.round(v[src] / step).astype(int), grew), way=told(octa(n[src]) // 2, grew), dark=told(np.round(np.clip(dark[src], 0, 1) * 21).astype(int)[:, None], grew)))};\n')
            print(k, len(v), len(f), 'box', v.min(0).round(3), v.max(0).round(3), 'dark', dark.min().round(2), dark.mean().round(2))
        # What casts the shadow: the same car, a little smaller, without holes, and coarse.
        me = half_skin(lambda p: plain(p) + .022, lo, hi, .016, 380); v, f, was = fewer(me, 380); mid = np.abs(v[:, 2]) < .004; v[mid, 2] = 0
        c = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]]); f = f if (c * grad(plain, v[f].mean(1))).sum() > 0 else f[:, ::-1]; sym, src, grew, F = weave(f); none = np.zeros((len(src), 1), int); print('SHADE', was, '->', len(f))
        fh.write(f'export const SHADE = {json.dumps(dict(corners=len(src), faces=len(F), step=step, grow=planes(sym), at=told(np.round(v[src] / step).astype(int), grew), way=told(np.repeat(none, 2, 1), grew), dark=told(none, grew)))};\n')
        # The line in the gap around the door: where it runs, on the bottom of the gap.
        t = np.linspace(0, 1, 47)[:, None]; way = np.concatenate([V(-.222, .728) * (1 - t) + V(-.222, .232) * t, (V(-.222, .232) * (1 - t) + V(.212, .232) * t)[1:-1], V(.212, .232) * (1 - t) + V(.212, .728) * t]); way = np.concatenate([way, np.zeros((len(way), 1))], 1)
        for _ in range(30): g = grad(door, way); way = way - unit(g) * door(way)[:, None]
        way = way[np.concatenate([[True], np.linalg.norm(np.diff(way, axis=0), axis=1) > .004])]; l = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(way, axis=0), axis=1))]); at = np.linspace(0, l[-1], 52); way = np.stack([np.interp(at, l, way[:, k]) for k in range(3)], 1); way[:, 2] = .6
        for _ in range(80): way[:, 2] -= (plain(way) + .0095) * .8
        fh.write(f'export const GAP = {json.dumps([round(q * 1000) for q in way.ravel()])};\n')
        # A light that lies across the side windows: two strips, laid onto the glass.
        strips = []
        for x, w in ((-.62, .075), (-.515, .024), (-.09, .075), (.015, .024)):
            for y in np.linspace(.785, .995, 6):
                for q in (0, w): strips.append((x + q + .5 * (y - .785), y, .6))
        q = np.array(strips)
        for _ in range(80): q[:, 2] -= (cabin(q) + .0082) * .8
        fh.write(f'export const LIGHT = {json.dumps([round(c * 1000) for c in q.ravel()])};\n'); print('light', panes(q).max().round(3))
    raw = open(OUT[0], 'rb').read(); print('BYTES', len(raw), 'GZ', len(gzip.compress(raw, 9)))
    xs = np.linspace(.4, 1.0, 7)  # the cat sits here
    for z in (0, .15, .3): h = [max(y for y in np.linspace(.5, .8, 1201) if shell(np.array([[x, y, z]]))[0] < 0) for x in xs]; print('bonnet at z', z, np.round(h, 3))
