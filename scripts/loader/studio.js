// The photo studio: bake.mjs opens it in a headless Chrome. It builds the pieces in shots.js from the site's own kit (stage/kit.js) and
// photographs each of them on nothing.
//
// Every picture is the average of many quick exposures. Each one moves the lens by a fraction of a pixel, for crisp edges without a
// fringe, and the key light by a fraction of its softbox, for real soft shadows. A second round lights the piece from all sides, to
// find its creases, which get darker.
import * as kit from '../../webApp/src/webMain/resources/stage/kit.js';
import { tools } from './forge.js';
import * as layers from './layers.js';
import * as toys from './toys.js';
import { shots, VIEWS } from './shots.js';

const { THREE } = kit, { Vector3 } = THREE, RAD = Math.PI / 180;

const CAMERA = { fov: 16, view: 12 };       // degrees, and how many units high a picture of everything would be
const UNIT = 240;                           // pixels to a unit
const KEY = [-4, 8, 6], SOFTBOX = 5;        // where the light comes from, and how many degrees wide it is from there
const EXPOSURES = 72, AROUND = 160;         // with the key light, and with light from all sides
const CREASES = 0.6;                        // how much darker those get
const SHADOW = 0.36;                        // the scale of the shadows' pictures: they are soft anyway

const renderer = new THREE.WebGLRenderer({ antialias: false, alpha: true, powerPreference: 'high-performance' });
// As the site's engine has it, but for the type of the shadows: here softness comes from moving the light.
renderer.outputColorSpace = THREE.SRGBColorSpace;
renderer.toneMapping = THREE.NeutralToneMapping;
renderer.setClearColor(0, 0);
renderer.shadowMap.enabled = true;
renderer.shadowMap.type = THREE.PCFShadowMap;
kit.initKit(renderer);
const K = { ...kit, ...tools(kit) }, parts = { ...layers, ...toys };

/* ---------- the lens ---------- */
const camera = new THREE.PerspectiveCamera(CAMERA.fov, 1, 0.1, 400);
/** Tilts the camera down at the origin. Returns how many pixels high a picture of all that it sees would be. */
function lens(tilt, unit) {
    const far = CAMERA.view / 2 / Math.tan(CAMERA.fov * RAD / 2);
    camera.near = Math.max(0.1, far - 60);
    camera.far = far + 80;
    camera.position.set(0, Math.sin(tilt * RAD) * far, Math.cos(tilt * RAD) * far);
    camera.lookAt(0, 0, 0);
    camera.clearViewOffset();
    camera.updateMatrixWorld();
    return Math.round(CAMERA.view * unit);
}
const projected = new Vector3();
/** Where a point falls in that picture. */
function pixel(point, size) {
    projected.copy(point).project(camera);
    return { x: (projected.x + 1) / 2 * size, y: (1 - projected.y) / 2 * size };
}
/** Looks at one box of that picture only, moved by the i-th fraction of a pixel. */
const nudge = (i, size, box) => camera.setViewOffset(size, size, box.x + halton(i, 2) - 0.5, box.y + halton(i, 3) - 0.5, box.w, box.h);
/** Numbers from 0 to 1 that fill the space evenly however many are taken. */
function halton(i, base) {
    let f = 1, r = 0;
    for (i++; i; i = Math.floor(i / base)) { f /= base; r += f * (i % base); }
    return r;
}

/* ---------- light: the site's key, fill and reflections, with a softbox that has a size ---------- */
const scene = new THREE.Scene();
const key = new THREE.DirectionalLight('#FFF6EA', 2.9), fill = new THREE.HemisphereLight('#FFF6EC', '#FFD2C2', 0.75);
const around = new THREE.DirectionalLight('#FFFFFF', 4 * Math.PI);
for (const light of [key, around]) { light.castShadow = true; scene.add(light, light.target); }
scene.add(fill);
scene.environmentIntensity = 0.6;

