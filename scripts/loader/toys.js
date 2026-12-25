// The toys that stand round the phone.
// Measure: 1 unit = 1em, the floor is y = 0, the origin is the middle of the foot, z comes towards us.
const PI = Math.PI, FLAT = [PI / 2, 0, 0], UP = [-PI / 2, 0, 0];

/* ---------- the duck ---------- */
let skin, bill, jaw, pan, balloon;
/** eyes: 'pop' | 'shut' (or dots), open: his bill, 0 to 1. Named bits: duck; or, squeezed: pan (what is between the layers), head. */
export function duck(K, { eyes: look, open = 0, squeezed }) {
  const { THREE, C, mat, mesh, ball, named, G, egg, rod, blend, melt } = K;
  const rubber = new THREE.MeshPhysicalMaterial({ color: '#FFC814', roughness: 0.34, clearcoat: 0.75, clearcoatRoughness: 0.14 }),
    beak = mat.plastic('#FF6A2C', { roughness: 0.32 });
  const dark = mat.plastic('#101116', { roughness: 0.12, clearcoat: 1 }), white = mat.plastic('#FFFFFF', { roughness: 0.2, clearcoat: 1 });
  const eyes = named('eyes');
  /** An eye on the skin at x, y, z, looking along dx, dy, dz. */
  const eye = (x, y, z, dx, dy, dz, s = 1, squint = 0) => {
    const e = G(), q = new THREE.Vector3(x, y, z);
    e.position.copy(q);
    e.lookAt(q.clone().add(new THREE.Vector3(dx, dy, dz)));
    e.scale.setScalar(s);
    if (look === 'shut') { // squeezed tight: > <
      const side = x > 0 ? 1 : -1;
      for (const k of [-1, 1]) e.add(
        K.tube(
          [[side * 0.36, k * 0.3 + 0.02, 0.1], [side * 0.08, k * 0.13, 0.24], [side * -0.24, 0, 0.27]], 0.085, dark,
          { seg: 24, cast: false }
        ),
        ball(0.085, dark, { at: [side * 0.36, k * 0.3 + 0.02, 0.1], cast: false }),
        ball(0.085, dark, { at: [side * -0.24, 0, 0.27], cast: false })
      );
    } else if (look === 'pop') {
      const b = ball(0.42, white, { seg: 48 });
      b.scale.set(0.94, 1.12, 0.82);
      const p = ball(0.17, dark, { cast: false, seg: 40, at: [squint * 0.13, 0.02, 0.3] });
      p.scale.set(0.9, 1, 0.5);
      const w = ball(0.05, mat.glow('#ffffff'), { cast: false, receive: false, at: [squint * 0.13 + 0.05, 0.09, 0.375], seg: 16 });
      e.add(b, p, w);
    } else {
      const b = ball(0.25, dark, { cast: false, seg: 48 });
      b.scale.set(0.82, 1.14, 0.5);
      const w = ball(0.07, mat.glow('#ffffff'), { cast: false, receive: false, at: [0.05, 0.13, 0.105], seg: 20 });
      w.scale.set(1, 1.15, 0.5);
      e.add(b, w);
    }
    eyes.add(e);
  };
  let g;
  if (squeezed) {
    // All the air has gone into his head, which is out in front of the rim. The rest is a pancake.
    pan ??= melt(
      (x, y, z) => {
        let d = egg(x, y, z, 0, 0, -0.9, 2.1, 0.62, 1.9);
        d = blend(d, egg(x, y, z, 0, 0, 0.7, 1.1, 0.6, 1.2), 0.5);
        return d;
      },
      [-2.3, -0.8, -3], [2.3, 0.8, 2.1], 0.07
    );
    balloon ??= melt(
      (x, y, z) => {
        x = Math.abs(x);
        let d = egg(x, y, z, 0, 0.12, 2.0, 1.62, 1.22, 1.16);
        d = blend(d, egg(x, y, z, 0.86, -0.3, 2.42, 0.86, 0.78, 0.74), 0.4);
        d = blend(d, rod(x, y, z, 0, 1.2, 1.7, 0, 1.56, 1.4, 0.2, 0.11), 0.2);
        return d;
      },
      [-2, -1.4, 0.7], [2, 1.9, 3.5], 0.062
    );
    // Lips: everything that is squeezed ends in a pout.
    jaw ??= melt(
      (x, y, z) => {
        x = Math.abs(x);
        let d = egg(x, y - x * x * -0.1, z, 0, -0.18, 3.18, 0.62, 0.24, 0.46);
        d = blend(d, egg(x, y, z, 0.2, -0.12, 3.26, 0.34, 0.23, 0.42), 0.12);
        let l = egg(x, y - x * x * 0.12, z, 0, -0.56, 3.14, 0.52, 0.22, 0.42);
        return blend(d, l, 0.05);
      },
      [-0.9, -1, 2.6], [0.9, 0.3, 3.8], 0.036
    );
    for (const s of [-1, 1]) eye(s * 0.6, 0.62, 2.72, s * 0.1, 0.24, 1, 1.16, -s);
    g = G(named('pan', mesh(pan.clone(), rubber)), named('head', mesh(balloon.clone(), rubber), mesh(jaw.clone(), beak), eyes));
  } else {
    skin ??= melt((x, y, z) => {
      x = Math.abs(x);
      let d = egg(x, y, z, 0, 1.04, -0.2, 1.4, 1.1, 1.72);
      d = blend(d, egg(x, y, z, 0, 1.16, 0.62, 1.16, 1.02, 1.04), 0.5);
      d = blend(d, rod(x, y, z, 0, 1.42, -1.3, 0, 2.2, -2.0, 0.56, 0.16), 0.42);    // a small tail, turned up
      d = blend(d, rod(x, y, z, 0, 1.7, 0.5, 0, 2.3, 0.56, 0.8, 0.8), 0.4);
      d = blend(d, egg(x, y, z, 0, 3.08, 0.56, 1.24, 1.14, 1.2), 0.26);
      d = blend(d, egg(x, y, z, 0.52, 2.74, 1.1, 0.52, 0.46, 0.5), 0.34);
      d = blend(d, rod(x, y, z, 0, 4.1, 0.5, 0, 4.42, 0.2, 0.16, 0.09), 0.22);
      // the wing: one drop, tucked in
      let w = egg(x, y, z, 1.2, 1.26, -0.05, 0.32, 0.56, 0.8);
      w = blend(w, rod(x, y, z, 1.22, 1.3, -0.4, 1.06, 1.44, -1.2, 0.4, 0.15), 0.3);
      d = blend(d, w, 0.06);
      const f = 0.05 - y, h = Math.max(0.3 - Math.abs(d - f), 0) / 0.3;
      return Math.max(d, f) + h * h * 0.3 * 0.25;
    }, [-1.92, -0.08, -2.5], [1.92, 4.72, 2.1], 0.06);
    const lift = (x, z) => Math.max(0, z - 1.5) ** 2 * 0.34 - x * x * 0.16;
    bill ??= melt(
      (x, y, z) => {
        x = Math.abs(x);
        let d = egg(x, y - lift(x, z), z, 0, 2.9, 1.62, 0.7, 0.21, 0.78);
        return blend(d, egg(x, y, z, 0, 2.98, 1.45, 0.42, 0.27, 0.5), 0.26);
      },
      [-0.9, 2.4, 0.8], [0.9, 3.6, 2.6], 0.036
    );
    const under = melt(
      (x, y, z) => {
        x = Math.abs(x);
        return egg(x, y - lift(x, z) * 0.7 + open * (0.2 + (z - 1.1) * 0.42), z, 0, 2.6, 1.55, 0.56, 0.16, 0.66);
      },
      [-0.8, 1.4, 0.7], [0.8, 3.2, 2.5], 0.036
    );
    for (const s of [-1, 1]) look === 'pop' ? eye(s * 0.5, 3.52, 1.46, s * 0.22, 0.2, 1) : eye(s * 0.58, 3.4, 1.5, s * 0.46, 0.2, 1);
    g = named('duck', mesh(skin.clone(), rubber), mesh(bill.clone(), beak), mesh(under, beak), eyes);
    if (open) {
      const mouth = ball(0.5, mat.matte('#8A1F12'), { at: [0, 2.6, 1.46], cast: false });
      mouth.scale.set(1.0, 0.62, 0.92);
      g.add(mouth);
    }
    for (const s of [-1, 1]) {
      const n = ball(0.045, mat.plastic('#A93318'), { at: [s * 0.14, 3.2, 1.76], cast: false });
      n.scale.set(0.8, 0.5, 1.4);
      g.add(n);
    }
  }
  return K.part(g, { scale: 0.42 });
}

