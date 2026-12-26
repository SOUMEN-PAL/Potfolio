// The charger with Pip behind it, and the phone in its dock, not yet linked.
export default {
    name: 'pair',
    sizes: ['412x823', '768x1024', '1024x768', '1440x900', '1024x1366'],
    tall: { box: [-2.7, -3.3, 2.9, 3], k: 1.8 },
    wide: { box: [-3.8, -3.3, 4.2, 3], k: 1.3 },
    from: [0.7, -0.5],
    shade: '#2c5f97',
    // The ground is light and the phone's face looks at the lamp: with the usual tones the two would be one.
    look: { mid: 0.48 },
    lamps: 900,
    dim: 0.3,
    // On the page the parts are welded into a few, with their colours in the corners, and `dim` can't tell what is black. Here each colour stays
    // for itself: or the charger's face, the holes of its plug and the phone's rim would all be as light as the rest.
    changes: {
        '/stage/scenes/pair.js': [
            ['key = `${a.roughness}|', 'key = `${a.color.getHexString()}|${a.roughness}|'],
            ['out.add(mesh(g, a.metalness', 'out.add(mesh(g, a.color ? a : a.metalness'],
            // The round display has a picture on it, which is never dark clay. In the ground's own colour it would be a hole through the charger.
            ['{ map: faceTex, toneMapped: false }', "{ color: '#4A4E59', toneMapped: false }"],
        ],
    },
    // As frame(), aim(), crest() and arrange() in pair.js. The anchor is the middle of the scene, 2.15 over its floor. Linked, they stand
    // otherwise (the gun is plugged in, and its cradle is gone): then there is no clay.
    fit(told, w, h) {
        if (+told('linked')) return {};
        const poster = !!+(told('poster') ?? 1), wide = w / h > 1.05, T = Math.tan(Math.PI * 12 / 180), N = Math.hypot(0.15, 0.98), { sin, cos } = Math;
        const [cx, cz, turn, tx, ty] = wide ? [1.72, -0.42, -0.42, poster ? 0.05 : 0.18, poster ? 2.2 : 2.15] : [0.72, -0.5, -0.34, poster ? 0.05 : -0.05, poster ? 2.2 : 2.15], H = h - 64;
        const right = Math.max(0, ...String(told('headline') ?? '').split(' ').map(numbers).filter((l) => l.length === 2).map((l) => l[0]));
        let u = poster ? Math.min(H / 5.75, w / 9.15) : wide ? Math.min(h / 5.25, w / 5.75) : Math.min(h / 5.35, w / 3.95), fy = poster ? 0.516 * H / h : 0.475, airy = 1;
        const far = () => h / u / 2 / T, at = (x, y, z) => {
            const d = far(), fx = poster ? clamp((right - 12 - (cx - 1.33 - tx) * u) / w, 0.668, 0.705) : 0.5, X = x - tx, Y = y - ty, Z = z - 0.2, k = u * d / (N * d - (0.15 * Y + 0.98 * Z) / N);
            return [fx * w + X * k, fy * h - (0.98 * Y - 0.15 * Z) / N * k, k];
        };
        // The upper corners of the widest radio arcs: all of it gets smaller until there is room for them, on the same floor.
        const crest = () => Math.min(...[-0.5, 0.5].map((e) => {
            const a = e * airy, b = 0.32 + 0.34 * airy, X = a * cos(0.12) - b * sin(0.12) - 0.62, Y = a * sin(0.12) + b * cos(0.12) + 4.14;
            return at(cx + X * cos(turn) - 0.05 * sin(turn), Y, cz - X * sin(turn) - 0.05 * cos(turn))[1];
        })), top = poster ? 66 : 8, floor = () => at(0, 0, 1.6)[1];
        while (airy > 0.75 && crest() < top) airy -= 0.05;
        for (let i = 0, high; i < 4 && (high = crest()) < top; i++) { const low = floor(); u *= (low - top) / (low - high); fy += (low - floor()) / h; }
        const [x, y, k] = at(0, 2.15, 0.2); return { u: k, x, y, far: far(), view: [+wide] };
    },
    anchor(s, { Vector3 }) {
        const at = (x) => s.project(new Vector3(x, 2.15, 0.2)), a = { ...at(0) };
        return [at(1).x - a.x, a.x, a.y];
    },
};
