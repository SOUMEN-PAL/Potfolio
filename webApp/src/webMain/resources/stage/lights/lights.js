// The light in the opening, and the cord it hangs on. Pulled by day, Pip hops out of the phone and eats the daylight, and the headline with
// it; pulled by night, he has to give both back. This looks after the cord, how the scene is lit by night, and that the page goes along.
// What Pip does is in show.js, which is fetched only when nothing else is left to fetch, and the cord doesn't wait for it.
//
// The page sets:
//   gap      "l,r"          px from the window's left: the room that the page's bar leaves for the cord
//   grab     "dx,dy" | ""   the ball is held, and so far from where it was taken hold of, in px | it is let go of
//   tug      n              another number each time the cord is to pull itself, for a tap or a key
//   drawn    n              the page has just drawn itself, in this very frame, as `still` asked
// The page hears:
//   cord     "x,y" | ""     where the ball hangs, px from the chapter's top left corner | there is none to pull
//   still    n              draw yourself once more just as you are, and say `drawn`
//   light    "on" | "off"   the light has changed, or is about to
//   turning  "1" | "0"      it is on its way: there is nothing else to do for the page now
import * as K from '../kit.js';
import { developing } from '../state.js';
import { makeNight } from './night.js';
import { makeCord } from './cord.js';
import { makeSides, able } from './sides.js';
const { THREE, clamp, lerp, smooth, spring, reduced } = K, V3 = THREE.Vector3;

/** The opening's colours. */
const SHADE = { day: '#FF5A36', hi: '#FF7450', ink: '#17181C', night: '#111011', lit: '#FF5A36' };
/** On the phone, front to back: the screen's own light, then one lamp in each gap, and one for Pip while he is at work. And how quickly each fades. */
const HUES = [[0.46, 0.46, 0.5], [2.9, 2.35, 3.5], [4.6, 2.7, 0.9], [2.0, 2.4, 4.4], [2.3, 2.9, 3.6], [0, 0, 0]], NEAR = [0.32, 7, 7, 7, 7, 1];
/** In s: how long the light takes when nobody waits for Pip, and how long the page has to draw itself for its picture. */
const SHORT = 0.22, PATIENCE = 0.4;
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

