// Skins for moulded things, made in the page: smooth where the thing is round, with the soft shade of a fold in the colour of its corners.
import { THREE } from './kit.js';

/** The corners of a rounded rectangle lying flat: x, z, and the way each faces. The faces swell a little: they only face that way, their outline is straight. */
const outline = (hx, hz, r, segs, swell, cuts) => {
  const out = [];
  for (let c = 0; c < 4; c++) for (let i = 0; i <= segs; i++) {
    const a = (c + i / segs) * Math.PI / 2, b = (c + swell + (i / segs) * (1 - swell * 2)) * Math.PI / 2, sx = c === 0 || c === 3 ? 1 : -1, sz = c < 2 ? 1 : -1;
    out.push([sx * (hx - r) + Math.cos(a) * r, sz * (hz - r) + Math.sin(a) * r, Math.cos(b), Math.sin(b)]);
  }
  if (cuts > 1) for (let c = 4; c--;) { const i = (c + 1) * (segs + 1), p = out[i - 1], q = out[i % out.length]; out.splice(i, 0, ...Array.from({ length: cuts - 1 }, (_, k) => p.map((v, j) => v + (q[j] - v) * (k + 1) / cuts))); }
  return out;
};
/**
 * A skin over rounded rectangles that lie one above the other, from the bottom up. Each is { hx, hz, r, y, up, tone }: its half sizes, the
 * radius of its corners, its height, how far it faces up (-1..1), and how light it is. `close` fills the last one, `cuts` divides the straight
 * sides, for a thing that will be bent. `grain` is how large a tile of a texture is: it goes round whole times, and ends where a ring is `plain`.
 */
export function moulded(rings, { segs, swell = 0, close = false, cuts = 1, grain = 0 }) {
  const P = [], N = [], C = [], T = [], index = [], n = (segs + cuts) * 4, m = n + 1; let girth = 0;
  const add = (x, y, z, a, up, b, tone, u, v) => { P.push(x, y, z); N.push(a, up, b); C.push(tone, tone, tone); T.push(u, v); };
  for (const { hx, hz, r, y, up, tone = 1, plain } of rings) {
    const o = outline(hx, hz, r, segs, swell, cuts), s = Math.sqrt(1 - up * up), far = [0]; o.push(o[0]); for (let i = 1; i < m; i++) far.push(far[i - 1] + Math.hypot(o[i][0] - o[i - 1][0], o[i][1] - o[i - 1][1]));
    girth ||= grain && Math.max(1, Math.round(far[n] / grain)); o.forEach(([x, z, a, b], i) => add(x, y, z, a * s, up, b * s, tone, plain ? 0 : far[i] / far[n] * girth, plain ? 0 : grain && y / grain));
  }
  for (let k = 0; k + 1 < rings.length; k++) if (!rings[k + 1].plain || rings[k].plain) for (let i = 0; i < n; i++) { const a = k * m + i, c = a + m; index.push(a, c, a + 1, a + 1, c, c + 1); }
  if (close) { const { y, tone = 1 } = rings.at(-1), top = P.length / 3; add(0, y, 0, 0, 1, 0, tone, 0, 0); for (let i = 0; i < n; i++) index.push(top - m + i, top, top - m + i + 1); }
  const g = new THREE.BufferGeometry(); for (const [k, v, w] of [['position', P, 3], ['normal', N, 3], ['color', C, 3], ['uv', T, 2]]) g.setAttribute(k, new THREE.Float32BufferAttribute(v, w)); g.setIndex(index); return g;
}

/** A thing turned on a lathe: [radius, height] from the foot up, so that it faces out. */
export const turned = (points, segs) => new THREE.LatheGeometry(points.map((p) => new THREE.Vector2(...p)), segs);
/** Several geometries become one, without an index. `colours` gives each a colour, times the shade it has; without them it has none. */
export function join(list, colours = null) {
  const g = new THREE.BufferGeometry(), all = list.map((o) => (o.index ? o.toNonIndexed() : o)), n = all.reduce((s, o) => s + o.attributes.position.count, 0), c = new THREE.Color();
  for (const k of ['position', 'normal']) { const to = new Float32Array(n * 3); let at = 0; for (const o of all) { to.set(o.attributes[k].array, at); at += o.attributes[k].array.length; } g.setAttribute(k, new THREE.BufferAttribute(to, 3)); }
  if (colours) { const to = new Float32Array(n * 3); let at = 0; all.forEach((o, i) => { const s = o.attributes.color?.array; c.set(colours[i]); for (let k = 0; k < o.attributes.position.count; k++) for (const v of [c.r, c.g, c.b]) { to[at] = v * (s ? s[k * 3 + at % 3] : 1); at++; } }); g.setAttribute('color', new THREE.BufferAttribute(to, 3)); }
  list.forEach((o) => o.dispose()); return g;
}
