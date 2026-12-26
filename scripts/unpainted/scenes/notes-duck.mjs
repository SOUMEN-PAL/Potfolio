// The rubber duck who is asked, on her blue field.
export default {
    name: 'notes/duck',
    sizes: ['412x823', '1024x768', '1440x900', '2560x1440'],
    // On a phone no white words lie on her, so she may be lighter there, and nothing of her melts into the blue.
    tall: { box: [-3.4, -3.6, 3.4, 3.6], k: 1.8, look: { mid: 0.34, light: 0.8 } },
    // Her window begins 2.9 to her left. Her shadow has to end before that, or it would be cut off along a line.
    wide: { box: [-2.8, -3.6, 4, 3.6], k: 1.3 },
    from: [0, 0],
    shade: '#06103F',
    on: 'field',
    dim: 0.4,
    look: { light: 0.75 },
    // As fit() in notes.js. The picture may start above its window, by `over`. In a narrow window she is seen from another side.
    fit(told, w, tall) {
        const over = +told('over') || 0, h = tall + over;
        if (!told('words')) return {};
        if (innerWidth <= 860) {
            const unit = Math.min((h - 44) / 5.35, w / 4.2), far = h / unit, d = far / 0.49866, up = 0.145 * h / (h - 44) - 0.2, u = unit * d / (d - up * 0.19867);
            return { u, x: w / 2 - 0.12 * u, y: h / 2 - over - up * 0.98007 * u, far, view: [1, 0] };
        }
        const u = h / 5.5, x = w - innerWidth / 4 + u * (0.22 + 0.26 * clamp((1440 - innerWidth) / 340));
        return { u, x, y: h / 2 - over, far: 5.5, view: [0, 0.13 * (w / 2 - x) / u] };
    },
    anchor(s, { Vector3 }) {
        const { x, y } = s.project(new Vector3(0, 2.08, 0));
        return [s.project(new Vector3(1, 2.08, 0)).x - x, x, y];
    },
};
