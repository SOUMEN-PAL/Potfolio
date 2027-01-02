// The 3D Pip who carries the light: where he stands in the room, what his two beams and his ball of daylight reach, and the shadows
// that the toys throw on the wall behind. The page is that wall. What is lit there is told as three ovals in px.
import * as K from '../kit.js';
import { makeBeams } from './beams.js';
import { makeGrin } from './grin.js';
const { THREE, clamp } = K, V3 = THREE.Vector3, lerp = (a, b, t) => a + (b - a) * t;
export const WALL = -2.3, FRONT = 1.7;

/** home: the layer he lives on, and how far he peeks out of it. shade: the opening's colours. */
export async function makeStar(stage, night, home, shade) {
  const { scene, camera } = stage, { shared } = night, air = makeBeams(shared), R = 0.3, hk = R / 0.34, pip = K.buddy({ r: R }), head = pip.children[0].children[0], eyes = head.children.slice(0, 2), feet = pip.children.slice(1), hot = [1, 0.95, 0.74];
  // By day and by night he has no mouth. He only opens one to eat the light, and to give it back.
  const grin = makeGrin(R), mouth = new THREE.Object3D(); mouth.position.set(0, -0.115 * hk, 0.31 * hk); head.add(grin.group, mouth); // mouth: where the letters go in
  const inEyes = eyes.map((e) => night.wear(e, { blaze: hot })), inMouth = [night.wear(grin.cave, { free: true, blaze: [0.13, 0.018, 0.012] }), night.wear(grin.tongue, { free: true, blaze: [1.2, 0.36, 0.22] })]; feet.forEach((f) => night.wear(f, { free: true })); const inBody = night.wear(pip, { own: 0.1, free: true, belly: true, blaze: [1.42, 0.34, 0.05] }); pip.traverse((o) => { o.frustumCulled = false; }); pip.visible = false; scene.add(pip);
  const aura = night.halo(pip, 3.4, [0.85, 0.42, 0.12], 0.3, true), glowing = aura.material.uniforms.uHue2.value, glares = [0, 1].map(() => air.glare(scene)), wall = air.wall(scene, WALL), gust = air.gust(scene, WALL), motes = air.motes(scene); await stage.rest();

  /* ---------- the letters he ate, as he shows them when he glows ---------- */
  // Written on a sheet with a margin, and blurred all at once: letter by letter it stops a phone for a moment.
  const belly = (() => { const SIDE = 512, M = 12, sheet = document.createElement('canvas'), g = sheet.getContext('2d'), c = document.createElement('canvas'), soft = c.getContext('2d'); sheet.width = sheet.height = SIDE + 2 * M; c.width = c.height = SIDE; g.fillStyle = '#000'; g.fillRect(0, 0, sheet.width, sheet.height); g.fillStyle = '#fff'; g.textAlign = 'center'; g.textBaseline = 'middle'; g.font = '400 92px "Special Gothic Expanded One"'; [...'blaeysptdnohurIi'].forEach((l, i) => { for (const [ox, oy] of [[0, 0], [-SIDE, 0], [SIDE, 0], [0, -SIDE], [0, SIDE]]) { g.save(); g.translate(M + 64 + (i % 4) * 128 + Math.sin(i * 7) * 22 + ox, M + 64 + (i >> 2) * 128 + Math.cos(i * 5) * 22 + oy); g.rotate(i * 2.4); g.fillText(l, 0, 0); g.restore(); } }); soft.filter = 'blur(3px)'; soft.drawImage(sheet, -M, -M); const t = new THREE.CanvasTexture(c); t.wrapS = t.wrapT = THREE.RepeatWrapping; return (shared.uBelly.value = t); })(); await stage.rest();

  /* ---------- how far his light gets, seen from between his eyes ---------- */
  const SIDE = 1024, map = new THREE.WebGLRenderTarget(SIDE, SIDE, { depthTexture: new THREE.DepthTexture(SIDE, SIDE), generateMipmaps: false }); map.depthTexture.minFilter = map.depthTexture.magFilter = THREE.NearestFilter;
  const eye = new THREE.PerspectiveCamera(86, 1, 0.12, 30), bare = new THREE.MeshBasicMaterial({ colorWrite: false, side: THREE.DoubleSide }), shy = [];
  /** Draws with nothing but the solid things in sight, and with the sun's shadows left alone. */
  const plainly = (renderer, draw, alsoHim) => { shy.length = 0; scene.traverse((o) => { if (o.visible && (o.userData.halo || o.userData.noShade || (alsoHim && o === pip))) { shy.push(o); o.visible = false; } }); const auto = renderer.shadowMap.autoUpdate, sky = scene.environment; renderer.shadowMap.autoUpdate = false; draw(); scene.environment = sky; renderer.shadowMap.autoUpdate = auto; for (const o of shy) o.visible = true; };
  let drawn = null; const shafts = air.shafts(scene, bare, (draw) => plainly(drawn, draw, false)), beams = [shafts.paint];
  const shadows = (renderer) => plainly(renderer, () => { scene.overrideMaterial = bare; renderer.setRenderTarget(map); renderer.clear(); renderer.render(scene, eye); renderer.setRenderTarget(null); scene.overrideMaterial = null; }, true);
  const shine = (renderer, amount) => { drawn = renderer; shared.uReach.value = null; shadows(renderer); shared.uReach.value = map.depthTexture; shafts.draw(renderer, camera, amount, WALL); };

  /* ---------- crumbs of daylight that fly into him and out of him ---------- */
  const N = 90, crumbs = new THREE.InstancedMesh(new THREE.SphereGeometry(1, 10, 8), K.mat.matte('#ffffff', { roughness: 0.7 }), N), m4 = new THREE.Matrix4(), seeds = [], rnd = (i, k) => { const s = Math.sin(i * 127.1 + k * 311.7) * 43758.5453; return s - Math.floor(s); };
  for (let i = 0; i < N; i++) { seeds.push([rnd(i, 1), rnd(i, 2), rnd(i, 3), rnd(i, 4), rnd(i, 5)]); } crumbs.frustumCulled = false; crumbs.castShadow = crumbs.receiveShadow = false; crumbs.userData.noShade = true; crumbs.visible = false; scene.add(crumbs); const tint = new THREE.Color(); night.wear(crumbs, { own: 0.9, free: true });
  for (let i = 0; i < N; i++) crumbs.setColorAt(i, tint.set([shade.hi, K.C.butter, '#FFF3D6'][i % 3]));

  const at = new V3(), S = new V3(), A = new V3(), B = new V3(), C = new V3(), t1 = new V3(), t2 = new V3(), before = new V3(), speed = new V3(), e3 = new THREE.Euler(0, 0, 0, 'YXZ'), fwd = new V3(), ovals = [0, 1, 2].map(() => ({ x: 0, y: 0, a: 0, b: 0, inn: 0 })), Y = new V3(0, 1, 0);
  // The room is measured with the camera where it always is (base). What is drawn follows the camera's moves.
  let W = 1, H = 1, base = 10; const tan = () => 2 * Math.tan(camera.fov * Math.PI / 360) / H, per0 = (z) => tan() * (base - z), per = (z) => tan() * (camera.position.z - z), spot = (x, y, z, v) => { const u = per0(z); return v.set((x - W / 2) * u, (H / 2 - y) * u, z); }, toPx = (v) => { t2.copy(v).project(camera); return [(t2.x + 1) / 2 * W, (1 - t2.y) / 2 * H]; };
  const aim = (x, y, round = true) => { spot(x, y, WALL, t1).sub(S); const d = t1.length(); let yaw = Math.atan2(t1.x, t1.z); if (round && yaw > 0) yaw -= Math.PI * 2; return [yaw, Math.asin(-t1.y / d)]; };
  /** Measures the room: where he stands, and which way the headline and the phone are from there. */
  function room(w, h, far, words, hero) {
    W = w; H = h; base = far; const M = Math.min(H, W * 1.45), narrow = W < H; spot(W * (narrow ? 0.5 : 0.545), narrow ? Math.max(H * 0.71, Math.min(H * 0.76, hero.bottom + 0.125 * M)) : H * 0.55, FRONT, S); const s = 0.108 * M * per0(FRONT) / R, D = FRONT - WALL, wide = 0.135 * Math.min(H * 1.1, W * 1.3) * per0(WALL) / D;
    const u = per0(WALL), all = Math.hypot(D, Math.max(S.x + W / 2 * u, W / 2 * u - S.x), Math.max(S.y + H / 2 * u, H / 2 * u - S.y)) * 1.16;
    return { s, D, all, tan: [wide, wide * 1.6], narrow, words: narrow ? [-0.16, -0.62] : [-0.72, -0.16], from: aim(words.left + words.width * 0.2, words.top + words.height * 0.34), to: aim(words.left + words.width * 0.72, words.top + words.height * 0.46), phone: aim(W * (narrow ? 0.6 : 0.76), H * (narrow ? 0.8 : 0.5)) };
  }

  /** Puts him, his light and his crumbs where the pose says. Tells what is lit on the wall. */
  function pose(p, r, dt, t, kind, clock, moments, gulps) {
    const g = home.group, size = g.getWorldScale(t1).x * 0.125 / R; g.localToWorld(A.set(0.12, lerp(0.6, 1.195, clamp(home.peeks())), -0.02)); g.localToWorld(B.set(0.12, 2.0, -0.02)); C.copy(S).add(t2.set(0, 0.85, 0)); const o = p.out, n = 1 - o;
    before.copy(at); at.set(0, 0, 0).addScaledVector(A, n * n * n).addScaledVector(B, 3 * n * n * o).addScaledVector(C, 3 * n * o * o).addScaledVector(S, o * o * o); at.y += p.lift * r.s * R * 3 + Math.sin(clock * 3.1) * 0.02 * o; if (dt > 0) speed.lerp(t1.copy(at).sub(before).divideScalar(dt), Math.min(1, dt * 18));
    const k = lerp(size, r.s, o * o * (3 - 2 * o)) * p.grow * (1 + 0.05 * Math.min(1.6, gulps)), flat = 1 / Math.sqrt(Math.max(0.4, p.tall)); pip.visible = o > 0.004; pip.scale.set(k * flat, k * p.tall, k * flat); pip.quaternion.setFromEuler(e3.set(p.pitch, p.yaw, p.roll)); pip.position.copy(at).sub(t1.set(0, R * k * p.tall, 0).applyQuaternion(pip.quaternion));
    pip.sleep(p.eyes < 0.2); pip.step(dt, 0.5); head.shut(1 - clamp(p.eyes)); if (p.eyes > 0.2) head.wide(p.wide); const v = clamp(speed.y * 0.09, -0.8, 0.8); feet.forEach((f, i) => { f.rotation.set(0.5 * Math.abs(v) + 0.28 * p.mouth * Math.sin(clock * 21 + i * 3.1), 0, (i ? 1 : -1) * (0.3 * Math.abs(v) + 0.3 * p.mouth)); f.position.y -= 0.05 * v; });
    grin.open(p.mouth, p.eyes > 0.2 ? p.wide * clamp(p.eyes) : 0); pip.updateMatrixWorld(true);
    for (const e of inEyes) e.uBlaze.value = p.blaze; inBody.uBlaze.value = Math.min(0.94, p.body * 0.9); inBody.uFull.value = p.full * clamp(p.body * 3); inBody.uChurn.value = p.churn; for (const m of inMouth) m.uBlaze.value = clamp(p.body * 1.1, 0, 0.96); glowing.set(0.85, 0.42, 0.12).multiplyScalar(p.body); const view = camera.matrixWorldInverse;

    /* his ball of daylight, and where it cuts the wall */
    const ball = p.ball > 0.0005 ? lerp(R * k * 0.9, r.all, p.ball) : 0, hole = p.hole * r.all, D = at.z - WALL, on = Math.sqrt(Math.max(0, ball * ball - D * D)), inn = Math.sqrt(Math.max(0, hole * hole - D * D)); shared.uBall.value.copy(at).applyMatrix4(view); shared.uBallR.value = ball; shared.uHole.value = hole; shared.uWave.value = p.wave > 1.25 ? 99 : p.wave * r.all; const edge = ball > 0 ? clamp((r.all * 0.985 - ball) / 0.8) * clamp(ball * 2) : 0; shared.uEdge.value = edge;
    { const c = toPx(t1.set(at.x, at.y, WALL)), z = ovals[2]; z.x = c[0]; z.y = c[1]; z.a = z.b = on / per(WALL); z.inn = on > 0 ? Math.min(0.99, inn / on) : 0; shared.uIn.value = z.inn; }
    { const u = gust.material.uniforms; gust.visible = on > 0 && (edge > 0.01 || Math.abs(p.gust) > 0.01); u.uC.value.copy(at); u.uR.value = on; u.uFlow.value += dt * (p.gust < 0 ? -9 : 5.5); u.uAmount.value = Math.abs(p.gust); u.uRim.value = edge; }

    /* his beams */
    fwd.set(0, 0, 1).applyQuaternion(pip.quaternion); shared.uOn.value = p.beam;
    for (const i of [0, 1]) {
      const src = eyes[i].getWorldPosition(new V3()), side = i ? 1 : -1, dir = fwd.clone().applyAxisAngle(t1.copy(Y).applyQuaternion(pip.quaternion), side * r.tan[0] * 1.2), right = t1.crossVectors(dir, Y).normalize().clone(), up = t2.crossVectors(right, dir).clone(), z = ovals[i];
      shared.uSrc.value[i].copy(src).applyMatrix4(view); shared.uDir.value[i].copy(dir).transformDirection(view); shared.uRight.value[i].copy(right).transformDirection(view); shared.uUp.value[i].copy(up).transformDirection(view); shared.uTan.value.set(...r.tan);
      z.a = 0; if (p.beam > 0.02 && dir.z < -0.12) { let x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9; for (let j = 0; j < 12; j++) { const a = j / 12 * Math.PI * 2, d = t1.copy(dir).addScaledVector(right, Math.cos(a) * r.tan[0]).addScaledVector(up, Math.sin(a) * r.tan[1]); d.z = Math.min(d.z, -0.05); const c = toPx(d.multiplyScalar((WALL - src.z) / d.z).add(src)); x0 = Math.min(x0, c[0]); x1 = Math.max(x1, c[0]); y0 = Math.min(y0, c[1]); y1 = Math.max(y1, c[1]); }
        z.x = (x0 + x1) / 2; z.y = (y0 + y1) / 2; z.a = (x1 - x0) / 2; z.b = (y1 - y0) / 2; }
      const front = clamp((t1.copy(camera.position).sub(src).normalize().dot(dir) - 0.1) / 0.9);
      glares[i].visible = p.blaze * front > 0.01 && pip.visible; glares[i].position.copy(src); glares[i].material.uniforms.uAmount.value = (p.blaze * 0.32 + p.beam * 0.9 * front ** 2) * Math.min(1, front * 2) * clamp(p.eyes * 1.4); glares[i].material.uniforms.uSize.value = R * k * (1.3 + 3.2 * p.beam * front ** 2);
    }
    eye.position.copy(at).addScaledVector(fwd, R * k * 0.9); eye.up.copy(Y); eye.lookAt(t1.copy(eye.position).add(fwd)); eye.updateMatrixWorld(); eye.updateProjectionMatrix(); shared.uReachM.value.multiplyMatrices(eye.projectionMatrix, eye.matrixWorldInverse).multiply(camera.matrixWorld); wall.visible = motes.visible = shafts.paint.visible = p.beam > 0.02; motes.material.uniforms.uTime.value = clock; motes.material.uniforms.uSpan.value.set(W / 2 * per0(-0.6), H / 2 * per0(-0.6));

    /* the crumbs */
    const eats = kind === 'drinks', life = t - (eats ? moments.breath : moments.burst); crumbs.visible = life > 0 && life < 1.15; if (crumbs.visible) for (let i = 0; i < N; i++) {
      const [a, b, c, d, f] = seeds[i], u = eats ? clamp((life - a * 0.62) / 0.46) : clamp((life - a * 0.06) / (0.6 + b * 0.4)), go = eats ? 1 - u ** 2 : 1 - (1 - u) ** 2.4; spot(W * (b * 1.2 - 0.1), H * (c * 1.2 - 0.1), lerp(-1.8, 1.4, d), t1); t1.sub(at); const w = (1 - go) * (eats ? 2.6 : 0.8) * (f > 0.5 ? 1 : -1), cs = Math.cos(w), sn = Math.sin(w), x = t1.x * cs - t1.y * sn, y = t1.x * sn + t1.y * cs, z = t1.z;
      const big = (0.02 + 0.026 * f) * (eats ? Math.min(1, u * 6) * (u >= 1 ? 0 : 1) : Math.min(1, u * 9) * (1 - u ** 3)); m4.makeScale(big, big, big).setPosition(at.x + x * go, at.y + y * go - (eats ? 0 : u * u * 0.5), at.z + z * go); crumbs.setMatrixAt(i, m4);
    } crumbs.instanceMatrix.needsUpdate = true;
    return ovals;
  }
  /** Where his mouth is, and which way it opens. */
  const mouthAt = (p, d) => { mouth.getWorldPosition(p); d.set(0, 0, 1).applyQuaternion(pip.quaternion); };
  const away = () => { pip.visible = crumbs.visible = wall.visible = gust.visible = motes.visible = false; for (const o of [...beams, ...glares]) o.visible = false; shared.uOn.value = shared.uBallR.value = shared.uHole.value = shared.uEdge.value = shared.uIn.value = 0; shared.uWave.value = 99; for (const o of ovals) o.a = 0; };
  /** Everything of his that is there only while the light goes. With `on` all of it shows, too small to be seen, for the graphics card to get to know it. */
  const mine = [pip, grin.group, crumbs, wall, gust, motes, ...beams, ...glares], all = (on) => { if (!on) return away(); for (const o of mine) o.visible = true; m4.makeScale(0.001, 0.001, 0.001); for (let i = 0; i < N; i++) crumbs.setMatrixAt(i, m4); };
  /** What the light's reach and the air are drawn with, onto pictures of their own: [things, camera, picture]. */
  const plain = new THREE.Group(); plain.add(new THREE.Mesh(motes.geometry, bare), new THREE.InstancedMesh(crumbs.geometry, bare, 1)); const studies = [[plain, eye, map], [shafts.alone, shafts.eye, null]];
  /** Gives back the pictures that his light is worked out on, 20 MB in a big window: he is done long before the visitor is. The next time he needs them they are made again. */
  const rest = () => { shared.uReach.value = null; map.depthTexture.dispose(); map.dispose(); shafts.rest(); };
  const free = () => { rest(); belly.dispose(); bare.dispose(); shafts.free(); };
  away(); return { mine, studies, all, rest, free, lit: () => shared.uOn.value > 0.02 ? shared.uOn.value : 0, pip, at, S, room, pose, away, shine, ovals, toPx, spot, per0, mouthAt, shade: air.shade };
}
