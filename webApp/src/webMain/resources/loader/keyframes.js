/*
 * From numbers to keyframes. Whatever moves is worked out for every 60th of a second of the lap, and thinned out to the few keyframes
 * between which a straight line will do. Only transform and opacity, so that the browser can play them without this thread.
 */
import { CAMERA, LANDINGS, LAP } from './story.js';

export const STEP = 1 / 60;
export const OUT = 'cubic-bezier(.2,.7,.4,1)', IN = 'cubic-bezier(.6,0,.8,.4)', SOFT = 'ease-in-out';

export const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
export const mix = (a, b, t) => a + (b - a) * t;
export const ease = (u) => { u = clamp(u); return u * u * (3 - 2 * u); };
/* The lists' own at() and findLastIndex() are too new for some of the browsers that the app still runs in. */
export const last = (list) => list[list.length - 1];
export const lastIndex = (list, test) => { let i = list.length; while (i-- && !test(list[i], i)); return i; };
/** Runs through the points [time, value], eased from each to the next, or with `clamp` in straight lines. */
export function curve(points, t, how = ease) {
    let i = points.length - 1; while (i >= 0 && !(points[i][0] <= t)) i--;     // plain, since it runs 7000 times
    const a = points[i < 0 ? 0 : i], b = i + 1 < points.length ? points[i + 1] : a;
    return mix(a[1], b[1], how((t - a[0]) / (b[0] - a[0])) || 0);
}
/** What is left of a knock after d seconds: it swings, and dies away. */
export const ring = (d, size, fast, soon) => d < 0 ? 0 : size * Math.exp(-soon * d) * Math.sin(fast * d);

export const move = (x, y) => `translate(${x}em, ${y}em)`;

/** Something for every sample of the lap. */
export const lap = (f) => Array.from({ length: Math.floor(LAP / STEP) + 1 }, (_, i) => f(i * STEP, i));

/** The keyframes of each element, by its id. */
let tracks = {};
export const begin = () => { tracks = {}; };
export const key = (id, s, transform, easing = 'linear', opacity) => {
    (tracks[id] ??= []).push({ s, transform, easing, ...opacity == null ? {} : { opacity } });
};
/** All of it, ready for element.animate(). */
export const finished = () => Object.entries(tracks).map(([id, keys]) => {
    const frames = keys.sort((a, b) => a.s - b.s).map(({ s, ...k }) => ({ ...k, offset: clamp(s / LAP) }));
    if (frames[0].offset) frames.unshift({ ...last(frames), offset: 0 });
    // Back to where it began. What is off the screen by now stays so until then, or it would fade in on the way.
    const { offset, opacity } = last(frames);
    if (offset < 1) frames.push({ ...frames[0], offset: 1, ...opacity === 0 ? { opacity } : {} });
    // Safari would work out an opacity that never changes again and again.
    if (frames.every((k) => k.opacity === 1)) for (const k of frames) delete k.opacity;
    return [id, frames];
});

/**
 * Which samples to keep so that straight lines between them stay within a hair (in ems) of all others. null is off the screen.
 * A line that starts at sample i passes a later one within a hair if its slope lies between two others. Each number has the least and the
 * most that all samples since i allow, so a new one is only held against those two and not against every sample before it.
 */
export function thin(samples, weights) {
    const keep = [0], n = weights.length, hair = weights.map((w) => .01 / w), least = new Float64Array(n), most = new Float64Array(n);
    const afresh = () => { least.fill(-Infinity); most.fill(Infinity); };
    afresh();
    for (let i = 0, j = 1; j < samples.length; j++) {
        const now = samples[j], edge = !now !== !samples[j - 1]; let from = samples[i], bent = edge;
        if (now && !edge) for (let k = 0; k < n && !bent; k++) {
            const slope = (now[k] - from[k]) / (j - i); bent = slope < least[k] || slope > most[k];
        }
        if (bent) { keep.push(j - 1); i = j - 1; afresh(); }
        if (edge) { keep.push(j); i = j; }
        if (now && i < j) for (let k = 0, first = samples[i]; k < n; k++) {
            least[k] = Math.max(least[k], (now[k] - hair[k] - first[k]) / (j - i));
            most[k] = Math.min(most[k], (now[k] + hair[k] - first[k]) / (j - i));
        }
    }
    return [...new Set(keep).add(samples.length - 1)];
}

/** Samples to keyframes. weights: how much a change of each number shows, in ems. */
export function trace(id, samples, draw, weights, opacity = () => 1) {
    for (const i of thin(samples, weights)) {
        const now = samples[i], put = (sample, o) => key(id, i * STEP, draw(sample), 'linear', o);
        if (!now) continue;
        if (i && !samples[i - 1]) put(now, 0);
        put(now, opacity(now));
        if (i + 1 < samples.length && !samples[i + 1]) put(now, 0);
    }
}

export const camera = lap((t) => [1, 2].map((n) => curve(CAMERA.map((c) => [c[0], c[n]]), t)));
camera.forEach((c, i) => { for (const l of LANDINGS) c[0] += ring(i * STEP - l.at, clamp(l.hit * .033 - .2, 0, .34), 42, 14); });
export const throughCamera = ([y, near]) => `${move(0, y)} scale(${near})`;
/**
 * The same for what stands in the room. The camera is worked into every piece, and not into one parent of them all, because Firefox
 * keeps an element much larger than the window on this thread, where it stands still while the app starts.
 */
export function traceInRoom(id, samples, draw, weights, opacity) {
    trace(
        id, samples.map((p, i) => p && p.concat(camera[i])), (p) => `${throughCamera([p[p.length - 2], p[p.length - 1]])} ${draw(p)}`,
        [...weights, 1, 3.5], opacity
    );
}

/**
 * How well a picture is seen, by jumps. Or, of a strip of pictures `wide` ems apart, which one is up, null for none.
 * Two keys at one time and no steps(): Safari would play those on this thread.
 */
export function film(id, f, wide) {
    let was;
    lap(f).forEach((n, i, { length }) => {
        const put = (v) => key(id, i * STEP, wide ? move(-(v ?? 0) * wide, 0) : 'none', 'linear', wide ? +(v != null) : v);
        if (n === was && i < length - 1) return;
        if (i) put(was);
        if (n !== was) put(n);
        was = n;
    });
}
