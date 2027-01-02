// What Pip's light does in the room besides falling on things: his beams in the air with the lanes that the toys cut into them, the dust in
// them, the toys' shadows on the wall, the light he drags in or throws out, and the glare of an eye that looks our way.
import { THREE } from '../kit.js';
import { PAGE, LAMP } from './night.js';

export function makeBeams(shared) {
  const V = THREE.Vector3;
  const ADD = { transparent: true, depthWrite: false, toneMapped: false, blending: THREE.CustomBlending, blendSrc: THREE.OneFactor, blendDst: THREE.OneFactor, blendSrcAlpha: THREE.ZeroFactor, blendDstAlpha: THREE.OneFactor };
  const extra = (m, order, scene) => { m.userData.halo = true; m.frustumCulled = false; m.renderOrder = order; m.visible = false; scene.add(m); return m; };
  const GRAIN = 'float grain(vec2 p) { return fract(52.9829189 * fract(dot(p, vec2(.06711056, .00583715)))); }', FULL = 'void main() { gl_Position = vec4(position.xy, 0., 1.); }';
  /** The light in the air: at half the size, every pixel's line of sight is walked through the room, and at each step it is asked whether his beams get there. So whatever stands in them cuts a dark lane. */
  function shafts(scene, bare, hide) {
    const deep = new THREE.WebGLRenderTarget(4, 4, { depthTexture: new THREE.DepthTexture(4, 4), generateMipmaps: false }), air = new THREE.WebGLRenderTarget(4, 4, { depthBuffer: false, generateMipmaps: false }); deep.depthTexture.minFilter = deep.depthTexture.magFilter = THREE.NearestFilter;
    const half = { value: new THREE.Vector2(4, 4) }, uAmount = { value: 0 }, uWallZ = { value: 10 }, march = new THREE.ShaderMaterial({ depthTest: false, depthWrite: false, toneMapped: false, uniforms: { ...shared, uHalf: half, uDeep: { value: deep.depthTexture }, uAmount, uWallZ }, vertexShader: FULL,
      fragmentShader: `${LAMP}uniform vec2 uHalf; uniform sampler2D uDeep; uniform float uAmount, uWallZ; ${GRAIN}
        float open1(vec3 P) { vec4 c = uReachM * vec4(P, 1.); if (c.w < .13) return 1.; vec3 s = c.xyz / c.w * .5 + .5; if (s.x < 0. || s.y < 0. || s.x > 1. || s.y > 1.) return 1.; return step(s.z - .0016 / max(c.w, .4), texture2D(uReach, s.xy).r); }
        void main() { vec2 uv = gl_FragCoord.xy / uHalf; float z = 2. * uCam.z * uCam.w / (uCam.w + uCam.z - (texture2D(uDeep, uv).r * 2. - 1.) * (uCam.w - uCam.z)), end = min(z, uWallZ), start = min(end, min(-uSrc[0].z, -uSrc[1].z) - 1.1), len = (end - start) / 32.; vec3 ray = vec3((uv * 2. - 1.) * uCam.xy, -1.); float sum = 0., at = start + len * grain(gl_FragCoord.xy);
          for (int i = 0; i < 32; i++) { vec3 P = ray * at; at += len; float k = max(beamAt(0, P), beamAt(1, P)); if (k < .004) continue; float a = min(distance(P, uSrc[0]), distance(P, uSrc[1])); sum += k * open1(P) / (.3 + a * a * .26); }
          float v = 1. - exp(-sum * len * .95 * uAmount); gl_FragColor = vec4(vec3(v + (grain(gl_FragCoord.yx + 9.) - .5) / 255.), 1.); }` }), paint = extra(new THREE.Mesh(new THREE.PlaneGeometry(2, 2), new THREE.ShaderMaterial({ ...ADD, depthTest: false, uniforms: { ...shared, uAir: { value: air.texture } }, vertexShader: FULL,
      fragmentShader: `${PAGE}uniform sampler2D uAir; uniform vec2 uRes; ${GRAIN} void main() { vec2 uv = gl_FragCoord.xy / uRes, e = 1. / uRes; float v = texture2D(uAir, uv).r * .2; for (int i = 0; i < 8; i++) { float a = float(i) * .7854 + .3; v += texture2D(uAir, uv + e * vec2(cos(a), sin(a)) * (i % 2 == 0 ? 3.2 : 5.6)).r * .1; } if (v < .003) discard; gl_FragColor = vec4(mix(vec3(1., .6, .22), vec3(1., .9, .62), v) * v * mix(1., .3, pageLit()) + (grain(gl_FragCoord.xy) - .5) / 200., 0.); }` })), 20, scene);
    const alone = new THREE.Scene(), eye = new THREE.Camera(); alone.add(new THREE.Mesh(paint.geometry, march)); alone.children[0].frustumCulled = false;
    const rest = () => { deep.depthTexture.dispose(); deep.dispose(); air.dispose(); }; return { paint, alone, eye, rest, free() { rest(); march.dispose(); }, draw(renderer, camera, amount, wallZ) {
      const w = Math.max(4, Math.round(shared.uRes.value.x / 2)), h = Math.max(4, Math.round(shared.uRes.value.y / 2)); if (w !== half.value.x || h !== half.value.y) { half.value.set(w, h); deep.setSize(w, h); air.setSize(w, h); } uAmount.value = amount; uWallZ.value = camera.position.z - wallZ;
      hide(() => { scene.overrideMaterial = bare; renderer.setRenderTarget(deep); renderer.clear(); renderer.render(scene, camera); scene.overrideMaterial = null; }); renderer.setRenderTarget(air); renderer.clear(); renderer.render(alone, eye); renderer.setRenderTarget(null);
    } };
  }
  /** Dust, which only shows where his beams touch it. */
  function motes(scene, n = 340) {
    const g = new THREE.BufferGeometry(), at = new Float32Array(n * 3), s = new Float32Array(n), r = (i, k) => { const x = Math.sin(i * 12.9898 + k * 78.233) * 43758.5453; return x - Math.floor(x); }; for (let i = 0; i < n; i++) { at.set([r(i, 1), r(i, 2), r(i, 3)], i * 3); s[i] = r(i, 4); } g.setAttribute('position', new THREE.BufferAttribute(at, 3)); g.setAttribute('seed', new THREE.BufferAttribute(s, 1));
    const m = extra(new THREE.Points(g, new THREE.ShaderMaterial({ ...ADD, uniforms: { ...shared, uTime: { value: 0 }, uSpan: { value: new THREE.Vector2(4, 3) } }, vertexShader: `uniform float uTime; uniform vec2 uSpan, uRes; attribute float seed; varying vec3 vP; varying float vS; void main() { vec3 p = position; p.x = fract(p.x + uTime * .012 * (seed - .3)); p.y = fract(p.y + uTime * .02 * (.4 + seed)); vec3 w = vec3((p.xy * 2. - 1.) * uSpan, mix(-2.1, 2.4, p.z)); w += .06 * sin(uTime * (.7 + seed) + position.yzx * 40.); vec4 c = modelViewMatrix * vec4(w, 1.); vP = c.xyz; vS = seed; gl_Position = projectionMatrix * c; gl_PointSize = (2.2 + 5.4 * seed * seed) * uRes.y / 900. * 9. / -c.z; }`,
      fragmentShader: `${LAMP}varying vec3 vP; varying float vS; void main() { float k = max(beamAt(0, vP), beamAt(1, vP)) * uOn; if (k < .02) discard; k *= seenBy(vP) * smoothstep(1., .1, length(gl_PointCoord * 2. - 1.)) / (.5 + .25 * distance(vP, uSrc[0])); gl_FragColor = vec4(vec3(1., .86, .56) * k * (.7 + 1.1 * vS), 0.); }` })), 21, scene); return m;
  }
  /** On the wall round him: the light being dragged in or thrown out, and the hot edge of the day. */
  const gust = (scene, z) => { const m = extra(new THREE.Mesh(new THREE.PlaneGeometry(60, 40), new THREE.ShaderMaterial({ ...ADD, uniforms: { uC: { value: new V() }, uR: { value: 0 }, uFlow: { value: 0 }, uAmount: { value: 0 }, uRim: { value: 0 }, uEdgeHue: shared.uEdgeHue }, vertexShader: 'varying vec2 w; void main() { w = position.xy; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.); }',
    fragmentShader: `uniform vec3 uC, uEdgeHue; uniform float uR, uFlow, uAmount, uRim; varying vec2 w; float h(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }
      float n(vec2 p, float per) { vec2 i = floor(p), f = fract(p); f = f * f * (3. - 2. * f); float x = mod(i.x, per), y = mod(i.x + 1., per); return mix(mix(h(vec2(x, i.y)), h(vec2(y, i.y)), f.x), mix(h(vec2(x, i.y + 1.)), h(vec2(y, i.y + 1.)), f.x), f.y); }
      void main() { vec2 d = w - uC.xy; float r = length(d), l = log(max(r, .05)), a = atan(d.y, d.x) / 6.28318 + .5; a = fract(a + .09 * l); float s = n(vec2(a * 46., l * 1.7 + uFlow), 46.) * .6 + n(vec2(a * 110., l * 2.6 + uFlow * 1.5 + 7.), 110.) * .5;
        s = pow(clamp(s, 0., 1.), 5.) * .8 * uAmount * smoothstep(.5, 1.7, r) * smoothstep(uR + .05, uR - .5, r); float o = r - uR, e = uRim * (.75 * exp(-abs(o) * 8.) + .22 * exp(-max(o, 0.) * 1.5) * step(0., o)); gl_FragColor = vec4(vec3(1., .62, .34) * s + uEdgeHue * e * .6 + (h(gl_FragCoord.xy) - .5) / 255., 0.); }` })), -9, scene); m.position.z = z; return m; };
  /** The shadow of a letter on the daylit wall. */
  const shadeBase = new THREE.ShaderMaterial({ transparent: true, depthWrite: false, toneMapped: false, uniforms: { uDark: { value: 0 } }, vertexShader: 'void main() { gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.); }', fragmentShader: `${PAGE}uniform float uDark; void main() { gl_FragColor = vec4(.16, .03, .02, uDark * pageLit()); }` });
  const shade = () => { const m = shadeBase.clone(); Object.assign(m.uniforms, { uOval: shared.uOval, uSpark: shared.uSpark, uLevel: shared.uLevel, uFlood: shared.uFlood, uIn: shared.uIn }); return m; };
  /** The glare of an eye that looks our way. */
  const glare = (scene) => extra(new THREE.Mesh(new THREE.PlaneGeometry(2, 2), new THREE.ShaderMaterial({ ...ADD, depthTest: false, uniforms: { uAmount: { value: 0 }, uSize: { value: 1 } },
    vertexShader: 'uniform float uSize; varying vec2 q; void main() { q = position.xy; vec4 c = modelViewMatrix * vec4(0., 0., 0., 1.); c.xy += position.xy * uSize; gl_Position = projectionMatrix * c; }',
    fragmentShader: 'uniform float uAmount; varying vec2 q; void main() { float d = min(1., length(q)), e = 1. - d, a = .55 * pow(e, 7.) + .5 * pow(e, 2.6) * .45 + .3 * exp(-abs(q.y) * 34.) * pow(max(0., 1. - abs(q.x)), 2.); gl_FragColor = vec4(vec3(1., .88, .56) * a * uAmount * smoothstep(0., .1, e), 0.); }' })), 30, scene);
  /** The shadows of the toys on the wall. */
  const wall = (scene, z) => { const m = extra(new THREE.Mesh(new THREE.PlaneGeometry(60, 40), new THREE.ShaderMaterial({ transparent: true, depthWrite: false, toneMapped: false, uniforms: shared,
    vertexShader: 'void main() { gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.); }',
    fragmentShader: `${LAMP}uniform vec3 uWall; void main() { vec3 P = roomAt(); float c = max(beamAt(0, P), beamAt(1, P)) * uOn; if (c < .003) discard; gl_FragColor = vec4(uWall, .66 * c * (1. - seenBy(P))); }` })), -10, scene); m.position.z = z; return m; };
  return { shafts, motes, gust, shade, glare, wall };
}
