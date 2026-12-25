// The cat of the EV app's charging notification, as its character sheet has it: one white eye, and one lime eye on its left.
// Body, head and all their poses are sculpted in Blender (cat-shape.js, by scripts/cat/sculpt.py). Here it gets its eyes, its
// tag and its tail, and learns to sit, walk, leap, sulk, blink and sleep.
import { THREE, clamp, lerp, spring, smooth, blob, mesh, bytes, whole } from '../kit.js';
import { BODY, HEAD, TAG, NECK, EYE } from './cat-shape.js';

const STEP = 1 / 2048, FUR = '#263D63', SOFT = '#3D5885', LIME = '#87C445', INK = '#16233A', PAINT = { 251: SOFT, 252: LIME, 253: INK, 254: '#FFFFFF' };
/** Unpacks one skin: its corners in every pose, as morph targets on top of the first. */
function skin({ corners: n, faces, tone, dark, poses, on, seam }) {
  const g = new THREE.BufferGeometry(), at = {}, step = whole(faces), index = new Uint16Array(step.length); let top = 0; step.forEach((d, i) => { index[i] = top - d; if (index[i] >= top) top = index[i] + 1; });
  for (const [name, packed] of Object.entries(poses)) { const d = whole(packed), a = at[name] = new Int32Array(n * 3), b = at[on[name]]; for (let c = 0; c < 3; c++) for (let i = 0, v = 0; i < n; i++) { v += d[c * n + i]; a[i * 3 + c] = v + (b ? b[i * 3 + c] : 0); } }
  // Where two colours meet, every corner is there twice: both get the same light.
  const pairs = new Uint16Array(bytes(seam).buffer), a = new THREE.Vector3(), b = new THREE.Vector3(), sew = (n) => { for (let i = 0; i < pairs.length; i += 2) { a.fromBufferAttribute(n, pairs[i]); b.fromBufferAttribute(n, pairs[i + 1]); a.add(b).normalize(); n.setXYZ(pairs[i], a.x, a.y, a.z); n.setXYZ(pairs[i + 1], a.x, a.y, a.z); } };
  g.setIndex(new THREE.BufferAttribute(index, 1)); const names = Object.keys(poses), shape = (a) => { g.setAttribute('position', new THREE.BufferAttribute(Float32Array.from(a, (x) => x * STEP), 3)); g.deleteAttribute('normal'); g.computeVertexNormals(); sew(g.attributes.normal); return [g.attributes.position, g.attributes.normal]; };
  const shapes = names.map((k) => shape(at[k])), [p0, n0] = shapes[0], less = (a, b) => new THREE.BufferAttribute(a.array.map((x, i) => x - b.array[i]), 3);
  // Walking is told as steps away from standing, everything else as a pose of its own.
  const from = (k) => (on[k] === 'stand' && k !== 'air' ? shapes[names.indexOf('stand')] : shapes[0]);
  g.morphAttributes.position = names.slice(1).map((k, i) => less(shapes[i + 1][0], from(k)[0])); g.morphAttributes.normal = names.slice(1).map((k, i) => less(shapes[i + 1][1], from(k)[1])); g.morphTargetsRelative = true;
  g.setAttribute('position', p0); g.setAttribute('normal', n0);
  const t = bytes(tone), s = bytes(dark), col = new Float32Array(n * 3), fur = new THREE.Color(FUR), soft = new THREE.Color(SOFT), paint = Object.fromEntries(Object.entries(PAINT).map(([k, c]) => [k, new THREE.Color(c)])), c = new THREE.Color();
  for (let i = 0; i < n; i++) { if (t[i] > 200) c.copy(paint[t[i]]); else c.lerpColors(fur, soft, t[i] / 200); c.multiplyScalar(lerp(0.3, 1.06, (s[i] / 255) ** 0.9)).toArray(col, i * 3); }
  g.setAttribute('color', new THREE.BufferAttribute(col, 3)); return { g, morph: Object.fromEntries(names.slice(1).map((k, i) => [k, i])) };
}

