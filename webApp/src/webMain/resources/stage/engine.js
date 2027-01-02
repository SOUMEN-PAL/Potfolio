// Draws every chapter's 3D scene onto one canvas that sits between the coloured grounds and the page. host.js starts it, and
// says where things are: a scene never looks at the page itself.
import * as K from './kit.js';
import { developing } from './state.js';
const { THREE, damp, clamp, reduced, dev } = K;

/** How far from the browser window, in heights of it, a scene is built in any case, and how far away it may be taken down again. */
const NEAR = 1.5, FAR = 4;
/**
 * How much all scenes together may weigh, in MB (see `weigh`). While they are lighter none is taken down, so whoever comes back finds
 * it as it was. A phone's browser throws away a page that takes too much, and says nowhere how much that is: there it is enough for
 * the opening and one or two chapters, and unpainted clay stands in for the others until they are built again.
 */
const ROOM = (navigator.deviceMemory ?? 8) < 8 || matchMedia('(pointer: coarse)').matches ? 100 : 600;
/** After so many ms in which nobody does anything, one more scene is built that isn't needed yet. */
const QUIET = 1500;
/** The pictures that a chapter's scene waits for while it is built. */
const PICTURES = { beacon: ['s_ev_1', 's_ev_3'], shelf: ['s_quotify_1', 's_veggito_1', 's_stock_up_1'], story: ['s_veggito_1'] };

