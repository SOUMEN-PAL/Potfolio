// The typewriter on its desk, with the sheets, the balls and the bin, before anybody has typed.
export default {
    name: 'notes',
    sizes: ['360x740', '375x667', '390x844', '412x823', '768x1024', '1024x768', '1280x720', '1366x768', '1440x900', '1536x864', '1600x900', '1728x1000', '1920x1080', '2560x1300'],
    tall: { box: [-4.6, -5.4, 5, 7], k: 1.8 },
    wide: { box: [-7.8, -5.8, 6, 9.2], k: 1.3 },
    from: [0, 0],
    shade: '#39405a',
    // The ground is white, and nothing can be lighter than it: nearly all of the clay is darker.
    look: { mid: 0.75 },
    // As fit() in notes.js: the picture is the top right of its window, and the top of the paper stays right under the window's own top.
    // The eye goes up and down for that, lift. In a wider picture the pile, the bin and Pip's nook lie elsewhere.
    // Once a sheet has been typed the scene keeps its desk, and begins with that sheet standing in the machine: then there is no clay.
    fit(told, wide, tall) {
        if (!told('frame') || told('desk')) return {};
        const [left, below, head] = numbers(told('frame')), w = wide - left, h = tall - below, broad = w / h > 0.66;
        const unit = Math.min(h / 11.5, w / (broad ? 7.9 : 7.75)), far = h / unit, d = far / 0.49866, m = far / 2 - head / unit;
        const lift = 6.35 - (m * (d + 1.63783) - 0.69246 * d) / (0.92106 * d + 0.38942 * m), u = unit * d / (d - (2.1 - lift) * 0.38942);
        return { u, x: left + w / 2 + 0.05 * u, y: h / 2 - (2.1 - lift) * 0.92106 * u, far, view: [+(left > 0), +broad, 0.25 * lift] };
    },
    anchor(s, { Vector3 }) {
        const { x, y } = s.project(new Vector3(0, 2.1, 0));
        return [s.project(new Vector3(1, 2.1, 0)).x - x, x, y];
    },
};
