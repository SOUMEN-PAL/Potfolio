// What the staff badge's steel and its card are made of. One small sheet serves both: the felted fibres of cotton paper, modelled in
// Blender (metal-paper-maps.js, by scripts/badge/metal_paper.py). Lying flat they are paper. Drawn out along a rod they are the strokes
// of a brush. All of it is matt or satin, and nothing shines wet.
import { mergeGeometries } from '../three/BufferGeometryUtils.js';
import { COTTON } from './metal-paper-maps.js';

/** How much of the badge the sheet covers as paper. */
const FIBRES = 0.53;
const gl = (n) => n.toFixed(5), put = (s, list) => { for (const [a, b] of list) s.fragmentShader = s.fragmentShader.replace(`#include <${a}>`, b); };
let sheet = null;
/** The sheet, shared by all who ask. It is read while the rest is being built, so nobody waits for it; `ready` is for the last one. If it can't be read it is an even grey, and things are smooth. */
function fibres({ THREE }) {
  if (sheet) return sheet;
  const c = document.createElement('canvas'), g = c.getContext('2d'), im = new Image(), t = sheet = new THREE.Texture(c); c.width = c.height = 1; g.fillStyle = '#808080'; g.fillRect(0, 0, 1, 1); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.anisotropy = 8; t.needsUpdate = true; im.src = COTTON;
  t.userData.ready = im.decode().then(() => { t.dispose(); t.image = im; t.needsUpdate = true; }, () => {}); return t;
}

/* ================= steel ================= */
/** As Math.hypot, which takes several times as long, and this is asked for every corner. */
const long = (a, b) => Math.sqrt(a * a + b * b);
/** A rod that is bent into a ring round (x, y): how far out its middle lies, how thick it is, and how much it runs outwards there, for 144 ways round. `line`: [x, y, radius], …, once round it. */
function bend([x0, y0], line) {
  const n = 144, T = [new Float32Array(n), new Float32Array(n)], many = new Float32Array(n);
  line.forEach(([x, y, r], i) => { const [u, v, w] = line[(i + 1) % line.length]; for (let k = 0; k < 40; k++) { const t = k / 40, a = x + (u - x) * t - x0, b = y + (v - y) * t - y0, j = Math.floor((Math.atan2(a, b) / Math.PI + 1) * n / 2) % n; T[0][j] += Math.hypot(a, b); T[1][j] += r + (w - r) * t; many[j]++; } });
  const even = T.map((l) => { l = l.map((v, i) => v / many[i]); for (let k = 0; k < 2; k++) l = l.map((v, i) => (l[(i + n - 1) % n] + 2 * v + l[(i + 1) % n]) / 4); return l; }); even.push(even[0].map((v, i, l) => (l[(i + 1) % n] - l[(i + n - 1) % n]) * n / 4 / Math.PI / v));
  const o = [0, 0, 0]; return (a, b) => { const at = (Math.atan2(a, b) / Math.PI + 1) * n / 2 - 0.5 + n, i = Math.floor(at), t = at - i; for (let q = 0; q < 3; q++) o[q] = even[q][i % n] * (1 - t) + even[q][(i + 1) % n] * t; return o; };
}
/** A ring from the lathe, [radius, height] from the foot up: `wide`, from `lo` to `hi`, its two edges `edge` round. */
const ring = (wide, lo, hi, edge, ...rest) => { const l = [[wide - 0.03, lo]]; for (const [y, a] of [[lo + edge, -1], [hi - edge, 0]]) for (let i = 0; i < 6; i++) { const t = (a + i / 5) * Math.PI / 2; l.push([wide - edge + Math.cos(t) * edge, y + Math.sin(t) * edge]); } return [...l, ...rest]; };
/**
 * Makes a sculpted part ready for the brushed steel. `loop`: { mid, line, wide }, the ring it is bent into in the plane z = 0, and how much thicker it is to the front than it is high.
 * `rings`: [axis, x, y, points], what is turned on a lathe, round an axis along y (1) or z (2, and -2 for the back). At the size of a hook the sculpted ones have corners:
 * new ones go over them, and what stood out there goes back onto the rod; with `fill` a gap there closes too. `turns`: [x, y, how wide, from], what was sculpted round an axis along z and stays.
 * `stroke` says where a corner lies: on a rod out of the bend, to the front, and how far along; on what is turned how far out and how far up. Its fourth number is how clear the strokes are, below 0 on what is turned.
 */
