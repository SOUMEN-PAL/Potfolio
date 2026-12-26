# The skins of the badge's plastics and rubbers, made in Blender: five small sheets that repeat without a seam, under each other in one picture.
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/badge/skins.py -- webApp/src/webMain/resources/stage/scenes/skins-map.js [a folder for pictures]
#
# Each sheet is built from things, seen from straight above, and what is kept is how high every point lies (white is up):
#   shell   what sparks leave in a steel mould: round pits, big and small, side by side. The plastic is their cast, so they stand out as small pebbles
#   linen   the cloth that was pressed into the plaque: even threads that go over and under
#   nap     the letters' soft touch: short fibres, all lying down, a little more this way here and that way there
#   powder  the dry bloom on rubber: grains strewn over a skin that is not quite flat
#   pores   unglazed clay: the bubbles that broke open as it dried
# scenes/skins.js lays them over the parts.
import sys, math, random, base64, pathlib, tempfile
import bpy
import numpy as np

sys.dont_write_bytecode = True
args = sys.argv[sys.argv.index('--') + 1:]; QUALITY = 40; FINE = 4; TMP = pathlib.Path(tempfile.mkdtemp())


def scene():
    bpy.ops.wm.read_factory_settings(use_empty=True); S = bpy.context.scene
    S.render.engine = 'CYCLES'; S.cycles.device = 'CPU'; S.cycles.samples = 8; S.cycles.use_denoising = False; S.render.threads_mode = 'FIXED'; S.render.threads = 6; return S
def high(S, things, size):
    """How high everything lies, from above: a tile of 1 by 1, `size` points wide."""
    m = bpy.data.materials.new('height'); m.use_nodes = True; t = m.node_tree; t.nodes.clear(); g, xyz, e, o = (t.nodes.new('ShaderNode' + q) for q in ('NewGeometry', 'SeparateXYZ', 'Emission', 'OutputMaterial'))
    up = t.nodes.new('ShaderNodeMath'); up.inputs[1].default_value = 1  # light can't be negative
    for a, b in ((g.outputs['Position'], xyz.inputs[0]), (xyz.outputs['Z'], up.inputs[0]), (up.outputs[0], e.inputs[0]), (e.outputs[0], o.inputs[0])): t.links.new(a, b)
    things.materials.append(m); S.collection.objects.link(bpy.data.objects.new('things', things)); bpy.ops.mesh.primitive_plane_add(size=4, location=(.5, .5, 0)); bpy.context.object.data.materials.append(m)
    cam = bpy.data.cameras.new('c'); cam.type = 'ORTHO'; cam.ortho_scale = 1; c = bpy.data.objects.new('c', cam); c.location = (.5, .5, 3); S.collection.objects.link(c); S.camera = c
    big = size * FINE; S.render.resolution_x = S.render.resolution_y = big; S.view_settings.view_transform = 'Raw'; S.render.image_settings.file_format = 'OPEN_EXR'; S.render.image_settings.color_depth = '32'; S.render.filepath = str(TMP / 'a.exr'); bpy.ops.render.render(write_still=True)
    im = bpy.data.images.load(S.render.filepath); im.colorspace_settings.name = 'Non-Color'; a = np.array(im.pixels[:], np.float32).reshape(big, big, 4)[:, :, 0] - 1; bpy.data.images.remove(im); return a.reshape(size, FINE, size, FINE).mean((1, 3))
def spread(n, seed, rounds=240):
    """n places on the tile that keep away from each other, over its edges too."""
    p = np.random.default_rng(seed).random((n, 2)); d = n ** -.5
    for _ in range(rounds):
        w = p[:, None] - p[None]; w -= np.round(w); l = np.linalg.norm(w, axis=2) + 1e-9; push = np.clip(1.12 * d - l, 0, None) / l; np.fill_diagonal(push, 0); p = (p + .2 * (w * push[..., None]).sum(1)) % 1
    return p