/** Points a light at a ball, from a direction, with a shadow map that just covers it. */
function aim(light, from, { centre, radius }, mapSize, soft, reach) {
    light.position.copy(centre).addScaledVector(from, radius * 6);
    light.target.position.copy(centre);
    const { shadow } = light, view = shadow.camera;
    if (shadow.mapSize.x !== mapSize) { shadow.mapSize.set(mapSize, mapSize); shadow.map?.dispose(); shadow.map = null; }
    view.left = view.bottom = -radius * 1.03;
    view.right = view.top = radius * 1.03;
    view.near = radius * 0.05;
    view.far = radius * reach;
    view.updateProjectionMatrix();
    shadow.radius = soft;
    shadow.bias = -0.002 / reach;
    shadow.normalBias = (2 * radius / mapSize) * 2.2;
}
const GOLDEN = 2.399963;
/** Direction i of n: over the softbox, all round, or from the sky. */
function fromKey(spread, i, n) {
    const d = new Vector3(...KEY).normalize(), a = new Vector3(0, 1, 0).cross(d).normalize(), b = d.clone().cross(a);
    const r = Math.sqrt((i + 0.5) / n) * Math.tan(spread * RAD);
    return d.addScaledVector(a, Math.cos(i * GOLDEN) * r).addScaledVector(b, Math.sin(i * GOLDEN) * r).normalize();
}
function fromAround(i, n) {
    const y = 1 - (2 * i + 1) / n, r = Math.sqrt(1 - y * y);
    return new Vector3(Math.cos(i * GOLDEN) * r, y, Math.sin(i * GOLDEN) * r);
}
function fromSky(i, n) {
    const s = (i + 0.5) / n, r = Math.sqrt(s);
    return new Vector3(Math.cos(i * GOLDEN) * r, Math.sqrt(1 - s), Math.sin(i * GOLDEN) * r);
}

/* ---------- the darkroom: exposures are added up on the graphics card ---------- */
const screen = new THREE.Mesh(new THREE.PlaneGeometry(2, 2)), screenScene = new THREE.Scene();
const flat = new THREE.OrthographicCamera(-1, 1, 1, -1, 0, 1);
screen.frustumCulled = false;
screenScene.add(screen);
const filter = (fragmentShader, uniforms, more) => new THREE.ShaderMaterial({
    vertexShader: 'varying vec2 at; void main() { at = uv; gl_Position = vec4(position.xy, 0., 1.); }',
    fragmentShader: `varying vec2 at; ${fragmentShader}`,
    uniforms: Object.fromEntries(Object.entries(uniforms).map(([name, value]) => [name, { value }])),
    depthTest: false, depthWrite: false, toneMapped: false, transparent: true, blending: THREE.NoBlending, ...more,
});
const ONE = THREE.OneFactor;
const addUp = filter(
    'uniform sampler2D shot; uniform float share, most; void main() { gl_FragColor = clamp(texture2D(shot, at), 0., most) * share; }',
    { shot: null, share: 1, most: 1 },
    { blending: THREE.CustomBlending, blendSrc: ONE, blendDst: ONE, blendSrcAlpha: ONE, blendDstAlpha: ONE },
);
// The colour is divided by its coverage, so that the edges carry the piece's own colour and no ground.
const develop = filter(`uniform sampler2D sum, creases; uniform float dark; void main() {
    vec4 c = texture2D(sum, at), d = texture2D(creases, at);
    float light = pow(mix(1., d.a > .001 ? clamp(d.r / d.a, 0., 1.08) : 1., dark), .4545);
    gl_FragColor = c.a > .002 ? vec4(clamp(c.rgb / c.a * light, 0., 1.), min(1., c.a * 1.006)) : vec4(0.);
}`, { sum: null, creases: null, dark: CREASES });
const developShadow = filter(`uniform sampler2D thrown, below; uniform float castDark, touchDark; void main() {
    float light = (1. - texture2D(thrown, at).a * castDark) * (1. - smoothstep(.02, 1., texture2D(below, at).a) * touchDark);
    gl_FragColor = vec4(0., 0., 0., max(0., .988 - light) * 1.012);
}`, { thrown: null, below: null, castDark: 0, touchDark: 0 });

const set = ({ uniforms }, values) => { for (const name in values) uniforms[name].value = values[name]; };

