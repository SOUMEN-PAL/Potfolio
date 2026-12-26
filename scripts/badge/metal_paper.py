# What the badge's card and its steel are made of, modelled in Blender: one small tile that repeats without a seam, a height (white is up).
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/badge/metal_paper.py -- webApp/src/webMain/resources/stage/scenes/metal-paper-maps.js [a folder for pictures]
#
# Thick rag paper: thousands of fibres lie felted on the soft tooth that the mould left, and some long ones on top. scenes/metal-paper.js lays
# it on the card, and draws the same fibres out along the steel, where they are the marks of the brush. At 128 px and quality 30 it is a
# third of what 256 px and 40 take, and one can't tell them apart on the badge.
import sys, math, random, base64, pathlib, tempfile
import bpy
import numpy as np

sys.dont_write_bytecode = True
args = sys.argv[sys.argv.index('--') + 1:]; TMP = pathlib.Path(tempfile.mkdtemp()); TAU = 2 * math.pi
Q, SIZE, FINE = 30, 128, 6


def waves(rnd, n, low, high):
    """A soft hilly field over the unit tile that meets itself at the edges, about -1..1."""
    w = [(rnd.randint(-high, high), rnd.randint(-high, high), rnd.uniform(0, TAU)) for _ in range(n * 6)]
    w = [q for q in w if low <= math.hypot(q[0], q[1]) <= high][:n]; k = 1.6 / math.sqrt(len(w))
    return lambda x, y: k * sum(math.sin(TAU * (a * x + b * y) + p) for a, b, p in w)


def fresh():
    bpy.ops.wm.read_factory_settings(use_empty=True); S = bpy.context.scene; S.render.engine = 'CYCLES'; S.cycles.device = 'CPU'; S.cycles.samples = 12; S.render.threads_mode = 'FIXED'; S.render.threads = 6; S.view_settings.view_transform = 'Raw'; return S


def strands(S, name, bevel, round_=1):
    c = bpy.data.curves.new(name, 'CURVE'); c.dimensions = '3D'; c.bevel_depth = bevel; c.bevel_resolution = round_; c.resolution_u = 4; S.collection.objects.link(bpy.data.objects.new(name, c)); return c


def lay(c, pts, thick):
    """A strand through (x, y, z), and again wherever it comes in over another edge of the tile."""
    for ox in (-1, 0, 1):
        for oy in (-1, 0, 1):
            if not any(-.03 < p[0] + ox < 1.03 and -.03 < p[1] + oy < 1.03 for p in pts): continue
            s = c.splines.new('NURBS'); s.points.add(len(pts) - 1); s.order_u = 4; s.use_endpoint_u = True
            for q, (x, y, z), r in zip(s.points, pts, thick): q.co = (x + ox, y + oy, z, 1); q.radius = r


def height(S, lo, hi):
    """How high everything lies, from above, between lo and hi: (rows, columns), the first row at the top."""
    m = bpy.data.materials.new('height'); m.use_nodes = True; t = m.node_tree; t.nodes.clear(); g, xyz, k, e, o = (t.nodes.new('ShaderNode' + q) for q in ('NewGeometry', 'SeparateXYZ', 'MapRange', 'Emission', 'OutputMaterial')); k.inputs['From Min'].default_value = lo; k.inputs['From Max'].default_value = hi; k.clamp = False
    for a, b in ((g.outputs['Position'], xyz.inputs[0]), (xyz.outputs['Z'], k.inputs['Value']), (k.outputs['Result'], e.inputs[0]), (e.outputs[0], o.inputs[0])): t.links.new(a, b)
    for ob in S.collection.objects: ob.data.materials.append(m)
    cam = bpy.data.cameras.new('c'); cam.type = 'ORTHO'; cam.ortho_scale = 1; ob = bpy.data.objects.new('c', cam); ob.location = (.5, .5, 4); S.collection.objects.link(ob); S.camera = ob
    n = SIZE * FINE; S.render.resolution_x = S.render.resolution_y = n; S.render.image_settings.file_format = 'OPEN_EXR'; S.render.filepath = str(TMP / 'a.exr'); bpy.ops.render.render(write_still=True)
    im = bpy.data.images.load(S.render.filepath); im.colorspace_settings.name = 'Non-Color'; a = np.array(im.pixels[:], np.float32).reshape(n, n, 4)[::-1, :, 0]; return a.reshape(SIZE, FINE, SIZE, FINE).mean((1, 3))


