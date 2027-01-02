// The chapter on frame times. Two scenes, one for each of its windows: a belt that runs out from under a phone, with one bar for
// each frame under a rail at 8.3 ms ("frames"), and a tape measure under the chapter's last heading ("frames/tape"). A snail rides
// the late bars in Before and watches from the floor in After. Pip hides under the belt.
//
// The page sets on "frames":
//   run-before, run-after      what each frame of a run took, in ms: 64 numbers with commas. 0 is a slot without a frame of its own
//   signs                      what is written in the machine, a line each: "name=words". The names are `signs`' own, below
//   snail-before, snail-after  what the snail says when it is poked, a line each. It stays with the last one
//   view     where the machine stands and how it is seen, as toys/FramesView.kt tells it: see `lay` below
//   spots    "x,y,size x,y,size": the feet of the snail in After and of Pip, in px from the window's top left
//   words    "x,y,w,h ...": the title's lines, and what hangs below them. The labels keep off them
//   deck     "x,y,w,h": the controls
//   lane     "before" | "after": which run is on the belt
//   press    "play" | "step" | "poke": one of the three keys was pressed
//   scrub    0..63: the slot the visitor went to on the graph
//   catch    1 each time the key that lies over Pip is pressed
//   kept     "" when the page starts anew. Else it is the scene's own, to be built again where it stood
// The page hears from "frames":
//   slot     0..63: the slot the phone and the drum are at
//   playing  0 | 1
//   stands   the time that is shown while the belt stands, in ms with one decimal, "0" for a blank slot. "" while it moves
//   said     what the snail is saying, or ""
//   cursor   "grab" | "grabbing" | "pointer"
//   pip      as in top.js
// The page sets on "frames/tape":
//   words    "left,right,size": from where to where the heading goes in the window, and its font size, in px
//   press    "measure" when the heading is pressed: the case runs home along the tape to its hook, and out again
//   buzz     1 to have a phone buzz for a moment
// The page hears from "frames/tape":
//   measured  how wide the heading is, in px, each time it has been measured
//   cursor    "pointer"
import { blockGeo, blockMat, collarGeo, capGeo as roundCap, slotGeo, springGeo, cupGeo, pinGeo } from './belt.js';

const instances = (THREE, geo, material, n, parent, cast = true) => { const m = new THREE.InstancedMesh(geo, material, n); m.castShadow = cast; m.receiveShadow = true; m.frustumCulled = false; parent.add(m); return m; };

