// The phone's layers, laid on their backs, a little chunkier than the phone on the page, so that their parts read from across the room.
// Measure: 1 unit = 1em of the loader, Pip is 1.2 across. A layer's long side is along x (the phone's top is at +x), its origin in its middle.
const PI = Math.PI, UP = [-PI / 2, 0, 0];
const LONG = 7, DEEP = 3.3, ROUND = 0.62, THICK = 0.42, WALL = 0.17;
const BOLT = 'M13 2 4 14h6l-1 8 9-12h-6z',
  RUNE = 'M10 1v9L5.500 6.200 4 7.900 9 12l-5 4.100 1.500 1.700L10 14v9l8.500-7L13.500 12 18.500 8zM12.500 6.200 14.800 8 12.500 9.900zM12.500 14.100 14.800 16 12.500 17.800z';
const OK = 'M4 12.500 9.500 18 20 7 17.500 4.500 9.500 12.800 6.500 9.900z',
  NO = 'M6.500 4 12 9.500 17.500 4 20 6.500 14.500 12 20 17.500 17.500 20 12 14.500 6.500 20 4 17.500 9.500 12 4 6.500z';
const GREEN = '#2FA36B';

/**
 * which: 'back' | 'transport' | 'protocol' | 'domain' | 'state' | 'glass', face: how many degrees the glyphs are turned, to stand upright.
 * Named bits: tray (the box and everything screwed to it), and one for every loose part, with a pivot of the same name at its seat.
 */
