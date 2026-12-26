// Writing: a toy typewriter that types the title of the chosen article, or the visitor's own words; the rubber stamp that printed
// MERGED on the card about Kiwix; and a rubber duck to explain a problem to. Each has its own window, and is built, drawn and taken
// down by itself.
//
// All three tell
//   cursor    "default" | "pointer" | "crosshair"
// Places are "x,y,w,h", or some of them with spaces between, in px from the window's top left corner.
//
// "notes", the typewriter. The page sets
//   articles  "title|date|colour of the paper" for each, on lines of their own. As it is built, not later
//   sheet     0, 1, 2…: the article to have on the paper, or "own": a blank sheet for the visitor
//   text      what the visitor has written on theirs. The scene catches up with it letter by letter
//   print     1 each time "Print another" is pressed, for the toy's own key to go down
//   tear      what stood on the visitor's sheet, each time it is torn out
//   frame     "left,below,head": how far the window reaches past the picture to the left and below, and how much room there is
//             over a finished sheet, in px
//   desk      "" for a desk nobody has touched. The scene sets it itself, so that the pile and the balls outlive it
// and hears
//   next      1    the machine or its key was tapped: the next article, please
//   write     1    the machine was tapped with the visitor's own sheet in it: they want to write
//   letter    "a"  a cap of the toy was tapped then
//   typed     "a"  a key was pressed then, while no field had the keyboard
//   tear      1    the toy's own key was tapped then
//   rim       1    a ball missed the bin
//   hidden    "top,foot"  how many px of the browser window a phone's own keyboard hides, in all "0,0" without one
//   pip       see engine.js
//
// "notes/stamp". The page sets
//   card      the card, the ink of MERGED before it is turned, and the words that are on the card
//   corner    how round the card's corners are, in px
//   narrow    0 | 1: the words stand over the mark, not beside it
//   over      by how many px the picture starts above the window
//   aside     how much room there is at its left for marks beside where the visitor can tap, in px
//   thump     1 each time "Stamp it again" is pressed
//   dab       1 each time the stamp shall pick the spot for one of the visitor's own
//   stamped, marks  "" for a card nobody has seen yet. The scene sets them itself
// and hears
//   busy      "0" | "1"  whether the big stamp is on its way
//
// "notes/duck". The page sets
//   ask       0 | 1 | 2: the question it is asking
//   poke      1 each time its key is pressed
//   look      0..2 while the visitor reads that question, 3 for its key, -1 when they are done
//   words     where there is something to read
//   over      by how many px the picture starts above the window
// and hears
//   squeak    1  it was tapped, so it wants to be asked about the next one
import { mergeGeometries } from '../three/BufferGeometryUtils.js';
import { duckParts, EYE, EYE_SIZE, JAW } from './duck.js';
import { crushed, balled, geometry, paper, settle, draft } from './paper.js';

