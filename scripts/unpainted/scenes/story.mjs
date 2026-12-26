// The stairs of the story, a tower of five years, with the climber at its foot. This is how it stands while the opening is read.
export default {
    name: 'story',
    sizes: ['390x664', '412x823', '600x960', '768x1024', '844x390', '1440x900', '1024x1366'],
    tall: { box: [-4.6, -3.4, 5.9, 3.2], k: 1.8 },
    wide: { box: [-7, -9.4, 7, 9.4], k: 1.3 },
    aim: [0, 6.5, -3.6],
    reach: 11.5,
    from: [-2, -0.3],
    shade: '#6d6a60',
    // Its card on a phone. Beside the words there is none, and the clay has the chapter's own ground.
    on: 'card',
    // The ground is all but white: nothing can be lighter than it, so the clay goes nearly all the way the other way.
    look: { mid: 0.62 },
    // While it is photographed the page's words reach only stage.get(). So each frame asks again how it has to stand, and stands so at once.
    changes: {
        '/stage/scenes/story.js': [['if (!begun && stage.ready) { begun = true; if (stage.clay) { first = true; active = -1; } }', 'told(); fit(); active = -1;']],
    },
    // As fit() in story.js for the opening, pose 0. On a phone the picture is over the words, and the anchor the climber's feet at the
    // door. Elsewhere it is the middle of the tower, which goes to the right where its edge comes near a line of the heading.
    fit(told, w, h, top) {
        const [over, col, shown] = numbers(told('stand'));
        if (!told('stand') || +told('read') > 0) return {};
        if (over) {
            const u = clamp(w / 5.1, 62, h / 5.1), side = Math.max(0, 3.95 - (w / 2 - 14) / u), far = h / u, d = far / 0.38876;
            const near = u * d / (d - side * 0.31212);
            return { u: near, x: w / 2 + side * 0.94275 * near, y: clamp(shown - 70, h * 0.34, h * 0.55) + side * 0.11749 * near, far, view: [1, 0.23 * side] };
        }
        const strip = w <= 1000 && h <= 600 ? 70 : 0, u = Math.min((h - strip) / 17.9, w * 0.46 / 9.6), far = h / u, d = far / 0.38876;
        const x = w - Math.min(w * 0.235, 0.3 * h + 60), y = strip + (h - strip) * 0.505, lines = places(told('heading')), up = Math.min(0, top);
        let by = 0;
        // EDGE in story.js: x and z of what can be the tower's left edge, and from where to where it goes up.
        for (const [ex, ez, y0, y1] of [
            [-4.3, 1.2, -1.27, -0.95], [-3.85, 0.75, -0.95, 0], [-3.96, 0.82, -0.28, 0], [-3.85, -0.75, 0, 4.8], [-3.96, -0.63, 4.52, 4.8],
            [-3.85, -3.75, 4.8, 9.6], [-3.96, -3.63, 9.32, 9.6], [-3.95, -1.85, 5.1, 6.1], [-3.6, -2.05, 6.1, 6.8], [-3.75, -0.1, 0, 1.5],
            [-3.62, -4.9, 9.6, 12.3], [-2.6, -7.85, 9.6, 15.4], [-3.75, -8.1, 15.2, 16], [-2.35, -7.85, 16, 16.8],
        ]) for (let n = Math.ceil((y1 - y0) / 0.24 - 1e-6), i = 0; i <= n; i++) {
            const a = ex - 0.4, b = lerp(y0, y1, i / n) - 5.95, c = ez + 3, k = u * d / (d - 0.45356 * a - 0.32404 * b - 0.83023 * c);
            const px = x + (0.87758 * a - 0.47943 * c) * k, py = y + (0.15535 * a - 0.94604 * b + 0.28437 * c) * k;
            const way = (limit, off) => { if (off < 48) by = Math.max(by, (limit + 24 - px) * (1 - Math.max(0, off) / 48)); };
            way(col, Math.max(-py, py - h));
            for (const l of lines) way(l.x + l.w, Math.max(l.y + up - py, py - l.y - l.h - up));
        }
        return { u, x: x + by, y, far, view: [0, 0] };
    },
    anchor(s, { Vector3 }) {
        const over = String(s.told.values.get('stand')).startsWith('1'), [x, y, z, az] = over ? [0, 0.55, 0, 0.34] : [0.4, 5.95, -3, 0.5];
        const { x: px, y: py } = s.project(new Vector3(x, y, z)), next = s.project(new Vector3(x + Math.cos(az), y, z - Math.sin(az)));
        return [next.x - px, px, py];
    },
};
