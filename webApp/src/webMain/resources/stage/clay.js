// Things sculpted in Blender. scripts/clay.py packs them into a *-shape.js file; here they are unpacked into geometry with a
// colour per corner, so their material needs `vertexColors: true` (and stays out of `bake`, which drops colours).
import { THREE, clamp, smooth, whole, bytes } from './kit.js';

/** Unpacks one part. Its colours go from the first to the second by how much light gets into its folds. `tint(colour, x, y, z)` may change that colour, place by place. */
export function unpack({ corners: n, faces, at, way, dark, step = 1 / 512 }, [deep, light], tint = null) {
  const g = new THREE.BufferGeometry(), f = whole(faces), index = new Uint16Array(f.length), P = new Float32Array(n * 3), N = new Float32Array(n * 3), C = new Float32Array(n * 3); let top = 0;
  f.forEach((d, i) => { index[i] = top - d; if (index[i] >= top) top = index[i] + 1; });
  const steps = whole(at); for (let c = 0; c < 3; c++) for (let i = 0, v = 0; i < n; i++) { v += steps[c * n + i]; P[i * 3 + c] = v * step; }
  // The way a corner faces is told as a point on a square, onto which the unit ball was unfolded.
  const turns = whole(way), v = new THREE.Vector3(); for (let i = 0, a = 0, b = 0; i < n; i++) { a += turns[i]; b += turns[n + i]; let x = a / 255, y = b / 255; const z = 1 - Math.abs(x) - Math.abs(y), t = Math.max(0, -z); x -= Math.sign(x) * t; y -= Math.sign(y) * t; v.set(x, y, z).normalize().toArray(N, i * 3); }
  const s = bytes(dark), c0 = new THREE.Color(deep), c1 = new THREE.Color(light), c = new THREE.Color();
  for (let i = 0; i < n; i++) { c.lerpColors(c0, c1, smooth(clamp((s[i] / 252 - 0.12) / 0.66))); tint?.(c, P[i * 3], P[i * 3 + 1], P[i * 3 + 2]); c.toArray(C, i * 3); }
  g.setIndex(new THREE.BufferAttribute(index, 1)); g.setAttribute('position', new THREE.BufferAttribute(P, 3)); g.setAttribute('normal', new THREE.BufferAttribute(N, 3)); g.setAttribute('color', new THREE.BufferAttribute(C, 3)); return g;
}
/** What `letters` in scripts/clay.py wrote: whole numbers from 0 up; and `signed` those that may also lie below. */
const numbers = (s) => Array.from(s, (c) => { const z = c.codePointAt(0); return z - (z < 92 ? 35 : z < 127 ? 36 : 71); }), signed = (z) => (z & 1 ? -(z + 1) / 2 : z / 2);
/** The way a corner faces, from a point on a square and back. */
const fold = (x, y, v) => { const z = 1 - Math.abs(x) - Math.abs(y), t = Math.max(0, -z); return v.set(x - Math.sign(x) * t, y - Math.sign(y) * t, z).normalize(); };
const flat = ([x, y, z]) => { const s = Math.abs(x) + Math.abs(y) + Math.abs(z) || 1, a = x / s, b = y / s; return (z < 0 ? [(1 - Math.abs(b)) * (a < 0 ? -1 : 1), (1 - Math.abs(a)) * (b < 0 ? -1 : 1)] : [a, b]).map((q) => Math.round(q * 63)); };
/**
 * Unpacks what `roll` in scripts/clay.py packed: it walks over the triangles as that did, and each new corner lies where it would complete a parallelogram, or a little off that.
 * `colours`: a pair, from the fold to the light, or a pair for each paint.
 */
