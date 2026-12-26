// The toy box, with Pip in it.
export default {
    name: 'contact',
    sizes: ['390x844', '768x1024', '1024x768', '1280x720', '1440x900', '1536x730', '1920x1080', '2560x1440'],
    still: true,
    tall: { box: [-2.6, -3.9, 4.2, 2.4], k: 1.8 },
    wide: { box: [-6.5, -4, 10.5, 1.7], k: 1.3 },
    from: [0, -0.6],
    sill: 0,
    shade: '#7E1C05',
    look: { mid: 0.34, light: 0.88 }, // a phone that lies flat has just the ground's colour with the usual one
    // Where its parts have come to lie, so that they lie there again when the paint is on. The cloud is part -1.
    pose: '__pile()',
    changes: {
        '/stage/scenes/contact.js': [
            ['const step = pip.step;', 'window.__pile = () => (busy || !world.asleep || !cloud.b.on ? null : [[-1, ...cloud.home.toArray().map((v) => Math.round(v * 100)), 0, 0, 0, 1000, 1]].concat(toys.flatMap((t, i) => (t.b.on ? [[i, ...[t.b.x, t.b.y, t.b.z].map((v) => Math.round(v * 100)), ...t.b.q.map((v) => Math.round(v * 1000)), t.b.fixed ? 1 : 0]] : [])))); const step = pip.step;'],
        ],
    },
    // As fit() in contact.js
    fit(told, w, h) {
        const foot = even(numbers(told('panel'))[2]), high = even(numbers(told('foot'))[0]), below = even(h) - high, clear = below - foot - 6;
        const wide = clamp((w - 390) / 1050), unit = w / lerp(5.5, 12.4, wide ** 0.8);
        const u = Math.max(56, Math.min(unit * lerp(1, 1.28, clamp((clear / unit - 3) / 1.2) * clamp((w - 560) / 200)), clear / 2.75)), far = w / u;
        // Pip stands this far left of the middle.
        return { u, x: w / 2 * (1 - 0.3122 - 0.072 / far), y: h - high, far, within: true };
    },
    anchor(s, { Vector3 }) {
        const at = (x) => s.project(new Vector3(x, 1.4, 0)).x;
        s.scene.updateMatrixWorld();
        const { x } = s.project(s.hidden.localToWorld(new Vector3(0, s.hidden.r, 0)));
        return [at(1) - at(0), x, s.h - parseFloat(s.told.values.get('foot'))];
    },
};
