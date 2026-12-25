// What to photograph: the phone's layers with their loose parts, the springs between them, and the toys that act on the floor round it.
// All of it twice: `wide` lies across the screen, `tall` points into it. One camera takes everything, so everything stands on one floor.

import { FAT, RIM } from './toys.js';

/** In degrees. yaw: how far the phone is turned, tilt: how far the camera looks down, face: the glyphs, so that they stand upright. */
export const VIEWS = {
    wide: { yaw: 20, tilt: 34, face: 0 },
    tall: { yaw: 56, tilt: 40, face: 90 },
};
const LOOSE = {
    back: [],
    transport: ['battery', 'coil', 'radio-1', 'radio-2'],
    protocol: ['chip-3', 'chip', 'chip-1', 'chip-2'],
    domain: ['tick-1', 'tick-2', 'tick-3', 'tick-4', 'tick-5', 'tick-6', 'tick-7', 'tick-8', 'cross'],
    state: ['fader-1', 'fader-2', 'fader-3', 'knob-1', 'knob-2'],
};
const GAP = 0.86;                       // between the layers, from top to top
const SPIN = 6, ROLL = 3;               // views of the sign going round, and of the gear rolling 45 degrees

/**
 * part: which function of layers.js or toys.js builds it, pose: what that is told, rot: [tip towards us, turn, lean] in degrees,
 * at: where it is held. show, hide, shade: which of its named bits are in the picture, and which only throw their shadow on it.
 * shadow: takes the shadow on the floor instead of the piece (see studio.js).
 */
const shotsOf = ([view, { yaw, tilt, face }]) => {
    const called = (name, shot) => ({ name: `${view}-${name}`, tilt, ...shot });
    const layer = (name, which, more) => called(name, { part: 'layer', pose: { which, face }, rot: [0, yaw, 0], ...more });
    const toy = (name, part, turn, more) => called(name, { part, rot: [0, turn, 0], ...more });
    // Two shadows for each: the dark line where it touches, and the soft one that falls the way the phone's does.
    const shadows = (name, part, turn, more) => [
        toy(`${name}-touch`, part, turn, { ...more, shadow: { touch: 0.86 } }),
        toy(`${name}-cast`, part, turn, { ...more, shadow: { cast: 0.5, soft: 1.6 } }),
    ];
    const lying = { at: [0, FAT / 2, 0] }, onItsRim = (spin) => ({ at: [0, RIM - 0.02, 0], pose: { lift: 90, spin } });
    // Squeezed, the duck looks out of the side of the phone that is turned to us.
    const squeezed = (name, eyes, show) => toy(name, 'duck', view === 'wide' ? 12 : -20, { pose: { squeezed: true, eyes }, show });
    return [
        ...Object.entries(LOOSE).flatMap(([which, bits]) => [
            layer(which, which, { show: 'tray', shade: bits.filter((bit) => bit !== 'cross') }),    // it lies where tick-3 does
            ...bits.map((bit) => layer(bit, which, { show: bit })),
        ]),
        layer('glass', 'glass', { hide: 'lit' }),
        layer('lit', 'glass', { show: ['lit', 'sheen'] }),
        ...['spring-left', 'spring-right'].map((bit) => called(bit, { part: 'springs', pose: { gap: GAP }, rot: [0, yaw, 0], show: bit })),

        toy('duck', 'duck', 38), ...shadows('duck', 'duck', 38),
        toy('yell', 'duck', 14, { rot: [-14, 14, 0], pose: { eyes: 'pop', open: 1 } }),
        squeezed('pan', 'pop', 'pan'), squeezed('bulge', 'pop', 'head'), squeezed('wince', 'shut', 'head'),

        toy('body', 'lock', -24, { show: 'body', shade: 'shackle' }), toy('shackle', 'lock', -24, { show: 'shackle' }), ...shadows('lock', 'lock', -24),

        ...['stand', 'bell', 'clapper'].map((bit) => toy(bit, 'bell', -16, { show: bit })), ...shadows('stand', 'bell', -16),

        toy('gear', 'gear', 12, lying), ...shadows('gear', 'gear', 12, lying), ...shadows('rim', 'gear', 12, onItsRim(0)),
        ...Array.from({ length: ROLL }, (_, i) => toy(`roll-${i}`, 'gear', 12, onItsRim(i * 45 / ROLL))),
        toy('rise', 'gear', 12, { pose: { lift: 48 } }),

        toy('foot', 'rune', 20, { show: 'foot', shade: 'sign' }), ...shadows('foot', 'rune', 20),
        toy('sign', 'rune', 20, { show: 'sign' }),
        ...Array.from({ length: SPIN - 1 }, (_, i) => toy(`spin-${i}`, 'rune', 20 + (i + 1) * 360 / SPIN, { show: 'sign' })),
    ];
};
export const shots = Object.entries(VIEWS).flatMap(shotsOf);