/** parts: what the scene lends, see the end of scenes/top.js. Resolves when the scene is lit; the cord comes later. */
export async function hangLights(stage, parts) {
  const { scene, camera, host } = stage, { rig, layers, toys, lodger, screen } = parts, renderer = K.kit.renderer, page = host.scenes.get('top'), ended = (stage.ended = new AbortController()).signal;
  const night = makeNight(), { shared } = night, sides = makeSides(page, SHADE); let dark = stage.night, show = null, hung = false, stale = true;
  K.dim(scene, false); stage.own = true; stage.wall = -2.3; stage.spot = shared.uSpot; // from here on the scene's lamps are none of the engine's business

  /* ---------- who glows by night, and how ---------- */
  const [bolt, rune, bell, lock, pill, moon, pea] = toys;
  // The Pip who lives between the layers: at night his eyes are full of light, too.
  const lodgerEyes = lodger.children[0].children[0].children.slice(0, 2).map((e) => night.wear(e, { blaze: [1, 0.93, 0.76] })); night.wear(lodger, { own: 0.1 });
  for (const [i, g] of layers.entries()) { night.wear(g, { own: [0, 0.05, 0.05, 0.05, 0.05, 0][i] }); await stage.rest(); }
  night.wear(bolt, { own: 0.86, glow: [0.1, 0.035, 0] }); night.wear(rune, { own: 0.42, glow: [0.03, 0.08, 0.42] }); night.wear(bell, { own: 0.015 }); night.wear(lock, { own: 0.03 }); night.wear(pill, { own: 0.3 }); night.wear(moon, { glow: [0.6, 0.54, 0.43] }); night.wear(pea, { own: 0.4 });
  const halos = [night.halo(bolt, 1.25, [0.3, 0.17, 0.035]), night.halo(rune, 0.95, [0.05, 0.1, 0.5]), night.halo(pill, 1.05, [0.24, 0.07, 0.14]), night.halo(moon, 0.62, [0.24, 0.2, 0.14]), night.halo(pea, 0.42, [0.2, 0.15, 0.36])];
  { const lit = new THREE.Color(SHADE.lit); halos.push(night.halo(rig, 3.6, [0.055 + lit.r * 0.07, 0.055 + lit.g * 0.07, 0.06 + lit.b * 0.07], 1.6)); const wall = new THREE.Color(SHADE.night).getRGB({}, THREE.SRGBColorSpace); shared.uWall.value.set(wall.r, wall.g, wall.b); }
  shared.uHue.value.forEach((v, i) => v.set(...HUES[i])); shared.uNear.value.set(NEAR); let sun = null; scene.traverse((o) => { if (o.isDirectionalLight) sun = o; }); const noon = sun.position.clone();

  /* ---------- the cord ---------- */
  const cord = makeCord(() => flip()), chain = new THREE.InstancedMesh(new THREE.SphereGeometry(1, 14, 10), K.mat.plastic(K.C.butter), cord.p.length - 1), knob = new THREE.Group(), hang = new THREE.Group(), m4 = new THREE.Matrix4();
  knob.add(K.mesh(new THREE.LatheGeometry([[0, -1.25], [0.42, -1.2], [0.78, -1.0], [0.98, -0.66], [1.0, -0.28], [0.86, 0.14], [0.62, 0.52], [0.46, 0.8], [0.4, 0.98]].map((q) => new THREE.Vector2(...q)), 36), K.mat.matte(K.C.white, { roughness: 0.6 })), K.mesh(new THREE.CylinderGeometry(0.36, 0.48, 0.34, 24), K.mat.plastic(K.C.ink), { at: [0, 1.06, 0] })); chain.frustumCulled = false; hang.add(chain, knob); hang.traverse((o) => { o.castShadow = o.receiveShadow = false; }); hang.visible = false; scene.add(hang);
  night.wear(chain, { own: 0.2 }); night.wear(knob, { glow: [0.95, 0.8, 0.52] }); halos.push(night.halo(knob, 0.36, [0.3, 0.2, 0.09], 0.1));
  const hint = document.createElement('div'); hint.className = 'hint'; stage.tags.append(hint); const name = () => { hint.textContent = dark ? 'Lights on' : 'Lights off'; }; name();
  /** Where the headline's first line ends, px from the window's left. */
  const firstLine = () => { const w = sides.headline(), text = w?.box.firstChild; if (!text) return 0; const r = document.createRange(), end = text.data.indexOf('\n'); r.setStart(text, 0); r.setEnd(text, end < 0 ? text.length : end); return r.getBoundingClientRect().right; };
  /** Hangs it in the gap of the page's bar, and as low as the headline lets it. False while the page hasn't said where that is. */
  function fit(fresh) {
    const [l, r] = String(stage.get('gap', '')).split(',').map(Number), line = +stage.get('headlineLine', 0), first = +stage.get('headlineBottom', 0) - 4 * line; if (!(r > l) || !line) return false; stale = false;
    // On a phone held sideways it hangs beside the whole headline, since the bar hides more of it there, and in other wide windows beside the first line.
    const low = parts.low(), end = firstLine(), mid = (l + r) / 2, x = clamp(parts.narrow() ? mid : Math.min(mid, low ? +stage.get('headlineRight', 0) + 64 : end + 44), l + 24, Math.max(l + 24, r - 24));
    cord.place(x, low ? 108 : x > end + 34 ? Math.min(168, stage.h * 0.2, first + line * 1.12 - 20) : Math.max(66, Math.min(86, first - 14)), fresh); if (fresh && reduced) cord.hang(); stage.tell('cord', `${cord.x.toFixed(0)},${cord.len.toFixed(0)}`); return true;
  }
  function swing(dt) {
    const up = -stage.top; hang.visible = hung && up < cord.len + 90; hint.classList.toggle('on', hung && !gone && since > 0.7 && up < 40 && !turn && !asked); if (!hang.visible) return;
    if (stale && !turn) fit(false); cord.step(dt); const { w: W, h: H } = stage, Z = 2.2, u = 2 * Math.tan(camera.fov * Math.PI / 360) * (camera.position.z - Z) / H, X = (x) => (x - W / 2) * u, Y = (y) => (H / 2 - y + up) * u, q = cord.p;
    for (let i = 0; i < q.length - 1; i++) chain.setMatrixAt(i, m4.makeScale(3.4 * u, 3.4 * u, 3.4 * u).setPosition(X(q[i].x), Y(q[i].y), Z)); chain.instanceMatrix.needsUpdate = true;
    const a = q[q.length - 2], b = q[q.length - 1]; knob.position.set(X(b.x), Y(b.y), Z); knob.scale.setScalar((parts.narrow() ? 14 : 16) * u); knob.rotation.z = Math.atan2(b.x - a.x, b.y - a.y); hint.style.transform = `translate(${(b.x + 24).toFixed(1)}px,${(b.y - 15 - up).toFixed(1)}px)`;
  }

  /* ---------- the camera: it moves in on him, is thrown back, and trembles. The headline stays on its wall, so it moves as the wall does ---------- */
  const push = spring(0, 120, 17), jolt = spring(0, 900, 24); let base = 1, moved = false;
  function shoot(dt, clock) {
    base = camera.position.z; if (!show) return; push.to = turn && !turn.cut ? now.push : 0; const p = push.step(dt), j = jolt.step(dt), t = turn && !turn.cut ? now.shake : 0; if (Math.abs(p) + Math.abs(j) + t < 0.0015) { if (moved) { moved = false; for (const e of turn?.words?.both ?? []) e.style.transform = ''; } return; }
    const { star } = show, { h: H } = stage, W = show.WALL, u0 = 2 * Math.tan(camera.fov * Math.PI / 360) * (base - W) / H, z = p * (parts.narrow() ? 1.25 : 2.1) + j * 0.12, x = star.S.x * Math.max(0, p) * 0.34 + (Math.sin(clock * 71) + Math.sin(clock * 47)) * 0.012 * t, y = star.S.y * Math.max(0, p) * 0.34 + (Math.sin(clock * 83 + 2) + Math.sin(clock * 53)) * 0.012 * t - j * 0.05, r = Math.sin(clock * 59) * 0.0032 * t + j * 0.004, s = (base - W) / (base - z - W); moved = true;
    camera.position.set(x, y, base - z); camera.rotation.z = r; for (const e of turn?.words?.both ?? []) e.style.transform = `rotate(${r.toFixed(5)}rad) scale(${s.toFixed(5)}) translate(${(-x / u0).toFixed(2)}px,${(y / u0).toFixed(2)}px)`;
  }

  /* ---------- pulled ---------- */
  // turn: { t, from, top, w, h, words, plan, cut } while the light is on its way. now: Pip's pose. held: the one he was in when he was called back.
  let turn = null, now = null, held = null, since = 9, asked = null, count = 0, hinted = 0, gone = 0; const look = () => (dark ? 'night' : 'day');
  /** Has the page draw itself, so that a picture can be taken of it, or it is known to look as it should. */
  const ask = (then, last = false) => { asked = { last, n: ++count, t: 0, top: page.ground?.y, then }; stage.emit('still', count); watch(); };
  /** Whoever goes to another chapter leaves a scene that isn't drawn any more. This sees to it that it ends all the same. */
  let watched = 0, beat = 0; function watch() { if (!watched) { beat = performance.now(); watched = requestAnimationFrame(guard); } }
  function guard() {
    watched = 0; if (ended.aborted || !(turn || asked || cord.due())) return; const top = page.ground?.y, still = performance.now() - beat > 400, went = (from) => top === undefined || Math.abs(top - from) > 8;
    if (still && cord.due()) cord.now();
    if (asked && (still || went(asked.top))) { const { then } = asked; asked = null; then(false); } if (turn && !turn.cut && went(turn.top)) cut(); if (turn?.cut && still) settle(); watched = requestAnimationFrame(guard);
  }
  function flip() {
    dark = !dark; gone = 1; name(); stage.fns.stir.forEach((f) => f());
    if (asked?.last) { asked = null; sides.end(); }
    if (asked && !turn) { asked = null; stage.emit('turning', '0'); return; } // called back before anything was to be seen
    if (turn && !turn.cut) { held = { ...now }; held.yaw %= Math.PI * 2; held.pitch %= Math.PI * 2; show.letters.hold(); turn.plan = null; turn.from = turn.t = held.out > 0.5 ? show.OUT : 0; turn.thuds = 0; return; }
    if (turn) settle(); if (!show || reduced || !able) quick(); else ask(begin);
  }
  function begin(drawn) {
    const { w, h } = stage, top = stage.top, words = drawn && sides.take() ? sides.begin(-top, w, h, dark) : null; if (!words || !show.letters.adopt(words.day, words.dusk)) { sides.end(); return quick(); }
    turn = { t: 0, from: 0, top, w, h, words, plan: null, cut: 0, thuds: 0 }; held = null; now = pose(0, null); wearBoth(); host.hold(dark ? SHADE.day : SHADE.night); busy(true); watch(); stage.emit('turning', '1'); stage.emit('light', dark ? 'off' : 'on');
  }
  /** While Pip is at work the visitor's own light is out, see torch.js. */
  const busy = (on) => { host.busy = on; host.torch?.wake(); };
  const wearBoth = () => { shared.uDusk.value = parts.light('both'); night.dress(true); };
  /** Without Pip: for those who want no motion, where he couldn't be fetched, and when the page itself has changed the light. */
  function quick(told = false) { const from = dark ? 1 : 0; turn = { t: 0, top: stage.top, w: stage.w, h: stage.h, cut: reduced ? 9 : 0.0001, level: from, quick: true }; watch(); wearBoth(); if (!told) stage.emit('light', dark ? 'off' : 'on'); }
  /** The page's own switch was pressed where the cord doesn't hang. */
  const follow = () => { dark = stage.night; gone = 1; name(); quick(true); };
  /** Somebody goes on before he is done: the light is there at once, and he makes himself small. */
  function cut() {
    busy(false); turn.cut = 0.0001; turn.level = dark && turn.t > show.HIC ? 0 : clamp(now.ball); sides.leave(); host.hold(''); if (sides.shows() !== undefined && sides.shows() !== dark) stage.emit('light', dark ? 'off' : 'on'); stage.emit('turning', '0'); asked = null;
  }
  /** It is over. */
  function settle() {
    const back = turn && !turn.cut && sides.shows() !== dark; turn = held = null; since = 0; if (show) { show.star.away(); show.star.rest(); show.letters.away(); } tug.to = 0; lodger.traverse((m) => { m.layers.mask = 1; }); parts.gaze(null); parts.light(look()); if (!dark) night.dress(false); host.hold('');
    // Called back halfway, the page has the wrong look on: it changes it behind its picture.
    if (back) { sides.cover(); stage.emit('light', dark ? 'off' : 'on'); ask(() => { sides.end(); stage.emit('turning', '0'); }, true); } else { if (!sides.leaving()) sides.end(); stage.emit('turning', '0'); }
    sides.glow(dark, dark && !reduced); busy(false);
  }
  stage.onNight((on) => { if (on !== dark && !turn && !asked) follow(); });

  const pose = (t, room) => (dark ? show.drinks : show.opens)(t, room ?? { words: [0, 0], from: [0, 0], to: [0, 0], phone: [0, 0] });
  /** What he does at this moment, before anything is placed: the camera needs to know it, too. */
  function act(dt) {
    if (!turn || turn.cut) return;
    if (!turn.plan) { for (const e of turn.words.both) e.style.transform = ''; const r = turn.words.day.getBoundingClientRect(); turn.plan = show.star.room(stage.w, stage.h, camera.position.z, r, { bottom: +stage.get('wordsBottom', r.bottom) + stage.top }); show.letters.find(); }
    turn.t += dt; const to = pose(turn.t, turn.plan), k = held ? smooth((turn.t - turn.from) / 0.3) : 1; if (held) { for (const n in to) now[n] = lerp(held[n] ?? 0, to[n], k); } else now = to;
  }
  const tug = spring(0, 190, 10), v = new V3(), lean = new V3(); let ovals = null;
  function perform(dt, clock) {
    const { star, letters } = show, { w: W, h: H } = stage, room = turn.plan, k = held ? smooth((turn.t - turn.from) / 0.3) : 1, kind = dark ? 'drinks' : 'opens', small = turn.cut ? Math.max(0, 1 - turn.cut / SHORT) : 1; if (!room) return;
    const reach = now.wave * room.all, strike = (p, i) => { if (now.wave > 1.25) return 1; const past = (reach - p.distanceTo(star.at)) / room.all * 0.8 + Math.sin(i * 12.7) * 0.02; return past < 0 ? 0.05 : past < 0.045 ? 1 : past < 0.1 ? 0.3 : 1; };
    const eaten = letters.pose(kind, turn.t, room, k, strike, W, H); for (let n = Math.floor(eaten.thuds + 0.6); n > turn.thuds; n--) jolt.v -= 5; turn.thuds = Math.floor(eaten.thuds + 0.6);
    ovals = star.pose(now, room, dt, turn.t, kind, clock, { breath: show.BREATH, burst: show.BURST }, eaten.gulps); lodger.traverse((m) => { m.layers.mask = 0; }); tug.to = turn.cut ? 0 : now.pull;
    if (turn.cut) { star.pip.scale.multiplyScalar(small || 0.001); letters.shrink(small || 0.001); shared.uOn.value *= small; shared.uBallR.value = shared.uEdge.value = 0; shared.uWave.value = 99; return; }
    if (dark) turn.words.halo.style.opacity = (0.62 * eaten.lit).toFixed(3); if (dark ? turn.t > show.GULP : turn.t > show.BURST && now.ball > 0.6) host.hold('');
    // The flat one on the phone's screen watches him.
    const mine = parts.eyes()[0], f = stage.project(screen.localToWorld(v.set((mine.x / 465 - 0.5) * K.PHONE.sw, (0.5 - mine.y / 1037) * K.PHONE.sh, 0))), him = star.toPx(star.at); parts.gaze({ x: clamp((him[0] - f.x) / 160, -1, 1), y: clamp((him[1] - f.y) / 160, -1, 1), open: now.beam > 0.3 || now.mouth > 0.3 ? 0.45 : 1, big: 1 + 0.25 * clamp(now.body) });
    const pr = renderer.getPixelRatio(); for (const i of [0, 1, 2]) shared.uOval.value[i].set(ovals[i].x * pr, (H - ovals[i].y) * pr, ovals[i].a * pr, ovals[i].b * pr); shared.uSpark.value = now.spark;
    const c = star.toPx(v.set(star.at.x, star.at.y, show.WALL)), D = star.at.z - show.WALL; sides.paint(ovals, now.spark, now.wave > 1.25 ? -1 : Math.sqrt(Math.max(0, reach * reach - D * D)) / star.per0(show.WALL), c[0], c[1]);
  }
  /** The toys feel his breath: drawn to him, let go, blown away. So do the phone and the cord. */
  function breeze(dt) {
    const w = tug.step(dt), { star } = show; if (Math.abs(w) < 0.002) return;
    toys.forEach((g, i) => { lean.copy(star.at).sub(g.position); const d = lean.length(); g.position.addScaledVector(lean.normalize(), w * Math.min(0.62, d * 0.24) * (0.75 + 0.1 * (i % 4))); g.rotation.z += w * 0.28 * (i % 2 ? 1 : -1); }); rig.rotation.z += w * 0.035; rig.parent.position.x -= w * 0.06; cord.nudge(-w * (star.toPx(star.at)[0] - cord.x) / stage.w * 60 * dt);
  }
  /** The visitor's own lamp may shine in the face of the Pip on the screen. */
  function dazzled() { const t = host.torch?.now(); if (!t || t.glow < 0.5 || !dark || turn) return parts.dazzle(0); const [a, b] = parts.eyes(), f = stage.project(screen.localToWorld(lean.set(((a.x + b.x) / 930 - 0.5) * K.PHONE.sw, (0.5 - a.y / 1037) * K.PHONE.sh, 0))); parts.dazzle(smooth(clamp(1.5 - Math.hypot(f.x - t.x, f.y + stage.top - t.y) / (t.R * 0.5)))); }
  /** Tells the shaders where the light is, and how much there is of it. */
  function light() {
    const flood = !turn || turn.cut; shared.uFlood.value = flood ? 1 : 0; shared.uLevel.value = turn?.cut ? lerp(dark ? 0 : 1, turn.level, Math.max(0, 1 - turn.cut / SHORT)) : dark ? 0 : 1; shared.uCharge.value = !dark || reduced ? 1 : turn ? 1.3 : 1 + 0.3 * Math.exp(-since / 1.3); for (const h of halos) h.visible = dark || !!turn; for (const e of lodgerEyes) e.uBlaze.value = dark && !turn ? 0.92 : 0;
    // The shadows give a little with a pull on the cord.
    const s = dark || !hung ? 0 : clamp((cord.knob.x - cord.x) / 260, -0.5, 0.5) * 0.5; if (Math.abs(s) > 0.002) sun.position.set(-4 + 10 * s, 8 - 2.4 * Math.abs(s), 6).setLength(noon.length()); else sun.position.copy(noon); if (!dark && !turn) return;
    scene.updateMatrixWorld(); camera.updateMatrixWorld(); const up = Math.tan(camera.fov * Math.PI / 360); shared.uCam.value.set(up * camera.aspect, up, camera.near, camera.far); renderer.getDrawingBufferSize(shared.uRes.value);
    const view = camera.matrixWorldInverse, at = shared.uAt.value, hue = shared.uHue.value, wave = shared.uWave.value, lamp = (p) => (wave > 90 ? 1 : lerp(0.03, 1.25, smooth((wave - p.distanceTo(shared.uBall.value)) / 0.6 + 0.2)));
    at[0].set(0.1, 0.1, layers[0].position.z + 1.1).applyMatrix4(rig.matrixWorld).applyMatrix4(view); hue[0].set(...HUES[0]).multiplyScalar(lamp(at[0]));
    for (let i = 0; i < 4; i++) { const a = layers[i].position.z, b = layers[i + 1].position.z; at[i + 1].set(0.05, 0.35 - i * 0.18, lerp(a, b, 0.55)).applyMatrix4(rig.matrixWorld).applyMatrix4(view); hue[i + 1].set(...HUES[i + 1]).multiplyScalar((0.25 + 0.75 * clamp((a - b - 0.12) / 0.3)) * lamp(at[i + 1])); }
    const act = turn && !turn.cut; if (act) { at[5].copy(show.star.at).applyMatrix4(view); hue[5].set(6.4, 2.9, 0.9).multiplyScalar(clamp(now.body, 0, 1.5)); } else hue[5].set(0, 0, 0); shared.uNear.value[5] = act ? 0.55 : NEAR[5];
  }

  let clock = 0, apart = 0; stage.onFrame((dt) => {
    // While the light was still on its way, the page's switch was pressed.
    apart = turn || asked || stage.night === dark ? 0 : apart + dt; if (apart > 0.3) follow();
    beat = performance.now(); clock += dt; since += dt; if (hung && !gone && !reduced && hinted < 4 && since > 2 + hinted * 5) { hinted++; cord.nudge(1.5); } if (turn || asked || cord.held || chores.length) stage.asleep = 0;
    if (turn && !turn.cut && (Math.abs(stage.top - turn.top) > 8 || stage.w !== turn.w || stage.h !== turn.h)) cut(); // here, too, so that it is done before this frame is drawn
    swing(dt); if (asked && (asked.drawn || (asked.t += dt) > PATIENCE)) { const { then, drawn } = asked; asked = null; then(!!drawn); }
    if (turn) { if (turn.cut) turn.cut += dt; act(dt); } shoot(dt, clock); scene.updateMatrixWorld(); camera.updateMatrixWorld(); if (turn && show && !turn.quick) perform(dt, clock); if (show) breeze(dt); light(); if (dark && !turn) sides.glow(true); dazzled();
    if (turn && (turn.cut ? turn.cut > SHORT : turn.t > (dark ? show.DRINKS : show.OPENS))) { settle(); light(); }
  });
  /** What has to be drawn once before it is seen: [things, whether they wear what they do by night]. */
  const chores = [];
  stage.onDraw((r) => {
    const { shadowMap } = r, auto = shadowMap.autoUpdate, chore = chores.shift();
    if (chore) { const { group, done } = chore, was = scene.children.filter((o) => !o.isLight && o.visible), worn = dark || !!turn; for (const o of was) o.visible = false; shadowMap.autoUpdate = false; night.dress(true); const back = group(); r.setScissorTest(true); r.setScissor(0, 0, 1, 1); r.render(scene, camera); r.clear(); back?.(); if (!worn) night.dress(false); for (const o of scene.children) if (!o.isLight) o.visible = was.includes(o); done(); }
    // While his beams are on nothing stands in the sun, and by night there is none. The visitor's own lamp sees to its shadows itself.
    sun.shadow.autoUpdate = turn && !turn.quick && !turn.cut ? now.beam < 0.02 : !dark || !!turn; if (turn && !turn.cut && show.star.lit()) show.star.shine(r, show.star.lit()); return () => { shadowMap.autoUpdate = auto; };
  });
  let grip = null; stage.onSet((name, value) => {
    if (name === 'gap' || name.startsWith('headline') || name === 'narrow') stale = true; else if (name === 'drawn') { if (asked?.n === +value) asked.drawn = true; } else if (name === 'tug') { if (!hung) return; if (reduced) flip(); else { cord.tug(); watch(); } }
    else if (name === 'grab') { const [dx, dy] = String(value).split(',').map(Number); if (value === '' || !Number.isFinite(dy)) { grip = null; cord.drop(); return; } if (!hung) return; grip ??= { ...cord.knob }; cord.grab(grip.x + dx, grip.y + dy); }
  });
  stage.onResize(() => { stale = true; });
  ended.addEventListener('abort', () => { busy(false); sides.free(); host.hold(''); night.free(); show?.free(); stage.tell('cord', ''); });

  const drawOnce = (group) => new Promise((done) => { chores.push({ group, done }); });
  /** Fetches Pip's part and has the graphics card learn all that is new to it, in the pauses that the page leaves. */
  async function prepare() {
    let made = null; const title = sides.headline()?.text; if (!reduced && able && title) made = await import('./show.js').then(async (m) => { const s = await m.makeShow(stage, night, { group: layers[2], peeks: () => (lodger.visible ? lodger.scale.x : 0) }, title, SHADE); return s && { ...m, ...s }; }).catch((e) => { if (developing) console.error(e); return null; });
    const over = () => { if (ended.aborted) made?.free(); return ended.aborted; }; if (over()) return; const jobs = made ? [made.build()] : [];
    for (const [mesh, , worn] of night.fittings()) { const was = mesh.material; mesh.material = worn; jobs.push(renderer.compileAsync(mesh, camera, scene)); mesh.material = was; await stage.rest(); if (over()) return; }
    for (const h of halos) jobs.push(renderer.compileAsync(h, camera, scene)); await Promise.race([Promise.all(jobs).catch(() => {}), sleep(8000)]); if (over()) return;
    shared.uDusk.value = parts.light('both'); if (!turn) parts.light(look());
    // One after the other, or that one frame would take as long as all of them.
    const only = (o) => { const kin = []; for (let n = o; n.parent && n !== scene; n = n.parent) { for (const s of n.parent.children) if (s !== n && s.visible && !s.isLight) { kin.push(s); s.visible = false; } if (!n.visible) { n.visible = true; kin.push(n); } } return () => { for (const s of kin) s.visible = !s.visible; }; };
    for (const o of [...layers, ...toys, hang]) await drawOnce(() => only(o));
    if (made) { const { star, letters } = made; await drawOnce(() => { star.all(true); return star.away; }); await drawOnce(() => { letters.ready(true); return () => letters.ready(false); }); await drawOnce(() => { star.all(true); star.shine(renderer, 0); return star.away; }); }
    made?.star.rest(); if (!over()) show = made;
  }
  /** The cord comes down as soon as it can. Whoever pulls it before Pip is there gets the light without him. */
  async function lower() { await Promise.race([renderer.compileAsync(hang, camera, scene), sleep(1500)]).catch(() => {}); while (!ended.aborted && !fit(true)) await sleep(200); if (!ended.aborted) { hung = true; since = 0; } }
  if (dark) { night.dress(true); shared.uDusk.value = parts.light('night'); }
  /** Whether the visitor has nothing better to look at, and the browser nothing better to fetch. */
  let calm = 0, down = false; const failed = (e) => { if (developing) console.error(e); };
  stage.onFrame((dt) => { if (calm < 0) return; calm = parts.settled() && !host.covered() ? calm + dt : 0; if (calm > 0 && !down) { down = true; lower().catch(failed); } if (calm > 1.2) { calm = -1; prepare().catch(failed); } });
  if (developing) window.__lights = { stage, night, cord, sides, flip, state: () => ({ dark, hung, ready: !!show, turn: turn && { t: turn.t, cut: turn.cut }, asked: !!asked }), now: () => now, show: () => show };
}
