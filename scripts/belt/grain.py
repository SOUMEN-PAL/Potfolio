# The fine grain of moulded plastic on the blocks in Frames: a small tile without a seam, baked in Blender.
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/belt/grain.py -- webApp/src/webMain/resources/stage/scenes/belt-grain.js
#
# A sheet with soft pebbles and a little noise between them, as a height: white is up. It lies on a ring in four dimensions, so its edges meet.
import sys, math, base64, pathlib, tempfile
import bpy
import numpy as np

OUT = sys.argv[sys.argv.index('--') + 1]; SIZE, BIG, QUALITY = 96, 384, 58
bpy.ops.wm.read_factory_settings(use_empty=True); S = bpy.context.scene; S.render.engine = 'CYCLES'; S.cycles.samples = 1; S.cycles.device = 'CPU'; S.render.threads_mode = 'FIXED'; S.render.threads = 4
bpy.ops.mesh.primitive_plane_add(size=1); sheet = bpy.context.object
m = bpy.data.materials.new('grain'); sheet.data.materials.append(m); m.use_nodes = True; n, l = m.node_tree.nodes, m.node_tree.links; n.clear()
def node(kind, **values):
    k = n.new('ShaderNode' + kind)
    for a, v in values.items(): setattr(k, a, v)
    return k
def maths(op, a, b=None):
    k = node('Math', operation=op); l.new(a, k.inputs[0])
    if b is None: return k.outputs[0]
    if isinstance(b, (int, float)): k.inputs[1].default_value = b
    else: l.new(b, k.inputs[1])
    return k.outputs[0]
uv = node('SeparateXYZ'); l.new(node('TexCoord').outputs['UV'], uv.inputs[0]); u, v = (maths('MULTIPLY', uv.outputs[i], 2 * math.pi) for i in (0, 1))
ring = node('CombineXYZ'); l.new(maths('COSINE', u), ring.inputs[0]); l.new(maths('SINE', u), ring.inputs[1]); l.new(maths('COSINE', v), ring.inputs[2]); w = maths('SINE', v)
pebbles = node('TexVoronoi', voronoi_dimensions='4D', feature='SMOOTH_F1'); noise = node('TexNoise', noise_dimensions='4D')
for k, scale in ((pebbles, 2.4), (noise, 1.6)): l.new(ring.outputs[0], k.inputs['Vector']); l.new(w, k.inputs['W']); k.inputs['Scale'].default_value = scale
pebbles.inputs['Smoothness'].default_value = .55; noise.inputs['Detail'].default_value = 2
light = node('Emission'); up = maths('ADD', maths('MULTIPLY', pebbles.outputs['Distance'], -1.0), maths('MULTIPLY', noise.outputs[0], .5)); l.new(maths('ADD', up, 1.0), light.inputs[1])
l.new(light.outputs[0], node('OutputMaterial').inputs[0])
big = bpy.data.images.new('big', BIG, BIG, float_buffer=True, is_data=True); t = node('TexImage', image=big); n.active = t
bpy.ops.object.bake(type='EMIT', margin=0)
a = np.array(big.pixels[:], np.float32).reshape(BIG, BIG, 4)[:, :, 0]; k = BIG // SIZE; a = a.reshape(SIZE, k, SIZE, k).mean((1, 3)); lo, hi = np.percentile(a, (1, 99)); a = np.clip((a - lo) / (hi - lo), 0, 1)
print('SPREAD', lo.round(3), hi.round(3), 'SEAM', np.abs(a[:, 0] - a[:, -1]).mean().round(3), 'INSIDE', np.abs(a[:, 1] - a[:, 0]).mean().round(3))
small = bpy.data.images.new('small', SIZE, SIZE, is_data=True); p = np.ones((SIZE, SIZE, 4), np.float32); p[:, :, :3] = a[:, :, None]; small.pixels = p.ravel().tolist()
f = pathlib.Path(tempfile.mkdtemp()) / 'grain.webp'; small.filepath_raw = str(f); S.render.image_settings.file_format = 'WEBP'; S.render.image_settings.color_mode = 'RGB'; S.render.image_settings.quality = QUALITY; S.view_settings.view_transform = 'Raw'
small.save_render(str(f), scene=S); raw = f.read_bytes(); print('BYTES', len(raw))
open(OUT, 'w').write("// The grain of the blocks' plastic, a height. Written by scripts/belt/grain.py, which bakes it in Blender: change it there, not here.\nexport const GRAIN = 'data:image/webp;base64," + base64.b64encode(raw).decode() + "';\n")
if len(sys.argv) > sys.argv.index('--') + 2: small.save_render(sys.argv[-1], scene=S)
