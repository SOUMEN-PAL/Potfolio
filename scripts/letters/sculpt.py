#!/usr/bin/env python3
# The headline's letters as soft foam toys, for Pip to eat when the light goes (stage/lights/). Run it again when the headline in
# ToyCopy.kt gets a letter that isn't there yet: without its shape the light goes, but Pip stays at home.
#
#   python3 scripts/letters/sculpt.py          (needs fontTools, and Blender: set BLENDER to use another one)
#
# It calls itself in Blender, which makes each letter from the font's own outline: thick, with edges as round as its strokes allow,
# melted into one skin and then thinned out. Each keeps the outline of the printed letter, so it can lie flat in its place. Then it
# writes them as small as they will go into stage/lights/forms.js, and letters.js reads that.
import json, math, os, pathlib, re, subprocess, sys, tempfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
FONT, COPY = ROOT / 'fonts/special_gothic_expanded_one.ttf', ROOT / 'shared/src/commonMain/kotlin/com/devbot/potfolio/content/ToyCopy.kt'
OUT = ROOT / 'webApp/src/webMain/resources/stage/lights/forms.js'
FINE = 16384    # what Blender's half counts in, per em


def sculpt(boxes):
    """In Blender. A row for each letter: points, which way they face, corners, and its middle in em."""
    import bpy
    import numpy as np
    from mathutils.kdtree import KDTree
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene; font = bpy.data.fonts.load(str(FONT)); rows = {}
    def fresh(ob):
        dg = bpy.context.evaluated_depsgraph_get(); return bpy.data.meshes.new_from_object(ob.evaluated_get(dg), depsgraph=dg)
    def put(name, me):
        ob = bpy.data.objects.new(name, me); scene.collection.objects.link(ob); return ob
    def arrays(me):
        me.calc_loop_triangles(); v = np.empty(len(me.vertices) * 3, 'f'); me.vertices.foreach_get('co', v); n = np.empty(len(me.vertices) * 3, 'f'); me.vertices.foreach_get('normal', n)
        t = np.empty(len(me.loop_triangles) * 3, 'i'); me.loop_triangles.foreach_get('vertices', t); return v.reshape(-1, 3), n.reshape(-1, 3), t.reshape(-1, 3)
    for ch, (x0, y0, x1, y1) in boxes.items():
        cu = bpy.data.curves.new('t', 'FONT'); cu.body = ch; cu.font = font; cu.size = 1; cu.resolution_u = 10
        flat = put('flat', cu); f = np.array([v.co[:] for v in fresh(flat).vertices]); k = (x1 - x0) / (f[:, 0].max() - f[:, 0].min())
        b = 0.062 if ch != '.' else 0.05; cu.extrude = 0.05 / k; cu.bevel_depth = b / k; cu.offset = -b / k; cu.bevel_resolution = 6; ob = put('thick', fresh(flat))
        r = ob.modifiers.new('r', 'REMESH'); r.mode = 'VOXEL'; r.voxel_size = 0.0085 / k; r.use_smooth_shade = True
        s = ob.modifiers.new('s', 'SMOOTH'); s.factor = 0.5; s.iterations = 5
        # The thin skin faces the way that the fine one did.
        fine = fresh(ob); hv, hn, _ = arrays(fine); tree = KDTree(len(hv))
        for i, p in enumerate(hv): tree.insert(p, i)
        tree.balance()
        d = ob.modifiers.new('d', 'DECIMATE'); d.ratio = min(1, 1500 / (len(fine.polygons) * 2)); d.use_collapse_triangulate = True
        v, _, t = arrays(fresh(ob)); n = np.array([hn[tree.find(p)[1]] for p in v])
        # Onto the outline's own box, in em.
        lo, hi = v.min(0), v.max(0); v = np.stack([x0 + (v[:, 0] - lo[0]) / (hi[0] - lo[0]) * (x1 - x0), y0 + (v[:, 1] - lo[1]) / (hi[1] - lo[1]) * (y1 - y0), v[:, 2] * k], 1)
        mid = [(x0 + x1) / 2, (y0 + y1) / 2]; v[:, :2] -= mid
        rows[ch] = [np.round(v * FINE).astype(int).tolist(), np.round(n * 127).astype(int).tolist(), t.reshape(-1).tolist(), round(mid[0], 5), round(mid[1], 5)]
        for o in list(scene.collection.objects): bpy.data.objects.remove(o)
    return rows


# ---------------------------------------------------------------- written small
Q, STEP = 1024, 24
SIGNS = '0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,-./:;<=>?@[]^_{|}~'
TWO = 30        # so many of the signs are the first of two

def sign(z):
    one = len(SIGNS) - TWO
    if z < one: return SIGNS[z]
    hi, lo = divmod(z - one, len(SIGNS))
    if hi >= TWO: raise ValueError('a step too far for two signs')
    return SIGNS[one + hi] + SIGNS[lo]

