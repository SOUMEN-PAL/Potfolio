// The gull of the lighthouse, sculpted in Blender (gull-shape.js, by scripts/gull/sculpt.py): what he is made of, and his joints.
// What he does all day is in lighthouse.js.
import { THREE, clamp, lerp, smooth, whole, bytes, mesh } from '../kit.js';
import { unpack } from '../clay.js';
import { mergeGeometries } from '../three/BufferGeometryUtils.js';
import { BODY, BILL, FOOT, WING, JOINT } from './gull-shape.js';

const V = THREE.Vector3, TAU = Math.PI * 2;
// From the depth of a fold to the open light.
const WHITE = ['#E3A878', '#FFFDF8'], GREY = ['#5D6C98', '#A9B5CA'], RED = ['#8E1604', '#FF4A20'], DARK = ['#08090C', '#24262E'], YOLK = '#FFC42E', INK = '#0C0D11', LID = ['#B9BFDC', '#F1F2FA'];
/** Where his head turns, and from there an eye: how far out, up and forward. */
const NECK = [0, 0.8, 0.25], EYE = [0.112, 0.175, 0.135], EYE_R = 0.067;

/** The same thing on the other side. */
const flip = (g) => {
  const o = g.clone(), turn = (a) => { for (let i = 0; i < a.array.length; i += 3) a.array[i] *= -1; }, ix = o.index.array;
  for (const n of ['position', 'normal']) { turn(o.attributes[n]); o.morphAttributes[n]?.forEach(turn); } for (let i = 0; i < ix.length; i += 3) { const a = ix[i]; ix[i] = ix[i + 1]; ix[i + 1] = a; } return o;
};
const both = (half) => mergeGeometries([half, flip(half)]);
/** One colour all over, or from one to another by height. */
const dyed = (g, hex, to = null, from = 0, till = 1) => {
  g.deleteAttribute('uv'); const p = g.attributes.position, c = new Float32Array(p.count * 3), a = new THREE.Color(hex), b = new THREE.Color(to ?? hex), m = new THREE.Color(); for (let i = 0; i < p.count; i++) m.lerpColors(a, b, smooth((p.getY(i) - from) / (till - from))).toArray(c, i * 3);
  g.setAttribute('color', new THREE.BufferAttribute(c, 3)); return g;
};
/** A round spot on a ball around the middle, `wide` as an angle, facing `way`. */
const spot = (r, wide, way, hex, seg = 18) => dyed(new THREE.SphereGeometry(r, seg, 4, 0, TAU, 0, wide), hex).applyQuaternion(new THREE.Quaternion().setFromUnitVectors(new V(0, 1, 0), way.normalize()));

/** The right wing: spread, and what is added to fold it or to bend its tip up. */
function wing() {
  const { corners: n, step } = WING, g = new THREE.BufferGeometry(), ix = whole(WING.faces), index = new Uint16Array(ix.length); let top = 0; ix.forEach((d, i) => { index[i] = top - d; if (index[i] >= top) top = index[i] + 1; });
  const read = (s) => { const d = whole(s), P = new Float32Array(n * 3); for (let c = 0; c < 3; c++) for (let i = 0, v = 0; i < n; i++) { v += d[c * n + i]; P[i * 3 + c] = v * step; } return P; };
  const pose = (P) => { const q = new THREE.BufferGeometry(); q.setIndex(new THREE.BufferAttribute(index, 1)); q.setAttribute('position', new THREE.BufferAttribute(P, 3)); q.computeVertexNormals(); return [P, q.attributes.normal.array]; };
  const open = pose(read(WING.at)), shut = pose(read(WING.fold)), up = open[0].slice(); for (let i = 0; i < up.length; i += 3) { const u = clamp((up[i] + 0.1) / 1.25); up[i] -= 0.06 * u ** 3; up[i + 1] += 0.3 * u * u; }
  const add = (b) => b.map((a, k) => new THREE.BufferAttribute(a.map((x, i) => x - open[k][i]), 3)), more = [add(shut), add(pose(up))];
  const s = bytes(WING.dark), hue = bytes(WING.hue), dyes = [GREY, DARK].map((c) => c.map((h) => new THREE.Color(h))), C = new Float32Array(n * 3), c = new THREE.Color(); for (let i = 0; i < n; i++) c.lerpColors(...dyes[hue[i]], smooth(clamp((s[i] / 252 - 0.1) / 0.6))).toArray(C, i * 3);
  g.setIndex(new THREE.BufferAttribute(index, 1)); g.setAttribute('position', new THREE.BufferAttribute(open[0], 3)); g.setAttribute('normal', new THREE.BufferAttribute(open[1], 3)); g.setAttribute('color', new THREE.BufferAttribute(C, 3));
  g.morphAttributes.position = more.map((m) => m[0]); g.morphAttributes.normal = more.map((m) => m[1]); g.morphTargetsRelative = true; return g;
}

