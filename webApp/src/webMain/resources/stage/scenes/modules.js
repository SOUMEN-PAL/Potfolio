// The Modules chapter: a tower of eight drawers, one per layer of the app, with a patch cable that tries dependencies and a bottom
// drawer that should be left alone; and a second machine for the server: seven feature blocks on two slabs inside one shell.
// "modules/rule" is two blocks out of either, standing on the edge of the first rule.
//
// What is picked and how the game goes is the page's (ModulesGame.kt): here it is only shown. The page sets on "modules":
//   layers      "5;Features;home,wallet,…;+ 8 more" for each layer, a line each. Only read when the scene is built, as are
//   features    "booking;identity,show,theatre;0": the server's modules, what each imports, and 1 if it is built
//   shell       "app;/api/v1/app;/api/v1/web": the server's name and its two sockets'
//   floors      "shared;Web, validation, API errors", a line each: the slabs they all stand on
//   words       a line each: the pin on From, the pin on To, and what there is to learn from L0
//   room        "x,y,w,h": where in the window the machine may be, in px
//   line        where the key for L0 ends, in px: the line about L0 pops up at the plinth, clear of it. 0 where the page says the line
//   server      1 for the server, 0 for the app
//   layer       the drawer that is open, -1 for none
//   row         the drawer whose row the pointer is on, -1 for none
//   feature     the server's module whose imports are lit, "" for none
//   rowFeature  the one whose row the pointer is on
//   pair        "wallet,bookings": the ends of the cable
//   act         "rest" | "run,3,fail" | "run,3,pass" | "done,3,fail" | "done,3,pass" | "pull,4" | "back,4" | "stand,4". A run and a pull
//               have a number. "done" and "back" mostly say what is so already, but the page doesn't wait for a scene that is out of view
//   catch       1 each time the key that lies over Pip is pressed
// The page hears from "modules":
//   verdict, ran   the number of the run: the block has gulped or spat, and the tower has come to rest
//   back, stands   the number of the pull: L0 goes back, and everything stands again
//   over           "layer,4" | "block,wallet" | "feature,show" | "": what the pointer is on
//   tap            the same, for what was tapped
//   cursor         "pointer" | "default"
//   pip            as in top.js
//
// The page sets on "modules/rule":
//   app     "wallet,bookings": two features that keep their distance
//   both    "booking,identity": the first stands on the second
//   server  1 for those, 0 for the app's
//   spot    "x,y,w,h": where they are, in px in the window. Down to the card's edge there is nothing else
//   edge    how far down the window the card's edge is that they stand on, and where the words above end: "118,10"
// and hears "cursor" from it.
import { mergeGeometries } from '../three/BufferGeometryUtils.js';
import { RoundedBoxGeometry } from '../three/RoundedBoxGeometry.js';