/* ---------- the padlock ---------- */
const LEG = 0.4, LID = 1.22;
/** Named bits: body, shackle. */
export function lock(K) {
  const { C, mat, plate, slab, drum, brick, tube, ball, hoop, named, G, turned, screw } = K, ink = mat.plastic(C.ink),
    white = mat.plastic(C.white),
    steel = mat.plastic('#D3DAE6', { metalness: 0.45, roughness: 0.2, clearcoat: 1, clearcoatRoughness: 0.08 });
  const arc = [[LEG, LID - 0.5, 0], [LEG, LID - 0.2, 0], [LEG, LID + 0.1, 0], [LEG, LID + 0.3, 0]];
  for (let i = 0; i <= 14; i++) {
    const t = (i / 14) * PI;
    arc.push([Math.cos(t) * LEG, LID + 0.52 + Math.sin(t) * 0.42, 0]);
  }
  arc.push([-LEG, LID + 0.3, 0], [-LEG, LID + 0.1, 0], [-LEG, LID - 0.12, 0]);
  const bow = named(
    'shackle', tube(arc, 0.135, steel, { seg: 160 }), ball(0.135, steel, { at: [-LEG, LID - 0.12, 0] }),
    hoop(0.128, 0.014, mat.metal('#8D9297'), { at: [-LEG, LID - 0.02, 0], rot: UP })
  );
  // Two thick shells, a gasket between them, four screws, a brass plate.
  const h = LID - 0.02, y = h / 2 + 0.02,
    body = named(
      'body', plate(1.5, h, 0.46, 0.3, white, { at: [0, y, 0.26], bevel: 0.14, seg: 9 }),
      plate(1.5, h, 0.46, 0.3, mat.plastic('#D9DEF0'), { at: [0, y, -0.26], bevel: 0.14, seg: 9 }),
      plate(1.42, h - 0.08, 0.12, 0.27, ink, { at: [0, y, 0], bevel: 0.03 })
    );
  const f = 0.5;
  body.add(
    drum(0.33, 0.09, 0.035, mat.plastic(C.butter), { at: [0, y - 0.02, f], rot: FLAT }),
    drum(0.108, 0.05, 0.014, ink, { at: [0, y + 0.06, f + 0.035], rot: FLAT }),
    brick(0.095, 0.26, 0.05, 0.02, ink, { at: [0, y - 0.09, f + 0.035] })
  );
  for (const s of [-1, 1]) {
    body.add(
      turned([[0.142, -0.1], [0.142, 0.085], [0.25, 0.085], [0.25, -0.1]], ink, { e: 0.04, closed: true, at: [s * LEG, LID, 0] }),
      drum(0.15, 0.02, 0.004, mat.matte('#07080A'), { at: [s * LEG, LID + 0.02, 0] })
    );
    for (const v of [0.2, h - 0.16]) body.add(screw(s * 0.55, v, f - 0.02, 0.062, { turn: s + v }));
  }
  return K.part(G(bow, body), { pivots: { long: [LEG, LID + 0.085, 0], short: [-LEG, LID + 0.085, 0] } });
}

