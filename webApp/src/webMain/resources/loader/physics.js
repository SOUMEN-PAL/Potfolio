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

    const events = [], when = (t, f) => events.push([Math.round(t / TICK), f]);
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

    // Twice: the second lap starts the way the first one ended.
    for (const keep of [false, true]) for (let n = 0; n <= LAP / TICK; n++) {
        const t = n * TICK;
        for (const [due, happen] of events) if (due === n) happen();
        const wedged = t > DUCK.squeezed && t < DUCK.out ? 1 : 0, crushed = t > at.slam;
        const under = landings.find((l) => t >= l.at && t < l.at + l.stay);
        const where = under && (under.slide ? curve(under.slide, t - under.at) : under.along);

        // Springs from each layer to the next, down to the floor: up and down, tipping, and sideways. The duck holds two layers apart.
        const pull = [];
        for (let k = 0; k <= top; k++) {
            const l = layers[k], below = layers[k - 1] ?? REST, above = k < top ? layers[k + 1] : null;
            const spring = (q, stiff, duck = 0) => [[below, k === 4, 1], [above, k === 3, -1]].reduce(
                (f, [o, held, way]) => o ? f + stiff * (o[q] + held * way * duck - l[q]) - 9 * (l['v' + q] - o['v' + q]) : f, 0
            );
            const level = t > 9.4 && t < 10.9 ? 11 * l.vtip : 0;  // when the light comes on
            pull.push({
                y: k || l.y < 0 ? spring('y', k ? 700 : 900, wedged * .22) - (crushed && k ? 420 : 0) : -GRAVITY,
                tip: spring('tip', 380, wedged * -.12) - level,
                side: spring('side', 350)
            });
        }
        for (let k = 0; k <= top; k++) {
            const l = layers[k];
            for (const q in pull[k]) { l['v' + q] += pull[k][q] * TICK; l[q] += l['v' + q] * TICK; }
            if (k && k === under?.on) { l.vy -= 70 * TICK; l.vtip -= where * 8 * TICK; }  // Pip's own weight
            const short = k ? layers[k - 1].y - (GAP - THICK - .02) - l.y : 0;
            if (short > 0) { l.y += short; l.vy = Math.max(l.vy, layers[k - 1].vy); }
        }
        // Loose parts sit in a layer that moves under them.
        for (const b of loose) {
            if (b.on > top && t > .95) b.h = b.vh = b.r = b.vr = b.x = b.vx = 0;
            b.vh -= (GRAVITY + clamp(pull[b.on]?.y ?? 0, -20, 60)) * TICK; b.h += b.vh * TICK; b.x += b.vx * TICK;
            if (b.h < 0) { b.h = 0; b.vh = b.vh < -1.2 ? b.vh * -.36 : 0; b.vr *= .5; }
            const air = b.h > .01; b.vr -= (b.r * (air ? 60 : 900) + b.vr * (air ? 2 : 30)) * TICK; b.r += b.vr * TICK;
        }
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
