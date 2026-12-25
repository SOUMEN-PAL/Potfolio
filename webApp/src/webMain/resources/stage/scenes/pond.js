// What floats on the lighthouse's pond, a life ring and a little boat, and the lens that turns in its lamp room. All of it is
// drawn from smooth lines when the scene is built. Each toy is one skin with a colour per corner, so its material needs
// `vertexColors: true` (and it stays out of the scene's `bake`, which drops colours).
import { THREE, clamp, lerp, smooth, slab, plate } from '../kit.js';

const { sin, cos, abs, PI, min, max, sqrt, hypot } = Math, TAU = PI * 2;
/** Each plastic from its folds to where the light falls on it. */
export const RED = ['#B81F06', '#FF4A20'], WHITE = ['#E9CDBB', '#FBFAF6'], INK = ['#14151A', '#24262E'];
const steps = (n, a = 0, b = 1) => Array.from({ length: n + 1 }, (_, i) => a + ((b - a) * i) / n);

/** Gathers the parts of one toy into one geometry. */
class Cast {
  P = []; N = []; C = []; I = [];
  /** A skin over a net: at(u, v) says where, tone(u, v) how much light gets there, 0..1. It faces the side from which u, v turn left. */
  net(at, us, vs, colours, tone = () => 1) {
    const [c0, c1] = colours.map((c) => new THREE.Color(c)), c = new THREE.Color(), first = this.P.length / 3, m = vs.length, n = new THREE.Vector3(), a = new THREE.Vector3(), b = new THREE.Vector3(), e = 1e-3;
    // The way it faces comes from its neighbours inside the net, so where two colours meet each side keeps its own edge.
    const lo = (q, s) => max(q - e, min(s[0], s.at(-1))), hi = (q, s) => min(q + e, max(s[0], s.at(-1))), mid = (s) => (s[0] + s.at(-1)) / 2;
    const face = (u, v) => { const p0 = at(lo(u, us), v), p1 = at(hi(u, us), v), q0 = at(u, lo(v, vs)), q1 = at(u, hi(v, vs)); return n.crossVectors(a.set(p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]), b.set(q1[0] - q0[0], q1[1] - q0[1], q1[2] - q0[2])); }, back = us[0] > us.at(-1) !== vs[0] > vs.at(-1);
    for (const u of us) for (const v of vs) {
      this.P.push(...at(u, v)); if (face(u, v).lengthSq() < 1e-16) face(lerp(u, mid(us), 0.03), lerp(v, mid(vs), 0.03)); n.normalize(); if (back) n.negate(); this.N.push(n.x, n.y, n.z); c.lerpColors(c0, c1, clamp(tone(u, v))); this.C.push(c.r, c.g, c.b);
    }
    for (let i = 0; i < us.length - 1; i++) for (let j = 0; j < m - 1; j++) { const k = first + i * m + j; this.I.push(k, k + m, k + 1, k + m, k + m + 1, k + 1); }
    return this;
  }
  /** One of the kit's shapes. tone(y) goes by its own height. */
  put(g, colours, at = [0, 0, 0], turn = [0, 0, 0], tone = () => 1) {
    const [c0, c1] = colours.map((c) => new THREE.Color(c)), c = new THREE.Color(), first = this.P.length / 3, p = g.attributes.position, n = g.attributes.normal, q = new THREE.Matrix4().makeRotationFromEuler(new THREE.Euler(...turn)), v = new THREE.Vector3();
    for (let i = 0; i < p.count; i++) { c.lerpColors(c0, c1, clamp(tone(p.getY(i)))); this.C.push(c.r, c.g, c.b); v.fromBufferAttribute(p, i).applyMatrix4(q); this.P.push(v.x + at[0], v.y + at[1], v.z + at[2]); v.fromBufferAttribute(n, i).applyMatrix4(q); this.N.push(v.x, v.y, v.z); }
    for (let i = 0; i < (g.index ?? p).count; i++) this.I.push(first + (g.index ? g.index.getX(i) : i)); g.dispose(); return this;
  }
  /** Turned on a lathe round a standing axis: pts are [radius, height], from the foot up, and tone goes by the place in that list, 0..1. */
  turn(pts, colours, [x, y, z] = [0, 0, 0], seg = 20, tone) { const l = line(pts); return this.net((v, u) => { const [r, h] = l(v); return [x + sin(u * TAU) * r, y + h, z + cos(u * TAU) * r]; }, steps(pts.length * 2 - 2), steps(seg, 1, 0), colours, tone); }
  /** A cord along a way, way(s) for s in 0..1, with round ends. `side` is a direction it never runs in. */
  cord(way, r, n, colours, { tone, seg = 8, side = [0, 1, 0] } = {}) {
    const t = new THREE.Vector3(), s1 = new THREE.Vector3(), up = new THREE.Vector3(), ref = new THREE.Vector3(...side);
    return this.net((s, a) => { const p = way(s), q0 = way(max(0, s - 0.01)), q1 = way(min(1, s + 0.01)); t.set(q1[0] - q0[0], q1[1] - q0[1], q1[2] - q0[2]).normalize(); s1.crossVectors(t, ref).normalize(); up.crossVectors(s1, t); const k = r * sqrt(max(1e-4, 1 - abs(2 * s - 1) ** 14)), c = cos(a * TAU) * k, d = sin(a * TAU) * k; return [p[0] + s1.x * c + up.x * d, p[1] + s1.y * c + up.y * d, p[2] + s1.z * c + up.z * d]; }, [0, 0.012, 0.045, ...steps(n, 0.1, 0.9), 0.955, 0.988, 1], steps(seg), colours, tone);
  }
  done() { const g = new THREE.BufferGeometry(); for (const [k, a] of [['position', this.P], ['normal', this.N], ['color', this.C]]) g.setAttribute(k, new THREE.Float32BufferAttribute(a, 3)); g.setIndex(this.I); return g; }
}

