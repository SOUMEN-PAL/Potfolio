# The raised arm of the toy robot in Story, sculpted in Blender. All else of it is turned and swept in the page (stage/scenes/robot.js).
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/robot/sculpt.py -- webApp/src/webMain/resources/stage/scenes/robot-shape.js
#
# Made with scripts/clay.py, like the duck. Units are the stage's: the robot stands on y = 0, faces +z and is 1.8 high.
import sys, importlib.util, pathlib
import numpy as np

sys.dont_write_bytecode = True
spec = importlib.util.spec_from_file_location('clay', pathlib.Path(__file__).resolve().parent.parent / 'clay.py')
clay = importlib.util.module_from_spec(spec); spec.loader.exec_module(clay)
V, cone, melt, carve, block, drum, pack, OUT = (getattr(clay, k) for k in ('V', 'cone', 'melt', 'carve', 'block', 'drum', 'pack', 'OUT'))

SHOULDER = V(.6, .88, 0)            # where an arm turns
HAND = SHOULDER + V(.07, .355, .13)  # the middle of what it holds, a pole of radius .032 along y
def arm(p):  # the raised one: a plain round arm, and at its end a clip that is open at the front
    d = cone(p, SHOULDER, SHOULDER + V(.066, .335, -.004), .117, .106)
    d = melt(d, drum(p, HAND, .094, .075, .05), .06)
    grip = melt(drum(p, HAND + V(0, .1, 0), .034, .2, .002), block(p, HAND + V(0, .1, .1), (.013, .2, .1), .006), .012)
    return carve(d, grip, .028)

if __name__ == '__main__':
    parts = dict(ARM=pack(arm, V(.42, .7, -.2), V(.84, 1.42, .32), .011, 640))
    clay.write(OUT[0], "The robot's raised arm. Written by scripts/robot/sculpt.py, which sculpts it in Blender: change it there, not here.", parts, small=.4)
