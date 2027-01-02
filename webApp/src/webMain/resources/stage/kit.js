// The shared 3D kit: colours, studio light, materials and the parts every scene is built from.
// three/ is three.js 0.187.0, minified by jsDelivr. Only its import paths were changed, to relative ones, so the page needs no import map.
import * as THREE from './three/three.module.min.js';
import { RoundedBoxGeometry } from './three/RoundedBoxGeometry.js';
import { SVGLoader } from './three/SVGLoader.js';
import { mergeGeometries } from './three/BufferGeometryUtils.js';
import { dev, reduced, clamp } from './state.js';

export { THREE, dev, reduced, clamp };

// The toy-plastic palette. Section grounds use the same colours.
export const C = {
  persimmon: '#FF5A36', ink: '#17181C', chalk: '#F5F5F1', white: '#FFFFFF', butter: '#FFC42E',
  cobalt: '#2347F5', sky: '#BFE0FF', pink: '#FFB5CC', lilac: '#CDBDFF', grey: '#C4C7C9', steel: '#8D9297',
};

/** Reads "x,y,w,h x,y,w,h …", which is how the page says where things are in a scene's window. */
export const places = (told) => String(told ?? '').split(' ').map((p) => p.split(',').map(Number)).filter((p) => p.length === 4).map(([x, y, w, h]) => ({ x, y, w, h }));
export const lerp = (a, b, t) => a + (b - a) * t;
export const map = (v, a, b, c = 0, d = 1) => lerp(c, d, clamp((v - a) / (b - a)));
export const smooth = (t) => { t = clamp(t); return t * t * (3 - 2 * t); };
// What the sculpting scripts pack (scripts/cat, scripts/duck): bytes, and whole numbers with their low and high bytes apart.
export const bytes = (s) => { const b = atob(s), a = new Uint8Array(b.length); for (let i = 0; i < a.length; i++) a[i] = b.charCodeAt(i); return a; };
export const whole = (s) => { const b = bytes(s), n = b.length / 2, a = new Int32Array(n); for (let i = 0; i < n; i++) { const z = b[i] | (b[n + i] << 8); a[i] = z & 1 ? -(z + 1) / 2 : z / 2; } return a; };
export const ease = {
  out: (t) => 1 - (1 - t) ** 3,
  inOut: (t) => (t < 0.5 ? 4 * t * t * t : 1 - ((-2 * t + 2) ** 3) / 2),
  back: (t) => 1 + 2.4 * ((t - 1) ** 3) + 1.4 * ((t - 1) ** 2),
};
/** Frame-rate independent easing towards b. Jumps when the visitor asked for less motion. */
export const damp = (a, b, k, dt) => (reduced ? b : lerp(a, b, 1 - Math.exp(-k * dt)));
/** A springy value: const s = spring(0); s.to = 1; s.step(dt); s.x */
export const spring = (x = 0, k = 170, c = 16) => ({
  x, v: 0, to: x,
  step(dt) {
    if (reduced) { this.x = this.to; return this.x; }
    for (let n = Math.ceil(dt / 0.008), h = dt / n; n--;) { this.v += (k * (this.to - this.x) - c * this.v) * h; this.x += this.v * h; }
    return this.x;
  },
});

let renderer, studioShot, nightShot, wake;
export const kit = { env: null, dusk: null, renderer: null };

/** `draw` asks for a new frame. */
export function initKit(r, draw) { renderer = kit.renderer = r; wake = draw; relight(); }
/** Gives back everything the scenes shared. The next initKit starts afresh. */
export function freeKit() {
  for (const m of mats.values()) m.dispose(); mats.clear(); for (const t of texes.values()) t.then((x) => x.dispose()); texes.clear(); lost.forEach((l) => clearTimeout(l.timer)); lost.clear();
  feel?.dispose(); feel = null; studioShot?.dispose(); nightShot?.dispose(); sets.clear(); renderer = studioShot = nightShot = kit.renderer = kit.env = kit.dusk = null;
}
const sets = new Map(); // every scene that is lit by the studio, and its lamps
/** Takes the reflections (again, after a lost graphics context) and hands them to everything that shows them. */
export function relight() {
  if (!renderer) return; // the graphics came back before initKit had its turn
  studioShot = photograph(renderer); kit.env = studioShot.texture; if (mats.has('sheen')) mats.get('sheen').envMap = kit.env; if (nightShot) { nightShot = photograph(renderer, true); kit.dusk = nightShot.texture; }
  for (const [s, lamps] of sets) { s.environment = lamps.night ? kit.dusk : kit.env; s.traverse((o) => { if (o.isLight && o.shadow) o.shadow.needsUpdate = true; }); }
}
/** For a scene that is gone. */
export const unlight = (scene) => sets.delete(scene);
/**
 * Turns the light in a scene off or on. Nothing is built for it and no shader is made again: the same lamps burn lower and cooler, the
 * room that everything reflects is another one, and what lies on the floor as shade is black.
 */
