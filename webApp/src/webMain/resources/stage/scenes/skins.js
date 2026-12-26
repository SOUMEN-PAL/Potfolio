// The skins of the badge's plastics and rubbers: the moulded shells, the letters' soft touch, the cloth pressed into the plaque, dry
// rubber, unglazed chalk, and the felt and enamel of the cat on its pin. Their grain is modelled in Blender (skins-map.js, by
// scripts/badge/skins.py) and laid on here. All of it is matt: what tells them apart is how the light catches on each.
//
//   const S = await makeSkins(K); mesh(S.lay(frame, 'shell'), S.all())           the corners bring their colours along
//   mesh(mergeGeometries([S.lay(tile, 'plaque'), S.lay(sp, 'ink')]), S.all())      several in one mesh, each keeps its own skin
//   mesh(mergeGeometries([S.lay(plate, 'chalk'), S.lay(head, 'rubber')]), S.solids())  the same for the solid ones
import { SKINS } from './skins-map.js';

/**
 * sheet: which one of the picture, from the top. span: how much of the badge it covers, in the stage's units. steep: how strongly it stands out.
 * rough: how matt. deep: how much darker its low places are. velvet: how light its edges are, seen from the side.
 * solid: it is looked at from all around, so its sheet comes from three sides at once. The others have it laid on, which keeps the grain whole on their edges;
 * flat: straight down, as cloth is pressed into a dent. lip: it is smooth where it goes down into a hole, for there the light ends, and a grain would make that border look torn.
 * The letters are one stuff in two colours, but on white the same grain shows less.
 */
const KINDS = {
  shell: { sheet: 0, span: 0.235, steep: 0.13, rough: 0.78, deep: 0.7, velvet: 0.05, lip: true },
  plaque: { sheet: 1, span: 0.3, steep: 0.09, rough: 0.86, deep: 1.15, velvet: 0, flat: true },
  white: { sheet: 2, span: 0.18, steep: 0.12, rough: 0.82, deep: 0.5, velvet: 0.75 },
  ink: { sheet: 2, span: 0.18, steep: 0.045, rough: 0.82, deep: 0.25, velvet: 0.75 },
  rubber: { sheet: 3, span: 0.21, steep: 0.1, rough: 0.92, deep: 0.3, velvet: 0.16, solid: true },
  chalk: { sheet: 4, span: 0.3, steep: 0.16, rough: 0.96, deep: 0.5, velvet: 0, solid: true },
  felt: { sheet: 2, span: 0.08, steep: 0.28, rough: 0.9, deep: 0.35, velvet: 0.9 },
  disc: { sheet: 2, span: 0.075, steep: 0.17, rough: 0.92, deep: 0.35, velvet: 0 },
  enamel: { sheet: 2, span: 0.12, steep: 0.05, rough: 0.68, deep: 0.03, velvet: 0 },
};
const N = 128, SHEETS = 5, NAMES = Object.keys(KINDS), each = (type, f) => `${type}[${NAMES.length}](${NAMES.map((k) => `${type}(${f(KINDS[k]).map((v) => v.toFixed(3)).join()})`).join()})`;
const VERTEX = [['#include <common>', '#include <common>\nattribute vec3 skin; varying vec3 vSkin, vAt;'], ['#include <begin_vertex>', '#include <begin_vertex>\nvSkin = skin; vAt = position;']];
const FRAGMENT = [
  ['#include <common>', `#include <common>
uniform mediump sampler2DArray skins; uniform bool solid; uniform vec4 pin; varying vec3 vSkin, vAt;
const vec4 SKIN_A[${NAMES.length}] = ${each('vec4', (k) => [k.sheet, k.span, k.steep, k.rough])}; const vec2 SKIN_B[${NAMES.length}] = ${each('vec2', (k) => [k.deep, k.velvet])};
vec2 rise( vec4 g, vec2 at ) { vec2 s = g.xy * 8.0 - 4.0; return vec2( dot( s, dFdx( at ) ), dot( s, dFdy( at ) ) ); }`],
  // The grain changes the way the surface faces. What of it is too small to see from this far makes the surface more matt instead: so it neither flickers nor turns smooth.
  ['#include <normal_fragment_maps>', `{ int kind = int( vSkin.z + 0.5 ); vec4 A = SKIN_A[ kind ], g; vec2 B = SKIN_B[ kind ], climb;
  if ( solid ) { vec3 f = pow( abs( normalize( cross( dFdx( vAt ), dFdy( vAt ) ) ) ), vec3( 6.0 ) ); f /= f.x + f.y + f.z; vec4 a = texture( skins, vec3( vAt.yz / A.y, A.x ) ), b = texture( skins, vec3( vAt.zx / A.y, A.x ) ), c = texture( skins, vec3( vAt.xy / A.y, A.x ) );
    g = a * f.x + b * f.y + c * f.z; climb = rise( a, vAt.yz ) * f.x + rise( b, vAt.zx ) * f.y + rise( c, vAt.xy ) * f.z; }
  else { g = texture( skins, vec3( vSkin.xy / A.y, A.x ) ); climb = rise( g, vSkin.xy ); }
  float edge = 1.0 - saturate( dot( normal, normalize( vViewPosition ) ) ), calm = ( 1.0 - edge ) * ( 1.0 - edge ), rim = edge * edge * edge * edge, keep = 1.0 - 2.5 * ( vSkin.z - float( kind ) ), k = A.z * calm * ( 1.0 - edge ) * keep; vec2 s = g.xy * 8.0 - 4.0; // seen from the side it is quieter, or it would flicker as the badge turns
  diffuseColor.rgb *= 1.0 + B.x * calm * keep * ( g.b - 0.5 ); diffuseColor.rgb = mix( diffuseColor.rgb, vec3( 0.95 ), 0.5 * B.y * rim ); totalEmissiveRadiance += 0.15 * B.y * rim; // short hairs at the edge catch the light, in the shade too
  float up = pin.z + 0.066 * ( vAt.x - pin.x ) - vAt.z; if ( pin.w > 0.0 && up > 0.0 ) diffuseColor.rgb *= 1.0 - 0.42 * ( 1.0 - smoothstep( - 0.3 * up, 0.3 * up, distance( vAt.xy, pin.xy + up * vec2( 0.66, -0.82 ) ) - pin.w ) ); // what lies under the pin and beside it. The page's own shadows are too coarse for something so low
  vec3 px = dFdx( - vViewPosition ), py = dFdy( - vViewPosition ), a = cross( py, normal ), b = cross( normal, px ); float d = dot( px, a ) * faceDirection;
  normal = normalize( abs( d ) * normal - sign( d ) * k * ( climb.x * a + climb.y * b ) );
  roughnessFactor = min( 1.0, pow( pow( A.w, 4.0 ) + k * k * max( 0.0, g.a * 8.0 - dot( s, s ) ), 0.25 ) ); }`],
];

