// The Bluetooth chapter. Three scenes, one for each of its windows: a toy wall charger on a first date with a phone ("pair"),
// a toy for each design note ("pair/notes"), and two roads ("pair/flows").
//
// The page sets on "pair":
//   poster         0 | 1: a wide window, where the scene has the whole first screen and the words stand on it at the left
//   headline       "right,bottom right,bottom": each of the headline's lines, in px from the window's top left. It is behind the 3D
//   press          "main" | "cut" | "again": one of the three keys was pressed
//   catch          1 each time the key that lies over Pip is pressed
//   linked         "" when the page starts anew, and they part. Else it is the scene's own, to be built linked again
// The page hears from "pair":
//   state   "idle" | "pairing" | "ready" | "broken"
//   step    "-1".."5"          the step they are at
//   line    "<word>" | "<word>,<commands waiting>"   what is going on, for the line over the keys. PairCopy.line has the words
//   cursor  "pointer" | "default"
//   pip     as in top.js
// The page sets on "pair/notes":
//   slots   "x,y,w,h x,y,w,h ...": the places of the six toys, in the order of `make`, in px from the window's top left
// The page sets on "pair/flows":
//   spots0, spots1   the same for the five stops of each road
//   wide             0 | 1: the roads run across the page, not down a list
//   stop0, stop1     0..4: the stop that was picked. The driver goes there and stays
//   over             "road,stop" | "": the words of this stop are under the mouse
// The page hears from "pair/flows":
//   pick    "road,stop"        a prop was tapped
//   cursor  "pointer" | "default"
import { wires } from './pair-wires.js';

/* Shapes the kit doesn't have, shared by the scenes below. */
function shapes(K) {
  const { THREE, C, mat, mesh, puck, cyl, lerp, smooth } = K, V = (x = 0, y = 0, z = 0) => new THREE.Vector3(x, y, z);
  const SHELL = '#FBFBF8', FACE = '#15161B', DARK = '#0B0C0F', RUBBER = '#26282F', COBALT = '#0F3CEE', BUTTER = C.butter;
  const _a = V(), _b = V(), _c = V(), _n = V();
  /** Makes every triangle face the way its normals point. */
  function finish(pos, nor, idx) {
    const at = (arr, i, v) => v.set(arr[i * 3], arr[i * 3 + 1], arr[i * 3 + 2]);
    for (let i = 0; i < idx.length; i += 3) {
      at(pos, idx[i], _a); at(pos, idx[i + 1], _b); at(pos, idx[i + 2], _c); _b.sub(_a); _c.sub(_a); _b.cross(_c);
      at(nor, idx[i], _n); at(nor, idx[i + 1], _a); _n.add(_a); at(nor, idx[i + 2], _a); _n.add(_a);
      if (_b.dot(_n) < 0) { const t = idx[i + 1]; idx[i + 1] = idx[i + 2]; idx[i + 2] = t; }
    }
    const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3)); g.setAttribute('normal', new THREE.Float32BufferAttribute(nor, 3)); g.setIndex(idx); return g;
  }
  /** Sweeps profile rows [offset out, z, normal out, normal z] around a closed outline [x, y, nx, ny]. */
  function skin(outline, rows, capBack = true, capFront = true) {
    const pos = [], nor = [], idx = [], n = outline.length;
    for (const [o, z, a, b] of rows) for (const [x, y, nx, ny] of outline) { pos.push(x + nx * o, y + ny * o, z); nor.push(nx * a, ny * a, b); }
    for (let r = 0; r < rows.length - 1; r++) for (let i = 0; i < n; i++) { const j = (i + 1) % n, p = r * n; idx.push(p + i, p + j, p + n + i, p + j, p + n + j, p + n + i); }
    const cap = (r, s) => { const c = pos.length / 3; pos.push(0, 0, rows[r][1]); nor.push(0, 0, s); for (let i = 0; i < n; i++) { const [x, y, nx, ny] = outline[i], o = rows[r][0]; pos.push(x + nx * o, y + ny * o, rows[r][1]); nor.push(0, 0, s); } for (let i = 0; i < n; i++) idx.push(c, c + 1 + i, c + 1 + (i + 1) % n); };
    if (capBack) cap(0, -1); if (capFront) cap(rows.length - 1, 1);
    return finish(pos, nor, idx);
  }
  const roundOutline = (w, h, r, n = 12) => [[1, 1], [-1, 1], [-1, -1], [1, -1]].flatMap(([sx, sy], q) => Array.from({ length: n + 1 }, (_, k) => { const a = (q + k / n) * Math.PI / 2; return [sx * (w / 2 - r) + Math.cos(a) * r, sy * (h / 2 - r) + Math.sin(a) * r, Math.cos(a), Math.sin(a)]; }));
  /** A Type 2 profile: a circle with its top cut flat. */
  const typeTwo = (R, flat = 0.62, n = 72) => {
    const p = Array.from({ length: n }, (_, i) => { const a = (i / n) * Math.PI * 2, s = Math.sin(a), k = s > 0 ? 1 / Math.pow(1 + Math.pow(s / flat, 16), 1 / 16) : 1; return [Math.cos(a) * R * k, s * R * k]; });
    return p.map(([x, y], i) => { const a = p[(i + n - 1) % n], b = p[(i + 1) % n]; const tx = b[0] - a[0], ty = b[1] - a[1], l = Math.hypot(tx, ty); return [x, y, ty / l, -tx / l]; });
  };
  const bevelRows = (t, e, m = 7) => { const r = []; for (let i = 0; i <= m; i++) { const a = -Math.PI / 2 + (i / m) * Math.PI / 2; r.push([Math.cos(a) * e, -(t / 2 - e) + Math.sin(a) * e, Math.cos(a), Math.sin(a)]); } for (let i = 0; i <= m; i++) { const a = (i / m) * Math.PI / 2; r.push([Math.cos(a) * e, (t / 2 - e) + Math.sin(a) * e, Math.cos(a), Math.sin(a)]); } return r; };
  /** A pebble-edged block facing +z: smooth all the way round, however big the edge radius. */
  const pebble = (w, h, t, r, e, m, o = {}) => mesh(skin(roundOutline(w - 2 * e, h - 2 * e, Math.max(0.01, r - e), o.lo ? 2 : r > 0.3 ? 12 : 6), bevelRows(t, e, o.lo ? 2 : e > 0.07 ? 7 : 3)), m, o);
  /** The same, lying down: w along x, d along z, t tall. */
  const tray = (w, d, t, r, e, m, o = {}) => { const k = pebble(w, d, t, r, e, m, o); k.geometry.rotateX(-Math.PI / 2); return k; };
  /** A smooth tube whose thickness changes along the way: rows are [x, y, z, radius]. */
  function sweep(rows, m, { seg = 40, rad = 26, sx = 1, side = [1, 0, 0], o = {} } = {}) {
    const c = new THREE.CatmullRomCurve3(rows.map((r) => V(r[0], r[1], r[2]))), k = rows.length - 1, pos = [], idx = [], p = V(), t = V(), u = V(), s = V(), up = V(...side);
    for (let i = 0; i <= seg; i++) {
      const f = i / seg, q = Math.min(k - 1, Math.floor(f * k)), r = lerp(rows[q][3], rows[q + 1][3], smooth(f * k - q));
      c.getPoint(f, p); c.getTangent(f, t); u.crossVectors(t, up).normalize(); s.crossVectors(u, t);
      for (let j = 0; j < rad; j++) { const a = (j / rad) * Math.PI * 2, x = Math.cos(a) * r * sx, y = Math.sin(a) * r; pos.push(p.x + s.x * x + u.x * y, p.y + s.y * x + u.y * y, p.z + s.z * x + u.z * y); }
    }
    for (let i = 0; i < seg; i++) for (let j = 0; j < rad; j++) { const a = i * rad + j, b = i * rad + (j + 1) % rad; idx.push(a, b, a + rad, b, b + rad, a + rad); }
    for (const e of [0, seg]) { const ce = pos.length / 3, q = c.getPoint(e / seg); pos.push(q.x, q.y, q.z); for (let j = 0; j < rad; j++) { const a = e * rad + j, b = e * rad + (j + 1) % rad; if (e) idx.push(ce, a, b); else idx.push(ce, b, a); } }
    const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3)); g.setIndex(idx); g.computeVertexNormals();
    // Wind outward: compare with the direction away from the spine.
    c.getPoint(0.5, p); const mid = Math.floor(seg / 2) * rad; _a.fromBufferAttribute(g.attributes.position, mid).sub(p); _n.fromBufferAttribute(g.attributes.normal, mid);
    if (_a.dot(_n) < 0) { for (let i = 0; i < idx.length; i += 3) { const x = idx[i]; idx[i] = idx[i + 1]; idx[i + 1] = x; } g.setIndex(idx); g.computeVertexNormals(); }
    return mesh(g, m, o);
  }
  /** Welds a group's meshes into one mesh per finish, keeping each part's colour. */
  function bake(group, { cast = true } = {}) {
    group.updateMatrixWorld(true); const inv = group.matrixWorld.clone().invert(), bins = new Map(), M = new THREE.Matrix4(), N = new THREE.Matrix3();
    group.traverse((m) => {
      if (!m.isMesh) return; const a = m.material, key = `${a.roughness}|${a.metalness}|${a.clearcoat ?? 0}`;
      if (!bins.has(key)) bins.set(key, { pos: [], nor: [], col: [], idx: [], a }); const b = bins.get(key), base = b.pos.length / 3, P = m.geometry.attributes.position, Q = m.geometry.attributes.normal;
      M.multiplyMatrices(inv, m.matrixWorld); N.getNormalMatrix(M);
      for (let i = 0; i < P.count; i++) { _a.fromBufferAttribute(P, i).applyMatrix4(M); _n.fromBufferAttribute(Q, i).applyMatrix3(N).normalize(); b.pos.push(_a.x, _a.y, _a.z); b.nor.push(_n.x, _n.y, _n.z); b.col.push(a.color.r, a.color.g, a.color.b); }
      const I = m.geometry.index; if (I) for (let i = 0; i < I.count; i++) b.idx.push(base + I.getX(i)); else for (let i = 0; i < P.count; i++) b.idx.push(base + i);
    });
    const out = new THREE.Group();
    for (const { pos, nor, col, idx, a } of bins.values()) {
      const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3)); g.setAttribute('normal', new THREE.Float32BufferAttribute(nor, 3)); g.setAttribute('color', new THREE.Float32BufferAttribute(col, 3)); g.setIndex(idx);
      const o = { vertexColors: true, roughness: a.roughness };
      out.add(mesh(g, a.metalness > 0.5 ? mat.metal('#ffffff', o) : a.clearcoat ? mat.plastic('#ffffff', { ...o, clearcoat: a.clearcoat }) : mat.matte('#ffffff', o), { cast }));
    }
    return out;
  }
  const white = mat.plastic(SHELL), cobalt = mat.plastic(COBALT, { roughness: 0.5, clearcoat: 0.3 }), ink = mat.plastic(FACE, { roughness: 0.3 }), dark = mat.plastic(DARK, { roughness: 0.3 }), butter = mat.plastic('#FFCB3D'), rubber = mat.rubber(RUBBER), steel = mat.metal('#D9DCE0');
  const screw = (x, y, z, r = 0.05) => { const g = new THREE.Group(); g.add(puck(r, 0.03, 0.01, steel, { seg: 20 }), cyl(r * 0.5, r * 0.5, 0.012, dark, { seg: 6, at: [0, 0.012, 0] })); g.position.set(x, y, z); return g; };
  const faceZ = (o) => { o.rotation.x = Math.PI / 2; return o; };

  const own = { V, SHELL, FACE, DARK, RUBBER, COBALT, BUTTER, skin, roundOutline, typeTwo, bevelRows, pebble, tray, sweep, bake, white, cobalt, ink, dark, butter, rubber, steel, screw, faceZ };
  return { ...own, ...wires(K, own) };
}

