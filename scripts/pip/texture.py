# Pip's skin, made in Blender: a small tile of felted wool that repeats without a seam, for stage/kit.js.
# usage: /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/pip/texture.py -- OUT.png [size]
#
# Thousands of curved fibres, seen from above. Red and green say which way the wool faces, blue how light it is.
# img/pip_skin.webp is this at 512, brought down to 256 and saved as WebP with quality 72.
import sys, math, random, pathlib
import bpy
import numpy as np

sys.dont_write_bytecode = True
args = sys.argv[sys.argv.index('--') + 1:]; out = args[0]
size = int(args[1]) if len(args) > 1 else 512
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = 'CYCLES'; scene.cycles.device = 'CPU'; scene.cycles.samples = 16; scene.render.threads_mode = 'FIXED'; scene.render.threads = 4


def wool(count=7000, tones=6):
    """Felted fibres in a tile of 1 by 1, from above: which way each point faces, and how light it is (0..1)."""
    random.seed(5); c = bpy.data.curves.new('wool', 'CURVE'); c.dimensions = '3D'; c.bevel_depth = .0038; c.bevel_resolution = 1; c.resolution_u = 3
    for _ in range(count):
        x, y, z = random.random(), random.random(), random.random() * .05; pts = []; tone = random.randrange(tones)
        # Fibres lie in wisps: near each other they go much the same way, and each a little its own.
        a = math.sin(2 * math.pi * (x + .3 * math.sin(2 * math.pi * y))) * 1.7 + math.cos(2 * math.pi * (2 * y + x)) * 1.5 + random.gauss(0, .75); bend = random.gauss(0, 1.9); span = random.uniform(.09, .24)
        for i in range(5):
            pts.append((x, y, z + math.sin(i / 4 * math.pi) * .016)); a += bend / 4 + random.gauss(0, .16); x += math.cos(a) * span / 4; y += math.sin(a) * span / 4
        for ox in (-1, 0, 1):
            for oy in (-1, 0, 1):
                if not any(-.02 < p[0] + ox < 1.02 and -.02 < p[1] + oy < 1.02 for p in pts): continue
                s = c.splines.new('NURBS'); s.points.add(4); s.order_u = 4; s.use_endpoint_u = True; s.material_index = tone
                for q, (px, py, pz) in zip(s.points, pts): q.co = (px + ox, py + oy, pz, 1)
    scene.collection.objects.link(bpy.data.objects.new('wool', c)); glow = []
    for k in range(tones):
        m = bpy.data.materials.new(f'tone{k}'); m.use_nodes = True; n, l = m.node_tree.nodes, m.node_tree.links; n.clear(); g = n.new('ShaderNodeNewGeometry'); f = n.new('ShaderNodeVectorMath'); f.operation = 'MULTIPLY_ADD'; f.inputs[1].default_value = f.inputs[2].default_value = (.5,) * 3
        l.new(g.outputs['Normal'], f.inputs[0])
        # Lighter and darker strands, and the lower ones in the shade of what lies over them.
        ao = n.new('ShaderNodeAmbientOcclusion'); ao.inputs['Distance'].default_value = .03; ao.samples = 12; t = n.new('ShaderNodeMath'); t.operation = 'MULTIPLY'; t.inputs[1].default_value = .62 + .38 * k / (tones - 1); l.new(ao.outputs['AO'], t.inputs[0])
        e = n.new('ShaderNodeEmission'); l.new(e.outputs[0], n.new('ShaderNodeOutputMaterial').inputs[0]); c.materials.append(m); glow.append((l, e, f.outputs[0], t.outputs[0]))
    cam = bpy.data.cameras.new('c'); cam.type = 'ORTHO'; cam.ortho_scale = 1; o = bpy.data.objects.new('c', cam); o.location = (.5, .5, 2); scene.collection.objects.link(o); scene.camera = o
    scene.render.resolution_x = scene.render.resolution_y = size * 2; scene.view_settings.view_transform = 'Raw'; scene.render.image_settings.file_format = 'OPEN_EXR'; shots = []
    for which in (2, 3):
        for g in glow: g[0].new(g[which], g[1].inputs[0])
        scene.render.filepath = out + '.exr'; bpy.ops.render.render(write_still=True)
        im = bpy.data.images.load(scene.render.filepath); im.colorspace_settings.name = 'Non-Color'; shots.append(np.array(im.pixels[:]).reshape(size * 2, size * 2, 4)[:, :, :3]); bpy.data.images.remove(im)
    pathlib.Path(out + '.exr').unlink(); N = shots[0] * 2 - 1; N[np.abs(N).sum(2) > 2.9] = (0, 0, 1); return N, shots[1][:, :, 0]


N, light = wool()
light = light.reshape(size, 2, size, 2).mean((1, 3)); N = N.reshape(size, 2, size, 2, 3).mean((1, 3)); N /= np.linalg.norm(N, axis=2, keepdims=True)
print('STEEP', 'mean', np.degrees(np.arccos(N[:, :, 2])).mean().round(1), 'max', np.degrees(np.arccos(N[:, :, 2])).max().round(1), 'seam', np.abs(N[:, 0] - N[:, -1]).mean().round(3), 'inside', np.abs(N[:, 1] - N[:, 0]).mean().round(3))
im = bpy.data.images.new('out', size, size, is_data=True); a = np.ones((size, size, 4), np.float32); a[:, :, :3] = N * .5 + .5; a[:, :, 2] = np.clip(light / max(light.max(), 1e-6), 0, 1); print('LIGHT', light.mean().round(3), light.std().round(3)); im.pixels = a.ravel().tolist(); im.filepath_raw = out; im.file_format = 'PNG'; im.save()
