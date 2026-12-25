// What connects things in the Bluetooth chapter: the charger's spring cable and its two sleeves, the parcels, the two radios on
// their one box, and the belt with the barrier. pair.js puts them where they belong. `S` are its shapes.
export function wires(K, S) {
  const { THREE, C, mat, mesh, puck, ball, clamp, lerp, smooth } = K, { V, SHELL, FACE, COBALT, BUTTER, RUBBER, skin, roundOutline, pebble, tray, sweep, bake, faceZ } = S;
  const G = (...m) => { const g = new THREE.Group(); if (m.length) g.add(...m); return g; }, TAU = Math.PI * 2;
  // One soft, matt vinyl for all of it: a broad light, and nothing mirrored in it.
  const vinyl = (color) => mat.plastic(color, { roughness: 0.6, clearcoat: 0 }), white = vinyl(SHELL), cobalt = vinyl(COBALT), ink = vinyl(FACE), dark = vinyl('#0B0C0F'), rubber = vinyl(RUBBER), chalk = vinyl('#F5F5F1'), butter = vinyl('#FFCB3D'), persimmon = vinyl(C.persimmon);

  /* ---------- shapes ---------- */
  /** A net of n by m squares: at(i, j) puts its corners. It closes along j. */
  function net(n, m, at) {
    const pos = [], idx = []; for (let i = 0; i <= n; i++) for (let j = 0; j < m; j++) pos.push(...at(i, j));
    for (let i = 0; i < n; i++) for (let j = 0; j < m; j++) { const a = i * m + j, b = i * m + (j + 1) % m; idx.push(a, b, a + m, b, b + m, a + m); }
    const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3)); g.setIndex(idx); g.computeVertexNormals(); return g;
  }
  /** Something turned on a lathe, standing on y: rows of [radius, height], bottom first. */
  const turned = (rows, m, seg) => mesh(net(rows.length - 1, seg, (i, j) => { const [r, y] = rows[i], a = (-j / seg) * TAU; return [Math.cos(a) * r, y, Math.sin(a) * r]; }), m);
  /** Part of a round edge about [r, y], for the rows above: 0 is outwards, 1 up, 2 inwards. */
  const turn = (r, y, e, from, to, n = 4) => Array.from({ length: n + 1 }, (_, i) => { const a = lerp(from, to, i / n) * Math.PI / 2; return [r + Math.cos(a) * e, y + Math.sin(a) * e]; });
  /** Points something that was turned on y along a direction. */
  const along = (o, dir) => { o.quaternion.setFromUnitVectors(V(0, 1, 0), dir); return o; };
  /** A moulded shell facing +z, of two halves with a seam, and a bed `bed` deep in its front. w and h are its outside. */
  function shell(w, h, t, r, e, m, { bed = 0, seam, n = 12, o }) {
    const rows = [], q = 6, turn_ = (a0, z) => { for (let i = 0; i <= q; i++) { const a = a0 + (i / q) * Math.PI / 2; rows.push([Math.cos(a) * e, z + Math.sin(a) * e, Math.cos(a), Math.sin(a)]); } };
    turn_(-Math.PI / 2, e - t / 2); if (seam) { const g = 0.011; rows.push([e, seam - g, 0.9, 0.4], [e - g, seam, 1, 0], [e, seam + g, 0.9, -0.4]); }
    turn_(0, t / 2 - e); if (bed) { const z = t / 2, b = 0.012; rows.push([-0.006, z, 0, 1], [-0.006 - b * 0.7, z - b * 0.3, -0.7, 0.7], [-0.006 - b, z - b, -1, 0], [-0.006 - b, z - bed, -1, 0]); }
    return mesh(skin(roundOutline(w - 2 * e, h - 2 * e, r - e, n), rows), m, o);
  }
  /** A front with real holes, at z = 0. Outlines are lists of [x, y, nx, ny]; every hole has a soft lip and a wall `deep`. `bow` lifts the middle. */
  function pierced(outline, holes, m, { deep, lip, bow = 0 }) {
    const wide = holes.map((h) => h.map(([x, y, a, b]) => new THREE.Vector2(x + a * lip, y + b * lip))), edge = outline.map(([x, y]) => new THREE.Vector2(x, y)), all = [edge, ...wide].flat(), R = Math.max(...edge.map((p) => p.length()));
    const flat = new THREE.BufferGeometry(); flat.setAttribute('position', new THREE.Float32BufferAttribute(all.flatMap((p) => [p.x, p.y, 0]), 3)); flat.setAttribute('normal', new THREE.Float32BufferAttribute(all.flatMap(() => [0, 0, 1]), 3)); flat.setIndex(THREE.ShapeUtils.triangulateShape([...edge], wide.map((h) => [...h])).flat());
    const g = G(mesh(flat, m)), rows = [[lip, 0, 0, 1], [lip * 0.3, -lip * 0.3, -0.7, 0.7], [0, -lip, -1, 0], [0, -deep, -1, 0]]; for (const h of holes) g.add(mesh(skin(h, rows, false, false), m));
    if (bow) g.children.forEach(({ geometry: { attributes: { position: P, normal: N } } }) => { for (let i = 0; i < P.count; i++) { const x = P.getX(i), y = P.getY(i), k = 2 * bow / (R * R); P.setZ(i, P.getZ(i) + bow * (1 - (x * x + y * y) / (R * R))); const l = Math.hypot(N.getX(i) + x * k, N.getY(i) + y * k, N.getZ(i)); N.setXYZ(i, (N.getX(i) + x * k) / l, (N.getY(i) + y * k) / l, N.getZ(i) / l); } });
    return g;
  }
  const circle = (x, y, r, n) => Array.from({ length: n }, (_, i) => { const a = (i / n) * TAU; return [x + Math.cos(a) * r, y + Math.sin(a) * r, Math.cos(a), Math.sin(a)]; });
  const moved = (outline, x, y) => outline.map(([a, b, c, d]) => [a + x, b + y, c, d]);

  /* ---------- the charger's spring cable ---------- */
  const T = 0.052;
  /** A rubber sleeve with ribs, along y from 0 to its lip, where a cable of radius `inner` comes out. */
  const sleeve = (r0, r1, long, ribs, inner, m) => {
    const rows = [], p = long / ribs; for (let i = 0; i < ribs; i++) { const r = lerp(r0, r1, i / (ribs - 1)), y = i * p; if (i) rows.push([r * 0.86, y - p * 0.02]); for (let k = 0; k <= 5; k++) { const a = lerp(-1, 1, k / 5) * 1.25; rows.push([r - p * 0.42 + Math.cos(a) * p * 0.42, y + p * 0.46 + Math.sin(a) * p * 0.4]); } }
    rows.push([lerp(r1, inner, 0.45), long - p * 0.02], [inner * 1.02, long - p * 0.12], [inner * 0.9, long - p * 0.6]); return turned([[r0 * 0.6, -0.01], ...rows], m, 24);
  };
  /** The gun's: in its own measures, from the end of the handle. */
  const boot = () => { const o = along(sleeve(0.158, 0.098, 0.27, 5, T / 0.9, S.rubber), V(0, -0.977, 0.213).normalize()); o.position.set(0, -0.715, 1.644); return o; };
  /** The charger's: hangs from the gland and turns outwards, over the edge of the foot. */
  const OUT = { at: V(0.925, 0.4, 0.215), way: V(0.5, -0.62, 0.6).normalize() };
  const outlet = () => { const o = along(sleeve(0.115, 0.084, 0.17, 3, T, S.rubber), OUT.way); o.position.copy(OUT.at).addScaledVector(OUT.way, -0.12); return o; };

  /**
   * A live rope drawn as a coil: a chain of points between two pinned ends, stiff enough to lie in one easy curve. All loops are one size
   * and share the length: pulled, they all open; let go, they close again. a, b are its ends, ad, bd the ways it leaves them.
   */
  function cable(scene, m) {
    const N = 40, R = 0.135, MOST = 17, PER = 26, F0 = 0.1, F1 = 0.865, RAD = 14, STEP = 1 / 100, EASE = 0.085;
    const p = new Float32Array(N * 3), q = new Float32Array(N * 3), net_ = new Float32Array((N + 2) * 3), wide = (f) => smooth((f - F0) / EASE) * smooth((F1 - f) / EASE);
    const ROOM = 16 + MOST * PER, base = new Float32Array(ROOM * 8), knot = new Uint16Array(ROOM), off = new Float32Array(ROOM), co = new Float32Array(ROOM), si = new Float32Array(ROOM), H = new Float32Array(ROOM * 3), W = new Float32Array(ROOM * 3); let M = 0;
    const pos = new Float32Array(ROOM * RAD * 3), nor = new Float32Array(pos.length), col = new Float32Array(pos.length), idx = [], C1 = [], S1 = [], lit = m.color, deep = new THREE.Color('#E08A00'), c_ = new THREE.Color();
    for (let j = 0; j < RAD; j++) { C1.push(Math.cos(j / RAD * TAU)); S1.push(Math.sin(j / RAD * TAU)); }
    for (let i = 0; i < ROOM - 1; i++) for (let j = 0; j < RAD; j++) { const a = i * RAD + j, b = i * RAD + (j + 1) % RAD; idx.push(a, b, a + RAD, b, b + RAD, a + RAD); }
    const g = new THREE.BufferGeometry(), live = (k, a) => g.setAttribute(k, new THREE.BufferAttribute(a, 3).setUsage(THREE.DynamicDrawUsage)); live('position', pos); live('normal', nor); g.setAttribute('color', new THREE.BufferAttribute(col, 3)); g.setIndex(idx);
    const skin_ = mesh(g, mat.matte('#ffffff', { vertexColors: true, roughness: 0.6 })); skin_.frustumCulled = false; scene.add(skin_);
    /** Winds it, with so many loops: where on the chain every ring of the tube is, and how far and which way it stands off it. Out of a straight
     * end the coil winds up slowly, so the rings go by its angle. */
    function wind(turns) {
      const spots = [], angle = [0], FINE = 1200; for (let i = 1; i <= FINE; i++) angle.push(angle[i - 1] + 0.06 + wide(lerp(F0, F1, (i - 0.5) / FINE)));
      for (let i = 0; i < 7; i++) spots.push([F0 * i / 7, 0]); for (let i = 0, k = 0; i <= turns * PER; i++) { const want = angle[FINE] * i / (turns * PER); while (k < FINE - 1 && angle[k + 1] < want) k++; spots.push([lerp(F0, F1, (k + (want - angle[k]) / (angle[k + 1] - angle[k])) / FINE), i / PER * TAU]); } for (let i = 1; i <= 8; i++) spots.push([lerp(F1, 1, i / 8), turns * TAU]);
      M = spots.length; spots.forEach(([f, a], i) => { const x = f * (N - 1), n = Math.min(N - 2, Math.floor(x)), w = x - n, v = 1 - w; knot[i] = n * 3; off[i] = R * wide(f); co[i] = Math.cos(a); si[i] = Math.sin(a); base.set([v * v * v / 6, (3 * w * w * w - 6 * w * w + 4) / 6, (-3 * w * w * w + 3 * w * w + 3 * w + 1) / 6, w * w * w / 6, -v * v / 2, (3 * w * w - 4 * w) / 2, (-3 * w * w + 2 * w + 1) / 2, w * w / 2], i * 8); });
      // Deeper in colour where a loop faces its own middle.
      for (let i = 0; i < M; i++) for (let j = 0; j < RAD; j++) c_.copy(lit).lerp(deep, 0.75 * smooth((0.25 - C1[j]) / 1.25) * off[i] / R).toArray(col, (i * RAD + j) * 3); g.attributes.color.needsUpdate = true; g.setDrawRange(0, (M - 1) * RAD * 6);
    }

    const a = V(), ad = V(0, -1, 0), b = V(), bd = V(0, -1, 0), a0 = V(), solid = [], home = new Float32Array(N * 3), hb = V(1e6), free = new Float32Array(N), room = new Float32Array(N), GAPS = [2, 4, 6], chord = GAPS.map(() => new Float32Array(N)); let len = 3, edge = 1e6, l = 0, calm = 0, acc = 0;
    for (let i = 0; i < N; i++) { const f = i / (N - 1); free[i] = T + 0.004 + R * wide(f); room[i] = lerp(0.24, 0.5, Math.max(wide(f), 0)); }
    /** The more it is pulled, the longer it gets, all along. The chords say how sharply it may turn at most. */
    const pull = () => { const want = Math.max(len, a.distanceTo(b) * 1.07 + 0.12) / (N - 1); if (Math.abs(want - l) < 1e-5) return; l = l ? lerp(l, want, 0.12) : want; GAPS.forEach((n, k) => { for (let i = 0; i < N - n; i++) { const r = Math.min(room[i], room[i + n]), s = n * l; chord[k][i] = 2 * r * Math.sin(Math.min(s / 2 / r, 1.2)); } }); };
    const pin = (i, v, dir, k) => { const o = i * 3; p[o] = q[o] = v.x + dir.x * k; p[o + 1] = q[o + 1] = v.y + dir.y * k; p[o + 2] = q[o + 2] = v.z + dir.z * k; };
    /** Moves two points towards or away from each other until they are `want` apart; the pinned ones stay. */
    function hold(i, j, want, L, x, y, z, k) { const wi = i > 1 ? 1 : 0, wj = j < N - 2 ? 1 : 0; if (!wi && !wj) return; const f = ((L - want) / L) * k * (wi && wj ? 1 : 2), o = i * 3, e = j * 3; if (wi) { p[o] += x * f; p[o + 1] += y * f; p[o + 2] += z * f; } if (wj) { p[e] -= x * f; p[e + 1] -= y * f; p[e + 2] -= z * f; } }
    function step() {
      pull(); let mv = 0;
      for (let i = 2; i < N - 2; i++) { const o = i * 3; for (let k = 0; k < 3; k++) { const v = (p[o + k] - q[o + k]) * 0.975; q[o + k] = p[o + k]; p[o + k] += v + (k === 1 ? -9 * STEP * STEP : 0); if (v > mv) mv = v; else if (-v > mv) mv = -v; } if (p[o + 1] <= free[i] + 0.002) { q[o] = lerp(q[o], p[o], 0.35); q[o + 2] = lerp(q[o + 2], p[o + 2], 0.35); } }
      // The nearer the gun is to its cradle, the more the cable goes back to how it lay there at first.
      const k0 = 0.16 * smooth(1 - b.distanceTo(hb) / 2); if (k0 > 0) for (let i = 2; i < N - 2; i++) { const o = i * 3, w = k0 * (1 - 0.7 * i / N); for (let k = 0; k < 3; k++) { const d = (home[o + k] - p[o + k]) * w; p[o + k] += d; q[o + k] += d * 0.6; } }
      pin(0, a, ad, 0); pin(1, a, ad, l); pin(N - 1, b, bd, 0); pin(N - 2, b, bd, l);
      for (let it = 0; it < 12; it++) {
        for (let i = 0; i < N - 1; i++) { const o = i * 3, x = p[o + 3] - p[o], y = p[o + 4] - p[o + 1], z = p[o + 5] - p[o + 2], L = Math.sqrt(x * x + y * y + z * z) || 1e-5; hold(i, i + 1, l, L, x, y, z, 0.5); }
        for (let n = 0; n < 3; n++) { const G_ = GAPS[n], far = chord[n]; for (let i = 0; i < N - G_; i++) { const o = i * 3, e = o + G_ * 3, x = p[e] - p[o], y = p[e + 1] - p[o + 1], z = p[e + 2] - p[o + 2], L2 = x * x + y * y + z * z; if (L2 < far[i] * far[i]) hold(i, i + G_, far[i], Math.sqrt(L2) || 1e-5, x, y, z, 0.3); } }
        for (let i = 2; i < N - 2; i++) { const o = i * 3; for (let k = 0; k < 3; k++) p[o + k] += ((p[o - 3 + k] + p[o + 3 + k]) / 2 - p[o + k]) * 0.12; }
        for (let i = 2; i < N - 2; i++) {
          const o = i * 3, c = free[i]; if (p[o + 1] < c) p[o + 1] = c; if (p[o] > edge - c) p[o] = edge - c;
          for (const k of solid) { if (k.off) continue; const top = k.top + c; if (p[o + 1] > top) continue; const dx = p[o] - k.x, dz = p[o + 2] - k.z, lx = dx * k.c - dz * k.s, lz = dx * k.s + dz * k.c, ex = k.hx + c - Math.abs(lx), ez = k.hz + c - Math.abs(lz); if (ex <= 0 || ez <= 0) continue; const ey = top - p[o + 1]; if (ey < ex && ey < ez) { p[o + 1] = top; continue; } const mx = ex < ez ? Math.sign(lx) * ex : 0, mz = ex < ez ? 0 : Math.sign(lz) * ez; p[o] += mx * k.c + mz * k.s; p[o + 2] += -mx * k.s + mz * k.c; }
        }
      }
      calm = mv < 0.0009 ? calm + 1 : 0;
    }
    function draw() {
      net_.set(p, 3);
      // The ends sit in their sleeves, also between two steps.
      for (let k = 0, z = (N - 1) * 3; k < 3; k++) { const da = a.getComponent(k) - p[k], db = b.getComponent(k) - p[z + k]; if (Math.abs(da) + Math.abs(db) > 1e-6) for (let i = 0; i < 10; i++) { const w = i < 2 ? 1 : smooth((10 - i) / 8); net_[3 + i * 3 + k] += da * w; net_[3 + z - i * 3 + k] += db * w; } }
      for (let k = 0; k < 3; k++) { net_[k] = 2 * net_[3 + k] - net_[6 + k]; net_[(N + 1) * 3 + k] = 2 * net_[N * 3 + k] - net_[(N - 1) * 3 + k]; }
      let sx = 0, sy = 0, sz = 1;
      for (let i = 0, o = 0; i < M; i++, o += 3) {
        const w = i * 8, n = knot[i], r = off[i]; let x = 0, y = 0, z = 0, tx = 0, ty = 0, tz = 0; for (let k = 0; k < 4; k++) { const e = n + k * 3, B = base[w + k], D = base[w + 4 + k]; x += net_[e] * B; y += net_[e + 1] * B; z += net_[e + 2] * B; tx += net_[e] * D; ty += net_[e + 1] * D; tz += net_[e + 2] * D; }
        let k = 1 / Math.sqrt(tx * tx + ty * ty + tz * tz); tx *= k; ty *= k; tz *= k; k = sx * tx + sy * ty + sz * tz; sx -= tx * k; sy -= ty * k; sz -= tz * k; k = 1 / Math.sqrt(sx * sx + sy * sy + sz * sz); sx *= k; sy *= k; sz *= k;
        const c = co[i], s = si[i], ux = sx * c + (ty * sz - tz * sy) * s, uy = sy * c + (tz * sx - tx * sz) * s, uz = sz * c + (tx * sy - ty * sx) * s; W[o] = ux; W[o + 1] = uy; W[o + 2] = uz; H[o] = x + ux * r; H[o + 1] = y + uy * r; H[o + 2] = z + uz * r;
      }
      for (let i = 0, o = 0, e = 0; i < M; i++, o += 3) {
        const f = i < M - 1 ? o + 3 : o, h = i ? o - 3 : o; let x = H[f] - H[h], y = H[f + 1] - H[h + 1], z = H[f + 2] - H[h + 2], k = 1 / Math.sqrt(x * x + y * y + z * z); x *= k; y *= k; z *= k;
        let ax = W[o], ay = W[o + 1], az = W[o + 2]; k = ax * x + ay * y + az * z; ax -= x * k; ay -= y * k; az -= z * k; k = 1 / Math.sqrt(ax * ax + ay * ay + az * az); ax *= k; ay *= k; az *= k; const bx = y * az - z * ay, by = z * ax - x * az, bz = x * ay - y * ax;
        for (let j = 0; j < RAD; j++) { const c = C1[j], s = S1[j], nx = ax * c + bx * s, ny = ay * c + by * s, nz = az * c + bz * s; nor[e] = nx; pos[e++] = H[o] + nx * T; nor[e] = ny; pos[e++] = H[o + 1] + ny * T; nor[e] = nz; pos[e++] = H[o + 2] + nz * T; }
      }
      g.attributes.position.needsUpdate = g.attributes.normal.needsUpdate = true;
    }
    return {
      a, ad, b, bd,
      /** A box on the floor the cable must go around: group, half width, half depth, its centre's z, height. */
      block(o, hx, hz, oz, top) { const k = o.scale.x, ry = o.rotation.y; const box = { off: false, x: o.position.x + Math.sin(ry) * oz * k, z: o.position.z + Math.cos(ry) * oz * k, c: Math.cos(ry), s: Math.sin(ry), hx: hx * k, hz: hz * k, top: top * k }; solid.push(box); return box; }, clear() { solid.length = 0; },
      /** How long it is, in how many loops, and how far to the right it may lie. */
      size(v, turns, right = 1e6) { len = v; edge = right; wind(turns); }, wake() { calm = 0; },
      /** Lays it along a path. It has to settle after that: about 400 steps of run(), and then a draw(). */
      lay(path) { const cv = new THREE.CatmullRomCurve3(path), v = V(); for (let i = 0; i < N; i++) { cv.getPointAt(i / (N - 1), v); v.toArray(p, i * 3); v.toArray(q, i * 3); } l = calm = 0; a0.copy(a); hb.set(1e6, 0, 0); },
      /** The outlet moved a little, with the charger. While the cable lies still, only the piece next to it follows. */
      follow() { if (calm > 40) { for (let i = 0; i < 12; i++) { const w = i < 2 ? 1 : smooth((12 - i) / 10), o = i * 3; p[o] += (a.x - a0.x) * w; p[o + 1] += (a.y - a0.y) * w; p[o + 2] += (a.z - a0.z) * w; } q.set(p); draw(); } a0.copy(a); },
      /** This is how it lies while the gun is in its cradle. */
      keep() { home.set(p); hb.copy(b); },
      run(n) { for (let i = 0; i < n; i++) step(); }, draw,
      settle() { this.run(500); draw(); },
      tick(dt) { if (calm > 40) return; acc = Math.min(0.05, acc + dt); while (acc >= STEP) { step(); acc -= STEP; } draw(); },
    };
  }

  /* ---------- parcels ---------- */
  /** A flat band along a closed outline, `w` wide, standing off it by `t`. */
  const band = (outline, w, t, m) => mesh(skin(outline, [[-t, -w / 2, 0.3, -0.95], [t * 0.4, -w / 2, 0.6, -0.8], [t, -w / 2 + t * 0.8, 1, -0.12], [t, w / 2 - t * 0.8, 1, 0.12], [t * 0.4, w / 2, 0.6, 0.8], [-t, w / 2, 0.3, 0.95]], false, false), m);
  const packed = new Map();
  /** A strapped parcel: one Bluetooth packet, 0.36 wide, with a bow, and an address on some. */
  function parcel(body, strap, tag = false) {
    const key = `${body}${strap}${tag}`; if (packed.has(key)) return packed.get(key).clone();
    const g = new THREE.Group(), b = vinyl(body), s = vinyl(strap), W = 0.36, H = 0.28, r = 0.05, t = 0.009;
    const over = band(roundOutline(H, H, r, 4), 0.066, t, s), round = band(roundOutline(W, H, r, 4), 0.06, t, s); over.rotation.y = Math.PI / 2; round.rotation.x = Math.PI / 2; g.add(pebble(W, H, H, 0.066, r, b), over, round);
    // Two loops of the same ribbon, a knot, and its two ends.
    const ROUND = 26, loop = Array.from({ length: ROUND }, (_, i) => { const a = i / ROUND * TAU, x = (1 - Math.cos(a)) / 2; return [0.135 * x, -0.05 * Math.sin(a) * x ** 0.3]; }), ring = loop.map(([x, y], i) => { const [ax, ay] = loop[(i + ROUND - 1) % ROUND], [bx, by] = loop[(i + 1) % ROUND], l = Math.hypot(bx - ax, by - ay); return [x, y, (by - ay) / l, (ax - bx) / l]; }), k = 0.008, wide = 0.033;
    const bow = skin(ring, [[0, -wide, 0, -1], [k, -wide + k * 0.6, 0.95, -0.3], [k, wide - k * 0.6, 0.95, 0.3], [0, wide, 0, 1], [-k, wide - k * 0.6, -0.95, 0.3], [-k, -wide + k * 0.6, -0.95, -0.3], [0, -wide, 0, -1]], false, false);
    for (const d of [-1, 1]) { const o = mesh(bow, s, { at: [0, H / 2 + 0.03, 0] }); o.rotation.set(0, d > 0 ? 0 : Math.PI, 0.5); g.add(o); const end = K.box(0.036, 0.008, 0.11, 0.003, s, { seg: 1, at: [d * 0.04, H / 2 + 0.014, 0.058], rot: [0.1, d * 0.62, 0] }); g.add(end); }
    g.add(pebble(0.056, 0.052, 0.078, 0.022, 0.018, s, { lo: true, at: [0, H / 2 + 0.03, 0] }));
    if (tag) { const c = K.plate(0.13, 0.082, 0.01, 0.016, chalk, { bevel: 0.003, curSeg: 3, at: [0.112, 0.066, H / 2 + 0.017], rot: [0, 0.05, -0.32] }); g.add(c); for (const [x, y, w] of [[0.012, 0.014, 0.07], [0.004, -0.013, 0.05]]) g.add(K.box(w, 0.011, 0.004, 0.002, ink, { seg: 1, at: [0.112 + x, 0.066 + y, H / 2 + 0.0235], rot: [0, 0.05, -0.32] })); }
    const o = bake(g); packed.set(key, o); return o.clone();
  }

  /* ---------- plugs ---------- */
  /** A plug in its socket, along y from the wall at 0: a black ring, a soft grip with one collar, and a neck, LONG from the wall, where the cable comes out. */
  const T2 = 0.055, LONG = 0.25;
  const socket = () => turned([[0.122, -0.01], ...turn(0.104, 0.014, 0.018, 0, 1, 3), ...turn(0.098, 0.018, 0.014, 1, 2, 3), [0.078, 0.004]], ink, 24);
  const plug = (m) => turned([[0.07, 0], [0.07, 0.03], ...turn(0.076, 0.05, 0.018, -1, 0, 2), ...turn(0.076, 0.11, 0.018, 0, 1, 3), [0.076, 0.135], ...turn(0.056, 0.2, 0.018, 0, 1, 3), [0.05, LONG - 0.03]], m, 20);
  const jack = (m, at, dir) => { const g = G(socket(), plug(m)); along(g, dir); g.position.set(...at); return g; };
  /** A soft line that leaves both its ends straight: the points between pull at it. */
  class Bow extends THREE.Curve {
    constructor(pts) { super(); this.pts = pts; this.tmp = pts.map((v) => v.clone()); }
    getPoint(t, out = V()) { const q = this.tmp; this.pts.forEach((v, i) => q[i].copy(v)); for (let n = q.length - 1; n > 0; n--) for (let i = 0; i < n; i++) q[i].lerp(q[i + 1], t); return out.copy(q[0]); }
  }

  /* ---------- written once, radios stay native ---------- */
  /** One box, one signal, two very different radios keeping time with it. */
  async function radios({ shadow, rest }) {
    const g = new THREE.Group(), print = (t, w, c, at, parent) => { const d = K.decal(t, { width: w, color: c }); d.position.set(...at); parent.add(d); }, front = V(0, 0, 1);
    const Z = 0.272, Y = 0.74, body = (m) => G(shell(1.86, 1.2, 0.56, 0.31, 0.11, m, { bed: 0.05, seam: -0.06, o: { at: [0, Y, 0] } }), ...[-0.56, 0.56].map((x) => tray(0.34, 0.42, 0.15, 0.16, 0.055, rubber, { at: [x, 0.085, 0] }))), plate = roundOutline(1.6, 0.94, 0.18, 8);
    // Android's: a round speaker, a dial window, a carrying handle.
    const a = body(persimmon), SX = -0.38; a.add(mesh(skin(plate, [[0, 0, 0, 1]], false, true), vinyl('#FFD9CC'), { at: [0, Y, Z] }));
    const rim = faceZ(turned([[0.405, -0.01], ...turn(0.383, 0.03, 0.022, 0, 1, 4), ...turn(0.362, 0.032, 0.02, 1, 2, 4), [0.336, 0.0]], ink, 48)), holes = [0, 1, 2].flatMap((r) => Array.from({ length: r ? r * 6 : 1 }, (_, i) => { const q = i / (r * 6 || 1) * TAU + (r === 2 ? 0.26 : 0); return circle(Math.cos(q) * r * 0.124, Math.sin(q) * r * 0.124, 0.036, 10); }));
    const grille = pierced(circle(0, 0, 0.344, 36), holes, vinyl('#3A3D47'), { deep: 0.03, lip: 0.009, bow: 0.024 }); grille.position.set(SX, Y, Z + 0.012); rim.position.set(SX, Y, Z); a.add(rim, grille, faceZ(K.cyl(0.33, 0.33, 0.01, dark, { seg: 20, at: [SX, Y, Z] })));
    const arch = []; for (let i = 0; i <= 5; i++) arch.push([-0.6, 1.28 + i * 0.037]); for (let i = 1; i <= 6; i++) { const q = i / 6 * Math.PI / 2; arch.push([-0.43 - Math.cos(q) * 0.17, 1.465 + Math.sin(q) * 0.17]); } for (let i = 1; i < 6; i++) arch.push([-0.43 + i * 0.0717, 1.635 + Math.sin(i / 6 * Math.PI / 2) * 0.012]); arch.push([0, 1.647]); arch.push(...arch.slice(0, -1).reverse().map(([x, y]) => [-x, y]));
    a.add(pebble(0.74, 0.26, 0.05, 0.08, 0.02, white, { at: [0.4, 1.02, Z + 0.015] }), sweep(arch.map(([x, y]) => [x, y, 0.02, 0.066]), ink, { seg: 40, rad: 12, side: [0, 0, 1] })); for (const x of [-0.6, 0.6]) a.add(puck(0.1, 0.07, 0.03, ink, { seg: 20, at: [x, 1.35, 0.02] }));
    await rest();
    // Apple's: slots, and one wheel that does everything. Marks stand around it, like hours.
    const b = body(white), DX = 0.42, DY = 0.09, slots = Array.from({ length: 5 }, (_, i) => moved(roundOutline(i < 4 ? 0.7 : 0.62, 0.066, 0.032, 4), i < 4 ? -0.36 : -0.4, 0.135 - i * 0.122));
    const grid = pierced(plate, slots, vinyl('#E6E8EA'), { deep: 0.035, lip: 0.009 }); grid.position.set(0, Y, Z); b.add(grid, K.box(0.8, 0.62, 0.01, 0.003, dark, { seg: 1, at: [-0.36, 0.63, Z - 0.034] }));
    for (let i = 0; i < 12; i++) { const q = i / 12 * TAU, long = i % 3 ? 0.034 : 0.054; b.add(K.box(0.02, long, 0.012, 0.005, ink, { seg: 1, at: [DX + Math.sin(q) * 0.372, Y + DY + Math.cos(q) * 0.372, Z + 0.002], rot: [0, 0, -q] })); }
    const wheel = bake(G(faceZ(turned([[0.31, 0], [0.31, 0.055], ...turn(0.275, 0.06, 0.035, 0, 1, 5), ...turn(0.262, 0.071, 0.024, 1, 1.8, 3), [0.17, 0.062], [0.001, 0.058]], cobalt, 48)), faceZ(puck(0.105, 0.06, 0.025, white, { seg: 24, at: [0, 0, 0.076] })), pebble(0.036, 0.125, 0.03, 0.017, 0.009, white, { lo: true, at: [0, 0.175, 0.072] }))); wheel.position.set(DX, Y + DY, Z);
    // Each has its jack low on the front.
    const JA = [0.045, 0.375, Z], JB = [0.12, 0.35, Z]; a.add(jack(butter, JA, front)); b.add(jack(butter, JB, front));
    const A = G(bake(a)), B = G(bake(b), wheel), knobs = [0.24, 0.58].map((x) => { const o = bake(G(faceZ(puck(0.13, 0.13, 0.04, cobalt, { seg: 24, at: [0, 0, 0.055] })), pebble(0.03, 0.09, 0.03, 0.014, 0.008, white, { lo: true, at: [0, 0.058, 0.117] }))); o.position.set(x, 0.69, Z); A.add(o); return o; });
    print('Android', 0.64, C.ink, [0.4, 1.015, Z + 0.0425], A); print('iOS', 0.34, C.ink, [-0.54, 1.045, Z + 0.004], B);
    const mast = (x, tilt) => { const m = G(bake(G(puck(0.09, 0.1, 0.03, rubber, { seg: 16, at: [0, 0, 0] }), K.cyl(0.03, 0.035, 0.5, mat.metal('#D9DCE0'), { seg: 14, at: [0, 0.28, 0] }), K.cyl(0.02, 0.022, 0.5, mat.metal('#D9DCE0'), { seg: 12, at: [0, 0.74, 0] }), ball(0.07, butter, { seg: 18, at: [0, 1.02, 0] })))); m.position.set(x, 1.34, -0.14); m.rotation.z = tilt; return m; };
    const mA = mast(-0.74, 0.32), mB = mast(0.72, -0.32); A.add(mA); B.add(mB); A.position.set(-1.12, 0, -0.35); A.rotation.y = 0.34; B.position.set(1.12, 0, -0.35); B.rotation.y = -0.34;
    await rest();
    // The one box, with a socket for each.
    const JX = 0.622, JY = 0.29, JZ = -0.05, s = G(shell(1.24, 0.5, 0.78, 0.18, 0.1, cobalt, { n: 8, o: { at: [0, 0.3, 0] } }), tray(1.0, 0.56, 0.06, 0.15, 0.025, ink, { at: [0, 0.545, 0] }), tray(1.04, 0.58, 0.08, 0.18, 0.03, rubber, { at: [0, 0.04, 0] })); for (const d of [-1, 1]) s.add(jack(butter, [d * JX, JY, JZ], V(d, 0, 0)));
    const X = G(bake(s)), key = bake(G(tray(0.56, 0.36, 0.16, 0.13, 0.055, butter))); X.add(key); X.position.set(0, 0, 1.15); print('Kotlin', 0.62, C.white, [0, 0.29, 0.393], X); A.updateMatrixWorld(true); B.updateMatrixWorld(true);
    // From box to radio in one soft bend, that lies on the ground on its way.
    const lines = [[-1, A, JA], [1, B, JB]].map(([d, o, j]) => { const away = LONG - 0.08, end = o.localToWorld(V(j[0], j[1], j[2] + away)), out = V(Math.sin(o.rotation.y), 0, Math.cos(o.rotation.y)), start = V(d * (JX + away), JY, 1.15 + JZ); return new Bow([start, V(start.x + d * 0.3, JY, start.z), V(d * 1.3, -0.1, start.z + 0.5), V(d * 1.75, -0.05, 0.95), V(end.x + out.x * 0.25, end.y, end.z + out.z * 0.25), end]); });
    const cords = bake(G(...lines.map((l) => mesh(new THREE.TubeGeometry(l, 44, T2, 12), butter)))), beads = [0, 1].map(() => ball(0.115, white, { seg: 24 })), p = V();
    g.add(A, B, X, cords, ...beads, shadow(5.2, 2.6, 0.34, '#17406f', [0, 0.004, 0.2]));
    const seg = (u, a, b) => smooth((u - a) / (b - a));
    return { g, w: 4.35, h: 3.1, cy: 1.12, rx: 0.34, ry: -0.16, still: 0.55, lines, tick(t) {
      const n = Math.floor(t / 2.4), u = t - n * 2.4, press = seg(u, 0, 0.12) * (1 - seg(u, 0.16, 0.4)), go = seg(u, 0.14, 0.95), q = u - 0.95, thump = q > 0 ? Math.exp(-q * 5) * Math.sin(q * 22) : 0; key.position.y = 0.64 - press * 0.09;
      beads.forEach((o, i) => { lines[i].getPoint(go, p); p.y = Math.max(p.y, 0.115); o.position.copy(p); o.scale.setScalar(Math.max(0.001, seg(u, 0.1, 0.2) * (1 - seg(u, 0.88, 0.97)))); });
      for (const [o, m, d] of [[A, mA, 1], [B, mB, -1]]) { o.scale.set(1 - thump * 0.03, 1 + thump * 0.06, 1 - thump * 0.03); m.rotation.z = d * (0.32 + thump * 0.22); } knobs[0].rotation.z = -t * 0.35; knobs[1].rotation.z = Math.sin(t * 0.8) * 0.9;
      // One mark further with every signal.
      wheel.rotation.z = -(n % 12 + K.ease.back(clamp((u - 0.95) / 0.3))) / 12 * TAU;
    } };
  }

  /* ---------- sent, one at a time ---------- */
  /** Two belts, one behind the other: parcels wait on the first; a barrier lets one at a time on to the second, that runs to the charger. */
  async function lane({ shadow, rest, miniCharger }) {
    const g = new THREE.Group(), rail = new THREE.Group(), FLOOR = 0.15, ROLL = 0.13, MID = FLOOR + 0.005 + ROLL, TOP = MID + ROLL, DEEP = 0.27, felt = vinyl('#2B2E38'), GATE = -0.73;
    const belts = [[-3.14, -0.8], [-0.66, 1.86]].map(([x0, x1]) => ({ a: x0 + ROLL, run: x1 - x0 - 2 * ROLL, len: 2 * (x1 - x0 - 2 * ROLL) + TAU * ROLL }));
    rail.add(tray(6.6, 1.24, 0.12, 0.4, 0.05, white, { at: [0, 0.09, 0.04] }), tray(6.36, 1.0, 0.06, 0.34, 0.02, rubber, { at: [0, 0.02, 0.04] }));
    // The barrier's foot holds the arm between two cheeks.
    rail.add(tray(0.42, 0.28, 0.05, 0.09, 0.02, cobalt, { at: [GATE, FLOOR + 0.015, -0.44] })); for (const d of [-1, 1]) { const k = pebble(0.2, 0.7, 0.055, 0.1, 0.02, white, { at: [GATE + d * 0.105, FLOOR + 0.32, -0.44] }); k.rotation.y = Math.PI / 2; const cap = puck(0.088, 0.06, 0.025, cobalt, { seg: 24, at: [GATE + d * 0.14, 0.72, -0.44] }); cap.rotation.z = Math.PI / 2; rail.add(k, cap); }
    for (const { a, run } of belts) {
      const w = run + 2 * ROLL, x = a + run / 2; rail.add(mesh(skin(roundOutline(w - 0.03, 2 * ROLL - 0.03, ROLL - 0.015, 8), [[0, -DEEP, 0, -1], [0.015, -DEEP + 0.012, 1, 0], [0.015, DEEP - 0.012, 1, 0], [0, DEEP, 0, 1]], false, false), felt, { at: [x, MID, 0] }));
      for (const d of [-1, 1]) rail.add(pebble(w - 0.05, 2 * ROLL - 0.05, 0.05, ROLL - 0.026, 0.016, white, { at: [x, MID, d * (DEEP + 0.005)] }));
    }
    await rest();
    // The arm lies along y from its hinge. Its stripes are cut on the slant, all the way round.
    const arm = new THREE.Group(), section = roundOutline(0.13, 0.085, 0.032, 3), bar = (y0, y1, m, end) => { const rows = end ? [[y0, 1, 0.34], [y1 - 0.03, 1, 0], [y1 - 0.009, 0.93, 0], [y1, 0.7, 0], [y1, 0.001, 0]] : [[y0, 1, y0 < 0 ? 0 : 0.34], [y1, 1, 0.34]]; return mesh(net(rows.length - 1, section.length, (i, j) => { const [x, z] = section[j], [y, k, lean] = rows[i]; return [x * k, y + x * lean * 1.6, -z * k]; }), m); };
    const STRIPE = 0.165; for (let i = 0; i < 6; i++) arm.add(bar(i ? 0.13 + i * STRIPE : -0.14, 0.13 + (i + 1) * STRIPE, i % 2 ? persimmon : white, i === 5)); arm.add(K.box(0.2, 0.2, 0.19, 0.05, cobalt, { at: [0, -0.2, 0] }));
    const boom = bake(arm); boom.position.set(GATE, 0.72, -0.44);
    const ch = miniCharger(); ch.position.set(2.62, 0.13, -0.02); ch.rotation.y = -0.5; ch.scale.setScalar(1.16);
    const out = Array.from({ length: 4 }, (_, i) => parcel(BUTTER, C.ink, i % 2 === 0)), back = parcel(COBALT, C.white); out.forEach((o) => o.scale.setScalar(1.35)); back.scale.setScalar(1.35); await rest();
    const scr = K.canvasTex(224, 500, (c2, w, h) => { c2.fillStyle = BUTTER; c2.fillRect(0, 0, w, h); c2.fillStyle = C.ink; c2.beginPath(); c2.arc(w / 2, 200, 66, 0, 7); c2.fill(); c2.fillStyle = BUTTER; for (let i = -1; i < 2; i++) { c2.beginPath(); c2.arc(w / 2 + i * 30, 200, 10, 0, 7); c2.fill(); } c2.fillStyle = C.ink; c2.textAlign = 'center'; c2.font = `400 46px ${K.FONT.display}`; c2.fillText('Sent', w / 2, 350); });
    const mob = K.phone({ screen: scr, color: BUTTER, frame: '#F2B01C' }), stand = new THREE.Group(); mob.scale.setScalar(0.86); mob.position.set(-2.36, 1.28, -1.08); mob.rotation.set(-0.1, 0.3, 0); stand.add(tray(1.25, 0.72, 0.3, 0.2, 0.08, cobalt, { at: [-2.36, 0.18, -1.06], rot: [0, 0.3, 0] }), tray(1.1, 0.6, 0.06, 0.16, 0.02, rubber, { at: [-2.36, 0.02, -1.06], rot: [0, 0.3, 0] }));
    // What runs: slats round both belts, and a cap with a mark on every roller.
    const slats = belts.map(({ len }) => Math.round(len / 0.25)), many = (o, n) => { const { geometry, material } = o.children[0] ?? o, m = new THREE.InstancedMesh(geometry, material, n); m.castShadow = false; m.receiveShadow = true; return m; }, d = new THREE.Object3D();
    const slat = many(K.box(0.05, 0.026, 2 * DEEP - 0.03, 0.01, vinyl('#4C5160'), { seg: 1 }), slats[0] + slats[1]), roller = many(bake(G(faceZ(puck(0.082, 0.05, 0.018, cobalt, { seg: 24 })), pebble(0.03, 0.11, 0.03, 0.014, 0.008, white, { lo: true, at: [0, 0, 0.02] }))), 4);
    const turnOver = (k, dist) => {
      const { a, run, len } = belts[k], n = slats[k], from = k * slats[0];
      for (let i = 0; i < n; i++) { let s = (((dist + i * len / n) % len) + len) % len, q; const arc = Math.PI * ROLL; if (s < run) { d.position.set(a + s, TOP, 0); q = 0; } else if ((s -= run) < arc) { q = s / ROLL; d.position.set(a + run + Math.sin(q) * ROLL, MID + Math.cos(q) * ROLL, 0); } else if ((s -= arc) < run) { q = Math.PI; d.position.set(a + run - s, MID - ROLL, 0); } else { q = Math.PI + (s - run) / ROLL; d.position.set(a + Math.sin(q) * ROLL, MID + Math.cos(q) * ROLL, 0); } d.rotation.z = -q; d.updateMatrix(); slat.setMatrixAt(from + i, d.matrix); }
      for (let i = 0; i < 2; i++) { d.position.set(a + i * run, MID, DEEP + 0.035); d.rotation.z = -dist / ROLL - i * 0.7; d.updateMatrix(); roller.setMatrixAt(k * 2 + i, d.matrix); }
      slat.instanceMatrix.needsUpdate = roller.instanceMatrix.needsUpdate = true;
    }; turnOver(0, 0); turnOver(1, 0);
    g.add(bake(rail, { cast: false }), bake(stand, { cast: false }), slat, roller, mob, boom, ch, ...out, back, shadow(6.5, 1.7, 0.5, '#000'));
    const seg = (u, a, b) => smooth((u - a) / (b - a)), Y = TOP + 0.012 + 0.189, slot = (i) => -1.12 - i * 0.58, END = 1.8, STOP = -0.36, c = new THREE.Color(), idle = new THREE.Color('#7CC4FF'), busy = new THREE.Color(BUTTER);
    return { g, w: 6.6, h: 2.9, cy: 1.05, rx: 0.32, ry: -0.3, still: 0.95, tick(t) {
      const n = Math.floor(t / 4.4), u = t - n * 4.4, go = seg(u, 0.25, 1.6), open = seg(u, 0, 0.3) * (1 - seg(u, 0.75, 1.05)), r = seg(u, 2.3, 3.7); boom.rotation.x = lerp(1.5, 0.12, open);
      // The first belt moves up while all on it are in the air; the second goes with what lies on it.
      turnOver(0, 0.58 * (n + seg(u, 0.88, 1.1))); turnOver(1, (END - slot(0)) * (n + go) - (END - STOP) * (n + r));
      // Who has been sent joins the queue again at its end.
      const first = out[n % 4]; first.position.set(lerp(slot(0), END, go), Y, 0); first.scale.setScalar(1.35 * Math.max(0.001, 1 - seg(u, 1.45, 1.62))); first.visible = u < 1.62;
      for (let i = 1; i < 4; i++) { const o = out[(n + i) % 4], hop = seg(u, 0.55 + i * 0.12, 0.95 + i * 0.12); o.visible = true; o.position.set(slot(i - hop), Y + Math.sin(Math.PI * hop) * 0.12, 0); o.scale.setScalar(i === 3 ? 1.35 * Math.max(0.001, seg(u, 0.05, 0.45)) : 1.35); }
      back.visible = u > 2.2 && u < 3.95; back.position.set(lerp(END, STOP, r), Y, 0); back.scale.setScalar(1.35 * Math.max(0.001, seg(u, 2.2, 2.4) * (1 - seg(u, 3.75, 3.95))));
      ch.lamp.color.copy(c.copy(idle)).lerp(busy, seg(u, 1.5, 1.65) * (1 - seg(u, 2.6, 3.2)));
    } };
  }

  return { cable, parcel, radios, lane, boot, outlet, OUT };
}
