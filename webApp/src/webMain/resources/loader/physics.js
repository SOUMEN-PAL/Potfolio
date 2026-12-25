/*
 * The weight of it all: springs between the layers, loose parts that jump in them, and Pip who lands on top. Worked out 240 times a
 * second, for one lap that ends the way it began.
 */
import { ARRIVALS, BLAST, DUCK, GAP, GRAVITY, LAP, LAYERS, THICK, TURNED, at } from './story.js';
import { STEP, clamp, curve, mix } from './keyframes.js';

const TICK = 1 / 240, TICKS_A_SAMPLE = STEP / TICK;
/** y: up from its seat, tip: the slope along the phone, side: how far it has slid, and the speed of each. */
const REST = { y: 0, vy: 0, tip: 0, vtip: 0, side: 0, vside: 0 };
/** The same number between -1 and 1 for the same i, every lap and every visit. */
const chance = (i) => Math.sin(i * 127.1 + 11.7) * 43758.5453 % 1;

/** view: how the pictures were taken. middle: where a loose part's picture has its middle. */
export function simulate(view, landings, middle) {
    const yaw = view.yaw / 57.3, tilt = view.tilt / 57.3;
    const cos = Math.cos(yaw), sin = Math.sin(yaw), flat = Math.sin(tilt), rise = Math.cos(tilt);
    const layers = LAYERS.map(() => ({ ...REST, path: [], pose: [] }));
    const loose = LAYERS.flatMap((name, on) => (view.loose[name] ?? []).map(([picture, dx, dy], i) => {
        const [x, y] = middle(picture);
        return { on, i, along: (x + dx / 100) * cos - (y + dy / 100) * sin / flat, h: 0, vh: 0, r: 0, vr: 0, x: 0, vx: 0, pose: [] };
    }));
    let top = 5;    // the layer that is uppermost now

    const events = Array.from({ length: Math.ceil(LAP / TICK) + 1 }, () => null), when = (t, f) => (events[Math.round(t / TICK)] ??= []).push(f);
    for (const l of landings) {
        when(l.at, () => { layers[l.on].vy -= l.hit; layers[l.on].vtip -= l.along * l.hit * .04; });
        if (l.id !== 'slam') when(l.at + l.stay, () => { layers[l.on].vy -= 2.2; });
        // The loose parts jump, the nearest first; those further down only rattle.
        if (l.on < 5) for (const b of loose) if (b.on <= l.on) {
            const far = Math.abs(b.along - l.along), force = l.hit * (b.on === l.on ? 1.15 : .3 * .6 ** (l.on - b.on));
            when(l.at + .02 + far * .035, () => {
                b.vh = Math.max(b.vh, force * (1.05 - far * .1 + chance(b.i + b.on * 9 + l.at) * .2));
                b.vr += chance(b.i * 3 + l.at * 7 + b.on) * force * 38;
            });
        }
    }
    ARRIVALS.forEach((a, k) => a && when(a.at, () => {
        Object.assign(layers[k], REST, { y: .12, vy: -3, vside: a.push, vtip: chance(k) * .6 });
        if (k > 1) layers[k - 1].vside += a.push * .4;
        top = k;
    }));
    when(0, () => {
        top = 0; layers[0].vy = 6; layers[0].vtip = -1.2;
        for (const l of layers) l.from = l.y;
        loose.forEach((b, n) => { b.vh = 7 + chance(n) * 5; b.vx = chance(n + 40) * 6; b.vr = chance(n + 80) * 700; });
    });

    /*
     * One tick, in small functions that make nothing new: they run up to 160 000 times before there is a first picture, and the browser
     * only makes fast code of a function that it sees often. The pulls begin at .1 and not at 0, or Chrome would take them for whole
     * numbers, and have to change its mind.
     */
    const pull = LAYERS.map(() => ({ y: .1, tip: .1, side: .1 }));
    /** What a layer's neighbour does to it, in one of its three ways to move. */
    const spring = (f, there, here, apart, stiff, fast, its) => f + stiff * (there + apart - here) - 9 * (fast - its);
    /** Springs from each layer to the next, down to the floor: up and down, tipping, and sideways. The duck holds two layers apart. */
    function strain(k, l, below, above, wedged, crushed, level) {
        const to = pull[k], duck = k === 4 ? wedged : 0, over = k === 3 ? -wedged : 0, stiff = k ? 700 : 900;
        let y = spring(0, below.y, l.y, duck * .22, stiff, l.vy, below.vy), tip = spring(0, below.tip, l.tip, duck * -.12, 380, l.vtip, below.vtip);
        let side = spring(0, below.side, l.side, 0, 350, l.vside, below.vside);
        if (above) {
            y = spring(y, above.y, l.y, over * .22, stiff, l.vy, above.vy); tip = spring(tip, above.tip, l.tip, over * -.12, 380, l.vtip, above.vtip);
            side = spring(side, above.side, l.side, 0, 350, l.vside, above.vside);
        }
        to.y = k || l.y < 0 ? y - (crushed && k ? 420 : 0) : -GRAVITY; to.tip = tip - level; to.side = side;
    }
    function give(l, by) {
        l.vy += by.y * TICK; l.y += l.vy * TICK; l.vtip += by.tip * TICK; l.tip += l.vtip * TICK; l.vside += by.side * TICK; l.side += l.vside * TICK;
    }
    /** Loose parts sit in a layer that moves under them. */
    function rattle(b, push) {
        b.vh -= (GRAVITY + push) * TICK; b.h += b.vh * TICK; b.x += b.vx * TICK;
        if (b.h < 0) { b.h = 0; b.vh = b.vh < -1.2 ? b.vh * -.36 : 0; b.vr *= .5; }
        const air = b.h > .01; b.vr -= (b.r * (air ? 60 : 900) + b.vr * (air ? 2 : 30)) * TICK; b.r += b.vr * TICK;
    }
    function tick(n) {
        const t = n * TICK, wedged = t > DUCK.squeezed && t < DUCK.out ? 1 : 0, crushed = t > at.slam;
        const under = landings.find((l) => t >= l.at && t < l.at + l.stay);
        const where = under && (under.slide ? curve(under.slide, t - under.at) : under.along);
        for (let k = 0; k <= top; k++) {
            const level = t > 9.4 && t < 10.9 ? 11 * layers[k].vtip : 0;  // when the light comes on
            strain(k, layers[k], k ? layers[k - 1] : REST, k < top ? layers[k + 1] : null, wedged, crushed, level);
        }
        for (let k = 0; k <= top; k++) {
            const l = layers[k]; give(l, pull[k]);
            if (k && k === under?.on) { l.vy -= 70 * TICK; l.vtip -= where * 8 * TICK; }  // Pip's own weight
            const short = k ? layers[k - 1].y - (GAP - THICK - .02) - l.y : 0;
            if (short > 0) { l.y += short; l.vy = Math.max(l.vy, layers[k - 1].vy); }
        }
        for (const b of loose) {
            if (b.on > top && t > .95) b.h = b.vh = b.r = b.vr = b.x = b.vx = 0;
            rattle(b, b.on > top ? 0 : clamp(pull[b.on].y, -20, 60));
        }
    }

    // Twice: the second lap starts the way the first one ended.
    for (const keep of [false, true]) for (let n = 0; n <= LAP / TICK; n++) {
        const t = n * TICK;
        if (events[n]) for (const happen of events[n]) happen();
        tick(n);
        if (!keep || n % TICKS_A_SAMPLE) continue;

        // A pose is [x, y on the screen, slope, degrees turned, how near], or null when it is off the screen.
        layers.forEach((l, k) => {
            const a = ARRIVALS[k], lift = (y) => -(k * GAP + y) * rise; let pose = null;
            if (k <= top) pose = [l.side * cos, lift(l.y) - l.side * sin * flat, l.tip, 0, 1];
            else if (t < .9) {
                const [vx, vy, turning, near] = BLAST[k];
                pose = [vx * t, lift(l.from) + vy * t + GRAVITY * rise * t * t / 2, 0, turning * t, mix(1, near, t)];
            } else if (t > a.at - a.took) {
                const u = (t - a.at + a.took) / a.took, far = (1 - u) ** 1.7;
                pose = [a.from[0] * far, lift(.12 + .5 * far) + a.from[1] * far, 0, a.turn * (1 - u) ** 1.5, mix(1, a.near, far)];
            }
            l.path.push([l.y, l.tip, l.side]); l.pose.push(pose);
        });
        for (const b of loose) b.pose.push([b.x, -b.h * rise, b.r, b.on === 3 && b.i === 5 ? clamp(Math.abs(t - TURNED) / .1, .01) : 1]);
    }

    const end = layers[0].path.length - 1;
    return {
        layers, loose, cos, sin, flat, rise,
        /** Where on the screen a point of a layer is at a time: along the phone, `up` above its middle, across towards us. */
        spot(t, k, along, up, across = 0) {
            const j = clamp(t / STEP, 0, end), i = Math.floor(j), a = layers[k].path[i], b = layers[k].path[i + 1] ?? a;
            const [y, tip, side] = a.map((v, n) => mix(v, b[n], j - i));
            return [(along + side) * cos + across * sin, (across * cos - (along + side) * sin) * flat - (k * GAP + y + tip * along + up) * rise];
        },
        /** How much air there is under a layer at a time. */
        air(k, t, along) {
            const i = Math.min(end, Math.round(t / STEP)), [y, tip] = layers[k].path[i], [y0, tip0] = layers[k - 1].path[i];
            return GAP - THICK + y - y0 + (tip - tip0) * along;
        }
    };
}
