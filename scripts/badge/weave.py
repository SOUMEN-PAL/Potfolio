# The weave of the badge's lanyard, made in Blender: a small tile of plaited webbing that repeats without a seam.
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/badge/weave.py -- webApp/src/webMain/resources/stage/scenes/weave.js
#
# CELLS by CELLS stitches, seen from above. Each is a short yarn of three plies that lies askew and dives under the next one, and
# every other column leans the other way. Red and green say which way the yarn faces, blue how light it is, as for Pip's wool.
# scenes/lanyard.js colours whole stitches, so a pattern looks woven in: it has to know CELLS and LEAN.
import sys, math, random, base64, pathlib, tempfile
import bpy
import numpy as np

sys.dont_write_bytecode = True
args = sys.argv[sys.argv.index('--') + 1:]; CELLS, SIZE, FINE, LEAN, QUALITY = 8, 144, 4, .38, 56
bpy.ops.wm.read_factory_settings(use_empty=True); S = bpy.context.scene
S.render.engine = 'CYCLES'; S.cycles.device = 'CPU'; S.cycles.samples = 16; S.render.threads_mode = 'FIXED'; S.render.threads = 6; random.seed(3); TONES = 5
c = bpy.data.curves.new('yarn', 'CURVE'); c.dimensions = '3D'; c.bevel_depth = .15; c.bevel_resolution = 4; c.resolution_u = 6
own = {(i, j): (random.gauss(0, .05), random.gauss(0, .035), random.randrange(TONES)) for i in range(CELLS) for j in range(CELLS)}  # no stitch is quite like the next
for i in range(-1, CELLS + 1):
    for j in range(-2, CELLS + 2):
        turn, off, tone = own[i % CELLS, j % CELLS]; lean = (LEAN if i % 2 else -LEAN) + turn
        for ply in (-1, 0, 1):
            s = c.splines.new('NURBS'); s.points.add(6); s.order_u = 4; s.use_endpoint_u = True; s.material_index = tone
            for k, q in enumerate(s.points):
                t = k / 3 - 1; w = t * 1.05; twist = ply * 2.1 + t * (1.5 if i % 2 else -1.5)  # the plies wind round each other
                side = math.sin(twist) * .235 * (1 - .35 * t * t); up = math.cos(twist) * .1 + .26 * (1 - t * t) - .3 * t
                q.co = (i + .5 + lean * w + side * 1.06, j + .5 + off + w * .92 - side * lean, up, 1); q.radius = 1.06 - .35 * t * t
S.collection.objects.link(bpy.data.objects.new('yarn', c)); bpy.ops.mesh.primitive_plane_add(size=CELLS * 3, location=(CELLS / 2, CELLS / 2, -.12)); floor = bpy.context.object; glow = []
for k in range(TONES):
    m = bpy.data.materials.new(f'tone{k}'); m.use_nodes = True; n, l = m.node_tree.nodes, m.node_tree.links; n.clear(); g = n.new('ShaderNodeNewGeometry'); f = n.new('ShaderNodeVectorMath'); f.operation = 'MULTIPLY_ADD'; f.inputs[1].default_value = f.inputs[2].default_value = (.5,) * 3
    l.new(g.outputs['Normal'], f.inputs[0]); ao = n.new('ShaderNodeAmbientOcclusion'); ao.inputs['Distance'].default_value = .7; ao.samples = 16; t = n.new('ShaderNodeMath'); t.operation = 'MULTIPLY'; t.inputs[1].default_value = .86 + .14 * k / (TONES - 1); l.new(ao.outputs['AO'], t.inputs[0])
    e = n.new('ShaderNodeEmission'); l.new(e.outputs[0], n.new('ShaderNodeOutputMaterial').inputs[0]); c.materials.append(m); glow.append((l, e, f.outputs[0], t.outputs[0]))
floor.data.materials.append(c.materials[0]); cam = bpy.data.cameras.new('c'); cam.type = 'ORTHO'; cam.ortho_scale = CELLS; o = bpy.data.objects.new('c', cam); o.location = (CELLS / 2, CELLS / 2, 9); S.collection.objects.link(o); S.camera = o
S.render.resolution_x = S.render.resolution_y = SIZE * FINE; S.view_settings.view_transform = 'Raw'; tmp = pathlib.Path(tempfile.mkdtemp()); shots = []
for which in (2, 3):
    for g in glow: g[0].new(g[which], g[1].inputs[0])
    S.render.image_settings.file_format = 'OPEN_EXR'; S.render.filepath = str(tmp / 'a.exr'); bpy.ops.render.render(write_still=True)
    im = bpy.data.images.load(S.render.filepath); im.colorspace_settings.name = 'Non-Color'; shots.append(np.array(im.pixels[:]).reshape(SIZE * FINE, SIZE * FINE, 4)[:, :, :3]); bpy.data.images.remove(im)
N = shots[0] * 2 - 1; N[np.abs(N).sum(2) > 2.9] = (0, 0, 1); small = lambda a: a.reshape(SIZE, FINE, SIZE, FINE, -1).mean((1, 3)); N = small(N); N /= np.linalg.norm(N, axis=2, keepdims=True); light = small(shots[1][:, :, :1])[:, :, 0]
lo, hi = np.percentile(light, (1, 99)); light = np.clip((light - lo) / (hi - lo), 0, 1)
print('STEEP', np.degrees(np.arccos(np.clip(N[:, :, 2], -1, 1))).mean().round(1), 'LIGHT', light.mean().round(3), 'SEAM', np.abs(N[:, 0] - N[:, -1]).mean().round(3), np.abs(N[0] - N[-1]).mean().round(3), 'INSIDE', np.abs(N[:, 1] - N[:, 0]).mean().round(3))
a = np.ones((SIZE, SIZE, 4), np.float32); a[:, :, :3] = N * .5 + .5; a[:, :, 2] = light; im = bpy.data.images.new('out', SIZE, SIZE, is_data=True); im.pixels = a.ravel().tolist()
s = S.render.image_settings; s.file_format = 'WEBP'; s.color_mode = 'RGB'; s.quality = QUALITY; f = tmp / 'weave.webp'; im.save_render(str(f), scene=S); raw = f.read_bytes(); print('BYTES', len(raw))
open(args[0], 'w').write("// The weave of the badge's lanyard. Written by scripts/badge/weave.py, which makes it in Blender: change it there, not here.\nexport const WEAVE = 'data:image/webp;base64," + base64.b64encode(raw).decode() + "';\n")
if len(args) > 1: s.file_format = 'PNG'; im.save_render(args[1], scene=S)
