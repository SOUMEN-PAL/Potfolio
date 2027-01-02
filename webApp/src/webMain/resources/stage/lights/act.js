// What the 3D Pip does when the light changes. He eats the daylight, and the headline with it, and keeps both inside him at night.
// Everything here is a pose at a moment, in s:
//   out    0 at home between the layers, 1 out in front of us      yaw, pitch, roll   where he turns (0: to us)
//   grow   his size        tall   stretched (over 1) or squashed     eyes  how far open     blaze  the light in them     body  the light in him
//   mouth  how far open    full   how clearly the letters show in him   churn  how far they have tumbled
//   beam   his two beams   ball   how far his daylight reaches around him, 0 to 1 (all of the room)      hole  from where on it is dark again behind it
//   wave   how far the toys and the words glow      pull   the toys drawn to him (over 0) or blown away      gust   the light dragged along the wall
//   push   the camera closer (over 0) or further     shake  how much it trembles
const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v)), lerp = (a, b, t) => a + (b - a) * t, line = (t, a, b) => clamp((t - a) / (b - a)), seg = (t, a, b) => { const u = line(t, a, b); return u * u * (3 - 2 * u); };
const dip = (t, at, half) => { const u = Math.abs(t - at) / half; return u >= 1 ? 0 : 1 - u * u * (3 - 2 * u); }, ring = (t, at, size, speed = 26, fade = 9) => (t < at ? 0 : size * Math.sin((t - at) * speed) * Math.exp(-(t - at) * fade));
const track = (t, keys) => { let i = 0; while (i < keys.length - 2 && t > keys[i + 1][0]) i++; const [a, va] = keys[i], [b, vb] = keys[i + 1]; return lerp(va, vb, seg(t, a, b)); };
export const OUT = 0.48, BREATH = 0.62, GULP = 1.88, HIC = 2.44, DRINKS = 3.84, BURST = 2.16, OPENS = 3.86, ALL = 1.4;
const rest = () => ({ out: 1, yaw: 0, pitch: 0, roll: 0, lift: 0, grow: 1, tall: 1, eyes: 1, wide: 1, blaze: 0, body: 0, mouth: 0, full: 0, churn: 0, beam: 0, ball: 0, hole: 0, wave: ALL, pull: 0, gust: 0, push: 0, shake: 0, spark: 1 });
const TURN = Math.PI * 2, WALLED = 0.52, LATE = 0.74, SPAN = GULP - BREATH - 0.06; // most of the breath goes into what lies on the wall, which ends that far from him
/** When his shrinking daylight gets to something that far away (0 to 1), and how far it reaches at a moment. */
export const reached = (far) => BREATH + SPAN * LATE * clamp((1 - far) / (1 - WALLED)) ** (1 / 1.25), reach = (t) => { const u = clamp((t - BREATH) / SPAN); return t < BREATH ? 1 + 0.9 * (1 - seg(t, 0.3, BREATH)) : u < LATE ? 1 - (1 - WALLED) * (u / LATE) ** 1.25 : WALLED * (1 - ((u - LATE) / (1 - LATE)) ** 1.3); };