export function brushed({ THREE }, g, { loop = null, rings = [], fill = 0, turns = [], tone = 1 }) {
  const p = g.attributes.position.array, w = g.attributes.normal.array, c = g.attributes.color.array, S = new Float32Array(p.length / 3 * 4), at = loop && bend(loop.mid, loop.line), lit = [0, 1, 2].map((i) => { let m = 0; for (let k = i; k < c.length; k += 3) m = Math.max(m, c[k]); return m * tone; });
  const near = rings.map(([axis, x, y, l]) => [axis, x, y, Math.max(...l.map((q) => q[0])), l[0][1], l.at(-1)[1]]);
  for (let i = 0, k = 0; i < p.length; i += 3, k += 4) {
    for (let q = 0; q < 3; q++) c[i + q] *= tone;
    if (at) {
      const a = p[i] - loop.mid[0], b = p[i + 1] - loop.mid[1], far = long(a, b), [R, r, s] = at(a, b), k1 = 1 / long(1, s); let u = (far - R) * k1, v = p[i + 2] / loop.wide, d = 9;
      for (const [axis, x, y, wide, lo, hi] of near) { const h = axis === 1 ? p[i + 1] : p[i + 2] * axis / 2; d = Math.min(d, Math.max(long(p[i] - x, axis === 1 ? p[i + 2] : p[i + 1] - y) - wide, lo - h, h - hi)); }
      const out = long(u, v) / r, t = Math.min(1, Math.max(0, 2 - d / 0.025)) * Math.min(1, 10 * Math.max(0, out - 1.02, fill * (0.98 - out))); if (t) { // back onto the rod
        const e = 1 + (1 / out - 1) * t, m = long(u, v / loop.wide) || 1, n = [(a - s * b) / far * k1 * u / m, (b + s * a) / far * k1 * u / m, v / loop.wide / m]; u *= e; v *= e; p[i] = loop.mid[0] + a / far * (R + u / k1); p[i + 1] = loop.mid[1] + b / far * (R + u / k1); p[i + 2] = v * loop.wide; for (let q = 0; q < 3; q++) w[i + q] += (n[q] - w[i + q]) * t;
      }
      S[k] = u; S[k + 1] = v; S[k + 2] = Math.abs(Math.atan2(a, b)) * R; S[k + 3] = 1;
    }
    for (const [x, y, wide, from] of turns) { const r = long(p[i] - x, p[i + 1] - y); if (r < wide) { S[k] = r; S[k + 1] = p[i + 2]; S[k + 3] = -Math.min(1, Math.max(0, (p[i + 2] - from) / 0.01)); } }
  }
  g.setAttribute('stroke', new THREE.BufferAttribute(S, 4)); if (!rings.length) return g;
  const all = [g, ...rings.map(([axis, x, y, l]) => {
    const o = new THREE.LatheGeometry(l.map((q) => new THREE.Vector2(...q)), 32), P = o.attributes.position, n = P.count, C = new Float32Array(n * 3), T = new Float32Array(n * 4);
    for (let i = 0; i < n; i++) { for (let q = 0; q < 3; q++) C[i * 3 + q] = lit[q]; T.set([long(P.getX(i), P.getZ(i)), P.getY(i), 0, -1], i * 4); }
    o.deleteAttribute('uv'); o.setAttribute('color', new THREE.BufferAttribute(C, 3)); o.setAttribute('stroke', new THREE.BufferAttribute(T, 4)); return (axis === 1 ? o : o.rotateX(axis * Math.PI / 4)).translate(x, y, 0);
  })], whole = mergeGeometries(all); all.forEach((o) => o.dispose()); return whole;
}
/** The hook with the gate that closes it, once round from the nose; and the ears that the gate hangs between, with the ends of its pin. The places are those in scripts/badge/hook.py (WAY, HINGE, SIDE there). */
const LOOP = { mid: [0.02, -0.06], wide: 1.32, line: [[-0.352, -0.13, 0.053], [-0.339, -0.194, 0.055], [-0.302, -0.249, 0.056], [-0.247, -0.286, 0.056], [-0.182, -0.299, 0.057], [0.19, -0.299, 0.057], [0.258, -0.286, 0.061], [0.315, -0.247, 0.065], [0.354, -0.19, 0.068], [0.367, -0.122, 0.072], [0.384, -0.03, 0.086], [0.37, 0.066, 0.096], [0.29, 0.142, 0.097], [0.15, 0.17, 0.089], [0, 0.174, 0.082], [-0.13, 0.166, 0.073], [-0.235, 0.134, 0.061], [-0.316, 0.084, 0.05]] };
const EAR = ring(0.0615, 0.0355, 0.0995, 0.018, ...ring(0.0285, 0.0995, 0.11, 0.009).slice(1), [0, 0.11]);
/** How each part of the badge was brushed: `brushed(K, geometry, PARTS.HOOK)`. The middle of the pin is the one in scripts/badge/sculpt.py (PIN). */
export const PARTS = {
  HOOK: { loop: LOOP, fill: 1, rings: [[1, 0, 0, ring(0.1105, 0.2325, 0.3015, 0.02, [0.06, 0.3])], [2, -0.316, 0.084, EAR], [-2, -0.316, 0.084, EAR]] },
  GATE: { loop: LOOP, rings: [[2, -0.316, 0.084, ring(0.0605, -0.0335, 0.0335, 0.006, [0.03, 0.0335])]] },
  EYE: { loop: { mid: [0, 0.417], wide: 1, line: [[0, 0.488, 0.036], [0.0675, 0.482, 0.036], [0.13, 0.466, 0.036], [0.168, 0.444, 0.0365], [0.186, 0.41, 0.039], [0.166, 0.374, 0.043], [0.116, 0.352, 0.047], [0, 0.345, 0.05], [-0.116, 0.352, 0.047], [-0.166, 0.374, 0.043], [-0.186, 0.41, 0.039], [-0.168, 0.444, 0.0365], [-0.13, 0.466, 0.036], [-0.0675, 0.482, 0.036]] }, rings: [[1, 0, 0, ring(0.0885, 0.2985, 0.334, 0.0155, [0.03, 0.334])]], tone: 0.88 },
  /** A screw as it was modelled, before it is moved. Its slot is left alone. */
  SCREW: { turns: [[0, 0, 0.12, 0.036]] },
  /** The steel rim of the cat's pin. */
  RIM: { turns: [[0.93, -0.01, 0.5, -9]] },
};
/** Satin steel for parts that went through `brushed`. */
export function steel(K) {
  const { THREE } = K, m = new THREE.MeshStandardMaterial({ metalness: 1, roughness: 0.58, vertexColors: true, bumpMap: fibres(K), bumpScale: 1 });
  m.onBeforeCompile = (s) => {
    s.vertexShader = `attribute vec4 stroke; varying vec4 vStroke;\n${s.vertexShader.replace('#include <begin_vertex>', '#include <begin_vertex>\nvStroke = stroke;')}`; s.fragmentShader = `varying vec4 vStroke;\n${s.fragmentShader}`; put(s, [
      // Going round the rod is going round a circle on the sheet, so there is no seam, and going along it moves that circle very slowly: that draws the fibres out.
      ['roughnessmap_fragment', `vec2 at = vStroke.w > 0.0 ? 0.52 * normalize( vStroke.xy ) + vStroke.z * vec2( 0.05, 0.03 ) : vStroke.xy * vec2( 4.5, 3.4 );
      float clear = abs( vStroke.w ), mark = ( texture2D( bumpMap, at ).r - 0.5 ) * clear, roughnessFactor = roughness - 0.14 * mark; diffuseColor.rgb *= 1.0 + 0.18 * mark;`],
      ['normal_fragment_maps', 'normal = perturbNormalArb( - vViewPosition, normal, 0.0012 * bumpScale * vec2( dFdx( mark ), dFdy( mark ) ), faceDirection );'],
      // It has surroundings of its own, soft and without a lamp in them: light above and darker below. The studio's lamps would make it look wet, and they cost four times as much to look up.
      ['lights_fragment_maps', `{ vec3 r = inverseTransformDirection( reflect( - geometryViewDir, geometryNormal ), viewMatrix ); float up = r.y;
      radiance += mix( vec3( 0.26, 0.26, 0.30 ), vec3( 0.62, 0.605, 0.58 ), smoothstep( -0.75, 0.45, up ) ) + 0.25 * smoothstep( 0.4, 1.0, up ); }`],
    ]);
  };
  m.customProgramCacheKey = () => 'steel'; return m;
}

