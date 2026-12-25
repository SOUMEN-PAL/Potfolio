// The parts of Frames' belt that come by the dozen, moulded: the blocks, the collars that hold the late ones, the turning caps along
// the belt's side, and the springs with their cups. Each is one geometry for an InstancedMesh, so a kind costs one draw call.
import { THREE } from '../kit.js';
import { moulded, turned, join } from '../moulded.js';
import { GRAIN } from './belt-grain.js';

/** How large a tile of the plastic's grain is. */
const TILE = 0.43;

/**
 * One frame's block, w × d and 1 high: a body, a dark gap, and a lid with a soft dish pressed into it. The lid is `lid` high. Its material (`blockMat`)
 * stretches only the plain middle of the body, so that the gap and every edge stay as they are at any height.
 */
export function blockGeo(w, d, r, lid) {
  const at = (y, inset, up, tone, k = r) => ({ hx: w / 2 - inset, hz: d / 2 - inset, r: Math.max(0.02, k - inset), y, up, tone }), gap = 1 - lid - 0.03, e = 0.022, b = 0.062;
  return moulded([
    at(0.004, 0.012, -0.5, 0.72), at(0.03, 0, 0, 0.9), at(gap - e, 0, 0, 1), at(gap, e * 0.8, 0.94, 0.86), at(gap - 0.004, 0.05, 0.3, 0.12),
    at(gap + 0.03, 0.05, -0.3, 0.12), at(gap + 0.032, e * 0.6, -0.8, 0.8), at(gap + 0.03 + e, 0, 0, 0.98), at(1 - b, 0, 0, 1),
    at(1 - b * 0.46, b * 0.16, 0.5, 1), at(1 - b * 0.12, b * 0.54, 0.87, 1), at(1, b * 1.24, 0.995, 1),
    ...[[0, b * 1.24, 0.995, 1], [0.004, 0.096, 0.96, 1, 0.17], [0.022, 0.112, 0.74, 0.86, 0.17], [0.034, 0.136, 0.995, 0.95, 0.18]].map(([y, ...more]) => ({ ...at(1 - y, ...more), plain: true })),
  ], { segs: 4, swell: 0.06, close: true, grain: TILE });
}
/** What the blocks are made of, with the grain baked in Blender. It also does for anything that isn't stretched and lower than 0.5. */
export async function blockMat() {
  const m = new THREE.MeshStandardMaterial({ roughness: 0.5, vertexColors: true }), im = new Image(); im.src = GRAIN;
  try { await im.decode(); const t = m.bumpMap = new THREE.Texture(im); m.bumpScale = 0.11; t.wrapS = t.wrapT = THREE.RepeatWrapping; t.anisotropy = 8; t.needsUpdate = true; } catch { /* Then they are smooth. */ }
  m.onBeforeCompile = (s) => {
    s.vertexShader = s.vertexShader.replace('#include <uv_vertex>', `#include <uv_vertex>\nfloat tall = instanceMatrix[1].y;\n#ifdef USE_BUMPMAP\nif (position.y > .5) vBumpMapUv.y += (tall - 1.) / ${TILE};\n#endif`)
      .replace('#include <beginnormal_vertex>', '#include <beginnormal_vertex>\nobjectNormal.y *= tall;')
      .replace('#include <begin_vertex>', 'vec3 transformed = position; transformed.y = (position.y > .5 ? max(position.y - 1. + tall, 0.) : position.y) / tall;');
  };
  return m;
}
/** The collar a late block pushes through: thick and soft, and it lies close round a block of w × d. */
export function collarGeo(w, d, r) {
  const at = (out, y, up, tone) => ({ hx: w / 2 + out, hz: d / 2 + out, r: r + out, y, up, tone });
  return moulded([at(0.075, 0, -0.75, 0.6), at(0.1, 0.026, -0.3, 0.86), at(0.106, 0.062, 0.12, 1), at(0.088, 0.106, 0.62, 1), at(0.05, 0.128, 0.98, 1), at(0.016, 0.112, 0.75, 0.8), at(-0.004, 0.08, 0.6, 0.3)], { segs: 7, swell: 0.03 });
}

/** A cap on the belt's side, its middle at y = 0 and its face up: a round rim, a sunk face, and a slot cut through that. What shows in the slot is `slotGeo`. */
export function capGeo(r = 0.2) {
  const lathe = turned([[r - 0.012, -0.06], [r, -0.045], [r, 0.042], [r - 0.014, 0.068], [r - 0.032, 0.074], [r - 0.048, 0.062], [r - 0.056, 0.03]], 28);
  const s = new THREE.Shape(), R = r - 0.05, slot = new THREE.Path(), l = 0.088, h = 0.031; s.setFromPoints(new THREE.Path().absarc(0, 0, R, 0, Math.PI * 2).getPoints(14)); // as many pieces as the rim has
  slot.moveTo(-l, -h); slot.absarc(-l, 0, h, -Math.PI / 2, Math.PI / 2, true); slot.lineTo(l, h); slot.absarc(l, 0, h, Math.PI / 2, -Math.PI / 2, true); slot.lineTo(-l, -h); s.holes.push(slot);
  const face = new THREE.ExtrudeGeometry(s, { depth: 0.03, bevelEnabled: true, bevelThickness: 0.012, bevelSize: 0.012, bevelOffset: -0.012, bevelSegments: 1, curveSegments: 6 }); face.rotateX(-Math.PI / 2);
  return join([lathe, face]);
}
export const slotGeo = () => new THREE.PlaneGeometry(0.26, 0.08).rotateX(-Math.PI / 2).translate(0, 0.008, 0);
/** A spring 1 high round the y axis. Its ends lie flat, as a real one's. */
export function springGeo(r = 0.092, wire = 0.03, turns = 4.5) {
  class Coil extends THREE.Curve { getPoint(t, v = new THREE.Vector3()) { const a = t * Math.PI * 2 * turns, end = 0.7 / turns, y = Math.min(1, Math.max(0, (t - end) / (1 - end * 2))), k = 0.05; return v.set(Math.cos(a) * r, k * Math.min(1, t / end) + (1 - k * 2) * y + k * Math.max(0, (t - 1 + end) / end), Math.sin(a) * r); } }
  return new THREE.TubeGeometry(new Coil(), turns * 14, wire, 6);
}
/** The cup it stands in, its foot at y = -0.06, and the pin that runs up through it, 1 long with a round head. */
export const cupGeo = () => turned([[0.166, -0.06], [0.16, 0.03], [0.15, 0.062], [0.134, 0.07], [0.122, 0.056], [0.118, 0.01], [0, 0.01]], 18);
export const pinGeo = () => turned([[0.042, -0.5], [0.042, 0.462], [0.03, 0.49], [0, 0.5]], 12);
