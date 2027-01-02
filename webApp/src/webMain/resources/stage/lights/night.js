// The opening at night. Everything keeps its daylight look where the lamp reaches, and where it doesn't, it is lit by what glows: the
// phone's screen, the light between its layers, and the toys that glow in the dark. Both are worked out in the toys' own shaders, so
// going from one to the other builds nothing new and can stop anywhere. By day none of this is used: the toys wear what they came in.
import { THREE } from '../kit.js';
const LIGHTS = 6;
export const PAGE = `uniform vec4 uOval[3]; uniform float uSpark, uLevel, uFlood, uIn;
/** How much daylight there is on the page behind a pixel: two eyes with a spark each, and a round one. The page draws the same. */
float pageLit() {
  if (uFlood > .5) return uLevel; float dark = 1., spark = 1.;
  for (int i = 0; i < 3; i++) { vec4 e = uOval[i]; if (e.z < .5 || e.w < .5) continue; vec2 d = gl_FragCoord.xy - e.xy; float s = clamp(e.z * .15, 5., 60.) / e.z, r = i < 2 ? min(e.z * .3, e.w * .36) * uSpark : 0.;
    float q = length(d / e.zw), o = smoothstep(.93, 1. + s, q); if (i == 2 && uIn > 0.) o = max(o, 1. - smoothstep(uIn - s, uIn + s, q)); dark *= o; if (r > .6) spark *= smoothstep(r, r + 3., distance(d, vec2(.3 * e.z, .42 * e.w))); }
  return (1. - dark) * spark;
}
`;
export const LAMP = `uniform float uLevel, uFlood, uSpark, uOn, uBallR, uHole, uWave, uEdge; uniform vec3 uSrc[2], uDir[2], uRight[2], uUp[2], uBall; uniform vec2 uTan, uRes; uniform vec4 uCam; uniform mat4 uReachM; uniform sampler2D uReach;
/** The point in the room behind a pixel, as the camera sees it. */
vec3 roomAt() { vec2 n = gl_FragCoord.xy / uRes * 2. - 1.; float z = 2. * uCam.z * uCam.w / (uCam.w + uCam.z - (gl_FragCoord.z * 2. - 1.) * (uCam.w - uCam.z)); return vec3(n * uCam.xy * z, -z); }
/** Whether one of Pip's beams points there: an oval cone from his eye, with the spark of the eye in it. */
float beamAt(int i, vec3 P) { vec3 v = P - uSrc[i]; float a = dot(v, uDir[i]); if (a < .12) return 0.; vec2 q = vec2(dot(v, uRight[i]), dot(v, uUp[i])) / (a * uTan); return (1. - smoothstep(.9, 1.09, length(q))) * mix(1., smoothstep(.27, .33, length((q - vec2(.3, .42)) * vec2(1., 1.6))), uSpark); }
/** Whether his light gets there, or something stands in its way. */
float seenBy(vec3 P) { vec4 c = uReachM * vec4(P, 1.); if (c.w < .13) return 1.; vec3 s = c.xyz / c.w * .5 + .5; if (s.x < 0. || s.y < 0. || s.x > 1. || s.y > 1.) return 1.; float sum = 0., soft = .0022;
  float a = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) * 6.283; mat2 m = mat2(cos(a), sin(a), -sin(a), cos(a)); float bias = .0016 / max(c.w, .4);
  sum += step(s.z - bias, texture2D(uReach, s.xy + m * vec2(soft, 0.)).r); sum += step(s.z - bias, texture2D(uReach, s.xy + m * vec2(-soft * .5, soft * .87)).r); sum += step(s.z - bias, texture2D(uReach, s.xy + m * vec2(-soft * .5, -soft * .87)).r); sum += step(s.z - bias, texture2D(uReach, s.xy).r); return sum * .25; }
float ballAt(vec3 P) { if (uBallR < .01) return 0.; float d = distance(P, uBall); return (1. - smoothstep(uBallR * .95 - .05, uBallR * 1.02 + .04, d)) * (uHole < .01 ? 1. : smoothstep(uHole - .22, uHole + .1, d)); }
/** The hot edge of it, where it passes. */
float edgeAt(vec3 P) { if (uBallR < .01 || uFlood > .5) return 0.; return uEdge * exp(-abs(distance(P, uBall) - uBallR) * 9.); }
/** How far the night has been switched on: it follows the ring, and what it reaches flares up first. */
float struck(vec3 P) { if (uWave > 90.) return 1.; float d = distance(P, uBall), w = smoothstep(uWave + .1, uWave - .5, d); return w * (1. + 1.3 * exp(-max(0., uWave - d) * 1.1)); }
/** The daylight on a point of a toy. N is where its surface faces: what is turned away from Pip stays dark. */
float litAt(vec3 P, vec3 N, float solid) {
  if (uFlood > .5) return uLevel; float b = ballAt(P), c = 0.;
  if (uOn > .01) { for (int i = 0; i < 2; i++) { float k = beamAt(i, P); if (k > .001) c = max(c, k * mix(1., smoothstep(-.12, .4, dot(N, normalize(uSrc[i] - P))), solid)); } if (c > .001) c *= seenBy(P) * uOn; }
  return 1. - (1. - b) * (1. - c);
}
`;
const PARS = `${LAMP}uniform vec4 uSpot; uniform vec3 uAt[${LIGHTS}], uHue[${LIGHTS}]; uniform float uNear[${LIGHTS}]; uniform vec3 uSky, uFloor, uGlow; uniform float uOwn, uCharge, uBlaze, uDepth, uFree, uFull, uChurn; uniform vec3 uBlazeHue, uMoon, uEdgeHue; uniform sampler2D uDusk, uBelly;
mat2 spin(float a) { return mat2(cos(a), sin(a), -sin(a), cos(a)); }
`;
const NIGHT = (kind, belly) => `{ vec3 room = roomAt(); float lit = litAt(room, ${kind === 'solid' ? 'normal, 1.' : 'vec3(0.), 0.'}); if (lit < .999) {
  float on = mix(struck(room), 1., uFree), dim = mix(.1, 1., min(1., on)); vec3 day = gl_FragColor.rgb * mix(vec3(1., .5, .34), vec3(1.), smoothstep(0., .85, lit)), night;
  ${kind === 'screen' ? 'night = texture2D(uDusk, vMapUv).rgb * mix(.12, 1., min(1.4, on)); if (uSpot.w > .002) { /* the visitor\'s lamp on the glass, and its reflection */ vec2 d = (gl_FragCoord.xy - uSpot.xy) / uSpot.z; float q = length(d), h = length((d - vec2(-.1, .3)) * vec2(1., 1.25)); night += vec3(1., .87, .68) * uSpot.w * (smoothstep(1., .84, q) * (.022 + .05 * exp(-q * q * 5.)) + .2 * exp(-h * h * 150.) + .09 * exp(-h * h * 18.)); }' : kind === 'sheen' ? 'night = day * .12;' : kind === 'flat' ? 'night = day * .8 * dim;' : `
  vec3 base = diffuseColor.rgb, N = normal, P = -vViewPosition; night = base * mix(uFloor, uSky, N.y * .5 + .5) * mix(.45, 1., min(1., on));
  for (int i = 0; i < ${LIGHTS}; i++) { vec3 d = uAt[i] - P; float q = dot(d, d); night += (base * .92 + .02) * uHue[i] * max(0., dot(N, d) * inversesqrt(q) * .85 + .15) / (1. + q * uNear[i]); }
  float face = .3 + .42 * max(0., N.z) + .28 * max(0., dot(N, vec3(-.45, .8, .4))); vec3 glow = (uGlow + base * uOwn) * uCharge * mix(.05, 1., on); night += glow * (face + .5 * pow(1. - max(0., N.z), 3.));
  #if NUM_SPOT_LIGHTS > 0 && NUM_SPOT_LIGHT_MAPS > 0 && defined(RE_Direct)
  /* the visitor's own lamp, see spot.js */ IncidentLight own; getSpotLightInfo(spotLights[0], P, own); if (own.visible) { vec3 hue = own.color * texture2D(spotLightMap[0], vSpotLightCoord[0].xy / vSpotLightCoord[0].w).rgb * .318;
    #ifdef USE_SHADOWMAP
    SpotLightShadow k = spotLightShadows[0]; hue *= getShadow(spotShadowMap[0], k.shadowMapSize, k.shadowIntensity, k.shadowBias, k.shadowRadius, vSpotLightCoord[0]);
    #endif
    /* what glows itself takes less of it, or it would go pale */ hue *= 1. - .7 * uOwn; night += hue * (base * max(0., dot(N, own.direction)) + .16 * pow(max(0., dot(N, normalize(own.direction + normalize(vViewPosition)))), 22.)); }
  #endif
  float side = 1. - max(0., N.z); night += base * vec3(.34, .33, .36) * pow(max(0., dot(N, vec3(-.38, .62, .69))), 1.6) * mix(.15, 1., min(1., on)); night += uMoon * (.35 + base) * side * side * smoothstep(-.1, .95, dot(N, vec3(-.42, .86, .28)));`}
  gl_FragColor.rgb = mix(night, day, lit); }
  ${kind === 'sheen' ? '' : `gl_FragColor.rgb += uEdgeHue * edgeAt(room) * .75;
  ${kind === 'solid' ? 'float up = pow(max(0., normal.z), uDepth), hub = up * up * up; vec3 rim = (.4 + .6 * up) * mix(vec3(.94, .72, .6), vec3(1.14, 1.75, 2.3), hub);' : 'vec3 rim = vec3(1.);'}
  ${belly ? `if (uFull > .01) { /* what he ate, as shadows on the inside of him */ vec2 n = normalize(vNormal).xy; n *= 1. + .3 * dot(n, n); float a = texture2D(uBelly, spin(uChurn) * n * .3 + .5).r, b = texture2D(uBelly, spin(-uChurn * .62 + 2.) * n * .41 + vec2(.21, .7)).r; rim *= 1. - uFull * max(a * .72, b * .4) * smoothstep(1.25, .8, length(n)); }` : ''}
  gl_FragColor.rgb = mix(gl_FragColor.rgb, uBlazeHue * rim * max(1., uBlaze), min(1., uBlaze));`} }
`;