export function dim(scene, on) {
  const l = sets.get(scene); if (!l || l.night === on || !renderer) return; l.night = on;
  if (on && !kit.dusk) { nightShot = photograph(renderer, true); kit.dusk = nightShot.texture; }
  const { key, sky, day } = l; scene.environment = on ? kit.dusk : kit.env; scene.environmentIntensity = day.env * (on ? 1.8 : 1);
  key.intensity = day.key * (on ? 0.42 : 1); key.color.set(on ? '#FFE3C2' : '#FFF6EA'); sky.intensity = day.fill * (on ? 0.44 : 1); sky.color.set(on ? '#B9C6E6' : '#FFF6EC'); sky.groundColor.set(on ? '#4A3A44' : '#FFD2C2');
  shades(scene, on);
}
/** The lamps of a scene that the studio lights, and its floor. */
export const lampsOf = (scene) => sets.get(scene);
/** By night: takes `share` of the light away again, for what the visitor's own light shows to stand out. */
export function lower(scene, share) { const l = sets.get(scene); if (!l?.night) return; l.key.intensity = l.day.key * 0.42 * (1 - share); l.sky.intensity = l.day.fill * 0.44 * (1 - share); scene.environmentIntensity = l.day.env * 1.8 * (1 - share); }
/** What lies on the floor or a wall as shade is of the ground's own colour by day, and black by night. The engine asks once more when the scene is built. */
export function shades(scene, on) {
  scene.traverse(({ material: m }) => {
    if (!m?.isShadowMaterial && !m?.userData?.shade) return; const day = (m.userData.day ??= { color: m.color.clone(), opacity: m.opacity });
    if (on) m.color.set('#000000'); else m.color.copy(day.color);
    if (m.isShadowMaterial) m.opacity = on ? Math.min(0.75, day.opacity * 1.5) : day.opacity;
  });
}
function photograph(r, night = false) {
  // A photo studio to reflect: grey room, dark floor, three softboxes. By night the room is dark, and only the edges of its softboxes glow.
  const s = new THREE.Scene();
  const flat = (c, k = 1) => new THREE.MeshBasicMaterial({ color: new THREE.Color(c).multiplyScalar(k), side: THREE.DoubleSide });
  const room = new THREE.Mesh(new THREE.SphereGeometry(20, 32, 16), new THREE.ShaderMaterial({
    side: THREE.BackSide,
    vertexShader: 'varying vec3 p;void main(){p=normalize(position);gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}',
    fragmentShader: `varying vec3 p;void main(){float t=smoothstep(-.7,.9,p.y);gl_FragColor=vec4(mix(${night ? 'vec3(.035,.032,.036),vec3(.10,.11,.135)' : 'vec3(.34,.33,.34),vec3(.92,.94,.98)'},t),1.);}`,
  }));
  s.add(room);
  const light = (w, h, x, y, z, k) => { const m = new THREE.Mesh(new THREE.PlaneGeometry(w, h), flat('#fff', k)); m.position.set(x, y, z); m.lookAt(0, 0, 0); s.add(m); };
  if (night) { light(7, 3, -3, 13, 2, 2.6); light(2, 11, -12, 4, 3, 3); light(1.6, 9, 12, 3, -2, 3.2); light(9, 1.6, 0, 5, -13, 4); } else {
    light(9, 6, 1, 13, 4, 7);
    light(3, 11, -12, 4, 5, 5);
    light(2.4, 9, 12, 3, 2, 3.4);
    light(8, 2, 0, 4, -13, 2.6);
  }
  const pm = new THREE.PMREMGenerator(r), shot = pm.fromScene(s, 0.02); s.traverse((o) => { o.geometry?.dispose(); o.material?.dispose(); });
  pm.dispose(); return shot;
}

/* ---------- materials (cached: ask for the same one twice and it is shared) ---------- */
const mats = new Map(), common = new WeakSet();
const cached = (key, make) => { if (!mats.has(key)) { const m = make(); mats.set(key, m); common.add(m); } return mats.get(key); };
/** Several scenes may hold it, so one that is taken down leaves it be. */
export const shared = (thing) => common.has(thing);
export const mat = {
  /** Glossy moulded plastic: the default for everything. */
  plastic: (color = C.white, o = {}) => cached(`p${color}${JSON.stringify(o)}`, () => new THREE.MeshPhysicalMaterial({ color, roughness: 0.42, clearcoat: 0.55, clearcoatRoughness: 0.22, ...o })),
  /** Soft-touch, no shine. */
  matte: (color = C.white, o = {}) => cached(`m${color}${JSON.stringify(o)}`, () => new THREE.MeshStandardMaterial({ color, roughness: 0.86, ...o })),
  metal: (color = '#D9DCE0', o = {}) => cached(`t${color}${JSON.stringify(o)}`, () => new THREE.MeshStandardMaterial({ color, metalness: 1, roughness: 0.28, ...o })),
  rubber: (color = '#222327') => cached(`r${color}`, () => new THREE.MeshStandardMaterial({ color, roughness: 0.7 })),
  /** Tinted see-through plastic. Cheap: plain transparency, never transmission. */
  glass: (color = '#ffffff', opacity = 0.28) => cached(`g${color}${opacity}`, () => new THREE.MeshPhysicalMaterial({ color, transparent: true, opacity, roughness: 0.08, clearcoat: 1, depthWrite: false })),
  /** Unlit colour, for lamps and screens. NOT cached, so each one can be animated. */
  glow: (color = C.butter, k = 1) => new THREE.MeshBasicMaterial({ color: new THREE.Color(color).multiplyScalar(k), toneMapped: false }),
};