export function unroll({ corners: n, step, net, at, light, way, paint = [[n, 0]] }, colours) {
  const ops = numbers(net), d = numbers(at), dim = numbers(light), q = new Int32Array(n * 3), L = new Uint8Array(n), index = [], open = new Map(), ahead = [], behind = [], gates = []; let o = 0, top = 0;
  const put = (a, b, c) => { index.push(a, b, c); for (const [i, j, k] of [[a, b, c], [b, c, a], [c, a, b]]) if (!open.delete(j * n + i)) { open.set(i * n + j, k); ahead[i] = j; behind[j] = i; gates.push(i, j); } };
  const corner = (op, i = top - 1, j, k) => {
    if (op) return top + 3 - op; const v = top++, p = j !== undefined;
    for (let c = 0; c < 3; c++) q[v * 3 + c] = signed(d[c * n + v]) + (p ? q[i * 3 + c] + q[j * 3 + c] - q[k * 3 + c] : v && q[i * 3 + c]); L[v] = signed(dim[v]) + (p ? (L[i] + L[j]) >> 1 : v && L[i]); return v;
  };
  while (o < ops.length) {
    if (!gates.length) { put(corner(ops[o++]), corner(ops[o++]), corner(ops[o++])); continue; }
    const j = gates.pop(), i = gates.pop(), k = open.get(i * n + j); if (k === undefined) continue; // it has its neighbour by now
    const op = ops[o++]; if (op !== 3) put(j, i, op === 1 ? ahead[j] : op === 2 ? behind[i] : corner(op, i, j, k)); // 3: here it ends
  }
  const g = new THREE.BufferGeometry(), P = new Float32Array(n * 3), C = new Float32Array(n * 3), v = new THREE.Vector3(), a = new THREE.Color(), b = new THREE.Color(), c = new THREE.Color(); for (let i = 0; i < n * 3; i++) P[i] = q[i] * step;
  g.setAttribute('position', new THREE.BufferAttribute(P, 3)); g.setIndex(new THREE.BufferAttribute(new Uint16Array(index), 1)); g.computeVertexNormals(); const N = g.attributes.normal.array;
  if (way) { const w = numbers(way); for (let i = 0; i < n; i++) { const [x, y] = flat(N.subarray(i * 3, i * 3 + 3)); fold((x + signed(w[i])) / 63, (y + signed(w[n + i])) / 63, v).toArray(N, i * 3); } }
  // Where two paints meet every corner is there twice: both face the same way.
  if (paint.length > 1) { const twins = new Map(), of = new Int32Array(n).map((_, i) => { const key = `${q[i * 3]},${q[i * 3 + 1]},${q[i * 3 + 2]}`; if (!twins.has(key)) twins.set(key, i); return twins.get(key); }), sum = new Float32Array(n * 3); for (let i = 0; i < n * 3; i++) sum[of[(i / 3) | 0] * 3 + (i % 3)] += N[i]; for (let i = 0; i < n * 3; i++) N[i] = sum[of[(i / 3) | 0] * 3 + (i % 3)]; g.normalizeNormals(); }
  let i = 0; for (const [many, k] of paint) { const [deep, lit] = Array.isArray(colours[0]) ? colours[k] : colours; a.set(deep); b.set(lit); for (const to = i + many; i < to; i++) c.lerpColors(a, b, smooth(clamp((L[i] / 32 - 0.1) / 0.72))).toArray(C, i * 3); }
  g.setAttribute('color', new THREE.BufferAttribute(C, 3)); return g;
}
/** Cuts every triangle in four, and lifts the new corners onto the curve that the old ones face along: close by, its outline stays round. Needs no download. */
export function round(g) {
  const at = ['position', 'normal', 'color'].map((k) => [...g.attributes[k].array]), [P, N, C] = at, old = g.index.array, index = [], mids = new Map(), a = new THREE.Vector3(), b = new THREE.Vector3(), n = new THREE.Vector3(), m = new THREE.Vector3(), way = new THREE.Vector3();
  const mid = (i, j) => {
    const key = i < j ? i * 65536 + j : j * 65536 + i; if (mids.has(key)) return mids.get(key);
    a.fromArray(P, i * 3); b.fromArray(P, j * 3); way.subVectors(b, a); m.addVectors(a, b).multiplyScalar(0.5); n.fromArray(N, i * 3); m.addScaledVector(n, -way.dot(n) / 8); a.copy(n); n.fromArray(N, j * 3); m.addScaledVector(n, way.dot(n) / 8); a.add(n).normalize();
    const k = P.length / 3; P.push(m.x, m.y, m.z); N.push(a.x, a.y, a.z); for (let c = 0; c < 3; c++) C.push((C[i * 3 + c] + C[j * 3 + c]) / 2); mids.set(key, k); return k;
  };
  for (let t = 0; t < old.length; t += 3) { const [x, y, z] = [old[t], old[t + 1], old[t + 2]], p = mid(x, y), q = mid(y, z), r = mid(z, x); index.push(x, p, r, p, y, q, r, q, z, p, q, r); }
  ['position', 'normal', 'color'].forEach((k, i) => g.setAttribute(k, new THREE.BufferAttribute(new Float32Array(at[i]), 3))); g.setIndex(new THREE.BufferAttribute(new Uint16Array(index), 1)); return g;
}
