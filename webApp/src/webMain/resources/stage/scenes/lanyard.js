// What the staff badge in Apps hangs by: the peg, the woven lanyard, the crimp that holds its two ends, and the swivel hook that goes
// through the badge's slot. The hook and the crimp are sculpted in Blender (hook-shape.js, by scripts/badge/hook.py), and so
// is the weave (weave.js, by scripts/badge/weave.py).
//
// It is a real chain, and each link is held by the next: the hook goes round the bar over the slot and leans in it as far as the slot
// lets it; the eye turns in the hook's collar; the crimp slides on the eye's bow, and tips over it; the ribbon takes up the rest.
import * as KIT from '../kit.js';
import { THREE, C, lerp, smooth, damp, canvasTex } from '../kit.js';
import { unroll } from '../clay.js';
import { turned, moulded, join } from '../moulded.js';
import { mergeGeometries } from '../three/BufferGeometryUtils.js';
import { STEEL, screw } from './badge.js';
import { brushed, PARTS } from './metal-paper.js';
import { HOOK, GATE, KNOB, EYE, CRIMP } from './hook-shape.js';
import { WEAVE } from './weave.js';

const PI = Math.PI, RED = ['#9E260B', C.persimmon], INK = ['#0F1013', '#3B3E43'];
// As sculpted, all counted up from the joint at y = 0, where the string of the physics ends: the middle of the hook where it lies in the slot, how high the eye's bow is and
// its radius, and how far down in the crimp the ribbon ends.
const LOW = -0.299, BAR = 0.488, BOW = 0.4, END = 0.655;
/** How the hook stands in the slot: askew, so that one sees that it is a hook, on either side of the badge. */
const ASKEW = Math.tan(0.38);
// The ribbon: how many pieces it has, how wide it is, half how thick, and the thicker roll along its edges. A stitch of the weave is ST wide and high.
const ROWS = 40, HALF = 0.18, THICK = 0.0165, ROLL = 0.026, ST = 0.03, TILE = 8, COLS = 24, HIGH = 40;

/** The sculpting only wrote down one side of what mirrors itself. This adds the other. */
function whole(g, ...axes) {
  for (const i of axes) {
    const n = g.attributes.position.count, f = g.index.array, m = f.length, index = new Uint16Array(m * 2);
    for (const k of ['position', 'normal', 'color']) { const a = g.attributes[k].array, b = new Float32Array(a.length * 2); b.set(a); b.set(a, a.length); if (k !== 'color') for (let q = a.length + i; q < b.length; q += 3) b[q] = -b[q]; g.setAttribute(k, new THREE.BufferAttribute(b, 3)); }
    index.set(f); for (let q = 0; q < m; q += 3) { index[m + q] = f[q] + n; index[m + q + 1] = f[q + 2] + n; index[m + q + 2] = f[q + 1] + n; } g.setIndex(new THREE.BufferAttribute(index, 1));
  }
  return g;
}
const solid = (g, m) => { const o = new THREE.Mesh(g, m); o.castShadow = o.receiveShadow = true; return o; };

/** The peg on its plate: a thick mushroom, and a plate with soft edges and one of the badge's screws, a size larger. */
export function makePeg({ skins, steel }) {
  const g = new THREE.Group(), dome = [], edge = [], n = 14; for (let i = 0; i <= n; i++) { const a = (i / n) * PI / 2; dome.push([0.4 * Math.cos(a) ** 0.62, 0.05 + 0.125 * Math.sin(a) ** 0.8]); }
  for (let i = -1; i <= 8; i++) { const a = Math.max(0, i / 8) * PI / 2, o = 0.06 * (1 - Math.cos(a)); edge.push({ hx: 0.43 - o, hz: 0.6 - o, r: 0.3 - o, y: i < 0 ? -0.08 : 0.02 + 0.06 * Math.sin(a), up: Math.sin(a) }); }
  const plate = moulded(edge, { segs: 14, close: true }).rotateX(PI / 2).translate(0, -0.12, -0.86), head = turned([[0.15, -0.13], [0.33, -0.15], [0.36, -0.143], [0.385, -0.118], [0.397, -0.08], [0.4, -0.04], ...dome.slice(0, -1), [0, 0.175]], 64).rotateX(PI / 2).translate(0, 0, 0.3), stem = new THREE.CylinderGeometry(0.16, 0.2, 0.95, 36).rotateX(PI / 2).translate(0, 0, -0.38);
  const parts = [skins.lay(join([plate], [C.chalk]), 'chalk'), skins.lay(join([stem, head], ['#F04A28', '#FA4A20']), 'rubber')];
  g.add(solid(mergeGeometries(parts), skins.solids()), solid(screw(0, 0.14).translate(0, -1.29, -0.126).scale(1.4, 1.4, 1.4).translate(0, -0.56, -0.796), steel)); return g; // its other screw is behind the head
}