/* ---------- the bell, on a stand of its own so that one sees it ring ---------- */
const HANG = 2.42;
/** Named bits: stand, bell, clapper. All three hang from the same point, HANG above the floor. */
export function bell(K) {
  const { C, mat, turned, hoop, ball, cyl, tube, named, G, slab, drum, screw } = K, m = mat.plastic('#FFA9C6'), ink = mat.plastic(C.ink),
    white = mat.plastic(C.white), brass = mat.plastic(C.butter), s = 1.52;
  const shell = turned(
    [
      [0.335, -0.27], [0.345, -0.305], [0.385, -0.325], [0.43, -0.29], [0.41, -0.225], [0.335, -0.13], [0.295, 0], [0.272, 0.16],
      [0.22, 0.3], [0.11, 0.375], [0.001, 0.39],
    ].map(([r, y]) => [r * s, y * s]),
    m, { smooth: 72 }
  );
  const bellP = named(
    'bell', shell, hoop(0.352 * s, 0.03, white, { at: [0, -0.15 * s, 0], rot: UP }),
    hoop(0.281 * s, 0.026, white, { at: [0, 0.13 * s, 0], rot: UP }),
    turned([[0, 0.36 * s], [0.17, 0.36 * s], [0.17, 0.44 * s], [0, 0.44 * s]], ink, { e: 0.04 }),
    drum(0.07, 0.3, 0.02, ink, { at: [0, 0.5 * s, 0] })
  );
  const lining = turned(
    [
      [0.001, 0.33], [0.1, 0.32], [0.18, 0.26], [0.225, 0.14], [0.245, -0.01], [0.28, -0.14], [0.336, -0.272],
    ].map(([r, y]) => [r * s, y * s]),
    mat.matte('#A84A70'), { smooth: 48, inside: true, cast: false }
  );
  bellP.add(lining);
  const clapper = named(
    'clapper', ball(0.215, brass, { at: [0, -1.06, 0], seg: 48 }), hoop(0.212, 0.022, ink, { at: [0, -1.06, 0], rot: UP }),
    cyl(0.04, 0.04, 1.2, ink, { at: [0, -0.4, 0], seg: 20 })
  );
  for (const p of [bellP, clapper]) p.position.y = HANG - 0.55 * s;
  // The stand: two feet, a fat hoop, a bolt at the top.
  const W = 0.98, mid = HANG + 0.1 - W, arc = [0.1, 0.5, 1].map((y) => [W, y, 0]);
  for (let i = 0; i <= 16; i++) {
    const t = (i / 16) * PI;
    arc.push([Math.cos(t) * W, mid + Math.sin(t) * W, 0]);
  }
  arc.push(...[1, 0.5, 0.1].map((y) => [-W, y, 0]));
  const stand = named(
    'stand', tube(arc, 0.13, white, { seg: 200 }), drum(0.21, 0.42, 0.07, ink, { at: [0, HANG + 0.1, 0], rot: [0, 0, PI / 2] })
  );
  for (const k of [-1, 1]) stand.add(
    slab(0.46, 0.98, 0.2, 0.2, ink, { at: [k * W, 0.1, 0], bevel: 0.07 }),
    turned([[0, 0.18], [0.2, 0.18], [0.2, 0.34], [0, 0.34]], white, { e: 0.05, at: [k * W, 0, 0] }),
    ...[-0.33, 0.33].map((z) => screw(k * W, 0.2, z, 0.055, { turn: z * 5, rot: UP }))
  );
  return K.part(G(stand, clapper, bellP), { pivots: { hinge: [0, HANG, 0] } });
}

