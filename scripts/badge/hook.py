# What the name badge in Apps hangs by, sculpted in Blender: the swivel hook, and the crimp that holds the lanyard.
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/badge/hook.py -- webApp/src/webMain/resources/stage/scenes/hook-shape.js
#
# Made with scripts/clay.py: soft shapes that melt into each other. All parts lie as they hang, one above the other, in the units
# of the stage: y = 0 is the joint that the badge's physics counts from, and the bar of the badge that the hook holds lies between
# y -0.1 and -0.235. x is along the hook, so that it goes round the bar in the plane z = 0. scenes/lanyard.js moves them.
import sys, importlib.util, pathlib
import numpy as np, bpy, bmesh

sys.dont_write_bytecode = True
spec = importlib.util.spec_from_file_location('clay', pathlib.Path(__file__).resolve().parent.parent / 'clay.py')
clay = importlib.util.module_from_spec(spec); spec.loader.exec_module(clay)
V, smooth, cone, egg, melt, carve, both, block, drum, OUT = (getattr(clay, k) for k in ('V', 'smooth', 'cone', 'egg', 'melt', 'carve', 'both', 'block', 'drum', 'OUT'))
# Only what differs is written down: the hook's front half, a quarter of the eye and the crimp. The page adds what mirrors it.
TRIS, MIRROR = dict(HOOK=2300, GATE=340, KNOB=480, EYE=760, CRIMP=1300), dict(HOOK=(2,), GATE=(2,), KNOB=(2,), EYE=(0, 2), CRIMP=(0, 2))
SHINY = ('HOOK', 'GATE', 'EYE')  # on steel one sees every triangle that faces a little wrong, so these bring the way their corners face

def rod(p, path, wide=1.0):  # a bar bent along (x, y, r) in the plane z = 0. `wide` makes it broader across than it is high
    q = p * V(1, 1, 1 / wide); return np.min([cone(q, V(a[0], a[1], 0), V(b[0], b[1], 0), a[2], b[2] + 1e-6) for a, b in zip(path, path[1:])], 0)
def arc(cx, cy, r, a, b, r0, r1, n=31): return [(cx + r * np.cos(t), cy + r * np.sin(t), r0 + (r1 - r0) * i / (n - 1)) for i, t in enumerate(np.radians(np.linspace(a, b, n)))]
def eased(way, reach=.035):  # without the small kinks where one curve goes over into the next. Its ends stay
    P = np.array(way, float); s = np.concatenate([[0], np.linalg.norm(np.diff(P[:, :2], axis=0), axis=1).cumsum()]); m = int(s[-1] / .02) + 1; at = np.linspace(0, s[-1], m); fine = np.linspace(0, s[-1], 900); Q = np.stack([np.interp(fine, s, P[:, i]) for i in range(3)], 1)
    keep = np.minimum(1, np.minimum(at, s[-1] - at) / (reach * 2)); w = np.exp(-.5 * ((at[:, None] - fine) / np.maximum(reach * keep, 1e-3)[:, None]) ** 2); return [tuple(q) for q in w @ Q / w.sum(1)[:, None]]
def flow(pts, n):  # a smooth way through (x, y, r)
    P, R = clay.curl([(x, y, 0) for x, y, _ in pts], [r for *_, r in pts], n); return [(a[0], a[1], r) for a, r in zip(P, R)]

# ---------------------------------------------------------------- the hook: from its nose through the slot, up its thick back and over to the hinge
LOW = -.299                             # the middle of the part that lies in the slot, straight there so that it fits in
HINGE, SEAT = V(-.316, .084, 0), V(-.336, -.128, 0)  # where the gate turns, and where its foot rests in the nose
WAY = [(-.352, -.105, .05), (-.352, -.13, .053)] + arc(-.182, -.129, .17, 180, 270, .054, .057) + arc(.19, -.122, .177, 270, 360, .057, .072)
WAY += flow([(.367, -.122, .072), (.384, -.03, .086), (.37, .066, .096), (.29, .142, .097), (.15, .17, .089), (0, .174, .082), (-.13, .166, .073), (-.235, .134, .061), (HINGE[0] + .01, HINGE[1] + .008, .05)], 61)[1:]
WAY = eased(WAY)
def hook(p):
    d = rod(p, WAY, 1.32)
    neck = cone(p, V(0, .19, 0), V(0, .26, 0), .07, .078); d = melt(d, neck, .06)
    d = melt(d, drum(p, V(0, .267, 0), .108, .034, .024), .034); d = carve(d, drum(p, V(0, .3, 0), .066, .03, .012), .012)       # the collar, and the well in it that the eye turns in
    ears = both(drum(p, HINGE, .06, .098, .02, axis=2), .037 - np.abs(p[:, 2]), .008); d = carve(d, both(np.hypot(p[:, 0] - HINGE[0], p[:, 1] - HINGE[1]) - .062, np.abs(p[:, 2]) - .037, .006), .012); d = melt(d, ears, .012)
    d = melt(d, drum(p, HINGE, .026, .108, .012, axis=2), .008)                                                                # the ends of its pin
    return carve(d, egg(p, SEAT + V(.01, .038, 0), (.043, .058, .05)), .016)                                                   # the nose is hollow where the gate comes to rest, and has a thick lip