/* ================= the typewriter ================= */
export default async function (stage, K) {
  const { THREE, C, mat, box, slab, plate, puck, ball, cyl, tube, mesh, decal, blob, studio, canvasTex, FONT, spring, ease, clamp, lerp, map, damp, smooth, reduced } = K;
  const { scene, camera } = stage;
  const V = (x, y, z) => new THREE.Vector3(x, y, z);

  /* ---------- the articles, and what the desk looked like ---------- */
  const posts = String(stage.get('articles', '')).split('\n').filter(Boolean).map((l) => { const [title, date, paper] = l.split('|'); return { title, date, paper: C[paper] ?? C.butter }; });
  /** How the desk was left, when the scene is built again after having been taken down. */
  const was = JSON.parse(stage.get('desk', '') || 'null');

  /* ---------- light ---------- */
  studio(stage, { area: 13, floor: 0, shade: '#39405a', opacity: 0.26, key: 3.1, env: 0.66, blur: 11, from: [-5, 8, 6] });
  const rig = new THREE.Group(); scene.add(rig); rig.rotation.y = -0.36;
  const mach = new THREE.Group(); rig.add(mach);

  /** Welds everything still in `group` into one mesh per material (except `keep`), to save draw calls. */
  const weld = (group, keep = []) => {
    group.updateMatrixWorld(true); const inv = group.matrixWorld.clone().invert(), by = new Map(), gone = [];
    group.traverse((o) => {
      if (!o.isMesh || o.isInstancedMesh || o.userData.tex) return; for (let q = o; q && q !== group; q = q.parent) if (keep.includes(q)) return;
      let g = o.geometry.clone(); if (g.index) g = g.toNonIndexed(); for (const k of Object.keys(g.attributes)) if (k !== 'position' && k !== 'normal') g.deleteAttribute(k);
      g.applyMatrix4(o.matrixWorld.clone().premultiply(inv)); const key = o.material.uuid + o.castShadow; if (!by.has(key)) by.set(key, { m: o.material, cast: o.castShadow, list: [] }); by.get(key).list.push(g); gone.push(o);
    });
    gone.forEach((o) => { o.removeFromParent(); o.geometry.dispose(); });
    for (const { m, cast, list } of by.values()) group.add(mesh(mergeGeometries(list), m, { cast }));
  };

  /* ---------- the machine ---------- */
  const COB = mat.plastic(C.cobalt), WHT = mat.plastic(C.white), INK = mat.plastic(C.ink, { roughness: 0.5 }), PER = mat.plastic(C.persimmon), STEEL = mat.metal('#DDE1E6');
  const DEEP = mat.plastic('#1631B8', { roughness: 0.55 });
  /** Extrudes a side profile (drawn as z, y) across x. */
  const across = (shape, w, bevel, m, o) => {
    const g = new THREE.ExtrudeGeometry(shape, { depth: w - bevel * 2, bevelEnabled: true, bevelThickness: bevel, bevelSize: bevel, bevelOffset: -bevel, bevelSegments: 6, curveSegments: 14 });
    g.translate(0, 0, -(w - bevel * 2) / 2); g.rotateY(-Math.PI / 2); return mesh(g, m, o);
  };
  const W = 5.9, SL = 0.3;                                        // body width, slope of the keyboard
  const prof = new THREE.Shape();
  prof.moveTo(-1.95, 0.24); prof.lineTo(2.55, 0.24); prof.quadraticCurveTo(2.8, 0.24, 2.8, 0.48); prof.lineTo(2.8, 0.7); prof.quadraticCurveTo(2.8, 0.92, 2.56, 0.98);
  prof.lineTo(0.72, 1.55); prof.quadraticCurveTo(0.55, 1.61, 0.34, 1.61); prof.lineTo(-1.35, 1.61); prof.quadraticCurveTo(-1.5, 1.61, -1.54, 1.78); prof.quadraticCurveTo(-1.58, 1.98, -1.78, 1.98);
  prof.lineTo(-1.95, 1.98); prof.quadraticCurveTo(-2.25, 1.98, -2.25, 1.66); prof.lineTo(-2.25, 0.54); prof.quadraticCurveTo(-2.25, 0.24, -1.95, 0.24);
  mach.add(across(prof, W, 0.13, COB));
  mach.add(slab(W - 0.3, 4.75, 0.16, 0.3, INK, { at: [0, 0.2, 0.27], bevel: 0.03 }));
  for (const x of [-2.5, 2.5]) for (const z of [-1.7, 2.3]) mach.add(puck(0.24, 0.16, 0.04, mat.rubber(), { at: [x, 0.08, z], seg: 28 }));
  // name plate on the front lip
  const plateFront = plate(1.72, 0.3, 0.05, 0.1, WHT, { at: [-1.86, 0.62, 2.82], bevel: 0.015 }); mach.add(plateFront);
  const name = decal('Soumen Pal', { width: 1.42 }); name.position.set(-1.86, 0.62, 2.85); mach.add(name);

  // right cheek: a sunk service panel, vents, screws
  const cheek = (x, s) => {
    const g = new THREE.Group(); g.position.set(x, 0, 0); g.rotation.y = s * Math.PI / 2; mach.add(g);
    const vents = new THREE.InstancedMesh(new THREE.CapsuleGeometry(0.045, 0.5, 4, 10), mat.rubber('#0E1C78'), 7), m = new THREE.Matrix4();
    for (let i = 0; i < 7; i++) vents.setMatrixAt(i, m.makeTranslation(0.65 + i * 0.17, 1.02, 0)); g.add(vents);
    for (const [px, py] of [[-1.9, 0.5], [1.9, 0.52], [1.9, 1.5]]) { g.add(cyl(0.075, 0.075, 0.04, STEEL, { at: [px, py, 0.005], rot: [Math.PI / 2, 0, 0], seg: 20 })); g.add(box(0.1, 0.02, 0.02, 0.005, mat.rubber(), { at: [px, py, 0.022], rot: [0, 0, 0.7] })); }
    const dial = puck(0.27, 0.16, 0.05, WHT, { at: [-1.15, 0.72, 0.05], rot: [Math.PI / 2, 0, 0], seg: 36 }); g.add(dial, box(0.05, 0.22, 0.04, 0.02, PER, { at: [-1.15, 0.8, 0.14], rot: [0, 0, 0] }));
  };
  cheek(W / 2, 1);

  // the deck in front of the roller: white cover, dark well, rails, ribbon spools
  mach.add(slab(5.5, 1.04, 0.16, 0.24, WHT, { at: [0, 1.66, 0.1], bevel: 0.04 }));
  mach.add(slab(3.92, 0.6, 0.03, 0.18, INK, { at: [0, 1.745, 0.0], bevel: 0.01 }));
  for (const z of [-0.12, 0.14]) mach.add(cyl(0.028, 0.028, 3.8, STEEL, { at: [0, 1.8, z], rot: [0, 0, Math.PI / 2], seg: 12 }));
  await stage.rest();
  const spools = [-1, 1].map((s) => {
    const g = new THREE.Group(); g.position.set(s * 2.32, 1.74, 0.08); mach.add(g);
    g.add(puck(0.36, 0.1, 0.03, INK, { at: [0, 0.05, 0], seg: 40 }), puck(0.36, 0.06, 0.02, PER, { at: [0, 0.15, 0], seg: 40 }), puck(0.1, 0.1, 0.03, WHT, { at: [0, 0.2, 0], seg: 24 }));
    for (let i = 0; i < 3; i++) { const a = (i / 3) * 6.283; g.add(cyl(0.055, 0.055, 0.02, INK, { at: [Math.cos(a) * 0.21, 0.176, Math.sin(a) * 0.21], seg: 16, })); }
    return g;
  });
  const lamp = puck(0.075, 0.08, 0.03, mat.glow(C.butter), { at: [1.72, 1.77, 0.47], seg: 20 }); mach.add(lamp);

  // roller, its end blocks and the two feed knobs
  const RZ = -0.98, RY = 1.98, R = 0.45;
  const roller = new THREE.Group(); roller.position.set(0, RY, RZ); mach.add(roller);
  roller.add(cyl(R, R, 4.86, mat.rubber('#26272C'), { rot: [0, 0, Math.PI / 2], seg: 56 }), cyl(0.09, 0.09, 6.5, STEEL, { rot: [0, 0, Math.PI / 2], seg: 20 }));
  for (const x of [-2.3, 2.3]) roller.add(cyl(R + 0.035, R + 0.035, 0.12, STEEL, { at: [x, 0, 0], rot: [0, 0, Math.PI / 2], seg: 48 }));
  const cog = new THREE.Shape(); { const n = 18, a0 = Math.PI / n; for (let i = 0; i < n; i++) { const a = i * a0 * 2, r1 = 0.5, r2 = 0.43; const p = (q, r) => [Math.cos(q) * r, Math.sin(q) * r]; if (!i) cog.moveTo(...p(a - a0 * 0.55, r1)); cog.quadraticCurveTo(...p(a, r1 + 0.035), ...p(a + a0 * 0.55, r1)); cog.quadraticCurveTo(...p(a + a0, r2), ...p(a + a0 * 1.45, r1)); } }
  const knobGeo = new THREE.ExtrudeGeometry(cog, { depth: 0.26, bevelEnabled: true, bevelThickness: 0.05, bevelSize: 0.04, bevelSegments: 4, curveSegments: 5 }); knobGeo.rotateY(Math.PI / 2);
  for (const s of [-1, 1]) {
    roller.add(mesh(knobGeo, PER, { at: [s > 0 ? 3.08 : -3.34, 0, 0] }), puck(0.27, 0.08, 0.03, WHT, { at: [s * 3.41, 0, 0], rot: [0, 0, Math.PI / 2], seg: 32 }), box(0.03, 0.2, 0.05, 0.012, INK, { at: [s * 3.455, 0.1, 0] }));
    mach.add(box(0.36, 1.0, 1.12, 0.15, WHT, { at: [s * 2.64, 1.98, RZ] }), cyl(0.17, 0.17, 0.12, STEEL, { at: [s * 2.86, RY, RZ], rot: [0, 0, Math.PI / 2], seg: 28 }));
  }
  // return lever
  const lever = new THREE.Group(); lever.position.set(-2.64, 2.46, RZ + 0.25); mach.add(lever);
  lever.add(puck(0.13, 0.1, 0.03, STEEL, { seg: 24 }), tube([[0, 0.05, 0], [-0.28, 0.2, 0.18], [-0.52, 0.24, 0.62]], 0.042, STEEL, { seg: 24 }), ball(0.13, PER, { at: [-0.54, 0.25, 0.7] }));
  // paper rest: two rods behind the sheet
  for (const x of [-0.95, 0.95]) mach.add(tube([[x, 1.9, -1.85], [x, 2.8, -1.95], [x * 1.12, 3.5, -2.2]], 0.035, STEEL, { seg: 20 }), ball(0.09, PER, { at: [x * 1.12, 3.52, -2.21] }));
  // bail: a rod with two little rollers that holds the paper down
  const bail = new THREE.Group(); mach.add(bail);
  bail.add(cyl(0.026, 0.026, 5.0, STEEL, { rot: [0, 0, Math.PI / 2], seg: 12 }));
  const nips = [-1.94, 1.94].map((x) => { const n = cyl(0.085, 0.085, 0.3, mat.plastic(C.butter), { at: [x, 0, 0], rot: [0, 0, Math.PI / 2], seg: 24 }); bail.add(n); return n; });

  await stage.rest();
  // the typing head: a ball on a carriage
  const head = new THREE.Group(); mach.add(head);
  head.add(box(0.72, 0.24, 0.5, 0.07, WHT, { at: [0, 1.86, 0.01] }), box(0.3, 0.2, 0.3, 0.05, INK, { at: [0, 2.0, -0.08], rot: [-0.35, 0, 0] }), box(0.16, 0.06, 0.2, 0.025, PER, { at: [0, 1.99, 0.16] }));
  const type = new THREE.Group(); type.position.set(0, 2.0, RZ + R + 0.23); head.add(type);
  type.add(ball(0.19, PER), mesh(new THREE.TorusGeometry(0.187, 0.02, 10, 40), STEEL, { rot: [Math.PI / 2, 0, 0] }), puck(0.09, 0.08, 0.025, INK, { at: [0, 0.19, 0], seg: 24 }));
  const rib = [-1, 1].map((s) => { const b = box(1, 0.11, 0.012, 0.004, mat.rubber('#17181C'), { at: [0, 1.84, -0.29] }); b.userData.s = s; mach.add(b); return b; });

  await stage.rest();
  /* ---------- keyboard: every cap and letter is an instance, so each key can really move ---------- */
  const kb = new THREE.Group(); kb.position.set(0, 1.265, 1.64); kb.rotation.x = SL; mach.add(kb);
  kb.add(slab(5.42, 2.02, 0.08, 0.26, DEEP, { at: [0, 0.03, 0], bevel: 0.03 }));
  const rows = ['QWERTYUIOP', 'ASDFGHJKL(', 'ZXCVBNM,/)'], keys = [], at = {};
  rows.forEach((r, j) => [...r].forEach((ch, i) => { at[ch] = keys.length; keys.push({ ch, x: (i - 4.5) * 0.503 + (j - 1) * 0.1, z: -0.7 + j * 0.468, p: 0, t: 0 }); }));
  const kp = [[0, 0.02], [0.11, 0.02], [0.115, 0.1], [0.18, 0.115], [0.215, 0.15], [0.222, 0.22], [0.217, 0.275], [0.2, 0.295], [0.178, 0.29], [0.15, 0.275], [0.08, 0.27], [0, 0.27]].map((q) => new THREE.Vector2(...q));
  const caps = new THREE.InstancedMesh(new THREE.LatheGeometry(kp, 24), mat.plastic(C.white, { roughness: 0.34 }), keys.length); caps.castShadow = caps.receiveShadow = true; caps.frustumCulled = false; kb.add(caps);
  const atlas = canvasTex(1024, 512, (g) => { g.fillStyle = C.ink; g.font = `96px ${FONT.display}`; g.textAlign = 'center'; g.textBaseline = 'middle'; keys.forEach((k, i) => g.fillText(k.ch, (i % 8) * 128 + 64, Math.floor(i / 8) * 128 + 70)); });
  const lg = new THREE.PlaneGeometry(0.3, 0.3); lg.rotateX(-Math.PI / 2); lg.setAttribute('cell', new THREE.InstancedBufferAttribute(new Float32Array(keys.flatMap((_, i) => [i % 8, 3 - Math.floor(i / 8)])), 2));
  const lm = new THREE.MeshStandardMaterial({ map: atlas, transparent: true, depthWrite: false, roughness: 0.6, polygonOffset: true, polygonOffsetFactor: -2 });
  lm.onBeforeCompile = (s) => { s.vertexShader = s.vertexShader.replace('#include <common>', '#include <common>\nattribute vec2 cell;').replace('#include <uv_vertex>', '#include <uv_vertex>\nvMapUv=(uv+cell)*vec2(.125,.25);'); };
  const letters = new THREE.InstancedMesh(lg, lm, keys.length); letters.frustumCulled = false; letters.castShadow = false; kb.add(letters);
  const M = new THREE.Matrix4();
  const setKey = (i) => { const k = keys[i]; M.makeTranslation(k.x, 0.05 - k.p * 0.13, k.z); caps.setMatrixAt(i, M); M.makeTranslation(k.x, 0.05 + 0.281 - k.p * 0.13, k.z); letters.setMatrixAt(i, M); };
  keys.forEach((_, i) => setKey(i));
  const wide = (w, x, m, text, tc) => { const g = new THREE.Group(); g.position.set(x, 0, -0.7 + 3 * 0.468); g.add(box(w, 0.24, 0.4, 0.1, m, { at: [0, 0.19, 0] })); if (text) { const d = decal(text, { width: w * 0.54, color: tc }); d.rotation.x = -Math.PI / 2; d.position.set(0, 0.314, 0.035); g.add(d); } kb.add(g); return { g, p: 0, t: 0 }; };
  const space = wide(2.62, -0.36, mat.plastic(C.white, { roughness: 0.34 })), shift = wide(0.86, -2.17, mat.plastic(C.butter)), go = wide(1.5, 1.77, PER, 'Print', C.ink);
  const wides = [space, shift, go];
  const press = (ch) => { ch = ch.toUpperCase(); if (ch === ' ') { space.t = 0.07; return; } const i = at[ch === ':' ? ',' : ch === '_' ? '/' : ch]; if (i !== undefined) keys[i].t = 0.07; };

  await stage.rest(); weld(roller); spools.forEach((g) => weld(g)); weld(lever); weld(type); weld(head, [type]); for (const g of [...spools, type, lever]) g.traverse((o) => { o.castShadow = false; }); for (const k of [space, shift, go]) weld(k.g);
  await stage.rest(); weld(mach, [roller, ...spools, lever, head, kb, lamp, bail, ...rib]); await stage.rest();

  /* ---------- paper ---------- */
  const PW = 790, PH = 1024, SW = 3.5, S = SW / PW, SH = PH * S, MX = 62;
  const probe = document.createElement('canvas').getContext('2d');
  /** The biggest type in which the title fits its block. */
  function setTitle(text) {
    const words = text.replace(/\/(?=[^\s\u00a0])/g, '/\u200b').split(/ |(?<=\u200b)/).filter(Boolean);
    let best = null;
    for (let px = 124; px >= 40; px -= 2) {
      probe.font = `${px}px ${FONT.display}`; probe.letterSpacing = `${-px * 0.02}px`;
      const wOf = (s) => probe.measureText(s).width, lines = []; let line = '', ok = true;
      for (const w of words) { const t = line ? `${line}${line.endsWith('\u200b') ? '' : ' '}${w}` : w; if (wOf(t) <= PW - MX * 2) line = t; else { if (!line || wOf(w) > PW - MX * 2) { ok = false; if (!line) break; } lines.push(line); line = w; } }
      lines.push(line); const lh = px * 1.06; if (px > 40 && !(ok && lines.length * lh <= 690)) continue;
      const wide = lines.map((l) => wOf(l) / (PW - MX * 2)), score = px * (0.35 + 0.65 * (wide.reduce((a, b) => a + b) / wide.length)) * 0.93 ** wide.filter((w) => w < 0.42).length;
      if (!best || score > best.score) best = { score, px, lh, lines: lines.map((s, i) => { const t = s.replaceAll('\u200b', ''); return { text: t, y: 150 + lh * (i + 0.8), xs: [...t].map((_, n) => MX + wOf(t.slice(0, n + 1))) }; }) };
    }
    return best;
  }
  const pages = [];
  const page = (i) => pages[i] ??= (() => {
    const p = posts[i], set = setTitle(p.title);
    const map = canvasTex(PW, PH, (g) => {
      g.fillStyle = p.paper; g.fillRect(0, 0, PW, PH); g.fillStyle = C.ink; g.textBaseline = 'alphabetic';
      g.font = `700 34px ${FONT.text}`; g.fillText(p.date, MX, 92); g.textAlign = 'right'; g.fillText('Medium', PW - MX, 92); g.textAlign = 'left';
      g.font = `${set.px}px ${FONT.display}`; g.letterSpacing = `${-set.px * 0.02}px`; for (const l of set.lines) g.fillText(l.text, MX, l.y);
    });
    return { ...set, map, color: new THREE.Color(p.paper), last: set.lines.at(-1).y };
  })();

  // Where a sheet goes after it leaves the line of type: round the roller, then up and gently back.
  const A1 = 0.3, D1 = A1 * R, KP = 0.055, OFF = 0.012, AH = -1.7;
  /** The place d past the line of type on a sheet bent by k: how high, how far to the front, and which way it faces. */
  const along = (d, k = KP) => {
    if (d <= D1) { const a = Math.max(AH, d / R); return { a, y: RY + Math.sin(a) * (R + OFF), z: RZ + Math.cos(a) * (R + OFF) }; }
    const a = A1 + k * (d - D1); return { a, y: RY + Math.sin(A1) * (R + OFF) + (Math.sin(a) - Math.sin(A1)) / k, z: RZ + Math.cos(A1) * (R + OFF) + (Math.cos(a) - Math.cos(A1)) / k };
  };
  /** Swings the rod to d past the line of type, a hair off the paper. */
  const setBail = (d) => { const { a, y, z } = along(d); bail.position.set(0, y + Math.sin(a) * 0.034, z + Math.cos(a) * 0.034); };
  const NX = 8, NY = 46;
  function makeSheet() {
    const g = new THREE.PlaneGeometry(1, 1, NX, NY); const m = new THREE.MeshStandardMaterial({ roughness: 0.9, side: THREE.DoubleSide, map: page(0).map, color: '#E4E4E4' });
    const u = { uPaper: { value: new THREE.Color() }, uRev: { value: new THREE.Vector3(0, 0, 0) } };
    m.onBeforeCompile = (s) => { Object.assign(s.uniforms, u); s.fragmentShader = s.fragmentShader.replace('#include <common>', '#include <common>\nuniform vec3 uPaper;uniform vec3 uRev;').replace('#include <map_fragment>', '#include <map_fragment>\nif(!gl_FrontFacing||vMapUv.y<uRev.y||(vMapUv.y<uRev.x&&vMapUv.x>uRev.z))diffuseColor.rgb=uPaper*diffuse;'); };
    m.customProgramCacheKey = () => 'notes-paper';
    const o = mesh(g, m); o.frustumCulled = false; o.visible = false; rig.add(o);
    const pos = g.attributes.position.array, nor = g.attributes.normal.array;
    const sheet = {
      o, m, post: -1, feed: 0, k: KP, rolled: false,
      load(i) { this.put(page(i), i); },
      put(p, i) { this.post = i; this.page = p; m.map = p.map; u.uPaper.value.copy(p.color); this.reveal(150, 150, 0); o.visible = true; },
      /** Ink shows above y=a (page px), and between a and b as far as x. */
      reveal(a, b, x) { u.uRev.value.set(1 - a / PH, 1 - b / PH, x / PW); },
      whole() { this.reveal(PH, PH, PW); },
      /** In the machine: `feed` is how far the top edge is past the line of type. */
      roll(feed, k = KP) {
        this.feed = feed; this.rolled = true; o.position.set(0, mach.position.y, 0); o.quaternion.identity(); o.scale.setScalar(1); let n = 0;
        for (let j = 0; j <= NY; j++) {
          const v = 1 - j / NY, d = feed - (j / NY) * SH, e = smooth((d - D1) / 1.6), { a, y, z } = along(d, k);
          for (let i = 0; i <= NX; i++, n += 3) { const q = i / NX - 0.5; pos[n] = q * SW; pos[n + 1] = y; pos[n + 2] = z - q * q * v * v * 0.5 * e; nor[n] = q * v * v * 0.28 * e; nor[n + 1] = Math.sin(a); nor[n + 2] = Math.cos(a); }
        }
        g.attributes.position.needsUpdate = g.attributes.normal.needsUpdate = true;
      },
      /** Loose: centred on itself, bent by k, with its sides falling back by c. */
      flat(k, c = 0.5) {
        this.k = k; this.rolled = false; let n = 0; if (Math.abs(k) < 1e-4) k = 1e-4;
        for (let j = 0; j <= NY; j++) { const v = 1 - j / NY, e = smooth((v * SH) / 1.6), a = k * (v - 0.5) * SH, y = Math.sin(a) / k, z = -(1 - Math.cos(a)) / k;
          for (let i = 0; i <= NX; i++, n += 3) { const q = i / NX - 0.5; pos[n] = q * SW; pos[n + 1] = y; pos[n + 2] = z - q * q * v * v * c * e; nor[n] = q * v * v * 0.56 * c * e; nor[n + 1] = Math.sin(a); nor[n + 2] = Math.cos(a); } }
        g.attributes.position.needsUpdate = g.attributes.normal.needsUpdate = true;
      },
    };
    return sheet;
  }
  const FREE = SH + D1 + 0.005; // fed this far, the sheet has left the machine
  const freePose = (() => { const { a, y, z } = along(D1 + SH / 2 + 0.005); return { p: V(0, y, z), q: new THREE.Quaternion().setFromEuler(new THREE.Euler(-a, 0, 0)) }; })();

  await stage.rest();
  /* ---------- the pile ---------- */
  const pileAt = V(4, 0, 5); let pileTurn = 0.2; let PS = 0.86; // the pile lies a touch smaller, to leave the machine its room
  const pileG = new THREE.Group(); rig.add(pileG);
  const stack = [C.lilac, C.chalk, C.sky, C.pink, C.chalk, C.butter];
  // The older sheets, one instance each.
  const under = new THREE.InstancedMesh(new THREE.BoxGeometry(SW, 0.042, SH), new THREE.MeshStandardMaterial({ roughness: 0.9 }), stack.length); under.castShadow = under.receiveShadow = true; pileG.add(under);
  { const e = new THREE.Matrix4(), c = new THREE.Color(); stack.forEach((h, i) => { e.makeRotationY(Math.sin(i * 5.7) * 0.07).setPosition(Math.sin(i * 7.3) * 0.07, 0.024 + i * 0.047, Math.cos(i * 4.1) * 0.07); under.setMatrixAt(i, e); under.setColorAt(i, c.set(h)); }); }
  const TOP = 0.024 + stack.length * 0.047 + 0.01;
  const all = []; for (let i = 0; i < 6; i++) { all.push(makeSheet()); await stage.rest(); }
  const sheets = [...all], pile = [], turns = [0.05, -0.07, 0.1, -0.03, 0.06, -0.1]; let nth = 0;
  const lieQ = (r) => new THREE.Quaternion().setFromEuler(new THREE.Euler(-Math.PI / 2, 0, 0)).premultiply(new THREE.Quaternion().setFromAxisAngle(V(0, 1, 0), r));
  const layPile = () => pile.forEach((s, i) => { s.o.position.set(pileAt.x + s.dx, TOP + i * 0.022, pileAt.z + s.dz); s.o.quaternion.copy(lieQ(pileTurn + s.turn)); s.o.scale.setScalar(PS); });
  const newLie = (s, n = nth) => { nth = n; s.n = n; s.turn = turns[nth % 6]; s.dx = Math.sin(nth * 2.4) * 0.1; s.dz = Math.cos(nth * 3.1) * 0.08; nth++; };

  /* ---------- desk things: pencil, two spoiled drafts, the mains cable ---------- */
  const pencil = new THREE.Group(); {
    const hex = (r1, r2, h, m, y) => mesh(new THREE.CylinderGeometry(r1, r2, h, 6), m, { at: [0, y, 0] });
    pencil.add(hex(0.13, 0.13, 2.3, mat.plastic(C.butter), 0), hex(0.13, 0.045, 0.36, mat.matte('#F3D3AE'), -1.33), hex(0.045, 0.004, 0.13, mat.matte(C.ink), -1.575), cyl(0.137, 0.137, 0.2, STEEL, { at: [0, 1.24, 0], seg: 24 }), puck(0.13, 0.26, 0.05, mat.matte(C.pink), { at: [0, 1.45, 0], seg: 24 }));
    pencil.rotation.set(Math.PI / 2, 0.0, 0.9, 'YXZ'); weld(pencil); rig.add(pencil);
  }
  // Crumpled paper is one more sheet. It goes through the moments of a real one, from how it hangs in the air to the ball.
  const BR = 0.44, folds = crushed(), GN = folds.n, hang = new Float32Array(GN * 3); for (let i = 0; i < GN; i++) { const a = KP * (folds.uv[i * 2 + 1] - 0.5) * SH; hang.set([(folds.uv[i * 2] - 0.5) * SW, Math.sin(a) / KP, -(1 - Math.cos(a)) / KP], i * 3); }
  const steps = [hang, hang, ...folds.moments, folds.moments.at(-1)], LAST = steps.length - 3;
  await stage.rest(); const twin = balled(); await stage.rest();
  // The sheet while it is being crumpled.
  const wad = mesh(geometry(folds), paper(null)); wad.visible = false; wad.frustumCulled = false; rig.add(wad);
  function crush(t) {
    const { position, light } = wad.geometry.attributes, p = position.array, l = light.array, u = clamp(t / 0.94) * LAST, k = Math.min(LAST - 1, Math.floor(u)), e = u - k, [a, b, c, d] = steps.slice(k, k + 4), f = smooth(t * 1.4 - 0.3);
    for (let i = 0; i < p.length; i++) p[i] = b[i] + 0.5 * e * (c[i] - a[i] + e * (2 * a[i] - 5 * b[i] + 4 * c[i] - d[i] + e * (3 * (b[i] - c[i]) + d[i] - a[i])));
    for (let i = 0; i < GN; i++) l[i] = lerp(1, folds.light[i], f); position.needsUpdate = light.needsUpdate = true;
  }
  await stage.rest();
  // Every finished ball is an instance, with its own words in its own square of one picture. Old drafts share the two larger ones below, white, and have the colour of their paper from their instance.
  const NB = 13, CELL = 256, wads = canvasTex(1024, 1536, (g) => { for (const n of [0, 1]) { g.save(); g.translate(n * 512, 1024); draft(g, 512, 512, posts[n * 2 % posts.length]?.title ?? '', posts.map((p) => p.title).reverse().join(' ')); g.restore(); } }), ballMat = paper(wads, (uv) => `(${uv}*.97+.015)*cell.z*vec2(.25,.16667)+cell.xy`, 'attribute vec3 cell;');
  const heap = (sheet, n) => { const g = geometry(sheet); g.setAttribute('cell', new THREE.InstancedBufferAttribute(new Float32Array(n * 3), 3)); const m = new THREE.InstancedMesh(g, ballMat, n); m.castShadow = m.receiveShadow = true; m.frustumCulled = false; m.boundingSphere = new THREE.Sphere(V(0, 0, 0), 1e4); for (let i = 0; i < n; i++) m.setColorAt(i, tone.set('#fff')); rig.add(m); return m; };
  // Every other old draft is a ball of another shape.
  const tone = new THREE.Color(), balls = heap(folds, NB), twins = heap(twin, 3), twinOf = (i) => (i < 6 && i % 2 === 0 ? i / 2 : -1), shapeOf = (b) => (b.twin ? twin : folds);
  const pads = new THREE.InstancedMesh(new THREE.PlaneGeometry(1, 1), blob(1, 1, 0.3, '#1c2036').material, NB); pads.frustumCulled = false; pads.renderOrder = -1; rig.add(pads);
  const dress = (m, i, color, x, y, k) => { m.setColorAt(i, tone.set(color)); m.instanceColor.needsUpdate = true; const { cell } = m.geometry.attributes; cell.setXYZ(i, x, y, k); cell.needsUpdate = true; };
  const paint = (i, draw) => { lumps[i].twin = false; dress(balls, i, '#fff', (i % 4) / 4, 1 - (Math.floor(i / 4) + 1) / 6, 1); const g = wads.image.getContext('2d'); g.save(); g.beginPath(); g.rect((i % 4) * CELL, Math.floor(i / 4) * CELL, CELL, CELL); g.clip(); g.translate((i % 4) * CELL, Math.floor(i / 4) * CELL); draw(g); g.restore(); wads.needsUpdate = true; };
  /** An old draft: somebody else's sentence, crossed out. */
  const spoil = (i, c) => { const b = lumps[i], n = twinOf(i); b.ink = { old: c }; b.twin = n >= 0; dress(b.twin ? twins : balls, b.twin ? n : i, c, (i >> 1) % 2 / 2, 0, 2); };
  const lumps = Array.from({ length: NB }, (_, i) => ({ i, on: false, at: 'off', born: 0, p: V(0, 0, 0), q: new THREE.Quaternion(), s: 1, y: spring(0, 120, 9) })), eu = new THREE.Euler(), one = V(1, 1, 1), flatQ = new THREE.Quaternion().setFromEuler(eu.set(-Math.PI / 2, 0, 0)), M2 = new THREE.Matrix4(), tp = V(0, 0, 0);
  const setLump = (b) => { const y = b.at === 'floor' ? Math.abs(b.y.x) : 0; const n = twinOf(b.i); balls.setMatrixAt(b.i, M2.compose(tp.copy(b.p).setY(b.p.y + y), b.q, one.setScalar(b.on && !b.twin ? b.s : 0))); if (n >= 0) { twins.setMatrixAt(n, M2.compose(tp, b.q, one.setScalar(b.on && b.twin ? b.s : 0))); twins.instanceMatrix.needsUpdate = true; } const h = b.p.y + y, k = b.on && b.at !== 'bin' && h < 1.6 ? b.s * (1 - h / 2.4) : 0; pads.setMatrixAt(b.i, M2.compose(tp.set(b.p.x, 0.008 + b.i * 0.0004, b.p.z), flatQ, one.setScalar(k * 1.5))); balls.instanceMatrix.needsUpdate = pads.instanceMatrix.needsUpdate = true; };

  await stage.rest();
  /* ---------- the bin: two families of wire, plaited ---------- */
  const bin = new THREE.Group(), BH = 2.35, B1 = 0.86, B2 = 1.24; {
    const wire = mat.plastic(C.ink, { roughness: 0.4 }), n = 18, geos = [];
    for (let i = 0; i < n; i++) for (const s of [-1, 1]) { const pts = []; for (let k = 0; k <= 7; k++) { const t = k / 7, a = (i / n) * Math.PI * 2 + s * t * 0.62, r = lerp(B1, B2, t) + s * 0.012; pts.push(V(Math.cos(a) * r, 0.1 + t * (BH - 0.1), Math.sin(a) * r)); } geos.push(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(pts), 9, 0.021, 5, false)); }
    bin.add(mesh(mergeGeometries(geos), wire));
    const ring = (r, t, y, m) => mesh(new THREE.TorusGeometry(r, t, 12, 56), m, { at: [0, y, 0], rot: [Math.PI / 2, 0, 0] });
    bin.add(ring(B2, 0.075, BH, wire), ring(B1, 0.06, 0.1, wire), puck(B1, 0.07, 0.03, wire, { at: [0, 0.08, 0] })); weld(bin); rig.add(bin);
  }
  const shBin = blob(3.6, 3.4, 0.4, '#1c2036'); shBin.position.y = 0.005; rig.add(shBin);
  const rock = spring(0, 160, 7), rockX = spring(0, 160, 7);
  const slots = [[0.3, 0.52, 0.28], [-0.4, 0.5, -0.05], [0.18, 0.54, -0.42], [-0.12, 1.12, 0.34], [0.42, 1.18, -0.14], [-0.38, 1.24, -0.28], [0.1, 1.74, 0.06]].map((q) => V(...q)); let filled = 0;
  const homes = [V(0.72, BR * 0.9, 7.0), V(1.62, BR * 0.78, 5.7), V(-1.55, BR * 0.9, 4.25), V(1.15, BR * 0.9, 4.05), V(0.62, BR * 0.9, 5.45)];
  /** Puts ball i where it lies: { i, at: 'bin' | 'floor', n: which place there, s: size, turn, ink }. */
  const lay = ({ i, at: where, n, s = 1, turn, ink }) => { const b = lumps[i]; if (ink.old) spoil(i, ink.old); else scrawl(i, ink); Object.assign(b, { on: true, at: where, s }); b.q.setFromEuler(eu.set(...turn)); if (where === 'bin') { b.slot = n; b.p.copy(slots[n]); } else { b.home = n; b.p.copy(homes[n]).setY(settle(shapeOf(b), b.q) * s); } };
  const OLD = [C.butter, C.lilac, C.pink].map((old, n) => ({ i: n, at: 'bin', n, turn: [n * 2.1, n, 0.4], ink: { old } })).concat([[3, C.pink, 1.02], [4, C.sky, 0.82]].map(([i, old, s]) => ({ i, at: 'floor', n: i - 3, s, turn: [0.5 + i, i * 1.7, 0.2], ink: { old } })));

  /* ---------- Pip: behind the pile, reading the top sheet until somebody comes near ---------- */
  const nook = new THREE.Group(), pip = K.buddy({ r: 0.33 }); nook.add(pip, slab(0.9, 0.7, 0.26, 0.1, mat.plastic(C.white), { at: [0, -0.13, 0] })); pileG.add(nook);
  let flying = null; { const peek = pip.look; let t = 0; pip.look = (x, y) => {
    const q = stage.project(pip), m = stage.pointer, near = m.inside && Math.hypot((m.x + 1) / 2 * stage.w - q.x, (1 - m.y) / 2 * stage.h - q.y + 20) < 190;
    if (flying) { const f = stage.project(flying); peek((f.x - q.x) / 220, (q.y - f.y) / 260); } else if (near) peek(x, y); else { t = (stage.time * 0.42) % 1; peek(lerp(-0.35, 0.75, t < 0.86 ? t / 0.86 : 1 - (t - 0.86) / 0.14), -0.5 - Math.floor((stage.time * 0.42) % 3) * 0.13); }
  }; }
  stage.hide(pip);
  await stage.rest();
  const cable = tube([[1.9, 0.6, -2.2], [2.3, 0.35, -2.9], [3.2, 0.09, -3.2], [4.6, 0.09, -2.7], [5.8, 0.09, -3.1], [8.5, 0.09, -3.6]], 0.085, INK, { seg: 70 }); rig.add(cable);
  const shBody = blob(7.6, 6.4, 0.34, '#1c2036'); shBody.position.set(0, 0.004, 0.3); rig.add(shBody);
  const shPile = blob(4.3, 5.2, 0.24, '#1c2036'); shPile.position.y = 0.006; rig.add(shPile);

  /* ---------- typing ---------- */
  const OWN = -2, wanted = () => { const s = stage.get('sheet', '0'); return s === 'own' ? OWN : clamp(+s || 0, 0, posts.length - 1); }, wrote = () => String(stage.get('text', ''));
  // fresh: the blank sheet that waits in the machine until somebody comes to see it print.
  let current = null, fresh = null, want = wanted(), busy = false, headTo = -1.5, headX = -1.5, spin = 0, spinTo = 0, talk = 0, left = '';
  const bump = spring(0, 420, 18), lev = spring(0, 260, 15), strike = spring(0, 900, 34);
  const PRINT = 0.03;                                               // where the line of type sits on the roller
  const feedFor = (y) => PRINT + y * S;
  const setFeed = (s, f) => { spinTo += (f - s.feed) / R; s.roll(f); };
  // The rod holds the paper between the line being typed and the one before, whatever their size.
  let bailAt = 0.36, bailTo = 0.36; const holdFor = (px) => { bailTo = PRINT + px * S * 0.8; }; setBail(bailAt);
  async function eject(s) {
    const from = s.feed; talk = 0;
    await stage.tween(0.26, (t) => { setFeed(s, lerp(from, FREE, t)); }, ease.inOut);
    newLie(s); s.flat(KP);
    const p0 = freePose.p, q0 = freePose.q, p3 = V(pileAt.x + s.dx, TOP + Math.min(pile.length, 4) * 0.022 + 0.01, pileAt.z + s.dz), q3 = lieQ(pileTurn + s.turn);
    const p1 = V(p0.x - 0.2, p0.y + 1.5, p0.z + 0.6), p2 = V(p3.x + 0.5, p3.y + 3.6, p3.z + 0.2), roll = new THREE.Quaternion(), ax = V(0.3, 0.2, 1).normalize();
    // Free the machine while the sheet is still in the air.
    s.landing = stage.tween(0.85, (t) => {
      const u = 1 - t; for (const c of ['x', 'y', 'z']) s.o.position[c] = u * u * u * p0[c] + 3 * u * u * t * p1[c] + 3 * u * t * t * p2[c] + t * t * t * p3[c];
      s.o.quaternion.slerpQuaternions(q0, q3, smooth(t)).multiply(roll.setFromAxisAngle(ax, Math.sin(t * Math.PI) * 0.3)); s.o.scale.setScalar(lerp(1, PS, t)); s.flat(lerp(KP, -0.012, t) + Math.sin(t * 9) * 0.07 * (1 - t), 0.5 * (1 - t));
    }, (t) => (t < 0.5 ? 2 * t * t : 1 - (1 - t) ** 1.7 * 1.624)).then(() => { pile.push(s); if (pile.length > 4) { const old = pile.shift(); old.o.visible = false; if (old.post === OWN) old.page.free = true; sheets.push(old); } layPile(); pip.hop(3.2); flying = null; save(); });
    flying = s.o;
    await stage.wait(0.22);
  }
  const restFeed = (p) => Math.max(feedFor(p.last) + 0.94, 4.0);
  async function typeOut(i) {
    while (!sheets.length && !fresh) await stage.wait(0.05);
    const s = fresh ?? sheets.pop(), p = page(i), stop = () => want !== i, first = feedFor(p.lines[0].y); lamp.material.color.set(C.persimmon); headTo = xOf(MX); holdFor(p.px);
    current = s; if (s === fresh) fresh = null; else { s.load(i); s.feed = 0; await stage.tween(0.34, (t) => setFeed(s, lerp(-0.2, first, t)), ease.out); }
    for (const [n, l] of p.lines.entries()) {
      if (stop()) break;
      const top = n ? p.lines[n - 1].y + p.lh * 0.24 : 150, bottom = l.y + p.lh * 0.24; let done = -1; talk = 1;
      await stage.tween(0.09 + l.text.length * 0.0165, (t) => {
        const f = t * l.text.length, c = Math.min(l.text.length - 1, Math.floor(f)), x0 = c ? l.xs[c - 1] : MX, x = lerp(x0, l.xs[c], Math.min(1, f - c));
        s.reveal(top, bottom, x + 1); headTo = headX = xOf(x);
        if (c > done) { done = c; press(l.text[c]); strike.v -= 9; bump.v -= 0.16; }
      }, (t) => t);
      s.reveal(bottom, bottom, 0); talk = 0;
      const nx = p.lines[n + 1]; if (nx && !stop()) { lev.v += 7; headTo = xOf(MX); const a = s.feed, b = feedFor(nx.y); await stage.tween(0.13, (t) => setFeed(s, lerp(a, b, t)), ease.out); }
    }
    if (!stop()) { s.whole(); lev.v += 7; headTo = -1.62; const a = s.feed, b = restFeed(p); await stage.tween(0.4, (t) => setFeed(s, lerp(a, b, t)), ease.back); }
    lamp.material.color.set(C.butter);
  }
  const xOf = (px) => (px / PW - 0.5) * SW;
  /* ---------- the visitor's own page ---------- */
  const OPX = 82, OLH = OPX * 1.06, tints = ['pink', 'sky', 'butter', 'lilac'], ownPages = [], torn = []; let own = null, sheetNo = was?.sheetNo ?? 0, throws = was?.throws ?? 0;
  // The page breaks the lines by the same rules, in NotesPaper.kt, to know where the paper ends.
  function compose(text) {
    probe.font = `${OPX}px ${FONT.display}`; probe.letterSpacing = `${-OPX * 0.02}px`; const wOf = (q) => probe.measureText(q).width, room = PW - MX * 2, out = [];
    for (const para of text.split('\n')) {
      let line = ''; for (let w of para.match(/\S+\s?|\s/g) ?? []) { if (wOf((line + w).trimEnd()) <= room) { line += w; continue; } if (line) out.push(line); while (wOf(w.trimEnd()) > room) { let n = w.length - 1; while (n > 1 && wOf(w.slice(0, n)) > room) n--; if (n > 1 && /[\uD800-\uDBFF]/.test(w[n - 1])) n--; out.push(w.slice(0, n)); w = w.slice(n); } line = w; }
      out.push(line);
    }
    return out.map((t, i) => ({ text: t, y: 150 + OLH * (i + 0.8), x: MX + wOf(t) }));
  }
  /** Fills a sheet of PW by PH with the visitor's lines. */
  const pen = (g, tint, lines) => { g.fillStyle = C[tint]; g.fillRect(0, 0, PW, PH); g.fillStyle = C.ink; g.textBaseline = 'alphabetic'; g.letterSpacing = '0px'; g.font = `700 34px ${FONT.text}`; g.fillText('Draft', MX, 92); g.textAlign = 'right'; g.fillText('Not on Medium', PW - MX, 92); g.textAlign = 'left'; g.font = `${OPX}px ${FONT.display}`; g.letterSpacing = `${-OPX * 0.02}px`; for (const l of lines) g.fillText(l.text, MX, l.y); };
  /** The same on ball i, which is a sheet no more. */
  function scrawl(i, ink) { lumps[i].ink = ink; paint(i, (g) => { g.scale(CELL / PW, CELL / PH); pen(g, ink.tint, compose(ink.text)); }); }
  const blank = (tint = tints[sheetNo++ % tints.length]) => {
    let p = ownPages.find((q) => q.free);
    if (!p) { p = { map: canvasTex(PW, PH), color: new THREE.Color() }; ownPages.push(p); }
    p.free = false; p.tint = tint; p.color.set(C[tint]); p.write = (text) => { p.text = text; const lines = compose(text); p.map.redraw((g) => pen(g, tint, lines)); return lines; };
    return p;
  };
  async function feedBlank() {
    while (!sheets.length) await stage.wait(0.05);
    const s = sheets.pop(), p = blank(), lines = p.write(''); s.put(p, OWN); s.whole(); current = s; s.feed = 0; headTo = xOf(MX); holdFor(OPX);
    await stage.tween(0.34, (t) => setFeed(s, lerp(-0.2, feedFor(lines[0].y) + 0.5, t)), ease.out);
    own = { s, p, shown: '', lines, wait: 0, idle: 0 };
  }
  /** Lands one letter of whatever is in the field, and keeps the paper and the type ball where it goes. */
  function ownStep(dt) {
    const o = own, goal = wrote(); o.wait -= dt; o.idle += dt;
    if (o.shown !== goal && o.wait <= 0) {
      const add = goal.startsWith(o.shown), rows = o.lines.length, c = add ? Array.from(goal.slice(o.shown.length))[0] : '';
      o.shown = reduced ? goal : add ? o.shown + c : Array.from(o.shown).slice(0, -1).join(''); o.lines = o.p.write(o.shown);
      o.wait = clamp(0.085 - Math.abs(goal.length - o.shown.length) * 0.006, 0.02, 0.085); o.idle = 0;
      if (add) { press(c); strike.v -= 9; bump.v -= 0.2; } else strike.v -= 3;
      if (o.lines.length !== rows) { lev.v += 7; o.wait += 0.1; }
    }
    // Nothing new for a moment: wind the last line up past the rod, so it can be read.
    const l = o.lines.at(-1), rest = o.idle > 0.8, f = feedFor(l.y) + (rest ? (o.shown ? 0.98 : 0.5) : 0); headTo = xOf(Math.min(l.x, PW - MX));
    if (Math.abs(f - o.s.feed) > 0.002) setFeed(o.s, damp(o.s.feed, f, rest ? 5 : 20, dt));
  }
  /** Flies ball b along a true arc over `apex`. Resolves as it lands; `quick` is how early it is above its mark. */
  function arc(b, to, apex, turns = 1, quick = 0, lie = false) {
    const a = b.p.clone(), q0 = b.q.clone(), g = 24, ax = V(to.z - a.z, 0.4, a.x - to.x).normalize(), sp = new THREE.Quaternion(), fix = new THREE.Quaternion(), tip = new THREE.Quaternion();
    // Where it stays it comes to lie on one of its sides.
    if (lie) { const free = q0.clone().premultiply(sp.setFromAxisAngle(ax, turns * 6.283)); fix.copy(free); to.y = settle(shapeOf(b), fix) * b.s; fix.multiply(free.invert()); }
    const up = Math.sqrt(2 * g * Math.max(0.02, apex - a.y)), T = up / g + Math.sqrt((2 * Math.max(0.02, apex - to.y)) / g), S = T - quick;
    b.spin = ax; return stage.tween(T, (k) => { const t = k * T, u = Math.min(1, t / S); b.p.set(lerp(a.x, to.x, u), k === 1 ? to.y : a.y + up * t - (g * t * t) / 2, lerp(a.z, to.z, u)); b.q.copy(q0).premultiply(sp.setFromAxisAngle(ax, turns * k * 6.283)); if (lie) b.q.premultiply(tip.identity().slerp(fix, smooth(k))); setLump(b); }, (t) => t);
  }
  const IN = [1, 1, 0, 1, 1, 1, 0, 1, 1, 0];                         // most go in
  async function toss(b, good) {
    const mark = b.hook ??= Object.assign(new THREE.Object3D(), { getWorldPosition: (v) => rig.localToWorld(v.copy(b.p)) }), landed = () => { if (flying === mark) flying = null; save(); }; flying = mark; b.at = 'fly'; const rim = bin.position;
    if (good) {
      const n = Math.min(filled, slots.length - 1), to = slots[n].clone().add(rim); filled = Math.min(filled + 1, slots.length); b.slot = n;
      await arc(b, to, Math.max(5.95, b.p.y + 0.55), 1.35, 0.11);
      const old = lumps.find((q) => q !== b && q.at === 'bin' && q.slot === n); if (old) { old.on = false; old.at = 'off'; setLump(old); }
      b.at = 'bin'; setLump(b); rock.v += 1.6; rockX.v -= 1.2; return landed();
    }
    // Off the front of the rim, onto the keys, onto the desk.
    await arc(b, V(rim.x - 0.55, BH + 0.32, rim.z + B2 * 0.86), Math.max(5.9, b.p.y + 0.5), 1.2); rock.v -= 2.6; rockX.v += 3.4;
    await arc(b, V(1.25, 1.95, 1.75), 4.5, 1.1); for (const k of keys) if (Math.hypot(k.x - 1.25, k.z - 0.1) < 0.42) k.t = 0.14; bump.v -= 1.4;
    const taken = new Set(lumps.filter((q) => q.at === 'floor').map((q) => q.home)); let h = [2, 3, 4, 0, 1].find((n) => !taken.has(n)); if (h === undefined) { const old = lumps.filter((q) => q.at === 'floor').sort((x, y) => x.born - y.born)[0]; h = old.home; old.on = false; old.at = 'off'; setLump(old); }
    b.home = h; const end = homes[h], mid = (t, y) => V(lerp(1.25, end.x, t), y, lerp(1.75, end.z, t));
    await arc(b, mid(0.72, 0.4), 2.7, 0.8); await arc(b, mid(0.92, 0.4), 0.95, 0.35); b.at = 'floor'; await arc(b, end.clone(), 0.52, 0.12, 0, true); b.born = stage.time; setLump(b); landed();
    stage.emit('rim', 1);
  }
  const spare = () => lumps.find((b) => !b.on) ?? lumps.filter((b) => b.at === 'floor').sort((x, y) => x.born - y.born)[0] ?? lumps.filter((b) => b.at === 'bin')[0];
  /** Tears out the sheet with what the page says stood on it. One asked for while a sheet is on its way in waits until it is. */
  async function tear() {
    if (!own || busy || !torn.length) return; const o = own, s = o.s, text = torn.shift(); busy = true; own = null; go.t = 0.16;
    if (o.shown !== text) o.p.write(text);
    const from = s.feed; lev.v += 9; headTo = -1.62;
    await stage.tween(0.2, (t) => setFeed(s, lerp(from, FREE, t)), (t) => t * t); bump.v += 1.2;
    // Swap the sheet for the one that can be crumpled, exactly where it hangs.
    const b = spare(); b.on = true; b.at = 'fly'; b.s = 1; b.ink = { text, tint: o.p.tint }; paint(b.i, (g) => g.drawImage(o.p.map.image, 0, 0, CELL, CELL));
    s.o.visible = false; sheets.push(s); current = null; wad.material.map = o.p.map; wad.material.needsUpdate = true; wad.position.copy(freePose.p); wad.quaternion.copy(freePose.q); crush(0); wad.visible = !reduced; b.p.copy(freePose.p); b.q.copy(freePose.q);
    const lift = freePose.p.clone().add(V(0.2, 0.7, 0.5)), sp = new THREE.Quaternion();
    await stage.tween(0.44, (t) => { crush(t); wad.position.lerpVectors(freePose.p, lift, ease.out(t)); wad.quaternion.copy(freePose.q).multiply(sp.setFromAxisAngle(V(0, 0, 1), Math.sin(t * 19) * 0.05)); b.p.copy(wad.position); b.q.copy(wad.quaternion); }, (t) => t);
    wad.visible = false; setLump(b); busy = false; run();
    // A small wind-up, then the throw.
    const at = b.p.clone(); await stage.tween(0.2, (t) => { b.p.set(at.x - 0.28 * t, at.y - 0.3 * t, at.z + 0.3 * t); setLump(b); }, ease.out); await stage.wait(0.05);
    o.p.free = true; await toss(b, IN[throws++ % IN.length]);
  }
  async function run() {
    if (busy) return; busy = true;
    while (!current || current.post !== want || (current === fresh && !reduced)) {
      if (current && !(current === fresh && want === fresh.post)) {
        const s = current, empty = s === fresh || (s.post === OWN && !left.trim()); current = own = fresh = null;
        if (s.post === OWN && s.page.text !== left) s.page.write(left); // it goes on the pile as it stood in the field
        if (empty) { const from = s.feed; await stage.tween(0.2, (t) => setFeed(s, lerp(from, -0.25, t))); s.o.visible = false; s.page.free = true; sheets.push(s); } else await eject(s);
      }
      if (want === OWN) await feedBlank(); else await typeOut(want);
    }
    busy = false; if (want !== OWN) torn.length = 0; save(); tear();
  }
  function choose() {
    const to = wanted(); if (to === want) return;
    if (want === OWN) left = wrote();
    want = to; if (started) run();
  }
  /** For when the scene is built again: everything as it lies, once it lies still. */
  function save() {
    stage.keep('desk', JSON.stringify({ sheetNo, throws, filled, pile: pile.map((s) => ({ n: s.n, post: s.post, text: s.page.text, tint: s.page.tint })),
      balls: lumps.filter((b) => b.at === 'bin' || b.at === 'floor').map((b) => ({ i: b.i, at: b.at, n: b.at === 'bin' ? b.slot : b.home, s: b.s, turn: eu.setFromQuaternion(b.q).toArray().slice(0, 3), ink: b.ink })) }));
  }

  // The pile, the balls, and a sheet in the machine: as they were left, or as they are when nobody has been here yet.
  for (const p of was?.pile ?? [4, 3, 2, 1].filter((i) => i < posts.length).map((post, n) => ({ n, post }))) {
    await stage.rest(); const s = sheets.pop(); if (p.post === OWN) { const q = blank(p.tint); q.write(p.text); s.put(q, OWN); } else s.load(p.post);
    K.kit.renderer?.initTexture(s.m.map); s.whole(); s.flat(-0.012, 0); newLie(s, p.n); pile.push(s);
  }
  filled = was?.filled ?? 3; for (const b of was?.balls ?? OLD) { await stage.rest(); lay(b); }
  await stage.rest();
  let started = !!was || reduced;
  if (want === OWN) { const s = sheets.pop(), p = blank(was ? tints[(sheetNo + 3) % 4] : undefined), text = wrote(), lines = p.write(text); s.put(p, OWN); s.whole(); s.roll(feedFor(lines.at(-1).y) + (text ? 0.98 : 0.5)); current = s; own = { s, p, shown: text, lines, wait: 0, idle: 9 }; holdFor(OPX); }
  else { const s = sheets.pop(), p = page(want); s.load(want); if (started) { s.whole(); s.roll(restFeed(p)); headTo = headX = -1.62; } else { s.roll(feedFor(p.lines[0].y)); fresh = s; } current = s; holdFor(p.px); }
  K.kit.renderer?.initTexture(current.m.map); setBail(bailAt = bailTo); await stage.rest(); if (was) save(); // a new one would be the same again, and as long as none is kept there is clay for it
  stage.onEnter(() => { if (started) return; started = true; run(); });
  let fitted = false;
  stage.onSet((name, v) => {
    if (name === 'sheet') choose(); else if (name === 'print') go.t = 0.16; else if (name === 'frame') fitted = false;
    else if (name === 'tear') { if (!torn.length || String(v).trim()) torn.push(String(v)); if (started) tear(); }
  });

  /* ---------- touch and pointer ---------- */
  // See-through and not hidden, or the engine would take them for something in front of Pip.
  const hit = [box(W + 1, 2.4, 5, 0.1, mat.matte('#fff'), { at: [0, 1.2, 0.2] }), box(3.6, 3.6, 0.6, 0.1, mat.matte('#fff'), { at: [0, 4, -1.4] })]; hit.forEach((h) => { h.material = new THREE.MeshBasicMaterial({ visible: false, transparent: true }); h.castShadow = h.receiveShadow = false; rig.add(h); });
  const loose = () => { const h = stage.pick([balls, twins]); return h ? lumps[h.instanceId * (h.object === twins ? 2 : 1)] : null; };
  stage.onHover(() => { stage.tell('cursor', stage.pointer.inside && (stage.pick([...hit, bin]) || loose()?.at === 'floor') ? 'pointer' : 'default'); });
  stage.onTap(() => {
    const b = loose(); if (b?.at === 'floor') { toss(b, true); return; }                // tidying up
    const k = stage.pick([caps]), mine = want === OWN; if (k) { keys[k.instanceId].t = 0.12; if (mine) stage.emit('letter', keys[k.instanceId].ch.toLowerCase()); else { strike.v -= 9; bump.v -= 0.2; } return; }
    if (stage.pick([space.g])) { space.t = 0.12; if (mine) stage.emit('letter', ' '); return; } if (stage.pick([shift.g])) { shift.t = 0.12; return; }
    if (mine && stage.pick([go.g])) { go.t = 0.16; stage.emit('tear', 1); return; }
    if (stage.pick(hit)) { if (mine) stage.emit('write', 1); else { go.t = 0.16; stage.emit('next', 1); } return; }
    if (stage.pick([bin])) { rock.v += 2.4; rockX.v -= 1.4; }
  });
  const { signal } = (stage.ended = new AbortController()); signal.addEventListener('abort', () => { for (const p of [...pages, ...ownPages]) p?.map.dispose(); });
  // The visitor's own keyboard moves the caps. While they write, a letter typed anywhere belongs on the paper.
  addEventListener('keydown', (e) => {
    // Where the window is now: `view` is as it was when the machine was last drawn, which may have been before a jump to another chapter.
    const r = stage.told.window; if (e.key.length !== 1 || e.metaKey || e.ctrlKey || e.altKey || !r || r.y + r.h < innerHeight * 0.1 || r.y > innerHeight * 0.9) return;
    if (want !== OWN) return press(e.key); if (e.defaultPrevented || e.key === ' ' || e.composedPath()[0]?.closest?.('input,textarea,[contenteditable]')) return;
    e.preventDefault(); stage.emit('typed', e.key); // or the field, which has the keyboard from here on, would type it once more
  }, { signal });

  // A phone's own keyboard hides part of the page, and may move the rest of it.
  const sight = window.visualViewport, covered = () => {
    const zoomed = Math.abs(sight.scale - 1) > 0.01, top = Math.round(sight.offsetTop), foot = Math.round(innerHeight - sight.height - sight.offsetTop);
    stage.tell('hidden', zoomed || top + foot < 80 ? '0,0' : `${Math.max(0, top)},${Math.max(0, foot)}`);
  };
  for (const name of ['resize', 'scroll']) sight?.addEventListener(name, covered, { signal });
  if (sight) covered(); // it may have come or gone while the scene was away

  /* ---------- framing ---------- */
  const look = V(0, 2.1, 0), dir = V(0, 0, 1); let dist = 20;
  function fit(fullW, fullH) {
    // The window is wider and taller than the picture, so that nothing on the desk is cut off along a straight line: the picture
    // sits in its top right.
    const [padL, padB, head] = String(stage.get('frame', '0,0,14')).split(',').map(Number), w = fullW - padL, h = fullH - padB; fitted = true;
    camera.clearViewOffset(); camera.aspect = w / h; camera.updateProjectionMatrix();
    const a = w / h;
    // The pile lies at the front right and may run off the page's edge.
    PS = a > 0.66 ? 0.76 : 0.86; pileAt.set(a > 0.66 ? 3.8 : 3.95, 0, a > 0.66 ? 4.5 : 5.15); pileTurn = 0.24;
    pileG.position.set(pileAt.x, 0, pileAt.z); pileG.rotation.y = pileTurn; pileG.scale.set(PS, 1, PS); shPile.position.set(pileAt.x, 0.006, pileAt.z); shPile.rotation.z = pileTurn; layPile();
    pencil.position.set(-0.12, 0.12, 4.62); pencil.rotation.y = 0.86;
    bin.position.set(a > 0.66 ? 2.35 : 2.2, 0, -4.9); shBin.position.set(bin.position.x + 0.2, 0.005, bin.position.z + 0.1);
    for (const b of lumps) if (b.at === 'bin') b.p.copy(slots[b.slot]).add(bin.position); lumps.forEach(setLump);
    nook.position.set((a > 0.66 ? -0.62 : -0.9) * SW * 0.5, 0.26, -SH * 0.5 - 0.4); nook.scale.set(1 / PS, 1, 1 / PS); nook.rotation.set(0.1, -pileTurn, 0.05);
    const nw = a > 0.66 ? 7.9 : 7.75, nh = 11.5, tan = Math.tan(THREE.MathUtils.degToRad(camera.fov / 2));
    dist = Math.max(nh / (2 * tan), nw / (2 * tan * a)); look.set(-0.05, 0, 0);
    // Keep the top of the paper just under the stage's top edge, whatever the shape of the stage.
    const top = V(0, 6.35, -1.9).applyAxisAngle(V(0, 1, 0), rig.rotation.y), el = 0.4;
    for (let n = 0; n < 12; n++) { camera.position.set(look.x, look.y + Math.sin(el) * dist, Math.cos(el) * dist); camera.lookAt(look); camera.updateMatrixWorld(); const v = top.clone().project(camera); look.y += (v.y - (1 - (2 * head) / h)) * dist * tan / Math.cos(el); }
    if (padL || padB) camera.setViewOffset(w, h, -padL, 0, fullW, fullH);
  }
  stage.onResize(fit);

  /* ---------- every frame ---------- */
  stage.onFrame((dt, time) => {
    if (!fitted) fit(stage.w, stage.h);
    const px = stage.pointer.sx, py = stage.pointer.sy, el = 0.4 - py * 0.05, az = px * 0.12;
    dir.set(Math.sin(az) * Math.cos(el), Math.sin(el), Math.cos(az) * Math.cos(el)); camera.position.copy(look).addScaledVector(dir, dist); camera.lookAt(look);
    let moved = false;
    for (let i = 0; i < keys.length; i++) { const k = keys[i], to = k.t > 0 ? 1 : 0; k.t -= dt; if (k.p !== to) { k.p = damp(k.p, to, to ? 60 : 17, dt); if (Math.abs(k.p - to) < 0.004) k.p = to; setKey(i); moved = true; } }
    if (moved) caps.instanceMatrix.needsUpdate = letters.instanceMatrix.needsUpdate = true;
    for (const k of wides) { k.p = damp(k.p, k.t > 0 ? 1 : 0, k.t > 0 ? 60 : 17, dt); k.t -= dt; k.g.position.y = -k.p * 0.12; }
    headX = damp(headX, headTo, 26, dt); head.position.x = headX; type.position.z = RZ + R + 0.26 + strike.step(dt) * 0.35; if (talk && !reduced) type.rotation.y += dt * 21;
    for (const b of rib) { const s = b.userData.s, a = headX + s * 0.17, e = s * 2.0; b.scale.x = Math.max(0.01, Math.abs(e - a)); b.position.x = (a + e) / 2; }
    spin = damp(spin, spinTo, 24, dt); roller.rotation.x = -spin; nips[0].rotation.x = nips[1].rotation.x = spin * 4;
    if (Math.abs(bailTo - bailAt) > 0.0005) setBail(bailAt = damp(bailAt, bailTo, 14, dt));
    if (talk && !reduced) { spools[0].rotation.y += dt * 5; spools[1].rotation.y += dt * 5; }
    lever.rotation.y = -lev.step(dt) * 0.35; mach.position.y = bump.step(dt);
    if (current && !busy && !own) current.roll(current.feed, KP + Math.sin(time * 1.2) * 0.006);
    if (own && !busy) ownStep(dt); for (const s of all) if (s.rolled) s.o.position.y = mach.position.y; // what is in the machine shakes with it
    bin.rotation.set(rockX.step(dt) * 0.06, 0, rock.step(dt) * 0.06);
  });
  choose(); // another article may have been picked while all this was being made
}

