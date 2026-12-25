# The clouds round the lighthouse, sculpted in Blender: eight round puffs, pressed together until the cuts between them are soft.
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/cloud/sculpt.py -- webApp/src/webMain/resources/stage/scenes/cloud-shape.js
#
# Made with scripts/clay.py. Units are the lighthouse scene's; its middle is at 0.
import sys, importlib.util, pathlib
import numpy as np

sys.dont_write_bytecode = True
spec = importlib.util.spec_from_file_location('clay', pathlib.Path(__file__).resolve().parent.parent / 'clay.py')
clay = importlib.util.module_from_spec(spec); spec.loader.exec_module(clay)
V, egg, melt, pack, OUT = (getattr(clay, k) for k in ('V', 'egg', 'melt', 'pack', 'OUT'))

PUFFS = ((.14, .26, .16, .54), (-.38, .12, .14, .45), (.62, .02, .13, .42), (-.78, -.12, .09, .3), (.98, -.16, .08, .26), (.1, -.13, .2, .4), (-.41, -.18, .2, .3), (.59, -.21, .2, .3))  # x, y, z, radius: they are the character, so they stay round and apart
SOFT = .06  # how wide the seams between them are

def cloud(p):
    d = None
    for x, y, z, r in PUFFS:
        q = egg(p, V(x, y, z), (r, r, r)); d = q if d is None else melt(d, q, SOFT)
    return d

def valleys(v, n, *_, **__):  # how open it is before every corner: soft things have no dark folds, so this looks further out than `shade`
    return np.clip(1 - 1.5 * np.maximum(0, .92 - cloud(v + n * .12) / .12), 0, 1)

if __name__ == '__main__':
    clay.shade = valleys
    clay.write(OUT[0], "The cloud's shape. Written by scripts/cloud/sculpt.py, which sculpts it in Blender: change it there, not here.", dict(CLOUD=pack(cloud, V(-1.25, -.7, -.5), V(1.4, .95, .85), .03, 1500)), small=1, floor=False)
    with open(OUT[0], 'a') as f: f.write(f'/** The puffs it was made of, x, y, z and radius, and how wide the seams between them are: cloud.js settles its corners on them. */\nexport const PUFFS = {[list(q) for q in PUFFS]}, SOFT = {SOFT};\n')
