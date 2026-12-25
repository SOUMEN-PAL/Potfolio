// The charging cable: a moulded plug at either end, whose grip hangs down and lets the cable out through a sleeve, and the cable itself.
import { THREE, C, smooth } from '../kit.js';
import { dye, join } from './car.js';

const STRAIGHT = 0.075, BEND = 0.215, DOWN = 0.86, INK = '#2A2D34', RUBBER = '#17181C';
/** The middle of a plug, `s` from its socket: straight out along +z, then `down`. [y, z, how far down it looks] */
const middle = (s, down) => { let y = 0, z = Math.min(s, 0), a = 0; const n = Math.max(1, Math.ceil(Math.max(s, 0) / 0.01)), h = Math.max(s, 0) / n; for (let i = 0; i < n; i++) { a = down * smooth(((i + 0.5) * h - STRAIGHT) / BEND); y -= Math.sin(a) * h; z += Math.cos(a) * h; } return [y, z, down * smooth((s - STRAIGHT) / BEND)]; };
/** A skin along the plug: the profile is [s, radius] each. */
function along(profile, colour, down, sides = 14) {
  const P = [], N = [], I = [], n = profile.length;
  profile.forEach(([s, r], i) => {
    const [y, z, a] = middle(s, down), [s0, r0] = profile[Math.max(i - 1, 0)], [s1, r1] = profile[Math.min(i + 1, n - 1)], one = (x, q) => { const l = Math.hypot(x, q) || 1; return [x / l, q / l]; }, A = one(s - s0, r - r0), B = one(s1 - s, r1 - r), [ds, dr] = one(A[0] + B[0], A[1] + B[1]);
    for (let k = 0; k <= sides; k++) { const b = (k / sides) * Math.PI * 2, x = Math.cos(b), u = Math.sin(b); P.push(x * r, y + u * Math.cos(a) * r, z + u * Math.sin(a) * r); N.push(x * ds, u * Math.cos(a) * ds + Math.sin(a) * dr, u * Math.sin(a) * ds - Math.cos(a) * dr); }
    if (i) for (let k = 0; k < sides; k++) { const o = (i - 1) * (sides + 1) + k, q = o + sides + 1; I.push(o, o + 1, q, o + 1, q + 1, q); }
  });
  const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(P, 3)); g.setAttribute('normal', new THREE.Float32BufferAttribute(N, 3)); g.setIndex(I); return dye(g, colour);
}
/** Bends a part that was made straight, [x, up, s from the socket], so that it lies along the plug. */
function bent(g, down) {
  const p = g.attributes.position, n = g.attributes.normal; for (let i = 0; i < p.count; i++) { const u = p.getY(i), [y, z, a] = middle(p.getZ(i), down), c = Math.cos(a), q = Math.sin(a), v = n.getY(i), w = n.getZ(i); p.setXYZ(i, p.getX(i), y + u * c, z + u * q); n.setXYZ(i, n.getX(i), v * c - w * q, v * q + w * c); } return g;
}
const END = 0.395;
/** A plug whose mouth is at the origin and that comes out along +z. `roll` lets its grip hang to one side, `down` is how steeply. */
export function plugParts(roll = 0, down = DOWN) {
  const bump = (at, r, w = 0.011) => [[at - w, r], [at, r + 0.0085], [at + w, r]];
  const latch = bent(new THREE.CapsuleGeometry(0.021, 0.056, 4, 10).rotateX(Math.PI / 2).scale(1.3, 1, 1).translate(0, 0.08, 0.196).toNonIndexed(), down); latch.setIndex([...Array(latch.attributes.position.count).keys()]);
  return [
    along([[-0.045, 0.076], [0.012, 0.076]], INK, down),
    along([[0.004, 0.07], [0.005, 0.094], [0.016, 0.103], [0.052, 0.103], [0.063, 0.094], [0.064, 0.07]], INK, down, 20),
    along([[0.062, 0.084], [0.074, 0.095], [0.1, 0.0945], [0.125, 0.092], [0.15, 0.089], [0.175, 0.086], [0.2, 0.084], [0.225, 0.083], [0.25, 0.083], [0.265, 0.0825], [0.28, 0.079], [0.29, 0.07], [0.292, 0.055]], C.butter, down, 20),
    along([[0.284, 0.065], ...bump(0.31, 0.063), ...bump(0.337, 0.06), ...bump(0.364, 0.057), [0.39, 0.057], [END, 0.046]], RUBBER, down),
    dye(latch, C.persimmon),
  ].map((g) => g.rotateZ(roll));
}
/** Where the cable leaves a plug that sits in `o` at `at`, and which way: both as `to` turns them. */
export function leaves(o, at, to, roll = 0, down = DOWN) { const [y, z, a] = middle(END, down), p = new THREE.Vector3(0, y, z), q = new THREE.Vector3(0, y - Math.sin(a), z + Math.cos(a)); for (const v of [p, q]) v.applyAxisAngle(new THREE.Vector3(0, 0, 1), roll).add(new THREE.Vector3(...at)); to(o.localToWorld(p)); to(o.localToWorld(q)); return [p, q.sub(p).normalize()]; }