/* ---------- shapes ---------- */
export function rrect(w, h, r) {
  const s = new THREE.Shape(), x = -w / 2, y = -h / 2; r = Math.min(r, w / 2, h / 2);
  s.moveTo(x + r, y); s.lineTo(x + w - r, y); s.absarc(x + w - r, y + r, r, -Math.PI / 2, 0);
  s.lineTo(x + w, y + h - r); s.absarc(x + w - r, y + h - r, r, 0, Math.PI / 2);
  s.lineTo(x + r, y + h); s.absarc(x + r, y + h - r, r, Math.PI / 2, Math.PI);
  s.lineTo(x, y + r); s.absarc(x + r, y + r, r, Math.PI, Math.PI * 1.5);
  return s;
}
export const mesh = (geo, material, o = {}) => {
  const m = new THREE.Mesh(geo, material);
  m.castShadow = o.cast ?? true; m.receiveShadow = o.receive ?? true;
  if (o.at) m.position.set(...o.at); if (o.rot) m.rotation.set(...o.rot); if (o.name) m.name = o.name;
  return m;
};
// Small edges need fewer segments: nobody can count them, and it halves the cost of a busy scene.
const bevSeg = (b, o) => o?.bevSeg ?? (b < 0.009 ? 1 : b < 0.016 ? 2 : b < 0.032 ? 3 : 4);
const curSeg = (r, o) => o?.curSeg ?? Math.round(clamp(4 + r * 60, 4, 14));
/** Box with rounded edges, centred. */
export const box = (w, h, d, r, material, o) => { r = Math.min(r, w / 2, h / 2, d / 2); return mesh(new RoundedBoxGeometry(w, h, d, o?.seg ?? (r < 0.012 ? 1 : r < 0.035 ? 2 : r < 0.09 ? 3 : 4), r), material, o); };
/** A flat rounded plate lying down: w along x, d along z, thickness t along y (centred), corner radius r. */
export function slab(w, d, t, r, material, o = {}) {
  const b = Math.min(o.bevel ?? 0.02, t / 2.01);
  const g = new THREE.ExtrudeGeometry(rrect(w - b * 2, d - b * 2, r - b), { depth: t - b * 2, bevelEnabled: true, bevelThickness: b, bevelSize: b, bevelSegments: bevSeg(b, o), curveSegments: curSeg(r, o) });
  g.translate(0, 0, -(t - b * 2) / 2); g.rotateX(-Math.PI / 2);
  return mesh(g, material, o);
}
/** A plate standing up and facing +z: w × h, thickness t. */
export function plate(w, h, t, r, material, o = {}) {
  const b = Math.min(o.bevel ?? 0.02, t / 2.01);
  const g = new THREE.ExtrudeGeometry(rrect(w - b * 2, h - b * 2, r - b), { depth: t - b * 2, bevelEnabled: true, bevelThickness: b, bevelSize: b, bevelSegments: bevSeg(b, o), curveSegments: curSeg(r, o) });
  g.translate(0, 0, -(t - b * 2) / 2);
  return mesh(g, material, o);
}
export const cyl = (r1, r2, h, material, o = {}) => mesh(new THREE.CylinderGeometry(r1, r2, h, o.seg ?? 48, 1, o.open ?? false), material, o);
export const ball = (r, material, o = {}) => mesh(new THREE.SphereGeometry(r, o.seg ?? Math.round(clamp(14 + r * 90, 14, 40)), o.seg ? Math.round(o.seg * 0.6) : Math.round(clamp(10 + r * 50, 10, 24))), material, o);
/** A pill/capsule standing along y. */
export const pill = (r, len, material, o = {}) => mesh(new THREE.CapsuleGeometry(r, len, 8, 28), material, o);
/** Rounded-edge cylinder (a puck or button) standing on y, via a lathe. */
export function puck(r, h, e, material, o = {}) {
  const p = [new THREE.Vector2(0, -h / 2)], n = 6;
  for (let i = 0; i <= n; i++) { const a = -Math.PI / 2 + (i / n) * Math.PI / 2; p.push(new THREE.Vector2(r - e + Math.cos(a) * e, -h / 2 + e + Math.sin(a) * e)); }
  for (let i = 0; i <= n; i++) { const a = (i / n) * Math.PI / 2; p.push(new THREE.Vector2(r - e + Math.cos(a) * e, h / 2 - e + Math.sin(a) * e)); }
  p.push(new THREE.Vector2(0, h / 2));
  return mesh(new THREE.LatheGeometry(p, o.seg ?? 56), material, o);
}
/** The points of a traced outline, such as a letter, with the curve between them put back, a point for every `turn` radians. Straight pieces and sharp corners stay as they are. */
export function traced(p, turn) {
  const n = p.length, dir = p.map((a, i) => p[(i + 1) % n].clone().sub(a)), len = dir.map((d) => d.length()); dir.forEach((d, i) => d.divideScalar(len[i] || 1));
  // The way the line runs through each point, arriving and leaving: along a long straight neighbour, else as the circle through the three points.
  const way = p.map((_, i) => {
    const j = (i + n - 1) % n, u = dir[j], v = dir[i]; if (u.dot(v) < (Math.max(len[i], len[j]) < 12 ? 0.6 : 0.78)) return [u, v]; // a corner
    const t = len[j] > len[i] * 2.4 ? u : len[i] > len[j] * 2.4 ? v : u.clone().multiplyScalar(len[i]).addScaledVector(v, len[j]).normalize(); return [t, t];
  });
  return p.flatMap((a, i) => {
    const b = p[(i + 1) % n], s = way[i][1], e = way[(i + 1) % n][0], m = Math.ceil((Math.acos(clamp(s.dot(dir[i]), -1, 1)) + Math.acos(clamp(e.dot(dir[i]), -1, 1))) / turn), L = len[i];
    return [a, ...Array.from({ length: Math.max(0, m - 1) }, (_, q) => { const t = (q + 1) / m, t2 = t * t, t3 = t2 * t; return new THREE.Vector2(0, 0).addScaledVector(a, 2 * t3 - 3 * t2 + 1).addScaledVector(s, (t3 - 2 * t2 + t) * L).addScaledVector(b, 3 * t2 - 2 * t3).addScaledVector(e, (t3 - t2) * L); })];
  });
}
/** A cable or pipe through points ([x,y,z] arrays or Vector3s). */
export function tube(points, r, material, o = {}) {
  const c = new THREE.CatmullRomCurve3(points.map((p) => (Array.isArray(p) ? new THREE.Vector3(...p) : p)), false, 'catmullrom', o.tension ?? 0.5);
  const m = mesh(new THREE.TubeGeometry(c, o.seg ?? 80, r, 14, false), material, o); m.userData.curve = c; return m;
}
/** Extrudes SVG path data (y down, any size) into a chunky icon, centred, `size` wide or tall, facing +z. */
export function icon(d, { size = 1, depth = 0.22, bevel = 0.04, material = mat.plastic(C.white) } = {}) {
  const { paths } = new SVGLoader().parse(`<svg xmlns="http://www.w3.org/2000/svg">${[].concat(d).map((p) => `<path d="${p}"/>`).join('')}</svg>`);
  const shapes = paths.flatMap((p) => p.toShapes());
  const flat = new THREE.ShapeGeometry(shapes); flat.computeBoundingBox();
  const b = flat.boundingBox, k = Math.max(b.max.x - b.min.x, b.max.y - b.min.y) / size;
  const g = new THREE.ExtrudeGeometry(shapes, { depth: depth * k, bevelEnabled: bevel > 0, bevelThickness: bevel * k, bevelSize: bevel * k * 0.8, bevelSegments: 4, curveSegments: 14 });
  g.center(); g.scale(1 / k, -1 / k, 1 / k);
  // Flipping y turns the triangles inside out; put them back.
  const ix = g.index; if (ix) { for (let i = 0; i < ix.count; i += 3) { const a = ix.getX(i); ix.setX(i, ix.getX(i + 1)); ix.setX(i + 1, a); } } else {
    for (const name of ['position', 'normal', 'uv']) { const at = g.attributes[name], n = at.itemSize; for (let i = 0; i < at.count; i += 3) for (let c = 0; c < n; c++) { const p = i * n + c, q = p + n, t = at.array[p]; at.array[p] = at.array[q]; at.array[q] = t; } }
  }
  g.computeVertexNormals();
  return mesh(g, material);
}

