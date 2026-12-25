# One leaf of the carrot that drops into the pot beside Veggito, sculpted in Blender.
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/carrot/sculpt.py -- webApp/src/webMain/resources/stage/scenes/carrot-shape.js
#
# Made with scripts/clay.py. A thick stem and a flat blade with a few round fingers, as if cut from soft vinyl: a carrot's feather, for a toy. It
# stands on y = 0, is 1 high and flat to the front. The page bends and turns copies of it into a tuft (carrot.js), and turns the root itself.
import sys, importlib.util, pathlib
import numpy as np

sys.dont_write_bytecode = True
spec = importlib.util.spec_from_file_location('clay', pathlib.Path(__file__).resolve().parent.parent / 'clay.py')
clay = importlib.util.module_from_spec(spec); spec.loader.exec_module(clay)
V, cone, egg, melt, carve, OUT = (getattr(clay, k) for k in ('V', 'cone', 'egg', 'melt', 'carve', 'OUT'))

def leaf(p):
    d = cone(p, V(0, .05, 0), V(0, .6, 0), .066, .06)                                                        # the stem
    d = melt(d, egg(p, V(0, .66, 0), (.135, .27, .078)), .06)                                                # the blade
    for x, y, r in ((-.235, .55, .078), (.245, .61, .08), (-.195, .775, .078), (.19, .825, .076), (.0, .91, .088)): d = melt(d, cone(p, V(x * .15, y - .17, 0), V(x, y, .01), .07, r), .055)  # its round fingers, not quite opposite each other
    d = carve(d, cone(p, V(0, .36, .108), V(0, .84, .102), .032, .02), .05)                                   # a midrib, pressed in
    return np.maximum(d, .0 - p[:, 1])

if __name__ == '__main__':
    clay.write(OUT[0], "A leaf of the carrot's. Written by scripts/carrot/sculpt.py, which sculpts it in Blender: change it there, not here.", dict(LEAF=clay.pack(leaf, V(-.36, -.04, -.16), V(.36, 1.08, .16), .012, 640)), small=.6, step=1 / 256, floor=False)
