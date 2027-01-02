// The opening: a phone built from five real layers. Drag to turn it, pull it apart, and scroll to go down through it.
//
// The page sets (all of it can come late, and change):
//   pull            0..100, the slider: how far apart the phone is at the top of the page. 60 until told
//   mids            "a,b,c,d,e": where the middle of each step is, in px from the chapter's top. The layers follow these
//   headlineBottom  px from the chapter's top
//   headlineRight   px from the window's left, where the headline's longest line ends. In a wide window the phone stands right of it
//   headlineLine    px, the height of one of the headline's four lines. In a wide window two small toys hang in their gaps
//   narrow          0 | 1: no room for words beside the phone. At the top of the page it stands under them, cut off by the window's foot, and
//                   goes up with the page; further down it has the window over the words about the layers to itself
//   wordsBottom     px from the chapter's top, in a narrow window: where the first screen's words end. The phone stands under them
//   keysRight, keysMiddle   px from the window's left and the chapter's top, in a narrow window: the pill hangs beside the first screen's two keys
//   captionTop      px from the window's top, in a narrow window: where the words about a layer begin. The layers stay over them
//   sideways        0 | 1: a phone held sideways
//   names           "UI\nState\n…": the name tags, from the front layer to the back
//   catch           1 each time the key that lies over Pip is pressed
//   answer          "close" | "wait": the key over one of the dialog's buttons was pressed
//   and for the light's cord what lights/lights.js says
// The page hears:
//   pull    "0..100"           the slider has moved by itself
//   open    "<chapter id>"     an app's icon was tapped
//   say     "<text>"           for the toast
//   cursor  "grab" | "pointer"
//   past    "1" | "0"          scrolled down past the hero: the slider goes
//   pip     "x,y" | "gone"     his middle, in px from the window's top left, while he can be caught
//           "found" | "warmer" he was caught | his key was pressed while something covers him
//   dialog  "x,y,w,h x,y,w,h" | ""   the dialog's two buttons, in px from the window's top left, while it is up
let arrived = false; // the opening has played
// In a narrow window the stack is peeled: its foot stands still, and a swipe lifts the uppermost layer off the next one, tips it towards the
// reader and takes it away upwards. All in units of the stack.
//   under, next, gone   the gaps between layers that wait, under the one the page is about, and over it
//   screen              what the screen goes further than the others: it would show as a thin line under the page's bar
//   foot                how far the foot is under the middle of the layers' room
//   room                how high that room is
//   tip                 how a lifted layer is held, in radians
const PEEL = { under: 0.26, next: 0.5, gone: 1.52, screen: 0.5, foot: 1.13, room: 3.25, tip: [0.13, 0.25, -0.12] };
export default async function (stage, K) {
  const { THREE, C, mat, rrect, mesh, box, plate, puck, ball, tube, icon, decal, screenMesh, sheen, bake, buddy, canvasTex, studio, spring, damp, clamp, lerp, map, smooth, ease, FONT } = K;
  const { scene, camera } = stage, V = THREE.Vector3, made = moulds(stage, K);
  studio(stage, { area: 11, key: 2.9, env: 0.6, fill: 0.75 });

  const rig = new THREE.Group(), turn = new THREE.Group(); turn.add(rig); scene.add(turn);
  const layers = [], backs = [];
  const layer = (t) => { const g = new THREE.Group(); g.userData.t = t; rig.add(g); layers.push(g); return g; };
  const flat = (m, x, y, z) => { m.rotation.x = Math.PI / 2; m.position.set(x, y, z); return m; };
  /** An open moulded tray, 1 × 2.145, with everything inside kept below its rim. */
  function tray(name, color, inner, ink = C.ink, t = 0.15) {
    const g = layer(t), s = rrect(0.97, 2.115, 0.155); s.holes.push(rrect(0.89, 2.035, 0.115));
    const b = 0.014, geo = new THREE.ExtrudeGeometry(s, { depth: t - b * 2, bevelEnabled: true, bevelThickness: b, bevelSize: b, bevelSegments: 3, curveSegments: 14 }); geo.translate(0, 0, -t / 2 + b);
    g.add(mesh(geo, mat.plastic(color)), plate(0.95, 2.095, 0.036, 0.145, mat.plastic(inner, { roughness: 0.62 }), { bevel: 0.008, at: [0, 0, -t / 2 + 0.02] }));
    for (const [x, y] of [[-0.39, 0.96], [0.39, 0.96], [-0.39, -0.96], [0.39, -0.96]]) { g.add(flat(puck(0.03, 0.03, 0.006, mat.metal(), { seg: 20 }), x, y, -t / 2 + 0.05)); g.add(box(0.04, 0.007, 0.008, 0.002, mat.rubber(), { at: [x, y, -t / 2 + 0.066], rot: [0, 0, 0.7], cast: false })); }
    const back = decal(name, { width: name.length > 5 ? 0.72 : 0.46, color: ink }); back.position.set(0, 0, -t / 2 - 0.002); back.rotation.set(0, Math.PI, Math.PI / 2); g.add(back); backs.push(back);
    g.userData.floor = -t / 2 + 0.038; return g;
  }

  /* ---- UI: the glass and a home screen whose icons open the page's chapters ---- */
  const apps = [['pair', 'Bluetooth', C.cobalt, '#fff', 'M12 2v8L7.5 6.2 6 7.8l5 4.2-5 4.2 1.5 1.6L12 14v8l7-6-5-4 5-4zM14 6.6 16 8l-2 1.6zM14 14.4 16 16l-2 1.4z'],
    ['apps', 'Apps', C.persimmon, '#fff', 'M13 2 4 14h6l-1 8 9-12h-6z'], ['beacon', 'Beacon', C.butter, C.ink, 'M9 2h6l1 5H8zM8 9h8l2 13H6z'],
    ['frames', 'Frames', C.ink, C.butter, 'M3 10h3v8H3zM8 6h3v12H8zM13 11h3v7h-3zM18 8h3v10h-3z'], ['shelf', 'Shelf', C.pink, C.ink, 'M3 4h5v14H3zM10 4h5v14h-5zM17 4h4v14h-4zM2 20h20v2H2z'],
    ['story', 'Story', '#fff', C.persimmon, 'M3 21v-4h5v-4h5V9h5V5h4v16z'], ['modules', 'Modules', C.lilac, C.ink, 'M3 3h8v8H3zM13 3h8v8h-8zM3 13h8v8H3zM13 13h8v8h-8z'],
    ['notes', 'Writing', C.sky, C.ink, 'M4 20l1-5L16 4l4 4L9 19z'], ['contact', 'Contact', '#2FA36B', '#fff', 'M2 5h20v14H2zM4.5 7 12 13l7.500-6z']];
  stage.tell('cursor', 'grab'); stage.tell('dialog', ''); // what the page may still think from before it was taken down
  let hot = -1, minute = -1, lift = 0; // lift: on phones the dialog sits higher, clear of the slider
  const cell = (i) => ({ x: 62 + (i % 3) * 122, y: 452 + ((i / 3) | 0) * 142, s: 98 });
  const paths = apps.map((a) => new Path2D(a[4]));
  // The screen has moods: at home, asleep, not responding, or restarting. Pip peeks over the notification and watches the pointer.
  let mode = 'home', eyeX = 0, eyeY = 0, shut = false, dizzy = 0, lid = 1, big = 1, gaze = null, glare = 0;
  // The screen's colours by day, and those by night, which are drawn on a second one: while the light goes both show.
  const DAY = { pip: C.persimmon, eye: C.ink, spark: '#fff', bg: '#F2EFE9', blob: C.sky, ink: C.ink, card: '#fff', soft: '#5d6067', faint: '#55585F', key: '#ECEDEF', app: 1 };
  const NIGHT = { pip: '#1D1F26', eye: '#FFF1D6', spark: '#1D1F26', bg: '#0D0F14', blob: '#191C24', ink: '#F6F1E8', card: '#20232C', soft: '#A3A4AC', faint: '#A3A4AC', key: '#30343F', app: 0.9 };
  let pal = DAY;
  const pipFace = (g, x, y, r, k = 1) => {
    g.fillStyle = pal.pip; g.beginPath(); g.arc(x, y, r, 0, 7); g.fill(); g.fillStyle = g.strokeStyle = pal.eye; g.lineWidth = r * 0.085; g.lineCap = 'round';
    for (const s of [-1, 1]) { const ex = x + s * r * 0.32 + eyeX * r * 0.2, ey = y + eyeY * r * 0.16 + r * 0.06, h = r * 0.24 * big;
      if (dizzy > 0) { g.beginPath(); g.moveTo(ex - h * 0.6, ey - h * 0.6); g.lineTo(ex + h * 0.6, ey + h * 0.6); g.moveTo(ex + h * 0.6, ey - h * 0.6); g.lineTo(ex - h * 0.6, ey + h * 0.6); g.stroke(); }
      else if (shut || k === 0 || lid < 0.12) { g.beginPath(); g.arc(ex, ey - h * 0.35, h * 0.7, 0.35, Math.PI - 0.35); g.stroke(); }
      else { g.beginPath(); g.ellipse(ex, ey, r * 0.135 * big, h * lid, 0, 0, 7); g.fill(); g.fillStyle = pal.spark; g.beginPath(); g.arc(ex + r * 0.035 * big, ey - h * 0.42 * lid, r * 0.045 * big * Math.min(1, lid * 1.6), 0, 7); g.fill(); g.fillStyle = pal.eye; } }
  };
  const look = (colours) => (g, w, h) => { pal = colours;
    const d = new Date(), clock = d.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' }); g.textBaseline = 'alphabetic'; g.textAlign = 'left';
    if (mode === 'doze') {
      g.fillStyle = pal.pip; g.fillRect(0, 0, w, h); g.fillStyle = g.strokeStyle = pal.eye; g.lineWidth = 15; g.lineCap = 'round';
      for (const x of [w / 2 - 88, w / 2 + 88]) {
        if (shut) { g.beginPath(); g.moveTo(x - 38, h * 0.45); g.quadraticCurveTo(x, h * 0.45 + 13, x + 38, h * 0.45); g.stroke(); continue; }
        g.beginPath(); g.ellipse(x, h * 0.44, 33, 56, 0, 0, 7); g.fill(); g.fillStyle = pal.spark; g.beginPath(); g.arc(x + 9, h * 0.44 - 24, 13, 0, 7); g.fill(); g.fillStyle = pal.eye;
      }
      return;
    }
    if (mode === 'sleep' || mode === 'boot') {
      g.fillStyle = '#0A0A0C'; g.fillRect(0, 0, w, h); pipFace(g, w / 2, h * 0.53, 74, mode === 'boot' ? 1 : 0); g.textAlign = 'center'; g.fillStyle = '#F2EFE9';
      if (mode === 'sleep') { g.font = `88px ${FONT.display}`; g.letterSpacing = '-4px'; g.fillText(clock, w / 2, h * 0.36); g.letterSpacing = '0px'; g.font = `600 26px ${FONT.text}`; g.fillText('Asleep. Move to wake me.', w / 2, h * 0.68); } else { g.font = `600 28px ${FONT.text}`; g.fillText('Putting the state back', w / 2, h * 0.66); }
      g.textAlign = 'left'; return;
    }
    g.fillStyle = pal.bg; g.fillRect(0, 0, w, h); g.fillStyle = pal.blob; g.beginPath(); g.arc(w * 0.86, 160, 250, 0, 7); g.fill(); pipFace(g, 384, 204, 92);
    g.fillStyle = pal.ink; g.font = `88px ${FONT.display}`; g.letterSpacing = '-5px'; g.fillText(clock, 32, 178); g.letterSpacing = '0px';
    g.font = `600 27px ${FONT.text}`; g.fillText(d.toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'long' }), 37, 224);
    g.fillStyle = pal.card; g.beginPath(); g.roundRect(34, 266, w - 68, 142, 34); g.fill();
    g.fillStyle = pal.ink; g.font = `600 27px ${FONT.text}`;
    if (dizzy > 0) { g.font = `48px ${FONT.display}`; g.fillText('Whoa. Easy.', 62, 354); }
    else { g.font = `80px ${FONT.display}`; g.fillText('0', 60, 366); g.font = `600 27px ${FONT.text}`; g.fillText('janky frames at 120 Hz', 142, 318); g.fillStyle = pal.soft; g.font = `500 24px ${FONT.text}`; g.fillText('in one onboarding animation,', 142, 350, 278); g.fillText('on a budget Android phone', 142, 380, 278); }
    apps.forEach(([, name, bg, fg], i) => { const c = cell(i), k = i === hot ? 1.1 : 1; g.save(); g.translate(c.x + c.s / 2, c.y + c.s / 2); g.scale(k, k); g.globalAlpha = pal.app; g.fillStyle = bg; g.beginPath(); g.roundRect(-c.s / 2, -c.s / 2, c.s, c.s, 28); g.fill(); g.scale(2.5, 2.5); g.translate(-12, -12); g.fillStyle = fg; g.fill(paths[i]); g.restore(); g.fillStyle = pal.ink; g.font = `600 20px ${FONT.text}`; g.textAlign = 'center'; g.fillText(name, c.x + c.s / 2, c.y + c.s + 27); g.textAlign = 'left'; });
    g.fillStyle = pal.ink; g.beginPath(); g.roundRect(w / 2 - 70, h - 26, 140, 8, 4); g.fill();
    if (mode === 'anr') {
      g.fillStyle = 'rgba(12,12,16,.62)'; g.fillRect(0, 0, w, h); g.save(); g.translate(0, -lift); g.fillStyle = pal.card; g.beginPath(); g.roundRect(26, 372, w - 52, 372, 44); g.fill(); g.fillStyle = pal.ink;
      g.font = `38px ${FONT.display}`; g.letterSpacing = '-1px'; g.fillText('UI isn’t', 60, 442); g.fillText('responding', 60, 484); g.letterSpacing = '0px'; g.fillStyle = pal.faint; g.font = `500 25px ${FONT.text}`; g.fillText('It has lost its state.', 60, 526);
      [['Close app', 560], ['Wait', 646]].forEach(([t, y], i) => { g.fillStyle = hot === 100 + i ? C.butter : pal.key; g.beginPath(); g.roundRect(46, y, w - 92, 76, 24); g.fill(); g.fillStyle = hot === 100 + i ? C.ink : pal.ink; g.font = `700 29px ${FONT.text}`; g.fillText(t, 72, y + 48); }); g.restore();
    }
  };
  // The night's screen is only there once the lights ask for it (lights/lights.js), and drawn only while it shows.
  const home = canvasTex(465, 1037, look(DAY)), drawDay = home.redraw; let dusk = null, light = 'day';
  home.redraw = () => { if (light !== 'night' || !dusk) drawDay(); if (light !== 'day') dusk?.redraw(); };
  await stage.rest(); const ui = layer(0.09);
  ui.add(plate(1, 2.145, 0.08, 0.17, mat.plastic(C.ink, { roughness: 0.25 }), { bevel: 0.024 }), plate(1.012, 2.157, 0.03, 0.174, mat.metal('#D5D9DD'), { bevel: 0.01, at: [0, 0, -0.01] }));
  const scr = screenMesh(home); scr.position.z = 0.0412; scr.userData.screen = true; ui.add(scr, mesh(scr.geometry, sheen(), { cast: false, receive: false, at: [0, 0, 0.0425] }));
  ui.add(mesh(new THREE.CircleGeometry(0.026, 24), new THREE.MeshBasicMaterial({ color: '#08080a' }), { cast: false, at: [0, 0.965, 0.043] }));

  /* ---- State: knobs, faders and switches that keep moving ---- */
  await stage.rest(); const movable = [], m4 = new THREE.Matrix4();
  /** Copies of one part that move on their own but cost a single draw. */
  const many = (parent, geo, material, n) => { const m = new THREE.InstancedMesh(geo, material, n); m.castShadow = m.receiveShadow = true; m.frustumCulled = false; parent.add(m); return m; };
  const st = tray('State', C.lilac, '#A995EA'), sf = st.userData.floor, movers = [];
  for (const [x, y, r, c] of [[-0.21, 0.66, 0.17, C.white], [0.21, 0.66, 0.17, C.persimmon]]) {
    const k = new THREE.Group(); k.position.set(x, y, sf); movable.push(k); k.add(flat(puck(r, 0.05, 0.012, mat.plastic(C.ink), {}), 0, 0, 0.02), flat(puck(r * 0.78, 0.08, 0.02, mat.plastic(c), {}), 0, 0, 0.045), box(0.022, r * 0.5, 0.012, 0.005, mat.plastic(C.ink), { at: [0, r * 0.42, 0.087], cast: false }));
    st.add(k); movers.push((t) => { k.rotation.z = Math.sin(t * 0.7 + x * 9) * 1.5; });
  }
  [-0.27, 0, 0.27].forEach((x, i) => {
    st.add(box(0.05, 0.62, 0.02, 0.01, mat.plastic(C.ink), { at: [x, 0.04, sf + 0.012] })); for (let n = 0; n < 5; n++) st.add(box(0.03, 0.008, 0.006, 0.002, mat.matte(C.white), { at: [x + 0.065, -0.2 + n * 0.12, sf + 0.004], cast: false }));
    const f = new THREE.Group(); f.add(box(0.16, 0.1, 0.07, 0.02, mat.plastic([C.butter, C.white, C.cobalt][i]), { at: [0, 0, sf + 0.05] }), box(0.13, 0.012, 0.01, 0.003, mat.plastic(C.ink), { at: [0, 0, sf + 0.086], cast: false }));
    f.position.x = x; st.add(f); movable.push(f); movers.push((t) => { f.position.y = 0.04 + Math.sin(t * (0.8 + i * 0.27) + i * 2) * 0.22; });
  });
  await stage.rest(); const knobs = many(st, new THREE.SphereGeometry(0.044, 18, 12), mat.plastic(C.white), 6);
  for (let i = 0; i < 6; i++) {
    const x = -0.27 + (i % 3) * 0.27, y = -0.48 - ((i / 3) | 0) * 0.24, on = mat.plastic(['#2FA36B', C.persimmon, C.cobalt][i % 3]);
    st.add(plate(0.2, 0.11, 0.04, 0.055, on, { at: [x, y, sf + 0.02], bevel: 0.01 }));
    const s = spring(i % 2 ? 0.045 : -0.045, 260, 18); movers.push((t, dt) => { s.to = Math.sin(t * 0.9 + i * 2.4) > 0 ? 0.045 : -0.045; knobs.setMatrixAt(i, m4.makeScale(1, 1, 0.7).setPosition(x + s.step(dt), y, sf + 0.05)); knobs.instanceMatrix.needsUpdate = true; });
  }

  /* ---- Domain: every outcome leaves in the same box, success or failure ---- */
  await stage.rest(); const dm = tray('Domain', C.butter, '#D99A12'), df = dm.userData.floor;
  await stage.rest(); const failed = await made.tile(true); await stage.rest(); const spots = [...Array(8)].map((_, i) => [i % 2 ? 0.205 : -0.205, 0.7 - ((i / 2) | 0) * 0.47]), sets = (await made.tile(false)).children.map((c) => { c.updateMatrix(); return many(dm, c.geometry.clone().applyMatrix4(c.matrix), c.material, 7); }); dm.add(failed); movable.push(failed);
  movers.push((t) => { spots.forEach(([x, y], i) => { const z = df + Math.max(0, Math.sin(t * 1.5 - i * 0.8)) ** 6 * 0.05; if (i === 5) failed.position.set(x, y, z); else { m4.makeTranslation(x, y, z); for (const m of sets) m.setMatrixAt(i > 5 ? i - 1 : i, m4); } }); for (const m of sets) m.instanceMatrix.needsUpdate = true; });

  /* ---- Protocol: the board. Pulses run its traces, one command at a time ---- */
  await stage.rest(); const pr = tray('Protocol', C.white, '#1B37D6', C.white), pf = pr.userData.floor, gold = mat.metal('#F0C04A'), chipM = mat.plastic('#17181C', { roughness: 0.5 });
  const chip = (x, y, w, h, n) => { pr.add(plate(w, h, 0.05, 0.025, chipM, { at: [x, y, pf + 0.035], bevel: 0.008 })); for (let i = 0; i < n; i++) { const yy = y - h / 2 + ((i + 0.5) * h) / n; pins.push([x - w / 2 - 0.012, yy, 0], [x + w / 2 + 0.012, yy, 0]); } };
  const pins = []; chip(0, 0.18, 0.46, 0.46, 8); chip(-0.22, 0.78, 0.28, 0.2, 4); chip(0.24, 0.8, 0.2, 0.24, 4); chip(-0.23, -0.56, 0.24, 0.32, 6); chip(0.22, -0.5, 0.3, 0.2, 4);
  await stage.rest(); const pin = new THREE.InstancedMesh(new THREE.BoxGeometry(0.036, 0.022, 0.02), gold, pins.length), mm = new THREE.Matrix4(); pins.forEach(([x, y], i) => pin.setMatrixAt(i, mm.makeTranslation(x, y, pf + 0.016))); pin.castShadow = true; pr.add(pin);
  const name1 = decal('Protocol', { width: 0.36, color: '#fff' }), name2 = decal('one command in flight', { width: 0.34, color: '#AEB3BB', font: FONT.text, weight: 600 }); name1.position.set(0, 0.21, pf + 0.0625); name2.position.set(0, 0.13, pf + 0.0625); pr.add(name1, name2);
  await stage.rest(); const runs = [[[-0.18, 0.67], [-0.18, 0.55], [-0.12, 0.42]], [[0.24, 0.67], [0.24, 0.56], [0.14, 0.42]], [[-0.12, -0.06], [-0.12, -0.2], [-0.23, -0.29], [-0.23, -0.39]], [[0.12, -0.06], [0.12, -0.22], [0.22, -0.3], [0.22, -0.39]], [[-0.23, -0.73], [-0.23, -0.82], [-0.1, -0.9], [0.1, -0.9]], [[0.24, -0.61], [0.24, -0.78], [0.12, -0.9]], [[-0.36, 0.7], [-0.4, 0.5], [-0.4, -0.4], [-0.36, -0.52]], [[0.35, 0.72], [0.4, 0.5], [0.4, -0.3], [0.37, -0.44]]];
  const curves = runs.map((p) => { const m = tube(p.map(([x, y]) => [x, y, pf + 0.008]), 0.009, gold, { seg: 24, tension: 0.15, cast: false }); pr.add(m); return m.userData.curve; });
  for (const [x, y, c] of [[-0.02, 0.76, C.butter], [-0.02, 0.68, C.butter], [0.0, -0.44, C.persimmon], [0.0, -0.56, C.persimmon], [0.0, -0.68, C.butter]]) pr.add(box(0.07, 0.036, 0.034, 0.008, mat.plastic(c), { at: [x, y, pf + 0.02] }));
  pr.add(plate(0.34, 0.09, 0.05, 0.02, mat.metal(), { at: [0, -0.93, pf + 0.03], bevel: 0.008 }));
  const pulses = many(pr, new THREE.SphereGeometry(0.022, 14, 10), mat.glow('#fff', 1), curves.length), pv = new V(); pulses.castShadow = pulses.receiveShadow = false;
  curves.forEach((_, i) => pulses.setColorAt(i, new THREE.Color(i % 2 ? '#FF8A5C' : '#FFE08A')));
  movers.push((t) => { curves.forEach((c, i) => { const u = (t * 0.55 + i * 0.31) % 1.6; if (u <= 1) c.getPoint(i % 2 ? 1 - u : u, pv); m4.makeScale(u <= 1 ? 1 : 0, u <= 1 ? 1 : 0, u <= 1 ? 1 : 0).setPosition(pv.x, pv.y, pv.z + 0.012); pulses.setMatrixAt(i, m4); }); pulses.instanceMatrix.needsUpdate = true; });

  /* ---- Transport: two native radios, one antenna, the cell that feeds them ---- */
  await stage.rest(); const tr = tray('Transport', C.sky, '#7FB2E6'), tf = tr.userData.floor, rune = 'M10 1v9L5.500 6.200 4 7.900 9 12l-5 4.100 1.500 1.700L10 14v9l8.500-7L13.500 12 18.500 8zM12.500 6.200 14.800 8 12.500 9.900zM12.500 14.100 14.800 16 12.500 17.800z';
  for (const [y, a, b, c] of [[0.72, 'Android', 'BluetoothGatt', '#2FA36B'], [0.24, 'iOS', 'CoreBluetooth', C.white]]) {
    tr.add(plate(0.74, 0.38, 0.07, 0.05, mat.metal('#E3E6E9', { roughness: 0.36 }), { at: [0, y, tf + 0.04], bevel: 0.012 }), plate(0.17, 0.17, 0.03, 0.045, mat.plastic(c === C.white ? C.ink : c), { at: [-0.23, y, tf + 0.082], bevel: 0.008 }));
    const r = icon(rune, { size: 0.12, depth: 0.006, bevel: 0.002, material: mat.plastic(C.white) }); r.position.set(-0.23, y, tf + 0.099); r.castShadow = false;
    const d1 = decal(a, { width: a === 'iOS' ? 0.15 : 0.32 }), d2 = decal(b, { width: 0.34, font: FONT.text, weight: 600 }); d1.position.set(a === 'iOS' ? -0.05 : 0.035, y + 0.045, tf + 0.0775); d2.position.set(0.04, y - 0.055, tf + 0.0775); tr.add(r, d1, d2); await stage.rest();
  }
  const coil = []; for (let i = 0; i <= 150; i++) { const a = (i / 150) * Math.PI * 10, r = 0.09 + (i / 150) * 0.2; coil.push(new V(Math.cos(a) * r - 0.01, -0.285 + Math.sin(a) * r * 0.8, tf + 0.014)); }
  tr.add(tube(coil, 0.0085, mat.metal('#D98A4B'), { seg: 260 }));
  await stage.rest(); const cellB = plate(0.74, 0.32, 0.09, 0.05, mat.plastic(C.persimmon), { at: [0, -0.8, tf + 0.048], bevel: 0.016 }), bolt = icon('M13 2 4 14h6l-1 8 9-12h-6z', { size: 0.2, depth: 0.014, bevel: 0.003, material: mat.plastic(C.white) }); bolt.position.set(0, -0.8, tf + 0.1); tr.add(cellB, bolt);
  const waves = [0, 1, 2].map(() => { const m = mesh(new THREE.TorusGeometry(1, 0.012, 8, 64), new THREE.MeshBasicMaterial({ color: '#fff', transparent: true, depthWrite: false }), { cast: false, receive: false }); m.position.set(-0.01, -0.285, tf + 0.03); tr.add(m); movable.push(m); return m; });

  /* ---- The back shell ---- */
  await stage.rest(); const sh = layer(0.1); sh.add(plate(1, 2.145, 0.09, 0.17, mat.plastic(C.ink, { roughness: 0.3 }), { bevel: 0.034 }));
  sh.add(plate(0.42, 0.42, 0.05, 0.12, mat.plastic(C.ink, { roughness: 0.2 }), { at: [-0.23, 0.8, -0.055], bevel: 0.014 }));

  for (const g of layers) { await stage.rest(); bake(g, movable); } bake(movable[0]); bake(movable[1]); movable[0].children.concat(movable[1].children).forEach((m) => { m.castShadow = false; });
  // Screws, pins, ticks and badges sit deep inside the trays: their shadows can't be seen, and each one costs an extra draw.
  const quiet = new Set([mat.metal(), mat.rubber(), mat.matte(C.white), mat.matte('#A2A19C'), made.soft('#2FA36B'), made.soft(C.persimmon), gold, mat.plastic('#2FA36B'), mat.metal('#E3E6E9', { roughness: 0.36 }), mat.metal('#D98A4B')]);
  layers.forEach((g) => g.traverse((m) => { if (!m.isMesh || m === pulses) return; if (quiet.has(m.material) || m.material.transparent || (m.geometry.boundingSphere ?? (m.geometry.computeBoundingSphere(), m.geometry.boundingSphere)).radius < 0.11) m.castShadow = m.receiveShadow = false; }));

  /* ---- Things floating around it ---- */
  await stage.rest(); const extras = [
    [await made.bolt(), [-0.55, 1.72, -1.2], [0.1, -0.4, 0.2]],
    [await made.rune(), [-0.42, 0.2, -0.9], [0, 0.45, 0.1]],
    [bell(), [0.05, -1.62, 0.7], [-0.5, 0.3, -0.3]], [made.lock(), [3.75, -0.35, -0.6], [0.1, -0.55, 0.12]],
    [made.pill(), [3.12, -0.95, 0.9], [0.3, 0.2, 1.0]], [made.ball(0.2, C.white), [3.75, 1.5, -1.6], [0, 0, 0]], [made.ball(0.13, C.lilac), [3.34, 1.7, 0.2], [0, 0, 0]],
  ].map(([m, p, r], i) => { if (i < 2 || i > 4) m.castShadow = false; if (i < 2 || i > 5) m.receiveShadow = false; const g = new THREE.Group(); g.add(m); scene.add(g); return { g, p, r, n: [0, 0], u: 0, small: 1, i, s: spring(0, 90, 11) }; });
  const { tongue } = extras[2].g.children[0].userData, DOWN = new V(0, -1, 0), hang = new V(), bellQ = new THREE.Quaternion(), STILL = new THREE.Quaternion();
  function bell() {
    // Turned from the mouth up, so the surface faces out: an outer wall with a rounded lip, then a darker inside.
    const turned = (p, m, o) => mesh(new THREE.LatheGeometry(new THREE.SplineCurve(p.map(([x, y]) => new THREE.Vector2(x, y))).getPoints(48), 48), m, o);
    const g = new THREE.Group(), tongue = new THREE.Group(), ink = mat.plastic(C.ink);
    g.add(turned([[0.335, -0.27], [0.35, -0.305], [0.385, -0.31], [0.41, -0.28], [0.395, -0.235], [0.325, -0.14], [0.285, 0], [0.262, 0.18], [0.205, 0.33], [0.1, 0.41], [0.001, 0.42]], mat.plastic(C.butter)));
    g.add(turned([[0.001, 0.36], [0.09, 0.35], [0.18, 0.28], [0.225, 0.16], [0.245, -0.01], [0.28, -0.15], [0.335, -0.27]], mat.matte('#B9780F'), { cast: false }));
    g.add(mesh(new THREE.TorusGeometry(0.075, 0.026, 12, 32), ink, { at: [0, 0.49, 0] }));
    tongue.position.y = 0.32; tongue.add(ball(0.1, ink, { at: [0, -0.6, 0] }), mesh(new THREE.CylinderGeometry(0.02, 0.02, 0.56, 10), ink, { at: [0, -0.3, 0] })); g.add(bake(tongue)); g.userData.tongue = tongue; return g;
  }

  /* ---- Pose ---- */
  // The tags hang on the layers, front to back.
  const anchors = layers.slice(0, 5).map((g) => { const o = new THREE.Object3D(); g.add(o); return o; }); let tags = [];
  const nameTags = () => { for (const l of tags) { l.el.remove(); stage.labels.splice(stage.labels.indexOf(l), 1); } tags = String(stage.get('names', '')).split('\n').filter(Boolean).slice(0, 5).map((text, i) => stage.label(stage.tag(text), anchors[i], { ax: 0, ay: 0.5, dx: 10 })); };
  let narrow = false, heroK = 1, stepK = 1, peelK = 1, stepY = 0, px = 0, spin = 0, spinV = 0, enter = 9, dist = 9.4, back = 1, view = 1, seen = 1, heroY = 0, hung = [], aside = 0, low = 0, pull = +stage.get('pull', 60), stale = true;
  const slide = layers.map(() => 0), depth = layers.map(() => 0), share = layers.map(() => 0);
  // Where each step's middle sits on the page: the layers follow these, however tall the words are.
  let mids = [];
  /** 0 at the top of the page, 1 with the first step centred, 2 with the second, and so on. */
  const stepAt = (y, vh) => { const m = y + vh / 2, n = mids.length; if (m <= mids[0]) return y / Math.max(1, mids[0] - vh / 2); for (let i = 1; i < n; i++) if (m <= mids[i]) return i + (m - mids[i - 1]) / (mids[i] - mids[i - 1]); return n + (m - mids[n - 1]) / (mids[n - 1] - mids[n - 2]); };
  /** Fits everything to the window and to what the page has set. Until it has, the page is taken to be laid out as it was designed. */
  const layout = (w, h) => {
    const { vw, vh } = stage; narrow = !!+stage.get('narrow', vw < 560 || (vw <= 900 && vh > 500) ? 1 : 0); low = +stage.get('sideways', vh <= 500 && vw >= 560 ? 1 : 0) ? 1 : 0;
    const told = String(stage.get('mids', '')).split(',').map(parseFloat).filter(Number.isFinite), line = +stage.get('headlineLine', 0.93 * (narrow ? Math.min(vw * 0.126, vh * 0.086, 104) : Math.min(vw * 0.086, vh * 0.14, 140))), head = +stage.get('headlineBottom', (narrow ? 84 : clamp(vh * 0.13, 92, 136)) + 4 * line);
    mids = told.length > 1 ? told : [0, 1, 2, 3, 4].map((i) => Math.max(vh, 620) + (i + 0.5) * vh * (narrow ? 1 : 0.7));
    const up = narrow ? 300 : 0; if (up !== lift) { lift = up; if (mode === 'anr') home.redraw(); }
    if (narrow) placeNarrow(w, h, head, line);
    // A wide window that is too square for the headline and the phone beside it is seen from further back, as if it were wider.
    const across = narrow ? 0 : Math.max(0, w - 1440) * 0.15, words = +stage.get('headlineRight', vw * 0.49);
    view = w / h; seen = narrow ? view : Math.max(view, Math.min(1.7, 1.33 + ((words - across) / vw - 0.492) * 4.4)); back = seen / view;
    dist = 9.4; aside = across * 2 * dist * back * Math.tan((14 * Math.PI) / 180) / h; camera.fov = narrow ? 30 : 28; camera.updateProjectionMatrix(); anchors.forEach((o) => o.position.set(narrow ? 0.5 : 0.52, narrow ? -0.55 : -0.75, 0)); tags.forEach((l) => { l.ax = narrow ? 1 : 0; l.dx = narrow ? 22 : 10; });
    const tall = 2 * Math.tan((camera.fov / 2) * Math.PI / 180);
    // The bolt hangs after the headline's short first line and the rune after its short third, as large as the gap there.
    hung = narrow || low ? [] : [[1.08, 3.57, 1.457], [0.91, 1.5, 1.497]].map(([left, up, size], i) => {
      const px = tall * (dist * back - extras[i].p[2]) / h;
      return { x: (words - left * line - w / 2) * px, y: (h / 2 - head + up * line) * px, size: size * line * px };
    });
  };
  /** In a narrow window the phone and the toys have their places between the page's words, all of them in the window's px. */
  function placeNarrow(w, h, head, line) {
    px = 2 * dist * Math.tan((15 * Math.PI) / 180) / h;
    const words = +stage.get('wordsBottom', head + 0.42 * w), caption = +stage.get('captionTop', h * 0.74), first = head - 4 * line, phone = words + 0.06 * w;
    heroK = Math.min(w * 0.573, 460) * px; heroY = (h / 2 - words) * px - 1.25 * heroK;
    // The layers have the room between the page's bar and the words.
    const from = 84, to = caption - 14; stepK = Math.min((to - from) * px / 4, w * px / 1.95); peelK = Math.min((to - from) * px / PEEL.room, w * px / 1.95); stepY = (h / 2 - (from + to) / 2) * px;
    const right = +stage.get('keysRight', w * 0.67), free = w - right, places = [[w * 0.86, first + line * 2.1], [w * 0.845, first + line * 3.72], [w * 0.075, phone + 0.14 * w], [w * 0.945, phone + 0.02 * w], [right + Math.min(free / 2, 0.17 * w), +stage.get('keysMiddle', head + 0.3 * w)], [w * 0.6, first + line * 2.56], [w * 0.74, first + line * 0.3]];
    extras.forEach((x, i) => { const u = px * (dist - x.p[2]) / dist, [left, down] = places[i]; x.n = [(left - w / 2) * u, (h / 2 - down) * u]; x.u = u; x.small = i === 4 ? clamp((free - 16) / 90, 0, 1) : 1; });
  }
  nameTags(); stage.onResize(() => { stale = true; });
  stage.onSet((name, v) => { if (name === 'pull') pull = +v; else if (name === 'names') { nameTags(); stale = true; } else if (name === 'answer') { if (mode === 'anr') answer(v); } else if (name !== 'catch') stale = true; });
  stage.onDrag((dx, dy, phase) => { if (phase === 'move') { spin += dx * 0.008; spinV = dx * 0.008; } });
  // In a narrow window the phone comes up with the page, and only when the slider has left is all of it free. It has hardly turned
  // by then, and can be used until it lies down.
  const UPRIGHT = 0.525;
  const appAt = () => { const r = stage.pick([scr]); if (!r?.uv) return -1; const x = r.uv.x * 465, y = (1 - r.uv.y) * 1037 + (mode === 'anr' ? lift : 0); if (mode === 'anr') return x < 40 || x > 425 ? -1 : y > 556 && y < 640 ? 100 : y > 642 && y < 726 ? 101 : -1; if (mode !== 'home') return -1; return apps.findIndex((_, i) => { const c = cell(i); return x > c.x - 8 && x < c.x + c.s + 8 && y > c.y - 8 && y < c.y + c.s + 34; }); };
  const hover = () => { const n = stage.pointer.inside && p < (narrow ? UPRIGHT : 0.06) ? appAt() : -1; if (n !== hot) { hot = n; home.redraw(); stage.tell('cursor', n >= 0 ? 'pointer' : 'grab'); } };
  stage.onHover(hover);
  const set = (m) => { if (mode === m) return; mode = m; hot = -1; stage.tell('cursor', 'grab'); home.redraw(); };
  // Kept, or a scene that is built again would stand as the visitor last pulled it, with the dialog up again.
  const slideTo = (v) => { const from = pull; stage.keep('pull', v); stage.tween(0.5, (k) => { pull = lerp(from, v, k); stage.emit('pull', +pull.toFixed(2)); }); };
  async function restart() { set('boot'); slideTo(0); stage.keep('pull', 60); await stage.wait(1.7); set('home'); slideTo(60); stage.emit('say', 'Back. Nothing was lost.'); }
  const answer = (what) => { if (what === 'close') restart(); else { set('home'); slideTo(60); } };
  stage.onTap(() => { const n = p < (narrow ? UPRIGHT : 0.06) ? appAt() : -1; if (n >= 100) answer(n === 100 ? 'close' : 'wait'); else if (n >= 0) stage.emit('open', apps[n][0]); });
  // The dialog's buttons are only a picture on the phone's screen, so the page lays a key for the keyboard over each. It hears
  // where they are as it does of Pip.
  let keys = null, keysIn = 0;
  const corner = (x, y) => stage.project(scr.localToWorld(new V((x / 465 - 0.5) * K.PHONE.sw, (0.5 - (y - lift) / 1037) * K.PHONE.sh, 0)));
  function tellKeys(dt) {
    if (mode !== 'anr') { keysIn = 0.5; if (keys) { keys = null; stage.tell('dialog', ''); } return; }
    if ((keysIn -= dt) > 0) return; keysIn = 0.2;
    const now = [560, 646].map((y) => { const q = [corner(46, y), corner(419, y), corner(46, y + 76), corner(419, y + 76)], xs = q.map((c) => c.x), ys = q.map((c) => c.y), x = Math.min(...xs), top = Math.min(...ys); return [x, top, Math.max(...xs) - x, Math.max(...ys) - top].map(Math.round); });
    if (keys && Math.hypot(now[0][0] - keys[0][0], now[0][1] - keys[0][1]) < 4) return; keys = now; stage.tell('dialog', now.join(' '));
  }
  // Asleep after a quiet while; any movement wakes it.
  let still = 0; const wake = () => { still = 0; if (mode === 'sleep') set('home'); }; stage.onStir(wake);
  // Somebody lives between Domain and Protocol. He only shows when it's wide open.
  const pip = buddy({ r: 0.125 }), pipUp = spring(0, 160, 12); pip.position.set(0.12, 1.07, -0.02); pip.traverse((m) => { m.castShadow = false; }); layers[2].add(pip); stage.hide(pip);
  let ex = 0, ey = 0, drawAt = 0, nextBlink = 2.4;
  function mood(dt, t) {
    const v = pull, m = stage.pointer; const upright = p < (narrow ? UPRIGHT : 0.1); pipUp.to = v > 86 && upright ? 1 : 0; const u = pipUp.step(dt); pip.visible = u > 0.02; pip.scale.setScalar(Math.max(0.001, u));
    if (!upright) { if (mode === 'anr') set('home'); return; }
    if (mode === 'home' && v >= 97 && open > 0.93) set('anr'); else if (mode === 'anr' && v < 90) set('home');
    still += dt; if (still > 40 && mode === 'home' && !stage.reduced) set('sleep');
    if (Math.abs(spinV) > 0.13 && dizzy <= 0 && mode === 'home') { dizzy = 2.2; home.redraw(); } else if (dizzy > 0) { dizzy -= dt; if (dizzy <= 0) home.redraw(); }
    // While the light changes hands his eyes do as they are told: where to, how far open, how big.
    if (gaze) {
      still = 0; dizzy = 0; drawAt -= dt; ex = gaze.x; ey = gaze.y; if ((gaze.open < 0.12) !== (lid < 0.12) || (drawAt < 0 && Math.hypot(ex - eyeX, ey - eyeY) + Math.abs(gaze.open - lid) + Math.abs(gaze.big - big) > 0.03)) { eyeX = ex; eyeY = ey; lid = gaze.open; big = gaze.big; shut = false; drawAt = 0.03; home.redraw(); }
      return;
    }
    if (mode !== 'home') return; nextBlink -= dt; const blink = nextBlink < 0; if (nextBlink < -0.14) nextBlink = 2 + ((t * 5.1) % 3);
    ex = damp(ex, m.inside ? clamp((m.x - 0.35) * 1.4, -1, 1) : Math.sin(t * 0.5) * 0.7, 8, dt); ey = damp(ey, m.inside ? clamp((0.45 - m.y) * 1.2, -1, 1) : 0.1, 8, dt); drawAt -= dt; const open = 1 - 0.6 * glare;
    if (blink !== shut || (drawAt < 0 && Math.hypot(ex - eyeX, ey - eyeY) + Math.abs(open - lid) > 0.05)) { eyeX = ex; eyeY = ey; lid = open; shut = blink; drawAt = 0.04; home.redraw(); }
  }

  let p = 0, open = 0, focus = -1, pan = 0, fresh = true;
  // The loader built this phone, so the page opens it. It drops into its place shut (in a narrow window it comes up from under the window's foot, clear of the words), with the loader's closed eyes on its screen;
  // he wakes, it springs apart, and the toys fly out from between the layers. Once in a visit, and only from the top of the page.
  const cover = document.getElementById('pl-loader') ?? document.getElementById('loader'), show = !arrived && !stage.reduced && stage.top > -stage.vh * 0.2, FALL = 0.32, WAKE = 0.7, POP = 1, OUT = pull / 100;
  const pop = spring(0, 210, 12), hit = spring(0, 420, 15), swing = spring(0, 90, 11); let covered = show, since = 0, landed = false; arrived = true;
  if (show) { enter = 0; pull = 0; mode = 'doze'; shut = true; home.redraw(); swing.x = -0.85; stage.emit('pull', 0); }
  // One that was taken down while the phone was arriving leaves the page's slider where the phone was just then.
  else stage.emit('pull', pull);
  /** The loader hides the page until Pip has shut his eyes, 540 ms after he set off (it notes when). The fall starts a little before, so the phone is there at once. The plain screen, which stands in where that loader can't run, only fades. */
  const uncovered = (dt) => !cover?.isConnected || (cover.left ? performance.now() - cover.left > 370 : cover.classList.contains('done') && (since += dt) > 0.33);
  // It is over at once for whoever is further down already. A page that is reloaded goes back to its place only after it was laid out, so this may have been built as if they were at the top.
  const settle = () => { enter = 9; covered = false; pull = OUT * 100; mode = 'home'; shut = false; home.redraw(); hit.x = hit.v = swing.x = 0; stage.emit('pull', pull); };
  // Whoever takes the slider has it. (The page only tells of the slider when somebody moves it.)
  if (show) stage.onSet((name) => { if (name === 'pull' && enter < 9) { const mine = pull; settle(); pull = mine; stage.emit('pull', mine); } });
  function arrive(dt) {
    if (enter >= 9) return; if (p > 0.15) return settle(); if (covered) { if (!uncovered(dt)) return; covered = false; }
    const was = enter; enter += dt; const at = (s) => was < s && enter >= s;
    if (enter >= FALL && !landed) { landed = true; hit.v = narrow ? -9 : 17; if (!narrow) document.body.animate([{ transform: 'none' }, { transform: 'translateY(7px)', easing: 'ease-out' }, { transform: 'translateY(-2px)' }, { transform: 'none' }], { duration: 260 }); }
    if (at(WAKE)) { shut = false; home.redraw(); } if (at(POP - 0.1)) hit.v = 6; if (at(POP)) { mode = 'home'; home.redraw(); pop.to = OUT; hit.v = -9; }
    hit.step(dt); swing.step(dt); if (enter > POP) { open = pop.step(dt); pull = clamp(open * 100, 0, 100); stage.emit('pull', +pull.toFixed(1)); }
    if (enter >= 2.6) settle();
  }
  stage.onFrame((dt, t) => {
    if (stale) { stale = false; layout(stage.w, stage.h); }
    // Whoever has seen it in clay finds the phone as it stood there, see scripts/unpainted. The toys fly out when the paint is on it.
    const posed = fresh && stage.ready && !!stage.clay; if (stage.ready) fresh = false; if (posed) { if (enter < 9) settle(); open = 0.6; }
    const vh = stage.vh, y = -stage.top, end = stage.tall - vh; p = Math.max(0, stepAt(y, vh));
    const n = mids.length, into = smooth(narrow ? map(p, 0.35, 0.72) : map(p, 0.12, 0.85)), out = narrow ? 0 : smooth(map(y, end - vh * 0.3, end));
    // In a narrow window no layer comes out before the page has said what they are, with all their names beside them (see StepTrack in OpeningSteps.kt).
    focus = p < (narrow ? 0.86 : 0.55) || (!narrow && y > end - vh * 0.14) ? -1 : clamp(Math.round(p) - 1, 0, n - 1);
    stage.tags.classList.toggle('apart', narrow ? p > 0.5 && p < 0.85 : p > 0.42 && y < end - vh * 0.18); stage.tell('past', p > 0.3 ? '1' : '0'); tags.forEach((l, i) => l.el.classList.toggle('is-on', i === focus));
    if (new Date().getMinutes() !== minute) { minute = new Date().getMinutes(); home.redraw(); }
    arrive(dt); for (const f of movers) f(t, dt); mood(dt, t); tellKeys(dt);

    // How far apart: the visitor's slider at the top, fully open while reading the layers, closed again at the end. A narrow window has no room to
    // stay so far open, nor a side for the layer to come out to: there the ones before it are taken off instead, see PEEL.
    if (enter >= 9 || into > 0) open = damp(open, lerp(lerp(pull / 100, 1, into), 0, out), 9, dt);
    const gapHero = narrow ? 0.4 : 0.46, gap = lerp(gapHero, narrow ? 0.5 : 0.66, into) * open, air = 1.25, rest = 1; let z = 0;
    // In a narrow window they follow the finger all the way from one to the next, so that every bit of a swipe shows. In a wide one they change over halfway.
    const told = narrow ? smooth(map(p, 0.8, 1)) : into > 0.5 && focus >= 0 ? 1 : 0, about = clamp(p, 1, n) - 1;
    layers.forEach((_, i) => { share[i] = narrow ? Math.max(0, 1 - Math.abs(about - i)) * told : i === focus ? 1 : 0; });
    const near = (i) => { const d = i - about; return d < 0 ? lerp(PEEL.next, PEEL.gone + (i ? 0 : PEEL.screen), Math.min(1, -d)) : lerp(PEEL.next, PEEL.under, Math.min(1, d)); };
    const zs = layers.map((g, i) => { const h = g.userData.t; z -= h / 2; const at = z; z -= h / 2 + (narrow ? lerp(gap, near(i) * open, told) : gap * (told ? (share[i] || share[i + 1] ? air : rest) : 1)); return at; });
    const mid = lerp((zs[0] + zs[5]) / 2, zs[5] + PEEL.foot, narrow ? told : 0);
    layers.forEach((g, i) => {
      depth[i] = damp(posed ? zs[i] - mid * lerp(0.62, 1, into) : depth[i], zs[i] - mid * lerp(0.62, 1, into), narrow ? 9 + 9 * told : 9, dt); slide[i] = damp(slide[i], share[i], narrow ? 16 : 7, dt);
      g.position.set(-slide[i] * (narrow ? 0.16 : 0.34), -slide[i] * 0.2, depth[i]);
      const off = narrow ? smooth(clamp(about - i)) * told : 0; g.rotation.set(PEEL.tip[0] * off, PEEL.tip[1] * off, PEEL.tip[2] * off);
    });
    // At the top a whole turn looks like none, so none is remembered: the layers below lean by a part of this angle, and would come to rest showing their backs.
    if (into === 0) spin -= Math.round(spin / (Math.PI * 2)) * Math.PI * 2;
    if (!stage.pointer.down) { spin += spinV; spinV *= Math.exp(-4 * dt); spin = damp(spin, 0, 2.2, dt); }
    pan = damp(pan, focus < 0 ? 0 : (focus - 2) * 0.44, 5, dt);
    const m = stage.pointer, u = clamp(enter / FALL), fall = narrow ? -0.72 * (1 - u) ** 2 : 1 - u * u, bob = Math.sin(t * 0.9) * 0.05 * clamp((enter - POP) / 2) + fall * 5;
    const hx = narrow ? 0.12 : 0.1, hy = narrow ? -0.6 : -0.66, k = narrow ? heroK : 1.62 - low * 0.27;
    turn.rotation.set(lerp(hx - m.sy * 0.12, -0.98 - m.sy * 0.05, into), lerp(hy + m.sx * 0.24 + spin + swing.x, spin * 0.3, into), 0);
    rig.rotation.z = lerp(0.1 + swing.x * 0.16, 0.62 + m.sx * 0.1, into); const turned = Math.cos(turn.rotation.y) < 0.3; for (const b of backs) b.visible = turned;
    const wide = clamp((seen - 1.1) / 0.6), wideStep = clamp((view - 1.1) / 0.6), far = dist * lerp(back, 1, into);
    // In a narrow window the phone goes up with the page, never faster, so it doesn't run into the words over it, and gently stops where the layers will be.
    // Pulled wide open, its screen comes out to the left, and would be cut off there: it makes a little room.
    const rises = narrow ? stepY - Math.log1p(Math.exp((stepY - heroY - y * px) / px / 36)) * 36 * px + bob * (1 - into) : lerp(-0.16 - low * 0.22 + bob, -0.05 + pan, into);
    turn.position.set(aside + lerp(narrow ? 0.16 + clamp((open - 0.6) / 0.4) * 0.14 : lerp(1.0, 2.02, wide), narrow ? -0.08 : lerp(0.7, 1.05, wideStep), into), rises, 0);
    const big = lerp(k, narrow ? lerp(stepK, peelK, told) : 1.22, into), q = clamp(hit.x, -0.35, 0.45) * (1 - into); turn.scale.set(big * (1 + q * 0.32), big * (1 - q * 0.5), big * (1 + q * 0.32)); turn.visible = !covered;
    waves.forEach((w, i) => { const u = (t * 0.5 + i / 3) % 1; w.scale.setScalar(0.09 + u * 0.23); w.material.opacity = (1 - u) * 0.9 * smooth(map(open, 0.12, 0.5)); w.visible = open > 0.12 && into > 0.2; });
    for (const x of extras) {
      if (enter > POP + 0.03 + x.i * 0.035) x.s.to = 1; const e = x.s.step(dt), f = 1 + (x.p[2] + 2) * 0.18;
      const hang = hung[x.i], size = hang ? hang.size : narrow ? 0.5 * x.small : x.i === 2 ? lerp(0.62, 1, wide) : 1;
      x.g.visible = e > 0.01 && into < 0.98; x.g.scale.setScalar(Math.max(0.001, e * size * (1 - into * 0.4)));
      let [x0, y0] = hang ? [hang.x, hang.y] : narrow ? x.n : [aside + x.p[0], (x.p[1] - (x.i ? 0 : low * 0.5)) * back];
      if (x.i === 2 && !narrow) { x0 += 0.14 * (1 - wide); y0 -= (back - 1) * 0.55; }
      // In a narrow window they go up with the page, the bell and the lock out to the sides before the phone turns. Those between the words stay there.
      const loose = !narrow || x.i === 2 || x.i === 3 || x.i === 6;
      if (narrow) { y0 += y * x.u * (loose ? 1 + x.i * 0.05 : 1); if (x.i === 2 || x.i === 3) x0 += (x.i === 2 ? -1 : 1) * smooth(map(p, 0.12, 0.4)) * 0.8; }
      if (e < 1 && enter < 9) { x0 = lerp(turn.position.x, x0, e); y0 = lerp(turn.position.y, y0, e) + Math.sin(clamp(e) * Math.PI) * 0.35; }
      x.g.position.set(x0 - m.sx * 0.12 * f, y0 + Math.sin(t * 0.8 + x.i * 1.9) * (loose ? 0.08 : 0.04) - m.sy * 0.1 * f + (narrow ? 0 : into * (6 + x.i)), x.p[2]);
      x.g.rotation.set(x.r[0] + Math.sin(t * 0.6 + x.i) * 0.12, x.r[1] + Math.sin(t * 0.45 + x.i * 2) * 0.22, x.r[2]);
    }
    // The bell's tongue hangs down whichever way the bell leans, a little less than all the way so it stays clear of the wall.
    tongue.quaternion.setFromUnitVectors(DOWN, hang.set(0, -1, 0).applyQuaternion(bellQ.copy(extras[2].g.quaternion).invert())).slerp(STILL, 0.35); tongue.rotateZ(Math.sin(t * 2.1) * 0.07);
    camera.position.set(0, 0, far); camera.lookAt(0, 0, 0);
  });

  /* ---- The light, and the cord it hangs on ---- */
  const parts = {
    rig, layers, toys: extras.map((x) => x.g), screen: scr, lodger: pip, narrow: () => narrow, low: () => low,
    /** The phone has arrived, and the page is at its top. */
    settled: () => enter >= 9 && p < 0.3,
    /** Which of its screens the phone shows: 'day', 'night' or 'both'. Returns the night's. */
    light(which) { if (which !== 'day') dusk ??= canvasTex(465, 1037, look(NIGHT)); if (which !== light) { light = which; home.redraw(); } return dusk; },
    /** Where the eyes on the screen look, and how far they are open; null leaves them to themselves. */
    gaze(to) { gaze = to; if (!to && (lid !== 1 || big !== 1)) { lid = big = 1; home.redraw(); } },
    /** A light shines in his face, from 0 to 1: he blinks, and squints as long as it does. */
    dazzle(to) { if (to > 0.5 && glare <= 0.5 && nextBlink > 0) nextBlink = 0; glare = to; },
    eyes: () => [-1, 1].map((s) => ({ x: 384 + 92 * (s * 0.32 + eyeX * 0.2), y: 204 + 92 * (eyeY * 0.16 + 0.06) })),
  };
  // By night the scene isn't there before its light is. By day that is fetched when the phone stands, or somebody puts out the light before, and nobody waits for it. If it can't be had, the studio's own lamps do.
  const fetchLight = () => import('../lights/lights.js').then(({ hangLights }) => hangLights(stage, parts)).catch((e) => { console.info('3D: the light has no cord.', e); stage.own = false; if (stage.night) K.dim(scene, true); });
  if (stage.night) await fetchLight(); else { let calm = 0; stage.onFrame((dt) => { if (calm < 0) return; calm = enter >= 9 ? calm + dt : 0; if (calm > 0.1 || stage.night) { calm = -1; fetchLight(); } }); }
}

