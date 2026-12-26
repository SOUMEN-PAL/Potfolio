// The Shelf chapter: eleven side projects on a conveyor counter. Each project has a temperament: a prop that pops up beside its
// phone and does one thing. ApyLock locks itself. What is on the counter's front is in shelf-front.js.
//
// The page sets on "shelf":
//   projects  "key,screens,name" for each project, a line each, the oldest first. A key names its pictures, its colours and its prop
//   start     "5;0,0,1,...": the project in front and the screen each one shows. Only read when the scene is built
//   stand     "tall,face,scale,front": in px how tall the draft's stage is (the window goes on above it), how far down the window
//             the counter's front begins, how big one unit is there, and how high the front is. 0 for a thin lip
//   heading   its words, for the page on the laptop's screen
//   title     where the ink of the heading ends, in px down the window. Nothing that flies or hops goes over it
//   name      "x,y,w,h": where the name may stand on the front, in letters. "" where the page writes it itself
//   ticket    "x,y,w,h": the paper of the ticket. "" where there is none
//   print     "index", then a line for each thing printed on the ticket: "T x y size weight word" with y the baseline, or
//             "R x y w h radius colour", all in px from the paper's corner
//   plain     the project whose words the page now writes on the resting ticket itself; -1 while it leaves them to the scene
//   press     "next" | "back" | "screen" | "again" | "go,5": what the page's keys do
//   wheel     px the wheel or a trackpad went sideways
//   catch     1 each time the key that lies over Pip is pressed
//   kept      "" when the page starts anew. Else it is the scene's own: how far the props have got
// The page hears from "shelf":
//   chosen  "0".."10"        the project in front. It changes while the belt still runs
//   shots   "0,0,1,..."      the screen each project shows
//   flat    "0".."10" | "-1" the project whose ticket lies still, so that the page can write its words
//   phones  "x,y,w,h ..."    where each project stands once the belt rests, in px; "0,0,0,0" for one that is out of sight
//   pads    "x,y,w,h x,y,w,h" | ""   the two arrows in the ramp, where there is room for them
//   news    "front" | "past" | "screen" | "ticket" | "again" | "measured" | "locked"   what happened. ShelfCopy has the words
//   cursor  "pointer" | "grab" | "grabbing" | "default"
//   pip     as in top.js
import { mergeGeometries } from '../three/BufferGeometryUtils.js';
import { RoundedBoxGeometry } from '../three/RoundedBoxGeometry.js';
import { front } from './shelf-front.js';
import { root, tuft, soil, crumb, vinyl, earth } from './carrot.js';