export function layer(K, { which, face: degrees }) {
  const { C, mat, cut, slab, brick, drum, hoop, icon, tube, named, G, screw, THREE } = K, face = degrees * PI / 180;
  const white = mat.plastic(C.white), ink = mat.plastic(C.ink), g = G(), pivots = {};
  const ring = (w, d, t, r, wall, m) => {
    const s = K.rrect(w, d, r);
    s.holes.push(K.rrect(w - wall * 2, d - wall * 2, r - wall * 0.9));
    return cut(s, t, 0.06, m, { rot: UP, seg: 6, curve: 28 });
  };
  /** A loose part, seated at x, z on the tray's floor. */
  const loose = (name, x, z, ...kids) => {
    const b = named(name, ...kids);
    b.position.set(x, 0, z);
    g.add(b);
    pivots[name] = [0, 0, 0, b];
    return b;
  };
  /** A flat glyph lying on top of something, turned towards the viewer. */
  const glyph = (d, size, y, m, x = 0, z = 0) => {
    const i = icon(d, { size, depth: 0.03, bevel: 0.01, material: m }), t = G(i);
    i.rotation.set(-PI / 2, 0, 0);
    t.rotation.y = -face;
    t.position.set(x, y, z);
    return t;
  };
  /** The tray itself, with a screw in each corner. */
  const box = (color, inner) => {
    const b = named(
      'tray', ring(LONG, DEEP, THICK, ROUND, WALL, mat.plastic(color)),
      slab(LONG - 0.12, DEEP - 0.12, 0.17, ROUND - 0.06, mat.plastic(inner, { roughness: 0.62 }), { bevel: 0.03, at: [0, -0.085, 0] })
    );
    for (const x of [-3.06, 3.06]) for (const z of [-1.22, 1.22]) {
      const s = screw(0, 0, 0, 0.085, { turn: x * 3 + z });
      s.rotation.x = -PI / 2;
      s.position.set(x, 0.03, z);
      b.add(s);
    }
    g.add(b);
    return b;
  };

  if (which === 'back') {
    // Seen from the inside: a graphite tub with ribs, a charging puck and the three barrels of the camera.
    const t = box('#1B1C21', '#2C2E36'), dark = mat.plastic('#17181C', { roughness: 0.3 }),
      rib = mat.plastic('#3A3D47', { roughness: 0.6 });
    for (const x of [-2.2, -1.75, 1.15]) t.add(brick(0.1, 0.09, DEEP - 0.62, 0.04, rib, { at: [x, 0.02, 0] }));
    t.add(
      drum(1.02, 0.08, 0.03, mat.plastic('#202127'), { at: [-0.3, 0.03, 0] }),
      hoop(0.8, 0.035, mat.metal('#D98A4B'), { at: [-0.3, 0.075, 0], rot: UP })
    );
    for (const [x, z] of [[2.05, -0.72], [2.05, 0.72], [2.75, 0]]) t.add(
      drum(0.36, 0.22, 0.05, dark, { at: [x, 0.11, z] }), hoop(0.27, 0.04, mat.metal('#C9CDD2'), { at: [x, 0.22, z], rot: UP }),
      drum(0.22, 0.03, 0.012, mat.plastic('#8FC4F5', { roughness: 0.08 }), { at: [x, 0.215, z] })
    );
  } else if (which === 'transport') {
    const t = box(C.sky, '#7FB2E6');
    t.add(drum(1.1, 0.07, 0.025, mat.plastic(C.sky), { at: [-0.25, 0.02, 0] }));
    const copper = mat.metal('#D98A4B'), coil = loose('coil', -0.25, 0, drum(0.2, 0.17, 0.05, white, { at: [0, 0.12, 0] }));
    for (const r of [0.34, 0.51, 0.68, 0.85]) coil.add(hoop(r, 0.078, copper, { at: [0, 0.13, 0], rot: UP, seg: 96 }));
    [[1.62, GREEN], [2.62, C.ink]].forEach(([x, c], i) => loose(
      `radio-${i + 1}`, x, i ? 0.02 : 0,
      slab(0.86, 2.3, 0.2, 0.16, mat.metal('#E3E6E9', { roughness: 0.36 }), { bevel: 0.05, at: [0, 0.12, 0] }),
      slab(0.56, 0.62, 0.09, 0.14, mat.plastic(c), { bevel: 0.03, at: [0, 0.24, 0.62] }), glyph(RUNE, 0.4, 0.3, white, 0, 0.62),
      brick(0.1, 0.05, 0.8, 0.02, mat.plastic('#AEB3B9'), { at: [-0.12, 0.225, -0.45] }),
      brick(0.1, 0.05, 0.5, 0.02, mat.plastic('#AEB3B9'), { at: [0.12, 0.225, -0.6] })
    ));
    loose(
      'battery', -2.3, 0, slab(1.16, 2.3, 0.3, 0.2, mat.plastic(C.persimmon), { bevel: 0.09, at: [0, 0.16, 0] }),
      slab(1.19, 0.3, 0.315, 0.1, ink, { bevel: 0.05, at: [0, 0.16, -0.8] }), glyph(BOLT, 0.78, 0.33, white, 0, 0.18)
    );
  } else if (which === 'protocol') {
    const t = box(C.white, '#14249B'), gold = mat.metal('#F0C04A'), black = mat.plastic('#1D1E23', { roughness: 0.42 });
    const chip = (name, x, z, w, d, n) => {
      const b = loose(
        name, x, z, slab(w, d, 0.24, 0.09, black, { bevel: 0.045, at: [0, 0.18, 0] }),
        drum(0.05, 0.02, 0.008, mat.matte('#5A5D66'), { at: [-w / 2 + 0.16, 0.3, d / 2 - 0.16] })
      );
      for (let i = 0; i < n; i++) for (const s of [-1, 1]) {
        b.add(brick(d / n * 0.42, 0.09, 0.16, 0.02, gold, { at: [-w / 2 + ((i + 0.5) * w) / n, 0.06, s * (d / 2 + 0.05)] }));
      }
      return b;
    };
    chip('chip', -0.1, 0, 1.62, 1.62, 6).add(glyph(RUNE, 1.05, 0.3, white));
    chip('chip-1', 2.2, -0.62, 1.02, 0.7, 4);
    chip('chip-2', 2.3, 0.66, 1.02, 0.7, 4);
    chip('chip-3', -2.25, -0.55, 1.02, 0.7, 4);
    const wire = (...p) => t.add(tube(p.map(([x, z]) => [x, 0.015, z]), 0.034, gold, { seg: 48, tension: 0.12, cast: false }));
    wire([0.7, -0.5], [1.1, -0.5], [1.3, -0.7], [1.7, -0.7]);
    wire([0.7, -0.2], [1.2, -0.2], [1.45, 0.4], [1.85, 0.5]);
    wire([0.7, 0.15], [1.05, 0.15], [1.35, 0.8], [1.85, 0.8]);
    wire([-0.9, -0.4], [-1.3, -0.4], [-1.45, -0.55], [-1.8, -0.55]);
    wire([-0.9, 0.1], [-1.4, 0.1], [-1.7, 0.6], [-2.1, 0.75]);
    wire([-0.9, 0.4], [-1.25, 0.4], [-1.55, 0.95], [-2.1, 1.0]);
    wire([-0.6, 0.9], [-0.6, 1.2], [1.2, 1.2], [1.5, 1.25], [2.7, 1.25]);
    for (const [x, c] of [[-2.35, C.butter], [-2.65, C.persimmon], [-2.05, GREEN]]) {
      t.add(slab(0.2, 0.34, 0.16, 0.07, mat.plastic(c), { bevel: 0.05, at: [x, 0.08, 0.72] }));
    }
  } else if (which === 'domain') {
    box(C.butter, '#D99A12');
    for (let i = 0; i < 9; i++) {
      const bad = i === 8, k = bad ? 2 : i;
      loose(
        bad ? 'cross' : `tick-${i + 1}`, -2.34 + (k % 4) * 1.56, k < 4 ? -0.7 : 0.7,
        slab(1.34, 1.22, 0.26, 0.24, white, { bevel: 0.075, at: [0, 0.14, 0] }),
        drum(0.44, 0.06, 0.02, mat.plastic(bad ? C.persimmon : GREEN), { at: [0, 0.28, 0] }), glyph(bad ? NO : OK, 0.52, 0.315, white)
      );
    }
  } else if (which === 'state') {
    const t = box(C.lilac, '#A995EA');
    [[-0.72, C.white, 0.6], [0.72, C.persimmon, -0.5]].forEach(([z, c, a], i) => {
      const top = G(
        drum(0.42, 0.34, 0.08, mat.plastic(c), { at: [0, 0.22, 0] }), brick(0.09, 0.05, 0.3, 0.02, ink, { at: [0, 0.4, -0.2] })
      );
      top.rotation.y = a - face;
      loose(`knob-${i + 1}`, 2.35, z, drum(0.6, 0.12, 0.04, ink, { at: [0, 0.07, 0] }), top);
    });
    [-0.86, 0, 0.86].forEach((z, i) => {
      t.add(brick(2.3, 0.05, 0.17, 0.025, ink, { at: [0.3, 0.012, z] }));
      for (let n = 0; n < 5; n++) {
        t.add(brick(0.035, 0.02, 0.12, 0.008, mat.matte(C.white), { at: [-0.62 + n * 0.46, 0.005, z + 0.2], cast: false }));
      }
      loose(
        `fader-${i + 1}`, [0.75, -0.25, 0.45][i], z,
        brick(0.44, 0.27, 0.6, 0.09, mat.plastic([C.butter, C.white, C.cobalt][i]), { at: [0, 0.18, 0] }),
        brick(0.05, 0.03, 0.46, 0.012, ink, { at: [0, 0.315, 0] })
      );
    });
    for (let i = 0; i < 6; i++) {
      const x = -2.62 + ((i / 3) | 0) * 1.0, z = -0.86 + (i % 3) * 0.86, on = [1, 0, 1, 0, 1, 1][i];
      t.add(
        slab(0.76, 0.44, 0.13, 0.215, mat.plastic([GREEN, C.persimmon, C.cobalt][i % 3]), { bevel: 0.04, at: [x, 0.06, z] }),
        drum(0.17, 0.2, 0.06, white, { at: [x + (on ? 0.16 : -0.16), 0.17, z] })
      );
    }
  } else {
    // The glass goes on last, the screen up. `lit` is only what the screen shows, to be faded in over the dark one.
    const tall = degrees > 45,
      screen = K.canvasTex(tall ? 1000 : 2121, tall ? 2121 : 1000, (c, w, h) => home(c, w, h, C, tall));
    const w = LONG - 0.26, d = DEEP - 0.26, pane = (m, y, name) => {
      const geo = new THREE.ShapeGeometry(K.rrect(w, d, 0.5), 24), p = geo.attributes.position, uv = geo.attributes.uv;
      for (let i = 0; i < p.count; i++) {
        const u = p.getX(i) / w + 0.5, v = p.getY(i) / d + 0.5;
        tall ? uv.setXY(i, 1 - v, u) : uv.setXY(i, u, v);
      }
      return named(name, K.mesh(geo, m, { rot: UP, at: [0, y, 0], cast: false, receive: false }));
    };
    g.add(named(
      'tray', slab(LONG, DEEP, 0.3, ROUND, mat.plastic(C.ink, { roughness: 0.25 }), { bevel: 0.1 }),
      slab(LONG + 0.05, DEEP + 0.05, 0.12, ROUND + 0.02, mat.metal('#D5D9DD'), { bevel: 0.045, at: [0, -0.03, 0] }),
      brick(0.7, 0.13, 0.08, 0.03, mat.metal('#AEB3B9'), { at: [1.6, -0.03, DEEP / 2 + 0.03] }),
      brick(1.15, 0.13, 0.08, 0.03, mat.metal('#AEB3B9'), { at: [0.35, -0.03, DEEP / 2 + 0.03] })
    ));
    g.add(
      pane(new THREE.MeshBasicMaterial({ color: '#0E0F13', toneMapped: false }), 0.156, 'dark'),
      pane(new THREE.MeshBasicMaterial({ map: screen, toneMapped: false }), 0.166, 'lit'), pane(K.sheen(), 0.172, 'sheen')
    );
  }
  return K.part(g, { pivots });
}

