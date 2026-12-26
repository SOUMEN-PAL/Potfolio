/* The room, built from the baked pictures: the phone's layers with their loose parts, and the toys. pieces.js says where all hangs. */
import { LAYERS } from './story.js';
import { move } from './keyframes.js';

const el = (id) => document.getElementById('pl-' + id);
const ems = (n) => +n.toFixed(4) + 'em';
const add = (parent, id, cls = 'part', tag = 'div') => {
    const e = document.createElement(tag);
    e.className = 'pl-' + cls; if (id) e.id = 'pl-' + id;
    parent.append(e);
    return e;
};
const box = (e, ...sides) => { ['left', 'top', 'width', 'height'].forEach((side, i) => { e.style[side] = ems(sides[i]); }); return e; };

export const UNIT = 25;     // the table's numbers are in 25ths of an em
const LATE = 250;           // ms after which the pieces pop up, instead of just being there

/**
 * Lays the pieces out on their sheets the way scripts/loader/pack.py did, row by row, so that the table needs no places. In ems, of each
 * piece: [left, top, width, height, views side by side, x and y on the sheet, the sheet's width, the sheet's name].
 */
export function unpack({ sheets }) {
    const pieces = {};
    for (const [sheet, width, groups] of sheets) {
        let y = 0, row = 0;
        for (const [unit, list] of groups) {
            const px = (v) => Math.round(v * unit / UNIT); let x = width;
            for (const name in list) {
                const [left, up, w, h, views = 1] = list[name];
                if (x + px(w) * views > width) { x = 0; y += row; row = 0; }
                pieces[name] = [left / UNIT, up / UNIT, px(w) / unit, px(h) / unit, views, x / unit, y / unit, width / unit, sheet];
                x += px(w) * views + 4; row = Math.max(row, px(h) + 4);
            }
        }
    }
    return pieces;
}
/** The middle of a piece. */
export const middleOf = (pieces) => (name, low = .5) => { const [x, y, w, h] = pieces[name]; return [x + w / 2, y + h * low]; };

/**
 * Chrome takes the largest picture so far for the moment the page came ("largest contentful paint", which Lighthouse goes by), and only
 * looks when it paints one. Every layer is larger than the phone's back while it flies past the camera: painted just then, it counts, a
 * second late. So there those above the back are borders without a width, which fill the box just as well and are never counted. Other
 * browsers keep the pictures: Firefox smooths a border less. Only Chrome and its kin have this property.
 */
const UNCOUNTED = !!navigator.userAgentData;