/* ---------- textures ---------- */
const texes = new Map(), lost = new Map();
async function picture(name) {
  const blob = await (await fetch(new URL(`../img/${name}.webp`, import.meta.url))).blob();
  const im = new Image(); im.src = URL.createObjectURL(blob); await im.decode(); return im;
}
/** Loads img/<name>.webp once. Resolves to a texture: a grey one if the file fails, which becomes the picture when that comes after all. */
export function tex(name) {
  if (!texes.has(name)) texes.set(name, picture(name).then((im) => finish(new THREE.Texture(im)), (e) => {
    console.warn('texture', name, e);
    const t = canvasTex(8, 8, (g) => { g.fillStyle = '#c4c7c9'; g.fillRect(0, 0, 8, 8); }); if (kit.renderer) { lost.set(name, { t, tries: 0 }); later(name); } return t;
  }));
  return texes.get(name);
}
/** A lost picture is asked for again after 2, 8 and 32 s, and whenever the network is back. */
function later(name) { const l = lost.get(name); if (l.tries < 3) l.timer = setTimeout(again, 2000 * 4 ** l.tries++, name); }
async function again(name) {
  const l = lost.get(name); if (l.asking) return; clearTimeout(l.timer); l.asking = true;
  const im = await picture(name).catch(() => null); l.asking = false; if (lost.get(name) !== l) return;
  if (!im) return later(name);
  // It has another size, so the graphics card needs a new one.
  lost.delete(name); l.t.dispose(); l.t.image = im; l.t.needsUpdate = true; wake?.();
}
// The first requests after that can still fail, so each picture gets its tries back.
addEventListener('online', () => { for (const [name, l] of lost) { l.tries = 0; again(name); } });
const finish = (t) => { t.colorSpace = THREE.SRGBColorSpace; t.anisotropy = 8; t.needsUpdate = true; return t; };
/** A texture you draw with 2D canvas. t.redraw(fn) draws again. Fonts are loaded by the time stages run. */
export function canvasTex(w, h, draw) {
  const c = document.createElement('canvas'); c.width = w; c.height = h; const g = c.getContext('2d');
  draw?.(g, w, h); const t = finish(new THREE.CanvasTexture(c));
  t.redraw = (fn = draw) => { g.setTransform(1, 0, 0, 1, 0, 0); g.clearRect(0, 0, w, h); fn(g, w, h); t.needsUpdate = true; };
  return t;
}
export const FONT = { display: '"Special Gothic Expanded One", "Arial Black", sans-serif', text: '"Special Gothic", system-ui, sans-serif', mono: '"Spline Sans Mono", ui-monospace, monospace' };
/** Printed lettering: a see-through plane `width` wide. Lies in the xy plane, facing +z. */
export function decal(text, { width = 1, color = C.ink, font = FONT.display, weight = 400, px = 120, pad = 0.15 } = {}) {
  const m = document.createElement('canvas').getContext('2d'); const f = `${weight} ${px}px ${font}`; m.font = f;
  const w = Math.ceil(m.measureText(text).width + px * pad * 2), h = Math.ceil(px * 1.3);
  const t = canvasTex(w, h, (g) => { g.font = f; g.fillStyle = color; g.textBaseline = 'middle'; g.textAlign = 'center'; g.fillText(text, w / 2, h * 0.52); });
  const p = mesh(new THREE.PlaneGeometry(width, (width * h) / w), new THREE.MeshStandardMaterial({ map: t, transparent: true, roughness: 0.6, polygonOffset: true, polygonOffsetFactor: -2, depthWrite: false }), { cast: false });
  p.userData.tex = t; return p;
}
/** A soft contact shadow lying on the ground. Put it 0.002 above the floor under anything that stands. */
export function blob(w = 1, d = 1, opacity = 0.35, color = '#000000') {
  const t = cached('blobtex', () => canvasTex(128, 128, (g) => { const r = g.createRadialGradient(64, 64, 4, 64, 64, 62); r.addColorStop(0, 'rgba(255,255,255,1)'); r.addColorStop(0.45, 'rgba(255,255,255,.5)'); r.addColorStop(1, 'rgba(255,255,255,0)'); g.fillStyle = r; g.fillRect(0, 0, 128, 128); }));
  const m = mesh(new THREE.PlaneGeometry(w, d), new THREE.MeshBasicMaterial({ color, alphaMap: t, map: null, transparent: true, opacity, depthWrite: false, toneMapped: false }), { cast: false, receive: false, rot: [-Math.PI / 2, 0, 0] });
  // alphaMap reads green, and the texture is white with alpha: use it as the map instead.
  m.material.alphaMap = null; m.material.map = t; m.material.userData.shade = true; m.renderOrder = -1; return m;
}

