// Pip's mouth: a wide open grin that lies flat on his face, as his eyes do. Flat on top, round below, dark inside, with a small tongue.
// It is drawn on the ball itself, so there is no rim and nothing stands out from him, seen from any side.
import { THREE, mat } from '../kit.js';
const S = 40, V = 6, clamp = (x) => Math.min(1, Math.max(0, x));

export function makeGrin(r) {
  const g = new THREE.Group(), k = r / 0.34, sheet = (color, lift) => {
    const geo = new THREE.BufferGeometry(), n = (S + 1) * (V + 1), at = new Float32Array(n * 3), up = new Float32Array(n * 3), ix = []; for (let i = 0; i < S; i++) for (let j = 0; j < V; j++) { const a = i * (V + 1) + j, b = a + V + 1; ix.push(a, a + 1, b, b, a + 1, b + 1); }
    geo.setIndex(ix); geo.setAttribute('position', new THREE.BufferAttribute(at, 3)); geo.setAttribute('normal', new THREE.BufferAttribute(up, 3)); const m = new THREE.Mesh(geo, mat.matte(color, { roughness: 0.92 }).clone()); m.frustumCulled = false; g.add(m);
    /** Each column from its top to its bottom, laid on the ball. */
    const lay = (w, top, low) => { let q = 0; for (let i = 0; i <= S; i++) { const s = -Math.cos(i / S * Math.PI), x = w * s, a = top(s, x), b = Math.min(a, low(s, x)); for (let j = 0; j <= V; j++, q += 3) { const y = a + (b - a) * j / V, z = Math.sqrt(Math.max(0, 0.34 * 0.34 - x * x - y * y)), f = 1 + lift / 0.34; at[q] = x * f * k; at[q + 1] = y * f * k; at[q + 2] = z * f * k; up[q] = x / 0.34; up[q + 1] = y / 0.34; up[q + 2] = z / 0.34; } } geo.attributes.position.needsUpdate = geo.attributes.normal.needsUpdate = true; };
    return { m, lay };
  };
  const cave = sheet('#2B0B0E', 0.003), tongue = sheet('#FF8E9C', 0.0045);
  /** o: 0 shut, 1 wide open, a little more when he laughs. eyes: how tall his eyes are, for it to stay clear of them. */
  function open(o, eyes = 1) {
    g.visible = o > 0.02; if (!g.visible) return; const w = 0.075 + 0.062 * clamp(o) + 0.012 * clamp((o - 1) * 4), h = 0.158 * o, y0 = Math.min(-0.046, 0.032 - 0.0812 * eyes), c = 0.03 * clamp(o * 1.5);
    const top = (s) => y0 + c * (Math.sqrt(1 - s ** 6) - 0.55 * (1 - s * s)), low = (s) => y0 - h * (1 - Math.abs(s) ** 2.3) ** 0.55; cave.lay(w, top, low);
    const rim = 0.011 * clamp(o * 1.6), tw = w * 0.74, floor = y0 - h, hump = (x) => floor - 0.012 + h * 0.46 * Math.sqrt(Math.max(0, 1 - (x / tw) ** 2)), base = (x) => low(x / w) + rim;
    tongue.lay(tw, (s, x) => Math.max(base(x), hump(x)), (s, x) => base(x));
  }
  open(1); return { group: g, cave: cave.m, tongue: tongue.m, open };
}