export default async function (stage, K) {
  const { THREE, C, clamp, lerp, smooth, ease, spring, damp, FONT, canvasTex, rrect } = K;
  const { scene, camera, reduced } = stage;
  const V = (x = 0, y = 0, z = 0) => new THREE.Vector3(x, y, z);
  const lines = (name) => String(stage.get(name, '')).split('\n').filter(Boolean).map((l) => l.split(';'));

  /* ---------- printing: all lettering lives in one texture per machine, so a part and its name are one draw call ---------- */
  const SZ = 1024;
  function printer(items) {
    const rect = {}, m = document.createElement('canvas').getContext('2d'); let x = 84, y = 4, rowH = 72;
    for (const it of items) {
      m.font = it.f = `${it.weight ?? 700} ${it.px ?? 58}px ${it.font ?? FONT.text}`;
      const w = Math.ceil(m.measureText(it.text).width + 16), h = Math.ceil((it.px ?? 58) * 1.1);
      if (x + w > SZ - 4) { x = 4; y += rowH + 6; rowH = 0; }
      rect[it.key] = { ...it, x, y, w, h, px: it.px ?? 58 }; x += w + 8; rowH = Math.max(rowH, h);
    }
    const tex = canvasTex(SZ, SZ, (g) => {
      g.fillStyle = '#fff'; g.fillRect(0, 0, 76, 76); g.textBaseline = 'middle';
      for (const r of Object.values(rect)) { g.fillStyle = r.bg; g.fillRect(r.x - 3, r.y - 3, r.w + 6, r.h + 6); g.fillStyle = r.fg; g.font = r.f; g.fillText(r.text, r.x + 8, r.y + r.h * 0.53); }
    });
    const material = new THREE.MeshPhysicalMaterial({ map: tex, vertexColors: true, roughness: 0.42, clearcoat: 0.55, clearcoatRoughness: 0.22 });
    const width = (key, size) => (rect[key].w / rect[key].px) * size;
    /** A printed label `size` units per em, its left edge at x, centred on y, facing +z. */
    const quad = (key, size, qx, qy, qz) => {
      const r = rect[key], w = width(key, size), h = (r.h / r.px) * size, g = new THREE.PlaneGeometry(w, h).toNonIndexed(), uv = g.attributes.uv;
      for (let i = 0; i < uv.count; i++) uv.setXY(i, (r.x + uv.getX(i) * r.w) / SZ, 1 - (r.y + (1 - uv.getY(i)) * r.h) / SZ);
      g.setAttribute('color', new THREE.BufferAttribute(new Float32Array(uv.count * 3).fill(1), 3));
      return g.translate(qx + w / 2, qy, qz);
    };
    return { material, width, quad };
  }
  /** Colours a shape so it can be merged with others under one material. */
  const tint = new THREE.Color(), M4 = new THREE.Matrix4(), Q = new THREE.Quaternion(), E = new THREE.Euler(), ONE = V(1, 1, 1);
  const paint = (src, color, at = [0, 0, 0], rot = [0, 0, 0]) => {
    let g = src.isMesh ? src.geometry : src; g = g.index ? g.toNonIndexed() : g.clone();
    for (const n of Object.keys(g.attributes)) if (!['position', 'normal', 'uv'].includes(n)) g.deleteAttribute(n);
    const n = g.attributes.position.count, c = new Float32Array(n * 3), uv = new Float32Array(n * 2); tint.set(color);
    for (let i = 0; i < n; i++) { c[i * 3] = tint.r; c[i * 3 + 1] = tint.g; c[i * 3 + 2] = tint.b; uv[i * 2] = 38 / SZ; uv[i * 2 + 1] = 1 - 38 / SZ; }
    g.setAttribute('color', new THREE.BufferAttribute(c, 3)); g.setAttribute('uv', new THREE.BufferAttribute(uv, 2));
    return g.applyMatrix4(M4.compose(V(...at), Q.setFromEuler(E.set(...rot)), ONE));
  };
  const fuse = (parts, material) => K.mesh(mergeGeometries(parts), material);
  const rbox = (w, h, d, r, n = r < 0.03 ? 1 : 2) => new RoundedBoxGeometry(w, h, d, n, Math.min(r, w / 2, h / 2, d / 2)), slab = (w, d, t, r, bevel) => K.slab(w, d, t, r, null, { bevel });
  /** An open moulded tray wall: a rounded ring, h tall, standing on y=0. */
  const ring = (w, d, h, t, r) => {
    const b = 0.022, s = rrect(w - b * 2, d - b * 2, r); s.holes.push(new THREE.Path(rrect(w - t * 2 + b * 2, d - t * 2 + b * 2, r - t * 0.6).getPoints(10)));
    const g = new THREE.ExtrudeGeometry(s, { depth: h - b * 2, bevelEnabled: true, bevelThickness: b, bevelSize: b, bevelSegments: 3, curveSegments: 10 });
    return g.translate(0, 0, b).rotateX(-Math.PI / 2);
  };
  /** The grip on a block's lid: a low rounded bar. */
  const NUB = new THREE.ExtrudeGeometry(rrect(0.4, 0.14, 0.07), { depth: 0.04, bevelEnabled: true, bevelThickness: 0.03, bevelSize: 0.03, bevelSegments: 2, curveSegments: 4 }).translate(0, 0, -0.02).rotateX(-Math.PI / 2);
  const jack = (x, y, z, r = 0.1) => [paint(new THREE.CylinderGeometry(r, r * 1.08, 0.04, 24), '#C4C7C9', [x, y, z + 0.018], [Math.PI / 2, 0, 0]), paint(new THREE.CircleGeometry(r * 0.62, 20), '#050506', [x, y, z + 0.0395])];
  const screw = (x, y, z, r = 0.045) => [paint(new THREE.CylinderGeometry(r, r, 0.02, 16), '#8D9297', [x, y, z + 0.008], [Math.PI / 2, 0, 0]), paint(new THREE.BoxGeometry(r * 1.5, r * 0.36, 0.004), C.ink, [x, y, z + 0.0195], [0, 0, 0.6])];

  /** A spring whose stiffness can change mid-swing: loose while the tower leans, tight when it snaps back. */
  const osc = (k = 200, c = 19) => ({ x: 0, v: 0, to: 0, k, c, step(dt) { for (let n = Math.ceil(dt / 0.008), h = dt / n; n-- > 0;) { this.v += (this.k * (this.to - this.x) - this.c * this.v) * h; this.x += this.v * h; } return this.x; } });

  /** What the pointer can be on is a plain box around it, which is found much sooner than all that is printed and moulded. */
  const UNIT = new THREE.BoxGeometry(1, 1, 1), AIR = new THREE.MeshBasicMaterial();
  const touch = (on, w, h, d, at) => { const m = new THREE.Mesh(UNIT, AIR); m.visible = false; m.scale.set(w, h, d); m.position.set(...at); on.add(m); return m; };

  /* ---------- the app tower ---------- */
  const LAYERS = lines('layers').map(([n, name, mods, more]) => ({ n: +n, name, more, mods: mods.split(',') })).sort((a, b) => a.n - b.n);
  // How the two that fall out of L5 slip off it: where they are by then and how they are turned, their speed and their spin.
  const FALLS = [
    { name: 'profile', at: 1.8, c: [5.07, 7.205, 1.003], q: [0.0087, 0.0237, -0.0304, 0.9992], v: [0.3, 4.6, 1.75], w: [-1.5, 0.8, -5.2] },
    { name: 'rfid', at: 2.12, c: [3.931, 7.291, 1.132], q: [0.0148, 0.0233, -0.0514, 0.9983], v: [-0.75, 3.8, 2.3], w: [5.4, 0.7, 1.4] },
  ];
  /** How far all of it reaches while L0 is out: the tops of the leaning tower, and the two on their way, where they come down and on the way back. */
  const LEAN = [[-3.43, 11.41, 1.58], [5.49, 10.2, 1.4], [5.89, 7.5, 1.27], [6.05, 7.45, -1.45], [6.1, 8.6, -1.35], [6.25, 1.25, 3.25], [5.95, 0, 5], [5.93, 3.19, 5.44], [3.02, 2.01, 6.83], [2.98, 0.3, 6.6]];
  /** How far the laptop and the leads reach on the desk in front of the server, and what the phone stands on. The phone itself is added once it is there. */
  const DESK = [[-3.87, 0, 4.4], [-3.5, 0, 5.1], [-2.95, 0, 5.95], [-1.44, 0, 5.76], [0.38, 0, 5.23], [3.9, 0, 3.95], [0.38, 1.3, 4.4]];
  const PAINTS = { 7: C.cobalt, 6: C.pink, 5: C.persimmon, 4: C.cobalt, 3: C.pink, 2: C.cobalt, 1: C.pink, 0: C.cobalt };
  const inkOn = (c) => (c === C.cobalt || c === C.ink ? '#FFFFFF' : C.ink);
  const print = printer([
    ...LAYERS.flatMap((l) => l.mods.map((t) => ({ key: t, text: t, bg: PAINTS[l.n], fg: inkOn(PAINTS[l.n]) }))),
    ...LAYERS.filter((l) => l.more).map((l) => ({ key: 'more', text: l.more, bg: PAINTS[l.n], fg: inkOn(PAINTS[l.n]) })),
    ...LAYERS.map((l) => ({ key: `L${l.n}`, text: `L${l.n} ${l.name}`, font: FONT.display, weight: 400, px: 46, bg: C.chalk, fg: C.ink })),
  ]);
  const D = 2.7, WALL = 0.34, T = 0.1, F = 0.33, LIP = D / 2, GAP = 0.05, WN = 8.6, WF = 10.5;
  const root = new THREE.Group(), app = new THREE.Group(), srv = new THREE.Group(); root.add(app, srv); scene.add(root);
  const NOOK = 1.1, mods = new Map(), layers = [];
  let y = 0.52;
  for (const L of LAYERS) {
    await stage.rest();
    const W = L.n === 5 ? WF : WN, color = PAINTS[L.n], iw = W - T * 2 - 0.1, two = L.n === 5 || L.n === 1, g = new THREE.Group();
    const parts = [paint(new THREE.BoxGeometry(W - 0.12, 0.09, D - 0.12), C.chalk, [0, 0.055, 0]), paint(ring(W, D, WALL, T, 0.22), C.chalk)];
    parts.push(print.quad(`L${L.n}`, 0.225, -W / 2 + 0.3, WALL / 2 + 0.005, LIP + 0.003));
    // finger pull, screws, and runners down the side
    parts.push(paint(rbox(1.0, 0.11, 0.09, 0.05), C.ink, [W / 2 - 1.05, WALL / 2, LIP - 0.018]), ...screw(W / 2 - 0.27, WALL / 2, LIP), ...screw(-W / 2 + 0.17, WALL / 2, LIP));
    for (const s of [-1, 1]) parts.push(paint(rbox(0.05, 0.1, D - 0.5, 0.02), C.ink, [s * (W / 2), WALL / 2, 0]));
    const layer = { ...L, g, W, color, y0: y, blocks: [], slide: spring(0, 120, 15), bump: spring(0, 260, 13), j: { rz: osc(), rx: osc(), ry: osc(), x: osc(), z: osc() } };
    const rows = L.n === 1 ? [L.mods.slice(0, 3), L.mods.slice(3)] : [L.mods];
    const face = LIP - T - 0.05;
    for (const [ri, names] of rows.entries()) {
      const top = 0.82 + ri * 0.46, z1 = face - (ri ? 0.56 : 0), nook = L.n === 2, depth = nook ? 0.62 : two && !ri ? 0.5 : 1.55, natural = names.map((n) => print.width(n, F) + 0.44), room = (iw - GAP * (names.length - 1) - natural.reduce((a, b) => a + b, 0)) / names.length;
      let x = -iw / 2;
      for (const [i, name] of names.entries()) {
        if (i % 2 === 0) await stage.rest();
        const w = natural[i] + room, h = top - 0.1, lone = names.length === 1;
        const ty = top - 0.1 - 0.235, p = [paint(rbox(w, h, depth, 0.055), color, [0, h / 2, 0]), print.quad(name, F, -w / 2 + 0.08, ty, depth / 2 + 0.003), ...jack(w / 2 - 0.17, ty, depth / 2)];
        const nubs = Math.max(1, Math.round(w / 1.15));
        for (let k = 0; k < nubs; k++) p.push(paint(NUB, color, [(k - (nubs - 1) / 2) * (w / nubs), h + 0.02, nook || (two && !ri) ? 0 : 0.32]));
        if (nook) for (const [a, b] of [[-w / 2, NOOK - 0.72], [NOOK + 0.72, w / 2]]) p.push(paint(rbox(b - a, h, 1.5, 0.055), color, [(a + b) / 2, h / 2 - 0.004, -depth / 2 - 0.68])); // the block has a pocket at the back
        if (lone) for (let k = 0; k < 7; k++) p.push(paint(rbox(0.055, 0.2, 0.03, 0.012), C.ink, [w / 2 - 0.62 - k * 0.13, ty, depth / 2]));
        const m = fuse(p, print.material); m.position.set(x + w / 2, 0.1, z1 - depth / 2); g.add(m);
        const mod = { name, layer, m, y0: 0.1, w, h, d: depth, hit: touch(m, w, h, depth, [0, h / 2, 0]), home: m.position.clone(), puff: spring(0, 230, 11), jack: V(w / 2 - 0.17, ty, depth / 2 + 0.04), up: spring(0, 240, 14) };
        mod.hit.userData.mod = mod; mods.set(name, mod); layer.blocks.push(mod); x += w + GAP;
      }
    }
    await stage.rest();
    if (L.n === 5) { // the eight features without a name on them, in the back row
      const n = 8, w = (iw - GAP * (n - 1)) / n, h = 1.18;
      for (let i = 0; i < n; i++) {
        const x = -iw / 2 + w / 2 + i * (w + GAP), z = face - 0.56 - 0.75;
        parts.push(paint(rbox(w, h, 1.5, 0.055), color, [x, 0.1 + h / 2, z]), paint(NUB, color, [x, h + 0.12, z + 0.3]));
      }
      parts.push(print.quad('more', F * 0.86, iw / 2 - w + 0.05, 1.045, face - 0.557));
    }
    await stage.rest(); g.add(fuse(parts, print.material)); layer.hit = touch(g, W, WALL, D, [0, WALL / 2, 0]); layer.hit.userData.layer = layer;
    g.position.y = y; app.add(g); layers.push(layer); y += L.n === 1 ? 1.76 : two ? 1.58 : 1.04;
  }
  const TOP = y; await stage.rest();

  // The frame the drawers run in: a plinth with feet, a back plate and two uprights.
  const ink = K.mat.plastic(C.ink, { roughness: 0.38 }); let posts, frame;
  {
    const p = [paint(slab(WN + 0.7, D + 0.9, 0.36, 0.34, 0.05), C.ink, [0, 0.27, 0])], u = [paint(rbox(WN - 0.7, TOP - 0.7, 0.16, 0.08), '#26282E', [0, TOP / 2 - 0.25, -LIP - 0.2])];
    for (const s of [-1, 1]) {
      u.push(paint(rbox(0.34, TOP - 0.36, 0.42, 0.12, 3), C.ink, [s * (WN / 2 - 0.35), TOP / 2 - 0.18, -LIP - 0.26]));
      for (const z of [-1.3, 1.3]) p.push(paint(new THREE.CylinderGeometry(0.24, 0.28, 0.14, 24), '#0c0c0e', [s * (WN / 2 - 0.35), 0.07, z]));
    }
    for (let i = 0; i < 14; i++) p.push(paint(rbox(0.07, 0.17, 0.02, 0.01), '#05050a', [-WN / 2 + 0.35 + i * 0.16, 0.27, LIP + 0.45]));
    p.push(...screw(WN / 2 - 0.1, 0.27, LIP + 0.45, 0.06));
    frame = fuse(p, print.material); app.add(frame); posts = fuse(u, print.material); posts.position.y = 0.4; app.add(posts);
  }
  // The build's verdict: a two-sided disc on a post that flips between a tick and a cross. When a build passes it turns all the way
  // round, and for that there is one with a tick on either side, or a cross would come by.
  const sign = new THREE.Group(), flip = spring(0, 90, 9); await stage.rest();
  const ticks = (both) => { sign.children[0].visible = !both; sign.children[1].visible = both; };
  {
    const puck = K.puck(0.62, 0.13, 0.05, null), side = (c, icon, ink) => [paint(puck, c, [0, 0, 0.06], [Math.PI / 2, 0, 0]), paint(icon, ink, [0, 0, 0.15])];
    const tick = side(C.cobalt, K.icon('M3.2 12.6L9.4 18.8L21 7.2L18 4.2L9.4 12.8L6.2 9.6z', { size: 0.66, depth: 0.08, bevel: 0.025 }), '#ffffff');
    const cross = side(C.persimmon, K.icon('M6 3L12 9L18 3L21 6L15 12L21 18L18 21L12 15L6 21L3 18L9 12L3 6z', { size: 0.6, depth: 0.08, bevel: 0.025 }), C.ink);
    const rest = [paint(K.puck(0.66, 0.1, 0.04, null), C.chalk, [0, 0, 0], [Math.PI / 2, 0, 0]), paint(new THREE.CylinderGeometry(0.075, 0.075, 0.9, 20), '#D9DCE0', [0, -0.8, 0]), paint(new THREE.CylinderGeometry(0.17, 0.2, 0.2, 24), C.ink, [0, -0.72, 0])];
    for (const back of [cross, tick]) sign.add(fuse([...tick, ...back.map((g) => g.clone().rotateY(Math.PI)), ...rest], print.material));
    ticks(false); sign.position.set(WN / 2 - 1.15, TOP + 0.6, -LIP - 0.2); app.add(sign);
  }

  // Pip naps in the pocket at the back of shared:logic, flat as the drawer above lets him be, and stands up when it slides out.
  await stage.rest();
  const pip = K.buddy({ r: 0.5 }), bed = new THREE.Group(), stand = spring(reduced ? 1 : 0, 190, 12); let awake = 0;
  { const seat = fuse([paint(slab(1.3, 1.36, 0.3, 0.2, 0.06), C.chalk, [0, 0.15, 0])], print.material); seat.position.set(NOOK, 0.1, -0.3); layers[2].g.add(seat); bed.position.set(NOOK, 0.4, -0.06); bed.add(pip); pip.rotation.y = 0.3; pip.sleep(true); layers[2].g.add(bed); }
  function napping(dt) {
    const room = clamp((layers[2].slide.x + layers[2].j.z.x - 0.42) / 0.4); stand.to = room > 0.9 ? 1 : room * 0.6; stand.step(dt); bed.scale.y = Math.max(0.5, 0.55 + stand.x * 0.45);
    if (room > 0.9) { if ((awake += dt) > 0.42 || reduced) { if (pip.asleep) { pip.sleep(false); if (!reduced) pip.hop(3.4); } } } else if (room < 0.4) { awake = 0; pip.sleep(true); }
  }

  /* ---------- the patch cable: a rope of points with a plug on each end ---------- */
  await stage.rest();
  const N = 30, RR = 0.075, SEG = 12, RINGS = (N - 1) * 2 + 1, P = new Float32Array(N * 3), O = new Float32Array(N * 3), DRAWN = new Float32Array(N * 3);
  const rope = { rest: 5.4 / (N - 1), want: 5.4, acc: 0, still: 0, fresh: true, sum: 0 };
  for (let i = 0; i < N; i++) { const t = i / (N - 1); P[i * 3] = O[i * 3] = lerp(-3.7, 0.75, t); P[i * 3 + 1] = O[i * 3 + 1] = RR; P[i * 3 + 2] = O[i * 3 + 2] = 2.75 + Math.sin(t * 6.6 + 0.4) * 0.34; }
  const plugGeo = mergeGeometries([paint(K.puck(0.115, 0.34, 0.035, null, { seg: 28 }), C.white, [0, 0, 0.22], [Math.PI / 2, 0, 0]), paint(new THREE.CylinderGeometry(0.118, 0.118, 0.05, 28), C.persimmon, [0, 0, 0.17], [Math.PI / 2, 0, 0]), paint(new THREE.CylinderGeometry(0.055, 0.055, 0.16, 16), '#D9DCE0', [0, 0, 0.0], [Math.PI / 2, 0, 0]), paint(new THREE.CylinderGeometry(0.08, 0.1, 0.16, 20), C.ink, [0, 0, 0.45], [Math.PI / 2, 0, 0])]);
  const ends = [0, 1].map((k) => { const m = K.mesh(plugGeo, print.material); app.add(m); return { m, k, held: false, t: 0, from: V(), pos: V(), dir: V(0, 0, 1), mod: null }; });
  const cord = (() => {
    const g = new THREE.BufferGeometry(), pos = new THREE.BufferAttribute(new Float32Array(RINGS * SEG * 3), 3), nor = new THREE.BufferAttribute(new Float32Array(RINGS * SEG * 3), 3), ix = [];
    for (let r = 0; r < RINGS - 1; r++) for (let s = 0; s < SEG; s++) { const a = r * SEG + s, b = r * SEG + (s + 1) % SEG; ix.push(a, b, a + SEG, b, b + SEG, a + SEG); }
    g.setAttribute('position', pos); g.setAttribute('normal', nor); g.setIndex(ix);
    const m = K.mesh(g, ink); m.frustumCulled = false; app.add(m); return { m, pos, nor };
  })();
  const at = (i, c) => { const a = i >> 1; if (!(i & 1)) return DRAWN[a * 3 + c]; const p0 = DRAWN[Math.max(0, a - 1) * 3 + c], p3 = DRAWN[Math.min(N - 1, a + 2) * 3 + c]; return (9 * (DRAWN[a * 3 + c] + DRAWN[(a + 1) * 3 + c]) - p0 - p3) / 16; };
  function drawCord() {
    // Drawn a little smoother than the points lie, or each of them shows as a slight kink. The ends stay with their plugs.
    DRAWN.set(P); for (let n = 0; n < 4; n++) for (let c = 0; c < 3; c++) { let was = DRAWN[3 + c]; for (let i = 6 + c; i < (N - 2) * 3; i += 3) { const q = DRAWN[i]; DRAWN[i] = (was + 2 * q + DRAWN[i + 3]) / 4; was = q; } }
    let nx = 0, ny = 1, nz = 0.01; const A = cord.pos.array, B = cord.nor.array;
    for (let r = 0; r < RINGS; r++) {
      const a = Math.max(0, r - 1), b = Math.min(RINGS - 1, r + 1); let tx = at(b, 0) - at(a, 0), ty = at(b, 1) - at(a, 1), tz = at(b, 2) - at(a, 2); const l = Math.hypot(tx, ty, tz) || 1; tx /= l; ty /= l; tz /= l;
      let d = nx * tx + ny * ty + nz * tz; nx -= tx * d; ny -= ty * d; nz -= tz * d; d = Math.hypot(nx, ny, nz); if (d < 1e-4) { nx = ty; ny = -tx; nz = 0.01; d = Math.hypot(nx, ny, nz) || 1; } nx /= d; ny /= d; nz /= d;
      const bx = ty * nz - tz * ny, by = tz * nx - tx * nz, bz = tx * ny - ty * nx, px = at(r, 0), py = at(r, 1), pz = at(r, 2);
      for (let s = 0; s < SEG; s++) { const w = (s / SEG) * Math.PI * 2, c = Math.cos(w), q = Math.sin(w), i = (r * SEG + s) * 3; B[i] = nx * c + bx * q; B[i + 1] = ny * c + by * q; B[i + 2] = nz * c + bz * q; A[i] = px + B[i] * RR; A[i + 1] = py + B[i + 1] * RR; A[i + 2] = pz + B[i + 2] * RR; }
    }
    cord.pos.needsUpdate = cord.nor.needsUpdate = true;
  }
  /** How far forward the machine reaches at this height, so the cable drapes over it instead of through it. */
  function front(px, py) {
    if (py < 0.5) return Math.abs(px) < WN / 2 + 0.4 ? LIP + 0.47 : -9;
    for (const l of layers) { const b = l.g.position.y; if (py > b - 0.05 && py < b + WALL + 0.08) return Math.abs(px) < l.W / 2 ? LIP + l.g.position.z : -9; }
    return Math.abs(px) < WN / 2 ? LIP - 0.12 : -9;
  }
  const HOLD = 0.5; // from the tip of a plug to where the cable starts
  function sim(h) {
    let move = 0;
    for (let i = 0; i < N; i++) for (let c = 0; c < 3; c++) { const j = i * 3 + c, v = (P[j] - O[j]) * 0.988; O[j] = P[j]; P[j] += v + (c === 1 ? -16 * h * h : 0); move = Math.max(move, Math.abs(v)); }
    for (let it = 0; it < 16; it++) {
      for (const e of ends) if (e.held) { // the plug and the stiff bit of cable behind it
        const a = e.k ? N - 1 : 0, b = e.k ? N - 2 : 1; P[a * 3] = e.pos.x + e.dir.x * HOLD; P[a * 3 + 1] = e.pos.y + e.dir.y * HOLD; P[a * 3 + 2] = e.pos.z + e.dir.z * HOLD; P[b * 3] = P[a * 3] + e.dir.x * rope.rest; P[b * 3 + 1] = P[a * 3 + 1] + e.dir.y * rope.rest - 0.02; P[b * 3 + 2] = P[a * 3 + 2] + e.dir.z * rope.rest;
      }
      for (let i = 0; i < N - 1; i++) {
        const a = i * 3, b = a + 3, dx = P[b] - P[a], dy = P[b + 1] - P[a + 1], dz = P[b + 2] - P[a + 2], l = Math.hypot(dx, dy, dz) || 1e-5, k = ((l - rope.rest) / l) * 0.5;
        P[a] += dx * k; P[a + 1] += dy * k; P[a + 2] += dz * k; P[b] -= dx * k; P[b + 1] -= dy * k; P[b + 2] -= dz * k;
      }
      for (let i = 0, n = 2; n < 7; i++) { // stiffness: points further along the cable are never folded right back
        if (i + n >= N) { i = -1; n += 2; continue; }
        const a = i * 3, b = a + n * 3, dx = P[b] - P[a], dy = P[b + 1] - P[a + 1], dz = P[b + 2] - P[a + 2], l = Math.hypot(dx, dy, dz) || 1e-5, min = rope.rest * (n === 2 ? 1.95 : n === 4 ? 3.55 : 4.7); if (l >= min) continue; const k = ((l - min) / l) * 0.3;
        P[a] += dx * k; P[a + 1] += dy * k; P[a + 2] += dz * k; P[b] -= dx * k; P[b + 1] -= dy * k; P[b + 2] -= dz * k;
      }
    }
    for (let i = 0; i < N; i++) {
      const j = i * 3; if (P[j + 1] < RR) { P[j + 1] = RR; O[j] = lerp(O[j], P[j], 0.35); O[j + 2] = lerp(O[j + 2], P[j + 2], 0.35); if (O[j + 1] < RR) O[j + 1] = RR; }
      const f = front(P[j], P[j + 1]) + RR; if (P[j + 2] < f && f > 0) { P[j + 2] = f; O[j] = lerp(O[j], P[j], 0.12); }
      if (P[j + 2] > 3.15) P[j + 2] = P[j + 1] < 1.2 ? lerp(P[j + 2], 3.15, 0.14) : Math.min(P[j + 2], 6); if (P[j + 1] < 0.6 && P[j] > 0.9) P[j] = lerp(P[j], 0.9, 0.06); if (P[j] < -4.1) P[j] = -4.1;
    }
    return move;
  }
  const hv = V(), Zp = V(0, 0, 1);
  const jackAt = (mod, out) => out.copy(mod.jack).add(mod.m.position).add(mod.layer.g.position);
  function moveEnds(dt) {
    for (const e of ends) {
      if (e.fly) { // spat out: over the top in an arc, cable first
        const f = e.fly; f.t += dt; f.v.y -= 15 * dt; e.pos.addScaledVector(f.v, dt); hv.copy(f.v).normalize(); e.dir.lerp(hv, 1 - Math.exp(-13 * dt)).normalize();
        if (f.t > 0.44) { e.fly = null; spit(e, f.v.x * 0.7, f.v.y, f.v.z * 0.7, 12); } continue;
      }
      if (!e.held) { // a loose plug follows the end of the cable
        const a = e.k ? (N - 1) * 3 : 0, b = e.k ? (N - 3) * 3 : 6; hv.set(P[b] - P[a], P[b + 1] - P[a + 1], P[b + 2] - P[a + 2]).normalize(); e.dir.lerp(hv, reduced ? 1 : 1 - Math.exp(-18 * dt)).normalize(); e.pos.set(P[a], Math.max(P[a + 1], 0.115), P[a + 2]).addScaledVector(e.dir, -HOLD); if (e.pos.y < 0.115) e.pos.y = 0.115; continue;
      }
      e.t = reduced ? 1 : Math.min(1, e.t + dt / 0.62); jackAt(e.mod, hv); const t = e.t, fly = ease.inOut(clamp(t / 0.8)), push = ease.out(clamp((t - 0.8) / 0.2));
      e.pos.set(lerp(e.from.x, hv.x, fly), lerp(e.from.y, hv.y, fly), lerp(e.from.z, hv.z + 0.55 * (1 - push), fly) + Math.sin(fly * Math.PI) * 1.3);
      e.dir.lerp(Zp, reduced ? 1 : 1 - Math.exp(-11 * dt)).normalize();
      if (t === 1 && !e.in) { e.in = true; e.mod.up.v -= 2.2; e.mod.layer.bump.v -= 1.2; }
    }
  }
  const held = () => ends[0].held || ends[1].held;
  /** Hangs the cable where it comes to rest, without showing the way there. */
  function hang(steps) { moveEnds(1); for (let i = 0; i < steps; i++) sim(1 / 90); O.set(P); moveEnds(0); drawCord(); rope.fresh = false; }
  function ropeStep(dt) {
    moveEnds(dt); rope.rest = damp(rope.rest, rope.want / (N - 1), 7, dt);
    if (reduced) { let sum = 0; for (const l of layers) sum += l.g.position.y + l.g.position.z; if (!rope.fresh && Math.abs(sum - rope.sum) < 1e-4) return; rope.sum = sum; hang(420); return; }
    if (held()) rope.still = 0;
    if (rope.still > 60) return;
    rope.acc = Math.min(rope.acc + dt, 0.05); let mv = 0; while (rope.acc >= 1 / 120) { rope.acc -= 1 / 120; mv = Math.max(mv, sim(1 / 120)); } rope.still = mv < 0.0012 ? rope.still + 1 : 0;
    drawCord();
  }
  const plugIn = (e, mod) => { rope.fresh = true; e.from.copy(e.pos); e.held = true; e.fly = null; e.in = false; e.t = 0; e.mod = mod; };
  const fling = (e, v) => { if (reduced) { spit(e, 0, 0, 2); return; } e.fly = { t: 0, v }; rope.still = 0; };
  const spit = (e, vx, vy, vz, reach = 5) => { if (!e.held) return; e.held = false; e.fly = null; rope.fresh = true; rope.still = 0; for (let n = 0; n < reach; n++) { const j = (e.k ? N - 1 - n : n) * 3, f = (1 - n / (reach + 1)) / 120; O[j] = P[j] - vx * f; O[j + 1] = P[j + 1] - vy * f; O[j + 2] = P[j + 2] - vz * f; } };

  /* ---------- the server ---------- */
  await stage.rest();
  const SF = Object.fromEntries(lines('features').map(([name, needs, built]) => [name, { name, needs: needs ? needs.split(',') : [], built: built === '1' }]));
  const [[shell, ...paths]] = lines('shell'), [[shared, sharedNote], [core, coreNote]] = lines('floors');
  const sprint = printer([
    ...Object.values(SF).map((f) => ({ key: f.name, text: f.name, font: FONT.display, weight: 400, px: 66, bg: f.built ? C.persimmon : C.chalk, fg: C.ink })),
    { key: 'shared', text: shared, font: FONT.display, weight: 400, px: 66, bg: C.pink, fg: C.ink }, { key: 'core', text: core, font: FONT.display, weight: 400, px: 66, bg: C.ink, fg: '#fff' },
    { key: 'sharedNote', text: sharedNote, bg: C.pink, fg: C.ink }, { key: 'coreNote', text: coreNote, bg: C.ink, fg: '#fff' },
    { key: 'shell', text: shell, font: FONT.display, weight: 400, px: 96, bg: C.chalk, fg: C.ink }, ...paths.map((text, i) => ({ key: `path${i}`, text, font: FONT.mono, weight: 600, px: 46, bg: C.chalk, fg: C.ink })),
  ]);
  await stage.rest();
  const SW = 8.7, SD = 5.9, B0 = 1.86, srvParts = [];
  const piece = (o, order) => { srv.add(o); o.userData.y0 = o.position.y; srvParts.push({ o, order }); return o; };
  {
    const p = [paint(slab(SW, SD, 0.7, 0.4, 0.05), C.chalk, [0, 0.49, 0]), paint(rbox(SW - 0.5, 5.3, 0.22, 0.1), C.chalk, [0, 3.3, -SD / 2 + 0.2])];
    const s = new THREE.Shape(), zf = SD / 2 - 0.12, zb = -SD / 2 + 0.1; s.moveTo(zb, 0.6); s.lineTo(zf, 0.6); s.lineTo(zf, 1.0); s.quadraticCurveTo(zf, 1.4, zf - 0.34, 1.72); s.lineTo(-1.6, 5.4); s.quadraticCurveTo(-1.95, 5.95, -2.4, 5.95); s.lineTo(zb + 0.1, 5.95); s.quadraticCurveTo(zb, 5.95, zb, 5.8);
    for (const k of [-1, 1]) {
      const g = new THREE.ExtrudeGeometry(s, { depth: 0.14, bevelEnabled: true, bevelThickness: 0.05, bevelSize: 0.05, bevelSegments: 4, curveSegments: 16 }); g.translate(0, 0, -0.07).rotateY(-Math.PI / 2);
      p.push(paint(g, C.chalk, [k * (SW / 2 - 0.14), 0, 0]), paint(K.puck(0.2, 0.12, 0.04, null), C.ink, [k * (SW / 2 + 0.0), 5.42, -2.4], [0, 0, Math.PI / 2]));
      for (const z of [-2.3, 2.3]) p.push(paint(new THREE.CylinderGeometry(0.26, 0.3, 0.16, 24), '#0c0c0e', [k * 3.7, 0.08, z]));
    }
    for (let k = 0; k < 7; k++) p.push(paint(rbox(0.05, 1.5 - k * 0.02, 0.13, 0.024), C.ink, [SW / 2 - 0.02, 2.55, -2.1 + k * 0.32]));
    for (const [a, b] of [[1.1, 2.4], [1.1, -2.4], [5.3, -2.55]]) p.push(paint(new THREE.CylinderGeometry(0.08, 0.08, 0.04, 20), '#8D9297', [SW / 2 - 0.02, a, b], [0, 0, Math.PI / 2]));
    p.push(paint(new THREE.CylinderGeometry(0.15, 0.15, SW - 0.3, 28), C.ink, [0, 5.42, -2.4], [0, 0, Math.PI / 2]), sprint.quad('shell', 0.46, -SW / 2 + 0.3, 0.5, SD / 2 + 0.003));
    p.push(sprint.quad('path0', 0.21, 0.35, 0.49, SD / 2 + 0.003), ...jack(2.02, 0.49, SD / 2, 0.13), sprint.quad('path1', 0.21, 2.35, 0.49, SD / 2 + 0.003), ...jack(4.02, 0.49, SD / 2, 0.13));
    await stage.rest(); piece(fuse(p, sprint.material), 0);
    const strip = (key, note, col, w, d, yy, order) => { const q = [paint(slab(w, d, 0.48, 0.2, 0.045), col, [0, yy, 0]), sprint.quad(key, 0.305, -w / 2 + 0.22, yy, d / 2 + 0.003), sprint.quad(note, 0.235, w / 2 - 0.35 - sprint.width(note, 0.235), yy, d / 2 + 0.003)]; piece(fuse(q, sprint.material), order); };
    await stage.rest(); strip('core', 'coreNote', C.ink, SW - 0.55, SD - 0.55, 1.1, 1); strip('shared', 'sharedNote', C.pink, SW - 0.75, SD - 0.85, 1.6, 2);
  }
  const SPOT = { identity: [-2.6, 1.88, 1, 2.35], movie: [0, 1.88, 1, 2.35], theatre: [2.6, 1.88, 1, 2.35], review: [-1.35, 0.6, 1.95, 2.35], show: [1.35, 0.6, 1.95, 2.35], booking: [0, -0.62, 2.95, 2.5], payment: [0, -1.78, 3.9, 2.5] };
  const feats = [];
  for (const [i, [name, [x, z, h, w]]] of Object.entries(SPOT).entries()) {
    await stage.rest(); const f = SF[name], d = 0.84, g = new THREE.Group(), p = [], r = 0.055, py = h - 0.36; f.x = x; f.z = z; f.h = h; f.w = w; f.d = d; f.sq = spring(1, 200, 11);
    if (f.built) {
      p.push(paint(rbox(w, h, d, 0.09), C.persimmon, [0, h / 2, 0]), sprint.quad(name, 0.36, -w / 2 + 0.2, h - 0.4, d / 2 + 0.003));
      for (let k = 0; k < 5; k++) p.push(paint(rbox(0.07, 0.03, 0.42, 0.012), C.ink, [(k - 2) * 0.13, h, 0])); // between the two plugs
      p.push(...screw(w / 2 - 0.18, 0.16, d / 2, 0.05), ...screw(-w / 2 + 0.18, 0.16, d / 2, 0.05));
    } else {
      for (const a of [-1, 1]) for (const b of [-1, 1]) {
        p.push(paint(rbox(0.11, h, 0.11, r, 1), C.persimmon, [a * (w / 2 - r), h / 2, b * (d / 2 - r)]), paint(rbox(w, 0.11, 0.11, r, 1), C.persimmon, [0, a > 0 ? h - r : r, b * (d / 2 - r)]), paint(rbox(0.11, 0.11, d, r, 1), C.persimmon, [a * (w / 2 - r), b > 0 ? h - r : r, 0]));
      }
      p.push(paint(K.plate(w - 0.2, 0.56, 0.06, 0.1, null, { bevel: 0.02 }), C.chalk, [0, py, d / 2]), sprint.quad(name, 0.34, -(w - 0.2) / 2 + 0.12, py, d / 2 + 0.033), ...screw(w / 2 - 0.24, py + 0.16, d / 2 + 0.03, 0.035), ...screw(w / 2 - 0.24, py - 0.16, d / 2 + 0.03, 0.035));
      const gl = K.mesh(new THREE.BoxGeometry(w - 0.1, h - 0.08, d - 0.1), K.mat.glass(C.persimmon, 0.24), { cast: false, receive: false, at: [0, h / 2, 0] }); gl.renderOrder = 2; g.add(gl);
    }
    await stage.rest(); g.add(fuse(p, sprint.material)); f.hit = touch(g, w, h, d, [0, h / 2, 0]); f.hit.userData.feat = f; g.position.set(x, B0, z); f.g = g; piece(g, 3 + [0, 0, 0, 1, 1, 2, 3][i]); feats.push(f);
  }
  // Import cables: out of the front of the importer, down into the top of what it imports.
  const cables = [], beads = new THREE.InstancedMesh(new THREE.SphereGeometry(0.13, 16, 10), K.mat.plastic(C.butter), 8); beads.frustumCulled = false; srv.add(beads);
  {
    const slot = { 'show>movie': [-0.75, 0.75], 'show>theatre': [0.75, -0.75], 'booking>identity': [-0.9, -0.5], 'booking>show': [0.35, -0.25], 'booking>theatre': [0.95, 0.55], 'payment>booking': [0.3, 0.3], 'review>identity': [-0.7, 0.5], 'review>movie': [0.75, -0.75] }, tips = [];
    const tip = (v, rot) => tips.push(paint(K.puck(0.14, 0.2, 0.04, null, { seg: 18 }), C.white, [v.x, v.y, v.z], rot));
    for (const { name: a, needs } of Object.values(SF)) for (const b of needs) {
      await stage.rest();
      const A = SF[a], B = SF[b], [oa, ob] = slot[`${a}>${b}`] ?? [0, 0], s = V(A.x + oa, B0 + A.h - 0.79, A.z + A.d / 2), e = V(B.x + ob, B0 + B.h, B.z), far = Math.hypot(e.x - s.x, e.y - s.y), mid = V(lerp(s.x, e.x, 0.42), Math.max(s.y, e.y) + 0.34 + far * 0.1, lerp(s.z, e.z, 0.62) + 0.12);
      // The long ones leave and arrive straight, or they swing out past the rims of their plugs.
      const way = far < 1.5 ? [s, V(s.x, s.y + 0.02, s.z + 0.3), mid, V(e.x, e.y + 0.4, e.z), e] : [s, V(s.x, s.y, s.z + 0.18), V(lerp(s.x, mid.x, 0.12), lerp(s.y, mid.y, 0.15), s.z + 0.52), mid, V(lerp(e.x, mid.x, 0.18), e.y + 0.65, lerp(e.z, mid.z, 0.18)), V(e.x, e.y + 0.3, e.z), e];
      const t = K.tube(way, 0.078, new THREE.MeshPhysicalMaterial({ color: C.ink, roughness: 0.36, clearcoat: 0.5 }), { seg: 44 });
      srv.add(t); cables.push({ a, b, t, curve: t.userData.curve, on: 0, dot: V() }); tip(s.clone().setZ(s.z + 0.08), [Math.PI / 2, 0, 0]); tip(e.clone().setY(e.y + 0.08), [0, 0, 0]);
    }
    srv.add(fuse(tips, sprint.material));
  }
  // The two clients on the desk in front, each on its own lead: a phone and a laptop with the same seat map on them.
  const desk = new THREE.Group(); srv.add(desk); await stage.rest();
  {
    const seats = canvasTex(256, 256, (g) => { g.fillStyle = C.cobalt; g.fillRect(0, 0, 256, 256); g.fillStyle = '#fff'; g.fillRect(44, 22, 168, 9); for (let a = 0; a < 6; a++) for (let b = 0; b < 7; b++) { g.fillStyle = (a * 3 + b * 5) % 7 < 2 ? C.persimmon : (a + b * 2) % 5 === 0 ? '#7f95ff' : '#fff'; g.beginPath(); g.roundRect(24 + b * 30.5, 58 + a * 31, 23, 23, 7); g.fill(); } });
    const ph = K.phone({ screen: seats }), { min, max } = new THREE.Box3().setFromObject(ph); ph.scale.setScalar(0.86); ph.position.set(-3.3, 0.52, 4.75); ph.rotation.set(-1.12, 0, 0.2, 'YXZ'); ph.rotation.y = 0.12; desk.add(ph); ph.updateMatrixWorld();
    const port = ph.localToWorld(V(0, -1.07, 0)), tail = ph.localToWorld(V(0, -1.36, 0.02)), prop = fuse([paint(slab(0.62, 0.9, 0.07, 0.12, 0.025), C.ink, [0, 0.035, 0]), paint(rbox(0.5, 0.62, 0.07, 0.03), C.ink, [0, 0.3, -0.28], [-0.35, 0, 0])], sprint.material); prop.position.set(-3.38, 0, 4.5); prop.rotation.y = 0.32; desk.add(prop); await stage.rest();
    for (const y of [min.y, max.y]) for (const z of [min.z, max.z]) DESK.push(ph.localToWorld(V(min.x, y, z)).toArray());
    const lap = new THREE.Group(), lid = K.plate(1.9, 1.22, 0.07, 0.1, null, { bevel: 0.025 }), scr = K.screenMesh(seats, 1.76, 1.06, 0.05), hinge = new THREE.Group();
    lap.add(fuse([paint(slab(1.9, 1.24, 0.1, 0.12, 0.03), '#C4C7C9', [0, 0.07, 0]), paint(slab(1.6, 0.56, 0.02, 0.05, 0.005), C.ink, [0, 0.122, -0.16]), paint(slab(0.56, 0.32, 0.012, 0.04, 0.004), '#aeb2b6', [0, 0.122, 0.38])], sprint.material));
    hinge.add(fuse([paint(lid, C.ink)], sprint.material)); hinge.children[0].position.y = 0.63; scr.position.set(0, 0.63, 0.037); hinge.add(scr); hinge.position.set(0, 0.1, -0.58); hinge.rotation.x = -0.3; lap.add(hinge); lap.position.set(-0.7, 0, 4.9); lap.rotation.y = 0.28; desk.add(lap); await stage.rest();
    const lead = (pts) => desk.add(K.tube(pts, 0.062, ink, { seg: 60 }));
    lead([[2.02, 0.49, SD / 2 + 0.02], [2.02, 0.44, SD / 2 + 0.4], [1.5, 0.08, SD / 2 + 0.72], [0.2, 0.065, SD / 2 + 0.42], [-1.5, 0.065, SD / 2 + 0.72], [-2.2, 0.065, 4.5], [-2.35, 0.065, 5.4], [-2.95, 0.07, 5.85], tail, port]);
    lead([[4.02, 0.49, SD / 2 + 0.02], [4.02, 0.45, SD / 2 + 0.42], [3.7, 0.08, SD / 2 + 0.95], [2.6, 0.065, 4.5], [1.3, 0.065, 4.9], [0.6, 0.075, 4.75], [0.22, 0.08, 4.62]]);
    const b = K.blob(1.5, 2.4, 0.4, '#2a1b66'); b.position.set(-3.25, 0.006, 4.85); const c = K.blob(2.7, 1.9, 0.4, '#2a1b66'); c.position.set(-0.7, 0.006, 4.9); desk.add(b, c);
  }
  const onDesk = srv.children.filter((o) => !srvParts.some((p) => p.o === o)); // the cables and what is on the desk
  srv.visible = false; await stage.rest();

  /* ---------- light and camera ---------- */
  const { key } = K.studio(stage, { area: 14, floor: 0, shade: '#3b2a80', opacity: 0.34, key: 3.2, env: 0.6, blur: 9, from: [-5, 8, 7] });
  key.position.add(V(0, TOP / 2, 0)); key.target.position.set(0, TOP / 2, 0);
  root.add(Object.assign(K.blob(10.5, 5.6, 0.34, '#2a1b66'), { name: 'pool' })); root.children.at(-1).position.y = 0.004;
  camera.near = 1; camera.far = 90; camera.fov = 22;
  const yaw = 0.43, tilt = 0.42, dir = V(Math.sin(yaw) * Math.cos(tilt), Math.sin(tilt), Math.cos(yaw) * Math.cos(tilt));
  const corners = (w, d, y0, y1) => [-1, 1].flatMap((a) => [-1, 1].flatMap((b) => [y0, y1].map((q) => V(a * w / 2, q, b * d / 2))));
  const tower = [...corners(WN + 0.7, D + 0.9, 0, 0.4), ...[-1, 1].flatMap((a) => [0.4, 1.3].map((q) => V(a * WF / 2, layers[5].y0 + q, LIP + 1.05))), ...corners(WF, D, layers[5].y0, layers[5].y0 + 0.4), V(sign.position.x, TOP + 1.98, sign.position.z), ...corners(WN, D, TOP - 1, TOP - 0.1), V(-3.4, 0, 3), V(0, 0, 3.2)];
  const views = {
    app: { y: TOP * 0.5, pts: tower },
    // With L0 out, and "profile" and "rfid" where they come to rest.
    lean: { y: TOP * 0.5, pts: [...tower, ...LEAN.map((p) => V(...p))] },
    server: { y: 2.8, pts: [...corners(SW, SD, 0, 0.6), V(-SW / 2, 6, -SD / 2), V(SW / 2, 6, -SD / 2), ...DESK.map((p) => V(...p))] },
  };
  /*
   * The camera stands where the machine just fits into its room, also when it is turned: then it goes back as far as it has to and
   * no further, so nothing slides behind the words or off the page. It is worked out for every tenth of a radian to either side.
   */
  const pt = V(), dolly = spring(0, 42, 13), MOST = 0.6, SIDE = 6; let mix = 0, W = 1, H = 1; // dolly: the camera takes a step back when things go wrong
  function bounds(v, d, turn) {
    const c = Math.cos(turn), s = Math.sin(turn); let l = 1e9, t = 1e9, r = -1e9, b = -1e9;
    camera.position.set(0, v.y, 0).addScaledVector(dir, d); camera.lookAt(0, v.y, 0); camera.updateMatrixWorld();
    for (const p of v.pts) { pt.set(p.x * c + p.z * s, p.y, p.z * c - p.x * s).project(camera); const x = (pt.x + 1) / 2 * W, y = (1 - pt.y) / 2 * H; l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y); }
    return { l, t, r, b };
  }
  function fit(w = W, h = H) {
    W = w; H = h; const [q] = K.places(stage.get('room')), g = q ? { l: q.x, t: q.y, r: q.x + q.w, b: q.y + q.h } : { l: w * 0.02, t: 14, r: w * 0.98, b: h - 14 };
    camera.clearViewOffset(); camera.aspect = w / h; camera.updateProjectionMatrix();
    for (const v of Object.values(views)) {
      let d = 30, at; const over = () => Math.max((at.r - at.l) / (g.r - g.l), (at.b - at.t) / (g.b - g.t));
      for (let n = 0; n < 8; n++) { at = bounds(v, d, 0); d *= over(); } at = bounds(v, d, 0);
      const ox = (g.l + g.r - at.l - at.r) / 2, oy = (g.t + g.b - at.t - at.b) / 2, near = d;
      v.at = Array.from({ length: SIDE * 2 + 1 }, (_, i) => {
        const turn = (i / SIDE - 1) * MOST; d = near; at = bounds(v, d, turn); for (let n = 0; n < 6 && over() > 1.0005; n++) { d *= over(); at = bounds(v, d, turn); }
        return { d, ox: ox + Math.max(0, g.l - at.l - ox) - Math.max(0, at.r + ox - g.r), oy: oy + Math.max(0, g.t - at.t - oy) - Math.max(0, at.b + oy - g.b) };
      });
    }
    frameCamera();
  }
  const turned = (v, to) => { const x = clamp((to / MOST + 1) * SIDE, 0, SIDE * 2), i = Math.min(SIDE * 2 - 1, Math.floor(x)), a = v.at[i], b = v.at[i + 1]; return { y: v.y, d: lerp(a.d, b.d, x - i), ox: lerp(a.ox, b.ox, x - i), oy: lerp(a.oy, b.oy, x - i) }; };
  const between = (a, b, k) => ({ y: lerp(a.y, b.y, k), d: lerp(a.d, b.d, k), ox: lerp(a.ox, b.ox, k), oy: lerp(a.oy, b.oy, k) });
  function frameCamera() {
    const to = root.rotation.y, app = between(turned(views.app, to), turned(views.lean, to), dolly.x), c = between(app, turned(views.server, to), smooth(mix));
    camera.position.set(0, c.y, 0).addScaledVector(dir, c.d); camera.lookAt(0, c.y, 0); camera.setViewOffset(W, H, -c.ox, -c.oy, W, H);
  }
  await stage.rest(); fit(stage.w, stage.h); stage.onResize(fit);

  /* ---------- what is picked, as the page says ---------- */
  const s = { layer: +stage.get('layer', 5), row: -1, feature: stage.get('feature', ''), rowFeature: '', hoverLayer: null, hoverMod: null, hoverFeat: null, shake: 0, no: null, noT: 9 };
  const pair = () => String(stage.get('pair', '')).split(',').map((n) => mods.get(n)); let pick = pair();
  const words = lines('words').map(([w]) => w), unit = () => H / 2 / (Math.tan(camera.fov * Math.PI / 360) * views.app.at[SIDE].d); // px
  /** A tag with a tip, on the layer of name tags over the 3D. */
  const tag = (text, css, tip) => {
    const t = stage.tag(''), body = document.createElement('div'), point = document.createElement('i'); t.style.cssText = 'padding:0;background:none;opacity:1;transition:none';
    body.style.cssText = `position:relative;${css}`; body.textContent = text; point.style.cssText = `position:absolute;background:inherit;transform:rotate(45deg);${tip}`; body.append(point); t.append(body); return { t, body };
  };
  const pins = [0, 1].map((i) => tag(words[i], `border-radius:10px;font-weight:700;line-height:1.35;${i ? 'background:#fff;color:#17181C' : 'background:#17181C;color:#fff'}`, 'width:10px;height:10px;right:9px;bottom:-4px;border-radius:0 0 3px 0'));
  const pinAt = pins.map((p) => stage.label(p.t, V(), { ax: 1, ay: 1, dy: -9 }));
  // On a small tower they would cover the blocks they are on.
  const sizePins = () => pins.forEach((p, i) => { const k = clamp(unit() / 60, 0.8, 1); p.body.style.font = `700 ${(14 * k).toFixed(1)}px/1.35 "Special Gothic", system-ui, sans-serif`; p.body.style.padding = `${(3 * k).toFixed(1)}px ${(10 * k).toFixed(1)}px ${(4 * k).toFixed(1)}px`; pinAt[i].dx = 14; }); sizePins(); stage.onResize(sizePins);
  const lesson = tag(words[2], 'padding:11px 18px 13px;border-radius:18px;background:#fff;color:#17181C;font:700 18px/1.25 "Special Gothic", system-ui, sans-serif;box-shadow:0 5px 0 #C9CAC8', 'width:18px;height:18px;left:50%;top:-6px;margin-left:-9px;border-radius:4px');
  const line = stage.label(lesson.t, V(), { ay: 0, dy: 12 }); line.on = false; let lineW = 0;
  /** Its tip points at L0 also where the key beside it leaves it less room. */
  function placeLine() {
    camera.updateMatrixWorld(); pt.copy(line.target).project(camera); const dx = Math.round(clamp(+stage.get('line', 0) + 12 + lineW / 2 - (pt.x + 1) / 2 * W, 0, lineW / 2 - 30));
    if (dx !== line.dx) { line.dx = dx; lesson.body.lastChild.style.left = `calc(50% - ${dx}px)`; }
  }

  /* ---------- the game ---------- */
  const TURN = Math.PI * 2, tick = () => Math.round(flip.to / TURN) * TURN; let run = null, last = 0;
  const unplug = () => { run = null; if (held()) { for (const e of ends) spit(e, e.k ? 1 : -1, 0.5, 2.5); rope.want = 5.4; } flip.to = tick(); };
  const reachOf = () => { jackAt(run.a, hv); pt.copy(hv); jackAt(run.b, hv); return 1.7 + pt.distanceTo(hv) * 1.12; };
  function start(n, kind) {
    run = { n, bad: kind === 'fail', a: pick[0], b: pick[1], t: 0, step: 0 }; last = n;
    rope.want = reachOf(); plugIn(ends[0], run.a); plugIn(ends[1], run.b); ends[1].t = reduced ? 0 : -0.16;
  }
  /** The cable is in: the build thinks about it. A wrong one is swallowed, considered, and spat out. */
  function play(dt) {
    const p = run; if (!p) return; p.t += dt; const now = reduced || p.skip;
    if (p.step === 0 && (now || p.t > 0.84)) {
      p.step = 1; if (p.bad) p.b.puff.to = 1; else {
        // From a cross it turns round to its tick, from a tick to the next one.
        if (Math.abs(flip.to - tick()) > 1) flip.to = tick(); else if (!reduced) { ticks(true); flip.to += TURN; }
        layers.forEach((l) => { l.bump.v += 1.1; }); p.a.up.v += 1.6; p.b.up.v += 2.2; stage.emit('verdict', p.n);
      }
    }
    if (p.step === 1 && p.bad && (now || p.t > 1.34)) {
      p.step = 2; ticks(false); flip.to = tick() + Math.PI; flip.v += reduced ? 0 : 9; s.shake = reduced ? 0 : 0.85; p.b.puff.to = 0; p.b.puff.v = -16; p.b.up.v = 3.4; p.b.layer.slide.v -= 5; p.b.layer.bump.v -= 2.4; s.no = p.b; s.noT = 0;
      rope.want = 5.4; rope.rest = Math.max(rope.rest, 0.16); fling(ends[1], V(4.6, 8.6, 5.4)); stage.emit('verdict', p.n);
    }
    if (p.step === 2 && (now || p.t > 1.84)) { p.step = 3; spit(ends[0], 1, 3.4, 7); p.a.up.v = 2; }
    if (!p.ran && (now || p.t > 1.8)) { p.ran = true; stage.emit('ran', p.n); }
    if (p.step && (reduced || p.t > 3)) run = null;
  }
  /** Shows how a run has ended that wasn't seen here. */
  function settle(n, kind) {
    last = n; if (kind === 'fail') { flip.to = flip.x = tick() + Math.PI; return; }
    run = { a: pick[0], b: pick[1] }; rope.want = reachOf(); rope.rest = rope.want / (N - 1); run = null;
    ends.forEach((e, i) => { plugIn(e, pick[i]); e.t = 1; e.in = true; jackAt(pick[i], e.pos); e.dir.copy(Zp); }); jackAt(pick[0], hv); jackAt(pick[1], pt);
    for (let i = 0; i < N; i++) { const t = i / (N - 1); P[i * 3] = lerp(hv.x, pt.x, t); P[i * 3 + 1] = lerp(hv.y, pt.y, t); P[i * 3 + 2] = lerp(hv.z, pt.z, t) + HOLD + Math.sin(t * Math.PI) * 0.5; } O.set(P); hang(160);
  }

  /* ---------- the bottom drawer ---------- */
  // Everything stands on L0. Pull it and the tower leans over its right edge, each drawer a moment after the one below; push it back and they land from the bottom up.
  const SLIP = [[0, 0, 0], [0.16, 0.1, 0.03], [-0.2, 1.12, -0.05], [0.3, -0.06, 0.05], [-0.14, 0.3, -0.03], [0.26, 0.12, 0.045], [-0.3, 0.34, -0.06], [0.22, 0.05, 0.05]]; // x, z, turn
  const jk = { on: false, n: 0, t: 0, back: 0, mark: 0, lean: 0, then: null, end: 0 }, HANG = 3.55, tremor = osc(60, 3.2);
  function pull(n) {
    Object.assign(jk, { on: true, n, t: 0, back: 0, mark: 0, lean: 0, then: null, end: 0 });
    for (const l of layers) { l.out = l.home = false; for (const o of Object.values(l.j)) { o.k = 200; o.c = 19; } }
  }
  const back = () => { if (jk.on && !jk.back) { jk.back = Math.max(jk.t, 0.001); stage.emit('back', jk.n); } };
  const rattle = (k) => layers.forEach((l, i) => { l.bump.v += k * (0.5 + ((i * 37) % 10) / 14); l.blocks.forEach((b, n) => { b.up.v += k * (0.4 + (((i + 2) * (n + 3) * 29) % 10) / 9); }); });
  /*
   * Two features don't stay on. How they fall is worked out once, in steps that are always as long, and then only played: so they
   * end up where there is room for them, however fast or slow the frames come.
   */
  const Y1 = V(0, 1, 0), ax = V(), dq = new THREE.Quaternion(), fq = new THREE.Quaternion(), FALL = 1 / 120;
  /** How far a tumbling block reaches down from its middle. */
  const drop = (f, m) => { const e = M4.makeRotationFromQuaternion(f.q).elements; return Math.abs(e[1]) * m.w / 2 + Math.abs(e[5]) * m.h / 2 + Math.abs(e[9]) * m.d / 2; };
  function tumble(f, m, h) {
    f.v.y -= 20 * h; f.c.addScaledVector(f.v, h); const a = f.w.length(); if (a > 0.001) f.q.premultiply(dq.setFromAxisAngle(ax.copy(f.w).divideScalar(a), a * h)).normalize();
    // what is under it: the bottom drawer, which is out, the plinth, or the floor
    const ax0 = Math.abs(f.c.x), ground = ax0 < WN / 2 && f.c.z < LIP + 1.62 ? 1.3 : ax0 < WN / 2 + 0.3 && f.c.z < LIP + 0.5 ? 0.45 : 0;
    const low = f.c.y - drop(f, m) - ground; if (low >= 0) return false;
    if (low < -0.6) { f.v.z = 3; return false; } // beside it, not on it
    let hit = false; f.c.y -= low; if (ground && f.v.z < 2.2) f.v.z = 2.2; if (f.v.y < -1.4) { f.hits++; f.v.y *= -0.4; f.v.x *= 0.62; f.v.z *= 0.62; f.w.multiplyScalar(-0.42); hit = ground > 1; } else { f.v.set(f.v.x * 0.86, 0, f.v.z * 0.86); f.w.multiplyScalar(0.8); }
    // tip onto the nearest flat side
    const e = M4.makeRotationFromQuaternion(f.q).elements, ux = Math.abs(e[1]), uy = Math.abs(e[5]), uz = Math.abs(e[9]), n = ux > uy && ux > uz ? 0 : uy > uz ? 1 : 2; ax.set(e[n * 4], e[n * 4 + 1], e[n * 4 + 2]); if (ax.y < 0) ax.negate(); fq.setFromUnitVectors(ax.normalize(), Y1).multiply(f.q); f.q.slerp(fq, Math.min(1, 16 * h * (f.hits > 1 ? 1 : 0.4)));
    return hit;
  }
  const loose = FALLS.map(({ name, at, c, q, v, w }) => {
    const mod = mods.get(name) ?? layers[5].blocks.at(-1), f = { c: V(...c), q: new THREE.Quaternion(...q), v: V(...v), w: V(...w), hits: 0 }, way = [], hits = [];
    for (let n = 0; n < 2.6 / FALL; n++) { way.push({ c: f.c.clone(), q: f.q.clone() }); if (tumble(f, mod, FALL)) hits.push(n * FALL); }
    return { mod, at, way, hits, st: 0, t: 0, c: V(), q: new THREE.Quaternion(), dc: V(), dq: new THREE.Quaternion(), c0: V(), q0: new THREE.Quaternion() };
  });
  /** Where it is after `t` seconds. From where it really was when it slipped it comes onto its way in the first third of a second. */
  function falling(f, t) {
    const x = Math.min(t / FALL, f.way.length - 1.001), i = Math.floor(x), a = f.way[i], b = f.way[i + 1], k = 1 - smooth(t / 0.35);
    f.c.lerpVectors(a.c, b.c, x - i).addScaledVector(f.dc, k); f.q.slerpQuaternions(a.q, b.q, x - i); if (k > 0) f.q.multiply(fq.identity().slerp(f.dq, k));
  }
  function joke(dt) {
    if (!jk.on) return; jk.t += dt; if (jk.t > HANG) back(); const t = jk.t, u = jk.back ? t - jk.back : -1, L0 = layers[0];
    const mark = (n, when, fn) => { if (jk.mark === n && when) { jk.mark++; fn(); } };
    if (u < 0) {
      L0.j.z.to = t < 0.1 ? 0 : t < 0.8 ? 0.34 : lerp(0.5, 1.62, smooth((t - 0.8) / 1.0)); L0.j.ry.to = t < 0.8 ? -0.015 : -0.075;
      mark(0, t > 0.12, () => rattle(0.7));
      mark(1, t > 0.92, () => { rattle(1.3); jk.lean = 0.036; }); mark(2, t > 1.34, () => { rattle(1.7); jk.lean = 0.076; }); mark(3, t > 1.76, () => { rattle(2.2); jk.lean = 0.122; tremor.v += 1.2; });
      for (let i = 1; i < 8; i++) { const l = layers[i], go = t > 1.0 + i * 0.09; if (go && !l.out) { l.out = true; l.bump.v += 2.4; } if (go) { l.j.x.to = SLIP[i][0]; l.j.z.to = SLIP[i][1]; l.j.ry.to = SLIP[i][2]; } }
    } else {
      if (jk.mark < 5) { jk.mark = 5; jk.lean = 0; L0.j.z.k = 520; L0.j.z.c = 30; L0.j.z.to = L0.j.ry.to = 0; }
      mark(5, u > 0.1, () => { s.shake = Math.max(s.shake, 0.45); L0.bump.v += 1.4; tremor.v -= 2; });
      for (let i = 1; i < 8; i++) { const l = layers[i]; if (l.home || u < 0.1 + i * 0.125) continue; l.home = true; for (const o of Object.values(l.j)) { o.k = 430; o.c = 25; o.to = 0; } l.bump.v -= 2.6; l.blocks.forEach((b) => { b.up.v += 1.6; }); }
    }
    const quiver = u < 0 && t > 2.2 ? Math.sin(t * 21) * 0.0022 + (t - 2.2) * 0.006 : 0;
    for (let i = 1; i < 8; i++) if (!layers[i].home) { const j = layers[i].j, below = layers[i - 1].j; j.rz.to = i === 1 ? jk.lean + quiver : layers[i - 1].home ? jk.lean : below.rz.x * 1.055; j.rx.to = i === 1 ? jk.lean * 0.34 : layers[i - 1].home ? 0 : below.rx.x * 1.03; }
    for (const [i, f] of loose.entries()) {
      const m = f.mod.m;
      if (f.st === 0 && u < 0 && t > f.at) {
        f.st = 1; f.t = t - f.at; f.hit = 0; f.mod.out = true; app.attach(m); f.q.copy(m.quaternion); f.c.set(0, f.mod.h / 2, 0).applyQuaternion(f.q).add(m.position);
        f.dc.copy(f.c).sub(f.way[0].c); f.dq.copy(f.way[0].q).invert().multiply(f.q);
      } else f.t += dt;
      if (f.st === 1) {
        falling(f, f.t); if (f.hits[f.hit] < f.t) { f.hit++; if (u < 0) { L0.bump.v -= 2; s.shake = Math.max(s.shake, 0.3); } }
        // One that is still in the air when L0 goes back turns round at once.
        if (u > (jk.back - f.at < 1 ? 0.12 : 1.06 + i * 0.2)) { f.st = 2; f.t = 0; f.c0.copy(f.c); f.q0.copy(f.q); }
      }
      if (f.st === 2) {
        const k = clamp(f.t / 0.62), e = ease.inOut(k), g = f.mod.layer.g; hv.copy(f.mod.home).applyMatrix4(g.matrix); hv.y += f.mod.h / 2;
        f.c.lerpVectors(f.c0, hv, e); f.c.y += Math.sin(k * Math.PI) * 1.1; f.c.z += Math.sin(Math.min(1, k * 1.04) * Math.PI) * 2.1; f.q.copy(f.q0).slerp(fq.copy(g.quaternion), e);
        if (k === 1) { f.st = 3; g.attach(m); m.position.copy(f.mod.home); m.quaternion.identity(); m.scale.setScalar(1); f.mod.out = false; f.mod.up.v = -2.6; f.mod.layer.bump.v -= 1.9; tremor.v += 0.5; }
      }
      if (f.st === 1 || f.st === 2) { m.quaternion.copy(f.q); m.position.set(0, -f.mod.h / 2, 0).applyQuaternion(f.q).add(f.c); m.position.y += jk.sink ?? 0; }
    }
    if (u > 1.15 && loose.every((f) => f.st === 0 || f.st === 3) && (jk.end += dt) >= 0.32) {
      jk.on = false; loose.forEach((f) => { f.st = 0; }); layers.forEach((l) => { l.out = l.home = false; }); stage.emit('stands', jk.n); const then = jk.then; jk.then = null; then?.();
    }
  }

  /** Does what the page says. See "act" at the top. */
  function obey(told) {
    const [what, number, kind] = String(told).split(','), n = +number;
    if ((line.on = what === 'stand' && !!+stage.get('line', 0)) && !reduced) lesson.body.animate([{ scale: 0.3 }, { scale: 1 }], { duration: 500 * K.dev.scale, easing: 'cubic-bezier(.3,1.7,.45,1)' });
    if (line.on) lineW = lesson.t.offsetWidth; jk.then = null;
    if (what === 'run') { if (jk.on) { back(); jk.then = () => start(n, kind); } else start(n, kind); }
    else if (what === 'done') { if (run?.n === n) run.skip = run.step < (run.bad ? 2 : 1); else if (last !== n) settle(n, kind); }
    else {
      unplug();
      if (what !== 'pull') { if (jk.on) back(); else if (what === 'back') stage.emit('stands', n); }
      else if (!jk.on) pull(n); else { back(); jk.then = () => pull(n); }
    }
  }

  /* ---------- the pointer ---------- */
  const HITS = { app: [...[...mods.values()].map((m) => m.hit), ...layers.map((l) => l.hit)], server: feats.map((f) => f.hit) };
  let mode = +stage.get('server', 0) ? 'server' : 'app', look = false, spin = 0, spinV = 0, dragged = false;
  // How far each machine is here, from 0 to 1. One leaves while the other lands, and either turns round where it is.
  const here = { app: 0, server: 0 }; here[mode] = 1; let gap = 0, mix0 = mode === 'server' ? 1 : 0; mix = mix0;
  const under = () => stage.pick(HITS[mode])?.object.userData ?? {};
  const named = (u) => (u.mod ? `block,${u.mod.name}` : u.layer ? `layer,${u.layer.n}` : u.feat ? `feature,${u.feat.name}` : '');
  stage.onHover(() => { look = true; });
  stage.onTap(() => { if (here[mode] < 0.8) return; const u = under(); if (u.mod) u.mod.up.v = Math.max(u.mod.up.v, 2.4); stage.emit('tap', named(u)); });
  stage.onDrag((dx, dy, ph) => { dragged = ph === 'move'; if (dragged) { spin = clamp(spin + dx * 0.0042, -MOST, MOST); spinV = 0; } });
  stage.onSet((name, v) => {
    if (name === 'room') fit();
    else if (name === 'layer') s.layer = +v; else if (name === 'row') s.row = +v; else if (name === 'rowFeature') s.rowFeature = v;
    else if (name === 'feature') { s.feature = v; if (SF[v]) SF[v].sq.v += 0.9; }
    else if (name === 'pair') { const next = pair(); next.forEach((m, i) => { if (m && m !== pick[i]) m.up.v = Math.max(m.up.v, 2.4); }); pick = next; }
    else if (name === 'act') obey(v);
    else if (name === 'server') { const to = +v ? 'server' : 'app'; if (to === mode) return; gap = here[to] ? 0 : 0.336 * here[mode]; mode = to; s.hoverLayer = s.hoverMod = s.hoverFeat = null; look = true; }
  });

  /* ---------- every frame ---------- */
  const creak = spring(0, 80, 6), arriving = spring(reduced ? 0 : 0.16, 70, 7); arriving.to = arriving.x; let begun = false;
  // Whoever has seen it in clay, see scripts/unpainted, finds the drawers settled as they stood there. When the paint is on them they hop once, and the pins pop up.
  stage.onEnter(() => { arriving.to = 0; if (stage.clay && !reduced) { arriving.v = 1.4; pins.forEach((p) => p.body.animate([{ scale: 0 }, { scale: 1 }], { duration: 500 * K.dev.scale, easing: 'cubic-bezier(.3,1.7,.45,1)' })); } });
  const mtx = new THREE.Matrix4(), cobalt = new THREE.Color(C.cobalt), inkC = new THREE.Color(C.ink);
  /** How far up a part still is: the machine leaves from its top and lands from its foot. */
  const lift = (k, i, n) => { const t = clamp(k * 1.7 - (i / n) * 0.7); return (1 - ease.out(t)) * 13; };
  function pass(dt) {
    for (const m of ['app', 'server']) {
      if (reduced) here[m] = m === mode ? 1 : 0; else if (m !== mode) here[m] = Math.max(0, here[m] - dt / 0.47);
      else if (gap > 0) gap -= dt; else here[m] = Math.min(1, here[m] + dt / 0.714);
    }
    const to = mode === 'server' ? 1 : 0; mix = damp(mix, to, 7, dt); if (Math.abs(mix - to) < 0.0005) mix = to;
  }
  const update = (dt, time) => {
    if (!begun && stage.ready) { begun = true; if (stage.clay) arriving.x = arriving.to = 0; }
    if (look) {
      look = false; const u = stage.pointer.inside && !stage.pointer.down && here[mode] > 0.8 ? under() : {};
      s.hoverMod = u.mod ?? null; s.hoverLayer = u.mod?.layer ?? u.layer ?? null; s.hoverFeat = u.feat?.name ?? null; stage.tell('over', named(u));
      stage.tell('cursor', u.mod || u.layer || u.feat || (stage.pointer.inside && stage.spotted()) ? 'pointer' : 'default');
    }
    if (!dragged) { spinV += (-spin * 60 - spinV * 9) * dt; spin += spinV * dt; if (reduced) spin = 0; }
    root.rotation.y = clamp(spin + stage.pointer.sx * 0.07, -MOST, MOST); root.rotation.x = -stage.pointer.sy * 0.025;
    pass(dt);

    if (app.visible = here.app > 0) {
      play(dt); joke(dt); s.shake = Math.max(0, s.shake - dt * 1.5); const q = s.shake ** 1.5, k = here.app, scare = s.layer !== 0 && !jk.on && (s.row === 0 || s.hoverLayer?.n === 0) ? 1 : 0; arriving.step(dt); creak.to = scare; creak.step(dt); let y7 = 0;
      let cx = 0, cy = 0, cz = 0, pz = 0, px = 0, below = 0;
      for (const l of layers) {
        const i = l.n, hot = s.row >= 0 ? s.row : s.layer, j = l.j, want = jk.on ? 0 : !i ? creak.to * 0.12 : hot === i ? (i === 2 ? 1.5 : 1.05) : s.hoverLayer === l ? 0.28 : 0;
        l.slide.to = want; const breathe = Math.sin(time * 1.15 - i * 0.42) * 0.018 + arriving.x; l.slide.step(dt); y7 += (i ? breathe + 0.018 + (i === 2 ? Math.min(0.72, Math.max(0, l.slide.x - 0.2) * 1.1) : Math.max(0, l.slide.x - 0.28) * 0.66) : 0); // the ones above make room for an open drawer
        // Lean: each drawer stands on the tilted one below it, and tips over that one's right or front edge.
        const rz = j.rz.step(dt) + creak.x * 0.0035 * i, rx = j.rx.step(dt), h = l.y0 - below; below = l.y0;
        if (i) { cx += Math.sin(pz) * h; cz += Math.sin(px) * h; cy += (Math.cos(pz) + Math.cos(px) - 2) * h + Math.abs(Math.sin(rz - pz)) * WN / 2 + Math.abs(Math.sin(rx - px)) * LIP; } pz = rz; px = rx;
        l.g.position.set(cx + j.x.step(dt) + q * Math.sin(time * 52 + i * 1.7) * 0.11, l.y0 + y7 + cy + l.bump.step(dt) * 0.12 + lift(k, i, 7), cz + j.z.step(dt) + l.slide.x + q * Math.sin(time * 41 + i) * 0.06); l.g.rotation.set(rx, j.ry.step(dt), q * Math.sin(time * 47 + i * 0.9) * 0.013 - rz);
        for (const b of l.blocks) {
          if (b.out) continue; const no = s.no === b && s.noT < 0.95 ? (1 - s.noT / 0.95) * Math.sin(Math.min(1, s.noT * 5) * Math.PI / 2) : 0, f = b.puff.step(dt);
          b.up.to = b === s.hoverMod ? 0.09 : 0; b.m.position.set(b.home.x, b.y0 + Math.max(-0.02, b.up.step(dt)) + no * 0.12 + q * Math.abs(Math.sin(time * 38 + b.w * 9)) * 0.1, b.home.z + f * 0.08 + no * 0.16); b.m.scale.set(1 + f * 0.03, 1 + f * 0.15, 1 + f * 0.36); b.m.rotation.y = no * Math.sin(s.noT * 21) * 0.19;
        }
      }
      s.noT += dt; layers[2].g.updateMatrix(); napping(dt); dolly.to = jk.on && !(jk.back && jk.t - jk.back > 1.5) ? 1 : 0; dolly.step(dt);
      // The frame leans with them, hinged on its right foot, and carries the sign.
      const mid = layers[4].j, al = mid.rz.x * 0.94 + tremor.step(dt) * 0.02, hx = WN / 2 - 0.35, sx = WN / 2 - 1.15 - hx, sy = TOP + 0.2 + y7, ca = Math.cos(al), sa = Math.sin(al);
      sign.position.set(hx + sx * ca + sy * sa, 0.4 - sx * sa + sy * ca + lift(k, 7, 7), -LIP - 0.2 + mid.rx.x * TOP); sign.rotation.set(0, flip.step(dt) + 0.2, q * Math.sin(time * 44) * 0.2 - al + tremor.x * 0.16);
      frame.position.y = lift(k, 0, 7); posts.position.set(hx - hx * ca, 0.4 + hx * sa + lift(k, 1, 7), 0); posts.rotation.set(mid.rx.x, 0, -al); posts.scale.y = 1 + y7 / TOP;
      // On the floor the cable leaves with the plinth. Plugged in, it hangs on its drawers.
      ropeStep(dt); const sink = jk.sink = lift(k, 0, 7), dropped = held() ? 0 : sink; cord.m.position.y = dropped; for (const e of ends) { e.m.position.copy(e.pos); e.m.position.y += dropped; e.m.quaternion.setFromUnitVectors(Zp, e.dir); }
      line.target.set(0.9, 0.62, LIP).applyEuler(root.rotation);
    } else dolly.x = dolly.v = dolly.to = 0;
    frameCamera(); if (line.on) placeLine();
    const pinned = mode === 'app' && here.app === 1 && !run && !held() && !jk.on;
    pinAt.forEach((p, i) => { const m = pick[i]; p.on = pinned && !!m && !(i && pick[0] === m); if (m) p.target.set(m.w / 2 - 0.17, m.jack.y + 0.2, m.jack.z).add(m.m.position).add(m.layer.g.position).applyEuler(root.rotation); });

    if (srv.visible = here.server > 0) {
      const k = here.server; for (const p of srvParts) p.o.position.y = p.o.userData.y0 + lift(k, p.order, 6); for (const o of onDesk) o.visible = k > 0.97;
      const active = s.rowFeature || s.hoverFeat || s.feature; for (const f of feats) f.g.scale.y = f.sq.step(dt);
      cables.forEach((c, i) => {
        const on = c.a === active; c.on = damp(c.on, on ? 1 : 0, 9, dt); c.t.material.color.copy(inkC).lerp(cobalt, c.on);
        const u = reduced ? 0.5 : (time * 0.42 + i * 0.29) % 1; c.curve.getPoint(u, c.dot); const z = c.on * clamp(Math.sin(u * Math.PI) * 5 - 0.9); beads.setMatrixAt(i, mtx.makeScale(z, z, z).setPosition(c.dot));
      }); beads.instanceMatrix.needsUpdate = true;
    }
  };
  for (const l of layers) l.slide.x = l.n && l.n === s.layer ? (l.n === 2 ? 1.5 : 1.05) : 0;
  stage.hide(pip); drawCord(); stage.onFrame(update); await stage.rest(); update(0.001, 0); obey(stage.get('act', 'rest'));
}

