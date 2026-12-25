// Draws every chapter's 3D scene onto one canvas that sits between the coloured grounds and the page. host.js starts it, and
// says where things are: a scene never looks at the page itself.
import * as K from './kit.js';
import { developing } from './state.js';
const { THREE, damp, clamp, reduced, dev } = K;

/** How far from the browser window, in heights of it, a scene is built, and how far away it is taken down again. */
const NEAR = 1.5, FAR = 4;

/** What each scene module gets. See its fields: scene, camera, w, h, time, pointer, top, tall, vw, vh, progress, view. */
class Stage {
  constructor(told, host, tags) {
    this.told = told; this.host = host; this.name = told.name; this.chapter = told.name.split('/')[0];
    this.scene = new THREE.Scene(); this.camera = new THREE.PerspectiveCamera(28, 1, 0.1, 120); this.camera.position.set(0, 0, 10);
    this.w = this.h = 1; this.time = this.asleep = 0; this.reduced = reduced; this.seen = false;
    /** Pointer over the stage, -1..1 with y up; sx/sy are smoothed and rest at 0. */
    this.pointer = { x: 0, y: 0, sx: 0, sy: 0, inside: false, down: false }; this.grip = { sx: 0, sy: 0, lx: 0, ly: 0, moved: false };
    /** The chapter's top edge and height, and the browser window's size, in CSS px. */
    this.top = 0; this.tall = this.vw = this.vh = 1;
    /** 0 while the chapter's top is at the viewport's top, 1 when its bottom reaches the bottom (for pinned chapters). */
    this.progress = 0;
    /** 0 as the stage enters from below, 0.5 centred, 1 as it leaves at the top. */
    this.view = 0;
    this.fns = { frame: [], resize: [], enter: [], tap: [], drag: [], hover: [], set: [], stir: [], press: [] }; this.labels = []; this.hidden = null; this.ray = new THREE.Raycaster();
    /** The name tags' layer, as big as the window onto the scene and cut off at its edges. Classes on it style them all. */
    this.tags = document.createElement('div'); this.tags.className = 'tags'; this.tags.dataset.scene = this.name; tags.append(this.tags); this.placed = '';
  }
  onFrame(f) { this.fns.frame.push(f); }            // (dt, time) every drawn frame
  onResize(f) { this.fns.resize.push(f); if (this.w > 1) f(this.w, this.h); } // (w, h) in CSS px; set the camera distance here
  onEnter(f) { this.fns.enter.push(f); }            // once, when a third of the stage is on screen
  onTap(f) { this.fns.tap.push(f); }                // () a click or tap that wasn't a drag
  onDrag(f) { this.fns.drag.push(f); }              // (dx, dy, phase) px; phase is 'move' | 'end'
  onHover(f) { this.fns.hover.push(f); }            // () pointer moved
  onPress(f) { this.fns.press.push(f); }            // (act, touch) a button or finger went 'down', came 'up', or the browser took it: 'cancel'. Told before the tap or the drag's end
  onSet(f) { this.fns.set.push(f); }                // (name, value) the page set something from now on; get() has what it set before
  onStir(f) { this.fns.stir.push(f); }              // () the visitor did something, anywhere on the page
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
  /** A name tag; pin it with label(). */
  tag(text) { const e = document.createElement('div'); e.className = 'tag'; e.textContent = text; this.tags.append(e); return e; }
  /**
   * Await this between the parts of a scene while building it. The visitor may be scrolling towards it, so the work is cut in
   * slices that fit beside the page's own in a frame. It returns at once while there is time left in the slice.
   */
  rest() { return performance.now() < slice ? undefined : nap(); }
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
  frame(dt, win, ground, vw, vh) {
    this.fit(win, ground, vw, vh);
    this.progress = clamp(-ground.y / Math.max(1, ground.h - vh)); this.view = clamp((vh - win.y) / (vh + win.h));
    const p = this.pointer; p.sx = damp(p.sx, p.inside ? p.x : 0, 5, dt); p.sy = damp(p.sy, p.inside ? p.y : 0, 5, dt);
    if (!reduced) this.time += dt;
    if (!this.seen && Math.min(win.y + win.h, vh) - Math.max(win.y, 0) > Math.min(win.h, vh) * 0.33) { this.seen = true; this.fns.enter.forEach((f) => f()); }
    this.asleep = 0; for (const f of [...this.fns.frame]) f(dt, this.time);
    if (this.labels.length) { this.scene.updateMatrixWorld(); this.camera.updateMatrixWorld(); for (const l of this.labels) { const q = this.project(l.target); q.x = clamp(q.x, -400, this.w + 400); q.y = clamp(q.y, -400, this.h + 400); l.el.style.transform = `translate(${(q.x + l.dx).toFixed(1)}px,${(q.y + l.dy).toFixed(1)}px) translate(${-l.ax * 100}%,${-l.ay * 100}%)`; l.el.style.visibility = l.on && !q.behind ? 'visible' : 'hidden'; } }
  }
  /** Keeps the tags' layer on the window, down to `end`; null takes it off the page. */
  place(win, end) {
    const css = win ? `transform:translate(${win.x}px,${win.y}px);width:${win.w}px;height:${end - win.y}px` : 'display:none';
    if (css !== this.placed) this.tags.style.cssText = this.placed = css;
  }
  free() {
    if (this.pointer.down) try { this.point('cancel', 0, 0, true); } catch { /* It broke before it was done with the press. */ } // a scene may listen to the window while something is held
    this.ended?.abort(); // for a scene that listens to more than its stage, or has textures that nothing wears
    this.tags.remove(); K.unlight(this.scene); this.emit = this.tell = this.keep = () => {}; // what it was still waiting for may yet happen
    this.scene.traverse((o) => {
      o.geometry?.dispose(); if (o.isInstancedMesh) o.dispose(); if (o.isLight) o.shadow?.dispose();
      for (const m of [o.material ?? []].flat()) { if (K.shared(m)) continue; for (const v of [...Object.values(m), ...Object.values(m.uniforms ?? {}).map((u) => u.value)]) if (v?.isTexture && v !== K.kit.env && !K.shared(v)) v.dispose(); m.dispose(); }
    });
    this.scene.clear(); this.fns = { frame: [], resize: [], enter: [], tap: [], drag: [], hover: [], set: [], stir: [], press: [] };
  }
}

