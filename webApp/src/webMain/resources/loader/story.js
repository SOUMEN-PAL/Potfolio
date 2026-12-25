/*
 * What happens in a lap, and when: ems and seconds. 1em is one unit of the baked parts, Pip is 1.2em across.
 * A lap begins with the burst. A visit begins a little later, with Pip falling towards the phone's back.
 */
export const LAP = 12.33, START = .6;
export const GAP = .86, THICK = .42;    // from one layer to the next, and a layer's own height
export const GRAVITY = 26;              // one for everything
export const LAYERS = ['back', 'transport', 'protocol', 'domain', 'state', 'glass'];

/*
 * What Pip lands on. at: when. on: which layer. along: how far along the phone (its top is at +3.5), across: how far towards us,
 * up: how high above the layer's middle. stay: how long. hit: how hard he lands, squash: how flat he goes. flip: somersaults on the
 * way there.
 * What he does there, each as [seconds since he landed, …]: slide (where along the phone), poses (how flat), looks (where his eyes
 * are), lean (degrees). tall: what is different on a tall screen.
 */
export const LANDINGS = [
    { id: 'back', at: .97, on: 0, along: -.2, up: .1, stay: .16, hit: 5, squash: .34, flip: 2 },
    { id: 'coil', at: 1.75, on: 1, along: -.25, up: .24, stay: .18, hit: 6, squash: .36 },
    { id: 'chip', at: 2.55, on: 2, along: -.1, up: .3, stay: .18, hit: 6, squash: .34 },
    {
        id: 'ticks', at: 3.51, on: 3, along: 0, up: .3, stay: .48, hit: 8, squash: .4, flip: 1,
        poses: [[.2, .02], [.34, -.05], [.46, .2]], looks: [[.12, -.13, .04], [.3, -.13, -.09], [.44, -.02, .02]]
    },
    {
        id: 'wedge', at: 4.71, on: 4, along: .3, up: .1, stay: .66, hit: 4, squash: .3,
        slide: [[0, .3], [.12, .4], [.4, 1.6], [.66, 1.65]],
        poses: [[.2, .05], [.4, -.06], [.48, .08], [.6, .26]], looks: [[.1, .1, .05], [.36, .12, .04], [.44, -.15, .02]]
    },
    { id: 'crunch', at: 5.9, on: 4, along: -1.9, up: .1, stay: .2, hit: 9, squash: .42 },
    { id: 'pop', at: 6.75, on: 4, along: -1.9, up: .1, stay: .22, hit: 13, squash: .46, flip: 1 },
    {
        id: 'glass', at: 7.95, on: 5, along: -.4, up: .17, stay: 1.5, hit: 6, squash: .34,
        slide: [[0, -.4], [.1, -.2], [.75, 2.9], [.95, 3.05], [1.2, 2.95], [1.5, 2.8]],
        poses: [[.2, .02], [.7, -.03], [.84, .12], [1, -.05], [1.18, .05], [1.3, 0], [1.44, .3]],
        lean: [[0, 0], [.1, 0], [.3, -9], [.75, -5], [.86, 17], [1, 12], [1.14, 20], [1.34, -4], [1.5, 0]],
        looks: [[.14, .1, -.05], [.7, .13, -.04], [1.2, .12, .04], [1.32, -.13, -.02]]
    },
    {
        id: 'lit', at: 10, on: 5, along: .95, across: 1.15, up: .17, stay: 1.1, hit: 6, squash: .36, tall: { along: -1.1, across: 0 },
        poses: [[.2, -.05], [.34, 0], [.6, 0], [.86, .06], [1.02, .46]],
        looks: [[.1, 0, .1], [.24, -.14, .12], [.56, -.14, .12], [.64, 0, .02], [.86, 0, .02], [.94, 0, -.16]]
    },
    { id: 'slam', at: 12.05, on: 5, along: .1, up: .17, stay: .28, hit: 34, squash: .56, flip: 2, tall: { along: -.9 } },
];
export const at = Object.fromEntries(LANDINGS.map((l) => [l.id, l.at]));
export const STILL = at.lit + .7;       // the moment that those who asked for less motion are shown
export const TURNED = at.ticks + .17;   // the one test that fails turns over, and has passed