def caps(places, wide, tall, z=0):
    """Round caps: `wide` is how far each reaches on the floor, `tall` how high. Each is the top of a ball that sticks in the floor."""
    p = np.concatenate([places + (x, y) for x in (-1, 0, 1) for y in (-1, 0, 1)]); wide, tall, z = (np.tile(np.broadcast_to(v, len(places)), 9) for v in (wide, tall, z)); near = np.all((p > -.3) & (p < 1.3), 1); p, wide, tall, z = p[near], wide[near], tall[near], z[near]; R = (wide ** 2 + tall ** 2) / (2 * tall)
    c = bpy.data.pointclouds.new('caps'); c.resize(len(p)); c.attributes['position'].data.foreach_set('vector', np.column_stack([p, z + tall - R]).astype(np.float32).ravel()); c.attributes.new('radius', 'FLOAT', 'POINT').data.foreach_set('value', R.astype(np.float32)); return c
def soft(a, s, across=None):  # blurred over the edges, s points wide
    f = np.fft.fftfreq(a.shape[0]); return np.real(np.fft.ifft2(np.fft.fft2(a) * np.exp(-2 * np.pi ** 2 * ((s * f[:, None]) ** 2 + ((across or s) * f) ** 2))))
def even(a, low=.5, wide=16, deep=None):  # nothing broad stays in it, or one would see the tile come round again
    a = a - soft(a, wide); lo, hi = np.percentile(a, (deep or low, 100 - low)); return np.clip((a - lo) / (hi - lo), 0, 1)


def shell(size=128):
    r = np.random.default_rng(2); n = 440; d = n ** -.5; a = high(scene(), caps(spread(n, 1), d * r.uniform(.86, 1.2, n), d * r.uniform(.3, .46, n)), size)
    n = 2600; d = n ** -.5; b = high(scene(), caps(np.random.default_rng(5).random((n, 2)), d * r.uniform(.5, 1.1, n), d * r.uniform(.2, .5, n)), size)
    return even(soft(a / a.std() + .42 * b / b.std(), .4), wide=5, deep=4)
def linen(size=128, threads=20):
    S = scene(); rnd = random.Random(4); c = bpy.data.curves.new('threads', 'CURVE'); c.dimensions = '3D'; c.bevel_depth = 1; c.bevel_resolution = 5; c.resolution_u = 4; p = 1 / threads; steps = threads * 3
    for weft in (0, 1):
        for i in range(-1, threads + 1):
            rnd.seed(weft * 100 + i % threads); wander, slub = ([(rnd.gauss(0, 1), rnd.uniform(0, 6.3), k) for k in ks] for ks in ((1, 2, 3), (1, 2, 3, 4))); fat = rnd.uniform(.92, 1.08)
            wave = lambda w, t: sum(a * math.sin(2 * math.pi * k * t + f) for a, f, k in w) / 2
            s = c.splines.new('NURBS'); s.order_u = 4; s.points.add(steps + 12)
            for j, q in enumerate(s.points):  # those that go across are thick, those that go up are thin and tight
                t = (j - 6) / steps; over = math.tanh(1.7 * math.cos(math.pi * (t * threads + i + weft))) * (1 if weft else -1) * p * (.17 if weft else .23); side = (i + .5) * p + wave(wander, t) * p * .06
                q.radius = p * (.43 * fat * (1 + .12 * wave(slub, t)) if weft else .31 * fat); along = t + .5 * p; q.co = (along, side, over, 1) if weft else (side, along, over, 1)
    return even(soft(high(S, c, size), .5, 1.7), wide=10, deep=2)  # softer across: from afar one sees rows of bricks, not the holes between them
