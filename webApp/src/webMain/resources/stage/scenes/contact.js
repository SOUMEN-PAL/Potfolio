// The Contact chapter: a toy box. Parts of every other chapter drop out from behind the panel and pile up in it, over Pip. Only the cloud
// from Beacon stays up in the air.
//
// The page sets on "contact". All px are from the window's top left; the window reaches from the panel's top to the chapter's end:
//   panel   "left,right,foot": where the panel is, with its lower edge. Parts come out from behind it, and nothing gets over it
//   foot    "height,side,end,up": how high the box's front is, how far in the words on it begin, where the tape on its rim
//           ends, and how far the tape stands up over the rim
//   tags    "part=words" for each part, a line each: what its tag says. "yours" is what the envelope says once the address is copied
//   guests  the same for the small Pips, just the words, a line for each chapter in which he was found
//   press   "shake" | "copied" | "left" | "right" | "first" | "last" | "hop" | "here" | "leave": the box's key, the address was copied,
//           and what the keyboard does with the parts: it goes from one to the next, has it hop, and leaves
//   catch   1 each time the key that lies over Pip is pressed
//   partied "" when the page starts anew. Else it is the scene's own: all ten have danced
// The page hears from "contact":
//   cursor  "pointer" | "grab" | "grabbing" | "default"
//   held    0 | 1: a part is in the visitor's hand, so a finger moves that and not the page
//   jolt    how far the box has jumped up, in px. The words on its front go along, a frame later, and so does the picture
//   part    "" | "part;x,y,w,h": the one the keyboard is on, and where it is
//   say     "part": read out what is on its tag
//   flying  0 | 1: Pip is on his way through the air
//   pip     as in top.js
//
// Physics: a small impulse solver. Each toy is a union of exact distance shapes plus a set of small surface spheres;
// a contact is one toy's surface sphere touching another toy's shape, so contacts keep their identity and can be warm started.
import { RoundedBoxGeometry } from '../three/RoundedBoxGeometry.js';
import { mergeGeometries } from '../three/BufferGeometryUtils.js';
import { duckParts, EYE, EYE_SIZE } from './duck.js';
import { carShell, carLamps, wheelParts, lens, lid as portLid, join, AXLES, WHEEL, LAMP, OUT, PORT } from './car.js';
import { balled, geometry, draft } from './paper.js';
import { cloudParts, fluff } from './cloud.js';
import { PUFFS } from './cloud-shape.js';
import { PILES } from './contact-piles.js';

/* ================================================= physics ================================================= */
const STEP = 1 / 120, GRAV = 30, SLOTS = 6, MAXV = 21, MAXC = 1500;
// Results of the distance functions: distance and outward direction.
let sd = 0, gx = 0, gy = 0, gz = 0, pd = 0, px2 = 0, py2 = 0;

/** Signed distance to a closed polygon [x0,y0,x1,y1,…]. With axis set, the edge lying on x = 0 is not a wall (for turned shapes). */
function poly2(P, x, y, axis) {
  let best = 1e9, bx = 0, by = 0, s = 1; const n = P.length;
  for (let i = 0, j = n - 2; i < n; j = i, i += 2) {
    const ix = P[i], iy = P[i + 1], jx = P[j], jy = P[j + 1], ex = jx - ix, ey = jy - iy, wx = x - ix, wy = y - iy;
    if (!(axis && ix < 1e-6 && jx < 1e-6)) { const t = Math.min(1, Math.max(0, (wx * ex + wy * ey) / (ex * ex + ey * ey))), qx = wx - ex * t, qy = wy - ey * t, d = qx * qx + qy * qy; if (d < best) { best = d; bx = qx; by = qy; } }
    const a = y >= iy, b = y < jy, c = ex * wy > ey * wx; if ((a && b && c) || (!a && !b && !c)) s = -s;
  }
  const d = Math.sqrt(best) || 1e-9; pd = s * d; px2 = (s * bx) / d; py2 = (s * by) / d;
}
/** Distance to one shape, in that shape's own frame. */
function shape(p, x, y, z) {
  switch (p.k) {
    case 'box': {
      const qx = Math.abs(x) - p.hx, qy = Math.abs(y) - p.hy, qz = Math.abs(z) - p.hz;
      if (qx > 0 || qy > 0 || qz > 0) { const a = Math.max(qx, 0), b = Math.max(qy, 0), c = Math.max(qz, 0), l = Math.sqrt(a * a + b * b + c * c); sd = l - p.r; gx = a / l; gy = b / l; gz = c / l; } else if (qx > qy && qx > qz) { sd = qx - p.r; gx = 1; gy = gz = 0; } else if (qy > qz) { sd = qy - p.r; gy = 1; gx = gz = 0; } else { sd = qz - p.r; gz = 1; gx = gy = 0; }
      if (x < 0) gx = -gx; if (y < 0) gy = -gy; if (z < 0) gz = -gz; return;
    }
    case 'cap': { const t = Math.min(p.h, Math.max(-p.h, y)), b = y - t, l = Math.sqrt(x * x + b * b + z * z) || 1e-9; sd = l - p.r; gx = x / l; gy = b / l; gz = z / l; return; }
    case 'tor': { const q = Math.hypot(x, y) || 1e-9, a = q - p.R, l = Math.hypot(a, z) || 1e-9; sd = l - p.r; gx = ((x / q) * a) / l; gy = ((y / q) * a) / l; gz = z / l; return; }
    case 'turn': { const q = Math.hypot(x, z) || 1e-9; poly2(p.P, q, y, true); sd = pd; gx = (x / q) * px2; gy = py2; gz = (z / q) * px2; return; }
    default: { // 'cut': an outline with thickness
      poly2(p.P, x, y, false); const b = Math.abs(z) - p.h, sz = z < 0 ? -1 : 1;
      if (pd <= 0 && b <= 0) { if (pd > b) { sd = pd; gx = px2; gy = py2; gz = 0; } else { sd = b; gx = gy = 0; gz = sz; } return; }
      const a = Math.max(pd, 0), c = Math.max(b, 0), l = Math.sqrt(a * a + c * c) || 1e-9; sd = l; gx = (a * px2) / l; gy = (a * py2) / l; gz = (c * sz) / l;
    }
  }
}
const rot3 = (x, y, z) => { // rows of the matrix for an XYZ rotation, as three.js composes it
  const a = Math.cos(x), b = Math.sin(x), c = Math.cos(y), d = Math.sin(y), e = Math.cos(z), f = Math.sin(z);
  return [c * e, -c * f, d, a * f + b * e * d, a * e - b * f * d, -b * c, b * f - a * e * d, b * e + a * f * d, a * c];
};
const area2 = (P) => { let s = 0; for (let i = 0, j = P.length - 2; i < P.length; j = i, i += 2) s += P[j] * P[i + 1] - P[i] * P[j + 1]; return s / 2; };
/** The corners of an outline that stick out, moved in by e. Long edges get extra points. */
function corners(P, e, gap, axis) {
  const out = [], n = P.length / 2, s = Math.sign(area2(P)), at = (i) => { i = (i + n) % n; return [P[i * 2], P[i * 2 + 1]]; };
  for (let i = 0; i < n; i++) {
    const a = at(i - 1), b = at(i), c = at(i + 1), ux = b[0] - a[0], uy = b[1] - a[1], vx = c[0] - b[0], vy = c[1] - b[1], lu = Math.hypot(ux, uy), lv = Math.hypot(vx, vy);
    let nx = -uy / lu - vy / lv, ny = ux / lu + vx / lv; const l = Math.hypot(nx, ny) || 1; nx *= s / l; ny *= s / l;
    if ((ux * vy - uy * vx) * s > 0.02 * lu * lv) out.push([Math.max(0, b[0] + nx * e * 1.3), b[1] + ny * e * 1.3]);
    if (lv > gap && !(axis && b[0] < 1e-6 && c[0] < 1e-6)) for (let k = 1, m = Math.ceil(lv / gap); k < m; k++) out.push([b[0] + (vx * k) / m - (vy / lv) * s * e, b[1] + (vy * k) / m + (vx / lv) * s * e]);
  }
  return out;
}
/** Surface spheres of a shape: [x, y, z, radius]. */
function skin(p) {
  const o = [];
  if (p.k === 'box') {
    const line = (a, b) => { const l = Math.hypot(a[0] - b[0], a[1] - b[1], a[2] - b[2]), m = Math.max(1, Math.round(l / 0.42)); for (let i = 1; i < m; i++) o.push([0, 1, 2].map((k) => a[k] + ((b[k] - a[k]) * i) / m).concat(p.r)); };
    const { hx, hy, hz, r } = p; for (const x of [-hx, hx]) for (const y of [-hy, hy]) for (const z of [-hz, hz]) o.push([x, y, z, r]);
    for (const a of [-1, 1]) for (const b of [-1, 1]) { line([-hx, a * hy, b * hz], [hx, a * hy, b * hz]); line([a * hx, -hy, b * hz], [a * hx, hy, b * hz]); if (hz > 0.2) line([a * hx, b * hy, -hz], [a * hx, b * hy, hz]); }
  } else if (p.k === 'cap') { const m = p.h ? Math.max(1, Math.round((p.h * 2) / 0.3)) : 0; for (let i = 0; i <= m; i++) o.push([0, m ? -p.h + (p.h * 2 * i) / m : 0, 0, p.r]); }
  else if (p.k === 'tor') { for (let i = 0; i < 14; i++) { const a = (i / 14) * Math.PI * 2; o.push([Math.cos(a) * p.R, Math.sin(a) * p.R, 0, p.r]); } }
  else if (p.k === 'turn') { const e = 0.03; for (const [r, y] of corners(p.P, e, 0.5, true)) { if (r < 0.06) o.push([0, y, 0, e]); else { const m = r < 0.25 ? 6 : r < 0.42 ? 9 : 12; for (let i = 0; i < m; i++) { const a = ((i + 0.5) / m) * Math.PI * 2; o.push([Math.cos(a) * r, y, Math.sin(a) * r, e]); } } } }
  else { const e = 0.04; for (const [x, y] of corners(p.P, e, 0.5)) for (const s of [-1, 1]) o.push([x, y, s * (p.h - e), e]); }
  return o;
}
/** Volume and box size of a shape, for mass and inertia. */
function bulk(p) {
  if (p.k === 'box') return [8 * (p.hx + p.r) * (p.hy + p.r) * (p.hz + p.r), p.hx + p.r, p.hy + p.r, p.hz + p.r, 0];
  if (p.k === 'cap') return [Math.PI * p.r * p.r * (p.h * 2 + p.r * 1.33), p.r * 0.85, p.h + p.r * 0.8, p.r * 0.85, 0];
  if (p.k === 'tor') return [2 * Math.PI * Math.PI * p.R * p.r * p.r, p.R + p.r, p.R + p.r, p.r, 0];
  const P = p.P; let x0 = 9, x1 = -9, y0 = 9, y1 = -9; for (let i = 0; i < P.length; i += 2) { x0 = Math.min(x0, P[i]); x1 = Math.max(x1, P[i]); y0 = Math.min(y0, P[i + 1]); y1 = Math.max(y1, P[i + 1]); }
  if (p.k === 'cut') return [Math.abs(area2(P)) * p.h * 2, (x1 - x0) / 2, (y1 - y0) / 2, p.h, (y0 + y1) / 2];
  let vol = 0, my = 0; for (let i = 0, j = P.length - 2; i < P.length; j = i, i += 2) { const a = (P[j] * P[i + 1] - P[i] * P[j + 1]) / 2, cx = (P[i] + P[j]) / 3, cy = (P[i + 1] + P[j + 1]) / 3; vol += 2 * Math.PI * a * cx; my += 2 * Math.PI * a * cx * cy; }
  return [Math.abs(vol), x1 * 0.85, (y1 - y0) / 2, x1 * 0.85, my / vol];
}