zig = lambda v: -v * 2 - 1 if v < 0 else v * 2
whole = lambda v: math.floor(v + .5)
sub = lambda a, b: [x - y for x, y in zip(a, b)]
dot = lambda a, b: sum(x * y for x, y in zip(a, b))
cross = lambda u, v: [u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]]

def unit(u):
    size = math.hypot(*u) or 1
    return [x / size for x in u]

def lean(points, faces, corners):
    """How far each point leans from the way that the sides around it face, across and along. letters.js works out the same way."""
    sums = [[0, 0, 0] for _ in points]
    for i in range(0, len(corners), 3):
        t = corners[i:i + 3]; side = unit(cross(sub(points[t[1]], points[t[0]]), sub(points[t[2]], points[t[0]])))
        for j, a in enumerate(t):
            angle = math.acos(max(-1, min(1, dot(unit(sub(points[t[(j + 1) % 3]], points[a])), unit(sub(points[t[(j + 2) % 3]], points[a]))))))
            for c in range(3): sums[a][c] += side[c] * angle
    across = along = ''
    for total, face in zip(sums, faces):
        m, f = unit(total), unit(face); x = unit(cross([0, 0, 1] if abs(m[2]) < .9 else [1, 0, 0], m)); y = cross(m, x); a, b = whole(dot(f, x) * STEP), whole(dot(f, y) * STEP)
        if dot(f, m) < 0: size = math.hypot(a, b) or 1; a, b = whole(a / size * (STEP - 1)), whole(b / size * (STEP - 1))
        while a * a + b * b >= STEP * STEP: a -= (a > 0) - (a < 0); b -= (b > 0) - (b < 0)
        across += sign(zig(a)); along += sign(zig(b))
    return across + along

def pack(ch, points, faces, corners, x, y):
    order, place = [], {}
    for i in corners:
        if i not in place: place[i] = len(order); order.append(i)
    corners = [place[i] for i in corners]; points = [[whole(v / FINE * Q) for v in points[i]] for i in order]; faces = [faces[i] for i in order]; text = ''
    for j in range(3):
        last = 0
        for p in points: text += sign(zig(p[j] - last)); last = p[j]
    top = 0
    for i in corners: text += sign(top - i); top += i == top
    return [ch, len(points), len(corners), x, y, text + lean([[v / Q for v in p] for p in points], faces, corners)]


def main():
    from fontTools.pens.boundsPen import BoundsPen
    from fontTools.ttLib import TTFont
    headline = json.loads(re.search(r'const val Headline = ("(?:[^"\\]|\\.)*")', COPY.read_text())[1])
    font = TTFont(FONT); glyphs, names, em, boxes = font.getGlyphSet(), font.getBestCmap(), font['head'].unitsPerEm, {}
    for ch in sorted(set(headline) - set(' \n')):
        pen = BoundsPen(glyphs); glyphs[names[ord(ch)]].draw(pen); boxes[ch] = [v / em for v in pen.bounds]
    blender = os.environ.get('BLENDER', '/Applications/Blender.app/Contents/MacOS/Blender')
    with tempfile.TemporaryDirectory() as folder:
        ask, answer = pathlib.Path(folder) / 'boxes.json', pathlib.Path(folder) / 'letters.json'; ask.write_text(json.dumps(boxes))
        subprocess.run([blender, '--background', '--factory-startup', '--python-exit-code', '1', '--python', __file__, '--', str(ask), str(answer)], check=True, stdout=subprocess.DEVNULL)
        rows = [pack(ch, *row) for ch, row in json.loads(answer.read_text()).items()]
    compact = lambda v: json.dumps(v, ensure_ascii=False, separators=(',', ':'))
    OUT.write_text(f'''// The headline's letters as soft toys, made in Blender from the outlines of Special Gothic Expanded One (SIL Open Font License) by
// scripts/letters/sculpt.py. For each: how many points and corners it has, its middle in em, and its shape. That is written as small as
// it will go: whole numbers of 1/{Q} em, one or two signs each, first all x, then y, then z, each the way from the point before; then the
// corners, counted back from the newest point; and last how far each point leans from the way that the sides around it face, in 1/{STEP},
// for they are few and it was smooth. unpack() in letters.js reads it.
export const SIGNS = {compact(SIGNS)};
export const FORMS = [
''' + ''.join(f'  {compact(row)},\n' for row in rows) + '];\n')
    print(f'{len(rows)} letters, {sum(row[1] for row in rows)} points, {OUT.stat().st_size} bytes: {OUT.relative_to(ROOT)}')


if '--' in sys.argv:
    ask, answer = sys.argv[sys.argv.index('--') + 1:]
    pathlib.Path(answer).write_text(json.dumps(sculpt(json.loads(pathlib.Path(ask).read_text()))))
else:
    main()