def even(a, soft=0.0, ends=(.5, 99.5)):
    """Between its lowest and its highest, a little softened: finer than the page can show only flickers."""
    h, w = a.shape
    if soft: a = np.real(np.fft.ifft2(np.fft.fft2(a) * np.exp(-2 * (math.pi * soft) ** 2 * (np.fft.fftfreq(h)[:, None] ** 2 + np.fft.fftfreq(w) ** 2))))
    lo, hi = np.percentile(a, ends); a = np.clip((a - lo) / (hi - lo), 0, 1); print('SEAM', np.abs(a[:, 0] - a[:, -1]).mean().round(3), np.abs(a[0] - a[-1]).mean().round(3), 'INSIDE', np.abs(a[:, 1] - a[:, 0]).mean().round(3), np.abs(a[1] - a[0]).mean().round(3), 'MEAN', a.mean().round(3), 'SPREAD', a.std().round(3)); return a


def floor(S, z):  # what the strands lie on
    n = 96; me = bpy.data.meshes.new('floor'); k = [(i / n * 1.1 - .05, j / n * 1.1 - .05) for i in range(n + 1) for j in range(n + 1)]
    me.from_pydata([(x, y, z(x, y)) for x, y in k], [], [(i * (n + 1) + j, (i + 1) * (n + 1) + j, (i + 1) * (n + 1) + j + 1, i * (n + 1) + j + 1) for i in range(n) for j in range(n)]); S.collection.objects.link(bpy.data.objects.new('floor', me))


def cotton():
    S = fresh(); r = random.Random(8); c = strands(S, 'felt', .0062); tooth = waves(r, 30, 5, 12); cloud = waves(r, 9, 1, 3); ground = lambda x, y: .0040 * tooth(x, y) + .0010 * cloud(x, y)
    def fibre(span, bend, wide, over, n=6):
        x, y, a = r.random(), r.random(), r.uniform(0, TAU); turn = r.gauss(0, bend); pts = []
        for i in range(n):
            pts.append((x, y, ground(x, y) + over)); a += turn / n + r.gauss(0, .2); x += math.cos(a) * span / n; y += math.sin(a) * span / n
        lay(c, pts, [wide * k for k in ([.5] + [1] * (n - 2) + [.4])])
    for _ in range(4200): fibre(r.uniform(.1, .26), 1.5, r.uniform(.6, 1.05), r.random() * .017)
    for _ in range(90): fibre(r.uniform(.2, .45), 1.9, r.uniform(1, 1.35), .0172 + r.random() * .003, 9)  # the ones an eye can follow
    floor(S, lambda x, y: ground(x, y) - .002); return even(height(S, -.03, .06), .3)


def webp(a):
    S = bpy.context.scene; im = bpy.data.images.new('out', SIZE, SIZE, is_data=True); p = np.ones((SIZE, SIZE, 4), np.float32); p[:, :, :3] = a[::-1, :, None]; im.pixels = p.ravel().tolist()
    s = S.render.image_settings; s.file_format = 'WEBP'; s.color_mode = 'RGB'; s.quality = Q; f = TMP / 'out.webp'; im.save_render(str(f), scene=S); raw = f.read_bytes(); print('COTTON', SIZE, 'BYTES', len(raw))
    if len(args) > 1:
        s.file_format = 'PNG'; im.save_render(f'{args[1]}/COTTON.png', scene=S); back = bpy.data.images.load(str(f)); back.save_render(f'{args[1]}/COTTON-webp.png', scene=S)
    return 'data:image/webp;base64,' + base64.b64encode(raw).decode()


if __name__ == '__main__':
    pathlib.Path(args[0]).write_text(f"""// The fibres of the staff badge's paper and the marks in its steel, as heights. Written by scripts/badge/metal_paper.py, which models them in Blender: change them there, not here.\nexport const COTTON = '{webp(cotton())}';\n""")