/** A smooth line that is led by its corners (a cubic B-spline): t in 0..1. A closed one goes round, an open one begins and ends on its first and last corner. */
function line(pts, closed = false) {
  const n = pts.length, d = pts[0].length, at = closed ? (i) => pts[((i % n) + n) % n] : (i) => (i < 0 ? pts[0].map((a, c) => 2 * a - pts[min(-i, n - 1)][c]) : i >= n ? pts[n - 1].map((a, c) => 2 * a - pts[max(0, 2 * n - 2 - i)][c]) : pts[i]), out = [];
  return (t) => { const x = closed ? t * n : clamp(t) * (n - 1), i = Math.floor(x), f = x - i, g = 1 - f, w = [g * g * g / 6, (3 * f * f * f - 6 * f * f + 4) / 6, (-3 * f * f * f + 3 * f * f + 3 * f + 1) / 6, f * f * f / 6], p = [at(i - 1), at(i), at(i + 1), at(i + 2)], r = []; for (let c = 0; c < d; c++) r.push(w[0] * p[0][c] + w[1] * p[1][c] + w[2] * p[2][c] + w[3] * p[3][c]); return r; };
}

/* ---------- the life ring ---------- */
const R = 1, TUBE = 0.34, WIDE = [1.08, 0.92], BAND = TAU / 16;
/** Fat and round. White bands are wrapped round it, with a groove at either side. */
export async function ring(rest) {
  const c = new Cast(), LIFT = 0.12;
  const spot = (a, q, r) => [cos(a) * (R + cos(q) * r) * WIDE[0], LIFT + sin(q) * r, sin(a) * (R + cos(q) * r) * WIDE[1]];
  const G = 0.034, near = [0, 0.12, 0.42, 1].map((k) => k * G), side = [...near, ...steps(6, G, BAND * 2 - G).slice(1, -1), ...near.map((k) => BAND * 2 - k).reverse()];
  // Closer together where it is seen, far apart where only water sees it.
  const round = [-1.9, -0.9, -0.45, -0.1, 0.2, 0.48, 0.76, 1.04, 1.32, 1.6, 1.88, 2.2, 2.65, 3.3, TAU - 1.9];
  for (let i = 0; i < 8; i++) {
    const white = i % 2, from = (i * 2 + 1) * BAND;
    const thick = (d) => { const k = 1 - min(1, min(d, BAND * 2 - d) / G); return TUBE - 0.034 + (0.034 + (white ? 0.012 : 0)) * sqrt(1 - k * k); };
    c.net((q, d) => spot(from + d, q, thick(d)), round, side, white ? WHITE : RED, (q, d) => 0.25 + 0.75 * smooth((min(d, BAND * 2 - d) / G) * 0.8) - 0.55 * smooth((-sin(q) - 0.1) / 0.6) - 0.5 * smooth((-cos(q) - 0.2) / 0.9) * smooth(0.6 - sin(q)));
    if (i % 2) await rest();
  }
  return c;
}