def nap(size=128, count=3400):
    S = scene(); rnd = random.Random(6); c = bpy.data.curves.new('nap', 'CURVE'); c.dimensions = '3D'; c.bevel_depth = .009; c.bevel_resolution = 2; c.resolution_u = 3
    for _ in range(count):
        x, y, z = rnd.random(), rnd.random(), rnd.random() * .03; a = math.sin(2 * math.pi * x) * .9 + math.cos(2 * math.pi * y) * .9 + rnd.gauss(0, .5); pts = [(x + math.cos(a) * .028 * k, y + math.sin(a) * .028 * k, z + .03 * (1 - k / 3) ** 2) for k in range(4)]
        for ox in (-1, 0, 1):
            for oy in (-1, 0, 1):
                if not any(-.03 < q[0] + ox < 1.03 and -.03 < q[1] + oy < 1.03 for q in pts): continue
                s = c.splines.new('NURBS'); s.points.add(3); s.order_u = 4; s.use_endpoint_u = True
                for k, (q, (px, py, pz)) in enumerate(zip(s.points, pts)): q.co = (px + ox, py + oy, pz, 1); q.radius = 1.1 - .2 * k
    return even(soft(high(S, c, size), .8), wide=7, deep=2)
def powder(size=128):
    r = np.random.default_rng(7); n = 2600; d = n ** -.5; a = high(scene(), caps(r.random((n, 2)), d * r.uniform(.35, 1.0, n), d * r.uniform(.3, .8, n)), size); m = 60; b = high(scene(), caps(spread(m, 8), m ** -.5 * r.uniform(.7, 1.2, m), m ** -.5 * .2), size)
    return even(soft(a / a.std() + .5 * soft(b, 2) / b.std(), .5), wide=14)
def pores(size=128):
    r = np.random.default_rng(9); n = 300; wide = .006 + .013 * r.random(n) ** 3; a = high(scene(), caps(spread(n, 10), wide, wide * .9), size); n = 2600; d = n ** -.5; b = high(scene(), caps(r.random((n, 2)), d * r.uniform(.4, .9, n), d * r.uniform(.2, .5, n)), size)
    a = -np.minimum(a / a.std(), 6) + .22 * b / b.std(); lo, hi = np.percentile(a, (.3, 99.9)); return np.clip((a - lo) / (hi - lo), 0, 1)


def save(a, f, kind, quality=100):  # (h, w), 0..1, the first row at the top
    S = bpy.context.scene; h, w = a.shape; im = bpy.data.images.new('out', w, h, is_data=True); p = np.ones((h, w, 4), np.float32); p[:, :, :3] = np.clip(a[::-1], 0, 1)[..., None]; im.pixels = p.ravel().tolist()
    s = S.render.image_settings; s.file_format = kind; s.color_depth = '8'; s.color_mode = 'RGB'; s.quality = quality; S.view_settings.view_transform = 'Raw'; im.save_render(str(f), scene=S); return pathlib.Path(f).read_bytes()


if __name__ == '__main__':
    P = {f.__name__: f() for f in (shell, linen, nap, powder, pores)}; P = {k: np.clip(a - a.mean() + .5, 0, 1) for k, a in P.items()}  # half is the middle on each, so none of them changes the colour of the whole
    for k, a in P.items(): print(f'{k:7} SPREAD {a.std():.3f} SEAM {np.abs(a[:, 0] - a[:, -1]).mean():.3f} {np.abs(a[0] - a[-1]).mean():.3f} INSIDE {np.abs(a[:, 1] - a[:, 0]).mean():.3f}')
    sheet = np.concatenate(list(P.values())); raw = save(sheet, TMP / 'skins.webp', 'WEBP', QUALITY); print('BYTES', len(raw))
    open(args[0], 'w').write("// The skins of the badge's plastics and rubbers, as heights. Written by scripts/badge/skins.py, which models them in Blender: change them there, not here.\n// 128 x 640: shell, linen, nap, powder and pores, from the top.\nexport const SKINS = 'data:image/webp;base64," + base64.b64encode(raw).decode() + "';\n")
    if len(args) > 1:
        out = pathlib.Path(args[1]); (out / 'skins.webp').write_bytes(raw)
        for k, a in P.items(): save(np.tile(a, (2, 2)), out / f'{k}.png', 'PNG')
        save(sheet, out / 'skins.png', 'PNG')