export default async function (stage, K) {
  const { THREE, C, mat, mesh, box, slab, cyl, puck, tube, blob, phone, canvasTex, rrect, studio, spring, clamp, lerp, damp, reduced, FONT } = K;
  const { scene, camera } = stage;

  /* ---------- the two runs ---------- */
  const BUDGET = 1000 / 120, SPEED = 5.6;               // slots a second: about 1/21 of real time
  const lanes = Object.fromEntries(['before', 'after'].map((n) => {
    const ms = String(stage.get(`run-${n}`)).split(',').map(Number), N = ms.length, lead = ms.findIndex((v) => v > 0);
    // Where the phone's picture stands in each slot: it holds while a late frame is still being made.
    const hold = ms.map(() => -1);
    ms.forEach((v, i) => { const n = Math.ceil(v / BUDGET); if (n > 1) for (let k = 0; k < n && i + k < N; k++) hold[i + k] = i; });
    return [n, { ms, N, lead, hold }];
  }));
  const N = lanes.before.N, TALLEST = Math.max(...lanes.before.ms), mod = (a, n) => ((a % n) + n) % n;
  const signs = Object.fromEntries(String(stage.get('signs')).split('\n').map((s) => [s.slice(0, s.indexOf('=')), s.slice(s.indexOf('=') + 1)]));
  const lines = { before: String(stage.get('snail-before')).split('\n'), after: String(stage.get('snail-after')).split('\n') };
  /** How it stood when it was taken down, if it was here before. */
  const kept = stage.get('kept') ? JSON.parse(stage.get('kept')) : null;
  // It starts with a late bar and the snail in the middle of the picture. FirstSlot in FramesChapter.kt is the same slot.
  const START = 34.55, HOST = 28;
  let name = stage.get('lane', 'before'), lane = lanes[name], shift = kept?.shift ?? 0, pos = kept?.pos ?? START, playing = kept?.playing ?? !reduced, pace = playing ? SPEED : 0;
  const told = kept?.told ?? { before: 0, after: 0 };    // how many of its lines the snail has said
  const content = (s) => mod(s + shift, N);

  /* ---------- sizes, in the machine's own space: the belt runs along -x from the drum ---------- */
  // toys/FramesView.kt works out with the same measures what is clear of the words, so change them there as well: PITCH, X0 and TOP,
  // the seat on the lid in `seat`, the snail's size in `sizeAt`, the bars in `likes`, the phone's S and holder, and the lens in `lay`.
  const PITCH = 0.62, M = 40, X0 = -1.86, TOP = 1.0, LEN = 25;
  let U = 0.128, LINE = TOP + BUDGET * U;                // how high one ms is, and with it the rail: the page says so in `view`
  const rig = new THREE.Group(); scene.add(rig);
  const white = mat.plastic(C.white), chalk = mat.plastic('#ECECE6'), butter = mat.plastic(C.butter, { emissive: C.butter, emissiveIntensity: 0.16 }), dark = mat.rubber('#2C2F37'), steel = mat.metal();
  const inst = (geo, material, n, parent = rig, cast = true) => instances(THREE, geo, material, n, parent, cast);
  const o = new THREE.Object3D();
  const put = (im, i, x, y, z, sx = 1, sy = 1, sz = 1, rx = 0, ry = 0, rz = 0) => { o.position.set(x, y, z); o.scale.set(sx, sy, sz); o.rotation.set(rx, ry, rz); o.updateMatrix(); im.setMatrixAt(i, o.matrix); };

  /* ---------- the track ---------- */
  const mid = X0 - LEN / 2 + 0.9;
  rig.add(box(LEN, 0.56, 1.96, 0.16, white, { at: [mid, 0.62, 0] }));
  rig.add(box(LEN, 0.05, 2.0, 0.02, mat.matte('#9EA2A8'), { at: [mid, 0.7, 0], cast: false }));
  for (const z of [-0.88, 0.88]) rig.add(box(LEN, 0.24, 0.2, 0.08, white, { at: [mid, 0.96, z] }));
  rig.add(box(LEN, 0.08, 1.6, 0.02, mat.rubber('#24262C'), { at: [mid, 0.9, 0], cast: false }));
  const hubs = inst(roundCap(), butter, 16, rig, false), slots = inst(slotGeo(), mat.rubber('#17181C'), 16, rig, false);
  const legs = inst(new THREE.CylinderGeometry(0.11, 0.14, 0.34, 18, 1, true), steel, 14), feet = inst(new THREE.CylinderGeometry(0.2, 0.24, 0.1, 24), dark, 14, rig, false);
  for (let i = 0; i < 14; i++) { const x = -3.1 - (i >> 1) * 3.1, z = i % 2 ? 0.7 : -0.7; put(legs, i, x, 0.22, z); put(feet, i, x, 0.05, z); }
  const screws = inst(new THREE.CylinderGeometry(0.045, 0.045, 0.03, 14), steel, 32, rig, false);
  for (let i = 0; i < 32; i++) put(screws, i, -2.55 - (i >> 1) * 1.55, i % 2 ? 0.48 : 0.76, 0.985, 1, 1, 1, Math.PI / 2, 0, 0);
  const trays = inst(new THREE.BoxGeometry(0.5, 0.07, 1.4), mat.rubber('#4C515C'), M, rig, false);

  await stage.rest();
  /* ---------- one bar per frame: a body that stretches and a lid that doesn't ---------- */
  const BW = 0.44, BD = 1.16, BR = 0.1, CAP = 0.2, barMat = await blockMat();
  const body = inst(blockGeo(BW, BD, BR, CAP), barMat, M), cap = body, collars = inst(collarGeo(BW, BD, BR), barMat, M, rig, false);
  body.boundingSphere = new THREE.Sphere(new THREE.Vector3(mid, 1, 0), LEN); body.boundingBox = null;
  const SKY = new THREE.Color(C.sky), WHITE = new THREE.Color('#FFFFFF'), LATE = new THREE.Color(C.persimmon);
  const cur = new Float32Array(M), vel = new Float32Array(M), wait = new Float32Array(M), slotOf = new Int32Array(M).fill(-1e9);

  await stage.rest();
  /* ---------- the 8.3 ms rail: a clear lid on springs, with a printed front edge ---------- */
  const lid = new THREE.Group(); rig.add(lid);
  const LX0 = X0 - 1.5, LLEN = LEN - 1.6, lmid = LX0 - LLEN / 2, EZ = 1.2;
  const pane = slab(LLEN, EZ * 2, 0.06, 0.1, mat.glass('#DCEBFF', 0.07), { at: [lmid, 0, 0], cast: false, receive: false }); pane.renderOrder = 2; lid.add(pane);
  // The glass takes no shadow, and without one the snail would float over it.
  const shade = blob(1.7, 1, 0); shade.renderOrder = 3; shade.position.y = 0.04; lid.add(shade);
  lid.add(box(LLEN, 0.34, 0.1, 0.05, butter, { at: [lmid, 0.02, EZ] }), box(LLEN, 0.12, 0.08, 0.04, butter, { at: [lmid, 0, -EZ] }), box(0.1, 0.12, EZ * 2, 0.05, butter, { at: [LX0, 0, 0] }));
  // A cap on each of its corners.
  for (const s of [-1, 1]) lid.add(box(0.24, s < 0 ? 0.18 : 0.41, 0.17, 0.07, butter, { at: [LX0 - 0.04, s < 0 ? 0 : 0.02, s * EZ] }));
  const print = canvasTex(1024, 96, (g) => { g.fillStyle = C.ink; g.textBaseline = 'middle'; g.font = `76px ${FONT.display}`; g.fillText(signs.limit, 6, 50); g.font = `600 58px ${FONT.text}`; g.fillText(signs.why, 390, 50); });
  const printMat = new THREE.MeshStandardMaterial({ map: print, transparent: true, roughness: 0.6, depthWrite: false, polygonOffset: true, polygonOffsetFactor: -2 });
  const prints = inst(new THREE.PlaneGeometry(2.7, 0.253), printMat, 5, lid, false), printX = (i) => LX0 - 2.2 - i * 4.4;
  for (let i = 0; i < 5; i++) put(prints, i, printX(i), 0.02, EZ + 0.052);
  const PX = [0, 1, 2, 3, 4, 5].map((i) => LX0 - 0.35 - i * 4.4);
  const coils = inst(springGeo(), steel, PX.length * 2);
  const pins = inst(pinGeo(), chalk, PX.length * 2), cups = inst(cupGeo(), chalk, PX.length * 2, rig, false);
  PX.forEach((x, i) => [-1, 1].forEach((s, k) => put(cups, i * 2 + k, x, 1.06, s * 1.03)));

  await stage.rest();
  /* ---------- the drum the frames come out of ---------- */
  const drum = new THREE.Group(); rig.add(drum); const R = 1.74, H = 1.22;
  const prof = [[0, 0.12], [R - 0.12, 0.12]];
  const arc = (cx, cy, r, a0, a1, n = 7) => { for (let i = 0; i <= n; i++) { const a = lerp(a0, a1, i / n); prof.push([cx + Math.cos(a) * r, cy + Math.sin(a) * r]); } };
  arc(R - 0.1, 0.22, 0.1, -Math.PI / 2, 0); prof.push([R, 0.34], [R - 0.03, 0.36], [R - 0.03, 0.4], [R, 0.42]); arc(R - 0.17, H - 0.17, 0.17, 0, Math.PI / 2, 10); prof.push([0, H]);
  drum.add(mesh(new THREE.LatheGeometry(prof.map((p) => new THREE.Vector2(...p)), 72), white));
  drum.add(cyl(R - 0.16, R - 0.1, 0.14, dark, { at: [0, 0.07, 0], seg: 64 }), mesh(new THREE.TorusGeometry(R - 0.3, 0.035, 8, 64), butter, { cast: false, at: [0, H, 0], rot: [Math.PI / 2, 0, 0] }));
  // The mouth: a hood over the belt, with a dark opening.
  drum.add(box(0.62, 0.62, 2.3, 0.16, white, { at: [-1.62, 1.12, 0] }), box(0.1, 0.3, 1.5, 0.05, mat.rubber('#0F1013'), { at: [-1.91, 1.12, 0] }));

  await stage.rest();
  // Everything that faces the visitor sits on `face`, which undoes the belt's angle.
  const face = new THREE.Group(); drum.add(face);
  const shell = (r, h, t, y, a, material) => { const p = [[r - t, -h / 2], [r - 0.03, -h / 2], [r, -h / 2 + 0.03], [r, h / 2 - 0.03], [r - 0.03, h / 2], [r - t, h / 2]].map((q) => new THREE.Vector2(...q)); const m = mesh(new THREE.LatheGeometry(p, 40, -a / 2, a), material, { at: [0, y, 0] }); m.material.side = THREE.DoubleSide; return m; };
  const LA = 1.02, LY = 0.76, panel = new THREE.Group(); face.add(panel); panel.add(shell(R + 0.035, 0.62, 0.2, LY, LA, mat.plastic('#17181C', { roughness: 0.3 })));
  for (const s of [-1, 1]) panel.add(cyl(0.045, 0.045, 0.6, mat.plastic('#17181C', { roughness: 0.3 }), { at: [Math.sin(s * LA / 2) * (R - 0.012), LY, Math.cos(LA / 2) * (R - 0.012)], seg: 16 }));
  const lcd = canvasTex(640, 200), LW = LA * 0.93;
  panel.add(mesh(new THREE.CylinderGeometry(R + 0.04, R + 0.04, 0.5, 40, 1, true, -LW / 2, LW), new THREE.MeshBasicMaterial({ map: lcd, toneMapped: false }), { cast: false, receive: false, at: [0, LY, 0] }));
  const holes = inst(new THREE.CylinderGeometry(0.028, 0.028, 0.03, 12), mat.rubber('#17181C'), 20, panel, false);
  for (let i = 0; i < 20; i++) { const a = 0.66 + (i % 4) * 0.075, y = 0.56 + ((i / 4) | 0) * 0.1; o.position.set(Math.sin(a) * R, y, Math.cos(a) * R); o.rotation.set(Math.PI / 2, a, 0, 'YXZ'); o.scale.setScalar(1); o.updateMatrix(); holes.setMatrixAt(i, o.matrix); }
  o.rotation.set(0, 0, 0, 'XYZ');
  const lampMat = new THREE.MeshStandardMaterial({ color: C.sky, emissive: C.sky, emissiveIntensity: 0.5, roughness: 0.25 });
  const lamp = mesh(new THREE.SphereGeometry(0.15, 28, 14, 0, Math.PI * 2, 0, Math.PI / 2), lampMat, { at: [0.36, H + 0.07, 1.24] });
  face.add(puck(0.2, 0.1, 0.03, chalk, { seg: 28, at: [0.36, H + 0.03, 1.24] }), lamp);
  const knob = new THREE.Group(); knob.position.set(0.92, H + 0.12, 0.96); knob.add(puck(0.26, 0.24, 0.05, butter, { seg: 32 }), box(0.04, 0.02, 0.18, 0.008, mat.rubber('#17181C'), { at: [0, 0.12, -0.13], cast: false })); face.add(knob);

  await stage.rest();
  // The phone, in a dock.
  const S = 2.06, holder = new THREE.Group(); holder.position.set(0.18, H - 0.06, -0.1); face.add(holder);
  holder.add(box(1.96, 0.34, 0.8, 0.14, chalk, { at: [0, 0.12, 0] }), box(1.72, 0.06, 0.38, 0.03, mat.rubber('#17181C'), { at: [0, 0.285, 0] }));
  const pic = canvasTex(460, 1024), ph = phone({ screen: pic, color: C.white, frame: C.butter }); ph.scale.setScalar(S); ph.position.set(0, 0.05 + (K.PHONE.h / 2) * S, 0); ph.rotation.x = -0.05; holder.add(ph);
  const cable = tube([[5.0, 0.42, -3.6], [5.7, 0.3, -4.0], [6.3, 0.09, -3.7], [7.0, 0.09, -2.9], [7.9, 0.09, -2.9], [9.2, 0.09, -3.9], [13, 0.09, -4.4]], 0.09, mat.plastic(C.sky), { seg: 56 }); scene.add(cable);

  await stage.rest();

  /* ---------- what the phone plays: a little car off to charge. Drawn here, with 2D canvas. ---------- */
  const hill = (g, w, y, a, off, seed) => { g.beginPath(); g.moveTo(-2, 620); for (let x = -2; x <= 362; x += 6) { const t = ((x + off) / w) * Math.PI * 2; g.lineTo(x, y - a * Math.sin(t + seed) - a * 0.45 * Math.sin(t * 2 + seed * 2)); } g.lineTo(362, 620); g.fill(); };
  const rr = (g, x, y, w, h, r) => { g.beginPath(); g.roundRect(x, y, w, h, r); g.fill(); };
  const boltPath = (g, x, y, s) => { g.beginPath(); [[0.12, -1], [-0.62, 0.16], [-0.06, 0.16], [-0.14, 1], [0.62, -0.2], [0.06, -0.2]].forEach(([a, c], i) => g[i ? 'lineTo' : 'moveTo'](x + a * s, y + c * s)); g.closePath(); g.fill(); };
  const drawPhone = (g, t) => {
    g.setTransform(460 / 360, 0, 0, 1024 / 803, 0, 0);
    if (t === null) { g.fillStyle = '#F5F5F1'; g.fillRect(0, 0, 360, 803); return; }
    const p = t / N, road = p * 540 * 4;               // every layer comes round whole, so the loop has no seam
    g.fillStyle = C.sky; g.fillRect(0, 0, 360, 803);
    g.fillStyle = C.butter; g.beginPath(); g.arc(262, 168, 62, 0, 7); g.fill();
    g.fillStyle = '#fff'; for (const [x0, y, k] of [[60, 120, 1], [330, 232, 0.74], [560, 92, 0.86]]) { const x = mod(x0 - p * 720, 720) - 160; rr(g, x, y, 150 * k, 40 * k, 20 * k); g.beginPath(); g.arc(x + 56 * k, y + 6 * k, 32 * k, 0, 7); g.arc(x + 95 * k, y + 10 * k, 23 * k, 0, 7); g.fill(); }
    g.fillStyle = C.lilac; hill(g, 480, 390, 34, p * 480, 0.6);
    g.fillStyle = C.cobalt; hill(g, 360, 452, 22, p * 1080, 2.2);
    g.fillStyle = C.ink; g.fillRect(0, 498, 360, 130);
    g.fillStyle = '#F5F5F1'; for (let x = -mod(road, 90); x < 360; x += 90) rr(g, x, 556, 46, 7, 3);
    // charging posts
    for (let x = 400 - mod(road, 540); x > -80; x -= 540) { g.fillStyle = '#fff'; rr(g, x, 366, 56, 138, 14); g.fillStyle = C.ink; rr(g, x + 10, 378, 36, 36, 8); g.fillStyle = C.butter; boltPath(g, x + 28, 396, 14); g.strokeStyle = C.ink; g.lineWidth = 6; g.lineCap = 'round'; g.beginPath(); g.moveTo(x + 56, 420); g.bezierCurveTo(x + 86, 424, x + 82, 484, x + 60, 470); g.stroke(); }
    // the car
    const bob = Math.sin(p * Math.PI * 2 * 14) * 4, lean = Math.sin(p * Math.PI * 2 * 14 + 0.8) * 0.014;
    g.save(); g.translate(176, 500 + bob); g.rotate(lean);
    g.fillStyle = C.pink; rr(g, -112, -66, 224, 62, [30, 34, 20, 20]); g.beginPath(); g.moveTo(-78, -60); g.bezierCurveTo(-66, -124, -44, -126, -4, -126); g.bezierCurveTo(38, -126, 52, -104, 76, -60); g.fill();
    g.fillStyle = C.ink; g.beginPath(); g.moveTo(-60, -66); g.bezierCurveTo(-52, -108, -40, -112, -14, -112); g.lineTo(-14, -66); g.fill(); g.beginPath(); g.moveTo(-2, -66); g.lineTo(-2, -112); g.bezierCurveTo(28, -112, 38, -98, 56, -66); g.fill();
    g.fillStyle = C.butter; rr(g, 98, -52, 16, 18, 8); g.fillStyle = '#fff'; boltPath(g, -8, -34, 18);
    g.restore();
    for (const x of [-66, 66]) { g.save(); g.translate(176 + x, 506); g.rotate(p * Math.PI * 2 * 12); g.fillStyle = '#0C0C0F'; g.beginPath(); g.arc(0, 0, 32, 0, 7); g.fill(); g.fillStyle = '#F5F5F1'; g.beginPath(); g.arc(0, 0, 17, 0, 7); g.fill(); g.fillStyle = '#0C0C0F'; for (let i = 0; i < 3; i++) { g.rotate(Math.PI * 2 / 3); g.fillRect(-2.5, 0, 5, 18); } g.restore(); }
    // the sheet under it
    g.fillStyle = '#fff'; g.beginPath(); g.roundRect(0, 588, 360, 240, [34, 34, 0, 0]); g.fill();
    g.fillStyle = C.ink; rr(g, 36, 622, 210, 22, 11); g.fillStyle = C.grey; rr(g, 36, 660, 280, 12, 6); rr(g, 36, 682, 226, 12, 6);
    g.fillStyle = C.ink; rr(g, 36, 736, 30, 12, 6); g.fillStyle = C.grey; rr(g, 74, 736, 12, 12, 6); rr(g, 94, 736, 12, 12, 6);
    g.fillStyle = C.butter; g.beginPath(); g.arc(300, 742, 28, 0, 7); g.fill(); g.strokeStyle = C.ink; g.lineWidth = 5; g.lineJoin = 'round'; g.beginPath(); g.moveTo(291, 742); g.lineTo(309, 742); g.moveTo(302, 734); g.lineTo(310, 742); g.lineTo(302, 750); g.stroke();
  };
  let shown;                                             // what the phone has on it now
  const play = () => {
    const c = content(Math.floor(pos)), f = pos - Math.floor(pos);
    const t = c < lane.lead ? null : lane.hold[c] >= 0 ? lane.hold[c] : c + f;
    if (t !== shown) { shown = t; pic.redraw((g) => drawPhone(g, t)); }
  };

  /* ---------- the read-out on the drum ---------- */
  let read = '';
  /** The frame the machine is on in content slot c: its time, or 0 while the run is still blank. */
  const at = (c) => (c < lane.lead ? 0 : lane.hold[c] >= 0 ? lane.ms[lane.hold[c]] : lane.ms[c]);
  const readout = () => {
    // Once the visitor has stopped the belt, it is no longer the snail it stands still for.
    const held = it.hold && playing && name === 'before', v = at(content(Math.floor(pos))), key = held ? 'held' : v ? v.toFixed(1) : ''; if (key === read && lcd.lane === name) return; read = key; lcd.lane = name;
    const late = held || v > BUDGET; lampMat.color.set(late ? C.persimmon : v ? C.sky : '#5A5F69'); lampMat.emissive.set(late ? C.persimmon : v ? C.sky : '#000000'); lampMat.emissiveIntensity = late ? 1.3 : 0.45;
    lcd.redraw((g, w, h) => {
      g.fillStyle = late ? C.persimmon : v ? C.sky : '#2B2E36'; g.fillRect(0, 0, w, h); g.fillStyle = late || v ? C.ink : '#F5F5F1'; g.textBaseline = 'middle';
      if (held) { g.font = `96px ${FONT.display}`; g.textAlign = 'center'; g.fillText(signs.waiting, w / 2, h * 0.52); return; }
      if (!v) { g.font = `64px ${FONT.display}`; g.textAlign = 'center'; g.fillText(signs.none, w / 2, h * 0.54); return; }
      g.textAlign = 'right'; g.font = `138px ${FONT.display}`; g.fillText(key, 476, h * 0.55); g.textAlign = 'left'; g.font = `68px ${FONT.display}`; g.fillText('ms', 494, h * 0.66);
    });
  };

  /* ---------- light and ground ---------- */
  const pool = blob(20, 12, 0.5, '#3A3F4B'); pool.material.userData.shade = false; pool.position.set(1.5, 0.004, -1.2); scene.add(pool);
  studio(stage, { area: 21, floor: 0, shade: '#000000', opacity: 0.42, key: 3.1, env: 0.6, blur: 7, from: [-4, 11, 6] });
  const sh = blob(4.6, 4.6, 0.7); sh.position.set(0, 0.012, 0); drum.add(sh);
  const sh2 = blob(LEN * 1.2, 3.6, 0.6); sh2.position.set(mid, 0.01, 0.1); rig.add(sh2);
  await stage.rest();

  /* ---------- the snail, who is why they are late ---------- */
  const { snail, it, shape, feel } = makeSnail(K, scene), dir3 = new THREE.Vector3();
  if (name === 'after') it.mode = 'ground';
  await stage.rest();

  /* ---------- Pip, under the belt, with the ear defenders he asked for ---------- */
  const PR = 0.17, pip = K.buddy({ r: PR }), muffs = new THREE.Group(); { // They sit on his face group, so they turn with his head.
    const ink = mat.plastic('#23252C', { roughness: 0.25 });
    for (const s of [-1, 1]) muffs.add(puck(PR * 0.5, PR * 0.36, PR * 0.12, ink, { seg: 24, at: [s * PR * 1.16, -PR * 0.02, 0], rot: [0, 0, Math.PI / 2] }), puck(PR * 0.46, PR * 0.2, PR * 0.09, chalk, { seg: 24, at: [s * PR * 0.96, -PR * 0.02, 0], rot: [0, 0, Math.PI / 2] }), puck(PR * 0.28, PR * 0.08, PR * 0.03, butter, { seg: 20, at: [s * PR * 1.35, -PR * 0.02, 0], rot: [0, 0, Math.PI / 2] }));
    muffs.add(mesh(new THREE.TorusGeometry(PR * 1.125, PR * 0.115, 8, 28, Math.PI), ink)); K.bake(muffs); pip.children[0].children[0].add(muffs);
  }
  scene.add(pip); stage.hide(pip); const hush = spring(name === 'after' ? 1 : 0, 120, 11);

  /* ---------- moving parts ---------- */
  const grow = (d) => (d <= 0 ? 0 : d >= 1.4 ? 1 : K.ease.back(d / 1.4));
  const shakeY = spring(0, 900, 11), shakeR = spring(0, 700, 10), hover = spring(1, 60, 14), lift = spring(0, 260, 16);
  let sel = null, tipTop = new THREE.Vector3(), gap = new THREE.Vector3(), lastHead = Math.floor(pos), grabbing = false, fling = 0;
  /** How high the bar in place i of the belt is. It may swing past its height, or be lifted, but never higher than the title allows. */
  const tall = (i, d, s) => Math.max(0, Math.min(cur[i], TALLEST)) * U * grow(d) + (s === sel ? lift.x * Math.min(0.14, (TALLEST - cur[i]) * U + 0.04) : 0);
  const place = (dt) => {
    const head = Math.floor(pos); let through = 0;
    for (let j = 0; j < M; j++) {
      const s = head - j, i = mod(s, M), d = pos - s, x = X0 + 0.25 - d * PITCH, ms = lane.ms[content(s)];
      if (slotOf[i] !== s) { slotOf[i] = s; cur[i] = ms; vel[i] = 0; wait[i] = 0; }
      if (wait[i] > 0) wait[i] -= dt;
      else if (reduced) cur[i] = ms;
      else if (Math.abs(cur[i] - ms) + Math.abs(vel[i]) > 0.002) for (let n = 3, h = dt / 3; n--;) { vel[i] += (190 * (ms - cur[i]) - 15 * vel[i]) * h; cur[i] += vel[i] * h; }
      else { cur[i] = ms; vel[i] = 0; }
      const h = tall(i, d, s), vis = h > 0.05 ? 1 : 0;
      put(trays, i, x, TOP - 0.035, 0);
      put(body, i, x, TOP, 0, vis, Math.max(h, CAP * 0.9), vis);
      const late = ms > BUDGET, over = late && h > LINE - TOP + 0.12 && x < LX0 - 0.1;
      if (over) put(collars, through++, x, lid.position.y + 0.03, 0);
      const col = late ? LATE : content(s) % 2 ? WHITE : SKY; body.setColorAt(i, col);
      if (s === sel) { tipTop.set(x, TOP + h + (it.mode === 'ride' && it.host === s ? 1.2 * it.k : 0), 0); rig.localToWorld(tipTop); }
    }
    collars.count = through; for (const m of [trays, body, collars]) m.instanceMatrix.needsUpdate = true; body.instanceColor.needsUpdate = true;
    const spin = (pos * PITCH) / 0.2;
    for (let i = 0; i < 16; i++) { const x = -3.3 - i * 1.55 + 0.02; const turn = spin + i * 2.4; put(hubs, i, x, 0.62, 1.0, 1, 1, 1, Math.PI / 2, turn, 0); put(slots, i, x, 0.62, 1.0, 1, 1, 1, Math.PI / 2, turn, 0); }
    hubs.instanceMatrix.needsUpdate = slots.instanceMatrix.needsUpdate = true;
    PX.forEach((x, i) => [-1, 1].forEach((s, k) => put(coils, i * 2 + k, x, 1.1, s * 1.03, 1, lid.position.y - 0.03 - 1.1, 1))); coils.instanceMatrix.needsUpdate = true;
    knob.rotation.y = -pos * 0.35;
  };

  /* ---------- labels ---------- */
  const FOLDS = 'box-sizing:content-box;max-width:var(--room);text-wrap:balance;text-align:center;white-space:normal;';
  const LOOKS = {
    tip: 'display:grid;justify-items:center;padding:9px 16px 10px;border-radius:16px;font:600 15px/1.25 "Special Gothic",system-ui,sans-serif;',
    sign: `${FOLDS}padding:9px 16px;border-radius:14px;background:#F5F5F1;font:700 15px/1.5 "Special Gothic",system-ui,sans-serif;box-shadow:0 5px 0 #B9BCC1;`,
    word: 'z-index:1;width:max-content;',
    spoken: `${FOLDS}display:block;padding:9px 16px;border-radius:16px;background:#FFC42E;font:700 16px/1.3 "Special Gothic",system-ui,sans-serif;box-shadow:0 5px 0 #B78400;transform-origin:50% 100%;`,
  };
  /** A label of its own size, pinned with its middle to a place that `settle` keeps clear of everything else. */
  const pin = (look, target) => {
    const el = document.createElement('div'); el.style.cssText = `position:absolute;left:0;top:0;white-space:nowrap;color:#17181C;visibility:hidden;${LOOKS[look]}`; stage.tags.append(el);
    return Object.assign(stage.label(el, target), { on: false, w: 0, h: 0, x: 0, y: 0, lost: true });
  };
  /** Its size is only read when its words change, as asking for it has the browser lay the page out. While the scene is built it has none yet. */
  const measure = (l) => { l.w = l.el.offsetWidth; l.h = l.el.offsetHeight + 5; };
  /** On a phone the sign and what the snail says take two lines, or they would cover the snail, Pip, the read-out or the rail's print. The label is as wide as those. */
  const fold = (l, s = l.el) => {
    s.style.width = '';
    if (stage.w <= (l === word ? 1000 : 700)) { const r = document.createRange(); r.selectNodeContents(s); s.style.width = `${Math.ceil(Math.max(...[...r.getClientRects()].map((b) => b.width))) + 1}px`; }
    measure(l);
  };
  const tip = pin('tip', tipTop), tipN = document.createElement('b'), tipT = document.createElement('span'), sign = pin('sign', gap); tip.el.append(tipN, tipT); tipN.style.cssText = `font:400 25px/1.1 ${FONT.display};letter-spacing:-.02em`; sign.el.textContent = signs.blank;
  const boxOf = (l, q, x = l.x, y = l.y) => ({ x: q.x + x - l.w / 2, y: q.y + y - l.h / 2, w: l.w, h: l.h }), wider = (b, by) => ({ x: b.x - by, y: b.y - by, w: b.w + by * 2, h: b.h + by * 2 });
  const meet = (a, b) => a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h;
  /** They are all drawn a little too large, so to touch one is no harm. */
  const lies = (box, on) => on.some((b) => meet(wider(box, -2), b));
  const near = new THREE.Vector3();
  let marks = [], walls = [], close = [], floorBox = { x: 0, y: 0, w: 1, h: 1 };  // what labels keep off, the same with less room to spare, and what they stay in
  /**
   * Where a label may be, from its target: over it, which it likes best, else on it, or beside it, r px from its middle. The one
   * over the `snail` doesn't go lower, or it would cover that.
   */
  const about = ({ w, h }, r, snail) => {
    const up = -h / 2 - 9, side = w / 2 + r + 6, ups = [0, -26, -60, ...(snail ? [] : [24, 48, 72])];
    return [...ups.flatMap((y) => [0, 0.25, -0.25, 0.5, -0.5].map((k) => [k * w, up + y])), ...[0, 40, 90, 150, 220].flatMap((far) => [-1, 1].flatMap((s) => [0, 0.5, 1, 1.6, 2.4].map((k) => [s * (side + far), up + k * h])))];
  };
  /**
   * Moves label l, whose target is seen at q, to the best free one of these spots; it likes the first best. It stays where it is
   * while that is as good, and glides when it has to go elsewhere, unless that would take it over something. `all` is what it keeps
   * off, and `snail` how far that reaches from q, if q is over it. False if there is no free one.
   */
  const settle = (l, q, spots, dt, all, snail = null) => {
    if (!spots.length) return false;
    const { w, h } = l, [x0, y0] = spots[0]; let best = null, low = 1e9;
    for (const [x, y] of spots) {
      const cx = clamp(q.x + x, floorBox.x + w / 2, floorBox.x + floorBox.w - w / 2), cy = clamp(q.y + y, floorBox.y + h / 2, floorBox.y + floorBox.h - h / 2);
      let cost = Math.hypot(cx - q.x - x0, cy - q.y - y0) + (l.lost ? 0 : 0.6 * Math.hypot(cx - q.x - l.x, cy - q.y - l.y));
      for (const b of all) { const ox = Math.min(cx + w / 2, b.x + b.w) - Math.max(cx - w / 2, b.x), oy = Math.min(cy + h / 2, b.y + b.h) - Math.max(cy - h / 2, b.y); if (ox > 0 && oy > 0) cost += 400 + Math.min(ox, w) * Math.min(oy, h) / 10; }
      if (snail && Math.abs(cx - q.x) < w / 2 + snail.r && cy + h / 2 > q.y + 4 && cy - h / 2 < q.y + snail.h) cost += it.mode === 'ground' ? 2000 : 150;
      if (cost < low) { low = cost; best = [cx - q.x, cy - q.y]; }
    }
    if (l.lost) { [l.x, l.y] = best; l.dx = l.x; l.dy = l.y; l.lost = false; } else { [l.x, l.y] = best; l.dx = damp(l.dx, l.x, 14, dt); l.dy = damp(l.dy, l.y, 14, dt); }
    // All of them are drawn 6 px or more too large, so less than that is no harm.
    const goes = boxOf(l, q), is = wider(boxOf(l, q, l.dx, l.dy), -5); if (all.some((b) => meet(is, b) && !meet(goes, b))) { l.dx = l.x; l.dy = l.y; }
    return !lies(goes, all);
  };
  /* The blank wait's sign rides along in its gap, clear of what is printed on the rail: under the rail if there is room for it all the
     way, else over it. */
  let hangs = 1;                                         // 1 under the rail, -1 over it
  const gapAt = (d) => stage.project(rig.localToWorld(gap.set(X0 + 0.25 - d * PITCH, TOP, 0.42)));
  /** How far down the front of the rail is at x on the screen, y over its middle. */
  const railAt = (x, y) => { const [p, q] = [0, 6].map((far) => stage.project(rig.localToWorld(near.set(X0 - far, LINE + y, EZ + 0.05)))); return p.y + (x - p.x) * (q.y - p.y) / (q.x - p.x); };
  /** Places for the sign, from q, where its gap is seen: there, or up to `far` px aside, and as high as `y` has it for a sign with its middle at x. */
  const along = (q, far, y) => [0, -15, 15, -30, 30, -45, 45, -65, 65, -90, 90, -120, 120, -150, 150].filter((by) => Math.abs(by) <= far).map((by) => {
    const x = clamp(q.x + by, floorBox.x + sign.w / 2, floorBox.x + floorBox.w - sign.w / 2); return [x - q.x, y(x) - q.y];
  }).filter(([, y]) => q.y + y - sign.h / 2 >= floorBox.y && q.y + y + sign.h / 2 <= floorBox.y + floorBox.h);
  /** Those on that side of the rail. Under it the sign would have to swerve, so there it is only a little. */
  const atRail = (q, side, far = side > 0 ? 15 : 90) => along(q, far, (x) => (side > 0 ? Math.max(q.y, railAt(x - sign.w / 2, -0.06) + sign.h / 2) : railAt(x + sign.w / 2, 0.19) - sign.h / 2));
  const room = (q, spots, all) => spots.some(([x, y]) => !lies(boxOf(sign, q, x, y), all));
  const roomAllAlong = () => { for (let d = 3; d < gapEnd - 3; d += 0.25) { const q = gapAt(d); if (!room(q, atRail(q, 1), close)) return false; } return true; };
  const show = (l, on) => { l.on = on; if (!on) l.lost = true; };
  const choose = (s) => {
    if (s === sel) return; sel = s; lift.x = 0; lift.to = s === null ? 0 : 1; tip.lost = true;
    if (s === null) return;
    const v = lane.ms[content(s)], late = v > BUDGET; tipN.textContent = `${v.toFixed(1)} ms`; tipT.textContent = late ? signs.over.replace('#', (v - 8.3).toFixed(1)) : signs.under;
    tip.el.style.background = late ? C.persimmon : '#fff'; tip.el.style.boxShadow = `0 5px 0 ${late ? '#A8321A' : '#B9BCC1'}`; measure(tip);
  };
  /** Where the pointer is, in px from the window's top left. */
  const mouse = () => [(stage.pointer.x + 1) / 2 * stage.w, (1 - stage.pointer.y) / 2 * stage.h];
  /** The bar under the pointer, or for a fingertip the closest one. */
  const barAt = (slack) => {
    const hit = stage.pick([body]); if (hit && hit.instanceId !== undefined) return slotOf[hit.instanceId];
    if (!slack) return null; let best = null, bd = slack; const [px, py] = mouse();
    for (let i = 0; i < M; i++) { if (cur[i] < 1) continue; const d = pos - slotOf[i]; if (d < 0.6) continue; near.set(X0 + 0.25 - d * PITCH, TOP + cur[i] * U * 0.6, 0); const p = stage.project(rig.localToWorld(near)), q = Math.hypot(p.x - px, p.y - py); if (q < bd) { bd = q; best = slotOf[i]; } }
    return best;
  };

  /* ---------- where the snail is: on a late bar, in the air, or on the floor watching ---------- */
  const from = new THREE.Vector3(), to = new THREE.Vector3(), floorAt = new THREE.Vector3(); let floorYaw = Math.PI + 0.3, floorK = 1, rideK = 1, grown = 1.9, most = 18, gapEnd = 20, hop = [1.5, 1];
  /** Bars it likes: late ones, but not so tall that it would sit on the heading. */
  const likes = (s) => { const v = lanes.before.ms[content(s)]; return v > 9 && v <= most; };
  /** One in view, near the middle of the belt: a bar it likes if there is one, or a place on the glass with no late bar in its face. */
  const free = (s) => [1, 0, -1, -2].every((n) => lane.ms[content(s + n)] <= BUDGET);
  const pickHost = () => { const h = Math.floor(pos), mid = Math.min(8, gapEnd * 0.45); for (const ok of [likes, free, (s) => lane.ms[content(s)] <= most, () => true]) { let best = null, bd = 1e9; for (let s = h - 4; s > h - gapEnd + 1; s--) { const q = Math.abs(h - s - mid); if (ok(s) && q < bd) { bd = q; best = s; } } if (best !== null) return best; } return h - 4; };
  /** Where its foot is on that bar, or will be `later`, in slots. */
  const seat = (v, later = 0) => { const d = pos + later - it.host, h = d < 0 ? 0 : tall(mod(it.host, M), d, it.host);
    // With no late bar in view it rides on the clear lid instead.
    return rig.localToWorld(v.set(X0 + 0.25 - Math.max(0, d) * PITCH, TOP + (d > 2.5 ? Math.max(h, LINE - TOP + 0.045) : h), 0)); };
  const tuck = () => { it.tucked = true; it.ext.to = 0; it.up[0].to = it.up[1].to = 0; it.squash.v = -5; };
  /** Coming back out: one eye, a look both ways, the other eye, then everything else. */
  const peek = async (my, pause) => {
    await stage.wait(pause); if (my !== it.busy) return; it.lx.to = 0.2; it.ly.to = 0; it.up[0].to = 1;
    await stage.wait(0.55); if (my !== it.busy) return; it.lx.to = -1;
    await stage.wait(0.5); if (my !== it.busy) return; it.lx.to = 1;
    await stage.wait(0.5); if (my !== it.busy) return; it.up[1].to = 1;
    await stage.wait(0.35); if (my !== it.busy) return; it.ext.to = 1; it.tucked = false;
    await stage.wait(0.35); if (my !== it.busy) return; if (it.hold) { it.hold = false; jolt(1.2); }
    await stage.wait(0.5); if (my === it.busy) hushed();
  };
  // What the tag over it says, in turn. It stays on the last one. It isn't there while the snail is too small to be seen saying it.
  let talking = false; const wordAt = new THREE.Vector3(), word = pin('word', wordAt);
  const speak = () => {
    const l = lines[name], s = document.createElement('span'); s.textContent = l[Math.min(told[name]++, l.length - 1)]; s.style.cssText = LOOKS.spoken; word.el.replaceChildren(s); fold(word, s); talking = true; word.lost = true; stage.tell('said', s.textContent); keep();
    if (!reduced) s.animate([{ transform: 'scale(.4)' }, { transform: 'none' }], { duration: 500 * K.dev.scale, easing: 'cubic-bezier(.3,1.9,.5,1)' });
  };
  const hushed = () => { talking = false; stage.tell('said', ''); };
  const poke = (direct) => {
    if (it.mode === 'fly' || it.off) return; const my = ++it.busy;
    if (it.mode === 'ride') { const d = pos - it.host; if (direct !== true && (d < 3 || d > gapEnd - 0.5)) { it.host = pickHost(); it.squash.x = 0.2; } it.hold = playing && !reduced; }
    if (reduced) { if (it.tucked) { it.tucked = false; it.ext.to = it.up[0].to = it.up[1].to = 1; it.hold = false; hushed(); } else { tuck(); speak(); } return; }
    tuck(); speak(); peek(my, 1.15);
  };
  /** How big it is as it rides, so many slots out: small in the drum's mouth, half its size once it is out of that. */
  const sizeAt = (d) => rideK * (d < 0.5 ? K.map(d, 0, 0.5, 0.12, 0.45) : K.map(d, 0.5, grown, 0.45, 1));
  /* The jump between the belt and the floor. The shell hangs below its foot while it is upside down, so it is in front of the rail by
     then: it goes forward first, `out` times as eagerly as it goes along, and falls late. Going up is the same way backwards. */
  const AIR = 0.95, front = new THREE.Vector3(), inRig = new THREE.Vector3();
  /** Puts v where a jump from `from` to `end` is at e of its time. */
  const leap = (v, end, e, [high, out]) => {
    const down = end.y < from.y, s = K.smooth(e), u = down ? s : 1 - s, belt = down ? from : end, floor = down ? end : from;
    front.set(Math.sin(rig.rotation.y), 0, Math.cos(rig.rotation.y)); const far = inRig.subVectors(floor, belt).dot(front);
    v.lerpVectors(belt, floor, u); v.y = lerp(belt.y, floor.y, lerp(u * u, u, high / 1.5)) + 4 * e * (1 - e) * high; return v.addScaledVector(front, far * (1 - (1 - u) ** out - u));
  };
  /** Whether its shell goes past the title and past the rail, all the way. */
  const clears = (mode, way) => {
    const ride = mode === 'ride', yaw1 = ride ? rig.rotation.y + Math.PI : floorYaw, soon = playing ? SPEED * AIR : 0;
    for (let e = 0.05; e < 0.97; e += 0.05) {
      const k = lerp(it.k0, ride ? rideK : floorK, e), turn = Math.PI * 2 * K.ease.inOut(e), yaw = lerp(it.yaw0, yaw1, e), r = 0.46 * k, x = (-0.12 * Math.cos(turn) - 0.4 * Math.sin(turn)) * k;
      leap(near, ride ? seat(to, soon * e) : floorAt, e, way); near.x += x * Math.cos(yaw); near.z -= x * Math.sin(yaw); near.y += (0.4 * Math.cos(turn) - 0.12 * Math.sin(turn)) * k;
      // Half as thick as it is broad, so what counts is how it is turned to the rail.
      const a = yaw - rig.rotation.y, thick = 0.1 + (Math.abs(Math.sin(a)) * 0.46 + Math.abs(Math.cos(a)) * 0.24) * k, q = rig.worldToLocal(inRig.copy(near));
      if (q.x - r < LX0 && q.z < EZ + thick && q.y - r < LINE + (q.z > EZ - thick ? 0.19 : -0.1)) return false;
      const mid = stage.project(near); near.y += r; const top = stage.project(near).y, by = mid.y - top; if (title.some((b) => mid.x + by > b.x && mid.x - by < b.x + b.w && top < b.y + b.h + 4)) return false;
    }
    return true;
  };
  /** The way to jump there: as high as it can, up to 1.5, and no more eagerly to the front than it must. */
  const jump = (mode) => { for (let high = 1.5; high > 0.15; high -= 0.1) for (const out of [1, 1.5, 2, 3, 4, 6, 9, 13]) if (clears(mode, [high, out])) return [high, out]; return [0.3, 9]; };
  /** Picks it up and puts it down: into its shell, one somersault, a landing, a pause, one eye. */
  const move = async (mode) => {
    const my = ++it.busy; it.hold = false; hushed(); if (mode === 'ride') it.host = pickHost(); it.watch = null;
    if (reduced) { it.mode = mode; it.tucked = false; it.ext.to = it.up[0].to = it.up[1].to = 1; return; }
    // From here on a poke is for nothing: it would stay behind on the other run's place.
    it.off = true; tuck(); await stage.wait(0.2); if (my !== it.busy) return; it.off = false;
    from.copy(snail.position); it.k0 = it.k; it.yaw0 = snail.rotation.y; it.mode = 'fly'; it.goal = mode; it.t = 0; hop = jump(mode); peek(my, 1.75);
  };
  const barX = (s, v) => rig.localToWorld(v.set(X0 + 0.25 - (pos - s) * PITCH, TOP + 0.6, 0));
  const goal = new THREE.Vector3();
  /** Whether not even its shell is in the picture any more. */
  const gone = () => { const q = stage.project(barX(it.host + 1, dir3)); return q.x < 0 || q.y > stage.h; };
  const crawl = (dt, t) => {
    const riding = (it.mode === 'fly' ? it.goal : it.mode) === 'ride', rideYaw = rig.rotation.y + Math.PI;
    if (it.mode === 'ride') {
      // Carried out of the picture: it comes out again with the next late bar. Moved by hand: it turns up on one that is in view.
      const d = pos - it.host;
      if (playing && !grabbing && d > gapEnd + 1.6 && d < gapEnd + 5) { let s = Math.floor(pos) + 1; while (!likes(s)) s++; it.host = s; }
      else if (d > gapEnd + 1.6 || d < -N || (!playing && (d < 0 || (d > gapEnd - 0.5 && gone())))) { it.host = pickHost(); if (!reduced) it.squash.x = 0.2; }
    }
    if (riding) seat(goal); else goal.copy(floorAt);
    const d = pos - it.host, kGoal = riding ? sizeAt(d) : floorK, yGoal = riding ? rideYaw : floorYaw;
    if (it.mode === 'fly') {
      it.t = Math.min(1, it.t + dt / AIR); const e = it.t; leap(snail.position, goal, e, hop); it.k = lerp(it.k0, kGoal, e); snail.rotation.set(0, lerp(it.yaw0, yGoal, e), Math.PI * 2 * K.ease.inOut(e));
      if (e === 1) { it.mode = it.goal; it.squash.v = -10; if (it.goal === 'ride') jolt(1.2); }
    } else { snail.position.copy(goal); it.k = kGoal; snail.rotation.set(0, yGoal, riding && !it.tucked ? Math.sin(t * 2.6) * 0.025 : 0); }
    const dark = shade.material, lies = it.mode === 'ride' && d > 2.5 && tall(mod(it.host, M), d, it.host) <= LINE - TOP + 0.045;
    dark.opacity = damp(dark.opacity, lies ? 0.55 : 0, 12, dt); shade.visible = dark.opacity > 0.01; shade.position.x = X0 + 0.25 - d * PITCH; shade.scale.setScalar(it.k);
    const calm = it.mode === 'ground'; it.wind = damp(it.wind, it.mode === 'ride' && !it.hold && !it.tucked ? pace / SPEED : 0, 6, dt); it.drape = damp(it.drape, riding && lanes.before.ms[content(it.host)] > BUDGET ? 1 : 0, 9, dt); it.happy = damp(it.happy, riding && !it.tucked ? 1 : 0, 6, dt); it.reach.to = calm ? 0.35 : 1 + 0.25 * Math.sin(t * 1.3);
    if (!it.tucked && calm) {
      // Follows one bar from right to left, then snaps back for the next.
      if (it.watch !== null) { barX(it.watch, dir3); if (dir3.x < goal.x - 2.5 || pos - it.watch > M - 4 || pos < it.watch) it.watch = null; }
      if (it.watch === null) { let bd = 1e9; const h = Math.floor(pos); for (let s = h - 1; s > h - M + 6; s--) { const q = Math.abs(barX(s, dir3).x - goal.x - 2.2); if (q < bd) { bd = q; it.watch = s; } } }
      barX(it.watch, dir3); it.lx.to = clamp((goal.x - dir3.x) / 2.2, -1.1, 1.1); it.ly.to = 0.5;
    } else if (!it.tucked) { it.lx.to = 0.85; it.ly.to = 0.12; }
    const s = it.squash.step(dt); snail.scale.set(it.k / Math.sqrt(Math.max(0.4, s)), it.k * s, it.k / Math.sqrt(Math.max(0.4, s)));
    it.lx.step(dt); it.ly.step(dt);
    // It is bent into shape afresh each time, which is for nothing while it can't be seen.
    const q = stage.project(snail); if (it.mode === 'fly' || (q.x > -150 && q.x < stage.w + 150 && q.y < stage.h + 150)) shape(dt, t);
  };
  const onSnail = (slack = 0) => { const h = stage.pick([feel]); if (h) { const b = stage.pick([cap, body]); return !b || h.distance < b.distance + 0.4; } if (!slack) return false; const q = stage.project(feel), [x, y] = mouse(); return Math.hypot(q.x - x, q.y - y) < slack; };

  /* ---------- controls ---------- */
  let stepping = null, flung = false;
  const keep = () => stage.keep('kept', JSON.stringify({ pos: +pos.toFixed(2), shift, playing, told }));
  const setPlaying = (on) => { playing = on; stepping = null; if (on) choose(null); stage.tell('playing', on ? 1 : 0); keep(); };
  const jolt = (k = 1) => { shakeY.v += 1.5 * k; shakeR.v += (Math.random() - 0.5) * 0.5 * k; pip.squash(3.2 * k); };
  const setLane = (n) => {
    if (n === name || !lanes[n]) return; name = n; lane = lanes[n]; choose(null);
    for (let j = 0; j < M; j++) wait[mod(Math.floor(pos) - j, M)] = j * 0.022;
    // A running belt starts the new run from its first slot. A stopped one shows the same moment in the other version.
    if (playing) shift = -Math.floor(pos);
    for (let j = 0; j < M; j++) { const i = mod(Math.floor(pos) - j, M); slotOf[i] = Math.floor(pos) - j; }
    if (n === 'before') jolt(1.4);
    move(n === 'before' ? 'ride' : 'ground'); keep();
  };
  const step = () => {
    let s = Math.floor(stepping ?? pos) + 1; while (!lane.ms[content(s)]) s++;
    setPlaying(false); fling = pace = 0; stepping = s + 0.98; choose(s);
    if (reduced) { pos = stepping; stepping = null; }
  };
  const scrub = (c) => { setPlaying(false); choose(null); fling = pace = 0; pos += c - content(Math.floor(pos)) - (pos - Math.floor(pos)) + 0.98; };
  let stale = true, lastSlot = -1;
  stage.onSet((key, v) => {
    if (key === 'lane') setLane(v);
    else if (key === 'press') ({ play: () => setPlaying(!playing), step, poke }[v])?.();
    else if (key === 'scrub') scrub(clamp(+v, 0, N - 1));
    else if (['view', 'spots', 'words', 'deck'].includes(key)) stale = true;
  });

  /* ---------- hand on the belt ---------- */
  const dir = new THREE.Vector2(1, 0); let perSlot = 60, vx = 0, idle = 0;
  stage.onDrag((dx, dy, phase) => {
    if (phase === 'end') { grabbing = false; fling = clamp(vx, -18, 18); flung = true; if (!playing) pace = 0; vx = 0; return; }
    if (!grabbing) vx = 0; grabbing = true; stepping = null; choose(null); const ds = (dx * dir.x + dy * dir.y) / perSlot; pos += ds; vx = lerp(vx, ds * 60, 0.4); idle = 0;
  });
  let hovered = null, look = 0, near1 = false;
  const seek = () => { near1 = !grabbing && stage.pointer.inside && onSnail(); if (near1 || grabbing || !stage.pointer.inside) { hovered = null; } else hovered = barAt(0); stage.tell('cursor', grabbing ? 'grabbing' : near1 || hovered !== null ? 'pointer' : 'grab'); if (hovered !== null) choose(hovered); else if (playing) choose(null); };
  stage.onHover(() => { look = 0; });
  // A finger isn't over the window once it is lifted, and may miss by more than a mouse.
  stage.onTap(() => { const finger = !stage.pointer.inside; if (onSnail(finger ? 34 : 0)) return poke(true); const s = barAt(finger ? 48 : 14); if (s === null) { if (!playing) choose(null); return; } setPlaying(false); choose(s); });
  if (!kept) stage.onEnter(() => { for (let j = 0; j < M; j++) { const i = mod(Math.floor(pos) - j, M); wait[i] = j * 0.03; vel[i] = reduced ? 0 : 26; cur[i] += 0.01; } });

  for (const [group, still] of [[lid, [pane, shade, prints]], [ph, [ph.userData.screen]], [face, [panel, lamp, knob, holder]], [holder, [ph]], [knob], [panel], [drum, [face, sh]], [rig, [lid, drum, sh2]]]) { await stage.rest(); K.bake(group, still); }

  /* ---------- where everything stands ---------- */
  const base = new THREE.Vector3(), aim = new THREE.Vector3(), a1 = new THREE.Vector3(), a2 = new THREE.Vector3(); let title = [], deck = [], fh = 1;
  camera.fov = 31;
  const lay = () => {
    const v = String(stage.get('view', '')).split(',').map(Number), w = stage.w, h = stage.h; if (v.length < 19) return;
    // tall is as much of the window as belongs to the first screen. On a wide page it goes on below that, so the belt leaves by the side and not at a cut.
    const [ex, ey, ez, ax, ay, az, yaw, x, z, look, turn, zoom, dx, dy, tall, scale, ride, full, longest] = v;
    U = scale; LINE = TOP + BUDGET * U; rideK = ride; grown = full; most = longest; fh = tall; base.set(ex, ey, ez); aim.set(ax, ay, az);
    PX.forEach((x, i) => [-1, 1].forEach((s, k) => put(pins, i * 2 + k, x, (TOP + LINE) / 2, s * 1.03, 1, LINE - TOP + 0.1, 1))); pins.instanceMatrix.needsUpdate = true;
    rig.rotation.y = yaw; rig.position.set(x, 0, z); face.rotation.y = -yaw - look; panel.rotation.y = turn; cable.position.set(x - 3.9, 0, z + 2.6);
    camera.zoom = zoom; camera.setViewOffset(w, fh, -dx, -dy, w, h); camera.position.copy(base); camera.lookAt(aim); scene.updateMatrixWorld(true); camera.updateMatrixWorld();
    const onFloor = (v, x, y) => { dir3.set(x / w * 2 - 1, 1 - y / h * 2, 0.5).unproject(camera).sub(camera.position); v.copy(camera.position).addScaledVector(dir3, -camera.position.y / dir3.y); v.y = 0; };
    const [sits, hides] = String(stage.get('spots', '0,0,1 0,0,1')).split(' ').map((p) => p.split(',').map(Number)); onFloor(floorAt, sits[0], sits[1]); floorK = sits[2]; onFloor(pip.position, hides[0], hides[1]); pip.scale.setScalar(hides[2]); pip.rotation.y = Math.atan2(camera.position.x - pip.position.x, camera.position.z - pip.position.z); pip.updateMatrixWorld(true);
    a1.set(-5, TOP, 0); const p = stage.project(rig.localToWorld(a1)); a2.set(-5 - PITCH, TOP, 0); const q = stage.project(rig.localToWorld(a2)); dir.set(q.x - p.x, q.y - p.y); perSlot = dir.length(); dir.normalize();
    // The rail has its limit printed on it as often as there is room for all of the words.
    prints.count = Math.max(1, [0, 1, 2, 3, 4].filter((i) => { const q = stage.project(rig.localToWorld(a1.set(printX(i) - 1.3, LINE, EZ))); return q.x > 4 && !q.behind; }).length);
    // The slot at which the belt leaves the picture, for the blank wait's sign.
    for (gapEnd = 4; gapEnd < M - 2; gapEnd++) { a1.set(X0 - gapEnd * PITCH, TOP, 0); const q = stage.project(rig.localToWorld(a1)); if (q.x < 30 || q.y > fh - 40) break; }
    // Labels keep off the title, the controls, the phone, the drum's read-out and Pip.
    const around = (points, by) => { const s = points.map((p) => stage.project(p)), x = Math.min(...s.map((p) => p.x)) - by, y = Math.min(...s.map((p) => p.y)) - by; return { x, y, w: Math.max(...s.map((p) => p.x)) + by - x, h: Math.max(...s.map((p) => p.y)) + by - y }; }, four = [[-1, -1], [1, -1], [-1, 1], [1, 1]];
    title = K.places(stage.get('words')); deck = K.places(stage.get('deck'));
    const seen = around(four.map(([x, y]) => ph.localToWorld(new THREE.Vector3(x / 2, y * K.PHONE.h / 2, 0))), 6), told = around(four.map(([x, y]) => panel.localToWorld(new THREE.Vector3(Math.sin(x * LA / 2) * (R + 0.04), LY + y * 0.31, Math.cos(LA / 2) * (R + 0.04)))), 6), hidden = around([[-1.3, 0], [1.3, 0], [0, 2.3]].map(([x, y]) => pip.localToWorld(new THREE.Vector3(x * PR, y * PR, 0))), 0);
    [walls, close] = [[10, 6], [4, 0]].map(([keys, him]) => [...title.map((b) => wider(b, 6)), ...deck.map((b) => wider(b, keys)), seen, told, wider(hidden, him)]);
    // What the snail says keeps off the rail's print as well.
    marks = Array.from({ length: w > 700 && w <= 1000 ? prints.count : 0 }, (_, i) => [-0.9, 0, 0.9].map((by) => around([[-0.45, -0.12], [0.45, -0.12], [-0.45, 0.12], [0.45, 0.12]].map(([x, y]) => rig.localToWorld(new THREE.Vector3(printX(i) + by + x, LINE + 0.02 + y, EZ + 0.05))), 1))).flat();
    const nav = fh < h ? 74 : 4; floorBox = { x: 12, y: nav, w: w - 24, h: fh - nav - 8 };
    // On the labels, as the engine writes the layer's own style anew when it moves.
    sign.el.style.setProperty('--room', w > 700 ? 'none' : '200px'); word.el.style.setProperty('--room', w > 1000 ? 'none' : '200px');
    if (talking) fold(word, word.el.firstElementChild); if (sign.w) { fold(sign); hangs = roomAllAlong() ? 1 : -1; }
    for (const l of [tip, sign, word]) l.lost = true;
  };
  stage.onResize(() => { stale = true; });
  /* ---------- every frame ---------- */
  let back = !!kept;
  stage.onFrame((dt, time) => {
    if (stale) { stale = false; lay(); }
    // Unpainted clay stood here while the scene was away, and that is how it stands at first. A belt that runs goes on from there.
    if (back && stage.clay) { back = false; if (playing && name === 'before') { pos = START; shift = 0; it.host = HOST; it.squash.x = 1; lastHead = Math.floor(pos); } }
    const { sx, sy } = stage.pointer; camera.position.set(base.x + sx * 0.5, base.y + sy * 0.28, base.z); camera.lookAt(aim); camera.updateMatrixWorld();
    hover.to = playing && (hovered !== null || (near1 && it.mode === 'ride')) ? 0.16 : 1; hover.step(dt); if ((idle += dt) > 0.08) vx = 0;
    if (stepping !== null) { pos = damp(pos, stepping, 9, dt); if (stepping - pos < 0.004) { pos = stepping; stepping = null; } }
    else if (!grabbing) { pace = damp(pace, playing && !(it.hold && name === 'before') ? SPEED * hover.x : 0, 7, dt); fling = damp(fling, 0, 3.4, dt); if (playing || pace > 0.02) pos += (reduced && !playing ? 0 : pace) * dt; if (Math.abs(fling) > 0.05) pos += fling * dt; else flung = false; }
    if (sel !== null && (pos - sel > M - 3 || (stepping === null && sel > pos))) choose(null);
    // A late frame knocks the lid as it pushes through its front edge.
    const head = Math.floor(pos - 2.6); if (head !== lastHead) { if (head > lastHead && lane.ms[content(head)] > BUDGET) jolt(lane.ms[content(head)] / 15); lastHead = head; }
    lid.position.y = LINE + shakeY.step(dt) * 1.0; lid.rotation.x = shakeR.step(dt) * 0.35; lift.step(dt);
    if (--look < 0) { look = 8; seek(); }
    place(dt); play(); readout(); crawl(dt, time);
    hush.to = name === 'after' ? 1 : 0; hush.step(dt); muffs.position.y = hush.x * PR * 0.5; muffs.rotation.x = -hush.x * 0.5;
    // The page hears of the slot when it changes, and of a time once the belt stands: the same one the drum shows, or the chosen bar's.
    const c = content(Math.floor(pos)), v = sel !== null ? lane.ms[content(sel)] : at(c), stands = !playing && (sel !== null || (!grabbing && !flung && stepping === null && pace <= 0.02));
    if (c !== lastSlot) { lastSlot = c; stage.tell('slot', c); keep(); } stage.tell('stands', !stands ? '' : v ? v.toFixed(1) : '0');
    // What the snail says comes first. The bar's time keeps off that and off the snail, and waits where there is no room for both.
    wordAt.copy(snail.position); wordAt.y += (0.8 + 0.38 * clamp(it.ext.x)) * it.k;
    const unit = perSlot / PITCH, size = unit * it.k, top = stage.project(wordAt), itself = { x: top.x - 0.8 * size, y: top.y, w: 1.6 * size, h: stage.project(snail.position).y - top.y }, taken = [];
    show(word, talking && it.k >= 0.5);
    if (word.on) { const own = { r: 0.8 * size, h: size }; settle(word, top, about(word, own.r, own), dt, [...walls, ...marks], own); taken.push(wider(boxOf(word, top, word.dx, word.dy), 6), itself); }
    show(tip, sel !== null);
    if (tip.on) {
      const q = stage.project(tipTop), r = 0.4 * unit, own = it.mode === 'ride' && sel === it.host ? { r, h: 1.2 * size } : null;
      if (settle(tip, q, about(tip, r, own), dt, [...walls, ...taken], own)) taken.push(wider(boxOf(tip, q, tip.dx, tip.dy), 6)); else show(tip, false);
    }
    // The blank wait's sign, for as long as its gap is in the picture. The snail may have its place, once the belt has stood: then it
    // goes to the rail's other side, or over the snail.
    let blank = false;
    if (lane.lead > 0) {
      let start = Math.floor(pos) - c; if (pos - start < lane.lead * 0.5) start -= N; const d = pos - start - lane.lead / 2, q = gapAt(d);
      if (!sign.w) { fold(sign); stale = sign.w > 0; }   // once it has a size, `lay` can say where there is room for it
      else if (d > 3 && d < gapEnd && q.x > 0) {
        const all = [...close, ...taken, itself]; let spots = atRail(q, hangs, playing ? undefined : 150);
        if (!room(q, spots, all) && (!playing || room(q, spots, close))) spots = [atRail(q, -hangs, 150), along(q, 150, () => itself.y - sign.h / 2 - 9)].find((l) => room(q, l, all)) ?? [];
        blank = settle(sign, q, spots, dt, all);
      }
    }
    show(sign, blank);
    ph.rotation.y = Math.sin(time * 0.7) * 0.03 + sx * 0.05;
  });
  stage.tell('playing', playing ? 1 : 0); stage.tell('said', '');
  // The other run may have been picked while all this was being made.
  setLane(stage.get('lane', name));
}

