// The Story chapter: a staircase that turns back on itself, one flight for each year. A small ball climbs it one step at a time,
// as far as the reader has got in the words beside it.
//
// The page sets on "story":
//   read      0..7: how far the reader is. 0 at the quote, 1 to 7 at rest on a landing, and in between on the way up
//   stand     "stacked,column,shown": 1 where the window is over the words, 0 where they stand beside the tower. Then the right
//             edge of their column, in px from the window's left, and how much of the window shows before the page is scrolled on
//   heading   "x,y,w,h x,y,w,h ...": each of the heading's lines, in px from the chapter's top left. It is behind the 3D, and
//             the tower keeps clear of it. "" where it isn't in the window
//   press     "trip" | "door" | "1".."7" | "window,1".."window,4": what the page's keys do. A number is a landing's toy, a
//             window's that of its wall
//   next      "1".."7": the toy that acts: at once if its landing is being read, or as soon as he has climbed there
//   catch     1 each time the key that lies over Pip is pressed
//   laid      "" when the page starts anew. Else it is the scene's own: the crane has laid its step
// The page hears from "story":
//   stop      "1".."7"       a wall or a landing was tapped, and the page should go there
//   fell      ""             he took two steps at a time, and lies there
//   window    "1".."4"       a window was opened, by its wall. StoryCopy has the words
//   me        ""             the climber was tapped
//   windows   "x,y,w,h ..."  where the four windows are at this stop, for the page's keys, in px; "0,0,0,0" for one out of sight
//   cursor    "pointer" | "default"
//   pip       as in top.js
import { mergeGeometries, toCreasedNormals } from '../three/BufferGeometryUtils.js';
import { RoundedBoxGeometry } from '../three/RoundedBoxGeometry.js';
import { robot } from './robot.js';

/* ---------- the staircase in numbers ---------- */
const D = 1.5, H = 2.4, FX = 1.65, LX = 3.85, GROUND = -0.95, T = 0.11, SLAB = 0.28;
const YEARS = ['2022', '2023', '2024', '2025', '2026'];
const dir = (m) => (m % 2 ? -1 : 1), zc = (m) => -m * D;
const MID = { 3: true, 4: true }; // years with two landings
// Openings cut right through the walls, as [x, foot, width, height]: the door, and a shuttered window above each year.
const DOOR = [-3.02, 0.02, 0.78, 1.46], WINDOWS = [null, [-2.75, 3.4, 0.62, 0.9], [2.75, 5.8, 0.62, 0.9], [-2.75, 8.2, 0.62, 0.9], [2.75, 10.6, 0.62, 0.9]];
/** How far the tower keeps from the words at its left, and over how many px it makes way for a line that comes near. */
const GAP = 24, SOFT = 48;

