// The apps: a turntable with a station for each of the three, then the job in two halves as the two sides of a staff badge, and
// last a card reader with a lesson from shipping. Each has its own window, and is built, drawn and taken down by itself.
//
// All three hear
//   frame     "unit,x,y": px for one unit of the scene's world, and where its middle goes, in px from the window's top left. The
//             page works it out along with its words, so the two never disagree about the window. For the badge the place is that
//             of the peg, and two more numbers say how long the lanyard is, and how far below the peg the middle of it all hangs
// and tell    cursor  "default" | "pointer" | "grab" | "grabbing"
//
// "apps", the turntable. The page sets
//   names     "EV Charging|Operations|Z1", for the rim. As it is built, not later
//   station   0 | 1 | 2: the app in front: EV Charging, Operations or Z1
//   phone0    0..3, phone1 0..2: which of the EV app's and the operations app's phones stands in front
//   honk      1 each time the car's horn is pressed
//   nudge     1 each time a cone is pushed
//   catch     1 each time the key that lies over Pip is pressed
// and hears
//   station   "0" | "1" | "2"  the visitor has turned the table by hand
//   phone     "station,phone"  they tapped a phone, and it comes to the front
//   filed     1                the cat sits on the charger and sulks
//   pip       see engine.js
//
// "apps/badge". The page sets
//   sides     "Internship|Junior Application Developer|Jun 2025 to May 2026", and the same for the other side on a line of its own.
//             As it is built, not later
//   turn      "side,by": 0 the internship, 1 the full-time job; "key" when its key was pressed, "scroll" when its words came by
// and hears
//   side      "0" | "1"  the visitor tapped it, so it turns over
//
// "apps/reader". The page sets
//   close     0 | 1: the card and the receiver stand close to the reader, in a narrow window
//   pay       1 each time the key is pressed
//   paid      "" for a reader nobody has used yet. It sets 1 itself, so a payment outlives the scene
// and hears
//   state     "ready" | "tapped" | "arrived" | "still" | "late" | "done": how far the payment is. "still": pressed again meanwhile
import { RoundedBoxGeometry } from '../three/RoundedBoxGeometry.js';
import { mergeGeometries } from '../three/BufferGeometryUtils.js';
import { makeCat } from './cat.js';
import { carShell, carLamps, wheelParts, lens, socket, join, AXLES, WHEEL, LAMP, OUT, PORT } from './car.js';
import { makeCable, plugParts, leaves, band } from './cable.js';