/* ================= the rubber stamp ================= */
// It lies on the Kiwix card, and thumps the MERGED mark back onto it. A little one comes down wherever the visitor taps, and
// leaves a mark of theirs. All the ink is drawn here too, flat on the card, so it and the stamps can't come apart.
export async function stamp(stage, K) {
  const { THREE, C, mat, box, plate, puck, cyl, mesh, decal, blob, studio, canvasTex, tex, FONT, spring, ease, lerp, smooth, places, reduced } = K;
  const { scene, camera } = stage, V = (x, y, z) => new THREE.Vector3(x, y, z), TILT = (8 * Math.PI) / 180;
  stage.last = 1; // it swings over the typewriter's desk
  // The paper is the plane y = 0, seen square on, so it lines up with the page. The stamp's own size: BW wide, as the mark is.
  const BW = 5.9, BD = 1.95;
  studio(stage, { area: 15, floor: 0, shade: '#12306b', opacity: 0.34, key: 3.1, env: 0.64, blur: 10, from: [-5, 8, -2.5] });

  const st = new THREE.Group(); scene.add(st);                      // origin: the middle of the rubber face; the handle points up
  const top = new THREE.Group(); st.add(top);                       // everything that dips when it is leaned on
  const PER = mat.plastic(C.persimmon), WHT = mat.plastic(C.white), STEEL = mat.metal('#DDE1E6');
  st.add(box(BW - 0.12, 0.2, BD - 0.12, 0.05, mat.rubber('#1E3FE0'), { at: [0, 0.1, 0] }), box(BW - 0.02, 0.16, BD - 0.02, 0.05, mat.matte('#F1D9B8'), { at: [0, 0.27, 0] }));
  top.add(box(BW + 0.12, 0.78, BD + 0.12, 0.2, WHT, { at: [0, 0.74, 0] }), box(BW - 0.7, 0.16, BD - 0.55, 0.08, PER, { at: [0, 1.16, 0] }));
  top.add(puck(0.62, 0.22, 0.08, STEEL, { at: [0, 1.32, 0] }));
  const prof = [[0, 0], [0.5, 0], [0.52, 0.1], [0.44, 0.34], [0.36, 0.7], [0.35, 1.0], [0.42, 1.3], [0.6, 1.62], [0.76, 1.95], [0.8, 2.28], [0.74, 2.6], [0.56, 2.86], [0.3, 3.0], [0, 3.04]].map((p) => new THREE.Vector2(...p));
  top.add(mesh(new THREE.LatheGeometry(new THREE.SplineCurve(prof).getPoints(44), 56), PER, { at: [0, 1.4, 0] }), cyl(0.405, 0.405, 0.1, STEEL, { at: [0, 2.02, 0] }));
  // the paper label on the front, as shop-bought stamps have, and its screws
  top.add(plate(2.5, 0.46, 0.05, 0.08, mat.matte(C.butter), { at: [0, 0.74, BD / 2 + 0.07], bevel: 0.012 }));
  const lab = decal('MERGED', { width: 1.7 }); lab.position.set(0, 0.74, BD / 2 + 0.1); top.add(lab);
  for (const x of [-2.55, 2.55]) top.add(cyl(0.11, 0.11, 0.05, STEEL, { at: [x, 0.74, BD / 2 + 0.06], rot: [Math.PI / 2, 0, 0], seg: 24 }), box(0.15, 0.025, 0.02, 0.005, mat.rubber(), { at: [x, 0.74, BD / 2 + 0.09], rot: [0, 0, 0.6] }));
  await stage.rest();
  // the rubber face: the mark, mirrored and raised
  const faceTex = canvasTex(1024, 338, (g, w, h) => {
    g.translate(w, 0); g.scale(-1, 1); g.strokeStyle = g.fillStyle = '#BFD0FF'; g.lineWidth = 22; g.beginPath(); g.roundRect(22, 22, w - 44, h - 44, 46); g.stroke(); g.lineWidth = 7; g.beginPath(); g.roundRect(54, 54, w - 108, h - 108, 26); g.stroke();
    g.font = `188px ${FONT.display}`; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText('MERGED', w / 2, h / 2 + 8, w - 170);
  });
  const face = mesh(new THREE.PlaneGeometry(BW - 0.2, BD - 0.2), new THREE.MeshStandardMaterial({ map: faceTex, transparent: true, roughness: 0.5, polygonOffset: true, polygonOffsetFactor: -2 }), { cast: false, rot: [Math.PI / 2, 0, 0], at: [0, -0.004, 0] }); st.add(face);
  const soft = blob(1, 1, 0.3, '#0b2358'); soft.position.y = 0.005; scene.add(soft);

  // The visitor's stamp: small, with a butter knob. Its rubber is as wide as the marks it leaves.
  const mini = new THREE.Group(); scene.add(mini); mini.visible = false; {
    const knob = mesh(new THREE.LatheGeometry(new THREE.SplineCurve(prof).getPoints(26), 28), mat.plastic(C.butter), { at: [0, 0.52, 0] }); knob.scale.setScalar(0.46);
    mini.add(box(1.6, 0.14, 0.62, 0.04, mat.rubber('#D8371A'), { at: [0, 0.07, 0] }), box(1.72, 0.34, 0.74, 0.1, WHT, { at: [0, 0.3, 0] }), puck(0.3, 0.1, 0.04, STEEL, { at: [0, 0.5, 0], seg: 28 }), knob);
  }
  await stage.rest();

  /* ---------- the ink ---------- */
  const MW = 1.6;                                                   // how wide the visitor's marks are
  const worn = (name) => tex(`../composeResources/potfolio.shared.generated.resources/drawable/${name}`), [rubbed, dabbed] = await Promise.all([worn('notes_worn'), worn('notes_worn_small')]);
  /** The shape of a worn mark, drawn on w by h and as many pixels wide as it shows, so it is as sharp as the words beside it. */
  const inked = (w, h, wear, draw) => {
    const c = document.createElement('canvas'), t = new THREE.CanvasTexture(c); t.anisotropy = 8; c.width = c.height = 1;
    return { t, h: h / w, fit(px) { if (Math.abs(c.width / px - 1) < 0.05) return; c.width = px; c.height = Math.round((px * h) / w); const g = c.getContext('2d'); g.scale(px / w, px / w); draw(g); g.globalCompositeOperation = 'destination-in'; g.drawImage(wear.image, 0, 0, w, h); t.dispose(); t.needsUpdate = true; } };
  };
  const frame = (g, x, y, w, h, r, line) => { g.lineWidth = line; g.beginPath(); g.roundRect(x, y, w, h, r); g.stroke(); }, word = (g, text, x, y, size, wide) => { g.font = `${size}px ${FONT.display}`; g.save(); g.translate(x - wide / 2, y); g.scale(wide / g.measureText(text).width, 1); g.fillText(text, 0, 0); g.restore(); };
  // The page draws the same two for when there is no 3D: NotesMark in NotesSource.kt has these numbers too.
  const merged = inked(760, 230, rubbed, (g) => { frame(g, 13.8, 13.8, 732.4, 202.4, 36.8, 17.2); frame(g, 38, 38, 684.1, 154.1, 19.6, 5.1); word(g, 'MERGED', 380, 160.7, 128.8, 617.4); });
  const WORDS = [['LGTM', 206], ['NICE', 186], ['SHIP IT', 236], ['HELLO', 226]].map(([text, wide]) => inked(300, 112, dabbed, (g) => { frame(g, 6.7, 6.7, 286.6, 98.6, 17.9, 8.4); word(g, text, 150, 78.3, 62.7, wide); }));
  // It stays on the card, down to its round corners.
  const paper = { card: { value: new THREE.Vector4() }, round: { value: 0 } };
  // Blended, but not "transparent", so that it is drawn before everything that may stand on it.
  const inkOf = (shape, color, order) => {
    const m = mesh(new THREE.PlaneGeometry(1, shape.h), new THREE.ShaderMaterial({ blending: THREE.CustomBlending, blendSrcAlpha: THREE.OneFactor, depthTest: false, depthWrite: false, toneMapped: false, uniforms: { map: { value: shape.t }, ink: { value: new THREE.Vector3(...[1, 3, 5].map((i) => parseInt(color.slice(i, i + 2), 16) / 255)) }, opacity: { value: 1 }, ...paper },
      vertexShader: 'varying vec2 vUv;varying vec2 at;void main(){vUv=uv;vec4 w=modelMatrix*vec4(position,1.);at=w.xz;gl_Position=projectionMatrix*viewMatrix*w;}',
      fragmentShader: 'uniform sampler2D map;uniform vec3 ink;uniform float opacity;uniform vec4 card;uniform float round;varying vec2 vUv;varying vec2 at;void main(){vec2 q=abs(at-card.xy)-card.zw+round;float d=length(max(q,0.))+min(max(q.x,q.y),0.)-round;gl_FragColor=vec4(ink,texture2D(map,vUv).a*opacity*clamp(.5-d/fwidth(d),0.,1.));}' }), { cast: false, receive: false });
    m.renderOrder = order; scene.add(m); return m;
  };
  /** Lays ink flat on the paper: its middle, how wide, and how far it is turned, in radians against the clock. */
  const put = (m, x, z, wide, turn) => { m.position.set(x, 0, z); m.rotation.set(-Math.PI / 2, 0, turn); m.scale.setScalar(wide); };
  const ink = inkOf(merged, C.cobalt, -3), mist = (o) => { ink.material.uniforms.opacity.value = o; };

  /* ---------- poses ---------- */
  const rest = { p: V(0, 0, 0), q: new THREE.Quaternion() }, over = { p: V(0, 0, 0), q: new THREE.Quaternion() };
  const euler = new THREE.Euler(), Y = V(0, 1, 0);
  let small = false, ppu = 70, W = 1, H = 1, D = 30, lost = 0, aside = 0, card = { x: 0, y: 0, w: 1, h: 1 }, words = [], mark = { x: 0, y: 0, w: 1, h: 1 }, fitted = false, eye = 0;
  // Lying on its side: the axis nearly level, the face towards the reader.
  const lie = (yaw) => { const q = new THREE.Quaternion().setFromEuler(euler.set(-Math.PI / 2 - 0.2, 0, 0)); return q.premultiply(new THREE.Quaternion().setFromAxisAngle(Y, yaw)); };
  let state = 'rest';
  const lean = spring(0, 300, 14), hover = spring(0, 120, 13);
  const setPose = (a, b, t, arc = 0) => { st.position.lerpVectors(a.p, b.p, t); st.position.y += Math.sin(t * Math.PI) * arc; st.quaternion.slerpQuaternions(a.q, b.q, t); };
  const air = { p: V(0, 0, 0), q: over.q };
  /**
   * How far the eye stands to the left and below, per unit of height. The paper looks the same from everywhere, so the eye may
   * walk while the stamp flies: on a narrow card (k = 1) it goes round to where the handle leans over the mark's side, and not
   * over the words above it. It is there before the stamp is, and leaves after it.
   */
  const see = (k) => { eye = k; const sx = lerp(-0.3, -0.5, k), sy = lerp(0.58, 0.1, k); camera.position.set(D * sx, D, D * sy); camera.setViewOffset(W, H, -D * sx * ppu - aside, lost - D * sy * ppu, W + aside, H - lost); };
  const at = (x, y) => V((x - aside - W / 2) / ppu, 0, (y + lost - H / 2) / ppu);
  function fit(w, h) {
    // World scale: the stamp's face is exactly as wide as the mark on the page.
    [card, mark, ...words] = places(stage.get('card')); if (!mark) return; fitted = true; lost = +stage.get('over', 0); aside = +stage.get('aside', 0); W = w - aside; H = h + lost; ppu = mark.w / BW; small = +stage.get('narrow', 0) === 1;
    D = H / (2 * Math.tan(THREE.MathUtils.degToRad(camera.fov / 2)) * ppu); camera.up.set(0, 0, -1); camera.rotation.set(-Math.PI / 2, 0, 0); camera.near = 1; camera.far = D + 20; camera.aspect = W / H; see(eye);
    over.p.copy(at(mark.x + mark.w / 2, mark.y + mark.h / 2)); over.q.setFromAxisAngle(Y, TILT); air.p.copy(over.p).setY(small ? 0.75 : 2.7);
    rest.p.copy(small ? at(card.x + card.w * 0.56, card.y + card.h - 1.7 * ppu) : at(card.x + card.w * 0.85, card.y + card.h * 0.57)); rest.p.y = BD / 2 + 0.1; rest.q.copy(lie(small ? -0.62 : -1.02));
    if (state === 'rest') setPose(rest, rest, 0);
    const mid = at(card.x + card.w / 2, card.y + card.h / 2); paper.card.value.set(mid.x, mid.z, card.w / 2 / ppu, card.h / 2 / ppu); paper.round.value = +stage.get('corner', 30) / ppu;
    const sharp = K.kit.renderer?.getPixelRatio() ?? 1; merged.fit(Math.round(mark.w * sharp)); put(ink, over.p.x, over.p.z, BW, TILT);
    for (const m of marks) { WORDS[m.word].fit(Math.round(MW * ppu * sharp)); const p = at(card.x + m.x * card.w, card.y + m.y * card.h); put(m.ink, p.x, p.z, MW, -m.turn * Math.PI / 180); }
  }

  /* ---------- the visitor's marks ---------- */
  const marks = []; let nMark = 0, tok = 0;
  /** Leaves an ink mark at x, y (as shares of the card). Eight stay; the oldest fades. */
  function leave(m) {
    marks.push({ ...m, ink: inkOf(WORDS[m.word], '#D8371A', -4) }); fitted = false; if (marks.length <= 8) return;
    const o = marks.shift().ink; stage.tween(0.9, (t) => { o.material.uniforms.opacity.value = 1 - t; }, (t) => t).then(() => { o.removeFromParent(); o.geometry.dispose(); o.material.dispose(); });
  }
  const save = () => stage.keep('marks', JSON.stringify(marks.map(({ x, y, turn, word }) => ({ x, y, turn, word }))));
  const turnOf = (n) => Math.round(Math.sin(n * 2.7 + 0.6) * 13);
  async function dab(x, y, turn = turnOf(nMark)) {
    const m = { x: (x - card.x) / card.w, y: (y - card.y) / card.h, turn, word: nMark++ % WORDS.length }, my = ++tok;
    const to = at(x, y), from = V(to.x + 0.9, 3.4, to.z + 0.7); let left = false; const print = () => { if (!left) { left = true; leave(m); save(); } };
    if (reduced) return print();
    mini.visible = true; mini.scale.setScalar(1); mini.quaternion.setFromAxisAngle(Y, -m.turn * Math.PI / 180);
    await stage.tween(0.17, (t) => { if (my === tok) mini.position.lerpVectors(from, to, t); }, (t) => t * t); print(); if (my !== tok) return;
    press.v = 7; await stage.wait(0.1);
    await stage.tween(0.3, (t) => { if (my !== tok) return; mini.position.lerpVectors(to, from, t * t); mini.scale.setScalar(1 - smooth(t * 1.5 - 0.5) * 0.98); }, (t) => t); if (my === tok) mini.visible = false;
  }
  const press = spring(0, 420, 15), within = (x, y, r, gap) => x > r.x + gap && y > r.y + gap && x < r.x + r.w - gap && y < r.y + r.h - gap;
  const inCard = () => { const x = (stage.pointer.x + 1) / 2 * stage.w, y = (1 - stage.pointer.y) / 2 * stage.h; return within(x, y, card, 24) && !words.some((r) => within(x, y, r, -8)) ? [x, y] : null; };
  // "let me pick the spot": eight places in turn, each moved as little as it takes to be clear of the words, MERGED, the stamp and
  // the marks that are there already. Everything is a convex outline in px.
  const spots = [[0.5, 0.15], [0.62, 0.84], [0.47, 0.88], [0.66, 0.13], [0.55, 0.72], [0.78, 0.9], [0.8, 0.1], [0.45, 0.68]], low = [[0.16, 0.95], [0.17, 0.85], [0.38, 0.965], [0.87, 0.545], [0.15, 0.755], [0.36, 0.8], [0.9, 0.66], [0.62, 0.74]]; let nSpot = 0;
  const turned = (x, y, w, h, a) => [[-1, -1], [1, -1], [1, 1], [-1, 1]].map(([i, j]) => { const u = (i * w) / 2, v = (j * h) / 2; return [x + u * Math.cos(a) - v * Math.sin(a), y + u * Math.sin(a) + v * Math.cos(a)]; });
  const hull = (points) => { const p = [...points].sort((a, b) => a[0] - b[0] || a[1] - b[1]), half = (list) => { const o = []; for (const q of list) { while (o.length > 1 && (o.at(-1)[0] - o.at(-2)[0]) * (q[1] - o.at(-2)[1]) - (o.at(-1)[1] - o.at(-2)[1]) * (q[0] - o.at(-2)[0]) <= 0) o.pop(); o.push(q); } return o.slice(0, -1); }; return [...half(p), ...half(p.reverse())]; };
  const boxed = (o) => { const xs = o.map((p) => p[0]), ys = o.map((p) => p[1]); return { o, x0: Math.min(...xs), x1: Math.max(...xs), y0: Math.min(...ys), y1: Math.max(...ys) }; };
  /** Is there a gap of that many px between two outlines, seen along one of their sides? */
  const clear = (a, b, gap) => [a, b].some((s) => s.some((p, i) => { const q = s[(i + 1) % s.length], l = Math.hypot(q[0] - p[0], q[1] - p[1]) || 1, nx = (q[1] - p[1]) / l, ny = (p[0] - q[0]) / l, d = (o) => o.map((r) => r[0] * nx + r[1] * ny), m = d(a), n = d(b); return Math.min(...n) - Math.max(...m) > gap || Math.min(...m) - Math.max(...n) > gap; }));
  function lying() { // the stamp where it rests: its block, and its handle
    const q = (x, y, z) => { const p = stage.project(V(x, y, z).applyQuaternion(rest.q).add(rest.p)); return [p.x, p.y]; }, block = [], handle = []; camera.updateMatrixWorld();
    for (const x of [-1, 1]) for (const y of [0, 1.24]) for (const z of [-1, 1]) block.push(q((x * (BW + 0.12)) / 2, y, (z * (BD + 0.12)) / 2)); for (const [r, y] of [[0.62, 1.2], [0.62, 3.0], [0.8, 3.7], [0.56, 4.26], [0.1, 4.44]]) for (let a = 0; a < 6.28; a += 0.52) handle.push(q(Math.cos(a) * r, y, Math.sin(a) * r)); return [hull(block), hull(handle)];
  }
  function spot() {
    const [fx, fy] = (small ? low : spots)[nSpot++ % 8], w = MW * ppu, h = w * 0.375, X = card.x + card.w * fx, Y0 = card.y + card.h * fy, turn = turnOf(nMark);
    const solid = [...words.map((r) => turned(r.x + r.w / 2, r.y + r.h / 2, r.w, r.h, 0)), turned(mark.x + mark.w / 2, mark.y + mark.h / 2, mark.w, mark.h, -TILT), ...lying()].map(boxed), others = marks.slice(marks.length < 8 ? 0 : 1).map((m) => boxed(turned(card.x + m.x * card.w, card.y + m.y * card.h, w, h, m.turn * Math.PI / 180)));
    const free = []; for (let y = card.y + h; y <= card.y + card.h - h; y += 8) for (let x = Math.max(card.x, 0) + w * 0.62; x <= card.x + card.w - w * 0.62; x += 8) free.push([x, y, (x - X) ** 2 + (y - Y0) ** 2]); free.sort((p, q) => p[2] - q[2]);
    // Most things are far away: the boxes around them say so, and quickly.
    const ways = [turn, 0, -turn].map((deg) => ({ deg, own: boxed(turned(0, 0, w, h, deg * Math.PI / 180)) }));
    const off = ({ own }, [x, y], things, gap) => things.every((t) => x + own.x1 + gap < t.x0 || x + own.x0 - gap > t.x1 || y + own.y1 + gap < t.y0 || y + own.y0 - gap > t.y1 || clear(own.o.map((q) => [q[0] + x, q[1] + y]), t.o, gap));
    const p = free.find((p) => off(ways[0], p, others, 8) && off(ways[0], p, solid, 8)); if (p) return [p[0], p[1], turn];
    // On a full card they may lie closer, or turned another way, but never over what was there from the start.
    for (const o of ways) o.places = free.filter((p) => off(o, p, solid, 8));
    for (const gap of [8, 3]) for (const o of ways) { const p = o.places.find((p) => off(o, p, others, gap)); if (p) return [p[0], p[1], o.deg]; }
    // One over another is the last resort: where it hides the least.
    let best = [X, Y0, turn], most = 0; for (const [x, y] of ways[0].places) { const d = Math.min(...others.map((t) => Math.hypot(x - (t.x0 + t.x1) / 2, (y - (t.y0 + t.y1) / 2) * 2.4))); if (d > most) { most = d; best = [x, y, turn]; } } return best;
  }

  async function thump() {
    if (state !== 'rest') return; state = 'busy'; stage.tell('busy', 1);
    if (!reduced) {
      stage.tween(0.3, (t) => mist(1 - t)); const round = small ? 1 : 0;
      await stage.tween(0.62, (t) => { see(Math.min(1, t * 1.8) * round); setPose(rest, air, t, small ? 0.25 : 1.1); });
      await stage.wait(0.07);
      await stage.tween(0.13, (t) => { st.position.y = lerp(air.p.y, 0, t); }, (t) => t * t * t);
      lean.v = 9; mist(1); stage.tween(0.22, (t) => { const d = (3 / ppu) * (t < 0.5 ? t : 1 - t) * 2; put(ink, over.p.x + d, over.p.z + d, BW * (1 + 0.02 * Math.max(0, 1 - t * 2)), TILT); }, (t) => t);
      await stage.wait(0.3);
      await stage.tween(0.3, (t) => { st.position.y = air.p.y * t; }, ease.out);
      await stage.tween(0.66, (t) => { see(Math.min(1, (1 - t) * 1.8) * round); setPose(air, rest, t, small ? 0.2 : 0.7); });
      hover.v = -3;
    }
    mist(1); state = 'rest'; stage.tell('busy', 0);
  }

  for (const m of JSON.parse(stage.get('marks', '') || '[]')) { leave(m); nMark = Math.max(nMark, marks.length); await stage.rest(); }
  stage.tell('busy', 0); stage.onResize(fit); await stage.rest();
  stage.ended = new AbortController(); stage.ended.signal.addEventListener('abort', () => { for (const s of [merged, ...WORDS]) s.t.dispose(); });
  stage.onSet((name) => { if (name === 'thump') thump(); else if (name === 'dab') dab(...spot()); else if (['card', 'corner', 'narrow', 'over', 'aside'].includes(name)) fitted = false; });
  stage.onTap(() => { if (stage.pick([st])) return thump(); const p = inCard(); if (p) dab(...p); });
  stage.onHover(() => { const on = stage.pointer.inside && !!stage.pick([st]); stage.tell('cursor', on ? 'pointer' : stage.pointer.inside && inCard() ? 'crosshair' : 'default'); hover.to = on ? 1 : 0; });
  stage.onEnter(() => { if (stage.get('stamped')) return; stage.keep('stamped', 1); thump(); });

  stage.onFrame((dt, time) => {
    if (!fitted) fit(stage.w, stage.h);
    const l = lean.step(dt); top.position.y = -Math.max(-0.02, Math.min(0.1, l * 0.3)); const hv = hover.step(dt);
    if (state === 'rest') { st.position.copy(rest.p); st.position.y += Math.max(0, hv) * 0.25; st.quaternion.copy(rest.q); st.rotateY(Math.sin(time * 0.9) * 0.012 + stage.pointer.sx * 0.05); }
    if (mini.visible) { const q = Math.max(0, press.step(dt)); mini.scale.y = mini.scale.x * (1 - Math.min(0.35, q * 1.6)); }
    const y = st.position.y, up = state === 'rest' ? 0.7 : 1; soft.position.x = st.position.x; soft.position.z = st.position.z; soft.scale.set(7.4, 4.2, 1); soft.material.opacity = 0.22 * up / (1 + y * 0.5);
  });
}

