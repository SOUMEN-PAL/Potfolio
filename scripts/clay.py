# What the sculpted things share: soft shapes to model with, and the packing that stage/clay.js undoes. Runs inside Blender.
#
# A thing is a distance field: a function from points (n, 3) to distances, below 0 inside. `pack` gives it one closed skin with few
# triangles, `write` puts its parts into a *-shape.js file. The first tools were made for the cat and are still kept there.
import sys, json, gzip, importlib.util, pathlib
import numpy as np

sys.dont_write_bytecode = True
_spec = importlib.util.spec_from_file_location('cat_sculpt', pathlib.Path(__file__).resolve().parent / 'cat' / 'sculpt.py')
_cat = importlib.util.module_from_spec(_spec); _spec.loader.exec_module(_cat)
V, lerp, unit, smooth, rot, cone, egg, melt, carve, skin_of, grad, neighbours, settle, untangle, shade, order, b64, steps, faces = (getattr(_cat, k) for k in (
    'V', 'lerp', 'unit', 'smooth', 'rot', 'cone', 'egg', 'melt', 'carve', 'skin_of', 'grad', 'neighbours', 'settle', 'untangle', 'shade', 'order', 'b64', 'steps', 'faces'))
OUT = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []

# ---------------------------------------------------------------- shapes. melt(a, b, k) joins two with a soft seam, carve(a, b, k) takes b out of a
mirror = lambda p: np.stack([np.abs(p[:, 0]), p[:, 1], p[:, 2]], 1)  # model the right half, get both
def both(a, b, k=0.0): return -melt(-a, -b, k) if k else np.maximum(a, b)  # what lies in both
def block(p, c, half, r=.05, R=None):  # a box with round edges; half sizes
    q = p - c; q = q if R is None else q @ R; d = np.abs(q) - (np.asarray(half, float) - r); return np.linalg.norm(np.maximum(d, 0), axis=1) + np.minimum(d.max(1), 0) - r
def drum(p, c, radius, half, r=.03, axis=1):  # a cylinder with round edges, along an axis
    q = p - c; o = [i for i in range(3) if i != axis]; d = np.stack([np.hypot(q[:, o[0]], q[:, o[1]]) - radius + r, np.abs(q[:, axis]) - half + r], 1); return np.linalg.norm(np.maximum(d, 0), axis=1) + np.minimum(d.max(1), 0) - r
def ring(p, c, radius, r, axis=1):  # a torus
    q = p - c; o = [i for i in range(3) if i != axis]; return np.hypot(np.hypot(q[:, o[0]], q[:, o[1]]) - radius, q[:, axis]) - r
def curl(path, r, n=9):  # a smooth way through points, with a radius at each
    t = np.linspace(0, len(path) - 1, n); P = np.array(path, float); R = np.array(r, float); out = []
    for u in t:
        k = min(int(u), len(P) - 2); f = u - k; a, b, c, d = (P[min(max(k + o, 0), len(P) - 1)] for o in (-1, 0, 1, 2)); out.append(.5 * (2 * b + (c - a) * f + (2 * a - 5 * b + 4 * c - d) * f * f + (3 * b - a - 3 * c + d) * f ** 3))
    return np.array(out), np.interp(t, range(len(R)), R)
def string(p, path, r, n=9, flat=V(1, 1, 1)):  # a tapering string along it
    P, R = curl(path, r, n); return np.min([cone(p * flat, a * flat, b * flat, ra, rb) for a, b, ra, rb in zip(P, P[1:], R, R[1:])], 0)

# ---------------------------------------------------------------- packing: as for the cat, and with every corner the way it faces
TURNS = 255
def octa(n):  # a direction as two numbers: the unit ball unfolded onto a square
    n = n / np.abs(n).sum(1, keepdims=True); a = n[:, :2]; back = (1 - np.abs(a[:, ::-1])) * np.where(a < 0, -1, 1); return np.round(np.where(n[:, 2:] < 0, back, a) * TURNS).astype(int)
def pack(field, lo, hi, voxel, tris):  # its skin: corners, the way each faces, triangles
    v, f = skin_of(field, lo, hi, voxel, tris); e = neighbours(len(v), f); v, _ = settle(field, v, e, 16, .2); v, n = untangle(field, v, f, e, 30); f, o = order(f, len(v)); return v[o], n[o], f
def write(path, head, parts, small, step=1 / 512, rays=72, floor=True):
    """parts: name -> pack(…). `small` brings the thing to the cat's size (0.7 high), for which `shade` was made. How dark a fold is counts all parts."""
    with open(path, 'w') as fh:
        fh.write(f'// {head}\n')
        for k, (v, n, f) in parts.items():
            assert len(v) < 65536
            dark = shade(v * small, n, f, [(b * small, c) for q, (b, _, c) in parts.items() if q != k], rays=rays, floor=floor)
            d = dict(corners=len(v), faces=faces(f), at=steps(np.round(v / step).astype(int)), way=steps(octa(n)), dark=b64(np.round(np.clip(dark, 0, 1) * 63) * 4))
            if step != 1 / 512: d['step'] = step
            fh.write(f'export const {k} = {json.dumps(d)};\n'); print(k, len(v), len(f), 'box', v.min(0).round(2), v.max(0).round(2), 'dark', dark.min().round(2), dark.mean().round(2))
    raw = open(path, 'rb').read(); print('BYTES', len(raw), 'GZ', len(gzip.compress(raw, 9)))