/* ---------- the phone ---------- */
export const PHONE = { w: 1, h: 2.145, t: 0.11, sw: 0.93, sh: 2.075, r: 0.17 };
/** The rounded screen surface on its own. Unlit, so screenshots keep their colours. */
export function screenMesh(map, w = PHONE.sw, h = PHONE.sh, r = 0.135) {
  const g = new THREE.ShapeGeometry(rrect(w, h, r), 16), p = g.attributes.position, uv = g.attributes.uv;
  for (let i = 0; i < p.count; i++) uv.setXY(i, p.getX(i) / w + 0.5, p.getY(i) / h + 0.5);
  const m = mesh(g, new THREE.MeshBasicMaterial({ map: map ?? null, color: map ? 0xffffff : 0x111114, toneMapped: false }), { cast: false, receive: false });
  return m;
}
/** Reflections only, laid over a screen. */
export const sheen = () => cached('sheen', () => new THREE.MeshPhysicalMaterial({ color: 0x000000, roughness: 0.06, clearcoat: 1, clearcoatRoughness: 0.03, blending: THREE.AdditiveBlending, transparent: true, depthWrite: false, envMap: kit.env, envMapIntensity: 0.12 }));
/**
 * A phone standing upright, centred, screen facing +z. 1 wide, 2.145 tall.
 * phone.setScreen(texture) swaps the picture. phone.userData.screen is the screen mesh (use it for picking).
 */