export default async function (stage, K) {
  const { THREE, C, mat, clamp, lerp, smooth, mesh, puck, cyl, icon, canvasTex, FONT } = K;
  const { scene, camera } = stage, still = stage.reduced;

  /* ---------- what is on the shelf ---------- */
  const LOOKS = {
    calculator: [C.white, C.persimmon], country_quiz: [C.sky, C.cobalt], unit_converter: [C.ink, C.persimmon], tip_calculator: [C.lilac, C.ink], quotify: [C.butter, C.ink], veggito: [C.cobalt, C.butter],
    stock_up: [C.white, C.cobalt], apylock: [C.sky, C.persimmon], habito: [C.butter, C.persimmon], this_website: [C.ink, C.butter], bookamovie: [C.cobalt, C.butter],
  };
  // How long each prop is left alone to finish.
  const BUSY = { calculator: 1.1, country_quiz: 0.9, unit_converter: 1.9, tip_calculator: 0.9, quotify: 0.9, veggito: 1.1, stock_up: 1.7, apylock: 3.7, habito: 1.35, this_website: 1.1, bookamovie: 1.6 };
  const [first, shots] = String(stage.get('start', '0;')).split(';');
  const items = String(stage.get('projects', '')).split('\n').map((line, i) => {
    const [key, screens, ...name] = line.split(',');
    return { i, key, name: name.join(','), shots: +screens, shot: +(shots.split(',')[i] || 0), look: LOOKS[key], tex: [], hover: K.spring(0, 200, 18), press: K.spring(0, 320, 15) };
  });
  const N = items.length, LOCK = items.findIndex((it) => it.key === 'apylock'), wrap = (d) => d - N * Math.round(d / N), mod = (g) => ((g % N) + N) % N;
  // What outlives the scene when it is taken down: that the belt has rolled in, and how far the props have got.
  const kept = JSON.parse(stage.get('kept') || '{"marks":{}}'), back = !!kept.rolled, keep = () => stage.keep('kept', JSON.stringify(kept));
  let cur = clamp(Math.round(+first), 0, N - 1);

  /* ---------- geometry helpers ---------- */
  // Paints a kit mesh and bakes its transform, so many parts can become one draw call.
  const paint = (m, color) => {
    m.updateMatrix(); let g = m.geometry.clone().applyMatrix4(m.matrix); if (g.index) g = g.toNonIndexed();
    for (const k of Object.keys(g.attributes)) if (k !== 'position' && k !== 'normal') g.deleteAttribute(k);
    const n = g.attributes.position.count, c = new THREE.Color(color), a = new Float32Array(n * 3);
    for (let i = 0; i < n; i++) { a[i * 3] = c.r; a[i * 3 + 1] = c.g; a[i * 3 + 2] = c.b; }
    g.setAttribute('color', new THREE.BufferAttribute(a, 3)); return g;
  };
  // The kit's box and plate with fewer facets: there are a lot of them here.
  const box = (w, h, d, r, material, o) => mesh(new RoundedBoxGeometry(w, h, d, 2, Math.min(r, w / 2.01, h / 2.01, d / 2.01)), material, o);
  const plate = (w, h, t, r, material, { bevel: b, segs = 3, curve = 7, ...o }) => {
    const g = new THREE.ExtrudeGeometry(K.rrect(w - b * 2, h - b * 2, r - b), { depth: t - b * 2, bevelEnabled: true, bevelThickness: b, bevelSize: b, bevelSegments: segs, curveSegments: curve });
    g.translate(0, 0, -(t - b * 2) / 2); return mesh(g, material, o);
  };
  const M0 = mat.plastic(C.white), painted = mat.plastic(C.white, { vertexColors: true, roughness: 0.36 });
  const fuse = (parts) => mergeGeometries(parts.map(([m, c]) => paint(m, c)));
  const at = (m, x, y, z, rx = 0, ry = 0, rz = 0) => { m.position.set(x, y, z); m.rotation.set(rx, ry, rz); return m; };

  // The counter follows a wide circle whose nearest point to you is the belt's middle (0, 0, 0).
  const R = 10.4, A = 0.86, FRONT = 1.78;
  const arcGroup = new THREE.Group(); arcGroup.position.z = -R; scene.add(arcGroup);
  const ring = (z0, z1, y0, y1, e, material, o = {}) => {
    const r0 = R + z0, r1 = R + z1, p = [new THREE.Vector2(r1, (y0 + y1) / 2)], n = e < 0.04 ? 1 : 2;
    const corner = (x, y, a) => { for (let i = 0; i <= n; i++) { const t = a + (i / n) * Math.PI / 2; p.push(new THREE.Vector2(x + Math.cos(t) * e, y + Math.sin(t) * e)); } };
    corner(r1 - e, y1 - e, 0); corner(r0 + e, y1 - e, Math.PI / 2); corner(r0 + e, y0 + e, Math.PI); corner(r1 - e, y0 + e, Math.PI * 1.5); p.push(p[0].clone());
    return mesh(new THREE.LatheGeometry(p, 60, -A, A * 2), material, o);
  };

  /* ---------- light ---------- */
  const { floor, key } = K.studio(stage, { area: 11, floor: -2, shade: '#8a1c45', opacity: 0.36, key: 3.1, blur: 9, from: [-4, 8.5, 6.5] });

  /* ---------- the counter ---------- */
  const red = mat.plastic(C.persimmon), redSoft = mat.plastic(C.persimmon, { roughness: 0.55, clearcoat: 0.25 });
  const LIP = 0.27;
  const lip = [
    [ring(-0.95, FRONT, -LIP, 0, 0.075, M0), C.persimmon], [ring(-0.95, -0.72, -LIP, 0.13, 0.06, M0), C.persimmon],        // deck and back rail
    [ring(FRONT - 0.17, FRONT - 0.045, -LIP - 0.055, -LIP + 0.01, 0.02, M0), C.chalk],                                     // pale seam under the lip
    [ring(-0.47, 0.47, -0.02, 0.018, 0.012, M0), '#1d1e22'], [ring(-0.56, -0.47, -0.02, 0.06, 0.03, M0), C.chalk], [ring(0.47, 0.56, -0.02, 0.06, 0.03, M0), C.chalk], // belt and its guides
  ];
  arcGroup.add(mesh(fuse(lip), painted)); await stage.rest();
  const face = mesh(new THREE.LatheGeometry([new THREE.Vector2(R + FRONT - 0.12, -1), new THREE.Vector2(R + FRONT - 0.12, 0)], 60, -A, A * 2), redSoft); arcGroup.add(face);
  const plinth = ring(-0.8, FRONT - 0.04, -0.13, 0, 0.05, red); arcGroup.add(plinth);

  const onArc = (m4, phi, z, y, s = 1, rx = 0) => { _o.position.set(Math.sin(phi) * (R + z), y, Math.cos(phi) * (R + z)); _o.rotation.set(rx, phi, 0, 'YXZ'); _o.scale.setScalar(s); _o.updateMatrix(); return m4.copy(_o.matrix); };
  const _o = new THREE.Object3D(), _m = new THREE.Matrix4();
  const many = (m, n, cast = false) => { const im = new THREE.InstancedMesh(m.geometry, m.material, n); im.castShadow = cast; im.receiveShadow = true; im.frustumCulled = false; arcGroup.add(im); return im; };

  const GAP = 1.5, CLEAT = GAP / 10, CLEATS = 104;
  const cleats = many(mesh(new THREE.CylinderGeometry(0.03, 0.03, 0.88, 6).rotateX(Math.PI / 2), mat.rubber('#3a3c43')), CLEATS);
  const lipScrews = many(cyl(0.045, 0.05, 0.03, mat.plastic(C.chalk), { seg: 18 }), 24);
  { lipScrews.geometry.rotateX(Math.PI / 2); let k = 0; for (let i = 0; i < 24; i++) { const phi = (i - 11.5) * 0.081; lipScrews.setMatrixAt(k++, onArc(_m, phi, FRONT + 0.002, -LIP / 2)); } }
  const feet = many(puck(0.2, 0.2, 0.05, mat.rubber('#1d1e22'), { seg: 16 }), 10, true);
  const placeFeet = (y) => { for (let i = 0; i < 10; i++) feet.setMatrixAt(i, onArc(_m, (i - 4.5) * 0.158, FRONT - 0.36, y)); feet.instanceMatrix.needsUpdate = true; };

  await stage.rest();
  // The turntable the chosen one steps onto, with a lamp for each project round its rim.
  const PZ = 1.36, POD = 0.93, TOP = 0.1;
  const pod = new THREE.Group(); pod.position.set(0, 0, PZ); scene.add(pod);
  pod.add(puck(POD, 0.36, 0.05, mat.plastic(C.ink), { at: [0, -0.15, 0], seg: 72 }));
  const halo = mesh(new THREE.TorusGeometry(POD - 0.075, 0.022, 6, 80), new THREE.MeshBasicMaterial({ color: C.white, toneMapped: false }), { cast: false, receive: false, at: [0, 0.036, 0], rot: [Math.PI / 2, 0, 0] }); pod.add(halo);
  const platter = new THREE.Group(); pod.add(platter); await stage.rest();
  {
    const tooth = paint(mesh(new THREE.BoxGeometry(0.035, 0.05, 0.03), M0, { at: [0, 0.05, 0.81] }), '#d99a10'), parts = [paint(puck(0.81, 0.09, 0.03, M0, { at: [0, 0.055, 0], seg: 72 }), C.butter)];
    for (let i = 0; i < 44; i++) parts.push(tooth.clone().applyMatrix4(_m.makeRotationY((i / 44) * Math.PI * 2)));
    platter.add(mesh(mergeGeometries(parts), painted));
  }
  const lampOff = new THREE.Color('#5a5c64'), lampOn = new THREE.Color(C.butter), _c = new THREE.Color();
  const lamps = new THREE.InstancedMesh(new THREE.SphereGeometry(0.043, 12, 7), new THREE.MeshBasicMaterial({ toneMapped: false }), N); lamps.frustumCulled = false; pod.add(lamps);
  for (let i = 0; i < N; i++) { const a = (i - (N - 1) / 2) * 0.17; _o.position.set(Math.sin(a) * (POD - 0.005), -0.15, Math.cos(a) * (POD - 0.005)); _o.rotation.set(0, 0, 0); _o.scale.set(1, 1, 1); _o.updateMatrix(); lamps.setMatrixAt(i, _o.matrix); lamps.setColorAt(i, lampOff); }

  // The name in moulded letters, the ticket with the words, and the arrow buttons in the ramp.
  await stage.rest(); const sign = front(stage, K, { M0, painted, fuse, plate, at, R, FRONT, LIP }), { arrows } = sign; await stage.rest();
  let armed = true;
  const placeArrows = (phi, fits) => { armed = fits; sign.placeArrows(phi, fits); };

  /* ---------- the phones ---------- */
  const W = 1.2, H = 2.38, T = 0.27, SW = 0.96, SH = SW * (600 / 269);
  const bodyParts = (color, accent) => {
    const z = T / 2, p = [
      [plate(W, H, T, 0.27, M0, { bevel: 0.08, segs: 4 }), color],
      [plate(SW + 0.045, SH + 0.045, 0.02, 0.17, M0, { bevel: 0.006, segs: 1, curve: 5, at: [0, 0, z] }), '#0c0c0f'],
      [box(0.06, 0.24, 0.1, 0.028, M0, { at: [W / 2 + 0.005, 0.56, 0] }), accent],
      [box(0.06, 0.44, 0.1, 0.028, M0, { at: [W / 2 + 0.005, 0.12, 0] }), accent],
      [box(0.06, 0.2, 0.1, 0.028, M0, { at: [-W / 2 - 0.005, 0.62, 0] }), accent],
      [box(0.3, 0.05, 0.11, 0.024, M0, { at: [0, H / 2 + 0.002, 0] }), accent],
    ];
    return p;
  };
  // The cradle, seen from the side: sloped front for the label, a slot, and a back rest. +x of the shape is towards you.
  const cradleGeo = (() => {
    const s = new THREE.Shape(); const e = 0.03;
    [[0.42, e], [0.32, 0.34], [0.2, 0.34], [0.17, 0.2], [-0.15, 0.2], [-0.23, 0.62], [-0.36, 0.6], [-0.42, e]].forEach(([x, y], i) => (i ? s.lineTo(x, y) : s.moveTo(x, y))); s.closePath();
    const w = 1.18, g = new THREE.ExtrudeGeometry(s, { depth: w, bevelEnabled: true, bevelSize: e, bevelThickness: e, bevelSegments: 4 });
    g.translate(0, 0, -w / 2); g.rotateY(-Math.PI / 2); return g;
  })();
  const cradles = new THREE.InstancedMesh(cradleGeo, mat.plastic(C.chalk), N); cradles.castShadow = cradles.receiveShadow = true; cradles.frustumCulled = false; scene.add(cradles);

  // All the names on one sheet, printed on the cradles.
  await stage.rest(); const CW = 512, CH = 140, ROWS = Math.ceil(N / 2), names = canvasTex(CW * 2, CH * ROWS, (g) => {
    g.fillStyle = C.ink; g.textAlign = 'center'; g.textBaseline = 'middle';
    items.forEach(({ name, i }) => { let px = 92; do { g.font = `400 ${px -= 2}px ${FONT.display}`; } while (g.measureText(name).width > CW - 24); g.fillText(name, CW * ((i % 2) + 0.5), CH * ((i >> 1) + 0.53)); });
  });
  const nameMat = new THREE.MeshStandardMaterial({ map: names, transparent: true, roughness: 0.6, polygonOffset: true, polygonOffsetFactor: -2, depthWrite: false });
  const nameTag = (i, w = 1.02) => {
    const g = new THREE.PlaneGeometry(w, (w * CH) / CW), uv = g.attributes.uv;
    for (let k = 0; k < 4; k++) uv.setXY(k, ((i % 2) + uv.getX(k)) / 2, 1 - ((i >> 1) + 1 - uv.getY(k)) / ROWS);
    return mesh(g, nameMat, { cast: false });
  };

  // Screens slide from one picture to the next, and dim when their phone is waiting on the belt.
  // A screen that waits for its picture, or never gets it (kit.js has the same grey).
  const blank = canvasTex(4, 4, (g) => { g.fillStyle = '#c4c7c9'; g.fillRect(0, 0, 4, 4); });
  const screenGeo = K.screenMesh(null, SW, SH, 0.145).geometry;
  const screenMat = () => new THREE.ShaderMaterial({
    uniforms: { a: { value: blank }, b: { value: blank }, t: { value: 0 }, k: { value: 1 } },
    vertexShader: 'varying vec2 u;void main(){u=uv;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}',
    fragmentShader: `uniform sampler2D a,b;uniform float t,k;varying vec2 u;
      vec2 fit(vec2 p){return (p-.5)*vec2(.975,.988)+.5;}
      void main(){float e=1.-t;vec3 c;
        if(u.x>e&&t>0.)c=texture2D(b,fit(vec2(u.x-e,u.y))).rgb;
        else c=texture2D(a,fit(vec2(u.x+t*.35,u.y))).rgb*(1.-.45*t)*mix(1.,smoothstep(-.16,.02,e-u.x)*.35+.65,step(.001,t));
        gl_FragColor=vec4(c*k,1.);
        #include <colorspace_fragment>
      }`,
  });
  const LEAN = -0.1, hits = []; let tower = null;
  for (const it of items) {
    await stage.rest();
    const unit = it.unit = new THREE.Group(); scene.add(unit);
    const tag = nameTag(it.i); it.body = new THREE.Group(); unit.add(it.body);
    if (it.shots) {
      at(tag, 0, 0.187, 0.408, -0.312); unit.add(tag);
      it.body.position.set(0, 0.22, 0.02);
      const m = mesh(fuse(bodyParts(...it.look)), painted); m.position.y = H / 2; it.body.add(m);
      it.mat = screenMat(); const s = mesh(screenGeo, it.mat, { cast: false, receive: false, at: [0, H / 2, T / 2 + 0.0125] });
      const gl = it.glare = mesh(screenGeo, K.sheen(), { cast: false, receive: false, at: [0, H / 2, T / 2 + 0.0145] }); it.body.add(s, gl);
      // The outline of what stands on the turntable: its top as it leans and sways, and its corners.
      it.crown = [[-0.33, H, 0.055], [0.33, H, 0.055], [-0.33, H, -0.055], [0.33, H, -0.055], [-0.14, H + 0.027, 0.05], [0.14, H + 0.027, 0.05]];
      it.rim = [-1, 1].flatMap((s) => [-1, 1].flatMap((d) => [0, H + 0.027].map((y) => [s * (W / 2 + 0.035), y, (d * T) / 2])));
    } else await buildTower(it, tag);
    const hit = mesh(new THREE.BoxGeometry(1.3, 2.7, 0.8), M0, { at: [0, 1.35, 0] }); hit.visible = false; hit.userData.i = it.i; unit.add(hit); hits.push(hit);
  }

  /* ---------- BookAMovie: a backend, so it is a rack that prints tickets ---------- */
  async function buildTower(it, tag) {
    tower = it; it.crown = [[-0.24, 2.93, 0.13], [-0.24, 2.93, -0.09], [0.42, 2.62, 0.13]]; it.rim = [[-0.7, 2.93, 0.13], [-0.7, 0, 0.43], [0.72, 2.62, 0.13], [0.72, 2.62, -0.09], [0.62, 0, 0.43], [0.62, 0, -0.43]];
    const CODE39 = { A: '100001001', B: '001001001', E: '100011000', I: '001001100', K: '100000011', M: '101000010', O: '100010010', V: '011000001', '*': '010010100' };
    const B = C.cobalt, K0 = '#141519', g = it.body, p = [[box(1.24, 0.34, 0.86, 0.07, M0, { at: [0, 0.17, 0] }), C.chalk]];
    at(tag, 0, 0.17, 0.434); g.add(tag);
    const y = [0.63, 1.17, 1.71];
    y.forEach((v, k) => { p.push([box(1.16, 0.5, 0.74, 0.1, M0, { at: [0, v, 0] }), B], [box(1, 0.1, 0.6, 0.02, M0, { at: [0, v - 0.27, 0] }), K0]); for (const s of [-1, 1]) p.push([at(cyl(0.03, 0.03, 0.02, M0, { seg: 14 }), s * 0.49, v + 0.17, 0.372, Math.PI / 2), C.chalk]); if (k < 2) p.push([at(cyl(0.085, 0.085, 0.03, M0, { seg: 28 }), 0.4, v - 0.03, 0.37, Math.PI / 2), K0]); });
    for (let k = 0; k < 5; k++) p.push([box(0.5, 0.036, 0.03, 0.015, M0, { at: [-0.2, y[2] - 0.13 + k * 0.065, 0.366] }), K0]);
    // the lock on the front door: sessions and roles
    p.push([at(puck(0.15, 0.07, 0.025, M0, { seg: 36 }), 0.31, y[2], 0.385, Math.PI / 2), C.chalk], [at(cyl(0.036, 0.036, 0.02, M0, { seg: 18 }), 0.31, y[2] + 0.025, 0.42, Math.PI / 2), K0], [box(0.032, 0.09, 0.02, 0.008, M0, { at: [0.31, y[2] - 0.025, 0.42] }), K0]);
    // the ticket mouth
    p.push([box(0.74, 0.17, 0.1, 0.045, M0, { at: [-0.115, y[1] + 0.02, 0.38] }), C.chalk], [box(0.67, 0.045, 0.04, 0.015, M0, { at: [-0.115, y[1] + 0.02, 0.42] }), K0]);
    // projector arm
    p.push([box(0.86, 0.12, 0.3, 0.05, M0, { at: [0.02, 2.0, 0] }), K0], [box(0.12, 0.44, 0.12, 0.04, M0, { at: [-0.22, 2.2, -0.12] }), K0], [box(0.1, 0.3, 0.12, 0.04, M0, { at: [0.36, 2.14, -0.12] }), K0]);
    await stage.rest(); g.add(mesh(fuse(p), painted)); g.scale.setScalar(0.95); await stage.rest();
    const reel = (r, x, yy, holes) => {
      const s = new THREE.Shape(); s.absarc(0, 0, r - 0.02, 0, Math.PI * 2); const hole = (cx, cy, q) => { const h = new THREE.Path(); h.absarc(cx, cy, q, 0, Math.PI * 2, true); s.holes.push(h); };
      for (let i = 0; i < holes; i++) { const a = (i / holes) * Math.PI * 2; hole(Math.cos(a) * r * 0.6, Math.sin(a) * r * 0.6, r * 0.22); }
      const disc = (z) => { const q = new THREE.ExtrudeGeometry(s, { depth: 0.02, bevelEnabled: true, bevelSize: 0.02, bevelThickness: 0.02, bevelSegments: 2, curveSegments: 15 }); const m = mesh(q, M0); m.position.z = z; return m; };
      const w = new THREE.Group(); w.position.set(x, yy, 0.02);
      w.add(mesh(fuse([[disc(0.05), C.butter], [disc(-0.09), C.butter], [at(cyl(r * 0.84, r * 0.84, 0.1, M0, { seg: 30 }), 0, 0, -0.01, Math.PI / 2), K0], [at(puck(r * 0.17, 0.07, 0.02, M0, { seg: 24 }), 0, 0, 0.11, Math.PI / 2), C.persimmon]]), painted)); g.add(w); return w;
    };
    it.reels = [reel(0.46, -0.24, 2.47, 5), reel(0.3, 0.42, 2.32, 5)];
    it.leds = new THREE.InstancedMesh(new THREE.SphereGeometry(0.045, 16, 12), new THREE.MeshBasicMaterial({ toneMapped: false }), 2); g.add(it.leds);
    y.slice(0, 2).forEach((v, k) => { it.leds.setMatrixAt(k, new THREE.Matrix4().makeTranslation(0.4, v - 0.03, 0.385)); it.leds.setColorAt(k, lampOn); });
    // the ticket: a strip that bends out of the mouth and hangs
    await stage.rest();
    const TW = 0.62, TL = 0.84, n = 22, geo = new THREE.PlaneGeometry(TW, TL, 1, n), pos = geo.attributes.position, uv = geo.attributes.uv;
    const face = canvasTex(496, 672, (c, w, h) => {
      c.fillStyle = '#fffdf6'; c.fillRect(0, 0, w, h); c.fillStyle = C.persimmon; c.fillRect(0, 0, w, 150);
      c.fillStyle = C.ink; c.textAlign = 'center'; c.font = `400 62px ${FONT.display}`; c.fillText('BookAMovie', w / 2, 98);
      c.font = `400 58px ${FONT.display}`; c.fillText('Spring', w / 2, 250); c.fillText('Boot', w / 2, 312); c.font = `700 46px ${FONT.text}`; c.fillText('Java 17', w / 2, 388);
      let x = 56; for (const ch of '*BOOKAMOVIE*') { [...CODE39[ch]].forEach((q, k) => { const b = q === '1' ? 6 : 2; if (k % 2 === 0) c.fillRect(x, 440, b, 130); x += b; }); x += 2; } // Code 39: it scans
      c.globalCompositeOperation = 'destination-out'; for (let i = 0; i < 9; i++) { c.beginPath(); c.arc(31 + i * 54, h, 17, 0, 7); c.fill(); } for (const s of [0, w]) { c.beginPath(); c.arc(s, 172, 22, 0, 7); c.fill(); }
    });
    const tk = it.ticket = mesh(geo, new THREE.MeshStandardMaterial({ map: face, side: THREE.DoubleSide, roughness: 0.75, alphaTest: 0.5 }));
    tk.position.set(-0.115, y[1] + 0.02, 0.43); g.add(tk);
    it.feed = (len) => { // len of paper is out of the mouth; row 0 of the plane is the loose end
      for (let j = 0; j <= n; j++) {
        const s = Math.max(0, len - (1 - j / n) * TL) , bend = 0.11, a = Math.min(s / bend, 1.42), r = s <= bend * 1.42 ? 0 : s - bend * 1.42;
        const z = bend * Math.sin(a) + Math.cos(1.42) * r + 0.10 * r * r, yy = -bend * (1 - Math.cos(a)) - Math.sin(1.42) * r + 0.03 * r * r;
        for (let q = 0; q < 2; q++) { const v = j * 2 + q; pos.setXYZ(v, (q ? 1 : -1) * TW / 2, yy, z); uv.setXY(v, q, 1 - j / n); }
      }
      pos.needsUpdate = uv.needsUpdate = true; geo.computeVertexNormals(); tk.visible = len > 0.02;
    };
    it.feed(TL); it.TL = TL;
  }
  async function printTicket(it) {
    if (it.busy) return; it.busy = true; it.press.v += 5;
    const tk = it.ticket, p0 = tk.position.clone();
    await stage.tween(0.5, (t) => { tk.position.set(p0.x + t * 1.1, p0.y + t * 1.5 - 0.2 * Math.sin(t * 3.1), p0.z + t * 1.3); tk.rotation.set(-t * 2.2, t * 1.4, -t * 1.2); tk.scale.setScalar(1 - t * t * 0.98); }, (t) => t * t);
    tk.position.copy(p0); tk.rotation.set(0, 0, 0); tk.scale.setScalar(1); it.feed(0);
    it.spin = 7; for (let k = 1; k <= 4; k++) { await stage.tween(0.2, (t) => it.feed(it.TL * (k - 1 + t) / 4), K.ease.out); it.press.v += 0.9; await stage.wait(0.05); }
    it.busy = false;
  }

  /* ---------- temperaments: one prop per project, on a lift beside the turntable ---------- */
  // Every prop is a function of T, the seconds since it was told to perform. That makes it easy to interrupt, repeat or skip to the end.
  const GREEN = '#2FA36B', DARK = '#141519', PLAT = 0.1;
  const part = (...p) => mesh(fuse(p), painted), group = (parent, ...kids) => { const g = new THREE.Group(); if (kids.length) g.add(...kids); parent?.add(g); return g; };
  const span = (t, a, b) => clamp((t - a) / (b - a)), osc = (t, f, d) => (t <= 0 ? 0 : Math.exp(-d * t) * Math.sin(Math.PI * 2 * f * t));
  const land = (t, f, d) => (t <= 0 ? 0 : 1 - Math.exp(-d * t) * Math.cos(Math.PI * 2 * f * t));      // 0 to 1 with an overshoot
  const squash = (g, t, amp) => { const s = 1 - amp * (t <= 0 ? 0 : Math.exp(-9 * t) * Math.cos(Math.PI * 7 * t)); g.scale.set(1 / Math.sqrt(s), s, 1 / Math.sqrt(s)); };
  const kick = (n) => { items[cur].press.v += n; };
  const printed = (map, o) => new THREE.MeshPhysicalMaterial({ map, roughness: 0.42, clearcoat: 0.5, clearcoatRoughness: 0.25, ...o });

  await stage.rest(); const orange = root(); await stage.rest(); const green = tuft(); await stage.rest(); const plot = soil(); await stage.rest(); // Veggito's carrot and its soil
  const MAKE = {
    // Calculator: a fat equals key that presses itself.
    calculator: () => {
      const s = new THREE.Shape(); [[0.29, 0.03], [0.29, 0.09], [-0.1, 0.55], [-0.2, 0.55], [-0.29, 0.03]].forEach(([x, y], i) => (i ? s.lineTo(x, y) : s.moveTo(x, y)));
      const w = new THREE.ExtrudeGeometry(s, { depth: 0.56, bevelEnabled: true, bevelSize: 0.03, bevelThickness: 0.03, bevelSegments: 3 }); w.translate(0, 0, -0.28); w.rotateY(-Math.PI / 2);
      const g = group(null, part([mesh(w, M0), C.chalk])), tilt = group(g), a = 0.17;
      tilt.position.set(0, 0.34, 0.115); tilt.rotation.x = -0.703;
      const cap = group(tilt, part([box(0.54, 0.54, 0.24, 0.1, M0), C.cobalt], [box(0.32, 0.08, 0.03, 0.014, M0, { at: [0, 0.08, 0.118] }), C.white], [box(0.32, 0.08, 0.03, 0.014, M0, { at: [0, -0.08, 0.118] }), C.white]));
      return { g, cues: [[0.62, () => kick(2.6)]], pose(t) {
        const press = t < 0.55 ? -0.35 * smooth(span(t, 0.2, 0.5)) : t < 0.62 ? lerp(-0.35, 1, span(t, 0.55, 0.62)) : t < 0.86 ? 1 : 1 - land(t - 0.86, 4.2, 8);
        cap.position.z = a - press * 0.13; squash(g, t - 0.62, 0.12);
      } };
    },
    // Country Quiz: a globe with a good spin on it.
    country_quiz: () => {
      const LAND = [[-168, 66, -140, 70, -95, 72, -80, 62, -56, 52, -66, 44, -81, 30, -97, 26, -88, 16, -78, 8, -95, 16, -106, 22, -124, 40, -130, 55, -165, 60], [-55, 60, -22, 70, -30, 82, -60, 80], [-78, 8, -60, 8, -35, -7, -40, -22, -58, -38, -68, -54, -74, -45, -70, -18, -81, -5],
        [-16, 20, -6, 35, 10, 37, 32, 31, 43, 12, 51, 11, 40, -4, 36, -22, 20, -35, 12, -17, 9, 4, -8, 5], [-9, 37, -9, 43, 0, 49, 8, 57, 6, 62, 25, 71, 60, 69, 100, 77, 140, 73, 179, 68, 160, 60, 142, 50, 130, 42, 121, 30, 108, 20, 105, 9, 100, 14, 90, 22, 80, 8, 72, 20, 58, 25, 44, 13, 36, 30, 28, 37, 15, 38, 3, 43], [114, -22, 130, -12, 142, -11, 153, -27, 146, -39, 130, -32, 116, -35], [-180, -74, 180, -74, 180, -90, -180, -90]];
      const map = canvasTex(1024, 512, (c, w, h) => { c.fillStyle = C.cobalt; c.fillRect(0, 0, w, h); c.fillStyle = c.strokeStyle = C.butter; c.lineWidth = 12; c.lineJoin = 'round'; for (const p of LAND) { c.beginPath(); for (let i = 0; i < p.length; i += 2) c.lineTo(((p[i] + 180) / 360) * w, ((90 - p[i + 1]) / 180) * h); c.closePath(); c.fill(); c.stroke(); } });
      const g = group(null), tilt = group(g), r = 0.29; tilt.position.y = 0.5; tilt.rotation.z = -0.38;
      const arc = mesh(new THREE.TorusGeometry(r + 0.05, 0.026, 8, 26, Math.PI), M0, { rot: [0, 0, -Math.PI / 2] });
      g.add(part([puck(0.23, 0.08, 0.03, M0, { at: [0, 0.04, 0], seg: 32 }), C.ink], [cyl(0.03, 0.04, 0.14, M0, { seg: 12, at: [0, 0.12, 0] }), C.ink]));
      tilt.add(part([arc, C.ink], [ballLow(0.04, 0, r + 0.05, 0), C.persimmon], [ballLow(0.04, 0, -r - 0.05, 0), C.persimmon]));
      const earth = mesh(new THREE.SphereGeometry(r, 32, 20), printed(map)); tilt.add(earth);
      return { g, pose(t, time) { earth.rotation.y = -2.95 - 25 * Math.exp(-1.25 * Math.max(0, t - 0.2)) + time * 0.12; tilt.rotation.z = -0.38 + osc(t - 0.2, 5, 2.4) * 0.05; } };
    },
    // Unit Converter: a tape measure that shoots up, measures the phone and snaps back.
    unit_converter: () => {
      const L = 2.6, map = canvasTex(64, 1040, (c, w, h) => { c.fillStyle = '#FFFDF6'; c.fillRect(0, 0, w, h); c.fillStyle = C.ink; c.font = `400 25px ${FONT.display}`; c.textAlign = 'right'; c.textBaseline = 'middle'; for (let i = 0; i < 80; i++) { const y = i * 13; c.fillRect(0, y - 1.5, i % 5 ? 14 : 26, 3); if (i % 5 === 0 && i) c.fillText(i / 5, w - 5, y); } });
      map.wrapT = THREE.RepeatWrapping;
      const x = -0.1, g = group(null, part([plate(0.6, 0.5, 0.3, 0.16, M0, { bevel: 0.05, at: [0, 0.29, 0] }), C.butter], [box(0.52, 0.09, 0.24, 0.04, M0, { at: [0, 0.055, 0] }), C.ink],
        [at(puck(0.17, 0.03, 0.012, M0, { seg: 32 }), 0, 0.29, 0.155, Math.PI / 2), C.ink], [at(puck(0.09, 0.03, 0.012, M0, { seg: 24 }), 0, 0.29, 0.17, Math.PI / 2), C.chalk], [box(0.25, 0.06, 0.18, 0.025, M0, { at: [x, 0.545, 0] }), C.ink]));
      const tape = group(g); tape.position.set(x, 0.55, 0);
      const blade = mesh(new THREE.BoxGeometry(0.17, 1, 0.014).translate(0, 0.5, 0), new THREE.MeshStandardMaterial({ map, roughness: 0.5 })), hook = part([box(0.21, 0.035, 0.1, 0.01, M0), C.steel], [box(0.21, 0.1, 0.025, 0.01, M0, { at: [0, -0.035, 0.045] }), C.steel]); tape.add(blade, hook);
      return { g, cues: [[1.66, () => kick(1.8)]], pose(t) {
        const full = (TOP + 0.24 + H - PLAT) / PS - 0.55, e = t < 0.34 ? 0 : t < 1.52 ? land(t - 0.34, 2.2, 11) : 1 - span(t, 1.52, 1.66) ** 2, l = Math.min(0.04 + Math.max(0, e) * (full - 0.04), under() - 0.6);
        blade.scale.y = l; map.repeat.y = l / L; map.offset.y = 1 - l / L; hook.position.y = l; tape.rotation.z = e > 0.5 ? -osc(t - 0.5, 2.6, 2.6) * 0.07 : 0; g.rotation.z = osc(t - 1.66, 4, 7) * 0.16; squash(g, t < 1 ? t - 0.34 : t - 1.66, t < 1 ? -0.1 : 0.2);
      } };
    },
    // Tip Calculator: a coin lands on the stack. Ask again and the stack grows.
    tip_calculator: () => {
      const g = group(null), MAX = 9, h = 0.082, coin = fuse([[puck(0.25, 0.08, 0.02, M0, { seg: 30 }), C.butter], [puck(0.19, 0.086, 0.004, M0, { seg: 26 }), '#D99A10'], [puck(0.165, 0.09, 0.004, M0, { seg: 26 }), C.butter], [cyl(0.2525, 0.2525, 0.026, M0, { seg: 30 }), '#C98A0A'], [box(0.06, 0.1, 0.2, 0.012, M0), '#B97F06']]);
      const im = new THREE.InstancedMesh(coin, painted, MAX); im.castShadow = im.receiveShadow = true; im.frustumCulled = false; g.add(im);
      const J = [[0, 0, 0], [0.02, 0.01, 1], [-0.018, 0.012, 2.1], [0.012, -0.02, 0.4], [-0.02, -0.004, 1.7], [0.016, 0.016, 2.6], [0, -0.018, 0.9], [-0.014, 0.01, 1.4], [0.01, 0, 0.2]], me = { n: 5 };
      return Object.assign(me, { g, cues: [[0.52, () => kick(0.8)]], mark(n) { if (n) im.count = me.n = n; return me.n; }, begin(first) { me.n = first || me.n >= MAX ? 5 : me.n + 1; im.count = me.n; }, pose(t) {
        const top = me.n - 1, q = span(t, 0.2, 0.52), up = (1 - q * q) * clamp(under() - 0.34 - top * h, 0.3, 1.5) + Math.abs(osc(t - 0.52, 3.2, 8)) * 0.24, tip = osc(t - 0.52, 5.5, 5) * 0.24;
        for (let i = 0; i < me.n; i++) { const [jx, jz, a] = J[i], last = i === top; _o.position.set(jx, 0.04 + i * h + (last ? up : 0), jz); _o.rotation.set(last ? (1 - q) * 7.5 + tip : 0, a, last ? tip * 0.6 : 0, 'XYZ'); _o.scale.setScalar(1); _o.updateMatrix(); im.setMatrixAt(i, _o.matrix); }
        im.instanceMatrix.needsUpdate = true; squash(g, t - 0.52, 0.1);
      } });
    },
    // QUOTIFY: two quotation marks that lean in to listen.
    quotify: () => {
      const comma = 'M9.4 5 C9.4 9.8 7.2 13.4 3 15.4 L1.4 12.9 C3.6 11.7 4.8 10.6 5.1 9.3 A4.3 4.3 0 1 1 9.4 5 Z', two = [comma, comma.replace(/^M9\.4/, 'M20').replace('C9.4 9.8 7.2 13.4 3 15.4 L1.4 12.9 C3.6 11.7 4.8 10.6 5.1 9.3', 'C20 9.8 17.8 13.4 13.6 15.4 L12 12.9 C14.2 11.7 15.4 10.6 15.7 9.3').replace('1 1 9.4 5', '1 1 20 5')];
      const make = (open) => { const m = icon(two, { size: 0.72, depth: 0.19, bevel: 0.045, material: M0 }); m.geometry.computeBoundingBox(); if (open) m.rotation.z = Math.PI; m.position.y = -m.geometry.boundingBox.min.y; return group(null, part([m, C.cobalt])); };
      const g = make(false), l = make(true);
      return { g, l, pose(t, time) {
        const back = smooth(span(t, 0.12, 0.42)) * 0.16, e = t < 0.46 ? -back : -0.16 + land(t - 0.46, 2.1, 4.6) * 0.42, breathe = Math.sin(time * 1.7) * 0.015;
        g.rotation.z = e + breathe; l.rotation.z = -e - breathe; for (const m of [g, l]) m.rotation.y = (m === g ? -0.3 : 0.3);
      } };
    },
    // Veggito: a carrot that drops in, leaves up.
    veggito: () => {
      const g = group(null, part([cyl(0.31, 0.25, 0.3, M0, { seg: 28, at: [0, 0.15, 0] }), C.chalk], [puck(0.335, 0.09, 0.03, M0, { seg: 32, at: [0, 0.3, 0] }), C.chalk]), mesh(plot, earth(), { cast: false }));
      const carrot = group(g, mesh(orange, vinyl())), leafy = group(carrot, mesh(green, vinyl())); leafy.position.y = 0.31;
      const crumbs = new THREE.InstancedMesh(crumb(0.032), earth(), 8); crumbs.castShadow = true; crumbs.frustumCulled = false; g.add(crumbs);
      const me = {}; return Object.assign(me, { g, cues: [[0.72, () => kick(1.6)]], begin(first) { me.first = first; }, pose(t) {
        const rest = 0.44, hit = 0.72, s = t - hit, high = under() - 0.85; let y, spin = 0;
        if (t < hit) { const u = span(t, 0.12, 0.4), d = span(t, 0.4, hit); y = me.first ? lerp(Math.min(2.1, high), rest, d * d) : t < 0.4 ? lerp(rest, Math.min(1.55, high), 1 - (1 - u) ** 2) : lerp(Math.min(1.55, high), rest, d * d); spin = me.first ? (1 - d) * 2.6 : smooth(span(t, 0.14, 0.66)) * Math.PI * 2; } else y = rest - osc(s, 3, 9) * 0.1;
        carrot.scale.setScalar(me.first ? Math.max(0.001, smooth(span(t, 0.28, 0.42))) : 1); carrot.position.set(0, y, 0); carrot.rotation.z = 0.1 + spin + osc(s, 3.4, 3.2) * 0.3; leafy.rotation.z = osc(s - 0.05, 3.4, 2.4) * 0.34 - (t < hit && t > 0.4 ? 0.1 : 0); squash(g, s, 0.12);
        for (let i = 0; i < 8; i++) { const a = i * 2.4, v = 1 + (i % 3) * 0.35, h = 0.36 + s * (1.6 + (i % 4) * 0.4) - 4.9 * s * s; _o.position.set(Math.cos(a) * (0.1 + s * v * 0.55), h, Math.sin(a) * (0.1 + s * v * 0.55)); _o.rotation.set(s * 9, a, 0, 'XYZ'); _o.scale.setScalar(s > 0 && h > 0.02 ? 1 : 0.0001); _o.updateMatrix(); crumbs.setMatrixAt(i, _o.matrix); } crumbs.instanceMatrix.needsUpdate = true;
      } });
    },
    // STOCK UP: three bars that jump. One of them thinks better of it.
    stock_up: () => {
      const g = group(null, part([box(0.74, 0.13, 0.32, 0.05, M0, { at: [0, 0.065, 0] }), C.ink])), me = { lv: [0.34, 0.5, 0.42], from: [0.2, 0.2, 0.2], k: 1, fell: -1 };
      const up = new THREE.Color(GREEN), down = new THREE.Color(C.persimmon), bars = [-1, 0, 1].map((s) => { const m = mesh(new RoundedBoxGeometry(0.18, 0.12, 0.2, 2, 0.05).translate(0, -0.06, 0), new THREE.MeshPhysicalMaterial({ color: GREEN, roughness: 0.42, clearcoat: 0.55, clearcoatRoughness: 0.22 }), { at: [s * 0.225, 0.1, 0] }); const y0 = m.geometry.attributes.position.array.slice(); m.top = (h) => { const p = m.geometry.attributes.position; for (let i = 0; i < p.count; i++) p.array[i * 3 + 1] = y0[i * 3 + 1] > -0.0601 ? Math.max(0, y0[i * 3 + 1] + h) : 0; p.needsUpdate = true; }; m.frustumCulled = false; g.add(m); return m; });
      const SETS = [[0.56, 0.15, 0.86], [0.16, 0.5, 0.8], [0.52, 0.84, 0.15]];
      return Object.assign(me, { g, cues: [[1.52, () => kick(0.9)]], mark(k) { if (k !== undefined) { me.k = k; me.lv = me.from = SETS[k]; } return me.k; }, begin(first) { me.fell = first ? -1 : me.lv.indexOf(Math.min(...me.lv)); me.k = (me.k + 1) % 3; me.from = first ? [0.34, 0.4, 0.46] : me.lv; me.lv = SETS[me.k]; }, pose(t) {
        bars.forEach((m, i) => {
          const lose = me.lv[i] < 0.3, high = lose ? 0.8 : me.lv[i], t0 = 0.3 + i * 0.07, crouch = smooth(span(t, 0.08, t0)) * 0.08;
          let y = t < t0 ? me.from[i] - crouch : lerp(me.from[i] - crouch, high, land(t - t0, 2.6, 7)); if (lose) { const q = span(t, 1.24, 1.52); y = lerp(y, me.lv[i], q * q) + (t > 1.52 ? Math.abs(osc(t - 1.52, 3, 8)) * 0.1 : 0); m.rotation.z = t < 1.52 ? osc(t - 0.98, 7, 1) * 0.07 : 0; } else m.rotation.z = 0;
          m.material.color.copy(up).lerp(down, Math.max(lose ? span(t, 1.1, 1.24) : 0, i === me.fell ? 1 - span(t, t0, t0 + 0.12) : 0));
          if (m.at !== y) { m.at = y; m.top(y); }
        });
      } });
    },
    // ApyLock: blocks the apps that pull you away, so it starts with itself.
    apylock: () => {
      const it = items[LOCK], HB = H - 0.01, S0 = HB - 0.1, N0 = 13, SL = (S0 - 0.12) / N0, z = T / 2 + 0.05, on = group(it.body);
      const slat = fuse([[box(SW + 0.08, SL - 0.006, 0.05, 0.02, M0), C.grey], [box(SW + 0.06, 0.02, 0.03, 0.008, M0, { at: [0, -SL / 2, -0.005] }), C.steel]]), slats = new THREE.InstancedMesh(slat, painted, N0); slats.castShadow = slats.receiveShadow = true; slats.frustumCulled = false; on.add(slats);
      const sign = group(on, part([plate(0.9, 0.36, 0.04, 0.09, M0, { bevel: 0.014 }), C.ink])), words = K.decal('Not now.', { width: 0.82, color: '#FFFFFF' }); words.position.z = 0.0215; sign.add(words);
      const lock = group(scene, part([plate(0.42, 0.34, 0.2, 0.09, M0, { bevel: 0.045, at: [0, 0.17, 0] }), C.butter], [at(cyl(0.04, 0.04, 0.02, M0, { seg: 16 }), 0, 0.195, 0.1, Math.PI / 2), C.ink], [box(0.034, 0.1, 0.02, 0.008, M0, { at: [0, 0.14, 0.1] }), C.ink]));
      const arch = new THREE.TorusGeometry(0.115, 0.034, 8, 18, Math.PI), hoop = group(lock, part([mesh(arch, M0, { at: [0.115, 0.13, 0] }), C.steel], [cyl(0.034, 0.034, 0.2, M0, { seg: 12, at: [0, 0.03, 0] }), C.steel], [cyl(0.034, 0.034, 0.12, M0, { seg: 12, at: [0.23, 0.07, 0] }), C.steel])); hoop.position.set(-0.115, 0.31, 0);
      const A0 = new THREE.Vector3(), B0 = new THREE.Vector3(), qa = new THREE.Quaternion(), qb = new THREE.Quaternion(), me = { shut: 0, first: true }, END = 2.9;
      me.draw = (shut) => { on.visible = shut > 0.004; const y0 = S0 + (1 - shut) * N0 * SL; for (let i = 0; i < N0; i++) { const y = y0 - (i + 0.5) * SL; _o.position.set(0, y, z); _o.rotation.set(0, 0, 0); _o.scale.setScalar(y > S0 - 0.02 ? 0.0001 : 1); _o.updateMatrix(); slats.setMatrixAt(i, _o.matrix); } slats.instanceMatrix.needsUpdate = true; const sy = y0 - N0 * SL * 0.4; sign.position.set(0, sy, z + 0.045); sign.visible = sy < S0 - 0.16; };
      return Object.assign(me, { g: group(null), lock, hold: true, cues: [[0.36, () => kick(3.4)], [0.84, () => kick(3)], [END, () => { if (it.queued) { it.queued = false; nextScreen(it); } }]], begin(first) { me.first = first; }, busy: (t) => t > 0.12 && t < END,
        pose(t) {
          const away = act !== LOCK || cur !== LOCK; if (still) t = t < END ? (t > 0.1 ? 1.2 : 0) : 9;
          const down = span(t, 0.22, 0.36), open = smooth(span(t, 3.02, 3.62)); me.shut = away ? Math.max(0, me.shut - 0.12) : t < 0.22 ? 0 : t < 3.02 ? down * down - Math.abs(osc(t - 0.36, 4, 9)) * 0.05 : 1 - open; me.draw(me.shut);
          // the padlock: flies in, holds the shutter shut, has a think, and hops off to the lift
          it.body.updateWorldMatrix(true, false); A0.set(0, H * 0.17, z + 0.13).applyMatrix4(it.body.matrixWorld); it.body.getWorldQuaternion(qa); B0.set(HX, PLAT + 0.012, HZ); qb.setFromEuler(_o.rotation.set(0, -0.25, 0));
          const inn = span(t, me.first ? 0.56 : 0.05, 0.84), out = span(t, 2.96, 3.36), e = t < 2 ? (me.first ? inn * inn : smooth(inn)) : 1 - smooth(out);
          if (me.first && t < 2) { lock.position.copy(A0); lock.position.y = Math.min(A0.y + (1 - e) * 1.5, roofLock); lock.position.z += (1 - e) * 1.1; lock.quaternion.copy(qa); } else { lock.position.lerpVectors(B0, A0, e); lock.position.y += Math.sin(Math.PI * e) * 0.6; lock.position.z += Math.sin(Math.PI * e) * 0.35; lock.quaternion.slerpQuaternions(qb, qa, e); }
          lock.rotateZ(osc(t - 0.84, 3, 4) * 0.3 + osc(t - 2.3, 7, 3.5) * 0.22);
          const u = land(t - 2.72, 4, 9), shutHoop = me.first || t > 2 ? u : 1 - span(t, 0.8, 0.86); hoop.position.y = 0.31 + shutHoop * 0.09; hoop.rotation.y = shutHoop * 0.7;
          const s = away ? lift.x : me.first ? (t < 0.56 ? 0.0001 : 1) : 1; lock.scale.setScalar(Math.max(0.0001, s * PS)); lock.visible = s > 0.01 && act === LOCK;
        } });
    },
    // Habito: a tick that stamps itself. Ask again tomorrow.
    habito: () => {
      const g = group(null), pad = group(g), me = { n: 0, at: [-0.157, 0.0825] }, GR = (i) => [-0.157 + (i % 3) * 0.157, 0.0825 - ((i / 3) | 0) * 0.168]; pad.position.set(-0.05, 0.02, -0.05); pad.scale.setScalar(1.12); pad.rotation.x = -0.42;
      const paper = canvasTex(280, 210, (c, w, h) => { c.fillStyle = '#FFFFFF'; c.fillRect(0, 0, w, h); for (let i = 0; i < 6; i++) { const x = 52 + (i % 3) * 88, y = 56 + ((i / 3) | 0) * 94; c.fillStyle = '#CDD2DB'; c.beginPath(); c.roundRect(x - 36, y - 36, 72, 72, 15); c.fill(); if (i < me.n) { c.strokeStyle = GREEN; c.lineWidth = 17; c.lineCap = c.lineJoin = 'round'; c.beginPath(); c.moveTo(x - 20, y + 2); c.lineTo(x - 6, y + 17); c.lineTo(x + 22, y - 18); c.stroke(); } } });
      pad.add(part([plate(0.58, 0.56, 0.08, 0.07, M0, { bevel: 0.02, at: [0, 0.28, 0] }), C.white], [plate(0.58, 0.14, 0.09, 0.05, M0, { bevel: 0.02, at: [0, 0.49, 0.005] }), C.persimmon], [box(0.05, 0.12, 0.05, 0.02, M0, { at: [-0.15, 0.56, 0.02] }), C.ink], [box(0.05, 0.12, 0.05, 0.02, M0, { at: [0.15, 0.56, 0.02] }), C.ink]), mesh(new THREE.PlaneGeometry(0.5, 0.375), new THREE.MeshStandardMaterial({ map: paper, roughness: 0.8 }), { cast: false, at: [0, 0.215, 0.0415] }));
      const stamp = group(g, part([box(0.17, 0.07, 0.17, 0.025, M0, { at: [0, 0.035, 0] }), C.ink], [cyl(0.035, 0.055, 0.12, M0, { seg: 14, at: [0, 0.12, 0] }), C.cobalt], [ballLow(0.078, 0, 0.22, 0), C.cobalt]));
      const P0 = new THREE.Vector3(0.21, 0, 0.19), P1 = new THREE.Vector3(), P2 = new THREE.Vector3();
      return Object.assign(me, { g, mark(n) { if (n !== undefined) { me.n = n; me.at = GR(Math.min(n, 5)); paper.redraw(); } return me.n; }, cues: [[0.78, () => { me.n++; note(); paper.redraw(); kick(1.2); }]], begin() { if (me.n >= 6) { me.n = 0; paper.redraw(); } me.at = GR(me.n); }, pose(t) {
        const [bx, by] = me.at, go = smooth(span(t, 0.15, 0.5)), hitIn = span(t, 0.66, 0.78), off = smooth(span(t, 0.9, 1.3)), away = t < 0.9 ? go : 1 - off;
        pad.updateMatrix(); P1.set(bx, 0.22 + by, 0.42).applyMatrix4(pad.matrix); P2.set(bx, 0.22 + by, 0.045).applyMatrix4(pad.matrix);
        stamp.position.lerpVectors(P0, P1, away); if (t < 0.9) stamp.position.lerp(P2, hitIn * hitIn * hitIn); else stamp.position.lerpVectors(P0, P2, away); stamp.position.y += Math.sin(Math.PI * away) * 0.14; stamp.position.z += t > 0.9 ? Math.sin(Math.PI * away) * 0.22 : 0; stamp.rotation.x = away * (Math.PI / 2 - 0.42);
        pad.rotation.x = -0.42 - osc(t - 0.78, 4, 7) * 0.14; squash(g, t - 0.78, 0.06);
      } });
    },
    // My website: a laptop that opens on the page you are looking at.
    this_website: () => {
      const g = group(null), keys = []; g.rotation.y = -0.12; for (let r = 0; r < 3; r++) for (let k = 0; k < 8; k++) keys.push([mesh(new THREE.BoxGeometry(0.066, 0.016, 0.05), M0, { at: [-0.28 + k * 0.08, 0.066, -0.13 + r * 0.066] }), C.ink]);
      g.add(part([K.slab(0.78, 0.52, 0.06, 0.06, M0, { at: [0, 0.03, 0] }), C.cobalt], [mesh(new THREE.BoxGeometry(0.2, 0.004, 0.13), M0, { at: [0, 0.0615, 0.15] }), '#1B37C4'], ...keys));
      const lid = group(g, part([K.slab(0.78, 0.52, 0.045, 0.06, M0, { at: [0, 0, 0.26] }), C.cobalt], [K.slab(0.73, 0.47, 0.012, 0.04, M0, { at: [0, -0.02, 0.26], bevel: 0.004 }), DARK])); lid.position.set(0, 0.087, -0.25);
      const page = canvasTex(420, 260, (c, w, h) => {
        const R0 = (x, y, a, b, r, f) => { c.fillStyle = f; c.beginPath(); c.roundRect(x, y, a, b, r); c.fill(); }; c.fillStyle = C.pink; c.fillRect(0, 0, w, h);
        c.fillStyle = C.ink; c.font = `400 33px ${FONT.display}`; c.fillText(stage.get('heading', ''), 16, 42);
        c.fillStyle = C.persimmon; c.beginPath(); c.moveTo(0, 158); c.quadraticCurveTo(w / 2, 204, w, 158); c.lineTo(w, 236); c.quadraticCurveTo(w / 2, 262, 0, 236); c.fill();
        [[22, C.lilac], [88, C.butter], [294, C.chalk], [360, C.sky]].forEach(([x, f]) => { R0(x, 72, 42, 88, 9, f); R0(x + 5, 78, 32, 76, 5, '#33353C'); }); R0(156, 158, 108, 40, 20, C.ink); R0(166, 154, 88, 22, 11, C.butter); R0(183, 48, 54, 108, 11, C.cobalt); R0(189, 55, 42, 94, 6, '#FFFFFF');
      });
      const view = mesh(new THREE.PlaneGeometry(0.68, 0.42), new THREE.MeshBasicMaterial({ map: page, toneMapped: false }), { cast: false, receive: false, at: [0, -0.0275, 0.265], rot: [Math.PI / 2, 0, 0] }); lid.add(view);
      const me = {}; return Object.assign(me, { g, begin(first) { me.first = first; }, pose(t) {
        const shut = me.first ? 0 : 1 - span(t, 0, 0.16) ** 2, open = t < 0.42 ? shut : land(t - 0.42, 2, 6.5); lid.rotation.x = -open * 1.86; view.material.color.setScalar(t < 0.42 ? shut : 0.06 + 0.94 * span(t, 0.78, 0.86) * (t > 0.9 && t < 0.95 ? 0.6 : 1)); squash(g, t - 0.16, me.first ? 0 : 0.1);
      } });
    },
    // BookAMovie: popcorn, and one kernel that was late.
    bookamovie: () => {
      const g = group(null), tub = new THREE.CylinderGeometry(0.33, 0.24, 0.52, 28, 1).toNonIndexed(), n = tub.attributes.position.count, col = new Float32Array(n * 3), a = new THREE.Color(C.white), b = new THREE.Color(C.persimmon);
      for (let i = 0; i < n; i += 3) { const x = (tub.attributes.position.getX(i) + tub.attributes.position.getX(i + 1) + tub.attributes.position.getX(i + 2)) / 3, z = (tub.attributes.position.getZ(i) + tub.attributes.position.getZ(i + 1) + tub.attributes.position.getZ(i + 2)) / 3, k = Math.floor(((Math.atan2(x, z) / (Math.PI * 2) + 1) * 28) / 2) % 2 ? a : b; for (let j = 0; j < 3; j++) k.toArray(col, (i + j) * 3); }
      tub.deleteAttribute('uv'); tub.setAttribute('color', new THREE.BufferAttribute(col, 3)); g.add(mesh(tub, painted, { at: [0, 0.26, 0] }), part([mesh(new THREE.TorusGeometry(0.33, 0.022, 6, 28), M0, { at: [0, 0.52, 0], rot: [Math.PI / 2, 0, 0] }), C.white]));
      const lump = (x, y, z, r, c) => [mesh(new THREE.IcosahedronGeometry(r, 1), M0, { at: [x, y, z] }), c], corn = fuse([lump(0, 0.02, 0, 0.075, '#FFF6DC'), lump(0.07, -0.01, 0.02, 0.055, '#FFF6DC'), lump(-0.05, 0.02, 0.05, 0.058, '#FFF1C8'), lump(-0.01, -0.03, -0.06, 0.055, '#FFF1C8'), lump(0.02, -0.055, 0.03, 0.036, '#F2B22A')]);
      const PILE = [[0, 0.62, 0.02], [0.17, 0.56, 0.1], [-0.16, 0.57, 0.12], [0.02, 0.56, 0.21], [-0.2, 0.55, -0.06], [0.2, 0.55, -0.08], [0.03, 0.58, -0.16], [-0.09, 0.64, -0.05], [0.1, 0.645, 0.0], [-0.06, 0.63, 0.11], [0.09, 0.62, 0.13]], M = PILE.length + 1, im = new THREE.InstancedMesh(corn, painted, M); im.castShadow = im.receiveShadow = true; im.frustumCulled = false; g.add(im);
      return { g, left: true, cues: [[0.78, () => kick(1)]], pose(t) {
        const shake = t > 0.25 && t < 0.78 ? span(t, 0.25, 0.78) * 0.022 : 0, u = t - 0.78, f = 0.72, k = span(u, 0, f), y = 0.7 + 4 * 1.05 * k * (1 - k) + (u > f ? Math.abs(osc(u - f, 3, 8)) * 0.1 : 0);
        for (let i = 0; i < M; i++) {
          const last = i === M - 1, [x, py, z] = last ? [lerp(0.02, -0.02, k), u < 0 ? 0.6 : y, 0.05] : PILE[i], w = Math.sin(t * 70 + i * 2) * shake + (last || u < 0 ? 0 : osc(u, 6, 9) * 0.02 * (1 + (i % 3)));
          _o.position.set(x + w * 0.5, py + w, z); _o.rotation.set(i * 1.7 + (last ? k * 11 : 0), i * 2.3, last ? k * 6 : 0, 'XYZ'); _o.scale.setScalar(last ? 1.15 : 1.08); _o.updateMatrix(); im.setMatrixAt(i, _o.matrix);
        } im.instanceMatrix.needsUpdate = true; squash(g, u, 0.1); g.rotation.z = Math.sin(t * 55) * shake;
      } };
    },
  };
  function ballLow(r, x, y, z) { return mesh(new THREE.SphereGeometry(r, 16, 10), M0, { at: [x, y, z] }); }

  // Two lifts let into the counter, one on each side. The left one is for the opening quotation mark, and for the popcorn, which would hide Pip on the right.
  let HX = 1.3, HZ = 1.02, PS = 1.1, NEAR = 0.6, act = -1, tt = -1; const props = [];
  const lift = { x: 0, v: 0, to: 0 }, liftGeo = fuse([[puck(0.34, 0.3, 0.03, M0, { at: [0, -0.15, 0], seg: 36 }), C.ink], [puck(0.29, 0.02, 0.006, M0, { at: [0, 0.004, 0], seg: 32 }), C.butter]]), ringGeo = fuse([[mesh(new THREE.TorusGeometry(0.37, 0.03, 6, 36), M0, { rot: [Math.PI / 2, 0, 0] }), C.chalk]]);
  const lifts = [1, -1].map((side) => { const g = group(scene), stand = group(g, mesh(liftGeo, painted)), seat = group(stand); g.userData.top = stand.children[0]; g.add(mesh(ringGeo, painted, { cast: false })); return { g, side, stand, seat, up: 0 }; });
  /** Anything in the air stays under the heading. How high that is, in a prop's own measure, however far the lift stretches it. */
  let roof = 9, stretch = 1; const under = () => roof / Math.max(1, stretch); let roofLock = 9;
  const show3 = (p, on) => { for (const g of [p.g, p.l]) if (g) g.visible = on; if (p.lock && !on) { p.lock.visible = false; p.shut = 0; p.draw(0); } };
  const ready = (i) => { if (props[i]) return props[i]; const { key } = items[i], p = props[i] = MAKE[key](); lifts[p.left ? 1 : 0].seat.add(p.g); if (p.l) lifts[1].seat.add(p.l); show3(p, false); if (kept.marks[key] !== undefined) p.mark(kept.marks[key]); return p; };
  /** Keeps how far a prop has got, such as the days that are ticked off. */
  const note = () => { const p = props[act]; if (!p?.mark) return; kept.marks[items[act].key] = p.mark(); keep(); };
  function begin(first) { const p = props[act]; tt = -1e-6; p.begin?.(first); note(); if (still && !p.hold) advance(99); }
  function advance(dt, time = 0) { const p = props[act]; if (!p) return; const was = tt; tt += dt; for (const [at0, f] of p.cues ?? []) if (was < at0 && tt >= at0) f(); p.pose(tt, time); }
  const locked = () => act === LOCK && cur === LOCK && tt < 90 && props[LOCK].busy(tt);
  /** The visitor asked for it again: the key, a tap on the turntable or on the prop itself. */
  function again() {
    if (act !== cur || lift.to === 0 || tt < BUSY[items[act].key]) return; begin(false); stage.emit('news', 'again');
    if (items[act].key === 'unit_converter') stage.emit('news', 'measured');
  }
  function moveLifts(dt, calm, time) {
    if (act !== cur) { lift.to = 0; if (LOCK >= 0) items[LOCK].queued = false; if (calm && lift.x < 0.04 && Math.abs(stage.view - 0.5) < 0.3) { const old = props[act]; if (old) show3(old, false); act = cur; show3(ready(act), true); begin(true); } } else if (!calm) lift.to = act === LOCK && locked() ? lift.to : 0; else lift.to = act === LOCK && props[LOCK].first && tt < 2.7 ? 0 : 1;
    if (still) lift.x = lift.to; else for (let n = Math.ceil(dt / 0.008), h = dt / n, k = lift.to ? 230 : 620, c = lift.to ? 13 : 46; n-- > 0;) { lift.v += (k * (lift.to - lift.x) - c * lift.v) * h; lift.x += lift.v * h; }
    const s = Math.max(0.0001, lift.x), str = clamp(lift.v * 0.022, -0.3, 0.3), p = props[act]; stretch = s * (1 + str);
    for (const l of lifts) { const on = l.side > 0 ? !p?.left : !!(p?.l || p?.left); l.stand.position.y = on ? lerp(0.006, PLAT, clamp(lift.x, 0, 1.25)) : 0.006; l.seat.scale.set(s * (1 - str * 0.5), stretch, s * (1 - str * 0.5)).multiplyScalar(PS); l.seat.visible = on && s > 0.01; l.g.userData.top.castShadow = l.seat.visible; }
    if (act >= 0 && (lift.x > 0.35 || act === LOCK || still)) advance(still ? (act === LOCK ? dt : 0) : dt, time);
  }

  /* ---------- Pip: number twelve, or so his label says ---------- */
  await stage.rest(); const pip = K.buddy({ r: 0.2 }), spot = group(scene), AT = N - 0.5, legs = [pip.children[1], pip.children[2]], me = { lag: K.spring(0, 70, 7), run: 0, step: 0, wait: 0, met: false };
  { const card = part([plate(0.34, 0.15, 0.035, 0.035, M0, { bevel: 0.01 }), C.chalk]), word = K.decal('Pip', { width: 0.24 }); word.position.z = 0.0185; const tag = group(spot, card, word); tag.position.set(0, 0.075, 0.3); tag.rotation.x = -0.3; spot.add(pip); }
  stage.hide(pip);
  function movePip(dt, x, v) {
    // Beside the turntable he keeps clear of the cradle on it, and further along of the name on the next one out.
    const d = AT - x - N * Math.round((AT - x) / N), n1 = clamp(d, -1, 1), phi = (d * GAP + n1 * Math.max(NEAR, 0.4) - Math.sign(d) * 0.1 * clamp(Math.abs(d) - 0.5) - 0.15 * clamp(d - 1.5)) / R; spot.visible = Math.abs(d) < 5; if (!spot.visible) return;
    spot.position.set(Math.sin(phi) * R, 0.046, Math.cos(phi) * R - R); spot.rotation.y = phi * 0.4;
    // The belt goes faster than his legs do.
    const fast = still ? 0 : clamp((Math.abs(v) - 1.2) / 3.4), dir = Math.sign(v); me.lag.to = dir * fast * 0.24; pip.position.x = clamp(me.lag.step(dt), -0.26, 0.26); me.run = K.damp(me.run, fast, fast > me.run ? 16 : 6, dt); me.step += dt * 30;
    pip.rotation.set(0, -dir * me.run * 1.15, 0); pip.rotation.x = me.run * 0.3; legs.forEach((f, i) => { const a = me.step + i * Math.PI; f.position.z = 0.035 + Math.sin(a) * 0.13 * me.run; f.position.y += Math.max(0, Math.cos(a)) * 0.09 * me.run; }); pip.position.y = Math.abs(Math.sin(me.step)) * 0.1 * me.run;
    // When you stop right beside him he says hello, once per visit.
    const beside = Math.abs(Math.abs(d) - 0.5) < 0.04 && Math.abs(v) < 0.4; me.wait = beside ? me.wait + dt : 0; if (!beside) me.met = false; else if (me.wait > 1.4 && !me.met) { me.met = true; pip.hop(); }
  }

  /* ---------- screens ---------- */
  const load = async (it, n = 0) => { if (!it.shots) return null; return (it.tex[n] ??= await K.tex(`s_${it.key}_${n + 1}`)); };
  /** The pictures of every phone that shows, or will on the way, and all of the one in front. The grey of a screen that is off stands in for one that is still loading. */
  const near = (i) => { for (const d of [0, 1, -1, 2, -2, 3, -3, 4, -4, 5, -5]) { const it = items[mod(i + d)]; load(it, it.shot).then((t) => { if (t && it.mat.uniforms.a.value === blank) it.mat.uniforms.a.value = t; }); } for (let n = 0; n < items[i].shots; n++) load(items[i], n); };
  const count = () => stage.tell('shots', items.map((it) => it.shot).join());
  async function nextScreen(it = items[cur]) {
    if (!it.shots) { stage.emit('news', 'ticket'); return printTicket(it); }
    if (it.i === LOCK && locked()) { it.queued = true; it.press.v += 3; stage.emit('news', 'locked'); return; }
    if (it.busy) return; it.busy = true; it.press.v += 5;
    const n = (it.shot + 1) % it.shots, t = await load(it, n), u = it.mat.uniforms;
    it.shot = n; count(); if (it.i === cur) stage.emit('news', 'screen');
    u.b.value = t; await stage.tween(0.42, (x) => { u.t.value = x; }); u.a.value = t; u.t.value = 0; it.busy = false;
  }

  /* ---------- choosing ---------- */
  // The belt's position is one number that is never wrapped, and only its springs move it: whatever the visitor does sets `goal`, where it should come to rest.
  let goal = cur, x = cur, v = 0, byHand = false, waiting = false, step = 280, shown = -1;
  function show(i) {
    cur = i; if (shown === i) return; const dir = shown < 0 || wrap(i - shown) > 0 ? 1 : -1, was = shown; shown = i; stage.tell('chosen', i);
    if (was >= 0) sign.setName(items[i].name, dir); sign.flip(dir, i);
    for (let k = 0; k < N; k++) lamps.setColorAt(k, _c.copy(k === i ? lampOn : lampOff)); lamps.instanceColor.needsUpdate = true; near(i);
  }
  /** Brings belt position g (any whole number) to the front. */
  function go(g) { goal = g; byHand = false; show(mod(g)); stage.emit('news', 'front'); }
  /** The short way round. */
  const choose = (i) => { const g = Math.round(goal); go(g + wrap(i - mod(g))); };
  const turn = (d) => { sign.press(d); go(Math.round(goal) + d); };
  /** The hand is on the belt: whatever passes the turntable is chosen. */
  const pull = (by) => { goal += by; byHand = true; const i = mod(Math.round(goal)); if (i !== cur) { show(i); stage.emit('news', 'past'); } };
  let hand = null, rolled = -1;
  /** How fast the hand has just gone, in px a ms: 0 if it was held still. Its first stretch comes without a time, so it only says where the way begins. */
  const speed = ({ way }) => { const [t, px] = way[0], [t1, px1] = way.at(-1); return t1 > t && performance.now() - t1 < 90 ? (px1 - px) / (t1 - t) : 0; };
  stage.onDrag((dx, dy, phase) => {
    if (phase === 'end') {
      const h = hand, finger = stage.grip.touch; hand = null; look = true; if (!h?.on) return;
      const v = speed(h); let to = Math.round(goal - (v * (finger ? 160 : 220)) / step);
      // However short a finger's swipe is, it goes one on, as where the browser itself scrolls. Not if it was held still.
      if (finger && to === h.from && performance.now() - h.way.at(-1)[0] < 90) to -= Math.sign(v || h.px);
      return go(to);
    }
    const now = performance.now(); if (!hand) hand = { on: onBelt(stage.grip.sy), from: Math.round(goal), px: 0, way: [] }; if (!hand.on) return;
    // Moves that come at once, after a late frame, are one.
    const { way } = hand, last = way.at(-1); hand.px += dx; if (last && now - last[0] < 4) last[1] = hand.px; else way.push([now, hand.px]);
    while (way.length > 2 && now - way[0][0] > 80) way.shift(); look = true; pull(-dx / step);
  });
  /** A trackpad goes on for a while after the fingers have left it. When it stops, the belt goes on to the nearest one. */
  const wheel = (px) => { rolled = 0.14; pull(px / step); };
  stage.onSet((name, value) => {
    if (name === 'wheel') return wheel(+value); if (name === 'stand' || name === 'title' || name === 'name' || name === 'ticket') { stale = true; return; }
    if (name === 'print') return sign.print(value); if (name === 'plain') return sign.plain(+value); if (name !== 'press') return;
    if (value === 'next') turn(1); else if (value === 'back') turn(-1); else if (value === 'screen') nextScreen(); else if (value === 'again') again(); else if (value.startsWith('go,')) choose(+value.slice(3));
  });

  /* ---------- the pointer ---------- */
  const over = () => stage.pick(armed ? pickable : pickable.filter((m) => !m.userData.dir))?.object.userData ?? null;
  // Taps on the turntable or the prop: do it again.
  const box0 = (w, h, d, x, y, z, o) => { const m = mesh(new THREE.BoxGeometry(w, h, d), M0, { at: [x, y, z] }); m.visible = false; m.userData.again = true; o.add(m); return m; };
  const podHit = mesh(new THREE.CylinderGeometry(POD, POD, 0.4, 24), M0, { at: [0, -0.12, 0] }); podHit.visible = false; podHit.userData.again = true; pod.add(podHit);
  const pickable = [...hits, ...arrows.map((a) => a.hit), podHit, box0(0.7, 0.9, 0.6, 0, 0.45, 0, lifts[0].g), box0(0.7, 0.9, 0.6, 0, 0.45, 0, lifts[1].g)];
  /** Above the belt is the heading, and below it the counter's front with the page's keys. */
  let from = 0, to = 1e9; const onBelt = (y) => y >= from && y <= to, pointerY = () => ((1 - stage.pointer.y) * stage.h) / 2;
  stage.onTap(() => {
    const u = onBelt(pointerY()) ? over() : null; if (!u) return;
    if (u.again) again(); else if (u.dir) turn(u.dir); else if (u.i === cur) nextScreen(); else choose(u.i);
  });
  let hot = -1, look = false, down = false; stage.onHover(() => { look = true; });
  function feel() {
    const p = stage.pointer, on = onBelt(pointerY()), dragging = !!hand?.on;
    if (p.down !== down) { down = p.down; const u = down && on ? over() : null; for (const a of arrows) a.held = u?.dir === a.dir ? 1 : 0; look = true; }
    if (!look) return; look = false;
    const u = p.inside && on && !dragging ? over() : null, pad = u?.dir ?? 0; hot = u?.i ?? -1; for (const a of arrows) { a.over = pad === a.dir ? 1 : 0; if (!a.over) a.held = 0; }
    sign.point(p.inside && !dragging ? ((p.x + 1) * stage.w) / 2 : null, pointerY());
    stage.tell('cursor', dragging ? 'grabbing' : u || (p.inside && stage.spotted()) ? 'pointer' : on ? 'grab' : 'default');
  }

  /* ---------- framing ---------- */
  /** Places for the page, as K.places reads them. */
  const boxes = (list) => list.map((b) => (b ? [b.x, b.y, b.w, b.h].map(Math.round).join() : '0,0,0,0')).join(' ');
  const eye = new THREE.Vector3(), aimAt = new THREE.Vector3(), TILT = 0.17, FOV = 30; let F = 1, dist = 9, stale = true, wide = false;
  /** What the camera sees while the pointer doesn't move it: what the page is told about places goes by this. */
  const calm = new THREE.Matrix4(), _p = new THREE.Vector3(), px = (p) => { _p.copy(p).applyMatrix4(calm); return { x: ((_p.x + 1) / 2) * stage.w, y: ((1 - _p.y) / 2) * stage.h }; };
  /** How high something at x, z can be before it reaches the heading, in units. */
  const roofAt = (x, z) => { const end = +stage.get('title', 0) + 4, q = new THREE.Vector3(x, 0, z); let a = 0, b = 6; for (let i = 0; i < 24; i++) { q.y = (a + b) / 2; if (px(q).y > end) a = q.y; else b = q.y; } return a; };
  function lay() {
    const { w, h } = stage, [tall, faceTop, S, high] = String(stage.get('stand', '')).split(',').map(Number); if (!(S > 0)) return;
    const roomy = clamp((w / 2 / S - 1.5) / 1.4), half = Math.max(5.5, w / 2 / S + 0.8), cam = key.shadow.camera; wide = high > 0;
    F = wide ? high / S : 0.2; dist = tall / 2 / Math.tan((FOV * Math.PI) / 360) / S;
    face.scale.y = F; face.position.y = -LIP; plinth.position.y = -LIP - F; placeFeet(-LIP - F - 0.2); floor.position.y = -LIP - F - 0.3;
    // The shadows end where their map does, so it is as wide as the window.
    if (cam.right !== half) { cam.left = -half; cam.right = half; cam.updateProjectionMatrix(); }
    tower?.body.scale.setScalar(0.86);                                               // the reels stand no higher than a phone, clear of the heading
    HX = lerp(1.1, 1.27, roomy); HZ = lerp(0.98, 1.04, roomy); PS = lerp(0.86, 1.12, roomy); NEAR = lerp(0.2, 1.06, Math.min(1, roomy * 1.35)); placeArrows(lerp(0.19, 0.24, roomy), w / 2 / S > 2.9); for (const l of lifts) l.g.position.set(l.side * HX, 0, HZ);
    // The window goes on above the draft's stage, so the camera is set up for that and then shows more.
    camera.fov = FOV; camera.aspect = w / tall; camera.clearViewOffset(); place(0, 0); camera.updateMatrixWorld();
    const y = ((1 - _p.set(0, -LIP, FRONT).project(camera).y) / 2) * tall; camera.setViewOffset(w, tall, 0, y - faceTop, w, h); calm.multiplyMatrices(camera.projectionMatrix, camera.matrixWorldInverse);
    step = Math.round(GAP * S * 0.86); [from, to] = wide ? [h - tall * 0.82, h - 252] : [h - tall, h - 40];
    roof = (roofAt(HX, HZ) - PLAT) / PS; roofLock = roofAt(0, PZ + 1.2) - 0.5 * PS;
    const [name] = K.places(stage.get('name')), [ticket] = K.places(stage.get('ticket')); sign.layout(wide && name && ticket ? { tall: F, full: tall, name, at: ticket, px } : null); sign.setName(items[cur].name);
    stage.tell('pads', armed ? boxes([-1, 1].map((d) => sign.padBox(d, px))) : ''); told = -1; look = true;
  }
  function place(x, y) { aimAt.set(0, 1.1, FRONT); eye.set(x, 1.1 + Math.sin(TILT + y) * dist, FRONT + Math.cos(TILT + y) * dist); camera.position.copy(eye); camera.lookAt(aimAt); }
  /** Tells the page where the phones stand, for the keyboard and for those who feel their way over the screen. Only once they rest. */
  let told = -1; const _q = new THREE.Vector3(), FOOT = [-1, 1].flatMap((s) => [[s * 0.62, 0, 0.45], [s * 0.62, 0.63, -0.39], [s * 0.62, 0, -0.45]]);
  function tellPhones() {
    if (told === cur) return; told = cur;
    stage.tell('phones', boxes(items.map(({ unit, body, rim, shots }) => {
      if (!unit.visible) return null; unit.updateWorldMatrix(true, true); let x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9;
      for (const [o, points] of [[body, rim], [unit, shots ? FOOT : []]]) for (const p of points) { const q = px(_q.set(...p).applyMatrix4(o.matrixWorld)); x0 = Math.min(x0, q.x); x1 = Math.max(x1, q.x); y0 = Math.min(y0, q.y); y1 = Math.max(y1, q.y); }
      return x1 < 0 || x0 > stage.w ? null : { x: x0, y: y0, w: x1 - x0, h: y1 - y0 };
    })));
  }

  /* ---------- motion ---------- */
  /** Keeps what hops onto the turntable under the heading, however it leans: as far down as its highest point would be too high. */
  function duck({ unit, body, crown }) {
    unit.updateWorldMatrix(false, true); const line = 1 - (2 * (+stage.get('title', 0) + 4)) / stage.h; let over = 0;
    for (const p of crown) { _q.set(...p).applyMatrix4(body.matrixWorld); const y = _p.copy(_q).project(camera).y; if (y > line) { _q.y -= 0.1; over = Math.max(over, (0.1 * (y - line)) / (y - _q.project(camera).y)); } }
    unit.position.y -= over;
  }
  let sway = 0, swayV = 0, laid = NaN, posed = !back || still; stage.onResize(() => { stale = true; });
  stage.onEnter(() => { waiting = false; kept.rolled = 1; keep(); });
  stage.onFrame((dt, time) => {
    if (stale) { stale = false; lay(); }
    // Unpainted clay stood here while the scene was away, and that shows the belt before it rolls in. So it stands like that at first, and rolls in once more.
    if (!posed && stage.ready) { posed = true; if (stage.clay) { show3(props[act], false); act = -1; lift.x = lift.v = lift.to = 0; waiting = !stage.seen; x = goal - 2.4; v = 0; } }
    if (rolled > 0 && (rolled -= dt) <= 0 && !hand) go(Math.round(goal));
    const aim = waiting ? cur - 2.4 : goal;
    if (still) { x = aim; v = 0; } else if (dt) {
      const far = Math.abs(aim - x), k = byHand ? 260 : far > 1.5 ? 46 : 88, c = byHand ? 30 : 13.5, n = Math.ceil(dt / 0.008), h = dt / n, v0 = v;
      for (let i = 0; i < n; i++) { v += (k * (aim - x) - c * v) * h; v = clamp(v, -16, 16); x += v * h; }
      // everything on the belt rocks when it starts and stops
      const push = clamp((v - v0) / Math.max(dt, 0.004), -60, 60) * 0.012; swayV += (-150 * (sway - push * 0.35) - 9 * swayV) * dt; sway += swayV * dt;
    }
    feel();
    const p = stage.pointer;
    for (const it of items) {
      const d = wrap(it.i - x), near1 = clamp(d, -1, 1), f = smooth(1 - Math.abs(d) * 1.9), phi = (d * GAP + near1 * NEAR) / R, u = it.unit;
      u.visible = Math.abs(d) < 5.2; if (!u.visible) { _o.position.set(0, -50, 0); _o.scale.setScalar(0.001); _o.updateMatrix(); cradles.setMatrixAt(it.i, _o.matrix); continue; }
      it.hover.to = hot === it.i && f < 0.5 ? 1 : 0; const hv = it.hover.step(dt), pr = it.press.step(dt);
      const hop = Math.sin(Math.PI * f) * 0.3 + hv * 0.07;
      u.position.set(Math.sin(phi) * R * (1 - f), lerp(0.018, TOP, f) + hop, lerp(Math.cos(phi) * R - R, PZ, f)); u.scale.setScalar(lerp(0.86, 1, f));
      const idle = Math.sin(time * 0.8) * 0.045;
      u.rotation.set(0, lerp(-near1 * 0.5 - phi * 0.35, -0.26 + idle + p.sx * 0.34, f), 0);
      it.body.rotation.set(it.shots ? LEAN - pr * 0.36 - p.sy * 0.05 * f : -pr * 0.16, 0, -sway * (1 - f * 0.4) - hop * near1 * 0.25);
      if (f > 0) duck(it);
      if (it.mat) { it.mat.uniforms.k.value = lerp(0.8, 1, f); it.glare.visible = Math.abs(d) < 1.6; }   // far screens do without reflections
      if (it.shots) { _o.position.copy(u.position); _o.rotation.copy(u.rotation); _o.scale.copy(u.scale); } else { _o.position.set(0, -50, 0); _o.scale.setScalar(0.001); }
      _o.updateMatrix(); cradles.setMatrixAt(it.i, _o.matrix);
      if (it.reels) { it.spin = K.damp(it.spin ?? 1, 0.7, 1.6, dt); const s = (still ? 0 : dt) * it.spin; it.reels[0].rotation.z -= s; it.reels[1].rotation.z -= s * 1.5; it.leds.setColorAt(0, _c.set(it.busy || Math.sin(time * 5) > 0 ? C.butter : '#5b4a14')); it.leds.setColorAt(1, _c.set(it.busy ? C.persimmon : C.sky)); it.leds.instanceColor.needsUpdate = true; }
      if (it.i === cur) halo.material.color.set(C.white).lerp(_c.set(C.butter), 1 - f);
    }
    cradles.instanceMatrix.needsUpdate = true;
    if (laid !== x) { laid = x; const o = ((-x * GAP) % CLEAT); for (let i = 0; i < CLEATS; i++) cleats.setMatrixAt(i, onArc(_m, ((i - (CLEATS - 1) / 2) * CLEAT + o) / R, 0, 0.016)); cleats.instanceMatrix.needsUpdate = true; platter.rotation.y = -x * ((Math.PI * 2) / N); }
    const quiet = !waiting && !hand?.on && Math.abs(aim - x) < 0.12 && Math.abs(v) < 2;
    moveLifts(dt, quiet, time); movePip(dt, x, v); if (quiet && Math.abs(aim - x) < 0.004 && Math.abs(v) < 0.02) tellPhones();
    place(p.sx * 0.55, p.sy * 0.02); camera.updateMatrixWorld(); sign.step(dt);
  });

  // The props are all made now, so that none has to be when its phone comes to the front.
  ready(cur); for (let i = 0; i < N; i++) { await stage.rest(); ready(i); }
  if (K.places(stage.get('ticket')).length) await sign.cut(items[cur].name);
  // The front three first; the rest follow while you look.
  // Each shows the screen the page has for it by now: its keys work while all this is being made.
  let start;
  do {
    start = stage.get('start'); String(start ?? '0;').split(';')[1].split(',').forEach((n, i) => { if (items[i]) items[i].shot = +n || 0; });
    await Promise.all([0, 1, -1].map(async (d) => { const it = items[mod(cur + d)], t = await load(it, it.shot); if (t) it.mat.uniforms.a.value = t; }));
  } while (start !== stage.get('start'));
  count(); show(cur);
  if (back) { act = cur; const p = ready(cur); show3(p, true); lift.x = lift.to = 1; tt = 99; p.pose(99, 0); } else if (!still) { waiting = true; x = cur - 2.4; }
}
