// The toy robot in Story, with the club's pennant. The arm that holds it is sculpted in Blender (robot-shape.js, by scripts/robot/sculpt.py),
// the rest is turned and swept here. It stands on y = 0, faces +z, and is three skins of one material: the head, the body, and the raised arm.
import { THREE, C, mesh } from '../kit.js';
import { unpack, round } from '../clay.js';
import { moulded, turned, join } from '../moulded.js';
import { ARM } from './robot-shape.js';

const R = 0.46, BLUE = [C.cobalt, '#1733C4'], CLOTH = '#FBFBF8';
/** Where the raised arm turns, where the head sits, and the pole in the arm's own space. All but the first are as sculpted. */
export const SHOULDER = [0.6, 0.88, 0], NECK = 1.16;
const POLE = [0.07, 0.13], TOP = 1.7, FLAG = { y: 1.34, long: 1.12, half: 0.3, thick: 0.034 };

const arc = (x, y, r, from, to, n) => Array.from({ length: n + 1 }, (_, i) => { const a = (from + (to - from) * i / n) * Math.PI / 180; return [x + Math.cos(a) * r, y + Math.sin(a) * r]; });
/** Gives every corner a shade, told by where it is. */
const shaded = (g, tone) => { const p = g.attributes.position, c = new Float32Array(p.count * 3); for (let i = 0; i < p.count; i++) c.fill(tone(p.getX(i), p.getY(i), p.getZ(i)), i * 3, i * 3 + 3); g.setAttribute('color', new THREE.BufferAttribute(c, 3)); return g; };
/** Stands a turned thing on a ball or a drum: its axis from `at` along `way`. */
const stand = (g, at, way) => { const m = new THREE.Matrix4().makeRotationFromQuaternion(new THREE.Quaternion().setFromUnitVectors(new THREE.Vector3(0, 1, 0), new THREE.Vector3(...way).normalize())); return g.applyMatrix4(m.setPosition(...at)); };
/** Lays a moulded pad round the body, its middle at height `y`. */
const wrap = (g, y) => {
  const p = g.attributes.position, n = g.attributes.normal;
  for (let i = 0; i < p.count; i++) { const a = p.getX(i) / R, s = Math.sin(a), c = Math.cos(a), r = R + p.getY(i), nx = n.getX(i), up = n.getY(i), nz = n.getZ(i); p.setXYZ(i, s * r, y - p.getZ(i), c * r); n.setXYZ(i, nx * c + up * s, -nz, up * c - nx * s); }
  return g;
};
/** How far the cloth lies before its pole, `x` along it. It hangs still at the pole and swings wider to its tip. */
const wave = (x) => 0.1 * Math.min(1, x * 1.5) * Math.sin(x * 5.4), lift = (x) => 0.022 * Math.min(1, x * 1.5) * Math.sin(x * 5.4 + 0.9);

function pennant() {
  const { long, half, thick } = FLAG, P = [], C2 = [], index = [], n = 20, e = thick / 2;
  // Its section is a flat strip with round hems, getting shorter towards the tip.
  const section = (h) => { const l = [], f = Math.max(0, h - e); for (const k of [1, 0.86, 0.4, -0.4, -0.86, -1]) l.push([f * k, e]); l.push([-f - e, 0]); for (const k of [-1, -0.86, -0.4, 0.4, 0.86, 1]) l.push([f * k, -e]); l.push([f + e, 0]); return l; };
  let m = 0;
  for (let i = 0; i <= n; i++) { const u = i / n, x = u * long, h = e + (half - e) * (1 - u); section(i === n ? h * 0.5 : h).forEach(([y, z], _, l) => { m = l.length; P.push(x, y + lift(x), z * (i === n ? 0.5 : 1) + wave(x)); C2.push(...Array(3).fill(0.78 + 0.22 * Math.min(1, u * 9))); }); }
  for (let i = 0; i < n; i++) for (let j = 0; j < m; j++) { const a = i * m + j, b = i * m + ((j + 1) % m), c = a + m, d = b + m; index.push(a, b, c, b, d, c); }
  const last = n * m; for (let j = 1; j + 1 < m; j++) index.push(last, last + j, last + j + 1);
  const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(P, 3)); g.setAttribute('color', new THREE.Float32BufferAttribute(C2, 3)); g.setIndex(index); g.computeVertexNormals(); return g;
}
/** Bends flat letters, their back at z = 0, onto the cloth. */
const lay = (g, x0) => {
  const p = g.attributes.position, n = g.attributes.normal, v = new THREE.Vector3();
  for (let i = 0; i < p.count; i++) { const x = p.getX(i) + x0, s = (wave(x + 0.01) - wave(x - 0.01)) / 0.02; p.setXYZ(i, x, p.getY(i) + lift(x), p.getZ(i) + FLAG.thick / 2 - 0.006 + wave(x)); v.set(n.getX(i) - s * n.getZ(i), n.getY(i), n.getZ(i) + s * n.getX(i)).normalize().toArray(n.array, i * 3); }
  return g;
};

