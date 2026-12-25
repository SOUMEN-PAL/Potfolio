# The rubber duck in Writing, which also lies in Contact's box, sculpted in Blender.
#
#   /Applications/Blender.app/Contents/MacOS/Blender --background --factory-startup --python scripts/duck/sculpt.py -- webApp/src/webMain/resources/stage/scenes/duck-shape.js
#
# Made with scripts/clay.py, like the cat: a distance field of soft shapes that melt into each other gets
# one closed skin. The body with its head is one skin, which the page bends at the neck. The bill is two: the lower half opens.
# Units are the stage's: it stands on y = 0, faces +z and is 4.5 high.
import sys, importlib.util, pathlib
import numpy as np

sys.dont_write_bytecode = True
spec = importlib.util.spec_from_file_location('clay', pathlib.Path(__file__).resolve().parent.parent / 'clay.py')
clay = importlib.util.module_from_spec(spec); spec.loader.exec_module(clay)
V, smooth, cone, egg, melt, carve, mirror, string, pack, OUT = (getattr(clay, k) for k in ('V', 'smooth', 'cone', 'egg', 'melt', 'carve', 'mirror', 'string', 'pack', 'OUT'))
TRIS = (4800, 2100, 1500)

# ---------------------------------------------------------------- the body and the head
EYE = V(.55, 3.4, 1.5)
def pillow(q, at, r, turn, high, tip=0):  # how high an oval cushion on the side of the duck is, seen from there: at and r are (z, y). Its rear end stands off by `tip`
    z, y = q[:, 2] - at[0], q[:, 1] - at[1]; c, s = np.cos(turn), np.sin(turn); z, y = z * c + y * s, y * c - z * s
    k = np.hypot(z / r[0], y / r[1]); return (high + tip * smooth(-z / r[0], -.2, 1)) * (1 - np.minimum(k, 1.6) ** 3)
def wing(q, d):  # pressed out of the side, as on a real one: a shoulder, and three feathers that lie under each other
    w = pillow(q, (.1, 1.36), (.86, .6), -.16, .25)
    for at, r, turn, high, tip in (((-.6, 1.72), (.86, .29), -.4, .2, .3), ((-.56, 1.38), (.78, .27), -.25, .17, .24), ((-.42, 1.07), (.66, .25), -.1, .13, .17)):
        w = -melt(-w, -pillow(q, at, r, turn, high, tip), .03)
    return d - w * smooth(q[:, 0], .35, .8)
def body(p):
    q = mirror(p)
    d = egg(q, V(0, 1.1, -.12), (1.36, 1.1, 1.66)); d = melt(d, egg(q, V(0, 1.3, .6), (1.13, 1.06, 1.06)), .5)
    d = melt(d, string(q, [(0, 1.3, -.95), (0, 1.75, -1.62), (0, 2.25, -2.0), (0, 2.72, -2.08)], (.92, .64, .36, .13), 9, V(.74, 1, 1)), .55)  # the tail turns up
    d = melt(d, cone(q, V(0, 1.7, .52), V(0, 2.4, .58), .8, .74), .34)
    d = melt(d, wing(q, d), .05)
    h = egg(q, V(0, 3.12, .58), (1.14, 1.05, 1.1)); h = melt(h, egg(q, V(.54, 2.78, .98), (.52, .46, .53)), .4)      # full cheeks
    h = melt(h, egg(q, V(0, 2.9, 1.4), (.62, .32, .34)), .24); h = melt(h, egg(q, V(.66, 2.86, 1.2), (.24, .22, .25)), .22)                                                           # out of which the bill grows
    d = melt(d, h, .2)
    t = string(p, [(0, 3.9, .66), (0, 4.18, .6), (.02, 4.42, .4), (.04, 4.51, .12), (.05, 4.41, -.1), (.05, 4.26, -.1)], (.26, .21, .175, .145, .115, .085), 18)          # a curl
    t = melt(t, string(p, [(-.04, 3.95, .95), (-.09, 4.16, 1.0), (-.15, 4.33, .92), (-.17, 4.36, .78)], (.17, .14, .11, .08), 11), .04); d = melt(d, t, .16)           # and a smaller one before it
    d = carve(d, egg(q, EYE + V(.07, .02, .24), (.34, .4, .24), ry=.42), .26)                                            # the eyes lie in the face a little
    f = .05 - p[:, 1]; return -melt(-d, -f, .34)                                                                         # it stands flat, with a soft edge

# ---------------------------------------------------------------- the bill
def outline(q, wide, tip):  # from above: broad at the face, a little waist, a broad round tip
    a = lambda c, r: (lambda k0, k1: k0 * (k0 - 1) / np.maximum(k1, 1e-6))(np.hypot(q[:, 0] / r[0], (q[:, 2] - c) / r[1]), np.hypot(q[:, 0] / r[0] ** 2, (q[:, 2] - c) / r[1] ** 2))
    return melt(a(1.3, (.49 * wide, .62)), a(tip - .5, (.63 * wide, .5)), .4)
def middle(q):  # the line between the two halves: it falls from the face and turns up at the tip, and its corners smile
    x, z = q[:, 0], q[:, 2]; return 2.76 - .05 * smooth(z, 1.5, 2.05) + .3 * np.maximum(0, z - 1.98) ** 2 + .02 * x * x + .5 * x * x * smooth(-z, -1.95, -1.5)
def top(q):  # how high the upper half lies over that line: a ridge that comes down from the face and flattens out
    x, z = q[:, 0], q[:, 2]; return .1 - .05 * smooth(x, .3, .52) * smooth(-z, -1.95, -1.6) + (1 - smooth(x, .02, .58)) * (.05 + .34 * smooth(-z, -2.34, -1.4) ** 1.3)
NOSE = np.array([[.15, 0, 1.86]]); NOSE[0, 1] = (middle(NOSE) + top(NOSE))[0] + .008
def upper(p):
    q = mirror(p); y = q[:, 1] - middle(q); d = -melt(-outline(q, 1.0, 2.54), top(q) - y, .17); d = -melt(-d, y, .09)
    return carve(d, egg(q, NOSE[0], (.024, .04, .058), rx=.55, ry=.3), .035)
def lower(p):
    q = mirror(p); x, z = q[:, 0], q[:, 2]; o = outline(q, .79, 2.3); y = q[:, 1] - middle(q) + .012
    thick = .1 + .09 * (1 - smooth(x, 0, .5)) * smooth(-z, -2.3, -1.6)
    d = -melt(-o, thick + y, .15); return -melt(-d, -y - .06 * (1 - smooth(x, .1, .4)) * smooth(-z, -2.22, -1.9), .09)  # hollow inside, for the tongue it doesn't have
JAW = V(0, 2.72, 1.2)  # where the lower half turns

if __name__ == '__main__':
    parts = dict(BODY=pack(body, V(-1.95, -.1, -2.6), V(1.95, 4.75, 2.1), .05, TRIS[0]), UPPER=pack(upper, V(-.85, 2.4, .75), V(.85, 3.5, 2.7), .022, TRIS[1]), LOWER=pack(lower, V(-.8, 2.2, .75), V(.8, 3.2, 2.55), .022, TRIS[2]))
    clay.write(OUT[0], "The rubber duck's shape. Written by scripts/duck/sculpt.py, which sculpts it in Blender: change it there, not here.", parts, small=.15)
