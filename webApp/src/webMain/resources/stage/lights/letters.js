// The headline as toy letters. By day it is ink on the wall: the page's own. When Pip breathes in, each letter comes off the wall as a solid
// one, right where it was written, and flies into his mouth; when he bursts, they fly out at us, hang there, and slam back on to the wall.
import * as K from '../kit.js';
import { FORMS, SIGNS } from './forms.js';
import { WALL } from './star.js';
import { reached, BURST, GULP } from './act.js';
const { THREE, clamp } = K, V3 = THREE.Vector3, lerp = (a, b, t) => a + (b - a) * t, soft = (t) => { t = clamp(t); return t * t * (3 - 2 * t); }, rnd = (i, k) => { const s = Math.sin(i * 91.7 + k * 233.1) * 43758.5453; return s - Math.floor(s); };

/** Reads a letter's shape, see forms.js. Which way a point faces comes from the sides around it, each by its angle there, and from how far it leans. */
function unpack([, n, k, , , text]) {
  const B = SIGNS.length, value = {}, P = new Float32Array(n * 3), N = new Float32Array(n * 3), I = new Uint16Array(k); [...SIGNS].forEach((c, i) => { value[c] = i; }); let at = 0;
  const next = () => { const v = value[text[at++]]; return v < B - 30 ? v : (v - B + 30) * B + value[text[at++]] + B - 30; };
  for (let j = 0; j < 3; j++) for (let i = 0, v = 0; i < n; i++) { const z = next(); v += z & 1 ? -(z + 1) / 2 : z / 2; P[i * 3 + j] = v / 1024; }
  for (let i = 0, top = 0; i < k; i++) { const back = next(); I[i] = top - back; if (!back) top++; }
  const a = new V3(), b = new V3(), c = new V3(), u = new V3(), v = new V3(), f = new V3(), p = [a, b, c];
  for (let i = 0; i < k; i += 3) { p.forEach((q, j) => q.fromArray(P, I[i + j] * 3)); f.crossVectors(u.subVectors(b, a), v.subVectors(c, a)).normalize(); for (let j = 0; j < 3; j++) { const q = p[j], w = u.subVectors(p[(j + 1) % 3], q).angleTo(v.subVectors(p[(j + 2) % 3], q)) || 0, m = I[i + j] * 3; N[m] += f.x * w; N[m + 1] += f.y * w; N[m + 2] += f.z * w; } }
  const lean = () => { const z = next(); return (z & 1 ? -(z + 1) / 2 : z / 2) / 24; }, A = Array.from({ length: n }, lean), up = new V3(0, 0, 1), side = new V3(1, 0, 0);
  for (let i = 0; i < n; i++) { const x = A[i], y = lean(); a.fromArray(N, i * 3).normalize(); b.crossVectors(Math.abs(a.z) < 0.9 ? up : side, a).normalize(); c.crossVectors(a, b); a.multiplyScalar(Math.sqrt(1 - x * x - y * y)).addScaledVector(b, x).addScaledVector(c, y).toArray(N, i * 3); }
  const g = new THREE.BufferGeometry(); g.setIndex(new THREE.BufferAttribute(I, 1)); g.setAttribute('position', new THREE.BufferAttribute(P, 3)); g.setAttribute('normal', new THREE.BufferAttribute(N, 3)); return g;
}