/* ================= the turntable ================= */
export default async function (stage, K) {
  const { THREE, C, mat, mesh, rrect, cyl, icon, decal, canvasTex, tex, screenMesh, sheen, studio, blob, spring, clamp, damp, lerp, FONT, PHONE } = K;
  const { scene, camera } = stage, TAU = Math.PI * 2, V = (x, y, z) => new THREE.Vector3(x, y, z);
  /* ================= small tools ================= */
  /** One of the project's own pictures, which Compose shows too, all but the icons. */
  const picture = (name) => tex(`../composeResources/potfolio.shared.generated.resources/drawable/${name}`);
  /** A screen shows this until its picture is there, and wakes up when it is. Nothing waits for them: the badge is built after the table. */
  const dull = canvasTex(8, 8, (g) => { g.fillStyle = '#DDE1E7'; g.fillRect(0, 0, 8, 8); });
  let queue = Promise.resolve(); // the graphics card gets each as it comes, one at a time, and not all of them in the table's first frame
  const shows = (material, name) => { picture(name).then((t) => { queue = queue.then(() => stage.rest()).then(() => { K.kit.renderer?.initTexture(t); material.map = t; if (material.emissiveMap) material.emissiveMap = t; }); }); };
  // Melts a group of plain parts into one mesh per surface kind, colours kept per vertex: detail without draw calls.
  const kinds = {
    plastic: new THREE.MeshPhysicalMaterial({ vertexColors: true, roughness: 0.38, clearcoat: 0.6, clearcoatRoughness: 0.2 }),
    gloss: new THREE.MeshPhysicalMaterial({ vertexColors: true, roughness: 0.16, clearcoat: 1, clearcoatRoughness: 0.06 }),
    metal: new THREE.MeshStandardMaterial({ vertexColors: true, metalness: 1, roughness: 0.28 }),
    soft: new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.74 }),
  };
  function bake(g) {
    g.updateMatrixWorld(true); const inv = g.matrixWorld.clone().invert(), m4 = new THREE.Matrix4(), sets = {}, gone = [];
    g.traverse((o) => {
      const m = o.material; if (!o.isMesh || o.isInstancedMesh || !m || m.map || m.isMeshBasicMaterial || m.transparent || o.userData.keep) return;
      const kind = m.metalness > 0.5 ? 'metal' : m.isMeshPhysicalMaterial ? (m.roughness < 0.25 ? 'gloss' : 'plastic') : 'soft';
      let geo = o.geometry.index ? o.geometry.toNonIndexed() : o.geometry.clone();
      for (const k of Object.keys(geo.attributes)) if (k !== 'position' && k !== 'normal') geo.deleteAttribute(k);
      geo.clearGroups(); geo.applyMatrix4(m4.multiplyMatrices(inv, o.matrixWorld));
      const n = geo.attributes.position.count, c = new Float32Array(n * 3); for (let i = 0; i < n; i++) { c[i * 3] = m.color.r; c[i * 3 + 1] = m.color.g; c[i * 3 + 2] = m.color.b; }
      geo.setAttribute('color', new THREE.BufferAttribute(c, 3)); geo.computeBoundingSphere(); geo.userData.big = o.castShadow && geo.boundingSphere.radius > 0.4; (sets[kind] ??= []).push(geo); gone.push(o);
    });
    gone.forEach((o) => o.removeFromParent());
    for (const k in sets) {
      // Parts big enough to matter come first; the shadow pass draws only those.
      const list = sets[k].sort((a, b) => b.userData.big - a.userData.big), cast = list.reduce((n, q) => n + (q.userData.big ? q.attributes.position.count : 0), 0), m = mesh(mergeGeometries(list), kinds[k], { cast: cast > 0 });
      m.onBeforeShadow = () => { m.geometry.drawRange.count = cast; }; m.onAfterShadow = () => { m.geometry.drawRange.count = Infinity; }; g.add(m);
    }
    return g;
  }
  // The kit's parts with fewer triangles: there are some four hundred of them here.
  const bar = (w, h, d, material, o = {}) => mesh(new THREE.BoxGeometry(w, h, d), material, o); // too thin for its edges to show
  const box = (w, h, d, r, material, o = {}) => mesh(new RoundedBoxGeometry(w, h, d, o.n ?? 2, Math.min(r, w / 2, h / 2, d / 2)), material, o);
  const plate = (w, h, t, r, material, o = {}) => { const b = Math.min(o.bevel ?? 0.02, t / 2.01), g = new THREE.ExtrudeGeometry(rrect(w - b * 2, h - b * 2, r - b), { depth: t - b * 2, bevelEnabled: true, bevelThickness: b, bevelSize: b, bevelSegments: o.n ?? 2, curveSegments: o.curve ?? 5 }); g.translate(0, 0, -(t - b * 2) / 2); return mesh(g, material, o); };
  const slab = (w, d, t, r, material, o = {}) => { const m = plate(w, d, t, r, material, o); m.geometry.rotateX(-Math.PI / 2); return m; };
  const ball = (r, material, o = {}) => mesh(new THREE.SphereGeometry(r, o.seg ?? 24, 14), material, o);
  const pill = (r, len, material, o = {}) => mesh(new THREE.CapsuleGeometry(r, len, 4, o.seg ?? 16), material, o);
  const puck = (r, h, e, material, o = {}) => { const p = [new THREE.Vector2(0, -h / 2)]; for (const s of [-1, 1]) for (let i = 0; i <= 3; i++) { const a = s < 0 ? -Math.PI / 2 + (i / 3) * Math.PI / 2 : (i / 3) * Math.PI / 2; p.push(new THREE.Vector2(r - e + Math.cos(a) * e, s * (h / 2 - e) + Math.sin(a) * e)); } p.push(new THREE.Vector2(0, h / 2)); return mesh(new THREE.LatheGeometry(p, o.seg ?? 36), material, o); };
  const tube = (pts, r, material, o = {}) => { const c = new THREE.CatmullRomCurve3(pts.map((p) => (Array.isArray(p) ? V(...p) : p)), false, 'catmullrom', 0.5), m = mesh(new THREE.TubeGeometry(c, o.seg ?? 40, r, o.sides ?? 9, false), material, o); m.userData.curve = c; return m; };
  const P = mat.plastic, group = (at, ry = 0) => { const g = new THREE.Group(); if (at) g.position.set(...at); g.rotation.y = ry; return g; };
  const lathe = (pts, material, o = {}) => mesh(new THREE.LatheGeometry(pts.map(([x, y]) => new THREE.Vector2(x, y)), o.seg ?? 40), material, o);
  const extrude = (shape, depth, bevel, material, o = {}) => { const g = new THREE.ExtrudeGeometry(shape, { depth, bevelEnabled: bevel > 0, bevelThickness: bevel, bevelSize: bevel, bevelOffset: -bevel, bevelSegments: o.n ?? 3, curveSegments: o.curve ?? 8 }); g.translate(0, 0, -depth / 2); return mesh(g, material, o); };
  // A round-shouldered drum: [radius, fillet] top and bottom.
  const drum = (r, y0, y1, e, material, o = {}) => { const p = [[0, y0]], n = o.n ?? 4; for (let i = 0; i <= n; i++) { const a = -Math.PI / 2 + (i / n) * Math.PI / 2; p.push([r - e + Math.cos(a) * e, y0 + e + Math.sin(a) * e]); } for (let i = 0; i <= n; i++) { const a = (i / n) * Math.PI / 2; p.push([r - e + Math.cos(a) * e, y1 - e + Math.sin(a) * e]); } p.push([0, y1]); return lathe(p, material, { seg: 76, ...o }); };
  const screw = (x, y, z, r = 0.05) => { const g = group([x, y, z]); g.add(cyl(r, r, 0.03, mat.metal('#C9CDD2'), { seg: 16 }), box(r * 1.5, 0.012, r * 0.32, 0.002, mat.rubber('#55585d'), { n: 1, at: [0, 0.015, 0], rot: [0, x * 3 + z, 0] })); return g; };

  /* ================= light ================= */
  const FLOOR = -1.34;
  studio(stage, { area: 11.5, floor: FLOOR, shade: '#0A1670', opacity: 0.55, key: 2.75, env: 0.5, blur: 8, from: [-3.6, 8, 5.4] });
  const under = blob(10.6, 10.6, 0.55, '#0A1670'); under.position.y = FLOOR + 0.004; scene.add(under);

  /* ================= the machine ================= */
  const R = 4.25, TIER = 0.52, PAD = 0.07, REST = -0.07; // REST: how far a station stops short of dead ahead
  const base = group(); scene.add(base);                     // stands still
  base.add(drum(3.72, FLOOR + 0.1, -0.86, 0.12, P('#202228'), { n: 3 }), cyl(3.5, 3.5, 0.2, mat.rubber('#0b0b0e'), { at: [0, -0.8, 0], seg: 64 }));
  for (let i = 0; i < 10; i++) { const a = (i / 10) * TAU + 0.3; base.add(cyl(0.26, 0.24, 0.14, mat.rubber('#0e0f12'), { at: [Math.sin(a) * 3.35, FLOOR + 0.07, Math.cos(a) * 3.35], seg: 24 })); }
  // The mark that shows where a station has to stop.
  const tick = new THREE.Shape(); tick.moveTo(-0.2, 0); tick.lineTo(0.2, 0); tick.lineTo(0, 0.27); tick.closePath();
  base.add(box(0.56, 0.16, 1.1, 0.07, P('#202228'), { n: 3, at: [0, -1.1, 3.86] }), extrude(tick, 0.1, 0.03, P(C.butter), { at: [0, -1.035, 4.26] }));
  base.children.forEach((o) => { o.castShadow = false; }); bake(base); await stage.rest();

  const table = group(); scene.add(table);                   // turns
  const body = group(); table.add(body);
  body.add(drum(R, -0.72, 0, 0.15, P(C.chalk)), drum(2.42, -0.02, TIER, 0.1, P(C.chalk), { n: 3, seg: 64 }));
  body.add(mesh(new THREE.TorusGeometry(2.2, 0.014, 4, 64), mat.rubber('#A9ACB0'), { at: [0, TIER, 0], rot: [Math.PI / 2, 0, 0], cast: false }));
  body.add(puck(0.62, 0.2, 0.07, P('#202228'), { at: [0, TIER + 0.08, 0] }), cyl(0.15, 0.15, 2.4, mat.metal('#D9DCE0'), { at: [0, 1.6, 0], seg: 32 }), cyl(0.24, 0.24, 0.16, P('#202228'), { at: [0, 2.6, 0], seg: 32 }));
  const RED = '#F94A20', COL = [C.persimmon, C.butter, C.pink], DEEP = ['#F9481F', '#FFB90F', '#FF9FBC']; // the pads face the light, so they start deeper
  const wedge = (r0, r1, half, q) => { // a slice of the ring with rounded corners, centred on +z once it lies down
    const s = new THREE.Shape(), g0 = q / r0, g1 = q / r1, p = (r, t) => [Math.sin(t) * r, -Math.cos(t) * r], mid = -Math.PI / 2;
    s.moveTo(...p(r1, -half + g1)); s.absarc(0, 0, r1, mid - half + g1, mid + half - g1, false);
    s.quadraticCurveTo(...p(r1, half), ...p(r1 - q, half)); s.lineTo(...p(r0 + q, half)); s.quadraticCurveTo(...p(r0, half), ...p(r0, half - g0));
    s.absarc(0, 0, r0, mid + half - g0, mid - half + g0, true); s.quadraticCurveTo(...p(r0, -half), ...p(r0 + q, -half)); s.lineTo(...p(r1 - q, -half)); s.quadraticCurveTo(...p(r1, -half), ...p(r1, -half + g1));
    return s;
  };
  const NAMES = String(stage.get('names', '||')).split('|');
  const stations = [0, 1, 2].map((i) => {
    const a = (i * TAU) / 3, st = group(null, a); table.add(st);
    const pad = extrude(wedge(2.53, 4.07, TAU / 6 - 0.022, 0.16), 0.08, 0.03, mat.matte(DEEP[i]), { curve: 12, n: 2, cast: false }); pad.rotation.x = -Math.PI / 2; pad.position.y = PAD - 0.07; pad.rotation.y = a; pad.rotation.order = 'YXZ'; body.add(pad);
    for (const t of [-0.93, 0.93]) { const s = screw(Math.sin(a + t) * 3.86, PAD, Math.cos(a + t) * 3.86); body.add(s); }
    // Its name runs round the rim.
    const T = canvasTex(1024, 108, (g, w, h) => { g.fillStyle = C.ink; g.font = `400 100px ${FONT.display}`; g.textAlign = 'center'; g.textBaseline = 'middle'; g.letterSpacing = '-2px'; g.fillText(NAMES[i], w / 2, h * 0.54); });
    const half = 0.5; const rim = mesh(new THREE.CylinderGeometry(R + 0.004, R + 0.004, 0.448, 48, 1, true, -half, half * 2), new THREE.MeshStandardMaterial({ map: T, transparent: true, roughness: 0.5, depthWrite: false, polygonOffset: true, polygonOffsetFactor: -2 }), { cast: false, at: [0, -0.36, 0] });
    rim.rotation.y = -REST; st.add(rim); st.userData.a = a; st.userData.rim = rim; return st;
  });
  // Grip ribs round the rim's lower edge make the turning easy to read.
  { const N = 110, ribs = new THREE.InstancedMesh(new THREE.CylinderGeometry(0.04, 0.04, 0.15, 5, 1, true), P('#202228'), N), d = new THREE.Object3D();
    for (let i = 0; i < N; i++) { const a = (i / N) * TAU; d.position.set(Math.sin(a) * 4.02, -0.77, Math.cos(a) * 4.02); d.rotation.y = a; d.updateMatrix(); ribs.setMatrixAt(i, d.matrix); }
    table.add(ribs); body.add(drum(4.0, -0.86, -0.7, 0.03, P('#33363d'), { n: 1 })); }
  // The sign on its post: one enamel tile per app.
  const sign = group([0, 3.36, 0]); table.add(sign);
  { const s = new THREE.Shape(), side = 2.05, ap = side / (2 * Math.sqrt(3)), q = 0.3, c = [0, 1, 2].map((i) => { const a = (i * TAU) / 3 + TAU / 6; return V(Math.sin(a) * ap * 2, -Math.cos(a) * ap * 2, 0); });
    c.forEach((p, i) => { const a = c[(i + 2) % 3], b = c[(i + 1) % 3], u = p.clone().add(a.clone().sub(p).setLength(q)), v = p.clone().add(b.clone().sub(p).setLength(q)); i ? s.lineTo(u.x, u.y) : s.moveTo(u.x, u.y); s.quadraticCurveTo(p.x, p.y, v.x, v.y); }); s.closePath();
    const prism = extrude(s, 1.34, 0.08, P(C.white)); prism.rotation.x = -Math.PI / 2; prism.position.y = 0; sign.add(prism);
    sign.add(puck(0.3, 0.12, 0.04, P('#202228'), { at: [0, 0.78, 0] }), ball(0.17, P(RED), { at: [0, 0.96, 0] }));
    const faces = ['app_ev_icon', 'app_ops_icon', canvasTex(192, 192, (g) => { g.fillStyle = C.white; g.fillRect(0, 0, 192, 192); g.fillStyle = C.ink; g.font = `400 96px ${FONT.display}`; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText('Z1', 96, 102); })];
    faces.forEach((face, i) => {
      const f = group(null, (i * TAU) / 3); sign.add(f);
      f.add(plate(1.42, 1.42, 0.1, 0.27, P(COL[i]), { at: [0, 0, ap + 0.07], bevel: 0.035 }));
      const map = face.isTexture ? face : dull, e = screenMesh(map, 1.24, 1.24, 0.19); e.material = new THREE.MeshPhysicalMaterial({ map, roughness: 0.2, clearcoat: 1, clearcoatRoughness: 0.05, emissive: '#ffffff', emissiveMap: map, emissiveIntensity: 0.22 }); if (map === dull) shows(e.material, face); e.position.z = ap + 0.128; f.add(e); stations[i].userData.tile = e;
    });
  }
  await stage.rest(); bake(body); await stage.rest(); bake(sign); await stage.rest();

  /* ================= phones that stand like game pieces ================= */
  const S = 1.2, CUT = 0.493 * S, STORE = { x: 67 / 405, w: 271 / 405, h: 463 / 720 }, SHOT = 463 / 271, // STORE: where the screen is in the EV app's store pictures
     pawns = [[], [], []];
  // ev screenshots are the top 77% of a screen: same scale as the rest, the missing part goes into the foot.
  const cropTop = (scr) => { const p = scr.geometry.attributes.position, uv = scr.geometry.attributes.uv, W = PHONE.sw * 1.02, H = W * SHOT, top = PHONE.sh / 2 + 0.012; for (let i = 0; i < p.count; i++) uv.setXY(i, STORE.x + (p.getX(i) / W + 0.5) * STORE.w, (1 - (top - p.getY(i)) / H) * STORE.h); };
  const shine = sheen().clone(); shine.envMapIntensity = 0.075;
  const blank = canvasTex(64, 128, (g) => { const q = g.createLinearGradient(0, 0, 64, 128); q.addColorStop(0, '#F1F2F4'); q.addColorStop(1, '#D3D7DD'); g.fillStyle = q; g.fillRect(0, 0, 64, 128); });
  // The kit's phone, part for part, in a quarter of the triangles.
  function phone(name, hole, color = C.ink) {
    const g = group(), { w, h, t, r, sw, sh } = PHONE, ink = P(color), z = t / 2, scr = screenMesh(name ? dull : blank, sw, sh); if (name) shows(scr.material, name);
    g.add(plate(w, h, t, r, ink, { bevel: 0.03 }), plate(w + 0.012, h + 0.012, t * 0.42, r + 0.004, P('#B4B9C0'), { bevel: 0.012, n: 1, cast: false }), plate(w - 0.035, h - 0.035, 0.01, r - 0.016, P('#0C0C0F'), { bevel: 0.003, n: 1, at: [0, 0, z], cast: false }));
    g.add(plate(0.42, 0.42, 0.05, 0.12, ink, { bevel: 0.014, n: 1, curve: 4, at: [-0.23, h / 2 - 0.27, -z - 0.012] })); for (const [x, y] of [[-0.32, 0.09], [-0.14, 0.09], [-0.32, -0.09]]) g.add(cyl(0.066, 0.066, 0.05, P('#2b2e35'), { at: [x, h / 2 - 0.27 + y, -z - 0.03], rot: [Math.PI / 2, 0, 0], seg: 14 }), cyl(0.036, 0.036, 0.056, P('#050507'), { at: [x, h / 2 - 0.27 + y, -z - 0.03], rot: [Math.PI / 2, 0, 0], seg: 10 }));
    for (const [y, l] of [[0.5, 0.2], [0.2, 0.34]]) g.add(box(0.02, l, 0.045, 0.008, P('#AEB3B9'), { n: 1, at: [w / 2 + 0.008, y, 0] }));
    scr.position.z = z + 0.0065; g.add(scr); const gl = mesh(scr.geometry, shine, { cast: false, receive: false, at: [0, 0, z + 0.008] }); g.add(gl);
    if (hole) g.add(cyl(0.026, 0.026, 0.004, P('#08080a'), { cast: false, at: [0, sh / 2 - 0.075, z + 0.008], rot: [Math.PI / 2, 0, 0], seg: 16 }));
    g.userData.screen = scr; g.userData.lit = [scr, gl]; return g;
  }
  function pawn({ screen, foot, crop = false, extra, size = S, color }) {
    const g = group(), lean = group(), ph = phone(screen, !crop, color), scr = ph.userData.screen, tilt = group(); g.add(lean); tilt.rotation.x = -0.1; ph.scale.setScalar(size);
    if (crop) { cropTop(scr); lean.add(box(1.44, 0.7, 0.66, 0.15, P(foot), { at: [0, -0.07, 0.02] })); ph.position.y = 0.26 - CUT + PHONE.h * S / 2; }
    else { // whole phones rest in a shallow shoe with a lip in front
      lean.add(box(1.4, 0.5, 0.72, 0.13, P(foot), { at: [0, -0.15, 0] }), box(0.96, 0.16, 0.14, 0.05, P(foot), { at: [0, 0.13, 0.25] }), box(0.7, 0.95, 0.12, 0.06, P(foot), { at: [0, 0.4, -0.22], rot: [-0.1, 0, 0] })); ph.position.y = 0.1 + PHONE.h * size / 2;
    }
    if (extra) ph.add(extra);
    tilt.add(ph); lean.add(tilt); bake(lean);
    const hit = new THREE.Mesh(new THREE.BoxGeometry(1.3, crop ? 2.3 : 2.6, 0.6), new THREE.MeshBasicMaterial()); hit.visible = false; hit.position.set(0, crop ? 1.05 : 1.3, -0.12); g.add(hit);
    g.userData = { hit, lean, lit: ph.userData.lit, drop: spring(0, 260, 15), sway: spring(0, 90, 7) }; return g;
  }
  const slot = (x, z, y, ry) => ({ x, y, z, ry });
  const onTier = (deg, r = 1.66, turnTo = 0.72) => { const a = (deg * Math.PI) / 180; return slot(Math.sin(a) * r, Math.cos(a) * r, TIER, a * turnTo); };
  const SLOTS = [
    [slot(-1.28, 3.02, PAD, 0.12), onTier(-43), onTier(0), onTier(43)],
    [slot(-1.2, 3.02, PAD, 0.12), onTier(-32), onTier(9)],
    [slot(-1.5, 2.96, PAD, 0.12)],
  ];
  // Each slot is a dark recess the feet drop into.
  const props = stations.map((s) => { const g = group(); s.add(g); return g; });
  SLOTS.forEach((row, s) => { const g = props[s]; row.forEach((q) => { const h = slab(1.56, 0.8, 0.012, 0.2, mat.rubber('#17181C'), { at: [q.x, q.y + 0.004, q.z + 0.02], bevel: 0.004, n: 1, curve: 4, cast: false }); h.rotation.y = q.ry; g.add(h); }); });

  const SEAT = [1.5, 1.16, 0.2]; // the last seat at Z1: a phone's foot with nobody's phone in it
  const film = group([0, 0.12, PHONE.t / 2 + 0.03]); // Z1: the screen is blank and says so
  { const strap = box(1.075, 0.3, 0.2, 0.03, P(C.butter), { at: [0, 0, -0.085] }), t = decal('In development', { width: 0.98, pad: 0.05 }); t.position.z = 0.0165; film.add(strap, t); film.rotation.z = 0.1; }
  const SETS = [
    { screens: ['ev_screen_1', 'ev_screen_2', 'ev_screen_3', 'ev_screen_4'], order: [1, 2, 0, 3], foot: C.butter, crop: true },
    { screens: ['ops_screen_1', 'ops_screen_2', 'ops_screen_3'], order: [1, 2, 0], foot: RED, size: 1.12, color: '#ECEBE6' },
    { screens: [null], order: [0], foot: C.white, extra: film, size: 1.14, color: '#ECEBE6' },
  ];
  for (const [s, set] of SETS.entries()) for (const [n, screen] of set.screens.entries()) {
    const p = pawn({ screen, foot: set.foot, crop: set.crop, extra: set.extra, size: set.size, color: set.color }), q = SLOTS[s][set.order[n]];
    p.position.set(q.x, q.y, q.z); p.rotation.y = q.ry; p.userData.slot = set.order[n]; p.userData.s = s; p.userData.n = n; stations[s].add(p); pawns[s].push(p); await stage.rest();
  }

  /* ================= station 1: a toy car on a toy charger ================= */
  const ROLL = 0.55, FALL = 1.4; // how far the plug in its side hangs to the front, and how steeply
  async function car() { // the shell with the plug in its side, and the wheels, which stay on the ground when it jumps
    const { paint, glass, shade } = await carShell(() => stage.rest()), low = await shade(), cast = low.index.count, body = group(), rims = group(), [x, y, z] = PORT, plug = plugParts(ROLL, FALL).map((o) => o.translate(x, y, z + 0.047)); await stage.rest();
    const shell = mesh(join([low, paint, ...carLamps(), ...socket(0.08, 0.026, 0.045).map((o) => o.translate(x, y, z)), ...plug]), kinds.soft); shell.geometry.setDrawRange(cast, Infinity); shell.onBeforeShadow = () => shell.geometry.setDrawRange(0, cast); shell.onAfterShadow = () => shell.geometry.setDrawRange(cast, Infinity); body.add(shell, mesh(glass, kinds.gloss, { cast: false }));
    const skin = { tyre: mat.rubber('#1D1E23'), rim: P(C.white), hub: P(RED) }, parts = wheelParts(); for (const x of AXLES) for (const s of [1, -1]) { const w = group([x, WHEEL[0], s * WHEEL[1]], s < 0 ? Math.PI : 0); for (const [g, k] of parts) w.add(mesh(g, skin[k])); rims.add(w); }
    return { body, rims };
  }
  const BOLT = 'M13 2L4 14h6l-1 8 9-12h-6z';
  function charger({ face = '#17181C', shell = C.white, ring = null } = {}) { // stands on y 0, faces +z, about 2 tall
    const g = group();
    g.add(plate(0.94, 1.36, 0.46, 0.26, P(shell), { at: [0, 1.24, 0], bevel: 0.07, n: 3, curve: 7 }), plate(0.76, 1.18, 0.05, 0.19, P(face, { roughness: 0.18 }), { at: [0, 1.24, 0.235], bevel: 0.015, curve: 7 }));
    g.add(mesh(new THREE.TorusGeometry(0.24, 0.05, 10, 36), ring ?? P('#4B4F57'), { at: [0, 1.46, 0.262], cast: false }));
    const b = icon(BOLT, { size: 0.26, depth: 0.05, bevel: 0.02, material: P(C.butter) }); b.position.set(0, 1.46, 0.245); g.add(b);
    const [rim, hole] = socket(0.084, 0.05, 0.06); g.add(mesh(rim, mat.rubber('#2A2D34'), { at: [0, 0.94, 0.257] }), mesh(hole, mat.rubber('#050506'), { at: [0, 0.94, 0.257], cast: false }));
    for (const y of [1.62, 1.54, 1.46, 0.9, 0.82]) for (const x of [0.473, -0.473]) g.add(bar(0.012, 0.035, 0.24, mat.rubber('#9EA2A7'), { at: [x, y, 0] }));
    return g;
  }
  const lamp = mat.glow(C.butter, 1);
  const ride = group(), wheels = group([0.86, PAD, 2.98], -0.4), charge = group([2.36, PAD, 1.98], 0.42); let cable;
  {
    const ch = charger({ ring: lamp }); charge.add(ch, puck(0.42, 0.12, 0.04, P('#202228'), { at: [0, 0.06, 0] }), box(0.3, 0.6, 0.2, 0.05, P('#202228'), { at: [0, 0.34, -0.02] })); props[0].add(charge);
    await stage.rest(); const { body: shell, rims } = await car(); wheels.add(rims); wheels.scale.setScalar(1.06); props[0].add(wheels);
    ride.position.copy(wheels.position); ride.rotation.copy(wheels.rotation); ride.scale.copy(wheels.scale); await stage.rest(); ride.add(shell); stations[0].add(ride); await stage.rest();
  }

  /* ================= station 2: site kit ================= */
  function hat(color) {
    const g = group(), m = P(color), R0 = 0.68, H = 0.6, shell = [];
    for (let i = 0; i <= 15; i++) { const a = (i / 15) * Math.PI / 2; shell.push([Math.cos(a) * R0, Math.sin(a) ** 0.92 * H]); } shell[15][0] = 0;
    const dome = lathe([[R0 - 0.05, 0], ...shell], m, { seg: 48 }); dome.scale.z = 1.16; g.add(dome);
    const brim = new THREE.Shape(); brim.moveTo(-0.76, 0); brim.bezierCurveTo(-0.78, -0.62, -0.42, -0.86, 0, -0.86); brim.bezierCurveTo(0.42, -0.86, 0.78, -0.62, 0.76, 0); brim.bezierCurveTo(0.8, 0.6, 0.5, 1.16, 0, 1.17); brim.bezierCurveTo(-0.5, 1.16, -0.8, 0.6, -0.76, 0);
    const br = extrude(brim, 0.03, 0.035, m, { curve: 18 }); br.rotation.x = Math.PI / 2; br.position.y = 0.03; g.add(br);
    for (const [x, r, k] of [[0, 0.075, 1.02], [0.2, 0.05, 0.985], [-0.2, 0.05, 0.985]]) { const pts = []; for (let i = 0; i <= 16; i++) { const a = -0.12 + (i / 16) * (Math.PI + 0.24), sx = Math.sqrt(Math.max(0, 1 - (x / R0) ** 2)); pts.push([x, Math.max(0.03, Math.abs(Math.sin(a)) ** 0.92 * H * k * sx), Math.cos(a) * R0 * 1.16 * k * sx]); } g.add(tube(pts, r, m, { seg: 26 })); }
    return g;
  }
  function clipboard() {
    const g = group(), w = 1.3, h = 1.72; g.add(plate(w, h, 0.08, 0.13, P(C.pink), { bevel: 0.025 }));
    const paper = canvasTex(384, 512, (c, W, H) => { c.fillStyle = '#FDFDFB'; c.fillRect(0, 0, W, H); c.fillStyle = C.ink; c.beginPath(); c.roundRect(40, 74, 200, 26, 13); c.fill();
      for (let i = 0; i < 5; i++) { const y = 142 + i * 70, on = i < 3; c.fillStyle = on ? C.persimmon : '#D9DBDD'; c.beginPath(); c.roundRect(40, y, 40, 40, 10); c.fill(); if (on) { c.strokeStyle = '#fff'; c.lineWidth = 7; c.lineCap = c.lineJoin = 'round'; c.beginPath(); c.moveTo(50, y + 21); c.lineTo(58, y + 29); c.lineTo(71, y + 12); c.stroke(); } c.fillStyle = '#C6C9CC'; c.beginPath(); c.roundRect(100, y + 11, [220, 176, 236, 150, 200][i], 18, 9); c.fill(); } });
    const p = screenMesh(paper, w - 0.18, h - 0.26, 0.05); p.material = new THREE.MeshStandardMaterial({ map: paper, roughness: 0.8 }); p.receiveShadow = true; p.position.set(0, -0.06, 0.047); g.add(p);
    g.add(plate(0.56, 0.18, 0.1, 0.05, mat.metal('#D5D8DC'), { at: [0, h / 2 - 0.07, 0.07], bevel: 0.03 }), cyl(0.045, 0.045, 0.62, mat.metal('#B9BDC2'), { at: [0, h / 2 - 0.15, 0.12], rot: [0, 0, Math.PI / 2], seg: 20 }), plate(0.26, 0.2, 0.06, 0.09, mat.metal('#D5D8DC'), { at: [0, h / 2 + 0.05, 0.05], bevel: 0.02 }));
    return g;
  }
  function pin(color) {
    const g = group(), pts = [[0, 0]], r = 0.27, cy = 0.62; for (let i = 0; i <= 14; i++) { const a = -0.62 + (i / 14) * (Math.PI / 2 + 0.62); pts.push([Math.cos(a) * r, cy + Math.sin(a) * r]); } pts[1][0] *= 1.0; pts.splice(1, 0, [0.03, 0.015], [0.12, 0.25]); pts.at(-1)[0] = 0;
    const m = lathe(pts, P(color), { seg: 30 }); m.scale.z = 0.78; g.add(m, puck(0.125, 0.46, 0.03, P(C.white), { at: [0, cy + 0.01, 0], rot: [Math.PI / 2, 0, 0], seg: 32 })); return bake(g);
  }
  const cones = [], loose = []; // things that rock when the table starts or stops
  const rock = (o, k = 1) => { loose.push({ o, k, z: o.rotation.z, s: spring(0, 120, 6.5) }); return o; };
  {
    const h = hat(RED); h.position.set(1.05, PAD - 0.01, 3.05); h.rotation.y = 0.5; h.scale.setScalar(1.12); props[1].add(h); await stage.rest();
    const c = clipboard(); c.position.set(1.36, TIER + 0.8, 1.2); c.rotation.set(-0.26, 0.6, 0, 'YXZ'); props[1].add(c);
    const roads = canvasTex(256, 256, (g) => { g.fillStyle = '#E9EDF0'; g.fillRect(0, 0, 256, 256); g.fillStyle = '#BFE0FF'; g.beginPath(); g.moveTo(256, 0); g.lineTo(256, 118); g.quadraticCurveTo(190, 90, 168, 0); g.fill(); g.strokeStyle = '#fff'; g.lineCap = 'round'; g.lineWidth = 20; for (const p of [[-10, 70, 270, 170], [80, -10, 40, 270], [180, -10, 150, 270], [-10, 200, 270, 230]]) { g.beginPath(); g.moveTo(p[0], p[1]); g.lineTo(p[2], p[3]); g.stroke(); } g.strokeStyle = C.butter; g.lineWidth = 11; g.beginPath(); g.moveTo(-10, 70); g.lineTo(270, 170); g.stroke(); });
    const map = group([2.62, PAD, 1.82], 0.72); map.add(slab(1.28, 1.28, 0.1, 0.12, P(C.white), { at: [0, 0.05, 0] })); const top = screenMesh(roads, 1.16, 1.16, 0.08); top.material = new THREE.MeshStandardMaterial({ map: roads, roughness: 0.55 }); top.receiveShadow = true; top.rotation.x = -Math.PI / 2; top.position.y = 0.106; map.add(top); props[1].add(map);
    const p1 = rock(pin(RED)), p2 = rock(pin(C.cobalt), 1.3); p1.position.set(-0.14, 0.1, 0.18); p1.scale.setScalar(1.1); p2.position.set(0.3, 0.1, -0.28); p2.scale.setScalar(0.84); stations[1].updateMatrixWorld(true); map.updateMatrixWorld(true); for (const p of [p1, p2]) { map.add(p); stations[1].attach(p); } await stage.rest();
  }

  /* ================= station 3: still in its box ================= */
  function cone() {
    const g = group(); g.add(slab(0.82, 0.82, 0.09, 0.16, P(RED), { at: [0, 0.045, 0], bevel: 0.03 }));
    const r = (y) => 0.3 - y * 0.235, seg = (y0, y1, c, o = 0) => lathe([[r(y0) + o, y0], [r(y1) + o, y1]], P(c), { seg: 32 });
    g.add(lathe([[0.36, 0.08], [0.325, 0.12], [r(0.14), 0.16], [r(1.02), 1.02], [r(1.02) - 0.02, 1.05], [0, 1.05]], P(RED), { seg: 32 }), seg(0.34, 0.54, C.white, 0.006), seg(0.7, 0.86, C.white, 0.006)); return bake(g);
  }
  {
    const crate = group([-0.16, TIER, 1.36], 0.12); props[2].add(crate); const card = mat.matte('#E9C08A'), inner = mat.matte('#D7A96E'), w = 1.7, d = 1.12, h = 0.98, t = 0.05;
    crate.add(box(w, h, t, 0.02, card, { n: 1, at: [0, h / 2, d / 2] }), box(w, h, t, 0.02, card, { n: 1, at: [0, h / 2, -d / 2] }), box(t, h, d, 0.02, card, { n: 1, at: [w / 2, h / 2, 0] }), box(t, h, d, 0.02, card, { n: 1, at: [-w / 2, h / 2, 0] }), box(w, t, d, 0.02, inner, { at: [0, 0.03, 0], n: 1 }));
    const flap = (W, L, x, z, rx, rz) => { const f = group([x, h - 0.01, z]); const b = box(W, L, t, 0.02, card, { n: 1, at: [0, L / 2, 0] }); f.add(b); f.rotation.set(rx, 0, rz); return f; };
    crate.add(flap(w - 0.02, 0.5, 0, d / 2, 2.15, 0), flap(w - 0.02, 0.5, 0, -d / 2, -0.5, 0));
    for (const s of [1, -1]) { const f = group([s * w / 2, h - 0.01, 0]); f.add(box(t, 0.52, d - 0.06, 0.02, card, { n: 1, at: [0, 0.26, 0] })); f.rotation.z = -s * 1.05; crate.add(f); }
    const c = charger({ shell: C.white }); c.scale.setScalar(1.18); c.position.set(0.05, 0.04, -0.04); c.rotation.set(-0.05, 0.1, -0.05); crate.add(c);
    for (const y of [1.0, 1.6]) c.add(plate(0.99, 0.1, 0.54, 0.03, P(C.butter), { at: [0, y - 0.02, 0.0], bevel: 0.01 }), box(0.16, 0.14, 0.05, 0.02, P('#202228'), { at: [0.24, y - 0.02, 0.285] }));
    for (const x of [-0.62, 0.7]) crate.add(box(0.26, 0.4, 0.8, 0.07, mat.matte('#FFFFFF'), { at: [x, 0.92, 0] }));
    const up = icon(['M6 20V9H2l7-7 7 7h-4v11z', 'M23 20V9h-4l7-7 7 7h-4v11z', 'M2 23h31v3H2z'], { size: 0.42, depth: 0.05, bevel: 0, material: mat.matte('#5b3a16') }); up.position.set(0.5, 0.4, d / 2 + 0.03); crate.add(up); await stage.rest();
    for (const [x, z, ry, k] of [[0.95, 3.2, 0.4, 1.08], [2.42, 2.35, 0.9, 1]]) { // a cone rocks on the edge of its foot, so it never sinks into the pad
      const o = group([x, PAD, z], ry), c = cone(), h = new THREE.Mesh(new THREE.CylinderGeometry(0.2, 0.46, 1.1, 10), new THREE.MeshBasicMaterial()); h.visible = false; h.position.y = 0.55; o.add(c, h); o.scale.setScalar(k); stations[2].add(o); cones.push({ o: c, h, x: spring(0, 90, 2.7), z: spring(0, 90, 2.7) });
    }
    const seat = group([SEAT[0], TIER, SEAT[1]], SEAT[2]); seat.add(box(0.98, 0.34, 0.74, 0.12, P(C.white), { n: 3, at: [0, 0.13, 0] }), box(0.9, 0.78, 0.13, 0.06, P(C.white), { at: [0, 0.46, -0.3], rot: [-0.14, 0, 0] })); props[2].add(seat);
    const tape = group([-0.16, PAD + 0.15, 3.3]); tape.scale.setScalar(0.82); tape.add(lathe([[0.26, -0.16], [0.46, -0.16], [0.47, -0.14], [0.47, 0.14], [0.46, 0.16], [0.26, 0.16], [0.26, -0.16]], P(C.butter)), lathe([[0.25, -0.165], [0.27, -0.165], [0.27, 0.165], [0.25, 0.165], [0.25, -0.165]], mat.matte('#A87B45'))); props[2].add(tape);
  }

  /* ================= the charging cable, with charge running down it ================= */
  {
    stage.scene.updateMatrixWorld(true);
    const to = (p) => stations[0].worldToLocal(p), Y = PAD + 0.068, A = [0, 0.94, 0.319], plug = plugParts(), stand = new THREE.Matrix4().multiplyMatrices(stations[0].matrixWorld.clone().invert(), charge.matrixWorld).multiply(new THREE.Matrix4().makeTranslation(...A));
    // It goes around the front wheel, 0.02 away from it.
    cable = makeCable(leaves(charge, A, to), [V(2.69, Y + 0.53, 2.73), V(2.7, Y + 0.35, 2.86), V(2.65, Y + 0.19, 3), V(2.55, Y + 0.08, 3.12), V(2.4, Y + 0.02, 3.27), V(2.23, Y, 3.41), V(2.05, Y, 3.55), V(1.87, Y, 3.68), V(1.65, Y, 3.78), V(1.54, Y, 3.83), V(1.42, Y, 3.88), V(1.31, Y + 0.03, 3.89), V(1.24, Y + 0.06, 3.9), V(1.18, Y + 0.1, 3.91), V(1.13, Y + 0.16, 3.91), V(1.09, Y + 0.22, 3.9)], leaves(wheels, [PORT[0], PORT[1], PORT[2] + 0.047], to, ROLL, FALL), { with: plug.map((o) => o.applyMatrix4(stand)) });
    const line = mesh(cable.geometry, kinds.soft); line.frustumCulled = false; stations[0].add(line);
  }
  for (const p of props) { await stage.rest(); bake(p); } await stage.rest();
  const BEADS = 5, beads = new THREE.InstancedMesh(band(), mat.glow(C.butter), BEADS), dot = new THREE.Object3D(); beads.frustumCulled = false; stations[0].add(beads);

  // Soft contact shadows, all in one draw.
  { const one = blob(1, 1, 0.42, '#1A0E22'), list = []; SLOTS.forEach((row, s) => row.forEach((q) => list.push([s, q.x, q.y, q.z, 2.0, 1.25, q.ry])));
    list.push([0, 0.86, PAD, 2.98, 2.9, 1.5, -0.4], [0, 2.36, PAD, 1.98, 1.25, 1.25, 0], [1, 1.05, PAD, 3.1, 2.1, 2.3, 0.5], [1, 1.36, TIER, 1.3, 1.5, 0.7, 0.6], [1, 2.62, PAD, 1.82, 1.8, 1.8, 0.72], [2, -0.16, TIER, 1.36, 2.4, 1.8, 0.12], [2, SEAT[0], TIER, SEAT[1], 1.7, 1.25, SEAT[2]], [2, 0.95, PAD, 3.2, 1.35, 1.35, 0.4], [2, 2.42, PAD, 2.35, 1.25, 1.25, 0.9], [2, -0.16, PAD, 3.3, 1.15, 1.15, 0]);
    const all = new THREE.InstancedMesh(one.geometry, one.material, list.length), d = new THREE.Object3D(), up = new THREE.Vector3(0, 1, 0); all.renderOrder = 1; d.rotation.order = 'YXZ';
    list.forEach(([s, x, y, z, w, h, ry], i) => { const a = stations[s].userData.a; d.position.set(x, y + 0.013, z).applyAxisAngle(up, a); d.rotation.set(-Math.PI / 2, a + ry, 0); d.scale.set(w, h, 1); d.updateMatrix(); all.setMatrixAt(i, d.matrix); }); table.add(all); }

  /* ================= the cat from the app's own charging screen ================= */
  await stage.rest(); const smooth = K.smooth, cat = await makeCat(kinds, () => stage.rest()); stations[0].add(cat.g, cat.shade); cat.g.scale.setScalar(1.28); await stage.rest();

  /* ---------- the car's horn ---------- */
  const lamps = new THREE.InstancedMesh(lens(), new THREE.MeshPhysicalMaterial({ vertexColors: true, roughness: 0.15, clearcoat: 1, emissive: '#FFC21A', emissiveIntensity: 0 }), 2), waves = new THREE.InstancedMesh(new THREE.TorusGeometry(1, 0.085, 8, 22, 1.3).rotateZ(-0.65), new THREE.MeshBasicMaterial({ color: C.white, toneMapped: false }), 3);
  { const o = new THREE.Object3D(); [1, -1].forEach((s, i) => { o.position.set(LAMP[0], LAMP[1], LAMP[2] * s); o.rotation.y = -OUT * s; o.updateMatrix(); lamps.setMatrixAt(i, o.matrix); }); waves.frustumCulled = false; waves.visible = false; waves.position.set(1.02, 0.62, 0.1); ride.add(lamps, waves); }
  const cone1 = new THREE.CylinderGeometry(0.09, 0.36, 1.05, 20, 1, true).rotateZ(Math.PI * 1.5).translate(1.64, LAMP[1], LAMP[2]), beam = new THREE.Mesh(mergeGeometries([cone1, cone1.clone().translate(0, 0, -2 * LAMP[2])]), new THREE.MeshBasicMaterial({ color: '#FFE36B', transparent: true, opacity: 0, depthWrite: false, side: THREE.DoubleSide, toneMapped: false })); beam.visible = false; ride.add(beam);
  const bump = spring(0, 330, 11), dive = spring(0, 300, 10), dash = new THREE.Object3D(); let flash = 0, blare = 0;
  const beep = async (len) => { bump.v += 1.5; dive.v -= 1.3; flash = 1; blare = 1; waves.visible = true;
    await stage.tween(len, (t) => { for (let i = 0; i < 3; i++) { const k = clamp(t * 2.1 - i * 0.3), out = clamp((t - 0.72) / 0.28), r = (0.24 + i * 0.17) * (0.55 + 0.45 * K.ease.back(k)) * (1 + out * 0.12); dash.scale.setScalar(k > 0 && out < 1 ? r : 0.0001); dash.updateMatrix(); waves.setMatrixAt(i, dash.matrix); } waves.instanceMatrix.needsUpdate = true; }, (t) => t);
    waves.visible = false; };

  /* ---------- its moods ---------- */
  const inStation = (o, x, y, z) => stations[0].worldToLocal(o.localToWorld(V(x, y, z))); stage.scene.updateMatrixWorld(true);
  const HOOD = inStation(ride, 0.7, 0.672, 0.02), POST = V(2.36, PAD + 1.925, 1.98), FOOT = V(2.62, PAD, 2.92), NOSE = V(2.2, PAD, 3.46), HOME = 0.12, LOAF = -0.62; let mood = 'home', take = 0, filed = !!stage.get('filed'), onCar = true, ground = HOOD.y;
  cat.g.position.copy(HOOD); cat.g.rotation.y = HOME;
  const turnBy = (a, b) => Math.atan2(Math.sin(b - a), Math.cos(b - a));
  const go = (my, sec, f, e) => stage.tween(sec, (t) => { if (my === take) f(t); }, e);
  const leap = async (my, to, high, sec, face, flips = 0) => { // crouch, fly, land
    const g = cat.g, from = g.position.clone(), a = g.rotation.y, da = turnBy(a, face); onCar = false;
    cat.sq.to = 0.72; await stage.wait(0.13); if (my !== take) return; cat.sq.to = 1; cat.sq.v = 4;
    await go(my, sec, (t) => { g.position.lerpVectors(from, to, t); g.position.y = lerp(from.y, to.y, t) + 4 * high * t * (1 - t); g.rotation.y = a + da * smooth(t); const m = Math.sin(Math.PI * t); cat.air = m; cat.sit = 1 - clamp(m * 1.6); cat.spin = -Math.PI * 2 * flips * smooth(clamp(t * 1.1 - 0.05)); ground = t < 0.5 ? from.y : to.y; }, (t) => t);
    if (my !== take) return; cat.air = cat.spin = 0; cat.sit = 1; g.position.copy(to); ground = to.y; cat.sq.v = -6.5; };
  const face = async (my, a, sec) => { const g = cat.g, from = g.rotation.y, d = turnBy(from, a); await go(my, sec, (t) => { g.rotation.y = from + d * t; cat.step = t * Math.PI * 2 + 0.01; cat.sit = 1 - Math.sin(Math.PI * t) * 0.55; }); if (my === take) { cat.step = 0; cat.sit = 1; } };
  const stroll = async (my, to) => { const g = cat.g, from = g.position.clone(), n = from.distanceTo(to), a = Math.atan2(to.x - from.x, to.z - from.z); await face(my, a, 0.45); if (my !== take) return; await go(my, n / 0.62, (t) => { g.position.lerpVectors(from, to, t); cat.sit = 1 - clamp(Math.min(t, 1 - t) * 7); cat.step = (n * t) / 0.055 + 0.01; }, (t) => t); if (my === take) { cat.step = 0; cat.sit = 1; } };
  const scare = async () => {
    if (mood === 'fly') return; const my = ++take, low = cat.lie; cat.peek = false; idle = cat.yawn = cat.peep = 0; if (low) stage.tween(0.12, (t) => { cat.lie = low * (1 - t); });
    cat.fright.to = 1; cat.fright.x = Math.max(cat.fright.x, 0.7); cat.slow = 0; cat.step = cat.air = cat.spin = 0; mood = mood === 'post' ? 'post' : 'fly';
    if (mood === 'post') { // already up there: it only jumps out of its skin
      const y = POST.y; cat.g.position.copy(POST); await go(my, 0.42, (t) => { cat.g.position.y = y + 4 * 0.34 * t * (1 - t); }, (t) => t); if (my !== take) return; cat.sq.v = -5;
    } else await leap(my, POST, 1.35, 0.78, 0.2, 1);
    if (my !== take) return; mood = 'post'; await stage.wait(0.75); if (my !== take) return; // the pause
    cat.fright.to = 0; cat.huff = cat.sulk.to = 1; await stage.wait(0.5); if (my !== take) return;
    await face(my, Math.PI + 0.3, 0.7); if (my !== take) return;
    if (!filed && at === 0) { filed = true; stage.keep('filed', 1); stage.emit('filed', 1); }
    if (stage.reduced) return; // no comings and goings: the next honk brings it home
    await stage.wait(3.4); if (my !== take) return; cat.peek = true; await stage.wait(1.9); if (my !== take) return; cat.peek = false; await stage.wait(2.2); if (my !== take) return; // one look over the shoulder
    await face(my, 0.5, 0.6); if (my !== take) return; mood = 'back'; await leap(my, FOOT, 0.42, 0.5, 0.2); if (my !== take) return; await stage.wait(0.45); if (my !== take) return;
    cat.huff = 0; cat.sulk.to = 0.25; await stroll(my, NOSE); if (my !== take) return; await face(my, -1.8, 0.35); if (my !== take) return; await stage.wait(0.3); if (my !== take) return;
    await leap(my, HOOD, 0.42, 0.46, HOME); if (my !== take) return; bump.v -= 0.9; onCar = true; cat.sulk.to = 0; mood = 'home'; await stage.wait(0.8); if (my === take) cat.slow = 0.7; };
  // A car that charges for a while is nothing to worry about: it yawns, lies down on the warm bonnet and sleeps until somebody pets it.
  let idle = 0; const NAP = 10, dozes = () => mood === 'nap' && cat.lie > 0.98;
  const nap = async () => {
    const my = ++take, g = cat.g; mood = 'nap'; await go(my, 1.5, (t) => { cat.yawn = clamp(Math.sin(Math.PI * t) * 1.5); }, (t) => t); if (my !== take) return; cat.yawn = 0; await stage.wait(0.35); if (my !== take) return;
    const a = g.rotation.y, d = turnBy(a, LOAF); await go(my, 1.1, (t) => { cat.lie = smooth(t); g.rotation.y = a + d * smooth(t); }, (t) => t); if (my === take) cat.sq.v = -1.2; };
  const wake = async () => { const my = ++take, g = cat.g, a = g.rotation.y, d = turnBy(a, HOME), low = cat.lie; idle = cat.yawn = cat.peep = 0; mood = 'home'; await go(my, 0.55, (t) => { cat.lie = low * (1 - smooth(t)); g.rotation.y = a + d * smooth(t); }, (t) => t); if (my === take) { cat.sq.v = 2.5; cat.slow = 0.35; } };
  const zGeo = new THREE.ExtrudeGeometry(new THREE.Shape([[0, 1], [1, 1], [1, 0.74], [0.42, 0.25], [1, 0.25], [1, 0], [0, 0], [0, 0.26], [0.58, 0.75], [0, 0.75]].map(([x, y]) => new THREE.Vector2(x - 0.5, y - 0.5))), { depth: 0.16, bevelEnabled: true, bevelThickness: 0.05, bevelSize: 0.05, bevelSegments: 2 });
  const zs = new THREE.InstancedMesh(zGeo, mat.plastic('#263D63'), 3), zed = new THREE.Object3D(); zs.frustumCulled = false; zs.visible = false; stations[0].add(zs);
  const snore = (time) => { zs.visible = dozes() && !cat.peep; if (!zs.visible) return; for (let i = 0; i < 3; i++) { const t = ((time - i * 0.8) / 4) % 1, up = t < 0 ? t + 1 : t; zed.position.copy(cat.g.position); zed.position.x += -0.12 + i * 0.12 + Math.sin(time * 1.6 + i) * 0.015; zed.position.y += 0.6 + i * 0.15 + up * 0.14; zed.position.z += 0.25; zed.rotation.set(0, -table.rotation.y, Math.sin(time * 1.3 + i) * 0.14); zed.scale.setScalar(Math.max(0.0001, Math.sin(Math.PI * up) ** 0.6 * (0.08 + i * 0.028))); zed.updateMatrix(); zs.setMatrixAt(i, zed.matrix); } zs.instanceMatrix.needsUpdate = true; };
  const pet = () => { if (mood === 'nap') { wake(); return; } idle = 0; if (mood === 'home') { cat.sq.v = -4; cat.slow = 1.1; cat.flick.v += 9; } else { cat.sq.v = -2; cat.flick.v += 12; } };
  const honk = async () => { if (blare > 0.9) return; if (stage.reduced && mood === 'post') { take++; mood = 'home'; cat.huff = cat.sulk.to = cat.fright.to = 0; cat.g.position.copy(HOOD); cat.g.rotation.y = HOME; ground = HOOD.y; onCar = true; return; } stage.wait(0.09).then(scare); await beep(0.3); await stage.wait(0.05); await beep(0.62); blare = 0; };

  /* ================= the last seat ================= */
  const pip = K.buddy({ r: 0.31 }); { const g = group([SEAT[0], TIER + 0.3, SEAT[1]], SEAT[2]); pip.position.set(0, 0, 0.09); pip.rotation.y = -SEAT[2] - 0.1; g.add(pip); stations[2].add(g); } stage.hide(pip); pip.sleep(true); pip.children.forEach((o) => { if (o.isMesh) o.castShadow = o.receiveShadow = false; }); // his feet need no shadow of their own
  let settle = 0; // he wakes up when the table has brought him round

  /* ================= turning ================= */
  let at = clamp(Math.round(+stage.get('station', 0)), 0, 2), parked = !stage.reduced && !stage.get('spun'); // parked: waits a third of a turn back until it is on screen
  const yaw = spring(REST - at * (TAU / 3), 34, 8.2); if (parked) yaw.x -= 2.4; let held = false, fling = 0;
  const nearest = (v) => Math.round((REST - v) / (TAU / 3));
  const mod3 = (n) => ((n % 3) + 3) % 3, show = (i) => { at = i; stage.emit('station', i); };
  const turn = (i) => { const n = nearest(yaw.to), d = ((i - mod3(n)) + 4) % 3 - 1; yaw.to = REST - (n + d) * (TAU / 3); };
  let ppu = 100; // px per unit at the rim
  let from = 0;
  const letGo = () => { // always on to a station, however the hand was lost
    held = false; let n = nearest(yaw.x + clamp(fling, -4, 4) * 0.28); const moved = yaw.x - from, n0 = nearest(from);
    if (n === n0 && Math.abs(moved) > 0.15) n -= Math.sign(moved); // a short pull is enough to turn one station on
    yaw.to = REST - n * (TAU / 3); yaw.v = clamp(fling, -5, 5); fling = 0; if (mod3(n) !== at) show(mod3(n));
  };
  stage.onDrag((dx, dy, phase) => {
    if (phase === 'end') { if (held) letGo(); return; }
    if (!held) from = yaw.to; held = true; parked = false; const d = (dx / (ppu * R)) * 1.15; yaw.x += d; yaw.to = yaw.x; fling = lerp(fling, d * 60, 0.35);
  });

  /* ================= bringing a phone to the front ================= */
  const busy = [false, false, false], next = [null, null, null];
  const seat = (p, q) => { p.position.set(q.x, q.y, q.z); p.rotation.y = q.ry; };
  const bring = async (s, n) => {
    if (busy[s]) { next[s] = n; return; }
    const inn = pawns[s][n], out = pawns[s].find((p) => p.userData.slot === 0); if (!inn || inn === out) return;
    busy[s] = true; const A = SLOTS[s][0], B = SLOTS[s][inn.userData.slot], side = B.x < A.x + 0.4 ? -1 : 1;
    const go = (p, f, t, k, up, off) => { const y = Math.sin(Math.PI * k); p.position.set(lerp(f.x, t.x, k) + off * y, lerp(f.y, t.y, k) + up * y, lerp(f.z, t.z, k) + (off ? 0 : 0.25 * y)); p.rotation.y = lerp(f.ry, t.ry, k) + off * y * 0.35; };
    inn.userData.slot = 0; out.userData.slot = SLOTS[s].indexOf(B);
    const a = stage.tween(0.62, (k) => go(inn, B, A, k, 1.25, side * 0.55)), b = stage.wait(0.06).then(() => stage.tween(0.58, (k) => go(out, A, B, k, 0.75, -side * 0.75)));
    a.then(() => { inn.userData.drop.v = -2.6; }); b.then(() => { out.userData.drop.v = -2.2; });
    await Promise.all([a, b]); seat(inn, A); seat(out, B); busy[s] = false;
    if (next[s] !== null) { const m = next[s]; next[s] = null; bring(s, m); }
  };
  for (const s of [0, 1]) { const inn = pawns[s][+stage.get(`phone${s}`, -1)], out = pawns[s].find((p) => p.userData.slot === 0); if (inn && inn !== out) { out.userData.slot = inn.userData.slot; inn.userData.slot = 0; for (const p of [inn, out]) seat(p, SLOTS[s][p.userData.slot]); } } // chosen before it was built
  const hits = pawns.flat().map((p) => p.userData.hit), hull = new THREE.Mesh(new THREE.CylinderGeometry(R, R, 0.7, 24), new THREE.MeshBasicMaterial()); hull.visible = false; hull.position.y = PAD - 0.35; table.add(hull);
  const carHit = new THREE.Mesh(new THREE.BoxGeometry(2.2, 1.2, 0.95), new THREE.MeshBasicMaterial()); carHit.visible = false; carHit.position.set(0, 0.6, 0); ride.add(carHit);
  // What only stands there takes a tap too. Or it would go through to a phone behind it, and turn the table away.
  const solids = [], solid = (on, station, geometry, at, rot = [0, 0, 0]) => { const m = new THREE.Mesh(geometry, new THREE.MeshBasicMaterial()); m.visible = false; m.position.set(...at); m.rotation.set(...rot, 'YXZ'); m.userData.station = station; on.add(m); solids.push(m); }, block = (w, h, d) => new THREE.BoxGeometry(w, h, d);
  solid(charge, 0, block(0.96, 1.95, 0.5), [0, 0.97, 0]);
  solid(props[1], 1, block(1.3, 1.85, 0.24), [1.36, TIER + 0.84, 1.2], [-0.26, 0.6, 0]); solid(props[1], 1, block(1.5, 0.72, 1.9), [1.05, PAD + 0.36, 3.1], [0, 0.5, 0]); solid(props[1], 1, block(1.28, 0.8, 1.28), [2.62, PAD + 0.4, 1.82], [0, 0.72, 0]);
  solid(props[2], 2, block(1.75, 1.05, 1.2), [-0.16, TIER + 0.52, 1.36], [0, 0.12, 0]); solid(props[2], 2, block(1.12, 2.35, 0.56), [-0.1, TIER + 1.2, 1.32], [0, 0.22, -0.05]); solid(props[2], 2, block(1, 0.95, 0.8), [SEAT[0], TIER + 0.45, SEAT[1]], [0, SEAT[2], 0]); solid(props[2], 2, block(0.78, 0.32, 0.78), [-0.16, PAD + 0.16, 3.3]);
  solid(sign, null, new THREE.CylinderGeometry(1.16, 1.16, 1.45, 3), [0, 0, 0], [0, TAU / 6, 0]);
  const targets = [...hits, hull, carHit, cat.hit, ...cones.map((c) => c.h), ...solids];
  const tmp = V(0, 0, 0);
  const knock = (c, dir) => { c.z.v += -dir * 2.5; c.x.v += 1.1; pip.squash(3); };
  let last = 1; const nudge = () => { last = 1 - last; knock(cones[last], last ? -1 : 1); };
  const aim = () => { // what a tap would do here: a phone, another station, or nothing
    const h = stage.pick(targets); if (!h) return null; const p = h.object.parent;
    if (at === 0 && (h.object === cat.hit || h.object === carHit)) return stage.pick([cat.hit]) ? { pet } : { honk }; // it sits inside the car's box
    if (at === 2) { const c = cones.find((c) => c.h === h.object); if (c) return { c, x: h.point.x - c.o.getWorldPosition(tmp).x }; }
    const of = h.object.userData.station; if (of !== undefined) return of === null || of === at ? null : { turn: of };
    if (p.userData.hit === h.object) return p.userData.s !== at ? { turn: p.userData.s } : p.userData.slot ? { s: at, n: p.userData.n } : null;
    const q = table.worldToLocal(h.point.clone()), i = mod3(Math.round(Math.atan2(q.x, q.z) / (TAU / 3))); return i === at ? null : { turn: i };
  };
  stage.onTap(() => { const a = aim(); if (!a) return; if (a.pet) return pet(); if (a.honk) return honk(); if (a.c) return knock(a.c, a.x < 0 ? 1 : -1); if ('turn' in a) { show(a.turn); turn(a.turn); } else { stage.emit('phone', `${a.s},${a.n}`); bring(a.s, a.n); } });
  let hot = false; stage.onHover(() => { hot = stage.pointer.inside && !held && !!aim(); });
  stage.onSet((name, v) => { if (name === 'station') { if (+v !== at) { at = +v; turn(at); } } else if (name === 'phone0' || name === 'phone1') bring(+name.at(-1), +v); else if (name === 'honk') honk(); else if (name === 'nudge') nudge(); else if (name === 'frame') stale = true; });

  /* ================= framing ================= */
  const eye = { el: 0.31, d: 14, tx: 0, ty: 1.12 };
  let stale = true; stage.onResize(() => { stale = true; });
  const frame = () => { // the page has worked out how large the table is and where, along with the words beside it
    const { w, h } = stage, [u, x, y] = String(stage.get('frame', `${w / 9},${w / 2},${h / 2}`)).split(',').map(Number);
    ppu = u * 1.25; eye.d = h / (2 * Math.tan((camera.fov * Math.PI) / 360) * u); camera.setViewOffset(w, h, w / 2 - x, h / 2 - y, w, h);
  };
  stage.onEnter(() => { parked = false; stage.keep('spun', 1); });

  /* ================= every frame ================= */
  let was = yaw.x, rate = 0; const glowA = new THREE.Color(C.butter), glowB = new THREE.Color('#FFF3CF'), pt = V(0, 0, 0), run = V(0, 0, 0), up1 = V(0, 1, 0);
  stage.onFrame((dt, time) => {
    if (stale) { stale = false; frame(); } if (shine.envMap !== K.kit.env) shine.envMap = K.kit.env; // the studio is another one after a lost graphics context
    if (held && !stage.pointer.down) letGo(); stage.tell('cursor', held ? 'grabbing' : hot ? 'pointer' : stage.pointer.down ? 'grabbing' : 'grab');
    if (Math.abs(yaw.to) > Math.PI) { const k = TAU * Math.sign(yaw.to); yaw.to -= k; yaw.x -= k; was -= k; from -= k; } // whole turns are forgotten
    if (held || parked) yaw.v = 0; else yaw.step(dt);
    const sp = dt > 0 ? (yaw.x - was) / dt : 0; was = yaw.x; const pull = clamp((sp - rate) * 0.5, -1, 1); rate = damp(rate, sp, 9, dt);
    table.rotation.y = yaw.x + Math.sin(time * 0.5) * 0.02;
    for (const row of pawns) for (const p of row) { const u = p.userData; u.sway.to = -pull * 0.12; u.lean.rotation.z = u.sway.step(dt); u.drop.step(dt); u.lean.position.y = Math.max(-0.1, u.drop.x * 0.6); }
    for (const l of loose) { l.s.to = -pull * 0.22 * l.k; l.o.rotation.z = l.z + l.s.step(dt); }
    // Screens that face away are not drawn, and neither is Pip until the table brings him round.
    const swing = (a) => Math.atan2(Math.sin(a), Math.cos(a)), ex = camera.position.x, ez = camera.position.z; for (let i = 0; i < 3; i++) { const A = stations[i].userData.a + table.rotation.y, sa = Math.sin(A), ca = Math.cos(A); stations[i].userData.tile.visible = ca > -0.15; stations[i].userData.rim.visible = ca > -0.4; for (const p of pawns[i]) { const { x, z } = p.position, B = A + p.rotation.y, v = Math.sin(B) * (ex - x * ca - z * sa) + Math.cos(B) * (ez + x * sa - z * ca) > -0.6; for (const m of p.userData.lit) m.visible = v; } }
    const z1 = swing(stations[2].userData.a + table.rotation.y); pip.visible = z1 > -2.08 && z1 < 1.6; const up = Math.abs(z1 - REST) < 0.16 && Math.abs(yaw.v) < 0.5; if (up && !settle) { settle = 1; pip.sleep(false); stage.wait(0.25).then(() => { if (settle) pip.hop(3.4); }); } else if (settle && Math.abs(z1) > 1) { settle = 0; pip.sleep(true); }
    for (const c of cones) { const x = c.x.step(dt), z = c.z.step(dt); c.o.rotation.set(x, 0, z); c.o.position.y = (Math.abs(Math.sin(x)) + Math.abs(Math.sin(z))) * 0.38; }
    // the car
    const by = bump.step(dt), dv = dive.step(dt); ride.position.y = wheels.position.y + by; ride.rotation.z = dv * 0.35; cable.lift(by + ride.rotation.z * 0.38); flash = Math.max(0, flash - dt * 2.6); lamps.material.emissiveIntensity = flash * 2.6; beam.visible = flash > 0.02; beam.material.opacity = flash * 0.5;
    // the cat
    if (cat.g.visible) {
      if (onCar) { cat.g.position.y = HOOD.y + by * 1.5; ground = HOOD.y + by; }
      const g = cat.g, heading = table.rotation.y + g.rotation.y; let wy, wp;
      tmp.set(0, 0.6, 0).applyMatrix4(g.matrixWorld).project(camera); const hx = ((tmp.x + 1) / 2) * stage.w, hyy = ((1 - tmp.y) / 2) * stage.h;
      if (stage.pointer.inside) { wy = clamp((((stage.pointer.x + 1) / 2) * stage.w - hx) / 300, -1, 1) * 1.15; wp = clamp((hyy - ((1 - stage.pointer.y) / 2) * stage.h) / 260, -1, 1); }
      else { const n = Math.floor(time / 2.7), r = Math.sin(n * 12.9898) * 43758.5453, k = r - Math.floor(r); wy = (k - 0.5) * 1.7; wp = Math.sin(n * 4.1) * 0.35; }
      const local = swing(wy - heading);
      const near = stage.pointer.inside && Math.hypot(((stage.pointer.x + 1) / 2) * stage.w - hx, ((1 - stage.pointer.y) / 2) * stage.h - hyy) < 120;
      if (mood === 'home' && at === 0 && !cat.step && !cat.lie && !held && !stage.reduced && !near) { idle += dt; if (idle > NAP) nap(); } if (dozes()) cat.peep = clamp(cat.peep + (near ? dt * 3 : -dt * 2)); snore(time); // come near, and one eye opens
      if (mood === 'nap') { cat.ly.to = 0; cat.lp.to = cat.yawn ? 0.55 : 0; } else if (mood === 'post' && cat.huff) { cat.ly.to = cat.peek ? clamp(swing(0 - heading), -2.1, 2.1) : Math.sin(time * 0.6) * 0.18; cat.lp.to = cat.peek ? 0.1 : 0.35; } // cross: it looks at anything but you
      else if (mood === 'fly') { cat.ly.to = 0; cat.lp.to = 0.2; } else if (cat.step) { cat.ly.to = 0; cat.lp.to = -0.1; } else { cat.ly.to = clamp(local, -1.15, 1.15); cat.lp.to = wp; }
      cat.pose(dt, time); const s = cat.g.scale.x, high = Math.max(0, g.position.y - ground); cat.shade.position.set(g.position.x, ground + 0.02, g.position.z); cat.shade.scale.setScalar(s * (1 + high * 0.5)); cat.shade.material.opacity = 0.5 / (1 + high * 2.5);
    }
    const k = 0.5 + 0.5 * Math.sin(time * 2.4); lamp.color.copy(glowA).lerp(glowB, stage.reduced ? 0 : k);
    for (let i = 0; i < BEADS; i++) { const t = (i / BEADS + time * 0.16) % 1; cable.at(t, pt, run); dot.position.copy(pt); dot.quaternion.setFromUnitVectors(up1, run); dot.scale.setScalar(0.6 + 0.4 * smooth((Math.min(t, 1 - t) - 0.04) / 0.013)); dot.updateMatrix(); beads.setMatrixAt(i, dot.matrix); } beads.instanceMatrix.needsUpdate = true;
    const el = eye.el + stage.pointer.sy * 0.05, az = stage.pointer.sx * 0.09;
    camera.position.set(eye.tx + Math.sin(az) * Math.cos(el) * eye.d, eye.ty + Math.sin(el) * eye.d, Math.cos(az) * Math.cos(el) * eye.d); camera.lookAt(eye.tx, eye.ty, 0);
  });
}