export function phone({ screen = null, color = C.ink, frame = null } = {}) {
  const g = new THREE.Group(), P = PHONE;
  const body = plate(P.w, P.h, P.t, P.r, mat.plastic(color, { roughness: 0.32 }), { bevel: 0.03, name: 'body' });
  const band = plate(P.w + 0.012, P.h + 0.012, P.t * 0.42, P.r + 0.004, frame ? mat.plastic(frame) : mat.metal('#C9CDD2'), { bevel: 0.012, name: 'band' });
  const bezel = plate(P.w - 0.035, P.h - 0.035, 0.01, P.r - 0.016, mat.plastic('#0C0C0F', { roughness: 0.2 }), { bevel: 0.003, at: [0, 0, P.t / 2] });
  const scr = screenMesh(screen); scr.position.z = P.t / 2 + 0.0065;
  const gl = mesh(scr.geometry, sheen(), { cast: false, receive: false, at: [0, 0, P.t / 2 + 0.008] });
  const cam = mesh(new THREE.CircleGeometry(0.026, 24), new THREE.MeshBasicMaterial({ color: '#08080a' }), { cast: false, receive: false, at: [0, P.sh / 2 - 0.075, P.t / 2 + 0.0085] });
  const btn = (y, h) => box(0.02, h, 0.045, 0.008, mat.metal('#AEB3B9'), { cast: false, receive: false, at: [P.w / 2 + 0.008, y, 0] });
  const bump = plate(0.42, 0.42, 0.05, 0.12, mat.plastic(color, { roughness: 0.25 }), { bevel: 0.014, at: [-0.23, P.h / 2 - 0.27, -P.t / 2 - 0.012] });
  g.add(body, band, bezel, scr, gl, cam, btn(0.5, 0.2), btn(0.2, 0.34), bump);
  for (const [x, y] of [[-0.32, 0.09], [-0.14, 0.09], [-0.32, -0.09]]) g.add(cyl(0.066, 0.066, 0.05, mat.plastic('#0b0b0e', { roughness: 0.08 }), { cast: false, receive: false, at: [x, P.h / 2 - 0.27 + y, -P.t / 2 - 0.03], rot: [Math.PI / 2, 0, 0], seg: 32 }));
  g.userData.screen = scr;
  g.setScreen = (t) => { scr.material.map = t; scr.material.color.set(0xffffff); scr.material.needsUpdate = true; };
  return g;
}

/* ---------- Pip, the ball who lives here ---------- */
// Pip, the persimmon ball from the Story staircase: a ball, two eyes and two loose feet. Nothing joins them, and that is his charm.
// He is soft and matt. What there is to see on him is a texture from Blender (scripts/pip/texture.py), which lies on each side of a
// die that was blown up to a ball: so it is as fine on his crown as on his belly.
const MATT = { roughness: 1, clearcoat: 0, sheen: 0.4, sheenRoughness: 0.6, sheenColor: new THREE.Color('#FF9C80') };
let feel = null; // the texture, shared by all of him: flat until the picture is there
export function touch() {
  if (feel) return feel;
  const mine = feel = canvasTex(4, 4, (g) => { g.fillStyle = '#8080ff'; g.fillRect(0, 0, 4, 4); }); mine.colorSpace = THREE.NoColorSpace; mine.wrapS = mine.wrapT = THREE.RepeatWrapping;
  picture('pip_skin').then((im) => { if (feel !== mine) return; mine.dispose(); mine.image = im; mine.needsUpdate = true; wake?.(); }, () => {}); // without it he is smooth
  return mine;
}
/** A ball out of a die, for the texture. */
export function die(r, n = 12) {
  const g = new THREE.BoxGeometry(2, 2, 2, n, n, n), P = g.attributes.position, N = g.attributes.normal, v = new THREE.Vector3(), even = (x) => Math.tan(x * Math.PI / 4);
  for (let i = 0; i < P.count; i++) { v.fromBufferAttribute(P, i); v.set(even(v.x), even(v.y), even(v.z)).normalize(); N.setXYZ(i, v.x, v.y, v.z); P.setXYZ(i, v.x * r, v.y * r, v.z * r); }
  return g;
}
// The picture says which way the wool faces in red and green, and in blue how light it is: strands are not all of one red.
const WOOL = [['#include <color_fragment>', '#include <color_fragment>\n{ float w = texture2D( normalMap, vNormalMapUv ).b; diffuseColor.rgb *= mix( vec3( 0.80, 0.62, 0.58 ), vec3( 1.10, 1.14, 1.12 ), w ); }'],
  ['#include <normal_fragment_maps>', THREE.ShaderChunk.normal_fragment_maps.replaceAll('.xyz * 2.0 - 1.0;', '.xyz * 2.0 - 1.0; mapN.z = sqrt( max( 0.04, 1.0 - dot( mapN.xy, mapN.xy ) ) );')]];