let built = 0;
/** Empties the room and fills it with the pictures of one shape, 'wide' or 'tall'. */
export function build(shape, view, pieces) {
    const room = el('room'), floor = el('floor'), stack = el('stack'), front = el('front'), middle = middleOf(pieces);
    const mine = ++built, from = performance.now();
    // start.js has the phone's back there from the first frame on. If its picture has come, it stays: another one in its place would be
    // painted anew, and count as a later first picture.
    const early = el('first'), kept = early?.src.endsWith(`/${shape}-back.webp`) && early.complete && early.naturalWidth ? early.parentNode : null;
    room.classList.remove('pl-parts', 'pl-late');
    for (const e of [floor, front]) e.textContent = '';
    for (const e of [...stack.children]) if (e !== kept) e.remove();

    /**
     * Asks for a picture, and does something once it can be shown whole. One that can't be had goes, or a browser would draw its frame.
     * All wait for the first, the phone's back, which Pip falls towards: the room fills at once, and not the small things before it.
     */
    let first = kept && Promise.resolve();
    const ask = (name, img, then) => {
        img.src = `loader/${shape}-${name}.webp`;
        const here = img.decode().then(() => true, () => { img.remove(); return false; });
        first ??= here;
        Promise.all([here, first]).then(([ok]) => { if (ok && mine === built) then(); });
    };
    /**
     * A piece of a sheet. The outer element moves, about a hinge; the picture in it pops up if it comes late. Of a strip of views the
     * outer one is a window, and the strip moves.
     */
    const cut = (parent, name, id = name, [ox, oy] = [0, 0], dx = 0, dy = 0) => {
        const [x, y, w, h, views, sx, sy, width, sheet] = pieces[name], strip = views > 1;
        const mover = add(parent, strip ? '' : id), picture = add(mover, strip ? id : '', 'cut');
        // A toy pops up from its foot, all of it together, and a loose part where it lies.
        if (parent.className !== 'pl-layer') picture.style.transformOrigin = `${ems(-dx - x)} ${ems(-dy - y)}`;
        picture.style.background = `url(loader/${shape}-${sheet}.webp) ${ems(-sx)} ${ems(-sy)}/${ems(width)}`;
        if (strip) { box(mover, x, y, w, h).style.overflow = 'hidden'; box(picture, 0, 0, w * views, h); }
        else { box(mover, dx + ox, dy + oy, 0, 0); box(picture, x - ox, y - oy, w, h); }
        return mover;
    };
    /** The same, in the middle of its parent. */
    const centred = (parent, name, id) => { const [x, y] = middle(name); cut(parent, name, id, [x, y], -x, -y); };
    const hinge = (id) => view.hinge[id].map((v) => v / UNIT);

    /* On the floor, from the far end to the near one. */
    add(add(floor, 'glow'), '', 'halo');
    for (const id of ['low', 'high']) add(add(floor, id), '', 'dim');
    for (const toy of ['stand', 'foot', 'gear', 'rim', 'duck', 'lock']) for (const n of [1, 0]) cut(floor, toy + n);
    const rune = add(floor, 'rune'), bell = add(floor, 'bell'), gear = add(floor, 'gear');
    cut(rune, 'foot', ''); const turning = add(rune, 'turn'); cut(turning, 'sign'); cut(turning, 'spin');
    cut(bell, 'stand', ''); cut(bell, 'clapper', 'clapper', hinge('bell')); cut(bell, 'bell', 'swing', hinge('bell'));
    const ding = add(bell, 'ding'); ding.style.top = ems(hinge('bell')[1] + .7);
    for (const a of [-62, -38, -14, 194, 218, 242]) add(ding, '', 'tick').style.transform = `rotate(${a}deg) translateX(1.5em)`;
    cut(gear, 'gear', 'lie'); cut(gear, 'roll', 'wheel');

    /* The pile. */
    LAYERS.forEach((name, k) => {
        const there = !k && kept, layer = there || add(stack, name, 'layer');
        if (k) view.loose.springs.forEach(([spring, dx, dy], i) => (
            cut(layer, spring, `spring-${k}-${i}`, middle(spring, .18), dx / 100, dy / 100)
        ));
        if (k) add(layer, '', 'dim');       // its shadow on the next; as an element of its own it would cost a texture more
        if (there) { box(early, ...view.at.back.map((v) => v / UNIT)); layer.classList.add('pl-here'); } else add(layer, '', 'plain');
        for (const picture of there ? [] : k < 5 ? [name] : [name, 'lit']) {
            const bare = k && UNCOUNTED, shown = box(add(layer, picture === 'lit' && picture, 'picture', bare ? 'i' : 'img'), ...(view.at[picture] ?? view.at.back).map((v) => v / UNIT));
            if (bare) shown.style.borderImage = `url(loader/${shape}-${picture}.webp) 0 fill / 0`; else shown.alt = '';
            ask(picture, bare ? new Image() : shown, () => { if (picture === name) layer.classList.add('pl-here'); });
        }
        (view.loose[name] ?? []).forEach(([picture, dx, dy], i) => {
            const part = cut(layer, picture, `loose-${k}-${i}`, middle(picture), dx / 100, dy / 100);
            if (k === 3 && i === 5) centred(part, 'cross');     // the one test that fails, until Pip lands on it
        });
        // The lock stands in front of the pile, and the upper layers fly in between him and the camera.
        if (k === 2) {
            const lock = add(stack, 'lock');
            cut(lock, 'body', ''); cut(lock, 'shackle', 'shackle', hinge('shackle')); cut(lock, 'front', '');
        }
        // The duck gets between these two. When he does, his head is out in front of both.
        if (k === 3) { const duck = add(stack, 'duck'); cut(duck, 'pan'); cut(duck, 'duck', 'plump'); cut(duck, 'yell'); }
        if (k === 4) { const head = add(stack, 'head'); cut(head, 'bulge', ''); cut(head, 'wince'); }
    });
    add(add(stack, 'shade'), '', 'shade');

    /* In front of it. */
    centred(add(front, 'shot'), 'yell', '');

    ask('parts', new Image(), () => {
        room.classList.add('pl-parts');
        room.classList.toggle('pl-late', performance.now() - from > LATE);
    });
}