export default async function (stage, K) {
  const { THREE, C, mat, mesh, box, puck, ball, cyl, pill, icon, phone, studio, canvasTex, sheen, FONT, spring, clamp, lerp, smooth, damp, ease, reduced } = K;
  const { V, SHELL, FACE, DARK, RUBBER, COBALT, BUTTER, skin, roundOutline, typeTwo, bevelRows, pebble, tray, sweep, bake, white, cobalt, ink, dark, butter, rubber, steel, screw, faceZ, parcel, boot, outlet, OUT, cable } = shapes(K);
  const { scene, camera } = stage;

  const { floor } = studio(stage, { area: 12, floor: 0, shade: '#2c5f97', opacity: 0.42, key: 3, env: 0.62, blur: 9, from: [-4, 8.5, 6.5] }); floor.scale.set(0.3, 0.2, 1); // no shadow map beyond this

  /* ---------- the charger ---------- */
  const charger = new THREE.Group(), cb = new THREE.Group(); scene.add(charger);
  const BY = 2.36, FZ = 0.54; // body centre height, front face z
  {
    // foot
    cb.add(tray(1.5, 1.66, 0.1, 0.36, 0.03, rubber, { at: [0, 0.05, 0.05] }), tray(1.72, 1.9, 0.24, 0.46, 0.09, cobalt, { at: [0, 0.2, 0.05] }), tray(1.42, 0.96, 0.12, 0.3, 0.05, cobalt, { at: [0, 0.35, -0.08] }));
    for (const [x, z] of [[-0.6, 0.74], [0.6, 0.74], [-0.6, -0.68], [0.6, -0.68]]) cb.add(screw(x, 0.33, z, 0.075));
    // post, with cooling slots
    cb.add(pebble(1.16, 1.4, 0.56, 0.24, 0.08, cobalt, { at: [0, 0.9, -0.12] }));
    for (let i = 0; i < 3; i++) cb.add(pebble(0.72, 0.075, 0.04, 0.037, 0.015, dark, { at: [0, 0.47 + i * 0.11, 0.16] }));
    await stage.rest();
    // body: back shell, seam, front shell
    cb.add(pebble(2.42, 3.3, 0.52, 0.7, 0.16, cobalt, { at: [0, BY, -0.3] }), pebble(2.36, 3.24, 0.3, 0.68, 0.02, dark, { at: [0, BY, -0.02] }), pebble(2.5, 3.38, 0.56, 0.74, 0.2, white, { at: [0, BY, 0.2] }));
    // face
    cb.add(pebble(2.06, 2.94, 0.06, 0.56, 0.025, mat.plastic('#D4D7DA'), { at: [0, BY, 0.475] }), pebble(1.98, 2.86, 0.1, 0.53, 0.04, ink, { at: [0, BY, 0.49] }));
    // the ring's channel and the raised display drum inside it
    const lathe = (pts, m, at) => { const g = new THREE.LatheGeometry(pts.map(([x, y]) => new THREE.Vector2(x, y)), 72); return faceZ(mesh(g, m, { at })); };
    const RY = BY + 0.52;
    cb.add(lathe([[0.86, 0], [0.865, 0.03], [0.85, 0.05], [0.83, 0.05], [0.815, 0.03], [0.815, 0.004], [0.58, 0.004], [0.575, 0.05], [0.56, 0.07], [0.53, 0.075], [0, 0.075]], dark, [0, RY, FZ - 0.002]));
    await stage.rest();
    // the Type 2 inlet
    const SY = BY - 0.88;
    cb.add(lathe([[0.5, 0], [0.5, 0.06], [0.47, 0.1], [0.43, 0.1], [0.405, 0.07], [0.4, 0.0], [0, 0.0]], cobalt, [0, SY, FZ - 0.002]), faceZ(mesh(new THREE.CircleGeometry(0.4, 48).rotateX(-Math.PI / 2), dark, { at: [0, SY, FZ + 0.004] })));
    const plug = mesh(skin(typeTwo(0.27), [[0, 0, 1, 0], [0, 0.08, 1, 0], [-0.02, 0.1, 0.6, 0.8], [-0.03, 0.102, 0, 1]]), mat.plastic('#3A3D47'), { at: [0, SY, FZ] }); cb.add(plug);
    for (const [x, y, r] of PINS) { cb.add(faceZ(cyl(r * 0.27, r * 0.27, 0.02, dark, { seg: 18, at: [x * 0.27, SY + y * 0.27, FZ + 0.1] }))); }
    // a bolt on one side of the inlet, a speaker on the other
    const bolt = icon('M13 2L4 14h6l-1 8 9-12h-6z', { size: 0.34, depth: 0.12, bevel: 0.05, material: butter }); bolt.position.set(-0.72, SY, FZ + 0.02); cb.add(bolt);
    for (let i = 0; i < 9; i++) cb.add(faceZ(cyl(0.026, 0.026, 0.02, mat.plastic('#4A4E59'), { seg: 14, at: [0.72 + ((i % 3) - 1) * 0.1, SY + (Math.floor(i / 3) - 1) * 0.1, FZ] })));
    // side vents, cable gland, hook with a spare loop of cable
    for (const s of [-1, 1]) for (let i = 0; i < 5; i++) cb.add(box(0.05, 0.5, 0.07, 0.025, rubber, { at: [s * 1.205, BY + 0.55, -0.5 + i * 0.1 + 0.02] }));
    cb.add(puck(0.2, 0.2, 0.05, rubber, { at: [0.86, BY - 1.66, 0.12] }), puck(0.15, 0.16, 0.05, rubber, { at: [0.86, BY - 1.78, 0.12] }), outlet());
    // antenna socket
    cb.add(cyl(0.13, 0.17, 0.14, rubber, { at: [-0.62, BY + 1.72, -0.05] }));
  }
  await stage.rest();
  charger.add(bake(cb));

  await stage.rest();
  /* ---------- lamp ring: 60 lenses, six arcs, one per step ---------- */
  const RING = V(0, BY + 0.52, FZ + 0.03), LED = 60;
  const leds = new THREE.InstancedMesh(skin(roundOutline(0.034, 0.156, 0.016, 3), bevelRows(0.04, 0.012, 2)), new THREE.MeshBasicMaterial({ toneMapped: false }), LED);
  { const m = new THREE.Object3D(); for (let i = 0; i < LED; i++) { const a = -((i + 1) / LED) * Math.PI * 2 + Math.PI / 2; m.position.set(RING.x + Math.cos(a) * 0.7, RING.y + Math.sin(a) * 0.7, RING.z); m.rotation.z = a - Math.PI / 2; m.updateMatrix(); leds.setMatrixAt(i, m.matrix); leds.setColorAt(i, new THREE.Color('#2B2E38')); } }
  const halo = mesh(new THREE.CircleGeometry(1.15, 48), new THREE.MeshBasicMaterial({ transparent: true, depthWrite: false, blending: THREE.AdditiveBlending, toneMapped: false, opacity: 0.4, map: canvasTex(256, 256, (g) => { const r = g.createRadialGradient(128, 128, 40, 128, 128, 126); r.addColorStop(0, '#000'); r.addColorStop(0.34, '#777'); r.addColorStop(0.44, '#ddd'); r.addColorStop(0.58, '#666'); r.addColorStop(0.8, '#111'); r.addColorStop(1, '#000'); g.fillStyle = r; g.fillRect(0, 0, 256, 256); }) }), { cast: false, receive: false, at: [RING.x, RING.y, FZ + 0.012] });
  halo.scale.setScalar(0.84); charger.add(leds, halo);
  const faceTex = canvasTex(512, 512), face = mesh(new THREE.CircleGeometry(0.515, 56), new THREE.MeshBasicMaterial({ map: faceTex, toneMapped: false }), { cast: false, receive: false, at: [RING.x, RING.y, FZ + 0.0755] });
  charger.add(face, mesh(face.geometry, sheen(), { cast: false, receive: false, at: [RING.x, RING.y, FZ + 0.077] }));

  /* ---------- antenna ---------- */
  const antenna = new THREE.Group(); { const a = new THREE.Group(); a.add(cyl(0.05, 0.065, 0.3, rubber, { at: [0, 0.13, 0], seg: 20 }), ball(0.125, butter, { at: [0, 0.32, 0] })); antenna.add(bake(a)); antenna.position.set(-0.62, BY + 1.78, -0.05); charger.add(antenna); }
  /** Radio arcs in plastic: ((o)). They pop in and out one after another. */
  const waves = (parent, at, sides, base, step, m) => [0, 1, 2].map((i) => { const g = new THREE.Group(); g.position.set(...at); for (const s of sides) { const r = base + i * step, sp = 0.62; const pts = Array.from({ length: 9 }, (_, k) => { const a = (s > 0 ? 0 : Math.PI) + lerp(-sp, sp, k / 8); return [Math.cos(a) * r, Math.sin(a) * r, 0, 0.042 + (k > 0 && k < 8 ? 0.004 : 0)]; }); const w = sweep(pts, m, { seg: 22, rad: 12, side: [0, 0, 1] }); g.add(w); for (const e of [0, 8]) g.add(mesh(new THREE.SphereGeometry(0.043, 12, 8), m, { at: pts[e].slice(0, 3) })); } const b = bake(g, { cast: true }); b.position.copy(g.position); b.scale.setScalar(0.001); parent.add(b); return { g: b, s: spring(0, 260, 15) }; });
  let airy = 1; // how large the charger's are, less where there is no room above it
  const airC = waves(antenna, [0, 0.32, 0], [-1, 1], 0.23, 0.115, cobalt);

  await stage.rest();
  /* ---------- the phone in its dock ---------- */
  const dock = new THREE.Group(), PH = 1.16; scene.add(dock);
  {
    const d = new THREE.Group();
    d.add(tray(1.66, 1.56, 0.08, 0.32, 0.02, rubber, { at: [0, 0.04, 0.14] }), tray(1.86, 1.76, 0.26, 0.42, 0.09, cobalt, { at: [0, 0.2, 0.14] }), tray(1.5, 0.66, 0.3, 0.2, 0.09, cobalt, { at: [0, 0.42, -0.2] }), box(1.22, 0.05, 0.2, 0.02, dark, { at: [0, 0.565, -0.14] }));
    for (let i = 0; i < 4; i++) d.add(tray(0.34, 0.34, 0.03, 0.09, 0.012, mat.plastic('#1733BE'), { at: [-0.6 + i * 0.4, 0.328, 0.62] }));
    dock.add(bake(d));
  }
  const phoneTex = canvasTex(448, 1000), tilt = new THREE.Group(), ph = phone({ screen: phoneTex, color: BUTTER, frame: '#F2B01C' }); tilt.add(ph); ph.position.y = K.PHONE.h / 2; tilt.scale.setScalar(PH); tilt.position.set(0, 0.5, -0.14); tilt.rotation.x = -0.12; dock.add(tilt);
  const lampMat = K.mat.glow('#3D4250'), lamp = mesh(skin(roundOutline(0.2, 0.05, 0.025), bevelRows(0.04, 0.012)), lampMat, { cast: false, at: [0, 0.44, 0.135] }); dock.add(lamp);
  const airP = waves(tilt, [0.5, K.PHONE.h - 0.12, 0], [1], 0.3, 0.19, butter);

  await stage.rest();
  /* ---------- connector and its floor holster ---------- */
  const conn = new THREE.Group();
  {
    const g = new THREE.Group(), shell = typeTwo(0.36);
    g.add(mesh(skin(shell, [[0, 0.5, 1, 0], [0, 0.03, 1, 0], [-0.012, 0.008, 0.7, -0.7], [-0.03, 0, 0, -1], [-0.045, 0, 0, -1], [-0.06, 0.01, -0.7, -0.7], [-0.066, 0.03, -1, 0], [-0.066, 0.3, -1, 0]], false, false), ink));
    g.add(mesh(skin(typeTwo(0.3), [[0, 0.3, 0, -1], [0, 0.32, 0, -1]]), mat.plastic('#3A3D47')));
    for (const [x, y, r] of PINS) { const R = r * 0.27; g.add(faceZ(cyl(R * 1.25, R * 1.25, 0.16, dark, { seg: 20, at: [x * 0.27, y * 0.27, 0.23] })), faceZ(cyl(R * 0.62, R * 0.62, 0.18, mat.metal('#F0C66B'), { seg: 16, at: [x * 0.27, y * 0.27, 0.225] }))); }
    // collar, handle, latch, strain relief
    g.add(mesh(skin(typeTwo(0.4), [[-0.05, 0.4, 0, -1], [-0.02, 0.405, 0.6, -0.8], [0, 0.43, 1, 0], [0, 0.56, 1, 0], [-0.02, 0.585, 0.6, 0.8], [-0.06, 0.59, 0, 1]]), cobalt));
    g.add(sweep([[0, 0, 0.52, 0.36], [0, 0.0, 0.72, 0.34], [0, -0.01, 0.95, 0.265], [0, -0.09, 1.2, 0.21], [0, -0.28, 1.43, 0.2], [0, -0.53, 1.58, 0.195], [0, -0.74, 1.65, 0.17]], white, { seg: 44, rad: 30 }));
    g.add(sweep([[0, -0.2, 1.44, 0.12], [0, -0.42, 1.62, 0.13], [0, -0.62, 1.71, 0.12]], cobalt, { seg: 16, rad: 18, o: { at: [0, 0.03, 0.025] } }));
    g.add(pebble(0.2, 0.3, 0.12, 0.09, 0.04, butter, { at: [0, 0.34, 0.76], rot: [-Math.PI / 2 - 0.12, 0, 0] }));
    g.add(boot());
    conn.add(bake(g)); scene.add(conn);
  }
  const cradle = new THREE.Group(); { const g = new THREE.Group(); g.add(puck(0.46, 0.14, 0.05, cobalt, { at: [0, 0.09, 0] }), puck(0.42, 0.05, 0.02, rubber, { at: [0, 0.025, 0] }), puck(0.24, 0.1, 0.04, cobalt, { at: [0, 0.18, 0] }), cyl(0.1, 0.13, 0.62, white, { at: [0, 0.46, 0], seg: 28 }), puck(0.15, 0.14, 0.04, rubber, { at: [0, 0.76, 0] })); g.add(sweep([[-0.45, 1.32, 0, 0.075], [-0.46, 1.1, 0, 0.08], [-0.3, 0.86, 0, 0.09], [0, 0.8, 0, 0.1], [0.3, 0.86, 0, 0.09], [0.46, 1.1, 0, 0.08], [0.45, 1.32, 0, 0.075]], cobalt, { seg: 40, rad: 16, side: [0, 0, 1] })); for (const s of [-1, 1]) g.add(ball(0.095, butter, { at: [s * 0.45, 1.34, 0] })); cradle.add(bake(g)); scene.add(cradle); }

  await stage.rest();
  const rope = cable(scene, butter);

  await stage.rest();
  /* ---------- link beads: scattered on the floor until there is a link ---------- */
  const BEADS = 17, link = { p0: V(), p1: V(), p2: V(), p3: V() };
  const bez = (t, v) => { const m = 1 - t; return v.set(0, 0, 0).addScaledVector(link.p0, m * m * m).addScaledVector(link.p1, 3 * m * m * t).addScaledVector(link.p2, 3 * m * t * t).addScaledVector(link.p3, t * t * t); };
  // Even spacing along the arc: a small table from distance to curve parameter.
  const LUT = new Float32Array(65); const measure = () => { const n = 160, at_ = [0], a = V(), b = V(); bez(0, a); for (let i = 1; i <= n; i++) { bez(i / n, b); at_.push(at_[i - 1] + a.distanceTo(b)); a.copy(b); } for (let i = 0, j = 0; i <= 64; i++) { const want = (at_[n] * i) / 64; while (j < n - 1 && at_[j + 1] < want) j++; LUT[i] = (j + clamp((want - at_[j]) / (at_[j + 1] - at_[j]))) / n; } };
  const along = (t, v) => { const x = clamp(t) * 64, i = Math.min(63, Math.floor(x)); return bez(lerp(LUT[i], LUT[i + 1], x - i), v); };
  const beads = new THREE.InstancedMesh(new THREE.SphereGeometry(0.075, 20, 14), mat.plastic('#ffffff'), BEADS); beads.castShadow = true; beads.frustumCulled = false; scene.add(beads);
  const bead = Array.from({ length: BEADS }, (_, i) => ({ p: V(), v: V(), t: (i + 0.5) / BEADS, up: false, delay: 0, k: 1 }));
  bead.forEach((b, i) => beads.setColorAt(i, new THREE.Color(i % 3 === 1 ? COBALT : i % 3 === 2 ? BUTTER : '#FFFFFF')));
  let beadsLive = true; const RB = 0.075;

  /* ---------- packets ---------- */
  const keyShape = () => { const g = new THREE.Group(), m = butter; g.add(mesh(new THREE.TorusGeometry(0.15, 0.058, 16, 40), m, { at: [-0.18, 0, 0] }), pill(0.052, 0.34, m, { at: [0.17, 0, 0], rot: [0, 0, Math.PI / 2] }), box(0.08, 0.15, 0.09, 0.03, m, { at: [0.33, -0.09, 0] }), box(0.08, 0.11, 0.09, 0.03, m, { at: [0.2, -0.07, 0] })); return bake(g); };
  const pack = (o, kind) => { o.visible = false; scene.add(o); return { o, kind, busy: false, fall: null }; };
  const packs = [...Array.from({ length: 6 }, (_, i) => pack(parcel(BUTTER, C.ink, i % 2 === 0), 'out')), ...Array.from({ length: 4 }, () => pack(parcel(COBALT, C.white), 'in')), pack(keyShape(), 'key')];
  const take = (kind) => { const p = packs.find((x) => x.kind === kind && !x.busy); if (!p) return null; p.busy = true; p.fall = null; p.o.visible = true; p.o.scale.setScalar(0.001); p.o.rotation.set(0, 0, 0); return p; };
  const give = (p) => { p.busy = false; p.fall = null; p.o.visible = false; p.t = undefined; };

  await stage.rest();
  /* ---------- where things stand ---------- */
  const TOP = BY + 1.69, SPOT_X = [0.36, -0.02, 0.2], SPOTS = SPOT_X.map(() => V());
  const rest = { p: V(), q: new THREE.Quaternion() }, near = { p: V(), q: new THREE.Quaternion() }, home = { p: V(), q: new THREE.Quaternion() }, O = new THREE.Object3D();
  const CS = 0.9; conn.scale.setScalar(CS);
  const tail = V(0, -0.94, 1.692).multiplyScalar(CS), tailDir = V(0, -0.977, 0.213).normalize(); // inside the gun's sleeve
  let laid = '', turnC0 = 0, built = false, stand = null, settling = null;
  /** Where the cable leaves the charger. */
  const outside = () => { charger.localToWorld(rope.a.copy(OUT.at)); rope.ad.copy(OUT.way).applyQuaternion(charger.quaternion); };
  /** Lets the cable come to rest, piece by piece: first with the gun in its cradle, which it will come back to, then with the gun where it is. */
  function* settle() {
    for (const home of plugged ? [0, 1] : [0]) {
      setConn(home); stand.off = home === 1 && laid === 'tall'; const { a, b, ad, bd } = rope;
      rope.lay([a.clone(), a.clone().addScaledVector(ad, 0.3), V(a.x + 0.2, 0.2, a.z + 0.9), V((a.x + b.x) / 2, 0.2, Math.max(a.z, b.z) + 1.05), b.clone().addScaledVector(bd, 0.45).setY(0.22), b.clone()]);
      for (let i = 0; i < 6; i++) { rope.run(60); yield; } if (!home) rope.keep();
    }
    rope.draw(); rope.wake();
  }
  /** How the link goes from the phone to the charger; `bow` is how high it swings, 1 when nothing is in the way. */
  function arch(bow) {
    const span = link.p3.x - link.p0.x, wide = laid === 'wide';
    if (wide) { link.p1.copy(link.p0).add(V(span * 0.3, 0.75 * bow, 0.2)); link.p2.copy(link.p3).add(V(-span * 0.45, 0.5 * bow, 0.5)); }
    else { link.p1.copy(link.p0).add(V(-0.12, 0.75 * bow, 0.05)); link.p2.copy(link.p3).add(V(-0.75, 0.45 * bow, 0.35)); }
    measure();
  }
  function arrange(kind) {
    if (laid === kind) return; laid = kind; const wide = kind === 'wide';
    charger.position.set(wide ? 1.72 : 0.72, 0, wide ? -0.42 : -0.5); turnC0 = wide ? -0.42 : -0.34; charger.rotation.set(0, turnC0, 0); charger.scale.setScalar(1);
    dock.position.set(wide ? -1.62 : -1.02, 0, wide ? 0.2 : 0.75); dock.rotation.set(0, wide ? 0.42 : 0.36, 0); dock.scale.setScalar(wide ? 1 : 0.86);
    cradle.position.set(wide ? 0.12 : 0.1, 0, wide ? 0.95 : 1.1); cradle.rotation.set(0, wide ? -0.5 : -0.4, 0);
    scene.updateMatrixWorld(true); SPOTS.forEach((v, i) => charger.localToWorld(v.set(SPOT_X[i], TOP - 0.74 + Math.sqrt(0.5476 - Math.max(0, SPOT_X[i] - 0.51) ** 2), -0.92)));
    // The connector lies in the cradle showing its pins, or sits square in the inlet.
    O.position.copy(cradle.position).add(V(0, 1.32, 0)); O.up.set(-0.3, 0.55, -0.78); O.lookAt(O.position.clone().add(V(0.64, -0.25, -0.72))); O.up.set(0, 1, 0);
    rest.q.copy(O.quaternion); rest.p.copy(O.position).add(V(0, 0, -0.48 * CS).applyQuaternion(rest.q));
    charger.getWorldQuaternion(home.q); near.q.copy(home.q); home.p.copy(charger.localToWorld(V(0, BY - 0.88, FZ + 0.03))); near.p.copy(charger.localToWorld(V(0, BY - 0.88, FZ + 0.7)));
    ph.localToWorld(wide ? link.p0.set(0.6, K.PHONE.h / 2 - 0.34, 0.05) : link.p0.set(0.1, K.PHONE.h / 2 + 0.12, 0.04)); charger.localToWorld(link.p3.set(-0.74, RING.y + 0.28, FZ + 0.12));
    arch(1);
    outside(); rope.follow();
    rope.clear(); rope.block(charger, 0.86, 0.95, 0.05, 1.4); rope.block(dock, 0.93, 0.88, 0.14, 1.4); stand = rope.block(cradle, 0.4, 0.4, 0, 0.9);
    rope.size(...(wide ? [3.3, 17] : [1.9, 9, 2.03])); settling = settle();
    if (built) for (const _ of settling);
    bead.forEach((b, i) => { if (!b.up) scatter(b, i); }); beadsLive = true;
  }
  const scatter = (b, i) => { const wide = laid === 'wide', a = i * 2.39996, r = 0.16 * Math.sqrt(i + 0.6); b.p.set((wide ? -0.02 : -0.05) + Math.cos(a) * r * (wide ? 1.25 : 0.8), RB, (wide ? 0.55 : 0.5) + Math.sin(a) * r); b.v.set(0, 0, 0); };
  /** 0 is in the cradle, 0..1 is the hop, 1 is home. */
  function setConn(t, push = 1) {
    if (t <= 0) { conn.position.copy(rest.p); conn.quaternion.copy(rest.q); } else if (t >= 1) { conn.position.lerpVectors(near.p, home.p, push); conn.quaternion.copy(home.q); } else { conn.position.lerpVectors(rest.p, near.p, t); conn.position.y += Math.sin(t * Math.PI) * 0.75; conn.position.z += Math.sin(t * Math.PI) * 0.35; conn.quaternion.slerpQuaternions(rest.q, home.q, smooth(t)); }
    rope.b.copy(tail).applyQuaternion(conn.quaternion).add(conn.position); rope.bd.copy(tailDir).applyQuaternion(conn.quaternion); rope.wake();
  }
  let plugged = !!stage.get('linked'); // they were together when the visitor left, so they still are

  /* ---------- two faces ---------- */
  // One set of eyes for both. The charger lights them up on a 19 by 19 LED matrix; the phone draws the same shapes smooth.
  const EYES = {
    open: ['.##.', '####', '####', '####', '####', '.##.'], half: ['####', '####', '####', '.##.'], shut: ['####'], squint: ['####', '####'], small: ['.##.', '####', '####', '.##.'],
    happy: ['.###.', '##.##', '#...#'], yawn: ['#...#', '.###.'], shock: ['.###.', '#...#', '#.#.#', '#.#.#', '#...#', '.###.'], sad: ['...##', '###..', '.....', '.###.', '.###.', '.###.'],
  };
  const DROP = { half: 1, shut: 1, squint: 0.5, small: 1, sad: 0 };
  /** What a face does while it is in a mood: t is how long it has been in it, s points at the other one (-1 left, 1 right). */
  const MOODS = {
    bored(o, t, s) { const u = t % 14.5; o.e = 'half'; if (u < 2.6) { o.x = 2 * s; o.y = 1; } else if (u < 4) { o.x = -2 * s; o.y = -2; } else if (u < 5.2) { o.x = -s; o.y = 2; } else if (u < 5.9) o.y = 1; else if (u < 9.1) { const k = (u - 5.9) / 3.2; o.e = 'yawn'; o.y = -2; o.m = 2.6 * smooth(k / 0.3) * (1 - smooth((k - 0.72) / 0.2)); } else if (u < 9.8) o.e = 'shut'; else if (u < 12.6) { o.x = 2 * s; } else { o.x = 2 * s; o.y = 2; } },
    notice(o, t, s) { if (t < 0.34) o.e = 'shock'; else o.x = 2 * s; },
    gaze(o, t, s) { o.x = t % 3.4 > 2.8 ? s : 2 * s; if (s > 0) o.y = -1; },
    read(o, t) { o.x = (Math.floor(t * 7) % 4) - 2 + (Math.floor(t * 7) % 4 > 1 ? 1 : 0); o.y = 1; },
    glad(o) { o.e = 'happy'; },
    bow(o, t, s) { if (t < 0.85) { o.e = 'shut'; o.y = 1; return; } o.ck = 1; o.e = 'small'; if (t < 1.75) { o.x = -2 * s; o.y = 1; } else { o.x = 2 * s; o.y = 1; } },
    squint(o, t, s) { o.e = 'squint'; o.x = t < 1 ? 2 * s : s; },
    wink(o, t) { if (t > 0.12) o.r = 'happy'; },
    content(o, t, s) { const u = t % 7.4; if (u < 2.6 || u > 6.4) { o.e = 'happy'; o.ck = 1; } else o.x = 2 * s; },
    got(o, t) { o.y = t < 0.16 ? 2 : -1; },
    shock(o) { o.e = 'shock'; },
    sad(o, t, s) { o.e = 'sad'; o.x = 2 * s; o.y = 1; if (t > 0.7) o.tear = 1 + Math.floor(((t - 0.7) % 1.5) * 5); },
    hope(o, t, s) { o.x = 2 * s; o.y = -1; },
  };
  const STILL = { bored: 1, notice: 1, bow: 1, wink: 1, sad: 1.1 }, SHUTS = { open: 1, half: 1, sad: 1, small: 1 };
  const face0 = () => ({ e: 'open', r: null, x: 0, y: 0, ck: 0, m: 0, tear: 0 }), Fc = face0(), Fp = face0(), want = face0();
  const mind = (name, dir) => ({ name, dir, t: 0, gx: 0, gy: 0, blink: 1.4, shut: 0 }), moodC = mind('bored', -1), moodP = mind('gaze', 1);
  const feel = (c, p) => { for (const [m, n] of [[moodC, c], [moodP, p]]) if (n && m.name !== n) { m.name = n; m.t = 0; m.shut = 0; } };
  /** Moves one face on. Returns true when it looks different, so screens are only drawn again when they change. */
  function live(m, F, dt) {
    m.t += dt; want.e = 'open'; want.r = null; want.x = want.y = want.ck = want.m = want.tear = 0; MOODS[m.name](want, reduced ? STILL[m.name] ?? 0.5 : m.t, m.dir);
    // Somebody waving a pointer about is more interesting than being alone.
    if (m.name === 'bored' && stirred > 0 && !want.m) { want.e = 'open'; want.x = Math.round(clamp((stage.pointer.x * stage.w / 2 + stage.w / 2 - seat.x) / 130, -2, 2)); want.y = Math.round(clamp((seat.y - (1 - stage.pointer.y) * stage.h / 2) / -110, -2, 2)); }
    if ((m.blink -= dt) < 0) { m.shut = 0.13; m.blink = 2.1 + ((m.t * 7.3) % 2.4); } m.shut -= dt; if (m.shut > 0 && !reduced && SHUTS[want.e] && !want.r) want.e = 'shut';
    m.gx = damp(m.gx, want.x, 16, dt); m.gy = damp(m.gy, want.y, 16, dt); want.x = Math.round(m.gx); want.y = Math.round(m.gy); want.m = Math.round(want.m * 2) / 2;
    let same = true; for (const k in want) if (F[k] !== want[k]) { same = false; F[k] = want[k]; } return !same;
  }
  let dirtyC = true, dirtyP = true, stirred = 0; const seat = { x: 0, y: 0 };
  function express(dt) {
    if (stirred > 0) { stirred -= dt; charger.localToWorld(v3.copy(RING)).project(camera); seat.x = (v3.x + 1) / 2 * stage.w; seat.y = (1 - v3.y) / 2 * stage.h; }
    if (live(moodC, Fc, dt)) dirtyC = true; if (live(moodP, Fp, dt) && PHONE_EYES[ui.phone]) dirtyP = true;
    if (dirtyC) { dirtyC = false; faceTex.redraw(drawFace); } if (dirtyP) { dirtyP = false; phoneTex.redraw(drawPhone); }
  }
  const PHONE_EYES = { connect: 1, shake: 1, verify: 1, ready: 1, lost: 1 };

  await stage.rest();
  /* ---------- the phone's screen and the charger's display ---------- */
  const LAMPS = [{ c: BUTTER, on: C.ink }, { c: '#8CCBFF', on: C.ink }, { c: C.pink, on: C.ink }, { c: C.white, on: C.ink }]; let lampAt = 0;
  const ui = { phone: 'idle', face: 'idle', p: 0 };
  const rr = (g, x, y, w, h, r, f) => { g.beginPath(); g.roundRect(x, y, w, h, r); g.fillStyle = f; g.fill(); };
  const disc = (g, x, y, r, f) => { g.beginPath(); g.arc(x, y, r, 0, 7); g.fillStyle = f; g.fill(); };
  const stroke = (g, w, c, f) => { g.beginPath(); g.lineWidth = w; g.strokeStyle = c; g.lineCap = g.lineJoin = 'round'; f(); g.stroke(); };
  const text = (g, s, x, y, px, c, font = FONT.display, al = 'center', we = 400) => { g.font = `${we} ${px}px ${font}`; g.fillStyle = c; g.textAlign = al; g.textBaseline = 'middle'; g.fillText(s, x, y); };
  const tick = (g, x, y, s, c, w = s * 0.3) => stroke(g, w, c, () => { g.moveTo(x - s * 0.5, y + s * 0.02); g.lineTo(x - s * 0.12, y + s * 0.4); g.lineTo(x + s * 0.55, y - s * 0.4); });
  const mini = (g, x, y, k, ring = COBALT) => { g.save(); g.translate(x, y); g.scale(k, k); rr(g, -26, 74, 52, 40, 8, COBALT); rr(g, -56, 106, 112, 20, 10, COBALT); rr(g, -62, -84, 124, 168, 38, '#fff'); rr(g, -48, -70, 96, 140, 27, FACE); stroke(g, 9, ring, () => g.arc(0, -22, 28, 0, 7)); disc(g, 0, 38, 14, '#3A3D47'); g.restore(); };
  /** The phone's eyes: the same moods in smooth shapes. u is one LED's worth of size. */
  function eyes(g, cx, cy, u, c, bg) {
    const F = Fp, x0 = cx + F.x * u * 0.8, y0 = cy + F.y * u * 0.8;
    for (const s of [-1, 1]) {
      const x = x0 + s * 3.7 * u, e = s > 0 && F.r ? F.r : F.e;
      if (e === 'happy') stroke(g, 1.5 * u, c, () => { g.moveTo(x - 2 * u, y0 + 1.1 * u); g.quadraticCurveTo(x, y0 - 2.9 * u, x + 2 * u, y0 + 1.1 * u); });
      else if (e === 'shut') rr(g, x - 2.2 * u, y0 + 0.3 * u, 4.4 * u, 1.4 * u, 0.7 * u, c);
      else if (e === 'shock') { disc(g, x, y0, 3.3 * u, c); disc(g, x, y0, 2.1 * u, bg); disc(g, x, y0, 0.95 * u, c); }
      else { const h = e === 'small' ? 4.4 : 6.6; rr(g, x - 2.1 * u, y0 - h * u / 2 + (e === 'small' ? u : 0), 4.2 * u, h * u, 2.1 * u, c); if (e === 'sad') { g.beginPath(); g.moveTo(x - s * -2.6 * u, y0 - 0.1 * u); g.lineTo(x - s * -2.6 * u, y0 - 4 * u); g.lineTo(x - s * 2.6 * u, y0 - 4 * u); g.closePath(); g.fillStyle = bg; g.fill(); } }
      if (F.ck) rr(g, x + s * 1.5 * u - 1.7 * u, y0 + 4.6 * u, 3.4 * u, 1.5 * u, 0.75 * u, '#FF7FA3');
      if (F.tear && s < 0) disc(g, x - 0.8 * u, y0 + (3.4 + F.tear * 0.62) * u, 0.85 * u, C.sky);
    }
  }
  function drawPhone(g, w, h) {
    const s = ui.phone, p = ui.p, L = LAMPS[lampAt], cx = w / 2; let bg = '#F5F5F1', fg = C.ink, title = 'Pair', sub = 'No charger yet';
    if (s === 'scan') { bg = C.sky; title = 'Scan'; sub = 'Nearby chargers'; } if (s === 'connect') { title = 'Connect'; sub = '20 s limit'; } if (s === 'prepare') { title = 'Prepare'; sub = 'Discover, notify'; }
    if (s === 'shake') { bg = C.sky; title = 'Hello'; sub = 'Open the session'; } if (s === 'verify') { title = 'Verify'; sub = 'Charger password'; } if (s === 'ready' || s === 'wait' || s === 'reply') { bg = L.c; fg = L.on; title = s === 'wait' ? 'Sent' : s === 'reply' ? 'Reply' : 'Ready'; sub = s === 'wait' ? 'Waiting for the reply' : s === 'reply' ? 'Typed result' : 'Commands allowed'; }
    if (s === 'lost') { bg = C.persimmon; title = 'Link lost'; sub = 'Disconnect, reset'; } if (s === 'again') { bg = C.persimmon; title = 'Again'; sub = 'Reconnect once'; }
    g.fillStyle = bg; g.fillRect(0, 0, w, h); const cy = 400;
    if (s === 'idle') { disc(g, cx, cy, 168, C.sky); mini(g, cx, cy - 24, 1.12); }
    if (s === 'scan') { for (let i = 3; i >= 0; i--) { const r = ((i + p * 2) % 4) * 62 + 30; g.globalAlpha = 1 - r / 290; stroke(g, 20, COBALT, () => g.arc(cx, cy, r, 0, 7)); } g.globalAlpha = 1; disc(g, cx, cy, 30, C.ink); if (p > 0.55) mini(g, cx + 105, cy - 120, 0.62 * Math.min(1, (p - 0.55) * 9)); }
    if (s === 'connect') { stroke(g, 28, '#DEDFD9', () => g.arc(cx, cy, 158, 0, 7)); stroke(g, 28, COBALT, () => g.arc(cx, cy, 158, -Math.PI / 2, -Math.PI / 2 + Math.PI * 2 * (1 - p * 0.18))); eyes(g, cx, cy, 16, fg, bg); }
    if (s === 'prepare') { for (let i = 0; i < 3; i++) { const on = p > 0.22 + i * 0.16; rr(g, 60, 220 + i * 88, w - 120, 70, 24, on ? C.sky : '#E5E6E0'); if (on) tick(g, w - 106, 255 + i * 88, 34, COBALT, 11); rr(g, 86, 246 + i * 88, [150, 110, 130][i], 18, 9, on ? C.ink : '#BFC1BB'); } const on = p > 0.8; rr(g, 60, 500, w - 120, 88, 28, on ? COBALT : '#E5E6E0'); text(g, 'Notify', 90, 546, 38, on ? '#fff' : '#4C5158', FONT.text, 'left', 700); rr(g, w - 172, 520, 86, 48, 24, on ? BUTTER : '#C6C8C2'); disc(g, w - (on ? 110 : 148), 544, 19, '#fff'); }
    if (s === 'shake') { disc(g, cx, cy, 172, '#fff'); eyes(g, cx, cy - 6, 16, C.ink, '#fff'); }
    if (s === 'verify') { eyes(g, cx, 236, 13, fg, bg); rr(g, 50, 336, w - 100, 120, 36, '#fff'); for (let i = 0; i < 6; i++) disc(g, 100 + i * 49.6, 396, p > 0.1 + i * 0.07 ? 17 : 9, p > 0.1 + i * 0.07 ? C.ink : '#C6C8C2'); if (p > 0.84) { disc(g, cx, 556, 56, COBALT); tick(g, cx, 556, 54, '#fff', 15); } else rr(g, cx - 56, 500, 112, 112, 56, '#E5E6E0'); }
    if (s === 'ready' || s === 'wait' || s === 'reply') { disc(g, cx, cy, 164, C.ink); if (s === 'wait') { for (let i = -1; i < 2; i++) disc(g, cx + i * 66, cy, 21, L.c); } else if (s === 'reply') tick(g, cx, cy, 130, L.c, 34); else eyes(g, cx, cy - 8, 17, L.c, C.ink); if (queue > 0) { rr(g, 74, 600, w - 148, 74, 37, C.ink); text(g, `${queue} waiting`, cx, 639, 38, L.c, FONT.text, 'center', 700); } }
    if (s === 'lost') { disc(g, cx, cy, 164, C.ink); eyes(g, cx, cy - 8, 17, C.persimmon, C.ink); }
    if (s === 'again') { disc(g, cx, cy, 164, C.ink); stroke(g, 28, C.persimmon, () => g.arc(cx, cy, 66, -1.1, 3.9)); g.beginPath(); g.moveTo(cx + 62, cy - 92); g.lineTo(cx + 66, cy - 22); g.lineTo(cx + 2, cy - 52); g.closePath(); g.fillStyle = C.persimmon; g.fill(); }
    const long = title.length > 6; text(g, title, cx, 770, long ? 68 : 92, fg); text(g, sub, cx, 846, 37, fg, FONT.text, 'center', 600);
    rr(g, cx - 70, 958, 140, 10, 5, 'rgba(0,0,0,.35)');
  }
  /** The charger's round display: a 19 by 19 LED matrix with the eyes on it, and under them what is going on. */
  const GRID = 19, cells = new Uint8Array(GRID * GRID), WORDS = { near: 'Here', bell: 'Notify', hello: 'Hello', ready: 'Ready', got: 'Got it', lost: 'No link', reset: 'Reset' };
  function drawFace(g, w) {
    const s = ui.face, F = Fc, L = LAMPS[lampAt], c = w / 2, P = w / GRID, lit = s === 'ready' || s === 'got', bad = s === 'lost' || s === 'reset', bright = lit || bad;
    const bg = lit ? L.c : bad ? C.persimmon : '#0B0C11', fg = bright ? C.ink : s === 'idle' ? '#8CCBFF' : '#fff', unlit = bright ? 'rgba(23,24,28,.11)' : '#20232E', cy = s === 'idle' ? 9.5 : 6.4;
    g.fillStyle = bg; g.fillRect(0, 0, w, w); cells.fill(0);
    const set = (x, y, v) => { if (x >= 0 && x < GRID && y >= 0 && y < GRID) cells[y * GRID + x] = v; };
    for (const side of [0, 1]) {
      const e = side && F.r ? F.r : F.e, m = EYES[e], ew = m[0].length, left = Math.floor(6 - ew / 2), y0 = Math.round(cy - m.length / 2 + (DROP[e] ?? 0) + F.y * (s === 'idle' ? 1 : 0.6));
      for (let j = 0; j < m.length; j++) for (let i = 0; i < ew; i++) if (m[j][i] === '#') set((side ? GRID - 1 - left - i : left + i) + F.x, y0 + j, 1);
      if (F.ck) for (let i = 0; i < 2; i++) set((side ? GRID + 1 - left - i : left - 2 + i) + F.x, y0 + m.length, 2);
    }
    if (F.tear) for (let i = 0; i < 2; i++) if (10 + (F.tear >> 1) + i < 12) set(5 + F.x, 10 + (F.tear >> 1) + i, 3);
    if (F.m > 0.4) for (let y = -3; y <= 3; y++) for (let x = -3; x <= 3; x++) if (x * x * 0.8 + y * y <= F.m * F.m) set(9 + x, 13 + y, 1);
    for (let y = 0; y < GRID; y++) for (let x = 0; x < GRID; x++) {
      const v = cells[y * GRID + x], px = (x + 0.5) * P, py = (y + 0.5) * P; if (Math.hypot(px - c, py - c) > c - 6 || (s !== 'idle' && y > 11 && !v)) continue;
      g.fillStyle = v === 1 ? fg : v === 2 ? (bright ? C.persimmon : C.pink) : v === 3 ? (bright ? '#fff' : C.sky) : unlit; g.beginPath(); g.arc(px, py, v ? P * 0.45 : P * 0.24, 0, 7); g.fill();
    }
    const y = 374; if (WORDS[s]) text(g, WORDS[s], c, y, { bell: 66, lost: 66, near: 86, hello: 82 }[s] ?? 76, fg);
    if (s === 'count') text(g, `${20 - Math.floor(ui.p * 3.99)} s`, c, y, 104, fg); if (s === 'list') for (let i = 0; i < 3; i++) rr(g, c - 138 + i * 98, y - 22, 80, 44, 22, ui.p > 0.22 + i * 0.16 ? BUTTER : '#31343F');
    if (s === 'code') for (let i = 0; i < 6; i++) disc(g, c - 130 + i * 52, y, ui.p > 0.1 + i * 0.07 ? 20 : 10, ui.p > 0.1 + i * 0.07 ? BUTTER : '#4A4E59'); if (s === 'ok') tick(g, c, y, 92, BUTTER, 28);
  }
  const paint = (ph_, f, p = 0) => { ui.phone = ph_ ?? ui.phone; ui.face = f ?? ui.face; ui.p = p; dirtyC = dirtyP = true; };

  /* ---------- motion state ---------- */
  const nodC = spring(0, 150, 9), nodP = spring(0, 150, 9), hopC = spring(0, 220, 11), hopP = spring(0, 220, 11), whip = spring(0, 90, 4), stow = spring(1, 200, 15), hovC = spring(0), hovP = spring(0);
  // Body language: which way each one turns, how far it hangs its head, the antenna's mood, a stretch.
  const turnC = spring(0, 60, 10), turnP = spring(0, 60, 10), lean = spring(0, 60, 9), slump = spring(0, 60, 9), sag = spring(0.2, 70, 6), reach = spring(0, 40, 9); let pose = 0;
  const col = { lamp: new THREE.Color(BUTTER), sky: new THREE.Color('#7CC4FF'), off: new THREE.Color('#2A2D38'), bad: new THREE.Color(C.persimmon), white: new THREE.Color('#ffffff'), k: new THREE.Color(), halo: new THREE.Color() };
  const led = new Float32Array(LED * 3).fill(0.03); let ring = 'idle', done = 0, spin = 0, spinV = 1.6, flash = 0, scanP = false, scanC = true;
  let state = 'idle', epoch = 0, queue = 0, flying = false, at = -1; const waiting = [];

  /* ---------- words and keys ---------- */
  const speak = (word, n) => stage.tell('line', n === undefined ? word : `${word},${n}`);
  // A scene that is taken down while they are together comes back that way.
  const keys = () => { stage.tell('state', state); stage.keep('linked', state === 'ready' ? 1 : ''); };
  const mark = (i) => { at = i; stage.tell('step', i); };
  const pause = (s) => (reduced ? new Promise((r) => setTimeout(r, Math.min(900, 350 + s * 350))) : stage.wait(s));

  /* ---------- packets in the air ---------- */
  const F = V();
  /** Flies a packet along the link; dir 1 is phone to charger. Resolves true if it arrived. */
  async function fly(kind, dir, sec_, my, lane = 0, size = 1, given = null) {
    const p = given ?? take(kind); if (!p) return false; const s0 = given ? p.o.scale.x / 1.2 : 0, from = given ? p.o.position.clone() : null;
    if (reduced) { along(0.5, F); p.o.position.copy(F); p.o.position.z += lane; p.o.scale.setScalar(1.2 * size); p.o.rotation.set(0.3, 0.5, 0); p.t = 0.5; await pause(0.3); if (my === epoch) give(p); return my === epoch; }
    await stage.tween(sec_, (t) => {
      if (my !== epoch || p.fall) return; const u = dir > 0 ? t : 1 - t; along(u, F); F.z += lane; F.y += Math.abs(lane) * Math.sin(t * Math.PI) * 0.8;
      if (from) { const k = smooth(t / 0.2); F.lerpVectors(from, F, k); }
      p.t = u; p.o.position.copy(F); p.o.scale.setScalar(1.2 * size * Math.max(from ? lerp(s0 / size, 1, smooth(t / 0.2)) : smooth(t / 0.12), 0.001) * (1 - 0.96 * smooth((t - 0.9) / 0.1)));
      p.o.rotation.set(Math.sin(t * Math.PI) * 0.5, dir * (0.4 + t * Math.PI * 2), Math.sin(t * Math.PI * 2) * 0.25);
    }, (t) => smooth(t));
    if (my !== epoch) return false; give(p); if (dir > 0) { hopC.v += 1.1; flash = 1; } else hopP.v += 1.3; return true;
  }
  const dropPackets = () => { for (const p of packs) if (p.busy) { if (reduced) { give(p); continue; } p.fall = { v: V((Math.random() - 0.5) * 1.6, 1.2, 0.5 + Math.random()), life: 0 }; p.t = undefined; } };

  /* ---------- the link ---------- */
  function raise() { bead.forEach((b, i) => { b.up = true; b.delay = i * 0.045; if (reduced) along(b.t, b.p); }); beadsLive = true; }
  function fall() { bead.forEach((b, i) => { b.up = false; b.v.set((Math.sin(i * 12.9) * 0.5) * 1.8, 0.8 + (i % 4) * 0.35, 0.4 + Math.cos(i * 7.7) * 0.9); if (reduced) scatter(b, i); }); beadsLive = true; }

  // A tween runs after the scene's own frame: the cable has to move after the gun, or its end would trail behind.
  let swings = false, step = 0; const swing = (t, push) => { swings = true; setConn(t, push); if (!reduced) rope.tick(step); };
  async function plug() {
    await stage.tween(0.72, (t) => swing(t), ease.inOut); await stage.tween(0.13, (t) => swing(1, t), (t) => t * t);
    plugged = true; swings = false; setConn(1); hopC.v -= 3.4; whip.v += 5; flash = 1; if (reduced) rope.settle();
  }
  async function unplug() { plugged = false; whip.v += 6; hopC.v += 2; await stage.tween(0.5, (t) => swing(1 - t), (t) => 1 - (1 - t) ** 2); swings = false; setConn(0); if (reduced) rope.settle(); }

  /* ---------- the six steps ---------- */
  const STEPS = [
    async (my) => { // Scan
      scanP = true; ring = 'scan'; spinV = 3.4; speak('scan'); let seen = false;
      let last = -1; await stage.tween(1.9, (t) => { if (my !== epoch) return; const k = Math.floor(t * 20); if (k !== last) { last = k; paint('scan', t > 0.55 ? 'near' : 'idle', t); if (t > 0.55 && !seen) { seen = true; hopC.v += 2.4; whip.v += 7; feel('notice'); } } }, (t) => t); if (reduced) await pause(1);
    },
    async (my) => { // Connect
      scanP = scanC = false; spinV = 2; speak('connect'); raise(); feel('gaze', 'gaze');
      let last = -1; await stage.tween(1.7, (t) => { if (my !== epoch) return; const k = Math.floor(t * 14); if (k !== last) { last = k; paint('connect', 'count', t); } }, (t) => t); if (reduced) await pause(1);
    },
    async (my) => { // Prepare
      speak('prepare'); feel('read', 'gaze'); paint('prepare', 'list', 0); await fly('out', 1, 0.7, my, 0, 0.8); if (my !== epoch) return;
      for (let i = 0; i < 3; i++) fly('in', -1, 0.72, my, 0, 0.62).then((ok) => ok && my === epoch && paint('prepare', 'list', 0.23 + i * 0.16)), await pause(0.26); await pause(0.55); if (my !== epoch) return;
      feel('glad'); paint('prepare', 'bell', 1); lampMat.color.set(BUTTER); hopP.v += 2; await pause(0.5);
    },
    async (my) => { // Handshake
      speak('handshake'); feel('bow', 'bow'); paint('shake', 'hello', 0); nodC.v += 3.2; nodP.v += 3.2;
      const a = fly('out', 1, 1, my, 0.26), b = fly('in', -1, 1, my, -0.2); let last = -1; await stage.tween(1, (t) => { const k = Math.floor(t * 12); if (k !== last && my === epoch) { last = k; paint('shake', 'hello', t); } }); await Promise.all([a, b]); if (my !== epoch) return;
      nodC.v += 2; nodP.v += 2; await pause(1.15);
    },
    async (my) => { // Verify
      speak('verify'); feel('squint', 'hope'); let last = -1; spinV = 5; const k0 = fly('key', 1, 1.25, my, 0.1, 1.1);
      await stage.tween(1.25, (t) => { const k = Math.floor(t * 16); if (k !== last && my === epoch) { last = k; paint('verify', 'code', t * 0.8); } }, (t) => t); await k0; if (my !== epoch) return; feel('wink', 'glad'); paint('verify', 'ok', 1); hopC.v += 2; await pause(0.8);
    },
    async (my) => { // Ready
      speak('ready'); feel('hope', 'gaze'); if (!plugged) await plug(); if (my !== epoch) return; ring = 'ready'; feel('content', 'content'); paint('ready', 'ready');
    },
  ];
  async function run(from) {
    const my = ++epoch;
    for (let i = from; i < 6; i++) { mark(i); done = i; ring = i ? 'run' : 'scan'; await STEPS[i](my); if (my !== epoch) return; }
    done = 6; state = 'ready'; mark(5); keys();
  }
  function clearQueue() { queue = 0; waiting.length = 0; flying = false; }
  const slotAt = (i, v) => dock.localToWorld(v.set(-0.6 + (3 - i) * 0.4, 0.5, 0.62));
  /** One command in flight. The rest wait on the dock. */
  function send() {
    if (waiting.length >= 4) { speak('full'); hopP.v += 1.5; return; }
    const p = take('out'); if (!p) return; p.slot = waiting.length; p.s = spring(reduced ? 1 : 0, 220, 14); p.s.to = 1; slotAt(waiting.length, p.o.position); waiting.push(p); queue = waiting.length; hopP.v += 1.2;
    if (flying) { speak('waiting', queue); paint(); } else pump();
  }
  async function pump() {
    const my = epoch; flying = true;
    while (waiting.length && my === epoch) {
      if (!reduced) await stage.wait(0.12); const p = waiting.shift(); if (!p || my !== epoch) break; queue = waiting.length; waiting.forEach((w, i) => { w.slot = i; }); p.s = null;
      speak('sent', queue); feel('gaze', 'gaze'); paint('wait', null); spinV = 5; ring = 'send';
      if (reduced) p.o.scale.setScalar(1); await fly('out', 1, 0.95, my, 0, 1, p); if (my !== epoch) return; lampAt = (lampAt + 1) % LAMPS.length; col.lamp.set(LAMPS[lampAt].c); feel('got'); paint(null, 'got'); await pause(0.45); if (my !== epoch) return;
      await fly('in', -1, 0.95, my); if (my !== epoch) return; ring = 'ready'; feel('content', 'content'); paint('reply', 'ready'); speak('reply', queue); await pause(queue ? 0.35 : 0.9); if (my !== epoch) return;
    }
    flying = false; feel('content', 'content'); paint('ready', 'ready');
  }
  async function lose() {
    const my = ++epoch; state = 'broken'; keys(); clearQueue(); dropPackets(); fall(); mark(-1); ring = 'lost'; done = 0; flash = 0; lampMat.color.set('#3D4250'); lampAt = 0; col.lamp.set(BUTTER); nodC.v += 2.5; nodP.v -= 2;
    // Shock, a beat, then the long look across the table.
    speak('lost'); feel('shock', 'shock'); paint('lost', 'lost'); startle(); unplug(); await pause(0.85); if (my !== epoch) return;
    feel('sad', 'sad'); await pause(1.5); if (my !== epoch) return;
    speak('blame'); paint('lost', 'reset'); await pause(2.1); if (my !== epoch) return;
    speak('again'); feel('hope', 'hope'); whip.v += 6; hopC.v += 1.6; paint('again', 'reset'); await pause(1); if (my !== epoch) return; run(1);
  }
  function reset() { ++epoch; clearQueue(); dropPackets(); fall(); if (plugged) unplug(); state = 'idle'; done = 0; ring = 'idle'; spinV = 1.6; scanC = true; scanP = false; lampAt = 0; col.lamp.set(BUTTER); lampMat.color.set('#3D4250'); mark(-1); feel('bored', 'gaze'); paint('idle', 'idle'); keys(); speak('idle'); }
  const main = () => { if (state === 'idle') { state = 'pairing'; keys(); run(0); } else if (state === 'ready') send(); };
  stage.onSet((name, v) => { if (name !== 'press') return; if (v === 'main') main(); else if (state === 'ready') (v === 'cut' ? lose : reset)(); });

  await stage.rest();
  /* ---------- touching the toys ---------- */
  const proxy = (w, h, d, at, parent) => { const m = mesh(new THREE.BoxGeometry(w, h, d), new THREE.MeshBasicMaterial(), { cast: false, receive: false, at }); m.visible = false; parent.add(m); return m; };
  const hitC = proxy(2.6, 4.2, 1.6, [0, 2.1, 0], charger), hitP = proxy(1.9, 3.1, 1.9, [0, 1.5, 0.2], dock), hits = [hitC, hitP];
  stage.onTap(() => { const h = stage.pick(hits); if (!h) return; (h.object === hitC ? hopC : hopP).v += 2; main(); });
  stage.onHover(() => { if (stage.pointer.inside) stirred = 1.5; const h = stage.pointer.inside ? stage.pick(hits) : null; hovC.to = h?.object === hitC ? 1 : 0; hovP.to = h?.object === hitP ? 1 : 0; stage.tell('cursor', h ? 'pointer' : 'default'); });

  /* ---------- Pip, chaperone ---------- */
  // He stands behind the charger and looks over the top. A pointer coming close sends him down; he is back a moment later, somewhere else along the edge.
  const pip = K.buddy({ r: 0.23 }), perch = new THREE.Group(), peek = spring(1, 34, 9); perch.add(pip); scene.add(perch); stage.hide(pip);
  let spot = 0, away = 0, flinch = 0, near_ = false;
  const startle = () => { if (!stage.caught && !reduced) { away = 1.5; } };
  function peekaboo(dt) {
    const known = stage.caught; if (known) away = flinch = 0;
    v3.copy(SPOTS[spot]); v3.y += 0.12; v3.project(camera); const p = stage.pointer, d = Math.hypot((v3.x - p.x) * stage.w / 2, (v3.y - p.y) * stage.h / 2);
    if (p.inside && d < 125) { if (!near_ && !known && !reduced && !(away > 0)) flinch = 0.17; near_ = true; } else if (!p.inside || d > 185) near_ = false;
    if (flinch > 0 && (flinch -= dt) <= 0) away = 1.25;
    if (away > 0 && (away -= dt) <= 0) spot = (spot + 1) % SPOTS.length;
    peek.to = away > 0 ? 0 : known ? 1.35 : 1; if (away > 0) peek.x = damp(peek.x, 0, 17, dt), peek.v = 0; else peek.step(dt);
    perch.position.copy(SPOTS[spot]); perch.position.y += lerp(-0.68, -0.22, peek.x); perch.rotation.set(0, -0.12, away > 0 ? 0 : Math.sin(stage.time * 0.9) * 0.05);
  }

  /* ---------- every frame ---------- */
  const m4 = new THREE.Matrix4(), v3 = V(), q0 = new THREE.Quaternion(), one = V(), cam = { x: 0, y: 0, z: 10, tx: 0, ty: 2, tz: 0 };
  stage.onFrame((dt, time) => {
    const { sx, sy } = stage.pointer;
    camera.position.set(cam.x + sx * 0.7, cam.y + sy * 0.4, cam.z); camera.lookAt(cam.tx, cam.ty, cam.tz);
    nodC.step(dt); nodP.step(dt); hopC.step(dt); hopP.step(dt); whip.step(dt); hovC.step(dt); hovP.step(dt); express(dt);
    const m = moodC.name, sad = m === 'sad', on = state !== 'idle', yawn = clamp(Fc.m / 2.6);
    turnC.to = sad ? -0.16 : m === 'bored' ? -0.035 * Fc.x * -1 : m === 'content' ? -0.1 : on ? -0.07 : 0; lean.to = sad ? 1 : 0; slump.to = moodP.name === 'sad' ? 1 : 0; turnP.to = slump.to ? 0.06 : on ? 0.13 : 0;
    sag.to = sad ? 1 : m === 'bored' ? 0.1 - yawn * 0.18 : m === 'shock' ? -0.12 : 0; reach.to = m === 'bored' ? yawn : 0;
    turnC.step(dt); turnP.step(dt); lean.step(dt); slump.step(dt); sag.step(dt); reach.step(dt);
    charger.rotation.set(-hopC.x * 0.05 + lean.x * 0.055 - reach.x * 0.05, turnC0 + turnC.x, nodC.x * 0.12 + hopC.x * 0.016 + lean.x * 0.03); charger.scale.set(1 + hopC.x * 0.02 - reach.x * 0.012, 1 - hopC.x * 0.03 + hovC.x * 0.008 + reach.x * 0.035 - lean.x * 0.015, 1 + hopC.x * 0.02);
    tilt.rotation.set(-0.12 + hopP.x * 0.05 + nodP.x * 0.05 - hovP.x * 0.03 + slump.x * 0.1, turnP.x, -nodP.x * 0.13 - slump.x * 0.03); tilt.position.y = 0.5 + Math.max(0, hopP.x) * 0.06 + hovP.x * 0.03;
    antenna.rotation.z = 0.12 + whip.x * 0.16 + Math.sin(time * 1.3) * 0.03 + sag.x * 1.25; antenna.rotation.x = whip.x * 0.05; peekaboo(dt);
    stow.to = plugged && laid === 'tall' ? 0 : 1; stow.step(dt); cradle.visible = stow.x > 0.02; stand.off = stow.x < 0.5; cradle.scale.setScalar(Math.max(0.001, stow.x));
    // radio arcs
    for (let i = 0; i < 3; i++) { const beat = reduced ? 0 : (time * (scanP ? 1.5 : 0.75) - i * 0.17) % 1, on = beat < 0.62 ? 1 : 0; airC[i].s.to = scanC && (i < 2 || scanP) && (!scanP || ui.face === 'near') ? on : 0; airP[i].s.to = scanP ? on : 0; for (const w of [airC[i], airP[i]]) { const s = Math.max(0.001, w.s.step(dt)); w.g.scale.setScalar(w === airC[i] ? s * airy : s); w.g.visible = s > 0.02; } }
    // lamp ring
    spin = (spin + dt * spinV) % (Math.PI * 2); flash = damp(flash, 0, 4, dt); const pulse = 0.5 + 0.5 * Math.sin(time * 5), blink = Math.sin(time * 13) > -0.2 ? 1 : 0.12; let lum = 0;
    for (let i = 0; i < LED; i++) {
      const arc = Math.floor(i / 10), gap = i % 10 === 9 && ring !== 'ready' && ring !== 'send', a = (i / LED) * Math.PI * 2; let d = (spin - a) % (Math.PI * 2); if (d < 0) d += Math.PI * 2; const comet = Math.exp(-d * (ring === 'scan' ? 1.1 : 2.2)), c = col.k;
      if (gap) c.copy(col.off).multiplyScalar(0.5); else if (ring === 'lost') c.copy(col.off).lerp(col.bad, reduced ? 1 : blink); else if (ring === 'idle' || ring === 'scan') c.copy(col.off).lerp(col.sky, reduced ? 0.85 : 0.3 + comet * 0.7);
      else if (ring === 'ready') c.copy(col.lamp); else if (ring === 'send') c.copy(col.lamp).multiplyScalar(0.35).lerp(col.white, comet); else { c.copy(col.off); if (arc < done) c.copy(col.lamp); else if (arc === done) c.lerp(col.lamp, 0.35 + 0.65 * pulse); c.lerp(col.white, comet * 0.35); }
      if (flash > 0.01) c.lerp(col.white, flash * 0.8);
      const k = reduced ? 1 : 1 - Math.exp(-14 * dt); led[i * 3] = lerp(led[i * 3], c.r, k); led[i * 3 + 1] = lerp(led[i * 3 + 1], c.g, k); led[i * 3 + 2] = lerp(led[i * 3 + 2], c.b, k); c.setRGB(led[i * 3], led[i * 3 + 1], led[i * 3 + 2]); leds.setColorAt(i, c); lum += c.r + c.g + c.b;
      if (i === 0) col.halo.setRGB(0, 0, 0); col.halo.r += c.r / LED; col.halo.g += c.g / LED; col.halo.b += c.b / LED;
    }
    leds.instanceColor.needsUpdate = true; halo.material.color.copy(col.halo); halo.material.opacity = 0.42 + flash * 0.4;
    // beads
    if (beadsLive) {
      let busy = false;
      for (let i = 0; i < BEADS; i++) {
        const b = bead[i];
        if (b.up) { along(b.t, v3); if ((b.delay -= dt) <= 0 && !reduced) { b.v.x += ((v3.x - b.p.x) * 90 - b.v.x * 13) * dt; b.v.y += ((v3.y - b.p.y) * 90 - b.v.y * 13) * dt; b.v.z += ((v3.z - b.p.z) * 90 - b.v.z * 13) * dt; b.p.addScaledVector(b.v, dt); } else if (reduced) b.p.copy(v3); busy = true; }
        else if (b.p.y > RB || b.v.lengthSq() > 0.0004) { b.v.y -= 11 * dt; b.p.addScaledVector(b.v, dt); if (b.p.y < RB) { b.p.y = RB; b.v.y = Math.abs(b.v.y) > 0.5 ? -b.v.y * 0.5 : 0; b.v.x *= 0.8; b.v.z *= 0.8; } b.v.x *= 1 - dt * 0.8; b.v.z *= 1 - dt * 0.8; busy = true; }
        let s = 1; if (b.up) { for (const p of packs) if (p.busy && p.t !== undefined) { const d = (b.t - p.t) / 0.075; s -= 0.9 * Math.exp(-d * d); } s *= 1 + 0.12 * Math.sin(time * 3 - i * 0.6); }
        m4.compose(b.p, q0, one.setScalar(Math.max(0.05, s))); beads.setMatrixAt(i, m4);
      }
      beads.instanceMatrix.needsUpdate = true; beadsLive = busy;
    }
    // packets waiting on the dock, and packets that lost their link
    for (const p of packs) {
      if (!p.busy) continue;
      if (p.fall) { const f = p.fall; f.life += dt; f.v.y -= 11 * dt; p.o.position.addScaledVector(f.v, dt); if (p.o.position.y < 0.15) { p.o.position.y = 0.15; f.v.y *= -0.45; f.v.x *= 0.7; f.v.z *= 0.7; } p.o.rotation.x += f.v.z * dt * 3; p.o.rotation.z -= f.v.x * dt * 3; if (f.life > 1.3) { const s = p.o.scale.x - dt * 3; if (s <= 0.05) give(p); else p.o.scale.setScalar(s); } }
      else if (p.s) { slotAt(p.slot, v3); p.o.position.lerp(v3, reduced ? 1 : 1 - Math.exp(-12 * dt)); p.o.scale.setScalar(Math.max(0.001, p.s.step(dt))); p.o.rotation.y = dock.rotation.y; }
    }
    const now = charger.rotation.x * 3 + charger.rotation.y * 5 + charger.rotation.z * 7 + charger.scale.y * 9;
    if (Math.abs(now - pose) > (plugged ? 0.0004 : 0.003)) {
      pose = now; charger.updateMatrixWorld(); outside();
      if (plugged) { conn.position.copy(v3.set(0, BY - 0.88, FZ + 0.03)); charger.localToWorld(conn.position); charger.getWorldQuaternion(conn.quaternion); rope.b.copy(tail).applyQuaternion(conn.quaternion).add(conn.position); rope.bd.copy(tailDir).applyQuaternion(conn.quaternion); rope.wake(); } else rope.follow();
    }
    step = dt; if (!reduced && !swings) rope.tick(dt);
  });

  await stage.rest();
  /* ---------- framing ---------- */
  // Nothing here may stand in front of the headline's words, or be cut off by the page's bar or the top of the window.
  const BAR = 66, EDGE = 8, ray = V();
  /** Where a point is in the window, in px, when nobody leans. */
  const px = (v) => { ray.copy(v).project(camera); return { x: (ray.x + 1) / 2 * stage.w, y: (1 - ray.y) / 2 * stage.h }; };
  /** The upper corners of the widest radio arcs, with the charger at rest. */
  const crest = () => [-0.5, 0.5].map((x) => px(v3.set(x * airy, 0.32 + 0.34 * airy, 0).applyAxisAngle(ray.set(0, 0, 1), 0.12).add(antenna.position).applyAxisAngle(ray.set(0, 1, 0), turnC0).add(charger.position)));
  function frame() {
    const { w, h } = stage, poster = !!+stage.get('poster', 1), wide = w / h > 1.05; arrange(wide ? 'wide' : 'tall'); camera.fov = 24;
    // Each line of the headline, as far as it goes right and down.
    const lines = String(stage.get('headline', '')).split(' ').map((l) => l.split(',').map(Number)).filter((l) => l.length === 2);
    let ppu, fx = 0.5, fy = 0.475, tx, ty;
    if (poster) { const H = h - 64; ppu = Math.min(H / 5.75, w / 9.15); tx = 0.05; ty = 2.2; fy = 0.516 * H / h; }
    else if (wide) { ppu = Math.min(h / 5.25, w / 5.75); tx = 0.18; ty = 2.15; }
    else { ppu = Math.min(h / 5.35, w / 3.95); tx = -0.05; ty = 2.15; }
    const aim = () => {
      if (poster) fx = clamp((Math.max(0, ...lines.map((l) => l[0])) - 12 - (charger.position.x - 1.33 - tx) * ppu) / w, 0.668, 0.705);
      const d = h / ppu / 2 / Math.tan((camera.fov / 2) * Math.PI / 180); cam.tx = tx; cam.ty = ty; cam.tz = 0.2; cam.x = tx; cam.y = ty + d * 0.15; cam.z = 0.2 + d * 0.98;
      camera.setViewOffset(w, h, (0.5 - fx) * w, (0.5 - fy) * h, w, h); camera.position.set(cam.x, cam.y, cam.z); camera.lookAt(cam.tx, cam.ty, cam.tz); camera.updateMatrixWorld();
    };
    aim();
    // The arcs stand highest. They get smaller, and then all of it does, on the same floor.
    const top = poster ? BAR : EDGE, floor = V(0, 0, 1.6), highest = () => Math.min(...crest().map((c) => c.y));
    airy = 1; while (airy > 0.75 && highest() < top) airy -= 0.05;
    for (let i = 0; i < 4; i++) { const high = highest(), low = px(floor).y; if (high >= top) break; ppu *= (low - top) / (low - high); aim(); fy += (low - px(floor).y) / h; aim(); }
    // The link's arc passes under the headline, with room for the parcels that fly along it.
    const room = 0.3 * ppu, free = (p) => lines.every(([right, bottom]) => p.x - room > right || p.y - room > bottom);
    for (const bow of [1, 0.75, 0.5, 0.25, 0]) { arch(bow); let clear = true; for (let t = 0; clear && t <= 1; t += 0.05) clear = free(px(along(t, v3))); if (clear) break; }
    beadsLive = true;
  }
  // The cable takes a while to settle: too long for one go, while the visitor may be scrolling. After this, only a new layout lays it anew.
  frame(); for (const _ of settling) await stage.rest(); built = true;
  let stale = false; stage.onResize(frame); stage.onSet((name) => { if (name === 'headline' || name === 'poster') stale = true; });
  stage.onFrame(() => { if (stale) { stale = false; frame(); } });

  if (plugged) {
    state = 'ready'; done = 6; ring = 'ready'; scanC = false; lampMat.color.set(BUTTER); feel('content', 'content'); paint('ready', 'ready'); raise(); for (const b of bead) { b.delay = 0; along(b.t, b.p); }
    mark(5); speak('ready');
  } else { mark(-1); speak('idle'); }
  keys();
}
// Type 2 pin layout: two small signal pins on top, three big ones across, two below. [x, y, r] in units of the face radius.
const PINS = [[-0.33, 0.4, 0.13], [0.33, 0.4, 0.13], [-0.62, -0.06, 0.2], [0, -0.06, 0.2], [0.62, -0.06, 0.2], [-0.33, -0.56, 0.2], [0.33, -0.56, 0.2]];

