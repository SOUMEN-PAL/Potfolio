// The little electric car. Its shell is sculpted in Blender (car-shape.js, by scripts/car/sculpt.py: one half, mirrored here); wheels,
// lamps and sockets are turned here. It stands charging in Apps, with the cat on its bonnet, and a small one lies in Contact's box.
import { THREE, clamp, lerp, whole } from '../kit.js';
import { mergeGeometries } from '../three/BufferGeometryUtils.js';
import { BODY, ROOF, GLASS, TRIM, SHADE, GAP, LIGHT } from './car-shape.js';

const WELL = '#26242C', FOLD = '#D8CCD2', WHITE = '#FFFFFF', LINE = '#4B4550', YELLOW = ['#EE8E00', '#FFC42E'], DARK = ['#0B0B0E', '#2A2D34'], NIGHT = ['#0C1222', '#1B2742', '#3A4F78'], RED = '#F0391A';
/** As sculpted: it drives towards +x and stands on y = 0. The middle of a wheel, of a front lamp, and of the charging socket on its +z side; `OUT` is how far the lamps look outwards. */
export const AXLES = [0.66, -0.64], WHEEL = [0.235, 0.389], LAMP = [1.075, 0.468, 0.285], OUT = 0.16, PORT = [0.36, 0.56, 0.418];
const HANDLE = [-0.115, 0.602, 0.472];

const V2 = THREE.Vector2, curve = (cx, cy, r, a0, a1, n) => Array.from({ length: n + 1 }, (_, i) => { const a = lerp(a0, a1, i / n); return [cx + Math.cos(a) * r, cy + Math.sin(a) * r]; }), Q = Math.PI / 2;
/** One colour for a whole part, told per corner. */
export function dye(g, colour) {
  const n = g.attributes.position.count, a = new Float32Array(n * 3), c = new THREE.Color(colour); for (let i = 0; i < n; i++) c.toArray(a, i * 3);
  g.deleteAttribute('uv'); g.setAttribute('color', new THREE.BufferAttribute(a, 3)); return g;
}
export const join = (list) => { const g = mergeGeometries(list); list.forEach((o) => o.dispose()); return g; };
/** Turned around z. The profile, [radius, z] each, runs from its middle in front to its back. */
export const turned = (profile, seg = 32) => new THREE.LatheGeometry(profile.map(([r, z]) => new V2(Math.max(r, 0), z)).reverse(), seg).rotateX(Q);

