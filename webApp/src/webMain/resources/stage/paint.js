// The paint that runs over the clay which stood in a scene's place (unpainted.js), once the scene is built. engine.js draws it, right
// over the scene.
import { THREE } from './kit.js';

/**
 * In seconds: the paint over the clay, and the clay fading away where nothing runs. The most that a frame counts for, in ms: the first
 * ones, in which the graphics card gets the whole scene, are no reason to jump, but on a slow phone all of them take long.
 */
const PAINT = 0.5, FADE = 0.28, HITCH = 34, SLOW = 150;
/**
 * The clay on the page and the paint's own have to change places without a gap. Firefox puts this canvas on the screen by itself, up
 * to a few frames after what the page changes at the same time. So for three frames the page's clay is seen through the canvas, from
 * frame LEAD on the canvas shows it too, but only what is solid of it, and when both have been there for BOTH ms the page's goes. The
 * paint has begun meanwhile, but gets no further than to BEGUN of its time: where it has run, the page's clay would shine through the
 * scene's soft shadows.
 */
const LEAD = 4, BOTH = 50, BEGUN = 0.16;

const vertexShader = 'void main() { gl_Position = vec4(position.xy, 0.0, 1.0); }';
// Everything is in CSS px from the browser window's top left. `m` is how much of a place is painted. Clay less solid than `sure` isn't drawn.
// `under` is a picture of the scene, taken when its place was `was.xy` px from where it is now, in a browser window of `was.zw`.
const fragmentShader = `
uniform sampler2D map, under; uniform vec4 at, was; uniform vec2 from; uniform float tall, px, reach, evenly, full, unit, light, blur, sill, apart, sure;
float die(vec2 p) { p = fract(p * vec2(0.1031, 0.11369)); p += dot(p, p.yx + 19.19); return fract((p.x + p.y) * p.x); }
float soft(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f); return mix(mix(die(i), die(i + vec2(1, 0)), f.x), mix(die(i + vec2(0, 1)), die(i + vec2(1, 1)), f.x), f.y) - 0.5; }
// How black the paint is thereabouts. A deep colour isn't.
float inky(vec2 p) { p += was.xy; vec4 c = textureLod(under, vec2(p.x, was.w - p.y) / was.zw, log2(0.2 * unit * px)); c.rgb /= max(c.a, 0.01); float most = max(c.r, max(c.g, c.b)); return smoothstep(0.55, 0.35, most) * smoothstep(0.3, 0.12, most - min(c.r, min(c.g, c.b))); }
void main() {
  vec2 p = vec2(gl_FragCoord.x, tall * px - gl_FragCoord.y) / px, q = (p - at.xy) / at.zw;
  vec4 clay = textureLod(map, vec2(q.x, 1.0 - q.y), 0.0) * (q == clamp(q, 0.0, 1.0) ? full : 0.0);
  float solid = smoothstep(0.7, 1.0, clay.a); clay *= step(sure, clay.a);
  // For whoever wants no motion the scene stands ready in another pose than the clay: that goes first, and then the scene comes, or both would be seen through each other.
  #ifdef WIPE
    float m = mix(evenly, smoothstep(0.4, 1.0, evenly), apart);
  #else
    float m = mix(evenly, smoothstep(0.0, 0.6, evenly), apart);
  #endif
  float rim = 0.0, dusk = 0.0;
  if (evenly < 0.0) {
    // It runs over what faces up first, and gets into the folds last; its edge is as uneven as that of something thick and wet.
    vec4 vague = textureLod(map, vec2(q.x, 1.0 - q.y), blur); float bright = vague.a > 0.02 ? clamp(dot(vague.rgb / vague.a, vec3(0.3333)) - light, -0.3, 0.3) * min(1.0, vague.a * 2.0) : 0.0;
    float d = distance(p, from) - reach + (soft(p / unit * 0.9) * 1.0 + soft(p / unit * 2.6 + 7.0) * 0.2 - bright * 1.4) * unit;
    // In px across the edge, however fast the front runs there. In the soft shadows on the bare ground it has no edge.
    vec2 up = vec2(dFdx(d), -dFdy(d)) * px; float fast = length(up); d /= clamp(fast, 0.5, 4.0); float wide = mix(0.3 * unit, 1.0, solid);
    m = smoothstep(wide, -wide, d); rim = smoothstep(-0.13 * unit, 0.0, d); dusk = smoothstep(0.12 * unit, 0.0, d);
    // Around black paint that broad gleam and shade look like soot. There the shade is thin, and only what faces the lamp gleams, as on a wet drop.
    if (solid * rim * dusk > 0.0) {
      float ink = inky(p), lit = smoothstep(-0.1, 1.0, dot(up, vec2(-0.5, -0.86)) / max(fast, 0.001));
      rim = mix(rim, 2.4 * lit * smoothstep(-0.07 * unit, -0.03 * unit, d) * smoothstep(-0.008 * unit, -0.022 * unit, d), ink); dusk = mix(dusk, smoothstep(0.03 * unit, 0.0, d), ink);
    }
    rim *= solid * m; dusk *= solid;
  }
  if (p.y >= sill) m = 1.0;
  #ifdef WIPE
    gl_FragColor = vec4(0.0, 0.0, 0.0, m);
  #else
    gl_FragColor = clay * (1.0 - m); gl_FragColor.rgb *= 1.0 - 0.2 * dusk; gl_FragColor.rgb += rim * 0.2;
  #endif
}`;

