/* How Pip moves: exact parabolas from landing to landing, and on each he rides the layer down and up again. */
import { GRAVITY, LAP, at } from './story.js';
import { IN, OUT, SOFT, clamp, curve, key, lap, last, mix, move, thin, traceInRoom } from './keyframes.js';

const FEET = .62;           // from his middle down to his soles
const still = `${move(0, 0)} rotate(0deg)`;

/** Flat by `much` (or tall, if it is less than nothing), and leaning over. */
const squashed = (much, degrees = 0) => `rotate(0deg) scale(${1 + much * .75}, ${1 - much}) rotate(${degrees}deg)`;
/** Drawn out along the way he flies. */
const stretched = (vx, vy) => {
    const way = vx ? Math.atan(vy / vx) * 57.3 : 90, much = Math.min(.3, .016 * Math.hypot(vx, vy));
    return `rotate(${way}deg) scale(${1 + much}, ${1 - much * .75}) rotate(${-way}deg)`;
};

export function movePip(landings, { spot, rise }) {
    const g = GRAVITY * rise, shade = [];   // of his shadow: [when, x, y, size, how dark]
    landings.forEach((l, n) => {
        const next = landings[(n + 1) % landings.length], leaves = l.at + l.stay, wraps = leaves >= LAP - .001, start = wraps ? 0 : leaves;
        const along = (d) => l.slide ? curve(l.slide, d) : l.along;

        // Standing: he rides the layer down and up again, flat in the middle and round when he goes.
        const steps = Array.from({ length: Math.round(l.stay * 60) + 1 }, (_, i) => {
            const d = Math.min(l.stay, i / 60);
            const flat = l.poses && d > .14
                ? curve([[.14, l.squash * .3], ...l.poses, [l.stay, last(l.poses)[1] * .3]], d)
                : l.squash * Math.sin(Math.PI * clamp(d / (l.poses ? .2 : l.stay)) ** .8);
            return [...spot(l.at + d, l.on, along(d), l.up, l.across), flat, l.lean ? curve(l.lean, d) : 0];
        });
        for (const i of thin(steps, [1, 1, 1, .01])) {
            const t = Math.min(leaves, l.at + i / 60), [x, y, flat, degrees] = steps[i];
            shade.push([t, x, y + .02, 1, .9]);
            key('x', t, move(x, 0));
            key('y', t, move(0, y - FEET + flat * .6));
            key('sq', t, squashed(flat, degrees));
        }
        for (const [d, x, y] of l.looks ?? []) key('look', l.at + d, move(x, y), SOFT);

        // Flying: longest where he is fastest. Up and down are two parabolas, which a cubic-bezier draws exactly.
        const [x0, y0] = spot(leaves, l.on, along(l.stay), l.up, l.across), [x1, y1] = spot(next.at, next.on, next.along, next.up, next.across);
        const long = next.at - start, vx = (x1 - x0) / long, vy = (y1 - y0) / long - g * long / 2, rises = -vy / g;
        key('x', start, move(x0, 0)); key('x', next.at, move(x1, 0));
        key('y', start, move(0, y0 - FEET), 'cubic-bezier(.333,.667,.667,1)');
        key('y', start + rises, move(0, y0 - FEET + vy * rises / 2), 'cubic-bezier(.333,0,.667,.333)');
        key('y', next.at, move(0, y1 - FEET));
        key('sq', wraps ? 0 : leaves + .001, stretched(vx, vy), OUT);
        key('sq', start + long / 2, squashed(0), IN);
        key('sq', next.at - .001, stretched(vx, vy + g * long), OUT);
        // Face and feet turn with him, the light on him does not. A somersault is over before he lands.
        for (const id of ['roll', 'feet']) {
            const over = start + long * .7;
            key(id, start, 'rotate(0deg)', next.flip ? 'cubic-bezier(.3,.1,.6,.95)' : SOFT);
            if (next.flip) { key(id, over, `rotate(${Math.sign(vx || 1) * 360 * next.flip}deg)`); key(id, over, 'rotate(0deg)'); }
            else key(id, start + long / 2, `rotate(${3 * vx}deg)`, SOFT);
            key(id, next.at, 'rotate(0deg)');
        }
        for (const [id, degrees] of [['fl', 28], ['fr', -28]]) {
            key(id, start, still, OUT);
            key(id, start + long * .4, `${move(0, .07)} rotate(${degrees}deg)`, IN);
            key(id, next.at, still);
        }
        // He looks at where he is going before he goes there.
        const far = Math.hypot(x1 - x0, y1 - y0) || 1, look = move((x1 - x0) / far * .13, clamp((y1 - y0) / far, -.5, 1) * .1);
        if (!l.looks) key('look', Math.max(l.at, leaves - .14), look, SOFT);
        key('look', start, look);
        key('look', start + long * .55, move((x1 - x0) / far * .06, .1), SOFT);
        key('look', next.at, move(0, .08), SOFT);
        // His shadow on what is under him: it slides away from the light as he rises.
        for (let i = 0; i <= 8; i++) {
            const d = long * i / 8, high = Math.max(0, -(y0 + vy * d + g * d * d / 2 - mix(y0, y1, i / 8)) / rise);
            const under = i < 4 && !wraps ? y0 : y1;
            shade.push([
                start + d, mix(x0, x1, i / 8) + high * .4, under - high * .3 + .02, 1 + high * .12, wraps && i < 6 ? 0 : clamp(.9 - high * .6)
            ]);
        }
    });
    shade.sort((a, b) => a[0] - b[0]);
    const lines = [1, 2, 3, 4].map((n) => shade.map((s) => [s[0], s[n]]));
    traceInRoom(
        'shade', lap((t) => lines.map((line) => curve(line, t, clamp))), ([x, y, size]) => `${move(x, y)} scale(${size})`, [1, 1, 1, .3],
        (s) => s[3]
    );

    // His lids: shut when he lands, the longer the harder he does, wide at the brink, tight in the slam. And he winks at his portrait.
    const lids = (t, x, y, how) => key('eyes', t, `scale(${x}, ${y})`, how);
    const blink = (t, long) => {
        lids(t - .04, 1, 1, OUT); lids(t + .02, 1.15, .12, SOFT); lids(t + long, 1.15, .12, SOFT); lids(t + long + .07, 1, 1);
    };
    lids(0, 1, 1);
    for (const l of landings) if (l.id !== 'slam') blink(l.at, .05 + l.hit * .005);
    blink(at.lit + .5, .05);
    lids(at.glass + .8, 1, 1, SOFT); lids(at.glass + .92, 1.25, 1.3); lids(at.glass + 1.2, 1.25, 1.3, SOFT); lids(at.glass + 1.32, 1, 1);
    lids(at.slam - .3, 1, 1, SOFT); lids(at.slam - .05, 1.2, 1.25); lids(at.slam + .02, 1.25, .1);
    lids(LAP - .03, 1.25, .1, OUT); lids(LAP, 1, 1);
    for (const [d, y] of [[0, 1], [.72, 1], [.78, .1], [.98, .1], [1.05, 1]]) key('wink', d && at.lit + d, `scaleY(${y})`, SOFT);
}