/** Undoes `weave` of sculpt.py: every triangle grows from an open edge of the ones before, and every corner is told from the middle of that edge. Gives both halves. */
async function unweave({ corners: n, faces, step, grow, at, way, dark }, colour, rest) {
  const told = whole(grow), index = new Uint16Array(faces * 6), from = new Uint16Array(n * 2), after = new Int32Array(n), before = new Int32Array(n), done = new Set(), todo = []; let s = 0, c = 0, t = 0, head = 0;
  const fresh = (u, v) => { from[c * 2] = u; from[c * 2 + 1] = v; return c++; }, open = (u, v) => { after[u] = v; before[v] = u; todo.push(u, v); };
  const face = (u, v, w) => { const i = t * 3, j = (faces + t++) * 3; index[i] = u; index[i + 1] = v; index[i + 2] = w; index[j] = u + n; index[j + 1] = w + n; index[j + 2] = v + n; done.add(u * 65536 + v).add(v * 65536 + w).add(w * 65536 + u); };
  while (t < faces) {
    const p = Math.max(0, c - 1), a = fresh(p, p), b = fresh(a, a), d = fresh(a, b); after.fill(-1); before.fill(-1); face(a, b, d); open(b, a); open(a, d); open(d, b);
    while (head < todo.length) {
      const u = todo[head++], v = todo[head++]; if (done.has(u * 65536 + v)) continue;
      const k = told[s++]; if (k === 3) { done.add(u * 65536 + v); continue; }
      const w = k === 0 ? fresh(u, v) : k === 1 ? after[v] : k === 2 ? before[u] : c - 1 - (k - 4); face(u, v, w); if (k !== 2) open(u, w); if (k !== 1) open(w, v);
    }
  }
  await rest();
  const read = (packed, wide) => { const a = whole(packed); for (let k = 0; k < wide; k++) for (let i = 1, o = k * n; i < n; i++) a[o + i] += (a[o + from[i * 2]] + a[o + from[i * 2 + 1]]) >> 1; return a; };
  const P = new Float32Array(n * 6), N = new Float32Array(n * 6), C = new Float32Array(n * 6), xyz = read(at, 3), turn = read(way, 2), shade = read(dark, 1), v = new THREE.Vector3(), tone = new THREE.Color();
  for (let i = 0; i < n; i++) {
    const x = xyz[i] * step, y = xyz[n + i] * step, z = xyz[n * 2 + i] * step; let a = clamp(turn[i] / 127.5, -1, 1), b = clamp(turn[n + i] / 127.5, -1, 1); const f = 1 - Math.abs(a) - Math.abs(b), q = Math.max(0, -f); a -= Math.sign(a) * q; b -= Math.sign(b) * q; v.set(a, b, z < 1e-6 ? 0 : f).normalize(); colour(tone, shade[i] / 21, x, y, z);
    for (const [o, m] of [[i, 1], [n + i, -1]]) { P.set([x, y, z * m], o * 3); N.set([v.x, v.y, v.z * m], o * 3); tone.toArray(C, o * 3); }
  }
  const g = new THREE.BufferGeometry(); g.setIndex(new THREE.BufferAttribute(index, 1)); for (const [k, a] of [['position', P], ['normal', N], ['color', C]]) g.setAttribute(k, new THREE.BufferAttribute(a, 3)); return g;
}
/** From one colour over the next to the last. */
const ramp = (list, stops = list.map((_, i) => i / (list.length - 1))) => { const c = list.map((x) => new THREE.Color(x)); return (out, t) => { let i = 0; while (i < c.length - 2 && t > stops[i + 1]) i++; return out.lerpColors(c[i], c[i + 1], clamp((t - stops[i]) / (stops[i + 1] - stops[i]))); }; };