/** A short leg that goes up into the body, in a soft shoe: turned, then drawn out to the front below its ankle. */
function boot() {
  const g = turned([[0, 0], [0.11, 0], [0.145, 0.009], [0.164, 0.033], [0.17, 0.07], [0.163, 0.112], [0.146, 0.152], [0.128, 0.19], [0.12, 0.235], [0.118, 0.3], [0.118, 0.47]], 28), p = g.attributes.position, n = g.attributes.normal, v = new THREE.Vector3();
  for (let i = 0; i < p.count; i++) {
    const y = p.getY(i), z = p.getZ(i), t = Math.min(1, y / 0.24), k = 1 - t * t * (3 - 2 * t), dk = (t * t - t) * 25, long = 1 + 0.28 * k;
    p.setZ(i, z * long + 0.055 * k); v.set(n.getX(i), n.getY(i) - (z * 0.28 + 0.055) * dk / long * n.getZ(i), n.getZ(i) / long).normalize().toArray(n.array, i * 3);
  }
  return shaded(g, (x, y) => (y < 0.02 ? 0.4 : y > 0.4 ? 0.3 : 1));
}

/** Its three skins as { head, body, arm }, each in its place. `letters` is Story's, for the word on the cloth. `rest` lets the page breathe in between. */
export async function robot({ letters, rest }) {
  const M = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.5 }), [blue, deep] = BLUE;
  // The head: a dome with a round rim, on a neck that shows as a dark gap. Eyes and feelers stand on it squarely.
  const dome = turned([[0.3, -0.05], ...arc(R - 0.034, -0.016, 0.034, -90, 0, 4), ...arc(0, 0, R, 3, 88, 20), [0, R]], 48);
  const parts = [shaded(dome, (x, y) => (y < -0.03 ? 0.55 : 1)), turned([[0.35, -0.3], [0.35, -0.04]], 32)], tints = [blue, '#0E1C70'];
  for (const s of [-1, 1]) {
    const eye = [s * 0.18, 0.2, 0.372], k = R / Math.hypot(...eye); parts.push(stand(turned([[0.058, -0.02], [0.058, 0], [0.053, 0.013], [0.04, 0.021], [0.021, 0.026], [0, 0.0275]], 22), eye.map((v) => v * k), eye)); tints.push(CLOTH);
    parts.push(stand(turned([[0.074, 0.44], [0.058, 0.456], [0.042, 0.472], [0.033, 0.495], [0.03, 0.53], [0.03, 0.655], ...arc(0, 0.655, 0.03, 20, 90, 3)], 14), [0, 0, 0], [s * 0.432, 0.902, 0])); tints.push(blue);
  }
  const head = mesh(join(parts, tints), M); head.position.y = NECK; await rest();

  // The body: a drum with soft edges and a round joint for each arm.
  const drum = turned([[0, 0.4], ...arc(R - 0.11, 0.51, 0.11, -90, 0, 7), ...arc(R - 0.06, 1.02, 0.06, 0, 90, 5), [0, 1.08]], 48);
  const list = [shaded(drum, (x, y, z) => (Math.hypot(x, z) < 0.36 && y > 1 ? 0.3 : y < 0.42 ? 0.7 : 1))], dyes = [blue];
  for (const s of [-1, 1]) { list.push(stand(turned([[0.094, -0.03], [0.094, 0.012], [0.084, 0.024], [0, 0.024]], 24), [s * R, SHOULDER[1], 0], [s, 0, 0])); dyes.push(deep); }
  // The panel lies lower than the soft rim round it, and its two buttons can be pushed.
  const at = (x, z, r, y, up, tone) => ({ hx: x, hz: z, r, y, up, tone }), bend = { segs: 5, cuts: 6 };
  list.push(wrap(moulded([at(0.246, 0.166, 0.106, -0.012, 0.3), at(0.236, 0.156, 0.096, 0.012, 0.6), at(0.222, 0.142, 0.082, 0.02, 1), at(0.21, 0.13, 0.07, 0.014, 0.6, 0.8), at(0.204, 0.124, 0.066, -0.004, 0.2, 0.5)], bend), 0.76)); dyes.push(blue);
  list.push(wrap(moulded([at(0.207, 0.127, 0.068, 0.004, 1, 0.72), at(0.19, 0.11, 0.052, 0.005, 1), at(0.12, 0.07, 0.03, 0.005, 1), at(0.05, 0.03, 0.01, 0.005, 1)], { ...bend, close: true }), 0.76)); dyes.push(CLOTH);
  for (const s of [-1, 1]) {
    const a = s * 0.096 / R, way = [Math.sin(a), 0, Math.cos(a)], foot = [way[0] * R, 0.76, way[2] * R];
    list.push(stand(turned([[0.062, 0.002], [0.06, 0.013], [0.052, 0.016], [0.046, 0.006]], 20), foot, way), stand(turned([[0.045, 0.004], [0.045, 0.03], [0.036, 0.04], [0.02, 0.043], [0, 0.044]], 20), foot, way)); dyes.push('#D8D8D2', s < 0 ? C.persimmon : C.butter);
  }
  for (const s of [-1, 1]) { list.push(boot().translate(s * 0.203, 0, 0)); dyes.push('#1E2026'); }
  // The arm that hangs is a plain round one, like the other as far as its hand.
  list.push(turned([...arc(0, 0, 0.106, -90, 0, 6), ...arc(0, 0.335, 0.117, 0, 90, 6)], 20).translate(0, -0.335, 0).rotateZ(-0.12).translate(-SHOULDER[0], SHOULDER[1], 0)); dyes.push(blue); await rest();
  const body = mesh(join(list, dyes), M); await rest();

  // The arm that holds the pole: the cloth has a sleeve round that, with a stitched seam.
  const [px, pz] = POLE, pole = turned([[0, 0.17], [0.026, 0.178], [0.032, 0.196], [0.032, TOP]], 14).translate(px, 0, pz), ball = new THREE.SphereGeometry(0.06, 18, 12).translate(px, TOP + 0.02, pz);
  const h = FLAG.half + 0.012, sleeve = turned([[0.034, -h + 0.004], [0.046, -h], [0.052, -h + 0.014], [0.052, h - 0.014], [0.046, h], [0.034, h - 0.004]], 14).translate(px, FLAG.y, pz);
  const word = lay(letters('GDSC', { size: 0.13, depth: 0.026, bevel: 0.007 }).geometry, 0.4);
  const arm = mesh(join([round(unpack(ARM, [deep, blue])).translate(...SHOULDER.map((v) => -v)), pole, ball, sleeve, pennant().translate(px + 0.03, FLAG.y, pz), word.translate(px, FLAG.y, pz)], ['#fff', '#1B1C21', C.persimmon, CLOTH, CLOTH, C.persimmon]), M); arm.position.set(...SHOULDER);
  return { head, body, arm };
}
