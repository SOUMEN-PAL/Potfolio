// The carrot that drops into the pot beside Veggito, and the soil it drops into. Its leaf is sculpted in Blender (carrot-shape.js, by
// scripts/carrot/sculpt.py); the root and the soil are turned here. Soft vinyl and crumbly earth: nothing on them is glossy.
import { THREE, mat, clamp, lerp, smooth } from '../kit.js';
import { mergeGeometries } from '../three/BufferGeometryUtils.js';
import { unpack } from '../clay.js';
import { LEAF } from './carrot-shape.js';

const TAU = Math.PI * 2, bell = (x) => Math.exp(-x * x);
export const vinyl = () => mat.matte('#FFFFFF', { vertexColors: true, roughness: 0.56 }), earth = () => mat.matte('#FFFFFF', { vertexColors: true, roughness: 0.94 });

/** A skin round the y axis: `f(a, v)` gives a place on it for an angle and each of `vs`, `hue(a, v)` how light it is there, from 0 to 1. */
function turned(f, vs, seg, hue, [deep, light]) {
  const P = [], N = [], C = [], I = [], a = new THREE.Vector3(), b = new THREE.Vector3(), c0 = new THREE.Color(deep), c1 = new THREE.Color(light), c = new THREE.Color(), W = seg + 1, last = vs.length - 1;
  for (const v of vs) for (let i = 0; i <= seg; i++) { const t = (i % seg / seg) * TAU; P.push(...f(t, v)); c.lerpColors(c0, c1, clamp(hue(t, v))).toArray(C, C.length); }
  // Which way a corner faces is told by its four neighbours.
  const from = (v, i, j, k, l) => { const p = (j * W + i) * 3, q = (l * W + k) * 3; return v.set(P[p] - P[q], P[p + 1] - P[q + 1], P[p + 2] - P[q + 2]); };
  for (let j = 0; j <= last; j++) for (let i = 0; i <= seg; i++) { from(a, (i + 1) % seg, j, (i + seg - 1) % seg, j); from(b, i, Math.min(last, j + 1), i, Math.max(0, j - 1)); N.push(...a.cross(b).normalize().toArray()); }
  for (let j = 1; j < vs.length; j++) for (let i = 0; i < seg; i++) { const k = (j - 1) * (seg + 1) + i, m = k + seg + 1; I.push(k, k + 1, m, k + 1, m + 1, m); }
  const g = new THREE.BufferGeometry(); for (const [name, l] of [['position', P], ['normal', N], ['color', C]]) g.setAttribute(name, new THREE.Float32BufferAttribute(l, 3)); g.setIndex(I); return g;
}

/** The root, from its tip at y = -0.36 to the dimple in its shoulder, where the leaves grow. */
export function root() {
  // Height, from which side, how far round, how deep: short grooves pressed into the skin, no two alike.
  const cuts = [[0.2, 0.75, 1.0, 0.012], [0.128, -0.55, 0.85, 0.011], [0.05, 0.5, 0.95, 0.011], [-0.02, -0.35, 0.8, 0.008], [0.128, 2.7, 0.9, 0.011], [0.05, 3.7, 0.9, 0.011], [-0.13, 0.4, 0.9, 0.007]];
  const line = new THREE.SplineCurve([[0.001, -0.365], [0.022, -0.352], [0.05, -0.26], [0.087, -0.11], [0.126, 0.05], [0.157, 0.185], [0.164, 0.24], [0.153, 0.29], [0.122, 0.324], [0.08, 0.333], [0.05, 0.318], [0.001, 0.308]].map((p) => new THREE.Vector2(...p))).getPoints(240);
  const cut = (a, y) => { let d = 0; for (const [h, side, wide, deep] of cuts) { if (Math.abs(y - h) > 0.02) continue; const t = Math.atan2(Math.sin(a - side), Math.cos(a - side)) / wide; if (Math.abs(t) < 1) d += deep * (1 - t * t) ** 1.2 * bell((y - h) / 0.0075); } return d; };
  const at = (v) => { const k = clamp(v) * 240, i = Math.min(239, Math.floor(k)); return [lerp(line[i].x, line[i + 1].x, k - i), lerp(line[i].y, line[i + 1].y, k - i)]; }, side = 0.76;
  // Rows lie close where a groove runs, and wide apart elsewhere. All of them wave a little, and the grooves with them.
  const find = (y) => { let a = 0, b = side; for (let n = 0; n < 24; n++) { const m = (a + b) / 2; if (at(m)[1] < y) a = m; else b = m; } return a; }, rows = [0, 0.03, 0.08, 0.16, 0.25, 0.63, 0.67, 0.71, 0.745, 0.78, 0.82, 0.87, 0.93, 1]; for (const h of new Set(cuts.map((c) => c[0]))) for (const o of [-0.018, -0.0075, 0, 0.0075, 0.018]) rows.push(find(h + o));
  return turned((a, v) => { const [r0, y] = at(v), r = r0 * (1 + 0.02 * Math.sin(a * 3 + y * 5)) - (v < side ? cut(a, y) : 0), bow = 0.05 * (0.34 - y) ** 2; return [Math.sin(a) * r + bow, y + 0.006 * Math.sin(a * 2 + 0.7) * smooth(r0 / 0.1), Math.cos(a) * r]; }, rows.sort((a, b) => a - b), 30,
    (a, v) => 1 - (v < side ? cut(a, at(v)[1]) * 62 : 0) - 0.55 * smooth((v - 0.84) / 0.12), ['#DB5F0C', '#FF8A1E']);
}