/**
 * The soft things of the opening: the signs beside the headline, the pill, the balls, the padlock and the tiles. They are moulded
 * here, from a few numbers each, so that nothing more has to be downloaded before the first picture.
 */
function moulds(stage, { THREE, C, mat, mesh, box, tube, icon, bake }) {
  const range = (a, b, n) => [...Array(n + 1)].map((_, i) => a + ((b - a) * i) / n), EDGES = range(0, 11, 11).map((e) => { const s = (e / 4) | 0, o = [0, 0, 0, 0, 0, 0]; o[(s + 1) % 3] = e & 1; o[(s + 2) % 3] = (e >> 1) & 1; o[s + 3] = 1; return o; });
  /**
   * Something flat, blown up: seen from the front it is everything for which f(x, y) is below 0, h thick to the front and to the back, its edges
   * rolled over a width of r. A net of squares between the lines X, Y and Z, whose corners are then pulled onto that skin. What looks straight
   * back is left out: nobody sees it. `finer` is how often a side along which the skin turns a lot is cut in two, so that small round tips show no straight pieces.
   */
  async function blown(f, r, h, X, Y, Z, material, finer = 0) {
    const nx = X.length, ny = Y.length, D = [], id = [], P = [], N = [], I = [], at = (i, j, k) => i + nx * (j + ny * k), E = 0.001, F = 2.8;
    /** Pulls a point onto the skin and tells which corner it is. */
    const pulled = (x, y, z) => {
      let a, b, c, l;
      for (let step = 0; step < 4; step++) {
        const u = f(x, y), t = Math.max(0, u / r + 1), q = Math.abs(z / h), s = t ** F + q ** F, m = s ** (1 / F - 1), e = (m * t ** (F - 1)) / r / E; a = (f(x + E, y) - u) * e; b = (f(x, y + E) - u) * e; c = (m * q ** (F - 1) * Math.sign(z)) / h; l = Math.hypot(a, b, c);
        if (step < 3) { const d = (s ** (1 / F) - 1) / l / l; x -= a * d; y -= b * d; z -= c * d; }
      }
      N.push(a / l, b / l, c / l); return P.push(x, y, z) / 3 - 1;
    };
    const flat = []; for (const y of Y) { await stage.rest(); for (const x of X) flat.push(Math.max(0, f(x, y) / r + 1) ** F); } for (const z of Z) for (const u of flat) D.push(u + Math.abs(z / h) ** F - 1);
    for (let k = 0; k < Z.length - 1; k++) for (let j = 0; j < ny - 1; j++) for (let i = 0; i < nx - 1; i++) { // One corner in every cell the skin runs through.
      let n = 0, x = 0, y = 0, z = 0;
      for (const [a, b, c, u, v, w] of EDGES) { const p = D[at(i + a, j + b, k + c)], q = D[at(i + a + u, j + b + v, k + c + w)]; if (p < 0 === q < 0) continue; const t = p / (p - q), on = (L, g, d) => L[g] + (L[g + d] - L[g]) * t; x += on(X, i + a, u); y += on(Y, j + b, v); z += on(Z, k + c, w); n++; }
      if (!n) continue; if (P.length % 60 === 0) await stage.rest(); id[at(i, j, k)] = pulled(x / n, y / n, z / n);
    }
    await stage.rest(); const like = (a, b) => N[a * 3] * N[b * 3] + N[a * 3 + 1] * N[b * 3 + 1] + N[a * 3 + 2] * N[b * 3 + 2], quad = (a, b, c, d, flip) => { if (like(b, d) > like(a, c)) [a, b, c, d] = [b, c, d, a]; if (Math.max(N[a * 3 + 2], N[b * 3 + 2], N[c * 3 + 2]) < -0.8) return; if (flip) I.push(a, c, b, a, d, c); else I.push(a, b, c, a, c, d); };
    for (let k = 1; k < Z.length - 1; k++) for (let j = 1; j < ny - 1; j++) for (let i = 1; i < nx - 1; i++) {
      const o = D[at(i, j, k)] < 0, v = (a, b, c) => id[at(i - a, j - b, k - c)];
      if (o !== D[at(i + 1, j, k)] < 0) quad(v(0, 1, 1), v(0, 0, 1), v(0, 0, 0), v(0, 1, 0), !o); if (o !== D[at(i, j + 1, k)] < 0) quad(v(1, 0, 1), v(1, 0, 0), v(0, 0, 0), v(0, 0, 1), !o); if (o !== D[at(i, j, k + 1)] < 0) quad(v(1, 1, 0), v(0, 1, 0), v(0, 0, 0), v(1, 0, 0), !o);
    }
    while (finer--) {
      const old = I.splice(0), mids = new Map(), mid = (a, b) => { const key = Math.min(a, b) * 65536 + Math.max(a, b); if (!mids.has(key)) mids.set(key, like(a, b) > 0.975 ? -1 : pulled(...[0, 1, 2].map((c) => (P[a * 3 + c] + P[b * 3 + c]) / 2))); return mids.get(key); };
      for (let t = 0; t < old.length; t += 3) {
        if (t % 180 === 0) await stage.rest(); let [a, b, c] = old.slice(t, t + 3), p = mid(a, b), q = mid(b, c), r = mid(c, a); for (let n = 0; n < 2 && p < 0; n++) [a, b, c, p, q, r] = [b, c, a, q, r, p];
        if (p < 0) I.push(a, b, c); else [b, q, c, r, a].filter((o) => o >= 0).forEach((o, i, all) => { if (i) I.push(p, all[i - 1], o); });
      }
    }
    const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(P, 3)); g.setAttribute('normal', new THREE.Float32BufferAttribute(N, 3)); g.setIndex(I); return mesh(g, material);
  }
  /** The upper half of a bolt: straight sides that turn into each other. The lower half is the same one turned round. */
  const SIDES = [[-0.8, 0.6, 0.262], [0, -1, 0.152], [0.992, -0.124, 0.097], [0.3, 0.954, 0.532], [-0.894, -0.447, 0.373]], half = (x, y) => { let s = 0; for (const [a, b, c] of SIDES) s += Math.exp(40 * (a * x + b * y - c)); return 1 / s; };
  const deep = (list) => [...list.map((z) => -z).reverse(), ...list], soft = (color, o) => mat.matte(color, { roughness: 0.6, ...o }), { PI, cos, sin, sqrt } = Math;
  /** Loops of points, each some way in from an outline and at its own height: rows is [[in, z], …], from the outside to the middle. `lid` closes the last one. */
  function loops(outline, rows, material, lid = true) {
    const P = [], I = [], g = new THREE.BufferGeometry(); let n = 0;
    rows.forEach(([a, z], k) => { const l = outline(a); n = l.length; l.forEach(([x, y], i) => { P.push(x, y, z); if (k) { const p = k * n + i, q = k * n + ((i + 1) % n); I.push(p - n, q - n, q, p - n, q, p); } }); });
    if (lid) { const l = outline(rows.at(-1)[0]), c = rows.length * n; P.push(l.reduce((s, p) => s + p[0], 0) / n, l.reduce((s, p) => s + p[1], 0) / n, rows.at(-1)[1]); for (let i = 0; i < n; i++) I.push(c - n + i, c - n + ((i + 1) % n), c); }
    g.setAttribute('position', new THREE.Float32BufferAttribute(P, 3)); g.setIndex(I); g.computeVertexNormals(); return mesh(g, material);
  }
  /** Outlines for it: a plate w by h with round corners, or a disc, around 0, y. */
  const plateOf = (w, h, r, y = 0, m = 7) => (a) => range(0, 4 * m - 1, 4 * m - 1).map((i) => { const c = (i / m) | 0, t = (c + (i % m) / (m - 1)) * PI / 2, q = Math.max(r - a, r * 0.3); return [(c === 1 || c === 2 ? -1 : 1) * (w / 2 - a - q) + cos(t) * q, y + (c > 1 ? -1 : 1) * (h / 2 - a - q) + sin(t) * q]; });
  const discOf = (r, y = 0, n = 32) => (a) => range(0, n - 1, n - 1).map((i) => [cos(i / n * 2 * PI) * (r - a), y + sin(i / n * 2 * PI) * (r - a)]);
  const turned = (p, material, seg = 34) => mesh(new THREE.LatheGeometry(p.map(([x, y]) => new THREE.Vector2(x, y)), seg), material);
  return {
    soft, bolt() { return blown((x, y) => Math.log(half(x, y) + half(-x, -y)) / -40, 0.12, 0.165, range(-0.48, 0.48, 32), range(-0.6, 0.6, 40), deep([0.05, 0.09, 0.12, 0.14, 0.155, 0.168, 0.182]), soft(C.butter, { emissive: '#ff7a00', emissiveIntensity: 0.09 }), 2); },
    rune() {
      const w = 0.05, a = 0.208, b = 0.158, h = 0.31, q = Math.hypot(a, b), u = a / q, v = b / q, most = (k, ...l) => Math.log(l.reduce((t, x) => t + Math.exp(k * x), 0)) / k;
      const flag = (x, y) => { const up = u * (y - h) + v * x, low = v * x - u * y; return most(60, up - w, low - w, -x - w, y - h - w, -most(150, up + w, low + w, w - x)); }, arm = (x, y) => most(60, Math.abs(u * y - v * x) - w, -u * x - v * y - q - 0.03, u * x + v * y);
      return blown((x, y) => -most(62, -flag(x, y), -flag(x, -y), -arm(x, y), -arm(x, -y)), 0.036, 0.1, range(-0.31, 0.31, 40), range(-0.4, 0.4, 52), deep([0.045, 0.08, 0.1, 0.112]), soft(C.cobalt));
    },
    /** Two halves pushed together: the upper one is a hair wider, and its lip lies over the lower one. */
    pill() {
      const L = 0.42, S = 0.03, half = (R, from, to) => range(0, 1, 11).map((u) => { const y = from + (to - from) * (1 - (1 - u) ** 2); return [R * sqrt(Math.max(0, 1 - Math.abs(y / L) ** 5)), y]; }), g = new THREE.Group();
      g.add(turned([[0.158, S - 0.002], [0.167, S - 0.005], [0.1725, S - 0.002], [0.1745, S + 0.006], ...half(0.1745, S + 0.02, L)], soft(C.pink, { emissive: '#ff2f6d', emissiveIntensity: 0.08 })), turned([...half(0.1665, S - 0.018, -L).reverse(), [0.165, S - 0.012], [0.161, S - 0.008], [0.161, S + 0.004]], soft('#FFD3E0', { emissive: '#ff2f6d', emissiveIntensity: 0.08 }))); return g;
    },
    ball: (r, color) => mesh(new THREE.SphereGeometry(r, 36, 24), soft(color)),
    /** The padlock, with a keyhole that goes in. */
    lock() {
      const g = new THREE.Group(), white = soft(C.white), a = range(0, 1, 20).map((t) => [cos(t * PI) * 0.17, 0.3 + sin(t * PI) * 0.19, 0]), body = box(0.58, 0.48, 0.26, 0.09, white, { at: [0, -0.1, 0] });
      // The body's flat front is one square of the box. It makes way for one with a hole in it.
      const p = body.geometry.attributes.position, face = p.count / 6, mid = face * 4 + (face / 6 - 1) / 2 * 6; for (let i = 0; i < 6; i++) p.setXYZ(mid + i, 0, 0, 0);
      const hole = (o) => { const R = 0.066 - o, w = 0.029 - o, t = Math.asin(w / R); return [...range(t - PI / 2, PI * 1.5 - t, 23).map((q) => [cos(q) * R, sin(q) * R - 0.055]), ...range(PI, 2 * PI, 7).map((q) => [cos(q) * w, sin(q) * w - 0.172])]; };
      const dark = loops(hole, [[0, 0.1], [0, 0.03]], mat.matte(C.ink)); dark.castShadow = dark.receiveShadow = false;
      const front = new THREE.Shape([[-0.2, -0.25], [0.2, -0.25], [0.2, 0.05], [-0.2, 0.05]].map(([x, y]) => new THREE.Vector2(x, y))); front.holes.push(new THREE.Path(hole(-0.009).map(([x, y]) => new THREE.Vector2(x, y))));
      g.add(tube([[0.17, 0.1, 0], ...a, [-0.17, 0.1, 0]], 0.05, mat.metal(), { seg: 50 }), body, mesh(new THREE.ShapeGeometry(front), white, { at: [0, 0, 0.13] }), loops(hole, [[-0.009, 0.13], [-0.004, 0.1285], [-0.001, 0.125], [0, 0.119], [0, 0.1]], white, false), dark);
      return bake(g);
    },
    /** One of the Domain tray's keys: a crowned cap, a badge with a rim, the sign on it, and a pressed line for the label. The sign has straight edges: crisp on a soft key. */
    tile(bad) {
      const g = new THREE.Group(), white = soft(C.white);
      const ok = 'M4 12.500 9.500 18 20 7 17.500 4.500 9.500 12.800 6.500 9.900z', no = 'M6.500 4 12 9.500 17.500 4 20 6.500 14.500 12 20 17.500 17.500 20 12 14.500 6.500 20 4 17.500 9.500 12 4 6.500z';
      const sign = icon(bad ? no : ok, { size: 0.14, depth: 0.006, bevel: 0.002, material: white }); sign.position.set(0, 0.02, 0.085);
      g.add(loops(plateOf(0.35, 0.4, 0.06, 0, 9), [[0, 0], [0, 0.044], [0.003, 0.057], [0.011, 0.067], [0.024, 0.0725], [0.055, 0.076], [0.11, 0.078]], white), loops(discOf(0.13, 0.02), [[0, 0.07], [0, 0.081], [0.0035, 0.0872], [0.0095, 0.0895], [0.0155, 0.0872], [0.02, 0.0835], [0.026, 0.0828], [0.07, 0.084]], soft(bad ? C.persimmon : '#2FA36B')), sign);
      g.add(loops(plateOf(0.156, 0.044, 0.022, -0.152, 5), [[0, 0.0735], [0.0045, 0.0768], [0.0075, 0.0772], [0.01, 0.0766], [0.0105, 0.0755]], white, false), loops(plateOf(0.137, 0.025, 0.0125, -0.152, 5), [[0, 0.0762]], mat.matte('#A2A19C'))); return bake(g);
    },
  };
}