const targets = new Map();
/** A texture to draw into, kept under its name for the next picture. */
function target(name, { w, h }, options) {
    if (!targets.has(name)) {
        targets.set(name, new THREE.WebGLRenderTarget(w, h, {
            type: THREE.HalfFloatType, minFilter: THREE.NearestFilter, magFilter: THREE.NearestFilter, depthBuffer: false, ...options,
        }));
    }
    const it = targets.get(name);
    if (it.width !== w || it.height !== h) it.setSize(w, h);
    return it;
}
const clear = (to) => { renderer.setRenderTarget(to); renderer.clear(); };
function run(material, to, fresh) {
    screen.material = material;
    renderer.autoClear = fresh;
    renderer.setRenderTarget(to);
    renderer.render(screenScene, flat);
    renderer.autoClear = true;
}
/** Takes one exposure on `film` and adds it to a sum. Like on a screen, nothing in it is brighter than `most`. */
function expose(film, sum, share, most = 1) {
    clear(film);
    renderer.render(scene, camera);
    set(addUp, { shot: film.texture, share, most });
    run(addUp, sum, false);
}
/** The pixels of a finished picture, from the top down. */
function read(from, { w, h }) {
    const upsideDown = new Uint8Array(w * h * 4), out = new Uint8Array(w * h * 4), row = w * 4;
    renderer.readRenderTargetPixels(from, 0, 0, w, h, upsideDown);
    for (let y = 0; y < h; y++) out.set(upsideDown.subarray((h - 1 - y) * row, (h - y) * row), y * row);
    return out;
}

/* ---------- the piece ---------- */
function build({ part, pose = {}, at = [0, 0, 0], rot }) {
    const piece = parts[part](K, pose), root = new THREE.Group();
    piece.userData.pose?.(pose);
    root.add(piece);
    root.position.set(...at);
    root.quaternion.setFromEuler(new THREE.Euler(...rot.map((degrees) => degrees * RAD), 'ZXY'));
    // Extruded edges get weighted normals, so that their bevels read as moulded and not as cut.
    root.traverse((m) => { if (m.isMesh && m.geometry.type === 'ExtrudeGeometry') m.geometry = K.softEdges(m.geometry); });
    root.updateMatrixWorld(true);
    return root;
}
/** Where a pivot of the piece is in the world: [x, y, z], or [x, y, z, a child that it moves with]. */
function pivot(piece, [x, y, z, child = piece.userData.body]) {
    child.updateWorldMatrix(true, false);
    return child.localToWorld(new Vector3(x, y, z));
}

const unseen = new Map();
/** The material of something that is not in the picture but still throws its shadow on what is. */
function casting(material) {
    const { side } = material;
    if (!unseen.has(material)) unseen.set(material, new THREE.MeshBasicMaterial({ side, colorWrite: false, depthWrite: false }));
    return unseen.get(material);
}
/** show: only these named bits; hide: all but these; shade: these only throw their shadow. */
function dress(root, { show, hide, shade }) {
    const [only, off, shadeOnly] = [show, hide, shade].map((names) => names && new Set([names].flat())), known = new Set();
    root.traverse((o) => known.add(o.name));
    for (const name of [show, hide, shade].flat()) if (name && !known.has(name)) throw new Error(`nothing in it is called "${name}"`);
    const under = (o, names) => { for (; o; o = o.parent) if (names?.has(o.name)) return true; return false; };
    root.traverse((m) => {
        if (!m.isMesh) return;
        if (under(m, shadeOnly)) { m.material = casting(m.material); m.userData.unseen = true; }
        else if (under(m, off) || (only && !under(m, only))) m.visible = false;
    });
}
/** Gives everything in sight another material for a while. Returns what puts it back. */
function redress(root, change) {
    const before = [];
    root.traverseVisible((m) => { if (m.isMesh && !m.userData.unseen) { before.push([m, m.material, m.visible]); change(m); } });
    return () => { for (const [m, material, visible] of before) Object.assign(m, { material, visible }); };
}