/** The cable through `points`, from sleeve to sleeve, in one piece `with` what stays where it is. `lift(by)` moves its last end, which hangs on the car, and `at(t, place, way)` tells where it runs. */
export function makeCable([a, wayA], points, [b, wayB], { r = 0.05, with: more = [] } = {}) {
  const off = (p, w, k) => p.clone().addScaledVector(w, k), firm = [-0.12, -0.05, 0.01], rough = new THREE.CatmullRomCurve3([off(a, wayA, 0.07), ...points, off(b, wayB, 0.07)], false, 'centripetal').getSpacedPoints(34), low = Math.min(...points.map((p) => p.y)), mid = new THREE.Vector3();
  for (let k = 0; k < 3; k++) for (let i = 2; i < 33; i++) { rough[i].lerp(mid.addVectors(rough[i - 1], rough[i + 1]).multiplyScalar(0.5), 0.6); rough[i].y = Math.max(low, rough[i].y); } // it is stiff, so it has no kinks, and lies on the ground
  const curve = new THREE.CatmullRomCurve3([...firm.map((k) => off(a, wayA, k)), ...rough, ...firm.reverse().map((k) => off(b, wayB, k))], false, 'centripetal'), SEG = 84, SIDES = 10;
  const g = join([dye(new THREE.TubeGeometry(curve, SEG, r, SIDES), RUBBER), ...more]), p = g.attributes.position, still = p.array.slice(), q = new THREE.Vector3(), weight = (t) => smooth((t - 0.68) / 0.26); let by = 0;
  return {
    geometry: g,
    lift(y) { if (Math.abs(y) < 1e-4) y = 0; if (y === by) return; by = y; for (let i = Math.floor(SEG * 0.68); i <= SEG; i++) { const k = weight(i / SEG) * y; for (let j = i * (SIDES + 1); j < (i + 1) * (SIDES + 1); j++) p.array[j * 3 + 1] = still[j * 3 + 1] + k; } p.needsUpdate = true; },
    at(t, place, way) { curve.getPointAt(t, place); curve.getPointAt(Math.min(1, t + 0.004), q); if (t > 0.996) curve.getPointAt(0.99, way), way.subVectors(place, way); else way.subVectors(q, place); way.normalize(); place.y += weight(t) * by; },
  };
}
/** The charge that runs along: a round band that lies around the cable, along y. */
export const band = () => new THREE.LatheGeometry([[0.047, -0.04], [0.058, -0.04], [0.066, -0.028], [0.069, 0], [0.066, 0.028], [0.058, 0.04], [0.047, 0.04]].map(([x, y]) => new THREE.Vector2(x, y)), 16);