/* How each layer comes in: docked at, seconds on the way, from where on the screen, how near the camera, how far turned, how it pushes the pile sideways. */
export const ARRIVALS = [null,
    { at: 1.66, took: .52, from: [13, -2.7], near: 1, turn: 0, push: -7 },
    { at: 2.46, took: .66, from: [-11, -5.5], near: .55, turn: -300, push: 3 },
    { at: 3.42, took: .62, from: [5.5, 9], near: 1.6, turn: 46, push: 1 },
    { at: 4.54, took: .5, from: [2.5, -9], near: 1.15, turn: -30, push: 3 },
    { at: 7.82, took: .57, from: [-12, -7], near: 1.25, turn: 60, push: 3 },
];
/* How each layer leaves in the burst: ems a second across and down the screen, degrees a second, how near the camera a second later. */
export const BLAST = [null, [-4, 9, 80, 1.7], [12, -7, 170, .7], [-13, -5, -140, 1.4], [9, -14, 110, 1.3], [-7, -15, -160, .8]];

/*
 * The toys on the floor. at: when it first lands. hops: [when, how long, how high]. dips: [when, how long, how flat], a crouch, or a
 * stretch if less than nothing. bumps: [when, how flat]. rocks: [when, degrees, how fast, how soon it is over]. gone: how it leaves
 * in the burst.
 */
export const TOYS = {
    rune: {
        at: 1.1, hops: [[2.63, .5, .7]], dips: [[2.54, .16, .24], [2.7, .3, -.08]], bumps: [[3.13, .4]], rocks: [[3.13, 10, 26, 6]],
        gone: [3, -19, -300]
    },
    lock: {
        at: 1.21, hops: [[1.81, .3, .3]], dips: [[1.75, .1, .12]], bumps: [[2.11, .18], [2.31, .34]], rocks: [[2.31, 6, 34, 8]],
        gone: [12, -9, 260]
    },
    gear: { at: 1.32, gone: [-8, -15, -420] },
    duck: { at: 1.43, gone: [-12, -10, -380] },
    bell: { at: 1.55, gone: [10, -14, 300] },
};
/* The duck is thrown up, sits down on the tiles, is squeezed by the next layer, shoots out, and falls back when the screen lights. */
export const DUCK = { thrown: 3.57, seat: 4.21, squeezed: 4.54, out: 6.83, back: 10.44 };
/* The gear gets up, rolls off, runs into the bell, drops, and lies still. */
export const GEAR = { up: 8, off: 8.19, hit: 8.83, down: 9.09, still: 9.94 };

/* The camera leans in, and backs off as the pile grows: [second, how far up, how near]. The hardest landings knock it down. */
export const CAMERA = [
    [0, .3, 1], [.32, 1, .97], [.9, .1, 1.03], [2.5, .1, 1.02], [3.5, .3, 1], [4.98, .3, .96], [6.78, .3, .94], [8, .3, .89],
    [10.95, .3, .89], [11.5, .5, .82], [12.03, .4, .88], [12.15, .3, 1], [LAP, .3, 1]
];

/*
 * Where the toys stand: ems from the middle of the phone's back, and their size. On a larger screen they move apart.
 * stop: where the gear comes to rest, from the bell. seat: the duck's, along and across the tiles, out: which way his head sticks out,
 * shot: how he leaves, ems a second.
 */
export const PLACES = {
    wide: {
        gear: [-4.7, -1.3, 1], lock: [4.75, 1.25, 1.05], duck: [-4.75, 1.3, 1.12], bell: [4.45, -2.7, 1], rune: [-4.85, -2.95, 1],
        stop: [.3, 1.2], seat: [-1.75, 1.45], out: [0, .4], shot: [-17, 5.5]
    },
    tall: {
        gear: [-1.95, -3.95, 1.1], lock: [2.1, 3.45, 1.15], duck: [-2.2, 3.5, 1.2], bell: [1.8, -4.75, 1.1], rune: [-.45, -5.05, 1.05],
        stop: [-3.45, .5], seat: [-3.05, .55], out: [.45, 0], shot: [1.5, 6]
    },
};