/** Night to day. He hops out with his eyes shut, they pop open, he turns once around himself like a lighthouse, and then he can't hold it any longer: day and headline burst out of him. `from`, `to` and `phone` are where to look: [yaw, pitch]. */
export function opens(t, { from, to, phone }) {
  const p = rest(), home = seg(t, OPENS - 0.52, OPENS - 0.04), swell = seg(t, 1.74, BURST), over = line(t, BURST, BURST + 0.03); p.out = seg(t, 0, 0.46) * (1 - home); p.pitch = (1 - seg(t, 0.02, 0.44)) * -TURN + home * TURN;
  p.tall = 1 + ring(t, 0.44, -0.28) + 0.14 * dip(t, 0.2, 0.2) - 0.16 * seg(t, 0.52, 0.62) * (1 - line(t, 0.64, 0.68)) + ring(t, 0.66, 0.2) - 0.12 * swell * (1 - over) + ring(t, BURST, 0.3, 24, 7); const tremble = seg(t, 0.5, 0.62) * (1 - line(t, 0.64, 0.66)) + swell * (1 - over);
  p.roll = Math.sin(t * 88) * 0.05 * tremble; p.eyes = t < 0.64 ? 0 : 1 - 0.92 * seg(t, 1.76, 1.84) * (1 - line(t, BURST - 0.02, BURST + 0.03)) - 0.95 * dip(t, BURST + 1.02, 0.07); p.wide = 1 + 0.35 * dip(t, 0.72, 0.12) + 0.4 * dip(t, BURST + 0.14, 0.24);
  p.yaw = track(t, [[0.66, 0], [0.78, 0.18], [1.02, from[0]], [1.3, to[0]], [1.55, phone[0]], [1.8, -TURN]]); p.pitch += track(t, [[0.78, 0], [1.02, from[1]], [1.3, to[1]], [1.55, phone[1]], [1.78, 0]]);
  p.beam = line(t, 0.64, 0.7) * (1 - seg(t, 1.72, 1.82)); p.blaze = t < 0.64 ? 0.75 : 1.15 * (1 - seg(t, BURST + 0.42, BURST + 0.5)); p.spark = seg(t, 0.82, 0.98);
  p.body = 0.26 + 0.12 * seg(t, 0.5, 0.62) * (1 - seg(t, 0.8, 1)) + 0.74 * swell * (1 - seg(t, BURST + 0.08, BURST + 0.42)) - 0.26 * seg(t, BURST + 0.1, BURST + 0.4); p.full = (0.55 + 0.45 * swell) * (1 - line(t, BURST, BURST + 0.12)); p.churn = t * 1.6 + 5 * swell ** 2;
  p.grow = 1 + 0.62 * swell * (1 - line(t, BURST, BURST + 0.12)) + 0.05 * Math.sin(t * 40) * swell * (1 - over) + ring(t, BURST + 0.1, -0.22, 22, 7) - 0.1 * seg(t, 0.5, 0.62) * (1 - line(t, 0.64, 0.68)); p.mouth = line(t, BURST - 0.05, BURST + 0.02) * (1 - seg(t, BURST + 0.34, BURST + 0.5)) * 1.25;
  p.ball = line(t, BURST, BURST + 0.6) ** 1.15 * (1 + 0.9 * seg(t, BURST + 0.6, OPENS - 0.52)); p.lift = 0.34 * dip(t, BURST + 0.18, 0.2) + 0.16 * dip(t, BURST + 1.1, 0.13); p.pull = 0.45 * swell * (1 - over) - 1.15 * dip(t, BURST + 0.14, 0.15);
  p.gust = -1 * line(t, BURST, BURST + 0.06) * (1 - seg(t, BURST + 0.3, BURST + 0.75)); p.push = 0.12 * seg(t, 0.4, 0.7) + 0.88 * seg(t, 1.6, BURST - 0.04) - 1.34 * seg(t, BURST - 0.02, BURST + 0.16) + 0.34 * seg(t, BURST + 0.5, BURST + 1.3); p.shake = 0.5 * swell * (1 - over) + 1.6 * dip(t, BURST + 0.05, 0.16); return p;
}