/** Its leaves, from the crown at y = 0: how far each leans to the side and to the front, how long it is, and how much further it bends. */
export function tuft() {
  const one = unpack(LEAF, ['#1B7A4C', '#36AD74']), n = one.attributes.position.count, P = one.attributes.position.array, N = one.attributes.normal.array, v = new THREE.Vector3(), w = new THREE.Vector3(), q = new THREE.Quaternion(), e = new THREE.Euler();
  const list = [[-0.02, 0.1, 0.475, 0.1, 0.15, 0.15], [0.4, 0.05, 0.415, 0.5, 0.1, -0.3], [-0.42, 0.0, 0.4, -0.5, 0.0, 0.3], [0.2, -0.5, 0.4, 0.3, -0.5, -0.6]].map(([side, front, long, k, bend, turn], i) => {
    const g = one.clone(), p = g.attributes.position.array, m = g.attributes.normal.array, s = i % 2 ? -1 : 1; q.setFromEuler(e.set(front, turn, -side, 'XZY'));
    for (let c = 0; c < n * 3; c += 3) {
      const x = P[c] * s, y = P[c + 1], a = k * y, b = bend * y; v.set((Math.abs(k) > 1e-3 ? (1 - Math.cos(a)) / k : 0) + x * Math.cos(a), (Math.abs(k) > 1e-3 ? Math.sin(a) / k : y) - x * Math.sin(a), P[c + 2] + (bend * y * y) / 2).multiplyScalar(long).applyQuaternion(q).toArray(p, c);
      w.set(N[c] * s, N[c + 1], N[c + 2]); w.set(w.x * Math.cos(a) + w.y * Math.sin(a), w.y * Math.cos(a) - w.x * Math.sin(a), w.z); w.set(w.x, w.y * Math.cos(b) - w.z * Math.sin(b), w.z * Math.cos(b) + w.y * Math.sin(b)).applyQuaternion(q).toArray(m, c);
    }
    if (s < 0) { const f = g.index.array; for (let t = 0; t < f.length; t += 3) [f[t + 1], f[t + 2]] = [f[t + 2], f[t + 1]]; } return g;
  });
  return mergeGeometries(list);
}

const SOIL = ['#2B1710', '#5C3A2A'];
/** A crumb of soil, r in size: a pebble with soft sides. */
export function crumb(r, seed = 0) {
  const g = new THREE.IcosahedronGeometry(1, 1), p = g.attributes.position, c = new THREE.Color(SOIL[0]).lerp(new THREE.Color(SOIL[1]), 0.62), col = []; for (let i = 0; i < p.count; i++) { const [x, y, z] = [p.getX(i), p.getY(i), p.getZ(i)], k = r * (1 + 0.2 * Math.sin(x * 3.1 + seed) * Math.cos(z * 2.7 - seed) + 0.1 * Math.sin(y * 4 + seed * 2)); g.attributes.normal.setXYZ(i, x, y, z); p.setXYZ(i, x * k, y * k * 0.8, z * k); col.push(c.r, c.g, c.b); }
  g.setAttribute('color', new THREE.Float32BufferAttribute(col, 3)); g.deleteAttribute('uv'); return g;
}
/** The soil in a pot of radius 0.3, y as in the pot: lumpy, with a hole for the root and what that pushed up lying round it. A few crumbs went further. */
export function soil() {
  let h = 77; const rnd = () => (h = (h * 16807) % 2147483647) / 2147483647, lumps = Array.from({ length: 13 }, (_, i) => { const a = i * 2.4 + rnd(), r = 0.17 + 0.07 * rnd(); return [Math.sin(a) * r, Math.cos(a) * r, 0.036 + rnd() * 0.022, 0.012 + rnd() * 0.014]; });
  const high = (a, r) => { const x = Math.sin(a) * r, z = Math.cos(a) * r; let y = 0.352 + 0.05 * bell((r - 0.145 - 0.012 * Math.sin(a * 3 + 1)) / 0.05) * (1 + 0.3 * Math.sin(a * 2 + 0.6)) - 0.24 * (1 - smooth((r - 0.03) / 0.085)) ; const near = smooth((r - 0.09) / 0.03); if (near) for (const [u, w, s, t] of lumps) { const d = ((x - u) ** 2 + (z - w) ** 2) / s / s; if (d < 6) y += t * Math.exp(-d) * near; } return lerp(y, 0.338, smooth((r - 0.2) / 0.09)); };
  const bed = turned((a, v) => { const r = 0.292 * (1 - v); return [Math.sin(a) * r, high(a, r), Math.cos(a) * r]; }, [0, 0.08, 0.16, 0.24, 0.32, 0.4, 0.47, 0.54, 0.6, 0.66, 0.74, 0.86, 0.999], 40, (a, v) => (high(a, 0.292 * (1 - v)) - 0.335) / 0.075, SOIL);
  const bits = [[0.7, 0.215, 0.026], [-0.35, 0.235, 0.021], [2.2, 0.2, 0.024], [-1.5, 0.22, 0.028], [3.6, 0.23, 0.022], [0.15, 0.318, 0.017]].map(([a, r, s], i) => crumb(s, i).rotateY(i).translate(Math.sin(a) * r, r > 0.3 ? 0.356 : high(a, r) + s * 0.35, Math.cos(a) * r));
  return mergeGeometries([bed.toNonIndexed(), ...bits]);
}