/** His wool, for whoever has a ball of their own. */
export function pipSkin(color = C.persimmon) {
  const key = `pip${color}`; if (mats.has(key)) return mats.get(key);
  const m = new THREE.MeshPhysicalMaterial({ color, ...MATT, normalMap: touch(), normalScale: new THREE.Vector2(0.5, 0.5) }); mats.set(key, m);
  m.onBeforeCompile = (s) => { for (const [a, b] of WOOL) s.fragmentShader = s.fragmentShader.replace(a, b); }; m.customProgramCacheKey = () => 'wool'; return m;
}
/** His ball without the feet, around its middle: turn it, and he looks there. shut(0..1) closes his eyes to a line, wide(1) is how tall they are. */
export function pipHead(r, { color = C.persimmon, ink = C.ink } = {}) {
  const g = new THREE.Group(), k = r / 0.34, still = { cast: false, receive: false }, dark = mat.plastic(ink), light = mat.glow('#ffffff');
  const eyes = [-1, 1].map((s) => {
    const e = new THREE.Group(), b = mesh(new THREE.SphereGeometry(0.056 * k, 16, 12), dark, still); b.scale.set(0.82, 1.45, 0.5);
    // The light in it lies flat on the eye: a ball there stood out from him, seen from the side.
    const [x, y] = [0.013, 0.043], z = 0.028 * Math.sqrt(1 - (x / 0.0459) ** 2 - (y / 0.0812) ** 2), out = new THREE.Vector3(x / 0.0459 ** 2, y / 0.0812 ** 2, z / 0.028 ** 2).normalize();
    const l = mesh(new THREE.SphereGeometry(0.0185 * k, 14, 8), light, still); l.scale.z = 0.22; l.position.set(x * k, y * k, z * k); l.quaternion.setFromUnitVectors(new THREE.Vector3(0, 0, 1), out);
    e.add(b, l); e.position.set(s * 0.115 * k, 0.07 * k, 0.315 * k); g.add(e); return e;
  });
  const skin = mesh(die(r, 14), pipSkin(color)); skin.name = 'skin'; g.add(skin); let shut = 0, wide = 1; const set = () => { for (const e of eyes) e.scale.y = lerp(wide, 0.1, shut); };
  return Object.assign(g, { shut(x) { shut = x; set(); }, wide(x) { wide = x; set(); } });
}
/** One of his feet: a bean. */
export function pipShoe(r, o, ink = C.ink) { const k = r / 0.34, f = mesh(new THREE.SphereGeometry(0.105 * k, 20, 14), mat.plastic(ink, { roughness: 0.62, clearcoat: 0 }), o); f.scale.set(1, 0.62, 1.35); return f; }
/**
 * All of him. r is his radius; he stands on y = 0 and faces +z.
 * look(x, y) -1..1 turns his eyes, squash() bounces him, hop(v) makes him jump, sleep(true) shuts his eyes. Call step(dt, t) every frame.
 * winks() is true while his eyes are shut for a blink. A scene that is still while nothing moves stays awake for that.
 */
export function buddy({ r = 0.3, color = C.persimmon, ink = C.ink, feet = true } = {}) {
  const g = new THREE.Group(), body = new THREE.Group(), head = pipHead(r, { color, ink }), k = r / 0.34; g.add(body); body.add(head); head.position.y = r;
  const legs = feet ? [-1, 1].map((s) => { const f = pipShoe(r, { at: [s * 0.14 * k, 0.05 * k, 0.06 * k] }, ink); g.add(f); return f; }) : [];
  const sq = spring(1, 420, 13), up = spring(0, 150, 9), lx = spring(0, 90, 13), ly = spring(0, 90, 13); let blink = 2, shut = 0;
  return Object.assign(g, {
    r, look(x, y) { lx.to = clamp(x, -1, 1); ly.to = clamp(y, -1, 1); }, squash(v = 7) { sq.v = -v; }, hop(v = 6) { up.v = v * r * 2.4; sq.v = 4; }, sleep(on) { g.asleep = on; }, winks: () => shut > 0,
    step(dt, t) {
      const s = sq.step(dt), h = Math.max(0, up.step(dt)), b = 1 + Math.sin(t * 2.1) * 0.012; body.scale.set(b / Math.sqrt(Math.max(0.3, s)), s / b, b / Math.sqrt(Math.max(0.3, s))); body.position.y = h; legs.forEach((f, i) => { f.position.y = 0.05 * k + h * 0.85; f.position.x = (i ? 1 : -1) * 0.14 * k; });
      head.rotation.set(-ly.step(dt) * 0.45, lx.step(dt) * 0.7, 0); blink -= reduced ? 0 : dt; if (blink < 0) { blink = 1.6 + ((t * 7.3) % 3); shut = 0.13; } shut -= dt; head.shut(g.asleep ? 0.98 : shut > 0 ? 1 : 0);
    },
  });
}

