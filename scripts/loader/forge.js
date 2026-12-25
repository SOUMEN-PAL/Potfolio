// More tools for the kit (stage/kit.js): what it lacks for pieces that are looked at from close by.
export function tools(kit) {
  const { THREE, mesh, mat, rrect, lerp, clamp } = kit, V2 = THREE.Vector2, V3 = THREE.Vector3, TAU = Math.PI * 2;
  const G = (...kids) => { const g = new THREE.Group(); const l = kids.flat().filter(Boolean); if (l.length) g.add(...l); return g; };
  const named = (name, ...kids) => { const g = G(...kids); g.name = name; return g; };

  /** Weighted normals: faces that meet at less than `crease` share one, big faces count for more. A bevel then reads as moulded. */
  function softEdges(g, crease = 0.72) {
    if (g.index) g = g.toNonIndexed();
    g.computeBoundingSphere();
    const p = g.attributes.position.array, faces = p.length / 9, least = Math.cos(crease),
      round = 2e4 / Math.max(1e-6, g.boundingSphere.radius);
    // of each face: a vector that stands on it, as long as twice the face is large, and its length
    const across = new Float64Array(faces * 4);
    const meeting = new Map(), corners = [];        // the faces that meet in a point; of each corner of each face, those of its point
    for (let f = 0; f < faces; f++) {
      const i = f * 9, [ax, ay, az, bx, by, bz] = [3, 4, 5, 6, 7, 8].map((k) => p[i + k] - p[i + k % 3]);
      const x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx;
      across.set([x, y, z, Math.hypot(x, y, z) || 1e-12], f * 4);
      for (let c = 0; c < 3; c++) {
        const point = [0, 1, 2].map((k) => Math.round(p[i + c * 3 + k] * round)).join();
        if (!meeting.has(point)) meeting.set(point, []);
        meeting.get(point).push(f);
        corners.push(meeting.get(point));
      }
    }
    const normals = new Float32Array(p.length), of = (f) => across.subarray(f * 4, f * 4 + 4);
    corners.forEach((around, corner) => {
      const [nx, ny, nz, size] = of(Math.floor(corner / 3)); let x = 0, y = 0, z = 0;
      for (const f of around) {
        const [mx, my, mz, other] = of(f);
        if ((nx * mx + ny * my + nz * mz) / (size * other) > least) { x += mx; y += my; z += mz; }
      }
      const length = Math.hypot(x, y, z) || 1;
      normals.set([x / length, y / length, z / length], corner * 3);
    });
    g.setAttribute('normal', new THREE.BufferAttribute(normals, 3));
    return g;
  }

  /**
   * Rounds the corners of a profile [[x, y], …]. Either side of every bend it adds a point, so flat stays flat and only the bend is round.
   */
  function soften(pts, e = 0.04, n = 5, closed = false) {
    const m = pts.length, o = closed ? [] : [pts[0]];
    for (let i = closed ? 0 : 1; i < (closed ? m : m - 1); i++) {
      const a = pts[(i + m - 1) % m], b = pts[i], c = pts[(i + 1) % m], E = b[2] ?? e, la = Math.hypot(a[0] - b[0], a[1] - b[1]),
        lc = Math.hypot(c[0] - b[0], c[1] - b[1]), r = Math.min(E, la / 2.2, lc / 2.2);
      const turn = Math.abs(((Math.atan2(c[1] - b[1], c[0] - b[0]) - Math.atan2(b[1] - a[1], b[0] - a[0]) + Math.PI * 3) % TAU) - Math.PI);
      if (turn < 0.12 || E <= 0) { o.push([b[0], b[1]]); continue; }
      const P = (q, l, k) => [b[0] + (q[0] - b[0]) / l * k, b[1] + (q[1] - b[1]) / l * k], p = P(a, la, r), q = P(c, lc, r);
      o.push(P(a, la, r * 1.06));
      for (let k = 0; k <= n; k++) {
        const t = k / n, u = 1 - t;
        o.push([u * u * p[0] + 2 * u * t * b[0] + t * t * q[0], u * u * p[1] + 2 * u * t * b[1] + t * t * q[1]]);
      }
      o.push(P(c, lc, r * 1.06));
    }
    if (!closed) o.push(pts.at(-1)); return o;
  }
  /**
   * A turned part from its profile [[radius, y, corner?], …], drawn from the bottom of the axis up to its top (or as a closed ring).
   * smooth: runs a curve of so many points through it. inside: it faces in.
   */
  function turned(pts, material, { e = 0.04, seg = 72, closed = false, inside = false, n, smooth = 0, ...o } = {}) {
    let p = smooth
      ? new THREE.SplineCurve(pts.map(([x, y]) => new V2(x, y))).getPoints(smooth).map((v) => [Math.max(0, v.x), v.y])
      : soften(pts, e, n, closed);
    if (closed) p = [...p, p[0]];
    let s = 0;
    const ring = closed ? p : [...p, [0, p.at(-1)[1]], [0, p[0][1]]];
    for (let i = 0; i < ring.length; i++) { const [x0, y0] = ring[i], [x1, y1] = ring[(i + 1) % ring.length]; s += x0 * y1 - x1 * y0; }
    if ((s < 0) !== inside) p = p.slice().reverse();
    return mesh(new THREE.LatheGeometry(p.map(([x, y]) => new V2(Math.max(0, x), y)), seg), material, o);
  }
  /**
   * Extrudes an outline (a Shape, or points) to a thickness t, centred on z = 0, facing +z, its size measured outside
   * the bevel. grow makes it that much bigger all round.
   */
  function cut(shape, t, bevel, material, { holes = [], seg = 5, curve = 20, grow = 0, ...o } = {}) {
    const s = Array.isArray(shape) ? new THREE.Shape(shape.map((p) => new V2(...p))) : shape;
    for (const h of holes) s.holes.push(h);
    const b = Math.min(bevel, t / 2.01), g = new THREE.ExtrudeGeometry(s, {
      depth: t - b * 2, bevelEnabled: true, bevelThickness: b, bevelSize: b, bevelOffset: grow - b, bevelSegments: seg, curveSegments: curve,
    });
    g.translate(0, 0, -(t - b * 2) / 2);
    return mesh(g, material, o);
  }
  /** The kit's plates with finer bevels: these are seen from close by. */
  const plate = (w, h, t, r, m, o = {}) => cut(rrect(w, h, r), t, o.bevel ?? Math.min(0.03, t * 0.4), m, o);
  const slab = (w, d, t, r, m, o = {}) => { const p = plate(w, d, t, r, m, o); p.geometry.rotateX(-Math.PI / 2); return p; };
  const brick = (w, h, d, r, m, o = {}) => kit.box(w, h, d, r, m, { seg: 5, ...o });
  const drum = (r, h, e, m, o = {}) => kit.puck(r, h, e, m, { seg: 72, ...o });
  const hoop = (R, r, m, o = {}) => mesh(new THREE.TorusGeometry(R, r, o.sides ?? 16, o.seg ?? 72, o.arc ?? TAU), m, o);

  /** A coil of wire standing on y = 0, h tall. The ends lie flat, like a ground spring's. */
  function coil(r, h, turns, wire, material, o = {}) {
    class Helix extends THREE.Curve {
      getPoint(t, p = new V3()) {
        const a = t * TAU * turns, flat = 0.75 / turns, u = clamp((t - flat) / (1 - 2 * flat));
        return p.set(Math.cos(a) * r, wire + (h - wire * 2) * u, Math.sin(a) * r);
      }
    }
    const g = new THREE.TubeGeometry(new Helix(), Math.round(turns * 40), wire, 14, false);
    return G(
      mesh(g, material, o),
      ...[0, 1].map((t) => {
        const p = new Helix().getPoint(t);
        return mesh(new THREE.SphereGeometry(wire, 14, 10), material, { ...o, at: [p.x, p.y, p.z] });
      })
    );
  }
  /** A pan-head screw facing +z, its slot turned by `turn`. */
  function screw(x, y, z, r = 0.05, { turn = 0.7, m = mat.metal('#C9CDD2'), rot } = {}) {
    const g = G(
      turned(
        [[0, -r * 0.5], [r, -r * 0.5, 0], [r, 0, r * 0.4], [r * 0.7, r * 0.34, r * 0.4], [0, r * 0.42]], m,
        { seg: 32, e: r * 0.3, rot: [Math.PI / 2, 0, 0] }
      ),
      brick(r * 1.4, r * 0.3, r * 0.12, r * 0.03, mat.rubber('#2B2D33'), { at: [0, 0, r * 0.355], rot: [0, 0, turn], cast: false })
    );
    g.position.set(x, y, z);
    if (rot) g.rotation.set(...rot);
    return g;
  }
  /** Outline of a gear, as a Shape. */
  function gearShape(n, r0, r1) {
    const pts = [];
    for (let i = 0; i < n; i++) {
      const a = (i / n) * TAU, w = TAU / n;
      for (const [k, r, round] of [[-0.31, r0, 0.32], [-0.17, r1, 0.42], [0.17, r1, 0.42], [0.31, r0, 0.32]]) {
        pts.push([Math.cos(a + k * w) * r, Math.sin(a + k * w) * r, (r1 - r0) * round]);
      }
    }
    return new THREE.Shape(soften(pts, 0.05, 5, true).map((p) => new V2(...p)));
  }

  /* ---------- one-piece soft toys: eggs and bars melted together, then skinned ---------- */
  const L3 = Math.hypot, blend = (a, b, k) => { const h = Math.max(k - Math.abs(a - b), 0) / k; return Math.min(a, b) - h * h * k * 0.25; };
  const egg = (x, y, z, cx, cy, cz, rx, ry, rz) => {
    x -= cx;
    y -= cy;
    z -= cz;
    const a = L3(x / rx, y / ry, z / rz), b = L3(x / rx / rx, y / ry / ry, z / rz / rz);
    return b < 1e-6 ? -Math.min(rx, ry, rz) : a * (a - 1) / b;
  };
  const rod = (x, y, z, ax, ay, az, bx, by, bz, r1, r2) => {
    const dx = bx - ax, dy = by - ay, dz = bz - az,
      t = clamp(((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / (dx * dx + dy * dy + dz * dz));
    return L3(x - ax - dx * t, y - ay - dy * t, z - az - dz * t) - lerp(r1, r2, t);
  };
  /** Skins the distance field f between the corners lo and hi, with squares s wide, and pulls every point onto the true surface. */
  function melt(f, lo, hi, s) {
    const [nx, ny, nz] = lo.map((a, i) => Math.ceil((hi[i] - a) / s) + 1), D = new Float32Array(nx * ny * nz),
      id = new Int32Array(D.length).fill(-1), P = [], I = [], ix = (i, j, k) => i + nx * (j + ny * k), Q = 4, far = Q * s * 1.9;
    for (let c = 0; c < nz; c += Q) for (let b = 0; b < ny; b += Q) for (let a = 0; a < nx; a += Q) {
      const d = f(lo[0] + (a + 1.5) * s, lo[1] + (b + 1.5) * s, lo[2] + (c + 1.5) * s), skip = Math.abs(d) > far;
      for (let k = c; k < Math.min(c + Q, nz); k++) for (let j = b; j < Math.min(b + Q, ny); j++) for (let i = a; i < Math.min(a + Q, nx); i++) {
        D[ix(i, j, k)] = skip ? d : f(lo[0] + i * s, lo[1] + j * s, lo[2] + k * s);
      }
    }
    for (let k = 0; k < nz - 1; k++) for (let j = 0; j < ny - 1; j++) for (let i = 0; i < nx - 1; i++) {
      let n = 0, x = 0, y = 0, z = 0;
      const cross = (a, b, c, u, v, w) => {
        const p = D[ix(i + a, j + b, k + c)], q = D[ix(i + a + u, j + b + v, k + c + w)];
        if (p < 0 === q < 0) return;
        const t = p / (p - q);
        x += a + u * t;
        y += b + v * t;
        z += c + w * t;
        n++;
      };
      for (let a = 0; a < 2; a++) for (let b = 0; b < 2; b++) {
        cross(0, a, b, 1, 0, 0);
        cross(a, 0, b, 0, 1, 0);
        cross(a, b, 0, 0, 0, 1);
      }
      if (n) {
        id[ix(i, j, k)] = P.length / 3;
        P.push(lo[0] + (i + x / n) * s, lo[1] + (j + y / n) * s, lo[2] + (k + z / n) * s);
      }
    }
    const quad = (a, b, c, d, flip) => (flip ? I.push(a, c, b, a, d, c) : I.push(a, b, c, a, c, d));
    for (let k = 1; k < nz - 1; k++) for (let j = 1; j < ny - 1; j++) for (let i = 1; i < nx - 1; i++) {
      const o = D[ix(i, j, k)] < 0, v = (a, b, c) => id[ix(i - a, j - b, k - c)];
      if (o !== D[ix(i + 1, j, k)] < 0) quad(v(0, 1, 1), v(0, 0, 1), v(0, 0, 0), v(0, 1, 0), !o);
      if (o !== D[ix(i, j + 1, k)] < 0) quad(v(1, 0, 1), v(1, 0, 0), v(0, 0, 0), v(0, 0, 1), !o);
      if (o !== D[ix(i, j, k + 1)] < 0) quad(v(1, 1, 0), v(0, 1, 0), v(0, 0, 0), v(1, 0, 0), !o);
    }
    const N = new Float32Array(P.length), e = s * 0.12;
    for (let i = 0; i < P.length; i += 3) for (let r = 0; r < 3; r++) {
      const [x, y, z] = [P[i], P[i + 1], P[i + 2]], a = f(x + e, y, z) - f(x - e, y, z), b = f(x, y + e, z) - f(x, y - e, z),
        c = f(x, y, z + e) - f(x, y, z - e), l = L3(a, b, c) || 1, d = r < 2 ? f(x, y, z) * 0.95 : 0;
      N[i] = a / l;
      N[i + 1] = b / l;
      N[i + 2] = c / l;
      P[i] -= N[i] * d;
      P[i + 1] -= N[i + 1] * d;
      P[i + 2] -= N[i + 2] * d;
    }
    const g = new THREE.BufferGeometry();
    g.setAttribute('position', new THREE.Float32BufferAttribute(P, 3));
    g.setAttribute('normal', new THREE.BufferAttribute(N, 3));
    g.setIndex(I);
    return g;
  }

  /**
   * Finishes a part: `scale` brings the model to the common measure (1 unit = 1em, Pip is 1.2 across), pivots are [x, y, z] in the
   * model, or [x, y, z, child] in a child that moves, and pose(o) puts the moving pieces where a shot wants them.
   */
  function part(model, { scale = 1, pivots = {}, pose } = {}) {
    const g = G(model);
    model.scale.multiplyScalar(scale);
    g.userData = { pivots, pose, body: model };
    return g;
  }
  return { G, named, softEdges, soften, turned, cut, plate, slab, brick, drum, hoop, coil, screw, gearShape, blend, egg, rod, melt, part };
}