/** Stands on y = 0 of its group and faces +z. `sit`, `air`, `lie` and `huff` run 0..1 and blend its poses. `rest` lets the page breathe between two parts. */
export async function makeCat({ plastic, gloss }, rest) {
  const g = new THREE.Group(), tumble = new THREE.Group(), sk = new THREE.Group(), head = new THREE.Group(); tumble.position.y = 0.3; sk.position.y = -0.3; g.add(tumble); tumble.add(sk); sk.add(head);
  const make = (shape, parent) => { const m = mesh(shape.g, plastic); m.frustumCulled = false; parent.add(m); return m; };
  const bodyShape = skin(BODY); await rest(); const headShape = skin(HEAD); await rest();
  const body = make(bodyShape, sk), skull = make(headShape, head), { morph: M } = bodyShape, { morph: E } = headShape;
  const paint = (geo, color) => { const n = geo.attributes.position.count, a = new Float32Array(n * 3), c = new THREE.Color(color); for (let i = 0; i < n; i++) c.toArray(a, i * 3); geo.setAttribute('color', new THREE.BufferAttribute(a, 3)); return geo; };

  /* ---------- the eyes: two balls, and on each a pupil, a glint and the line of the closed eye, drawn anew every frame ---------- */
  const R = EYE.r, NARROW = 0.86, eyeAt = [-1, 1].map((s) => [s * EYE.at[0], EYE.at[1], EYE.at[2]]), RINGS = 7, ROUND = 20, DISC = 16, ARC = 12;
  const pos = [], col = [], idx = [], ink = new THREE.Color(INK), white = new THREE.Color('#ffffff'), balls = [white, new THREE.Color(LIME)], c = new THREE.Color(), dot = (color, n = 1) => { while (n--) { pos.push(0, 0, 0); col.push(color.r, color.g, color.b); } };
  for (const [e, [x, y, z]] of eyeAt.entries()) { const o = pos.length / 3; for (let i = 0; i <= RINGS; i++) for (let k = 0; k < ROUND; k++) { const a = (i / RINGS) * 1.5, b = (k / ROUND) * Math.PI * 2; c.copy(balls[e]).multiplyScalar(1 - 0.22 * smooth((a - 0.5) / 0.6)); dot(c); pos.splice(-3, 3, x + Math.sin(a) * Math.cos(b) * R * NARROW, y + Math.sin(a) * Math.sin(b) * R, z + Math.cos(a) * R); if (i < RINGS) { const p = o + i * ROUND + k, q = o + i * ROUND + ((k + 1) % ROUND); idx.push(p, p + ROUND, q + ROUND, p, q + ROUND, q); } } }
  const STILL = pos.length / 3;
  for (let e = 0; e < 2; e++) {
    for (const color of [ink, white]) { const o = pos.length / 3; dot(color, 1 + DISC * 2); for (let k = 0; k < DISC; k++) { const a = o + 1 + k, b = o + 1 + ((k + 1) % DISC); idx.push(o, a, b, a, a + DISC, b + DISC, a, b + DISC, b); } }
    const o = pos.length / 3; dot(white, (ARC + 1) * 3); for (let k = 0; k < ARC; k++) for (const r of [0, 1]) { const a = o + k * 3 + r; idx.push(a, a + 3, a + 1, a + 1, a + 3, a + 4); }
  }
  const eyeGeo = new THREE.BufferGeometry(); eyeGeo.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3)); eyeGeo.setAttribute('color', new THREE.Float32BufferAttribute(col, 3)); eyeGeo.setIndex(idx); const normal = new Float32Array(pos.length);
  for (let i = 0; i < pos.length / 3; i++) { const e = +(i >= STILL / 2); if (i < STILL) for (let a = 0; a < 3; a++) normal[i * 3 + a] = (pos[i * 3 + a] - eyeAt[e][a]) / R; else normal[i * 3 + 2] = 1; }
  eyeGeo.setAttribute('normal', new THREE.BufferAttribute(normal, 3)); const eyes = mesh(eyeGeo, gloss, { cast: false }); eyes.frustumCulled = false; head.add(eyes);
  const at = eyeGeo.attributes.position; let slot = 0;
  const onBall = (e, x, y, r) => { const [ex, ey, ez] = eyeAt[e], l = Math.hypot(x, y), k = l > r * 0.95 ? (r * 0.95) / l : 1; at.setXYZ(slot++, ex + x * k * NARROW, ey + y * k, ez + Math.sqrt(r * r - (x * k) ** 2 - (y * k) ** 2)); };
  const disc = (e, x, y, w, h, r) => { onBall(e, x, y, R * r); for (const f of [0.55, 1]) for (let k = 0; k < DISC; k++) { const a = (k / DISC) * Math.PI * 2; onBall(e, x + Math.cos(a) * w * f, y + Math.sin(a) * h * f, R * r); } };
  const arc = (e, x0, on) => { for (let k = 0; k <= ARC; k++) { const t = (k / ARC) * 2 - 1, y = -0.0135 - 0.0235 * (1 - t * t), w = 0.0078 * Math.sqrt(Math.max(0, 1 - t ** 8)) * on, tilt = t * 0.9, l = Math.hypot(1, tilt); for (const s of [-1, 0, 1]) onBall(e, x0 + t * 0.052 - (s * w * tilt) / l, y + (s * w) / l, on > 0.02 ? R * 1.105 : R * 0.8); } };

  /* ---------- the lids: four half shells that turn around the eyes ---------- */
  const shell = []; for (let i = 0; i <= 7; i++) { const a = (i / 7) * Math.PI / 2; shell.push(new THREE.Vector2(Math.max(1e-4, Math.sin(a) * 1.07), Math.cos(a) * 1.07)); } shell.push(new THREE.Vector2(1.068, -0.035), new THREE.Vector2(1.035, -0.055), new THREE.Vector2(1.0, -0.02)); shell.reverse();
  const lids = new THREE.InstancedMesh(paint(new THREE.LatheGeometry(shell, 24), FUR), plastic, 4), squeeze = new THREE.Matrix4(); lids.castShadow = false; lids.receiveShadow = true; lids.frustumCulled = false; head.add(lids);

  /* ---------- the tag on its collar ---------- */
  const tag = new THREE.Group(); { const u = 0.0036, path = (list) => { const s = new THREE.Shape(); list.forEach(([x, y], i) => s[i ? 'lineTo' : 'moveTo'](x * u, y * u)); return s; }, plate = new THREE.Shape(), w = 8.2 * u, h = 9.7 * u, r = 4.6 * u;
    plate.moveTo(-w + r, -h); plate.lineTo(w - r, -h); plate.absarc(w - r, -h + r, r, -Math.PI / 2, 0); plate.lineTo(w, h - r); plate.absarc(w - r, h - r, r, 0, Math.PI / 2); plate.lineTo(-w + r, h); plate.absarc(-w + r, h - r, r, Math.PI / 2, Math.PI); plate.lineTo(-w, -h + r); plate.absarc(-w + r, -h + r, r, Math.PI, Math.PI * 1.5);
    const back = new THREE.ExtrudeGeometry(plate, { depth: 0.008, bevelEnabled: true, bevelThickness: 0.003, bevelSize: 0.003, bevelSegments: 2, curveSegments: 5 }), bolt = new THREE.ExtrudeGeometry(path([[2, 7.5], [-6, -2.5], [-1, -2.5], [-2, -8.5], [6, 1.5], [1, 1.5]]), { depth: 0.003, bevelEnabled: false }); bolt.translate(0, 0, 0.0105);
    const parts = [paint(back, LIME), paint(bolt, '#ffffff')], all = new THREE.BufferGeometry(); for (const k of ['position', 'normal', 'color']) { const a = new Float32Array(parts[0].attributes[k].array.length + parts[1].attributes[k].array.length); a.set(parts[0].attributes[k].array); a.set(parts[1].attributes[k].array, parts[0].attributes[k].array.length); all.setAttribute(k, new THREE.BufferAttribute(a, 3)); }
    const m = mesh(all, plastic, { cast: false }); m.position.set(0, -h - 0.004, 0); tag.add(m); sk.add(tag); }

  /* ---------- the tail: one skin around a curve, laid anew every frame ---------- */
  const LINKS = 27, SIDES = 11, CAP = 4, ROWS = LINKS + CAP, tailGeo = new THREE.BufferGeometry(), tp = new THREE.BufferAttribute(new Float32Array(ROWS * SIDES * 3), 3), tn = new THREE.BufferAttribute(new Float32Array(ROWS * SIDES * 3), 3), tc = new Float32Array(ROWS * SIDES * 3), ti = [];
  for (let i = 0; i < ROWS; i++) for (let k = 0; k < SIDES; k++) { c.set(FUR).multiplyScalar(lerp(0.55, 1, clamp(i / 5))).toArray(tc, (i * SIDES + k) * 3); if (i < ROWS - 1) { const a = i * SIDES + k, b = i * SIDES + ((k + 1) % SIDES); ti.push(a, b, a + SIDES, b, b + SIDES, a + SIDES); } }
  tailGeo.setAttribute('position', tp); tailGeo.setAttribute('normal', tn); tailGeo.setAttribute('color', new THREE.BufferAttribute(tc, 3)); tailGeo.setIndex(ti); const tail = mesh(tailGeo, plastic); tail.frustumCulled = false; sk.add(tail);
  const spine = Array.from({ length: LINKS }, () => new THREE.Vector3()), radius = new Float32Array(LINKS), T = new THREE.Vector3(), N = new THREE.Vector3(), B = new THREE.Vector3();
  const row = (i, o, r, tilt) => { for (let k = 0; k < SIDES; k++) { const a = (k / SIDES) * Math.PI * 2, u = Math.cos(a), v = Math.sin(a), nx = N.x * u + B.x * v, ny = N.y * u + B.y * v, nz = N.z * u + B.z * v, w = Math.sqrt(1 - tilt * tilt), j = i * SIDES + k; tp.setXYZ(j, o.x + nx * r, o.y + ny * r, o.z + nz * r); tn.setXYZ(j, nx * w + T.x * tilt, ny * w + T.y * tilt, nz * w + T.z * tilt); } };
  const end = new THREE.Vector3();
  const layTail = () => {
    N.set(1, 0, 0);
    for (let i = 0; i < LINKS; i++) { T.subVectors(spine[Math.min(i + 1, LINKS - 1)], spine[Math.max(i - 1, 0)]).normalize(); N.addScaledVector(T, -N.dot(T)); if (N.lengthSq() < 1e-6) N.set(0, 0, 1).addScaledVector(T, -T.z); N.normalize(); B.crossVectors(T, N); row(i, spine[i], radius[i], 0); }
    const r = radius[LINKS - 1]; for (let i = 1; i <= CAP; i++) { const a = (i / CAP) * Math.PI / 2; end.copy(spine[LINKS - 1]).addScaledVector(T, Math.sin(a) * r); row(LINKS + i - 1, end, Math.max(1e-4, Math.cos(a) * r), Math.sin(a) * 0.999); } // the round tip
    tp.needsUpdate = tn.needsUpdate = true;
  };

  const shade = blob(0.62, 0.62, 0.5, '#0A0E22');
  const hit = new THREE.Mesh(new THREE.BoxGeometry(0.46, 0.84, 0.5), new THREE.MeshBasicMaterial()); hit.visible = false; hit.position.y = 0.42; g.add(hit);
  const cat = { g, shade, hit, sit: 1, air: 0, lie: 0, huff: 0, step: 0, tuck: 0, spin: 0, roll: 0, fright: spring(0, 140, 11), sq: spring(1, 300, 13), ly: spring(0, 70, 13), lp: spring(0, 70, 13), flick: spring(0, 60, 4), sulk: spring(0, 60, 14), swing: spring(0, 190, 5), yawn: 0, peep: 0, blink: 1.4, shut: 0, slow: 0, flickIn: 2 };
  const d = new THREE.Object3D(); let was = 0.64, wide0 = 0.0265, mouth = 0;
  cat.pose = (dt, time) => {
    const { sit, air, lie } = cat, st = 1 - sit, f = clamp(cat.fright.step(dt), 0, 1.3), sq = cat.sq.step(dt), hf = cat.sulk.step(dt), wide = 1 + f * 0.13, br = 1 + Math.sin(time * lerp(1.9, 1.75, lie)) * lerp(0.012, 0.03, lie) * (1 - air); // asleep, one breath takes 3.6 s
    sk.scale.set(wide / Math.sqrt(sq), sq * br * (1 + f * 0.05), wide / Math.sqrt(sq)); tumble.rotation.set(cat.spin, 0, cat.roll);
    // the body: from sitting over crouching to standing, and from there into a step or a leap. Or down, onto its paws
    const w = body.morphTargetInfluences, ground = (1 - air) * (1 - lie), half = (st < 0.5 ? st * 2 : 2 - st * 2) * ground, up = Math.max(0, st * 2 - 1) * ground, go = cat.step ? st * ground : 0, ease = Math.min(1, cat.step * 9);
    w[M.half] = half; w[M.stand] = up; w[M.air] = air; w[M.loaf] = lie; w[M.swing] = Math.sin(cat.step) * go; w[M.liftA] = Math.max(0, Math.cos(cat.step)) * go * ease; w[M.liftB] = Math.max(0, -Math.cos(cat.step)) * go * ease;
    const base = 1 - half - up - air - lie, of = (a, i) => a.sit[i] * base + a.half[i] * half + a.stand[i] * up + a.air[i] * air + a.loaf[i] * lie, bob = Math.sin(cat.step * 2) * 0.012 * st; body.position.y = bob * 0.5;
    // the head rides on the neck
    head.position.set(0, of(NECK, 1) + bob - f * 0.02, of(NECK, 2)); const look = cat.ly.step(dt), hp = cat.lp.step(dt); head.rotation.set(-hp * 0.5 + st * 0.05 + lie * 0.1, look, Math.sin(look) * 0.1 + lie * 0.1, 'YXZ');
    // ears: up when curious, sideways when cross, back when frightened; now and then its left one twitches. The mouth goes with them
    cat.flickIn -= dt; const twitch = cat.flickIn < 0.14 ? Math.sin((clamp(cat.flickIn, 0, 0.14) / 0.14) * Math.PI) : 0; if (cat.flickIn < 0) { cat.flickIn = 2.2 + ((time * 5.3) % 3.4); if (!lie) cat.flick.v += cat.flickIn % 1 > 0.5 ? 7 : -7; }
    const e = skull.morphTargetInfluences, cross = clamp(Math.max(hf, lie)); mouth = Math.max(clamp(f * 1.2 - 0.2), cat.yawn); e[E.flat] = clamp(f + hf * 0.75 + cat.yawn * 0.35, 0, 1.08); e[E.twitch] = twitch * (1 - Math.min(1, e[E.flat])); e[E.gape] = mouth; e[E.cross] = cross * (1 - mouth);
    // the tag lies on its chest, and swings after every start and landing
    const high = g.position.y + of(TAG, 1); cat.swing.v += clamp((high - was) * 26, -3, 3) * (dt > 0 ? 1 : 0); was = high; const sw = cat.swing.step(dt); tag.position.set(of(TAG, 0), of(TAG, 1) + bob * 0.5, of(TAG, 2)); tag.rotation.set(-of(TAG, 3) - Math.abs(sw) * 0.5, 0, Math.sin(cat.step * 2) * 0.25 * go + sw * 0.35 + Math.sin(time * 2.2) * 0.05);
    // eyes: slits when it is cross, wide open when it is frightened
    cat.blink -= dt; if (cat.blink < 0) { cat.blink = 2.4 + ((time * 3.7) % 3); cat.shut = 0.15; } cat.shut -= dt; cat.slow = Math.max(0, cat.slow - dt);
    const asleep = cat.slow > 0 || lie > 0.5 || cat.yawn > 0.4, open = asleep || (cat.shut > 0 && f < 0.3) ? 0 : clamp(1 + f * 0.45 - hf * 0.4, 0.1, 1.45), lid = (cat.lid = dt ? lerp(cat.lid ?? open, open, 1 - Math.exp(-dt * (asleep ? 14 : 34))) : cat.lid ?? open), px = clamp(look * 0.35, -0.5, 0.5) * 0.026, py = clamp(hp, -1, 1) * 0.012, closed = asleep ? 1 - smooth(lid * 3.2) : 0;
    wide0 = lerp(wide0, lerp(lerp(0.0265, 0.0125, clamp(hf)), 0.0345, clamp(f + Math.max(0, st - 0.3))), dt ? 1 - Math.exp(-dt * 12) : 1); slot = STILL;
    for (const s of [-1, 1]) { const i = s < 0 ? 0 : 1, x = s * 0.0125 + px, y = -0.002 + py, tall = lerp(0.0385, 0.0425, clamp(f)); const peep = s > 0 ? smooth(cat.peep) : 0, eyeLid = Math.max(lid, peep * 0.52); // asleep, only the lime one looks who is there
      disc(i, x, y, wide0, tall, 1.012); disc(i, x + lerp(0.007, 0.0135, wide0 / 0.0265), y + 0.0205, 0.0118, 0.0112, 1.03); arc(i, s * 0.0125, closed * (1 - smooth(peep * 3)));
      for (const lower of [0, 1]) { const edge = lower ? lerp(-0.5, -1.12, Math.min(1.2, eyeLid)) : lerp(-0.36, 1.02, eyeLid); d.position.set(0, 0, 0); d.rotation.set(0, s * 0.3, -s * hf * (lower ? 0.08 : 0.3) + (lower ? Math.PI : 0), 'YZX'); d.rotateX(lower ? edge : -edge); d.scale.setScalar(R); d.updateMatrix(); lids.setMatrixAt(i * 2 + lower, squeeze.makeScale(NARROW, 1, 1).setPosition(...eyeAt[i]).multiply(d.matrix)); } }
    at.needsUpdate = lids.instanceMatrix.needsUpdate = true;
    // the tail: up like a question mark, hanging and thumping when it sulks, or laid around itself for a nap
    const fk = cat.flick.step(dt), sway = Math.sin(time * 1.3) * 0.16 * (1 - lie); let tx = 0, ty = lerp(lerp(0.29, 0.085, sit) + bob, 0.06, lie), tz = lerp(lerp(-0.245, -0.19, sit), -0.26, lie);
    for (let i = 0; i < LINKS; i++) { const t = i / (LINKS - 1), yw = lerp(lerp(Math.PI, lerp(2.0, 1.5, t), sit * (1 - hf)), lerp(2.2, -0.75, smooth(t * 1.15)), lie) + (sway + fk * 0.5) * t, calm = lerp(lerp(0.15, 2.3, t), lerp(-0.12, 2.15, t ** 1.2), sit), hang = lerp(0.1, -1.5, smooth(t * 2.4)), pt = lerp(lerp(calm, hang, hf) + fk * 0.25 * t * (1 - hf), 0, lie), side = Math.sin(time * 4.2) * 0.85 * hf * t + air * 0.3, r = lerp(0.036, 0.033, t) * (1 + f * 0.75 * Math.sin(Math.PI * (0.12 + t * 0.8)));
      spine[i].set(tx, Math.max(r * 0.9 - (hf > 0.5 ? 9 : 0), ty), tz); radius[i] = r; const k = Math.cos(pt), l = lerp(0.0225, 0.0262, lie); tx += (Math.sin(yw) * k + side) * l; ty += Math.sin(pt) * l; tz += Math.cos(yw) * k * l; }
    layTail();
  };
  cat.pose(0, 0); return cat;
}