/** The home screen: sky, Pip and eight apps. No words. */
function home(c, w, h, C, tall) {
  const apps = [
    [C.cobalt, '#fff', RUNE], [C.butter, C.ink, BOLT], [C.sky, C.ink, 'M9 2h6l1 5H8zM8 9h8l2 13H6z'],
    [C.ink, C.butter, 'M3 10h3v8H3zM8 6h3v12H8zM13 11h3v7h-3zM18 8h3v10h-3z'],
    [C.pink, C.ink, 'M3 4h5v14H3zM10 4h5v14h-5zM17 4h4v14h-4zM2 20h20v2H2z'], ['#fff', C.persimmon, 'M3 21v-4h5v-4h5V9h5V5h4v16z'],
    [C.lilac, C.ink, 'M3 3h8v8H3zM13 3h8v8h-8zM3 13h8v8H3zM13 13h8v8h-8z'], [GREEN, '#fff', 'M2 5h20v14H2zM4.5 7 12 13l7.500-6z'],
  ];
  const app = (i, x, y, s) => {
    const [bg, fg, d] = apps[i];
    c.save();
    c.translate(x, y);
    c.fillStyle = bg;
    c.beginPath();
    c.roundRect(-s / 2, -s / 2, s, s, s * 0.29);
    c.fill();
    c.scale(s / 40, s / 40);
    c.translate(-12, -12);
    c.fillStyle = fg;
    c.fill(new Path2D(d));
    c.restore();
  };
  const pip = (x, y, r) => {
    c.fillStyle = C.persimmon;
    c.beginPath();
    c.arc(x, y, r, 0, 7);
    c.fill();
    for (const s of [-1, 1]) {
      const ex = x + s * r * 0.36, ey = y + r * 0.12;
      c.fillStyle = C.ink;
      c.beginPath();
      c.ellipse(ex, ey, r * 0.14, r * 0.25, 0, 0, 7);
      c.fill();
      c.fillStyle = '#fff';
      c.beginPath();
      c.arc(ex + r * 0.04, ey - r * 0.12, r * 0.05, 0, 7);
      c.fill();
    }
  };
  c.fillStyle = '#F2EFE9';
  c.fillRect(0, 0, w, h);
  c.fillStyle = C.sky;
  c.beginPath();
  if (tall) {
    c.arc(w * 0.7, 430, 620, 0, 7);
    c.fill();
    pip(w * 0.5, 560, 330);
    for (let i = 0; i < 8; i++) app(i, 205 + (i % 3) * 295 + (i > 5 ? 147 : 0), 1230 + ((i / 3) | 0) * 300, 225);
  } else {
    c.arc(560, 440, 700, 0, 7);
    c.fill();
    pip(590, 520, 345);
    for (let i = 0; i < 8; i++) app(i, 1230 + (i % 3) * 285 + (i > 5 ? 142 : 0), 215 + ((i / 3) | 0) * 285, 215);
  }
}

/**
 * What stands between two layers: a spring in each corner that shows. The origin is the upper layer's; `gap` is the way down to the next.
 */
export function springs(K, { gap }) {
  const { mat, coil, G, named } = K, steel = mat.metal('#DDE1E8', { roughness: 0.22 }), length = gap - THICK + 0.03, pivots = {};
  const spring = (name, x, z) => {
    const c = named(name, coil(0.15, length, 3, 0.042, steel));
    c.position.set(x, -THICK / 2 - length + 0.015, z);
    pivots[name] = [0, length, 0, c];
    return c;
  };
  return K.part(G(spring('spring-left', -3.1, 1.26), spring('spring-right', 3.1, 1.26)), { pivots });
}
