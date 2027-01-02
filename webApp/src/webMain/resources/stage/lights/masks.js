// The daylight on the page, cut out of the day's copy of the words and out of the night's: three ovals, the first two with an eye's spark in
// them, the third hollow from `inn` (a part of its size) inwards.
const px = (v) => `${v.toFixed(1)}px`, clamp = (v, a, b) => Math.min(b, Math.max(a, v)), soft = (a) => clamp(a * 0.15, 5, 60), pc = (v) => `${(v * 100).toFixed(2)}%`;
const each = (o, spark) => o.map((q, i) => { const a = Math.max(0.5, q.a), b = Math.max(0.5, q.a ? q.b : 0.5), x = q.a ? q.x : -99, y = q.a ? q.y : -99; return { x, y, a, b, inn: q.a > 1 ? q.inn ?? 0 : 0, sx: x + a * 0.3, sy: y - b * 0.42, sr: i < 2 && q.a ? Math.min(a * 0.3, b * 0.36) * spark : 0 }; });
const hollow = (q, inside, outside) => (q.inn > 0.01 ? `${outside} ${pc(Math.max(0, q.inn - 0.04))}, ${inside} ${pc(Math.min(0.97, q.inn + 0.04))}, ` : '');
const cut = (inside, outside) => (o, spark, dy = 0) => { const e = each(o, spark); return [...e.slice(0, 2).map((q) => q.sr < 0.6 ? `linear-gradient(${inside} 0 0)` : `radial-gradient(circle at ${px(q.sx)} ${px(q.sy + dy)}, ${outside} ${px(q.sr)}, ${inside} ${px(q.sr + 2)})`), ...e.map((q) => `radial-gradient(${px(q.a)} ${px(q.b)} at ${px(q.x)} ${px(q.y + dy)}, ${hollow(q, inside, outside)}${inside} 98%, ${outside} calc(98% + ${px(Math.min(12, q.a * 0.1))}))`)].join(','); };
/** For the day's copy, and for the night's. */
export const maskDay = cut('#000', '#0000'), maskNight = cut('#0000', '#000');
/** How the parts of the two go together: what lies in one of the two big eyes, but for their sparks; and all the rest for the night's copy. */
export const JOIN = { day: ['intersect', 'intersect', 'add', 'add', 'add'], night: ['add', 'add', 'intersect', 'intersect', 'add'] };
/** The same on the ground itself, in the colours of `c`. */
export function pools(o, spark, c) { const e = each(o, spark); return [...e.slice(0, 2).map((q) => q.sr < 0.6 ? 'none' : `radial-gradient(circle at ${px(q.sx)} ${px(q.sy)}, ${c.night} ${px(q.sr)}, transparent ${px(q.sr + 3)})`), ...e.map((q) => `radial-gradient(${px(q.a)} ${px(q.b)} at ${px(q.x)} ${px(q.y)}, ${q.inn > 0.01 ? `transparent ${pc(Math.max(0, q.inn - 0.08))}, ${c.day} ${pc(Math.min(0.96, q.inn + 0.06))}, ` : `${c.hi} 0, ${c.day} 58%, `}${c.day} 90%, ${c.day}8C 99%, transparent calc(100% + ${px(soft(q.a))}))`)].join(','); }