/* ---------- the gear ---------- */
export const RIM = 1.12, FAT = 0.46;
/** Eight fat teeth and eight holes: it looks the same again after 45 degrees. It lies face up; lift: 90 stands it on its rim. */
export function gear(K) {
  const { C, mat, cut, gearShape, drum, turned, named, G, screw } = K, lilac = mat.plastic('#C9B6FF'), deep = mat.plastic('#9A80EE'),
    white = mat.plastic(C.white);
  const ring = gearShape(8, 0.86, RIM), inner = new K.THREE.Path();
  inner.absarc(0, 0, 0.66, 0, PI * 2, true);
  ring.holes.push(inner);
  const web = new K.THREE.Shape();
  web.absarc(0, 0, 0.7, 0, PI * 2, false);
  for (let i = 0; i < 8; i++) {
    const a = (i + 0.5) * PI / 4, h = new K.THREE.Path();
    h.absarc(Math.cos(a) * 0.47, Math.sin(a) * 0.47, 0.098, 0, PI * 2, true);
    web.holes.push(h);
  }
  const wheel = G(cut(ring, FAT, 0.085, lilac, { seg: 8, curve: 40 }), cut(web, FAT * 0.56, 0.03, deep, { seg: 5, curve: 48 }));
  for (const s of [1, -1]) {
    const side = G(
      turned([[0, 0], [0.3, 0], [0.3, 0.2], [0, 0.2]], white, { e: 0.06, rot: FLAT, at: [0, 0, 0.05] }),
      drum(0.17, 0.1, 0.045, mat.plastic(C.ink), { at: [0, 0, 0.27], rot: FLAT })
    );
    if (s < 0) side.rotation.y = PI;
    wheel.add(side);
  }
  const stand = G(wheel);
  return K.part(G(stand), {
    pose({ spin = 0, lift = 0 }) {
      wheel.rotation.z = -spin * PI / 180;
      stand.rotation.x = (lift - 90) * PI / 180;
    },
  });
}

