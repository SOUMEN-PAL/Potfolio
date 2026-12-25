/* How the phone moves: its layers, the springs and loose parts in them, their shadows on the floor, and the light of the screen. */
import { ARRIVALS, GAP, LAYERS, THICK, TURNED, at } from './story.js';
import { clamp, curve, film, lap, lastIndex, mix, move, trace, traceInRoom } from './keyframes.js';

export function movePhone({ layers, loose, cos, sin, flat, rise, air }) {
    // A layer lies in the picture's perspective, so it turns and tips in that plane and not on the screen.
    const lying = ([x, y, tip, turned, near]) => (
        `${move(x, y)} skewY(${-Math.atan(tip * rise * cos)}rad) scaleY(${flat + tip * rise * sin}) rotate(${turned}deg) scale(1, ${1 / flat}) scale(${near})`
    );
    layers.forEach((l, k) => {
        traceInRoom(LAYERS[k], l.pose, lying, [1, 1, 3.5, .06, 3.5]);
        if (!k) return;
        // The springs fill the room under it, and let go in the burst.
        const room = (t, end) => clamp(air(k, t, end) / (GAP - THICK), .06, 1.12);
        [-3.1, 3.1].forEach((end, n) => trace(
            `spring-${k}-${n}`,
            lap((t) => [t < ARRIVALS[k].at ? mix(room(1e3, end), 1, clamp(t / .09)) : room(t, end)]), ([h]) => `scaleY(${h})`, [.4]
        ));
    });
    for (const b of loose) trace(`loose-${b.on}-${b.i}`, b.pose, ([x, y, r, over]) => `${move(x, y)} rotate(${r}deg) scaleY(${over})`, [1, 1, .01, 1]);
    film('cross', (t) => t < TURNED ? 1 : 0);

    // The screen flickers on, and the room lights up.
    film('lit', (t) => t < 2 || t > at.lit + .1 ? 1 : t > at.lit + .055 ? .12 : t > at.lit + .02 ? .9 : 0);
    const glow = [[0, 0, .4], [.05, 0, .5], [.08, .95, .8], [.3, .7, 1], [.9, 0, 1.12]];
    const [light, size] = [1, 2].map((n) => glow.map((g) => [at.lit + g[0], g[n]]));
    traceInRoom('glow', lap((t) => [curve(size, t, clamp), curve(light, t, clamp)]), ([z]) => `scale(${z})`, [3, .3], ([, o]) => o);

    // The pile's shadow: the taller the pile, the further it reaches away from the light.
    traceInRoom('high', lap((t, i) => {
        const k = lastIndex(layers, (l, n) => !n || t >= ARRIVALS[n].at);
        return [(k * GAP + layers[k].path[i][0]) * .36];
    }), ([x]) => move(x, x * -.1), [.4]);
    traceInRoom('low', layers[0].path.map(([y]) => [Math.max(0, y)]), ([y]) => move(y * .5, y * -.1), [.4], ([y]) => 1 - y * .5);
}