export function makeNight() {
  const V = THREE.Vector3, shared = {
    uOval: { value: [0, 1, 2].map(() => new THREE.Vector4()) }, uOn: { value: 0 }, uBallR: { value: 0 }, uBall: { value: new V() }, uSrc: { value: [new V(), new V()] }, uDir: { value: [new V(), new V()] }, uRight: { value: [new V(), new V()] }, uUp: { value: [new V(), new V()] }, uTan: { value: new THREE.Vector2(1, 1) }, uRes: { value: new THREE.Vector2(1, 1) }, uCam: { value: new THREE.Vector4() }, uReachM: { value: new THREE.Matrix4() }, uReach: { value: null }, uWall: { value: new V() }, uIn: { value: 0 }, uSpot: { value: new THREE.Vector4() }, uHole: { value: 0 }, uWave: { value: 99 }, uEdge: { value: 0 }, uMoon: { value: new V(0.3, 0.33, 0.4) }, uEdgeHue: { value: new V(1.3, 0.72, 0.26) }, uBelly: { value: null }, uSpark: { value: 0 }, uLevel: { value: 1 }, uFlood: { value: 1 }, uDusk: { value: null }, uCharge: { value: 1 },
    uAt: { value: Array.from({ length: LIGHTS }, () => new V()) }, uHue: { value: Array.from({ length: LIGHTS }, () => new V()) }, uNear: { value: new Float32Array(LIGHTS).fill(1) },
    uSky: { value: new V(0.062, 0.066, 0.082) }, uFloor: { value: new V(0.02, 0.017, 0.018) },
  };
  /** Every mesh with what it wears by day and by night. */
  const pairs = []; let dressed = false;
  /** All of them wear the one or the other. In between, while the light goes, they need the night's. */
  const dress = (on) => { if (on === dressed) return; dressed = on; for (const [o, day, dark] of pairs) o.material = on ? dark : day; };
  /** One mesh for each of the night's materials, for the graphics card to get to know it before it is worn. */
  const fittings = () => { const seen = new Set(); return pairs.filter(([, , dark]) => !seen.has(dark) && seen.add(dark)); };
  /** own: how much a thing glows in its own colour. glow: in another one. blaze: the colour it shines in, by day too, as far as the answer's uBlaze says. */
  function wear(group, { own = 0, glow = [0, 0, 0], blaze = [1, 1, 1], free = false, belly = false, depth = 1 } = {}) {
    const mine = { uOwn: { value: own }, uGlow: { value: new V(...glow) }, uBlaze: { value: 0 }, uBlazeHue: { value: new V(...blaze) }, uFree: { value: free ? 1 : 0 }, uFull: { value: 0 }, uChurn: { value: 0 }, uDepth: { value: depth } }, worn = new Map();
    group.traverse((o) => {
      if (!o.isMesh || o.userData.halo || o.userData.worn) return; o.userData.worn = true; const old = o.material;
      if (!worn.has(old)) {
        const m = old.clone(), before = old.onBeforeCompile, key = old.customProgramCacheKey(), kind = o.userData.screen ? 'screen' : old.blending === THREE.AdditiveBlending ? 'sheen' : old.isMeshBasicMaterial ? 'flat' : 'solid';
        m.onBeforeCompile = (s, r) => { before.call(old, s, r); Object.assign(s.uniforms, shared, mine); s.fragmentShader = s.fragmentShader.replace('void main() {', `${PARS}void main() {`).replace('#include <opaque_fragment>', `#include <opaque_fragment>\n${NIGHT(kind, belly && old.isMeshPhysicalMaterial)}`); };
        m.customProgramCacheKey = () => `${key}|night${kind}${belly}`; worn.set(old, m);
      }
      pairs.push([o, old, worn.get(old)]); if (dressed) o.material = worn.get(old);
    });
    return mine;
  }
  /** Light in the air round something that glows. It only adds, also to the page behind. */
  const disc = new THREE.PlaneGeometry(2, 2);
  function halo(parent, size, hue, back = 0.4, free = false) {
    const m = new THREE.Mesh(disc, new THREE.ShaderMaterial({
      uniforms: { ...shared, uHue2: { value: new V(...hue) } }, transparent: true, depthWrite: false, toneMapped: false, blending: THREE.CustomBlending, blendSrc: THREE.OneFactor, blendDst: THREE.OneFactor, blendSrcAlpha: THREE.ZeroFactor, blendDstAlpha: THREE.OneFactor,
      vertexShader: `uniform float uWave; uniform vec3 uBall; varying vec2 q; varying float on; void main() { q = position.xy; vec4 c = modelViewMatrix * vec4(0., 0., 0., 1.); float d = distance(c.xyz, uBall); on = ${free ? '1.' : 'uWave > 90. ? 1. : smoothstep(uWave + .1, uWave - .5, d) * (1. + 1.6 * exp(-max(0., uWave - d) * 1.1))'}; c.xyz *= 1. + ${back.toFixed(2)} / length(c.xyz); c.xy += position.xy * ${size.toFixed(3)}; gl_Position = projectionMatrix * c; }`,
      fragmentShader: `${PAGE}uniform vec3 uHue2; uniform float uCharge; varying vec2 q; varying float on; float grain(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }
        void main() { float d = 1. - min(1., length(q)), a = d * d * (.35 + .65 * d) * (1. - pageLit()); gl_FragColor = vec4(uHue2 * uCharge * on * a + (grain(gl_FragCoord.xy) - .5) / 255. * step(.001, a), 0.); }`,
    })); m.userData.halo = true; m.frustumCulled = false; m.renderOrder = -5; parent.add(m); return m;
  }
  const free = () => { for (const [, , dark] of pairs) dark.dispose(); };
  return { shared, wear, dress, fittings, halo, free };
}
