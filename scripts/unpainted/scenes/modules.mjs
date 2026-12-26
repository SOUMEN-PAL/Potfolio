// The app as a tower of drawers, one for each layer, with the cable lying before it. The fifth is open.
export default {
    name: 'modules',
    sizes: ['412x823', '768x1024', '1024x768', '1440x900', '1024x1366'],
    tall: { box: [-7, -9, 7, 7.5], k: 1.8 },
    wide: { box: [-7.5, -9, 7.5, 7.5], k: 1.3 },
    aim: [0, 5.5, 0],
    reach: 11,
    from: [-1, -2.8],
    shade: '#3b2a80',
    // Settled, as whoever wants no motion finds the drawers. For all others they begin so too where there was clay, and hop afterwards.
    changes: {
        '/stage/scenes/modules.js': [['spring(reduced ? 0 : 0.16, 70, 7)', 'spring(0, 70, 7)']],
    },
    // As fit() and bounds() in modules.js for the app at rest: the camera goes back until the tower just fits into its room. Four of its
    // points decide that in every window, here as [to the right, down, towards the eye] from its middle.
    fit(told, w, h) {
        const [room] = places(told('room')), said = (key, usual) => String(told(key) ?? usual);
        if (!room || +said('server', 0) || +said('layer', 5) !== 5 || said('act', 'rest') !== 'rest') return {};
        let d = 30, u, l, t, r, b;
        for (let n = 0; n < 9; n++) {
            u = h / d / 0.38876;
            l = t = 1e9; r = b = -1e9;
            for (const [x, y, z] of [[-5.773, -2.459, 1.09], [5.335, -1.242, 1.608], [3.509, -6.458, 2.779], [3.476, 6.069, 1.205]]) {
                const k = u * d / (d - z);
                l = Math.min(l, x * k); r = Math.max(r, x * k); t = Math.min(t, y * k); b = Math.max(b, y * k);
            }
            if (n < 8) d *= Math.max((r - l) / room.w, (b - t) / room.h);
        }
        return { u, x: room.x + (room.w - l - r) / 2, y: room.y + (room.h - t - b) / 2, far: h / u };
    },
    anchor(s, { Vector3 }) {
        const { x, y } = s.project(new Vector3(0, 5.05, 0)), next = s.project(new Vector3(Math.cos(0.43), 5.05, -Math.sin(0.43)));
        return [next.x - x, x, y];
    },
};
