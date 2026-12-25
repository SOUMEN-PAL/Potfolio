/* How the toys round the phone move. Each has its own act when Pip lands; between them they keep still. */
import { DUCK, GEAR, TOYS, at } from './story.js';
import { middleOf } from './scene.js';
import { STEP, clamp, ease, film, key, lap, mix, move, ring, trace, traceInRoom } from './keyframes.js';

const FALL = .28;           // seconds from out of sight to the floor
const SPINS = 6;            // views of the sign on its way round
const RIM = 1.12, FAT = .23;  // of the gear: its radius, and half its thickness

/** How high a hop is at t. */
const hop = (t, [from, long, high]) => { const u = (t - from) / long; return u > 0 && u < 1 ? 4 * high * u * (1 - u) : 0; };
const sum = (list = [], f) => list.reduce((total, item) => total + f(item), 0);
const crushed = (t) => .13 * clamp((t - at.slam - .02) / .03);

/** stage: where everything stands (lap.js), pile: the layers (physics.js), pieces: the pictures (scene.js). */
export function moveToys({ place, spread, deep, top, view }, { rise, flat, spot, air }, pieces) {
    const spotOf = (id) => {
        const [x, y, size] = place[id]; return [x * spread, y * (y < 0 ? deep : 1), size * (1 + (spread - 1) / 2)];
    };
    /**
     * A pose is [x, y on the floor, a, b, c, d of a matrix, how high up, how high its shadow thinks it is].
     * flatter: 0 is as it is, 1 is a pancake. On the floor it rocks on its foot, in the air it turns about its middle.
     */
    const posed = (x, y, h, size, degrees = 0, flatter = 0, high = h) => {
        const a = degrees / 57.3, wide = size * (1 + flatter * .7), tall = size * (1 - flatter);
        const cos = Math.cos(a), sin = Math.sin(a), middle = clamp(high) * tall * .85;
        return [x - sin * middle, y, cos * wide, sin * wide, -sin * tall, cos * tall, h + (1 - cos) * middle / rise, high];
    };
    const play = (id, poses) => traceInRoom(
        id, poses, ([x, y, a, b, c, d, h]) => `${move(x, y - h * rise)} matrix(${a}, ${b}, ${c}, ${d}, 0, 0)`, [1, 1, 2, 2, 2, 2, 1, 0]
    );
    /** Two shadows: a dark one that goes as soon as the toy leaves the floor, and a soft one that slides away from the light. */
    const shades = (id, poses, size) => {
        const low = poses.map((p) => p && [p[0], p[1], Math.max(0, p[7]), clamp(1 - p[7] * 1.6), clamp(1 - p[7] / 3.5) ** 2]);
        const weights = [1, 1, .3, .3, .3];
        traceInRoom(id + 0, low, ([x, y, h]) => `${move(x, y)} scale(${size * (1 - .4 * clamp(h * 2))})`, weights, (p) => p[3]);
        traceInRoom(id + 1, low, ([x, y, h]) => `${move(x + h * .5, y - h * .42)} scale(${size * (1 + h * .1)})`, weights, (p) => p[4]);
    };
    /** A toy's whole lap: it flies off in the burst, falls back, and then does what `act` says, or only what its table says. */
    const cast = (id, act = (t, p) => p, [endX, endY] = spotOf(id)) => {
        const [x, y, size] = spotOf(id), { at: lands, hops, dips, bumps = [], rocks = [], gone: [vx, vy, turning] } = TOYS[id];
        const high = (y + top) / rise;
        const poses = lap((t) => {
            if (t < .5) return posed(endX + vx * t, endY, -vy * t / rise - 13 * t * t, size * (1 + t), turning * t);
            const left = lands - t; if (left > FALL) return null;
            if (left > 0) return act(t, posed(x, y, left * (high / FALL + 13 * (FALL - left)), size, 0, -.14), left);
            const flatter = sum(dips, (q) => hop(t, q)) + sum([[lands, .24], ...bumps], ([s, f]) => Math.abs(ring(t - s, f * 1.8, 14, 9)));
            const degrees = sum([[lands, 4, 25, 8], ...rocks], ([s, ...q]) => ring(t - s, ...q));
            return act(t, posed(x, y, sum(hops, (q) => hop(t, q)), size, degrees, flatter + crushed(t)), left);
        });
        play(id, poses);
        return poses;
    };

    /* The padlock, startled by the coil: the shackle springs open, thinks about it, and snaps shut. */
    const free = TOYS.lock.hops[0][0], shut = free + .45;
    shades('lock', cast('lock'), spotOf('lock')[2]);
    trace('shackle', lap((t) => {
        const d = t - free;
        return [d < 0 || t > shut + .05 ? 0 : d < .45 ? 1 - Math.exp(-20 * d) * Math.cos(36 * d) : (shut + .05 - t) / .05];
    }), ([u]) => `${move(0, -.42 * u)} skewY(${-14 * u}deg) scaleX(${1 - .03 * u})`, [.5]);

    /* The sign, called by the chip that has the same sign on it: once round in the air, from view to view. */
    const [[leaves, long]] = TOYS.rune.hops, round = (t) => ease((t - leaves) / long) * SPINS, viewAt = (t) => Math.round(round(t)) % SPINS;
    const width = (n) => { const a = n / SPINS * 6.283 + .35; return Math.abs(Math.cos(a)) * 1.25 + Math.abs(Math.sin(a)) * .62; };
    shades('foot', cast('rune'), spotOf('rune')[2]);
    film('sign', (t) => viewAt(t) ? 0 : 1);
    film('spin', (t) => viewAt(t) ? viewAt(t) - 1 : null, pieces.spin[2]);
    trace('turn', lap((t) => [t > leaves && t < leaves + long ? width(round(t)) / width(viewAt(t)) : 1]), ([w]) => `scaleX(${w})`, [1]);

    /* The gear, shaken by the glass: up on its rim, wheels spinning, off behind the pile into the bell, and down like a coin. */
    const { up, off, hit, down, still } = GEAR, [gx, gy, gs] = spotOf('gear'), [bx, by, bs] = spotOf('bell'), radius = RIM * gs;
    const meet = [bx - 1.1 * bs - radius, by + .25], stop = [bx + place.stop[0], by + place.stop[1]];
    const gear = lap((t) => {
        const rising = clamp((t - up) / (off - up)), rolls = clamp((t - off) / (hit - off)), drops = clamp((t - hit) / (down - hit));
        const first = t < up, settles = first ? clamp((t - TOYS.gear.at) / .75) : clamp((t - down) / (still - down));
        const x = drops ? mix(meet[0], stop[0], drops) : mix(gx - .35 * ease(rising), meet[0], rolls ** 1.6);
        return {
            x, y: drops ? mix(meet[1], stop[1], drops) : mix(gy, meet[1], rolls),
            lift: 90 * (drops ? 1 - drops ** 2.4 : ease(rising * 1.2)), h: (drops ? .4 : .55) * Math.sin(Math.PI * (drops || rising)),
            spin: 57.3 * (Math.min(x, meet[0]) - gx) / radius + 400 * ease((t - up - .06) / .4),
            wobble: (first ? .2 : down <= t ? .26 : 0) * (1 - settles) ** 1.4, way: 360 * (1.6 * settles + 2.6 * settles * settles) / 57.3
        };
    });
    const gearAt = (t) => gear[Math.round(t / STEP)];
    /** Which picture of the strip: three of it rolling, one of it getting up. None while it lies, that is a picture of its own. */
    const viewOf = ({ lift, spin }) => lift < 24 ? null : lift < 69 ? 3 : Math.floor((spin % 45 + 45) % 45 / 15);
    /** How tall it looks when it is lifted so many degrees. */
    const seen = (lift) => { const a = (view.tilt + lift) / 57.3; return 2 * RIM * Math.sin(a) + 2 * FAT * Math.abs(Math.cos(a)); };
    const rolling = cast('gear', (t, p, left) => {
        if (left > 0) { p[6] += FAT * gs; return p; }
        const g = gearAt(t), n = viewOf(g), a = g.lift / 57.3, tall = seen(g.lift) / seen(n == null ? 0 : n > 2 ? 48 : 90);
        return [
            g.x, g.y, gs, -gs * rise * g.wobble * Math.cos(g.way), 0, gs * (tall - rise / flat * g.wobble * Math.sin(g.way) - crushed(t)),
            gs * (RIM * Math.sin(a) + FAT * Math.cos(a) + g.wobble) + g.h, g.h
        ];
    }, stop);
    film('lie', (t) => t < .5 || viewOf(gearAt(t)) == null ? 1 : 0);
    film('wheel', (t) => t < .5 ? null : viewOf(gearAt(t)), pieces.roll[2]);
    // Lying down it has one pair of shadows, on its rim another.
    const only = (onRim) => rolling.map((p, i) => i * STEP > .5 && gear[i].lift > 45 !== onRim ? null : p);
    shades('gear', only(false), gs); shades('rim', only(true), gs);

    /* The bell is run into: the stand rocks on its feet, the bell swings, and its clapper comes late. */
    shades('stand', cast('bell', (t, p, left) => {
        const degrees = ring(t - hit, 9, 12, 5) + (left > 0 ? 0 : ring(-left, 3, 24, 7));
        return posed(
            bx + .25 * ease((t - hit) / .3), by, left > 0 ? p[6] : bs * .98 * Math.abs(Math.sin(degrees / 57.3)), bs, degrees,
            left > 0 ? -.1 : crushed(t)
        );
    }, [bx + .25, by]), bs);
    for (const [id, late, size, soon] of [['swing', 0, 36, 2.3], ['clapper', .08, 54, 2]]) trace(
        id, lap((t) => [ring(t - hit - late, size, 10.5, soon) + ring(t - TOYS.bell.at - late, size / 5, 13, 4)]), ([a]) => `rotate(${a}deg)`, [.02]
    );
    key('ding', 0, 'scale(.6)', 'linear', 0);
    for (const [after, loud] of [[.02, 1], [.3, .85], [.6, .7]]) {
        const strokes = [[0, .6, 0], [0, .75, 1], [.13, .1 + 1.05 * loud, 1], [.2, .1 + 1.12 * loud, 0]];
        for (const [d, size, opacity] of strokes) key('ding', hit + after + d, `scale(${size})`, 'linear', opacity);
    }

    /* The duck: thrown onto the tiles, looks up, is sat on, and leaves like a pip from a lemon. */
    const { thrown, seat, squeezed, out, back } = DUCK, FALLS = .24, [dx, dy, ds] = spotOf('duck'), [along, across] = place.seat;
    /** Where he sits, or his head, which sticks out. */
    const tiles = (t, head = 0) => spot(t, 3, along - head * place.out[0], .26, across + head * place.out[1]);
    const room = (t) => air(4, t, along);
    /** How high he is, so many seconds before he is back. */
    const drop = (d) => -d * ((dy + top) / rise / FALLS + 13 * (FALLS + d));
    shades('duck', cast('duck', (t, p, left) => {
        if (left > 0) return posed(dx - 3.6 * (left / FALL) ** 1.5, dy, 0, ds, -16 * left / FALL);
        if (t < thrown - .06) return posed(dx, dy, 0, ds, ring(-left, 9, 20, 7), Math.abs(ring(-left, .2, 14, 9)));
        if (t < thrown) return posed(dx, dy, 0, ds, 0, .26 * (t - thrown + .06) / .06);
        if (t < seat) {
            const long = seat - thrown, u = (t - thrown) / long, [x, y] = tiles(seat);
            return posed(
                mix(dx, x, u), mix(dy, y, u) - 21 * rise * long * long * u * (1 - u), 0, mix(ds, 1, u), 360 * ease(u), -.1 * (1 - u), u * 9
            );
        }
        // How high his shadow thinks he is: 9 is so high that there is none.
        if (t < squeezed) return posed(...tiles(t), 0, 1, -12 * ease((t - seat - .1) / .12), Math.abs(ring(t - seat, .55, 14, 9)), 9);
        if (t < out) return [...tiles(t), 1.06, 0, 0, clamp(room(t) / .5, .3, 1.5), 0, 9];
        const d = t - back;
        if (d < -FALLS) return null;
        if (d < 0) return posed(dx, dy, drop(d), ds);
        return posed(dx, dy, hop(d, [.16, .26, .3]), ds, ring(d - .1, 15, 21, 5.5), Math.abs(ring(d, .85, 14, 9)) + crushed(t));
    }), ds);
    const face = (t) => t < thrown ? 'plump' : t < seat ? 'yell' : t < squeezed || t >= back ? 'plump' : t < out && 'pan';
    for (const id of ['plump', 'yell', 'pan']) film(id, (t) => +(face(t) === id));
    // All of him that is not between the layers is in his head.
    const hurts = [at.wedge, at.crunch, at.pop];
    play('head', lap((t) => {
        if (t < squeezed || t >= out) return null;
        const threat = clamp((t - 6.2) / .5);
        const size = 1 + .55 * clamp(.62 - room(t), -.3, .4) + threat * .14 + sum(hurts, (q) => ring(t - q, .3, 16, 8));
        return posed(...tiles(t, 1), 0, size, 2.5 * threat * Math.sin(t * 75), Math.min(0, -sum(hurts, (q) => ring(t - q, .16, 16, 8))));
    }));
    film('wince', (t) => hurts.some((q) => t >= q - .02 && t < q + .16) ? 1 : 0);
    // On his way out, and back, he is in front of everything.
    const [x, y] = tiles(out, 1), [vx, vy] = place.shot, [mx, my] = middleOf(pieces)('yell');
    play('shot', lap((t) => {
        const f = t - back; if (f < 0 && f >= -FALLS) return posed(dx + mx * ds, dy + my * ds, drop(f), ds, 200 * f, -.12, 0);
        const d = t - out; if (d < -STEP || d > .45) return null;
        return posed(x + vx * d, y + vy * d + 6 * d * d, 0, 1.05 + 3.8 * d, -330 * d * Math.sign(-vx || 1), d < .07 ? -.3 : 0);
    }));
}