class World {
  constructor() { this.bodies = []; this.planes = []; this.quiet = this.low = 0; this.asleep = false; this.steps = 0; this.held = null; }
  /** shapes: [{k, at, rot, …}]. Moves the origin to the centre of mass and returns the body; body.com is the shift. */
  add(shapes, { density = 1, bounce = 0.16, spin = 0.8, grip = 0.55, face = 0, up = 0, low = 0 } = {}) {
    let m = 0; const com = [0, 0, 0], parts = shapes.map((s) => { const at = s.at ?? [0, 0, 0], M = s.rot ? rot3(...s.rot) : null, b = bulk(s), c = M ? [M[1] * b[4], M[4] * b[4], M[7] * b[4]] : [0, b[4], 0]; m += b[0]; for (let i = 0; i < 3; i++) com[i] += b[0] * (at[i] + c[i]); return { ...s, at, M, b, c }; });
    for (let i = 0; i < 3; i++) com[i] /= m; com[1] -= low; // Weighted at the foot, like a good toy: it prefers to end up the right way round.
    const I = [0, 0, 0], pts = [];
    for (const p of parts) {
      p.at = p.at.map((v, i) => v - com[i]); const M = p.M ?? [1, 0, 0, 0, 1, 0, 0, 0, 1], e = [0, 1, 2].map((i) => Math.hypot(M[i * 3] * p.b[1], M[i * 3 + 1] * p.b[2], M[i * 3 + 2] * p.b[3])), c = p.at.map((v, i) => v + p.c[i]), v = p.b[0];
      for (let i = 0; i < 3; i++) { const j = (i + 1) % 3, k = (i + 2) % 3; I[i] += v * ((e[j] * e[j] + e[k] * e[k]) / 3 + c[j] * c[j] + c[k] * c[k]); }
      for (const [x, y, z, r] of skin(p)) pts.push([M[0] * x + M[1] * y + M[2] * z + p.at[0], M[3] * x + M[4] * y + M[5] * z + p.at[1], M[6] * x + M[7] * y + M[8] * z + p.at[2], r]);
    }
    const mass = Math.min(1.9, Math.max(0.35, m * density * 1.5)), k = m / mass;
    const b = { id: this.bodies.length, shapes: parts, com, im: 1 / mass, ii: I.map((v) => k / v), bounce, spin, grip, face, up, stand: 0, on: false, fixed: false, drive: 0, leap: null, ghost: false, goal: null, mute: false, x: 0, y: 0, z: 0, vx: 0, vy: 0, vz: 0, wx: 0, wy: 0, wz: 0, q: [0, 0, 0, 1], p0: new Float64Array(7), R: new Float64Array(9), I: new Float64Array(9), rad: 0, n: 0, pts: null, wp: null, lo: [9, 9, 9], hi: [-9, -9, -9], base: 0 };
    // A surface sphere buried in another part of the same toy can never touch anything.
    const keep = pts.filter(([x, y, z, r]) => { this.dist(b, x, y, z); return sd > -r - 0.03; });
    b.n = keep.length; b.pts = new Float64Array(keep.flat()); b.wp = new Float64Array(b.n * 3);
    for (const [x, y, z, r] of keep) { b.rad = Math.max(b.rad, Math.hypot(x, y, z) + r); [x, y, z].forEach((v, i) => { b.lo[i] = Math.min(b.lo[i], v - r); b.hi[i] = Math.max(b.hi[i], v + r); }); }
    this.bodies.push(b); return b;
  }
  ready() {
    let n = 0; for (const b of this.bodies) { b.base = n; n += b.n; }
    this.who = new Int16Array(n * SLOTS).fill(-99); this.imp = new Float64Array(n * SLOTS * 3); this.cnt = new Uint8Array(n); this.who2 = this.who.slice(); this.imp2 = this.imp.slice();
    this.V = new Float64Array(this.bodies.length * 6 + 6); this.IM = new Float64Array(this.bodies.length + 1);
    // Per contact: three rows (normal, two frictions) of n(3) Ja(3) IJa(3) Jb(3) IJb(3) mass.
    this.rows = new Float64Array(MAXC * 48); this.ca = new Int16Array(MAXC); this.cb = new Int16Array(MAXC); this.cs = new Int32Array(MAXC); this.cw = new Int16Array(MAXC);
    this.cd = new Float64Array(MAXC); this.cp = new Float64Array(MAXC * 3); this.cv = new Float64Array(MAXC); this.mu = new Float64Array(MAXC); this.nc = 0;
  }
  /** Distance from a point in body space to the toy. */
  dist(b, x, y, z) {
    let D = 1e9, a = 0, c = 0, e = 0;
    for (const p of b.shapes) {
      const X = x - p.at[0], Y = y - p.at[1], Z = z - p.at[2], M = p.M;
      if (M) shape(p, M[0] * X + M[3] * Y + M[6] * Z, M[1] * X + M[4] * Y + M[7] * Z, M[2] * X + M[5] * Y + M[8] * Z); else shape(p, X, Y, Z);
      if (sd < D) { D = sd; if (M) { a = M[0] * gx + M[1] * gy + M[2] * gz; c = M[3] * gx + M[4] * gy + M[5] * gz; e = M[6] * gx + M[7] * gy + M[8] * gz; } else { a = gx; c = gy; e = gz; } }
    }
    sd = D; gx = a; gy = c; gz = e;
  }
  frame(b) {
    const [x, y, z, w] = b.q, R = b.R; R[0] = 1 - 2 * (y * y + z * z); R[1] = 2 * (x * y - z * w); R[2] = 2 * (x * z + y * w); R[3] = 2 * (x * y + z * w); R[4] = 1 - 2 * (x * x + z * z); R[5] = 2 * (y * z - x * w); R[6] = 2 * (x * z - y * w); R[7] = 2 * (y * z + x * w); R[8] = 1 - 2 * (x * x + y * y);
    const [a, c, e] = b.ii, I = b.I; for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) I[i * 3 + j] = R[i * 3] * a * R[j * 3] + R[i * 3 + 1] * c * R[j * 3 + 1] + R[i * 3 + 2] * e * R[j * 3 + 2];
    const P = b.pts, W = b.wp; for (let i = 0, j = 0, k = 0; k < b.n; k++, i += 4, j += 3) { const X = P[i], Y = P[i + 1], Z = P[i + 2]; W[j] = R[0] * X + R[1] * Y + R[2] * Z + b.x; W[j + 1] = R[3] * X + R[4] * Y + R[5] * Z + b.y; W[j + 2] = R[6] * X + R[7] * Y + R[8] * Z + b.z; }
  }
  /** Adds a contact: point p on body a pushed along n, away from body b (or a wall when b < 0). */
  touch(a, bi, k, x, y, z, nx, ny, nz, d, mu, e) {
    const g = a.base + k; if (this.nc >= MAXC || this.cnt[g] >= SLOTS) return;
    const c = this.nc++, slot = g * SLOTS + this.cnt[g]++, o = c * 48, rows = this.rows, B = bi >= 0 ? this.bodies[bi] : null, bb = B ? B.id : this.bodies.length, V = this.V;
    this.ca[c] = a.id; this.cb[c] = bb; this.cs[c] = slot; this.cw[c] = bi; this.cd[c] = d; this.mu[c] = mu;
    let tx, ty, tz; if (Math.abs(nx) > 0.6) { const l = Math.hypot(nx, nz); tx = nz / l; ty = 0; tz = -nx / l; } else { const l = Math.hypot(ny, nz); tx = 0; ty = -nz / l; tz = ny / l; }
    const ux = ny * tz - nz * ty, uy = nz * tx - nx * tz, uz = nx * ty - ny * tx, ax = x - a.x, ay = y - a.y, az = z - a.z, bx = B ? x - B.x : 0, by = B ? y - B.y : 0, bz = B ? z - B.z : 0;
    for (let r = 0; r < 3; r++) {
      const q = o + r * 16, X = r === 0 ? nx : r === 1 ? tx : ux, Y = r === 0 ? ny : r === 1 ? ty : uy, Z = r === 0 ? nz : r === 1 ? tz : uz; let km = a.im;
      const jx = ay * Z - az * Y, jy = az * X - ax * Z, jz = ax * Y - ay * X, A = a.I, ix = A[0] * jx + A[1] * jy + A[2] * jz, iy = A[3] * jx + A[4] * jy + A[5] * jz, iz = A[6] * jx + A[7] * jy + A[8] * jz;
      rows[q] = X; rows[q + 1] = Y; rows[q + 2] = Z; rows[q + 3] = jx; rows[q + 4] = jy; rows[q + 5] = jz; rows[q + 6] = ix; rows[q + 7] = iy; rows[q + 8] = iz; km += jx * ix + jy * iy + jz * iz;
      if (B) { const kx = by * Z - bz * Y, ky = bz * X - bx * Z, kz = bx * Y - by * X, D = B.I, lx = D[0] * kx + D[1] * ky + D[2] * kz, ly = D[3] * kx + D[4] * ky + D[5] * kz, lz = D[6] * kx + D[7] * ky + D[8] * kz; rows[q + 9] = kx; rows[q + 10] = ky; rows[q + 11] = kz; rows[q + 12] = lx; rows[q + 13] = ly; rows[q + 14] = lz; km += B.im + kx * lx + ky * ly + kz * lz; } else for (let i = 9; i < 15; i++) rows[q + i] = 0;
      rows[q + 15] = 1 / km;
    }
    const vn = this.rel(o, a.id * 6, bb * 6); this.cv[c] = vn < -1.6 && d < 0.05 ? Math.min(3.5, -e * vn) : 0;
    // Last step's impulse for this same pair and point.
    let p = 0, s = 0, t = 0; const W = this.who2, J = this.imp2, h = g * SLOTS; for (let i = h; i < h + SLOTS; i++) if (W[i] === bi) { p = J[i * 3]; s = J[i * 3 + 1]; t = J[i * 3 + 2]; W[i] = -99; break; }
    this.cp[c * 3] = p; this.cp[c * 3 + 1] = s; this.cp[c * 3 + 2] = t;
  }
  rel(o, a, b) { const r = this.rows, V = this.V; return r[o] * (V[a] - V[b]) + r[o + 1] * (V[a + 1] - V[b + 1]) + r[o + 2] * (V[a + 2] - V[b + 2]) + r[o + 3] * V[a + 3] + r[o + 4] * V[a + 4] + r[o + 5] * V[a + 5] - r[o + 9] * V[b + 3] - r[o + 10] * V[b + 4] - r[o + 11] * V[b + 5]; }
  push(o, ia, ib, p) { const r = this.rows, V = this.V, a = ia * 6, b = ib * 6, m = this.IM[ia] * p, n = this.IM[ib] * p; V[a] += r[o] * m; V[a + 1] += r[o + 1] * m; V[a + 2] += r[o + 2] * m; V[a + 3] += r[o + 6] * p; V[a + 4] += r[o + 7] * p; V[a + 5] += r[o + 8] * p; V[b] -= r[o] * n; V[b + 1] -= r[o + 1] * n; V[b + 2] -= r[o + 2] * n; V[b + 3] -= r[o + 12] * p; V[b + 4] -= r[o + 13] * p; V[b + 5] -= r[o + 14] * p; }
  /** Points of a against the shape of b. */
  probe(a, b, m) {
    const R = b.R, W = a.wp, P = a.pts, lo = b.lo, hi = b.hi, mu = Math.sqrt(a.grip * b.grip), e = Math.max(a.bounce, b.bounce);
    for (let k = 0, j = 0; k < a.n; k++, j += 3) {
      const X = W[j] - b.x, Y = W[j + 1] - b.y, Z = W[j + 2] - b.z, r = P[k * 4 + 3], M = r + m;
      const x = R[0] * X + R[3] * Y + R[6] * Z; if (x < lo[0] - M || x > hi[0] + M) continue; const y = R[1] * X + R[4] * Y + R[7] * Z; if (y < lo[1] - M || y > hi[1] + M) continue; const z = R[2] * X + R[5] * Y + R[8] * Z; if (z < lo[2] - M || z > hi[2] + M) continue;
      this.dist(b, x, y, z); const d = sd - r; if (d > m) continue;
      const nx = R[0] * gx + R[1] * gy + R[2] * gz, ny = R[3] * gx + R[4] * gy + R[5] * gz, nz = R[6] * gx + R[7] * gy + R[8] * gz, f = r + d * 0.5;
      this.touch(a, b.id, k, W[j] - nx * f, W[j + 1] - ny * f, W[j + 2] - nz * f, nx, ny, nz, d, mu, e);
    }
  }
  solve(n, soft) {
    // Soft contacts: overlap is eased out at a capped speed, then the push is taken back out of the velocity by the plain pass.
    const om = 2 * Math.PI * 26, a1 = 20 + STEP * om, a2 = STEP * om * a1, a3 = 1 / (1 + a2), rate = om / a1, r = this.rows, cp = this.cp;
    for (let it = 0; it < n; it++) {
      if (this.held && !this.held.b.fixed) this.pull();
      for (let q = 0; q < this.nc; q++) {
        const c = it & 1 ? this.nc - 1 - q : q, o = c * 48, A = this.ca[c], B = this.cb[c], a = A * 6, b = B * 6, d = this.cd[c], i = c * 3, lim = this.mu[c] * cp[i];
        for (let k = 1; k < 3; k++) { const u = o + k * 16, was = cp[i + k], now = Math.min(lim, Math.max(-lim, was - r[u + 15] * this.rel(u, a, b))); cp[i + k] = now; if (now !== was) this.push(u, A, B, now - was); }
        let bias = 0, ms = 1, is = 0; if (d > 0) bias = d / STEP; else if (soft) { bias = Math.max(rate * Math.min(0, d + 0.006), -4); ms = a2 * a3; is = a3; }
        const was = cp[i], now = Math.max(0, was - r[o + 15] * ms * (this.rel(o, a, b) + bias - this.cv[c]) - is * was); cp[i] = now; if (now !== was) this.push(o, A, B, now - was);
      }
    }
  }
  /** The visitor's hand: a soft pull on the grabbed point. */
  pull() {
    const h = this.held, b = h.b, R = b.R, V = this.V, o = b.id * 6, I = b.I, l = h.at, x = R[0] * l[0] + R[1] * l[1] + R[2] * l[2], y = R[3] * l[0] + R[4] * l[1] + R[5] * l[2], z = R[6] * l[0] + R[7] * l[1] + R[8] * l[2], t = [h.x - b.x - x, h.y - b.y - y, h.z - b.z - z], L = Math.hypot(...t) || 1, s = Math.min(18, L * 15) / L;
    for (let k = 0; k < 3; k++) {
      const X = k === 0 ? 1 : 0, Y = k === 1 ? 1 : 0, Z = k === 2 ? 1 : 0, jx = y * Z - z * Y, jy = z * X - x * Z, jz = x * Y - y * X, ix = I[0] * jx + I[1] * jy + I[2] * jz, iy = I[3] * jx + I[4] * jy + I[5] * jz, iz = I[6] * jx + I[7] * jy + I[8] * jz;
      const v = V[o + k] + jx * V[o + 3] + jy * V[o + 4] + jz * V[o + 5], m = 1 / (b.im + jx * ix + jy * iy + jz * iz), was = h.p[k], top = 3.2 / b.im, now = Math.min(top, Math.max(-top, was + (t[k] * s - v) * m)), p = now - was; h.p[k] = now; V[o + k] += b.im * p; V[o + 3] += ix * p; V[o + 4] += iy * p; V[o + 5] += iz * p;
    }
  }
  step() {
    const { bodies: L, V, IM } = this, h = STEP; this.steps++; let calm = true;
    for (const b of L) {
      const o = b.id * 6; if (!b.on || b.fixed) { IM[b.id] = 0; for (let i = 0; i < 6; i++) V[o + i] = 0; if (b.on) { V[o + 1] = b.drive; this.frame(b); } continue; }
      IM[b.id] = b.im; const held = this.held?.b === b, sp = Math.hypot(b.vx, b.vy, b.vz), w = Math.hypot(b.wx, b.wy, b.wz), slow = sp < 0.35 && w < 0.6 && !held;
      const kv = 1 - h * (slow ? 3 : 0.12), kw = 1 - h * (held ? 9 : slow ? 6 : b.spin); b.vx *= kv; b.vy *= kv; b.vz *= kv; b.wx *= kw; b.wy *= kw; b.wz *= kw; b.vy -= GRAV * h;
      this.frame(b);
      // In the air, and in the hand, flat things turn their good side to the visitor.
      const k = (held ? 60 : 13 * Math.max(b.stand, Math.min(1, sp / 4))) * h, R = b.R; if (b.face && k > 0.004) { const X = R[2], Y = R[5], Z = R[8], ty = 0.2, tz = 0.98, f = k * b.face; b.wx += f * (Y * tz - Z * ty); b.wy += f * (Z * 0 - X * tz); b.wz += f * (X * ty); }
      if (b.up && k > 0.004) { const X = R[1], Z = R[7], f = k * b.up; b.wx += f * -Z; b.wz += f * X; }
      const f = Math.min(1, MAXV / (Math.hypot(b.vx, b.vy, b.vz) || 1)), g = Math.min(1, 14 / (Math.hypot(b.wx, b.wy, b.wz) || 1)); V[o] = b.vx * f; V[o + 1] = b.vy * f; V[o + 2] = b.vz * f; V[o + 3] = b.wx * g; V[o + 4] = b.wy * g; V[o + 5] = b.wz * g;
    }
    this.nc = 0; this.cnt.fill(0); [this.who, this.who2] = [this.who2, this.who]; [this.imp, this.imp2] = [this.imp2, this.imp]; this.who.fill(-99);
    if (this.held) { this.held.p[0] = this.held.p[1] = this.held.p[2] = 0; }
    for (let i = 0; i < L.length; i++) {
      const a = L[i]; if (!a.on) continue; const sa = Math.hypot(a.vx, a.vy, a.vz) + Math.hypot(a.wx, a.wy, a.wz) * a.rad;
      if (!a.fixed) this.planes.forEach((p, k) => { const D = p.n[0] * a.x + p.n[1] * a.y + p.n[2] * a.z - p.d, m = 0.02 + sa * h; if (D > a.rad + m) return; for (let u = 0, j = 0; u < a.n; u++, j += 3) { const x = a.wp[j], y = a.wp[j + 1], z = a.wp[j + 2], r = a.pts[u * 4 + 3], d = p.n[0] * x + p.n[1] * y + p.n[2] * z - p.d - r; if (d < m) this.touch(a, -1 - k, u, x - p.n[0] * (r + d), y - p.n[1] * (r + d), z - p.n[2] * (r + d), ...p.n, d, p.mu * a.grip * 1.8, a.bounce); } });
      for (let j = i + 1; j < L.length; j++) { const b = L[j]; if (!b.on || a.ghost || b.ghost || (a.fixed && b.fixed)) continue; const dx = a.x - b.x, dy = a.y - b.y, dz = a.z - b.z, m = 0.02 + (sa + Math.hypot(b.vx, b.vy, b.vz) + Math.hypot(b.wx, b.wy, b.wz) * b.rad) * h, r = a.rad + b.rad + m; if (dx * dx + dy * dy + dz * dz > r * r) continue; this.probe(a, b, m); this.probe(b, a, m); }
    }
    // Warm start only once every contact has been measured, so bounce is judged on the real approach speed.
    for (let c = 0; c < this.nc; c++) { const o = c * 48, i = c * 3, A = this.ca[c], B = this.cb[c]; if (this.cp[i]) for (let k = 0; k < 3; k++) { this.cp[i + k] *= 0.96; this.push(o + k * 16, A, B, this.cp[i + k]); } }
    this.solve(8, true); let live = 0, most = 0;
    for (const b of L) { if (!b.on || b.fixed) continue; const o = b.id * 6, q = b.q, wx = V[o + 3] * h * 0.5, wy = V[o + 4] * h * 0.5, wz = V[o + 5] * h * 0.5, [x, y, z, w] = q; b.x += V[o] * h; b.y += V[o + 1] * h; b.z += V[o + 2] * h; q[0] = x + wx * w + wy * z - wz * y; q[1] = y + wy * w + wz * x - wx * z; q[2] = z + wz * w + wx * y - wy * x; q[3] = w - wx * x - wy * y - wz * z; const l = 1 / Math.hypot(q[0], q[1], q[2], q[3]); q[0] *= l; q[1] *= l; q[2] *= l; q[3] *= l; }
    this.solve(3, false);
    for (const b of L) { if (!b.on) continue; live++; const o = b.id * 6; b.vx = V[o]; b.vy = V[o + 1]; b.vz = V[o + 2]; b.wx = V[o + 3]; b.wy = V[o + 4]; b.wz = V[o + 5]; most = Math.max(most, b.vx * b.vx + b.vy * b.vy + b.vz * b.vz + 0.3 * (b.wx * b.wx + b.wy * b.wy + b.wz * b.wz)); }
    calm = most < 0.03; this.low = this.held || !live || most > 1 ? 0 : most < 0.3 ? this.low + h : Math.max(0, this.low - h); // A part that is wedged and only trembles comes to rest too.
    for (let c = 0; c < this.nc; c++) { const s = this.cs[c]; this.who[s] = this.cw[c]; this.imp[s * 3] = this.cp[c * 3]; this.imp[s * 3 + 1] = this.cp[c * 3 + 1]; this.imp[s * 3 + 2] = this.cp[c * 3 + 2]; }
    this.quiet = calm && !this.held && live ? this.quiet + h : 0;
    if (this.quiet > 0.4 || this.low > 2.2) { this.asleep = true; for (const b of L) b.vx = b.vy = b.vz = b.wx = b.wy = b.wz = 0; }
  }
  /** Makes a toy part of the box, or lets it go again. */
  pin(b, on) { if (b.fixed === on) return; b.fixed = on; if (on) { b.was = [b.im, b.ii]; b.im = 0; b.ii = [0, 0, 0]; b.vx = b.vy = b.vz = b.wx = b.wy = b.wz = 0; } else [b.im, b.ii] = b.was; this.frame(b); }
  wake() { this.asleep = false; this.quiet = this.low = 0; }
  /** First toy along a ray: { b, t } or null. `fat` widens the ray for fingers. */
  cast(o, d, fat) {
    let hit = null, T = 1e9; const loc = (b, t) => { const X = o.x + d.x * t - b.x, Y = o.y + d.y * t - b.y, Z = o.z + d.z * t - b.z, R = b.R; this.dist(b, R[0] * X + R[3] * Y + R[6] * Z, R[1] * X + R[4] * Y + R[7] * Z, R[2] * X + R[5] * Y + R[8] * Z); return sd; };
    for (const b of this.bodies) { if (!b.on || b.mute) continue; const X = b.x - o.x, Y = b.y - o.y, Z = b.z - o.z, t = X * d.x + Y * d.y + Z * d.z, r = b.rad + fat, q = X * X + Y * Y + Z * Z - t * t; if (q > r * r) continue; const w = Math.sqrt(r * r - q); let s = t - w; for (let i = 0; i < 40 && s < t + w && s < T; i++) { const D = loc(b, s) - fat; if (D < 0.012) { T = s; hit = b; break; } s += Math.max(0.01, D); } }
    return hit && { b: hit, t: T };
  }
}

/* ================================================= the stage ================================================= */
/**
 * The start number of the first pile in common windows: [width, height, number]. Each was picked from a few hundred: the duck, the app's tile and some screens
 * face the visitor, Pip looks out, the panel cuts nothing, no part comes out through a screen, there is air for the cloud, and Copy finds the envelope a good place. Any other window takes the one of the window most like it, and the width counts most.
 */
const SEEDS = [
    [320, 568, 74], [360, 740, 85], [375, 812, 259], [390, 844, 43], [393, 852, 14], [402, 874, 23], [412, 915, 43], [414, 896, 185], [430, 932, 20], [480, 800, 431], [600, 960, 37],
    [667, 375, 370], [720, 450, 92], [740, 360, 37], [744, 1133, 370], [768, 1024, 154], [820, 1180, 376], [834, 1194, 111], [844, 390, 308], [896, 414, 80], [901, 700, 296], [915, 412, 376],
    [932, 430, 40], [950, 1000, 438], [1000, 900, 12], [1024, 768, 192], [1024, 1366, 166], [1073, 937, 4], [1100, 800, 271], [1180, 740, 234], [1180, 820, 6], [1194, 834, 86], [1200, 900, 197],
    [1280, 665, 75], [1280, 720, 98], [1280, 800, 83], [1280, 900, 49], [1366, 650, 164], [1366, 768, 109], [1440, 789, 94], [1440, 800, 206], [1440, 900, 185], [1512, 860, 143], [1512, 982, 61],
    [1536, 730, 77], [1536, 864, 120], [1600, 900, 185], [1680, 920, 176], [1680, 1050, 135], [1728, 995, 144], [1728, 1000, 98], [1728, 1117, 240], [1905, 950, 144], [1920, 945, 121], [1920, 953, 21], [1920, 1080, 156],
    [1920, 1200, 444], [2048, 1152, 60], [2560, 1300, 27], [2560, 1440, 80], [3440, 1440, 438],
];
const seedFor = (w, h) => { const off = ([a, b]) => Math.abs(w - a) * 8 + Math.abs(h - b); return SEEDS.reduce((p, q) => (off(q) < off(p) ? q : p))[2]; };
const S_ = [53, 109.2, 39, 107.4, 26, 103.4, 17, 98.3, 12.4, 94, 7.9, 87, 5.9, 80, 5.8, 71, 7.9, 63, 16, 53.6, 28, 47.8, 42, 44.7, 77, 40.3, 85, 38.3, 90.7, 33.7, 89.4, 29, 84, 24.7, 77, 22.6, 64, 21.6, 50, 22.6, 38, 26.9, 28, 36.7, 1, 28.9, 11, 14.4, 24, 5.5, 35, 1.7, 47, -0.4, 67, -1.2, 79, -0.3, 93, 2.6, 103, 6.7, 109.5, 11, 116, 18.2, 119.4, 26, 120.4, 35, 118.5, 45, 111, 55.1, 99, 61.4, 86, 64.4, 42, 70.6, 38, 72.7, 35.6, 76, 36.7, 81, 42, 84.2, 52, 86.2, 74, 85.3, 84, 82.1, 94, 72.5, 119.5, 81, 110, 94.5, 96, 103.5, 76, 108.5];
const P_ = [7.9, 107.5, 7.9, 0.5, 38.5, 0.5, 38.5, 34.4, 71, 34.4, 81, 34.8, 91, 36.8, 100, 40.6, 109, 48, 113.4, 55, 115.5, 62, 116.2, 70, 115.5, 79, 113.2, 87, 109, 93.7, 104, 98.6, 98, 102.4, 90, 105.4, 81, 107, 71, 107.5], PH = [38.5, 84.8, 69, 84.7, 75, 84.4, 79, 83.2, 82.9, 80.8, 85.4, 76, 86.1, 71, 85.6, 64.7, 82.5, 60, 79, 57.9, 74, 56.6, 38.5, 56.4];

