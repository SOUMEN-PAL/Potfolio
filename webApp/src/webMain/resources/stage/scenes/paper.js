// Crumpled paper: a sheet that was really crushed (paper-shape.js, by scripts/paper/crumple.py). In Writing drafts lie about and the
// visitor's own page is crushed before their eyes; in Contact's box lies one more.
import { THREE, FONT, clamp, smooth, whole, bytes } from '../kit.js';
import { CRUSH, BALL } from './paper-shape.js';

const NU = 56, NV = 72; // the grid it was crushed on
/** Unpacks one: `uv` is where each corner is on the flat sheet, `moments` where it is as the sheet gets smaller, the ball last, `light` how much of it gets into the folds. */
function open({ corners: n, faces, on, moments, ball, light, sides }) {
  let top = 0; const index = new Uint16Array(whole(faces).map((d) => { const i = top - d; if (i >= top) top = i + 1; return i; }));
  const places = (s, k, step) => { const d = whole(s), a = new Float32Array(n * k); for (let c = 0; c < k; c++) for (let i = 0, v = 0; i < n; i++) { v += d[c * n + i]; a[i * k + c] = v * step; } return a; };
  const uv = places(on, 2, 1); for (let i = 0; i < n; i++) { uv[i * 2] /= NU; uv[i * 2 + 1] = 1 - uv[i * 2 + 1] / NV; }
  return { n, index, uv, moments: [...moments.map((m) => places(m, 3, 1 / 32)), places(ball, 3, 1 / 256)], light: Float32Array.from(bytes(light), (v) => smooth(clamp(v / 200))), sides };
}
/** The sheet that can be watched while it is crushed, and a second ball that can't. */
export const crushed = () => open(CRUSH), balled = () => open(BALL);

export function geometry(sheet, at = sheet.moments.at(-1)) {
  const g = new THREE.BufferGeometry(); g.setIndex(new THREE.BufferAttribute(sheet.index, 1));
  g.setAttribute('position', new THREE.BufferAttribute(at.slice(), 3)); g.setAttribute('uv', new THREE.BufferAttribute(sheet.uv, 2)); g.setAttribute('light', new THREE.BufferAttribute(sheet.light.slice(), 1)); return g;
}
/** Paper in its folds is a deeper tone of its own colour, never grey, and its back is blank: the print only shines through a little. `spot` turns a place on the sheet into one on the picture, in GLSL, and `needs` is what it takes for that. */
export function paper(map, spot = (uv) => uv, needs = '') {
  const m = new THREE.MeshStandardMaterial({ map, roughness: 0.92, flatShading: true, side: THREE.DoubleSide, color: '#F4F4F4' });
  m.onBeforeCompile = (q) => {
    q.vertexShader = q.vertexShader.replace('#include <common>', `#include <common>\nattribute float light;varying float vLight;varying vec2 vRim;${needs}`).replace('#include <uv_vertex>', `#include <uv_vertex>\nvLight=light;vRim=${spot('vec2(.015,.5)')};\n#ifdef USE_MAP\nvMapUv=${spot('uv')};\n#endif`);
    q.fragmentShader = q.fragmentShader.replace('#include <common>', '#include <common>\nvarying float vLight;varying vec2 vRim;').replace('#include <color_fragment>', '#include <color_fragment>\n#ifdef USE_MAP\nif(!gl_FrontFacing)diffuseColor.rgb*=mix(texture2D(map,vRim).rgb/max(sampledDiffuseColor.rgb,vec3(.02)),vec3(1.),.1);\n#endif\ndiffuseColor.rgb*=mix(diffuseColor.rgb*.7+.02,vec3(1.),vLight);');
  };
  m.customProgramCacheKey = () => `crumpled${needs}`; return m;
}
const down = new THREE.Vector3(), way = new THREE.Vector3(), turn = new THREE.Quaternion(), floor = new THREE.Vector3(0, -1, 0);
/** Tips a ball that is turned by q onto the nearest of the sides it can lie on. Returns how high its middle is then. */
export function settle(sheet, q) {
  let best = -2, high = 0; for (const [x, y, z, h] of sheet.sides) { way.set(x, y, z).applyQuaternion(q); if (-way.y > best) { best = -way.y; down.copy(way); high = h; } }
  q.premultiply(turn.setFromUnitVectors(down, floor)).normalize(); return high;
}
/** A page of a draft that came to nothing, w by h: a headline that was struck out, and small type under it. `words` are the ones it is made of. */
export function draft(g, w, h, title, words) {
  const k = w / 512, all = words.split(/\s+/).filter(Boolean); g.save(); g.scale(k, k); h /= k; g.fillStyle = '#fff'; g.fillRect(0, 0, 512, h); g.textBaseline = 'alphabetic'; g.fillStyle = '#33343B'; g.font = `31px ${FONT.display}`; let y = 22, line = '';
  const put = () => { y += 33; g.fillText(line, 34, y); g.fillRect(28, y - 13, g.measureText(line).width + 12, 2.5); line = ''; };
  for (const word of title.split(' ')) { if (line && g.measureText(`${line} ${word}`).width > 440) { put(); if (y > 100) break; } line = line ? `${line} ${word}` : word; } if (line) put();
  g.fillStyle = '#4A4B54'; g.font = `500 11.5px ${FONT.mono}`; const cell = g.measureText('m').width; y += 10;
  for (let n = 0, i = 0; y < h - 34; n++) { y += n % 7 ? 14 : 24; line = ''; while (line.length * cell < (n % 7 === 6 ? 160 : 400)) line += `${all[i++ % all.length].toLowerCase()} `; g.fillText(line, 34, y); }
  g.restore();
}
