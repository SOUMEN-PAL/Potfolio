// The rubber duck, sculpted in Blender (duck-shape.js, by scripts/duck/sculpt.py). It sits in Writing, where its neck bends and its
// bill opens, and a small one lies in Contact's box.
import { THREE, smooth } from '../kit.js';
import { unpack, round } from '../clay.js';
import { BODY, UPPER, LOWER } from './duck-shape.js';

const YELLOW = ['#F09A00', '#FFCE00'], RED = ['#8E1C0E', '#FF5230'], BLUSH = '#FF7A2E';
/** Where its eyes sit, where the lower half of its bill turns, and how high and wide an eye is. All as sculpted: it stands on y = 0, faces +z and is 4.6 high. */
export const EYE = [0.55, 3.4, 1.5], JAW = [0, 2.72, 1.2], EYE_SIZE = [0.2, 0.275, 0.125];

/** Its three parts: the body with the head, and the two halves of the bill. `fine` is for the big one. */
export function duckParts(fine = false) {
  const blush = new THREE.Color(BLUSH), cheeks = (c, x, y, z) => c.lerp(blush, 0.6 * smooth(1 - Math.hypot(Math.abs(x) - 0.9, y - 2.94, z - 1.1) / 0.36));
  const make = (shape, colours, tint) => { const g = unpack(shape, colours, tint); return fine ? round(g) : g; };
  return { body: make(BODY, YELLOW, cheeks), upper: make(UPPER, RED), lower: make(LOWER, RED) };
}