/** What each scene module gets. See its fields: scene, camera, w, h, time, pointer, top, tall, vw, vh, progress, view. */
class Stage {
  constructor(told, host, tags) {
    this.told = told; this.host = host; this.name = told.name; this.chapter = told.name.split('/')[0];
    this.scene = new THREE.Scene(); this.camera = new THREE.PerspectiveCamera(28, 1, 0.1, 120); this.camera.position.set(0, 0, 10);
    this.w = this.h = 1; this.time = this.asleep = 0; this.reduced = reduced; this.seen = this.ready = false;
    /** The still that the visitor saw in the scene's place until it was ready, by its name in unpainted.js: the scene may begin as it is there. Undefined if there was none. */
    this.clay = undefined;
    /** While the paint runs over that, see paint.js. */
    this.wet = null;
    /** The light is off in its chapter. */
    this.night = !!host.night(this.chapter);
    /** The scene sees to its light itself, by day and by night. */
    this.own = false;
    /** Pointer over the stage, -1..1 with y up; sx/sy are smoothed and rest at 0. */
    this.pointer = { x: 0, y: 0, sx: 0, sy: 0, inside: false, down: false }; this.grip = { sx: 0, sy: 0, lx: 0, ly: 0, moved: false };
    /** The chapter's top edge and height, and the browser window's size, in CSS px. */
    this.top = 0; this.tall = this.vw = this.vh = 1;
    /** 0 while the chapter's top is at the viewport's top, 1 when its bottom reaches the bottom (for pinned chapters). */
    this.progress = 0;
    /** 0 as the stage enters from below, 0.5 centred, 1 as it leaves at the top. */
    this.view = 0;
    this.fns = { frame: [], draw: [], resize: [], enter: [], tap: [], drag: [], hover: [], set: [], stir: [], press: [], night: [] }; this.labels = []; this.hidden = null; this.ray = new THREE.Raycaster();
    /** When it was last on screen, how much it weighs, whether its shadows were given back meanwhile, and (sought) whether the page went to it by a jump. */
    this.used = this.weight = 0; this.parked = true; this.awaited = this.aimed = () => false; this.sought = false;
    /** The name tags' layer, as big as the window onto the scene and cut off at its edges. Classes on it style them all. */
    this.tags = document.createElement('div'); this.tags.className = 'tags'; this.tags.dataset.scene = this.name; tags.append(this.tags); this.tags.classList.toggle('night', !!host.night(this.chapter)); this.placed = '';
  }
  onFrame(f) { this.fns.frame.push(f); }            // (dt, time) every drawn frame
  onDraw(f) { this.fns.draw.push(f); }              // (renderer) right before each time it is drawn; what this returns is called right after
  onResize(f) { this.fns.resize.push(f); if (this.w > 1) f(this.w, this.h); } // (w, h) in CSS px; set the camera distance here
  onEnter(f) { this.fns.enter.push(f); }            // once, when a third of the stage is on screen
  onTap(f) { this.fns.tap.push(f); }                // () a click or tap that wasn't a drag
  onDrag(f) { this.fns.drag.push(f); }              // (dx, dy, phase) px; phase is 'move' | 'end'
  onHover(f) { this.fns.hover.push(f); }            // () pointer moved
  onPress(f) { this.fns.press.push(f); }            // (act, touch) a button or finger went 'down', came 'up', or the browser took it: 'cancel'. Told before the tap or the drag's end
  onSet(f) { this.fns.set.push(f); }                // (name, value) the page set something from now on; get() has what it set before
  onStir(f) { this.fns.stir.push(f); }              // () the visitor did something, anywhere on the page
  onNight(f) { this.fns.night.push(f); if (this.night) f(true); } // (on) the light went off or on in the chapter. The studio's own lamps know already
  /** What the page last set `name` to. */
  get(name, or) { return this.told.values.get(name) ?? or; }
  /** Something happened: the page hears of it once. */
  emit(name, value) { this.host.emit(this.name, name, value); }
  /** How something is now: the page hears of it when it changes, and again when somebody new listens. */
  tell(name, value) { this.host.emit(this.name, name, value, true); }
  /** Sets something itself, for get() to find when the scene is built again after having been taken down. */
  keep(name, value) { this.told.values.set(name, value); }
  /**
   * Nothing in the scene moves. For a scene to call from onFrame in every frame that is so: it isn't drawn again then until `sec`
   * seconds have gone by, or until the page or the visitor stirs. Time stands still meanwhile.
   */
  sleep(sec) { this.asleep = sec; }
  /** The light goes off or on. */
  dim(on) { if (on === this.night) return; this.night = on; if (!this.own) K.dim(this.scene, on); this.tags.classList.toggle('night', on); this.fns.night.forEach((f) => f(on)); }
  /** A name tag; pin it with label(). */
  tag(text) { const e = document.createElement('div'); e.className = 'tag'; e.textContent = text; this.tags.append(e); return e; }
  /**
   * Await this between the parts of a scene while building it. The visitor may be scrolling towards it, so the work is cut in
   * slices that fit beside the page's own in a frame. It returns at once while there is time left in the slice.
   */
  rest() { return performance.now() < slice && (!first || first === this) ? undefined : nap(this); }
  /** Nearest hit among objects under the pointer, or null. */
  pick(objects) { this.ray.setFromCamera(this.pointer, this.camera); return this.ray.intersectObjects(objects, true)[0] ?? null; }
  /** Pins a tag to a 3D object or Vector3. */
  label(el, target, { dx = 0, dy = 0, ax = 0.5, ay = 0.5 } = {}) { const l = { el, target, dx, dy, ax, ay, on: true }; this.labels.push(l); return l; }
  /** Makes a K.buddy() this chapter's hidden ball: finding him (a click or tap) counts, and the stage draws and moves him. One per chapter. `caught` says whether he was found. */
  hide(pip) {
    this.hidden = pip; this.caught = !!this.get('caught'); let t = 0, at = null, settle = 0;
    let wait = 0.2; // the scene puts him in his place in its first frame
    // The keyboard's way to him is a key the page puts over him, there only while he is. He bobs all the time, so the page only
    // hears of real moves (and once more when he has come to rest): an idle scene must not make it redraw.
    this.onSet((name, v) => { if (name !== 'catch' || !+v) return; if (this.reach()) this.found(); else this.emit('pip', 'warmer'); });
    this.fns.frame.push((dt, time) => {
      t += dt; const q = this.project(pip); pip.look((this.pointer.inside ? this.pointer.x * this.w / 2 + this.w / 2 - q.x : Math.sin(time * 0.7) * 160) / 260, (this.pointer.inside ? q.y - (1 - this.pointer.y) * this.h / 2 : 20) / 260); pip.step(dt, time);
      settle -= dt; if ((wait -= dt) > 0) return; wait = 0.2;
      const on = shown(pip) && !q.behind && q.x > 0 && q.x < this.w && q.y > 0 && q.y < this.h + 40; if (!on) { at = null; return this.tell('pip', 'gone'); }
      const head = this.project(pip.localToWorld(new THREE.Vector3(0, pip.r, 0))), far = at ? Math.hypot(head.x - at.x, head.y - at.y) : 1e9;
      if (far < 4 || (far < 24 && !(at.first && settle <= 0))) return; at = { x: head.x, y: head.y, first: far >= 24 }; settle = 0.8;
      this.tell('pip', `${head.x.toFixed(0)},${head.y.toFixed(0)}`);
    });
    return pip;
  }
  found() { this.hidden.hop(); this.caught = true; this.keep('caught', 1); this.emit('pip', 'found'); }
  /** Is he the first solid thing along the ray? A ray finds hidden things too, and those that are in something hidden. */
  front(p) { const h = this.ray.intersectObjects(this.scene.children, true).find((x) => x.object.isMesh && shown(x.object) && !x.object.material.transparent); for (let n = h?.object; n; n = n.parent) if (n === p) return true; return false; }
  spotted() { const p = this.hidden; return !!p && shown(p) && !!this.pick([p]) && this.front(p); }
  /** The same without a pointer: does any part of his face show? */
  reach() { const p = this.hidden; return shown(p) && [[0, 1], [0, 1.7], [-0.6, 1.3], [0.6, 1.3], [0, 0.4]].some(([x, y]) => { this.ray.setFromCamera(p.localToWorld(new THREE.Vector3(x * p.r, y * p.r, 0)).project(this.camera), this.camera); return this.front(p); }); }
  /** Stage px position of a 3D object or Vector3. */
  project(t) { const v = t.isVector3 ? t.clone() : t.getWorldPosition(new THREE.Vector3()); v.project(this.camera); return { x: (v.x + 1) / 2 * this.w, y: (1 - v.y) / 2 * this.h, behind: v.z > 1 }; }
  /** Runs fn(0..1) over `sec` seconds; resolves when done. Instant when motion is reduced. */
  tween(sec, fn, e = K.ease.inOut) {
    if (reduced || sec <= 0) { fn(1); return Promise.resolve(); }
    return new Promise((done) => { let t = 0; const step = (dt) => { t = Math.min(1, t + dt / sec); fn(e(t)); if (t === 1) { this.fns.frame.splice(this.fns.frame.indexOf(step), 1); done(); } }; this.fns.frame.push(step); });
  }
  /** Waits in stage time (pauses while off screen). Near-instant when motion is reduced. */
  wait(sec) { return new Promise((done) => { let t = 0; const step = (dt) => { if ((t += dt) >= (reduced ? 0.05 : sec)) { this.fns.frame.splice(this.fns.frame.indexOf(step), 1); done(); } }; this.fns.frame.push(step); }); }
  /** What the pointer did, x and y in CSS px from the stage's top left corner. */
  point(act, x, y, touch) {
    const p = this.pointer, g = this.grip, set = () => { p.x = (x / this.w) * 2 - 1; p.y = 1 - (y / this.h) * 2; }, hover = () => this.fns.hover.forEach((f) => f());
    if (act === 'move') {
      set(); p.inside = !touch || p.down;
      if (p.down) {
        const dx = x - g.lx, dy = y - g.ly; g.lx = x; g.ly = y;
        // The page keeps a finger to itself until it has clearly gone sideways. That first stretch comes all at once, so it isn't turned into speed.
        if (touch && !g.moved) g.moved = true;
        else { if (Math.hypot(x - g.sx, y - g.sy) > 6) g.moved = true; if (g.moved) this.fns.drag.forEach((f) => f(dx, dy, 'move')); }
      }
      hover();
    } else if (act === 'leave') { p.inside = false; hover(); }
    else if (act === 'down') { set(); p.down = true; g.touch = touch; g.moved = false; g.sx = g.lx = x; g.sy = g.ly = y; this.fns.press.forEach((f) => f(act, touch)); }
    else if (p.down) {
      p.down = false; set(); this.fns.press.forEach((f) => f(act, touch)); if (g.moved) this.fns.drag.forEach((f) => f(0, 0, 'end')); else if (act === 'up') { if (this.spotted()) this.found(); else this.fns.tap.forEach((f) => f()); }
      if (touch || x < 0 || y < 0 || x > this.w || y > this.h) { p.inside = false; hover(); }
    }
  }
  /** win is the window onto the scene, ground the chapter it belongs to. A scene is fitted before it is built, so it can go by its size. */
  fit(win, ground, vw, vh) {
    const other = vw !== this.vw || vh !== this.vh; this.vw = vw; this.vh = vh; if (ground.y !== this.top) { this.top = ground.y; this.fns.stir.forEach((f) => f()); } this.tall = ground.h;
    if (other || win.w !== this.w || win.h !== this.h) { this.w = win.w; this.h = win.h; this.camera.aspect = this.w / this.h; this.camera.updateProjectionMatrix(); this.fns.resize.forEach((f) => f(this.w, this.h)); }
  }
  /** held: the paint is still running over the clay that stood here. The scene is all there, and waits as it was built. */
  frame(dt, win, ground, vw, vh, held = false) {
    this.fit(win, ground, vw, vh);
    this.progress = clamp(-ground.y / Math.max(1, ground.h - vh)); this.view = clamp((vh - win.y) / (vh + win.h));
    // Without motion the view goes where the pointer is in one step, and that would be a jump away from the clay: one that only rests there counts when it stirs.
    if (this.wet && reduced) this.pointer.inside = false;
    const p = this.pointer; p.sx = damp(p.sx, p.inside ? p.x : 0, 5, dt); p.sy = damp(p.sy, p.inside ? p.y : 0, 5, dt);
    if (!reduced) this.time += dt;
    if (!this.seen && !held && Math.min(win.y + win.h, vh) - Math.max(win.y, 0) > Math.min(win.h, vh) * 0.33) { this.seen = true; this.fns.enter.forEach((f) => f()); }
    this.asleep = 0; for (const f of [...this.fns.frame]) f(dt, this.time);
    if (this.labels.length) { this.scene.updateMatrixWorld(); this.camera.updateMatrixWorld(); for (const l of this.labels) { const q = this.project(l.target); q.x = clamp(q.x, -400, this.w + 400); q.y = clamp(q.y, -400, this.h + 400); l.el.style.transform = `translate(${(q.x + l.dx).toFixed(1)}px,${(q.y + l.dy).toFixed(1)}px) translate(${-l.ax * 100}%,${-l.ay * 100}%)`; l.el.style.visibility = l.on && !q.behind ? 'visible' : 'hidden'; } }
  }
  /** Keeps the tags' layer on the window, down to `end`; null takes it off the page. It lies over the paint, so while that runs none show. */
  place(win, end) {
    const css = win ? `transform:translate(${win.x}px,${win.y}px);width:${win.w}px;height:${end - win.y}px${this.wet ? ';opacity:0' : ''}` : 'display:none';
    if (css !== this.placed) this.tags.style.cssText = this.placed = css;
  }
  free() {
    this.wet?.end(); this.wet = null;
    if (this.pointer.down) try { this.point('cancel', 0, 0, true); } catch { /* It broke before it was done with the press. */ } // a scene may listen to the window while something is held
    this.ended?.abort(); // for a scene that listens to more than its stage, or has textures that nothing wears
    this.tags.remove(); K.unlight(this.scene); this.emit = this.tell = this.keep = () => {}; // what it was still waiting for may yet happen
    this.scene.traverse((o) => {
      o.geometry?.dispose(); if (o.isInstancedMesh) o.dispose(); if (o.isLight) o.shadow?.dispose();
      for (const m of [o.material ?? []].flat()) { if (K.shared(m)) continue; for (const v of [...Object.values(m), ...Object.values(m.uniforms ?? {}).map((u) => u.value)]) if (v?.isTexture && v !== K.kit.env && v !== K.kit.dusk && !K.shared(v)) v.dispose(); m.dispose(); }
    });
    this.scene.clear(); this.fns = { frame: [], draw: [], resize: [], enter: [], tap: [], drag: [], hover: [], set: [], stir: [], press: [], night: [] };
  }
}