/** The crimp, with a button on either side out of which Pip looks. */
function sleeve() {
  const button = () => [turned([[0.0575, 0], [0.0575, 0.012], [0.052, 0.0185], [0.038, 0.0235], [0.02, 0.0262], [0, 0.027]], 28).rotateX(PI / 2), ...[-1, 1].map((s) => new THREE.SphereGeometry(1, 12, 8).scale(0.0098, 0.0178, 0.006).translate(s * 0.0185, 0.0085, 0.0252))].map((g) => g.translate(0, 0.613, 0.093));
  return join([whole(unroll(CRIMP, INK), 0, 2), ...button(), ...button().map((g) => g.rotateY(PI))], ['#FFFFFF', ...Array(2).fill([C.persimmon, '#0B0C0E', '#0B0C0E']).flat()]);
}

/** The colours of the ribbon, stitch by stitch: its outer face, and to the right of that its inner one. It begins in the crimp, at the foot. */
function pattern() {
  const P = 12, W = COLS * P, H = HIGH * P; let seed = 7; const some = () => (seed = (seed * 16807) % 2147483647) / 2147483647, c = new THREE.Color();
  return canvasTex(W, H, (g) => {
    for (let i = 0; i < COLS; i++) for (let j = -1; j <= HIGH; j++) {
      const inner = i > 11, k = i % 12, far = Math.floor(Math.abs(k - 5.5)), arrow = far < 4 && j > 7.5 && (j + far + 9) % 10 < 4, roll = k < 1 || k > 10; // arrows up the middle
      c.set(arrow ? (inner ? '#F58A1E' : C.persimmon) : roll ? '#F59E05' : inner ? '#F5A80C' : '#FFB70C').multiplyScalar(0.95 + 0.08 * some()); g.fillStyle = `#${c.getHexString()}`;
      const x = i * P, y = H - j * P, s = (i % 2 ? 1 : -1) * P * 0.35; g.beginPath(); g.moveTo(x, y + s); g.lineTo(x + P + 0.5, y - s); g.lineTo(x + P + 0.5, y - s - P - 1); g.lineTo(x, y + s - P - 1); g.fill(); // a stitch leans, as it does in the weave
    }
    // The box that is sewn through both ends, with a cross in it.
    const [l, r, b, t] = [2, 10, 3.3, 7.1].map((v, i) => (i < 2 ? v * P : H - v * P)), sew = (x0, y0, x1, y1) => {
      const d = Math.hypot(x1 - x0, y1 - y0), n = Math.max(2, Math.round(d / 12)), ux = (x1 - x0) / d, uy = (y1 - y0) / d, L = d / n;
      for (const [w, off, ink] of [[6, 1.3, 'rgba(110,42,0,.5)'], [3.8, 0, '#FFF3DC']]) { g.lineCap = 'round'; g.lineWidth = w; g.strokeStyle = ink; for (let i = 0; i < n; i++) { g.beginPath(); g.moveTo(x0 + ux * (i * L + 2.6), y0 + uy * (i * L + 2.6) + off); g.lineTo(x0 + ux * ((i + 1) * L - 2.6), y0 + uy * ((i + 1) * L - 2.6) + off); g.stroke(); } }
    };
    for (const o of [0, 12 * P]) for (const [a, e, f, h] of [[l, b, r, t], [l, t, r, b], [l, b, r, b], [l, t, r, t], [l, b, l, t], [r, b, r, t]]) sew(a + o, e, f + o, h);
  });
}
/** Woven cloth: the picture says which way each yarn faces in red and green, and in blue how light it is. */
async function cloth() {
  const m = new THREE.MeshStandardMaterial({ map: pattern(), roughness: 0.92, vertexColors: true }), im = new Image(); m.map.wrapS = THREE.RepeatWrapping; im.src = WEAVE;
  try { await im.decode(); } catch { return m; } // Then it is smooth.
  const t = m.normalMap = new THREE.Texture(im); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.anisotropy = 8; t.repeat.set(COLS / TILE, HIGH / TILE); t.needsUpdate = true; m.normalScale.set(0.75, 0.75);
  m.onBeforeCompile = (s) => {
    s.fragmentShader = s.fragmentShader.replace('#include <color_fragment>', '#include <color_fragment>\n{ float w = texture2D( normalMap, vNormalMapUv ).b; diffuseColor.rgb *= mix( vec3( 0.42, 0.28, 0.18 ), vec3( 0.98, 1.0, 0.9 ), smoothstep( 0.05, 0.8, w ) ); }')
      .replace('#include <normal_fragment_maps>', THREE.ShaderChunk.normal_fragment_maps.replaceAll('.xyz * 2.0 - 1.0;', '.xyz * 2.0 - 1.0; mapN.z = sqrt( max( 0.08, 1.0 - dot( mapN.xy, mapN.xy ) ) );'));
  };
  m.customProgramCacheKey = () => 'lanyard'; return m;
}
/** What the ribbon looks like cut through: across, up, the way it faces (across, up), the column of the weave (they go all the way round), how light. Flat, with a roll along either edge. */
const CUT = (() => {
  const out = [], n = 6, mid = HALF - ROLL, a0 = PI - Math.asin(THICK / ROLL), foot = mid + Math.cos(a0) * ROLL, k = 6 / HALF, side = (s) => { for (let i = 0; i <= n; i++) { const a = lerp(a0, -a0, i / n), up = Math.sin(a); out.push([(mid + Math.cos(a) * ROLL) * s, up * ROLL * s, Math.cos(a) * s, up * s, (s > 0 ? 12 : 24) + (i / n - 0.5) * 2 * (6 - foot * k), 0.6 + 0.4 * Math.sin((i / n) * PI) ** 0.5]); } };
  out.push([-foot, THICK, 0, 1, 6 - foot * k, 0.82], [0, THICK, 0, 1, 6, 1], [foot, THICK, 0, 1, 6 + foot * k, 0.82]); side(1); out.push([foot, -THICK, 0, -1, 18 - foot * k, 0.82], [0, -THICK, 0, -1, 18, 1], [-foot, -THICK, 0, -1, 18 + foot * k, 0.82]); side(-1); return out;
})();