/* ================= the card ================= */
/** What the shade on the card is painted with where it is darkest: scripts/badge/sculpt.py. */
const DEEP = [0.62, 0.57, 0.54];
/**
 * The card's words, drawn once: yellow, that is ink in red and what sinks into the paper in green, on the shade that lies on it, in blue.
 * `write(c, w, h)` sets the font and draws them. `shade(c)` may draw the picture of the shade over it all.
 */
export function pressed(K, w, h, write, shade = null) {
  const t = K.canvasTex(w, h, (c) => {
    c.fillStyle = '#00F'; c.fillRect(0, 0, w, h); if (shade) { c.globalCompositeOperation = 'multiply'; shade(c); } c.globalCompositeOperation = 'lighten'; // now each colour goes to its own channel and leaves the others be
    c.fillStyle = '#FF0'; write(c, w, h);
  });
  t.colorSpace = K.THREE.NoColorSpace; return t;
}
/** Thick cotton paper with `words` from `pressed` in it. Its `uv` goes once over that picture, which is `wide` by `high` on the badge; its x and y are the badge's. */
export async function card(K, colour, words, wide, high) {
  const { THREE, C } = K, cotton = fibres(K), m = new THREE.MeshStandardMaterial({ color: colour, map: words, bumpMap: cotton, bumpScale: 0.9, roughness: 0.96, vertexColors: true }), ink = new THREE.Color(C.ink), sheet = `vec2( ${gl(wide / FIBRES)}, ${gl(high / FIBRES)} )`;
  const v3 = (a) => `vec3( ${a.map(gl).join(', ')} )`; await cotton.userData.ready;
  m.onBeforeCompile = (s) => {
    s.fragmentShader = 'uniform mat3 normalMatrix;\n' + s.fragmentShader; put(s, [
      // Turned away it grows grey, and there its cloudy look would be taken for dirt: so the fibres fade as it turns.
      ['map_fragment', `float near = smoothstep( 0.5, 0.94, dot( normalize( vNormal ), normalize( vViewPosition ) ) ); vec3 page = texture2D( map, vMapUv ).rgb; float sunk = textureLod( map, vMapUv, 3.0 ).g, ink = page.r * ( 1.45 - 0.45 * page.r );
        vec2 at = vMapUv * ${sheet}; float fibre = texture2D( bumpMap, at ).r, cloud = texture2D( bumpMap, at * 0.29 + 0.31, 2.0 ).r;
        vec2 rise = vec2( fibre - texture2D( bumpMap, at + vec2( 0.006, 0.0 ) ).r, fibre - texture2D( bumpMap, at + vec2( 0.0, 0.006 ) ).r );
        diffuseColor.rgb *= mix( ${v3(DEEP)}, vec3( 1.0 ), saturate( ( page.b - ${gl(DEEP[2])} ) / ${gl(1 - DEEP[2])} ) ) * mix( vec3( 0.80, 0.775, 0.735 ), vec3( 1.06 ), mix( 0.69, saturate( 0.32 + 0.7 * fibre + 0.2 * ( cloud - 0.45 ) ), 0.25 + 0.75 * near ) ) * ( 1.0 - 0.12 * sunk );
        diffuseColor.rgb = mix( diffuseColor.rgb, ${v3(ink.toArray())} * ( 0.6 + 0.9 * fibre ), ink );`],
      // How steep the paper is round the type comes from the picture's own smaller copy, which is soft, so nothing has to be blurred. Where it is pressed flat the fibres lie closer.
      ['normal_fragment_maps', `vec2 px = 4.0 / vec2( textureSize( map, 0 ) ), slope = 0.5 * vec2( textureLod( map, vMapUv + vec2( px.x, 0.0 ), 2.0 ).g - textureLod( map, vMapUv - vec2( px.x, 0.0 ), 2.0 ).g, textureLod( map, vMapUv + vec2( 0.0, px.y ), 2.0 ).g - textureLod( map, vMapUv - vec2( 0.0, px.y ), 2.0 ).g ) + bumpScale * ( 1.0 - 0.6 * sunk ) * ( 0.1 + 0.8 * near ) * rise;
        normal = normalize( normal + normalMatrix * vec3( slope, 0.0 ) );`],
    ]);
  };
  m.customProgramCacheKey = () => `card${wide}${high}`; return m;
}