/**
 * He stands on y = 0, faces +z and is 1.14 high. What moves: `bod` is all but his feet, and `headP` turns his face in it (then call `bend`, and the neck follows);
 * `lid` turns both eyelids: 0 is half shut, 1.5 shut; `feet` swing back at the hips. A wing is spread or folded by its `morphTargetInfluences`:
 * the first is how far it is folded, the second lifts its tip. `rest` and `at` are how and where a folded one has its joint.
 */
export async function gullModel(rest = () => {}) {
  const vinyl = new THREE.MeshPhysicalMaterial({ vertexColors: true, roughness: 0.66, emissive: '#FFD2B0', emissiveIntensity: 0.16 }), bod = new THREE.Group(), headP = new THREE.Group(), feet = new THREE.Group(); headP.rotation.order = 'YXZ'; bod.add(headP); headP.position.set(...NECK);
  // Light gets into soft vinyl: it glows a little in its own colour. And no corner looks away from the eye, or his sheen draws a dark line round him.
  vinyl.onBeforeCompile = (s) => { s.fragmentShader = s.fragmentShader.replace('#include <emissivemap_fragment>', 'totalEmissiveRadiance*=vColor.rgb;').replace('#include <normal_fragment_begin>', '#include <normal_fragment_begin>\n{vec3 e=normalize(vViewPosition);normal=normalize(normal+e*max(0.,.25-dot(normal,e)));nonPerturbedNormal=normal;}'); };
  // One skin from tail to crown. Turning the head turns the neck a little more at every step up, so nothing shows where it ends.
  const half = unpack(BODY, WHITE); await rest(); const grey = unpack(BODY, GREY).attributes.color.array; bytes(BODY.hue).forEach((on, i) => { if (on) half.attributes.color.array.set(grey.subarray(i * 3, i * 3 + 3), i * 3); }); await rest(); const geo = both(half), p = geo.attributes.position, STEPS = 6, si = new Uint16Array(p.count * 4), sw = new Float32Array(p.count * 4);
  for (let i = 0; i < p.count; i++) { const w = smooth((p.getY(i) + 0.5 * (p.getZ(i) - NECK[2]) - 0.68) / 0.17) * STEPS, k = Math.min(STEPS - 1, Math.floor(w)); si[i * 4] = k; si[i * 4 + 1] = k + 1; sw[i * 4] = 1 - (w - k); sw[i * 4 + 1] = w - k; }
  geo.setAttribute('skinIndex', new THREE.BufferAttribute(si, 4)); geo.setAttribute('skinWeight', new THREE.BufferAttribute(sw, 4)); await rest();
  const skin = new THREE.SkinnedMesh(geo, vinyl), bones = Array.from({ length: STEPS + 1 }, () => new THREE.Bone()); skin.castShadow = skin.receiveShadow = true; skin.frustumCulled = false; bones.forEach((b) => { b.position.set(...NECK); skin.add(b); }); bod.add(skin); skin.updateMatrixWorld(true); skin.bind(new THREE.Skeleton(bones));
  const full = new THREE.Quaternion(), bend = () => { full.setFromEuler(headP.rotation); for (let i = 0; i <= STEPS; i++) { bones[i].quaternion.identity().slerp(full, i / STEPS); bones[i].position.y = lerp(NECK[1], headP.position.y, i / STEPS); } lash.visible = lid.rotation.x > 1.1; };
  // His face: the bill, and yellow eyes that have seen enough notifications.
  const parts = [both(unpack(BILL, RED)).translate(...NECK.map((a) => -a))], lids = [], lashes = [];
  for (const s of [-1, 1]) {
    const at = [s * EYE[0], EYE[1], EYE[2]], way = new V(s * 0.3, -0.02, 1).normalize();
    parts.push(dyed(new THREE.SphereGeometry(EYE_R, 24, 16), YOLK).translate(...at), spot(EYE_R + 0.0012, 0.62, way.clone(), INK, 24).translate(...at), spot(EYE_R + 0.0022, 0.17, way.clone().add(new V(-0.24, -0.02, 0)), '#FFFFFF', 12).translate(...at));
    // A lid is a thick, puffy shell with a level edge: he is bored, not cross.
    const o = EYE_R + 0.02, i = EYE_R + 0.002, line = []; for (let k = 0; k <= 9; k++) { const a = (k / 9) * Math.PI / 2; line.push(new THREE.Vector2(Math.sin(a) * o, Math.cos(a) * o)); } for (let k = 1; k <= 5; k++) { const a = (k / 5) * Math.PI; line.push(new THREE.Vector2((o + i) / 2 + Math.cos(a) * (o - i) / 2, -Math.sin(a) * (o - i) / 2)); }
    lids.push(dyed(new THREE.LatheGeometry(line.reverse(), 26), ...LID, -0.012, 0.03).translate(at[0], 0, 0));
    // Shut, it has a line of lashes. `bend` hides them while he looks, or they are eyebrows, and worried ones.
    const lash = Array.from({ length: 9 }, (_, k) => { const t = k / 4 - 1, h = -0.42 + 0.3 * t * t, r = o + 0.0015; return new V(Math.sin(t * 0.72) * Math.cos(h) * r, Math.sin(h) * r, Math.cos(t * 0.72) * Math.cos(h) * r); });
    lashes.push(dyed(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(lash), 16, 0.0052, 6), INK).rotateY(s * 0.42).rotateX(-1.5).translate(at[0], 0, 0));
  }
  await rest(); headP.add(mesh(mergeGeometries(parts), vinyl)); const lid = mesh(mergeGeometries(lids), vinyl, { cast: false }); lid.position.set(0, EYE[1], EYE[2]); headP.add(lid); const lash = mesh(mergeGeometries(lashes), vinyl, { cast: false }); lid.add(lash); await rest();
  const foot = unpack(FOOT, RED).rotateY(0.22).translate(0.12, -0.2, 0.05); feet.add(mesh(both(foot), vinyl, { cast: false })); feet.position.y = 0.2; await rest();
  const right = wing(), turn = new THREE.Quaternion().setFromRotationMatrix(new THREE.Matrix4().makeBasis(...['x', 'y', 'z'].map((k) => new V(...JOINT[k])))); await rest();
  // Folded, he holds them a little off his sides, like the planks of a wind-up toy: they hang from the shoulder, elbows out.
  const out = new THREE.Quaternion().setFromAxisAngle(new V(0, 0, 1), 0.5), lifted = out.clone().multiply(turn), shoulder = new V(0.27, 0.74, 0), held = (p) => p.sub(shoulder).applyQuaternion(out).add(shoulder);
  const wings = [1, -1].map((s) => { const w = mesh(s > 0 ? right : flip(right), vinyl); w.frustumCulled = false; bod.add(w); return { w, s, at: held(new V(...JOINT.at)).multiply(new V(s, 1, 1)), rest: s > 0 ? lifted : new THREE.Quaternion(lifted.x, -lifted.y, -lifted.z, lifted.w) }; });
  return { bod, headP, lid, feet, wings, bend, free: () => skin.skeleton.dispose() };
}