/* ================= the design notes: one toy per note, drawn over its panel ================= */
export async function notes(stage, K) {
  const { THREE, C, FONT, mat, mesh, box, puck, ball, cyl, pill, icon, studio, blob, canvasTex, spring, clamp, lerp, smooth, reduced } = K;
  const { FACE, COBALT, skin, roundOutline, bevelRows, pebble, tray, sweep, bake, white, butter, screw, faceZ, parcel, ...own } = shapes(K), ink = mat.plastic(FACE), cobalt = mat.plastic(COBALT), rubber = mat.plastic('#26282F');
  const { scene, camera } = stage, sky = mat.plastic(C.sky), persimmon = mat.plastic(C.persimmon), grey = mat.plastic('#A9AFB6');
  const { key: sun } = studio(stage, { area: 8, env: 0.62, key: 3, blur: 7, from: [-4, 7, 7] });
  const seg = (u, a, b) => smooth((u - a) / (b - a)), G = (...m) => { const g = new THREE.Group(); g.add(...m); return g; };
  const shadow = (w, d, o = 0.35, c = '#0b1a33', at = [0, 0.004, 0]) => { const b = blob(w, d, o, c); b.position.set(...at); return b; };
  /** A small wall charger with a ring that can light up. */
  const look = canvasTex(96, 96, (c2) => { c2.fillStyle = '#0B0C11'; c2.fillRect(0, 0, 96, 96); c2.fillStyle = '#fff'; for (const s of [0, 1]) ['.##.', '####', '####', '####', '####', '.##.'].forEach((r, j) => [...r].forEach((c, i) => { if (c === '#') { c2.beginPath(); c2.arc((s ? 56.4 : 17.4) + i * 7.4, 29 + j * 7.4, 3.5, 0, 7); c2.fill(); } })); });
  const miniCharger = () => { const lamp = K.mat.glow('#7CC4FF'), g = G(bake(G(tray(0.9, 0.8, 0.16, 0.24, 0.05, cobalt, { at: [0, 0.08, 0] }), pebble(0.4, 0.5, 0.24, 0.1, 0.04, cobalt, { at: [0, 0.32, -0.04] }), pebble(1.02, 1.4, 0.24, 0.32, 0.08, cobalt, { at: [0, 1.08, -0.12] }), pebble(1.06, 1.44, 0.26, 0.34, 0.1, white, { at: [0, 1.08, 0.08] }), pebble(0.86, 1.24, 0.06, 0.25, 0.025, ink, { at: [0, 1.08, 0.205] }), faceZ(puck(0.13, 0.05, 0.02, cobalt, { at: [0, 0.68, 0.24] })))), mesh(new THREE.TorusGeometry(0.26, 0.045, 12, 48), lamp, { at: [0, 1.28, 0.24], cast: false }), mesh(new THREE.CircleGeometry(0.2, 32), new THREE.MeshBasicMaterial({ map: look, toneMapped: false }), { cast: false, receive: false, at: [0, 1.28, 0.241] })); g.lamp = lamp; return g; };

  /* Written once, radios stay native: one box, one signal, two very different radios keeping time with it. */
  const radios = () => own.radios({ shadow, rest: () => stage.rest() });

  /* One command in flight, on purpose: a single-lane track with a barrier. */
  const lane = () => own.lane({ shadow, miniCharger, rest: () => stage.rest() });

  /* Listen before you write: the horn is up before the pencil touches the pad. */
  function horn() {
    const g = new THREE.Group(), hg = new THREE.Group(), prof = [[0.075, 0], [0.09, 0.3], [0.13, 0.6], [0.22, 0.86], [0.4, 1.06], [0.68, 1.18], [0.8, 1.2], [0.83, 1.225], [0.8, 1.25], [0.66, 1.235], [0.38, 1.12], [0.19, 0.92], [0.1, 0.66], [0.05, 0.4], [0, 0.38]];
    const sp = new THREE.SplineCurve(prof.map(([x, y]) => new THREE.Vector2(x, y))).getPoints(40); sp.forEach((q) => { q.x = Math.max(0, q.x); });
    hg.add(mesh(new THREE.LatheGeometry(sp, 48), cobalt), mesh(new THREE.TorusGeometry(0.8, 0.045, 14, 64), white, { at: [0, 1.225, 0], rot: [Math.PI / 2, 0, 0] }), ball(0.13, white, { at: [0, 0, 0] })); const H = G(bake(hg)); H.position.set(-0.72, 0.98, 0); H.rotation.set(0.95, 0, 0.42);
    const st = new THREE.Group(); st.add(tray(3.1, 1.9, 0.2, 0.44, 0.07, white, { at: [0, 0.13, 0.1] }), tray(2.8, 1.6, 0.06, 0.36, 0.02, rubber, { at: [0, 0.03, 0.1] }), puck(0.34, 0.16, 0.05, ink, { at: [-0.72, 0.3, 0] }), cyl(0.085, 0.12, 0.62, ink, { at: [-0.72, 0.66, 0], seg: 28 }), tray(1.15, 1.15, 0.12, 0.12, 0.03, ink, { at: [0.78, 0.28, 0.2] }), tray(0.95, 0.95, 0.08, 0.08, 0.02, mat.plastic('#F5F5F1'), { at: [0.78, 0.36, 0.2] }));
    for (let i = 0; i < 3; i++) st.add(box(0.05, 0.12, 0.05, 0.02, mat.metal('#C9CDD2'), { at: [0.5 + i * 0.28, 0.4, -0.32] }));
    const pg = new THREE.Group(); pg.add(cyl(0.13, 0.13, 1.1, persimmon, { at: [0, 0.92, 0], seg: 6 }), cyl(0.13, 0.03, 0.3, mat.plastic('#FFE3B0'), { at: [0, 0.22, 0], seg: 24 }), cyl(0.035, 0.006, 0.08, ink, { at: [0, 0.04, 0], seg: 16 }), cyl(0.135, 0.135, 0.14, mat.metal('#D9DCE0'), { at: [0, 1.52, 0], seg: 24 }), puck(0.13, 0.16, 0.05, mat.plastic(C.pink), { at: [0, 1.66, 0] })); const pencil = bake(pg);
    const line = mesh(skin(roundOutline(0.7, 0.045, 0.02), bevelRows(0.02, 0.006, 2)).translate(0.35, 0, 0).rotateX(-Math.PI / 2), mat.matte(C.ink), { at: [0.44, 0.405, 0.22], cast: false });
    const rep = parcel(COBALT, C.white); g.add(bake(st), H, pencil, line, rep, shadow(3.9, 2.7, 0.4, '#5a3c00'));
    return { g, w: 4.05, h: 3, cx: -0.16, cy: 1.02, rx: 0.36, ry: -0.42, still: 1.75, tick(t) {
      const u = t % 4.2, up = seg(u, 0, 0.5) * (1 - seg(u, 3.8, 4.2)), wr = seg(u, 0.8, 1.7), off = seg(u, 1.8, 2.1); H.rotation.x = 0.78 + up * 0.26; H.scale.setScalar(0.94 + up * 0.08 + 0.05 * Math.sin(Math.PI * seg(u, 3, 3.35)));
      line.scale.x = Math.max(0.001, wr) * (1 - seg(u, 3.6, 3.9)) + 0.001; const px = 0.44 + wr * 0.7 * (1 - seg(u, 3.6, 4.1)); pencil.position.set(px, 0.4 + (1 - seg(u, 0.5, 0.8)) * 0.5 + off * 0.5 * (1 - seg(u, 4.1, 4.2) * 0), 0.22 + (wr > 0 && wr < 1 ? Math.sin(u * 40) * 0.02 : 0)); pencil.rotation.set(0.25, 0, -0.5);
      const f = seg(u, 2.1, 3.15); rep.visible = u > 2.05 && u < 3.2; rep.position.set(lerp(1.5, -0.35, f), 1.5 + Math.sin(f * Math.PI) * 0.75, lerp(0.7, 0.75, f)); rep.rotation.set(f * 2, 0.4 + f * 4, 0); rep.scale.setScalar(1.3 * Math.max(0.001, seg(u, 2.05, 2.3) * (1 - 0.95 * seg(u, 2.95, 3.18))));
    } };
  }

  /* iOS off the main queue: the ball rolls freely because the callbacks have a track of their own. */
  function tracks() {
    const g = new THREE.Group(), s = new THREE.Group();
    s.add(tray(5.5, 1.9, 0.2, 0.46, 0.07, white, { at: [0, 0.13, 0] }), tray(5.2, 1.6, 0.06, 0.38, 0.02, rubber, { at: [0, 0.03, 0] }));
    // front: a grooved channel for the ball; back: a raised belt with an arch
    for (const z of [0.3, 0.82]) s.add(pebble(5, 0.2, 0.12, 0.06, 0.04, sky, { at: [0, 0.31, z] })); for (const x of [-2.48, 2.48]) s.add(pebble(0.12, 0.2, 0.62, 0.05, 0.04, sky, { at: [x, 0.31, 0.56] }));
    s.add(box(5, 0.34, 0.66, 0.1, ink, { at: [0, 0.4, -0.42] }), box(4.8, 0.05, 0.5, 0.02, mat.plastic('#454956'), { at: [0, 0.58, -0.42] }));
    for (let i = 0; i < 9; i++) s.add(faceZ(cyl(0.075, 0.075, 0.03, mat.metal('#C9CDD2'), { at: [-2.16 + i * 0.54, 0.4, -0.085], seg: 20 })));
    s.add(sweep([[0, 0.5, -0.86, 0.1], [0, 1.2, -0.84, 0.1], [0, 1.5, -0.42, 0.1], [0, 1.2, 0.0, 0.1], [0, 0.5, 0.02, 0.1]], butter, { seg: 40, rad: 18 }));
    const blocks = Array.from({ length: 5 }, (_, i) => G(bake(G(pebble(0.46, 0.38, 0.4, 0.1, 0.06, i % 2 ? butter : mat.plastic('#FFFFFF')), faceZ(puck(0.09, 0.03, 0.012, i % 2 ? ink : cobalt, { at: [0, 0, 0.2], seg: 28 }))))));
    const marble = G(bake(G(ball(0.25, persimmon), mesh(new THREE.TorusGeometry(0.246, 0.03, 10, 44), white)))); g.add(bake(s), ...blocks, marble, shadow(6.4, 2.7, 0.5, '#03115c'));
    return { g, w: 5.9, h: 2.5, cy: 0.62, rx: 0.42, ry: 0.32, still: 2.2, tick(t) {
      const k = Math.floor(t / 0.9), f = k + seg(t / 0.9 - k, 0.45, 0.95); blocks.forEach((b, i) => { const x = ((f + i) % 5 + 5) % 5, e = Math.min(1, x * 3, (5 - x) * 3); b.position.set(-2.45 + x * 0.98, 0.8, -0.42); b.scale.setScalar(Math.max(0.001, smooth(e))); });
      const m = Math.sin(t * 1.25) * 2.1; marble.position.set(m, 0.47, 0.56); marble.rotation.z = -m / 0.25; marble.rotation.y = 0.5;
    } };
  }

  /* Old callbacks can't kill a new connection: they bounce off its dome. */
  function dome() {
    const g = new THREE.Group(), s = new THREE.Group(); s.add(puck(1.5, 0.26, 0.09, cobalt, { at: [0, 0.18, 0], seg: 72 }), puck(1.36, 0.08, 0.03, rubber, { at: [0, 0.04, 0] }), puck(1.14, 0.12, 0.05, white, { at: [0, 0.35, 0], seg: 72 }), puck(0.42, 0.18, 0.06, ink, { at: [0, 0.46, 0] }), cyl(0.07, 0.07, 0.34, mat.metal('#D9DCE0'), { at: [0, 0.68, 0], seg: 20 }));
    for (let i = 0; i < 6; i++) { const a = i / 6 * Math.PI * 2 + 0.4; s.add(screw(Math.cos(a) * 1.32, 0.315, Math.sin(a) * 1.32, 0.07)); }
    const live = icon('M13 2L4 14h6l-1 8 9-12h-6z', { size: 0.95, depth: 0.2, bevel: 0.07, material: mat.plastic('#FFBE1A') }); live.geometry.translate(0.05, 0, 0); live.position.y = 1.22; // its lower half stands over the post
    const cap = mesh(new THREE.SphereGeometry(1.08, 56, 28, 0, Math.PI * 2, 0, Math.PI / 2), mat.glass('#9fd2ff', 0.15), { cast: false, receive: false, at: [0, 0.42, 0] }); cap.scale.y = 1.42; const rim = mesh(new THREE.TorusGeometry(1.08, 0.045, 12, 72), white, { at: [0, 0.43, 0], rot: [Math.PI / 2, 0, 0] }), knob = ball(0.1, white, { at: [0, 1.98, 0] });
    const old1 = () => { const o = parcel('#A9AFB6', '#6E757D'); o.scale.setScalar(1.15); return G(o); }, old = [[-0.2, 0], [1.1, 1.3], [2.75, 2.5]].map(([a, d]) => ({ a, d, m: old1() })); g.add(bake(s), live, cap, rim, knob, ...old.map((o) => o.m), shadow(3.9, 3.5, 0.3, '#17315a'));
    return { g, w: 3.5, h: 2.7, cy: 1.0, rx: 0.3, ry: -0.35, still: 0.8, tick(t) {
      live.rotation.y = Math.sin(t * 0.9) * 0.5; const hit = 1.5;
      for (const o of old) { const u = (t + o.d) % 3.8, x = Math.sin(o.a), z = Math.cos(o.a); let r, y, s1 = 1; if (u < hit) { const f = u / hit; r = lerp(2.15, 1.27, f); y = lerp(2.05 + z * 0.35, 1.35, f * f); s1 = smooth(f * 4); } else { const q = u - hit; r = 1.27 + Math.min(q, 1.3) * 0.62; y = 1.35 + q * 1.5 - 2.5 * q * q; if (y < 0.2) { y = 0.2 + Math.abs(Math.sin((u - hit) * 7)) * 0.12 * Math.max(0, 1 - (q - 1) * 1.3); } s1 = 1 - smooth((q - 1.6) / 0.5); } o.m.position.set(x * r, y, z * r); o.m.scale.setScalar(Math.max(0.001, s1)); o.m.rotation.set(u * 2.1, o.a + u, u < hit ? 0.3 : 0.3 - (u - hit) * 3); }
    } };
  }

  /* A protocol firewall: raw frames on one side, clean values on the other. */
  function wall() {
    const g = new THREE.Group(), s = new THREE.Group(); s.add(tray(4.5, 1.7, 0.2, 0.44, 0.07, cobalt, { at: [0, 0.13, 0] }), tray(4.2, 1.4, 0.06, 0.36, 0.02, rubber, { at: [0, 0.03, 0] }));
    const tones = [persimmon, mat.plastic('#FF6E4C'), mat.plastic('#F24E2B')]; let n = 0;
    for (let row = 0; row < 7; row++) { const y = 0.36 + row * 0.27, shift = row % 2 ? 0.24 : 0; for (let i = -1; i < 3; i++) { let z = -0.48 + i * 0.48 + shift, d = 0.45; if (z - d / 2 < -0.76) { d -= -0.76 - (z - d / 2); z = -0.76 + d / 2; } if (z + d / 2 > 0.76) { d -= z + d / 2 - 0.76; z = 0.76 - d / 2; } if (row === 2 || row === 3) { const e = Math.abs(z) + d / 2; if (Math.abs(z) > 0.01) { d = Math.min(d, e - 0.36); z = Math.sign(z) * (e - d / 2); } } /* cut off behind the window's posts */ if (d < 0.12 || ((row === 2 || row === 3) && Math.abs(z) < 0.42)) continue; s.add(pebble(0.42, 0.245, d, 0.06, 0.035, tones[n++ % 3], { lo: true, at: [0, y, z] })); } }
    for (const z of [-0.4, 0.4]) s.add(box(0.56, 0.66, 0.1, 0.04, white, { at: [0, 1.02, z] })); for (const y of [0.73, 1.33]) s.add(box(0.56, 0.1, 0.9, 0.04, white, { at: [0, y, 0] })); s.add(box(3.9, 0.12, 0.44, 0.05, white, { at: [0, 0.68, 0] })); for (const x of [-1.75, -1, 1, 1.75]) s.add(box(0.12, 0.5, 0.3, 0.05, white, { at: [x, 0.42, 0] }));
    const raw = Array.from({ length: 2 }, (_, k) => G(bake(G(box(0.26, 0.26, 0.26, 0.02, grey), box(0.2, 0.2, 0.2, 0.02, grey, { at: [0.09, 0.09, 0.07], rot: [0.5, 0.4, 0.3] }), box(0.18, 0.18, 0.2, 0.02, grey, { at: [-0.1, 0.05, -0.08], rot: [0.2, 0.9, 0.5 + k] })))));
    const clean = [G(ball(0.19, butter)), G(bake(G(puck(0.2, 0.2, 0.06, cobalt), puck(0.1, 0.22, 0.03, white)))), G(pill(0.13, 0.18, mat.plastic(C.pink), { rot: [0, 0, Math.PI / 2] }))]; const ask = canvasTex(96, 96, (c2) => { c2.fillStyle = C.ink; c2.fillRect(0, 0, 96, 96); c2.fillStyle = '#fff'; c2.font = `400 74px ${FONT.display}`; c2.textAlign = 'center'; c2.textBaseline = 'middle'; c2.fillText('?', 48, 52); }), odd = G(bake(G(pebble(0.4, 0.4, 0.4, 0.09, 0.06, ink)))), marks = new THREE.Group(), askMat = new THREE.MeshBasicMaterial({ map: ask, toneMapped: false });
    for (const r of [[0, 0, 0], [0, Math.PI / 2, 0], [0, Math.PI, 0], [0, -Math.PI / 2, 0], [-Math.PI / 2, 0, 0]]) { const q = mesh(new THREE.PlaneGeometry(0.27, 0.27).translate(0, 0, 0.202), askMat, { cast: false, receive: false, rot: r }); marks.add(q); } odd.add(K.bake(marks));
    g.add(bake(s), ...raw, ...clean, odd, shadow(5.3, 2.5, 0.35, '#17315a'));
    return { g, w: 4.8, h: 3, cy: 1.02, rx: 0.3, ry: -0.5, still: 2.35, tick(t) {
      const Y = 0.92, P = 2.1, c = Math.floor(t / P), u = (t % P) / P; clean.forEach((m, i) => { const mine = (i + 30 - (c % 3)) % 3; const x = mine === 0 ? u : mine === 2 ? 1 + u : -1; m.visible = x > 0.42; if (!m.visible) return; const f = x < 1 ? (x - 0.42) / 0.58 : x; m.position.set(lerp(0.1, 1.35, smooth(Math.min(1, f))) + (x > 1 ? (x - 1) * 0.55 : 0), Y - (x > 1.75 ? 0 : 0), 0); m.scale.setScalar(Math.max(0.001, x > 1 ? 1 - smooth((x - 1.75) / 0.25) : 1)); m.rotation.z = m === clean[2] ? 0 : -m.position.x * 3; });
      raw.forEach((m, i) => { const x = i ? u - 0.6 : u; m.visible = i ? u > 0.6 : u < 0.5; m.position.set(i ? lerp(-1.75, -1.35, smooth(x / 0.4)) : lerp(-1.35, -0.05, smooth(u / 0.45)), Y + 0.04 + (i ? 0.3 * (1 - smooth(x / 0.3)) : 0), 0); m.scale.setScalar(Math.max(0.001, i ? smooth(x / 0.2) : 1)); m.rotation.y = i ? 0.3 : 0.3 + u * 2; });
      const o = (t % (P * 2)) / (P * 2), q = clamp((o - 0.3) / 0.5); odd.visible = o > 0.06 && o < 0.85; const hop = o < 0.3 ? smooth((o - 0.06) / 0.24) : 1; odd.position.set(o < 0.3 ? lerp(-2, -0.36, hop) : -0.36 - q * 1.5, o < 0.3 ? 1.9 + Math.sin(hop * Math.PI) * 0.35 : Math.max(0.4, 1.9 + q * 1.2 - q * q * 4), 0.5 + q * 0.75); odd.rotation.set(o < 0.3 ? 0.2 : 0.2 + q * 5, 0.5 + o * 2, o < 0.3 ? 0 : q * 4); odd.scale.setScalar(Math.max(0.001, smooth((o - 0.06) / 0.08) * (1 - smooth((o - 0.76) / 0.08))));
    } };
  }

  const make = { radios, lane, horn, tracks, dome, wall }, PPU = 100, FAR = 90;
  const arts = []; for (const build of Object.values(make)) { const a = await build(), hold = new THREE.Group(), turn = new THREE.Group(); a.g.position.set(-(a.cx ?? 0), -a.cy, 0); turn.add(a.g); hold.add(turn); scene.add(hold); arts.push({ ...a, hold, turn, hov: spring(0, 120, 9), y: 0, r: 1, wide: 1 }); await stage.rest(); }
  camera.near = FAR - 14; camera.far = FAR + 14;
  const lay = () => {
    const { w, h } = stage, slots = K.places(stage.get('slots')); camera.fov = 2 * Math.atan(h / PPU / 2 / FAR) * 180 / Math.PI; camera.position.set(0, 0, FAR); camera.lookAt(0, 0, 0); camera.updateProjectionMatrix();
    arts.forEach((a, i) => { const q = slots[i]; if (!q) return; const k = Math.min(q.w / a.w, q.h / a.h) / PPU; a.hold.position.set((q.x + q.w / 2 - w / 2) / PPU, (h / 2 - (q.y + q.h / 2)) / PPU, 0); a.hold.scale.setScalar(Math.max(0.001, k)); a.y = a.hold.position.y; a.r = q.h / PPU; a.wide = q.w / PPU; });
  };
  stage.onResize(lay); stage.onSet((name) => { if (name === 'slots') lay(); });
  const at0 = sun.position.clone();
  stage.onFrame((dt, time) => {
    const vh = stage.vh, mid = stage.view * (vh + stage.h) - vh / 2, y = (stage.h / 2 - mid) / PPU, half = vh / PPU / 2; sun.position.copy(at0); sun.position.y += y; sun.target.position.set(0, y, 0);
    const px = stage.pointer.x * stage.w / 2 / PPU, py = stage.pointer.y * stage.h / 2 / PPU;
    for (const a of arts) {
      a.hold.visible = Math.abs(a.y - y) < half * 1.14 + a.r * 0.55; if (!a.hold.visible) continue; a.hov.to = stage.pointer.inside && Math.abs(px - a.hold.position.x) < a.wide / 2 && Math.abs(py - a.y) < a.r / 2 ? 1 : 0; a.hov.step(dt);
      a.turn.rotation.set(a.rx - (stage.pointer.inside ? stage.pointer.sy * 0.05 : 0) + a.hov.x * 0.06, a.ry + stage.pointer.sx * 0.12 + a.hov.x * 0.1, 0); a.turn.scale.setScalar(1 + a.hov.x * 0.05); a.tick(reduced ? a.still : time + a.still);
    }
  });
}

