// The lighthouse chapter: a toy lighthouse on a round sea. Press Send and the message runs down the cable, up the tower, out over
// the water as a ring, and lands on every device the ring reaches. A seagull lives here and hates all of it.
//
// It has this name because ad blockers stop any file that is called what the chapter is (see `named` in host.js).
//
// The page sets (all of it can come late, and change):
//   stacked        0 | 1: a narrow window, where the word, the scene, the control box and the lead are under each other
//   foot           px from the window's top, where the tray's front ends. The window goes on under it for its shadow
//   word, lead, box   "x,y,w,h": the chapter's word, which is behind the 3D, the text under it and the control box, which lie over it
//   kind           "push" | "live" | "inapp": what the next message is
//   title, message the next message's words
//   send           "go" each time Send is pressed
//   stare          1 each time the key that lies over the gull is pressed
//   catch          1 each time the key that lies over Pip is pressed
//   last           "" when the page starts anew. Else it is the scene's own: the last message, to be built again with
// The page hears:
//   said    "sending" | "delivered,<kind>" | "staying" | "unmoved"   how the message is doing. The last two are about the gull
//   fleet   "top,bottom"       px from the window's top: where a message lands, from the cards to the floats
//   gull    "x,y"              his middle, in px from the window's top left. Told when he has landed
//   cursor  "pointer" | "default"
//   pip     as in top.js
import { gullModel } from './gull.js';
import { cloudParts } from './cloud.js';
import { RoundedBoxGeometry } from '../three/RoundedBoxGeometry.js';
import { mergeGeometries, mergeVertices } from '../three/BufferGeometryUtils.js';
import { RED, ring, boat, rig, fender, tag, lens as rings, lit } from './pond.js';

