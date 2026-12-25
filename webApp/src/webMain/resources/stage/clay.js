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
