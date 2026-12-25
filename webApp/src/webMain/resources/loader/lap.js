/*
 * The toys' loading screen, once it moves: Pip bounces, the phone's layers fly in under his feet, the toys round it get involved, the
 * last jump squeezes the layers into one phone, and it all bursts apart again.
 *
 * The whole lap is worked out once and handed to the browser as keyframes. Nothing here has to run after that, because the app's
 * start-up blocks this thread. start.js calls play() after the first paint, and stop() when he leaves.
 */
import { LANDINGS, LAP, PLACES, START, STILL } from './story.js';
import { begin, camera, clamp, finished, throughCamera, trace } from './keyframes.js';
import { simulate } from './physics.js';
import { movePhone } from './phone.js';
import { moveToys } from './toys.js';
import { movePip } from './pip.js';
import { build, middleOf, unpack } from './scene.js';
import views from './pieces.js';

const calm = matchMedia('(prefers-reduced-motion: reduce)');
let room, playing = [], stage = {}, start, resized, turn = 0, stopped = false;

/** Between two parts of the work: whatever waits for this thread goes first. */
const rest = () => new Promise((then) => setTimeout(then));

/** Runs from a second of the lap on, or shows one good moment of it to those who asked for less motion. */
function hold(second) {
    for (const a of playing) {
        a.currentTime = (calm.matches ? STILL : second) * 1000;
        if (calm.matches) a.pause(); else a.play();
    }
}
const rewind = () => hold(START);

/**
 * loader.css fits the room to the window. A window of another shape, or a much larger one, needs the lap worked out again. That is done
 * in parts, and the room is only touched in the last one, all of it at once: nobody sees a toy that doesn't know its place yet.
 */
async function fit() {
    const w = room.clientWidth, h = room.clientHeight, style = getComputedStyle(room), em = parseFloat(style.fontSize);
    if (!w) return;
    const more = (size, least) => Math.floor(clamp(size / em / style.getPropertyValue(least), 1, 1.4) * 10) / 10;
    const shape = matchMedia('(orientation: portrait)').matches ? 'tall' : 'wide', spread = more(w, '--wide'), deep = more(h, '--high');
    if (shape === stage.shape && spread === stage.spread && deep === stage.deep) return;

    // top: how far it is from the middle of the phone's back to where the toys come from, out of sight.
    const view = views[shape], pieces = unpack(view), place = PLACES[shape], mine = ++turn;
    stage = { shape, spread, deep, place, view, top: document.getElementById('pl-world').offsetTop / em + 2 };

    begin();
    const landings = LANDINGS.map((l) => ({ ...l, ...l[shape] })), pile = simulate(view, landings, middleOf(pieces));
    let frames;
    for (const part of [
        () => movePhone(pile),
        () => moveToys(stage, pile, pieces),
        () => { movePip(landings, pile); trace('pip', camera, throughCamera, [4, 20]); frames = finished(); }
    ]) {
        await rest();
        if (mine !== turn) return;     // he has left, or the window has yet another shape
        part();
    }
    await rest();
    if (mine !== turn) return;
    const second = playing[0] ? playing[0].currentTime / 1000 : START;
    for (const a of playing) a.cancel();
    build(shape, view, pieces);
    playing = frames.map(([id, keys]) => (
        document.getElementById('pl-' + id).animate(keys, { duration: LAP * 1000, iterations: Infinity })
    ));
    hold(second);
}
/** Dragging a window's edge would work it all out again at every step. */
const later = () => { clearTimeout(resized); resized = setTimeout(fit, 150); };

/** The promise is for when he moves. */
export async function play(where) {
    room = where;
    addEventListener('resize', later);
    await fit();
    if (stopped) return;
    start = requestAnimationFrame(rewind);  // the first picture may come long after this has run: he starts with it
    calm.addEventListener('change', rewind);
}
export function stop() {
    stopped = true; turn++;
    cancelAnimationFrame(start);
    clearTimeout(resized);
    removeEventListener('resize', later);
    calm.removeEventListener('change', rewind);
}