/** Two blocks on the edge of the first rule. For the app, two features side by side, with a cable that goes nowhere. For the server, one on top of another, with the import plugged in, pointing down. */
export async function rule(stage, K) {
  const { THREE, C, mat, box, puck, cyl, tube, plate, mesh, decal, spring, studio, bake, FONT, clamp } = K;
  const { scene, camera, reduced } = stage, V = (x, y, z) => new THREE.Vector3(x, y, z), group = (...o) => { const g = new THREE.Group(); if (o.length) g.add(...o); return g; };
  const PER = mat.plastic(C.persimmon), INK = mat.plastic(C.ink, { roughness: 0.38 }), WHT = mat.plastic(C.white), STEEL = mat.metal('#D9DCE0'), HOLE = mat.rubber('#050506');
  const D = 1.35, FACE = D / 2;
  studio(stage, { area: 7.5, floor: null, key: 3.2, env: 0.66, blur: 8, from: [-5, 8, 7] });

  const jack = (x, y, z) => [cyl(0.13, 0.14, 0.05, STEEL, { at: [x, y, z + 0.02], rot: [Math.PI / 2, 0, 0], seg: 28 }), cyl(0.08, 0.08, 0.05, HOLE, { at: [x, y, z + 0.024], rot: [Math.PI / 2, 0, 0], seg: 24 })];
  const print = (text, x, y, z, size = 0.345) => { const p = decal(text, { width: 1, font: FONT.text, weight: 700, px: 120, pad: 0.04 }), k = (size * 1.3 / 0.78) / p.geometry.parameters.height; p.scale.setScalar(k); p.position.set(x + k / 2, y, z + 0.004); return p; };
  /** A solid block: rounded, two grips on its lid, its name and a socket on the front. Stands on y = 0. */
  function solid(name, w, h) {
    const g = group(box(w, h, D, 0.07, PER, { at: [0, h / 2, 0] }), ...jack(w / 2 - 0.27, h - 0.36, FACE));
    for (const x of [-w / 4, w / 4]) { const n = K.slab(0.52, 0.2, 0.09, 0.1, PER, { at: [x, h + 0.035, 0.2], bevel: 0.03 }); g.add(n); }
    g.add(print(name, -w / 2 + 0.13, h - 0.36, FACE)); return bake(g);
  }
  /** One that is only planned: its frame, a tinted pane, and a name plate. */
  function planned(name, w, h) {
    const g = group(), r = 0.075, b = 0.15;
    for (const a of [-1, 1]) for (const q of [-1, 1]) g.add(box(b, h, b, r, PER, { at: [a * (w / 2 - r), h / 2, q * (FACE - r)] }), box(w, b, b, r, PER, { at: [0, a > 0 ? h - r : r, q * (FACE - r)] }), box(b, b, D, r, PER, { at: [a * (w / 2 - r), q > 0 ? h - r : r, 0] }));
    g.add(plate(w - 0.26, 0.56, 0.07, 0.12, WHT, { at: [0, h - 0.42, FACE] }), print(name, -w / 2 + 0.24, h - 0.42, FACE + 0.035), ...jack(w / 2 - 0.34, h - 0.42, FACE + 0.035)); const out = bake(g);
    const pane = mesh(new THREE.BoxGeometry(w - 0.14, h - 0.12, D - 0.14), mat.glass(C.persimmon, 0.24), { cast: false, receive: false, at: [0, h / 2, 0] }); pane.renderOrder = 2; out.add(pane); return out;
  }
  const plug = (at, rot) => { const g = group(puck(0.125, 0.36, 0.04, WHT, { rot: [Math.PI / 2, 0, 0], seg: 28 }), cyl(0.13, 0.13, 0.055, PER, { at: [0, 0, -0.06], rot: [Math.PI / 2, 0, 0], seg: 28 }), cyl(0.058, 0.058, 0.18, STEEL, { at: [0, 0, -0.24], rot: [Math.PI / 2, 0, 0], seg: 16 }), cyl(0.085, 0.105, 0.17, INK, { at: [0, 0, 0.24], rot: [Math.PI / 2, 0, 0], seg: 20 })); g.position.set(...at); if (rot) g.rotation.set(...rot); return g; };
  const CORD = mat.plastic(C.lilac);
  await stage.rest();
  const [left, right] = String(stage.get('app', ',')).split(','), [upper, lower] = String(stage.get('both', ',')).split(',');

  /* ---------- the app: two features that keep their distance ---------- */
  const app = group(), W1 = 1.98, W2 = 2.5, H = 1.12; scene.add(app);
  const a = { g: solid(left, W1, H), x: -1.56, turn: 0.1 }, b = { g: solid(right, W2, H), x: 1.34, turn: -0.07 };
  // Plugged in at one end only. The other end hangs over the edge of the card.
  const lead = group(); { const sx = W2 / 2 - 0.27, sy = H - 0.36; lead.position.set(sx, sy, FACE); lead.add(plug([0, 0, 0.3]), tube([[0, 0, 0.6], [0.02, -0.02, 0.86], [0.12, -0.3, 1.06], [0.15, -0.66, 0.99], [0.1, -0.98, 0.95], [0.12, -1.18, 0.96]], 0.075, CORD, { seg: 44 }), plug([0.13, -1.43, 0.96], [-Math.PI / 2, 0, -0.1])); bake(lead); }
  b.g.add(lead); for (const o of [a, b]) { o.up = spring(0, 130, 9); o.away = spring(0, 60, 9); app.add(o.g); }
  await stage.rest();

  /* ---------- the server: an import points down ---------- */
  const srv = group(), HB = 1.18, WB = 2.55, WI = 2.7; scene.add(srv);
  const id = solid(lower, WI, H), bk = planned(upper, WB, HB); bk.position.set(-0.14, H + 0.03, 0); bk.rotation.y = -0.05; id.rotation.y = 0.04;
  // Both blocks are turned a little, so the plugs are placed in the blocks' own space, straight in front of their sockets.
  { bk.updateMatrix(); id.updateMatrix(); const p1 = (dz) => V(WB / 2 - 0.34, HB - 0.42, FACE + dz).applyMatrix4(bk.matrix).toArray(), p2 = (dz) => V(WI / 2 - 0.27, H - 0.36, FACE + dz).applyMatrix4(id.matrix).toArray(), [x1, y1, z] = p1(0), [x2, y2] = p2(0);
    srv.add(id, bk, bake(group(plug(p1(0.34), [0, bk.rotation.y, 0]), plug(p2(0.3), [0, id.rotation.y, 0]), tube([p1(0.6), [x1 + 0.05, y1 - 0.03, z + 0.95], [x1 + 0.42, y1 - 0.5, z + 1.2], [x2 + 0.24, y2 + 0.12, z + 1.0], p2(0.56)], 0.075, CORD, { seg: 44 })))); }
  const both = { g: srv, up: spring(0, 130, 9) };

  /* ---------- which of them, and where they stand ---------- */
  camera.fov = 20; camera.near = 1; const HOP = 0.33; let server, ppu = 100, free = 9, at = { x: 0, y: 0, w: 1, h: 1 }, edge = 0;
  // One line of the picture is fixed: the blocks' feet stand a little below the top edge of the card.
  function fit() {
    [at] = [...K.places(stage.get('spot')), { x: 0, y: 0, w: stage.w, h: stage.h }]; const [y, words] = String(stage.get('edge', '0,0')).split(',').map(Number), room = y - at.y;
    ppu = server ? Math.min(at.w / 3.9, room / 2.5) : Math.min(at.w / 5.95, 124); edge = y + ppu * 0.2;
    // The server's two reach nearly up to the words above. They hop as high as there is room.
    free = server ? clamp((edge - ppu * 2.42 - words - 3) / ppu, 0, HOP) / HOP : 1;
  }
  const show = () => { server = !!+stage.get('server', 0); app.visible = !server; srv.visible = server; fit(); };
  show(); stage.onResize(fit);
  stage.onSet((name) => { if (name === 'server') { show(); (server ? both : a).up.v = 2.4; } else if (name === 'spot' || name === 'edge') fit(); });

  let near = null, look = false; const hits = [a, b, both], touched = () => { for (let o = stage.pick(server ? [srv] : [a.g, b.g])?.object; o; o = o.parent) { const f = hits.find((q) => q.g === o); if (f) return f; } return null; };
  const over = () => (stage.pointer.inside ? touched() : null); // a finger taps without ever being inside
  stage.onHover(() => { look = true; });
  // Poke one and it hops. Neither of them moves an inch closer to the other.
  const swing = spring(0, 34, 2.2);
  stage.onTap(() => { const o = touched(); if (!o) return; o.up.v = 5.6; if (o === both) return; (o === a ? b : a).away.v += 1.5; swing.v += o === b ? 2.4 : 1; });
  stage.onEnter(() => { if (!reduced) swing.v = 1.4; });

  stage.onFrame((dt, t) => {
    if (look) { look = false; const o = over(); stage.tell('cursor', o ? 'pointer' : 'default'); if (o && o !== near && !stage.pointer.down) o.up.v = 0.9; near = o; }
    const az = 0.27 + stage.pointer.sx * 0.12, up = 0.16 - stage.pointer.sy * 0.05, W = stage.w, tall = stage.h, dist = tall / (2 * Math.tan(THREE.MathUtils.degToRad(camera.fov / 2)) * ppu);
    camera.position.set(Math.sin(az) * Math.cos(up), Math.sin(up), Math.cos(az) * Math.cos(up)).multiplyScalar(dist); camera.lookAt(0, 0, 0); camera.setViewOffset(W, tall, W / 2 - (server ? at.x + at.w - ppu * 1.95 : at.x + at.w / 2), tall / 2 - edge, W, tall);
    const hop = (o) => Math.max(0, o.up.step(dt)) * (reduced ? 0.3 : 1);
    if (server) { srv.position.y = hop(both) * free; return; }
    for (const [o, d] of [[a, -1], [b, 1]]) { const m = Math.max(0, o.away.step(dt)); o.g.position.set(o.x + d * m * 0.4, hop(o), 0); o.g.rotation.set(0, o.turn, d * -m * 0.12); }
    lead.rotation.z = swing.step(dt) * 0.16 + (reduced ? 0 : Math.sin(t * 1.3) * 0.02);
  });
}