/* ---------- the boat ---------- */
// Its edge from above, from the middle of the stern round to the bow, which points to +x.
const HALF = [[-1.42, 0.38], [-1.1, 0.72], [-0.45, 0.79], [0.3, 0.79], [0.9, 0.61], [1.3, 0.255]], EDGE = line([[-1.44, 0], ...HALF, [1.55, 0], ...HALF.map(([x, z]) => [x, -z]).reverse()], true);
/** A place on the edge, `out` farther out. */
const edge = (t, out = 0) => { const p = EDGE(t); if (!out) return p; const a = EDGE(t - 0.002), b = EDGE(t + 0.002), x = b[0] - a[0], z = b[1] - a[1], l = hypot(x, z); return [p[0] - (z / l) * out, p[1] + (x / l) * out]; };
const sheer = (x) => 0.495 + (x > -0.3 ? 0.27 : 0.13) * ((x + 0.3) / 1.75) ** 2, keel = (x) => -0.34 + 0.2 * (x / 1.45) ** 4;
/** How wide its side is from the rail down to the keel: tucked in under the rail, then a belly. */
const FLANK = line([[0.9, -0.04], [0.955, 0.16], [1.03, 0.36], [1.035, 0.58], [0.9, 0.82], [0.5, 1], [0, 1.02]]);
const flank = (t, v, out = 0) => { const [w, h] = FLANK(v), [x, z] = edge(t, out); return [x * (1 - (x > 0 ? 0.17 : 0.08) * max(0, h) ** 1.5), lerp(sheer(x), keel(x), h), z * w]; };
/** The deck rises towards the bow, less than the rail does. */
const low = (x) => 0.325 + 0.6 * (sheer(x) - 0.495);

/** A bath toy with a belly: a white rail all round, a stem down the bow, a deck to stand on, and a mast with a ball. The phone stands in the slot. */
export async function boat(rest) {
  const c = new Cast(), round = steps(52).map((t) => t - 0.034 * sin(2 * TAU * t)), shut = (v) => 0.42 + 0.58 * smooth((v - 0.02) / 0.16);
  c.net((v, t) => flank(t, v), [0, 0.05, 0.12, 0.2, 0.3, 0.4, 0.5, 0.6, 0.72, 0.86, 1], round, RED, (v) => shut(v) - 0.5 * smooth((v - 0.5) / 0.3)); await rest();
  // The rail: thick and round, and it hides where the side ends.
  const bar = (q) => [Math.sign(cos(q)) * abs(cos(q)) ** 0.72 * 0.082, Math.sign(sin(q)) * abs(sin(q)) ** 0.72 * 0.07];
  c.net((q, t) => { const [o, h] = bar(q * TAU), p = edge(t, 0.008 + o); return [p[0], sheer(edge(t)[0]) + 0.02 + h, p[1]]; }, steps(11, 1.02, 0.02), round, WHITE, (q) => 0.3 + 0.7 * smooth(0.75 + sin(q * TAU) * 0.9)); await rest();
  // Inside: the wall, and the deck.
  const inner = (t, k) => edge(t, -0.055 - 0.05 * k);
  c.net((v, t) => { const [x, z] = inner(t, smooth((v - 0.6) / 0.4) ** 2); return [x, lerp(sheer(edge(t)[0]) + 0.02, low(x), v), z]; }, [1, 0.93, 0.8, 0.55, 0], round, RED, (v) => 1 - 0.75 * v);
  c.net((k, t) => { const [x, z] = inner(t, 1), s = 1 - k; return [x * lerp(1, s, 0.45), low(x * lerp(1, s, 0.45)) + 0.03 * (1 - s * s), z * s]; }, [1, 0.6, 0.2, 0.07, 0], round, WHITE, (k) => 0.15 + 0.85 * smooth(k / 0.16)); await rest();
  // The stem: a band that lies on the bow, from under the rail down to the keel.
  c.net((v, a) => flank(0.5 + a * 0.02, v, 0.06 * sqrt(1 - a * a) - 0.008), [0.02, 0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.72, 0.86, 1], [-1, -0.94, -0.75, -0.4, 0, 0.4, 0.75, 0.94, 1], WHITE, (v) => 0.35 + 0.65 * smooth((v - 0.02) / 0.16));
  return c;
}
/** What stands on its deck. `slot` is where the phone comes through it, and how far that is turned. */
export async function rig(c, rest, slot) {
  const deck = (x) => low(x) + 0.028, [sx, sz, turn] = slot, y = deck(sx);
  c.put(slab(1.98, 0.44, 0.2, 0.2, null, { bevel: 0.055, curSeg: 6, bevSeg: 3 }).geometry, RED, [sx, y + 0.01, sz], [0, turn, 0], (h) => 0.35 + 0.65 * smooth((h + 0.09) / 0.12)); await rest();
  c.put(slab(1.78, 0.3, 0.08, 0.14, null, { bevel: 0.03, curSeg: 5, bevSeg: 2 }).geometry, INK, [sx, y + 0.098, sz], [0, turn, 0]);
  const mx = 1.1, my = deck(mx) - 0.01;
  c.turn([[0.16, 0], [0.155, 0.05], [0.1, 0.1], [0.082, 0.15], [0.082, 0.225], [0.05, 0.235]], WHITE, [mx, my, 0], 18, (v) => 0.3 + 0.7 * smooth(v / 0.4));
  c.turn([[0.052, 0.2], [0.045, 0.49]], INK, [mx, my, 0], 10); c.turn([[0.044, 0.45], [0.074, 0.46], [0.076, 0.485], [0.05, 0.51]], INK, [mx, my, 0], 14);
  c.put(new THREE.SphereGeometry(0.092, 18, 11), WHITE, [mx, my + 0.575, 0], [0, 0, 0], (h) => 0.5 + 0.5 * smooth((h + 0.08) / 0.09)); await rest();
  return c;
}
/** A fender on its cord, which comes up from the deck and goes over the rail at `t`. */
export function fender(c, t) {
  const over = line([[-0.13, -0.27], [-0.125, -0.12], [-0.12, 0.03], [-0.095, 0.105], [0, 0.108], [0.085, 0.095], [0.115, 0.03], [0.12, -0.08]]), [x, z] = edge(t, 0.12), top = sheer(edge(t)[0]) + 0.02;
  c.cord((s) => { const [o, h] = over(s), p = edge(t, o); return [p[0], top + h, p[1]]; }, 0.02, 14, INK, { seg: 6, side: [1, 0, 0] });
  c.turn([[0, -0.46], [0.06, -0.455], [0.088, -0.39], [0.088, -0.2], [0.075, -0.135], [0.03, -0.12]], WHITE, [x, top, z], 16, (v) => 0.4 + 0.6 * smooth(v * 2)); c.turn([[0.05, -0.15], [0.052, -0.11], [0.03, -0.085], [0, -0.08]], INK, [x, top, z], 10);
  return c;
}
/** A name plate, w wide, on a block of `behind`'s colour, that holds it. Its lettering is printed on it by the scene. */
export const tag = (c, w, y, z, tilt, behind = WHITE) => c.put(plate(w * 0.7, 0.24, 0.24, 0.08, null, { bevel: 0.02, curSeg: 2, bevSeg: 1 }).geometry, behind, [0, y - sin(tilt) * 0.12, z - cos(tilt) * 0.12], [tilt, 0, 0]).put(plate(w, 0.38, 0.09, 0.12, null, { bevel: 0.03, curSeg: 6, bevSeg: 2 }).geometry, WHITE, [0, y, z], [tilt, 0, 0]);