/** The ball round everything that casts a shadow, and the box of pixels round everything that shows. */
function measure(root, size) {
    const box = { x0: Infinity, y0: Infinity, x1: -Infinity, y1: -Infinity }, world = new THREE.Box3(), p = new Vector3();
    root.traverseVisible((m) => {
        if (!m.isMesh) return;
        const { position } = m.geometry.attributes;
        for (let i = 0; i < position.count; i++) {
            world.expandByPoint(p.fromBufferAttribute(position, i).applyMatrix4(m.matrixWorld));
            if (!m.userData.unseen) widen(box, pixel(p, size));
        }
    });
    return { box, world, ball: { centre: world.getCenter(new Vector3()), radius: world.getSize(new Vector3()).length() / 2 } };
}
function widen(box, { x, y }) {
    box.x0 = Math.min(box.x0, x); box.x1 = Math.max(box.x1, x);
    box.y0 = Math.min(box.y0, y); box.y1 = Math.max(box.y1, y);
}

/* ---------- one photograph ---------- */
const white = [THREE.FrontSide, THREE.BackSide, THREE.DoubleSide].map((side) => new THREE.MeshLambertMaterial({ color: '#fff', side }));
const bright = new THREE.MeshBasicMaterial({ color: '#fff' });

function photograph(root, size) {
    const { box: { x0, y0, x1, y1 }, ball } = measure(root, size), box = { x: Math.floor(x0) - 1, y: Math.floor(y0) - 1 };
    box.w = Math.ceil(x1) + 1 - box.x;
    box.h = Math.ceil(y1) + 1 - box.y;
    const film = target('film', box, { samples: 4, depthBuffer: true, colorSpace: THREE.SRGBColorSpace });
    film.isXRRenderTarget = true;       // three.js only tone-maps into a target that it takes for a screen
    const plain = target('plain', box, { samples: 4, depthBuffer: true }), sum = target('sum', box), creases = target('sum2', box);
    clear(sum); clear(creases);
    scene.add(root);

    key.visible = fill.visible = true;
    around.visible = false;
    scene.environment = kit.kit.env;
    for (let i = 0; i < EXPOSURES; i++) {
        nudge(i, size, box);
        aim(key, fromKey(SOFTBOX, i, EXPOSURES), ball, 2048, 1.6, 8);
        expose(film, sum, 1 / EXPOSURES);
    }

    const back = redress(root, (m) => {
        if (m.material.transparent) m.visible = false;
        else m.material = m.material.isMeshBasicMaterial ? bright : white[m.material.side];
    });
    key.visible = fill.visible = false;
    around.visible = true;
    scene.environment = null;
    for (let i = 0; i < AROUND; i++) {
        nudge(i, size, box);
        aim(around, fromAround(i, AROUND), ball, 1024, 2.2, 8);
        expose(plain, creases, 1 / AROUND, 16);
    }
    back();
    scene.remove(root);

    const done = target('done', box, { type: THREE.UnsignedByteType });
    set(develop, { sum: sum.texture, creases: creases.texture });
    run(develop, done, true);
    return { box, pixels: read(done, box) };
}

/* ---------- one shadow on the floor ---------- */
const floor = new THREE.Mesh(new THREE.PlaneGeometry(1, 1), new THREE.ShadowMaterial({ color: '#000', opacity: 1, transparent: true }));
floor.rotation.x = -Math.PI / 2;
floor.receiveShadow = true;
floor.visible = false;
scene.add(floor);