const shown = (o) => { for (; o; o = o.parent) if (!o.visible) return false; return true; };
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
/** Until when the scene that is being built may go on without a rest. */
let slice = 0;
/** Waits for the browser to have nothing better to do, and for a slice as long as that will last. */
const nap = () => new Promise((r) => (window.requestIdleCallback ? requestIdleCallback((d) => r(Math.min(10, d.timeRemaining())), { timeout: 100 }) : setTimeout(() => r(5), 8))).then((ms) => { slice = performance.now() + Math.max(4, ms); });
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
  let raf = 0, poked = false, again = false, chained = false, lost = 0, dark = false, alarm = 0;

  /*
   * When to draw. The page lays itself out and draws in its own animation frame callback, and says there where things are, so
   * the 3D has to be drawn after that callback and still in the same frame, or it slides against the page. A ResizeObserver
   * runs just there: after every animation frame callback, before the browser paints. So a frame begins by changing the size of
   * an element nobody sees.
   */
  function poke() { if (poked || closed) return; poked = true; ticker.style.width = ticker.style.width === '1px' ? '2px' : '1px'; }
  function tick() { raf = 0; if (again) poke(); }
  /** Draws in this frame, or the next one if this is past. While a frame is on its way already, that one will do. */
  function wake() { if (closed) return; again = true; if (!raf) poke(); if (!filling) fill(); for (const s of stages.values()) if (s.ready && !s.leaving && far(s.told) > FAR) drop(s.name); }
  const groundOf = (s) => scenes.get(s.chapter)?.ground;
  /** How far a scene's window is from the browser's, in heights of that. */
  const far = (t) => (t.window ? Math.max(0, t.window.y - H, -t.window.y - t.window.h) / Math.max(1, H) : Infinity);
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
    // Where two windows overlap, the later one is in front: a scene with `last` is drawn after the others, whichever was built first.
    for (const s of [...stages.values()].sort((a, b) => (a.last ?? 0) - (b.last ?? 0))) {
      if (!s.ready) continue;
      const r = s.told.window, ground = groundOf(s) ?? r;
      if (!r || r.y + r.h <= 0 || r.y >= H || r.x + r.w <= 0 || r.x >= W || r.w < 2 || r.h < 2) { s.place(null); continue; }
      // A chapter ends where the next one begins, which lies over it.
      let end = Math.min(r.y + r.h, ground.y + ground.h); for (const o of scenes.values()) if (o.ground && o.ground.y > ground.y) end = Math.min(end, o.ground.y);
      if (end <= r.y || end <= 0) { s.place(null); continue; }
      any = true;
      try {
        s.frame(dt, r, ground, W, H); s.place(r, end); if (s.asleep) until = Math.min(until, s.asleep); else awake = true;
        renderer.setViewport(r.x, H - r.y - r.h, r.w, r.h); renderer.setScissor(r.x, H - end, r.w, end - r.y); renderer.clearDepth(); // two windows of a chapter may overlap
        const t1 = performance.now(); renderer.info.reset(); crop(s.camera, r, end); renderer.render(s.scene, s.camera); drawn[s.name] = { calls: renderer.info.render.calls, tris: renderer.info.render.triangles };
        if (dev.bounds) { s.scene.overrideMaterial = wires; renderer.shadowMap.autoUpdate = false; renderer.render(s.scene, s.camera); renderer.shadowMap.autoUpdate = true; s.scene.overrideMaterial = null; }
        s.camera.projectionMatrix.copy(lens); draw += performance.now() - t1;
      } catch (e) { fail(s.name, e); }
    }
    const all = performance.now() - t0; ms = ms * 0.95 + all * 0.05; frames++;
    if (dev.frames && any) host.emit('page', 'frame', `${(all - draw).toFixed(2)},${draw.toFixed(2)}`);
    if (any && chained && raw < 200 && !paced) pace(raw);
    clearTimeout(alarm); if (!awake && until < 1e6) alarm = setTimeout(wake, until * 1000);
    return awake;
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
  const tellAll = () => { for (const t of scenes.values()) if (t.window && stages.get(t.name) !== false) status(t.name, stages.get(t.name)?.ready ? 'ready' : 'loading'); };
  function fail(name, e) { const s = stages.get(name); stages.set(name, false); if (s) s.free(); console.info(`3D: the scene "${name}" is off.`, e); host.status(name, 'off'); }
  /** For a scene that is built before the page is there: draws all of it once, hidden things too, so that the graphics card has everything when it shows. */
  function rehearse(s) {
    const hidden = []; s.scene.traverse((o) => { if (!o.visible) { o.visible = true; hidden.push(o); } });
    renderer.setScissorTest(false); renderer.setViewport(0, 0, W, H); renderer.render(s.scene, s.camera); renderer.clear(); for (const o of hidden) o.visible = false;
  }
  /** The scenes that aren't built, the nearest one first. */
  const missing = () => [...scenes.values()].filter((t) => t.window?.w > 1 && t.window.h > 1 && !stages.has(t.name)).sort((a, b) => far(a) - far(b));
  /** Builds the scenes near the browser window one by one, and has the browser get the scripts of the others, so that only the building is left when the visitor comes near. */
  async function fill() {
    filling = true;
    for (;;) {
      const next = missing()[0]; if (!next || closed || lost || far(next) > NEAR) break;
      const name = next.name, part = name.split('/')[1] ?? 'default', s = new Stage(next, host, tags); stages.set(name, s); s.place(null);
      try {
        const script = await load(host.file(name)); if (closed) return;
        const fit = () => { if (next.window) s.fit(next.window, groundOf(s) ?? next.window, W, H); };
        if (name !== 'top') await (mono ??= faces('500 40px "Spline Sans Mono"')); // the opening has none
        await nap(); fit(); await script[part](s, K); if (closed) return s.free();
        fit(); s.frame(0, next.window ?? { x: 0, y: H, w: s.w, h: s.h }, groundOf(s) ?? { y: H, h: s.h }, W, H); s.seen = false; await s.rest(); await Promise.race([renderer.compileAsync(s.scene, s.camera).catch(() => {}), sleep(8000)]);
        if (closed) return; if (host.held()) rehearse(s); s.ready = true; if (!next.window) drop(name); status(name, 'ready'); wake();
      } catch (e) { if (closed) return; fail(name, e); }
      await nap();
    }
    for (const t of missing()) host.fetchAhead(host.file(t.name));
    filling = false;
  }
  /** The chapter has left the page, or is far up or down it. If it isn't back soon (a new layout puts it back at once), its scene is taken down, and built afresh when it is needed again. */
  function drop(name) {
    const s = stages.get(name); if (!s || s.leaving) return;
    s.leaving = setTimeout(() => { s.leaving = 0; if (closed || !s.ready || stages.get(name) !== s || far(s.told) <= FAR) return; stages.delete(name); s.free(); host.forget(name); status(name, 'loading'); }, 3000);
  }

  function option(name, v) { if (name === 'scale') dev.scale = Math.max(0.01, +v || 1); else if (name in dev) dev[name] = !!+v; }
  const off = new AbortController();
  function close() {
    if (closed) return; closed = true; cancelAnimationFrame(raf); clearTimeout(lost); clearTimeout(alarm); watch.disconnect(); off.abort();
    for (const s of stages.values()) if (s) s.free(); stages.clear(); wires.dispose(); K.freeKit(); Object.assign(dev, { bounds: false, frames: false, scale: 1 });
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
  for (const e of ['pointermove', 'pointerdown', 'keydown', 'wheel', 'touchmove']) addEventListener(e, () => { for (const s of stages.values()) if (s) s.fns.stir.forEach((f) => f()); }, { passive: true, capture: true, signal: off.signal });
  for (const [name, v] of scenes.get('page')?.values ?? []) option(name, v);
  filling = true;
  const faces = (...fonts) => Promise.race([Promise.all(fonts.map((f) => document.fonts.load(f).catch(() => {}))), sleep(2500)]); let mono = null;
  // The studio's reflections take as long again as all of the above, so the page gets its turn before and after them.
  const lit = nap().then(() => { if (!closed) K.initKit(renderer, wake); });
  Promise.all([faces('400 40px "Special Gothic Expanded One"', '400 40px "Special Gothic"', '700 40px "Special Gothic"'), lit]).then(nap)
    .then(() => { if (closed) return; watch.observe(ticker); watch.observe(root); fill(); })
    .catch((e) => { if (closed) return; close(); console.info('3D is off.', e); host.status('', 'off'); });

  return {
    wake, drop, close,
    set(name, key, v) { if (name === 'page') option(key, v); const s = stages.get(name); if (s) s.fns.set.forEach((f) => f(key, v)); },
    point(name, act, x, y, touch) { const s = stages.get(name); if (s?.ready) { s.point(act, x, y, touch); wake(); } },
    stats: () => ({ cpuMs: +ms.toFixed(1), quality, dpr: +renderer.getPixelRatio().toFixed(2), drawn, frames, geometries: renderer.info.memory.geometries, textures: renderer.info.memory.textures }),
  };
}