def gate(p):
    d = drum(p, HINGE, .0585, .032, .013, axis=2); d = melt(d, rod(p, [(HINGE[0], HINGE[1], .024), (-.336, -.02, .034), (SEAT[0] + .008, SEAT[1] + .028, .029)], 1.2), .03)
    return melt(d, cone(p, V(-.335, -.016, 0), V(-.41, -.024, 0), .034, .032), .03)
THUMB = V(-.436, -.022, 0)
def knob(p):  # what the thumb pulls: a round cap with a dish in it, and three soft ridges across that
    c, s = np.cos(-.12), np.sin(-.12); q = p - THUMB; q = np.stack([q[:, 0] * c + q[:, 1] * s, q[:, 1] * c - q[:, 0] * s, q[:, 2]], 1)
    d = egg(q, V(.004, 0, 0), (.052, .1, .096)); d = melt(d, drum(q, V(.036, 0, 0), .054, .022, .014, axis=0), .03)
    d = carve(d, egg(q, V(-.09, 0, 0), (.058, .09, .086)), .022)
    for y in (-.04, 0, .04): d = melt(d, cone(q, V(-.031, y, -.042), V(-.031, y, .042), .0125, .0125), .01)
    return d

# ---------------------------------------------------------------- the eye: it turns in the collar, and its bow goes through the crimp
BAR, BOW = .488, .4                    # how high the bow lies, and the radius of it: the crimp slides on it to either side
SIDE = arc(0, BAR - BOW, BOW, 90, 71, .036, .036, 9) + flow([(.1302, .4662, .036), (.168, .444, .0365), (.186, .41, .039), (.166, .374, .043), (.116, .352, .047), (.055, .3455, .05), (0, .345, .05)], 49)[1:]
def eye(p):
    q = np.stack([np.abs(p[:, 0]), p[:, 1], p[:, 2]], 1); d = rod(q, SIDE)
    d = melt(d, drum(p, V(0, .316, 0), .086, .017, .0165), .022); return melt(d, cone(p, V(0, .34, 0), V(0, .285, 0), .05, .048), .02)

# ---------------------------------------------------------------- the crimp: a soft sleeve with a mouth for the ribbon, and a knuckle round the bow
MOUTH = (.197, .056); BODY, PIP = V(0, .622, 0), .613
def crimp(p):
    q = np.stack([np.abs(p[:, 0]), p[:, 1], np.abs(p[:, 2])], 1); x, y, z = q.T
    d = block(q, BODY, (.25, .095, .102), .088)
    lip = np.hypot(block(q * V(1, 0, 1), V(0, 0, 0), (.223, 1, .082), .05), y - .695); d = melt(d, lip - .027, .02)              # the rolled lip of the mouth
    d = carve(d, block(q, V(0, .73, 0), (MOUTH[0], .1, MOUTH[1]), .03), .01)
    bar = np.abs(np.hypot(x, y - BAR + BOW) - BOW); round_ = np.hypot(bar, z)
    grip = both(round_ - .069, x - .09, .03); d = melt(d, melt(grip, block(q, V(0, .54, 0), (.09, .035, .063), .03), .02), .1)   # the knuckle grows out of it
    d = carve(d, both(round_ - .0385 - 1.6 * x * x, x - .112, .01), .008)                                                         # its hole is wider at the ends, worn by the bow
    d = melt(d, clay.ring(q, V(0, PIP, .098), .064, .0085, axis=2), .014)                                                        # a round frame, for the button with Pip's face
    return carve(d, drum(q, V(0, PIP, .125), .059, .031, .006, axis=2), .003)