/** The sheets as one stack for the graphics card. Red and green are the slopes, blue the height, and alpha the slopes squared, which tells from afar how much of them can't be seen. */
async function stack(THREE) {
  const im = new Image(); im.src = SKINS; await im.decode();
  const g = new OffscreenCanvas(N, SHEETS * N).getContext('2d', { willReadFrequently: true }); g.drawImage(im, 0, 0); // a canvas of the page holds a slow phone up for 70 ms here, this one for 1
  const out = new Uint8ClampedArray(N * N * SHEETS * 4), m = N - 1; let o = 0;
  for (let sheet = 0; sheet < SHEETS; sheet++) {
    const px = g.getImageData(0, sheet * N, N, N).data;
    for (let y = 0; y < N; y++) for (let x = 0; x < N; x++, o += 4) {
      const a = (px[(y * N + ((x + 1) & m)) * 4] - px[(y * N + ((x - 1) & m)) * 4]) / 40, b = (px[(((y + 1) & m) * N + x) * 4] - px[(((y - 1) & m) * N + x) * 4]) / 40;
      out[o] = 127.5 + a * 31.875; out[o + 1] = 127.5 + b * 31.875; out[o + 2] = px[(y * N + x) * 4]; out[o + 3] = (a * a + b * b) * 31.875;
    }
  }
  const t = new THREE.DataArrayTexture(out, N, N, SHEETS); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.magFilter = THREE.LinearFilter; t.minFilter = THREE.LinearMipmapLinearFilter; t.generateMipmaps = true; t.needsUpdate = true; return t;
}

/** Loads the sheets once, for one scene: they go when its materials do. Without them everything is there, only smooth. */
export async function makeSkins({ THREE, clamp, smooth }) {
  const skins = await stack(THREE).catch((e) => { console.warn('skins', e); return null; }), made = new Map();
  /** One program does for all of them. */
  const skin = (solid, pin = [0, 0, 0, 0]) => {
    const key = `${solid}${pin}`; if (made.has(key)) return made.get(key);
    const m = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.8 }); made.set(key, m); if (!skins) return m;
    m.skins = skins; m.customProgramCacheKey = () => 'skins';
    m.onBeforeCompile = (s) => { s.uniforms.skins = { value: skins }; s.uniforms.solid = { value: solid }; s.uniforms.pin = { value: new THREE.Vector4(...pin) }; for (const [a, b] of VERTEX) s.vertexShader = s.vertexShader.replace(a, b); for (const [a, b] of FRAGMENT) s.fragmentShader = s.fragmentShader.replace(a, b); }; return m;
  };
  /** Gets a geometry ready. `kind` may be a list of [how many corners, kind]. If it isn't solid it has to face +z: then the sheet lies flat on its front and folds down over its sides, so it goes round every edge without a seam. */
  const lay = (g, kind) => {
    const P = g.attributes.position, n = P.count, skin = new Float32Array(n * 3); let at = 0; if (!Array.isArray(kind)) kind = [[n, kind]];
    for (const [many, k] of kind) for (const to = at + many; at < to; at++) skin[at * 3 + 2] = NAMES.indexOf(k); kind = kind[0][1];
    if (!KINDS[kind].solid) { const W = g.attributes.normal, down = KINDS[kind].flat ? 0 : 1; let top = -Infinity; for (let i = 0; i < n; i++) top = Math.max(top, P.getZ(i)); for (let i = 0; i < n; i++) { const h = down * (top - P.getZ(i)); skin[i * 3] = P.getX(i) + h * W.getX(i); skin[i * 3 + 1] = P.getY(i) + h * W.getY(i); if (KINDS[kind].lip && W.getX(i) * P.getX(i) + W.getY(i) * P.getY(i) < 0) skin[i * 3 + 2] += 0.4 * smooth(clamp((0.997 - W.getZ(i)) / 0.07)); } } // that part of its number says how much of the grain is gone
    g.setAttribute('skin', new THREE.BufferAttribute(skin, 3)); return g;
  };
  return { lay, /** `pin`: [x, y, height, radius] of a round thing that lies on them, and keeps the light from what is under it. */ all: (pin) => skin(false, pin), solids: () => skin(true) };
}