/* ================= two roads: what an installer does, and what a customer does ================= */
export async function flows(stage, K) {
  const { THREE, C, mat, mesh, box, puck, ball, cyl, icon, studio, blob, canvasTex, spring, clamp, lerp, smooth, reduced } = K;
  const { FACE, COBALT, BUTTER, skin, roundOutline, bevelRows, pebble, tray, sweep, bake, white, steel, faceZ } = shapes(K);
  const { scene, camera } = stage, G = (...m) => { const g = new THREE.Group(); if (m.length) g.add(...m); return g; }, put = (o, x, y, z) => { o.position.set(x, y, z); return o; };
  // One finish for all the plastic here, so each prop is welded into a single mesh.
  const ink = mat.plastic(FACE), cobalt = mat.plastic(COBALT), butter = mat.plastic('#FFCB3D'), rubber = mat.plastic('#26282F'), persimmon = mat.plastic(C.persimmon), pink = mat.plastic(C.pink), sky = mat.plastic('#8CC8FF'), chalk = mat.plastic('#F5F5F1');
  const { key: sun } = studio(stage, { area: 15, env: 0.62, key: 3, blur: 4, from: [-4, 8, 7] });
  /** A solid cut from a side view with rounded corners. */
  const cut = (pts, r, d, m, o = {}) => {
    const s = new THREE.Shape(), n = pts.length, P = pts.map(([x, y]) => new THREE.Vector2(x, y));
    P.forEach((p, i) => { const a = P[(i + n - 1) % n], b = P[(i + 1) % n], ra = Math.min(r, a.distanceTo(p) / 2.1), rb = Math.min(r, b.distanceTo(p) / 2.1), q = p.clone().lerp(a, ra / a.distanceTo(p)), e = p.clone().lerp(b, rb / b.distanceTo(p)); if (i) s.lineTo(q.x, q.y); else s.moveTo(q.x, q.y); s.quadraticCurveTo(p.x, p.y, e.x, e.y); });
    s.closePath(); const bv = o.bevel ?? 0.04, g = new THREE.ExtrudeGeometry(s, { depth: d - bv * 2, bevelEnabled: true, bevelThickness: bv, bevelSize: bv, bevelOffset: -bv, bevelSegments: 3, curveSegments: 5 }); g.translate(0, 0, -(d - bv * 2) / 2); return mesh(g, m, o);
  };
  const glow = (geo, c, at) => mesh(geo, K.mat.glow(c), { cast: false, receive: false, at });
  const bolt = 'M13 2L4 14h6l-1 8 9-12h-6z';

  /* ---- ten props, one per stop. Each stands on y = 0; play(a, t) moves it: a goes 0 to 1 while somebody is stopped there, t is how long. ---- */
  const props = {
    code() { // a QR code on a stand, being read
      const s = G(pebble(1.12, 1.12, 0.14, 0.18, 0.05, ink, { at: [0, 0.72, 0] }), pebble(0.98, 0.98, 0.04, 0.1, 0.015, chalk, { at: [0, 0.72, 0.075] }), tray(0.7, 0.42, 0.12, 0.14, 0.04, cobalt, { at: [0, 0.06, 0] }), pebble(0.3, 0.2, 0.1, 0.05, 0.03, cobalt, { at: [0, 0.17, 0] }));
      // 9 by 9 squares centred on the plate. As in a real code, nothing touches the three corner markers.
      const n = 9, u = 0.09, px = (i, j, w = 1, m = ink, z = 0.105) => s.add(box(u * w * 0.98, u * w * 0.98, 0.05, 0.01, m, { seg: 1, at: [(i + w / 2 - n / 2) * u, 0.72 + (n / 2 - j - w / 2) * u, z] }));
      for (const [i, j] of [[0, 0], [6, 0], [0, 6]]) { px(i, j, 3); px(i + 0.5, j + 0.5, 2, chalk, 0.111); px(i + 0.9, j + 0.9, 1.2, i ? cobalt : ink, 0.117); }
      ['....#....', '.........', '....#....', '....#....', '#.##.##.#', '.....#...', '....#.#.#', '.....##..', '....#..##'].forEach((r, j) => [...r].forEach((c, i) => { if (c === '#') px(i, j); }));
      const bar = glow(new THREE.CapsuleGeometry(0.026, 0.9, 4, 10).rotateZ(Math.PI / 2), C.persimmon, [0, 0.72, 0.165]);
      return { o: G(bake(s), bar), play(a, t) { bar.position.y = 0.72 + Math.cos(t * 3.4) * 0.39 * a + (1 - a) * 0.39; bar.scale.setScalar(Math.max(0.001, a)); } };
    },
    lock() { // a padlock that opens
      const s = G(tray(1.02, 0.5, 0.72, 0.2, 0.1, butter, { at: [0, 0.4, 0] }), faceZ(puck(0.13, 0.05, 0.02, ink, { at: [0, 0.46, 0.26] })), box(0.075, 0.2, 0.04, 0.02, ink, { at: [0, 0.35, 0.262] })), k = bake(G(sweep([[-0.28, -0.16, 0, 0.082], [-0.28, 0.2, 0, 0.082], [-0.2, 0.39, 0, 0.082], [0, 0.48, 0, 0.082], [0.2, 0.39, 0, 0.082], [0.28, 0.2, 0, 0.082], [0.28, -0.06, 0, 0.082]], steel, { seg: 34, rad: 14, side: [0, 0, 1] })));
      const hinge = G(put(k, 0.28, 0, 0)); hinge.position.set(-0.28, 0.76, 0); return { o: G(bake(s), hinge), play(a, t, v) { hinge.position.y = 0.74 + a * 0.1; hinge.rotation.y = -a * 0.85; } };
    },
    alive() { // one line past every settings screen, with something always running along it
      const s = G(tray(1.66, 1.02, 0.12, 0.2, 0.04, cobalt, { at: [0, 0.06, 0.14] })), cards = [[-0.5, chalk, butter], [0, pink, ink], [0.5, sky, chalk]].map(([x, m, k], i) => { const c = G(pebble(0.62, 1.04, 0.09, 0.12, 0.035, m, { at: [0, 0.55, 0] })); for (let j = 0; j < 2; j++) { const y = 0.9 - j * 0.18, on = (i + j) % 2; c.add(pebble(0.42, 0.075, 0.03, 0.036, 0.012, ink, { at: [0, y, 0.05] }), ball(0.062, k === ink ? chalk : k === chalk ? cobalt : k, { seg: 14, at: [on ? 0.12 : -0.1, y, 0.07] })); } const g = put(bake(c), x, 0.12, 0); g.rotation.y = 0.72; s.position.y = 0; return g; });
      const wire = sweep([[-0.74, 0.1, 0.46, 0.05], [-0.72, 0.34, 0.46, 0.05], [-0.5, 0.42, 0.47, 0.05], [0, 0.42, 0.47, 0.05], [0.5, 0.42, 0.47, 0.05], [0.72, 0.34, 0.46, 0.05], [0.74, 0.1, 0.46, 0.05]], butter, { seg: 44, rad: 12, side: [0, 0, 1] }), run = glow(new THREE.SphereGeometry(0.115, 18, 12), '#ffffff', [0, 0.42, 0.47]);
      return { o: G(bake(s), ...cards, bake(G(wire)), run), play(a, t) { run.position.x = Math.sin(t * 1.9 - 0.6) * 0.56; run.scale.setScalar(0.85 + 0.35 * a); cards.forEach((c, i) => { const w = a * Math.max(0, Math.sin(t * 5.6 - i * 1.1 + 0.4)); c.position.y = 0.12 + w * 0.09; }); } };
    },
    stamp() { // one write: it comes down once
      const s = G(tray(1.24, 0.94, 0.12, 0.16, 0.04, ink, { at: [0, 0.06, 0] }), tray(1.06, 0.78, 0.06, 0.08, 0.02, chalk, { at: [0, 0.14, 0] })), k = bake(G(tray(0.58, 0.44, 0.17, 0.09, 0.04, persimmon, { at: [0, 0.1, 0] }), tray(0.5, 0.36, 0.04, 0.06, 0.012, rubber, { at: [0, 0.0, 0] }), cyl(0.075, 0.13, 0.32, persimmon, { seg: 24, at: [0, 0.32, 0] }), ball(0.17, persimmon, { at: [0, 0.56, 0] })));
      const mark = bake(G(tray(0.46, 0.32, 0.016, 0.06, 0.005, cobalt, {}))); mark.position.set(0.12, 0.178, 0.14); const lines = bake(G(...[0, 1, 2].map((i) => tray(0.3, 0.035, 0.012, 0.015, 0.004, mat.plastic('#C4C7C9'), { at: [-0.32, 0.175, -0.2 + i * 0.12] }))));
      return { o: G(bake(s), lines, mark, k), play(a, t, v) { const down = v ? smooth(t / 0.16) * (1 - smooth((t - 0.42) / 0.4)) : 0, h = 0.62 - down * 0.42; k.position.set(0.12, h, 0.14); k.rotation.set(0, 0, -0.16 * (1 - down)); k.scale.set(1 + down * 0.06, 1 - down * 0.1, 1 + down * 0.06); mark.visible = !v || t > 0.2; } };
    },
    dials() { // three settings, and only the one that changed turns
      const s = G(tray(1.8, 0.62, 0.14, 0.2, 0.05, cobalt, { at: [0, 0.07, 0] }), pebble(1.94, 0.92, 0.2, 0.2, 0.07, white, { at: [0, 0.6, -0.06] })); for (const x of [-0.6, 0, 0.6]) for (let i = 0; i < 5; i++) { const q = lerp(-2.2, 2.2, i / 4); s.add(faceZ(cyl(0.022, 0.022, 0.02, ink, { seg: 10, at: [x + Math.sin(q) * 0.29, 0.6 + Math.cos(q) * 0.29, 0.045] }))); }
      const dial = (x, m, d, r) => { const g = put(bake(G(faceZ(puck(0.23, 0.17, 0.05, m, { seg: 36, at: [0, 0, 0.08] })), pebble(0.05, 0.17, 0.03, 0.022, 0.012, d, { at: [0, 0.1, 0.168] }))), x, 0.6, 0.04); g.rotation.z = r; return g; };
      const knobs = [dial(-0.6, ink, chalk, 0.9), dial(0, persimmon, chalk, 0), dial(0.6, ink, chalk, -1.5)], turn = spring(1.5, 90, 7), at = [-1.7, 0.4, 1.5, -0.6]; let k = 0, was = false;
      return { o: G(bake(s), ...knobs), play(a, t, v, dt) { if (v && !was) turn.to = at[k++ % 4]; was = v; knobs[1].rotation.z = turn.step(dt); knobs[1].scale.setScalar(1 + Math.max(0, a) * 0.16); } };
    },
    radar() { // a scanner on a mast
      const s = G(puck(0.42, 0.14, 0.05, cobalt, { at: [0, 0.07, 0] }), cyl(0.07, 0.12, 0.62, white, { seg: 24, at: [0, 0.42, 0] }), ball(0.16, butter, { at: [0, 0.82, 0] })), arcs = [0, 1, 2].map((i) => { const g = new THREE.Group(), r = 0.3 + i * 0.17; for (const d of [-1, 1]) g.add(sweep(Array.from({ length: 7 }, (_, k) => { const a = (d > 0 ? 0 : Math.PI) + lerp(-0.62, 0.62, k / 6); return [Math.cos(a) * r, Math.sin(a) * r, 0, 0.05]; }), cobalt, { seg: 14, rad: 10, side: [0, 0, 1] })); return put(bake(g), 0, 0.82, 0); });
      const sp = arcs.map(() => spring(1, 260, 15)); return { o: G(bake(s), ...arcs), play(a, t, v, dt) { arcs.forEach((g, i) => { sp[i].to = !v || (t * 1.3 - i * 0.16 + 1) % 1 < 0.62 ? 1 : 0; g.scale.setScalar(Math.max(0.001, sp[i].step(dt))); }); } };
    },
    glass() { // an hourglass: a short settle window
      const s = G(puck(0.4, 0.13, 0.05, cobalt, { at: [0, 0.56, 0] }), puck(0.4, 0.13, 0.05, cobalt, { at: [0, -0.56, 0] })); for (let i = 0; i < 3; i++) { const a = i / 3 * Math.PI * 2 + 0.5; s.add(cyl(0.035, 0.035, 1.05, white, { seg: 12, at: [Math.cos(a) * 0.32, 0, Math.sin(a) * 0.32] })); }
      const L = (p) => new THREE.LatheGeometry(new THREE.SplineCurve(p.map(([x, y]) => new THREE.Vector2(x, y))).getPoints(p.length * 4).map((q) => q.setX(Math.max(0, q.x))), 40), sand = mat.plastic('#FFC42E'), bulb = mesh(L([[0.02, -0.5], [0.22, -0.48], [0.27, -0.32], [0.2, -0.12], [0.045, 0], [0.2, 0.12], [0.27, 0.32], [0.22, 0.48], [0.02, 0.5]]), mat.glass('#ffffff', 0.32), { cast: false, receive: false });
      const heap = mesh(L([[0, -0.49], [0.2, -0.47], [0.24, -0.36], [0.19, -0.26], [0, -0.13]]), sand), rest = mesh(L([[0, 0.02], [0.05, 0.04], [0.14, 0.13], [0.15, 0.145], [0, 0.12]]), sand), g = put(G(bake(s), heap, rest, bulb), 0, 0.64, 0), flip = spring(0, 70, 8.5); let k = 0, was = false;
      return { o: g, play(a, t, v, dt) { if (v && !was) flip.to = ++k * Math.PI; was = v; const r = flip.step(dt), off = Math.abs(Math.sin(r)); g.rotation.z = r; g.position.y = 0.64 + off * 0.16; const low = Math.cos(r) > 0 ? 0 : Math.PI; heap.rotation.x = rest.rotation.x = low; const f = v ? smooth((t - 0.4) / 2.2) : 1; heap.scale.set(0.55 + 0.45 * f, 1, 0.55 + 0.45 * f); rest.scale.setScalar(Math.max(0.001, 1.5 - f * 0.9)); } };
    },
    mate() { // the charger from the poster, small, and glad to see you
      const eyes = canvasTex(128, 128), draw = (happy) => (g) => { g.fillStyle = happy ? BUTTER : '#0B0C11'; g.fillRect(0, 0, 128, 128); g.fillStyle = happy ? C.ink : '#8CCBFF'; const m = happy ? ['.###.', '##.##', '#...#'] : ['####.', '####.', '####.', '.##..']; for (const s of [0, 1]) m.forEach((r, j) => [...r].forEach((c, i) => { if (c !== '#') return; g.beginPath(); g.arc((s ? 73 : 18) + i * 9.6 + (happy || s ? 0 : 4), 48 + j * 9.6, 4.6, 0, 7); g.fill(); })); };
      eyes.redraw(draw(false)); let was = false;
      const s = G(tray(0.86, 0.66, 0.16, 0.22, 0.05, cobalt, { at: [0, 0.08, 0] }), pebble(0.36, 0.4, 0.24, 0.1, 0.04, cobalt, { at: [0, 0.3, -0.02] }), pebble(0.92, 1.02, 0.24, 0.28, 0.08, cobalt, { at: [0, 0.86, -0.12] }), pebble(0.96, 1.06, 0.26, 0.3, 0.1, white, { at: [0, 0.86, 0.06] }), pebble(0.78, 0.88, 0.06, 0.22, 0.025, ink, { at: [0, 0.86, 0.19] })), lamp = glow(new THREE.TorusGeometry(0.29, 0.035, 10, 44), '#7CC4FF', [0, 0.86, 0.225]), f = glow(new THREE.CircleGeometry(0.24, 32), '#ffffff', [0, 0.86, 0.228]); f.material.map = eyes;
      const o = G(bake(s), lamp, f), c0 = new THREE.Color('#7CC4FF'), c1 = new THREE.Color(BUTTER); return { o, play(a, t, v) { const h = v && t > 0.35; if (h !== was) { was = h; eyes.redraw(draw(h)); } lamp.material.color.copy(c0).lerp(c1, h ? 1 : 0); o.rotation.z = a * Math.sin(t * 7) * 0.05 * Math.exp(-t * 0.9); } };
    },
    photo() { // he kept a picture
      const pic = canvasTex(300, 320, (g) => {
        const rr = (x, y, w, h, r, f) => { g.beginPath(); g.roundRect(x, y, w, h, r); g.fillStyle = f; g.fill(); }; g.fillStyle = '#FFB5CC'; g.fillRect(0, 0, 300, 320); g.fillStyle = '#FFD3E0'; g.beginPath(); g.arc(150, 158, 132, 0, 7); g.fill();
        rr(116, 250, 68, 80, 12, COBALT); rr(62, 48, 176, 216, 54, '#fff'); rr(80, 66, 140, 180, 40, FACE); g.lineWidth = 9; g.strokeStyle = BUTTER; g.beginPath(); g.arc(150, 134, 52, 0, 7); g.stroke(); g.fillStyle = BUTTER;
        for (const s of [0, 1]) ['.###.', '##.##', '#...#'].forEach((r, j) => [...r].forEach((c, i) => { if (c === '#') { g.beginPath(); g.arc((s ? 157 : 115) + i * 7, 126 + j * 7, 3.4, 0, 7); g.fill(); } })); g.beginPath(); g.arc(150, 214, 18, 0, 7); g.fillStyle = COBALT; g.fill(); g.fillStyle = '#3A3D47'; g.beginPath(); g.arc(150, 214, 11, 0, 7); g.fill();
      });
      const s = G(pebble(1.06, 1.18, 0.12, 0.12, 0.045, persimmon, { at: [0, 0.6, 0] }), pebble(0.88, 1.0, 0.04, 0.05, 0.015, white, { at: [0, 0.6, 0.055] }), box(0.12, 0.9, 0.05, 0.02, ink, { at: [0, 0.44, -0.24], rot: [0.34, 0, 0] })), f = glow(new THREE.PlaneGeometry(0.74, 0.79), '#ffffff', [0, 0.62, 0.077]); f.material.map = pic;
      const o = G(bake(s), f); return { o, play(a, t, v) { o.rotation.x = -0.12; o.rotation.z = v ? Math.sin(t * 8.5) * 0.09 * Math.exp(-t * 1.6) : 0; o.position.y = a * 0.06; } };
    },
    house() { // the home screen, with its icons for windows
      const s = G(tray(1.5, 0.9, 0.1, 0.18, 0.035, mat.plastic('#A8D8A0'), { at: [0, 0.05, 0] }), box(1.02, 0.74, 0.62, 0.07, white, { at: [0, 0.46, 0] }), cut([[-0.66, 0], [0.66, 0], [0, 0.5]], 0.09, 0.84, persimmon, { at: [0, 0.82, 0] }), box(0.16, 0.36, 0.16, 0.03, ink, { at: [0.34, 1.16, -0.12] }), pebble(0.26, 0.42, 0.05, 0.09, 0.02, cobalt, { at: [0, 0.31, 0.31] }), ball(0.025, butter, { seg: 10, at: [0.07, 0.3, 0.35] }));
      for (const [x, y, m] of [[-0.33, 0.61, pink], [-0.33, 0.32, sky], [0.33, 0.32, mat.plastic(C.lilac)]]) s.add(pebble(0.2, 0.2, 0.06, 0.06, 0.02, m, { at: [x, y, 0.31] }));
      const lit = glow(skin(roundOutline(0.16, 0.16, 0.04), bevelRows(0.06, 0.02, 3)), '#C4C7C9', [0.33, 0.61, 0.315]), b = icon(bolt, { size: 0.13, depth: 0.03, bevel: 0.015, material: ink }); b.position.set(0.33, 0.61, 0.335); b.castShadow = b.receiveShadow = false;
      const puffs = [0, 1, 2].map(() => ball(0.09, chalk, { seg: 14, cast: false, receive: false })), c0 = new THREE.Color('#D5D7D3'), c1 = new THREE.Color(BUTTER); return { o: G(bake(s), lit, b, ...puffs), play(a, t, v) { lit.material.color.copy(c0).lerp(c1, a); puffs.forEach((p, i) => { const u = (t * 0.42 + i / 3) % 1; p.position.set(0.34 + Math.sin(u * 5) * 0.05 + u * 0.12, 1.36 + u * 0.55, -0.12); p.scale.setScalar(Math.max(0.001, a * Math.sin(u * Math.PI) * 1.1)); p.visible = p.scale.x > 0.001; }); } };
    },
  };

  /* ---- the two drivers ---- */
  // The shadow map holds whatever throws a shadow or receives one: a hub is inside its tyre's.
  const wheels = (x, w) => { const g = G(); for (const z of [-w, w]) g.add(faceZ(puck(0.15, 0.11, 0.035, rubber, { seg: 24, at: [0, 0, z] })), faceZ(puck(0.075, 0.13, 0.02, steel, { seg: 14, at: [0, 0, z] })), box(0.03, 0.1, 0.14, 0.01, ink, { seg: 1, at: [0, 0, z] })); const all = bake(g); all.children.forEach((m) => { if (m.material.metalness > 0.5) m.castShadow = m.receiveShadow = false; }); return put(all, x, 0.15, 0); };
  function van() {
    const b = G(cut([[-0.62, 0.13], [0.62, 0.13], [0.64, 0.42], [0.44, 0.5], [0.27, 0.86], [-0.62, 0.86]], 0.09, 0.56, butter), cut([[0.13, 0.5], [0.4, 0.5], [0.24, 0.78], [0.13, 0.78]], 0.04, 0.575, ink, { bevel: 0.012 }), cut([[-0.63, 0.14], [0.645, 0.14], [0.645, 0.22], [-0.63, 0.22]], 0.03, 0.58, white, { bevel: 0.015 }), cut([[0.37, 0.53], [0.425, 0.53], [0.285, 0.8], [0.23, 0.8]], 0.02, 0.44, ink, { bevel: 0.01 }));
    for (const z of [-0.13, 0.13]) b.add(box(0.84, 0.035, 0.035, 0.012, steel, { seg: 1, at: [-0.18, 0.95, z] })); for (let i = 0; i < 5; i++) b.add(box(0.03, 0.03, 0.26, 0.01, steel, { seg: 1, at: [-0.52 + i * 0.17, 0.95, 0] })); for (const x of [-0.46, 0.08]) b.add(box(0.05, 0.08, 0.34, 0.015, ink, { seg: 1, at: [x, 0.9, 0] }));
    for (const z of [-0.19, 0.19]) b.add(ball(0.055, chalk, { seg: 12, at: [0.63, 0.34, z] })); const mark = icon(bolt, { size: 0.3, depth: 0.08, bevel: 0.03, material: cobalt }); mark.position.set(-0.245, 0.54, 0.285); b.add(mark); return b;
  }
  function hatch() {
    const b = G(cut([[-0.58, 0.13], [0.6, 0.13], [0.62, 0.36], [0.4, 0.46], [-0.58, 0.48]], 0.1, 0.56, pink), cut([[-0.52, 0.4], [0.38, 0.4], [0.12, 0.76], [-0.36, 0.76]], 0.11, 0.5, pink), cut([[-0.42, 0.45], [-0.09, 0.45], [-0.09, 0.69], [-0.32, 0.69]], 0.04, 0.515, ink, { bevel: 0.012 }), cut([[-0.03, 0.45], [0.27, 0.45], [0.09, 0.69], [-0.03, 0.69]], 0.04, 0.515, ink, { bevel: 0.012 }), cut([[0.27, 0.46], [0.36, 0.46], [0.15, 0.735], [0.09, 0.735]], 0.02, 0.4, ink, { bevel: 0.01 }), cut([[-0.6, 0.14], [0.62, 0.14], [0.62, 0.21], [-0.6, 0.21]], 0.03, 0.575, white, { bevel: 0.015 }));
    for (const z of [-0.18, 0.18]) b.add(ball(0.06, chalk, { seg: 12, at: [0.6, 0.33, z] })); b.add(faceZ(puck(0.06, 0.02, 0.008, butter, { seg: 18, at: [-0.44, 0.37, 0.285] }))); return b;
  }
  const SX = 2.5, RY = 0.2, rows = []; for (const [n, kinds] of [['code', 'lock', 'alive', 'stamp', 'dials'], ['radar', 'glass', 'mate', 'photo', 'house']].entries()) {
    const hold = new THREE.Group(), strip = new THREE.Group(), s = G(tray(12.7, 2.02, 0.2, 0.42, 0.07, white, { at: [0, 0, 0.1] }), tray(12.4, 1.74, 0.08, 0.34, 0.02, rubber, { at: [0, -0.11, 0.1] }), tray(12.36, 0.74, 0.05, 0.26, 0.02, mat.plastic('#23252D'), { at: [0, 0.095, 0.62] }));
    for (let i = 0; i < 24; i++) s.add(tray(0.24, 0.05, 0.014, 0.02, 0.005, white, { lo: true, at: [-5.75 + i * 0.5, 0.124, 0.62] })); const under = blob(13.6, 2.9, 0.3, '#123a6b'); under.position.set(0, -0.15, 0.2); strip.add(bake(s, { cast: false }), under); hold.add(strip); hold.rotation.x = 0.36; scene.add(hold);
    const car = new THREE.Group(), body = G(bake(n ? hatch() : van())), axles = [wheels(-0.36, 0.25), wheels(0.36, 0.25)], turn = G(body, ...axles); car.add(turn); car.position.set(0, 0.12, 0.62); car.scale.setScalar(0.89); hold.add(car);
    await stage.rest(); const stops = []; for (const kind of kinds) {
      const p = props[kind](), at = new THREE.Group(), pad = bake(G(puck(0.92, 0.16, 0.06, white, { at: [0, 0, 0] }), puck(0.84, 0.06, 0.02, rubber, { at: [0, -0.08, 0] }))); const base = new THREE.Group(); base.rotation.y = -0.34; base.add(p.o); at.add(base, pad); at.rotation.x = 0.36; scene.add(at);
      stops.push({ p, at, base, pad, on: spring(0, 130, 12), pop: spring(1, 300, 12), t: 9, live: false, box: { x: 0, y: 0, w: 0, h: 0 } }); await stage.rest();
    }
    rows.push({ hold, strip, car, turn, body, axles, stops, x: spring(-SX * 2, 26, 9.4), yaw: spring(0, 90, 12), pitch: spring(0, 120, 9), at: 0, dir: 1, dwell: 2.2 + n * 1.3, taken: false, k: 1 });
  }
  const goto = (r, i) => { const d = i - r.at; if (d) r.dir = Math.sign(d); r.at = i; };
  const pickStop = (r, i) => { if (i < 0) return; r.taken = true; goto(r, i); const s = r.stops[i]; s.t = 0; s.live = false; s.pop.v = -3; };
  rows.forEach((r, n) => { pickStop(r, +stage.get(`stop${n}`, -1)); if (r.taken) r.x.x = (r.at - 2) * SX + 0.7; }); // picked before it was taken down
  let pointed = null, stale = false; // the stop whose words the mouse is on; whether something has a new place
  stage.onSet((name, v) => {
    if (name === 'stop0' || name === 'stop1') pickStop(rows[+name[4]], +v);
    else if (name === 'over') { const [n, i] = String(v).split(',').map(Number); pointed = v === '' ? null : rows[n].stops[i]; }
    else stale = true;
  });

  const PPU = 100, FAR = 90; camera.near = FAR - 14; camera.far = FAR + 14; let wide = true;

  // Down a list, each road is a flat strip behind its props, from the middle of the first to the middle of the last.
  const BACK = 3, sheet = new THREE.PlaneGeometry(1, 1), one = new THREE.Object3D();
  const asphalt = rows.map(() => mesh(sheet, mat.glow(C.ink), { cast: false, receive: false })), dashes = new THREE.InstancedMesh(sheet, mat.glow('#ffffff'), 100);
  dashes.frustumCulled = false; scene.add(...asphalt, dashes);
  /** Puts [o] on the strips' plane, where it covers these px of the window. */
  const onSheet = (o, x, y, w, h, z) => { const k = (FAR + z) / FAR / PPU; o.position.set((x + w / 2 - stage.w / 2) * k, (stage.h / 2 - y - h / 2) * k, -z); o.scale.set(w * k, h * k, 1); };
  const strips = () => {
    for (const m of [...asphalt, dashes]) m.visible = !wide;
    let n = 0; if (!wide) for (const [i, r] of rows.entries()) {
      const mid = r.stops.map((s) => s.box.y + s.box.h / 2), x = r.stops[0].box.x + r.stops[0].box.w / 2; onSheet(asphalt[i], x - 11, mid[0], 22, mid[4] - mid[0], BACK);
      for (let j = 0; j < 4; j++) for (let y = mid[j]; y < mid[j + 1] && n < 100; y += 20) { onSheet(one, x - 1.5, y, 3, Math.min(9, mid[j + 1] - y), BACK - 0.1); one.updateMatrix(); dashes.setMatrixAt(n++, one.matrix); }
    }
    dashes.count = n; dashes.instanceMatrix.needsUpdate = true;
  };
  const lay = () => {
    const { w, h } = stage; camera.fov = 2 * Math.atan(h / PPU / 2 / FAR) * 180 / Math.PI; camera.position.set(0, 0, FAR); camera.lookAt(0, 0, 0); camera.updateProjectionMatrix(); wide = !!+stage.get('wide', 1);
    for (const [n, r] of rows.entries()) {
      const spots = K.places(stage.get(`spots${n}`)); if (spots.length < 5) continue;
      r.stops.forEach((s, i) => { s.box = spots[i]; });
      const a = r.stops[0].box, z = r.stops[4].box, gap = (z.x - a.x) / 4, k = wide ? gap / SX / PPU : 0.52; r.k = k; r.hold.visible = wide; r.wideY = (h / 2 - (a.y + a.h)) / PPU + 0.42 * k; r.hold.position.set((a.x + z.x + a.w) / 2 / PPU - w / 2 / PPU, r.wideY, 0); r.hold.scale.setScalar(k);
      r.stops.forEach((s, i) => { const c = s.box, x = wide ? r.hold.position.x + (i - 2) * SX * k - 0.5 * k : (c.x + c.w / 2) / PPU - w / 2 / PPU, y = wide ? r.wideY : (h / 2 - (c.y + c.h)) / PPU + 0.24; s.at.position.set(x, y, 0); s.at.scale.setScalar(k); s.base.position.set(0, wide ? 0.1 : 0.08, wide ? -0.3 : 0); s.pad.visible = !wide; });
    }
    strips();
  };
  stage.onResize(() => { stale = true; });
  const under = () => { const p = stage.pointer, x = (p.x + 1) / 2 * stage.w, y = (1 - p.y) / 2 * stage.h; for (const r of rows) for (const s of r.stops) { const c = s.box; if (x > c.x && x < c.x + c.w && y > c.y - 10 && y < c.y + c.h) return [r, s]; } return null; };
  stage.onTap(() => { const h = under(); if (h) stage.emit('pick', `${rows.indexOf(h[0])},${h[0].stops.indexOf(h[1])}`); });
  let over = null; stage.onHover(() => { const h = stage.pointer.inside ? under() : null; over = h?.[1] ?? null; stage.tell('cursor', h ? 'pointer' : 'default'); });

  const at0 = sun.position.clone();
  stage.onFrame((dt, time) => {
    if (stale) { stale = false; lay(); }
    const vh = stage.vh, mid = stage.view * (vh + stage.h) - vh / 2, y = (stage.h / 2 - mid) / PPU; sun.position.copy(at0); sun.position.y += y; sun.target.position.set(0, y, 0);
    for (const r of rows) {
      if (!r.taken && !reduced && (r.dwell -= dt) < 0) { r.dwell = 3.4; let n = r.at + r.dir; if (n > 4 || n < 0) { r.dir *= -1; n = r.at + r.dir; } goto(r, n); }
      const to = (r.at - 2) * SX + 0.7, was = r.x.x; r.x.to = to; r.x.step(dt); r.yaw.to = r.dir < 0 ? Math.PI : 0; r.yaw.step(dt); const v = r.x.v; r.pitch.to = clamp((to - r.x.x) * -0.035 * r.dir * -1, -0.12, 0.12); r.pitch.step(dt);
      r.car.position.x = r.x.x; r.turn.rotation.y = r.yaw.x + Math.sin(r.yaw.x) * 0; r.body.rotation.z = r.pitch.x; r.body.position.y = Math.abs(Math.sin(r.x.x * 9)) * 0.012 * Math.min(1, Math.abs(v)); for (const a of r.axles) a.rotation.z -= (r.x.x - was) / 0.15 * (Math.cos(r.yaw.x) > 0 ? 1 : -1);
      r.stops.forEach((s, i) => {
        const here = i === r.at && (!wide || Math.abs(r.x.x - to) < 0.5); if (here && !s.live) { s.live = true; s.t = 0; s.pop.v = 2.4; } if (i !== r.at) s.live = false; const on = s.live; s.t += dt; s.on.to = on || pointed === s || over === s ? 1 : 0; const a = clamp(s.on.step(dt), -0.1, 1.2), b = s.pop.step(dt);
        s.base.scale.set(1.06 / Math.sqrt(b), 1.06 * b, 1.06 / Math.sqrt(b)); s.base.position.y = (wide ? 0.1 : 0.08) + Math.max(0, a) * 0.05; s.base.rotation.y = -0.34 + stage.pointer.sx * 0.1; s.p.play(reduced ? (on ? 1 : 0) : a, reduced ? 2.4 : s.t, on, dt);
      });
    }
  });
}
