// The light's pull cord: a chain of beads with a ball on its end. Lengths are in px of the window, y down. It swings by itself, and
// whoever pulls the ball far enough hears of it through `click`.
export const REACH = 30, MOST = 74;
export function makeCord(click) {
  const N = 15, p = [], c = { x: 200, len: 110, p, held: null, armed: true, pulled: 0, knob: { x: 200, y: 100 } }; let auto = -1, rest = 0;
  for (let i = 0; i < N; i++) p.push({ x: 0, y: 0, a: 0, b: 0 });
  c.place = (x, len, fresh) => { const dx = x - c.x; c.x = x; c.len = len; p.forEach((q, i) => { if (fresh) { q.x = q.a = x + i * 3; q.y = q.b = -8 - (N - i) * 4; } else { q.x += dx; q.a += dx; } }); };
  /** At rest at once, for those who want nothing to swing. */
  c.hang = () => { p.forEach((q, i) => { q.x = q.a = c.x; q.y = q.b = -8 + (c.len + 8) * i / (N - 1); }); c.knob.x = c.x; c.knob.y = c.len; };
  c.grab = (x, y) => { c.held = { x, y }; }; c.drop = () => { c.held = null; };
  /** Pulls itself, for a click, a tap or a key. */
  c.tug = () => { if (auto < 0) { auto = 0; c.armed = true; } };
  /** Whether such a pull hasn't counted yet, and lets it count at once. */
  c.due = () => auto >= 0 && c.armed; c.now = () => { auto = -1; c.armed = false; click(); };
  c.nudge = (v) => { for (const [i, q] of p.entries()) q.a -= v * i / N; };
  c.step = (dt) => {
    const top = -8, seg = (c.len - top) / (N - 1), end = p[N - 1]; let goal = c.held;
    if (auto >= 0) { auto += dt; const u = Math.min(1, auto / 0.17); goal = { x: c.x, y: c.len + 62 * u * u }; if (auto > 0.23) { auto = -1; goal = null; } }
    if (goal) { const dx = goal.x - c.x, dy = goal.y - top, d = Math.hypot(dx, dy) || 1, far = c.len - top, most = far + MOST, k = d > far ? far + (most - far) * (1 - Math.exp(-(d - far) / MOST)) : d; goal = { x: c.x + dx / d * k, y: top + dy / d * k }; }
    // It springs back, but not so fast that it flies up into the bar.
    for (let n = Math.max(1, Math.round(dt * 240)), h = dt / n; n--;) {
      for (let i = 1; i < N; i++) { const q = p[i], vx = (q.x - q.a) * (1 - 1.1 * h), vy = Math.max(-420 * h, (q.y - q.b) * (1 - 1.1 * h)); q.a = q.x; q.b = q.y; q.x += vx; q.y += vy + 2600 * h * h; }
      if (goal) { end.x += (goal.x - end.x) * 0.35; end.y += (goal.y - end.y) * 0.35; }
      const stretch = goal ? Math.max(1, Math.hypot(end.x - c.x, end.y - top) / (c.len - top)) : 1;
      for (let k = 0; k < 14; k++) for (let i = 1; i < N; i++) {
        const a = p[i - 1], b = p[i], dx = b.x - a.x, dy = b.y - a.y, d = Math.hypot(dx, dy) || 1e-6, off = (d - seg * stretch) / d; if (off <= 0 && !goal) continue;
        // The ball is as heavy as the whole chain, so that hangs straight.
        const wa = i === 1 ? 0 : 1, wb = i === N - 1 ? (goal ? 0 : 0.12) : 1, w = wa + wb || 1; a.x += dx * off * wa / w; a.y += dy * off * wa / w; b.x -= dx * off * wb / w; b.y -= dy * off * wb / w;
      }
      p[0].x = p[0].a = c.x; p[0].y = p[0].b = top;
    }
    c.knob.x = end.x; c.knob.y = end.y; c.pulled = Math.max(0, Math.hypot(end.x - c.x, end.y - top) - (c.len - top));
    if (c.armed && c.pulled > REACH) { c.armed = false; click(); } else if (!c.armed && c.pulled < 12) c.armed = true;
  };
  return c;
}