export default async function (stage, K) {
  const { THREE, C, mat, mesh, plate, cyl, tube, decal, blob, canvasTex, spring, clamp, lerp, smooth, damp, FONT } = K;
  const { scene, camera } = stage, reduced = stage.reduced, V = (x, y, z) => new THREE.Vector3(x, y, z);
  const P = mat.plastic;
  const M = {
    white: P('#FBFBF8'), ink: P(C.ink, { roughness: 0.36 }), cobalt: P(C.cobalt), butter: P(C.butter), pink: P(C.pink), lilac: P(C.lilac), persimmon: P(C.persimmon), sky: P(C.sky),
    steel: mat.metal('#C9CDD2'), rubber: mat.rubber(),
  };
  const WALL = [M.cobalt, M.butter, M.pink, M.lilac, M.cobalt];

  /* ---------- tools ---------- */
  // The kit's box, ball, puck and pill, with only as many facets as their size needs.
  const box = (w, h, d, r, m, o) => mesh(r <= 0.012 ? new THREE.BoxGeometry(w, h, d) : new RoundedBoxGeometry(w, h, d, Math.max(w, h, d) * r > 0.12 ? 4 : r > 0.035 ? 2 : 1, Math.min(r, w / 2, h / 2, d / 2)), m, o);
  const ball = (r, m, o) => mesh(new THREE.SphereGeometry(r, r < 0.12 ? 14 : r < 0.25 ? 22 : 36, r < 0.12 ? 9 : r < 0.25 ? 14 : 24), m, o);
  const puck = (r, h, e, m, o = {}) => {
    const p = [new THREE.Vector2(0, -h / 2)], n = r < 0.2 ? 2 : 4;
    for (const s of [-1, 1]) for (let i = 0; i <= n; i++) { const a = ((s < 0 ? i - n : i) / n) * Math.PI / 2; p.push(new THREE.Vector2(r - e + Math.cos(a) * e, s * (h / 2 - e) + Math.sin(a) * e)); }
    p.push(new THREE.Vector2(0, h / 2)); return mesh(new THREE.LatheGeometry(p, o.seg ?? (r < 0.08 ? 10 : r < 0.2 ? 18 : 36)), m, o);
  };
  /** Turned on a lathe: a soft line through these few points, from the lowest to the highest. */
  const turned = (pts, m, seg = 40) => mesh(new THREE.LatheGeometry(new THREE.SplineCurve(pts.map(([x, y]) => new THREE.Vector2(x, y))).getPoints(pts.length * 4).map((p) => p.setX(Math.max(0, p.x))), seg), m);
  const slab = (w, d, t, r, m, o = {}) => {
    const b = o.bevel ?? 0.02, g = new THREE.ExtrudeGeometry(K.rrect(w - b * 2, d - b * 2, r - b), { depth: t - b * 2, bevelEnabled: true, bevelThickness: b, bevelSize: b, bevelSegments: b > 0.03 ? 3 : 2, curveSegments: r > 0.12 ? 7 : 5 });
    return mesh(g.translate(0, 0, b - t / 2).rotateX(-Math.PI / 2), m, o);
  };
  const pill = (r, len, m, o) => mesh(new THREE.CapsuleGeometry(r, len, r < 0.06 ? 3 : 5, r < 0.06 ? 10 : 16), m, o);
  const still = (o) => o.traverse((m) => { m.castShadow = false; });
  const group = (...kids) => { const g = new THREE.Group(); if (kids.length) g.add(...kids); return g; };
  // All plain parts are painted from these two, with their colour in the vertices.
  const PAINT = new THREE.MeshPhysicalMaterial({ vertexColors: true, roughness: 0.42, clearcoat: 0.55, clearcoatRoughness: 0.22 }), STEEL = new THREE.MeshStandardMaterial({ vertexColors: true, metalness: 1, roughness: 0.28 });
  /** Joins the plain meshes under `root`, so a detailed part costs one or two draws. The variance shadow map also draws
   *  everything that receives shadows, so parts that don't cast don't receive either, unless asked to. */
  function bake(root) { const b = baking(root); let r; do r = b.next(); while (!r.done); return r.value; }
  /** The same for something big, with a rest whenever one is due. */
  async function bakeSlowly(root) { const b = baking(root, true); for (;;) { const r = b.next(); if (r.done) return r.value; await stage.rest(); } }
  function* baking(root, quietReceive = false) {
    root.updateMatrixWorld(true);
    const inv = root.matrixWorld.clone().invert(), by = new Map(), keep = [];
    root.traverse((o) => { if (!o.isMesh) return; if (o.material.map || o.material.transparent || o.userData.keep) { keep.push(o); return; } const k = `${o.material.metalness > 0.5}${o.castShadow}`; if (!by.has(k)) by.set(k, []); by.get(k).push(o); });
    const out = new THREE.Group(); out.position.copy(root.position); out.quaternion.copy(root.quaternion); out.scale.copy(root.scale);
    for (const list of by.values()) {
      const parts = [];
      for (const o of list) {
        const g = o.geometry.index ? o.geometry.toNonIndexed() : o.geometry.clone(), n = g.attributes.position.count, c = o.material.color, rgb = new Float32Array(n * 3);
        for (const k of Object.keys(g.attributes)) if (k !== 'position' && k !== 'normal') g.deleteAttribute(k);
        for (let i = 0; i < n * 3; i += 3) { rgb[i] = c.r; rgb[i + 1] = c.g; rgb[i + 2] = c.b; }
        g.setAttribute('color', new THREE.BufferAttribute(rgb, 3)); parts.push(g.applyMatrix4(new THREE.Matrix4().multiplyMatrices(inv, o.matrixWorld))); yield;
      }
      const m = mesh(mergeGeometries(parts), list[0].material.metalness > 0.5 ? STEEL : PAINT); m.castShadow = list[0].castShadow; m.receiveShadow = m.castShadow || quietReceive; out.add(m);
    }
    for (const o of keep) { const x = new THREE.Matrix4().multiplyMatrices(inv, o.matrixWorld); o.removeFromParent(); x.decompose(o.position, o.quaternion, o.scale); out.add(o); }
    return out;
  }

  /* Moulded letters: trace a glyph drawn on a canvas and extrude its outline. */
  const PX = 150, glyphs = new Map(), gc = document.createElement('canvas').getContext('2d', { willReadFrequently: true });
  const FONTPX = `400 ${PX}px ${FONT.display}`;
  // Smoothed pixels leave a tiny edge across every sharp corner. Put the corner back, or the bevel would turn inside out there.
  function corners(p) {
    for (let i = 0; i < p.length && p.length > 4; i++) {
      const n = p.length, a = p[(i + n - 1) % n], b = p[i], c = p[(i + 1) % n], d = p[(i + 2) % n]; if (b.distanceTo(c) >= 3.4) continue;
      const ux = b.x - a.x, uy = b.y - a.y, vx = c.x - d.x, vy = c.y - d.y, q = ux * vy - uy * vx, t = q && ((c.x - b.x) * vy - (c.y - b.y) * vx) / q, x = b.x + ux * t, y = b.y + uy * t;
      p[i] = Math.abs(q) > 0.3 * Math.hypot(ux, uy) * Math.hypot(vx, vy) && Math.hypot(x - b.x, y - b.y) < 5 ? new THREE.Vector2(x, y) : new THREE.Vector2((b.x + c.x) / 2, (b.y + c.y) / 2);
      p.splice((i + 1) % n, 1); i = -1;
    }
    return p;
  }
  function glyph(ch) {
    if (glyphs.has(ch)) return glyphs.get(ch);
    gc.font = FONTPX; const adv = gc.measureText(ch).width, w = Math.ceil(adv) + 24, h = Math.ceil(PX * 1.3), base = PX;
    gc.canvas.width = w; gc.canvas.height = h; gc.font = FONTPX; gc.fillText(ch, 12, base);
    const px = gc.getImageData(0, 0, w, h).data, v = (x, y) => px[(y * w + x) * 4 + 3] / 255 - 0.5, next = new Map(), at = new Map();
    const edge = (x, y, down) => { const id = 2 * (y * w + x) + down; if (!at.has(id)) { const a = v(x, y), b = down ? v(x, y + 1) : v(x + 1, y), t = a / (a - b); at.set(id, [down ? x : x + t, down ? y + t : y]); } return id; };
    const LINKS = { 1: 'LT', 2: 'TR', 4: 'RB', 8: 'BL', 3: 'LR', 6: 'TB', 12: 'RL', 9: 'BT', 7: 'LB', 11: 'BR', 13: 'RT', 14: 'TL', 5: 'LTRB', 10: 'TRBL' };
    for (let y = 0; y < h - 1; y++) for (let x = 0; x < w - 1; x++) {
      const s = LINKS[(v(x, y) > 0) + (v(x + 1, y) > 0) * 2 + (v(x + 1, y + 1) > 0) * 4 + (v(x, y + 1) > 0) * 8]; if (!s) continue;
      const E = { L: () => edge(x, y, 1), R: () => edge(x + 1, y, 1), T: () => edge(x, y, 0), B: () => edge(x, y + 1, 0) };
      for (let i = 0; i < s.length; i += 2) next.set(E[s[i]](), E[s[i + 1]]());
    }
    const loops = [];
    while (next.size) { const loop = []; let id = next.keys().next().value; while (next.has(id)) { loop.push(at.get(id)); const n = next.get(id); next.delete(id); id = n; } if (loop.length > 8) loops.push(loop); }
    const thin = (p, eps) => { // Ramer-Douglas-Peucker
      if (p.length < 3) return p; const [ax, ay] = p[0], [bx, by] = p.at(-1), L = Math.hypot(bx - ax, by - ay) || 1e-6; let far = 0, at_ = 0;
      for (let i = 1; i < p.length - 1; i++) { const d = Math.abs((bx - ax) * (ay - p[i][1]) - (ax - p[i][0]) * (by - ay)) / L; if (d > far) { far = d; at_ = i; } }
      return far < eps ? [p[0], p.at(-1)] : [...thin(p.slice(0, at_ + 1), eps).slice(0, -1), ...thin(p.slice(at_), eps)];
    };
    // At most 50 points a loop is finer than the eye can tell.
    const flat = loops.map((l) => { const half = l.length >> 1; let q, eps = 0.26; do { q = [...thin(l.slice(0, half + 1), eps).slice(0, -1), ...thin([...l.slice(half), l[0]], eps).slice(0, -1)]; eps *= 1.25; } while (q.length > 50); return corners(q.map(([x, y]) => new THREE.Vector2(x - 12, base - y))); });
    const outer = flat.filter((l) => THREE.ShapeUtils.area(l) > 0), holes = flat.filter((l) => THREE.ShapeUtils.area(l) <= 0);
    const inside = (p, poly) => { let c = false; for (let i = 0, j = poly.length - 1; i < poly.length; j = i++) if ((poly[i].y > p.y) !== (poly[j].y > p.y) && p.x < ((poly[j].x - poly[i].x) * (p.y - poly[i].y)) / (poly[j].y - poly[i].y) + poly[i].x) c = !c; return c; };
    const r = { adv, shapes: outer.map((o) => ({ o, holes: holes.filter((q) => inside(q[0], o)) })) }; glyphs.set(ch, r); return r;
  }
  gc.font = FONTPX; const CAP = gc.measureText('H').actualBoundingBoxAscent;
  /** Letters `size` tall and `depth` thick, facing +z, centred, back at z = 0. */
  function letters(text, { size, depth = 0.12, bevel = 0.02, material, track = 0 }) {
    const k = size / CAP, fine = (p) => (size > 0.2 ? K.traced(p, size > 0.5 ? 0.13 : 0.24) : p); let x = 0; const shapes = [];
    for (const ch of text) { const g = glyph(ch), move = (p) => new THREE.Vector2((p.x + x) * k, p.y * k); for (const { o, holes } of g.shapes) { const s = new THREE.Shape(fine(o).map(move)); s.holes = holes.map((q) => new THREE.Path(fine(q).map(move))); shapes.push(s); } x += g.adv + track * PX; }
    const g = new THREE.ExtrudeGeometry(shapes, { depth: depth - bevel, bevelEnabled: true, bevelThickness: bevel, bevelSize: bevel, bevelOffset: -bevel, bevelSegments: size > 0.5 ? 2 : 1, curveSegments: 1 });
    g.computeBoundingBox(); const b = g.boundingBox; g.translate(-(b.min.x + b.max.x) / 2, -(b.min.y + b.max.y) / 2, 0);
    const m = mesh(toCreasedNormals(g, 0.36), material, { cast: false }); m.userData.w = b.max.x - b.min.x; return m;
  }

  // The first letter in a font takes a browser as long as all the others together, so nothing else is in its slice.
  gc.fillText('0', 0, 0); await stage.rest();
  for (const ch of '023456C+LPUGDSVegito') { glyph(ch); await stage.rest(); }

  /* ---------- the tower ---------- */
  const tower = group(), path = [], stops = [], walls = [];
  const step = (x, y, z) => path.push(V(x, y, z));
  const bolt = (x, y, z, side) => { tower.add(puck(0.06, 0.05, 0.018, M.steel, { at: [x, y, z], rot: side ? [0, 0, Math.PI / 2] : [Math.PI / 2, 0, 0], cast: false })); };

  for (let m = 0; m < 5; m++) {
    const d = dir(m), y0 = m * H, z = zc(m), mid = MID[m];
    // Treads: [centre x, width, height above the flight's foot, isMid]
    const run = mid ? [[-1.425, 0.45, 0.4], [-0.975, 0.45, 0.8], [0, 1.5, 1.2, true], [0.975, 0.45, 1.6], [1.425, 0.45, 2]] : [0, 1, 2, 3, 4].map((i) => [-FX + 0.33 + i * 0.66, 0.66, 0.4 * (i + 1)]);
    // The coloured body, solid down to the ground.
    const s = new THREE.Shape(), q = (x, y) => s.lineTo(d * x, y);
    s.moveTo(d * -LX, GROUND); q(-LX, y0 - SLAB + 0.02); q(-FX, y0 - SLAB + 0.02);
    for (const [cx, w, h, isMid] of run) { const top = y0 + h - (isMid ? SLAB : T) + 0.01; q(cx - w / 2, top); q(cx + w / 2, top); }
    q(FX, y0 + H - SLAB + 0.02); q(LX, y0 + H - SLAB + 0.02); q(LX, GROUND);
    walls.push(new THREE.ExtrudeGeometry(s.clone(), { depth: D, bevelEnabled: false }).translate(0, 0, z - D / 2));
    if (m) s.holes.push(archPath(...WINDOWS[m])); if (m === 1) s.holes.push(archPath(...DOOR));
    const g = new THREE.ExtrudeGeometry(s, { depth: D - 0.05, bevelEnabled: true, bevelThickness: 0.025, bevelSize: 0.025, bevelOffset: -0.025, bevelSegments: 2, curveSegments: 9 });
    g.translate(0, 0, z - D / 2 + 0.025); tower.add(mesh(g, WALL[m]));
    for (const [cx, w, h, isMid] of run) {
      if (isMid) {
        tower.add(slab(1.62, D + 0.3, SLAB, 0.1, M.white, { at: [0, y0 + h - SLAB / 2, z + 0.12], bevel: 0.045 }), slab(2.7, 1.2, SLAB, 0.16, M.white, { at: [0, y0 + h - SLAB / 2 + 0.002, z + D / 2 + 0.6], bevel: 0.045 }));
        // Brackets carry the part of the landing that sticks out.
        for (const x of [-0.95, 0.95]) { const b = new THREE.Shape(); b.moveTo(0, 0); b.lineTo(0.85, 0); b.quadraticCurveTo(0.1, -0.06, 0, -0.5); const bg = new THREE.ExtrudeGeometry(b, { depth: 0.12, bevelEnabled: true, bevelThickness: 0.02, bevelSize: 0.02, bevelSegments: 2, curveSegments: 10 }); bg.rotateY(-Math.PI / 2); tower.add(mesh(bg, M.white, { at: [x + 0.06, y0 + h - SLAB, z + D / 2] })); }
      } else tower.add(new THREE.Mesh(brickGeo(w + 0.05, D + 0.06), M.white).translateX(d * cx - d * 0.025).translateY(y0 + h - T / 2).translateZ(z + 0.03));
    }
    // The year, moulded into the wall under its landing.
    const n = letters(YEARS[m], { size: [0.93, 0.98, 1.06, 1, 0.92][m], depth: 0.13, bevel: 0.024, material: m === 0 || m === 4 ? M.white : M.ink });
    n.position.set(m === 0 ? 3.55 - n.userData.w / 2 : m === 4 ? 3.66 - n.userData.w / 2 : d * ((m === 3 ? 3.66 : 3.55) - n.userData.w / 2), m === 0 ? -0.04 : m === 3 ? y0 - 0.2 : m === 4 ? y0 - 0.2 : y0 + 0.12, z + D / 2 - 0.01); tower.add(n);
    // Climbing order.
    if (m) step(-d * 1.98, y0, z + 0.08); else step(-2.3, 0, z + 0.05);
    for (const [cx, , h, isMid] of run) { if (isMid) { stops.push(path.length); step(-d * 0.84, y0 + h, z + 1.3); step(0, y0 + h, z - 0.18); } else step(d * cx, y0 + h, z + 0.12); }
    stops.push(path.length); step(d * 2.02, y0 + H, z + 0.12); await stage.rest();
  }
  stops.unshift(0);
  /** An arched outline standing on `y`. */
  function archPath(x, y, w, h) { const p = new THREE.Path(), r = w / 2; p.moveTo(x - r, y); p.lineTo(x + r, y); p.lineTo(x + r, y + h - r); p.absarc(x, y + h - r, r, 0, Math.PI, false); p.lineTo(x - r, y); return p; }
  function brickGeo(w, d) { const g = box(w, T, d, 0.045, M.white).geometry; return g; }
  // Landings: a thick white slab across two flights, with what happened there printed on its edge. Beside it is room to sit.
  const NAMES = ['', 'C++ at LPU', 'GDSC Android', 'SIH 2024', 'Zynetic intern', 'Now'];
  const edge = (text, x, y, z, fit = 1.72, size = 0.155) => { const p = decal(text, { width: 1, color: C.ink, px: 110, pad: 0.04 }), k = Math.min(fit, (size / 0.62) * 1.3 / p.geometry.parameters.height); p.scale.setScalar(k); p.position.set(x, y, z); tower.add(p); };
  tower.add(slab(LX - FX + 0.16, D + 0.12, SLAB, 0.16, M.white, { at: [-(LX + FX) / 2 - 0.02, -SLAB / 2, 0.03], bevel: 0.045 }));
  for (let k = 1; k <= 5; k++) {
    const side = dir(k - 1), y = k * H, z = (zc(k - 1) + zc(k)) / 2, x = side * ((LX + FX) / 2 + 0.03);
    tower.add(slab(LX - FX + 0.18, 2 * D + 0.14, SLAB, 0.16, M.white, { at: [x, y - SLAB / 2, z + 0.05], bevel: 0.045 }));
    edge(NAMES[k], k < 5 ? side * 2.9 : x, y - SLAB / 2, zc(k - 1) + D / 2 + 0.125, 1.5);
  }
  edge('First PR merged', -0.32, 3 * H + 1.2 - SLAB / 2, zc(3) + 1.957, 1.85); edge('Software Engineer', 0.32, 4 * H + 1.2 - SLAB / 2, zc(4) + 1.957, 1.85);
  await stage.rest();
  // Windows and bolts on the end walls, a door to climb out of, a plinth on feet.
  const win = (x, y, z) => {
    const f = arch(0.62, 1.0, 0.09, M.white), h = arch(0.44, 0.82, 0.05, M.ink), quiet = { cast: false }; f.castShadow = h.castShadow = false; f.position.set(x, y, z); h.position.set(x + 0.05, y + 0.02, z); f.rotation.y = h.rotation.y = Math.PI / 2;
    tower.add(f, h, box(0.05, 0.8, 0.05, 0.015, M.white, { at: [x + 0.08, y, z], ...quiet }), box(0.16, 0.08, 0.78, 0.03, M.white, { at: [x + 0.06, y - 0.54, z], ...quiet }));
  };
  function arch(w, h, t, m) { const s = new THREE.Shape(), r = w / 2; s.moveTo(-r, -h / 2); s.lineTo(r, -h / 2); s.lineTo(r, h / 2 - r); s.absarc(0, h / 2 - r, r, 0, Math.PI); s.lineTo(-r, -h / 2); const b = Math.min(0.02, t / 3); const g = new THREE.ExtrudeGeometry(s, { depth: t - b * 2, bevelEnabled: true, bevelThickness: b, bevelSize: b, bevelOffset: -b, bevelSegments: 1, curveSegments: 9 }); g.translate(0, 0, -t / 2 + b); return mesh(g, m); }
  for (const m of [0, 1]) win(LX + 0.01, 0.75, zc(m));
  for (const m of [2, 3]) { win(LX + 0.01, H + 1.15, zc(m)); win(LX + 0.01, 2 * H + 1, zc(m)); }
  win(LX + 0.01, 3 * H + 1.1, zc(4)); win(LX + 0.01, 4 * H + 0.95, zc(4));
  // Frames around the openings, a sill under each window, and something in the rooms that aren't his.
  const frame = ([x, y, w, h], b, foot) => { const out = archPath(x, y - foot, w + b * 2, h + b + foot).getPoints(10), o = foot ? new THREE.Shape(out) : new THREE.Shape([...out.slice(1), ...archPath(x, y, w, h).getPoints(10).slice(1).reverse()]); if (foot) o.holes.push(archPath(x, y, w, h)); return new THREE.ExtrudeGeometry(o, { depth: 0.06, bevelEnabled: true, bevelThickness: 0.02, bevelSize: 0.02, bevelOffset: -0.02, bevelSegments: 2, curveSegments: 9 }); };
  WINDOWS.forEach((o, m) => { if (!o) return; const z = zc(m) + D / 2; tower.add(mesh(frame(o, 0.1, 0.06), M.white, { at: [0, 0, z], cast: false }), box(1.02, 0.1, 0.24, 0.035, M.white, { at: [o[0], o[1] - 0.07, z + 0.1] })); });
  tower.add(mesh(frame(DOOR, 0.11, 0), M.white, { at: [0, 0, D * -0.5], cast: false }), slab(0.9, 0.46, 0.05, 0.08, M.ink, { at: [-3.02, 0.03, -0.26] }));
  { // A plant, some books, and a lamp.
    const [, , a, b, c] = WINDOWS, z = (m) => zc(m) + D / 2 - 0.16, quiet = { cast: false };
    tower.add(cyl(0.12, 0.085, 0.17, M.persimmon, { at: [a[0] - 0.08, a[1] + 0.1, z(2)], seg: 18, ...quiet })); for (const [r, l] of [[-0.55, 0.2], [0, 0.3], [0.5, 0.22]]) { const e = ball(0.09, M.cobalt, { at: [a[0] - 0.08 + Math.sin(r) * l, a[1] + 0.2 + Math.cos(r) * l, z(2)], rot: [0, 0, -r], ...quiet }); e.scale.set(0.55, 1.7, 0.5); tower.add(e); }
    [[0.09, 0.44, M.cobalt, 0], [0.07, 0.38, M.persimmon, 0], [0.1, 0.47, M.white, 0], [0.07, 0.36, M.pink, -0.24]].reduce((x, [w, h, m, r]) => { tower.add(box(w, h, 0.26, 0.015, m, { at: [b[0] - 0.22 + x + w / 2 - r * 0.4, b[1] + h / 2, z(3)], rot: [0, 0, -r], ...quiet })); return x + w + 0.012; }, 0);
    tower.add(cyl(0.016, 0.016, 0.34, M.white, { at: [c[0], c[1] + 0.18, z(4)], seg: 8, ...quiet }), cyl(0.09, 0.17, 0.2, M.persimmon, { at: [c[0], c[1] + 0.42, z(4)], seg: 20, ...quiet }), puck(0.1, 0.04, 0.015, M.white, { at: [c[0], c[1] + 0.02, z(4)], ...quiet }));
  }
  tower.add(slab(2 * LX + 0.9, 6 * D + 0.9, 0.34, 0.7, M.white, { at: [0, GROUND - 0.15, zc(2.4)], bevel: 0.08 }));
  for (const [x, y, z] of [[-3.6, -0.62, D / 2], [-1.9, 2 * H - 0.55, zc(1) + D / 2], [-3.6, 2 * H - 0.55, zc(1) + D / 2], [3.6, 3 * H - 0.55, zc(2) + D / 2], [1.9, 3 * H - 0.55, zc(2) + D / 2], [-3.6, 4 * H - 0.55, zc(3) + D / 2], [-1.9, 4 * H - 0.55, zc(3) + D / 2], [3.6, 5 * H - 0.55, zc(4) + D / 2], [1.9, 5 * H - 0.55, zc(4) + D / 2], [3.6, -0.62, D / 2], [0, -0.62, D / 2]]) bolt(x, y, z);

  /* ---------- a small thing on every landing ---------- */
  const props = [null]; // index = stop
  /** A tween. With reduced motion nothing moves: the telling moment (`held`) is shown for a second instead, then the end. */
  const play = (sec, fn, e, held) => !reduced ? stage.tween(sec, fn, e) : held === undefined ? (fn(1), Promise.resolve()) : new Promise((done) => { fn(held); holds.push({ left: 1.1, end: () => { fn(1); done(); } }); });
  const holds = [];
  const even = (x) => x, fall = (x) => x * x;
  /** Runs a prop's act unless it is already in the middle of it. */
  const once = (p, act) => { p.poke = async () => { if (p.busy) return; p.busy = true; await act(); p.busy = false; }; };
  const place = (g, x, y, z, turn = 0) => { const o = group(g); o.position.set(x, y, z); o.rotation.y = turn; const s = blob(1.9, 1.7, 0.3); s.position.y = 0.006; o.add(s); scene.add(o); const p = { o, g, hop: spring(0, 260, 13), act: spring(0, 90, 11), live: () => {} }; props.push(p); return p; };

  // 2022: a letter block, with the propeller cap of a first-year.
  {
    const cube = group(box(1.28, 1.28, 1.28, 0.17, M.white));
    const f = letters('C++', { size: 0.32, depth: 0.09, bevel: 0.02, material: M.cobalt, track: -0.02 }); f.position.set(0, 0, 0.62); cube.add(f);
    const r = letters('LPU', { size: 0.28, depth: 0.045, bevel: 0.012, material: M.persimmon }); r.position.set(0.63, 0, 0); r.rotation.y = Math.PI / 2; cube.add(r);
    cube.position.y = 0.64;
    // Six panels, a band, a peak at the front, and a propeller on a pin.
    const cap = group(puck(0.475, 0.1, 0.035, M.ink, { at: [0, 0.05, 0], seg: 36 }), cyl(0.03, 0.04, 0.16, M.steel, { at: [0, 0.5, 0], seg: 12 }));
    for (let i = 0; i < 6; i++) { const w = new THREE.Mesh(new THREE.SphereGeometry(0.455, 7, 12, i * Math.PI / 3, Math.PI / 3, 0, Math.PI / 2), i % 2 ? M.butter : M.persimmon); w.scale.y = 0.9; w.position.y = 0.06; w.castShadow = true; cap.add(w); }
    { const s = new THREE.Shape(); s.moveTo(-0.4, 0); s.bezierCurveTo(-0.36, 0.44, 0.36, 0.44, 0.4, 0); s.quadraticCurveTo(0, 0.24, -0.4, 0); const g = new THREE.ExtrudeGeometry(s, { depth: 0.035, bevelEnabled: true, bevelThickness: 0.015, bevelSize: 0.015, bevelSegments: 2, curveSegments: 12 }); cap.add(mesh(g.rotateX(Math.PI / 2 + 0.12), M.ink, { at: [0, 0.075, 0.24] })); }
    const blades = bake(group(...[0, 1].map((i) => { const b = slab(0.5, 0.17, 0.03, 0.075, M.cobalt, { bevel: 0.01 }), g = group(b); b.position.x = 0.27; b.rotation.x = 0.42; g.rotation.y = i * Math.PI; return g; }), puck(0.075, 0.09, 0.03, M.white, { seg: 18 }))); blades.position.y = 0.59;
    const top = group(bake(cap), blades); top.position.y = 1.28; const p = place(group(bake(cube), top), 2.9, H, zc(0) - 0.58, -0.3);
    const brim = spring(1, 300, 9); let up = 0, whirl = 0;
    p.live = (t, a, dt) => {
      const h = 4 * up * (1 - up), b = clamp(brim.step(dt), 0.5, 1.4); top.position.set(Math.sin(up * Math.PI) * 0.3, 1.28 + h * 2.1 + (up ? 0 : Math.max(0, a) * 0.05 + Math.abs(a - p.act.to) * 0.4), Math.sin(up * Math.PI) * 0.25);
      if (!reduced) { whirl = up ? 34 : K.damp(whirl, 1.1, 1.6, dt); blades.rotation.y -= whirl * dt; }
      top.scale.set(1 / Math.sqrt(b), b, 1 / Math.sqrt(b)); top.rotation.set(-0.05 + Math.sin(up * Math.PI * 2) * 0.55, a * 0.5 + Math.sin(t * 0.9) * 0.06 + up * Math.PI * 4, 0.06 + (1 - a) * 0.05 + Math.sin(up * Math.PI) * 0.4);
    };
    // Thrown for the first day of term. The block has to hop to get back under it.
    once(p, async () => { p.hop.v = -13; await stage.wait(0.14); p.hop.v = 13; await play(1.25, (u) => { if (u > 0.84 && up <= 0.84) p.hop.v = 9; up = u === 1 ? 0 : u; }, even, 0.4); p.hop.v = -9; brim.v = -11; await stage.wait(0.3); });
  }
  await stage.rest();
  // 2023: a toy robot with the club's pennant.
  {
    const { head, body, arm } = await robot({ letters, rest: () => stage.rest() });
    const p = place(group(head, body, arm), -3.12, 2 * H, zc(1) - 0.55, 0.3);
    let wave = 0;
    p.live = (t, a) => {
      const e = smooth(Math.min(wave, 1 - wave) * 6), w = Math.sin(wave * Math.PI * 8); arm.rotation.z = -0.1 + a * Math.sin(t * 5) * 0.05 + e * (-0.36 + w * 0.42); arm.rotation.y = 0.05 + e * w * 0.2;
      p.g.rotation.z = e * w * -0.045; head.rotation.set(0, lerp(Math.sin(t * 0.7) * 0.25, 0.25, e), e * w * 0.12); head.position.y = 1.16 + Math.abs(a - p.act.to) * 0.18 + e * Math.abs(w) * 0.05;
    };
    once(p, () => play(2.3, (u) => { wave = u === 1 ? 0 : u; }, even, 0.19));
  }
  await stage.rest();
  // 2024: a crate from Veggito, the hackathon's farm-to-consumer market, with the app in it.
  {
    const c = group(slab(1.5, 1.0, 0.08, 0.05, M.butter, { at: [0, 0.08, 0] }));
    for (const x of [-0.7, 0.7]) for (const z of [-0.45, 0.45]) c.add(box(0.12, 0.74, 0.12, 0.025, M.butter, { at: [x, 0.38, z] }));
    for (const [i, y] of [0.2, 0.42, 0.64].entries()) { for (const z of [-0.51, 0.51]) c.add(box(1.54, 0.17, 0.06, 0.02, M.butter, { at: [0, y, z] })); for (const x of [-0.76, 0.76]) c.add(box(0.06, 0.17, 1.0, 0.02, M.butter, { at: [x, y, 0] })); if (i !== 1) for (const x of [-0.7, 0.7]) c.add(puck(0.026, 0.02, 0.006, M.steel, { at: [x, y, 0.545], rot: [Math.PI / 2, 0, 0], seg: 10 })); }
    const tag = letters('Veggito', { size: 0.11, depth: 0.03, bevel: 0.006, material: M.ink }); tag.position.set(0, 0.42, 0.54); c.add(tag);
    c.add(box(1.36, 0.1, 0.9, 0.04, M.ink, { at: [0, 0.42, 0] }));
    const veg = group();
    const tomato = (x, y, z, r, to = veg) => { const b = ball(r, M.persimmon, { at: [x, y, z] }); b.scale.y = 0.86; to.add(b); for (let i = 0; i < 5; i++) to.add(box(0.03, 0.014, r * 0.62, 0.006, M.cobalt, { at: [x + Math.sin(i * 1.257) * r * 0.3, y + r * 0.84, z + Math.cos(i * 1.257) * r * 0.3], rot: [0.25, i * 1.257, 0] })); to.add(cyl(0.014, 0.018, 0.08, M.cobalt, { at: [x, y + r * 0.92, z], seg: 8 })); return to; };
    tomato(-0.5, 0.64, 0.24, 0.2); tomato(-0.56, 0.62, -0.14, 0.17); const loose = bake(tomato(0, 0, 0, 0.18, group()));
    const plum = turned([[0, -0.3], [0.12, -0.27], [0.185, -0.15], [0.18, 0], [0.12, 0.17], [0.085, 0.28], [0.06, 0.32], [0, 0.33]], M.lilac); plum.position.set(0.18, 0.7, 0.28); plum.rotation.set(0.4, 0, -0.75);
    const cap = turned([[0, 0.24], [0.115, 0.22], [0.1, 0.3], [0.03, 0.36], [0.02, 0.44], [0, 0.445]], M.cobalt); plum.add(cap); veg.add(plum);
    for (const [x, z, a, b] of [[0.6, 0.02, 0.12, -0.25], [0.47, 0.2, 0.35, -0.12]]) { const r = turned([[0, -0.36], [0.05, -0.28], [0.1, 0], [0.13, 0.2], [0.11, 0.27], [0, 0.28]], M.pink); r.position.set(x, 0.72, z); r.rotation.set(a, 0, b); for (const q of [-0.5, 0, 0.5]) { const leaf = ball(0.1, M.cobalt, { at: [q * 0.24, 0.4 - Math.abs(q) * 0.06, 0], rot: [0, 0, -q] }); leaf.scale.set(0.5, 1.5, 0.28); r.add(leaf); } veg.add(r); }
    const ph = K.phone({ screen: await K.tex('s_veggito_1'), color: C.cobalt }); ph.scale.setScalar(0.72); ph.position.set(0.02, 1.08, -0.2); ph.rotation.set(-0.16, 0.06, -0.07);
    await stage.rest();
    ph.traverse((o) => { if (o.name !== 'body') o.castShadow = false; }); still(veg); const phone = bake(group(ph)), greens = bake(veg);
    const p = place(group(bake(c), greens, phone, loose), 2.98, 3 * H, zc(2) - 0.5, 0.12);
    // One tomato leaves the crate, bounces twice on the landing, thinks about it, and hops back in.
    const home = V(-0.14, 0.62, 0.3), LEGS = [[home, V(0.1, 0.16, 0.94), 0.5, 0.95], [V(0.1, 0.16, 0.94), V(0.46, 0.16, 1.02), 0.3, 0.34], [V(0.46, 0.16, 1.02), V(0.58, 0.16, 1.04), 0.18, 0.1], null, [V(0.58, 0.16, 1.04), home, 0.62, 1.2]], roll = spring(1, 380, 11); let rot = 0, rotAt = 0, out = false;
    p.live = (t, a, dt) => { const j = Math.abs(a - p.act.to), b = clamp(roll.step(dt), 0.6, 1.3); phone.position.y = j * 0.35 + Math.sin(t * 1.1) * 0.012; greens.position.y = j * 0.22; if (!out) { loose.position.copy(home); loose.position.y += j * 0.3; } loose.scale.set(1 / Math.sqrt(b), b, 1 / Math.sqrt(b)); loose.rotation.z = rot; };
    once(p, async () => {
      p.hop.v = -12; p.act.v = 7; await stage.wait(0.1); out = true;
      for (const l of LEGS) {
        if (!l) { if (!reduced) { await stage.wait(0.45); for (const s of [0.16, -0.12]) await stage.tween(0.2, (u) => { rot = rotAt + Math.sin(u * Math.PI) * s; }); roll.v = -8; await stage.wait(0.16); } continue; }
        const [from, to, sec, h] = l, r0 = rot, turn = l === LEGS[4] ? -rot : -(to.x - from.x) * -4.5; await play(sec, (u) => { loose.position.lerpVectors(from, to, u); loose.position.y += 4 * h * u * (1 - u); rot = r0 + turn * u; }, even, l === LEGS[2] ? 1 : undefined); roll.v = -4 - h * 5; rotAt = rot;
      }
      out = false; rot = 0; p.hop.v = -7; p.act.v = 3; await stage.wait(0.2);
    });
  }
  await stage.rest();
  // February 2025: the stamp that merged #4217.
  {
    const TILT = -0.669, desk = new THREE.Shape(); desk.moveTo(-0.46, 0); desk.lineTo(0.76, 0); desk.lineTo(0.76, 1.05); desk.lineTo(0.3, 1.05); desk.lineTo(-0.42, 0.14); desk.lineTo(-0.46, 0.14); desk.closePath();
    const dg = new THREE.ExtrudeGeometry(desk, { depth: 1.26, bevelEnabled: true, bevelThickness: 0.04, bevelSize: 0.04, bevelOffset: -0.04, bevelSegments: 3 }); dg.rotateY(Math.PI / 2); dg.translate(-0.63, 0, 0);
    const page = canvasTex(640, 540, (g, w, h) => {
      g.fillStyle = '#FFFFFF'; g.beginPath(); g.roundRect(0, 0, w, h, 28); g.fill();
      g.fillStyle = C.ink; g.font = `400 92px ${FONT.display}`; g.textBaseline = 'middle'; g.textAlign = 'center'; g.fillText('#4217', w / 2, 112);
      g.save(); g.translate(w / 2, 338); g.rotate(-0.09); g.strokeStyle = g.fillStyle = C.persimmon; g.lineWidth = 15; g.beginPath(); g.roundRect(-258, -92, 516, 184, 30); g.stroke(); g.font = `400 104px ${FONT.display}`; g.fillText('Merged', 0, 8); g.restore();
    });
    const blank = canvasTex(640, 540, (g, w, h) => { g.fillStyle = '#FFFFFF'; g.beginPath(); g.roundRect(0, 0, w, h, 28); g.fill(); g.fillStyle = C.ink; g.font = `400 92px ${FONT.display}`; g.textBaseline = 'middle'; g.textAlign = 'center'; g.fillText('#4217', w / 2, 112); });
    // Two sheets in one place. A picture that hangs on none of the scene's materials wouldn't be freed with it.
    const [merged, waiting] = [page, blank].map((map) => mesh(new THREE.PlaneGeometry(1.14, 0.962), new THREE.MeshStandardMaterial({ map, transparent: true, roughness: 0.8 }), { cast: false, at: [0, 0.612, 0.082], rot: [TILT, 0, 0] }));
    const stamped = (on) => { merged.visible = on; waiting.visible = !on; }; stamped(true);
    // The face runs from the low front edge to the high back one; n points out of it.
    const n = V(0, -Math.sin(TILT), Math.cos(TILT)), body = bake(group(mesh(dg, M.sky)));
    const grip = turned([[0.1, 0.2], [0.075, 0.3], [0.062, 0.42], [0.09, 0.52], [0.155, 0.62], [0.17, 0.72], [0.13, 0.83], [0.05, 0.87], [0, 0.875]], M.persimmon);
    const stamp = bake(group(box(0.62, 0.17, 0.36, 0.05, M.butter, { at: [0, 0.13, 0] }), box(0.58, 0.05, 0.32, 0.015, M.rubber, { at: [0, 0.03, 0] }), grip, puck(0.115, 0.05, 0.02, M.steel, { at: [0, 0.225, 0], seg: 28 })));
    const hit = V(0.0, 0.54, 0.16), rest = V(0.2, 1.06, -0.53);
    const p = place(group(body, merged, waiting, stamp), -0.42, 3 * H + 1.2, zc(3) + 1.12, 0.12);
    const put = (u, lift) => { stamp.position.lerpVectors(rest, hit, u).addScaledVector(n, lift); stamp.rotation.set(lerp(0, Math.PI / 2 + TILT, u), lerp(0.3, 0, u), 0); }; put(0, 0);
    // Up, a pause, down hard, and a small rock from side to side to get the ink on.
    once(p, async () => {
      stamped(false); await play(0.42, (u) => put(u, Math.sin(u * Math.PI) * 0.42 + u * 0.3)); await stage.wait(0.16);
      await play(0.08, (u) => put(1, 0.3 * (1 - u)), fall); stamped(true); p.hop.v = -13; await play(0.3, (u) => { stamp.rotation.z = Math.sin(u * Math.PI * 2) * 0.07; }, even, 0); await stage.wait(0.08);
      await play(0.55, (u) => put(1 - u, Math.sin(u * Math.PI) * 0.42)); p.hop.v = -5;
    });
    p.arrive = p.poke;
  }
  await stage.rest();
  // June 2025: a staff badge on its lanyard.
  {
    const face = canvasTex(560, 800, (g, w) => {
      g.fillStyle = '#FFFFFF'; g.beginPath(); g.roundRect(0, 0, w, 800, 56); g.fill();
      g.save(); g.clip(); g.fillStyle = C.persimmon; g.fillRect(0, 0, w, 168); g.restore();
      g.fillStyle = C.ink; g.font = `400 74px ${FONT.display}`; g.textBaseline = 'middle'; g.textAlign = 'center'; g.fillText('Zynetic', w / 2, 88);
      // His portrait is the ball.
      g.fillStyle = C.sky; g.beginPath(); g.roundRect(150, 208, 260, 260, 44); g.fill(); g.save(); g.clip(); g.fillStyle = C.persimmon; g.beginPath(); g.arc(280, 372, 112, 0, 7); g.fill(); g.fillStyle = C.ink; for (const x of [244, 316]) { g.beginPath(); g.ellipse(x, 342, 15, 24, 0, 0, 7); g.fill(); } g.fillStyle = '#fff'; for (const x of [249, 321]) { g.beginPath(); g.arc(x, 333, 6, 0, 7); g.fill(); } g.restore();
      g.fillStyle = C.ink; g.font = `400 58px ${FONT.display}`; g.fillText('Soumen Pal', w / 2, 540); g.font = `600 40px ${FONT.text}`; g.fillText('Junior Application', w / 2, 612); g.fillText('Developer intern', w / 2, 660);
      g.fillStyle = '#55585F'; g.fillText('Jun 2025', w / 2, 728);
    });
    const card = group(plate(1.05, 1.5, 0.06, 0.12, M.white, { at: [0, -1.08, 0] }), plate(0.24, 0.12, 0.09, 0.05, M.ink, { at: [0, -0.31, 0] }), box(0.07, 0.24, 0.05, 0.02, M.steel, { at: [0, -0.2, 0.02] }), puck(0.075, 0.09, 0.02, M.steel, { at: [0, -0.06, 0], rot: [Math.PI / 2, 0, 0], seg: 24 }));
    const pic = K.screenMesh(face, 1.0, 1.43, 0.1); pic.position.set(0, -1.08, 0.036); card.add(pic); const swing = bake(card);
    const straps = []; for (const s of [-1, 1]) straps.push(tube([[0, 1.92, 0.05], [s * 0.05, 1.98, 0.05], [s * 0.13, 2.3, 0.02], [s * 0.1, 2.52, 0], [0, 2.58, -0.02]], 0.032, M.cobalt, { seg: 26 }));
    const post = bake(group(puck(0.44, 0.12, 0.05, M.ink, { at: [0, 0.06, -0.2] }), cyl(0.05, 0.05, 2.5, M.ink, { at: [0, 1.32, -0.2], seg: 20 }), ball(0.09, M.ink, { at: [0, 2.6, -0.2] }), cyl(0.035, 0.035, 0.26, M.ink, { at: [0, 2.54, -0.08], rot: [Math.PI / 2, 0, 0], seg: 14 }), ball(0.055, M.ink, { at: [0, 2.54, 0.06] }), ...straps));
    swing.position.set(0, 1.98, 0.05);
    const p = place(group(post, swing), -3.0, 4 * H, zc(3) - 0.5, 0.26);
    let twist = 0;
    p.live = (t, a) => { swing.rotation.z = Math.sin(t * 1.6) * 0.035 + (a - p.act.to) * 0.6; swing.rotation.y = Math.sin(t * 0.8) * 0.12 + twist; swing.position.y = 1.98 + Math.abs(twist) * 0.012; };
    // The lanyard winds up, stops, and unwinds past where it started. Held half-way it would be turned by nothing.
    once(p, async () => { p.act.v = 3; await play(1.0, (u) => { twist = u * Math.PI * 4; }, K.ease.out, 0.42); await stage.wait(0.12); await play(1.9, (u) => { twist = Math.PI * 4 * Math.cos(u * Math.PI * 1.5) * (1 - u) ** 1.4; }, even); twist = 0; });
  }
  await stage.rest();
  // May 2026: the key.
  {
    const lock = bake(group(box(1.02, 0.5, 0.8, 0.12, M.persimmon, { at: [0, 0.25, 0] }), puck(0.25, 0.1, 0.03, M.steel, { at: [0, 0.52, 0], seg: 28 }), puck(0.085, 0.03, 0.01, M.ink, { at: [0, 0.3, 0.4], rot: [Math.PI / 2, 0, 0] }), box(0.075, 0.18, 0.03, 0.012, M.ink, { at: [0, 0.2, 0.4] }), ...[-0.4, 0.4].flatMap((x) => [-0.28, 0.28].map((z) => puck(0.04, 0.03, 0.01, M.steel, { at: [x, 0.505, z], seg: 10 })))));
    const bow = K.rrect(0.92, 0.8, 0.3), hole = K.rrect(0.5, 0.38, 0.17); bow.holes = [new THREE.Path(hole.getPoints(12))];
    const bg = new THREE.ExtrudeGeometry(bow, { depth: 0.1, bevelEnabled: true, bevelThickness: 0.045, bevelSize: 0.045, bevelOffset: -0.045, bevelSegments: 3, curveSegments: 10 }); bg.translate(0, 0, -0.05);
    const key = bake(group(mesh(bg, M.butter, { at: [0, 1.28, 0] }), cyl(0.1, 0.1, 0.6, M.butter, { at: [0, 0.66, 0], seg: 28 }), puck(0.15, 0.1, 0.035, M.butter, { at: [0, 0.86, 0], seg: 28 }), box(0.2, 0.09, 0.09, 0.02, M.butter, { at: [0.13, 0.62, 0] })));
    const bolt = bake(group(box(0.5, 0.2, 0.26, 0.05, M.steel, { at: [0, 0.25, 0] }), box(0.03, 0.34, 0.42, 0.012, M.steel, { at: [0.29, 0.25, 0] })));
    const p = place(group(lock, key, bolt), 0.38, 4 * H + 1.2, zc(4) + 1.2, 0.16); let turn = 0, shot = 0;
    p.live = (t, a) => { key.rotation.y = 0.12 + Math.sin(t * 0.8) * 0.06 * (1 - Math.min(1, turn)) + a * Math.PI * 2 - turn * Math.PI / 2; key.position.y = Math.abs(a - p.act.to) * 0.1; bolt.position.x = 0.23 + shot * 0.36; };
    // The key sticks, gives, and the bolt shoots out. Then it is locked again: it is calm a lock.
    once(p, async () => {
      await play(0.16, (u) => { turn = 0.16 * u; }, K.ease.out); await play(0.3, (u) => { turn = 0.16 + Math.sin(u * Math.PI * 4) * 0.035; }, even); await play(0.13, (u) => { turn = 0.16 + 0.84 * u; }, fall);
      p.hop.v = -12; await play(0.07, (u) => { shot = u; }, fall, 1); await play(0.2, (u) => { shot = 1 - Math.sin(u * Math.PI) * 0.12; }, even); await stage.wait(0.8);
      await play(0.36, (u) => { turn = 1 - u; shot = 1 - clamp(u * 1.6); }); p.hop.v = -6; turn = shot = 0;
    });
  }
  await stage.rest();
  // Now: building blocks, and a crane that keeps adding the next step.
  const studs = (w, h, d, m) => { const g = group(box(w, h, d, 0.05, m)); for (const x of [-0.5, 0.5]) for (const z of [-0.5, 0.5]) g.add(puck(0.1, 0.09, 0.025, m, { at: [(x * w) / 2, h / 2 + 0.035, (z * d) / 2], cast: false })); return g; };
  const at5 = (i) => V(FX - 0.33 - (i - 1) * 0.66, 5 * H + 0.4 * i, zc(5) + 0.02), NEXT = [M.lilac, M.butter, M.pink];
  let crane, hook, cables, placed = 1, building = false; const added = [], rig = group(); scene.add(rig);
  {
    const pile = (x, y, z, m, r = 0) => { const b = studs(0.86, 0.4, 0.74, m); b.position.set(x, y, z); b.rotation.y = r; return b; };
    const hat = group(); const shell = new THREE.Mesh(new THREE.SphereGeometry(0.36, 32, 14, 0, Math.PI * 2, 0, Math.PI / 2), M.butter); shell.scale.set(1, 0.82, 1.12); shell.castShadow = true;
    hat.add(shell, puck(0.42, 0.045, 0.02, M.butter, { at: [0, 0.01, 0.05] }), mesh(new THREE.TorusGeometry(0.36, 0.045, 8, 22, Math.PI), M.butter, { at: [0, 0, 0], rot: [0, Math.PI / 2, 0] })); hat.children[2].scale.set(1.12, 0.84, 1); hat.position.set(0.02, 0.85, 0.02); hat.rotation.set(-0.06, 0.5, 0.06);
    const p = place(bake(group(pile(-0.02, 0.2, 0.1, M.pink, 0.05), pile(0.03, 0.6, 0.06, M.sky, -0.12), hat)), 3.12, 5 * H, zc(4) - 0.35, -0.1);
    p.live = () => {};
    // First step of the next flight, on scaffolding poles.
    const s1 = studs(0.7, 0.4, 1.3, M.lilac); s1.position.copy(at5(1)).y -= 0.2; scene.add(bake(s1));
    const scaf = group(); for (const [x, top] of [[1.5, 0.05], [0.55, 0.4], [-0.35, 0.8]]) for (const z of [-0.55, 0.55]) scaf.add(cyl(0.045, 0.045, H + top + 1.2, M.ink, { at: [x, 5 * H - (H + 1.2 - top) / 2, zc(5) + z], seg: 12 }));
    for (const [y, a, b] of [[-0.55, -0.45, 1.6], [0.02, 0.45, 1.6], [0.42, -0.45, 0.65], [-1.2, -0.45, 1.6]]) scaf.add(cyl(0.035, 0.035, b - a, M.ink, { at: [(a + b) / 2, 5 * H + y, zc(5) + 0.6], rot: [0, 0, Math.PI / 2], seg: 12 }));
    scaf.add(slab(0.66, 1.3, 0.06, 0.04, M.white, { at: [0.99 - 0.66, 5 * H + 0.4, zc(5)] })); still(scaf); scene.add(bake(scaf));
    await stage.rest();
    // The crane. It stands behind the landing of June 2025, on a slab of its own.
    const X = -2.35, Z = zc(5) - 0.35, TOP = 5 * H + 3.0, FOOT = 4 * H + 0.16, mast = group();
    for (const x of [-0.17, 0.17]) for (const z of [-0.17, 0.17]) mast.add(box(0.07, TOP - FOOT, 0.07, 0.02, M.butter, { at: [X + x, (TOP + FOOT) / 2, Z + z] }));
    for (let i = 0; i < 9; i++) { const y = TOP - 0.3 - i * 0.56; for (const s of [-1, 1]) mast.add(box(0.045, 0.62, 0.045, 0.012, M.butter, { at: [X, y, Z + s * 0.17], rot: [0, 0, s * (i % 2 ? 0.6 : -0.6)] }), box(0.045, 0.62, 0.045, 0.012, M.butter, { at: [X + s * 0.17, y, Z], rot: [s * (i % 2 ? 0.6 : -0.6), 0, 0] })); }
    mast.add(slab(1.5, 1.7, SLAB, 0.16, M.white, { at: [X, 4 * H - SLAB / 2, Z + 0.12], bevel: 0.045 }), box(0.5, 0.16, 0.5, 0.05, M.butter, { at: [X, 4 * H + 0.08, Z] }));
    still(mast); rig.add(bake(mast));
    const j = group(puck(0.3, 0.12, 0.04, M.ink, { at: [0, 0.02, 0], seg: 32 }), box(0.62, 0.58, 0.6, 0.12, M.persimmon, { at: [0.12, 0.34, 0.1] }), plate(0.36, 0.26, 0.03, 0.06, M.ink, { at: [0.14, 0.4, 0.4] }), box(0.03, 0.26, 0.36, 0.012, M.ink, { at: [0.43, 0.4, 0.1] }));
    for (const z of [-0.13, 0.13]) j.add(box(5.6, 0.07, 0.07, 0.02, M.butter, { at: [1.55, 0.74, z] })); j.add(box(4.2, 0.07, 0.07, 0.02, M.butter, { at: [2.1, 1.08, 0] }), box(0.09, 1.1, 0.09, 0.03, M.butter, { at: [0, 1.22, 0] }), box(0.62, 0.52, 0.5, 0.07, M.ink, { at: [-1.0, 0.56, 0] }), box(0.4, 0.05, 0.05, 0.015, M.butter, { at: [4.22, 0.9, 0], rot: [0, 0, -0.9] }));
    for (let i = 0; i < 14; i++) j.add(box(0.045, 0.44, 0.045, 0.012, M.butter, { at: [0.28 + i * 0.29, 0.91, 0.065], rot: [0.36, 0, i % 2 ? 0.7 : -0.7] }));
    j.add(tube([[0, 1.75, 0], [1.4, 1.4, 0], [2.8, 1.12, 0]], 0.016, M.ink, { seg: 12 }), tube([[0, 1.75, 0], [-0.6, 1.2, 0], [-1.15, 0.82, 0]], 0.016, M.ink, { seg: 12 }));
    still(j); crane = bake(j); crane.position.set(X, TOP, Z); rig.add(crane);
    hook = bake(group(box(0.26, 0.16, 0.16, 0.05, M.persimmon, { at: [0, 0.5, 0] }), mesh(new THREE.TorusGeometry(0.07, 0.022, 10, 20, 4.6), M.steel, { at: [0, 0.38, 0] }), ...[[-0.24, -0.4], [0.24, -0.4], [-0.24, 0.4], [0.24, 0.4]].map(([x, z]) => tube([[0, 0.34, 0], [x * 0.55, 0.17, z * 0.55], [x, 0.02, z]], 0.014, M.ink, { seg: 6 }))));
    cables = mesh(new THREE.CylinderGeometry(0.016, 0.016, 1, 8).translate(0, -0.5, 0), M.ink); rig.add(hook, cables);
    for (let i = 2; i <= 3; i++) { const b = bake(studs(0.7, 0.4, 1.3, NEXT[i - 1])); b.visible = false; scene.add(b); added[i] = b; }
  }
  const pole = V(), trolley = (x) => { const a = -crane.rotation.y; pole.set(crane.position.x + Math.cos(a) * x, crane.position.y + 0.7, crane.position.z + Math.sin(a) * x); return pole; };
  // Where the crane's load hangs: idle high over the gap, or lowered into place. `empty` is the hook on its way up from the
  // step it has laid, and `fresh` the next brick as it comes out of the crane's pocket.
  let lower = 0, carry = 2, empty = 1, fresh = 1, dropping = false, again = false; const slip = { x: 0, y: 0, tilt: 0, turn: 0, reach: 0, loose: false };
  if (+stage.get('laid', 0)) { placed = 2; carry = 3; }
  const HIGH = 5 * H + 2.1, laid = (i) => at5(i).y - 0.2;
  const hang = (t) => {
    const b = added[carry], x = lerp(at5(carry - 1).x, at5(carry).x, empty), z = at5(carry).z, y = lerp(lerp(laid(carry - 1), HIGH, empty), laid(carry), lower), sway = (1 - lower) * empty * Math.sin(t * 1.2) * 0.07; b.visible = empty === 1; b.scale.setScalar(Math.max(0.01, fresh));
    b.position.set(x + sway, y, z); b.rotation.set(0, sway * 1.4, -sway * 0.9); hook.position.set(b.position.x, y + 0.24, z); hook.rotation.copy(b.rotation);
    if (dropping) {
      hook.position.y = lerp(HIGH + 0.24, laid(carry) + 0.24, slip.reach); hook.position.x = x + slip.x * slip.reach;
      if (slip.loose) { b.position.set(x + slip.x, lerp(HIGH, laid(carry), slip.y), z); b.rotation.set(slip.tilt * 0.4, slip.turn, slip.tilt); } else { b.position.set(hook.position.x, hook.position.y - 0.24, z); b.rotation.z += slip.tilt; b.rotation.y += slip.turn; }
    }
    const to = dropping ? hook.position.x : x; crane.rotation.y = -Math.atan2(z - crane.position.z, to - crane.position.x); const top = trolley(Math.hypot(to - crane.position.x, z - crane.position.z));
    cables.position.copy(top); cables.scale.y = Math.max(0.05, top.y - hook.position.y - 0.56); cables.rotation.z = sway * 0.5; b.position.y += rig.position.y;
  };
  // The crane loses its brick. It lands crooked, clear of whoever stands on the last step. A short silence, then the hook comes down for it.
  async function drop() {
    if (building) { again = true; return; } if (dropping) return; dropping = true; const land = (v) => { props[7].hop.v = v; for (const n of [5, 6]) props[n].hop.v = v * 0.4; };
    slip.loose = true; slip.x = slip.y = slip.tilt = slip.turn = slip.reach = 0; await play(0.14, (u) => { slip.reach = -0.07 * Math.sin(u * Math.PI); }, even);
    await play(0.46, (u) => { slip.y = u; slip.tilt = -0.1 * u; slip.x = -0.12 * u; }, fall); land(8); fright();
    await play(0.26, (u) => { slip.y = 1 - Math.sin(u * Math.PI) * 0.13; slip.tilt = lerp(-0.1, 0.17, u); slip.turn = u * 0.42; slip.x = -0.12 - 0.22 * u; }, even); land(3);
    await play(0.14, (u) => { slip.y = 1 - Math.sin(u * Math.PI) * 0.03; }, even, 1); await stage.wait(0.95);
    await play(0.95, (u) => { slip.reach = u; }); slip.loose = false; await stage.wait(0.18);
    await play(1.1, (u) => { slip.reach = 1 - u; slip.tilt = 0.17 * (1 - u) * Math.cos(u * 9); slip.turn = 0.42 * (1 - u); }); dropping = false;
  }
  async function build() {
    if (building || dropping || placed > 1) return; building = true; await stage.wait(0.35);
    await stage.tween(1.3, (u) => { lower = u; }); placed = 2; stage.keep('laid', 1); carry = 3; lower = empty = fresh = 0;
    await stage.tween(0.75, (u) => { empty = u; }); await stage.tween(0.3, (u) => { fresh = u; }, K.ease.back); building = false; if (again) { again = false; await stage.wait(0.5); drop(); }
  }

  props[7].poke = drop;
  scene.add(await bakeSlowly(tower));

  await stage.rest();

  /* ---------- the door, and four windows with shutters ---------- */
  const sill = (m) => zc(m) + D / 2, dim = new THREE.Color('#4A4853'), lit = new THREE.Color('#FFE3A6');
  // A room behind an opening: seen from the inside, darker near the front and on the floor.
  const room = (o, m) => {
    const s = new THREE.Shape(archPath(...o).getPoints(8)), g = new THREE.ExtrudeGeometry(s, { depth: 1.15, bevelEnabled: false, curveSegments: 6 }), p = g.attributes.position, c = new Float32Array(p.count * 3);
    for (let i = 0; i < p.count; i++) c.fill(lerp(1, 0.5, p.getZ(i) / 1.15) * (p.getY(i) < o[1] + 0.02 ? 0.7 : 1), i * 3, i * 3 + 3); g.setAttribute('color', new THREE.BufferAttribute(c, 3)); g.translate(-o[0], -o[1], -1.15); g.scale(0.985, 0.99, 1);
    const r = mesh(g, new THREE.MeshBasicMaterial({ color: dim, vertexColors: true, side: THREE.BackSide }), { at: [o[0], o[1] + 0.004, sill(m) - 0.09], cast: false, receive: false }); r.visible = false; scene.add(r); return r;
  };
  // Shutters: half an arch each, with slats, all eight in two draws.
  const LEAF = [0.3, 0.89], leafGeo = (side) => {
    const s = new THREE.Shape(), [w, h] = LEAF; s.moveTo(0, 0); s.lineTo(w, 0); s.lineTo(w, h); s.absarc(w, h - w, w, Math.PI / 2, Math.PI, false); s.lineTo(0, 0);
    const g = [new THREE.ExtrudeGeometry(s, { depth: 0.03, bevelEnabled: true, bevelThickness: 0.012, bevelSize: 0.012, bevelOffset: -0.012, bevelSegments: 1, curveSegments: 7 })];
    for (let i = 0; i < 6; i++) g.push(new THREE.BoxGeometry(w - 0.09, 0.055, 0.03).toNonIndexed().rotateX(-0.5).translate(w / 2 + 0.005, 0.1 + i * 0.098, 0.05)); const a = mergeGeometries(g.map((x) => x.index ? x.toNonIndexed() : x));
    if (side > 0) { a.scale(-1, 1, 1); for (const n of ['position', 'normal', 'uv']) { const t = a.attributes[n], z = t.itemSize; for (let i = 0; i < t.count; i += 3) for (let c = 0; c < z; c++) { const p = i * z + c, q = t.array[p]; t.array[p] = t.array[p + z]; t.array[p + z] = q; } } } return a;
  };
  const leaves = [-1, 1].map((side) => { const m = new THREE.InstancedMesh(leafGeo(side), M.sky, 4); m.castShadow = m.receiveShadow = true; m.frustumCulled = false; scene.add(m); return m; }), mx = new THREE.Matrix4();
  const windows = WINDOWS.map((o, m) => o && { o, m, room: room(o, m), swing: spring(0, 130, 10), glow: 0, want: 0, left: 0, was: -1 });
  const pip = K.buddy({ r: 0.25, feet: false }), nook = group(pip), his = windows[1]; nook.visible = false; scene.add(nook); stage.hide(pip); let caught = stage.caught; pip.rotation.y = 0.22;
  let peek = 2.4, peekAt = 0;
  /** Tap a window: his opens and up he comes. The others are just rooms. */
  function openWindow(m) {
    const w = windows[m]; if (w.want) { w.left = w === his ? 5.5 : Math.min(w.left, 0.1); return; } w.want = 1; w.swing.v = 5; w.left = w === his ? 5.5 : 2.6; stage.emit('window', m);
  }
  await stage.rest();
  const leaf = bake(group(mesh(new THREE.ExtrudeGeometry(new THREE.Shape(archPath(0.375, 0, 0.74, 1.43).getPoints(9)), { depth: 0.05, bevelEnabled: true, bevelThickness: 0.015, bevelSize: 0.015, bevelOffset: -0.015, bevelSegments: 2 }), M.persimmon), plate(0.46, 0.42, 0.03, 0.05, M.persimmon, { at: [0.375, 0.36, 0.075], bevel: 0.012 }), plate(0.3, 0.075, 0.03, 0.03, M.white, { at: [0.375, 0.74, 0.075], bevel: 0.01 }), puck(0.105, 0.03, 0.012, M.sky, { at: [0.375, 1.1, 0.07], rot: [Math.PI / 2, 0, 0], seg: 22 }), ball(0.05, M.white, { at: [0.64, 0.66, 0.12] })));
  leaf.position.set(DOOR[0] - 0.375, DOOR[1] + 0.005, sill(1) - 0.02); scene.add(leaf);
  const hall = room(DOOR, 1), ajar = spring(0, 95, 9), lamp = ball(0.085, mat.glow('#FFE9A8'), { cast: false, receive: false }), cord = cyl(0.008, 0.008, 0.36, M.ink, { seg: 6, cast: false }), bulb = group(lamp, cord); lamp.position.y = -0.42; cord.position.y = -0.18; bulb.position.set(DOOR[0] - 0.12, 1.42, sill(1) - 0.42); bulb.visible = false; scene.add(bulb);
  let bright = 0, slam = 0; const door = {};
  // A knock, the door opens on a dark hallway, the bulb has a go, gives up, and the door shuts.
  once(door, async () => {
    for (let i = 0; i < 2; i++) { ajar.v = 0.9; await stage.wait(0.2); } await stage.wait(0.3); ajar.to = 1; await stage.wait(0.75);
    for (const [on, sec] of [[1, 0.06], [0, 0.12], [1, 0.05], [0, 0.3], [1, 0.75], [0.35, 0.08], [1, 0.1], [0, 0.55]]) { bright = on; if (!reduced) await stage.wait(sec); }
    if (reduced) { bright = 1; await play(0, () => {}, even, 1); bright = 0; }
    ajar.to = ajar.x; const a = ajar.x; await play(0.17, (u) => { ajar.x = ajar.to = a * (1 - u); ajar.v = 0; }, fall); slam = 1; fright(0.5);
  });
  function house(dt, t) {
    if (stage.caught && !caught) { caught = true; his.left = 6; }
    // Every so often his shutters rattle, open, and there he is.
    if (reduced) { his.want = 1; his.left = 9; } else if (!his.want) { peek -= dt; if (peek < 0.55 && peek + dt >= 0.55) his.swing.v = 2.2; if (peek < 0) { peek = 5.2 + (t % 2.3); his.want = 1; his.left = 4.2; his.swing.v = 3; } }
    for (const w of windows) {
      if (!w) continue; if (w.want && (w.left -= dt) < 0) w.want = 0; const ready = w === his && peekAt > 0.12; w.swing.to = w.want || ready ? 1 : 0; let x = w.swing.step(dt); if (x < 0) { x = w.swing.x = 0; w.swing.v *= -0.35; } if (x > 1.08) { x = w.swing.x = 1.08; w.swing.v *= -0.4; }
      w.glow = w === his ? 0 : damp(w.glow, w.want && x > 0.6 ? 1 : 0, 9, dt); w.room.visible = x > 0.005; w.room.material.color.lerpColors(dim, lit, w.glow); if (Math.abs(x - w.was) < 0.0005) continue; w.was = x;
      leaves.forEach((l, i) => { const s = i ? 1 : -1; mx.makeRotationY(s * x * 2.5).setPosition(w.o[0] + s * 0.3, w.o[1] + 0.005, sill(w.m) + 0.01 + 0.085 * clamp(x * 5)); l.setMatrixAt(w.m - 1, mx); l.instanceMatrix.needsUpdate = true; });
    }
    peekAt = damp(peekAt, his.want && his.swing.x > 0.55 ? 1 : 0, his.want ? 7 : 11, dt); nook.visible = peekAt > 0.03; const u = clamp(peekAt * 1.04);
    nook.position.set(his.o[0] + Math.sin(t * 0.9) * 0.03 * u, his.o[1] - 0.62 + 0.55 * u, sill(1) - 0.42 + 0.46 * smooth(u)); nook.rotation.z = Math.sin(t * 1.3) * 0.05 * u;
    const j = Math.max(0, ajar.step(dt)); leaf.rotation.y = -j * 1.95; slam = Math.max(0, slam - dt * 5); leaf.position.z = sill(1) - 0.02 - Math.sin(slam * 9) * slam * 0.03; hall.visible = bulb.visible = j > 0.01; hall.material.color.lerpColors(dim, lit, bright); lamp.material.color.set(bright > 0.5 ? '#FFFFFF' : '#8A8578'); bulb.rotation.z = Math.sin(t * 2.2) * 0.12;
  }
  // The next flight, for once the crane has laid its step.
  const LAST = stops[7]; path.push(V(2.02, 5 * H, zc(5) + 0.05), at5(1).add(V(0, 0.07, 0.12)), at5(2).add(V(0, 0.07, 0.12)));

  /* ---------- the climber ---------- */
  const R = 0.34, guy = group(), skin = group(), shadow = blob(1, 1, 0.42);
  // His face turns around the middle of the ball, so his eyes can wander while he stays put.
  const face = K.pipHead(R), feet = [-1, 1].map((s) => K.pipShoe(R, { at: [s * 0.14, 0.05, 0.06] })); face.position.y = R;
  skin.add(face); guy.add(skin, ...feet); scene.add(guy, shadow);
  const squash = spring(1, 420, 13), yaw = spring(0.35, 120, 15), fx = spring(0, 90, 13), fy = spring(0, 90, 13), sit = spring(0, 120, 11), wide = spring(1, 210, 12);
  let cur = 0, target = 0, hop = null, spin = 0, dizzy = 0, tripping = false, heap = 0; const script = [], pos = path[0].clone(), from = V();
  const leap = (to, dur, h, o = {}) => { from.copy(pos); hop = { to, dur, h, t: 0, ...o }; if (Math.abs(to.x - from.x) > 0.1) yaw.to = 0.42 + Math.sign(to.x - from.x) * 0.75; };
  const land = () => { pos.copy(hop.to); squash.v = -Math.min(9, 5 + hop.h * 4); if (hop.done) hop.done(); hop = null; };
  function climb(dt) {
    if (reduced) { cur = target; pos.copy(path[cur]); yaw.x = yaw.to = 0.42; if (heap > 0) { heap -= dt; spin = heap > 0 ? 1.9 : 0; } return; }
    if (dizzy > 0) { dizzy -= dt; if (dizzy <= 0) tripping = false; return; }
    if (!hop) { const s = script.shift(); if (s) leap(...s); else if (cur !== target) { const n = Math.abs(target - cur), up = target > cur ? 1 : -1; cur += up; leap(path[cur], clamp(0.36 - 0.024 * n, 0.105, 0.34), 0.42 - Math.min(0.16, n * 0.01)); } else yaw.to = 0.42; }
    if (!hop) return;
    hop.t = Math.min(1, hop.t + dt / hop.dur); const t = hop.t; pos.lerpVectors(from, hop.to, t); pos.y = lerp(from.y, hop.to.y, hop.fall ? t * t : 1 - (1 - t) ** 1.7) + 4 * hop.h * t * (1 - t);
    if (hop.spin) spin = hop.spin0 + hop.spin * t; if (t === 1) land();
  }
  /** What happens when you take two steps at a time: you miss, and start again lower down. */
  function trip() {
    if (tripping || heap > 0) return; const tell = () => stage.emit('fell', '');
    if (reduced) { heap = 2.2; tell(); return; } if (seated) rise();
    const i = Math.min(cur, LAST - 3), a = path[i], b = path[i + 2], c = path[i + 1], low = Math.max(0, i - 1), d = Math.sign(b.x - a.x) || 1, bump = V(b.x - d * 0.62, b.y - 0.1, a.z);
    tripping = true; script.push([bump, 0.42, 0.75], [V(c.x - d * 0.12, c.y, c.z), 0.24, 0.12, { spin: d * 2.6, spin0: 0, fall: true }], [a, 0.3, 0.3, { spin: d * 3.68, spin0: d * 2.6, fall: true, done: () => { spin = 0; if (low === i) cur = i; } }]);
    if (low !== i) script.push([path[low], 0.3, 0.26, { spin: d * 6.283, spin0: 0, fall: true, done: () => { spin = 0; cur = low; } }]);
    script.at(-1)[3].done = ((f) => () => { f(); dizzy = 0.9; squash.v = -9; tell(); })(script.at(-1)[3].done);
  }

  /* Nobody scrolls for six seconds: he sits down on the edge, looks around, and then looks at you. */
  const SEATS = [V(-2.62, 0, 0.76), V(1.78, H, zc(0) + 0.79), V(-1.78, 2 * H, zc(1) + 0.79), V(1.78, 3 * H, zc(2) + 0.79), V(0.98, 3 * H + 1.2, zc(3) + 1.87), V(-1.78, 4 * H, zc(3) + 0.79), V(-0.98, 4 * H + 1.2, zc(4) + 1.87), at5(2).add(V(0, 0.02, 0.57))];
  let calm = 0, seated = false, lastTop = stage.top, shy = 0, blink = 2, shut = 0; const cam = { az: 0.4, el: 0.4 };
  function rise() { seated = false; calm = 0; sit.to = 0; wide.v = 8; shut = 0; blink = 1.4; const at = (hop ? hop.to : pos).clone(); script.length = 0; script.push([at, 0.3, 0.5]); if (cur === target) script.push([path[cur], 0.3, 0.2]); }
  /** Something loud happened next to him: 1 the brick, 0.5 the door. */
  function fright(k = 1) { if (reduced || hop || script.length || tripping || (k === 1 ? cur < stops[7] : cur > 1)) return; if (seated) return rise(); calm = 0; wide.v = 8; shut = 0; blink = 1.4; script.push([path[cur], 0.3, 0.42 * k + 0.08]); }
  function mood(dt, time) {
    const moved = Math.abs(stage.top - lastTop) > 1; lastTop = stage.top; shy = Math.max(0, shy - dt); probe.copy(camera.position).sub(guy.position); cam.az = Math.atan2(probe.x, probe.z); cam.el = Math.atan2(probe.y - R, Math.hypot(probe.x, probe.z));
    if (moved || cur !== target || tripping) { if (seated) rise(); calm = 0; } else if (!hop && !script.length && !reduced) calm += dt;
    if (calm > 6 && !seated && !shy) { seated = true; const n = cur === LAST + 3 ? 7 : stops.indexOf(cur, 0); script.push([n < 0 || (n === 7 && cur === LAST) ? pos.clone() : SEATS[n], 0.36, 0.26, { done: () => { if (seated) sit.to = 1; } }]); }
    let x = 0, y = 0; const c = calm - 7.2;
    if (seated && sit.to) {
      const p = c < 4.4 ? -1 : (c - 4.4) % 14; yaw.to = 0.24;
      if (c > 0.4 && c < 1.7) x = -1; else if (c >= 1.7 && c < 3.1) { x = 1.1; y = 0.1; } else if (c >= 3.1 && c < 4.4) { x = 0.5; y = 1; } else if (p >= 0 && p < 7.5) { yaw.to = cam.az; y = cam.el / 0.45; } else if (p >= 7.5 && p < 10) y = -0.9; else if (p >= 10) { x = -0.8; y = 0.7; }
      if (p > 3 && p - dt <= 3) shut = 0.4; // a long, slow blink
    } else if (!hop && stage.pointer.inside && dizzy <= 0) { probe.copy(guy.position).project(camera); x = clamp((stage.pointer.x - probe.x) * 2.2, -1, 1) * 0.8; y = clamp((stage.pointer.y - probe.y) * 1.6, -1, 1) * 0.7; }
    if (!hop && !active && door.busy) { x = -1; y = 0.4; calm = Math.min(calm, 4); }
    if (!hop && active > 0 && (props[active].busy || (active === 7 && dropping))) { const o = active === 7 ? hook.position : props[active].o.position; x = clamp((o.x - guy.position.x) * 1.3, -1, 1); y = active === 7 ? clamp((o.y - guy.position.y - 1) * 0.6, -0.3, 1) : 0.45; if (!seated) calm = Math.min(calm, 4); }
    if (shy > 0) { yaw.to = cam.az; y = cam.el / 0.45; x = Math.sin(shy * 15) * 0.75 * Math.min(1, shy * 1.4); }
    fx.to = x; fy.to = y; face.rotation.set(-fy.step(dt) * 0.45, fx.step(dt) * 0.7, 0);
    blink -= reduced ? 0 : dt; if (blink < 0) { blink = 1.8 + ((time * 7.3) % 3); shut = Math.max(shut, 0.12); } shut -= dt; face.shut(shut > 0 ? 1 : 0); face.wide(clamp(wide.step(dt), 0.6, 1.5));
  }
  /* ---------- where the reader is ---------- */
  let read = 0, active = -1, first = true, next = 0, nearest = 9, stacked = false, col = 0, shown = 0, lines = [];
  const told = () => { const [s, c, v] = String(stage.get('stand', '0,0,0')).split(',').map(Number); stacked = !!s; col = c; shown = v; lines = K.places(stage.get('heading')); };
  const poke = (i) => { if (props[i].poke) props[i].poke(); };
  stage.onSet((name, v) => {
    if (name === 'stand' || name === 'heading') { told(); if (name === 'stand') fit(); }
    if (name === 'next') { next = +v || 0; nearest = 9; if (next && next === active) { poke(next); next = 0; } }
    if (name !== 'press') return; const [what, m] = String(v).split(',');
    if (what === 'trip') trip(); else if (what === 'door') door.poke(); else if (what === 'window') openWindow(+m); else if (+what) { next = 0; poke(+what); }
  });

  /* ---------- camera ---------- */
  const { key, floor } = K.studio(stage, { area: 18, floor: GROUND - 0.32, shade: '#6d6a60', opacity: 0.13, key: 3.1, env: 0.66, blur: 9, from: [-5, 8, 7] });
  // The tower's shadow is as long as the tower. It fades with the distance, or it would lie there as a grey slab.
  floor.material.onBeforeCompile = (s) => {
    s.vertexShader = s.vertexShader.replace('void main() {', 'varying vec2 vFloor;\nvoid main() {\nvFloor = (modelMatrix * vec4(position, 1.)).xz;');
    s.fragmentShader = s.fragmentShader.replace('void main() {', 'varying vec2 vFloor;\nvoid main() {').replace('opacity * (', 'opacity * (1. - smoothstep(4., 11., distance(vFloor, vec2(0., -3.6)))) * (');
  };
  const tgt = V(), probe = V(), LEFT = [[-4.3, GROUND, 1.2], [-4, 0, 0.8], [-4, 0, 0.8], [-4.05, 2 * H, -0.7], [-4.05, 2 * H, -3.7], [-4.05, 4 * H, -3.7], [-3.9, H, -0.75], [-3.9, 3 * H, -3.75], [-4, 2 * H + 1.9, -1.8], [-4, 2 * H + 0.8, -1.8]];
  const RIGHT = [0, [4.05, H, 0.8], [3.3, 2 * H, -2], [4.05, 3 * H, -2.2], [3, 4 * H, -5], [3.3, 4 * H, -5], [3.9, 5 * H, -5.2], [4.05, 5 * H, -5.2]];
  camera.fov = 22; camera.near = 1; const LIGHT = V(-5, 8, 7).normalize(), poses = [], pose = { x: 0, y: 0, z: 0, u: 60, az: 0, el: 0, sx: 0, sy: 0, sunk: 0 }, names = Object.keys(pose), near = { ...pose }, lean = spring(0, 60, 15.5);
  function fit(w = stage.w, h = stage.h) {
    const wide = !stacked, left = wide ? col + 34 : 0, room = w - left;
    const put = (i, o) => { poses[i] = { ...pose, ...o }; };
    if (wide) {
      const u = Math.min(room / 8.1, h / 6.6), sy = h * 0.47;
      // Up to 1000 px wide, the page has a solid strip at its top. In a low window that would cut the tower off.
      const strip = w <= 1000 && h <= 600 ? 70 : 0;
      // The bar at the page's top would cut the crane in two. It comes up behind the tower once this part is out of the picture.
      put(0, { sunk: 1, x: 0.4, y: 5.95, z: zc(2), u: Math.min((h - strip) / 17.9, (w * 0.46) / 9.6), az: 0.5, el: 0.33, sx: w - Math.min(w * 0.235, 0.3 * h + 60), sy: strip + (h - strip) * 0.505 });
      const L = { az: 0.36, el: 0.38, sy };
      put(1, { ...L, x: 0, y: H * 0.86, z: zc(0.5), u }); put(2, { ...L, x: 0, y: 2 * H - 0.5, z: zc(1), u: u * 1.04, az: 0.42 }); put(3, { ...L, x: 0.05, y: 3 * H - 0.3, z: zc(2), u });
      put(4, { ...L, x: 0.1, y: 3.5 * H + 0.1, z: zc(3), u: u * 1.06, az: 0.3 }); put(5, { ...L, x: 0, y: 4 * H + 0.15, z: zc(3), u: u * 1.04, az: 0.42 }); put(6, { ...L, x: 0.1, y: 4.5 * H + 0.2, z: zc(4), u: u * 1.04, az: 0.3 }); put(7, { ...L, x: 0.1, y: 5 * H + 1.2, z: zc(4.5), u: u * 0.96, az: 0.34, el: 0.28 });
    } else {
      const u = clamp(w / 5.1, 62, h / 5.1), sy = h * 0.55, S = { az: 0.34, el: 0.36, sx: w / 2, sy, u }, side = Math.max(0, 3.95 - (w / 2 - 14) / u);
      // The first look at the climber is at the foot of a phone's screen, where only the window's upper part shows. He is all in it.
      put(0, { ...S, x: -side, y: 0.55, z: zc(0), sy: clamp(shown - 70, h * 0.34, sy) }); put(1, { ...S, sy: h * 0.48, x: side, y: H + 0.35, z: zc(0.5) }); put(2, { ...S, x: -side, y: 2 * H + 0.45, z: zc(1.3) }); put(3, { ...S, sy: h * 0.48, x: side, y: 3 * H + 0.45, z: zc(2.5) });
      put(4, { ...S, x: 0.1, y: 3.5 * H + 0.6, z: zc(3) }); put(5, { ...S, x: -side, y: 4 * H + 0.9, z: zc(3.5) }); put(6, { ...S, x: 0.1, y: 4.5 * H + 0.7, z: zc(4) }); put(7, { ...S, sy: h * 0.52, x: Math.min(side, 1.4), y: 5 * H + 0.9, z: zc(4.5), u: u * 0.8 });
    }
    // Slide each view sideways until the nearest edge of the tower clears the text.
    if (wide) for (let i = 1; i < 8; i++) for (let pass = 0; pass < 3; pass++) {
      const p = poses[i]; aim({ ...p, sx: w / 2 }, w, h, 0, 0); let min = w, max = 0;
      for (const q of LEFT) { probe.set(...q).project(camera); if (probe.y > -1.1 && probe.y < 1) min = Math.min(min, ((probe.x + 1) / 2) * w); }
      probe.set(RIGHT[i][0], RIGHT[i][1], RIGHT[i][2]).project(camera); max = ((probe.x + 1) / 2) * w; p.sx = w / 2 + left - min;
      const k = (w - 14 - left) / (max - min); if (k < 0.995) p.u *= k; else break;
    }
    first = true; if (active >= 0) showWindows(active);
  }
  told(); stage.onResize(fit);
  function aim(p, w, h, ax, ay) {
    const az = p.az + ax, el = p.el + ay, dist = h / p.u / (2 * Math.tan((camera.fov * Math.PI) / 360));
    tgt.set(p.x, p.y, p.z); camera.position.set(Math.sin(az) * Math.cos(el), Math.sin(el), Math.cos(az) * Math.cos(el)).multiplyScalar(dist).add(tgt); camera.lookAt(tgt);
    camera.setViewOffset(w, h, w / 2 - p.sx, h / 2 - p.sy, w, h); camera.updateMatrixWorld();
  }
  // Points along everything that can be the tower's left edge, seen from any of these places: [x, z, from y, to y].
  const EDGE = []; for (const [x, z, y0, y1] of [
    [-4.3, 1.2, GROUND - 0.32, GROUND], [-LX, D / 2, GROUND, 0], [-3.96, 0.82, -SLAB, 0], [-LX, zc(0.5), 0, 2 * H], [-3.96, zc(0.5) + 0.12, 2 * H - SLAB, 2 * H], [-LX, zc(2.5), 2 * H, 4 * H], [-3.96, zc(2.5) + 0.12, 4 * H - SLAB, 4 * H],
    [-3.95, zc(1) - 0.35, 2 * H + 0.3, 2 * H + 1.3], [-3.6, zc(1) - 0.55, 2 * H + 1.3, 2 * H + 2], [-3.75, zc(1) + 1.4, 0, 1.5], [-3.62, zc(3) - 0.4, 4 * H, 4 * H + 2.7], [-2.6, zc(5) - 0.35, 4 * H, 5 * H + 3.4], [-3.75, zc(5) - 0.6, 5 * H + 3.2, 5 * H + 4], [-2.35, zc(5) - 0.35, 5 * H + 4, 5 * H + 4.8],
  ]) for (let n = Math.max(1, Math.ceil((y1 - y0) / 0.24)), i = 0; i <= n; i++) EDGE.push(V(x, lerp(y0, y1, i / n), z));
  /** How many px the picture has to go to the right so that nothing in it comes near the words, with the chapter's top `top` px from the window's. */
  function crowding(w, h, top) {
    let by = 0; if (stacked) return by;
    const way = (limit, x, off) => { if (off < SOFT) by = Math.max(by, (limit + GAP - x) * (1 - Math.max(0, off) / SOFT)); };
    for (const p of EDGE) {
      probe.copy(p).project(camera); const x = ((probe.x + 1) / 2) * w, y = ((1 - probe.y) / 2) * h;
      way(col, x, Math.max(-y, y - h)); for (const l of lines) way(l.x + l.w, x, Math.max(l.y + top - y, y - l.y - l.h - top));
    }
    return by;
  }
  const slide = (p, by, w, h) => { if (by > 0) { camera.setViewOffset(w, h, w / 2 - p.sx - by, h / 2 - p.sy, w, h); camera.updateMatrixWorld(); } };
  /** Tells the page where his window and the other three are when the picture rests at stop `i`. */
  function showWindows(i) {
    const w = stage.w, h = stage.h; aim(poses[i], w, h, 0, 0); if (!i) slide(poses[i], crowding(w, h, 0), w, h);
    // Its middle has to be in the picture and clear of what the page lays over the foot: the tray beside the words. Over the words
    // that is two arrows, 122 px from the right, and 20 px of a window beside them will do.
    const from = stacked ? 0 : col, foot = (x) => (!stacked ? 130 : x > w - 142 ? 76 : 10);
    const at = windows.filter(Boolean).map(({ o, m }) => {
      const [a, b] = [[-0.51, -0.12], [0.51, o[3] + 0.1]].map(([x, y]) => stage.project(probe.set(o[0] + x, o[1] + y, sill(m)))), y = (a.y + b.y) / 2;
      // The keyboard's ring is 8 px wide, and stays in the picture where that cuts a window off.
      return a.x < from || b.x > w || y < 100 || y > h - foot(a.x) ? [0, 0, 0, 0] : [a.x, b.y, b.x - a.x, Math.min(a.y, h - 8) - b.y];
    });
    stage.tell('windows', at.map((r) => r.map((n) => n.toFixed(0)).join(',')).join(' '));
  }
  const lx = V(), ly = V(), up = V(0, 1, 0);
  function look(dt) {
    const i = Math.min(6, Math.floor(read)), f = smooth(read - i), a = poses[i], b = poses[i + 1];
    for (const n of names) { const to = lerp(a[n], b[n], f); pose[n] = first ? to : damp(pose[n], to, 7, dt); } first = false; rig.position.y = -8 * smooth(Math.min(1, pose.sunk * 2.2));
    const w = stage.w, h = stage.h, ax = -stage.pointer.sx * 0.07, ay = stage.pointer.sy * 0.04; let p = pose; aim(p, w, h, ax, ay);
    // Lean in on the climber while it trips, without moving it on the screen.
    lean.to = !stacked && active === 0 && tripping ? 1 : 0; const k = clamp(lean.step(dt), 0, 1.05);
    if (k > 0.002) { probe.copy(path[0]).project(camera); near.az = pose.az; near.el = pose.el; near.u = pose.u * (1 + k * 1.05); near.sx = lerp(pose.sx, ((probe.x + 1) / 2) * w, k); near.sy = lerp(pose.sy, ((1 - probe.y) / 2) * h, k); near.x = lerp(pose.x, path[0].x, k); near.y = lerp(pose.y, path[0].y, k); near.z = lerp(pose.z, path[0].z, k); p = near; aim(p, w, h, ax, ay); }
    slide(p, crowding(w, h, Math.min(0, stage.top)), w, h);
    // The light travels with the camera, in whole shadow texels so edges don't shimmer.
    const half = clamp((Math.max(w * 0.62, h) / pose.u) * 0.72, 6.5, 12), sc = key.shadow.camera; if (Math.abs(sc.right - half) > 0.02) { sc.left = sc.bottom = -half; sc.right = sc.top = half; sc.updateProjectionMatrix(); }
    const px = (half * 2) / 1024; lx.crossVectors(up, LIGHT).normalize(); ly.crossVectors(LIGHT, lx); const m = tgt.dot(lx), n = tgt.dot(ly), z = tgt.dot(LIGHT);
    key.target.position.set(0, 0, 0).addScaledVector(lx, Math.round(m / px) * px).addScaledVector(ly, Math.round(n / px) * px).addScaledVector(LIGHT, Math.round(z)); key.position.copy(key.target.position).addScaledVector(LIGHT, 26); key.shadow.camera.far = 60;
  }

  /* ---------- picking ---------- */
  // Toys answer where they stand. The building itself takes you to that part of the story.
  const hits = [], hit = (x, y, z, w, h, d, data) => { const m = mesh(new THREE.BoxGeometry(w, h, d), M.white, { at: [x, y + h / 2, z] }); m.visible = false; Object.assign(m.userData, data); scene.add(m); hits.push(m); return m; };
  [null, [2.94, H, -0.6, 1.5, 1.9, 1.5], [-3.02, 2 * H, zc(1) - 0.55, 1.7, 2.3, 1.2], [2.98, 3 * H, zc(2) - 0.5, 1.7, 1.9, 1.2], [-0.38, 3 * H + 1.2, zc(3) + 1.12, 1.5, 1.7, 1.2], [-3, 4 * H, zc(3) - 0.5, 1.4, 2.7, 1], [0.4, 4 * H + 1.2, zc(4) + 1.2, 1.3, 1.8, 1.1], [3.12, 5 * H, zc(4) - 0.35, 1.2, 1.4, 1.2]].forEach((b, i) => { if (b) hit(...b, { prop: i }); });
  hit(0.4, 5 * H + 1.3, zc(5), 2.2, 2.4, 1.2, { prop: 7 }); rig.add(hit(-1.3, 5 * H + 3, zc(5) - 0.2, 3.6, 1.6, 0.9, { prop: 7 }));
  hit(DOOR[0], 0, sill(1), 1, 1.6, 0.3, { door: true }); for (const w of windows) if (w) hit(w.o[0], w.o[1] - 0.1, sill(w.m), 1.1, 1.15, 0.3, { win: w.m });
  // A wall with two landings leads to the half-way one, up to where the last steps begin.
  walls.forEach((g, m) => {
    const m2 = mesh(g, M.white), land = [1, 2, 3, 5, 7][m]; m2.visible = false; m2.userData.stop = (p) => (MID[m] && dir(m) * p.x < 1.4 ? land - 1 : land); scene.add(m2); hits.push(m2);
    hit(dir(m) * 2.75, (m + 1) * H - 0.3, (zc(m) + zc(m + 1)) / 2, 2.4, 0.3, 2 * D, { stop: () => land }); if (MID[m]) hit(0, m * H + 0.9, sill(m) + 0.6, 2.7, 0.3, 1.2, { stop: () => land - 1 });
  });
  const me = mesh(new THREE.SphereGeometry(0.46, 12, 8), M.white, { at: [0, R, 0] }); me.visible = false; me.userData.me = true; guy.add(me); hits.push(me); let over = 0;
  // At the top he stands in the midst of what answers for the bricks. Whoever points at him there means him.
  const pick = () => { const h = stage.pick(hits); return (h?.object.userData.prop === 7 && stage.pick([me])) || h; };
  stage.onHover(() => { const h = stage.pointer.inside ? pick() : null, i = h?.object.userData.prop ?? 0; stage.tell('cursor', h ? 'pointer' : 'default'); if (i && i !== over && !props[i].busy) props[i].hop.v = 2.6; over = i; });
  stage.onTap(() => {
    const picked = pick(), d = picked?.object.userData; if (!d) return;
    if (d.me) { if (tripping) return; if (!reduced) { calm = Math.min(calm, 5); shy = 1.5; squash.v = -8; } stage.emit('me', ''); } else if (d.prop) poke(d.prop); else if (d.door) door.poke(); else if (d.win) openWindow(d.win); else stage.emit('stop', d.stop(picked.point));
  });

  /* ---------- every frame ---------- */
  let begun = false;
  stage.onFrame((dt, time) => {
    // Whoever has seen it in clay finds it as it stood there, see scripts/unpainted, though it was built while the page went by.
    if (!begun && stage.ready) { begun = true; if (stage.clay) { first = true; active = -1; } }
    for (const p of [...holds]) if ((p.left -= dt) <= 0) { holds.splice(holds.indexOf(p), 1); p.end(); }
    // Where he should be: the landings are at the whole numbers, and the steps between them lie between those.
    read = clamp(+stage.get('read', 0) || 0, 0, 7); const on = Math.min(7, Math.round(read)); if (reduced) read = on;
    const fl = Math.min(6, Math.floor(read)); target = Math.round(lerp(stops[fl], stops[fl + 1], read - fl)); if (on === 7 && target === LAST && placed > 1) target = LAST + 3;
    if (active < 0) { cur = target; pos.copy(path[cur]); } if (on !== active) { active = on; showWindows(on); }
    // The toy that waits for him doesn't act if the reader turns away before he is there.
    if (next) { const far = Math.abs(read - next); nearest = Math.min(nearest, far); if (far > nearest + 0.4) next = 0; }
    look(dt); climb(dt); mood(dt, time); house(dt, time); if (next && next === active && !hop && !tripping && cur === target && (next < 7 || placed > 1 || building)) { poke(next); next = 0; }
    const sq = squash.step(dt), st = hop ? 1 + Math.min(0.14, hop.h * 0.24) * Math.sin(hop.t * Math.PI) : 1, sy = clamp(sq * st, 0.55, 1.35), wob = dizzy > 0 ? Math.sin(dizzy * 26) * 0.22 * dizzy : 0;
    guy.position.copy(pos); guy.rotation.y = yaw.step(dt); skin.scale.set(1 / Math.sqrt(sy), sy, 1 / Math.sqrt(sy)); const down = sit.step(dt); skin.position.y = (hop ? R * 0.05 : reduced ? 0 : Math.sin(time * 2.2) * 0.008) - down * 0.02; skin.rotation.set(-0.12 * down, 0, wob + (seated && calm > 14 ? Math.sin(time * 0.6) * 0.07 * down : 0));
    guy.rotation.z = 0; if (spin) { guy.rotation.z = -spin; const c = Math.cos(spin), s = Math.sin(spin); guy.position.x -= R * s * 1; guy.position.y += R - R * c; }
    // Sitting, his feet hang over the edge and swing.
    for (let n = 0; n < 2; n++) { const f = feet[n], t = hop ? Math.sin(hop.t * Math.PI) : 0, w = Math.sin(time * 3.1 + n * Math.PI) * down; f.position.set((n ? 1 : -1) * lerp(0.14, 0.13, down), 0.05 - t * 0.05 - down * 0.06 + w * 0.03, 0.06 + (n ? 0.09 : -0.09) * t + down * 0.25 + w * 0.04); f.rotation.x = down * 0.5 - w * 0.4; }
    const floorY = hop ? (hop.t < 0.5 ? from.y : hop.to.y) : pos.y, lift = Math.max(0, pos.y - floorY); shadow.position.set(pos.x, floorY + 0.012, pos.z - down * 0.24); shadow.scale.setScalar((1 - Math.min(0.4, lift * 0.5)) * (1 - down * 0.32)); shadow.material.opacity = 0.42 * (1 - Math.min(0.7, lift));
    for (let n = 1; n < props.length; n++) {
      const p = props[n], there = !hop && Math.abs(cur - stops[n]) < (n === 7 ? 4 : 1); if (there && !p.was) { p.was = true; p.act.to = 1; if (!next) p.arrive?.(); } else if (p.was && Math.abs(cur - stops[n]) > 2) { p.was = false; p.act.to = 0; }
      const q = p.hop.step(dt); p.g.position.y = Math.max(0, q * 0.5); p.g.scale.set(1 - q * 0.06, 1 + q * 0.12, 1 - q * 0.06); p.live(time, p.act.step(dt), dt);
    }
    if (active === 7 && placed < 2 && props[7].was) { if (reduced) { placed = 2; carry = 3; stage.keep('laid', 1); } else build(); }
    if (placed > 1) { added[2].position.copy(at5(2)).y -= 0.2; added[2].rotation.set(0, 0, 0); added[2].visible = true; }
    hang(time);
  });
}
