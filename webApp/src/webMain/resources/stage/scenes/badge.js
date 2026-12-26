// The staff badge itself: two moulded shells that close on a chalk core, and on either side a card, a plaque with my initials and
// two screws. The cat has a pin of its own. All of it is modelled in Blender (badge-shape.js, by scripts/badge/sculpt.py). Here it gets
// its colours, its grain and its words. What it hangs by is in lanyard.js, and is made of the same stuff.
import * as K from '../kit.js';
import { THREE, FONT, mesh } from '../kit.js';
import { unroll } from '../clay.js';
import { makeSkins } from './skins.js';
import { mergeGeometries } from '../three/BufferGeometryUtils.js';
import { steel, brushed, PARTS, card, pressed } from './metal-paper.js';
import { SHELL, CORE, SCREW, CARD, PLAQUE, LETTERS, PIN, RIM, SHADE } from './badge-shape.js';

/** The window for the card, as in the script. */
const W = 2.26, H = 2.44, MID = -0.14;
/** Each colour in a fold and in the light. All of it is matt, so the depth has to come from these. */
export const STEEL = ['#4A4E54', '#D3D7DB'];
const CHALK = ['#A89F96', '#FAFBFC'], WHITE = ['#A3A1B0', '#F3F6FB'], INK = ['#141517', '#33373C'], PINNED = [['#A9A29B', '#F4F6FA'], ['#10182A', '#303D5B'], ['#1A2640', '#485E85'], ['#3A6414', '#7DB440'], ['#0B1220', '#16233A'], ['#7F7D84', '#F1F2F5']];

/** The cat's pin: its middle, how high its rim lies, and its radius, as in the script. What each of its paints is made of. */
const AT = [0.93, -0.01, 0.2165, 0.3], MADE = ['enamel', 'felt', 'felt', 'enamel', 'enamel', 'disc'];

/** A screw, the head just out of its hole. No two are turned alike. */
export const screw = (x, turn) => brushed(K, unroll(SCREW, STEEL), PARTS.SCREW).rotateZ(turn).translate(x * 1.05, 1.29, 0.126);
const load = async (src) => { const im = new Image(); im.src = src; try { await im.decode(); return im; } catch { return null; } }; // without them it is smooth, and has no shade on its cards
/** What all of it is made of, from the peg down to the pin: the skins of its plastics and rubbers (skins.js) and one satin steel (metal-paper.js). The light in their folds is in the colours of their corners. */
export async function stuff() { return { skins: await makeSkins(K), steel: steel(K) }; }

/**
 * Its middle at 0, the first side to +z. `sides`: ["Internship", "Junior Application Developer", "Jun 2025 to May 2026"] for each. `rest` lets the page breathe between two parts.
 * Gives the core and the two sides; a side's userData.seen(false) puts away what only shows from its front.
 */
export async function makeBadge(sides, { skins, steel: metal }, rest) {
  const shade = await load(SHADE);
  const side = async ([kind, role, when], i, { rim, plaque, letters, pin }) => {
    const g = new THREE.Group(), inside = new THREE.Group(), lines = role.split(' '), size = lines.length > 2 ? 122 : 152; // a word to a line
    const skin = skins.all(pin && AT), edge = mesh(skins.lay(unroll(SHELL, rim), 'shell'), skin); await rest();
    const parts = [skins.lay(unroll(PLAQUE, plaque), 'plaque'), skins.lay(unroll(LETTERS, letters), letters === INK ? 'ink' : 'white')]; await rest(); if (pin) parts.push(skins.lay(unroll(PIN, PINNED), PIN.paint.map(([many, k]) => [many, MADE[k]]))); const all = mesh(mergeGeometries(parts), skin), [low, high] = parts.map((p) => p.index.count); parts.forEach((p) => p.dispose()); await rest();
    all.onBeforeShadow = () => all.geometry.setDrawRange(low, high); all.onAfterShadow = () => all.geometry.setDrawRange(0, Infinity); // only the letters are high enough: the shadow of the plaque or the pin would be nothing but steps. Their shade is painted on
    const words = pressed(K, 950, Math.round((950 * H) / W), (c, w, h) => {
      const step = size * 0.98, foot = h - 62; c.textBaseline = 'alphabetic'; c.textAlign = 'left'; c.font = `700 56px ${FONT.text}`; c.fillText(kind, 56, foot); c.textAlign = 'right'; c.font = `400 52px ${FONT.text}`; c.fillText(when, w - 56, foot);
      c.textAlign = 'left'; c.font = `400 ${size}px ${FONT.display}`; c.letterSpacing = `${-size * 0.02}px`; lines.forEach((t, k) => c.fillText(t, 50, foot - 92 - (lines.length - 1 - k) * step));
    }, shade && ((c) => c.drawImage(shade, (i * shade.width) / 2, 0, shade.width / 2, shade.height, 0, 0, c.canvas.width, c.canvas.height)));
    const sheet = unroll(CARD, ['#B9AE9F', '#FFFFFF']), p = sheet.attributes.position, uv = new THREE.BufferAttribute(new Float32Array(p.count * 2), 2); for (let k = 0; k < p.count; k++) uv.setXY(k, p.getX(k) / W + 0.5, (p.getY(k) - MID) / H + 0.5); sheet.setAttribute('uv', uv);
    inside.add(all, mesh(sheet, await card(K, '#E7ECED', words, W, H), { cast: false }), mesh(mergeGeometries([screw(-1, -0.5), screw(1, 1.1), ...(pin ? [brushed(K, unroll(RIM, STEEL), PARTS.RIM)] : [])]), metal, { cast: false }));
    g.add(edge, inside); g.userData.seen = (yes) => { inside.visible = edge.castShadow = yes; }; await rest(); return g;
  };
  const front = await side(sides[0], 0, { rim: ['#5F93CC', '#B4DAFF'], plaque: ['#0B1A7A', '#203CD3'], letters: WHITE });
  const back = await side(sides[1], 1, { rim: ['#941F0A', '#D23F1E'], plaque: ['#9C5800', '#E09C04'], letters: INK, pin: true }); back.rotation.y = Math.PI;
  return { core: mesh(skins.lay(unroll(CORE, CHALK), 'chalk'), skins.solids()), front, back };
}