/* ================= the staff badge ================= */
// One chunky badge, two sides: the internship and the full-time job. It hangs from a peg on a woven lanyard, swings when it is
// pulled, brushed or flipped, and the lanyard really winds up when it turns over.
export async function badge(stage, K) {
  const { THREE, C, mat, mesh, rrect, plate, box, ball, cyl, puck, icon, canvasTex, screenMesh, studio, bake, spring, clamp, lerp, smooth, FONT, reduced } = K;
  const { scene, camera } = stage, PI = Math.PI, P = mat.plastic, group = (at) => { const g = new THREE.Group(); if (at) g.position.set(...at); return g; };

  /* ================= light, and the wall it hangs on ================= */
  studio(stage, { area: 9.5, key: 2.9, env: 0.55, fill: 0.6, blur: 9, from: [-4.4, 6.2, 8] });
  const wall = mesh(new THREE.PlaneGeometry(60, 40), new THREE.ShadowMaterial({ color: '#0A1670', opacity: 0.5, transparent: true, depthWrite: false }), { cast: false, at: [0, 0, -0.95] }); wall.renderOrder = -2; scene.add(wall);

  /* ================= the peg ================= */
  const peg = group(); scene.add(peg);
  peg.add(plate(0.86, 1.2, 0.16, 0.3, P(C.chalk), { at: [0, -0.12, -0.86], bevel: 0.05 }), cyl(0.16, 0.2, 0.95, P(C.persimmon), { at: [0, 0, -0.38], rot: [PI / 2, 0, 0], seg: 36 }));
  peg.add(puck(0.4, 0.3, 0.13, P('#FA4A20'), { at: [0, 0, 0.3], rot: [PI / 2, 0, 0], seg: 64 }));
  for (const y of [0.32, -0.56]) peg.add(cyl(0.085, 0.085, 0.05, mat.metal('#C9CDD2'), { at: [0, y, -0.77], rot: [PI / 2, 0, 0], seg: 22 }), box(0.12, 0.022, 0.02, 0.004, mat.rubber('#55585d'), { at: [0, y, -0.742], rot: [0, 0, 0.7 + y] }));
  bake(peg); await stage.rest();

  /* ================= the badge. Its origin is the ring it hangs by ================= */
  const W = 2.62, H = 3.06, TOP = -0.1, MID = TOP - H / 2, plastic = group(), shell = group([0, MID, 0]); plastic.rotation.order = 'ZYX'; scene.add(plastic); plastic.add(shell);
  const slot = (y) => { const h = new THREE.Path(rrect(0.66, 0.17, 0.085).getPoints(8)); h.curves.forEach((c) => { for (const k of ['v1', 'v2']) c[k].y += y; }); return h; };
  const hole = (w, h, r, y) => { const p = new THREE.Path(rrect(w, h, r).getPoints(10)); p.curves.forEach((c) => { for (const k of ['v1', 'v2']) c[k].y += y; }); return p; };
  const solid = (shape, depth, bevel, material, z, o = {}) => { const g = new THREE.ExtrudeGeometry(shape, { depth: depth - bevel * 2, bevelEnabled: true, bevelThickness: bevel, bevelSize: bevel, bevelOffset: -bevel, bevelSegments: 4, curveSegments: 14 }); g.translate(0, 0, bevel); return mesh(g, material, { at: [0, 0, z], ...o }); };
  const SLOT = H / 2 - 0.22, CW = W - 0.36, CH = H - 0.62, CY = -0.14; // the card sits in a recess, CW x CH, a little below the middle
  { const core = rrect(W - 0.05, H - 0.05, 0.4); core.holes.push(slot(SLOT)); shell.add(solid(core, 0.12, 0.02, P(C.chalk), -0.06)); }

  const LETTERS = 'M409 210L471 211L508 214L543 219L597 231L624 240L647 250L682 269L707 287L720 298L735 314L750 333L763 353L777 380L624 428L612 410L600 395L583 380L571 372L557 365L534 357L490 348L457 345L420 344L386 345L356 348L326 354L303 362L289 370L278 380L275 387L273 398L275 410L279 419L285 426L294 433L317 443L340 449L365 453L591 482L639 493L681 508L699 517L715 527L732 540L742 549L754 564L762 576L769 590L775 606L781 632L783 659L780 693L776 711L766 737L752 761L739 777L715 799L690 816L663 830L636 841L599 852L556 861L527 865L484 869L439 870L414 870L365 867L301 858L278 853L244 843L198 824L170 808L153 796L134 780L120 766L97 736L85 716L73 693L74 692L234 645L246 663L263 684L277 697L290 706L305 714L323 721L365 731L395 734L446 736L493 734L519 731L543 726L567 718L584 709L595 700L599 695L605 681L605 670L603 661L594 647L587 641L575 634L550 626L522 621L307 593L267 585L232 575L190 558L170 547L153 535L137 521L127 509L117 494L109 478L101 452L98 427L98 399L103 368L108 352L121 325L138 302L150 290L174 271L199 256L220 246L256 233L295 223L323 218L363 213zM884 221L1262 221L1319 224L1364 232L1389 239L1407 246L1442 264L1458 275L1475 290L1490 307L1507 334L1519 364L1526 394L1530 427L1528 471L1523 502L1513 532L1502 554L1487 575L1465 597L1443 613L1420 626L1387 639L1358 647L1324 653L1288 656L1260 657L1064 657L1064 859L884 859zM1064 354L1064 528L1251 528L1273 527L1292 524L1306 520L1319 514L1330 506L1343 490L1349 475L1352 458L1352 428L1349 409L1342 392L1334 380L1317 367L1295 359L1263 354z';
  const CAT = (g) => { // the cat has a pin of its own
    const p = group(), fur = P('#1B3468', { roughness: 0.3 }); p.add(puck(0.3, 0.07, 0.03, P(C.white), { rot: [PI / 2, 0, 0], seg: 40 }));
    const h = ball(0.185, fur, { at: [0, -0.02, 0.05] }); h.scale.set(1.12, 0.94, 0.5); p.add(h);
    for (const s of [-1, 1]) { p.add(mesh(new THREE.ConeGeometry(0.085, 0.17, 20).scale(1, 1, 0.6), fur, { at: [s * 0.122, 0.128, 0.05], rot: [0, 0, -s * 0.3] })); const e = ball(0.043, P('#A6F06B', { roughness: 0.2 }), { at: [s * 0.075, 0, 0.13] }); e.scale.z = 0.5; const q = ball(0.02, P(C.ink), { at: [s * 0.075, 0, 0.148] }); q.scale.set(0.7, 1.5, 0.5); p.add(e, q); }
    const n = ball(0.02, P(C.pink), { at: [0, -0.062, 0.146] }); p.add(n); g.add(p); return p;
  };
  const sides = String(stage.get('sides', '||\n||')).split('\n').map((s) => s.split('|'));
  const face = ({ rim, plaque, letters, says: [kind, role, when], pin }) => {
    const lines = role.split(' '), size = lines.length > 2 ? 122 : 152; // a word to a line
    const g = group(), inside = group(), out = rrect(W, H, 0.42); out.holes.push(slot(SLOT), hole(CW, CH, 0.24, CY)); const edge = solid(out, 0.17, 0.05, P(rim), 0.045); g.add(edge, inside);
    const card = canvasTex(950, Math.round((950 * CH) / CW), (c, w, h) => {
      c.fillStyle = '#FBFBF7'; c.fillRect(0, 0, w, h); c.fillStyle = C.ink; c.textBaseline = 'alphabetic'; c.textAlign = 'left';
      const step = size * 0.98, foot = h - 62; c.font = `700 56px ${FONT.text}`; c.fillText(kind, 56, foot); c.textAlign = 'right'; c.font = `400 52px ${FONT.text}`; c.fillText(when, w - 56, foot);
      c.textAlign = 'left'; c.font = `400 ${size}px ${FONT.display}`; c.letterSpacing = `${-size * 0.02}px`; lines.forEach((t, i) => c.fillText(t, 50, foot - 92 - (lines.length - 1 - i) * step));
    });
    const paper = screenMesh(card, CW + 0.02, CH + 0.02, 0.25); paper.material = new THREE.MeshPhysicalMaterial({ map: card, roughness: 0.5, clearcoat: 0.22, clearcoatRoughness: 0.2 }); paper.receiveShadow = true; paper.position.set(0, CY, 0.075); inside.add(paper);
    // The plaque with my initials, where a photo would go.
    const ph = 1.02, py = CY + CH / 2 - 0.12 - ph / 2; inside.add(plate(CW - 0.24, ph, 0.07, 0.17, P(plaque), { at: [0, py, 0.1], bevel: 0.025 }));
    const sp = icon(LETTERS, { size: 1.62, depth: 0.16, bevel: 0.035, material: P(letters) }); sp.position.set(0, py, 0.2); inside.add(sp);
    for (const x of [-1, 1]) { inside.add(cyl(0.07, 0.07, 0.04, mat.metal('#D5D8DC'), { at: [x * (W / 2 - 0.26), H / 2 - 0.24, 0.215], rot: [PI / 2, 0, 0], seg: 22 }), box(0.1, 0.02, 0.02, 0.004, mat.rubber('#55585d'), { at: [x * (W / 2 - 0.26), H / 2 - 0.24, 0.236], rot: [0, 0, x * 0.8 + 0.3] })); }
    if (pin) { const c = CAT(inside); c.position.set(CW / 2 - 0.2, py - ph / 2 + 0.05, 0.25); c.rotation.z = -0.16; }
    bake(inside); g.userData.seen = (yes) => { inside.visible = edge.castShadow = yes; }; return g;
  };
  await stage.rest(); const front = face({ rim: '#B4DAFF', plaque: '#2040E8', letters: C.white, says: sides[0] });
  await stage.rest(); const back = face({ rim: '#FA4A20', plaque: '#FFB20A', letters: C.ink, says: sides[1], pin: true }); back.rotation.y = PI;
  shell.add(front, back);
  const STEEL = mat.metal('#D9DCE0'); shell.add(mesh(new THREE.TorusGeometry(0.155, 0.04, 14, 40), STEEL, { at: [0, -MID - 0.06, 0], rot: [0, PI / 2, 0] }));
  await stage.rest();
  const hit = new THREE.Mesh(new THREE.BoxGeometry(W, H, 0.5), new THREE.MeshBasicMaterial()); hit.visible = false; hit.position.y = MID; plastic.add(hit);

  // The clip: a swivel under a moulded crimp that holds both ends of the lanyard.
  const clip = group(); clip.rotation.order = 'ZYX'; scene.add(clip);
  clip.add(cyl(0.075, 0.1, 0.12, STEEL, { at: [0, 0.14, 0], seg: 28 }), puck(0.13, 0.07, 0.03, STEEL, { at: [0, 0.22, 0], seg: 32 }), box(0.5, 0.36, 0.2, 0.08, P(C.ink), { at: [0, 0.42, 0] }), box(0.52, 0.05, 0.215, 0.02, P('#2F323A'), { at: [0, 0.42, 0] })); bake(clip);

  /* ================= the lanyard: two strands of one ribbon ================= */
  const told = () => String(stage.get('frame', '100,200,40,1.8,2.33')).split(',').map(Number); let LEN = told()[3]; // shorter where the badge stands on its own, above the text
  const weave = canvasTex(128, 256, (g, w, h) => {
    g.fillStyle = '#FFB70C'; g.fillRect(0, 0, w, h); g.fillStyle = C.persimmon; // chevrons run down the middle
    for (let y = -64; y < h + 64; y += 128) { g.beginPath(); g.moveTo(30, y); g.lineTo(64, y + 34); g.lineTo(98, y); g.lineTo(98, y + 42); g.lineTo(64, y + 76); g.lineTo(30, y + 42); g.closePath(); g.fill(); }
    g.lineWidth = 3; for (let y = 0; y < h; y += 8) for (let x = 0; x < w; x += 8) { const a = (x + y) % 16 === 0; g.strokeStyle = a ? 'rgba(255,255,255,.2)' : 'rgba(90,30,0,.2)'; g.beginPath(); g.moveTo(x + (a ? 1 : 7), y + 1); g.lineTo(x + (a ? 7 : 1), y + 7); g.stroke(); }
    g.fillStyle = 'rgba(120,50,0,.3)'; g.fillRect(9, 0, 3, h); g.fillRect(w - 12, 0, 3, h); });
  weave.wrapS = weave.wrapT = THREE.RepeatWrapping;
  const ROWS = 34, BAND = 0.36, THICK = 0.045, cloth = new THREE.MeshStandardMaterial({ map: weave, roughness: 0.82, side: THREE.DoubleSide });
  const strands = [-1, 1].map((s) => { // per row: front pair, back pair, and one pair for each cut edge, so the edges stay crisp
    const n = (ROWS + 1) * 8, g = new THREE.BufferGeometry(), pos = new Float32Array(n * 3), nor = new Float32Array(n * 3), uv = new Float32Array(n * 2), ix = [];
    for (let j = 0; j <= ROWS; j++) for (let k = 0; k < 8; k++) { const i = j * 8 + k; uv[i * 2] = [0, 1, 1, 0, 0.02, 0.05, 0.02, 0.05][k]; uv[i * 2 + 1] = (j / ROWS) * 2.2; if (j < ROWS && k % 2 === 0) ix.push(i, i + 8, i + 1, i + 1, i + 8, i + 9); }
    g.setIndex(ix); g.setAttribute('position', new THREE.BufferAttribute(pos, 3)); g.setAttribute('normal', new THREE.BufferAttribute(nor, 3)); g.setAttribute('uv', new THREE.BufferAttribute(uv, 2));
    const m = mesh(g, cloth); m.frustumCulled = false; scene.add(m); return { s, g, pos, nor };
  });

  /* ================= physics: a rod (the badge) on a string (the lanyard), in the plane of the wall ================= */
  const ROD = H, G = 27, N = 9, cx = new Float32Array(N), cy = new Float32Array(N), px = new Float32Array(N), py = new Float32Array(N); // the string's own points, for slack
  const c = { x: 0, y: -LEN, vx: 0, vy: 0 }, b = { x: 0, y: -LEN - ROD, vx: 0, vy: 0 }; // where the ring is, and the badge's foot
  for (let i = 0; i < N; i++) { cx[i] = px[i] = 0; cy[i] = py[i] = (-LEN * i) / (N - 1); }
  let side = parseInt(stage.get('turn', '0'), 10) || 0; const yaw = spring(side * PI, 24, 4.1), nod = spring(0, 60, 5), LEAN = -0.3; // it hangs a little turned, so its thickness shows
  let held = false, gx = 0, gt = 0, tx = 0, ty = 0;
  function sim(dt) {
    if (dt < 0.001) return; // so short a step would turn the smallest correction into a kick
    const n = Math.max(1, Math.ceil(dt / 0.004)), h = dt / n, drag = Math.exp(-(reduced ? 6 : held ? 5 : 0.62) * h);
    for (let q = 0; q < n && h > 0; q++) {
      const ox = c.x, oy = c.y, qx = b.x, qy = b.y;
      c.vy -= G * h; b.vy -= G * h; c.vx *= drag; c.vy *= drag; b.vx *= drag; b.vy *= drag;
      c.x += c.vx * h; c.y += c.vy * h; b.x += b.vx * h; b.y += b.vy * h;
      if (held) { // the held spot of the badge goes where the pointer is
        const a = Math.atan2(b.x - c.x, c.y - b.y), wx = tx - Math.cos(a) * gx, wy = ty - Math.sin(a) * gx, ex = (wx - lerp(c.x, b.x, gt)) * 0.07, ey = (wy - lerp(c.y, b.y, gt)) * 0.07, k = (1 - gt) ** 2 + gt * gt;
        c.x += (ex * (1 - gt)) / k; c.y += (ey * (1 - gt)) / k; b.x += (ex * gt) / k; b.y += (ey * gt) / k;
      }
      for (let i = 0; i < 5; i++) {
        let dx = b.x - c.x, dy = b.y - c.y, d = Math.hypot(dx, dy) || 1e-6, e = (d - ROD) / d; c.x += dx * e * 0.62; c.y += dy * e * 0.62; b.x -= dx * e * 0.38; b.y -= dy * e * 0.38;
        d = Math.hypot(c.x, c.y); if (d > LEN) { c.x *= LEN / d; c.y *= LEN / d; }
      }
      c.vx = (c.x - ox) / h; c.vy = (c.y - oy) / h; b.vx = (b.x - qx) / h; b.vy = (b.y - qy) / h;
      // the string follows, and sags when it has slack
      cx[N - 1] = c.x; cy[N - 1] = c.y;
      for (let i = 1; i < N - 1; i++) { const x = cx[i], y = cy[i], f = Math.exp(-3.5 * h); cx[i] += (x - px[i]) * f; cy[i] += (y - py[i]) * f - G * h * h; px[i] = x; py[i] = y; }
      for (let k = 0; k < 8; k++) for (let i = 0; i < N - 1; i++) { const dx = cx[i + 1] - cx[i], dy = cy[i + 1] - cy[i], d = Math.hypot(dx, dy) || 1e-6, L = LEN / (N - 1), e = d > L ? (d - L) / d : d < L * 0.75 ? (d - L * 0.75) / d : 0, a = i === 0 ? 0 : i === N - 2 ? 1 : 0.5, z = i === 0 ? 1 : i === N - 2 ? 0 : 0.5; cx[i] += dx * e * a; cy[i] += dy * e * a; cx[i + 1] -= dx * e * z; cy[i + 1] -= dy * e * z; }
    }
  }
  const at = (a, f) => { const i = Math.min(N - 2, Math.floor(f)), t = f - i, p0 = a[Math.max(0, i - 1)], p1 = a[i], p2 = a[i + 1], p3 = a[Math.min(N - 1, i + 2)]; return 0.5 * (2 * p1 + (p2 - p0) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (3 * p1 - p0 - 3 * p2 + p3) * t * t * t); };
  let endA = 0, lift = 0, fold = 0; // lift: how far the badge comes forward, to pass before the peg. fold: how far the lanyard is doubled back, which tucks it in behind the badge
  function ribbons(turn) {
    const END = N - 1 - (0.36 / LEN) * (N - 1); // the ribbon stops inside the crimp
    for (const { s, g, pos, nor } of strands) {
      for (let j = 0; j <= ROWS; j++) {
        const u = j / ROWS, f = u * END, x = at(cx, f), y = at(cy, f); let ax = at(cx, Math.min(N - 1, f + 0.1)) - at(cx, Math.max(0, f - 0.1)), ay = at(cy, Math.min(N - 1, f + 0.1)) - at(cy, Math.max(0, f - 0.1)); const l = Math.hypot(ax, ay) || 1; ax /= l; ay /= l;
        const w = smooth(u), phi = turn * w, gap = lerp(0.23, 0.035, 1 - (1 - u) ** 1.6), nx = -ay, ny = ax; // n: across the string, in the plane of the wall
        const X = x + nx * Math.cos(phi) * gap * s, Y = y + ny * Math.cos(phi) * gap * s + (1 - u) * 0.04, Z = -Math.sin(phi) * gap * s + (s > 0 ? 0.03 : -0.03) * u - fold * 0.5 * smooth(u * 1.6) + lift * w;
        const al = phi + s * 1.25 * (1 - u) ** 3, ca = Math.cos(al), sa = Math.sin(al), wx = nx * ca, wy = ny * ca, wz = -sa; // along the ribbon's width
        const mx = nx * sa, my = ny * sa, mz = ca, hw = BAND / 2, ht = THICK / 2; let o = j * 24;
        for (let k = 0; k < 8; k++) { const e = k < 4 ? (k % 2 ? 1 : -1) * (k < 2 ? 1 : -1) : k < 6 ? 1 : -1, r = k < 4 ? (k < 2 ? 1 : -1) : k % 2 ? -1 : 1; pos[o] = X + wx * hw * e + mx * ht * r; pos[o + 1] = Y + wy * hw * e + my * ht * r; pos[o + 2] = Z + wz * hw * e + mz * ht * r; if (k < 4) { nor[o] = mx * r; nor[o + 1] = my * r; nor[o + 2] = mz * r; } else { nor[o] = wx * e; nor[o + 1] = wy * e; nor[o + 2] = wz * e; } o += 3; }
        if (j === ROWS) endA = Math.atan2(ax, -ay);
      }
      g.attributes.position.needsUpdate = true; g.attributes.normal.needsUpdate = true;
    }
  }

  /* ================= hands ================= */
  const plane = new THREE.Plane(new THREE.Vector3(0, 0, 1), 0), spot = new THREE.Vector3(), list = [hit]; let lx = 0, ly = 0, over = false;
  const point = () => { stage.ray.setFromCamera(stage.pointer, camera); return stage.ray.ray.intersectPlane(plane, spot); };
  let denied = false;
  const drop = () => { if (held) { yaw.v += clamp(b.vx * 0.55, -9, 9); nod.v += clamp(-b.vy * 0.06, -1.5, 1.5); } held = false; };
  const flip = (i) => { side = i; yaw.to = i * PI; };
  stage.onDrag((dx, dy, phase) => {
    if (phase === 'end') { drop(); denied = false; return; }
    if (denied || !point()) return;
    if (!held) { if (!stage.pick(list)) { denied = true; return; } held = true; const a = Math.atan2(b.x - c.x, c.y - b.y), rx = spot.x - c.x, ry = spot.y - c.y; gt = clamp((rx * Math.sin(a) - ry * Math.cos(a)) / ROD, 0.05, 1); gx = rx * Math.cos(a) + ry * Math.sin(a); }
    tx = spot.x; ty = spot.y;
  });
  stage.onTap(() => { const h = stage.pick(list); if (!h) return; const r = h.point.x - lerp(c.x, b.x, 0.5); flip(1 - side); stage.keep('turn', `${side},hand`); stage.emit('side', side); nod.v += 1.6; yaw.v += side ? 2 : -2; b.vx += clamp(-r, -1, 1); });
  stage.onSet((name, v) => {
    if (name === 'frame') stale = true; if (name !== 'turn') return; const [n, how] = String(v).split(','), i = +n;
    if (how !== 'key') { if (i !== side) flip(i); } else if (i === side) { b.vx += i ? 2.2 : -2.2; nod.v += 1; } else { flip(i); yaw.v += side ? 2 : -2; b.vx += side ? 1 : -1; }
  });
  stage.onHover(() => { // brushing past it sets it moving
    if (!stage.pointer.inside || stage.pointer.down || !point()) { over = false; return; }
    const now = !!stage.pick(list); if (now && over && !reduced) { const dx = clamp(spot.x - lx, -0.5, 0.5), dy = clamp(spot.y - ly, -0.5, 0.5), arm = clamp((c.y - spot.y) / ROD, 0, 1); b.vx += dx * 1.5 * arm; yaw.v += dx * 1.1; nod.v -= dy * 0.5; } over = now; lx = spot.x; ly = spot.y;
  });
  /* ================= framing ================= */
  const eye = { d: 14, y: -2.1 };
  let stale = true; stage.onResize(() => { stale = true; });
  const frame = () => { // where the page wants the peg, and how large all of it is. The camera looks at the middle of what hangs there
    const { w, h } = stage, [u, x, y, len, mid] = told(); if (len !== LEN) { LEN = len; rest(); }
    eye.y = -mid; eye.d = h / (2 * Math.tan((camera.fov * PI) / 360) * u); camera.setViewOffset(w, h, w / 2 - x, h / 2 - (y - eye.y * u), w, h);
  };
  stage.onEnter(() => { if (reduced || stage.get('swung')) return; stage.keep('swung', 1); b.vx += 7; yaw.x = side * PI - 1.5; });

  /* ================= every frame ================= */
  const place = (dt, time) => {
    sim(dt); yaw.step(dt); nod.step(dt);
    const breath = Math.sin(time * 0.8) * 0.045, turn = yaw.x + LEAN + breath, a = Math.atan2(b.x - c.x, c.y - b.y);
    { const down = c.x * -Math.sin(a) + c.y * Math.cos(a), aside = Math.abs(c.x * Math.cos(a) + c.y * Math.sin(a)); lift = 0.95 * smooth(1.6 - Math.hypot(Math.max(0, aside - W / 2), Math.max(0, down - H, -down)) / 0.6); } // how close the peg is to its outline
    plastic.position.set(c.x, c.y, lift); plastic.rotation.set(clamp(nod.x, -0.5, 0.5), turn, a);
    const facing = Math.cos(turn); front.userData.seen(facing > -0.6); back.userData.seen(facing < 0.6); // what faces the wall needs no drawing
    fold = smooth((Math.abs(Math.atan2(Math.sin(endA - a), Math.cos(endA - a))) - 0.7) / 0.9); ribbons(turn - LEAN * 0.4); clip.position.set(c.x, c.y, lift - fold * 0.42); clip.rotation.set(0, turn, endA);
  };
  const rest = () => { c.x = b.x = c.vx = c.vy = b.vx = b.vy = 0; c.y = -LEN; b.y = -LEN - ROD; for (let i = 0; i < N; i++) { cx[i] = px[i] = 0; cy[i] = py[i] = (-LEN * i) / (N - 1); } };
  await stage.rest(); for (let i = 0; i < 60; i++) sim(0.016); place(0, 0);
  stage.onFrame((dt, time) => {
    if (stale) { stale = false; frame(); }
    if (held && !stage.pointer.down) drop(); // never left hanging by a lost pointer
    stage.tell('cursor', held ? 'grabbing' : over ? 'grab' : 'default');
    place(dt, time);
    const az = stage.pointer.sx * 0.1, el = stage.pointer.sy * 0.05; camera.position.set(Math.sin(az) * eye.d, eye.y + Math.sin(el) * eye.d, Math.cos(az) * eye.d); camera.lookAt(0, eye.y, 0);
  });
}