/* ---------- the snail: one soft skin for body and eye stalks, reshaped every frame ---------- */
/** Returns the group, its state `it`, shape(dt, time) to call every frame, and `feel`, the unseen ball a pointer can hit. */
function makeSnail(K, parent) {
  const { THREE, C, mat, mesh, spring, clamp, lerp, reduced } = K, o = new THREE.Object3D();
  const snail = new THREE.Group(); snail.rotation.order = 'YXZ'; parent.add(snail);
  const RINGS = 24, SIDES = 14, SR = 12, SS = 8;
  const skin = (() => {
    const tubes = [[RINGS, SIDES], [SR, SS], [SR, SS]], n = tubes.reduce((a, t) => a + t[0] * t[1], 0), g = new THREE.BufferGeometry(), ix = []; let k = 0;
    for (const [r, s] of tubes) { for (let i = 0; i < r - 1; i++) for (let j = 0; j < s; j++) { const a = k + i * s + j, c = k + i * s + (j + 1) % s; ix.push(a, a + s, c, c, a + s, c + s); } k += r * s; }
    g.setAttribute('position', new THREE.BufferAttribute(new Float32Array(n * 3), 3)); g.setIndex(ix);
    const m = mesh(g, mat.plastic(C.pink, { roughness: 0.34 })); m.frustumCulled = false; snail.add(m); return m;
  })();
  // How thick it is along its length, tail to nose. The last six rings round off the head.
  const thick = [[0, 0.02], [0.08, 0.075], [0.22, 0.15], [0.4, 0.2], [0.56, 0.18], [0.72, 0.135], [0.86, 0.13], [0.94, 0.16], [1, 0.16]];
  const along = Array.from({ length: RINGS }, (_, i) => { const r = RINGS - 6; if (i < r) return [i / (r - 1) * 0.94, 1]; const a = (i - r + 1) / 6 * Math.PI / 2; return [0.94 + 0.12 * Math.sin(a), Math.cos(a)]; });
  const girth = along.map(([s, c]) => { let i = 1; while (i < thick.length - 1 && thick[i][0] < s) i++; const [a, x] = thick[i - 1], [d, y] = thick[i]; return lerp(x, y, clamp((s - a) / (d - a))) * c; });
  const coil = new THREE.Group(); snail.add(coil);
  { // A real coil: each turn is 0.6 of the last one, and the grooves are a little darker.
    const T = 2.5, SEG = 90, W = 14, Q = 0.6, c0 = 0.335, a0 = -0.96, ps = [], cs = [], ix = [], base3 = new THREE.Color(C.persimmon), v = new THREE.Color();
    for (let i = 0; i <= SEG; i++) {
      const u = i / SEG * T, q = Q ** u, a = a0 + u * Math.PI * 2, c = c0 * q, r = c * 0.34, z = 0.235 * q ** 0.6;
      for (let j = 0; j < W; j++) { const w = j / W * Math.PI * 2, rad = c + Math.cos(w) * r; ps.push(Math.cos(a) * rad, Math.sin(a) * rad, Math.sin(w) * z); v.copy(base3).multiplyScalar(lerp(0.42, 1, K.smooth(Math.abs(Math.sin(w)) * 1.35 + (u < 1 ? Math.max(0, Math.cos(w)) : 0)))); cs.push(v.r, v.g, v.b); }
    }
    for (let i = 0; i < SEG; i++) for (let j = 0; j < W; j++) { const a = i * W + j, c = i * W + (j + 1) % W; ix.push(a, c, a + W, a + W, c, c + W); }
    const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(ps, 3)); g.setAttribute('color', new THREE.Float32BufferAttribute(cs, 3)); g.setIndex(ix); g.computeVertexNormals();
    const eye = K.ball(0.1, mat.plastic(C.persimmon, { roughness: 0.3 }), { seg: 14, cast: false }); eye.scale.z = 0.95;
    coil.add(mesh(g, mat.plastic('#FFFFFF', { vertexColors: true, roughness: 0.3, side: THREE.DoubleSide })), eye);
    const lip = mesh(new THREE.TorusGeometry(1, 0.17, 8, 26), mat.plastic('#FFD9CC'), { cast: false }), hole = mesh(new THREE.CircleGeometry(1, 26), new THREE.MeshBasicMaterial({ color: '#3A0E06', side: THREE.DoubleSide }), { cast: false, receive: false });
    for (const m of [lip, hole]) { m.quaternion.setFromRotationMatrix(new THREE.Matrix4().makeBasis(new THREE.Vector3(Math.cos(a0), Math.sin(a0), 0), new THREE.Vector3(0, 0, 1), new THREE.Vector3(Math.sin(a0), -Math.cos(a0), 0))); m.position.set(Math.cos(a0) * c0, Math.sin(a0) * c0, 0); m.scale.set(c0 * 0.34, 0.235, 0.2); coil.add(m); }
  }
  const whites = instances(THREE, new THREE.SphereGeometry(0.1, 20, 14), mat.plastic('#FFFFFF', { roughness: 0.16 }), 2, snail, false), irises = instances(THREE, new THREE.SphereGeometry(0.1025, 18, 8, 0, Math.PI * 2, 0, 0.74).rotateX(Math.PI / 2), mat.plastic(C.ink, { roughness: 0.12 }), 2, snail, false), lids = instances(THREE, new THREE.SphereGeometry(0.11, 18, 8, 0, Math.PI * 2, 0, Math.PI / 2), mat.plastic(C.pink, { roughness: 0.34, side: THREE.DoubleSide }), 2, snail, false);
  const smile = mesh(new THREE.TorusGeometry(0.066, 0.014, 6, 16, 2.3).rotateZ(-Math.PI / 2 - 1.15), mat.rubber('#3A1420'), { cast: false }); snail.add(smile);
  const feel = new THREE.Mesh(new THREE.SphereGeometry(0.66, 10, 8)); feel.visible = false; feel.position.set(0.05, 0.45, 0); snail.add(feel);
  // Its state. cam is the side the visitor sees: the snail always shows its left, so that is -z.
  const it = { mode: 'ride', host: 28, busy: 0, off: false, hold: false, tucked: false, ext: spring(1, 90, 11), reach: spring(1, 40, 9), up: [spring(1, 130, 10), spring(1, 130, 10)], squash: spring(1, 330, 11), lx: spring(0.7, 150, 17), ly: spring(0.1, 150, 17), wind: 1, happy: 1, drape: 1, blink: 2, shut: 0, k: 1, t: 1, yaw: 0, watch: null };
  const CAM = -1, dir3 = new THREE.Vector3(), Z = new THREE.Vector3(0, 0, 1), XX = new THREE.Vector3(1, 0, 0), qa = new THREE.Quaternion(), pt = [0, 0, 0], pa = [0, 0, 0], pb = [0, 0, 0];
  /** Its middle line at s (0 tail, 1 nose, a little past 1 for the round of the head). All of it shrinks into the shell as ext goes to 0. */
  const spine = (s, out, ext, reach, yaw, drape, t) => {
    let x, y, z = 0;
    if (s < 0.56) { const k = s / 0.56; x = lerp(-0.74, 0.2, k); y = 0.075 + Math.max(0, Math.sin(k * 9 - t * 3.2)) * 0.014 * (1 - drape); if (x < -0.24) y -= drape * 1.25 * (x + 0.24) ** 2; }
    else {
      const k = (s - 0.56) / 0.44, i = 1 - k, cx = 0.44 + reach * 0.16, dx = 0.52 + reach * 0.3, cy = 0.36, dy = 0.53 + 0.03 * Math.sin(t * 2.3);
      if (k <= 1) { x = i * i * i * 0.2 + 3 * i * i * k * 0.46 + 3 * i * k * k * cx + k * k * k * dx; y = i * i * i * 0.075 + 3 * i * i * k * 0.05 + 3 * i * k * k * cy + k * k * k * dy; } else { x = dx + (dx - cx) * 3 * (k - 1); y = dy + (dy - cy) * 3 * (k - 1); }
      const w = K.smooth(k) * yaw, rx = x - 0.2; x = 0.2 + rx * Math.cos(w); z = -rx * Math.sin(w);
    }
    out[0] = lerp(0.2, x, ext); out[1] = lerp(0.09, y, ext); out[2] = z * ext;
  };
  const shape = (dt, t) => {
    const ext = clamp(it.ext.step(dt), 0, 1.14), out = clamp(ext), reach = it.reach.step(dt), yaw = clamp(0.22 - it.lx.x * 0.3, -0.1, 0.6) * -CAM, a = skin.geometry.attributes.position.array, lx = it.lx.x, ly = it.ly.x; let n = 0;
    for (let i = 0; i < RINGS; i++) {
      const s = along[i][0]; spine(s, pt, ext, reach, yaw, it.drape, t); spine(Math.max(0, s - 0.02), pa, ext, reach, yaw, it.drape, t); spine(s + 0.02, pb, ext, reach, yaw, it.drape, t);
      const tx = pb[0] - pa[0], ty = pb[1] - pa[1], tz = pb[2] - pa[2], l = Math.hypot(tx, ty, tz) || 1, h = Math.hypot(tx, tz) || 1, bx = -tz / h, bz = tx / h, nx = -bz * ty / l, ny = (bz * tx - bx * tz) / l, nz = bx * ty / l;
      const g = girth[i] * lerp(0.5, 1, out), foot = 1 - K.smooth((s - 0.5) / 0.2), low = lerp(1, 0.4, foot), wide = lerp(1, 1.12, foot);
      for (let j = 0; j < SIDES; j++) { const w = j / SIDES * Math.PI * 2, c = Math.cos(w) * g * wide, u = Math.sin(w) * g * (Math.sin(w) < 0 ? low : 1); a[n++] = pt[0] + bx * c + nx * u; a[n++] = pt[1] + ny * u; a[n++] = pt[2] + bz * c + nz * u; }
    }
    // Two stalks from the top of the head. Tucked in, they start at the shell's door, so one eye can come out alone.
    spine(0.98, pt, ext, reach, yaw, it.drape, t);
    const hx = lerp(lerp(0.1, 0.31, Math.min(1, Math.max(0, it.up[0].x, it.up[1].x) * 4)), pt[0], out), hy = lerp(0.12, pt[1] + 0.12, out), hz = pt[2];
    if ((it.blink -= reduced ? 0 : dt) < 0) { it.blink = 1.8 + ((t * 5.7) % 3); it.shut = 0.14; } it.shut -= dt;
    dir3.set(lx, ly, 0.62 * CAM).normalize(); qa.setFromUnitVectors(Z, dir3);
    for (let e = 0; e < 2; e++) {
      const side = e ? 1 : -1, up = Math.max(0, it.up[e].step(dt)), top = hy + lerp(0.5, 0.36, out) * up, fz = side * 0.085, z0 = hz + side * 0.06, fx = lerp(0.1, 0.03, out) + lx * 0.09 - it.wind * (0.2 - 0.02 * Math.sin(t * 17 + e)) + Math.sin(t * 1.7 + e * 2) * 0.014;
      // The middle line of a stalk: up and a little back. From the shell it first comes forward out of the door, then up.
      const inn = 1 - out, sx = (k) => hx + fx * k * k * up - inn * 0.2 * Math.max(0, 1 - k / 0.42) ** 2, sy = (k) => hy - 0.05 + (top - hy + 0.05) * lerp(k, k ** 1.7, inn);
      for (let i = 0; i < SR; i++) {
        const k = i / (SR - 1), r = lerp(0.048, 0.032, k) * Math.min(1, up * 8), cx = sx(k), cy = sy(k), cz = z0 + fz * k * up; let tx = sx(k + 0.03) - sx(k - 0.03), ty = sy(Math.max(0, k) + 0.03) - sy(Math.max(0, k - 0.03)); const l = Math.hypot(tx, ty) || 1; tx /= l; ty /= l;
        for (let j = 0; j < SS; j++) { const w = j / SS * Math.PI * 2, c = Math.cos(w) * r; a[n++] = cx + ty * c; a[n++] = cy - tx * c; a[n++] = cz + Math.sin(w) * r; }
      }
      const size = up < 0.05 ? 0 : Math.min(1, 0.35 + up * 0.65), shut = it.shut > 0 ? 1 : it.happy * 0.34;
      o.position.set(hx + fx * up, top + 0.045, z0 + fz * up); o.scale.setScalar(size); o.quaternion.copy(qa); o.updateMatrix(); whites.setMatrixAt(e, o.matrix); irises.setMatrixAt(e, o.matrix);
      o.quaternion.setFromAxisAngle(XX, lerp(-1.3, 1.25, shut) * CAM); o.updateMatrix(); lids.setMatrixAt(e, o.matrix);
    }
    o.quaternion.identity(); for (const m of [whites, irises, lids]) m.instanceMatrix.needsUpdate = true;
    skin.geometry.attributes.position.needsUpdate = true; skin.geometry.computeVertexNormals();
    smile.visible = out > 0.6; smile.position.set(pt[0] + 0.105, pt[1] + 0.02, pt[2] + CAM * 0.115); smile.rotation.y = Math.atan2(0.7, CAM * 0.75);
    coil.position.set(-0.12, lerp(0.37, 0.43, out) + 0.008 * Math.sin(t * 2.3) * out, 0); coil.rotation.z = lerp(-0.1, 0.08, out);
  };
  return { snail, it, shape, feel };
}