/* ---------- the Bluetooth sign, on a foot ---------- */
/** Named bits: sign, foot. */
export function rune(K) {
  // The strokes' half width, their slope, and the scale: all corners follow from those.
  const h = 0.8, a = 0.673, b = 0.74, k = 0.083, rx = (b * 10 + 2 * h) / (2 * a), nx = h / a, sy = (h * a + h) / b, top = 10 + h * 1.15,
    tx = (b * 10 + h - b * top) / a, cx = h * a, cy = h * b, hx = (b * 10 - 2 * h) / (2 * a), hy = (b * 10 - h - a * h) / b,
    S = (l) => l.map(([x, y]) => [x * k, y * k]);
  const P = K.soften(
    S([
      [-h, top], [-h, sy], [-5.5 + cx, 5 + cy], [-5.5 - cx, 5 - cy], [-nx, 0], [-5.5 - cx, -5 + cy], [-5.5 + cx, -5 - cy], [-h, -sy],
      [-h, -top], [tx, -top], [rx, -5], [nx, 0], [rx, 5], [tx, top],
    ]),
    0.06, 16, true
  );
  const holes = [[[h, hy], [hx, 5], [h, sy]], [[h, -hy], [h, -sy], [hx, -5]]].map((corners) => {
    const p = new K.THREE.Path(K.soften(S(corners), 0.05, 8, true).map((v) => new K.THREE.Vector2(...v)));
    p.closePath();
    return p;
  });
  const { C, mat, cut, named, G, drum, turned, hoop, screw } = K, Y = 1.18, sky = mat.plastic('#B4DAFF'), white = mat.plastic(C.white),
    ink = mat.plastic(C.ink);
  const sign = named(
    'sign', cut(P, 0.3, 0.07, sky, { holes, grow: 0.05, seg: 8, at: [0, Y, 0.13] }),
    cut(P, 0.24, 0.05, white, { grow: 0.11, seg: 6, at: [0, Y, -0.12] })
  );
  const foot = named(
    'foot', turned([[0, 0], [0.52, 0], [0.55, 0.2], [0.3, 0.27], [0, 0.27]], white, { e: 0.07 }),
    hoop(0.54, 0.035, ink, { at: [0, 0.07, 0], rot: UP }), drum(0.2, 0.14, 0.04, ink, { at: [0, 0.28, 0] })
  );
  return K.part(G(sign, foot));
}