/* ================= the card reader ================= */
// It has your money but not the gateway's word for it yet, and stays calm about it. The callback is a telephone receiver. It turns
// up late, on its own two cups, and only then does the receipt come out.
export async function reader(stage, K) {
  const { THREE, C, mat, mesh, plate, box, ball, cyl, puck, tube, canvasTex, screenMesh, sheen, studio, blob, bake, spring, lerp, smooth, ease, FONT } = K;
  const { scene, camera } = stage, P = mat.plastic, GREEN = '#2FA36B', group = (...at) => { const g = new THREE.Group(); if (at.length) g.position.set(...at); return g; };
  studio(stage, { area: 10, floor: 0, shade: '#0A1670', opacity: 0.5, key: 2.9, env: 0.58, fill: 0.62, blur: 10 });

  /* ---------- the reader: it leans back on a stand, face up to whoever pays ---------- */
  const LEAN = 0.6, unit = group(0, 1.4, 0), rock = group(), all = group(); all.rotation.y = -0.34; scene.add(all); all.add(rock); rock.add(unit); unit.rotation.x = -LEAN;
  const still = group(); unit.add(still);
  still.add(plate(1.74, 3.04, 0.5, 0.32, P('#FBFBF8'), { bevel: 0.1 }), plate(1.765, 3.065, 0.05, 0.32, P(C.persimmon), { bevel: 0.02, at: [0, 0, -0.06] }));
  still.add(plate(1.46, 1.24, 0.07, 0.17, P('#15161B', { roughness: 0.25 }), { bevel: 0.025, at: [0, 0.56, 0.262] }));
  still.add(plate(1.5, 0.36, 0.74, 0.14, P('#15161B', { roughness: 0.4 }), { bevel: 0.06, at: [0, 1.45, 0.0] }), box(1.2, 0.03, 0.13, 0.01, mat.rubber('#050506'), { at: [0, 1.632, 0.06], cast: false }));
  await stage.rest();
  for (let i = 0; i < 22; i++) still.add(box(0.03, 0.05, 0.03, 0.006, mat.metal('#C9CDD2'), { at: [-0.567 + i * 0.054, 1.645, -0.03], rot: [0, 0, 0.78], cast: false })); // the tear bar
  const caps = [['#E9EAEC', 3], [null, 1]];
  for (let row = 0; row < 4; row++) for (let i = 0; i < 3; i++) still.add(box(0.4, 0.21, 0.13, 0.05, P(row < caps[0][1] ? caps[0][0] : [C.persimmon, C.butter, GREEN][i]), { at: [(i - 1) * 0.46, -0.28 - row * 0.285, 0.275] }));
  await stage.rest();
  const signs = canvasTex(560, 460, (g, w, h) => {
    g.fillStyle = g.strokeStyle = C.ink; g.font = `400 46px ${FONT.display}`; g.textAlign = 'center'; g.textBaseline = 'middle'; const at = (i, r) => [w / 2 + (i - 1) * 184, h / 2 + (r - 1.5) * 114];
    for (let n = 0; n < 9; n++) g.fillText(n + 1, ...at(n % 3, (n / 3) | 0)); g.lineWidth = 9; g.lineCap = 'round'; let [x, y] = at(0, 3); g.beginPath(); g.moveTo(x - 13, y - 13); g.lineTo(x + 13, y + 13); g.moveTo(x + 13, y - 13); g.lineTo(x - 13, y + 13); [x, y] = at(1, 3); g.moveTo(x + 9, y - 15); g.lineTo(x - 8, y); g.lineTo(x + 9, y + 15); g.stroke(); [x, y] = at(2, 3); g.beginPath(); g.arc(x, y, 14, 0, 7); g.stroke();
  });
  const print = mesh(new THREE.PlaneGeometry(1.4, 1.15), new THREE.MeshBasicMaterial({ map: signs, transparent: true, depthWrite: false }), { cast: false, receive: false, at: [0, -0.7075, 0.343] }); unit.add(print);
  for (const x of [-0.65, 0.65]) still.add(cyl(0.05, 0.05, 0.02, mat.metal(), { at: [x, -1.33, 0.25], rot: [Math.PI / 2, 0, 0], seg: 20, cast: false }), box(0.07, 0.014, 0.01, 0.003, mat.rubber(), { at: [x, -1.33, 0.262], rot: [0, 0, x], cast: false }));
  await stage.rest(); bake(still); await stage.rest();
  const stand = group(); stand.add(box(1.3, 1.85, 0.24, 0.1, P('#15161B', { roughness: 0.4 }), { at: [0, 0.92, -1.02], rot: [0.14, 0, 0] }), box(1.5, 0.14, 1.5, 0.06, P('#15161B', { roughness: 0.4 }), { at: [0, 0.07, -0.5] })); bake(stand); rock.add(stand);
  const under = blob(3.1, 2.7, 0.42, '#0A1670'); under.position.set(0, 0.004, -0.35); all.add(under);

  // Its screen. calm: 0 ready, 1 waiting for the gateway, 2 done.
  let paid = !!stage.get('paid'), calm = paid ? 2 : 0, turnAt = 0; // paid before it was taken down, or as good as
  const arcs = (g, x, y, r, n = 3) => { g.lineCap = 'round'; for (let i = 0; i < n; i++) { g.beginPath(); g.arc(x, y, r * (0.4 + i * 0.36), -0.72, 0.72); g.stroke(); } };
  const face = canvasTex(640, 528, (g, w, h) => {
    g.textAlign = 'center'; g.textBaseline = 'alphabetic'; g.fillStyle = calm === 0 ? C.sky : calm === 1 ? C.butter : '#BDEBD1'; g.fillRect(0, 0, w, h); g.fillStyle = g.strokeStyle = C.ink; const big = (t, y, s = 76) => { g.font = `400 ${s}px ${FONT.display}`; g.letterSpacing = '-2px'; g.fillText(t, w / 2, y); g.letterSpacing = '0px'; }, small = (t, y) => { g.font = `600 38px ${FONT.text}`; g.fillText(t, w / 2, y); };
    if (calm === 0) { g.lineWidth = 24; arcs(g, w / 2 - 92, 180, 130); big('Ready', 400); small('Tap your card here', 460); }
    else if (calm === 1) { g.lineWidth = 22; g.globalAlpha = 0.16; g.beginPath(); g.arc(w / 2, 170, 84, 0, 7); g.stroke(); g.globalAlpha = 1; g.lineCap = 'round'; g.beginPath(); g.arc(w / 2, 170, 84, turnAt, turnAt + 1.5); g.stroke(); big('We have it', 386); small('Confirming your payment', 446); }
    else { g.beginPath(); g.arc(w / 2, 170, 96, 0, 7); g.fill(); g.strokeStyle = '#BDEBD1'; g.lineWidth = 24; g.lineCap = g.lineJoin = 'round'; g.beginPath(); g.moveTo(w / 2 - 42, 172); g.lineTo(w / 2 - 10, 204); g.lineTo(w / 2 + 44, 140); g.stroke(); big('All done', 386); small('Take your receipt', 446); }
  });
  const scr = screenMesh(face, 1.31, 1.08, 0.1); scr.position.set(0, 0.56, 0.3); unit.add(scr, mesh(scr.geometry, sheen(), { cast: false, receive: false, at: [0, 0.56, 0.302] }));
  const lamps = [0, 1, 2, 3].map((i) => { const m = mesh(new THREE.SphereGeometry(0.036, 14, 10), mat.glow('#3A3C43'), { cast: false, receive: false, at: [-0.21 + i * 0.14, 1.235, 0.27] }); unit.add(m); return m; }), OFF = new THREE.Color('#B9BCC2'), ON = new THREE.Color(GREEN);

  await stage.rest();

  /* ---------- the receipt: a strip that is fed out of the slot and curls over ---------- */
  const LONG = 1.95, WIDE = 1.08, N = 30;
  const words = canvasTex(486, 878, (g, w, h) => {
    g.fillStyle = '#FFFFFF'; g.fillRect(0, 0, w, h); g.fillStyle = g.strokeStyle = C.ink; g.textAlign = 'left'; g.textBaseline = 'alphabetic';
    g.font = `400 118px ${FONT.display}`; g.letterSpacing = '-5px'; g.fillText('Paid', 44, 176); g.letterSpacing = '0px'; g.lineWidth = 5; g.setLineDash([14, 12]); for (const y of [226, 540]) { g.beginPath(); g.moveTo(44, y); g.lineTo(w - 44, y); g.stroke(); }
    g.setLineDash([]); g.font = `600 43px ${FONT.text}`; ['The callback', 'was late.', 'Nobody panicked.'].forEach((t, i) => g.fillText(t, 44, 302 + i * 56 + (i > 1 ? 26 : 0)));
    let x = 44; for (let i = 0; x < w - 52; i++) { const b = 4 + ((i * 7) % 5) * 3; g.fillRect(x, 590, b, 120); x += b + 5 + ((i * 11) % 4) * 3; } // bars that mean nothing
  });
  const rows = (N + 1) * 2, strip = new THREE.BufferGeometry(), pos = new Float32Array(rows * 3), nor = new Float32Array(rows * 3), uv = new Float32Array(rows * 2), ix = [];
  for (let j = 0; j <= N; j++) { uv.set([0, 1 - j / N, 1, 1 - j / N], j * 4); if (j < N) ix.push(j * 2, j * 2 + 2, j * 2 + 1, j * 2 + 1, j * 2 + 2, j * 2 + 3); }
  strip.setIndex(ix); for (const [n, a, k] of [['position', pos, 3], ['normal', nor, 3], ['uv', uv, 2]]) strip.setAttribute(n, new THREE.BufferAttribute(a, k));
  const paper = mesh(strip, new THREE.MeshStandardMaterial({ map: words, roughness: 0.85, side: THREE.DoubleSide })), roll = group(0, 1.6, 0.06); paper.frustumCulled = false; roll.add(paper); unit.add(roll); roll.visible = false;
  function feed(out) { // out: how much of the strip is past the slot
    for (let j = 0; j <= N; j++) {
      const d = Math.max(0, out - (j / N) * LONG); let y = 0, z = 0; const n = 14; for (let i = 0; i < n; i++) { const a = -0.1 + ((i + 0.5) / n) * d * 0.62; y += (Math.cos(a) * d) / n; z += (Math.sin(a) * d) / n; }
      const a = -0.1 + d * 0.62; for (const s of [0, 1]) { const o = (j * 2 + s) * 3; pos[o] = (s - 0.5) * WIDE; pos[o + 1] = y; pos[o + 2] = z; nor[o] = 0; nor[o + 1] = -Math.sin(a); nor[o + 2] = Math.cos(a); }
    }
    strip.attributes.position.needsUpdate = strip.attributes.normal.needsUpdate = true;
  }
  feed(paid ? LONG : 0); roll.visible = paid; await stage.rest();

  /* ---------- the card ---------- */
  const card = group(), slip = group(); card.add(slip); scene.add(card);
  slip.add(plate(1.62, 1.03, 0.06, 0.12, P(C.pink), { bevel: 0.02 }), plate(0.27, 0.21, 0.02, 0.05, P('#F2BC3A', { metalness: 0.3, roughness: 0.3 }), { bevel: 0.006, at: [-0.5, 0.06, 0.036] }), box(0.27, 0.012, 0.006, 0.002, mat.rubber('#8A6A18'), { at: [-0.5, 0.06, 0.047], cast: false }), box(0.012, 0.21, 0.006, 0.002, mat.rubber('#8A6A18'), { at: [-0.5, 0.06, 0.047], cast: false }));
  for (let i = 0; i < 3; i++) { const r = 0.07 + i * 0.065, a = [...Array(9)].map((_, k) => { const t = -0.75 + (k / 8) * 1.5; return [-0.22 + Math.cos(t) * r, 0.06 + Math.sin(t) * r, 0.034]; }); slip.add(tube(a, 0.013, P(C.ink), { seg: 14, cast: false })); }
  for (let i = 0; i < 4; i++) for (let k = 0; k < 4; k++) slip.add(ball(0.024, P(C.ink), { seg: 10, at: [-0.6 + i * 0.334 + k * 0.066, -0.29, 0.03], cast: false }));
  bake(slip); await stage.rest();
  const HOME = { p: [-1.75, 1.32, 1.35], r: [-0.12, 0.42, 0.2] }, TAP = { p: [-0.36, 2.22, 1.28], r: [-LEAN, -0.34, 0.1] }; let near = 0; // 0 at rest, 1 on the reader

  /* ---------- the callback ---------- */
  const caller = group(), body = group(); caller.add(body); scene.add(caller);
  body.add(tube([[-0.46, 0.2, 0], [-0.47, 0.5, 0], [-0.3, 0.76, 0], [0, 0.85, 0], [0.3, 0.76, 0], [0.47, 0.5, 0], [0.46, 0.2, 0]], 0.145, P(C.butter), { seg: 44 }));
  for (const s of [-1, 1]) { body.add(puck(0.28, 0.24, 0.08, P(C.butter), { at: [s * 0.46, 0.19, 0], seg: 40 }), puck(0.23, 0.08, 0.03, P(C.ink), { at: [s * 0.46, 0.05, 0], seg: 32 })); }
  const cord = []; for (let i = 0; i <= 90; i++) { const u = i / 90, a = u * Math.PI * 14; cord.push([0.5 + u * 0.95, 0.2 + Math.cos(a) * 0.075 + Math.sin(u * 3) * 0.05, Math.sin(a) * 0.075 - 0.02]); } body.add(tube(cord, 0.026, P(C.ink), { seg: 190, tension: 0.5 })); await stage.rest(); bake(body); caller.visible = paid; await stage.rest();
  const STAY = [2.05, 0, 0.95], AWAY = 7.4, spot = new THREE.Vector3(STAY[0], 1.42, STAY[2]), squash = spring(1, 300, 13), late = stage.tag('The callback, late'), tag = stage.label(late, spot, { ay: 1 });
  Object.assign(late.style, { borderRadius: '99px', background: '#fff', color: C.ink, fontWeight: 600, transition: 'opacity .2s' }); const pin = (on) => { late.style.opacity = on ? 1 : 0; }; pin(paid);
  async function hop(from, to, n) { caller.visible = true; for (let i = 0; i < n; i++) { const a = lerp(from, to, i / n), b = lerp(from, to, (i + 1) / n); await stage.tween(0.3, (k) => { caller.position.set(lerp(a, b, k), Math.sin(k * Math.PI) * 0.42, STAY[2]); body.rotation.z = Math.sin(k * Math.PI) * (to < from ? 0.16 : -0.16); }, (t) => t); squash.v = -3.4; } }

  /* ---------- one payment ---------- */
  const jolt = spring(0, 210, 9), tell = (state) => stage.tell('state', state);
  let busy = false, spun = 0; tell(paid ? 'done' : 'ready');
  async function pay() {
    if (busy) { jolt.v += 1.3; if (calm === 1) tell('still'); return; }
    busy = true; tell('tapped');
    if (paid) { // the old receipt is torn off, and the callback goes home
      pin(false); hop(STAY[0], AWAY, 6).then(() => { if (busy) caller.visible = calm === 2; });
      await stage.tween(0.5, (k) => { roll.position.set(k * 1.5, 1.6 + Math.sin(k * 2.4) * 0.35 - k * k * 3, 0.06 + k * 2.2); roll.rotation.set(k * 1.2, k * 0.8, -k * 1.5); roll.scale.setScalar(1 - smooth((k - 0.7) / 0.3) * 0.999); }, (t) => t); roll.visible = false; calm = 0; face.redraw();
    }
    stage.keep('paid', 1); await stage.tween(0.42, (k) => { near = k; }, ease.inOut); jolt.v -= 1.5; calm = 1; face.redraw(); tell('arrived');
    stage.wait(0.25).then(() => stage.tween(0.6, (k) => { near = 1 - k; }));
    await stage.wait(4.4); await hop(AWAY, STAY[0], 7); pin(true); jolt.v += 1.6;
    calm = 2; face.redraw(); tell('late'); roll.visible = true; roll.position.set(0, 1.6, 0.06); roll.rotation.set(0, 0, 0); roll.scale.setScalar(1);
    await stage.tween(1.5, (k) => { feed(k * LONG); jolt.v += Math.sin(k * 90) * 0.05; }, (t) => (Math.floor(t * 12) + smooth(((t * 12) % 1) * 1.6)) / 12);
    paid = true; busy = false; tell('done');
  }
  const parts = [card, unit]; stage.onTap(() => { if (stage.pick(parts)) pay(); }); stage.onHover(() => { stage.tell('cursor', stage.pointer.inside && stage.pick(parts) ? 'pointer' : 'default'); });
  stage.onSet((name) => { if (name === 'pay') pay(); else if (name === 'frame' || name === 'close') stale = true; });

  /* ---------- framing, and every frame ---------- */
  const eye = { d: 14 }, v = new THREE.Vector3(), q1 = new THREE.Quaternion(), q2 = new THREE.Quaternion(), e1 = new THREE.Euler();
  q1.setFromEuler(e1.set(...HOME.r)); q2.setFromEuler(e1.set(...TAP.r));
  let close = false, half = 0, stale = true; stage.onResize(() => { stale = true; }); // close: there is little room beside the reader. half: of the name tag's width
  const frame = () => { // how large the reader is and where, as the page has worked it out
    const { w, h } = stage, [u, x, y] = String(stage.get('frame', `${h / 6.2},${w / 2},${h / 2}`)).split(',').map(Number); close = !!+stage.get('close', 0);
    eye.d = h / (2 * Math.tan((camera.fov * Math.PI) / 360) * u); camera.setViewOffset(w, h, w / 2 - x, h / 2 - y, w, h);
    HOME.p[0] = close ? -1.4 : -1.75; STAY[0] = close ? 1.8 : 2.05; spot.set(STAY[0], close ? 1.12 : 1.42, STAY[2]); Object.assign(late.style, { padding: close ? '4.5px 10px' : '4.5px 12px', fontSize: close ? '13px' : '14px' }); half = tag.dx = 0; if (paid && !busy) caller.position.set(STAY[0], 0, STAY[2]);
  };
  stage.onFrame((dt, time) => {
    if (stale) { stale = false; frame(); }
    const px = stage.pointer.sx, py = stage.pointer.sy; rock.rotation.x = -jolt.step(dt) * 0.09; rock.rotation.z = jolt.x * 0.03;
    const s = squash.step(dt); body.scale.set(1 / Math.sqrt(Math.max(0.4, s)), s, 1 / Math.sqrt(Math.max(0.4, s)));
    v.set(lerp(HOME.p[0], TAP.p[0], near), lerp(HOME.p[1], TAP.p[1], near) + Math.sin(near * Math.PI) * 0.35 + Math.sin(time * 1.1) * 0.05 * (1 - near), lerp(HOME.p[2], TAP.p[2], near) + Math.sin(near * Math.PI) * 0.4); card.position.copy(v); card.quaternion.slerpQuaternions(q1, q2, near); slip.rotation.set(0, Math.sin(time * 0.8) * 0.1 * (1 - near), 0);
    lamps.forEach((m, i) => { const on = calm === 2 || (calm === 1 && Math.floor(time * 1.6) % 4 === i); m.material.color.lerp(on ? ON : OFF, 1 - Math.exp(-9 * dt)); });
    if (calm === 1 && (spun -= dt) < 0) { spun = 0.05; turnAt = time * 1.7; face.redraw(); } // slow on purpose
    const az = 0.16 + px * 0.14, up = 0.24 + py * 0.06; camera.position.set(Math.sin(az) * eye.d * Math.cos(up), 2.05 + Math.sin(up) * eye.d, Math.cos(az) * eye.d * Math.cos(up)); camera.lookAt(0.12, 2.05, 0);
    if (calm === 2) { half ||= late.offsetWidth / 2; camera.updateMatrixWorld(); tag.dx = Math.min(close ? Infinity : 0, stage.w - 4 - half - stage.project(spot).x); } // whole at any width. Close by, as far from the reader as the window lets it be
  });
}