/** cast: how dark the key light's shadow is, touch: how dark it is where the piece touches the floor, soft: how much wider the softbox is. */
function shadow(root, size, unit, { cast = 0, touch = 0, soft = 1.25 }) {
    const { world: { min, max }, ball } = measure(root, size), n = Math.round(EXPOSURES * 2.6);
    // Room for the shadows of all the corners of its box, from wherever the light comes.
    const area = { x0: Infinity, y0: Infinity, x1: -Infinity, y1: -Infinity };
    for (let i = 0; i < 8; i++) {
        const corner = new Vector3(i & 1 ? max.x : min.x, i & 2 ? max.y : min.y, i & 4 ? max.z : min.z);
        widen(area, pixel(corner.clone().setY(0), size));
        for (let j = 0; j < 6; j++) {
            const from = fromKey(SOFTBOX * 1.1, j * 7, 42);
            widen(area, pixel(corner.clone().addScaledVector(from, -corner.y / from.y), size));
        }
    }
    const room = ball.radius * unit * 0.35, box = { x: Math.floor(area.x0 - room), y: Math.floor(area.y0 - room * 0.6) };
    box.w = Math.ceil(area.x1 + room) - box.x;
    box.h = Math.ceil(area.y1 + room * 0.6) - box.y;

    const plain = target('plain', box, { samples: 4, depthBuffer: true }), sums = [target('sum', box), target('sum2', box)];
    scene.add(root);
    const back = redress(root, (m) => { m.material = casting(m.material); });
    floor.visible = true;
    floor.scale.setScalar(ball.radius * 40);
    floor.position.set(ball.centre.x, -ball.radius * 0.013, ball.centre.z);
    key.visible = fill.visible = around.visible = false;
    scene.environment = null;
    const lights = [[key, cast, (i) => fromKey(SOFTBOX * soft, i, n)], [around, touch, (i) => fromSky(i, n)]];
    lights.forEach(([light, dark, from], which) => {
        clear(sums[which]);
        if (!dark) return;
        light.visible = true;
        for (let i = 0; i < n; i++) {
            nudge(i, size, box);
            aim(light, from(i), ball, 1024, 5, 40);
            expose(plain, sums[which], 1 / n);
        }
        light.visible = false;
    });
    back();
    floor.visible = false;
    scene.remove(root);

    const done = target('done', box, { type: THREE.UnsignedByteType });
    set(developShadow, { thrown: sums[0].texture, below: sums[1].texture, castDark: cast, touchDark: touch });
    run(developShadow, done, true);
    return trim(read(done, box), box);
}
/** Cuts empty borders off. */
function trim(pixels, box) {
    let x0 = box.w, y0 = box.h, x1 = -1, y1 = -1;
    for (let y = 0; y < box.h; y++) for (let x = 0; x < box.w; x++) {
        if (pixels[(y * box.w + x) * 4 + 3] < 2) continue;
        x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y);
    }
    const w = x1 - x0 + 1, h = y1 - y0 + 1, out = new Uint8Array(w * h * 4);
    for (let y = 0; y < h; y++) out.set(pixels.subarray(((y + y0) * box.w + x0) * 4, ((y + y0) * box.w + x0 + w) * 4), y * w * 4);
    return { box: { x: box.x + x0, y: box.y + y0, w, h }, pixels: out };
}

/* ---------- a shot, from its line in the list to its file ---------- */
async function send(name, { w, h }, pixels) {
    const answer = await fetch(`/picture?${new URLSearchParams({ name, w, h })}`, { method: 'POST', body: pixels });
    if (!answer.ok) throw new Error(`${name}: ${await answer.text()}`);
}

/** Returns [name, { unit, the picture's box and pivots, from where the piece's origin falls, in pixels, up: how high that was held }]. */
async function shoot(shot) {
    const unit = shot.shadow ? UNIT * SHADOW : UNIT, size = lens(shot.tilt, unit), root = build(shot), piece = root.children[0];
    dress(root, shot);
    const { box, pixels } = shot.shadow ? shadow(root, size, unit, shot.shadow) : photograph(root, size);
    camera.clearViewOffset();
    renderer.setRenderTarget(null);
    await send(shot.name, box, pixels);

    const origin = pixel(root.position, size), pivots = {};
    for (const [name, point] of Object.entries(piece.userData.pivots)) {
        const { x, y } = pixel(pivot(piece, point), size);
        pivots[name] = [x - origin.x, y - origin.y];
    }
    root.traverse((m) => m.geometry?.dispose());
    return [shot.name, { unit, x: box.x - origin.x, y: box.y - origin.y, w: box.w, h: box.h, up: root.position.y, pivots }];
}

/** Takes all the pictures whose names match, and tells what pack.py has to know about them. */
window.bake = async (only) => {
    const images = [];
    for (const shot of shots) if (!only || new RegExp(only).test(shot.name)) images.push(await shoot(shot));
    return { views: VIEWS, images: Object.fromEntries(images) };
};
