// The opening: the phone in its layers. The seven small toys round it are not in the clay, for they stand by the page's words, each by itself.
export default {
    name: 'top',
    sizes: ['360x740', '390x664', '390x844', '412x823', '430x932', '768x1024', '820x1180', '1024x768', '1180x820', '1280x720', '1440x900', '1920x1080', '2560x1440', '844x390', '1024x1366'],
    look: { mid: 0.4, dark: 0.24 },
    still: true,
    tall: { box: [-1.8, -1.7, 1.8, 1.8], k: 1.8 },
    wide: { box: [-1.8, -1.7, 1.8, 1.8], k: 1.3 },
    from: [0, -0.6],
    shade: '#7E1C05',
    changes: {
        '/stage/scenes/top.js': [['x.g.visible = e > 0.01 && into < 0.98;', 'x.g.visible = false;'],
            // While it is photographed the page's words reach only stage.get(), so each frame asks again.
            ['if (stale) { stale = false;', '{']],
    },
    // As layout(), placeNarrow() and the end of onFrame in top.js, with the slider where the page begins, at 60. The anchor is the middle of
    // the phone, the unit its width. top: where the chapter begins in the browser window. Once the phone begins to turn no clay is like it.
    fit(told, w, h, top) {
        const mids = numbers(told('mids')), narrow = +told('narrow') === 1, low = +told('sideways') || 0, p = -top / Math.max(1, mids[0] - h / 2);
        if (mids.length < 2 || !(p <= (narrow ? 0.3 : 0.12))) return {};
        let u, x, y, far;
        if (narrow) {
            const px = 2 * 9.4 * Math.tan(Math.PI / 12) / h, step = h / 2 - (70 + +told('captionTop')) / 2;
            u = Math.min(w * 0.573, 460); far = 9.4 / u / px; x = w / 2 + 0.16 / px;
            y = h / 2 - step + Math.log1p(Math.exp((step - (h / 2 - +told('wordsBottom') - 1.25 * u) + top) / 36)) * 36;
        } else {
            const across = Math.max(0, w - 1440) * 0.15, seen = Math.max(w / h, Math.min(1.7, 1.33 + ((+told('headlineRight') - across) / w - 0.492) * 4.4));
            const back = seen * h / w, one = h / (2 * 9.4 * back * Math.tan(Math.PI * 14 / 180)), k = 1.62 - low * 0.27;
            u = one * k; far = 9.4 * back / k; x = w / 2 + across + lerp(1, 2.02, clamp((seen - 1.1) / 0.6)) * one; y = h / 2 + (0.16 + low * 0.22) * one;
        }
        // In a window that is wide and low for its narrow layout the phone is seen from so near that no still fits.
        if (far < 3.6) return {};
        return { u, x, y, far, view: [4 * (x - w / 2) / u / far, 4 * (y - h / 2) / u / far, +narrow], whole: narrow };
    },
    // The phone's group is the first thing that top.js puts into its scene.
    anchor(s, { Vector3 }) {
        s.scene.updateMatrixWorld();
        const turn = s.scene.children.find((o) => o.isGroup), a = s.project(turn.getWorldPosition(new Vector3())), { x, y } = a, b = s.project(turn.getWorldPosition(new Vector3()).add(new Vector3(turn.scale.x, 0, 0)));
        return [b.x - x, x, y];
    },
};