/** Day to night. He hops out, takes a breath that draws in the light, the letters and the toys, gulps, sits there as a lantern in the dark with the letters tumbling in him, and has the hiccups: a ring of daylight goes out and switches the night on. */
export function drinks(t, { words }) {
  const p = rest(), home = seg(t, DRINKS - 0.52, DRINKS - 0.04), breath = seg(t, BREATH, BREATH + 0.16) * (1 - line(t, GULP - 0.04, GULP + 0.02)), in_ = line(t, BREATH, GULP); p.out = seg(t, 0, 0.46) * (1 - home); p.pitch = (1 - seg(t, 0.02, 0.44)) * -TURN + home * TURN;
  p.yaw = words[0] * seg(t, 0.5, 0.7) * (1 - seg(t, GULP - 0.12, GULP + 0.06)) + 0.42 * dip(t, HIC + 0.86, 0.2) - 0.34 * dip(t, HIC + 0.62, 0.16); p.pitch += words[1] * seg(t, 0.5, 0.7) * (1 - seg(t, GULP - 0.12, GULP + 0.06)) + 0.3 * seg(t, GULP + 0.12, GULP + 0.26) * (1 - seg(t, HIC - 0.12, HIC - 0.03));
  p.ball = t > GULP ? 0 : Math.max(0.0006, reach(t)); const out = line(t, HIC, HIC + 0.86); if (out > 0) { const b = 1.32 * (1 - (1 - out) ** 1.5); p.ball = Math.min(1.001, b); p.hole = Math.max(0, b - 0.09 - 0.13 * Math.min(1, b * 2)); } p.wave = t < HIC ? 0 : p.hole > 1 ? ALL : p.hole;
  const hic = t < HIC ? dip(t, HIC, 0.05) : dip(t, HIC, 0.22); p.mouth = breath * (1 + 0.07 * Math.sin(t * 34)) + 0.62 * hic; p.eyes = t < 0.52 ? 1 : 1 - 0.92 * seg(t, 0.56, 0.68) * (1 - seg(t, GULP + 0.1, GULP + 0.24)) - 0.45 * seg(t, GULP + 0.2, GULP + 0.3) * (1 - line(t, HIC - 0.04, HIC)) - 0.95 * dip(t, HIC + 0.76, 0.07); p.wide = 1 + 0.3 * dip(t, 0.5, 0.12) + 0.5 * dip(t, HIC + 0.08, 0.24);
  p.grow = 1 + 0.12 * seg(t, 0.5, 0.64) + 0.56 * in_ ** 1.3 - 0.1 * seg(t, GULP, GULP + 0.12) + 0.2 * hic - 0.58 * seg(t, HIC + 0.3, DRINKS - 0.4); p.tall = 1 + ring(t, 0.44, -0.26) + 0.1 * breath + ring(t, GULP - 0.02, -0.34, 21, 6) + ring(t, HIC, 0.28, 27, 7);
  p.lift = 0.4 * dip(t, HIC + 0.05, 0.16); p.roll = 0.13 * Math.sin((t - GULP) * 9.5) * seg(t, GULP + 0.06, GULP + 0.2) * (1 - seg(t, HIC - 0.1, HIC)) + 0.14 * dip(t, HIC + 0.05, 0.13);
  p.body = seg(t, 1.0, GULP) * (1 - 0.85 * seg(t, HIC + 0.35, DRINKS - 0.35)) + 0.35 * hic; p.full = seg(t, GULP - 0.05, GULP + 0.16); p.churn = 5 * seg(t, GULP - 0.3, GULP + 0.5) + t * 1.4 + 1.6 * line(t, HIC, HIC + 0.2); p.blaze = line(t, HIC - 0.03, HIC + 0.03) * 0.98;
  p.pull = seg(t, BREATH, 1.5) * (1 - line(t, GULP, GULP + 0.03)) - 0.6 * hic; p.gust = seg(t, BREATH, BREATH + 0.2) * (1 - seg(t, GULP - 0.25, GULP)); p.push = 0.95 * seg(t, BREATH, GULP + 0.1) - 1.12 * seg(t, HIC - 0.02, HIC + 0.34) + 0.17 * seg(t, HIC + 0.5, HIC + 1.1); p.shake = 0.32 * breath * in_ + 0.9 * dip(t, GULP + 0.03, 0.1) + 1.1 * dip(t, HIC + 0.04, 0.12); return p;
}
