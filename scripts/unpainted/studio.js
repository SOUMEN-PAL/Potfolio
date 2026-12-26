// Runs in the page, for bake.mjs. Takes a scene that was built and never shown, and photographs it as unpainted clay: one white, matt
// material, lit by a few hundred lamps one after another (a third of them stand where the scene's own key light is, a third
// on the other side for the second picture, the rest all round), each with its own hard shadow. Together that is what a large soft studio does, folds and contact shadows included.
/** Where the scene stands in its window: what its rule gives, { u, x, y, far, … }, and at, [u, x, y] as anchor() measures it on the scene itself, if it has that. See table.mjs. */
window.__place = async (name, rule, anchor) => {
  const s = __built.get(name), { window: win, values } = s.told, { help } = await import('/stage/unpainted.js');
  const fit = new Function(...Object.keys(help), `return ({ ${rule} }).fit`)(...Object.values(help))((key) => values.get(key), win.w, win.h, __e.ground(s)?.y ?? 0);
  if (!anchor) return { fit, at: [fit.u, fit.x, fit.y] };
  s.fit(win, __e.ground(s), innerWidth, innerHeight); s.seen = true; s.frame(0, win, __e.ground(s), innerWidth, innerHeight); return { fit, at: anchor(s, __e.K.THREE) };
};
window.__bake = async (name, { box, k, lamps = 420, only = false, live = false, aim, reach = 9.5, dim: less = 0.14 }) => {
  const { K, renderer } = __e, { THREE } = K, s = __built.get(name), { scene, camera } = s, told = s.told;
  s.fit(told.window, __e.ground(s) ?? told.window, innerWidth, innerHeight); s.seen = true; s.frame(0, told.window, __e.ground(s), innerWidth, innerHeight); await new Promise((r) => setTimeout(r, 30)); s.frame(0, told.window, __e.ground(s), innerWidth, innerHeight);
  const [x0, y0, x1, y1] = box ?? [0, 0, s.w, s.h], w = Math.round((x1 - x0) * k), h = Math.round((y1 - y0) * k), out = {};
  const v = camera.view?.enabled ? { ...camera.view } : { fullWidth: s.w, fullHeight: s.h, offsetX: 0, offsetY: 0 }, look = (dx = 0, dy = 0) => { camera.setViewOffset(v.fullWidth, v.fullHeight, v.offsetX + x0 + dx / k, v.offsetY + y0 + dy / k, x1 - x0, y1 - y0); camera.updateMatrixWorld(); };
  // Without an offset of its own the camera must be left without one, or the next size would be taken with this one's.
  const own = !!camera.view?.enabled, back = () => { if (own) camera.setViewOffset(v.fullWidth, v.fullHeight, v.offsetX, v.offsetY, s.w, s.h); else camera.clearViewOffset(); };
  const F = (samples) => new THREE.WebGLRenderTarget(w, h, { type: THREE.FloatType, samples, depthBuffer: samples > 0, minFilter: THREE.NearestFilter, magFilter: THREE.NearestFilter });
  const pack = async (rt, f) => { const px = new Float32Array(w * h * 4); renderer.readRenderTargetPixels(rt, 0, 0, w, h, px); const c = new OffscreenCanvas(w, h), g = c.getContext('2d'), im = g.createImageData(w, h); for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) f(px, ((h - 1 - y) * w + x) * 4, im.data, (y * w + x) * 4); g.putImageData(im, 0, 0); const b = await c.convertToBlob({ type: 'image/png' }); return new Promise((r) => { const d = new FileReader(); d.onload = () => r(d.result.split(',')[1]); d.readAsDataURL(b); }); };
  look(); renderer.setScissorTest(false); scene.updateMatrixWorld(true);
  if (live) { // as the visitor will see it, for comparing
    const c = renderer.domElement, pr = renderer.getPixelRatio(), size = renderer.getSize(new THREE.Vector2()); renderer.setPixelRatio(1); renderer.setSize(w, h, false); renderer.setViewport(0, 0, w, h); renderer.setClearColor(0, 0); renderer.clear(); renderer.render(scene, camera); out.live = c.toDataURL('image/png').split(',')[1]; renderer.setPixelRatio(pr); renderer.setSize(size.x, size.y);
  }
  // Every solid thing in clay; the ground takes shadows; what is only printed, shines or glows stays away.
  const was = [], solids = [THREE.FrontSide, THREE.BackSide, THREE.DoubleSide].map((side) => new THREE.MeshBasicMaterial({ color: '#fff', side })), clays = new Map(), dim = new THREE.ShadowMaterial({ color: 0, opacity: 1, transparent: true, depthWrite: false }), none = new THREE.MeshBasicMaterial({ visible: false }), lights = [];
  const kind = (m) => (!m.visible || (!m.depthTest && !m.depthWrite) ? 'none' : m.isShadowMaterial ? 'floor' : (m.transparent && !(m.opacity >= 1 && m.depthWrite && !m.map)) || m.blending === THREE.AdditiveBlending ? 'none' : 'solid');
  // Where a material's shader is what gives its things their shape, `changes` in scenes/ sets userData.moves on it, and the clay is given the same shader.
  const moved = (m, to) => { if (m.userData.moves) to.onBeforeCompile = m.onBeforeCompile; return to; }, shapes = new Map(), shape = (m) => { if (!m.userData.moves) return solids[m.side]; if (!shapes.has(m)) shapes.set(m, moved(m, new THREE.MeshBasicMaterial({ color: '#fff', side: m.side }))); return shapes.get(m); }; // seen from both sides where the scene is, or crumpled paper would have holes
  // What is black in its paint is a little darker in clay too, or a dark wall and a dark tyre would be lost. More than a little, and it looks painted.
  const clay = (m) => { const c = m.color && !m.vertexColors && !m.map ? Math.max(0, m.color.r * 0.2126 + m.color.g * 0.7152 + m.color.b * 0.0722) ** 0.45 : 1, tone = Math.round((1 - less * Math.max(0, 1 - c * 1.6)) * 50) / 50, key = `${m.side}${m.flatShading}${tone}${m.userData.moves ? m.uuid : ''}`; if (!clays.has(key)) clays.set(key, moved(m, new THREE.MeshLambertMaterial({ color: new THREE.Color(tone, tone, tone), side: m.side, flatShading: m.flatShading }))); return clays.get(key); };
  scene.traverse((o) => { if (o.isLight) { lights.push([o, o.visible]); o.visible = false; } if (!o.material) return; const m = [o.material].flat()[0], how = o.isMesh ? kind(m) : 'none'; was.push([o, o.material, o.castShadow, o.receiveShadow, how, m]); });
  const tints = []; scene.traverse((o) => { if (o.instanceColor) { tints.push([o, o.instanceColor]); o.instanceColor = null; } }); // or the clay would have the colours of its instances
  const env = scene.environment, tone = renderer.toneMapping; scene.environment = null; renderer.toneMapping = THREE.NoToneMapping; renderer.setClearColor(0, 0); const rt = F(4);
  const wear = (f) => { for (const [o, , , , how, m] of was) { o.material = how === 'none' ? none : f(how, m); o.castShadow = how === 'solid' && o.castShadow !== null; o.receiveShadow = true; } };
  wear((how, m) => (how === 'floor' ? none : shape(m))); renderer.setRenderTarget(rt); renderer.clear(); renderer.render(scene, camera); out.shape = await pack(rt, (p, i, d, j) => { d[j] = d[j + 1] = d[j + 2] = 255; d[j + 3] = Math.round(p[i + 3] * 255); });
  if (!only) {
    renderer.extensions.get('EXT_float_blend'); const sum = F(0), quad = new THREE.Mesh(new THREE.PlaneGeometry(2, 2), new THREE.ShaderMaterial({ uniforms: { t: { value: null }, k: { value: new THREE.Vector2() } }, vertexShader: 'void main(){gl_Position=vec4(position.xy,0.,1.);}', fragmentShader: 'uniform sampler2D t;uniform vec2 k;void main(){vec4 c=texelFetch(t,ivec2(gl_FragCoord.xy),0);gl_FragColor=vec4(c.r*k,c.a*k);}', depthTest: false, depthWrite: false, blending: THREE.CustomBlending, blendSrc: THREE.OneFactor, blendDst: THREE.OneFactor, blendSrcAlpha: THREE.OneFactor, blendDstAlpha: THREE.OneFactor, transparent: true })), flat = new THREE.Scene().add(quad), cam = new THREE.Camera(); quad.frustumCulled = false; quad.material.uniforms.t.value = rt.texture;
    const old = renderer.shadowMap.type; renderer.shadowMap.type = THREE.PCFShadowMap; renderer.shadowMap.autoUpdate = true;
    const keyLight = lights.map(([l]) => l).find((l) => l.isDirectionalLight && l.castShadow), at = new THREE.Vector3().setFromMatrixPosition(keyLight.matrixWorld).sub(new THREE.Vector3().setFromMatrixPosition(keyLight.target.matrixWorld)).normalize();
    const l = new THREE.DirectionalLight('#fff', Math.PI), c = l.shadow.camera, R = reach; l.castShadow = true; l.shadow.mapSize.set(3072, 3072); l.shadow.bias = -0.0006; l.shadow.normalBias = 0.012; l.shadow.radius = 1; c.left = c.bottom = -R; c.right = c.top = R; c.near = 1; c.far = 70; scene.add(l, l.target);
    const mid = camera.getWorldDirection(new THREE.Vector3()).multiplyScalar(camera.position.length()).add(camera.position); l.target.position.set(...(aim ?? [0, Math.max(-1, Math.min(3, mid.y)), 0])); l.target.updateMatrixWorld();
    const under = was.find(([, , , , how]) => how === 'floor')?.[5]; if (under) dim.onBeforeCompile = under.onBeforeCompile; // where the scene has its shadow end
    wear((how, m) => (how === 'floor' ? dim : clay(m))); const up = new THREE.Vector3(0, 0.86, 0.5).normalize(), d = new THREE.Vector3(), h2 = (i, b) => { let f = 1, r = 0; while (i) { f /= b; r += f * (i % b); i = Math.floor(i / b); } return r; }, q = new THREE.Quaternion(), Z = new THREE.Vector3(0, 0, 1), KEY = 0.42, at2 = at.clone(); at2.x = -at.x * 1.5; at2.z *= 0.8; at2.normalize(); const sums = [0, 0], count = [0, 0, 0], lit = [0, 0, 0], views = []; for (let i = 1; i <= lamps; i++) count[i % 3]++;
    const add = async (to, i, a1, a2) => {
      renderer.setRenderTarget(rt); renderer.clear(); renderer.render(scene, camera); quad.material.uniforms.k.value.set(a1, a2); renderer.autoClear = false; renderer.setRenderTarget(to); renderer.render(flat, cam);
      if (i % 20 === 0) { renderer.setRenderTarget(null); await new Promise((r) => setTimeout(r)); renderer.setScissorTest(false); } // The page may draw a frame meanwhile: it must not find the sum in place of its canvas and clear it.
    };
    renderer.setRenderTarget(sum); renderer.clear();
    for (let i = 1; i <= lamps; i++) {
      const key = i % 3 === 0, other = i % 3 === 1, n = ++lit[i % 3], a = h2(n, 2) * Math.PI * 2, u = h2(n, 3); // each kind is spread evenly for itself, or its shadows end in steps. // key: within a cone round the scene's own lamp. The others: over the whole sky, more of them from above
      const co = key || other ? 1 - u * 0.045 : Math.sqrt(1 - u * 0.97), si = Math.sqrt(1 - co * co); d.set(Math.cos(a) * si, Math.sin(a) * si, co).applyQuaternion(q.setFromUnitVectors(Z, key ? at : other ? at2 : up)); if (d.y < 0.04) d.y = 0.04 - d.y; d.normalize();
      const w1 = key ? KEY / count[0] : other ? KEY / count[1] : (1 - KEY) / count[2] / Math.max(0.35, co) * 0.72, a1 = other ? 0 : w1, a2 = key ? 0 : w1; l.position.copy(l.target.position).addScaledVector(d, 34); l.updateMatrixWorld(); const view = [h2(n, 5) - 0.5, h2(n, 7) - 0.5]; views.push([view, a1, a2]); look(...view); // Each kind of lamp has its views spread evenly round the middle too, or its picture would lie beside the other's.
      sums[0] += a1; sums[1] += a2; await add(sum, i, a1, a2);
    }
    // How solid each place is, seen from the very same views: seen from others, the light would have a dark or a bright seam along all outlines.
    const firm = F(0); renderer.setRenderTarget(firm); renderer.clear(); l.castShadow = false; wear((how, m) => (how === 'floor' ? none : shape(m)));
    for (const [i, [view, a1, a2]] of views.entries()) { look(...view); await add(firm, i, a1, a2); }
    const share = (v) => Math.round(Math.min(1, v) * 255);
    out.solid = await pack(firm, (p, i, o, j) => { o[j] = share(p[i] / sums[0]); o[j + 1] = share(p[i + 1] / sums[1]); o[j + 2] = 0; o[j + 3] = 255; });
    // Red, and blue for what is too fine for it: how light. In 8 bits the tone curve would pull large even faces apart into steps. Green: how solid, shadows included.
    for (const n of [0, 1]) out[n ? 'light2' : 'light'] = await pack(sum, (p, i, o, j) => { const v = Math.min(0.99999, p[i + n] / sums[n]) * 256; o[j] = Math.floor(v); o[j + 1] = share(p[i + 2 + n] / sums[n]); o[j + 2] = Math.floor((v % 1) * 256); o[j + 3] = 255; });
    scene.remove(l, l.target); l.dispose(); renderer.shadowMap.type = old; sum.dispose(); firm.dispose();
  }
  renderer.setRenderTarget(null); for (const [o, c] of tints) o.instanceColor = c; for (const [o, m, a, b] of was) { o.material = m; o.castShadow = a; o.receiveShadow = b; } for (const [o, on] of lights) o.visible = on; scene.environment = env; renderer.toneMapping = tone; rt.dispose(); renderer.setScissorTest(true); back();
  out.size = [w, h]; out.box = [x0, y0, x1, y1]; out.win = told.window; return out;
};
