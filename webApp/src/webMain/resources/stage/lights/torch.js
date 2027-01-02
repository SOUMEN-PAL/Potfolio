// The visitor's own light. By night their mouse holds a lamp: in the toys' world it is a real one (spot.js), and here is the rest of it,
// what it throws on the ground under the toys, and the glow in the air over everything, so that the page's own cards catch some of it, too.
// A finger has none: it would hide what it lights. engine.js fetches this when a mouse is first moved in the dark.
import { reduced } from '../state.js';
import { beam, makeSpots } from './spot.js';

/** The light on the ground and in the air: its colour, and how strong it is at its middle. */
const POOL = [255, 218, 172, 0.165], AIR = [255, 226, 186, 0.05];
/** How the light itself follows the mouse, and the hand that holds it, which comes after and swings a little: how firm, and how calm. */
const AIM = [210, 25], HAND = [46, 9.5];

/** A round light, drawn `R` px wide to each side. Every pixel is off by a little, or its dim rings would show. */
function spot(name, R, [r, g, b, most], shape) {
  const c = document.createElement('canvas'), N = c.width = c.height = 2 * R, x = c.getContext('2d'), shot = x.createImageData(N, N), d = shot.data;
  for (let i = 0, at = 0; i < N; i++) for (let j = 0; j < N; j++, at += 4) { const v = shape(Math.hypot(i - R + 0.5, j - R + 0.5) / R) * most; if (v <= 0) continue; d[at] = r; d[at + 1] = g; d[at + 2] = b; d[at + 3] = Math.floor(v * 255 + Math.random()); }
  x.putImageData(shot, 0, 0); c.className = name; c.setAttribute('aria-hidden', 'true'); return c;
}

/** host.busy: Pip is at work, and it is out. draw: has the scenes drawn in this frame. */
export function makeTorch({ canvas, host, renderer, draw, signal }) {
  const t = { x: 0, y: 0, hx: 0, hy: 0, glow: 0, R: 0 }, v = { x: 0, y: 0, hx: 0, hy: 0 }, shape = { x: 0, y: 0, rx: 1, ry: 1 }, spots = makeSpots({ renderer, host, signal });
  const dark = () => document.documentElement.classList.contains('night') && !host.busy; let size = 0, pool = null, air = null, raf = 0, last = 0, inside = false, x = 0, y = 0, lit = 0, since = 9, rested = 9, floor = null;
  function make() {
    t.R = Math.round(Math.min(300, Math.max(190, Math.max(innerWidth, innerHeight) * 0.165))); if (t.R === size) return; size = t.R; pool?.remove(); air?.remove();
    pool = spot('torch', size, POOL, beam); air = spot('torch air', size, AIR, (q) => (q < 1 ? (1 - q) ** 2 * (1 + 2 * q) : 0)); canvas.before(pool); document.body.append(air);
  }
  const follow = (at, to, [k, c], dt) => { for (let n = Math.ceil(dt / 0.006), h = dt / n; n > 0; n--) { v[at] += (k * (to - t[at]) - c * v[at]) * h; t[at] += v[at] * h; } };
  function step(now) {
    raf = 0; const dt = Math.min(0.05, Math.max(0.001, (now - last) / 1000)), to = inside && dark() ? 1 : 0; last = now; since += dt; rested = to ? 0 : rested + dt;
    if (lit < 0.01 && to) { if (since > 9) since = 0; t.x = t.hx = x; t.y = t.hy = y; v.x = v.y = v.hx = v.hy = 0; } // it goes on where the mouse is, and doesn't come flying
    if (reduced) { t.x = t.hx = x; t.y = t.hy = y; lit = to; } else { follow('x', x, AIM, dt); follow('y', y, AIM, dt); follow('hx', x, HAND, dt); follow('hy', y, HAND, dt); lit += (to - lit) * (1 - Math.exp(-(to ? 11 : 15) * dt)); if (Math.abs(to - lit) < 0.01) lit = to; }
    // When it is first switched on it stutters, as an old one does.
    t.glow = lit * (reduced || since > 0.34 ? 1 : since < 0.07 ? 0.9 : since < 0.15 ? 0.12 : since < 0.21 ? 0.75 : since < 0.26 ? 0.3 : 1);
    const k = reduced || lit < 0.05 ? 1 : 1 - Math.exp(-14 * dt), R = t.R, f = floor; shape.rx += ((f ? Math.min(1.7 * R, Math.max(0.7 * R, f.rx)) : R) - shape.rx) * k; shape.ry += ((f ? Math.min(1.35 * R, Math.max(0.42 * R, f.ry)) : R) - shape.ry) * k; shape.x += ((f ? Math.max(-0.4 * R, Math.min(0.4 * R, f.x - t.x)) : 0) - shape.x) * k; shape.y += ((f ? Math.max(-0.4 * R, Math.min(0.4 * R, f.y - t.y)) : 0) - shape.y) * k;
    for (const e of [pool, air]) { e.style.display = t.glow ? 'block' : 'none'; e.style.opacity = t.glow.toFixed(3); } pool.style.transform = `translate3d(${(t.x + shape.x - R).toFixed(1)}px,${(t.y + shape.y - R).toFixed(1)}px,0) scale(${(shape.rx / R).toFixed(3)},${(shape.ry / R).toFixed(3)})`; air.style.transform = `translate3d(${(t.x - R).toFixed(1)}px,${(t.y - R).toFixed(1)}px,0)`;
    draw(); if (lit !== to || since < 0.4 || Math.abs(x - t.hx) + Math.abs(y - t.hy) > 0.3 || Math.abs(v.hx) + Math.abs(v.hy) > 2) wake();
  }
  /** A frame's own time can lie before the moment it was asked for: step() takes care of that. */
  function wake() { if (!raf && !signal.aborted) { if (performance.now() - last > 100) last = performance.now() - 16; raf = requestAnimationFrame(step); } }
  const on = { passive: true, capture: true, signal };
  addEventListener('pointermove', (e) => { inside = e.pointerType === 'mouse'; if (inside) { x = e.clientX; y = e.clientY; } wake(); }, on);
  addEventListener('pointerdown', (e) => { if (e.pointerType !== 'mouse') { inside = false; wake(); } }, on);
  document.documentElement.addEventListener('pointerleave', () => { inside = false; wake(); }, on); addEventListener('blur', () => { inside = false; wake(); }, on);
  addEventListener('resize', () => { make(); wake(); }, on); signal.addEventListener('abort', () => { cancelAnimationFrame(raf); pool.remove(); air.remove(); });
  make(); wake();
  return {
    wake, now: () => t, spots,
    /** Before anything is drawn in a frame. stages: those that are built, the ones on screen first; and how many ms there are for it. True while it needs another frame: to ask for one in the middle of this one is an error to browsers. */
    prepare: spots.prepare,
    /** Right before a scene is drawn, in its window `r` that shows down to `end`. */
    light(s, r, end, dt, H) { const spot = spots.light(s, r, t, dt, H); if (t.y >= r.y && t.y < end) floor = spot; },
  };
}