export default async function (stage, K) {
  const { THREE, C, mat, mesh, cyl, ball, pill, tube, icon, phone, screenMesh, canvasTex, decal, blob, studio, tex, spring, clamp, lerp, map, smooth, ease, damp, reduced, FONT } = K;
  const { scene, camera } = stage, V = THREE.Vector3, TAU = Math.PI * 2;
  /** A phone's window, where everything is drawn larger for its size. Taken once: the places follow a window that is turned, the models don't. */
  const compact = stage.vw <= 560;
  /** What the page said is where, or null while it hasn't. */
  const told = (name) => K.places(stage.get(name))[0] ?? null;

  /* ---------- helpers ---------- */
  /* The plain plastics differ only in colour, so they are painted onto the vertices and share one material and one draw call. */
  const paint = mat.plastic('#FFFFFF', { vertexColors: true }), tints = new Map(), dye = (hex) => { const m = mat.plastic(hex); tints.set(m, new THREE.Color(hex)); return m; };
  /** Merges everything in a group into one mesh per material. Materials in `quiet` cast no shadow. */
  const bake = async (src, { cast = true, receive = true, quiet = [] } = {}) => {
    src.updateMatrixWorld(true); const by = new Map(), all = []; src.traverse((m) => { if (m.isMesh) all.push(m); });
    for (const m of all) {
      await stage.rest(); const g = m.geometry.index ? m.geometry.toNonIndexed() : m.geometry.clone(), tint = tints.get(m.material), casts = cast && !quiet.includes(m.material), key = `${tint ? 'paint' : m.material.uuid}${casts}`;
      for (const n of Object.keys(g.attributes)) if (n !== 'position' && n !== 'normal') g.deleteAttribute(n);
      if (tint) { const c = new Float32Array(g.attributes.position.count * 3); for (let i = 0; i < c.length; i += 3) { c[i] = tint.r; c[i + 1] = tint.g; c[i + 2] = tint.b; } g.setAttribute('color', new THREE.BufferAttribute(c, 3)); }
      g.applyMatrix4(m.matrixWorld); if (!by.has(key)) by.set(key, { material: tint ? paint : m.material, casts, list: [] }); by.get(key).list.push(g);
    }
    const out = new THREE.Group(); for (const { material, casts, list } of by.values()) { await stage.rest(); out.add(mesh(mergeGeometries(list), material, { cast: casts, receive })); } return out;
  };
  const group = (...kids) => { const g = new THREE.Group(); if (kids.length) g.add(...kids); return g; };
  const lathe = (pts, material, seg = 64) => mesh(new THREE.LatheGeometry(pts.map(([x, y]) => new THREE.Vector2(x, y)), seg), material);
  /** The kit's plate and puck, with fewer triangles: these parts are small on screen. */
  const plate = (w, h, t, r, material, { bevel = 0.02, seg = 6, ...o } = {}) => {
    const b = Math.min(bevel, t / 2.01), g = new THREE.ExtrudeGeometry(K.rrect(w - b * 2, h - b * 2, r - b), { depth: t - b * 2, bevelEnabled: true, bevelThickness: b, bevelSize: b, bevelSegments: 2, curveSegments: seg });
    g.translate(0, 0, -(t - b * 2) / 2); return mesh(g, material, o);
  };
  const slab = (w, d, t, r, material, o) => { const m = plate(w, d, t, r, material, o); m.geometry.rotateX(-Math.PI / 2); return m; };
  const box = (w, h, d, r, material, o) => mesh(new RoundedBoxGeometry(w, h, d, 2, r), material, o);
  const puck = (r, h, e, material, o = {}) => { const m = lathe(soft([[0, -h / 2], [r, -h / 2], [r, h / 2], [0, h / 2]], e * 1.6), material, o.seg ?? 32); if (o.at) m.position.set(...o.at); if (o.rot) m.rotation.set(...o.rot); return m; };
  /** Rounds the corners of a lathe profile. */
  const soft = (pts, e = 0.04, n = 4) => {
    const o = [pts[0]];
    for (let i = 1; i < pts.length - 1; i++) {
      const [a, b, c] = [pts[i - 1], pts[i], pts[i + 1]], la = Math.hypot(a[0] - b[0], a[1] - b[1]), lc = Math.hypot(c[0] - b[0], c[1] - b[1]), r = Math.min(e, la / 2.1, lc / 2.1);
      const turn = Math.abs(((Math.atan2(c[1] - b[1], c[0] - b[0]) - Math.atan2(b[1] - a[1], b[0] - a[0]) + Math.PI * 3) % TAU) - Math.PI); if (turn < 0.2) { o.push(b); continue; }
      const p = [b[0] + (a[0] - b[0]) / la * r, b[1] + (a[1] - b[1]) / la * r], q = [b[0] + (c[0] - b[0]) / lc * r, b[1] + (c[1] - b[1]) / lc * r];
      for (let k = 0; k <= n; k++) { const t = k / n, u = 1 - t; o.push([u * u * p[0] + 2 * u * t * b[0] + t * t * q[0], u * u * p[1] + 2 * u * t * b[1] + t * t * q[1]]); }
    }
    o.push(pts.at(-1)); return o;
  };

  /* ---------- palette ---------- */
  const red = dye('#FF4A20'), white = dye('#FBFAF6'), ink = dye('#22242B'), pink = dye(C.pink), feather = dye('#A9B3C4'), yolk = dye(C.butter), shade = dye('#D3D6DD'), steel = mat.metal('#D9DCE0'), stone = mat.plastic('#5B606E', { roughness: 0.62, clearcoat: 0.25 });

  const FLOOR = -1.05, SEA = 5.25, HOME = new V(0.1, 0, -2.3);
  studio(stage, { area: 15, floor: FLOOR, shade: '#7A4A00', opacity: 0.42, key: 3.1, env: 0.66, blur: 9, from: [-5, 8, 6] });
  scene.add(blob(15, 14, 0.34, '#8A5400')); scene.children.at(-1).position.set(0.3, FLOOR + 0.004, 0.2);

  /* ---------- the sea ---------- */
  const U = { uT: { value: 0 }, uR: { value: -3 }, uA: { value: 0 }, uC: { value: new THREE.Vector2(HOME.x, HOME.z) }, uF: { value: [new THREE.Vector4(0, 0, 1.42, 1.22), new THREE.Vector4(0, 0, 1.5, 0.82), new THREE.Vector4(0, 0, 1.55, 0.72), new THREE.Vector4(HOME.x, HOME.z, 1.62, 1.5)] } };
  const wave = (x, z, t) => 0.034 * Math.sin(x * 1.7 + t * 1.1 + Math.sin(z * 0.9) * 0.6) + 0.03 * Math.sin(z * 2.3 - t * 0.9 + x * 0.6) + 0.016 * Math.sin((x + z) * 3.9 + t * 1.6);
  const waveGL = `
    uniform float uT,uR,uA; uniform vec2 uC; uniform vec4 uF[4]; varying vec3 vP; varying float vTop;
    // Low around the floats, or the wave would wash over their name plates, and at the edge, or it would lift off the tray.
    float calm(vec2 p){float c=1.;for(int i=0;i<3;i++)c=min(c,smoothstep(1.,1.7,length((p-uF[i].xy)/uF[i].zw)));return (.12+.88*c)*mix(1.,.2,smoothstep(3.7,5.1,length(p)));}
    float wave(vec2 p){float d=length(p-uC)-uR,e=d+.62;
      return .034*sin(p.x*1.7+uT*1.1+sin(p.y*.9)*.6)+.03*sin(p.y*2.3-uT*.9+p.x*.6)+.016*sin((p.x+p.y)*3.9+uT*1.6)+uA*calm(p)*(.3*exp(-d*d*11.)-.13*exp(-e*e*9.));}`;
  const water = new THREE.MeshPhysicalMaterial({ color: '#0F2FD0', roughness: 0.34, clearcoat: 0.5, clearcoatRoughness: 0.1, envMapIntensity: 0.34 });
  water.onBeforeCompile = (s) => {
    Object.assign(s.uniforms, U);
    s.vertexShader = s.vertexShader.replace('#include <common>', `#include <common>\nattribute float aTop;${waveGL}`)
      .replace('#include <begin_vertex>', 'vec3 transformed=position; vP=position; vTop=aTop; transformed.y+=wave(position.xz)*aTop;');
    s.fragmentShader = s.fragmentShader.replace('#include <common>', `#include <common>\n${waveGL}`)
      .replace('#include <color_fragment>', `#include <color_fragment>
        { vec2 p=vP.xz; float top=smoothstep(.6,.95,vTop), h=wave(p);
          diffuseColor.rgb=mix(diffuseColor.rgb,vec3(.03,.13,.95),smoothstep(.02,.085,h)*.6*top);
          float foam=0.; for(int i=0;i<4;i++){ vec2 q=(p-uF[i].xy)/uF[i].zw; float a=atan(q.y,q.x), d=(length(q)-1.)*min(uF[i].z,uF[i].w);
            float w=.035*sin(a*7.+uT*1.3+float(i))+.03*sin(a*3.-uT);
            foam=max(foam,1.-smoothstep(.1,.135,d+w)); foam=max(foam,(1.-smoothstep(.028,.05,abs(d-.36-w*1.6)))*smoothstep(-.35,.25,sin(a*4.+uT*.5+float(i)*2.))); }
          diffuseColor.rgb=mix(diffuseColor.rgb,vec3(.93,.97,1.),foam*top);
          float k=uA*top; float d=length(p-uC)-uR;
          diffuseColor.rgb=mix(diffuseColor.rgb,vec3(.96,.98,1.),k*(1.-smoothstep(.17,.24,abs(d))));
          diffuseColor.rgb=mix(diffuseColor.rgb,vec3(.62,.8,1.),k*(1.-smoothstep(.06,.11,abs(d+.52)))*.9); diffuseColor.rgb=mix(diffuseColor.rgb,vec3(.4,.62,1.),k*(1.-smoothstep(.04,.08,abs(d+.86)))*.7); }`)
      .replace('#include <normal_fragment_begin>', `#include <normal_fragment_begin>
        if(vTop>.5){ float e=.03,h0=wave(vP.xz); vec3 n=normalize(vec3(-(wave(vP.xz+vec2(e,0.))-h0)/e,1.,-(wave(vP.xz+vec2(0.,e))-h0)/e)); normal=normalize((viewMatrix*vec4(n,0.)).xyz); nonPerturbedNormal=normal; }`);
  };
  {
    // A polar grid, finer towards the edge.
    const rings = [], N = 54, M = 104; for (let i = 0; i <= N; i++) rings.push([SEA * Math.pow(i / N, 0.92), 0, 1]);
    const pos = [], top = [], idx = [];
    for (const [r, y, w] of rings) for (let j = 0; j <= M; j++) { const a = (j / M) * TAU; pos.push(Math.sin(a) * r, y, Math.cos(a) * r); top.push(w); }
    for (let i = 0; i < rings.length - 1; i++) for (let j = 0; j < M; j++) { const a = i * (M + 1) + j, b = a + M + 1; idx.push(a, b, a + 1, b, b + 1, a + 1); }
    const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3)); g.setAttribute('aTop', new THREE.Float32BufferAttribute(top, 1)); g.setIndex(idx); g.computeVertexNormals();
    scene.add(mesh(g, water, { cast: false }));
  }
  await stage.rest();
  // The dish the sea sits in: a moulded white tray on rubber feet, with lamps set in its rim.
  {
    const R = SEA, d = group(lathe(soft([[0, -0.86], [R - 0.35, -0.86], [R + 0.02, -0.7], [R + 0.34, -0.2], [R + 0.34, 0.19], [R - 0.02, 0.19], [R - 0.02, -0.4]], 0.12, 4), white, 96));
    d.add(lathe(soft([[R + 0.24, -0.36], [R + 0.37, -0.34], [R + 0.37, -0.2], [R + 0.24, -0.18]], 0.03, 2), red, 96));
    for (let i = 0; i < 8; i++) { const a = (i / 8) * TAU + 0.3; const f = cyl(0.3, 0.24, 0.24, ink, { seg: 24 }); f.position.set(Math.sin(a) * (R - 0.65), FLOOR + 0.12, Math.cos(a) * (R - 0.65)); d.add(f); }
    scene.add(await bake(d));
  }
  const LEDS = 44, led = new THREE.InstancedMesh(new THREE.SphereGeometry(0.078, 10, 4, 0, TAU, 0, Math.PI / 2), mat.plastic('#FFFFFF', { roughness: 0.24, envMapIntensity: 1.4 }), LEDS), ledA = [], cOff = new THREE.Color('#FF7A55'), cOn = new THREE.Color('#FF4A12').multiplyScalar(2.6), tmpC = new THREE.Color();
  { const m = new THREE.Matrix4(); for (let i = 0; i < LEDS; i++) { const a = (i / LEDS) * TAU; ledA.push(a); m.makeScale(1, 0.8, 1).setPosition(Math.sin(a) * (SEA + 0.16), 0.19, Math.cos(a) * (SEA + 0.16)); led.setMatrixAt(i, m); led.setColorAt(i, cOff); } led.castShadow = false; scene.add(led); }

  await stage.rest();

  /* ---------- the lighthouse ---------- */
  const shaft = (y) => { const u = clamp((y - 0.5) / 3.3); return 0.6 + 0.46 * (1 - u) ** 1.7; };
  const tower = group(); tower.position.copy(HOME); scene.add(tower);
  const lampY = 4.72, lampGlow = [], KEEP = compact ? 0.35 : 0.285;
  {
    const s = group();
    // Rocks, plinth and steps.
    const rock = (r, x, y, z, seed, sy = 0.7) => {
      let g = new THREE.IcosahedronGeometry(r, 3); g.deleteAttribute('normal'); g.deleteAttribute('uv'); g = mergeVertices(g); const p = g.attributes.position, v = new V();
      for (let i = 0; i < p.count; i++) { v.fromBufferAttribute(p, i).normalize(); const k = 1 + 0.13 * Math.sin(v.x * 3.1 + seed) + 0.1 * Math.sin(v.y * 4.3 + seed * 2) + 0.09 * Math.sin(v.z * 5.1 - seed * 1.7); p.setXYZ(i, v.x * r * k, v.y * r * k * sy, v.z * r * k); }
      g.computeVertexNormals(); return mesh(g, stone, { at: [x, y, z], rot: [0, seed, 0] });
    };
    for (let i = 0; i < 9; i++) { const a = (i / 9) * TAU + 0.35, q = 1.12 + 0.1 * Math.sin(i * 2.4); await stage.rest(); s.add(rock(0.46 + 0.13 * Math.sin(i * 1.7 + 1), Math.sin(a) * q, 0.05, Math.cos(a) * q, i * 1.3 + 0.4)); }
    s.add(rock(0.4, -1.5, 0, 0.75, 5.1, 0.55), rock(0.3, 1.66, 0, 0.5, 2.6, 0.6));
    s.add(puck(1.24, 0.34, 0.09, white, { at: [0, 0.4, 0] }));
    await stage.rest();
    // The bands: five moulded sections with a groove between each.
    for (let i = 0; i < 5; i++) { const y0 = 0.56 + i * 0.64, y1 = y0 + 0.64, p = []; for (let k = 0; k <= 6; k++) { const y = lerp(y0 + 0.012, y1 - 0.012, k / 6); p.push([shaft(y), y]); } s.add(lathe(soft([[0.3, y0 + 0.012], ...p, [0.3, y1 - 0.012]], 0.035, 4), i % 2 ? white : red, 56)); }
    await stage.rest();
    // Corbel, balcony and railing.
    s.add(lathe(soft([[0.5, 3.72], [0.62, 3.74], [0.68, 3.86], [0.98, 4.04], [1.08, 4.04], [1.08, 4.2], [0.4, 4.2]], 0.04, 4), white, 56));
    for (let i = 0; i < 18; i++) { const a = (i / 18) * TAU; s.add(cyl(0.021, 0.021, 0.4, ink, { at: [Math.sin(a) * 1.0, 4.38, Math.cos(a) * 1.0], seg: 10 })); }
    for (const y of [4.58, 4.4]) s.add(mesh(new THREE.TorusGeometry(1.0, y > 4.5 ? 0.034 : 0.018, 10, 64), ink, { at: [0, y, 0], rot: [Math.PI / 2, 0, 0] }));
    await stage.rest();
    // Lantern room frame and roof.
    s.add(puck(0.63, 0.24, 0.05, red, { at: [0, 4.31, 0] }));
    for (let i = 0; i < 8; i++) { const a = (i / 8) * TAU + 0.2; s.add(cyl(0.028, 0.028, 0.72, ink, { at: [Math.sin(a) * 0.56, lampY + 0.04, Math.cos(a) * 0.56], seg: 10 })); }
    s.add(puck(0.66, 0.1, 0.04, white, { at: [0, 5.13, 0] }));
    s.add(lathe(soft([[0, 5.14], [0.8, 5.14], [0.82, 5.21], [0.62, 5.36], [0.44, 5.56], [0.2, 5.74], [0.1, 5.8], [0, 5.8]], 0.06, 4), red, 48));
    s.add(cyl(0.035, 0.05, 0.3, ink, { at: [0, 5.9, 0], seg: 16 }), ball(0.115, white, { at: [0, 6.07, 0] }));
    await stage.rest();
    // Door: frame, leaf, knob and two steps.
    const on = (o, y, a, out = 0) => { const g = group(o), r = shaft(y) + out; g.rotation.order = 'YXZ'; g.rotation.set(-Math.atan((shaft(y - 0.1) - shaft(y + 0.1)) / 0.2), a, 0); g.position.set(Math.sin(a) * r, y, Math.cos(a) * r); s.add(g); return g; };
    const arch = (w, h) => { const q = new THREE.Shape(); q.moveTo(-w / 2, 0); q.lineTo(w / 2, 0); q.lineTo(w / 2, h - w / 2); q.absarc(0, h - w / 2, w / 2, 0, Math.PI); q.lineTo(-w / 2, 0); return q; };
    const relief = (shape, d, m) => mesh(new THREE.ExtrudeGeometry(shape, { depth: d, bevelEnabled: true, bevelSize: 0.02, bevelThickness: 0.02, bevelSegments: 2, curveSegments: 12 }), m);
    const A = 0.14, door = group(relief(arch(0.56, 0.86), 0.16, white), relief(arch(0.4, 0.74), 0.2, ink)); door.position.z = -0.1; door.add(ball(0.035, white, { at: [0.12, 0.34, 0.24] }));
    on(door, 0.62, A);
    for (let i = 0; i < 3; i++) s.add(box(0.8 - i * 0.1, 0.13, 0.26, 0.04, white, { at: [Math.sin(A) * (1.52 - i * 0.16), 0.2 + i * 0.13, Math.cos(A) * (1.52 - i * 0.16)], rot: [0, A, 0] }));
    // Portholes that light up on the way to the lamp, climbing like the stairs behind them. The big one is the keeper's.
    [[1.52, 0.42, 0.128], [2.16, 0.22, 0.128], [2.8, 0, KEEP], [3.46, -0.24, 0.128]].forEach(([y, a, r0]) => {
      const big = r0 === KEEP, m = mat.glow('#3A3D48'), l = mesh(new THREE.CircleGeometry(r0, 32), m, { cast: false, receive: false }), h = group(l), r = shaft(y);
      if (big) { const f = lathe(soft([[r0 - 0.012, -0.12], [r0 + 0.055, -0.12], [r0 + 0.055, 0.13], [r0 - 0.012, 0.13], [r0 - 0.012, -0.1]], 0.03, 3), ink, 40); f.rotation.x = Math.PI / 2; on(group(f, box(r0 * 2 + 0.3, 0.075, 0.36, 0.03, ink, { at: [0, -r0 * 0.93, 0.16] }), box(r0 * 2 + 0.1, r0 * 0.72, 0.07, 0.03, white, { at: [0, -r0 * 0.6, 0.29] })), y, a); }
      else on(group(mesh(new THREE.TorusGeometry(0.155, 0.045, 10, 26), Math.round((y - 0.56) / 0.64 - 0.5) % 2 ? red : white), cyl(0.13, 0.13, 0.05, ink, { rot: [Math.PI / 2, 0, 0], seg: 28 })), y, a);
      l.position.z = 0.034; h.rotation.order = 'YXZ'; h.rotation.set(-Math.atan((shaft(y - 0.1) - shaft(y + 0.1)) / 0.2), a, 0); h.position.set(Math.sin(a) * r, y, Math.cos(a) * r); tower.add(h); lampGlow.push(m);
    });
    { const b = await bake(s, { quiet: [ink, stone] }); b.children.forEach((m) => { if (m.material === paint && !m.castShadow) m.receiveShadow = false; }); tower.add(b); }
    const gl = mesh(new THREE.CylinderGeometry(0.54, 0.54, 0.72, 40, 1, true), mat.glass('#FFF3CF', 0.2), { at: [0, lampY + 0.04, 0], cast: false, receive: false }); gl.renderOrder = 5; tower.add(gl);
  }
  // The lamp: a barrel of glass rings on a turntable.
  const lamp = group(); lamp.position.y = lampY + 0.02; tower.add(lamp);
  const lens = mat.glow('#FFE9A8'); lens.vertexColors = true; lens.onBeforeCompile = lit;
  {
    await stage.rest(); lamp.add(mesh(rings(), lens, { cast: false, receive: false }));
    const caps = group(puck(0.24, 0.05, 0.02, steel, { at: [0, -0.3, 0], seg: 32 }), puck(0.24, 0.07, 0.02, steel, { at: [0, 0.29, 0], seg: 32 })); lamp.add(await bake(caps, { cast: false, receive: false }));
  }
  const beamU = { uO: { value: 0.5 }, uCol: { value: new THREE.Color('#FFF8DF') } }, beams = [];
  {
    const L = 9, g = new THREE.CylinderGeometry(1.55, 0.2, L, 56, 1, true); g.translate(0, L / 2, 0); g.rotateZ(-Math.PI / 2);
    for (const k of [0, 1]) {
      const m = new THREE.ShaderMaterial({ transparent: true, depthWrite: false, side: THREE.FrontSide, uniforms: { ...beamU, uFade: { value: 1 } },
        vertexShader: 'varying vec3 vN,vV;varying float vL;void main(){vL=uv.y;vec4 p=modelViewMatrix*vec4(position,1.);vN=normalMatrix*normal;vV=-p.xyz;gl_Position=projectionMatrix*p;}',
        fragmentShader: `uniform float uO,uFade;uniform vec3 uCol;varying vec3 vN,vV;varying float vL;void main(){float e=abs(dot(normalize(vN),normalize(vV)));float a=uO*uFade*pow(e,1.6)*pow(1.-vL,1.25)*smoothstep(.04,.12,vL);gl_FragColor=vec4(uCol,clamp(a,0.,.95));
          #include <colorspace_fragment>
        }` });
      const b = mesh(g, m, { cast: false, receive: false, rot: [0, k * Math.PI, 0] }); b.frustumCulled = false; b.renderOrder = 6; lamp.add(b); beams.push(b);
    }
  }
  const haloTex = canvasTex(128, 128, (g) => { const r = g.createRadialGradient(64, 64, 2, 64, 64, 63); r.addColorStop(0, 'rgba(255,252,238,1)'); r.addColorStop(0.22, 'rgba(255,250,228,.72)'); r.addColorStop(0.55, 'rgba(255,248,220,.22)'); r.addColorStop(1, 'rgba(255,248,220,0)'); g.fillStyle = r; g.fillRect(0, 0, 128, 128); });
  const halo = new THREE.Sprite(new THREE.SpriteMaterial({ map: haloTex, transparent: true, depthWrite: false, toneMapped: false })); halo.renderOrder = 7; halo.position.set(HOME.x, lampY, HOME.z + 0.75); scene.add(halo);
  const bulb = new THREE.PointLight('#FFE7B0', 0, 14, 1.6); bulb.position.set(HOME.x, lampY, HOME.z); scene.add(bulb);

  // A low wall of light that rides on the ring, so the signal reads from any angle.
  const wall = mesh(new THREE.CylinderGeometry(1, 1, 1, 96, 1, true), new THREE.ShaderMaterial({ transparent: true, depthWrite: false, side: THREE.DoubleSide, uniforms: { uO: { value: 0 } }, vertexShader: 'varying float h,f;varying vec2 p;void main(){h=uv.y;vec4 w=modelMatrix*vec4(position,1.);p=w.xz;f=dot(normalize(normal.xz),normalize(cameraPosition.xz-w.xz));gl_Position=projectionMatrix*viewMatrix*w;}', fragmentShader: 'uniform float uO;varying float h,f;varying vec2 p;void main(){gl_FragColor=vec4(1.,.97,.86,uO*pow(1.-h,1.6)*smoothstep(.02,.6,abs(f))*(1.-smoothstep(3.6,5.1,length(p))));\n#include <colorspace_fragment>\n}' }), { cast: false, receive: false });
  wall.renderOrder = 4; wall.frustumCulled = false; wall.visible = false; scene.add(wall);

  await stage.rest();

  /* ---------- drawing on the screens ---------- */
  const rr = (g, x, y, w, h, r, c) => { g.beginPath(); g.roundRect(x, y, w, h, r); if (c) { g.fillStyle = c; g.fill(); } };
  const lines = (g, text, w, max) => {
    const out = []; let cur = '';
    for (let word of text.trim().split(/\s+/)) {
      while (g.measureText(word).width > w) { let n = word.length; while (n > 1 && g.measureText((cur ? cur + ' ' : '') + word.slice(0, n)).width > w) n--; out.push((cur ? cur + ' ' : '') + word.slice(0, n)); cur = ''; word = word.slice(n); }
      const next = cur ? `${cur} ${word}` : word; if (g.measureText(next).width > w) { out.push(cur); cur = word; } else cur = next;
    }
    if (cur) out.push(cur);
    if (out.length > max) { out.length = max; let l = out[max - 1]; while (l && g.measureText(`${l}…`).width > w) l = l.slice(0, -1); out[max - 1] = `${l.replace(/[\s.,;:!?…]+$/, '')}…`; }
    return out;
  };
  const write = (g, text, x, y, w, max, size, weight, color, align = 'left') => { g.font = `${weight} ${size}px ${FONT.text}`; g.fillStyle = color; g.textAlign = align; g.textBaseline = 'alphabetic'; const l = lines(g, text, w, max); l.forEach((t, i) => g.fillText(t, x, y + size * 0.8 + i * size * 1.18)); return y + l.length * size * 1.18; };
  /** The little lighthouse used as the app's icon. */
  const badge = (g, x, y, s, r, bg = C.persimmon) => {
    g.save(); g.translate(x, y); g.scale(s / 100, s / 100); rr(g, 0, 0, 100, 100, r, bg); g.clip();
    g.fillStyle = 'rgba(255,255,255,.42)'; g.beginPath(); g.moveTo(50, 33); g.lineTo(-6, 12); g.lineTo(-6, 54); g.moveTo(50, 33); g.lineTo(106, 12); g.lineTo(106, 54); g.fill();
    g.fillStyle = C.ink; rr(g, 40, 14, 20, 10, 4, C.ink); g.fillStyle = '#fff'; rr(g, 42, 25, 16, 13, 2, '#FFF3C4'); rr(g, 36, 39, 28, 6, 3, C.ink);
    g.fillStyle = '#fff'; g.beginPath(); g.moveTo(41, 46); g.lineTo(59, 46); g.lineTo(67, 92); g.lineTo(33, 92); g.fill(); g.fillStyle = C.cobalt; g.fillRect(-2, 84, 104, 20); g.restore();
  };
  const [evMap, evSet] = await Promise.all([tex('s_ev_1'), tex('s_ev_3')]);
  const bar = (g, w, c, pad = 34) => { g.fillStyle = c; rr(g, w - pad - 44, 30, 44, 21, 7, c); for (let i = 0; i < 4; i++) rr(g, w - pad - 98 + i * 11, 46 - i * 5, 7, 6 + i * 5, 2, c); };
  /** The clock as large as it goes above a message, whose card starts at `end` px: in two rows, in one, or not at all. */
  const clock = (g, os, w, end) => {
    const room = end - 78, rows = os === 'ios' ? ['9:41'] : room > 140 ? ['09', '41'] : ['09:41']; if (room < 44) return;
    const size = Math.min(os === 'ios' ? 176 : rows[1] ? 210 : 112, room / (rows.length * 0.78)), rise = size * 0.7, step = size * 0.86, top = 78 + (room - rise - step * (rows.length - 1)) / 2;
    g.fillStyle = os === 'ios' ? '#0B2A66' : '#2B1D66'; g.textAlign = 'center'; g.textBaseline = 'alphabetic'; g.font = os === 'ios' ? `700 ${size}px ${FONT.text}` : `400 ${size}px ${FONT.display}`; rows.forEach((t, i) => g.fillText(t, w / 2, top + rise + i * step));
  };
  /** Android: a big stacked clock. iPhone: a wide clock under the island. Both make room for a message. In-app: the EV charging app behind it. */
  const face = (os, mode, end) => (g, w, h) => {
    if (mode === 'inapp') { const im = (os === 'ios' ? evSet : evMap).image; g.fillStyle = os === 'ios' ? '#F7F8FA' : '#DCE3E9'; g.fillRect(0, 0, w, h); if (im?.width) g.drawImage(im, 0, 0, w, (w * im.height) / im.width); g.fillStyle = 'rgba(15,17,24,.46)'; g.fillRect(0, 0, w, h); return; }
    if (os === 'android') {
      g.fillStyle = C.lilac; g.fillRect(0, 0, w, h); g.fillStyle = '#B7A2FF'; g.beginPath(); g.arc(w * 0.92, h * 0.68, 250, 0, TAU); g.fill(); g.fillStyle = C.pink; g.beginPath(); g.arc(w * 0.1, h * 0.93, 230, 0, TAU); g.fill(); bar(g, w, '#2B1D66', 30);
      if (mode) return clock(g, os, w, end); g.fillStyle = '#2B1D66'; g.textAlign = 'center'; g.textBaseline = 'alphabetic'; g.font = `400 210px ${FONT.display}`; g.fillText('09', w / 2, 320); g.fillText('41', w / 2, 500);
    } else {
      g.fillStyle = C.sky; g.fillRect(0, 0, w, h); g.fillStyle = '#8CC3FF'; g.beginPath(); g.moveTo(0, h * 0.62); g.bezierCurveTo(w * 0.3, h * 0.5, w * 0.6, h * 0.74, w, h * 0.56); g.lineTo(w, h); g.lineTo(0, h); g.fill(); g.fillStyle = '#4E93FF'; g.beginPath(); g.moveTo(0, h * 0.8); g.bezierCurveTo(w * 0.4, h * 0.68, w * 0.7, h * 0.9, w, h * 0.74); g.lineTo(w, h); g.lineTo(0, h); g.fill();
      bar(g, w, '#0B2A66', 40); if (mode) return clock(g, os, w, end); g.fillStyle = '#0B2A66'; g.textAlign = 'center'; g.textBaseline = 'alphabetic'; g.font = `700 176px ${FONT.text}`; g.fillText('9:41', w / 2, 300);
    }
  };
  const page = (note) => (g, w, h) => {
    g.fillStyle = '#F7F6F1'; g.fillRect(0, 0, w, h); rr(g, 40, 30, 230, 34, 17, '#17181C'); for (let i = 0; i < 3; i++) rr(g, w - 330 + i * 100, 36, 78, 22, 11, '#D8D6CC');
    g.save(); rr(g, 40, 92, w - 80, 214, 30, C.sky); g.clip(); g.fillStyle = C.butter; g.beginPath(); g.arc(w - 210, 290, 124, 0, TAU); g.fill(); g.fillStyle = '#4E93FF'; g.beginPath(); g.moveTo(0, 282); g.bezierCurveTo(260, 226, 480, 330, w, 252); g.lineTo(w, 400); g.lineTo(0, 400); g.fill(); g.restore();
    if (note) { g.fillStyle = C.ink; g.textAlign = 'left'; g.textBaseline = 'alphabetic'; g.font = `400 60px ${FONT.display}`; g.fillText('The web', 78, 172); g.fillText('gets push', 78, 238); } else { rr(g, 78, 130, 330, 32, 16, '#17181C'); rr(g, 78, 178, 230, 32, 16, '#17181C'); }
    for (let i = 0; i < 3; i++) rr(g, 40 + i * ((w - 56) / 3), 330, (w - 128) / 3, 106, 24, ['#FFB5CC', '#CDBDFF', '#FFE08A'][i]);
  };
  // Cards: 768 px of canvas is the full width of a card.
  const CW = 768, CARD = { push: compact ? 242 : 262, live: 350, inapp: 628 }, EDGE = 58; // EDGE: beside the live notification's bar, whose knob stays on the card
  const drawCard = (os, mode, msg) => (g) => {
    const w = CW, h = CARD[mode], dark = '#17181C', grey = '#565A64';
    if (mode === 'inapp') {
      const cw = 620; g.fillStyle = '#fff'; g.fillRect(0, 0, w, h); g.fillStyle = C.butter; g.fillRect(0, 0, cw, 224); g.save(); g.translate(0, -26); g.fillStyle = '#FFF3C4'; g.beginPath(); g.moveTo(310, 92); g.lineTo(-10, 0); g.lineTo(-10, 190); g.moveTo(310, 92); g.lineTo(cw + 10, 0); g.lineTo(cw + 10, 190); g.fill();
      g.fillStyle = C.persimmon; g.beginPath(); g.moveTo(270, 116); g.lineTo(350, 116); g.lineTo(378, 250); g.lineTo(242, 250); g.fill(); g.fillStyle = '#fff'; g.beginPath(); g.moveTo(262, 156); g.lineTo(358, 156); g.lineTo(366, 196); g.lineTo(254, 196); g.fill(); rr(g, 256, 104, 108, 16, 8, dark); rr(g, 276, 70, 68, 34, 6, '#fff'); g.fillStyle = C.persimmon; g.beginPath(); g.moveTo(262, 70); g.lineTo(310, 34); g.lineTo(358, 70); g.fill();
      g.restore(); g.fillStyle = C.cobalt; g.fillRect(0, 200, cw, 24);
      g.font = `700 60px ${FONT.text}`; const alone = lines(g, msg.title, cw - 80, 2).length * 71, y = write(g, msg.title, cw / 2, msg.body ? 250 : 224 + (h - 342 - alone) / 2, cw - 80, 2, 60, 700, dark, 'center'); write(g, msg.body, cw / 2, y + 8, cw - 70, y > 330 ? 2 : 3, 45, 500, grey, 'center');
      rr(g, 44, h - 118, cw - 88, 84, os === 'ios' ? 26 : 42, dark); g.font = `700 42px ${FONT.text}`; g.fillStyle = '#fff'; g.textAlign = 'center'; g.fillText('OK', cw / 2, h - 61); return;
    }
    g.fillStyle = os === 'android' ? '#F6F1FF' : '#fff'; g.fillRect(0, 0, w, h);
    const T1 = compact ? 70 : 56, T2 = compact ? 53 : 43, bs = compact ? 96 : 132, tx = compact ? 130 : 196, tw = w - tx - (compact ? 10 : 34), box = h - (mode === 'live' ? 104 : 0);
    badge(g, compact ? 20 : 34, (box - bs) / 2 + (mode === 'live' ? 4 : 0), bs, os === 'android' ? 50 : 26);
    g.font = `700 ${T1}px ${FONT.text}`; const a = lines(g, msg.title, tw, mode === 'live' || (compact && msg.body) ? 1 : 2).length; g.font = `500 ${T2}px ${FONT.text}`; const room = mode === 'live' || compact ? 2 : a > 1 ? 1 : 3, b = msg.body ? lines(g, msg.body, tw, room).length : 0;
    const top = Math.max(22, (box - (a * T1 + b * T2) * 1.18) / 2 + 2), y = write(g, msg.title, tx, top, tw, a, T1, 700, dark); if (b) write(g, msg.body, tx, y + 4, tw, room, T2, 500, grey);
    if (mode === 'live') rr(g, EDGE, h - 84, w - 2 * EDGE, 34, 17, os === 'android' ? '#DCCFFF' : '#DDE1E8');
  };

  await stage.rest();

  /* ---------- the fleet ---------- */
  /** A name plate on the front of a float: the plate is moulded with it, the lettering is printed on top. */
  const named = async (s, text, w, y, z, tilt) => { const at = { at: [0, y, z], rot: [tilt, 0, 0] }, p = plate(w, 0.38, 0.09, 0.12, white, { bevel: 0.025, ...at }); s.add(p); const b = await bake(s), d = decal(text, { width: w * 0.82 }), h = group(d); d.position.z = 0.049; h.position.set(0, y, z); h.rotation.x = tilt; b.add(h); return b; };
  const cards = {};
  for (const [mode, h] of Object.entries(CARD)) {
    const W = mode === 'inapp' ? 620 : CW, k = 1.95 / CW, w = W * k, H = h * k, g = new THREE.ShapeGeometry(K.rrect(w - 0.03, H - 0.03, 0.15), 14), p = g.attributes.position, uv = g.attributes.uv;
    for (let i = 0; i < p.count; i++) uv.setXY(i, (p.getX(i) + w / 2) / w * (W / CW), 1 - (H / 2 - p.getY(i)) / H * (h / 768));
    cards[mode] = { w, h: H, face: g, back: plate(w, H, 0.09, 0.165, white, { bevel: 0.03 }).geometry };
  }
  // The devices show one kind at a time. All hang here too, or the others would not be freed with the scene.
  { const all = group(...Object.values(cards).flatMap((c) => [new THREE.Mesh(c.face, white), new THREE.Mesh(c.back, white)])); all.visible = false; scene.add(all); }
  const bolt = icon('M13 2L4 14h6l-1 8 9-12h-6z', { size: 0.2, depth: 0.05, bevel: 0.012, material: ink });
  const devs = [];
  const addDevice = async (name, { body, float, home, half, yaw, cardAt, size = 1, os, takes }) => {
    const root3 = group(), rock = group(), shell = group(); scene.add(root3); root3.add(rock); rock.add(float, shell); shell.add(body);
    const t = canvasTex(CW, 768), card = group(); card.visible = false;
    const back = mesh(cards.push.back, white, { receive: false }), front = mesh(cards.push.face, new THREE.MeshBasicMaterial({ map: t, toneMapped: false }), { cast: false, receive: false }); front.position.z = 0.0465;
    // The live notification's progress bar is a real, raised bar.
    const L = (CW - 2 * EDGE) * 1.95 / CW, prog = plate(0.086, 0.086, 0.05, 0.043, os === 'ios' ? mat.plastic(C.cobalt) : mat.plastic(C.persimmon), { bevel: 0.012, cast: false, receive: false }), P = prog.geometry.attributes.position, px = Float32Array.from({ length: P.count }, (_, i) => P.getX(i));
    const knob = group(puck(0.105, 0.06, 0.02, white, { rot: [Math.PI / 2, 0, 0], seg: 28 }), bolt.clone()); knob.children[1].position.z = 0.045; knob.children.forEach((m) => { m.castShadow = false; }); const live = group(prog, knob); live.position.set(-L / 2, 0, 0.06);
    card.add(back, front, live); body.add(card);
    const setProg = (v) => { const e = Math.max(0, v * (L - 0.086)); for (let i = 0; i < P.count; i++) P.setX(i, px[i] + 0.043 + (px[i] > 0 ? e : 0)); P.needsUpdate = true; knob.position.set(0.043 + e, 0, 0.03); };
    // Buzz marks: two little arcs either side.
    const arcs = group(); for (const sx of [-1, 1]) for (const r of [0.2, 0.36]) { const a = mesh(new THREE.TorusGeometry(r, 0.03, 8, 18, 1.5), ink, { cast: false, receive: false }); a.rotation.z = -0.75 + (sx < 0 ? Math.PI : 0); a.position.x = sx * (half - 0.02); arcs.add(a); }
    const marks = await bake(arcs, { cast: false, receive: false }); marks.visible = false; body.add(marks);
    const d = { name, os, takes, root3, rock, shell, body, card, back, front, live, t, setProg, marks, home: home.clone(), yaw, size, cardAt, pop: spring(0, 210, 15), load: spring(0, 46, 4.2), sag: spring(0, 60, 4.6), bob: spring(0, 60, 5), tip: spring(0, 70, 5.5), buzz: 0, prog: -1, hit: true, mode: null, seed: devs.length * 2.1, lean: home.x < -1 ? 0.045 : home.x > 1 ? -0.045 : 0.02 };
    root3.position.copy(home); devs.push(d); return d;
  };
  const trim = async (p) => { const P = K.PHONE; for (const [n, w, h, t, q, b] of [['body', P.w, P.h, P.t, P.r, 0.03], ['band', P.w + 0.012, P.h + 0.012, P.t * 0.42, P.r + 0.004, 0.012]]) { const m = p.getObjectByName(n); m.geometry.dispose(); m.geometry = plate(w, h, t, q, ink, { bevel: b, seg: 10 }).geometry; }
    const bz = p.children[2]; bz.castShadow = false; bz.geometry = plate(P.w - 0.035, P.h - 0.035, 0.01, P.r - 0.016, ink, { bevel: 0.003, seg: 10 }).geometry; p.children.filter((m) => m.position.x > 0.4).forEach((m) => { m.geometry = box(0.02, m.position.y > 0.4 ? 0.2 : 0.34, 0.045, 0.008, ink).geometry; });
    // Keep the parts a visitor can see: nothing on the back.
    const keep = p.children.filter((m) => !(m.position.z < -0.03)); for (const m of p.children) if (!keep.includes(m)) m.geometry.dispose(); p.children.length = 0; p.add(...keep); p.children.forEach((m, i) => { m.castShadow = m.receiveShadow = i < 1; }); const b = p.children.filter((m) => m.position.x > 0.4), band = p.getObjectByName('band'); for (const m of b) m.material = band.material; p.add(await bake(group(band, ...b), { cast: false, receive: false })); return p;
  };
  const W1 = 448, H1 = 1000;
  // Android, standing in a life ring.
  const aFace = canvasTex(W1, H1, face('android')), iFace = canvasTex(W1, H1, face('ios')), wFace = canvasTex(1000, 464, page(false));
  await stage.rest(); const android = await trim(phone({ screen: aFace, color: '#22242B' })); await stage.rest(); const iphone = await trim(phone({ screen: iFace, color: '#FBFAF6' }));
  iphone.add(plate(0.27, 0.078, 0.004, 0.039, mat.plastic('#050506', { roughness: 0.3 }), { bevel: 0.001, at: [0, K.PHONE.sh / 2 - 0.078, K.PHONE.t / 2 + 0.0095], cast: false, receive: false }));
  /** The ring and the boat are each one skin with a colour per corner, and their name plate is moulded with them. */
  const vinyl = mat.plastic('#FFFFFF', { vertexColors: true, roughness: 0.64, clearcoat: 0 }), rest = () => stage.rest();
  const afloat = (cast, text, w, y, z, tilt, ...block) => { const b = group(mesh(tag(cast, w, y, z, tilt, ...block).done(), vinyl)), d = decal(text, { width: w * 0.82 }), h = group(d); d.position.z = 0.049; h.position.set(0, y, z); h.rotation.x = tilt; b.add(h); return b; };
  await stage.rest(); const ringFloat = afloat(await ring(rest), 'Android', 1.22, 0.36, 1.27, -0.36);
  await stage.rest(); const boatFloat = afloat(fender(await rig(await boat(rest), rest, [-0.115, -0.061, -0.096]), 0.36), 'iOS', 0.76, 0.295, 0.9, -0.08, RED);
  await stage.rest(); const raftFloat = await (async () => { const s = group(); for (const z of [-0.42, 0.42]) s.add(pill(0.27, 2.5, pink, { at: [0, 0.02, z], rot: [0, 0, Math.PI / 2] })); for (const x of [-0.9, 0, 0.9]) s.add(box(0.2, 0.09, 1.3, 0.04, white, { at: [x, 0.3, 0] })); s.add(slab(2.9, 1.0, 0.13, 0.2, white, { at: [0, 0.38, 0] })); for (const x of [-0.95, 0.95]) s.add(box(0.26, 0.24, 0.42, 0.06, ink, { at: [x, 0.52, -0.05] })); return named(s, 'Web', 0.84, 0.34, 0.75, -0.18); })();
  await stage.rest(); const browser = await (async () => {
    const w = 2.9, h = 1.74, s = group(plate(w, h, 0.17, 0.17, white, { bevel: 0.04 })), top = plate(w - 0.1, 0.3, 0.05, 0.11, ink, { bevel: 0.015, at: [0, h / 2 - 0.2, 0.085] }); s.add(top);
    for (let i = 0; i < 3; i++) s.add(puck(0.052, 0.05, 0.018, [red, pink, white][i], { at: [-w / 2 + 0.22 + i * 0.16, h / 2 - 0.2, 0.125], rot: [Math.PI / 2, 0, 0], seg: 24 }));
    s.add(plate(1.5, 0.16, 0.03, 0.08, white, { bevel: 0.01, at: [0.32, h / 2 - 0.2, 0.115] })); const b = await bake(s);
    const scr = screenMesh(wFace, w - 0.14, h - 0.46, 0.1); scr.position.set(0, -0.15, 0.0865); b.add(scr); return b;
  })();
  const A = await addDevice('Android', { os: 'android', body: android, float: ringFloat, home: new V(-3.12, 0, 0.5), half: 0.72, yaw: 0.2, takes: ['push', 'live', 'inapp'], cardAt: { push: [0.02, 0.18, 0.34], live: [0.0, 0.31, 0.34], inapp: [0, 0.27, 0.34] } });
  const I = await addDevice('iOS', { os: 'ios', body: iphone, float: boatFloat, home: new V(3.1, 0, 0.35), half: 0.72, yaw: -0.24, takes: ['push', 'live', 'inapp'], cardAt: { push: [-0.02, 0.3, 0.34], live: [-0.02, 0.34, 0.34], inapp: [0, 0.27, 0.34] } });
  const B = await addDevice('Web', { os: 'web', body: browser, float: raftFloat, home: new V(0.06, 0, 3.6), half: 1.68, yaw: -0.06, size: 1.42, takes: ['push'], cardAt: { push: [0.5, 0.16, 0.42] } });

  let near = null;
  /** Where the three float, and how high their cards are before them. A phone's window has less room beside the tower. */
  const stand = (small) => {
    if (small === near) return; const turned = near !== null; near = small;
    A.lean = small ? -0.03 : 0.045; I.lean = -A.lean; A.home.set(small ? -2.42 : -3.12, 0, small ? 0.7 : 0.5); I.home.set(small ? 2.46 : 3.1, 0, 0.35); B.home.set(small ? 0.05 : 0.06, 0, small ? 3.75 : 3.6);
    A.cardAt.push[1] = small ? 0.42 : 0.18; I.cardAt.push[1] = small ? 0.42 : 0.3; A.cardAt.live[1] = small ? 0.56 : 0.2; I.cardAt.live[1] = small ? 0.56 : 0.26; A.cardAt.inapp[1] = I.cardAt.inapp[1] = small ? 0.34 : 0.27; B.cardAt.push[0] = small ? 0.02 : 0.5; B.cardAt.push[1] = small ? 0 : 0.16;
    if (turned) redress();
  };

  await stage.rest();

  /* ---------- small life: buoys and clouds ---------- */
  const buoy = await (async () => { const s = group(lathe(soft([[0, -0.1], [0.26, -0.1], [0.3, 0.06], [0.2, 0.2], [0.09, 0.5], [0, 0.5]], 0.05), red, 32), cyl(0.02, 0.02, 0.22, ink, { at: [0, 0.6, 0], seg: 10 }), ball(0.07, white, { at: [0, 0.74, 0] }), lathe(soft([[0.2, 0.2], [0.17, 0.2], [0.135, 0.33], [0.16, 0.33]], 0.01), white, 32)); return bake(s); })();
  const buoys = [[-3.9, -1.9], [3.7, -2.3]].map(([x, z]) => { const b = buoy.clone(); b.position.set(x, 0, z); scene.add(b); return b; });
  const puff = cloudParts(); await stage.rest();
  const clouds = [[-5.75, 3.9, -3.4, compact ? 0.72 : 0.98], [3.5, 4, -3.8, 0.82]].map(([x, y, z, s], i) => { const c = group(mesh(...puff, { cast: false, receive: false })); if (i) { c.children[0].scale.x = -1; c.children[0].position.x = 0.14; } c.position.set(x, y, z); c.userData = { x, y, load: spring(0, 34, 2.6) }; c.scale.set(s, s, s * 0.8); scene.add(c); return c; });

  /* ---------- the cable from the control box ---------- */
  const cableU = { uP: { value: -1 }, uK: { value: 0 } }, cableMat = new THREE.MeshStandardMaterial({ color: '#22242B', roughness: 0.8 });
  cableMat.onBeforeCompile = (s) => {
    Object.assign(s.uniforms, cableU);
    s.vertexShader = s.vertexShader.replace('#include <common>', '#include <common>\nuniform float uP,uK;varying float vB;').replace('#include <begin_vertex>', 'float q=(uv.x-uP)*11.;vB=exp(-q*q)*uK;vec3 transformed=position+normal*vB*.17;');
    s.fragmentShader = s.fragmentShader.replace('#include <common>', '#include <common>\nvarying float vB;').replace('#include <color_fragment>', '#include <color_fragment>\ndiffuseColor.rgb=mix(diffuseColor.rgb,vec3(1.,.1,.036),smoothstep(.15,.7,vB));');
  };
  let cable = null;
  const plug = await (async () => {
    const s = group(lathe(soft([[0, -0.32], [0.35, -0.32], [0.35, 0.13], [0.26, 0.13], [0.25, 0.08], [0, 0.08]], 0.045, 2), ink, 30), lathe(soft([[0, 0.05], [0.215, 0.05], [0.23, 0.2], [0.23, 0.36], [0.17, 0.42], [0, 0.42]], 0.05, 2), red, 28));
    const boot = [[0, 0.38]]; for (let i = 0; i < 4; i++) { const y = 0.41 + i * 0.075, r = 0.172 - i * 0.012; boot.push([r - 0.028, y], [r, y + 0.018], [r, y + 0.042], [r - 0.028, y + 0.06]); } s.add(lathe([...boot, [0.118, 0.72], [0, 0.72]], ink, 20)); s.rotation.x = Math.PI / 2; const b = await bake(group(s)); b.children[0].material = vinyl; return b;
  })();
  scene.add(plug);
  const ray = new THREE.Raycaster(), standing = new THREE.Plane(new V(0, 1, 0), -(FLOOR + 0.11)), round = (a, r, y) => new V(Math.sin(a) * r, y, Math.cos(a) * r);
  /** The point on `plane` that is seen at x, y in the window. */
  const seenAt = (x, y, plane) => { ray.setFromCamera(new THREE.Vector2((x / stage.w) * 2 - 1, 1 - (y / stage.h) * 2), camera); return ray.ray.intersectPlane(plane, new V()); };
  /** Lays it from under the control box, at x, y, to the plug, which sits in the tray's side where it is `clear` px from the left or more. */
  function layCable(x, y, clear) {
    let a = tall ? -1.3 : -1.02; while (a < -0.5 && stage.project(round(a, SEA + 1.05, -0.42)).x < clear) a += 0.03;
    plug.position.copy(round(a, SEA + 0.3, -0.42)); plug.rotation.y = a; const from = seenAt(x, y, standing); if (!from) return;
    const p1 = tall ? round(a - 0.02, SEA + 1.42, -0.72) : round(a - 0.06, SEA + 1.62, -0.7), pts = [from, p1.clone().lerp(from, 0.5).setY(FLOOR + 0.13), p1, round(a, SEA + 1.2, -0.44), round(a, SEA + 1, -0.42), round(a, SEA + 0.8, -0.42)];
    if (cable) { scene.remove(cable); cable.geometry.dispose(); }
    cable = tube(pts, 0.1, cableMat, { seg: 56 }); scene.add(cable);
  }
  /** How far a cloud drifts to either side of where it hangs. */
  const DRIFT = 0.227;
  /** Hangs a cloud where its middle is seen at x and its foot at y. */
  function hang(c, x, y) {
    const s = c.scale.x, flat = new THREE.Plane(new V(0, 0, 1), -c.position.z), at = seenAt(x, y, flat); if (!at) return;
    c.position.x = c.userData.x = at.x - 0.08 * s; c.position.y = c.userData.y = at.y + 0.48 * s;
  }

  /* ---------- camera ---------- */
  const EL = 0.345, target = new V(0, 0, 0), eye = new V(); let dist = 24, tall = false, stale = true, fleet = [0, 0];
  /** The tray's half width, how far a card at the left reaches out, and the tower's height with its ball, in units as they are seen; and where in the word the tower hides the least: on the left half of the o, clear of the c. */
  const RIM = 5.75, REACH = 4.72, TOP = 6.62, GAP = 0.735;
  const look = (px, py) => { const e = EL + py * -0.035, a = px * 0.07; eye.set(Math.sin(a) * Math.cos(e), Math.sin(e), Math.cos(a) * Math.cos(e)).multiplyScalar(dist).add(target); camera.position.copy(eye); camera.lookAt(target); };
  function fit() {
    stale = false; const { w, h } = stage, foot = +stage.get('foot', h - 70), word = told('word') ?? { x: 0, y: 74, w, h: w * 0.19 }, box = told('box') ?? { x: 40, y: foot - 380, w: 396, h: 358 }, lead = told('lead');
    const small = stage.vw <= 560, end = box.x + box.w; let ppu, sx, sy; tall = !!+stage.get('stacked', 0); camera.fov = 26; stand(small);
    if (!tall) {
      const wrap = Math.min(w, 1400), left = (w - wrap) / 2, gap = word.x + word.w * GAP;
      // Where there is height to spare, the whole scene goes up until the roof stands in front of the word. 1 is a tower that still ends below it.
      const rise = (size) => { ppu = size; sy = foot - 2.95 * ppu; sy -= clamp(sy - TOP * ppu - (word.y + word.h * 0.3), 0, 140); return clamp((sy - TOP * ppu - word.y - word.h * 0.12) / (word.h * 0.18)); };
      // The whole tray is in the window, and what stands on it clear of the control box. A tower that stands before the word is where it
      // hides the least of it, or the c would look like another o, and the tray is as much smaller as that takes.
      const most = Math.min(wrap * 0.0595, foot * 0.0945, (w - end - 22) / (RIM + REACH)); let low = rise(most); if (low < 1) low = rise(Math.min(most, (w - 4 - gap) / RIM));
      sx = clamp(lerp(gap, left + wrap * 0.7, low), end + 10 + REACH * ppu, w - 4 - RIM * ppu);
      // The roof's ball ends under the bar, where what scrolls is cut off.
    } else { ppu = Math.min(w / (small ? 8.4 : 10.2), (foot - 78) / 9.52); sx = w * 0.5; sy = foot - 2.9 * ppu; }
    dist = h / (2 * Math.tan((camera.fov * Math.PI) / 360) * ppu); camera.near = 1; camera.far = dist + 40;
    camera.setViewOffset(w, h, w / 2 - sx, h / 2 - sy, w, h); look(0, 0); camera.updateMatrixWorld();
    // The clouds hang from the foot of the word. With the gull on it the left one sinks, and still stays off the text under it. In a narrow window they stay whole while they drift.
    const wide = clouds.map((c) => 1.16 * c.scale.x * ppu * 0.88);
    if (tall) { const y = word.y + word.h * 0.94 + 6, edge = 8 + (DRIFT + 0.07) * ppu; hang(clouds[0], wide[0] + edge, y + wide[0] * 1.1); hang(clouds[1], w - wide[1] - edge, y + wide[1] * 1.1); }
    else { hang(clouds[0], word.x + word.w * 0.402, Math.min(word.y + word.h * 1.03, (lead?.y ?? 1e4) + 4 - 0.36 * ppu)); hang(clouds[1], word.x + word.w * 0.93, word.y + word.h * 0.95); }
    // A phone's window has no place for it: whatever showed of it looked like something broken off.
    plug.visible = !small; if (cable) cable.visible = !small;
    if (!tall) layCable(end - 90, box.y + box.h * 0.84, end + 18); else if (!small) layCable(box.x + 1.5 * ppu, box.y + 60, 1.2 * ppu);
    fleet = [Math.min(...[A, I].map((d) => stage.project(new V(d.home.x, 3.1, d.home.z)).y)), stage.project(new V(B.home.x, 0, B.home.z + 0.9)).y]; stage.tell('fleet', fleet.map((y) => y.toFixed(0)).join(',')); gull.moved();
  }
  stage.onResize(() => { stale = true; });

  /* ---------- the keeper: Pip has the big window, and a cap ---------- */
  await stage.rest(); const PR = compact ? 0.285 : 0.235, pip = K.buddy({ r: PR, feet: false });
  {
    // Its band is as wide as his head is up there, so it is pulled down over it, and it turns with him.
    const cap = group(lathe(soft([[0, 0.1], [0.76, 0.1], [0.77, 0.17], [0.92, 0.33], [0.85, 0.46], [0, 0.52]].map(([x, y]) => [x * PR, y * PR]), 0.035 * PR, 3), white, 32), lathe(soft([[0.6, -0.06], [0.785, -0.06], [0.8, 0.13], [0.6, 0.13]].map(([x, y]) => [x * PR, y * PR]), 0.03 * PR, 3), ink, 32));
    const peak = puck(0.6 * PR, 0.075 * PR, 0.022 * PR, ink, { seg: 28, at: [0, -0.01 * PR, 0.48 * PR], rot: [0.2, 0, 0] }); peak.scale.z = 0.96; cap.add(peak);
    const worn = await bake(cap, { cast: false }); worn.position.set(0, 0.67 * PR, -0.03 * PR); worn.rotation.set(-0.07, 0, 0.07); pip.children[0].children[0].add(worn);
    pip.traverse((m) => { m.castShadow = false; }); pip.position.set(0, 2.8 - KEEP + 0.035, shaft(2.8) + 0.005); tower.add(pip); stage.hide(pip);
  }

  /* ---------- the gull: white, round, a bit too heavy ---------- */
  await stage.rest();
  const gull = await (async () => {
    const GS = compact ? 1.24 : 1.1, root3 = group(), tilt = group(), { bod, headP, lid, feet, wings, bend, free } = await gullModel(() => stage.rest()); (stage.ended ??= new AbortController()).signal.addEventListener('abort', free);
    root3.rotation.order = 'YXZ'; root3.scale.setScalar(GS); root3.add(tilt); tilt.add(bod, feet); scene.add(root3); root3.visible = false;
    const core = group(); core.position.y = 0.6; root3.add(core);
    const hit = mesh(new THREE.SphereGeometry(0.62, 10, 8), ink); hit.position.set(0, 0.6, 0); hit.visible = false; tilt.add(hit);
    // What a fright leaves behind.
    const N = 7, down = new THREE.InstancedMesh((() => { const q = new THREE.Shape(); q.moveTo(0, -0.13); q.quadraticCurveTo(0.075, 0, 0, 0.13); q.quadraticCurveTo(-0.075, 0, 0, -0.13); return new THREE.ShapeGeometry(q, 6); })(), new THREE.MeshStandardMaterial({ color: '#FFFFFF', roughness: 0.8, side: THREE.DoubleSide, emissive: '#8A8F9C', emissiveIntensity: 0.35 }), N), fl = Array.from({ length: N }, () => ({ p: new V(), v: new V(), a: 9, s: 1 })), M = new THREE.Matrix4(), Q = new THREE.Quaternion(), E = new THREE.Euler(), S1 = new V(); down.castShadow = false; down.visible = false; down.frustumCulled = false; scene.add(down);

    /* where he sits */
    const anchor = (parent, x, y, z) => { const o = group(); o.position.set(x, y, z); parent.add(o); return o; }, hP = K.PHONE.h / 2 + 0.008;
    const float = (d, y, yaw, x = 0) => ({ d, at: anchor(d.body, x, y, 0), yaw, land() { d.bob.v -= 2.4; d.tip.v += 0.7; d.load.to = 1; }, leave() { d.bob.v += 1.6; d.load.to = 0; } });
    // On the rail he sits so far forward that the edge of the roof stays behind his wing, and so far round that it hides all of his tail.
    const rail = { at: anchor(tower, Math.sin(-0.88) * 1.04, 4.615, Math.cos(-0.88) * 1.04), yaw: -0.62, land() { press.v = 1.7; }, leave() {} };
    const cloud = (c, x, yaw) => ({ at: anchor(c, x, 0.76, 0.16), yaw, land() { c.userData.load.v += 4; c.userData.load.to = 1; }, leave() { c.userData.load.to = 0; } });
    // And on the card so far round that his tail isn't right behind his head, like an ear.
    const card = { at: anchor(A.card, 0, 0, 0), yaw: 0.6, card: A, land() { A.sag.v += 3; A.sag.to = 1; A.load.to = 0.8; A.bob.v -= 1.6; }, leave() { A.sag.to = 0; A.load.to = 0; } };
    const spots = [rail, float(A, hP, 0.62), cloud(clouds[0], compact ? 0.42 : 0.1, 0.55), float(I, hP, -0.62), float(B, 0.88, 0.5, compact ? 0.5 : 0.7)];

    const wrap = (a) => a - TAU * Math.round(a / TAU), spotAt = (p, out) => { p.at.updateWorldMatrix(true, false); return out.setFromMatrixPosition(p.at.matrixWorld); };
    const open = spring(0, 150, 13), sq = spring(1, 330, 12), yawS = spring(0, 420, 30), pitS = spring(0.05, 420, 30), rolS = spring(0, 260, 24), alert = spring(0, 260, 17), lidS = spring(-0.05, 900, 60);
    let on = null, to = null, seat = 0, curve = null, u = 0, T = 3, yaw = 0, bank = 0, phase = 0, crouch = 0, since = 9, now = 0, stay = 0, wants = false, look = 0, lookYaw = 0.4, lookRoll = 0, stareFor = 0, blink = 2, shut = 0, slow = 0, times = [], turn = 1, seen = false;
    const pos = new V(), goal = new V(), tan = new V();

    /* In a narrow window the word is right behind the rail and the left cloud, and he would hide a letter of it. So he starts on the phone, and leaves those two out. */
    const hides = (p) => tall && (p === rail || p === spots[2]), first = () => (tall ? 1 : 0);
    const next = () => { do seat = (seat + 1) % spots.length; while (spots[seat] === on || spots[seat] === to || hides(spots[seat])); return spots[seat]; };
    const sit = (p) => { on = p; seen = false; to = null; curve = null; since = 0; crouch = 0; spotAt(p, root3.position); yaw = p.yaw; bank = 0; alert.to = 0; p.land(); if (p === card) stay = 6.5; if (reduced) { since = 9; root3.rotation.y = yaw; } else sq.v = -6.5; look = 1.6; if (p === card) say('staying'); else keep(); };
    function fly(p, start) {
      on?.leave(); on = null; to = p; root3.visible = true; if (reduced) return sit(p);
      const from = start ?? root3.position.clone(), cx = HOME.x, cz = HOME.z + 0.4, R = compact ? 2.7 : 3.4; root3.position.copy(from); spotAt(p, goal);
      const a0 = Math.atan2(from.x - cx, from.z - cz), a1 = Math.atan2(goal.x - cx, goal.z - cz); let ccw = (((a1 - a0) % TAU) + TAU) % TAU, dir = 1; if (ccw < 2.5 || (TAU - ccw > 2.5 && (turn = -turn) < 0)) { dir = -1; ccw = TAU - ccw; }
      const n = Math.max(3, Math.ceil(ccw / 0.95)), pts = [from.clone()]; if (!start) pts.push(from.clone().add(new V(Math.sin(a0) * 0.35, 0.75, Math.cos(a0) * 0.35 + 0.2)));
      for (let i = 0; i < n; i++) { const k = (i + 0.7) / (n + 0.4), a = a0 + dir * ccw * k; pts.push(new V(cx + Math.sin(a) * R, 5.15 + 0.32 * Math.sin(i * 2.1), cz + Math.cos(a) * R * 0.82)); }
      pts.push(new V(goal.x - Math.sin(p.yaw) * 0.95, goal.y + 0.8, goal.z - Math.cos(p.yaw) * 0.6), goal.clone()); curve = new THREE.CatmullRomCurve3(pts, false, 'centripetal'); T = clamp(curve.getLength() / 4.8, 2.2, 3.7); u = 0; since = 0;
    }
    const scare = () => { const p = wants ? card : next(); wants = false; spotAt(on, pos); fl.forEach((f, i) => { f.p.copy(pos).add(tan.set(Math.sin(i * 2.4) * 0.35, 0.5 + 0.1 * (i % 3), Math.cos(i * 2.4) * 0.3)); f.v.set(Math.sin(i * 2.4) * 1.5, 1.6 + (i % 3) * 0.5, Math.cos(i * 2.4) * 1.1); f.a = -i * 0.03; f.s = (compact ? 1.7 : 1.35) * (0.8 + 0.12 * (i % 4)); }); down.visible = !reduced; fly(p); };

    return {
      holds: (d) => on === card && stay > 0 && (!d || d === A), under: () => root3.visible && !!stage.pick([hit]),
      /** Tapped. He just looks at you. */
      stare() { stareFor = 3; blink = 1.5; slow = 1; },
      hear(auto) {
        if (auto || (!on && !to)) { seat = first(); fly(spots[seat], new V(compact ? 6 : 9.5, 5.4, -0.6)); return; }
        times = times.filter((x) => now - x < 5.5); times.push(now); if (this.holds()) { this.stare(); return; }
        if (times.length >= 3) { wants = true; if (!on && to !== card) { wants = false; fly(card); } }
        if (on) { alert.to = 1; stareFor = 0; if (on === card || reduced) scare(); }
      },
      flash() { if (on && alert.to && !on.d) scare(); }, jolt(d) { if (on && alert.to && on.d === d) scare(); },
      step(dt, t) {
        now += dt; if (!root3.visible) return; since += dt; card.at.position.set(cards[A.mode ?? 'push'].w * (compact ? -0.16 : -0.27), cards[A.mode ?? 'push'].h / 2 + 0.01, 0.01);
        let flap = 0, flex = 0, amp = 0, pitch = 0, roll = 0, puff = 0, tuck = 0, hy = 0, hp = 0.05, hr = 0;
        if (curve) {
          // Hovers, furious, if the notification he picked isn't up yet.
          const late = to === card && !(A.hit && A.pop.to === 1 && A.pop.x > 0.8), du = dt / T; u = Math.min(1, u + du * (late && u > 0.72 ? clamp((0.86 - u) * 7) : 1));
          const s = 1 - (1 - u) ** 1.55; curve.getPointAt(s, pos); spotAt(to, goal); pos.lerp(goal, smooth(map(u, 0.8, 1))); curve.getTangentAt(Math.min(0.995, s), tan);
          const near = smooth(map(u, 0.8, 0.97)), panic = 1 - smooth(map(u, 0.12, 0.42)), glide = smooth(map(Math.sin(u * 15 + 1), 0.1, 0.8)) * (1 - near) * (1 - panic), want = near > 0.4 ? to.yaw : Math.atan2(tan.x, tan.z), was = yaw; yaw += wrap(want - yaw) * (1 - Math.exp(-(near > 0.4 ? 9 : 7) * dt)); const rate = dt > 0 ? wrap(yaw - was) / dt : 0; bank = lerp(bank, clamp(-rate * 0.24, -0.85, 0.85) * (1 - near), 1 - Math.exp(-6 * dt));
          phase += dt * TAU * (lerp(4.2, 8.6, panic) + near * 3.4) * (1 - glide * 0.86); amp = lerp(lerp(0.62, 1.0, panic), 0.8, near) * (1 - glide * 0.9); flap = Math.sin(phase) * amp + 0.18 + glide * 0.14; flex = Math.cos(phase) * amp; // the tips come after
          open.to = 1; pitch = -clamp(tan.y, -1, 1) * 0.55 * (1 - near) - 0.5 * near * (1 - smooth(map(u, 0.97, 1))); roll = bank + Math.sin(now * 33) * 0.13 * panic; tuck = 1 - near; pos.y -= Math.sin(phase) * amp * 0.09; root3.position.copy(pos); hp = 0.12 * near; hy = near ? 0 : clamp(-bank * 0.5, -0.4, 0.4); lidS.to = -0.95; crouch = 0;
          if (u >= 1) sit(to);
        } else if (on) {
          spotAt(on, root3.position); yaw = on.yaw; if (!seen && since > 1.2) { seen = true; const q = stage.project(core); stage.tell('gull', `${q.x.toFixed(0)},${q.y.toFixed(0)}`); } open.to = since < 0.26 ? 1 : 0; flap = since < 0.4 ? Math.sin(since * 40) * 0.4 : 0;
          // Settles his feathers.
          const e = since > 0.7 && since < 1.55 ? Math.sin(((since - 0.7) / 0.85) * Math.PI) : 0; roll = Math.sin(since * 47) * 0.1 * e; puff = 0.12 * e; if (e) open.to = 0.05 + 0.07 * Math.abs(Math.sin(since * 24)); if (!reduced && since < 1.6 && on === card) roll += A.card.rotation.z * 0.4;
          crouch = damp(crouch, since > 1.8 && !alert.to ? 1 : 0, 5, dt); if (stay > 0 && on === card && (stay -= dt) <= 0) times = [];
          if (!reduced) look -= dt; if (look < 0) { look = 1.3 + Math.random() * 2.4; const k = Math.random(); lookYaw = k < 0.34 ? 9 : (Math.random() * 2 - 1) * 1.25; lookRoll = Math.random() < 0.25 ? 0.34 * Math.sign(lookYaw || 1) : 0; }
          const you = stareFor > 0 || on === card || lookYaw === 9; if (stareFor > 0) stareFor -= dt;
          if (you) { hy = clamp(wrap(Math.atan2(camera.position.x - root3.position.x, camera.position.z - root3.position.z) - yaw), -1.7, 1.7); hp = -0.2; } else { hy = lookYaw; hr = lookRoll; }
          lidS.to = alert.to ? -0.95 : you ? 0.16 : -0.08; if (alert.to) { hy *= 0.4; hr = 0; hp = -0.08; }
        }
        if (!reduced || stareFor > 0) blink -= dt; if (blink < 0 && !curve && !alert.to) { shut = slow ? 0.42 : 0.12; slow = on === card || stareFor > 0 ? 1 : 0; blink = 2 + Math.random() * 3; } if (shut > 0) { shut -= dt; lidS.to = 1.5; }
        const s = clamp(sq.step(dt), 0.55, 1.35), w = open.step(dt), al = Math.max(0, alert.step(dt)); root3.rotation.y = yaw; tilt.rotation.set(pitch, 0, roll); const g = (1 / Math.sqrt(s)) * (1 + puff); bod.scale.set(g, s * (1 + puff * 0.5), g); bod.position.y = -crouch * 0.09 + al * 0.035;
        headP.position.y = 0.8 + al * 0.085; headP.rotation.set(pitS.step(dt), yawS.step(dt), rolS.step(dt)); yawS.to = hy; pitS.to = hp - pitch * 0.7; rolS.to = hr - roll * 0.5; lid.rotation.x = lidS.step(dt); bend(); feet.rotation.x = tuck * 1.2;
        for (const { w: m, s: k, rest, at } of wings) { Q.setFromEuler(E.set(0, 0, k * flap)); m.quaternion.slerpQuaternions(rest, Q, clamp(w, 0, 1)); m.position.copy(at); m.position.x = lerp(at.x, k * 0.25, w); m.position.y += 0.05 * w; const wing = m.morphTargetInfluences; wing[0] = 1 - clamp(w); wing[1] = -flex * clamp(w); }
        if (down.visible) { let live = 0; fl.forEach((f, i) => { f.a += dt; const k = clamp((3 - f.a) / 0.6) * smooth(map(f.a, 0, 0.12)); if (f.a < 3) live++; f.v.multiplyScalar(Math.exp(-2.1 * dt)); f.v.y -= 1.5 * dt; f.p.addScaledVector(f.v, dt); f.p.x += Math.sin(f.a * 3.4 + i) * 0.5 * dt; Q.setFromEuler(E.set(Math.sin(f.a * 2.6 + i) * 0.9, f.a * 1.3 + i, Math.sin(f.a * 3.4 + i * 2) * 1.1)); down.setMatrixAt(i, M.compose(f.p, Q, S1.setScalar(Math.max(0.0001, k * f.s)))); }); down.instanceMatrix.needsUpdate = true; if (!live) down.visible = false; }
      },
      /** He is simply there, with less motion or when he was before. */
      settle(where = first()) { seat = hides(spots[where]) ? first() : where; root3.visible = true; sit(spots[seat]); since = 9; sq.v = 0; root3.rotation.y = yaw; },
      /** The window has changed, and he with it. If it is narrow now and he sits on the word, or is about to, he looks for another place. */
      moved() { seen = false; if (hides(on ?? to)) fly(next()); },
      get seat() { return seat; },
    };
  })();

  /* ---------- sending ---------- */
  const grip = mesh(new THREE.CylinderGeometry(0.95, 1.5, 6.2, 12), ink); grip.position.y = 3; grip.visible = false; tower.add(grip); // what a pointer can press

  const dress = (d, m, msg) => {
    d.mode = m; const on = d.takes.includes(m); if (d.os === 'web') wFace.redraw(page(!on)); else { const c = cards[m], top = d.cardAt[m][1] + c.h / 2; (d.os === 'android' ? aFace : iFace).redraw(face(d.os, m, (K.PHONE.sh / 2 - top) * H1 / K.PHONE.sh + (d.os === 'ios' ? 4 : -14))); }
    if (!on) return; const c = cards[m]; d.t.redraw(drawCard(d.os, m, msg)); d.back.geometry = c.back; d.front.geometry = c.face; d.live.visible = m === 'live'; d.live.position.y = -c.h / 2 + 67 * 1.95 / CW; d.cardPos = d.cardAt[m]; d.prog = m === 'live' ? 0 : -1; d.setProg(0);
  };
  const T = { up: 0.55, flare: 1.0, ring: 1.08 }; let since = -1, byItself = false, job = null, spin = 0.35, wait = 0, flare = spring(0, 90, 9), shown = false, ringR = -3;
  const press = spring(0, 300, 14);
  const say = (what) => stage.tell('said', what);
  /** For when the scene is built again: the last message, whether it has arrived, and where the gull sits. */
  function keep() { if (job) stage.keep('last', JSON.stringify({ ...job, done: shown, seat: gull.seat })); }
  function send(auto = false) {
    // A press from before the scene was there comes in when the first message has just left with the same words.
    if (byItself && since < 0.3) return; byItself = auto;
    job = { mode: stage.get('kind', 'push'), title: String(stage.get('title', '')), body: String(stage.get('message', '')) }; shown = false;
    for (const d of devs) { d.hit = false; if (gull.holds(d)) continue; d.pop.to = 0; d.pop.k = 420; d.pop.c = 34; }
    since = 0; say('sending'); gull.hear(auto); keep();
    // With less motion nothing travels, but the phones are empty for a moment: the same words again would look like nothing happened.
    if (reduced) { since = 99; wait = 0.5; }
  }
  const land = (d) => {
    d.hit = true; dress(d, job.mode, job); const on = d.takes.includes(job.mode); d.bob.v += 1.5; d.tip.v += 1.1; if (gull.holds(d)) d.pop.x = 0.8; gull.jolt(d);
    if (on) { d.pop.k = 210; d.pop.c = 13; d.pop.to = 1; d.buzz = reduced ? 0 : 0.62; if (reduced && d.prog >= 0) { d.prog = 1; d.setProg(1); } }
  };
  /** A phone was turned: the cards hang elsewhere on the screens now, and the clocks have to make room for them again. If there are any: the scene can be there long before it is seen. */
  const redress = () => { for (const d of devs) if (d.hit && d.mode) { const p = d.prog; dress(d, d.mode, job); if (p >= 0) { d.prog = p; d.setProg(p); } } };
  const finish = () => { shown = true; say(gull.holds() ? 'unmoved' : `delivered,${job.mode}`); keep(); };
  stage.onSet((name, v) => {
    if (name === 'send' && v) send(); else if (name === 'stare' && +v) gull.stare();
    else if (['stacked', 'foot', 'word', 'lead', 'box'].includes(name)) stale = true;
  });
  stage.onTap(() => { if (gull.under()) gull.stare(); else if (stage.pick([grip])) { press.v = 5; send(); } });
  stage.onHover(() => stage.tell('cursor', stage.pointer.inside && (gull.under() || stage.pick([grip])) ? 'pointer' : 'default'));
  /** The first message leaves by itself, once what it lands on is in view: the window onto the scene is taller than many a browser's. And once there are words for it: the scene can be there before the page says them. */
  function first() {
    if (stage.get('title') === undefined) return;
    const top = stage.vh - stage.view * (stage.vh + stage.h), shows = Math.min(top + fleet[1], stage.vh) - Math.max(top + fleet[0], 60);
    if (shows > Math.min(fleet[1] - fleet[0], stage.vh - 60) * 0.8) send(true);
  }

  /* ---------- every frame ---------- */
  const place = (d, i, t, dt) => {
    d.bob.step(dt); d.tip.step(dt); d.pop.step(dt); const w = d.load.step(dt), q = d.sag.step(dt); if (d.buzz > 0) d.buzz -= dt;
    const h = d.home, y = wave(h.x, h.z, t); d.root3.position.set(h.x, y + d.bob.x * 0.3 - w * 0.13, h.z);
    const away = Math.atan2(h.x - HOME.x, h.z - HOME.z), k = d.tip.x * 0.3;
    d.rock.rotation.set(Math.cos(away) * k + Math.sin(t * 0.9 + d.seed) * 0.022, 0, -Math.sin(away) * k + Math.sin(t * 0.7 + d.seed * 2) * 0.03 + w * d.lean);
    const b = d.buzz > 0 ? Math.sin(d.buzz * 95) * 0.035 * smooth(d.buzz * 3) : 0; d.body.rotation.z = b; d.marks.visible = d.buzz > 0; if (d.marks.visible) { const q = 0.9 + 0.12 * Math.sin(d.buzz * 40); d.marks.scale.set(1, q, 1); }
    const s = Math.max(0, d.pop.x); d.card.visible = s > 0.02; if (d.card.visible && d.cardPos) { const [x, cy, z] = d.cardPos; d.card.position.set(x * s, cy - q * 0.17, lerp(0.03, z, s)); const z1 = d.size * (d.mode === 'inapp' ? 0.88 : 1); d.card.scale.set(lerp(0.42, 1, s) * z1, lerp(0.2, 1, s) * z1, 1); d.card.rotation.set(0, d.yaw * -0.35 + stage.pointer.sx * 0.08, q * 0.2); }
    if (d.prog >= 0 && d.prog < 1 && s > 0.8) { d.prog = Math.min(1, d.prog + dt / 5.5); d.setProg(ease.inOut(d.prog)); }
    U.uF.value[i].x = h.x; U.uF.value[i].y = h.z;
  };
  const camDir = new V(), bd = new V();
  stage.onFrame((dt, t) => {
    if (stale) fit(); if (!job && dt > 0) first();
    U.uT.value = t; if (since >= 0 && since < 90) since += dt;
    if (wait > 0 && (wait -= dt) <= 0) { for (const d of devs) land(d); finish(); }
    const c = since < 0 || since > 90 ? 99 : since;
    cableU.uP.value = lerp(-0.08, 1.05, c / T.up); cableU.uK.value = c < T.up + 0.1 ? 1 : 0;
    lampGlow.forEach((m, i) => { const at = T.up + 0.05 + i * 0.1, on = c >= at ? 1 : 0, fade = c > 50 ? 1 : on; m.color.set('#3A3D48').lerp(tmpC.set('#FFE08A'), job ? fade : 0.0); });
    if (c >= T.flare && c < T.flare + 0.12 && flare.to === 0) { flare.x = Math.max(flare.x, 0.9); flare.v = 6; }
    flare.step(dt); const f = Math.max(0, flare.x);
    // The lamp turns, and whips round when it fires.
    spin = damp(spin, c > T.up && c < 2.2 ? 3.4 : 0.42, 3, dt); if (!reduced) lamp.rotation.y += spin * dt;
    lens.color.set('#FFE9A8').multiplyScalar(1 + f * 0.9); beamU.uO.value = 0.62 + f * 0.75; bulb.intensity = 5 + f * 42; const hs = 2.3 + f * 3.4 + Math.sin(t * 2.1) * 0.06; halo.scale.set(hs, hs, 1); halo.material.opacity = clamp(0.62 + f * 0.4);
    camDir.copy(camera.position).sub(halo.position).setY(0).normalize();
    beams.forEach((b, k) => { const a = lamp.rotation.y + k * Math.PI; bd.set(Math.cos(a), 0, -Math.sin(a)); b.material.uniforms.uFade.value = 1 - 0.86 * smooth(map(bd.dot(camDir), 0.35, 0.95)); });
    press.step(dt); tower.scale.set(1 - press.x * 0.12, 1 + press.x * 0.2, 1 - press.x * 0.12);
    // The ring.
    ringR = c >= T.ring && c < 60 ? 1.1 + (c - T.ring) * 4.3 : -3; U.uR.value = ringR; U.uA.value = ringR > 0 ? smooth(map(ringR, 1.1, 1.8)) * (1 - 0.35 * smooth(map(ringR, 4, 9))) : 0;
    wall.visible = U.uA.value > 0.02 && ringR < 9; if (wall.visible) { const q = Math.min(ringR, SEA * 2); wall.scale.set(q, 0.95, q); wall.position.set(HOME.x, 0.52, HOME.z); wall.material.uniforms.uO.value = 0.66 * U.uA.value * (1 - 0.75 * smooth(map(ringR, 3, 7.4))); }
    if (job && since >= 0) { let all = true; for (const d of devs) { if (!d.hit && ringR > Math.hypot(d.home.x - HOME.x, d.home.z - HOME.z) - 0.4) land(d); all &&= d.hit; } if (all && !shown) finish(); if (c > 5) since = 99; }
    if (c >= T.flare && c - dt < T.flare) { gull.flash(); pip.hop(2.4); }
    devs.forEach((d, i) => place(d, i, t, dt));
    buoys.forEach((b, i) => { b.position.y = wave(b.position.x, b.position.z, t); b.rotation.set(Math.sin(t * 1.1 + i) * 0.1, i * 2, Math.sin(t * 0.8 + i * 2) * 0.12); });
    clouds.forEach((b, i) => { if (!reduced) b.position.x = b.userData.x + Math.sin(t * 0.22 + i * 2) * DRIFT; b.position.y = b.userData.y - b.userData.load.step(dt) * 0.24; });
    for (let i = 0; i < LEDS; i++) {
      const x = Math.sin(ledA[i]) * (SEA + 0.2), z = Math.cos(ledA[i]) * (SEA + 0.2), d = Math.hypot(x - HOME.x, z - HOME.z); let k = 0;
      if (ringR > 0) k = clamp(1 - Math.abs(ringR - d) / 0.9); 
      led.setColorAt(i, tmpC.copy(cOff).lerp(cOn, Math.max(k, 0.12 + 0.12 * Math.sin(t * 1.4 - i * 0.45))));
    }
    led.instanceColor.needsUpdate = true;
    gull.step(dt, t);
    look(stage.pointer.sx, stage.pointer.sy);
  });

  // Poses.
  const S = 1.62; android.scale.setScalar(S); android.position.set(0, 1.36, 0.02); android.rotation.x = -0.12; iphone.scale.setScalar(S); iphone.position.set(-0.12, 1.5, -0.17); iphone.rotation.x = -0.12; browser.position.set(0, 1.33, -0.05); browser.rotation.x = -0.1;
  for (const d of devs) d.shell.rotation.y = d.yaw; [A, I, B].forEach((d) => { d.rock.children[0].rotation.y = d.yaw * 0.6; });
  lamp.rotation.y = -2.75;
  await stage.rest();
  fit();

  // Built again: everything is as it was left, and a message that was on its way has arrived.
  const last = (() => { try { return JSON.parse(stage.get('last') || 'null'); } catch { return null; } })();
  if (last) {
    job = { mode: last.mode, title: last.title, body: last.body }; shown = last.done; since = 99; for (const d of devs) { await stage.rest(); dress(d, job.mode, job); if (d.takes.includes(job.mode)) d.pop.x = d.pop.to = 1; if (d.prog >= 0) { d.prog = 1; d.setProg(1); } }
    gull.settle(last.seat); if (!shown) finish();
  } else if (reduced) gull.settle();
}