export function makePaint(renderer, reduced) {
  const uniforms = Object.fromEntries(['map', 'under', 'at', 'was', 'from', 'tall', 'px', 'reach', 'evenly', 'full', 'unit', 'light', 'blur', 'sill', 'apart', 'sure'].map((k) => [k, { value: k === 'at' || k === 'was' ? new THREE.Vector4() : k === 'from' ? new THREE.Vector2() : k === 'map' || k === 'under' ? null : 0 }]));
  const { ZeroFactor: O, OneFactor: I, SrcAlphaFactor: A } = THREE, coat = (src, dst, defines = {}) => new THREE.ShaderMaterial({ uniforms, defines, vertexShader, fragmentShader, depthTest: false, depthWrite: false, transparent: true, toneMapped: false, blending: THREE.CustomBlending, blendSrc: src, blendDst: dst, blendSrcAlpha: src, blendDstAlpha: dst });
  // Two coats: the first takes the scene away where it isn't painted yet, the second puts the clay there.
  const wipe = coat(O, A, { WIPE: '' }), add = coat(I, I), sheet = new THREE.Mesh(new THREE.PlaneGeometry(2, 2), wipe), scene = new THREE.Scene().add(sheet), camera = new THREE.Camera(); sheet.frustumCulled = false; scene.matrixWorldAutoUpdate = false;
  const draw = (...coats) => { for (sheet.material of coats) renderer.render(scene, camera); };
  function aim(r, at, W, H) { uniforms.at.value.set(r.x + at[0], r.y + at[1], at[2], at[3]); uniforms.tall.value = H; uniforms.px.value = renderer.getPixelRatio(); renderer.setViewport(0, 0, W, H); }
  // Its programs are made while the scene is still being built, not in the frame that shows it.
  for (sheet.material of [wipe, add]) renderer.compileAsync(scene, camera).catch(() => {});

  return {
    /** clay is what unpainted.js gives for a scene that is ready. */
    begin(clay) {
      if (!clay) return null; const map = new THREE.CanvasTexture(clay.picture); map.premultiplyAlpha = true; map.minFilter = THREE.LinearMipmapLinearFilter; map.colorSpace = THREE.NoColorSpace; const wide = clay.picture.width; map.onUpdate = clay.sent; const c = new THREE.Color(clay.ground); c.convertLinearToSRGB();
      const evenly = reduced || clay.full < 0.6; // Clay that has hardly shown yet only fades.
      return { map, clay, under: null, was: null, t: 0, n: 0, both: 0, sec: reduced ? FADE * 1.4 : evenly ? FADE : PAINT, evenly, apart: +reduced, full: clay.full, unit: clay.unit, light: (c.r + c.g + c.b) / 3, blur: Math.log2(Math.max(1, 0.22 * clay.unit * wide / clay.at[2])), end() { map.dispose(); this.under?.dispose(); uniforms.map.value = uniforms.under.value = null; clay.done(); } };
    },
    /** The scene has just been drawn into its window r: covers what the paint hasn't reached. False when all is painted, and wet.end() is due. */
    over(wet, r, ms, W, H) {
      const n = ++wet.n, begun = wet.evenly ? 0 : BEGUN; if (n > LEAD) wet.both += ms; const alone = n > LEAD + 1 && wet.both >= BOTH; wet.t = n === 1 ? 0 : Math.min(alone ? 1 : begun, wet.t + Math.min(ms, n > 3 ? SLOW : HITCH) / 1000 / wet.sec); if (wet.t === 1) return false;
      const { clay, t } = wet, { at } = clay; aim(r, at, W, H); uniforms.map.value = wet.map; uniforms.full.value = wet.full; uniforms.unit.value = wet.unit; uniforms.light.value = wet.light; uniforms.blur.value = wet.blur; uniforms.sill.value = clay.sill === undefined ? 1e6 : r.y + clay.sill; uniforms.evenly.value = wet.evenly ? t : -1; uniforms.apart.value = wet.apart; uniforms.sure.value = n < LEAD ? 2 : alone ? 0 : 0.98;
      if (!wet.evenly) {
        // Whether the paint is black at its edge only a picture of the scene can tell. That stands still meanwhile, so one will do: the first frame takes it, which is a long one anyway.
        if (!wet.under) { const { width, height } = renderer.domElement, under = wet.under = new THREE.FramebufferTexture(width, height); under.minFilter = THREE.LinearMipmapLinearFilter; under.magFilter = THREE.LinearFilter; under.generateMipmaps = true; renderer.copyFramebufferToTexture(under); under.needsUpdate = true /* so that its smaller copies are made */; wet.was = [r.x, r.y, W, H]; }
        const [x0, y0, w, h] = wet.was; uniforms.under.value = wet.under; uniforms.was.value.set(x0 - r.x, y0 - r.y, w, h);
        const [x, y] = clay.from; uniforms.from.value.set(r.x + x, r.y + y); let far = 0; for (const [cx, cy] of [[Math.max(0, at[0]), Math.max(0, at[1])], [Math.min(r.w, at[0] + at[2]), Math.max(0, at[1])], [Math.max(0, at[0]), Math.min(r.h, at[1] + at[3])], [Math.min(r.w, at[0] + at[2]), Math.min(r.h, at[1] + at[3])]]) far = Math.max(far, Math.hypot(cx - x, cy - y));
        const e = t * t * (3 - 2 * t) * 0.6 + t * 0.4; uniforms.reach.value = -0.7 * wet.unit + e * (far + 2.1 * wet.unit);
      }
      draw(wipe, add); if (alone) clay.hide(); return true;
    },
    free() { for (const m of [wipe, add]) m.dispose(); sheet.geometry.dispose(); },
  };
}