/** For the headline that says `text`. Null if one of its letters has no shape. */
export async function makeLetters(stage, night, star, text, shade) {
  /* ---------- the solid ones ---------- */
  const signs = [...text].filter((c) => c.trim()), forms = {}; for (const c of new Set(signs)) { const row = FORMS.find((r) => r[0] === c); if (!row) return null; await stage.rest(); forms[c] = { g: unpack(row), x: row[3], y: row[4] }; } const N = signs.length;
  const ink = K.mat.matte(shade.ink, { roughness: 0.78 }).clone(), group = new THREE.Group(), all = signs.map((c, i) => { const f = forms[c], m = new THREE.Mesh(f.g, ink); m.castShadow = true; m.receiveShadow = true; m.visible = false; m.frustumCulled = false; group.add(m); return { el: null, dim: null, f, m, i, home: new V3(), far: 0, x: 0, y: 0, day: 1, dusk: 1, was: null, spin: new V3(rnd(i, 1) - 0.5, rnd(i, 2) - 0.5, (rnd(i, 3) - 0.5) * 0.7).normalize(), turns: 0.7 + rnd(i, 4) * 0.9 }; });
  ink.color.lerp(new THREE.Color('#ffffff'), 0.012); stage.scene.add(group); const ember = night.wear(group, { glow: [1.0, 0.2, 0.03], free: true, blaze: [1.35, 0.34, 0.05] });
  // Their shadows on the wall: each letter again, pressed flat.
  const shades = all.map((l) => { const s = new THREE.Mesh(l.f.g, star.shade()); s.userData.halo = s.userData.noShade = true; s.matrixAutoUpdate = false; s.visible = false; s.frustumCulled = false; s.renderOrder = -8; stage.scene.add(s); return s; });

  /** The page's own letters, one by one, in the day's copy of the headline and in the night's. False if they aren't the ones these were made for. */
  let lines = null; const split = (h) => { const mine = [], walk = (n) => { if (n.nodeType === 3) { const bits = [...n.textContent].map((c) => { if (c.trim() === '') return document.createTextNode(c); const s = document.createElement('span'); s.textContent = c; mine.push(s); return s; }); n.replaceWith(...bits); } else [...n.childNodes].forEach(walk); }; walk(h); return mine; };
  const adopt = (day, dusk) => { if (day.textContent.replace(/\s/g, '') !== signs.join('')) return false; lines = day; const a = split(day), b = split(dusk); all.forEach((l, i) => { l.el = a[i]; l.dim = b[i]; l.day = l.dusk = 1; }); return true; };

  /** Finds every letter on the page: where it stands on the wall. Asks for the page as it is without the camera's moves. */
  const pen = document.createElement('canvas').getContext('2d'); let size = 1; const T = { p: new V3(), q: new THREE.Quaternion(), s: 1, deep: 1 };
  function find() {
    const px = parseFloat(getComputedStyle(lines).fontSize); pen.font = `400 ${px}px "Special Gothic Expanded One"`; const up = pen.measureText('I').fontBoundingBoxAscent; size = px * star.per0(WALL);
    for (const l of all) { const r = l.el.getBoundingClientRect(); l.x = r.left + l.f.x * px; l.y = r.top + up - l.f.y * px; }
  }
  const M = new V3(), D = new V3(), a = new V3(), b = new V3(), c = new V3(), q0 = new THREE.Quaternion(), none = new THREE.Quaternion(), m4 = new THREE.Matrix4(), flat = new THREE.Matrix4();
  const bow = (out, p0, p1, p2, p3, u) => { const n = 1 - u; return out.set(0, 0, 0).addScaledVector(p0, n * n * n).addScaledVector(p1, 3 * n * n * u).addScaledVector(p2, 3 * n * u * u).addScaledVector(p3, u * u * u); };
  let thuds = 0, gulps = 0; const hold = () => { for (const l of all) l.was = l.m.visible ? { p: l.m.position.clone(), q: l.m.quaternion.clone(), s: l.m.scale.x, deep: l.m.scale.z / l.m.scale.x } : null; };

  /** All letters at a moment of a turn. k: how far the turn that this one broke off has been left behind. lit(p): how far the night's glow has got at a place. */
  function pose(kind, t, room, k, lit, W, H) {
    star.mouthAt(M, D); let shown = 0, bright = 0; ember.uBlaze.value = kind === 'drinks' ? 0.9 * soft((t - 1.47) / 0.12) : 0; // as the day goes, they glow with what they have of it
    thuds = gulps = 0;
    for (const l of all) {
      const { i, m } = l; star.spot(l.x, l.y, WALL, l.home); let on = false, day = 1; T.p.copy(l.home); T.q.identity(); T.s = size; T.deep = 0.02; l.far = l.home.distanceTo(star.S) / room.all;
      if (kind === 'drinks') {
        const go = reached(Math.min(0.97, l.far + 0.07)) - 0.05 + rnd(i, 7) * 0.04, s = t - go, F = Math.min(0.62, GULP - 0.03 - go - 0.1);
        if (s > 0) {
          const peel = soft(s / 0.16), v = clamp((s - 0.1) / F), u = v ** 1.75; day = 0; on = v < 1; if (v >= 1 && s - 0.1 - F < 0.06) gulps += 1 - (s - 0.1 - F) / 0.06;
          a.copy(l.home); a.z += 1.1 + rnd(i, 5) * 1.2; b.copy(M).addScaledVector(D, 1.25 + 0.5 * rnd(i, 6)); b.x += (rnd(i, 8) - 0.5) * 1.1; b.y += (rnd(i, 9) - 0.5) * 1.5; bow(T.p, l.home, a, b, M, u); T.p.z += 0.16 * peel * (1 - u);
          T.deep = lerp(0.02, 1, peel); T.q.setFromAxisAngle(l.spin, Math.PI * 2 * l.turns * u ** 0.8); q0.setFromAxisAngle(c.set(0, 0, 1), Math.sin(t * 66 + i * 2) * 0.1 * peel * (1 - v)); T.q.multiply(q0); T.s = size * lerp(1 + 0.12 * peel, 0.2, soft((u - 0.42) / 0.58));
        }
      } else {
        const s = t - BURST - rnd(i, 2) * 0.05, land = BURST + 0.72 + i * 0.0165, OUT = 0.34, SLAM = 0.2; day = t > land ? 1 : 0;
        if (s > 0 && t < land + 0.05) {
          on = true; const z = 1.2 + rnd(i, 5) ** 1.5 * 4; star.spot(W * (0.05 + 0.9 * ((i * 0.75488 + 0.2) % 1)), H * (0.08 + 0.84 * ((i * 0.56984 + 0.1) % 1)), z, a); const v = clamp(s / OUT), e = 1 - (1 - v) ** 3, w = clamp((t - land + SLAM) / SLAM), f = w ** 2.4;
          b.copy(M).addScaledVector(D, 1.6); bow(T.p, M, b, a, a, e); T.p.y += Math.sin(t * 5 + i) * 0.05 * e * (1 - w); T.p.lerp(l.home, f); T.q.setFromAxisAngle(l.spin, (1 - e) * -Math.PI * 2 * l.turns * 1.4 + 0.75 * (0.6 + rnd(i, 3)) + (t - BURST) * 0.7); T.q.slerp(none, soft(w * 1.05)); T.s = size * lerp(0.2, 1, e); T.deep = 1 - soft((w - 0.86) / 0.14) * 0.98; if (t > land) { T.deep = 0.02; T.p.copy(l.home); T.q.identity(); T.s = size; }
          const past = t - land; if (past > 0) thuds += 1 - past / 0.05;
        }
      }
      if (k < 1 && l.was) { if (!on && !day) { T.p.copy(M); T.s = size * 0.05; } T.p.lerpVectors(l.was.p, T.p, k); T.q.slerpQuaternions(l.was.q, T.q, k); T.s = lerp(l.was.s, T.s, k); T.deep = lerp(l.was.deep, T.deep, k); on = true; day = 0; }
      m.visible = on; if (on) { shown++; m.position.copy(T.p); m.quaternion.copy(T.q); m.scale.set(T.s, T.s, T.s * T.deep); m.position.z += size * 0.1 * T.deep; }
      const h = T.p.z - WALL, sh = shades[i]; sh.visible = on && h > 0.02 && h < 3.4; if (sh.visible) { m.updateMatrix(); flat.makeScale(1, 1, 0.0001).setPosition(h * 0.34, -h * 0.62, WALL + 0.004); m4.copy(m.matrix); m4.elements[14] = 0; sh.matrix.multiplyMatrices(flat, m4); sh.matrixWorldNeedsUpdate = true; sh.material.uniforms.uDark.value = 0.3 * clamp(h / 0.15) * (1 - h / 3.4) ** 1.5; }
      if (day !== l.day) { l.day = day; l.el.style.opacity = day || 0.1; } const x = lit(l.home, i); bright += x > 0.9 ? 1 : 0; if (Math.abs(x - l.dusk) > 0.012 || (x === 1) !== (l.dusk === 1)) { l.dusk = x; l.dim.style.opacity = x.toFixed(2); }
    }
    return { shown, thuds, gulps, lit: bright / N };
  }
  const away = () => { for (const l of all) { l.m.visible = false; l.was = null; } for (const s of shades) s.visible = false; };
  /** For the graphics card to get to know them: one of them and one shadow, too small to be seen. */
  const mine = [all[0].m, shades[0]], ready = (on) => { if (!on) return away(); mine[0].scale.setScalar(0.001); mine[1].matrix.makeScale(0.001, 0.001, 0.001); for (const o of mine) o.visible = true; };
  /** All of them as large as `k` says, for when somebody goes on before they are home. */
  const shrink = (k) => { for (const l of all) if (l.m.visible) l.m.scale.multiplyScalar(k); };
  return { mine, adopt, find, pose, away, hold, ready, shrink };
}
