// The front of the Shelf's counter on wide pages: the project's name in moulded letters that pop out of the plastic,
// a ticket that turns over for the words, and the two arrow buttons in the ramp. What it hears and tells is listed in shelf.js.
import { SVGLoader } from '../three/SVGLoader.js';
import { GLYPHS } from './shelf-letters.js';

export function front(stage, K, { M0, painted, fuse, plate, at, R, FRONT, LIP }) {
  const { THREE, C, mat, mesh, puck, cyl, clamp, lerp, reduced } = K, { scene, camera } = stage;
  const RF = R + FRONT - 0.12;                                   // the radius of the counter's front
  const arc = (phi, r, y, v) => v.set(Math.sin(phi) * r, y, Math.cos(phi) * r - R);
  const _v = new THREE.Vector3();

  /* ---------- the arrow buttons: boost pads let into the ramp, bent along with it ---------- */
  const PAD = { r: R + 1.15, w: 1.16, d: 0.98 };
  /** A flat shape on the ramp, `x` along the curve and `y` towards you, given height. */
  const lay = (shape, depth, e, y) => {
    const bend = (pts) => pts.map((p) => { const a = p.x / PAD.r, r = PAD.r + p.y; return new THREE.Vector2(Math.sin(a) * r, PAD.r - Math.cos(a) * r); });
    const s = new THREE.Shape(bend(shape.getPoints(10)).reverse()); s.holes = shape.holes.map((h) => new THREE.Path(bend(h.getPoints(10)).reverse()));
    const g = new THREE.ExtrudeGeometry(s, { depth: depth - e * 2, bevelEnabled: true, bevelThickness: e, bevelSize: e, bevelOffset: -e, bevelSegments: 3 }); g.rotateX(-Math.PI / 2); g.translate(0, y + e, 0); return mesh(g, M0);
  };
  const long = (w, d, r) => { const p = K.rrect(w, d, r).getPoints(12), out = new THREE.Shape(); const pts = []; p.forEach((a, k) => { const b = p[(k + 1) % p.length], n = Math.max(1, Math.round(a.distanceTo(b) / 0.12)); for (let t = 0; t < n; t++) pts.push(a.clone().lerp(b, t / n)); }); return out.setFromPoints(pts); };
  const rubber = mat.rubber('#0f1013');
  /** A polygon with its corners rounded off. */
  const rounded = (p, r) => { const out = []; p.forEach((b, k) => { const u = p.at(k - 1).clone().sub(b), v = p[(k + 1) % p.length].clone().sub(b), a = b.clone().addScaledVector(u, r / u.length()), c = b.clone().addScaledVector(v, r / v.length()); for (let t = 0; t <= 6; t++) { const h = t / 6; out.push(a.clone().multiplyScalar((1 - h) ** 2).addScaledVector(b, 2 * h * (1 - h)).addScaledVector(c, h * h)); } }); if (THREE.ShapeUtils.isClockWise(out)) out.reverse(); return new THREE.Shape(out); };
  const arrows = [-1, 1].map((dir) => {
    const g = new THREE.Group(), pad = new THREE.Group(); scene.add(g); g.add(pad);
    const rim = long(PAD.w + 0.13, PAD.d + 0.13, 0.31), hole = long(PAD.w + 0.035, PAD.d + 0.035, 0.265); rim.holes.push(new THREE.Path(hole.getPoints()));
    g.add(mesh(fuse([[lay(rim, 0.05, 0.016, -0.022), C.chalk], [lay(hole, 0.03, 0.004, -0.026), '#0b0b0d']]), painted));
    pad.add(mesh(lay(long(PAD.w, PAD.d, 0.25), 0.16, 0.034, -0.07).geometry, rubber));
    // Two arrows painted flat on the pad, square to its edges: same slant, same curve, equal room all round.
    const lights = [0, 1].map((n) => {
      const x = (n - 0.5) * 0.4 * dir, D = 0.33, W = 0.2, L = 0.31, q = (a, y) => new THREE.Vector2(x + dir * (a - (L + W) / 2), y + 0.02);
      const parts = [[lay(rounded([q(0, -D), q(W, -D), q(W + L, 0), q(W, D), q(0, D), q(L, 0)], 0.035), 0.014, 0.003, 0.0865), C.white]];
      const m = mesh(fuse(parts), new THREE.MeshBasicMaterial({ toneMapped: false }), { cast: false, receive: false }); pad.add(m); return m.material;
    });
    const hit = mesh(new THREE.BoxGeometry(PAD.w + 0.1, 0.34, PAD.d + 0.1), M0, { at: [0, 0.05, 0] }); hit.visible = false; hit.userData.dir = dir; g.add(hit);
    return { g, dir, pad, lights, hit, over: 0, held: 0, lit: 0, run: 0, s: K.spring(0, 480, 17) };
  });
  const dim = new THREE.Color('#c8921c'), butter = new THREE.Color(C.butter), hot = new THREE.Color('#fff3cf');
  function stepArrows(dt) {
    for (const a of arrows) {
      a.s.to = a.held ? 1 : a.over * -0.22; a.pad.position.y = -clamp(a.s.step(dt), -0.4, 1.1) * 0.075;
      a.lit = Math.max(0, a.lit - dt * 1.5); a.run += dt * (1 + a.over * 1.6 + a.lit * 5);
      a.lights.forEach((m, n) => { const w = reduced ? 1 : Math.max(0, Math.sin((a.run * 0.75 - n * 0.2) * Math.PI * 2)) ** 1.5; m.color.copy(dim).lerp(butter, Math.max(w, a.over * 0.7, a.lit)).lerp(hot, a.lit * 0.7); });
    }
  }
  const press = (d) => { const a = arrows[d < 0 ? 0 : 1]; a.s.v = 26; a.lit = 1; };
  const placeArrows = (phi, fits) => { for (const { g, dir } of arrows) { g.visible = fits; arc(dir * phi, PAD.r, 0, g.position); g.rotation.y = dir * phi; } };

  /** Where an arrow button is in the window, with its chalk ring and a little room, for the page's own button over it. */
  function padBox(dir, px) {
    const { g } = arrows[dir < 0 ? 0 : 1]; g.updateWorldMatrix(true, false); let x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9;
    for (const [more, y] of [[0.13, 0], [0, 0.1]]) for (const x of [-1, 1]) for (const z of [-1, 1]) { const q = px(_v.set(x * (PAD.w + more) / 2, y, z * (PAD.d + more) / 2).applyMatrix4(g.matrixWorld)); x0 = Math.min(x0, q.x); x1 = Math.max(x1, q.x); y0 = Math.min(y0, q.y); y1 = Math.max(y1, q.y); }
    return { x: x0 - 6, y: y0 - 6, w: x1 - x0 + 12, h: y1 - y0 + 12 };
  }

  /* ---------- the name ---------- */
  const loader = new SVGLoader(), geos = new Map(), words = new THREE.Group(), drawer = new THREE.Group(); drawer.visible = false; scene.add(words, drawer); // the letters that were cut, so that they go when the scene does
  const ruler = document.createElement('canvas').getContext('2d'); ruler.font = `400 100px ${K.FONT.display}`;
  /** A letter as a chalk face on an ink back that is a little larger all round. One em is one unit; the back lies on z = 0. */
  function letter(c) {
    if (geos.has(c)) return geos.get(c);
    const shapes = loader.parse(`<svg xmlns="http://www.w3.org/2000/svg"><path d="${GLYPHS[c]}"/></svg>`).paths.flatMap((p) => p.toShapes()), w = ruler.measureText(c).width * 10;
    const cut = (depth, z, o) => { const g = new THREE.ExtrudeGeometry(shapes, { depth, bevelEnabled: true, curveSegments: 5, bevelSegments: 2, ...o }); g.translate(-w / 2, 0, z); g.scale(0.001, 0.001, 0.001); return mesh(g, M0); };
    const g = fuse([[cut(64, 0, { bevelThickness: 20, bevelSize: 14, bevelOffset: 26 }), C.ink], [cut(52, 84, { bevelThickness: 24, bevelSize: 16, bevelOffset: -14 }), C.chalk]]);
    geos.set(c, g); drawer.add(mesh(g, painted)); return g;
  }
  // The rest of the alphabet is cut in quiet moments, one letter at a time.
  stage.onEnter(async () => { for (const c of Object.keys(GLYPHS)) { await stage.wait(0.12); if (box) letter(c); } });
  let box = null, set = [], leaving = [], size = 0.5, base = -1; const AIR = 0.024;   // a little more room between letters than on paper, for their backs
  /** The angle on the counter's front that is `at` px from the window's left, at height y, as `px` projects it. */
  const angleAt = (at, y, px, r = RF) => { let a = -0.75, b = 0.75; for (let i = 0; i < 30; i++) { const m = (a + b) / 2; if (px(arc(m, r, y, _v)).x < at) a = m; else b = m; } return a; }, live = (v) => stage.project(v);
  function setName(name, dir = 1) {
    if (!box) return;
    leaving.push(...set.map((l) => { l.s.to = 0; l.out = 0; return l; })); set = [];
    const xs = [], text = [...name]; text.forEach((c, i) => { if (c === ' ') return; const end = ruler.measureText(name.slice(0, i + 1)).width / 100 + i * AIR, wide = ruler.measureText(c).width / 100; xs.push([c, end - wide / 2]); });
    const wide = ruler.measureText(name).width / 100 + (text.length - 1) * AIR, low = /[gjpqyQ]/.test(name) ? 0.2 : 0, y = -LIP - box.tall * 0.5, a = angleAt(box.name.x, y, box.px, RF + 0.08), b = angleAt(box.name.x + box.name.w, y, box.px, RF + 0.08);
    size = Math.min(((b - a) * RF) / wide, box.tall * (low ? 0.6 : 0.66)); base = y - (0.71 - low) * size / 2;
    xs.forEach(([c, x], i) => {
      const phi = a + (x * size) / RF, m = mesh(letter(c), painted), g = new THREE.Group(); g.add(m); words.add(g); g.rotation.y = phi; m.scale.setScalar(size); g.visible = false;
      const order = dir > 0 ? i : xs.length - 1 - i; set.push({ g, m, phi, half: ruler.measureText(c).width / 200 * size, wait: reduced ? 0 : 0.1 + order * 0.032, s: K.spring(reduced ? 1 : 0, 330, 15), p: K.spring(0, 380, 13), way: ((i * 37) % 7) / 3.5 - 1 });
    });
  }
  let finger = null;
  function stepName(dt) {
    const near = finger === null || !box ? null : angleAt(finger, base, live);
    for (const l of [...leaving, ...set]) {
      const out = l.out !== undefined; if (!out && (l.wait -= dt) > 0) continue; if (!out && !l.s.to) l.s.to = 1;
      if (out) { l.out += dt * 9; if (l.out >= 1 || reduced) { words.remove(l.g); leaving.splice(leaving.indexOf(l), 1); continue; } }
      const s = out ? Math.max(0, 1 - l.out) * clamp(l.s.x, 0, 1) : l.s.step(dt); l.g.visible = s > 0.02;
      l.p.to = near !== null && Math.abs(near - l.phi) * RF < l.half ? 1 : 0; const p = out ? 0 : clamp(l.p.step(dt), -0.5, 1.1);
      arc(l.phi, RF - (1 - s) * 0.24 * size - p * 0.075 * size, base - (1 - clamp(s, 0, 1)) * 0.1 * size, l.g.position);
      l.m.rotation.set((1 - s) * -0.5, 0, (1 - s) * 0.35 * l.way); l.m.scale.setScalar(size * lerp(0.72, 1, s));
    }
  }

  /* ---------- the ticket ---------- */
  const board = new THREE.Group(), turner = new THREE.Group(), spot = new THREE.Vector3(), _m = new THREE.Matrix4(); scene.add(board); board.add(turner);
  let ticket = null, turn = 0, turnV = 0, goal = 0, unit = 100;
  // A rounded box, blurred: drawn off the canvas, so that only its shadow lands on it.
  const soft = K.canvasTex(320, 192, (g) => { g.shadowColor = '#fff'; g.shadowBlur = 26; g.shadowOffsetX = 640; g.fillStyle = '#fff'; g.beginPath(); g.roundRect(32 - 640, 32, 256, 128, 20); g.fill(); });
  const EDGE = 0.052, FACE = 0.0365;                             // how far the frame stands round the paper, and the paper before the board's middle
  function buildTicket() {
    for (const g of [board, turner]) for (const m of [...g.children]) if (m.isMesh) { m.geometry.dispose(); g.remove(m); }
    const w = ticket.w / unit + EDGE * 2, h = ticket.h / unit + EDGE * 2, r = 0.15, side = w / 2 + 0.1;
    const rim = K.rrect(w - 0.04, h - 0.04, r - 0.02), hole = K.rrect(w - EDGE * 2, h - EDGE * 2, r - EDGE); rim.holes.push(new THREE.Path(hole.getPoints(8).reverse()));
    const frame = new THREE.ExtrudeGeometry(rim, { depth: 0.09, bevelEnabled: true, bevelThickness: 0.02, bevelSize: 0.02, bevelSegments: 3, curveSegments: 8 }); frame.translate(0, 0, -0.045);
    turner.add(mesh(fuse([[mesh(frame, M0), C.ink], [plate(w - 0.06, h - 0.06, 0.07, r - 0.03, M0, { bevel: 0.006, segs: 1, curve: 8 }), C.chalk]]), painted, { cast: false, receive: false }));
    // A soft shade on the counter instead of a cast shadow, which would fall past it onto the floor. (Soft shadow maps draw what receives a shadow too.)
    const shade = mesh(new THREE.PlaneGeometry(w * 1.25, h * 1.5), new THREE.MeshBasicMaterial({ color: '#7a1c04', map: soft, transparent: true, opacity: 0.55, depthWrite: false, toneMapped: false }), { cast: false, receive: false, at: [0.08, -0.1, -0.09] }); shade.material.userData.shade = true; board.add(shade);
    const parts = [];
    for (const s of [-1, 1]) parts.push(
      [at(cyl(0.032, 0.032, 0.16, M0, { seg: 16 }), s * (w / 2 + 0.02), 0, 0, 0, 0, Math.PI / 2), '#8b8e97'],
      [at(puck(0.092, 0.075, 0.026, M0, { seg: 28 }), s * side, 0, 0, 0, 0, Math.PI / 2), C.butter]);
    board.add(mesh(fuse(parts), painted, { cast: false, receive: false }));
    paper = mesh(new THREE.PlaneGeometry(ticket.w / unit, ticket.h / unit), ink, { cast: false, receive: false, at: [0, 0, FACE] }); turner.add(paper);
  }
  // The words are the page's own while the ticket lies still. While it turns they are on the paper, just as the page set them, and
  // the page hides its own. `printed` is the project whose words are on the paper, `want` the one in front, and `own` the one the page writes.
  // The paper has a pixel for each of the window's, mixed with what is under it as a browser mixes them, so that nobody sees the change.
  const ink = new THREE.ShaderMaterial({
    uniforms: { map: { value: null } }, transparent: true, depthWrite: false, polygonOffset: true, polygonOffsetFactor: -2, blending: THREE.CustomBlending, blendSrc: THREE.OneFactor, blendDst: THREE.OneMinusSrcAlphaFactor,
    vertexShader: 'varying vec2 u;void main(){u=uv;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}', fragmentShader: 'uniform sampler2D map;varying vec2 u;void main(){gl_FragColor=texture2D(map,u);}',
  });
  let sheet = null, paper = null, printed = -1, want = -1, own = +stage.get('plain', -1), half = false, next = null;
  function draw(text) {
    const [index, ...things] = text.split('\n'), sharp = Math.max(1, K.kit.renderer.getPixelRatio()); printed = +index;
    const paint = (g) => {
      g.scale(sharp, sharp); g.textBaseline = 'alphabetic';
      for (const thing of things) {
        const [kind, ...at] = thing.split(' '), [x, y, a, b, c, d] = at.map(Number);
        if (kind === 'R') { g.fillStyle = at[5]; g.beginPath(); g.roundRect(x, y, a, b, c); g.fill(); } else { g.fillStyle = C.ink; g.font = `${b} ${a}px ${K.FONT.text}`; g.fillText(at.slice(4).join(' '), x, y); }
      }
    };
    const w = Math.round(ticket.w * sharp), h = Math.round(ticket.h * sharp);
    if (sheet?.image.width === w && sheet.image.height === h) return sheet.redraw(paint);
    // macOS thickens the letters on a canvas, but not the page's. Only a canvas on the page can be told not to.
    sheet?.dispose(); sheet?.image.remove(); ink.uniforms.map.value = sheet = K.canvasTex(w, h); sheet.premultiplyAlpha = true; sheet.colorSpace = THREE.NoColorSpace;
    sheet.image.style.cssText = 'display:none;-webkit-font-smoothing:antialiased;-moz-osx-font-smoothing:grayscale'; stage.tags.append(sheet.image); sheet.redraw(paint);
  }
  /** The page has set the words anew: another project's, or the same ones for another size of the ticket. */
  function print(text) { if (!ticket || !text) return; if (half) next = text; else draw(text); }
  /** Project i comes to the front: turns the ticket over, up or down. The words change while it is edge on. */
  function flip(dir, i) { want = i; if (!ticket || reduced || half) return; half = true; goal = Math.PI * (dir > 0 ? 1 : -1); turnV += dir * 5; }
  function stepTicket(dt) {
    if (!ticket) return;
    board.position.copy(spot).applyMatrix4(camera.matrixWorld); board.quaternion.copy(camera.quaternion);
    if (turn || turnV || goal) {
      const n = Math.max(1, Math.ceil(dt / 0.006)), h = dt / n; for (let i = 0; i < n; i++) { turnV += (190 * (goal - turn) - 14.5 * turnV) * h; turn += turnV * h; }
      if (goal && Math.abs(turn) > Math.PI / 2) { turn -= goal; goal = 0; half = false; if (next) draw(next); next = null; }
      if (!goal && Math.abs(turn) < 0.001 && Math.abs(turnV) < 0.01) turn = turnV = 0;
      // Turning, it comes out towards you, so that its far edge clears the counter.
      turner.rotation.x = turn; turner.position.z = Math.abs(Math.sin(turn)) * (ticket.h / unit / 2 + EDGE);
    }
    const lies = !turn && !turnV && !goal && printed === want; stage.tell('flat', lies ? want : -1); paper.visible = !lies || own !== printed;
  }

  /* ---------- all of it ---------- */
  return {
    arrows, press, placeArrows, padBox, setName, flip, print,
    /** The page writes the words of project i on the resting ticket itself. */
    plain(i) { own = i; },
    /** The pointer is x px from the window's left; null while it isn't over the letters. */
    point(x, y) { finger = x !== null && box && y > box.name.y && y < box.name.y + box.name.h && x < box.name.x + box.name.w + 20 ? x : null; },
    /** Cuts the letters of a name, with rests in between. */
    async cut(name) { for (const c of new Set(name)) if (GLYPHS[c]) { await stage.rest(); letter(c); } },
    /** Wide pages: `tall` is the height of the front in units and `full` that of the whole view in px, `name` and `at` the boxes of the name and the ticket, and `px` what tells where a point is. */
    layout(o) {
      const on = !!o; words.visible = board.visible = on; if (!on) { box = ticket = null; for (const l of [...set, ...leaving]) words.remove(l.g); set = []; leaving = []; stage.tell('flat', -1); return; }
      box = o; ticket = o.at; camera.updateMatrixWorld();
      // As near as the nearest corner of the front behind it needs, square to the camera, so that its words are plain text at rest.
      let near = Infinity; for (const x of [ticket.x, ticket.x + ticket.w / 2, ticket.x + ticket.w]) { const phi = angleAt(x, -LIP - o.tall / 2, o.px); for (const y of [-LIP, -LIP - o.tall]) near = Math.min(near, -arc(phi, RF, y, _v).applyMatrix4(camera.matrixWorldInverse).z); }
      // The paper is what is as large as the page's own words and just where they are. The board's middle is behind it.
      const d = near - 0.13 - FACE; unit = o.full / 2 / Math.tan((camera.fov * Math.PI) / 360) / d;
      spot.set((ticket.x + ticket.w / 2) / stage.w * 2 - 1, 1 - (ticket.y + ticket.h / 2) / stage.h * 2, 0.5).applyMatrix4(_m.copy(camera.projectionMatrix).invert()); spot.multiplyScalar(-d / spot.z); spot.z -= FACE;
      buildTicket(); turn = turnV = goal = 0; turner.rotation.x = 0; turner.position.z = 0; half = false; next = null; const text = stage.get('print'); if (text) draw(text);
    },
    step(dt) { stepArrows(dt); stepName(dt); stepTicket(dt); },
  };
}