const shown = (o) => { for (; o; o = o.parent) if (!o.visible) return false; return true; };
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
/** Until when the scene that is being built may go on without a rest. */
let slice = 0;
/** The scene that is needed at once, and what there is to wait for until it is there: any other that is being built stands still meanwhile. */
let first = null, after = null;
const idle = (timeout) => new Promise((r) => (window.requestIdleCallback ? requestIdleCallback((d) => r(Math.min(10, d.timeRemaining())), { timeout }) : setTimeout(() => r(5), 8)));
/**
 * Waits for the browser to have nothing better to do, and for a slice as long as that will last. But a scene whose place is in front
 * of the visitor, and empty, is the best there is to do: it only lets the browser draw and hear in between. One that the page is on
 * its way to gets a part of every frame, whatever else is in it. Its slice is no longer than 11 ms: four times that, as on a slow
 * phone, still isn't what browsers call a long task (50 ms), and Lighthouse reckons just so.
 */
async function nap(s) {
  while (first && first !== s) await after;
  if (s?.awaited()) { await sleep(0); slice = performance.now() + 11; } else { const soon = s?.aimed(), ms = await idle(soon ? 24 : 100); slice = performance.now() + Math.max(soon ? 8 : 4, ms); }
}
/** A file that fails to arrive is asked for once more, by another name: browsers remember that the first one failed. */
const load = (file) => { const f = `./${file}.js`; return import(f).catch(() => sleep(1200).then(() => import(`${f}?again`))); };

