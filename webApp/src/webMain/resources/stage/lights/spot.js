// The visitor's own light in the toys' world: a real lamp for each scene, which their mouse holds in front of it. It stands between the
// visitor and the toys, a little above where it points, so what it lights throws its shadow away from it, and the shadows swing as it
// moves. torch.js says where the mouse is and draws the light on the ground.
import { THREE, clamp, damp, lampsOf, lower } from '../kit.js';

/** How strong it is, what it takes from the other lamps meanwhile, and how dark its shadow is on a wall. */
const LIGHT = 7, TAKES = 0.22, SHADE = 0.62;
/** How far it is towards what it lights, seen from the camera, and how far above, both as a share of the way there. */
const NEAR = 0.44, LIFT = 0.2;

/** How bright it is from its middle (0) to its edge (1), as from a torch: a hot middle, an even field, and a faint ring before it ends. */
export const beam = (q) => { if (q >= 1) return 0; const e = Math.min(1, (1 - q) / 0.15), edge = e * e * (3 - 2 * e); return edge * (0.58 + 0.38 * Math.exp(-((q / 0.46) ** 2)) + 0.07 * Math.exp(-(((q - 0.8) / 0.06) ** 2))); };

export function makeSpots({ renderer, host, signal }) {
  const V = THREE.Vector3, rigs = new WeakMap(), ray = new V(), hand = new V(), at = new V(), from = new V(), eye = new V(), look = new V(), up = new V(), side = new V(), p = new V(), q = new V();
  const N = 256, dots = new Uint8Array(N * N * 4); for (let i = 0; i < N; i++) for (let j = 0; j < N; j++) { const v = beam(Math.hypot(i - N / 2 + 0.5, j - N / 2 + 0.5) / (N / 2 - 2)) * 255; dots.set([v, v, v, 255], (i * N + j) * 4); }
  const slide = new THREE.DataTexture(dots, N, N); slide.minFilter = slide.magFilter = THREE.LinearFilter; slide.needsUpdate = true; signal.addEventListener('abort', () => slide.dispose());

  function lamp() { const l = new THREE.SpotLight('#FFE6C4', 0, 0, 0.3, 0.06, 0); l.map = slide; l.castShadow = true; l.shadow.mapSize.set(768, 768); l.shadow.radius = 2.2; l.shadow.blurSamples = 22; l.shadow.bias = -0.0004; l.shadow.normalBias = 0.02; return l; }
  /** Where a scene has no floor but a wall (stage.wall, its z), the toys' shadows fall on that, and on the words there. stage.spot tells such a scene where on the canvas the light is. */
  function wall(z, uSpot) {
    const m = new THREE.ShadowMaterial({ transparent: true, depthWrite: false }), own = { uSpot, uDark: { value: 0 } };
    m.onBeforeCompile = (s) => { Object.assign(s.uniforms, own); s.fragmentShader = s.fragmentShader.replace('void main() {', 'uniform vec4 uSpot; uniform float uDark; void main() {').replace('gl_FragColor = vec4( color, opacity * ( 1.0 - getShadowMask() ) );', `gl_FragColor = vec4(0.);
      #if NUM_SPOT_LIGHT_SHADOWS > 0
        float d = length(gl_FragCoord.xy - uSpot.xy) / uSpot.z; SpotLightShadow k = spotLightShadows[0];
        if (d < 1.) gl_FragColor.a = uDark * smoothstep(1., .55, d) * (1. - getShadow(spotShadowMap[0], k.shadowMapSize, k.shadowIntensity, k.shadowBias, k.shadowRadius, vSpotLightCoord[0]));
      #endif`); };
    const w = new THREE.Mesh(new THREE.PlaneGeometry(60, 40), m); w.position.z = z; w.receiveShadow = true; w.renderOrder = -20; w.visible = false; w.userData.halo = true; return Object.assign(w, { own });
  }
  /** What a thing's shadow is drawn with, as three.js picks it. All of them are this one: it keeps the shaders that they need alive. */
  const deep = new THREE.MeshDepthMaterial(), aside = new THREE.WebGLRenderTarget(4, 4); signal.addEventListener('abort', () => { deep.dispose(); aside.dispose(); });
  const shade = (o, m) => Object.assign(o.customDepthMaterial ?? deep, { side: m.shadowSide ?? m.side, map: m.map ?? null, alphaMap: m.alphaMap ?? null, alphaTest: m.alphaToCoverage ? 0.5 : m.alphaTest, wireframe: !!m.wireframe });
  /** Without what the scene has noted on it, which needn't be fit for copying. */
  const copy = (o) => { const notes = o.userData; o.userData = {}; try { return o.clone(false); } finally { o.userData = notes; } };
  const idle = () => new Promise((r) => (window.requestIdleCallback ? requestIdleCallback((d) => r(d.timeRemaining()), { timeout: 120 }) : setTimeout(() => r(6), 12)));
  /** What is still to be drawn once on a stage of its own: the graphics card finishes a shader only when something is drawn with it. */
  const parts = [], trial = new THREE.PerspectiveCamera(); let hanging = false;
  /**
   * Hangs the lamp into a scene. One lamp more means other shaders for all that is in it. Made at once they would stop the page, so they
   * are made beforehand, a few at a time while nobody waits, then each is tried out, and only after the last one does the lamp go on.
   */
  async function hang(s) {
    const g = { light: lamp(), ready: false, k: 0, near: 1, far: 2, seen: -1e9, wall: s.wall === undefined ? null : wall(s.wall, s.spot) }; rigs.set(s, g); g.light.visible = false; s.scene.add(g.light, g.light.target); if (g.wall) s.scene.add(g.wall);
    const set = new THREE.Scene(), worn = new Set(), list = [], had = new Set(renderer.info.programs); set.environment = s.scene.environment; set.matrixWorldAutoUpdate = false; const small = (l) => { l.shadow.mapSize.set(16, 16); return l; };
    s.scene.traverse((o) => { if (!o.isLight || o === g.light) return; const c = copy(o); c.visible = true; for (let u = o; u; u = u.parent) if (!u.visible) c.visible = false; if (c.castShadow) small(c).shadow.autoUpdate = false; set.add(c); }); const mine = small(lamp()); mine.intensity = 1; mine.angle = 1.4; mine.position.set(0, 0, 50); set.add(mine); set.updateMatrixWorld(true); mine.target.updateMatrixWorld();
    s.scene.traverse((o) => { if (!(o.isMesh || o.isPoints || o.isLine || o.isSprite) || !o.material) return; const key = `${[o.material].flat().map((x) => x.uuid)}|${o.isInstancedMesh}|${!!o.instanceColor}|${o.castShadow}|${o.receiveShadow}|${Object.keys(o.geometry.attributes)}`; if (!worn.has(key)) { worn.add(key); list.push(o); } });
    let end = performance.now() + Math.min(8, await idle());
    for (const o of list) {
      if (signal.aborted || s.ended?.aborted || !rigs.has(s)) return; const rest = o.children, wears = o.material; o.children = [];
      try { renderer.compile(o, s.camera, set); if (o.isMesh && (o.castShadow || o.receiveShadow)) { renderer.setRenderTarget(aside); for (const m of [wears].flat()) { o.material = shade(o, m); renderer.compile(o, s.camera, set); } } } finally { renderer.setRenderTarget(null); o.material = wears; o.children = rest; }
      if (performance.now() > end) end = performance.now() + Math.min(8, Math.max(3, await idle()));
    }
    const made = renderer.info.programs.filter((x) => !had.has(x)); for (let n = 0; n < 200 && !made.every((x) => x.isReady()); n++) await new Promise((r) => setTimeout(r, 30));
    for (const o of list) if (!(o.material.transmission > 0)) parts.push({ s, set, o }); parts.push({ s, set, done() { for (const c of set.children) c.shadow?.dispose(); set.clear(); g.ready = true; } });
  }
  /** In each frame, before anything is drawn: hangs the lamp into the next scene, and tries out a few of the things in it, onto one pixel, for so many ms. True while there is more to do. */
  function prepare(stages, room) {
    if (host.busy) return false; if (!hanging && !parts.length) { const s = stages.find((x) => x.night && !rigs.has(x)); if (s) { hanging = true; hang(s).catch((e) => console.info('3D: no light from the mouse here.', e)).finally(() => { hanging = false; }); } }
    if (!parts.length) return hanging; const until = performance.now() + room, { shadowMap } = renderer, auto = shadowMap.autoUpdate; renderer.setScissorTest(true); renderer.setScissor(0, 0, 1, 1); shadowMap.autoUpdate = true;
    while (parts.length && performance.now() < until) {
      const { set, o, done } = parts.shift(); if (done) { done(); continue; } let c = null;
      try { c = copy(o); c.matrixAutoUpdate = c.matrixWorldAutoUpdate = c.frustumCulled = false; c.visible = true; c.layers.mask = 1; c.matrixWorld.copy(o.matrixWorld); c.customDepthMaterial = o.customDepthMaterial; set.add(c); renderer.render(set, trial); }
      catch { /* Then this one is made when it is needed. */ } finally { c?.removeFromParent(); if (c?.isInstancedMesh) c.dispose(); }
    }
    shadowMap.autoUpdate = auto; renderer.clear(); return true;
  }
  const shown = (o) => { for (; o; o = o.parent) if (!o.visible) return false; return true; }, line = new THREE.Raycaster();
  /** How near and how far its things are from the camera. */
  function measure(s, g) {
    g.seen = s.time; g.things = []; let near = 1e9, far = 0; const inv = s.camera.matrixWorldInverse; s.scene.traverse((o) => { if (!o.isMesh || !o.castShadow || !shown(o)) return; g.things.push(o); if (!o.geometry.boundingSphere) o.geometry.computeBoundingSphere(); const d = -p.copy(o.geometry.boundingSphere.center).applyMatrix4(o.matrixWorld).applyMatrix4(inv).z; if (d > 0.5) { near = Math.min(near, d); far = Math.max(far, d); } });
    if (far) { g.near = near; g.far = far; }
  }
  /** How far a thing's round is along the line, 0 from inside of it, -1 if the line passes it by. */
  const ball = new THREE.Sphere(), near = new THREE.Vector3(), way = (o) => { if (!o.boundingSphere && o.computeBoundingSphere) o.computeBoundingSphere(); if (!o.boundingSphere && !o.geometry.boundingSphere) o.geometry.computeBoundingSphere(); ball.copy(o.boundingSphere ?? o.geometry.boundingSphere).applyMatrix4(o.matrixWorld); return ball.containsPoint(line.ray.origin) ? 0 : line.ray.intersectSphere(ball, near) ? near.distanceTo(line.ray.origin) : -1; };
  /**
   * How far it is to what is under the mouse: to a thing, or else to the floor or the wall. It glides from one to the other. It is asked
   * ten times a second at most, and a slow computer answers over several frames: a thing has many corners, and there are many things.
   */
  function depth(s, g, t, floor, deep, dt) {
    const moved = Math.abs(t.x - g.x) + Math.abs(t.y - g.y) > 1 || !(s.time - g.asked < 0.5);
    if (!g.left && moved && !(s.time - g.asked < 0.1)) { g.asked = s.time; g.x = t.x; g.y = t.y; (g.ray ??= new THREE.Ray()).set(eye, ray); line.ray.copy(g.ray); let d = deep / ray.dot(look); if (floor !== undefined && ray.y < -0.01) d = Math.min(d, (floor - eye.y) / ray.y); g.else = d; g.hit = Infinity; g.left = g.things.map((o) => [way(o), o]).filter(([d]) => d >= 0).sort((a, b) => a[0] - b[0]); }
    if (g.left) { line.ray.copy(g.ray); const until = performance.now() + 1; while (g.left.length && performance.now() < until) { const [d, o] = g.left.shift(); if (d > g.hit) g.left = []; else g.hit = Math.min(g.hit, line.intersectObject(o, false)[0]?.distance ?? Infinity); } if (!g.left.length) { g.left = null; g.goal = g.hit < Infinity ? g.hit : g.else; } }
    g.goal ??= g.else; return (g.d = g.d && g.glow > 0.02 ? damp(g.d, g.goal, 10, dt) : g.goal);
  }
  const towards = (s, r, x, y, to) => to.set((x - r.x) / r.w * 2 - 1, 1 - (y - r.y) / r.h * 2, 0.5).unproject(s.camera).sub(eye).normalize();
  /** What it lights on the floor, in px: the cone's edge as the visitor sees it. */
  function trace(s, r, floor, angle, far) {
    const a = look.copy(at).sub(from).normalize(), b = side.set(0, 1, 0).cross(a).normalize(), c = q.copy(a).cross(b); let x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9;
    for (let i = 0; i < 16; i++) { const t = i / 16 * Math.PI * 2; p.copy(a).addScaledVector(b, Math.tan(angle) * Math.cos(t)).addScaledVector(c, Math.tan(angle) * Math.sin(t)).normalize(); p.multiplyScalar(p.y < -0.02 ? Math.min(far, (floor - from.y) / p.y) : far).add(from).project(s.camera); const x = r.x + (p.x + 1) / 2 * r.w, y = r.y + (1 - p.y) / 2 * r.h; x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y); }
    return { x: (x0 + x1) / 2, y: (y0 + y1) / 2, rx: (x1 - x0) / 2, ry: (y1 - y0) / 2 };
  }
  /** Right before a scene is drawn. t: the torch, r: the scene's window. Returns the spot on its floor if it has one. */
  function light(s, r, t, dt, H) {
    const g = rigs.get(s); if (!g) return null;
    const on = g.ready && s.night && !host.busy, l = g.light; if (l.visible !== on) { l.visible = on; if (g.wall) g.wall.visible = on; if (!on) { g.k = 0; if (g.wall) s.spot.value.w = 0; if (!s.own) lower(s.scene, 0); } } if (!on) return null;
    g.k = damp(g.k, 1, 9, dt); const off = Math.max(0, r.y - t.y, t.y - r.y - r.h) / t.R, glow = t.glow * g.k * clamp(1.6 - off); if (!s.own) lower(s.scene, TAKES * glow);
    l.intensity = LIGHT * glow; l.shadow.autoUpdate = glow > 0.002; l.shadow.intensity = glow > 0.002 ? 1 : 0; if (glow <= 0.002) { g.glow = 0; if (g.wall) s.spot.value.w = g.wall.own.uDark.value = 0; return null; }
    const cam = s.camera; cam.updateMatrixWorld(); if (Math.abs(s.time - g.seen) > 1) measure(s, g); eye.setFromMatrixPosition(cam.matrixWorld); cam.getWorldDirection(look); up.setFromMatrixColumn(cam.matrixWorld, 1);
    towards(s, r, t.x, t.y, ray); towards(s, r, t.hx, t.hy, hand); const floor = lampsOf(s.scene)?.ground?.position.y, d = depth(s, g, t, floor, s.wall === undefined ? g.far : eye.z - s.wall, dt);
    at.copy(eye).addScaledVector(ray, d); from.copy(eye).addScaledVector(hand, Math.min(d * NEAR, g.near * 0.8)).addScaledVector(up, d * LIFT);
    g.glow = glow; const far = at.distanceTo(from), wide = t.R * 2 * d * ray.dot(look) * Math.tan(cam.fov * Math.PI / 360) / r.h; l.position.copy(from); l.target.position.copy(at); l.angle = Math.min(1.05, Math.atan(wide / far)); const c = l.shadow.camera; c.near = far * 0.12; c.far = far * 2.6; c.updateProjectionMatrix();
    if (g.wall) { const k = renderer.getPixelRatio(); s.spot.value.set(t.x * k, (H - t.y) * k, t.R * k, glow); g.wall.own.uDark.value = SHADE * glow; }
    return floor === undefined ? null : trace(s, r, floor, l.angle, far * 2.2);
  }
  return { light, prepare, of: (s) => rigs.get(s) };
}