# ---------------------------------------------------------------- packing, of a half or a quarter
def part(field, lo, hi, voxel, tris, sides):  # cut through the middle first, so that the seam lies exactly there
    v, f = clay.skin_of(field, lo, hi, voxel, 10 ** 9); bm = bmesh.new(); at = [bm.verts.new(q) for q in v]
    for t in f: bm.faces.new([at[i] for i in t])
    for i in sides: bmesh.ops.bisect_plane(bm, geom=bm.verts[:] + bm.edges[:] + bm.faces[:], dist=1e-5, plane_co=(0, 0, 0), plane_no=[float(i == k) for k in range(3)], clear_inner=True)
    me = bpy.data.meshes.new('part'); bmesh.ops.triangulate(bm, faces=bm.faces[:]); bm.to_mesh(me); ob = bpy.data.objects.new('part', me); bpy.context.collection.objects.link(ob); m = ob.modifiers.new('fewer', 'DECIMATE'); m.ratio = min(1, tris / len(bm.faces)); ob.modifiers.new('tri', 'TRIANGULATE')
    me = ob.evaluated_get(bpy.context.evaluated_depsgraph_get()).to_mesh(); v = np.array([q.co[:] for q in me.vertices], float); f = np.array([q.vertices[:] for q in me.polygons], int); bpy.data.objects.remove(ob); bm.free()
    f = flipped(v, f); e = clay.neighbours(len(v), f); seam = [np.abs(v[:, i]) < voxel * .2 for i in sides]
    def hold(v):
        for i, s in zip(sides, seam): v[s, i] = 0
        return v
    v = hold(v)
    for k in range(16):  # onto the skin of the field, evenly spread; what lies on a seam stays there
        if k in (4, 8): f = flipped(v, f); e = clay.neighbours(len(v), f)
        n = clay.unit(clay.grad(field, v)); v = hold(v - n * np.clip(field(v), -.03, .03)[:, None])
        if k < 11: t = _even(v, e) - v; v = hold(v + .12 * (t - (t * n).sum(1)[:, None] * n))
    n = clay.unit(clay.grad(field, v)); c = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]]); print('INWARD', int(((c * n[f].mean(1)).sum(1) < 0).sum()), 'of', len(f), 'seam', [int(s.sum()) for s in seam], 'off', np.abs(field(v)).max().round(4))
    for i, s in zip(sides, seam): n[s, i] = 0
    n = clay.unit(n); f, o = clay.order(f, len(v)); return v[o], n[o], f
def flipped(v, f):  # turns the edge between two triangles where that makes them less narrow: the light runs smoothly over even ones only
    bm = bmesh.new(); at = [bm.verts.new(q) for q in v]
    for t in f: bm.faces.new([at[i] for i in t])
    bm.normal_update(); bmesh.ops.beautify_fill(bm, faces=bm.faces[:], edges=[e for e in bm.edges if e.is_manifold and e.link_faces[0].normal.dot(e.link_faces[1].normal) > .97], method='ANGLE'); bm.verts.index_update(); out = np.array([[q.index for q in t.verts] for t in bm.faces]); bm.free(); return out
_even = clay._cat.even
def whole(v, n, f, sides):  # with what mirrors it
    for i in sides: m = np.ones(3); m[i] = -1; v, n, f = np.concatenate([v, v * m]), np.concatenate([n, n * m]), np.concatenate([f, f[:, ::-1] + len(v)])
    return v, n, f

if __name__ == '__main__':
    box = dict(HOOK=(hook, (-.52, -.42, -.2), (.55, .36, .2), .0062), GATE=(gate, (-.46, -.2, -.12), (-.2, .18, .12), .006), KNOB=(knob, (-.52, -.16, -.12), (-.34, .1, .12), .006),
               EYE=(eye, (-.26, .22, -.12), (.26, .56, .12), .007), CRIMP=(crimp, (-.32, .38, -.18), (.32, .76, .18), .007))
    parts = {k: part(f, V(*lo), V(*hi), voxel, TRIS[k], MIRROR[k]) for k, (f, lo, hi, voxel) in box.items()}; full = {k: whole(*p, MIRROR[k]) for k, p in parts.items()}
    if len(OUT) > 1: np.savez(OUT[1], **{f'{k}_{q}': a for k, p in full.items() for q, a in zip('vnf', p)})  # to look at before it goes into the page
    SMALL, out = 1.5, {}
    for k, (v, n, f) in parts.items():
        dark = clay.shade(v * SMALL, n, f, [(b[0] * SMALL, b[2]) for b in full.values()], rays=96, floor=False); e = clay.neighbours(len(v), f)
        for _ in range(2): dark = dark * .5 + _even(dark[:, None], e)[:, 0] * .5  # so soft a shade has no corners
        if k == 'HOOK': near = np.hypot(v[:, 0] - HINGE[0], v[:, 1] - HINGE[1]) < .09; dark[near] = np.maximum(dark[near], .52)  # the joint behind the gate is a line, no crack
        out[k] = clay.roll(v, f, dark, *((1 / 1024, n) if k in SHINY else (1 / 2048,)))
        print(k, len(v), len(f), 'whole', len(full[k][2]), 'box', full[k][0].min(0).round(3), full[k][0].max(0).round(3), 'dark', dark.min().round(2), dark.mean().round(2))
    clay.told(out, "The badge's hook and its crimp. Written by scripts/badge/hook.py, which sculpts them in Blender: change them there, not here.", OUT[0])