export default async function (stage, K) {
  const { THREE, C, mat, mesh, clamp, lerp, damp, spring } = K, { scene, camera, reduced } = stage, V2 = THREE.Vector2, V3 = THREE.Vector3, pl = (c) => mat.plastic(c), mt = (c = '#D9DCE0') => mat.metal(c);
  const world = new World(), TAU = Math.PI * 2;
  /** One of the project's own pictures, which Compose shows too. */
  const own = (name) => K.tex(`../composeResources/potfolio.shared.generated.resources/drawable/${name}`);
  // All of them are on their way while the first toys are made.
  const icons = Promise.all([own('app_ev_icon'), own('app_ops_icon')]), shots = Object.fromEntries(['habito', 'quotify', 'country_quiz', 'veggito', 'stock_up'].map((app) => [app, K.tex(`s_${app}_1`)])); shots.ops = own('ops_screen_2');

  /* ---------- shapes with weighted normals, so bevels read as moulded edges ---------- */
  function soft(g, crease = 0.75, caps = false) {
    if (g.index) g = g.toNonIndexed(); const p = g.attributes.position.array, n = p.length / 9, F = new Float64Array(n * 4), at = new Map(), out = new Float32Array(p.length), cos = Math.cos(crease);
    const key = (i) => `${Math.round(p[i] * 2e3)},${Math.round(p[i + 1] * 2e3)},${Math.round(p[i + 2] * 2e3)}`;
    for (let t = 0; t < n; t++) { const i = t * 9, ax = p[i + 3] - p[i], ay = p[i + 4] - p[i + 1], az = p[i + 5] - p[i + 2], bx = p[i + 6] - p[i], by = p[i + 7] - p[i + 1], bz = p[i + 8] - p[i + 2], x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx; F.set([x, y, z, Math.hypot(x, y, z) || 1e-9], t * 4); for (let c = 0; c < 3; c++) { const k = key(i + c * 3); if (!at.has(k)) at.set(k, []); at.get(k).push(t); } }
    for (let t = 0; t < n; t++) for (let c = 0; c < 3; c++) { const i = t * 9 + c * 3, a = t * 4; if (caps && Math.abs(F[a + 2]) > 0.999 * F[a + 3]) { out[i + 2] = Math.sign(F[a + 2]); continue; } let x = 0, y = 0, z = 0; for (const u of at.get(key(i))) { const b = u * 4; if ((F[a] * F[b] + F[a + 1] * F[b + 1] + F[a + 2] * F[b + 2]) / (F[a + 3] * F[b + 3]) > cos) { x += F[b]; y += F[b + 1]; z += F[b + 2]; } } const l = Math.hypot(x, y, z) || 1; out[i] = x / l; out[i + 1] = y / l; out[i + 2] = z / l; }
    g.setAttribute('normal', new THREE.BufferAttribute(out, 3)); return g;
  }
  const outline = (P, k = 1, dx = 0, dy = 0) => { const s = []; for (let i = 0; i < P.length; i += 2) s.push(new V2((P[i] + dx) * k, (P[i + 1] + dy) * k)); return s; };
  /** A polygon with its corners rounded by r. */
  function rounded(pts, r, n = 3) {
    const out = [], m = pts.length; for (let i = 0; i < m; i++) { const a = pts[(i + m - 1) % m], b = pts[i], c = pts[(i + 1) % m], u = a.clone().sub(b), v = c.clone().sub(b), q = Math.min(r, u.length() * 0.45, v.length() * 0.45), p0 = b.clone().add(u.setLength(q)), p2 = b.clone().add(v.setLength(q)); for (let k = 0; k <= n; k++) { const t = k / n; out.push(new V2((1 - t) ** 2 * p0.x + 2 * t * (1 - t) * b.x + t * t * p2.x, (1 - t) ** 2 * p0.y + 2 * t * (1 - t) * b.y + t * t * p2.y)); } } return out;
  }
  /** Extrudes an outline to a thickness, centred on z = 0 and facing +z. */
  function cut(pts, t, bev, color, { holes = [], at, rot, m = null, seg = 2 } = {}) {
    const s = pts.getPoints ? pts : new THREE.Shape(pts); for (const h of holes) s.holes.push(new THREE.Path(h));
    const g = new THREE.ExtrudeGeometry(s, { depth: t - bev * 2, bevelEnabled: true, bevelThickness: bev, bevelSize: bev, bevelOffset: -bev, bevelSegments: seg, curveSegments: 5 }); g.translate(0, 0, -(t - bev * 2) / 2);
    return mesh(soft(g, 0.75, true), m ?? pl(color), { at, rot });
  }
  const plate = (w, h, t, r, color, o = {}) => cut(K.rrect(w, h, r), t, o.bev ?? Math.min(0.03, t * 0.4), color, o);
  const brick = (w, h, d, r, color, at, rot, seg = 2) => mesh(new RoundedBoxGeometry(w, h, d, seg, r), pl(color), { at, rot });
  const turn = (P, color, { at, rot, seg = 28, m = null } = {}) => { const p = []; for (let i = 0; i < P.length; i += 2) p.push(new V2(P[i], P[i + 1])); if (area2(P) < 0) p.reverse(); return mesh(soft(new THREE.LatheGeometry(p, seg), 0.7), m ?? pl(color), { at, rot }); };
  /** Fills in a smooth curve through profile points. */
  const bend = (P, n = 14) => new THREE.SplineCurve(outline(P)).getPoints(n).flatMap((v) => [Math.max(0, v.x), v.y]);
  /** Cuts every gentle corner of a traced outline in two, so round letters stay round. */
  const chaikin = (pts) => pts.flatMap((b, i) => { const n = pts.length, a = pts[(i + n - 1) % n], c = pts[(i + 1) % n], u = b.clone().sub(a), v = c.clone().sub(b), t = Math.abs(Math.atan2(u.x * v.y - u.y * v.x, u.dot(v))); return t < 0.05 || t > 0.62 ? [b] : [b.clone().addScaledVector(u, -0.25), b.clone().addScaledVector(v, 0.25)]; });
  /** A disc or drum with rounded edges, standing on y. */
  const drum = (r, h, e, color, o = {}) => { const p = [0, -h / 2]; for (let i = 0; i <= 3; i++) { const a = -Math.PI / 2 + (i / 3) * Math.PI / 2; p.push(r - e + Math.cos(a) * e, -h / 2 + e + Math.sin(a) * e); } for (let i = 0; i <= 3; i++) { const a = (i / 3) * Math.PI / 2; p.push(r - e + Math.cos(a) * e, h / 2 - e + Math.sin(a) * e); } p.push(0, h / 2); return turn(p, color, o); };
  const orb = (r, color, at, seg = 20) => mesh(new THREE.SphereGeometry(r, seg, Math.round(seg * 0.65)), pl(color), { at });
  const hoop = (R, r, color, { at, rot, arc = TAU, seg = 28, m = null } = {}) => mesh(new THREE.TorusGeometry(R, r, r > 0.1 ? 16 : 10, seg, arc), m ?? pl(color), { at, rot });
  const pipe = (pts, r, color, { seg = 20, m = null, sides = 10 } = {}) => mesh(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(pts.map((p) => new V3(...p))), seg, r, sides), m ?? pl(color));
  const FLAT = [Math.PI / 2, 0, 0];

  /* ---------- one printed sheet for every label and app icon ---------- */
  const [icoEv, icoOps] = await icons, A = 1024, cells = {};
  const sheet = K.canvasTex(A, A, (g) => {
    g.fillStyle = '#fff'; g.fillRect(0, 0, A, A); const { display } = K.FONT;
    const cell = (name, x, y, w, h, bg, draw) => { cells[name] = [x, y, w, h]; g.save(); g.beginPath(); g.rect(x, y, w, h); g.clip(); g.fillStyle = bg; g.fillRect(x, y, w, h); g.translate(x + w / 2, y + h / 2); g.textAlign = 'center'; g.textBaseline = 'middle'; draw(g); g.restore(); };
    const word = (t, px, color) => (c) => { c.font = `400 ${px}px ${display}`; c.fillStyle = color; c.fillText(t, 0, px * 0.05); };
    cell('L7', 0, 0, 200, 200, C.cobalt, word('L7', 118, '#fff')); cell('L1', 200, 0, 200, 200, C.pink, word('L1', 118, C.ink)); cell('L5', 400, 0, 200, 200, C.lilac, word('L5', 118, C.ink));
    cell('merged', 600, 0, 420, 100, C.butter, word('MERGED', 72, C.ink)); cell('at', 600, 100, 200, 200, C.cobalt, word('@', 128, '#fff')); cell('eq', 800, 100, 200, 200, C.butter, (c) => { c.fillStyle = C.ink; for (const y of [-46, 14]) { c.beginPath(); c.roundRect(-66, y, 132, 32, 12); c.fill(); } }); cell('stamp', 0, 200, 560, 200, C.cobalt, (c) => { c.scale(-1, 1); c.strokeStyle = c.fillStyle = '#fff'; c.lineWidth = 12; c.beginPath(); c.roundRect(-262, -82, 524, 164, 26); c.stroke(); c.font = `400 88px ${display}`; c.fillText('MERGED', 0, 5); });
    const pic = (t, bg) => (c) => { c.beginPath(); c.roundRect(-150, -150, 300, 300, 66); c.clip(); c.drawImage(t.image, -150, -150, 300, 300); };
    cell('ev', 0, 400, 310, 310, C.white, pic(icoEv)); cell('ops', 320, 400, 310, 310, C.sky, pic(icoOps));
  });
  sheet.generateMipmaps = true;
  /** A label, printed in its cell's own ground so it sits seamlessly on plastic of that colour. */
  const label = (name, w, at, rot) => { const [x, y, cw, ch] = cells[name], g = new THREE.PlaneGeometry(w, (w * ch) / cw), uv = g.attributes.uv, i = 3; for (let k = 0; k < 4; k++) uv.setXY(k, (x + i + uv.getX(k) * (cw - i * 2)) / A, 1 - (y + i + (1 - uv.getY(k)) * (ch - i * 2)) / A); const m = mesh(g, pl(C.white), { at, rot, cast: false }); m.userData.print = true; return m; };

  /* ---------- everything a toy is made of ends up in one mesh, coloured per corner ---------- */
  const plastic = new THREE.MeshPhysicalMaterial({ vertexColors: true, map: sheet, roughness: 0.4, specularIntensity: 0.4, clearcoat: 0.6, clearcoatRoughness: 0.4 }), steel = new THREE.MeshStandardMaterial({ vertexColors: true, metalness: 1, roughness: 0.27 });
  function fuse(group) {
    group.updateMatrixWorld(true); const sets = [[], []], rest = [];
    group.traverse((o) => { if (!o.isMesh) return; if (o.userData.keep) { rest.push(o); return; } let g = o.geometry.clone(); g.applyMatrix4(o.matrixWorld); const n = g.attributes.position.count, c = o.material.color, col = new Float32Array(n * 3), own = g.attributes.color; for (let i = 0; i < n; i++) col.set(own ? [own.getX(i), own.getY(i), own.getZ(i)] : [c.r, c.g, c.b], i * 3); g.setAttribute('color', new THREE.BufferAttribute(col, 3)); if (!o.userData.print) g.setAttribute('uv', new THREE.BufferAttribute(new Float32Array(n * 2).fill(0.02), 2)); if (!g.index) g.setIndex([...Array(n).keys()]); g.groups = []; g.morphAttributes = {}; sets[o.material.metalness === 1 ? 1 : 0].push(g); });
    const out = new THREE.Group(); sets.forEach((l, i) => { if (l.length) out.add(mesh(mergeGeometries(l), i ? steel : plastic)); }); rest.forEach((o) => { o.matrixWorld.decompose(o.position, o.quaternion, o.scale); out.add(o); }); return out;
  }
  const G = (...m) => { const g = new THREE.Group(); for (const o of m) g.add(o); return g; };

  /* ================================================= the toys ================================================= */
  const toys = []; // { g: Group, b: body, tick? }
  function toy(name, model, shapes, o = {}) { const g = fuse(model), b = world.add(shapes, o), wrap = new THREE.Group(); g.position.set(-b.com[0], -b.com[1], -b.com[2]); wrap.add(g); wrap.visible = false; scene.add(wrap); const t = { name, says: o.says ?? name, g: wrap, b }; toys.push(t); return t; }
  const at = (o, x, y, z) => { o.position.set(x, y, z); return o; };

  const screenGeo = K.screenMesh(null).geometry, camGeo = new THREE.CircleGeometry(0.028, 16);
  async function phone(app, color, side = color) {
    const t = await shots[app]; await stage.rest(); K.kit.renderer?.initTexture(t); await stage.rest(); const scr = mesh(screenGeo, new THREE.MeshStandardMaterial({ color: '#000', emissive: '#fff', emissiveMap: t, roughness: 0.45, envMapIntensity: 0.3, toneMapped: false }), { at: [0, 0, 0.0735], cast: false, receive: false }); scr.userData.keep = true;
    const g = G(plate(1, 2.145, 0.13, 0.17, color, { bev: 0.042, seg: 3 }), plate(0.955, 2.1, 0.014, 0.15, '#0C0C0F', { at: [0, 0, 0.065], bev: 0.004, seg: 1 }), scr, mesh(camGeo, pl('#08080a'), { at: [0, 0.965, 0.0742] }), brick(0.03, 0.2, 0.05, 0.012, side, [0.505, 0.5, 0], undefined, 1), brick(0.03, 0.34, 0.05, 0.012, side, [0.505, 0.18, 0], undefined, 1), plate(0.44, 0.44, 0.05, 0.12, color, { at: [-0.22, 0.79, -0.075], bev: 0.016 }));
    for (const [x, y] of [[-0.32, 0.88], [-0.12, 0.88], [-0.32, 0.69]]) g.add(drum(0.075, 0.05, 0.012, '#0C0C0F', { at: [x, y, -0.1], rot: FLAT, seg: 16 })); g.add(drum(0.03, 0.05, 0.01, C.butter, { at: [-0.12, 0.69, -0.085], rot: FLAT, seg: 10 }));
    const m = new THREE.Group(); g.scale.setScalar(1.06); m.add(g); return toy('phone', m, [{ k: 'box', hx: 0.48, hy: 1.085, hz: 0.02, r: 0.05 }], { face: 1, up: 0.5, density: 2.6, grip: 0.7, says: app });
  }
  function envelope() {
    const w = 1.66, h = 1.14, d = 0.24, flap = rounded([new V2(-w / 2 + 0.05, h / 2 - 0.04), new V2(0, -0.16), new V2(w / 2 - 0.05, h / 2 - 0.04)], 0.14, 4), fold = (s) => { const m = brick(0.86, 0.022, 0.022, 0.01, '#CFD3D8', [s * 0.48, -0.27, d / 2], [0, 0, s * -0.66], 1); return m; };
    return toy('envelope', G(plate(w, h, d, 0.13, C.white, { bev: 0.06, seg: 3 }), fold(1), fold(-1), cut(flap, 0.07, 0.028, C.sky, { at: [0, 0, d / 2 + 0.012] }), drum(0.21, 0.07, 0.025, C.cobalt, { at: [0, -0.05, d / 2 + 0.055], rot: FLAT }), label('at', 0.25, [0, -0.05, d / 2 + 0.0915])), [{ k: 'box', hx: w / 2 - 0.06, hy: h / 2 - 0.06, hz: d / 2 - 0.05, r: 0.06 }], { face: 1.2, up: 1.3, density: 1.1, low: 0.14 });
  }
  function flat(name, pts, t, bev, color, { holes = [], hull, r = 0.05, ...o } = {}) { const p = r ? rounded(pts, r) : pts, H = hull ?? pts; return toy(name, G(cut(p, t, bev, color, { holes, seg: 3 })), [{ k: 'cut', P: H.flatMap((v) => [v.x, v.y]), h: t / 2 }], { face: 1.8, up: 1.3, low: 0.1, ...o }); }
  const bolt = () => flat('bolt', outline([13, 2, 4, 14, 10, 14, 9, 22, 18, 10, 12, 10], 0.088, -11, -12).map((v) => v.set(v.x, -v.y)).reverse(), 0.42, 0.055, C.butter, { r: 0.13 });
  function rune() { // Strokes of half-width h, mitred where they meet.
    const h = 1.12, a = 0.673, b = 0.74, k = 0.079, f = (P) => outline(P, k), rx = (b * 10 + 2 * h) / (2 * a), nx = h / a, sy = (h * a + h) / b, top = 10 + h * 1.15, tx = (b * 10 + h - b * top) / a, cx = h * a, cy = h * b, hx = (b * 10 - 2 * h) / (2 * a), hy = (b * 10 - h - a * h) / b;
    const o = f([-h, top, -h, sy, -5.5 + cx, 5 + cy, -5.5 - cx, 5 - cy, -nx, 0, -5.5 - cx, -5 + cy, -5.5 + cx, -5 - cy, -h, -sy, -h, -top, tx, -top, rx, -5, nx, 0, rx, 5, tx, top]);
    return flat('bluetooth', o, 0.4, 0.034, C.cobalt, { r: 0.08, holes: [f([h, hy, hx, 5, h, sy]), f([h, -hy, h, -sy, hx, -5])] });
  }
  const letter = (ch, P, holes, color) => { const k = 1.42 / 110, o = outline(P, k, -60, -54), fine = (l) => K.traced(outline(l, 1, -60, -54), 0.13).map((v) => v.multiplyScalar(k)), simple = o.filter((_, i) => i % 2 === 0); return flat(ch, fine(P), 0.5, 0.075, color, { r: 0, hull: ch === 'S' ? simple : o, holes: holes.map(fine), up: 1.7, low: 0.24 }); };
  function bell() {
    const P = [0.44, -0.42, 0.56, -0.42, 0.6, -0.39, ...bend([0.6, -0.33, 0.48, -0.2, 0.42, 0.02, 0.38, 0.3, 0.3, 0.46, 0.14, 0.55, 0, 0.56], 18)];
    return toy('bell', G(turn([0, 0.4, 0.34, 0.2, 0.37, -0.06, ...P], C.butter, { seg: 32 }), hoop(0.5, 0.028, '#FFD567', { at: [0, -0.24, 0], rot: FLAT }), hoop(0.425, 0.022, '#FFD567', { at: [0, 0.08, 0], rot: FLAT }), orb(0.17, C.ink, [0, -0.42, 0]), mesh(new THREE.CylinderGeometry(0.03, 0.03, 0.7, 8), pl(C.ink), { at: [0, -0.08, 0] }), hoop(0.12, 0.045, C.ink, { at: [0, 0.68, 0], seg: 20 })), [{ k: 'turn', P: [0, -0.42, 0.6, -0.42, 0.6, -0.33, 0.48, -0.2, 0.38, 0.3, 0.3, 0.46, 0, 0.57] }, { k: 'cap', h: 0, r: 0.17, at: [0, -0.42, 0] }, { k: 'tor', R: 0.12, r: 0.045, at: [0, 0.68, 0] }], { up: 1, low: 0.12 });
  }
  function plug() {
    const g = G(), z = 0.34; // The head looks along +z; the grip runs down and back.
    g.add(turn([0, -0.05, 0.3, -0.05, 0.34, 0.02, 0.36, 0.3, 0.39, 0.33, 0.43, 0.33, 0.46, 0.29, 0.46, -0.24, 0.4, -0.3, 0, -0.3], C.ink, { at: [0, 0.42, z], rot: FLAT, seg: 32 }), drum(0.51, 0.16, 0.05, C.cobalt, { at: [0, 0.42, z - 0.3], rot: FLAT, seg: 32 }));
    g.add(turn([0, 0.32, 0.4, 0.32, ...bend([0.47, 0.27, 0.48, 0.1, 0.42, -0.16, 0.3, -0.34, 0.14, -0.42, 0, -0.43], 14)], C.white, { at: [0, 0.42, z - 0.62], rot: FLAT, seg: 32 }), pipe([[0, 0.38, -0.36], [0, 0.1, -0.46], [0, -0.3, -0.45], [0, -0.72, -0.34]], 0.215, C.white, { sides: 16, seg: 18 }), brick(0.16, 0.34, 0.16, 0.06, C.cobalt, [0, -0.02, -0.24], [-0.14, 0, 0]));
    for (let i = 0; i < 4; i++) g.add(drum(0.235 - i * 0.026, 0.085, 0.03, C.ink, { at: [0, -0.76 - i * 0.082, -0.325 + i * 0.026], rot: [-0.27, 0, 0], seg: 18 }));
    g.add(pipe([[0, -1.0, -0.25], [0.02, -1.16, -0.18], [0.12, -1.28, -0.06], [0.3, -1.3, 0.06]], 0.085, C.ink, { sides: 10, seg: 14 }), drum(0.105, 0.14, 0.03, mt().color, { at: [0.36, -1.295, 0.09], rot: [0, 0.4, 1.57], seg: 12, m: mt('#F0C04A') }));
    for (const [x, y, r] of [[-0.15, 0.17, 0.05], [0.15, 0.17, 0.05], [-0.21, -0.02, 0.066], [0, 0.0, 0.066], [0.21, -0.02, 0.066], [-0.11, -0.2, 0.066], [0.11, -0.2, 0.066]]) g.add(mesh(new THREE.CylinderGeometry(r, r, 0.22, 12), mt('#F0C04A'), { at: [x, 0.42 + y, z + 0.12], rot: FLAT }));
    return toy('plug', g, [{ k: 'turn', P: [0, -0.68, 0.36, -0.6, 0.5, -0.3, 0.5, -0.1, 0.46, 0.33, 0, 0.33], at: [0, 0.42, z - 0.3 + 0.3], rot: FLAT }, { k: 'cap', h: 0.42, r: 0.225, at: [0, -0.28, -0.42], rot: [-0.12, 0, 0] }, { k: 'cap', h: 0.1, r: 0.12, at: [0.1, -1.2, -0.1], rot: [0.5, 0, 0.9] }], { face: 0.5, up: 0.7 });
  }
  function lighthouse() {
    const r = (y) => lerp(0.5, 0.31, (y + 1.0) / 1.42), g = G(drum(0.66, 0.2, 0.06, C.ink, { at: [0, -1.08, 0], seg: 32 }));
    for (let i = 0; i < 5; i++) { const a = -1 + i * 0.284, b = a + 0.284, k = i % 2 ? 0.012 : 0; g.add(turn([0, a, r(a) + k, a, r(b) + k, b, 0, b], i % 2 ? C.cobalt : C.white, { seg: 32 })); }
    g.add(drum(0.45, 0.09, 0.03, C.ink, { at: [0, 0.46, 0], seg: 32 }), hoop(0.42, 0.018, C.white, { at: [0, 0.68, 0], rot: FLAT }), drum(0.25, 0.4, 0.03, C.butter, { at: [0, 0.68, 0], seg: 20 }), turn([0, 0.86, 0.33, 0.86, 0.36, 0.89, ...bend([0.34, 0.93, 0.24, 1.08, 0.08, 1.2, 0, 1.21], 9)], C.cobalt), orb(0.075, C.butter, [0, 1.26, 0], 14));
    for (let i = 0; i < 8; i++) { const a = (i / 8) * TAU; g.add(mesh(new THREE.CylinderGeometry(0.014, 0.014, 0.22, 6), pl(C.white), { at: [Math.cos(a) * 0.42, 0.58, Math.sin(a) * 0.42] })); if (i % 2) g.add(brick(0.03, 0.38, 0.03, 0.008, C.ink, [Math.cos(a) * 0.245, 0.68, Math.sin(a) * 0.245], undefined, 1)); }
    const door = K.rrect(0.24, 0.42, 0.11); g.add(cut(door, 0.08, 0.02, C.ink, { at: [0, -0.78, 0.46], rot: [-0.13, 0, 0] }), drum(0.075, 0.06, 0.02, C.butter, { at: [0, -0.28, 0.395], rot: [Math.PI / 2 - 0.13, 0, 0], seg: 14 }), drum(0.075, 0.06, 0.02, C.butter, { at: [0, 0.2, 0.33], rot: [Math.PI / 2 - 0.13, 0, 0], seg: 14 }));
    return toy('lighthouse', g, [{ k: 'turn', P: [0, -1.18, 0.66, -1.18, 0.66, -0.99, 0.51, -0.96, 0.32, 0.4, 0.45, 0.42, 0.45, 0.66, 0.36, 0.9, 0.08, 1.24, 0, 1.33] }], { up: 1.6, low: 0.42 });
  }
  function cube(name, color) {
    const s = 1.02, h = s / 2 + 0.0015, g = G(brick(s, s, s, 0.17, color, undefined, undefined, 4)); for (const r of [[0, 0, 0], [0, Math.PI / 2, 0], [0, Math.PI, 0], [0, -Math.PI / 2, 0], [-Math.PI / 2, 0, 0], [Math.PI / 2, 0, 0]]) g.add(label(name, 0.64, new V3(0, 0, h).applyEuler(new THREE.Euler(...r)).toArray(), r));
    return toy(name, g, [{ k: 'box', hx: 0.37, hy: 0.37, hz: 0.37, r: 0.14 }], { up: 1.7, low: 0.17 });
  }
  function stairs() {
    const n = 4, w = 1.5, h = 1.16, P = [-w / 2, -h / 2, w / 2, -h / 2], g = G(); for (let i = n; i > 0; i--) { const x = -w / 2 + (w * i) / n, y = -h / 2 + (h * (n - i + 1)) / n; P.push(x, y, x - w / n, y); }
    const o = outline(P.slice(0, -2).concat(-w / 2, h / 2)); g.add(cut(o, 0.86, 0.035, C.pink));
    for (let i = 0; i < n; i++) g.add(brick(w / n + 0.05, 0.075, 0.98, 0.03, C.white, [w / 2 - (w * (i + 0.5)) / n + 0.012, -h / 2 + (h * (i + 1)) / n + 0.02, 0]));
    g.add(cut(K.rrect(0.2, 0.34, 0.09), 0.06, 0.016, C.ink, { at: [-0.5, -0.36, 0.44] }), orb(0.022, C.butter, [-0.44, -0.37, 0.475], 8));
    return toy('stairs', g, [{ k: 'cut', P: o.flatMap((v) => [v.x, v.y + 0.03]), h: 0.48 }], { up: 1.4, face: 1.1, low: 0.16 });
  }
  function key() {
    const ring = new THREE.Shape().absarc(0, 0, 0.42, 0, TAU).getPoints(16), g = G(cut(ring, 0.26, 0.07, C.lilac, { at: [0, 0.62, 0], holes: [new THREE.Path().absarc(0, 0.08, 0.17, 0, TAU, true).getPoints(8)], seg: 3 }), drum(0.17, 0.12, 0.04, C.ink, { at: [0, 0.2, 0], seg: 18 }), turn([0, -0.95, 0.07, -0.95, 0.105, -0.9, 0.105, 0.2, 0, 0.2], 0, { m: mt(), seg: 16 }));
    for (const [y, w] of [[-0.8, 0.3], [-0.58, 0.2], [-0.4, 0.27]]) g.add(mesh(new RoundedBoxGeometry(w, 0.13, 0.12, 2, 0.03), mt(), { at: [w / 2, y, 0] }));
    return toy('key', g, [{ k: 'turn', P: [0, -0.13, 0.4, -0.13, 0.42, -0.08, 0.42, 0.08, 0.4, 0.13, 0, 0.13], at: [0, 0.62, 0], rot: FLAT }, { k: 'cap', h: 0.45, r: 0.105, at: [0, -0.38, 0] }, { k: 'box', hx: 0.1, hy: 0.24, hz: 0.03, r: 0.03, at: [0.16, -0.6, 0] }], { face: 1, density: 1.4 });
  }
  function capsule(a, b) {
    const r = 0.29, h = 0.36, half = (s, c, R) => { const p = s > 0 ? [0, 0, R, 0] : []; for (let i = 0; i <= 7; i++) { const t = (i / 7) * Math.PI / 2; s > 0 ? p.push(Math.cos(t) * R, h + Math.sin(t) * R) : p.push(Math.sin(t) * R, -h - Math.cos(t) * R); } if (s < 0) p.push(R, 0.0, 0, 0); return turn(p, c, { seg: 24 }); };
    return toy('pill', G(half(1, a, r), half(-1, b, r * 0.985)), [{ k: 'cap', h, r }], { spin: 1.6 });
  }
  function padlock() {
    const arc = [[0.27, 0.1, 0]]; for (let i = 0; i <= 8; i++) { const t = (i / 8) * Math.PI; arc.push([Math.cos(t) * 0.27, 0.56 + Math.sin(t) * 0.29, 0]); } arc.push([-0.27, 0.1, 0]);
    const g = G(plate(1.06, 0.88, 0.46, 0.2, C.white, { at: [0, -0.22, 0], bev: 0.09, seg: 3 }), pipe(arc, 0.085, 0, { m: mt(), seg: 30, sides: 12 }), drum(0.13, 0.08, 0.025, C.ink, { at: [0, -0.14, 0.215], rot: FLAT, seg: 20 }), brick(0.095, 0.27, 0.075, 0.03, C.ink, [0, -0.29, 0.217]));
    for (const s of [-1, 1]) g.add(drum(0.115, 0.06, 0.02, C.ink, { at: [s * 0.27, 0.225, 0], seg: 16 }));
    return toy('padlock', g, [{ k: 'box', hx: 0.45, hy: 0.36, hz: 0.15, r: 0.08, at: [0, -0.22, 0] }, { k: 'tor', R: 0.27, r: 0.085, at: [0, 0.56, 0] }, { k: 'box', hx: 0.27, hy: 0.16, hz: 0.02, r: 0.07, at: [0, 0.36, 0] }], { face: 0.9, up: 1.1, density: 1.3, low: 0.12 });
  }
  function stamp() {
    const g = G(brick(1.3, 0.16, 0.74, 0.05, C.cobalt, [0, -0.6, 0]), brick(1.36, 0.26, 0.8, 0.08, C.white, [0, -0.4, 0]), turn([0, -0.3, ...bend([0.26, -0.28, 0.21, -0.18, 0.14, 0, 0.15, 0.14, 0.26, 0.28, 0.34, 0.45, 0.33, 0.62, 0.24, 0.77, 0.1, 0.84, 0, 0.85], 26)], C.pink, { seg: 28 }), hoop(0.155, 0.035, 0, { at: [0, 0.04, 0], rot: FLAT, m: mt() }), plate(0.94, 0.19, 0.03, 0.06, C.butter, { at: [0, -0.4, 0.405] }), label('merged', 0.72, [0, -0.4, 0.4215]), label('stamp', 1.16, [0, -0.6815, 0], [Math.PI / 2, 0, 0]));
    for (const s of [-1, 1]) g.add(drum(0.05, 0.03, 0.01, 0, { at: [s * 0.55, -0.27, 0.28], seg: 10, m: mt() }));
    return toy('stamp', g, [{ k: 'box', hx: 0.6, hy: 0.13, hz: 0.32, r: 0.08, at: [0, -0.47, 0] }, { k: 'turn', P: [0, -0.3, 0.16, -0.2, 0.15, 0.1, 0.34, 0.45, 0.33, 0.62, 0.12, 0.84, 0, 0.85] }], { face: 0.7, up: 1.3, low: 0.14 });
  }
  function duck() { // From the desk in Writing. It listens.
    const k = 1.3, yaw = 0.92, sn = Math.sin(yaw), cs = Math.cos(yaw), p = (x, y, z) => [(x * cs + z * sn) * k, y * k, (z * cs - x * sn) * k], rot = [0, yaw - Math.PI / 2, -Math.PI / 2], small = 0.262;
    const { body, upper, lower } = duckParts(), g = G(...[body, upper, lower].map((part) => mesh(part, pl(C.white))));
    for (const s of [-1, 1]) { const e = orb(1, C.ink, [s * EYE[0], EYE[1], EYE[2]], 18); e.scale.set(...EYE_SIZE); e.rotation.set(-0.18, s * 0.43, 0, 'YXZ'); // The light in it lies on the curve of the eye.
      const [a, c, d] = EYE_SIZE, x = 0.05, y = 0.11, z = d * Math.sqrt(1 - (x / a) ** 2 - (y / c) ** 2), w = orb(0.062, C.white, new THREE.Vector3(x, y, z).applyQuaternion(e.quaternion).add(e.position).toArray(), 12); w.scale.set(1, 1.15, 0.2);
      w.quaternion.setFromUnitVectors(new THREE.Vector3(0, 0, 1), new THREE.Vector3(x / a / a, y / c / c, z / d / d).normalize()).premultiply(e.quaternion); g.add(e, w); }
    g.scale.setScalar(small * k); g.position.set(0.04 * sn * k, -0.313 * k, 0.04 * cs * k); g.rotation.y = yaw; const m = new THREE.Group(); m.add(g);
    return toy('duck', m, [{ k: 'cap', h: 0.13 * k, r: 0.32 * k, at: p(0, 0, 0), rot }, { k: 'cap', h: 0, r: 0.29 * k, at: p(0, 0.5, 0.19) }, { k: 'cap', h: 0, r: 0.12 * k, at: p(0, 0.2, -0.47) }, { k: 'cap', h: 0, r: 0.07 * k, at: p(0, 0.44, 0.56) }], { up: 1.6, face: 1, low: 0.2, density: 0.8 });
  }
  /** One of the articles, as it first was. */
  const HEADLINE = 'Building a smart, adaptive, fully animated bottom bar for onboarding in Jetpack Compose';
  async function paper() { // A page that went in the bin.
    // The same crushed sheet as on the writing desk (paper.js): printed on one side, and blank on its back, which is a second skin here.
    const ball = balled(), g = soft(geometry(ball).scale(0.95, 0.95, 0.95), 0.3), n = g.attributes.position.count, front = g.attributes.uv, { light } = g.attributes, deep = new THREE.Color('#B3A3BE'), pale = new THREE.Color(C.white), c = new THREE.Color(), X = 640, Y = 624, W = 384, H = 400;
    const ink = sheet.image.getContext('2d'); ink.save(); ink.setTransform(1, 0, 0, 1, X, Y); draft(ink, W, H, HEADLINE, HEADLINE); ink.restore(); sheet.needsUpdate = true; await stage.rest();
    const both = (name, size, f) => { const a = g.attributes[name].array, out = new Float32Array(n * 2 * size); out.set(a); for (let i = 0; i < n; i += 3) for (const [k, q] of [[0, 0], [1, 2], [2, 1]]) for (let d = 0; d < size; d++) out[(n + i + k) * size + d] = f(a[(i + q) * size + d]); return new THREE.BufferAttribute(out, size); };
    const skins = new THREE.BufferGeometry(); for (const [name, size, f] of [['position', 3, (v) => v], ['normal', 3, (v) => -v], ['light', 1, (v) => v]]) skins.setAttribute(name, both(name, size, f));
    const uv = new Float32Array(n * 4).fill(0.02), col = new Float32Array(n * 6), { array: l } = skins.attributes.light; for (let i = 0; i < n; i++) { uv[i * 2] = (X + front.getX(i) * W) / A; uv[i * 2 + 1] = 1 - (Y + (1 - front.getY(i)) * H) / A; } for (let i = 0; i < n * 2; i++) c.lerpColors(deep, pale, l[i] * (0.86 + 0.14 * ((Math.floor(i / 3) * 0.618) % 1))).toArray(col, i * 3); // White on white: every plane is a touch different.
    skins.deleteAttribute('light'); skins.setAttribute('uv', new THREE.BufferAttribute(uv, 2)); skins.setAttribute('color', new THREE.BufferAttribute(col, 3)); const m = mesh(skins, pl('#FFFFFF')); m.userData.print = true;
    return toy('paper', G(m), [{ k: 'cap', h: 0, r: 0.385 }], { bounce: 0.3, spin: 2.6, density: 0.5 });
  }
  /** The calculator's fat equals key. */
  const equals = () => toy('equals', G(plate(0.92, 0.92, 0.3, 0.2, C.butter, { bev: 0.07, seg: 3, at: [0, 0, -0.06] }), plate(0.74, 0.74, 0.2, 0.17, C.butter, { bev: 0.05, seg: 3, at: [0, 0, 0.1] }), label('eq', 0.52, [0, 0, 0.2015])), [{ k: 'box', hx: 0.39, hy: 0.39, hz: 0.12, r: 0.07 }], { face: 1.4, up: 1.4, low: 0.1, density: 1.2 });
  async function car() { // The one from the charger in Apps, a little squat, with a bolt on its doors.
    const { paint, glass } = await carShell(() => stage.rest()), { position: p, normal: n } = paint.attributes, low = 0.266, k = [0.885, 0.9, 0.98], shell = G(...[paint, glass, join(carLamps()), join(portLid().map((o) => o.translate(...PORT)))].map((o) => mesh(o, pl(C.white)))), g = G(shell); shell.scale.set(...k); shell.position.set(-0.01 * k[0], -WHEEL[0] * k[1] - low, 0); await stage.rest();
    for (let i = 0; i < p.count; i++) if (p.getZ(i) < -0.383 && Math.hypot(p.getX(i) - 0.377, p.getY(i) - 0.79) < 0.075) { p.setXYZ(i, 0.377, 0.757, -0.384); n.setXYZ(i, 0, 0.2, -0.98); } // only the driver has a mirror: the other one looked like a blob on the windscreen
    for (const s of [-1, 1]) { const l = mesh(lens(), pl(C.white), { at: [LAMP[0], LAMP[1], s * LAMP[2]], rot: [0, -OUT * s, 0] }); l.scale.x = 2.2; shell.add(l); g.add(cut(rounded(outline([13, 2, 4, 14, 10, 14, 9, 22, 18, 10, 12, 10], 0.0125, -11, -12).map((v) => v.set(v.x, -v.y)).reverse(), 0.01, 1), 0.03, 0.008, C.butter, { at: [-0.012, -0.1, s * 0.452], rot: [0, s < 0 ? Math.PI : 0, 0], seg: 1 })); }
    const wheel = wheelParts(22), skin = { tyre: C.ink, rim: C.butter, hub: C.white }; for (const x of AXLES) for (const s of [-1, 1]) for (const [o, part] of wheel) { const w = mesh(o, pl(skin[part]), { at: [(x - 0.01) * k[0], -low - 0.008, s * WHEEL[1] * k[2]], rot: [0, s < 0 ? Math.PI : 0, 0] }); w.scale.setScalar(0.93); g.add(w); }
    const m = new THREE.Group(); m.add(g);
    const t = toy('car', m, [{ k: 'box', hx: 0.9, hy: 0.14, hz: 0.38, r: 0.07, at: [0, -0.02, 0] }, { k: 'cut', P: [-0.7, 0.1, 0.4, 0.1, 0.18, 0.56, -0.52, 0.56], h: 0.44 }, ...[-0.54, 0.54].map((x) => ({ k: 'turn', P: [0, -0.51, 0.22, -0.51, 0.24, -0.46, 0.24, 0.46, 0.22, 0.51, 0, 0.51], at: [x, -0.26, 0], rot: FLAT }))], { up: 1.5, face: 0.8, low: 0.14 });
    const matt = plastic.clone(); matt.roughness = 0.68; matt.clearcoat = 0.02; t.g.traverse((o) => { if (o.material === plastic) o.material = matt; }); return t; // soft vinyl and rubber, as in Apps. A trace of coat keeps it on the shader that the others use
  }
  function buoy() { const g = G(); for (let i = 0; i < 8; i++) g.add(hoop(0.52, i % 2 ? 0.208 : 0.2, i % 2 ? C.cobalt : C.white, { rot: [0, 0, (i / 8) * TAU + 0.12], arc: TAU / 8, seg: 12 })); return toy('lifebuoy', g, [{ k: 'tor', R: 0.52, r: 0.2 }], { face: 1, density: 0.8 }); }
  function toggle() {
    const w = 1.5, h = 0.82, k = drum(0.29, 0.2, 0.07, C.white, { rot: FLAT, seg: 28 }), kg = new THREE.Group(); kg.add(k); const knob = fuse(kg).children[0]; knob.userData.keep = true;
    const t = toy('switch', G(plate(w, h, 0.26, h / 2, C.ink, { bev: 0.07, seg: 3 }), plate(w - 0.18, h - 0.18, 0.03, (h - 0.18) / 2, C.butter, { at: [0, 0, 0.125], bev: 0.01 }), knob), [{ k: 'box', hx: w / 2 - 0.4, hy: 0.02, hz: 0.06, r: 0.02 }, ...[-1, 1].map((s) => ({ k: 'turn', P: [0, -0.13, 0.38, -0.13, 0.41, -0.08, 0.41, 0.13, 0.3, 0.2, 0, 0.2], at: [s * 0.34, 0, 0], rot: FLAT }))], { face: 1, up: 0.3, density: 1.2 }), s = spring(0.34, 260, 19);
    t.tick = (dt) => { knob.position.set(s.step(dt), 0, 0.2); return Math.abs(s.v) > 0.01 || Math.abs(s.x - s.to) > 0.001; }; t.tap = () => { s.to = -s.to; }; return t;
  }
  function hat() {
    const g = G(turn([0, -0.3, 0.6, -0.3, ...bend([0.63, -0.24, 0.6, 0.0, 0.5, 0.24, 0.32, 0.4, 0.12, 0.46, 0, 0.465], 14)], C.butter, { seg: 32 }), drum(0.76, 0.08, 0.035, C.butter, { at: [0.04, -0.29, 0], seg: 36 }), hoop(0.632, 0.022, C.ink, { at: [0, -0.215, 0], rot: FLAT, seg: 36 }));
    for (const z of [-0.2, 0, 0.2]) { const R = z ? 0.6 : 0.66; g.add(pipe(Array.from({ length: 9 }, (_, i) => { const a = 0.35 + (i / 8) * (Math.PI - 0.7); return [Math.cos(a) * R * 0.93, -0.27 + Math.sin(a) * R * (z ? 1.13 : 1.16), z]; }), z ? 0.045 : 0.075, C.butter, { seg: 20, sides: 8 })); }
    return toy('helmet', g, [{ k: 'turn', P: [0, -0.33, 0.77, -0.33, 0.77, -0.25, 0.62, -0.2, 0.52, 0.24, 0.32, 0.44, 0, 0.52] }], { up: 1.2, density: 0.8, low: 0.08 });
  }
  const tile = (name, color) => toy(name, G(plate(1.16, 1.16, 0.34, 0.3, color, { bev: 0.08, seg: 3 }), label(name, 0.88, [0, 0, 0.1715])), [{ k: 'box', hx: 0.5, hy: 0.5, hz: 0.1, r: 0.07 }], { face: 1.3, up: 1.4, low: 0.12 });
  function pencil() {
    // Six sides with soft edges. The sharpener has left its scallops: the paint reaches furthest in the middle of each side.
    const six = rounded(Array.from({ length: 6 }, (_, i) => new V2(Math.cos((i + 0.5) * TAU / 6) * 0.177, Math.sin((i + 0.5) * TAU / 6) * 0.177)), 0.026, 2), way = six.flatMap((a, i) => { const b = six[(i + 1) % six.length], m = a.distanceTo(b) > 0.05 ? 7 : 1; return Array.from({ length: m }, (_, k) => a.clone().lerp(b, k / m)); });
    const far = Math.max(...way.map((v) => v.length())), low = Math.min(...way.map((v) => v.length())), end = way.map((v) => -0.57 - 0.085 * (far - v.length()) / (far - low));
    const skirt = (rows, c) => { const p = []; for (let r = 1; r < rows.length; r++) for (let i = 0; i < way.length; i++) { const k = (i + 1) % way.length, [a, b, d, e] = [rows[r - 1](way[i], end[i]), rows[r - 1](way[k], end[k]), rows[r](way[i], end[i]), rows[r](way[k], end[k])]; p.push(...a, ...b, ...d, ...b, ...e, ...d); } const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(p, 3)); return mesh(soft(g, 0.6), pl(c)); };
    const on = (y, k = 1) => (v, e) => [v.x * k, y ?? e, v.y * k], bare = (t) => (v, e) => { const k = lerp(0.955, 0.0625 / v.length(), t); return [v.x * k, lerp(e + 0.004, -0.875, t), v.y * k]; };
    return toy('pencil', G(skirt([on(0.63), (v, e) => [v.x, e + 0.008, v.y], (v, e) => [v.x * 0.985, e, v.y * 0.985], (v, e) => [v.x * 0.95, e + 0.004, v.y * 0.95]], C.cobalt), skirt([bare(0), bare(0.5), bare(1)], '#F2D8B4'), turn([0, -1.0, 0.022, -0.99, 0.065, -0.88, 0, -0.88], C.ink, { seg: 14 }), drum(0.172, 0.17, 0.02, 0, { at: [0, 0.7, 0], seg: 20, m: mt() }), turn([0, 0.76, 0.155, 0.76, 0.155, 0.9, 0.1, 0.98, 0, 1.0], C.pink, { seg: 20 })), [{ k: 'cap', h: 0.72, r: 0.17, at: [0, 0.12, 0] }, { k: 'cap', h: 0.12, r: 0.05, at: [0, -0.82, 0] }], { spin: 1.2 });
  }

  /* In order of importance: small boxes get the first of these. */
  const make = [
    () => cube('L1', C.pink), () => cube('L5', C.lilac), () => phone('habito', C.butter, C.ink), rune, envelope, lighthouse, () => letter('S', S_, [], C.ink), car, bell, duck, () => phone('quotify', C.white, C.ink), plug, () => letter('P', P_, [PH], C.white), bolt, padlock, () => capsule(C.white, C.cobalt), stamp, paper,
    key, buoy, () => phone('country_quiz', C.cobalt, C.white), stairs, hat, () => cube('L7', C.cobalt), () => tile('ev', C.white), () => phone('veggito', C.lilac, C.ink), toggle, equals, pencil, () => phone('stock_up', C.sky, C.cobalt), () => tile('ops', C.sky), () => capsule(C.pink, C.white), () => phone('ops', C.pink, C.white),
  ];
  for (const f of make) { await f(); await stage.rest(); }
  // Bulky things land first and make the ground; the ones worth reading land on top.
  const FIRST = ['L1', 'L5', 'car', 'lighthouse', 'phone', 'stairs', 'helmet', 'lifebuoy', 'stamp', 'pencil', 'pill', 'L7', 'switch', 'padlock', 'bell', 'plug', 'key', 'ops', 'P', 'bolt', 'ev', 'equals', 'S', 'bluetooth', 'paper', 'envelope', 'duck'];
  const order = toys.map((t, i) => i).sort((a, b) => FIRST.indexOf(toys[a].name) - FIRST.indexOf(toys[b].name) || a - b);
  /* ================================================= Pip ================================================= */
  /* One big Pip sits at the bottom of the box before anything falls. For every chapter he was found in, a small one joins the pile. */
  const R1 = 0.46, R2 = 0.27, PZ = 0, GAP = 0.25, pip = K.buddy({ r: R1 }), stand = new THREE.Group(), holder = new THREE.Group(); pip.position.y = -R1; stand.add(pip); holder.add(stand); scene.add(holder);
  const pal = { name: 'pip', g: holder, b: world.add([{ k: 'cap', h: 0, r: R1 }], { bounce: 0.35, spin: 2.4, density: 1.6 }), rel: stand.quaternion };
  // An unseen sill in front of his face: parts rest on it, so nothing covers his eyes until the box is shaken.
  const sill = world.add([{ k: 'box', hx: GAP - 0.06, hy: 0.38, hz: 0.48, r: 0.05 }], { grip: 0.05, bounce: 0 }); sill.mute = true;
  const kids = Array.from({ length: 10 }, (_, i) => ({ name: 'kid', n: i, g: new THREE.Object3D(), b: world.add([{ k: 'cap', h: 0, r: R2 }], { bounce: 0.45, spin: 2.4, density: 1.4 }), rel: new THREE.Quaternion(), as: new THREE.Quaternion(), sq: spring(1, 420, 13), blink: 1 + i * 0.7, shut: 0 })), everyone = [...toys, pal, ...kids];
  const kk = R2 / 0.34, limb = (r, c, at2, s, seg = 14) => { const m = orb(r * kk, c, at2.map((v) => v * kk), seg); m.scale.set(...s); return m; };
  const crowd = (geo, material, cast) => { const m = new THREE.InstancedMesh(geo, material, kids.length); m.castShadow = cast; m.receiveShadow = true; m.frustumCulled = false; m.boundingSphere = new THREE.Sphere(new V3(), 99); m.count = 0; scene.add(m); return m; }, welded = (...m) => fuse(G(...m)).children[0].geometry;
  const kidSkin = crowd(K.die(R2, 8), K.pipSkin(), true), kidFeet = crowd(welded(...[-1, 1].map((s) => limb(0.105, C.ink, [s * 0.14, -0.29, 0.06], [1, 0.62, 1.35]))), plastic, true), kidEyes = crowd(welded(...[-1, 1].flatMap((s) => { const l = limb(0.0185, C.white, [s * 0.115 + 0.013, 0.043, 0.338], [1, 1, 0.3], 10); l.rotation.set(-0.42, 0.3, 0); return [limb(0.056, C.ink, [s * 0.115, 0, 0.315], [0.82, 1.45, 0.5]), l]; })), plastic, false);
  /**
   * The cloud is the one part too light for the box: it hangs in the air over the pile. For the world it is held in place, so that the hand, the tags and the
   * keyboard find it, but it touches nothing there, and no part feels it: the pile falls as if it weren't there. What comes against it moves it, see waft().
   */
  const cloud = await (async () => {
    const SIZE = 0.66, b = world.add(PUFFS.map(([x, y, z, r]) => ({ k: 'cap', h: 0, r: r * SIZE, at: [x * SIZE, y * SIZE, z * SIZE] }))); b.ghost = b.mute = true; world.pin(b, true); await stage.rest();
    const cotton = cloudParts('#FFFFFF', '#F2CDBB', { fine: 0.6, much: 2, glow: 0.22 }), m = mesh(...cotton, { receive: false }), soft = G(m), g = G(soft); m.add(fluff(cotton)); m.scale.setScalar(SIZE); m.position.set(-b.com[0], -b.com[1], -b.com[2]); scene.add(g); await stage.rest();
    return { name: 'cloud', says: 'cloud', g, soft, b, home: new V3(), v: new V3(), sq: spring(1, 130, 7), t: 0, sway: 0, lean: 0, due: 0, slept: true, late: 0, ask: 0, shade: new V3() };
  })();
  world.ready();

  /* ================================================= the box ================================================= */
  const ZB = -1.5, ZF = 1.5, LIP = 0.3, WALL = 0.62, RIM = 0.2, shade = '#7E1C05', TILT = 0.25, FAR = 30;
  const { key: sun } = K.studio(stage, { area: 15, floor: null, from: [-3.4, 7.6, 7.2], blur: 9, fill: 0.7, key: 2.9 }); sun.shadow.mapSize.set(1536, 1536); sun.shadow.autoUpdate = false; const sunDir = new V3(-3.4, 7.6, 7.2).normalize();
  const dusk = (o) => new THREE.ShadowMaterial({ color: shade, opacity: o, transparent: true });
  const floor = mesh(new THREE.PlaneGeometry(80, ZF - ZB + 0.3), dusk(0.5), { cast: false, rot: [-Math.PI / 2, 0, 0], at: [0, 0, 0.15] }), back = mesh(new THREE.PlaneGeometry(80, 40), dusk(0.42), { cast: false, at: [0, 20, ZB] }); floor.renderOrder = back.renderOrder = -2;
  // The front of the box: a wall under a thick rolled rim.
  const wall = mesh(new THREE.BoxGeometry(70, 24, 0.4), mat.plastic('#1B1C21', { roughness: 0.6, clearcoat: 0.2, clearcoatRoughness: 0.5 }), { at: [0, LIP - 12 - RIM / 2, ZF + 0.04 + 0.3] }), rim = mesh(new RoundedBoxGeometry(70, RIM, WALL, 5, 0.085), mat.plastic('#1C1D22', { roughness: 0.55, clearcoat: 0.25, clearcoatRoughness: 0.3, envMapIntensity: 0.4 }), { at: [0, LIP - RIM / 2, ZF + 0.04 + WALL / 2] }); scene.add(floor, back, wall, rim);
  const screw = () => { const g = G(drum(0.085, 0.05, 0.018, 0, { rot: FLAT, seg: 20, m: mt('#A9AEB4') }), brick(0.11, 0.022, 0.012, 0.004, '#2A2C31', [0, 0, 0.022], [0, 0, 0.6], 1)); const o = fuse(g); o.traverse((m) => { m.castShadow = false; }); scene.add(o); return o; }, screws = [screw(), screw()];
  // Soft contact shadows, all in one draw.
  const smudge = K.blob(1, 1, 0.5, shade), smudges = new THREE.InstancedMesh(smudge.geometry, smudge.material, everyone.length); smudges.renderOrder = -1; smudges.frustumCulled = false; smudges.boundingSphere = new THREE.Sphere(new V3(), 99); scene.add(smudges);
  world.planes = [{ n: [0, 1, 0], d: 0, mu: 1 }, { n: [0, 0, 1], d: ZB, mu: 0.35 }, { n: [0, 0, -1], d: -ZF, mu: 0.35 }, { n: [1, 0, 0], d: -7, mu: 0.4 }, { n: [-1, 0, 0], d: -7, mu: 0.4 }, { n: [0, -1, 0], d: -14, mu: 0.2 }];

  /** What the page said of its panel and of the front of the box, in px. */
  const panel = { left: 0, right: 0, foot: 0 }, front = { high: 0, side: 0, end: 0, up: 0 };
  let half = 7, top = 9, room = 3, shift = 0, ppu = 100, count = toys.length, started = false, poured = 0, spot0 = 0, stale = true; const eye = new V3(), aim = new V3(), jolt = spring(0, 260, 9);
  const sin = Math.sin(TILT), cos = Math.cos(TILT);
  /** The visitor looks along two lines past the panel: over its top, which is the window's, and under its foot. How high each is at depth z. */
  const past = { lid: 0, foot: 0 }, over = (z) => eye.y + (z - eye.z) * past.lid, under = (z) => eye.y + (z - eye.z) * past.foot;
  /** The page sits on whole pixels of the screen, so its numbers differ by a part of one from screen to screen. The smallest difference makes another pile, so what the parts fall by is rounded. */
  const even = (v) => Math.round(v / 2) * 2, near = (v) => Math.round(v * 1e4) / 1e4;
  function fit() {
    stale = false; const { w, h } = stage; [panel.left, panel.right, panel.foot] = String(stage.get('panel', `0,${w},0`)).split(',').map((v) => even(+v)); [front.high, front.side, front.end, front.up] = String(stage.get('foot', '114,60,0,0')).split(',').map(Number); front.high = even(front.high); const tall = even(h), at = (y) => ((tall - y) * 2) / h - 1;
    // The pile has to fit under the panel with a lighthouse in it, and to fill what is there: where the box is more high than wide, its parts are larger.
    const wide = clamp((w - 390) / 1050), below = tall - front.high, clear = below - panel.foot - 6, unit = w / lerp(5.5, 12.4, wide ** 0.8); ppu = Math.max(56, Math.min(unit * lerp(1, 1.28, clamp((clear / unit - 3) / 1.2) * clamp((w - 560) / 200)), clear / 2.75));
    // Look down a little. The camera's centre line meets the pile; the picture is then extended up to the window's top.
    const fpx = ppu * FAR, ty = 1.4, edge = (y, z) => { const u = (y - ty) * cos - z * sin, f = FAR - ((y - ty) * sin + z * cos); return (fpx * u) / f; };
    const B = front.high - edge(LIP, ZF + 0.04 + WALL), F = B * 2; camera.fov = (2 * Math.atan(B / fpx) * 180) / Math.PI; camera.near = 4; camera.far = 70; shift = F - h; camera.setViewOffset(w, F, 0, shift, w, h);
    aim.set(0, ty, 0); eye.set(0, ty + sin * FAR, cos * FAR); camera.position.copy(eye); camera.lookAt(aim); camera.updateMatrixWorld();
    // The side walls are the edges of the picture, pushed out a touch so toys crop at the screen's edge.
    const ray = (x, y) => new V3(x, y, 0.5).unproject(camera).sub(camera.position), n = ray(-1, -1).cross(ray(-1, 1)).normalize(); if (n.x < 0) n.negate(); const d = near(n.dot(camera.position) - 0.12), was = half; n.set(near(n.x), near(n.y), near(n.z));
    world.planes[3].n = [n.x, n.y, n.z]; world.planes[4].n = [-n.x, n.y, n.z]; world.planes[3].d = world.planes[4].d = d; half = -d / n.x; top = below / ppu; room = clear / ppu;
    // Over them is the panel. Nothing in the box gets past it, so nothing is ever behind the heading.
    const slope = (y) => { const v = ray(0, y); return v.y / v.z; }, lid = near(Math.hypot(1, slope(at(0)))); past.lid = near(slope(at(0))); past.foot = near(slope(at(panel.foot))); world.planes[5].n = [0, -1 / lid, past.lid / lid]; world.planes[5].d = (past.lid * eye.z - eye.y) / lid;
    screws.forEach((o, i) => { const z = ZF + 0.04 + 0.5, x = (Math.min(front.side * 0.5, 60) - w / 2) / (fpx / (FAR - z)); o.visible = front.side > 52; o.position.set(i ? -x : x, LIP - Math.max(front.high * 0.55 / ppu / cos, RIM + 0.15), z + 0.012); /* Clear of the rim where the box is drawn large. */ });
    // Fit the sun's shadow box around the toy box.
    const reach = Math.min(top, 9), sc = sun.shadow.camera, dir = sunDir, rx = new V3(0, 1, 0).cross(dir).normalize(), uy = new V3().crossVectors(dir, rx); let l = 9e9, r = -9e9, bt = 9e9, tp = -9e9;
    for (const x of [-half - 0.6, half + 0.6]) for (const y of [0, reach]) for (const z of [ZB, ZF + 0.7]) { const v = new V3(x, y, z), a = v.dot(rx), b = v.dot(uy); l = Math.min(l, a); r = Math.max(r, a); bt = Math.min(bt, b); tp = Math.max(tp, b); }
    sun.position.copy(dir).multiplyScalar(26); sun.target.position.set(0, 0, 0); sc.left = l - 0.3; sc.right = r + 0.3; sc.bottom = bt - 0.3; sc.top = tp + 0.3; sc.near = 1; sc.far = 60; sc.updateProjectionMatrix();
    // The car on its blocks takes as much of a small box as of a large one.
    count = clamp(Math.round(4 + half * 2 * room * (half < 3.5 ? 0.6 : lerp(0.54, 0.68, clamp((half - 4) / 3)))), 15, toys.length); toys.forEach((t, i) => { if (i >= count) t.b.on = false; });
    // A very different width gets a fresh pile.
    const fresh = Math.abs(half - was) / was > 0.12; if (fresh && started) for (const t of everyone) if (t !== pal || pal.b.fixed) t.b.on = false;
    if (!started || fresh) nest(); world.wake(); if (started) { if (reduced) settle(fresh); else pour(fresh); } else pose(1);
  }
  stage.onResize(() => { stale = true; });

  /* ---------- dropping, shaking, holding ---------- */
  let seed = 0; const rnd = (a = 0, b = 1) => { seed = (seed + 0x6D2B79F5) | 0; let t = Math.imul(seed ^ (seed >>> 15), 1 | seed); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return lerp(a, b, ((t ^ (t >>> 14)) >>> 0) / 4294967296); };
  const queue = [], qe = new THREE.Euler(), qq = new THREE.Quaternion(), focus = { p: new V3(), until: -1 }, clock = () => performance.now() / 1000;
  const watch = (x, y, z, sec) => { focus.p.set(x, y, z); focus.until = stage.time + sec; };
  /** How far a body reaches from its middle, along the world's axis i (0 across, 1 up) and to the side s of it. */
  const reaches = ({ R, lo, hi }, i, s) => { let d = 0; for (let k = 0; k < 3; k++) d += Math.max(R[i * 3 + k] * s * hi[k], R[i * 3 + k] * s * lo[k]); return d; };
  /** The speed that takes a part up as far as v would, but not over the panel. */
  const lift = (b, v) => Math.min(v, Math.sqrt(60 * Math.max(0.2, over(b.z) - b.rad * 0.8 - b.y)));
  /** What hides him: [steps after the start, how far from him, depth]. These stay put until somebody moves them. */
  const ROOF = { L1: [0, -GAP - 0.52, 0.96], L5: [16, GAP + 0.52, 0.96], car: [46, 0.04, 0.92] }, stays = () => toys.filter((t) => t.b.stay !== undefined), unstick = (t) => { t.b.stay = undefined; world.pin(t.b, false); };
  /** These two come down the right way up, whatever they land on: the duck to be looked at, and the app's tile because the Z on it reads as an N when it lies on its side. Until somebody moves them. */
  let tries = 0, high = 0; const FIRM = ['duck', 'ev'], firm = (b) => { const { face, up, bounce, spin, stand } = b; b.slack ??= { face, up, bounce, spin, stand }; Object.assign(b, { face: 5, up: 7, bounce: 0, spin: 3, stand: 2 }); }, slack = (b) => { Object.assign(b, b.slack); b.slack = b.goal = null; };
  /** Frees one part. Take a block away and the car on top of it is no longer held up either. */
  const free = (t) => { slack(t.b); const block = t.b.stay !== undefined && t.name !== 'car', car = toys.find((o) => o.name === 'car'); unstick(t); if (block && car.b.stay !== undefined) unstick(car); };
  /** Pip takes his place on the floor of the empty box. */
  function nest() {
    const b = pal.b; if (b.on && !b.fixed) { b.x = clamp(b.x, -half + 1, half - 1); return; }
    spot0 = -0.3 * half; b.x = spot0 * 1.035; b.y = R1; b.z = PZ; b.q = [0, 0, 0, 1]; b.on = true; world.pin(b, true); world.frame(b); keep(b); sill.x = spot0; sill.y = 0.43; sill.z = ZF - 0.53; sill.q = [0, 0, 0, 1]; sill.on = true; world.pin(sill, true); world.frame(sill); stand.quaternion.identity();
  }
  /** He is out from under it: from now on he is one of the parts. */
  const loose = () => { world.pin(pal.b, false); sill.on = false; stays().forEach(unstick); };
  /** Lines up every toy that isn't in the box yet to fall in from behind the page's panel. */
  function pour(all = true) {
    if (all) { seed = seedFor(stage.w, stage.vh); tries = high = 0; if (world.held?.b === cloud.b) drop(); cloud.b.on = false; show(cloud, false); drops.length = wets.count = 0; }
    const gap = Math.round(lerp(8, 5, clamp((stage.w - 390) / 800))), t0 = world.steps + (all && !reduced ? 66 : 0); let k = 0; queue.length = 0;
    order.forEach((i) => {
      const t = toys[i]; if (i >= count || t.b.on) return; const u = ((k * 0.618034 + 0.31) % 1) * 2 - 1, roof = all && pal.b.fixed ? ROOF[t.name] : null;
      // First a block on each side of Pip, then the car on top of the two: it is up on blocks, and he is the one underneath.
      if (roof) queue.push({ t, at: t0 + roof[0], x: spot0 + roof[1], z: roof[2], set: true, stay: spot0 + roof[1] });
      else if (all && t.name === 'duck') queue.push({ t, at: t0 + 84 + k * gap + 75, x: null, z: 0.7, set: true }); // The last to land: the right way up, facing the visitor, where there is room for it.
      else if (all && t.name === 'lighthouse') queue.push({ t, at: t0 + 78, x: 1.4, z: 0.5, set: true });
      else queue.push({ t, at: t0 + 84 + Math.round(k * (all ? gap : 14)), x: u * (half - t.b.rad * 0.8), z: [-0.7, 0.55, -0.1, 0.8][k % 4], set: all && FIRM.includes(t.name) }); k++;
    });
    queue.sort((a, b) => a.at - b.at); poured = queue.length ? queue.at(-1).at : world.steps; guests(); world.wake();
  }
  /** One small Pip for every chapter where he was found. */
  const lines = (name) => String(stage.get(name, '')).split('\n').filter(Boolean);
  function guests() {
    const n = Math.min(kids.length, lines('guests').length), out = new Set(queue.map((q) => q.t)); let k = 0; const from = Math.max(world.steps, poured) + 40;
    for (let i = 0; i < n; i++) { const t = kids[i]; if (t.b.on || out.has(t)) continue; queue.push({ t, at: from + k * 22, x: ((((i + 1) * 0.618034 + 0.12) % 1) * 2 - 1) * (half - 1.1), z: 0.95, set: true }); t.tries = 0; k++; }
    queue.sort((a, b) => a.at - b.at); if (k) world.wake(); return k;
  }
  /**
   * The pile that the visitor has been looking at in unpainted clay (unpainted.js): the parts lie as they lay when its picture was
   * taken, where others see them fall in. Once the paint is on, the box gets a knock, and they all jump.
   */
  let stacked = false;
  function stack(pile) {
    queue.length = 0; seed = seedFor(stage.w, stage.vh); const left = pile.find(([i]) => toys[i]?.name === 'L1'), on = left ? spot0 + ROOF.L1[1] - left[1] / 100 : 0; // all of it goes along with Pip, who stands elsewhere in a wider box
    for (const [i, x, y, z, a, b, c, d, fixed] of pile) { if (i < 0) { hang(new V3(x / 100 + on, y / 100, z / 100)); continue; } const t = toys[i], o = t.b; o.x = x / 100 + on; o.y = y / 100; o.z = z / 100; const n = Math.hypot(a, b, c, d); o.q = [a / n, b / n, c / n, d / n]; o.vx = o.vy = o.vz = o.wx = o.wy = o.wz = 0; o.on = true; o.ghost = false; o.goal = null; world.frame(o); keep(o); t.rel?.identity(); world.pin(o, !!fixed); const roof = ROOF[t.name]; o.stay = roof ? spot0 + roof[1] : undefined; o.far = false; if (FIRM.includes(t.name)) firm(o); }
    poured = Math.max(1, world.steps); stacked = true; world.asleep = true; pose(1);
  }
  stage.onEnter(() => { if (!stacked) return; stacked = false; guests(); if (reduced) return; jolt.v = 13; cloud.v.y += 2.4; cloud.sq.v = -3; for (const { b } of everyone) if (b.on && !b.fixed) { b.vy = rnd(3, 5.6); b.vx = rnd(-0.5, 0.5); b.wx = rnd(-1.2, 1.2); b.wz = rnd(-1.4, 1.4); } pip.squash(5); world.wake(); });
  const FALL = 8;
  /** Whether a part that comes down at x would lie on others so high that the panel cuts it. */
  const heaped = ({ b }, x) => everyone.some(({ b: o }) => o.on && o !== b && Math.abs(o.vy) < 2 && Math.abs(o.x - x) < 0.8 && (world.frame(o), o.y + reaches(o, 1, 1) + b.hi[1] - b.lo[1] > room));
  /** Sends a part on its way from right above the panel's foot, where nobody sees it. If it belongs farther out than the panel goes, it is thrown there. */
  function place(q) {
    const { t, z } = q, b = t.b, x = q.x === null || (q.stay === undefined && heaped(t, q.x)) ? landing(t, { z, level: 1.5, near: q.x ?? undefined }).x : q.x; if (q.set) qe.set(0, rnd(-0.1, 0.1), 0); else qe.set(rnd(-0.4, 0.4), rnd(-0.5, 0.5), rnd(-0.45, 0.45)); qq.setFromEuler(qe); b.q[0] = qq.x; b.q[1] = qq.y; b.q[2] = qq.z; b.q[3] = qq.w; b.x = b.y = 0; b.z = z; world.frame(b);
    b.y = under(z) + reaches(b, 1, -1) + 0.12; const px = ppu * FAR / (FAR - z), l = (panel.left - stage.w / 2) / px + reaches(b, 0, -1) + 0.1, r = (panel.right - stage.w / 2) / px - reaches(b, 0, 1) - 0.1; b.x = clamp(x, l, Math.max(l, r));
    const sec = (Math.sqrt(FALL * FALL + 60 * Math.max(0.1, b.y - 1)) - FALL) / 30; b.vx = (x - b.x) / sec + (q.set ? 0 : rnd(-1.2, 1.2)); b.vy = -FALL; b.vz = 0; b.wx = q.set ? 0 : rnd(-1.5, 1.5); b.wy = q.set ? 0 : rnd(-1.5, 1.5); b.wz = q.set ? 0 : rnd(-2.2, 2.2); b.on = true; b.ghost = false; b.goal = null; world.frame(b); keep(b); t.rel?.identity(); world.pin(b, false); b.stay = q.stay; b.far = q.stay !== undefined && b.x !== x; if (q.set && FIRM.includes(t.name)) firm(b);
  }
  const keep = (b) => { b.p0[0] = b.x; b.p0[1] = b.y; b.p0[2] = b.z; b.p0.set(b.q, 3); };
  const slide = { t: null, dir: 1, s: 0, y: 0, grip: 0 };
  /** The part in the hand can't go over what reaches up to the panel. If something stops it, or hides it, it goes past in front after a moment, and stays there. */
  function pass() {
    const h = world.held; if (!h || h.b === cloud.b) return; const { b, at } = h, x = h.x - (b.R[0] * at[0] + b.R[1] * at[1] + b.R[2] * at[2]), side = Math.sign(x), end = half * (1 - b.z / FAR) - reaches(b, 0, side), off = Math.abs(side * Math.min(Math.abs(x), Math.max(0, end)) - b.x);
    if (world.steps % 8 === 0) h.hid = shows(b, b.x, b.y, b.z, b.R) < 0.5; h.late = off > 0.7 || h.hid ? (h.late ?? 0) + STEP : 0; if (h.late > 0.2) b.ghost = h.front = true; else if (b.ghost && off < 0.3 && deep(b) < 0.02) b.ghost = false;
  }
  const tick = () => {
    while (queue.length && queue[0].at <= world.steps) place(queue.shift());
    if (slide.t) { const b = slide.t.b; slide.s += STEP; if (slide.s < 1.7 && b.y > slide.y - 0.4) { b.vx += slide.dir * 4.6 * STEP; if (slide.s > 0.5 && !slide.up && b.y > slide.y - 0.15) { slide.up = true; b.vy += 3.6; b.vx += slide.dir * 2.6; b.wz -= slide.dir * 2.5; } } if (slide.s > 2.2 || world.held?.b === b) { b.grip = slide.grip; const t = slide.t; slide.t = null; digs = 0; if (world.held) return; stuck.add(t); if (Math.hypot(b.x - slide.x, b.y - slide.y) < 0.45 && slide.tries < 3) slip(slide.tries + 1); } }
    for (const t of everyone) { const b = t.b, l = b.leap; if (!l) continue; if (!b.fixed) { b.leap = null; continue; } l.t += STEP; const y = l.v * l.t - 15 * l.t * l.t; if (y <= 0) { b.y = l.y; b.drive = 0; b.leap = null; if (t === pal) pip.squash(4); else jolt.v += 2; } else { b.y = l.y + y; b.drive = l.v - 30 * l.t; } }
    world.step();
    pass();
    for (const { b } of toys) if (b.slack && b.on) { const s = Math.sign(b.x), out = Math.abs(b.x) + reaches(b, 0, s) + 0.2 - half * (1 - b.z / FAR); if (out > 0) b.vx -= s * Math.min(1, out * 3); }
    for (const t of everyone) { const b = t.b, to = b.goal; if (to) { b.vy += (GRAV - to.g) * STEP; if (to.where && b.vy <= 0) aimed(b); else if ((to.left -= STEP) <= 0) { b.goal = null; b.vx *= 0.2; b.vz *= 0.2; } }
      if (b.ghost && !b.goal && b.vy < 0 && world.held?.b !== b && (b.stay === undefined || b.fixed) && (b !== pal.b || escaped(b))) b.ghost = false; /* On the way down everything is solid again, and what was thrown to a place once it is there. */
      if (b.stay === undefined || b.fixed || !b.on || b.vy > 0.5) continue; const block = t.name !== 'car', rest = 0.34; // The blocks land like bricks; the car may bounce first.
      if (b.far) b.vx = (b.stay - b.x) * 20; // In a very wide window Pip isn't under the panel: the three that hide him are thrown to him from there and have to stop over him.
      if (block ? b.y < rest + 0.03 : b.y < 2 && Math.hypot(b.vx, b.vy, b.vz) < 0.7 && b.R[4] > 0.97 && Math.abs(b.x - b.stay) < 0.2) { if (block) { b.x = b.stay; b.y = rest; b.z = ROOF.L1[2]; b.q = [0, 0, 0, 1]; jolt.v += 6; } else jolt.v += 4; world.pin(b, true); }
    }
  };
  /** Pip goes up together with what lay on him, so on the way down he can still be in it. He comes out of it towards the visitor before he is solid again, and if he can't, he hops to a place where nothing is. */
  let caught = 0; const flee = () => { caught = 0; toss(pal, 10, (near) => landing(pal, { level: 1, near })); };
  function escaped(b) { if (deep(b) < 0.05) { caught = 0; return true; } world.wake(); if ((caught += STEP) < 0.9) b.vz = Math.max(b.vz, 3); else flee(); return false; }
  let busy = false, runs = 0;
  /** For visitors who asked for stillness: the box runs to rest out of sight, a few milliseconds at a time so the page never stalls, and only then is the new pile drawn. A later call takes over from an earlier one. */
  async function still(n) {
    const me = ++runs; let end = performance.now() + 8; busy = true;
    const run = async (n) => { while (n-- > 0 && (queue.length || !world.asleep)) { if (world.asleep) world.wake(); tick(); if (performance.now() < end) continue; await new Promise((r) => setTimeout(r)); if (me !== runs) return false; end = performance.now() + 8; } return true; };
    if (!(await run(n))) return; for (digs = 0; digs < 4 && !clearView(); digs++) if (!(await run(700))) return;
    if (!(await run(700))) return; world.asleep = true; busy = false; for (const t of everyone) keep(t.b); pose(1); hang(nook(cloud.b.on ? cloud.b : null));
  }
  const settle = (all = true) => { pour(all); still(1700); };
  const calm = () => { idle.at = clock() + 8; idle.n = digs = 0; stuck.clear(); };
  function shake() {
    calm(); if (!started) { started = true; if (reduced) return settle(); return pour(); }
    if (world.held) drop(); loose(); digs = 0; for (const t of everyone) { const b = t.b; slack(b); if (t.name === 'ev') firm(b); if (!b.on) continue; b.vx += rnd(-5, 5) - b.x * 0.35; b.vy = lift(b, b.vy + rnd(9, 16)); b.vz += rnd(-2, 2); b.wx += rnd(-7, 7); b.wy += rnd(-6, 6); b.wz += rnd(-8, 8); }
    if (!reduced) { cloud.v.set((Math.random() - 0.5) * 7, 4, 0); cloud.sq.v = -7; rain(16, 1.1); } pal.b.vy = lift(pal.b, 17); pal.b.vx *= 0.4; pal.b.vz = 1.6; pal.b.ghost = true; world.wake(); jolt.v = 26; said++; cheering = false;
    if (reduced) still(1300);
  }
  /* ---------- good news ---------- */
  /** How many are waiting for something to be over. While there are any, time has to go on. */
  let waiting = 0; const wait = (sec) => { waiting++; return stage.wait(sec).then(() => { waiting--; }); };
  const envl = toys.find((t) => t.name === 'envelope'), after = (sec, fn) => wait(sec).then(fn);
  /** How high the pile is at x, ignoring one toy. */
  const crest = (x, not, r = 0.8) => { let y = 0; for (const t of everyone) if (t.b.on && t !== not && Math.abs(t.b.x - x) < r) y = Math.max(y, t.b.y + Math.min(t.b.rad, 0.6)); return y; };
  let cheering = false, said = 0;
  /** How much of a part the visitor would see if it stood at x, y, z: 0 to 1. */
  function shows(b, x, y, z, R = [1, 0, 0, 0, 1, 0, 0, 0, 1]) {
    let n = 0; const quiet = b.mute; b.mute = true;
    for (let i = -1; i < 2; i++) for (let j = -1; j < 2; j++) { const u = i * b.hi[0] * 0.75, v = lerp(b.lo[1], b.hi[1], 0.5 + j * 0.36); eyeRay.o.copy(camera.position); eyeRay.d.set(x + R[0] * u + R[1] * v, y + R[3] * u + R[4] * v, z + R[6] * u + R[7] * v).sub(eyeRay.o); const far = eyeRay.d.length(), h = world.cast(eyeRay.o, eyeRay.d.divideScalar(far), 0); if (!h || h.t > far - 0.1) n++; }
    b.mute = quiet; return n / 9;
  }
  const FRONT = 0.95, down = new V3(0, -1, 0);
  /** How deep a part is in the others, 0 if it touches none. */
  function deep(b) {
    let most = 0; world.frame(b);
    for (const { b: o } of everyone) {
      if (o === b || !o.on || Math.hypot(o.x - b.x, o.y - b.y, o.z - b.z) > o.rad + b.rad) continue; world.frame(o);
      for (const [p, q] of [[b, o], [o, b]]) for (let k = 0; k < p.n; k++) { const X = p.wp[k * 3] - q.x, Y = p.wp[k * 3 + 1] - q.y, Z = p.wp[k * 3 + 2] - q.z, R = q.R, r = p.pts[k * 4 + 3]; if (Math.hypot(X, Y, Z) > q.rad + r) continue; world.dist(q, R[0] * X + R[3] * Y + R[6] * Z, R[1] * X + R[4] * Y + R[7] * Z, R[2] * X + R[5] * Y + R[8] * Z); most = Math.max(most, r - sd); }
    }
    return most;
  }
  /** Where a part should come down to be seen: at the front, low, on something level, and with nothing tall standing before it. `not` is where not, `near` about where, and `over` what else needs room above it. */
  function landing(t, { z = FRONT, level = 0, not = 99, near, over = 0 } = {}) {
    const b = t.b, edge = Math.min(b.hi[0] + 0.55 + half * z / FAR, half * 0.42), quiet = b.mute, spots = []; for (const t of everyone) if (t.b.on) world.frame(t.b);
    for (let i = 0; i <= 18; i++) {
      const x = lerp(-half + edge, half - edge, i / 18); if (Math.abs(x - pal.b.x) < (pal.b.fixed ? 2.1 : 1.1) && !(level && half < 3.5)) continue; let y = 0, low = 1e9; b.mute = true;
      for (const u of [-0.85, -0.42, 0, 0.42, 0.85]) { eyeRay.o.set(x + u * b.hi[0], 12, z); const h = world.cast(eyeRay.o, down, 0.08), up = h ? 12 - h.t : 0; y = Math.max(y, up); low = Math.min(low, up); } b.mute = quiet;
      y -= b.lo[1]; const cost = y + Math.abs(x) * 0.14 + (1 - shows(b, x, y, z)) * 5 + Math.max(0, y + b.hi[1] - room) * 3 + (y - low) * level + Math.max(0, 1 - Math.abs(x - not)) * 2 + Math.max(0, y + b.hi[1] + over - room) * 0.7 + Math.abs(x - (near ?? x)) * 0.25; spots.push({ x, y, cost });
    }
    if (!spots.length) return { x: clamp(b.x, -half + edge, half - edge), y: 1 };
    // The rays that looked for the ground can miss something: the best few are tried on.
    const was = [b.x, b.y, b.z, b.q], best = spots.sort((p, q) => p.cost - q.cost).slice(0, 4); b.z = z; b.q = [0, 0, 0, 1];
    for (const s of best) { b.x = s.x; for (let i = 0; i < 12; i++) { b.y = s.y; if (deep(b) < 0.02) break; s.y += 0.07; s.cost += 0.15; } }
    [b.x, b.y, b.z, b.q] = was; world.frame(b); return best.reduce((p, q) => (q.cost < p.cost ? q : p));
  }
  /**
   * Throws a part over everything to the place `where` finds for it, as high as v would take it, or as high as the panel lets it: then it is lighter on its way,
   * so that it still comes down last. At the top it looks for its place once more: by then the others lie where they will.
   */
  function toss({ b }, v, where) { const { x, y } = where(), up = v / 30, rise = Math.min(v * up / 2, Math.max(0.2, under(FRONT) - b.hi[1] * 0.75 - b.y)); b.vy = (2 * rise) / up; b.vx = (x - b.x) / (up + 0.4); b.vz = (Math.min(1.25, ZF - 0.05 - b.hi[2]) - b.z) / up; b.wx = b.wy = b.wz = 0; b.ghost = true; b.goal = { x, where, g: b.vy / up }; world.wake(); watch(x, y, 0.4, up + 2.4); }
  function aimed(b) { const { x, y } = b.goal.where(b.goal.x), h = Math.max(0.05, b.y - y), T = clamp(Math.sqrt(h / 15), 0.3, 0.45); b.goal = { left: T, g: (2 * h) / (T * T) }; b.vy = 0; b.vx = (x - b.x) / T; b.vz = (FRONT - b.z) / T; }
  const post = (v, not) => { unstick(envl); firm(envl.b); toss(envl, v, (near) => landing(envl, { level: 1.2, not, near, over: 0.7 })); };
  /** It lies where the visitor can read it: whole, square to them, and in nothing else. */
  const reads = (b) => { world.frame(b); const { R } = b; return R[8] > 0.8 && R[4] > 0.7 && !capped(b) && shows(b, b.x, b.y, b.z, R) > 0.75 && Math.abs(b.x) + reaches(b, 0, Math.sign(b.x)) < half * (1 - b.z / FAR) - 0.12 && deep(b) < 0.05; };
  /** The panel hides the top of it. */
  const capped = (b) => b.y + reaches(b, 1, 1) > under(b.z) + 0.1;
  /** Copy: the box holds its breath, everything jumps once, and the envelope comes down last, on top, where it can be read. Copied again meanwhile, it does so again. */
  async function cheer() {
    if (!started || reduced || queue.length) return; cheering = true; const me = ++said, b = envl.b; calm(); if (world.held) drop(); say(); jolt.v = -15; pip.squash(3); for (const t of kids) t.sq.v = -5;
    await wait(0.17); if (me !== said) return;
    jolt.v = 20; for (const t of everyone) { const b = t.b; if (!b.on || b.leap) continue; b.goal = null; if (b.fixed) { b.leap = { v: t === pal ? 5.4 : 6.2, y: b.y, t: 0 }; continue; } /* The car, its blocks and Pip go up together and come down where they were. */ b.vy = lift(b, Math.max(0, b.vy) + rnd(5.6, 6.8)); b.vx += rnd(-0.5, 0.5); b.wx += rnd(-0.8, 0.8); b.wz += rnd(-1.2, 1.2); }
    cloud.v.y += 1.5; cloud.sq.v = -3; post(13.2);
    for (let n = 0; ; n++) { // If it slipped or fell over, it hops out to a better place.
      for (let sec = 0, lies = 0; sec < 2 && lies < 0.4; sec += 0.05) { await wait(0.05); if (me !== said) return; lies = !b.ghost && Math.hypot(b.vx, b.vy, b.vz) < 0.8 ? lies + 0.05 : 0; }
      if (n > 2 || world.held?.b === b || reads(b)) break; post(10.5, b.x); jolt.v = 5;
    }
    cheering = false; if (world.held) return; jolt.v = 7; say(envl, words.yours, 2.6);
  }
  /* ---------- found ---------- */
  /** He comes up through the pile and everything over him goes flying. */
  function burst() {
    const p = pal.b; loose(); calm(); digs = 0; p.vy = lift(p, 14.5); p.vx = rnd(-0.6, 0.6); p.vz = 1; p.ghost = true; jolt.v = 16;
    for (const t of everyone) { const b = t.b, dx = b.x - p.x; if (t === pal || !b.on || Math.abs(dx) > 1.7) continue; b.goal = null; const k = 1 - Math.abs(dx) / 2.4; b.vy = lift(b, b.vy + 9 * k * (b.y > p.y ? 1 : 0.55)); b.vx += Math.sign(dx || 1) * 3.4 * k; b.wz -= Math.sign(dx || 1) * 5 * k; b.wx += rnd(-3, 3); } world.wake();
  }
  /** Ten of ten. They wait until the last one has landed, look at each other, and go. */
  async function party() {
    if (+stage.get('partied', 0) || reduced) return; stage.keep('partied', 1); const all = [pal, ...kids]; while (queue.length) await wait(0.2); await wait(1.5);
    for (const v of [9.5, 8, 9.5, 5]) { for (const t of kids) t.sq.v = -7; pip.squash(5); await wait(0.15); if (world.held) drop(); for (const t of all) if (t.b.on && !t.b.fixed) { t.b.vy = lift(t.b, v); t.b.vx *= 0.3; } jolt.v = v; world.wake(); await wait(v / 15 + 0.12); }
  }
  function arrive() { if (!started) return; guests(); if (reduced) still(900); digs = 0; if (lines('guests').length >= 10) party(); }
  const hop0 = pip.hop, look0 = pip.look; let digs = 0;
  pip.hop = (v) => { const b = pal.b; if (reduced || !started) return hop0(v ?? 3); if (b.fixed) return burst(); pip.squash(-5); b.vy = lift(b, b.vy + 8.5); b.vx += rnd(-1, 1); calm(); world.wake(); };
  // He looks at the pointer, unless something more interesting is happening.
  pip.look = (x, y) => { if (stage.time < focus.until) { const a = stage.project(focus.p), q = stage.project(holder); x = (a.x - q.x) / 260; y = (q.y - a.y) / 260; } if (pal.b.fixed && poured && !queue.length) x = clamp(x, -1, 1) * 0.34; look0(x, y); }; // There is no room to turn round in there.
  const eyeRay = { o: new V3(), d: new V3() };
  /** What stands between the visitor and both of a ball's eyes, or null when at least one can be seen. */
  function hides(b, k) { let hit = null; world.frame(b); for (const s of [-1, 1]) { eyeRay.o.copy(camera.position); eyeRay.d.set(b.x + s * 0.36 * k, b.y + 0.21 * k, b.z + 0.94 * k).sub(eyeRay.o).normalize(); const h = world.cast(eyeRay.o, eyeRay.d, 0); if (!h || h.b === b) return null; hit = h.b; } return hit; }
  /** Whether one of the two that came down the right way up can be looked at so. */
  function stands(t) {
    const b = t.b, { R } = b; world.frame(b); const q = stage.project(pos.set(b.x, b.y, b.z)), px = ppu * FAR / (FAR - b.z), seen = shows(b, b.x, b.y, b.z, R); if (t.name === 'ev') return seen < 0.2 || R[4] > 0.75 || Math.abs(R[8]) < 0.3;
    return seen > 0.65 && R[4] > 0.7 && q.x - reaches(b, 0, -1) * px > 4 && q.x + reaches(b, 0, 1) * px < stage.w - 4 && q.y - reaches(b, 1, 1) * px > panel.foot;
  }
  /** What came to rest so high that the panel cuts it gets a better place, two parts of a pile at most. */
  function lower() { const t = high < 2 && toys.find((t) => t.b.on && !t.b.fixed && t.b.stay === undefined && (world.frame(t.b), capped(t.b)) && shows(t.b, t.b.x, t.b.y, t.b.z, t.b.R) > 0.2); if (t) { high++; const { x } = t.b; toss(t, 12, (near) => landing(t, { level: 1, not: x, near })); } }
  /** Can the visitor see Pip? If not, whatever is in the way gets a shove. */
  function clearView() {
    // The small ones just hop until they come out somewhere.
    for (const t of kids) if (t.b.on && t.tries < 4 && hides(t.b, R2)) { t.tries++; const b = t.b; b.vy = lift(b, rnd(8, 10)); b.vz = 2; b.vx = rnd(-1.6, 1.6) - b.x * 0.25; b.ghost = true; t.sq.v = 5; world.wake(); }
    const p = pal.b, hit = hides(p, R1); if (!p.fixed && (deep(p) > 0.12 || (hit && digs > 2))) { flee(); return false; } // He is wedged in something, or shoving didn't help.
    if (!hit) { const t = toys.find((t) => FIRM.includes(t.name) && t.b.slack && t.b.on && tries < 4 && !stands(t)); if (t) { tries++; const { x } = t.b; toss(t, 12, (near) => landing(t, { level: 1.5, not: x, near })); } else lower(); return world.asleep; }
    const s = Math.sign(hit.x - p.x) || 1; hit.vx += s * 4.6; hit.vy += 5.5; hit.wz -= s * 3; if (!p.fixed) { p.vy += 6; p.vx -= s * 1.2; pip.squash(-3); } world.wake(); return false;
  }

  /* ---------- the cloud ---------- */
  const whose = (b) => (b === cloud.b ? cloud : everyone.find((t) => t.b === b));
  /** What a ray meets first, the cloud too. The pile doesn't reckon with that: it is somewhere else every time. */
  const meets = (o, d, fat) => { cloud.b.mute = !cloud.b.on; const h = world.cast(o, d, fat); cloud.b.mute = true; return h; };
  /** What it had better not hang before: a face, something to read, a picture. */
  const DEAR = { pip: 5, kid: 3, duck: 2.6, ev: 1.7, envelope: 1.7, car: 1.4, phone: 1, lighthouse: 1 }, CELL = 0.25, print = [];
  { const [w, h] = [0, 1].map((i) => Math.ceil(Math.max(-cloud.b.lo[i], cloud.b.hi[i]) / CELL)); for (let i = -w; i <= w; i++) for (let j = -h; j <= h; j++) if (cloud.b.shapes.some(({ at, r }) => Math.hypot(at[0] - i * CELL, at[1] - j * CELL) < r + 0.06)) print.push([i, j]); }
  /** How deep it would be in the parts at x, y, z. `f` hears of each touch: the part, how deep, and the way out. */
  function sunk(x, y, z, f) {
    let most = 0; for (const { b: q } of everyone) {
      if (!q.on || Math.hypot(q.x - x, q.y - y, q.z - z) > q.rad + cloud.b.rad) continue; const R = q.R;
      for (const { at, r } of cloud.b.shapes) { const X = x + at[0] - q.x, Y = y + at[1] - q.y, Z = z + at[2] - q.z; if (Math.hypot(X, Y, Z) > q.rad + r) continue; world.dist(q, R[0] * X + R[3] * Y + R[6] * Z, R[1] * X + R[4] * Y + R[7] * Z, R[2] * X + R[5] * Y + R[8] * Z); const d = r * 0.94 - sd; if (d <= 0) continue; most = Math.max(most, d); f?.(q, d, R[0] * gx + R[1] * gy + R[2] * gz, R[3] * gx + R[4] * gy + R[5] * gz, R[6] * gx + R[7] * gy + R[8] * gz); }
    }
    return most;
  }
  /** How far to the sides it can go at depth z, and how high. */
  const wide = (z) => half * (1 - z / FAR) - 0.2 - cloud.b.hi[0], roof = (z) => under(z) - cloud.b.hi[1] - 0.16;
  /** Its place: high between the panel and the pile, where it hides the least and is hidden the least. `from` is where it is now: it doesn't go far for little, `lazy` says how little. */
  function nook(from, lazy = 0.05) {
    const spots = [], d = new V3();
    for (const z of [0.75, -0.6]) {
      const n = Math.ceil((half + 0.5) / CELL), y0 = roof(z), rows = Math.max(4, Math.ceil((y0 - 0.9) / CELL)), up = Math.ceil(cloud.b.hi[1] / CELL) + 1, map = new Map();
      // One ray for every place in the air: what is there for the visitor, sky, something behind it or something before it.
      const at = (i, j) => { const k = i * 100 + j; let c = map.get(k); if (c === undefined) { d.set(i * CELL, y0 - j * CELL, z).sub(eye); const far = d.length(), h = world.cast(eye, d.divideScalar(far), 0); map.set(k, c = !h ? 0 : h.t < far - 0.1 ? 1.2 : DEAR[whose(h.b)?.name] ?? 0.6); } return c; };
      for (let i = -n; i <= n; i++) { const x = i * CELL; if (Math.abs(x) > wide(z)) continue; for (let j = 0; j < rows; j++) { let c = 0; for (const [a, b] of print) c += at(i + a, j - b); spots.push({ x, y: y0 - j * CELL, z, cost: c / print.length + j * 0.045 + Math.abs(x - half * 0.3) * 0.012 + (z < 0 ? 0.06 : 0) + (from ? Math.min(0.4, Math.hypot(x - from.x, y0 - j * CELL - from.y) * lazy) : 0) }); } }
    }
    const best = spots.sort((p, q) => p.cost - q.cost).slice(0, 12); for (const s of best) s.cost += sunk(s.x, s.y, s.z) * 2.5;
    return best.length ? best.reduce((p, q) => (q.cost < p.cost ? q : p)) : { x: 0, y: roof(0), z: 0, cost: 9 };
  }
  /** Puts it there at rest. */
  function hang(at) { const { b, home, v } = cloud; home.copy(at); [b.x, b.y, b.z] = home; v.set(0, 0, 0); cloud.t = cloud.sway = cloud.lean = cloud.due = cloud.late = 0; b.on = cloud.slept = true; world.frame(b); drawCloud(1); sun.shadow.needsUpdate = true; }
  function drawCloud(s) { const { b, g, soft, t, sway } = cloud, w = 1 / Math.sqrt(s); if (g.visible !== b.on) show(cloud, b.on); g.position.set(b.x, b.y, b.z); if (b === raised.b && raised.k > 1e-4) g.position.lerp(camera.position, raised.k); g.rotation.set(0, sway * 0.16 * Math.sin(t * 0.37), cloud.lean); soft.scale.set(w, s, w); }
  /** Nobody has stirred since then: after a while the air stands still, and the page has nothing to draw. */
  let stirred = 0, aired = 0; const LULL = 75;
  /** The air moves the cloud, and so does whatever comes through. Runs once a frame, on its own clock, as the scene's stands still while the pile sleeps. 0: it is still, 1: it drifts, 2: more than that. */
  function waft(now) {
    const c = cloud, { b, v, home } = c, dt = clamp(now - aired, 0, 0.05); aired = now; const p = stage.pointer; if (p.x !== was.x || p.y !== was.y || stage.top !== was.top || hand.hit) stirred = now; was.top = stage.top;
    if (!b.on) { // It comes last, when the others lie: down from behind the panel.
      if (!started || busy || reduced || !poured || queue.length || !(world.asleep || world.steps > poured + 200)) return 0;
      const to = nook(); hang(to); b.y = under(to.z) - b.lo[1] + 0.2; b.x += to.x > 0 ? -0.5 : 0.5; v.set(0, -1.6, 0); c.due = 1; stirred = now;
    }
    if (busy) return 0; // The parts are on their way out of sight, and would push it for no reason that anybody sees.
    const held = world.held?.b === b ? world.held : null; if (world.asleep !== c.slept) { c.slept = world.asleep; if (c.slept && !held) home.copy(nook(home)); }
    c.sway = damp(c.sway, reduced || now - stirred > LULL ? 0 : 1, 0.9, dt); c.t += dt; const { t, sway } = c; let x = home.x + sway * (0.17 * Math.sin(t * 0.45) + 0.05 * Math.sin(t * 1.13)), y = home.y + sway * 0.08 * Math.sin(t * 1.02), z = home.z + sway * 0.1 * Math.sin(t * 0.33), k = 7, drag = 3.1;
    if (held) { const { at } = held; x = held.x - at[0]; y = held.y - at[1]; z = held.z - at[2]; k = 150; drag = 19; if (Math.hypot(v.x, v.y) > 7) rain(2, 0.1); }
    else if (cheering) { const e = envl.b, side = Math.sign(b.x - e.x) || 1, need = b.hi[0] + 1; if (Math.abs(x - e.x) < need && Math.abs(y - e.y) < 1.2) x = Math.abs(e.x + side * need) < wide(z) ? e.x + side * need : e.x - side * need; } // The envelope is to be read.
    if (reduced && !held) { drag = 5.4; }
    // The parts can hold it back, or lie on it. Then it goes through them: in the hand before them all, see pass(), and else to where there is air now, till it is there.
    if (held && !held.front) { held.late = shows(b, b.x, b.y, b.z, b.R) < 0.5 ? (held.late ?? 0) + dt : 0; if (held.late > 0.2) held.front = true; }
    const far = Math.hypot(x - b.x, y - b.y, z - b.z); c.late = held ? (held.front ? 1 : 0) : far < 0.35 && (c.late < 0.6 || world.asleep || sunk(b.x, b.y, b.z) < 0.1) ? 0 : v.length() < 0.8 * far || c.late > 0.6 ? c.late + dt : c.late;
    if (!held && c.late > 0.6 && now > c.ask) { c.ask = now + 0.8; home.copy(nook(home)); }
    const n = Math.max(1, Math.ceil(dt * 120)), h = dt / n;
    for (let i = 0; i < n; i++) {
      v.x += (k * (x - b.x) - drag * v.x) * h; v.y += (k * (y - b.y) - drag * v.y) * h; v.z += (k * (z - b.z) - drag * v.z) * h; v.clampLength(0, 14); b.x += v.x * h; b.y += v.y * h; b.z += v.z * h;
      let px = 0, py = 0, pz = 0; const give = held ? 0.12 : 0.3; if (c.late < 0.6) sunk(b.x, b.y, b.z, (q, d, a, e, f) => { px += a * d * give; py += e * d * give; pz += f * d * give; const into = (v.x - q.vx) * a + (v.y - q.vy) * e + (v.z - q.vz) * f; if (into < 0) { const back = Math.min(4, -into) * (held ? 0.1 : 0.45); v.x += a * back; v.y += e * back; v.z += f * back; if (!reduced && into < -3 && c.sq.x > 0.8) c.sq.v = Math.min(c.sq.v, -4); } });
      const m = Math.hypot(px, py, pz), s = m > 0.05 ? 0.05 / m : 1; b.x += px * s; b.y += py * s; b.z += pz * s;
      const w = Math.max(0, wide(b.z)); if (Math.abs(b.x) > w) { b.x = Math.sign(b.x) * w; v.x *= -0.4; } if (!c.due && b.y > roof(b.z) + 0.1) { b.y = roof(b.z) + 0.1; v.y = Math.min(0, v.y); } if (b.y < 0.1 - b.lo[1]) { b.y = 0.1 - b.lo[1]; v.y = Math.abs(v.y) * 0.4; }
    }
    if (c.due && b.y < roof(b.z) + 0.09) c.due = 0; world.frame(b);
    c.lean = damp(c.lean, clamp(v.x * -0.07, -0.3, 0.3) + sway * 0.03 * Math.sin(t * 0.71), 7, dt); drawCloud(clamp(c.sq.step(dt), 0.6, 1.4)); const wet = pourDown(dt);
    // Its shadow is drawn anew only when it is somewhere else: that takes all the parts.
    if (c.shade.distanceToSquared(c.g.position) > 0.0016) { c.shade.copy(c.g.position); sun.shadow.needsUpdate = true; }
    const pace = v.length(); return held || wet || c.due || pace > 0.6 || Math.abs(c.sq.v) > 0.25 ? 2 : sway > 0.01 || pace > 0.02 ? 1 : 0;
  }
  /* It rains when somebody taps it, or shakes it. */
  const DROPS = 40, drops = [], upright = new THREE.Quaternion(), wets = new THREE.InstancedMesh(turn([0, -0.05, 0.03, -0.042, 0.047, -0.018, 0.046, 0.008, 0.03, 0.044, 0.012, 0.082, 0, 0.11], C.sky, { seg: 12 }).geometry, mat.matte(C.sky, { roughness: 0.55 }), DROPS); wets.count = 0; wets.frustumCulled = false; wets.boundingSphere = new THREE.Sphere(new V3(), 99); scene.add(wets);
  function rain(n, sec) { if (reduced || !cloud.b.on) return; for (let i = 0; i < n && drops.length < DROPS; i++) drops.push({ wait: ((i + Math.random()) / n) * sec, y: null }); }
  function pourDown(dt) {
    const { b } = cloud; let n = 0;
    for (let i = drops.length; i--;) {
      const d = drops[i]; if ((d.wait -= dt) > 0) continue;
      if (d.y === null) { d.x = b.x + lerp(b.lo[0], b.hi[0], 0.16 + Math.random() * 0.68); d.y = b.y + b.lo[1] * 0.55; d.z = b.z + (Math.random() - 0.4) * 0.5; d.v = 0.6 + Math.random(); d.on = 0; const h = world.cast({ x: d.x, y: d.y, z: d.z }, down, 0); d.end = h ? d.y - h.t : 0; d.b = h?.b; }
      if (!d.on) { d.v += 16 * dt; d.y -= d.v * dt; if (d.y <= d.end) { d.y = d.end; d.on = 1e-6; if (d.b === pal.b && !pal.b.fixed) pip.squash(1.5); else { const kid = kids.find((t) => t.b === d.b); if (kid) kid.sq.v = -3; } } } else if ((d.on += dt) > 0.2) { drops.splice(i, 1); continue; }
      const f = d.on / 0.2, w = d.on ? (1 + 1.6 * f) * (1 - f * f) : 1, tall = d.on ? 0.35 * (1 - f) : 1 + d.v * 0.06; wets.setMatrixAt(n++, mtx.compose(pos.set(d.x, d.y + 0.02, d.z), upright, scl.set(w, tall, w)));
    }
    if (n || wets.count) { wets.count = n; wets.instanceMatrix.needsUpdate = true; } return drops.length > 0;
  }

  /* ---------- what a part says about itself ---------- */
  let words = {}; const learn = () => { words = Object.fromEntries(lines('tags').map((l) => [l.slice(0, l.indexOf('=')), l.slice(l.indexOf('=') + 1)])); }; learn();
  const about = (t) => (t.name === 'kid' ? lines('guests')[t.n] : words[t.says]) ?? '';
  const tag = stage.tag(''), tie = stage.label(tag, new V3(), { ay: 0 }); let tagOff = 0, tagW = 0, tagH = 0, tagX = 0, tagY = 0, seat = 0, look = 0, fresh = true; tie.on = false;
  tag.style.cssText = 'padding:8px 16px 9px;border-radius:14px;font-size:16px;line-height:1.35;width:max-content;max-width:calc(100% - 20px);box-sizing:border-box;white-space:normal;text-align:center;opacity:1;transition:none;box-shadow:0 0 0 2px rgb(255 255 255/.16)';
  function say(t, text, sec) { tie.on = !!text; if (!text) return; tag.textContent = text; tagW = tag.offsetWidth / 2 + 10; tagH = tag.offsetHeight; fresh = tie.b !== t.b || fresh; look = 0; tie.target = t.g; tie.b = t.b; tagOff = sec; }
  /** How many of the rays through a tag at x (its middle) and y (its top) meet a part. */
  function covers(x, y) {
    let n = 0; for (let i = 0; i < 7; i++) for (let j = 0; j < 2; j++) { ray.setFromCamera({ x: ((x + (tagW - 10) * (i - 3) / 3.2) / stage.w) * 2 - 1, y: 1 - ((y + tagH * (0.2 + j * 0.6)) / stage.h) * 2 }, camera); const h = meets(ray.ray.origin, ray.ray.direction, 0); if (h) n += h.b === tie.b ? 2 : 1; } return n;
  }
  /**
   * The tag stands over its part, or beside it, level with its middle or its top, or under it: between the panel and the rim of the box, and where it covers the
   * least, so that it isn't taken for another part's. It looks round again now and then, but doesn't move for little.
   */
  function seatTag(dt) {
    const b = tie.b, q = stage.project(tie.target), w = stage.w, seen = stage.top + stage.tall - stage.h, near = Math.max(panel.foot + 8, 72 - seen), foot = Math.min(stage.vh - seen, stage.h - front.high), px = ppu * FAR / (FAR - b.z), far = (x, y) => { const e = foot - (x - tagW < front.end ? front.up : 0) - 8 - tagH; return Math.max(near, Math.min(e, y)); };
    const x = clamp(q.x, tagW, w - tagW), side = q.x < w / 2 ? 1 : -1, high = q.y - reaches(b, 1, 1) * px, up = high - 10 - tagH, low = q.y + reaches(b, 1, -1) * px + 10, beside = (s, y) => { const x = q.x + s * (reaches(b, 0, s) * px + tagW); return [x, far(x, y), x >= tagW && x <= w - tagW]; };
    const seats = [[x, far(x, up), up >= near], beside(side, q.y - tagH / 2), beside(-side, q.y - tagH / 2), beside(side, high), beside(-side, high), [x, far(x, low), low <= far(x, low)]];
    if (fresh || !seats[seat][2] || (look -= dt) < 0) { look = 0.5; let least = 99; seats.forEach(([x, y, fits], i) => { const n = fits ? covers(x, y) - (i === seat && !fresh ? 3 : 0) : 98; if (n < least) { least = n; seat = i; } }); }
    const at = seats[seat]; if (fresh) { tagX = at[0]; tagY = at[1]; fresh = false; } else { tagX = damp(tagX, at[0], 22, dt); tagY = damp(tagY, at[1], 22, dt); } tie.dx = tagX - q.x; tie.dy = tagY - q.y;
  }
  const name = (t, sec) => say(t, about(t), t === picked ? 1e9 : sec);
  const hop = (t) => { if (t === pal) return; calm(); name(t, t === cloud ? 2.2 : 1.6); if (t === cloud) { if (!reduced) { cloud.sq.v = -8; cloud.v.y += 0.9; rain(18, 1.2); } return; } const b = t.b; free(t); b.vy = lift(b, b.vy + (t.name === 'kid' ? 7.5 : 9.5)); b.vx += rnd(-1.6, 1.6); b.wx += rnd(-4, 4); b.wy += rnd(-5, 5); b.wz += rnd(-6, 6); t.tap?.(); if (t.sq) t.sq.v = 5; world.wake(); if (reduced) still(700); };

  /* ---------- the keyboard goes from part to part, as they lie from left to right ---------- */
  let picked = null, last = null, asked = false;
  const id = (t) => (t.name === 'kid' ? `kid${t.n}` : t.says);
  function pick(t) { picked = last = t; if (!t) return; calm(); name(t); stage.emit('say', id(t)); }
  function keyed(key) { // Only what can be seen: a ring round something under the pile says nothing.
    asked = false; if (key === 'leave') { picked = null; tie.on = false; return stage.tell('part', ''); }
    const row = [...everyone, cloud].filter((t) => t.b.on && t !== pal && (t === (picked ?? last) || shows(t.b, t.b.x, t.b.y, t.b.z, t.b.R) > 0.2)).sort((a, b) => a.b.x - b.b.x || a.b.id - b.b.id); if (!row.length || !poured || queue.length) { asked = true; return; } const i = row.indexOf(picked ?? last);
    if (key === 'hop' && i >= 0) { picked = row[i]; hop(picked); return stage.emit('say', id(picked)); }
    pick(row[{ first: 0, last: row.length - 1, left: Math.max(0, i - 1), right: Math.min(row.length - 1, i + 1) }[key] ?? Math.max(0, i)]);
  }
  /** Tells the page where the part is that the keyboard is on. */
  function ring() {
    if (picked && !picked.b.on) keyed('leave'); if (!picked) return; const b = picked.b, q = stage.project(picked.g), px = ppu * FAR / (FAR - b.z);
    const l = even(q.x - reaches(b, 0, -1) * px), r = even(q.x + reaches(b, 0, 1) * px), t = even(q.y - reaches(b, 1, 1) * px), d = even(q.y + reaches(b, 1, -1) * px); stage.tell('part', `${id(picked)};${l},${t},${r - l},${d - t}`);
  }

  /* ---------- left alone for a while, one part slides off by itself ---------- */
  const idle = { at: 0, n: 0 };
  const stuck = new Set();
  /** The loosest part: nothing on top of it, and the longest way down on one side, if that is more than `most`. */
  function loosest(most) {
    let best = null; for (const t of toys) { const b = t.b; if (!b.on || b.fixed || stuck.has(t) || t.name === 'lighthouse' || b.y < 0.6 || b.y > room + 0.3 || b.z < -0.5) continue; eyeRay.o.copy(camera.position); eyeRay.d.set(b.x, b.y + 0.15, b.z).sub(eyeRay.o).normalize(); if (world.cast(eyeRay.o, eyeRay.d, 0)?.b !== b) continue; if (everyone.some((o) => o !== t && o.b.on && o.b.y > b.y + 0.25 && Math.abs(o.b.x - b.x) < 0.7 && Math.abs(o.b.z - b.z) < 1)) continue; for (const d of [-1, 1]) { const x = b.x + d * 1.35; if (Math.abs(x) > half - 0.4) continue; const fall = b.y - crest(x, t, 0.55) + 0.5; if (fall > most) { most = fall; best = [t, d]; } } } return best;
  }
  function slip(tries = 0) {
    let it = loosest(0.2); if (!it) { stuck.clear(); it = loosest(0.08); } if (!it) return; const [best, dir] = it;
    const b = best.b;
    // First it only shifts a little. Then nothing. Then it goes.
    b.vx += dir * 1.1; b.wz -= dir * 1.6; b.vy += 1; world.wake(); watch(b.x, b.y, b.z, 1.2);
    after(tries ? 0.3 : 1.15, () => { if (slide.t || world.held || hand.hit || queue.length || cheering) return; Object.assign(slide, { t: best, dir, s: 0, x: b.x, y: b.y, grip: b.grip, up: false, tries }); b.grip = 0.004; world.wake(); watch(b.x + dir * 1.4, 0.4, 1, 2.6); });
  }

  /* ---------- the visitor's hand ---------- */
  const hand = { z: 0, x: 0, y: 0, down: 0, touch: false, moved: false, hit: null }, HOLD = 0.38, ray = stage.ray, brushed = { x: 0, y: 0, t: 0 };
  /** The part under the pointer, or Pip once he is one of them. `him` finds him before that. */
  const find = (fat = 0, him = false) => { ray.setFromCamera(stage.pointer, camera); const h = meets(ray.ray.origin, ray.ray.direction, fat); return h && (him || h.b !== pal.b || !pal.b.fixed) ? { t: whose(h.b), p: ray.ray.at(h.t, new V3()) } : null; };
  /** The window lost the focus, or a menu opened under the mouse: the hand is empty. Only listened for while it holds something. */
  const away = (e) => { if (e.type === 'blur' || !hand.touch) letGo(); }, heed = (f) => { f('blur', away); f('contextmenu', away, true); };
  function hold(hit) { const b = hit.t.b, R = (world.frame(b), b.R), X = hit.p.x - b.x, Y = hit.p.y - b.y, Z = hit.p.z - b.z; calm(); if (hit.t === pal) b.goal = null; else if (hit.t !== cloud) free(hit.t); hand.z = hit.p.z; world.held = { b, at: [R[0] * X + R[3] * Y + R[6] * Z, R[1] * X + R[4] * Y + R[7] * Z, R[2] * X + R[5] * Y + R[8] * Z], x: hit.p.x, y: hit.p.y, z: hit.p.z, p: [0, 0, 0] }; world.wake(); heed(addEventListener); stage.tell('held', 1); stage.tell('cursor', 'grabbing'); name(hit.t, 1e9); reach(); }
  /** Moves the hand to where the pointer's line crosses its depth, but no higher than the part can go and still be seen whole under the panel. In a narrow window its tag needs room over it, too. */
  function reach() {
    const h = world.held; if (!h) return; ray.setFromCamera(stage.pointer, camera); const o = ray.ray.origin, d = ray.ray.direction, k = (hand.z - o.z) / d.z, { b, at } = h, grip = b.R[3] * at[0] + b.R[4] * at[1] + b.R[5] * at[2];
    const most = under(b.z) - (stage.w < 700 && tie.on ? (tagH + 24) / ppu : 0.08) - reaches(b, 1, 1) + grip; h.x = clamp(o.x + d.x * k, -half - 0.1, half + 0.1); h.y = Math.max(0.1, Math.min(o.y + d.y * k, most)); h.z = hand.z; world.wake();
  }
  function drop() { const was = world.held; world.held = null; if (was?.b === cloud.b) cloud.home.copy(nook(cloud.b, 0.3)); high = 2; heed(removeEventListener); if (!picked) tagOff = 0.6; digs = 0; stage.tell('held', 0); stage.tell('cursor', 'grab'); }
  const letGo = (tapped) => { const t = hand.hit?.t; hand.hit = null; if (world.held) drop(); if (t && tapped) hop(t); };
  stage.onPress((act, touch) => {
    if (act !== 'down') return letGo(act === 'up' && !hand.moved && clock() - hand.down < (touch ? HOLD : 0.32));
    if (world.held || busy) return; hand.touch = touch; const hit = find(touch ? 0.1 : 0.02); if (!hit) return; hand.x = stage.pointer.x; hand.y = stage.pointer.y; hand.down = clock(); hand.moved = false; hand.hit = hit;
    // A mouse takes hold at once. A finger has to rest for a moment or move sideways, so that swiping up still scrolls the page.
    if (!touch) hold(hit);
  });
  stage.onHover(() => {
    if (!hand.hit) return; const dx = Math.abs(stage.pointer.x - hand.x) * stage.w / 2, dy = Math.abs(stage.pointer.y - hand.y) * stage.h / 2; if (Math.hypot(dx, dy) > 6) hand.moved = true;
    if (hand.touch && !world.held && hand.moved) { if (dx <= dy) return letGo(); /* That is a scroll. */ hold(hand.hit); } reach();
  });

  /** The passing cursor brushes the toy under it along. */
  function brush(dt) {
    const p = stage.pointer; if (!p.inside || world.held || (p.down && hand.touch)) { brushed.t = 0; if (!world.held) stage.tell('cursor', 'default'); return; } if (p.x === brushed.x && p.y === brushed.y && brushed.t) return;
    const vx = ((p.x - brushed.x) * half) / dt, vy = ((p.y - brushed.y) * top) / 2 / dt, was = brushed.t; brushed.x = p.x; brushed.y = p.y; brushed.t = 1; idle.at = clock() + 8; const hit = find(0.03, true), him = hit?.t === pal && pal.b.fixed; stage.tell('cursor', !hit ? 'default' : him ? 'pointer' : 'grab'); if (!hit || him || !was || reduced) return;
    const sp = Math.hypot(vx, vy); if (sp < 1.5) return; if (hit.t === cloud) { cloud.v.x = clamp(cloud.v.x + vx * 0.035, -2.4, 2.4); cloud.v.y = clamp(cloud.v.y + vy * 0.03, -1.4, 1.4); return; } const b = hit.t.b, k = (Math.min(1, sp / 14) * 1.5) / sp, ix = vx * k, iy = Math.max(0, vy * k) * 0.8 + 0.25; if (b.fixed || Math.hypot(b.vx, b.vy) > 2.6) return;
    b.vx += ix * 0.62; b.vy += iy; const X = hit.p.x - b.x, Y = hit.p.y - b.y, Z = hit.p.z - b.z; b.wx += -Z * iy * 0.9; b.wy += Z * ix * 1.2; b.wz += (X * iy - Y * ix) * 0.9; world.wake();
  }

  /* ---------- drawing ---------- */
  const qa = new THREE.Quaternion(), qd = new THREE.Quaternion(), qw = new THREE.Quaternion(), mtx = new THREE.Matrix4(), lid = new THREE.Matrix4(), none = new THREE.Matrix4().makeScale(0, 0, 0), qi = new THREE.Quaternion().copy(smudge.quaternion), pos = new V3(), scl = new V3();
  /** What isn't in the box is out of the way of the ray too that finds Pip. */
  const show = (t, on) => { t.g.visible = on; t.g.traverse((o) => (on ? o.layers.enable(0) : o.layers.disableAll())); }; for (const t of [...toys, cloud]) show(t, false);
  /** What is held in front of the others is drawn a little nearer to the visitor than it is, on the line they look along: it stays where it is in the picture, and nothing in the box is before it. */
  const raised = { b: null, k: 0 };
  function pose(f) {
    everyone.forEach((t, i) => {
      const b = t.b, p = b.p0; if (t.g.visible !== b.on) show(t, b.on); if (!b.on) { smudges.setMatrixAt(i, none); return; }
      t.g.position.set(lerp(p[0], b.x, f), lerp(p[1], b.y, f), lerp(p[2], b.z, f)); qa.set(p[3], p[4], p[5], p[6]); qq.set(b.q[0], b.q[1], b.q[2], b.q[3]); t.g.quaternion.copy(qa.slerp(qq, f)); if (b === raised.b && raised.k > 1e-4) t.g.position.lerp(camera.position, raised.k);
      const R = b.R, ex = Math.abs(R[0]) * b.hi[0] + Math.abs(R[1]) * b.hi[1] + Math.abs(R[2]) * b.hi[2], ey = Math.abs(R[3]) * b.hi[0] + Math.abs(R[4]) * b.hi[1] + Math.abs(R[5]) * b.hi[2], ez = Math.abs(R[6]) * b.hi[0] + Math.abs(R[7]) * b.hi[1] + Math.abs(R[8]) * b.hi[2], up = clamp(1 - (t.g.position.y - ey) / 0.9);
      // A shadow stops inside the front wall, or it would show on the wall's face.
      const z0 = t.g.position.z - ez * 1.35 * up, z1 = Math.min(t.g.position.z + ez * 1.35 * up, ZF + 0.5); pos.set(t.g.position.x, 0.004 + i * 0.0002, (z0 + z1) / 2); scl.set(ex * 2.7 * up, z1 - z0, 1); smudges.setMatrixAt(i, up > 0.02 ? mtx.compose(pos, qi, scl) : none);
    });
    smudges.instanceMatrix.needsUpdate = true; sun.shadow.needsUpdate = true;
  }
  /** A ball collides the same whichever way it is turned: it tumbles while it flies and gets back on its feet as it slows down. rel is how the drawing is turned against the body. */
  function poise(t, want, dt) { const b = t.b, sp = Math.hypot(b.vx, b.vy, b.vz) + Math.hypot(b.wx, b.wy, b.wz) * 0.4, k = reduced || b.fixed ? 1 : 1 - Math.exp(-dt * 10 * clamp(1.3 - sp / 4)); qd.copy(t.g.quaternion).multiply(t.rel).slerp(want, k); t.rel.copy(t.g.quaternion).invert().multiply(qd); return qd; }
  function drawKids(dt, time) {
    let n = 0; const p = stage.pointer;
    for (const t of kids) {
      if (!t.b.on || !t.g.visible) continue; const s = t.sq.step(dt), w = 1 / Math.sqrt(Math.max(0.3, s)); if (!reduced && (t.blink -= dt) < 0) { t.blink = 1.8 + ((time * 7.3 + t.n) % 3); t.shut = 0.13; } t.shut -= dt;
      // Each one turns to whatever is going on.
      const fx = time < focus.until ? focus.p.x : p.inside ? p.x * half : Math.sin(time * 0.6 + t.n) * 2 + t.g.position.x, fy = time < focus.until ? focus.p.y : p.inside ? (p.y + 1) * top / 2 : 1; qe.set(-0.12 - clamp((fy - t.g.position.y) / 6, -0.3, 0.4), clamp((fx - t.g.position.x) / 4, -0.6, 0.6), 0); t.as.copy(poise(t, qw.setFromEuler(qe), dt));
      pos.copy(t.g.position); pos.y -= R2 * (1 - s) * 0.9; mtx.compose(pos, t.as, scl.set(w, s, w)); kidSkin.setMatrixAt(n, mtx); kidFeet.setMatrixAt(n, mtx); lid.makeScale(1, t.shut > 0 ? 0.12 : 1, 1); lid.setPosition(0, 0.07 * kk, 0); kidEyes.setMatrixAt(n, mtx.multiply(lid)); n++;
    }
    if (n || kidSkin.count) { for (const m of [kidSkin, kidFeet, kidEyes]) { m.count = n; m.instanceMatrix.needsUpdate = true; } }
  }

  stage.onSet((key, value) => {
    if (key === 'panel' || key === 'foot') stale = true; else if (key === 'tags') learn(); else if (key === 'guests') arrive();
    else if (key === 'press') { if (value === 'shake') shake(); else if (value === 'copied') cheer(); else keyed(value); }
  });

  let acc = 0, shook = 0, sent = 0, rest = 0, lively = 0, wink = 0, lids = 0, shut = null, seen = clock(), spot = null, stood = 0; const was = { x: 0, y: 0, inside: false };
  stage.onFrame((dt, time) => {
    const now = clock(); if (now - seen > 17) idle.at = now + 8; seen = now; // The visitor was elsewhere on the page.
    if (stale) fit();
    // Not before the page has said who is in it: the scene can be there first, and whoever comes later would break in on the settling pile.
    // Nor before the scene is ready: only then it is known whether the visitor has seen its pile in clay.
    if (!started && stage.ready && stage.get('guests') !== undefined) { // Start once the box itself can be seen, or when the page stands still with enough of the space over it in the window: on a phone the menu stops there.
      if (stage.top !== spot) { spot = stage.top; stood = now; } const foot = stage.top + stage.tall, pile = PILES[stage.clay];
      if (pile) { started = true; stack(pile); } else if (reduced) { started = true; settle(); } else if (foot - front.high * 0.6 < stage.vh || (now - stood > 0.6 && foot - stage.h + panel.foot + 90 < stage.vh)) { started = true; pour(); watch(spot0 + 0.4, 6, 3, 1.1); if (lines('guests').length >= 10) party(); }
    }
    if (hand.hit && hand.touch && !world.held && now - hand.down > HOLD) { const h = find(0.1); if (h) hold(h); else hand.hit = null; }
    if (tie.on && (tagOff -= dt) < 0) tie.on = false;
    brush(Math.max(dt, 0.004));
    if (world.held) hand.z += ((world.held.b === cloud.b ? 1.05 : world.held.front ? 1 : 0.75) - hand.z) * Math.min(1, dt * 5); if (world.held?.front) raised.b = world.held.b; raised.k = damp(raised.k, world.held?.front ? 1 / FAR : 0, 14, dt);
    if (started && !world.asleep && !busy) {
      acc = Math.min(acc + dt, 0.05); if (world.held) reach();
      while (acc >= STEP) { acc -= STEP; for (const t of everyone) if (t.b.on) keep(t.b); tick(); if (world.asleep && queue.length) world.wake(); }
      pose(world.asleep ? 1 : acc / STEP); rest = 0; idle.at = Math.max(idle.at, now + (idle.n ? 16 : 8));
    } else if (started && !reduced && !hand.hit) { // At rest: make sure Pip can still see out, then wait for something to give.
      if ((rest += dt) > 0.5 && digs < 5) { if (clearView()) digs = 9; else digs++; rest = 0; }
      if (now > idle.at && idle.n < 5 && !waiting) { idle.at = now + 16; if (stage.top + stage.tall < stage.vh + 200) { idle.n++; slip(); } }
    }
    const floats = waft(now);
    if (asked && poured && !queue.length) keyed('here'); if (tie.on) seatTag(dt); ring();
    let moves = false; for (const t of toys) if (t.b.on && t.tick) moves ||= t.tick(dt, time);
    poise(pal, qw.identity(), dt); drawKids(dt, time); if (!pal.b.fixed) stage.tell('flying', pal.b.y > under(pal.b.z) || Math.abs(pal.b.vy) > 3 ? 1 : 0);
    const p = stage.pointer; camera.position.set(eye.x + p.sx * 0.5, eye.y + p.sy * 0.25, eye.z); camera.lookAt(aim);
    // The page hears of the jolt after this frame, and moves its words in the next one. The picture goes with them.
    if (shook !== sent) { shook = sent; camera.view.offsetY = shift + shook; camera.updateProjectionMatrix(); } const j = Math.round(jolt.step(dt) * 140) / 10 || 0; if (j !== sent) stage.tell('jolt', sent = j);

    // Nothing is drawn while the parts sleep, but for a blink now and then: once with the lids down, and once with them up again.
    const stirs = p.x !== was.x || p.y !== was.y || p.inside !== was.inside; was.x = p.x; was.y = p.y; was.inside = p.inside;
    if (stirs || moves || floats > 1 || stood === now || waiting || busy || queue.length || sent || shook || hand.hit || time < focus.until || (tie.on && tagOff < 1e8) || (started && (!world.asleep || (digs < 5 && !reduced)))) lively = 1.2; else lively -= dt;
    if (shut && now > lids) { if (shut === pip) pip.sleep(false); else shut.shut = 0; shut = null; wink = now + 2.2 + Math.random() * 2.6; }
    if (lively > 0) wink = now + 1.5;
    if (lively > 0 || kids.some((t) => t.b.on && t.shut > 0)) return; // Nobody goes to sleep in the middle of a blink.
    const alone = idle.n >= 5 || reduced; if (!alone && !shut && now >= wink) { lids = now + 0.1; const all = [pip, ...kids.filter((t) => t.b.on)]; shut = all[Math.floor(Math.random() * all.length)]; if (shut === pip) pip.sleep(true); else shut.shut = 9; }
    const nap = shut ? 0.13 : alone ? Infinity : Math.max(0.05, Math.min(wink, started ? idle.at : Infinity) - now); stage.sleep(floats ? Math.min(nap, 1 / 30) : nap); // It drifts so slowly that half the frames are enough.
  });
  const step = pip.step; pip.step = (dt, t) => { step(dt, t); if (pip.winks()) stage.sleep(0); };
  fit(); stage.hide(pip);
}