/* ================= the rubber duck ================= */
// For rubber-duck debugging. It listens, and it asks the page's three questions. That is all it does.
export async function duck(stage, K) {
  const { THREE, C, mat, ball, mesh, blob, studio, spring, clamp, lerp, damp, smooth, places, reduced } = K;
  const { scene, camera } = stage, V = (x, y, z) => new THREE.Vector3(x, y, z);

  studio(stage, { area: 9.5, floor: 0, shade: '#06103F', opacity: 0.42, key: 2.3, env: 0.5, fill: 0.5, blur: 12, from: [-5, 8, 5.5] });

  /* ---------- the duck: one skin over two bones, so the neck bends without a joint ---------- */
  const rig = new THREE.Group(), body = new THREE.Group(); scene.add(rig); rig.add(body);
  const HEAD = V(0, 2.3, 0.55), root = new THREE.Bone(), neck = new THREE.Bone(); neck.position.copy(HEAD); root.add(neck);
  const { body: geo, upper, lower } = duckParts(true); {
    const p = geo.attributes.position, si = new Uint16Array(p.count * 4), sw = new Float32Array(p.count * 4);
    for (let i = 0; i < p.count; i++) { const w = smooth((p.getY(i) - 1.85) / 0.95) * smooth((p.getZ(i) + 1.15) / 0.75); si[i * 4 + 1] = 1; sw[i * 4] = 1 - w; sw[i * 4 + 1] = w; }
    geo.setAttribute('skinIndex', new THREE.BufferAttribute(si, 4)); geo.setAttribute('skinWeight', new THREE.BufferAttribute(sw, 4));
  }
  const rubber = new THREE.MeshPhysicalMaterial({ vertexColors: true, roughness: 0.42, specularIntensity: 0.5, clearcoat: 1, clearcoatRoughness: 0.07, emissive: '#FF8A00', emissiveIntensity: 0.13 }); // light gets into soft vinyl: its shadows are warm
  const skin = new THREE.SkinnedMesh(geo, rubber); skin.castShadow = skin.receiveShadow = true; skin.frustumCulled = false; skin.add(root); body.add(skin); skin.updateMatrixWorld(true); skin.bind(new THREE.Skeleton([root, neck]));
  stage.ended = new AbortController(); stage.ended.signal.addEventListener('abort', () => skin.skeleton.dispose());
  await stage.rest();
  const horn = new THREE.MeshPhysicalMaterial({ vertexColors: true, roughness: 0.4, specularIntensity: 0.5, clearcoat: 1, clearcoatRoughness: 0.1 }), DARK = mat.plastic('#101116', { roughness: 0.14, clearcoat: 1 });
  const face = new THREE.Group(), jaw = new THREE.Group(); face.position.copy(HEAD).negate(); neck.add(face);      // the face is modelled in the duck's own space
  jaw.position.set(...JAW); face.add(mesh(upper, horn), jaw); jaw.add(mesh(lower, horn, { at: JAW.map((a) => -a) }));
  const throat = ball(1, mat.matte('#6E140C'), { at: [0, 2.83, 1.62], cast: false }); throat.scale.set(0.36, 0.13, 0.36); face.add(throat);   // what is seen between the two when it quacks
  const eyes = [-1, 1].map((s) => {
    const e = new THREE.Group(), at = V(s * EYE[0], EYE[1], EYE[2]); e.position.copy(at); e.lookAt(at.clone().add(V(s * 0.46, 0.2, 1)));
    const b = ball(1, DARK, { cast: false, seg: 32 }); b.scale.set(...EYE_SIZE); e.add(b);
    for (const [r, x, y] of [[0.062, 0.05, 0.11], [0.026, -0.055, -0.115]]) { const [a, c, d] = EYE_SIZE, z = d * Math.sqrt(1 - (x / a) ** 2 - (y / c) ** 2), g = ball(r, mat.glow('#ffffff'), { cast: false, receive: false, at: [x, y, z] }); g.quaternion.setFromUnitVectors(V(0, 0, 1), V(x / a / a, y / c / c, z / d / d).normalize()); g.scale.set(1, 1.15, 0.2); e.add(g); }
    face.add(e); return e;
  });
  // The squeak, drawn: three strokes that jump off the beak.
  const lines = [-1, 0, 1].map((i) => { const g = new THREE.Group(), m = mesh(new THREE.CapsuleGeometry(0.045, 0.22, 6, 14), mat.glow('#ffffff'), { cast: false, receive: false, rot: [Math.PI / 2, 0, 0] }); g.add(m); g.position.set(0, 2.96, 1.95); g.rotation.set(i * 0.5 - 0.05, i * 0.16, 0, 'YXZ'); g.visible = false; face.add(g); return { g, m }; });
  const foot = blob(4.3, 4.9, 0.62, '#040B33'); foot.position.y = 0.004; rig.add(foot);
  // What the pointer can touch: rough eggs, so a tap doesn't have to test every triangle.
  const ghost = new THREE.MeshBasicMaterial({ visible: false }), hits = [[0, 1.2, -0.2, 1.5, 1.2, 1.95], [0, 3.1, 0.65, 1.15, 1.1, 1.15], [0, 2.85, 1.75, 0.65, 0.35, 0.7]].map(([x, y, z, a, b, c]) => { const m = new THREE.Mesh(new THREE.SphereGeometry(1, 16, 12), ghost); m.position.set(x, y, z); m.scale.set(a, b, c); body.add(m); return m; });

  /* ---------- asking ---------- */
  let at = +stage.get('ask', 0), squeak = 9, tilt = at % 2 ? -1 : 1, hold = 2.4, blink = 2, shut = 0, look = null, lookT = 0, down = false;
  const squash = spring(1, 330, 11), roll = spring(0, 60, 9), yaw = spring(0, 70, 11), nod = spring(0, 90, 11), turn = spring(0, 60, 10), gape = spring(0, 420, 24); let said = 9;
  const small = () => stage.vw <= 860;
  function ask(i) { said = 0; at = i; tilt = i % 2 ? -1 : 1; hold = 3.4; yaw.v -= 2.2; look = null; }
  const poke = (v = 6.5) => { squash.v -= v; squeak = 0; nod.v += 5; shut = 0.22; aimed = false; };
  let words = [], fan = null, aimed = false, fitted = false;
  stage.onSet((name, v) => {
    if (name === 'ask') ask(+v); else if (name === 'poke') poke(); else if (name === 'words' || name === 'over') fitted = false;
    // It turns to whatever you are reading.
    else if (name === 'look') { if (+v >= 0) { look = +v; lookT = look === 3 ? 1.6 : 2.6; } else if (look !== 3) lookT = Math.min(lookT, 0.9); }
  });
  const over = () => !!stage.pick(hits);
  stage.onHover(() => { stage.tell('cursor', stage.pointer.inside && over() ? 'pointer' : 'default'); });
  stage.onTap(() => { if (over()) stage.emit('squeak', 1); });
  /**
   * Sends the three strokes to where there is nothing to read, and beside the duck, not onto her: a wide fan in front of the bill,
   * turned a little if that helps, and to the side where she looks at you, or else one that is closer together and nearer. The head
   * bounces meanwhile, so it is looked at anew each frame, and a stroke that is over words for all that isn't seen.
   */
  const fans = [[0.5, 0.66], [0.36, 0.6], [0.24, 0.52]], sides = [0, -0.35, -0.7, -1.05], tip = V(0, 0, 0), spot = new THREE.Matrix4(), angles = Array.from({ length: 12 }, (_, i) => (i - 3) / 10).sort((a, b) => Math.abs(a) - Math.abs(b));
  const spread = ({ mid, side, wide, near }, out) => lines.forEach(({ g, m }, k) => { m.position.z = near + out; g.rotation.set(mid + (k - 1) * wide - 0.05, side + (k - 1) * 0.16, 0, 'YXZ'); g.updateMatrixWorld(); });
  /** How one of those eggs looks from here, moving with her body or her face: the middle and the radii of an oval, in px. */
  function oval(egg, on) {
    spot.multiplyMatrices(on.matrixWorld, egg.matrix); const seen = (x, y, z) => stage.project(tip.set(x, y, z).applyMatrix4(spot)), o = { rx: 1, ry: 1 }, c = seen(0, 0, 0);
    for (const at of [[1, 0, 0], [0, 1, 0], [0, 0, 1]]) { const q = seen(...at); o.rx = Math.hypot(o.rx, q.x - c.x); o.ry = Math.hypot(o.ry, q.y - c.y); } return { ...o, ...c };
  }
  const free = ({ g, m }, her) => [-0.16, 0, 0.16].every((z) => { const p = stage.project(tip.set(0, 0, m.position.z + z).applyMatrix4(g.matrixWorld)); return her.every((o) => Math.hypot((p.x - o.x) / o.rx, (p.y - o.y) / o.ry) > 1.05) && !words.some((r) => p.x > r.x - 11 && p.y > r.y - 11 && p.x < r.x + r.w + 11 && p.y < r.y + r.h + 11); });
  function aim3(dt, out) {
    face.updateWorldMatrix(true, false); const her = hits.map((egg, i) => oval(egg, i ? face : body)), seen = (f) => { spread(f, out); return lines.filter((l) => free(l, her)).length; };
    let n = aimed ? seen(fan) : -1; aimed = true;
    if (n < 3) find: for (const [wide, near] of fans) for (const side of sides) for (const mid of angles) { const f = { mid, side, wide, near }, k = seen(f); if (k > n) { n = k; fan = f; } if (n === 3) break find; }
    spread(fan, out); for (const l of lines) l.room = free(l, her) ? damp(l.room ?? 1, 1, 30, dt) : 0;
  }

  /* ---------- framing ---------- */
  const aim = V(0, 2, 0), dir = V(0, 0, 1); let dist = 16, base = -0.62;
  function fit(w, wh) {
    // The picture may start above the window onto it, by as much as `over` says.
    fitted = true; aimed = false; words = places(stage.get('words')); const lost = +stage.get('over', 0), h = wh + lost, tan = Math.tan(THREE.MathUtils.degToRad(camera.fov / 2)), a = w / h;
    camera.aspect = a; dist = 5.5 / (2 * tan); aim.set(0, 2.08, 0); aim.x = -(w - 0.5 * stage.vw) * 0.5 * (5.5 / h) - 0.22 - 0.26 * clamp((1440 - stage.vw) / 340); base = small() ? -0.36 : -0.5;
    if (small()) { const k = h / (h - 44); dist = Math.max((5.35 * k) / (2 * tan), 4.2 / (2 * tan * a)); aim.set(0.12, 2.28 - 0.145 * k, 0); }
    camera.setViewOffset(w, h, 0, lost, w, wh);
  }
  stage.onResize(fit);

  stage.onFrame((dt, time) => {
    if (!fitted) fit(stage.w, stage.h);
    const px = stage.pointer.sx, py = stage.pointer.sy, el = 0.2 - py * 0.05, az = px * 0.1;
    dir.set(Math.sin(az) * Math.cos(el), Math.sin(el), Math.cos(az) * Math.cos(el)); camera.position.copy(aim).addScaledVector(dir, dist); camera.lookAt(aim);
    // Held down, it stays squashed until you let go.
    const p = stage.pointer.down; if (p && !down) down = over(); else if (!p) down = false;
    squash.to = down ? 0.74 : 1; let s = clamp(squash.step(dt), 0.5, 1.3); if (s > 1 && small()) s = 1 + (s - 1) * 0.3; // no room over its head there
    const b = 1 + Math.sin(time * 1.7) * 0.008, w = 1 / Math.sqrt(s);
    body.scale.set(w, s * b, w); foot.scale.set(w, w, 1);
    // Listening: the head goes over to one side, stays there, then to the other.
    hold -= dt; if (hold < 0) { tilt = -tilt; hold = 3.2 + ((time * 3.7) % 2.4); }
    if (lookT > 0) lookT -= dt; else look = null;
    const inside = stage.pointer.inside; let ty = -0.1, tx = 0.02;
    if (look !== null) { ty = -0.34; tx = [-0.2, -0.02, 0.16, 0.3][look]; } else if (inside) { ty = px * 0.42; tx = -py * 0.26; } else { ty = -0.24; tx = [-0.1, 0, 0.1][at]; }
    roll.to = tilt * (look !== null ? 0.27 : 0.2); yaw.to = ty; nod.to = tx;
    neck.rotation.set(nod.step(dt), yaw.step(dt), roll.step(dt), 'YXZ'); neck.position.y = HEAD.y - (1 - s) * 0.5;
    turn.to = inside ? px * 0.12 : 0; rig.rotation.y = base + turn.step(dt); body.rotation.z = Math.sin(time * 0.8) * 0.008 - roll.x * 0.05;
    blink -= reduced ? 0 : dt; if (blink < 0) { blink = 2.2 + ((time * 5.3) % 2.6); shut = 0.12; } shut -= dt; const o = shut > 0 || down ? 0.1 : 1; for (const e of eyes) e.scale.y = damp(e.scale.y, o, 40, dt);
    // The bill: wide open on a squeak, ajar while it is held down and the air goes out, and twice a little when it asks.
    said += dt; gape.to = reduced ? 0 : squeak < 0.2 ? 0.46 : down ? 0.2 : said < 0.62 ? 0.17 * Math.max(0, Math.sin(said * 20.3)) : 0; jaw.rotation.x = clamp(gape.step(dt), 0, 0.52);
    squeak += dt; const on = squeak < 0.42 && !reduced, t = squeak / 0.42, k = Math.sin(Math.min(1, t * 1.15) * Math.PI);
    if (on) aim3(dt, K.ease.out(t) * 0.34);
    for (const l of lines) { l.g.visible = on && l.room > 0; l.m.scale.set(1, Math.max(0.01, k * (l.room ?? 1)), 1); }
  });
}