/** Flat strips on both sides of the car: `at` tells where the corners of each lie, two and two. */
function strips(list, colour) {
  const P = [], N = [], I = []; for (const s of [1, -1]) for (const at of list) for (let i = 0; i < at.length; i++) { const o = P.length / 3; P.push(at[i][0], at[i][1], at[i][2] * s); N.push(0, 0.16, s * 0.987); if (i % 2 && i > 1) I.push(...(s > 0 ? [o - 3, o - 2, o - 1, o - 1, o - 2, o] : [o - 3, o - 1, o - 2, o - 1, o, o - 2])); }
  const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(P, 3)); g.setAttribute('normal', new THREE.Float32BufferAttribute(N, 3)); g.setIndex(I); return dye(g, colour);
}
const three = (a) => Array.from({ length: a.length / 3 }, (_, i) => a.slice(i * 3, i * 3 + 3).map((x) => x / 1000));
/** The lines in the gaps around the doors, as strings that lie on their bottom, and the light across the side windows. */
const gaps = (w = 0.0068) => { const p = three(GAP), n = p.length; return strips([p.flatMap(([x, y, z], i) => { const a = p[Math.max(0, i - 1)], b = p[Math.min(n - 1, i + 1)], dx = b[0] - a[0], dy = b[1] - a[1], l = Math.hypot(dx, dy) || 1; return [1, -1].map((k) => [x - (dy / l) * w * k, y + (dx / l) * w * k, z]); })], LINE); };
const lights = () => { const p = three(LIGHT); return strips([0, 1, 2, 3].map((i) => p.slice(i * 12, i * 12 + 12)), '#3F5A90'); };
/** The shell in two pieces: `paint` is white, yellow and dark, `glass` the windows. `shade` is a coarse one, a little smaller, that is good enough to cast the shadow. */
export async function carShell(rest) {
  const white = ramp([WELL, FOLD, WHITE], [0, 0.3, 0.84]), yellow = ramp(YELLOW), dark = ramp(DARK), night = ramp(NIGHT);
  const body = await unweave(BODY, white, rest); await rest(); const others = [await unweave(ROOF, (c, d) => yellow(c, d * 1.15), rest), await unweave(TRIM, dark, rest)]; await rest();
  const glass = await unweave(GLASS, (c, d, x, y) => night(c, clamp((y - 0.72) / 0.36)), rest); await rest(); return { paint: join([body, ...others, gaps()]), glass: join([glass, lights()]), shade: () => unweave(SHADE, white, rest) };
}
/** One wheel, its outer side towards +z: [geometry, "tyre" | "rim" | "hub"] each. */
export const wheelParts = (seg = 26) => [
  [turned([[0.147, 0.076], [0.156, 0.096], [0.178, 0.104], [0.208, 0.097], [0.231, 0.08], [0.242, 0.05], [0.242, 0.006], [0.237, -0.006], [0.242, -0.018], [0.239, -0.07], [0.205, -0.1]], seg), 'tyre'],
  [turned([[0.04, 0.061], [0.062, 0.062], [0.082, 0.052], [0.108, 0.053], [0.123, 0.074], [0.131, 0.092], [0.14, 0.097], [0.151, 0.084]], seg), 'rim'],
  [turned([[0, 0.104], [0.022, 0.101], [0.04, 0.09], [0.049, 0.074], [0.051, 0.05]], 14), 'hub'],
];
/** The lid over the charging socket, for a car that is not at the charger. It leans as the car's side does, so the line around it shows all the way. */
export const lid = () => [dye(turned([[0, 0.03], [0.05, 0.029], [0.082, 0.024], [0.096, 0.013], [0.099, 0]], 28), WHITE), dye(turned([[0.09, 0.0095], [0.112, 0.0095]], 28), LINE)].map((g) => g.rotateX(-0.15));
const facing = (g, [x, y, z], yaw) => g.rotateY(yaw).translate(x, y, z);
/** A lamp's glass, in the middle of nowhere and looking along +x. */
export function lens() {
  const g = dye(turned([[0, 0.036], [0.024, 0.034], [0.046, 0.029], [0.07, 0.017], [0.09, -0.002], [0.1, -0.024]], 22), WHITE).rotateY(Q), p = g.attributes.position, c = g.attributes.color, edge = ramp(['#FFF6D8', '#FFE79E', '#F0B429'], [0, 0.62, 1]), tone = new THREE.Color();
  for (let i = 0; i < p.count; i++) edge(tone, Math.hypot(p.getY(i), p.getZ(i)) / 0.1).toArray(c.array, i * 3); return g;
}
/** What is put on the shell: rings around the front lamps with a glint in each, red ones at the back, and the door handles. */
export function carLamps() {
  const list = []; for (const s of [1, -1]) list.push(facing(dye(turned([[0.095, -0.03], [0.098, 0.002], [0.103, 0.011], [0.111, 0.006]], 24), '#7F868F'), [LAMP[0], LAMP[1], LAMP[2] * s], Q - OUT * s), facing(dye(new THREE.SphereGeometry(1, 9, 4).scale(0.017, 0.021, 0.004).rotateY(-0.35).rotateX(-0.4).translate(-0.032, 0.04, 0.0305), WHITE), [LAMP[0], LAMP[1], LAMP[2] * s], Q - OUT * s), facing(dye(turned([[0, 0.034], [0.024, 0.031], [0.044, 0.021], [0.058, 0.002]], 18), RED), [-1.06, 0.5, 0.285 * s], -Q + 0.2 * s), dye(new THREE.CapsuleGeometry(0.0175, 0.1, 3, 8).rotateZ(Q).rotateX(0.1 * s).translate(HANDLE[0], HANDLE[1], HANDLE[2] * s), WHITE)); return list.map((g) => (g.index ? g : g.setIndex([...Array(g.attributes.position.count).keys()])));
}
/** A round socket that faces +z: a rim with a dark hole. Its bottom lies on z = 0. */
export const socket = (r = 0.1, rim = 0.045, high = 0.05, colour = DARK[1]) => { const b = Math.min(rim / 2, high / 2); return [dye(turned([[r - 0.004, 0.004], [r, high - b], ...curve(r + b, high - b, b, Math.PI, 0, 4), [r + rim + 0.004, 0]], 26), colour), dye(turned([[0, 0.006], [r, 0.005]], 18), '#050506')]; };