/* ---------- a tape measure that has read its heading, with the snail on top ---------- */
export async function tape(stage, K) {
  const { THREE, C, mat, mesh, box, plate, puck, blob, canvasTex, screenMesh, studio, clamp, damp, reduced, FONT } = K, { scene, camera } = stage;
  const butter = mat.plastic(C.butter), ink = mat.rubber('#17181C'), steel = mat.metal(), red = mat.plastic(C.persimmon), group = (...m) => { const g = new THREE.Group(); g.add(...m); return g; };

  /* the case: x runs from the mouth (0) to its back */
  const CW = 2.06, CH = 1.34, BLADE = 0.64;
  const outline = (e) => { const s = new THREE.Shape(), r = 0.17 + e, x0 = 0.06 - e, x1 = CW - 0.06 + e, y0 = 0.05 - e, y1 = CH - 0.05 + e; s.moveTo(x0 + r, y0); s.lineTo(x1 - r, y0); s.quadraticCurveTo(x1, y0, x1, y0 + r); s.lineTo(x1, y1 - 0.5); s.bezierCurveTo(x1, y1 - 0.16, x1 - 0.18, y1, x1 - 0.52, y1); s.lineTo(x0 + 0.72, y1); s.bezierCurveTo(x0 + 0.32, y1, x0 + 0.02, y1 - 0.34, x0, y1 - 0.72); s.lineTo(x0, y0 + r); s.quadraticCurveTo(x0, y0, x0 + r, y0); return s; };
  const half = (e, d, bev, material) => { const g = new THREE.ExtrudeGeometry(outline(e - bev), { depth: d - bev * 2, bevelEnabled: true, bevelThickness: bev, bevelSize: bev, bevelSegments: 4, curveSegments: 10 }); g.translate(0, 0, -d / 2 + bev); return mesh(g, material); };
  const D = 0.84, F = D / 2, body = group(half(0, D, 0.07, butter), half(0.035, 0.2, 0.03, ink), box(0.2, 0.17, BLADE + 0.1, 0.04, ink, { at: [0.05, 0.115, 0] }), plate(1.3, 0.62, 0.05, 0.14, ink, { bevel: 0.02, at: [1.1, 0.74, F + 0.005] }));
  for (const [x, y] of [[0.27, 0.24], [1.79, 0.24]]) body.add(puck(0.052, 0.04, 0.014, steel, { seg: 16, at: [x, y, F], rot: [Math.PI / 2, 0, 0] }));
  const lock = box(0.36, 0.17, 0.36, 0.06, red, { at: [0.27, 1.03, 0], rot: [0, 0, 0.98] }); body.add(lock);
  const lcd = canvasTex(400, 176), face = screenMesh(lcd, 1.18, 0.5, 0.09); face.position.set(1.1, 0.74, F + 0.034); body.add(face); K.bake(body, [face, lock]); scene.add(body);
  let shown = -1; const read = (n) => { if (n === shown) return; shown = n; lcd.redraw((g, w, h) => { g.fillStyle = C.sky; g.fillRect(0, 0, w, h); g.fillStyle = C.ink; g.textAlign = 'center'; g.textBaseline = 'middle'; g.font = `92px ${FONT.display}`; g.fillText(`${n} px`, w / 2, h * 0.54); }); };

  /* the blade, printed in the page's own pixels, in two lengths so the print stays sharp; and the hook at its end */
  const strip = new THREE.PlaneGeometry(1, BLADE, 1, 8).rotateX(-Math.PI / 2).translate(0.5, 0, 0); { const p = strip.attributes.position; for (let i = 0; i < p.count; i++) p.setY(i, 0.07 + 0.42 * p.getZ(i) ** 2); strip.computeVertexNormals(); }
  const blades = [0, 1].map(() => { const map = canvasTex(1024, 96); return mesh(strip, new THREE.MeshPhysicalMaterial({ map, roughness: 0.4, clearcoat: 0.6, clearcoatRoughness: 0.2, side: THREE.DoubleSide })); }); scene.add(...blades);
  const hook = K.bake(group(box(0.07, 0.27, BLADE + 0.12, 0.03, steel, { at: [-0.035, 0.135, 0] }), box(0.3, 0.035, BLADE * 0.72, 0.012, steel, { at: [0.12, 0.115, 0] }), ...[-0.12, 0.12].map((z) => puck(0.045, 0.03, 0.012, red, { seg: 14, at: [0.16, 0.14, z] })))); scene.add(hook);
  const pool = blob(4.4, 1.5, 0.6, '#454B59'), under = blob(CW * 1.3, 1.5, 0.75), under2 = blob(1, 1.1, 0.55); pool.material.userData.shade = false; for (const [m, y] of [[pool, 0.002], [under2, 0.004], [under, 0.006]]) { m.position.y = y; scene.add(m); }
  studio(stage, { area: 11, floor: 0, shade: '#000000', opacity: 0.4, key: 3.1, env: 0.6, blur: 7, from: [-4, 9, 6] });

  const { snail, it, shape, feel } = makeSnail(K, scene); snail.rotation.y = Math.PI; it.drape = 0.62;
  const SK = 0.86;

  /* ---------- framing: the blade's front edge runs along under the words, from their first pixel to their last ---------- */
  const PITCH = 0.47; let ppu = 90, x0 = 0, len = 6, px = 0, stale = true; camera.fov = 15;
  const fit = () => {
    const w = stage.w, h = stage.h, [left, right, em] = String(stage.get('words', '')).split(',').map(Number); if (!em || w < 2) return;
    // The case stands a little beside the last letter, or in their one yellow the two would look like one thing. The tape goes on to it.
    const beside = em * 0.09; px = Math.round(right - left);
    ppu = Math.min(em * 2.2, w - right - beside - 18) / (CW + 0.05); const cx = w / 2, cy = h - em * 0.5;
    const dist = h / 2 / Math.tan(camera.fov * Math.PI / 360) / ppu; camera.near = 1; camera.far = dist + 30; camera.setViewOffset(w, h, w / 2 - cx, h / 2 - cy, w, h); camera.position.set(0, Math.sin(PITCH) * dist, Math.cos(PITCH) * dist); camera.lookAt(0, 0, 0); camera.updateMatrixWorld();
    const all = right - left + beside; x0 = (left - cx) / ppu; len = all / ppu; hook.position.x = x0;
    // Drawn as seen: x in page pixels, y already squeezed by the angle it is looked at from.
    const cw = all / 2, ch = BLADE * ppu * Math.sin(PITCH), fs = ch * 0.62;
    blades.forEach((m, i) => { m.position.x = x0 + i * len / 2; m.material.map.redraw((g, W, H) => {
      g.setTransform(W / cw, 0, 0, H / ch, -i * W, 0); g.fillStyle = C.chalk; g.fillRect(0, 0, all, ch); g.fillStyle = C.ink; g.textAlign = 'center'; g.textBaseline = 'alphabetic';
      for (let x = 10; x < all; x += 10) g.fillRect(x - 0.6, 0, 1.2, ch * (x % 100 ? (x % 50 ? 0.22 : 0.36) : 0.3));
      g.font = `700 ${fs}px ${FONT.text}`; for (let x = 100; x < px - fs; x += 100) { const tw = g.measureText(x).width + fs * 0.7; g.fillStyle = C.persimmon; g.beginPath(); g.roundRect(x - tw / 2, ch * 0.3, tw, ch * 0.62, ch * 0.16); g.fill(); g.fillStyle = C.ink; g.fillText(x, x, ch * 0.3 + ch * 0.31 + fs * 0.35); }
    }); }); shown = -1;
  };
  stage.onResize(() => { stale = true; });

  /* ---------- let go, and the case runs home along the tape, in front of the words, with the snail on top; then it measures again ---------- */
  let p = 1, v = 0, phase = 'out', hold = 0, told = true, wake = 0, lean = 0, knock = 0; const bump = K.spring(0, 420, 13);
  const measure = () => { if (reduced) { stage.emit('measured', px); return; } if (phase !== 'out' || p < 0.96) return; phase = 'in'; v = 0.6; told = false; lock.position.y -= 0.05; hold = 0; };
  /** Into the shell; then one eye, a look about, and out again. */
  const poke = () => { if (reduced) return; wake = 1; it.tucked = true; it.ext.to = it.up[0].to = it.up[1].to = 0; it.squash.v = -6; };
  stage.onSet((key, v) => { if (key === 'press' && v === 'measure') measure(); else if (key === 'buzz') navigator.vibrate?.(10); else if (key === 'words') stale = true; });
  const onSnail = () => stage.pick([feel]);
  stage.onTap(() => (onSnail() ? poke() : measure()));
  stage.onFrame((dt, t) => {
    if (stale) { stale = false; fit(); }
    if (phase === 'in') { v -= 13 * dt; p += v * dt; if (p <= 0) { p = 0; phase = 'hold'; hold = 0.7; v = 0; bump.v = 9; it.squash.v = -9; it.shut = 0.32; knock = 1; } }
    else if (phase === 'hold') { if ((hold -= dt) < 0) { phase = 'out'; v = 0; lock.position.y += 0.05; } }
    else if (p !== 1 || v) { for (let n = Math.ceil(dt / 0.008), h = dt / n; n-- > 0;) { v += (26 * (1 - p) - 8.4 * v) * h; p += v * h; } if (Math.abs(1 - p) + Math.abs(v) < 0.002) { p = 1; v = 0; } if (!told && p > 0.985) { told = true; stage.emit('measured', px); } }
    const mouth = x0 + len * p, vx = v * len, sq = bump.step(dt); body.position.x = mouth; body.rotation.z = -sq * 0.1; read(Math.round(px * clamp(p)));
    blades.forEach((m) => { const n = clamp((mouth + 0.12 - m.position.x) / (len / 2), 0.0001, 1); m.scale.x = n * len / 2; m.material.map.repeat.x = n; m.visible = n > 0.001; });
    under.position.x = mouth + CW / 2; pool.position.x = under.position.x - 0.3; under2.scale.x = Math.max(0.01, (mouth - x0) * 1.06); under2.position.x = (mouth + x0) / 2;

    // Wind in the eyes on the way home, a jolt, and a slow reverse.
    if (wake) { wake += dt; const s = wake - 1; if (s > 1.1) it.up[0].to = 1; if (s > 2.4) it.up[1].to = 1; if (s > 2.8) { it.ext.to = 1; it.tucked = false; wake = 0; } }
    it.wind = damp(it.wind, phase === 'in' ? 1.5 : 0, phase === 'in' ? 14 : 5, dt); it.happy = damp(it.happy, phase === 'in' ? 0 : 0.8, 8, dt); it.reach.to = phase === 'in' ? 0.5 : 0.85 + 0.2 * Math.sin(t * 0.9); lean = damp(lean, clamp(vx * 0.02, -0.16, 0.1), 9, dt);
    const s = Math.max(0.4, it.squash.step(dt)), at = stage.pointer, sx = mouth + CW * 0.57;
    if (phase === 'in') { it.lx.to = 1; it.ly.to = 0; } else if (wake) { it.lx.to = Math.sin(wake * 5) * 0.9; it.ly.to = 0; } else if (at.inside) { it.lx.to = clamp((sx - (at.x * stage.w / 2) / ppu) / 1.6, -1, 1); it.ly.to = clamp(at.y * 0.5 - 0.1, -0.4, 0.4); } else { it.lx.to = 0.35 + 0.6 * Math.sin(t * 0.55); it.ly.to = 0.08; }
    snail.position.set(sx, CH - 0.015 + sq * 0.12, 0); snail.rotation.z = lean; snail.scale.set(SK / Math.sqrt(s), SK * s, SK / Math.sqrt(s)); it.lx.step(dt); it.ly.step(dt); shape(dt, t);
  });
  stage.tell('cursor', 'pointer');
}