/**
 * Starts drawing into host.root. host.scenes is what the page has told so far, by scene; it is read afresh on every frame.
 * Returns null without WebGL.
 */
export function start(host) {
  const { root, scenes } = host, stages = new Map(), canvas = document.createElement('canvas');
  // Asked for here and not by three.js, which would print an error where there is none.
  const gl = canvas.getContext('webgl2', { alpha: true, depth: true, stencil: false, antialias: true, premultipliedAlpha: true, preserveDrawingBuffer: false, powerPreference: 'high-performance' });
  if (!gl) return null;
  const tags = document.createElement('div'), ticker = document.createElement('i'), wires = new THREE.MeshBasicMaterial({ wireframe: true, color: '#E5254B', transparent: true, opacity: 0.55, depthWrite: false });
  let renderer, W = 0, H = 0, ratio = 0, quality = 1, last = 0, slow = 0, gap = 16, before = 0, paced = false, ms = 16, drawn = {}, frames = 0, refit = false, filling = false, closed = false;
  let paint = null, painting = null, woken = 0, raf = 0, poked = false, again = false, chained = false, lost = 0, dark = false, alarm = 0, stood = 0;

  /*
   * When to draw. The page lays itself out and draws in its own animation frame callback, and says there where things are, so
   * the 3D has to be drawn after that callback and still in the same frame, or it slides against the page. A ResizeObserver
   * runs just there: after every animation frame callback, before the browser paints. So a frame begins by changing the size of
   * an element nobody sees.
   */
  function poke() { if (poked || closed) return; poked = true; ticker.style.width = ticker.style.width === '1px' ? '2px' : '1px'; }
  function tick() { raf = 0; if (again) poke(); }
  /** Draws in this frame, or the next one if this is past. While a frame is on its way already, that one will do. */
  function wake() { if (closed) return; again = true; woken = performance.now(); if (!raf) poke(); if (!filling) fill(); else rush(); for (const s of spare()) drop(s.name); }
  const groundOf = (s) => scenes.get(s.chapter)?.ground;
  /** How far down the window will be where the page is going, in px from where it is. 0 while it goes nowhere, null while only the page's address is known. */
  const way = () => { const goal = host.going(); return goal ? scenes.get(goal)?.ground?.y ?? null : 0; };
  /** How far a scene's window is from the browser's, in heights of that. With `by`, from where that is going. */
  const far = (t, by = 0) => (t.window ? Math.max(0, t.window.y - by - H, by - t.window.y - t.window.h) / Math.max(1, H) : Infinity);
  /** The scenes to take down: what has no window any more, and of what is far away the ones that weren't seen for the longest time, as long as all of them are too heavy. The opening is the last to go. */
  function spare() {
    const list = [], built = []; let sum = 0; for (const s of stages.values()) if (s.ready) { built.push(s); sum += s.weight; if (!s.told.window) list.push(s); }
    if (sum <= ROOM) return list;
    for (const s of built.filter((s) => s.told.window && far(s.told) > FAR && far(s.told, way() ?? 0) > FAR).sort((a, b) => (a.name === 'top') - (b.name === 'top') || a.used - b.used || far(b.told) - far(a.told))) { if (sum <= ROOM) break; list.push(s); sum -= s.weight; }
    return list;
  }
  const watch = new ResizeObserver(() => { poked = again = false; if (closed) return; again = frame(); chained = again; raf ||= requestAnimationFrame(tick); });

  const lens = new THREE.Matrix4(), cut = new THREE.Matrix4();
  /** Narrows a camera to the part of its window `r` that shows, down to `end`, so that three.js passes over all that has scrolled out. Every pixel stays where it was. */
  function crop(camera, r, end) {
    // In whole px of the canvas, as three.js rounds them; a little more, so that it finds the same ones.
    const k = renderer.getPixelRatio(), foot = Math.floor((H - r.y - r.h) * k), full = Math.floor(r.h * k), from = Math.max(0, -foot, Math.floor((H - end) * k) - foot), part = Math.max(1, Math.min(full, Math.ceil(H * k) - foot) - from), y = full / part;
    lens.copy(camera.projectionMatrix); camera.projectionMatrix.premultiply(cut.set(1, 0, 0, 0, 0, y, 0, y - 1 - 2 * from / part, 0, 0, 1, 0, 0, 0, 0, 1)); renderer.setViewport(r.x, (foot + from + 0.01) / k, r.w, (part + 0.01) / k);
  }
  function size() {
    refit = false; W = root.clientWidth; H = root.clientHeight; ratio = devicePixelRatio || 1;
    const px = Math.min(ratio, 2) * quality, cap = Math.sqrt(4.6e6 / Math.max(1, W * H));
    renderer.setPixelRatio(Math.min(px, Math.max(0.75, cap))); renderer.setSize(W, H);
  }
  /** Moves and draws whatever shows. False when nothing does, or all of it is asleep: then there is no need for another one. */
  function frame() {
    if (host.held()) return false;
    const now = document.timeline?.currentTime ?? performance.now(), raw = chained ? now - last : 1000 / 60, dt = Math.min(0.05, raw / 1000) / dev.scale; last = now;
    const t0 = performance.now(); let draw = 0, any = false, awake = false, until = Infinity;
    if (refit || root.clientWidth !== W || root.clientHeight !== H || (devicePixelRatio || 1) !== ratio) size();
    renderer.setClearColor(0, 0); renderer.setScissorTest(false); renderer.clear(); renderer.setScissorTest(true);
    let more = false;
    if (host.torch && !host.covered()) {
      const near = [...stages.values()].filter((s) => s?.ready && !s.wet).sort((a, b) => far(a.told) - far(b.told)), at = near[0]?.told.window?.y, still = at === stood; stood = at;
      more = host.torch.prepare(near, still && raw < 20 ? 4 : 0.5); // little of it while the page scrolls, or can't keep up
    }
    // Where two windows overlap, the later one is in front: a scene with `last` is drawn after the others, whichever was built first.
    // But one that is being painted comes before all: the paint takes away what is in its window and not painted yet, and other
    // toys would go with it. For the same reason they are painted one at a time, and the next one waits as clay.
    const painted = [...stages.values()].find((s) => s.wet?.n);
    for (const s of [...stages.values()].sort((a, b) => !!b.wet - !!a.wet || (a.last ?? 0) - (b.last ?? 0))) {
      if (!s.ready) continue;
      const r = s.told.window, ground = groundOf(s) ?? r;
      if (!r || r.y + r.h <= 0 || r.y >= H || r.x + r.w <= 0 || r.x >= W || r.w < 2 || r.h < 2) { s.place(null); dry(s); if (!s.parked && performance.now() - s.used > 4000) park(s); continue; }
      // A chapter ends where the next one begins, which lies over it.
      let end = Math.min(r.y + r.h, ground.y + ground.h); for (const o of scenes.values()) if (o.ground && o.ground.y > ground.y) end = Math.min(end, o.ground.y);
      if (end <= r.y || end <= 0) { s.place(null); dry(s); continue; }
      if (s.wet && painted && s !== painted) { any = awake = true; continue; }
      any = true; s.used = performance.now(); s.parked = false;
      try {
        const { wet } = s; s.frame(wet ? 0 : dt, r, ground, W, H, !!wet); s.place(r, end); if (wet) s.asleep = 0; if (s.asleep) until = Math.min(until, s.asleep); else awake = true;
        host.torch?.light(s, r, end, dt, H); const after = s.fns.draw.map((f) => f(renderer)); renderer.setViewport(r.x, H - r.y - r.h, r.w, r.h); renderer.setScissor(r.x, H - end, r.w, end - r.y); renderer.clearDepth(); // two windows of a chapter may overlap
        const t1 = performance.now(); renderer.info.reset(); crop(s.camera, r, end); renderer.render(s.scene, s.camera); drawn[s.name] = { calls: renderer.info.render.calls, tris: renderer.info.render.triangles };
        if (dev.bounds) { s.scene.overrideMaterial = wires; renderer.shadowMap.autoUpdate = false; renderer.render(s.scene, s.camera); renderer.shadowMap.autoUpdate = true; s.scene.overrideMaterial = null; }
        s.camera.projectionMatrix.copy(lens); for (const f of after) f?.(); if (wet && !paint.over(wet, r, raw, W, H)) dry(s); draw += performance.now() - t1;
      } catch (e) { fail(s.name, e); }
    }
    const all = performance.now() - t0; ms = ms * 0.95 + all * 0.05; frames++;
    if (dev.frames && any) host.emit('page', 'frame', `${(all - draw).toFixed(2)},${draw.toFixed(2)}`);
    if (any && chained && raw < 200 && !paced) pace(raw);
    clearTimeout(alarm); if (!awake && until < 1e6) alarm = setTimeout(() => { if (closed) return; again = true; if (!raf) poke(); }, until * 1000); // Not wake(): nobody did anything, and later() is to go on.
    return awake || more;
  }
  /** Fewer pixels on machines that can't keep up. If that doesn't shorten the gaps, the browser itself is holding the frame rate (battery savers do): sharp again, and no more checks. */
  function pace(raw) {
    gap += (raw - gap) * 0.1; slow = raw > 24 ? slow + 1 : Math.max(0, slow - 0.5);
    if (slow <= (before ? 30 : 50)) return;
    slow = 0; before ||= gap;
    if (quality > 0.61) quality -= 0.2; else { paced = true; if (gap < before * 0.85) return; quality = 1; }
    refit = true; // before the next frame is drawn: resizing wipes the canvas
  }

  /** Whether the page can count on a scene. Without a graphics context it can't count on any. */
  function status(name, value) { host.status(name, dark ? 'off' : value); }
  /** The paint has covered a scene, or nobody is looking any more. Only now the page puts away what it showed instead, or that place would be bare for as long as the paint runs. */
  function dry(s) { if (!s.wet) return; s.wet.end(); s.wet = null; status(s.name, 'ready'); }
  const tellAll = () => { for (const t of scenes.values()) if (t.window && stages.get(t.name) !== false && !stages.get(t.name)?.wet) status(t.name, stages.get(t.name)?.ready ? 'ready' : 'loading'); };
  function fail(name, e) { const s = stages.get(name); stages.set(name, false); if (s) s.free(); console.info(`3D: the scene "${name}" is off.`, e); host.status(name, 'off'); }
  /** For a scene that is built before the page is there: draws all of it once, hidden things too, so that the graphics card has everything when it shows. */
  function rehearse(s) {
    const hidden = []; s.scene.traverse((o) => { if (!o.visible) { o.visible = true; hidden.push(o); } });
    renderer.setScissorTest(false); renderer.setViewport(0, 0, W, H); renderer.render(s.scene, s.camera); renderer.clear(); for (const o of hidden) o.visible = false;
  }
  /** In MB, about: a scene's shapes, which the browser keeps twice, and its pictures with their smaller copies. What scenes share counts for each. */
  function weigh(s) {
    let bytes = 0; const seen = new Set(), once = (x) => x && !seen.has(x) && seen.add(x), shape = (a) => { const x = a?.data ?? a; if (once(x?.array)) bytes += x.array.byteLength * 2; };
    s.scene.traverse((o) => {
      if (once(o.geometry)) { Object.values(o.geometry.attributes).forEach(shape); shape(o.geometry.index); } shape(o.instanceMatrix); shape(o.instanceColor);
      for (const m of [o.material ?? []].flat()) if (once(m)) for (const t of [...Object.values(m), ...Object.values(m.uniforms ?? {}).map((u) => u.value)]) if (t?.isTexture && t !== K.kit.env && t !== K.kit.dusk && once(t.source) && t.image) bytes += t.image.width * t.image.height * 4 * (4 / 3) || 0;
    });
    return bytes / 1048576;
  }
  /** Its shadows, which take 12 MB and are drawn afresh in every frame anyway. */
  function park(s) { s.parked = true; s.scene.traverse((o) => { const l = o.isLight && o.shadow; if (l?.map) { l.dispose(); l.map = l.mapPass = null; l.needsUpdate = true; } }); }
  /** The scenes that aren't built, the nearest one first: from where the page is going, if it is. While nobody knows where that is, only what is there (see prepare() in host.js). */
  const missing = () => { const by = way(); return [...scenes.values()].filter((t) => t.window?.w > 1 && t.window.h > 1 && !stages.has(t.name) && (by !== null || t.name === host.going())).sort((a, b) => far(a, by) - far(b, by)); };
  /** Has the paint for the clay ready (unpainted.js). Nothing waits for it: without it a scene is there at once. */
  function dip() { painting ??= load('paint').then(({ makePaint }) => { if (!closed) paint = makePaint(renderer, reduced); }).catch(() => {}); }
  async function build(next) {
    const name = next.name, part = name.split('/')[1] ?? 'default', s = new Stage(next, host, tags); stages.set(name, s); s.place(null);
    // The page stands still there, or has just come there from the menu, or the loading screen is over it.
    s.awaited = () => far(next, way()) === 0 && (host.covered() || (!host.going() && (s.sought || performance.now() - woken > 120))); s.aimed = () => !!host.going() && far(next, way()) === 0 && (s.sought = true);
    try {
      // The opening is mostly there before any clay is, and it writes nothing in that face. If it is late after all, the host asks for the paint.
      if (name !== 'top') dip();
      const [script] = await Promise.all([load(host.file(name)), name === 'top' ? null : (mono ??= faces('500 40px "Spline Sans Mono"'))]); if (closed) return;
      const fit = () => { if (next.window) s.fit(next.window, groundOf(s) ?? next.window, W, H); };
      await nap(s); fit(); await script[part](s, K); if (closed) return s.free(); if (s.night && !s.own) K.shades(s.scene, true);
      // One that is built for a link before the page is there has its first frame when the page has said everything: it may begin with that.
      // Held, for nobody has seen it yet: what a scene does as it is entered waits for the first frame that shows, and that is after the paint.
      fit(); if (!host.held() || name === 'top') { s.frame(0, next.window ?? { x: 0, y: H, w: s.w, h: s.h }, groundOf(s) ?? { y: H, h: s.h }, W, H, true); } await s.rest(); await Promise.race([renderer.compileAsync(s.scene, s.camera).catch(() => {}), sleep(8000)]);
      if (closed) return; if (host.held()) rehearse(s); s.weight = weigh(s); s.ready = true;
      // Where the visitor sees clay the paint runs now. One that was built ahead, or behind the loading screen, is just there.
      const clay = host.clay(name); s.clay = clay?.file; if (clay && paint) s.wet = paint.begin(clay); else clay?.done(); if (!next.window) drop(name); if (!s.wet) status(name, 'ready'); wake();
    } catch (e) { if (closed) return; fail(name, e); }
  }
  /** Builds the scenes near the browser window one by one, and has the browser get the scripts of the others, so that only the building is left when the visitor comes near. */
  async function fill() {
    filling = true;
    for (;;) {
      const next = missing()[0]; if (!next || closed || lost || far(next, way()) > NEAR) break;
      await build(next);
      // Building stops the page for a moment now and then, and the paint would jump: it runs to its end first.
      const until = performance.now() + 1500; while (!closed && !lost && performance.now() < until && [...stages.values()].some((s) => s.wet)) await sleep(50);
      await nap();
    }
    filling = false; if (closed || host.held() || way() === null) return;
    if (mouse) torch();
    if (!navigator.connection?.saveData) for (const t of missing()) host.fetchChapter(t.name, true);
    mono ??= faces('500 40px "Spline Sans Mono"'); later();
  }
  /** While one is being built that isn't on screen, another comes to be needed there, by a jump from the menu: that one goes first. */
  function rush() {
    if (first || closed || lost) return; const next = missing()[0], by = way(); if (!next || far(next, by) > 0) return;
    // The page counts as there while the last of its glide still shows the chapter before: what somebody jumped to isn't put off for that.
    for (const s of stages.values()) if (s && !s.ready && (far(s.told, by) === 0 || (s.sought && far(s.told) < 1))) return;
    const done = build(next).finally(() => { first = after = null; }); first = stages.get(next.name); after = done;
  }
  let quiet = 0, stirred = 0; const shed = new Set(); // these were too much once
  const stir = () => { stirred = performance.now(); };
  /** What is left is built while nobody does anything, as much as there is room for, so that a jump finds it there. */
  function later() {
    clearTimeout(quiet); quiet = setTimeout(async () => {
      if (closed || filling || lost) return; if (document.hidden || host.covered() || performance.now() - stirred < QUIET) return later();
      let sum = 0, most = 0; for (const s of stages.values()) if (s) { sum += s.weight; most = Math.max(most, s.weight); }
      // The chapters' own first: that is where the menu leads.
      const next = missing().filter((t) => !shed.has(t.name)).sort((a, b) => a.name.includes('/') - b.name.includes('/'))[0]; if (!next || sum + most > ROOM || navigator.connection?.saveData) return;
      filling = true; await build(next); filling = false; if (!closed) { wake(); later(); }
    }, 250);
  }
  /** The chapter has left the page, or there is no room for it. If that is so for long (a new layout puts it back at once), its scene is taken down, and built afresh when it is needed again. */
  function drop(name) {
    const s = stages.get(name); if (!s || s.leaving) return;
    s.leaving = setTimeout(() => { s.leaving = 0; if (closed || !s.ready || stages.get(name) !== s || !spare().includes(s)) return; if (s.told.window) shed.add(name); stages.delete(name); s.free(); host.forget(name); status(name, 'loading'); }, 3000);
  }

  function option(name, v) { if (name === 'scale') dev.scale = Math.max(0.01, +v || 1); else if (name in dev) dev[name] = !!+v; }
  const off = new AbortController();
  function close() {
    if (closed) return; closed = true; cancelAnimationFrame(raf); clearTimeout(lost); clearTimeout(alarm); clearTimeout(quiet); watch.disconnect(); off.abort();
    for (const s of stages.values()) if (s) s.free(); stages.clear(); paint?.free(); wires.dispose(); K.freeKit(); Object.assign(dev, { bounds: false, frames: false, scale: 1 });
    // Browsers allow a page only so many contexts, and drop one whose canvas is gone when they please: this gives it back now.
    if (renderer) { renderer.dispose(); renderer.forceContextLoss(); } canvas.remove(); tags.remove(); ticker.remove();
  }

  try {
    renderer = new THREE.WebGLRenderer({ canvas, context: gl });
    renderer.debug.checkShaderErrors = developing; // asking waits for the graphics card, up to 65 ms in a scene's first frame on a slow computer
    renderer.outputColorSpace = THREE.SRGBColorSpace; renderer.toneMapping = THREE.NeutralToneMapping; renderer.toneMappingExposure = 1.0;
    renderer.shadowMap.enabled = true; renderer.shadowMap.type = THREE.VSMShadowMap; renderer.autoClear = false; renderer.info.autoReset = false; renderer.setClearColor(0, 0);
    ticker.className = 'tick'; ticker.style.width = '1px'; tags.className = 'layer'; root.append(canvas, tags, ticker); size();
  } catch (e) { close(); throw e; }
  // A phone may drop the graphics of a page left in the background, and mostly gives them back at once. three.js brings the rest back
  // itself; the studio's reflections were only ever there. If they stay away, the page goes on without 3D until they return.
  const gone = () => { if (document.hidden) lost = setTimeout(gone, 3000); else { dark = true; tellAll(); } };
  canvas.addEventListener('webglcontextlost', () => { canvas.style.visibility = 'hidden'; clearTimeout(lost); lost = setTimeout(gone, 3000); }, off);
  canvas.addEventListener('webglcontextrestored', () => { clearTimeout(lost); lost = 0; canvas.style.visibility = ''; K.relight(); if (dark) { dark = false; tellAll(); } wake(); }, off);
  for (const e of ['pointermove', 'pointerdown', 'keydown', 'wheel', 'touchmove']) addEventListener(e, () => { stir(); for (const s of stages.values()) if (s) s.fns.stir.forEach((f) => f()); }, { passive: true, capture: true, signal: off.signal });
  // In the dark a mouse carries a light. Who has none, or stays in the day, needn't fetch it. A mouse that nobody knew of may still turn up.
  let fetched = false;
  function torch() { if (fetched || closed || !document.documentElement.classList.contains('night')) return; fetched = true; import('./lights/torch.js').then(({ makeTorch }) => { if (closed) return; host.torch = makeTorch({ canvas, host, renderer, draw: () => { if (closed) return; again = true; if (!raf) poke(); }, signal: off.signal }); wake(); }).catch((x) => console.info('3D: the mouse has no light.', x)); }
  addEventListener('pointermove', (e) => { if (!fetched && e.pointerType === 'mouse') torch(); }, { passive: true, capture: true, signal: off.signal });
  const mouse = matchMedia('(hover: hover) and (pointer: fine)').matches;
  for (const [name, v] of scenes.get('page')?.values ?? []) option(name, v);
  filling = true;
  // Under the loading screen of a link to a chapter, what its scene is going to ask for.
  if (host.going()) { K.touch(); for (const name of PICTURES[host.going()] ?? []) K.tex(name); }
  const faces = (...fonts) => Promise.race([Promise.all(fonts.map((f) => document.fonts.load(f).catch(() => {}))), sleep(2500)]); let mono = host.going() ? faces('500 40px "Spline Sans Mono"') : null;
  // The studio's reflections take as long again as all of the above, so the page gets its turn before and after them.
  const lit = nap().then(() => { if (!closed) K.initKit(renderer, wake); });
  Promise.all([faces('400 40px "Special Gothic Expanded One"', '400 40px "Special Gothic"', '700 40px "Special Gothic"'), lit]).then(() => nap())
    .then(() => { if (closed) return; watch.observe(ticker); watch.observe(root); fill(); })
    .catch((e) => { if (closed) return; close(); console.info('3D is off.', e); host.status('', 'off'); });

  return {
    wake, drop, close, paint: dip,
    set(name, key, v) { if (name === 'page') option(key, v); const s = stages.get(name); if (s) s.fns.set.forEach((f) => f(key, v)); },
    night(chapter, on) { for (const s of stages.values()) if (s && s.chapter === chapter) s.dim(on); host.torch?.wake(); if (on && mouse) torch(); },
    point(name, act, x, y, touch) { const s = stages.get(name); if (s?.ready) { s.point(act, x, y, touch); wake(); } },
    stats: () => ({ cpuMs: +ms.toFixed(1), quality, dpr: +renderer.getPixelRatio().toFixed(2), drawn, frames, geometries: renderer.info.memory.geometries, textures: renderer.info.memory.textures, weights: Object.fromEntries([...stages.values()].filter((s) => s.ready).map((s) => [s.name, +s.weight.toFixed(1)])) }),
  };
}
