// The lighthouse in its tray of sea, with the phones afloat, and its cable. The clouds stay away: they hang from the page's words.
export default {
    name: 'beacon',
    sizes: ['412x823', '768x1024', '820x1180', '1024x1366', '1024x768', '1100x800', '1440x789', '1440x900', '1920x1080'],
    tall: { box: [-6.6, -7.2, 6.6, 4.2], k: 1.8 },
    wide: { box: [-8.8, -7.4, 7.5, 4.6], k: 1.3 }, // on the left as far as the cable goes, or its end would show beside the control box
    from: [0.1, -3],
    shade: '#7A4A00',
    changes: {
        '/stage/scenes/lighthouse.js': [
            // The waves are made in the water's shader, which the clay doesn't have.
            ['pos.push(Math.sin(a) * r, y, Math.cos(a) * r);', 'pos.push(Math.sin(a) * r, y + wave(Math.sin(a) * r, Math.cos(a) * r, 0), Math.cos(a) * r);'],
            ['c.scale.set(s, s, s * 0.8); scene.add(c); return c; });', 'c.scale.set(s, s, s * 0.8); c.visible = false; scene.add(c); return c; });'],
        ],
    },
    // As fit() in lighthouse.js. The anchor is the middle of the sea. view: how far to the right the control box pushes the plug, from
    // where the cable comes, and whether the box is under the sea. In a wide window the plug mostly stays where it is, and the box hides the rest.
    fit(told, w, h) {
        const foot = +told('foot'), [word] = places(told('word')), [box] = places(told('box')), small = w <= 560;
        if (!foot || !word || !box) return {};
        if (+told('stacked')) {
            const u = Math.min(w / (small ? 8.4 : 10.2), (foot - 78) / 9.52);
            return { u, x: w * 0.5, y: foot - 2.9 * u, far: h / u, view: small ? [0, 0, 1] : [0.2 * Math.max(-6, 1.2 - w / 2 / u), 0, 1], narrow: small };
        }
        const wrap = Math.min(w, 1400), left = (w - wrap) / 2, gap = word.x + word.w * 0.735, end = box.x + box.w;
        let u, y;
        const rise = (size) => {
            u = size;
            y = foot - 2.95 * u;
            y -= clamp(y - 6.62 * u - (word.y + word.h * 0.3), 0, 140);
            return clamp((y - 6.62 * u - word.y - word.h * 0.12) / (word.h * 0.18));
        };
        const most = Math.min(wrap * 0.0595, foot * 0.0945, (w - end - 22) / (5.75 + 4.72));
        let low = rise(most);
        if (low < 1) low = rise(Math.min(most, (w - 4 - gap) / 5.75));
        const x = clamp(lerp(gap, left + wrap * 0.7, low), end + 10 + 4.72 * u, w - 4 - 5.75 * u);
        return { u, x, y, far: h / u, view: [0.2 * Math.max(-6, (end + 18 - x) / u), 0.03 * (end - 90 - x) / u, 0], narrow: small };
    },
    anchor(s, { Vector3 }) {
        s.scene.updateMatrixWorld();
        const at = (x) => s.project(new Vector3(x, 0, 0)), o = at(0);
        return [at(0.5).x - at(-0.5).x, o.x, o.y];
    },
};