/* ---------- the lamp ---------- */
/** The lens: a barrel of six soft rings, as in a real lighthouse. Middle at 0, 0.54 high. */
export function lens() {
  const at = (v) => { const i = min(5, Math.floor(v)), k = 2 * (v - i) - 1, out = sqrt(max(0, 1 - k * k)); return [0.185 + 0.1 * sin(((i + 0.5) / 6) * PI) + 0.034 * out, v * 0.09 - 0.27, out]; };
  const heights = steps(5).flatMap((i) => [0.005, 0.08, 0.25, 0.5, 0.75, 0.92, 0.995].map((k) => i * 5 + k));
  return new Cast().net((v, u) => { const [r, y] = at(v); return [sin(u * TAU) * r, y, cos(u * TAU) * r]; }, heights, steps(36, 1, 0), ['#F2D48E', '#FFFFFF'], (v) => at(v)[2]).done();
}
/** Its light: pale all over and white in the middle, where the lamp burns behind the glass. When it flares the rings melt into the light. */
export function lit(s) {
  s.vertexShader = s.vertexShader.replace('#include <common>', '#include <common>\nvarying float vHot;').replace('#include <begin_vertex>', '#include <begin_vertex>\nvHot=dot(normalize(normalMatrix*vec3(position.x,0.,position.z)),normalize(-(modelViewMatrix*vec4(position,1.)).xyz));');
  s.fragmentShader = s.fragmentShader.replace('#include <common>', '#include <common>\nvarying float vHot;').replace('#include <color_fragment>', '#include <color_fragment>\ndiffuseColor.rgb=mix(diffuseColor.rgb,diffuse*vec3(1.,1.08,1.6),max(smoothstep(.45,1.,vHot)*.8,smoothstep(1.05,1.4,diffuse.r)));');
}