/* ---------- light ---------- */
/**
 * Standard product-shot lighting: a warm key from the upper left that casts soft shadows, plus fill.
 * `area` is how wide a region (world units) needs shadows. Returns { key, floor }.
 * floor: y of an invisible ground that only shows shadows, tinted with `shade` (use a darker tone of the section's colour).
 */
export function studio(stage, { area = 8, floor = null, shade = '#000000', opacity = 0.3, key = 3.0, env = 0.6, fill = 0.6, blur = 13, from = [-4, 8, 6] } = {}) {
  const { scene } = stage; scene.environment = kit.env; scene.environmentIntensity = env;
  const l = new THREE.DirectionalLight('#FFF6EA', key); l.position.set(...from).normalize().multiplyScalar(area * 1.6);
  l.castShadow = true; l.shadow.mapSize.set(1024, 1024); l.shadow.radius = blur; l.shadow.blurSamples = 22; l.shadow.normalBias = 0.03; l.shadow.bias = -0.0005;
  const c = l.shadow.camera; c.left = c.bottom = -area / 2; c.right = c.top = area / 2; c.near = 0.1; c.far = area * 3.4;
  const sky = new THREE.HemisphereLight('#FFF6EC', '#FFD2C2', fill); scene.add(l, l.target, sky); let ground = null;
  if (floor !== null) { ground = mesh(new THREE.PlaneGeometry(area * 4, area * 4), new THREE.ShadowMaterial({ color: shade, opacity, transparent: true }), { cast: false, rot: [-Math.PI / 2, 0, 0], at: [0, floor, 0] }); ground.renderOrder = -2; scene.add(ground); }
  sets.set(scene, { key: l, sky, ground, night: false, day: { key, env, fill } }); if (stage.night) dim(scene, true);
  return { key: l, floor: ground };
}

/**
 * Fuses the still parts of a group into one mesh per material, so it costs a few draw calls instead of dozens.
 * Anything in `keep` (and its children), instanced meshes and non-meshes stay separate and can still be animated.
 */
export function bake(group, keep = []) {
  group.updateMatrixWorld(true); const inv = group.matrixWorld.clone().invert(), sets = new Map(), skip = new Set(keep), gone = [];
  const walk = (o) => { if (skip.has(o)) return; if (o.isMesh && !o.isInstancedMesh && !Array.isArray(o.material) && !o.children.length) { const k = `${o.material.uuid}|${o.castShadow}|${o.receiveShadow}|${o.renderOrder}`; if (!sets.has(k)) sets.set(k, []); sets.get(k).push(o); } [...o.children].forEach(walk); };
  walk(group);
  for (const list of sets.values()) {
    if (list.length < 2) continue;
    const geos = list.map((m) => { let g = m.geometry.index ? m.geometry.toNonIndexed() : m.geometry.clone(); for (const n of Object.keys(g.attributes)) if (!['position', 'normal', 'uv'].includes(n)) g.deleteAttribute(n); g.applyMatrix4(new THREE.Matrix4().multiplyMatrices(inv, m.matrixWorld)); if (m.matrixWorld.determinant() * inv.determinant() < 0) { for (const n of Object.keys(g.attributes)) { const a = g.attributes[n], z = a.itemSize; for (let i = 0; i < a.count; i += 3) for (let c = 0; c < z; c++) { const p = i * z + c, q = p + z, t = a.array[p]; a.array[p] = a.array[q]; a.array[q] = t; } } } g.groups = []; return g; });
    const all = geos.every((g) => g.attributes.uv); if (!all) geos.forEach((g) => g.deleteAttribute('uv'));
    const merged = mergeGeometries(geos); if (!merged) continue;
    const m = new THREE.Mesh(merged, list[0].material); m.castShadow = list[0].castShadow; m.receiveShadow = list[0].receiveShadow; m.renderOrder = list[0].renderOrder; group.add(m); gone.push(...list);
  }
  gone.forEach((m) => m.removeFromParent()); return group;
}