/** The lanyard with its crimp and hook. `pose` hangs all of it between the peg and the badge; `at(list, f)` is the way of the physics' string, `n` how many points it has. */
export async function makeLanyard({ skins, steel }, rest) {
  const g = new THREE.Group(), hook = new THREE.Group(), eye = solid(brushed(KIT, whole(unroll(EYE, STEEL), 0, 2), PARTS.EYE), steel), crimp = solid(skins.lay(sleeve(), 'rubber'), skins.solids()); await rest();
  { const a = [brushed(KIT, whole(unroll(HOOK, STEEL), 2), PARTS.HOOK), brushed(KIT, whole(unroll(GATE, STEEL), 2), PARTS.GATE)]; hook.add(solid(mergeGeometries(a), steel), solid(skins.lay(whole(unroll(KNOB, RED), 2), 'rubber'), skins.solids())); a.forEach((x) => x.dispose()); } await rest();
  const K = CUT.length, per = (ROWS + 1) * K, pos = new Float32Array(per * 6), nor = new Float32Array(per * 6), uv = new Float32Array(per * 4), tone = new Float32Array(per * 6), index = [], geo = new THREE.BufferGeometry();
  for (let s = 0; s < 2; s++) for (let j = 0; j <= ROWS; j++) for (let k = 0; k < K; k++) {
    const i = s * per + j * K + k, u = j / ROWS, dark = CUT[k][5] * lerp(1, 0.42, smooth((u - 0.93) / 0.05)); tone.fill(dark, i * 3, i * 3 + 3); uv[i * 2] = CUT[k][4] / COLS; // darker where it goes into the crimp
    if (j < ROWS && ![2, K / 2 - 1, K / 2 + 2, K - 1].includes(k)) index.push(i, i + 1, i + K, i + 1, i + K + 1, i + K);
  }
  geo.setIndex(index); for (const [k, a, w] of [['position', pos, 3], ['normal', nor, 3], ['uv', uv, 2], ['color', tone, 3]]) geo.setAttribute(k, new THREE.BufferAttribute(a, w));
  const ribbon = solid(geo, await cloth()); ribbon.frustumCulled = false; hook.matrixAutoUpdate = eye.matrixAutoUpdate = crimp.matrixAutoUpdate = false; g.add(ribbon, hook, eye, crimp);

  const v = () => new THREE.Vector3(), [X, Y, Z, d, h, way, side, end, slip, from, to, p, q] = Array.from({ length: 13 }, v), M = new THREE.Matrix4(), B = new THREE.Matrix4(), Q = new THREE.Quaternion(), P = Array.from({ length: ROWS + 1 }, v), T = Array.from({ length: ROWS + 1 }, v), S = Array.from({ length: ROWS + 1 }, v), H = Array.from({ length: ROWS + 1 }, v), was = { len: 0, end: v() }; let wind = null, aim = 0, spin = 0, last = 0, long = 0;
  /** Sets a matrix from the way a thing's height goes (Y) and roughly its width (X). */
  const stand = (m) => { X.addScaledVector(Y, -X.dot(Y)).normalize(); Z.crossVectors(X, Y); return m.makeBasis(X, Y, Z); };
  return Object.assign(g, {
    /** Where the ribbon goes into the crimp, seen from the joint. */ mouth: v().set(0, END, 0),
    /** The badge has another place all at once, and nothing swings over to it: the next pose is as the first. */ anew() { wind = null; aim = spin = was.len = 0; },
    pose({ joint, badge, lean, turn, cx, cy, at, n, len, dt }) {
      if (len !== long) { long = len; for (let i = 0; i < per * 2; i++) uv[i * 2 + 1] = ((1 - (Math.floor(i / K) % (ROWS + 1)) / ROWS) * (len - END)) / ST / HIGH; geo.attributes.uv.needsUpdate = true; }
      const first = wind === null; wind = first ? turn : damp(wind, turn, 7, dt); // the ribbon follows the badge a little late: meanwhile the eye turns in the collar
      const F = (n - 1) * (1 - END / len), f0 = Math.max(0, F - 0.1); d.set(at(cx, f0) - at(cx, F + 0.1), at(cy, f0) - at(cy, F + 0.1), 0).normalize(); // the way the string leaves the badge
      const off = Math.atan2(-d.x, d.y) - lean, fold = Math.abs(Math.atan2(Math.sin(off), Math.cos(off))), back = smooth((fold - 0.5) / 1.1), close = smooth((1 - Math.hypot(joint.x, joint.y)) / 0.5) * smooth(joint.z / 0.5), bent = Math.max(back, close); d.z = -0.95 * bent; d.normalize(); // doubled back or close before the peg, it goes behind the badge

      // The hook, as the badge sees it. It leans after the string, and turns straight as it does, or it would jam in the slot.
      h.copy(d).applyQuaternion(Q.copy(badge).invert()); Y.set(0.6 * h.x, 1, 0.09 * h.z).normalize(); X.set(-((ASKEW ** -3 + Math.abs(15 * Y.x) ** 3) ** (-1 / 3)), 0, 1); stand(M);
      p.set(0, LOW, 0).applyMatrix4(M); M.setPosition(-p.x, LOW - p.y - 0.006 - 0.02 * Math.abs(Y.x) - 0.17 * Math.abs(Y.z), -p.z); hook.matrix.copy(B.makeRotationFromQuaternion(badge).setPosition(joint)).multiply(M);

      // The eye turns with the ribbon, and the crimp follows the string: a little along the bow, and as far as it likes over it.
      Y.setFromMatrixColumn(hook.matrix, 1); X.set(Math.cos(lean) * Math.cos(wind), Math.sin(lean) * Math.cos(wind), -Math.sin(wind)); stand(M);
      { const x = d.dot(X), z = d.dot(Z); aim = damp(aim, z ? Math.atan(x / z) * smooth((Math.abs(x) - 0.15) / 0.3) * smooth(Math.abs(z) / 0.2) : 0, 9, dt); X.multiplyScalar(Math.cos(aim)).addScaledVector(Z, -Math.sin(aim)); } // pulled hard along the bow, it turns until the crimp can tip over it
      stand(eye.matrix).setPosition(p.setFromMatrixPosition(hook.matrix));
      const tip = -0.09 * Math.tanh(4 * d.dot(X)), over = Math.atan2(d.dot(Z), 0.15 + 0.425 * (1 + d.dot(Y)));
      crimp.matrix.copy(eye.matrix).multiply(M.makeTranslation(0, BAR - BOW, 0)).multiply(M.makeRotationZ(tip)).multiply(M.makeTranslation(0, BOW, 0)).multiply(M.makeRotationX(over)).multiply(M.makeTranslation(0, -BAR, 0));

      // The ribbon's middle: the string, drawn to where the crimp holds it and the way the crimp holds it.
      const L = len - END, line = (u, o) => o.set(at(cx, u * F), at(cy, u * F) + (1 - u) * 0.04, -0.13 * (1 - u) + joint.z * smooth(u) - 0.5 * back * smooth(u * 1.6));
      g.mouth.copy(end.set(0, END, 0).applyMatrix4(crimp.matrix)).sub(joint); way.setFromMatrixColumn(crimp.matrix, 1); line(1, p); line(0.98, q); end.sub(p); slip.copy(p).sub(q).multiplyScalar(-50).addScaledVector(way, -L).sub(end);
      p.copy(g.mouth).add(joint); X.setFromMatrixColumn(crimp.matrix, 0); Z.setFromMatrixColumn(crimp.matrix, 2);
      // Hanging loose, it takes the short way to the peg. With the crimp up beside the peg's head that would be over the top of it, where the canvas ends: then it hangs down before the head, and goes round below.
      const low = bent * smooth((p.y + 0.05) / 0.25) * smooth((0.85 - Math.abs(p.x)) / 0.35), r0 = 0.5 / (Math.hypot(p.x, p.y) || 1); from.set(p.x * r0, p.y * r0 + 0.04, -0.13).lerp(q.set(p.x * 0.3, -1.1, -0.13), low); to.copy(p).addScaledVector(way, 0.45).lerp(q.set(p.x, -0.6, 0.56), low);
      let late = false; const clear = (o, u, s) => { // it goes round the peg's head, which is taken for a thick disc with a round rim, and round the crimp, not through them
        const r = Math.hypot(o.x, o.y) || 1, a = Math.max(0.001, r - 0.3), h = o.z - 0.31, b = Math.sign(h) * Math.max(0, Math.abs(h) - 0.06), f = Math.hypot(a, b), wide = 0.1 + (0.03 + Math.hypot(HALF * bent * (1 - 0.85 * low), lerp(0.215, ROLL, Math.min(1, u / 0.86)))) * smooth(s / 0.3); if (f < wide && !late) { const k = wide / f - 1; o.x += (o.x / r) * a * k; o.y += (o.y / r) * a * k; o.z += b * k; }
        q.copy(o).sub(p).addScaledVector(way, 0.1); const y = q.dot(way), z = q.dot(Z), need = Math.min(0.36, 0.1 + 0.95 * s) * smooth((1 - Math.abs(q.dot(X))) / 0.25), far = Math.hypot(y, z) || 1; if (far < need) o.addScaledVector(way, y * (need / far - 1)).addScaledVector(Z, z * (need / far - 1));
      };
      for (let j = 0; j <= ROWS; j++) {
        const u = j / ROWS, w = 1 - u, s = w * L, o = line(u, P[j]).addScaledVector(end, u).addScaledVector(slip, u * u * (u - 1)), most = 0.02 + 2 * s * s;
        if (bent > 0) o.lerp(q.set(0, 0.04, -0.13).multiplyScalar(w * w * w).addScaledVector(from, 3 * w * w * u).addScaledVector(to, 3 * w * u * u).addScaledVector(p, u * u * u), bent);
        o.lerp(q.copy(p).addScaledVector(way, s), smooth((u - lerp(lerp(0.82, 0.5, bent), 0.86, low)) / lerp(lerp(0.11, 0.4, bent), 0.1, low))); // where it is sewn it is stiff
        q.copy(o).sub(p); const x = q.dot(X); if (j < ROWS) o.addScaledVector(X, most * Math.tanh(x / most) - x); // it bends over its face, never over its edge
        clear(o, u, s);
      }
      const soften = (times) => { while (times--) for (let j = 1; j < ROWS; j++) { const o = P[j], u = j / ROWS, s = (1 - u) * L; q.copy(P[j - 1]).add(P[j + 1]).multiplyScalar(0.5); o.lerp(q, 0.6 * smooth((s - 0.12) / 0.14)); clear(o, u, s); } }; soften(10); // webbing bends in a bow, not in a corner
      // From one side of the peg to the other is a way for it: it swings over there, before the peg if need be, and isn't there at once.
      if (long === was.len) for (let j = 1; j < ROWS; j++) { const u = j / ROWS; q.copy(P[j]).sub(H[j]).addScaledVector(p, -u).addScaledVector(was.end, u); const far = q.length(), most = 3.5 * dt; if (far > most) { late = true; P[j].addScaledVector(q, -(1 - most / far) * damp(1, 0, 16, dt) * smooth((1 - u) * L / 0.3)); } }
      was.len = long; was.end.copy(p); P.forEach((o, j) => H[j].copy(o)); if (late) soften(3);
      for (let j = 0; j <= ROWS; j++) T[j].copy(P[Math.min(ROWS, j + 1)]).sub(P[Math.max(0, j - 1)]).normalize(); T[ROWS].copy(way).negate(); for (let j = 28; j < ROWS; j++) T[j].addScaledVector(X, -T[j].dot(X) * smooth((j - 27) / 6)).normalize(); // near the crimp it keeps as level as the crimp
      // Which way it is wide: as the crimp is, carried up along it without a twist. What it is off by at the peg, over which it lies flat, is its winding.
      S[ROWS].setFromMatrixColumn(crimp.matrix, 0); for (let j = ROWS - 1; j >= 0; j--) S[j].copy(S[j + 1]).addScaledVector(T[j], -S[j + 1].dot(T[j])).normalize();
      side.set(0, 0, 1).addScaledVector(T[0], -T[0].z).normalize(); q.crossVectors(S[0], side); const raw = Math.atan2(-q.dot(T[0]), S[0].dot(side)), due = -PI / 2 - wind - aim, near = due + Math.atan2(Math.sin(raw - due), Math.cos(raw - due));
      if (!first && Math.abs(near - last) > PI) spin += last > near ? 1 : -1; last = near; spin = damp(spin, 0, 5, dt); const twist = near + spin * 2 * PI; // doubled back it may go round either way: it then turns over, and doesn't jump
      for (let j = 0; j <= ROWS; j++) {
        const u = j / ROWS, a = -twist * (1 - smooth(u / 0.86)), t = T[j], s = S[j], ca = Math.cos(a), sa = Math.sin(a), gap = lerp(0.215, ROLL + 0.0005, Math.min(1, u / 0.86)), c = P[j];
        q.crossVectors(t, s); const wx = s.x * ca + q.x * sa, wy = s.y * ca + q.y * sa, wz = s.z * ca + q.z * sa, mx = wy * t.z - wz * t.y, my = wz * t.x - wx * t.z, mz = wx * t.y - wy * t.x; // along its width, and the way it faces
        for (let o = 0; o < 2; o++) { const e = o ? -1 : 1; let i = (o * per + j * K) * 3; for (const [x, y, nx, ny] of CUT) { const r = (y + gap) * e, w = x * e; pos[i] = c.x + wx * w + mx * r; pos[i + 1] = c.y + wy * w + my * r; pos[i + 2] = c.z + wz * w + mz * r; nor[i] = (wx * nx + mx * ny) * e; nor[i + 1] = (wy * nx + my * ny) * e; nor[i + 2] = (wz * nx + mz * ny) * e; i += 3; } }
      }
      geo.attributes.position.needsUpdate = geo.attributes.normal.needsUpdate = true; hook.matrixWorldNeedsUpdate = eye.matrixWorldNeedsUpdate = crimp.matrixWorldNeedsUpdate = true;
    },
  });
}
