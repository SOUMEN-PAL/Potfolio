// The rubber stamp on the card about the first pull request. It lies on its side until somebody sees it, and then it thumps.
export default {
    name: 'notes/stamp',
    sizes: ['412x823', '768x1024', '1024x768', '1280x720', '1440x900', '1920x1080', '2560x1440'],
    tall: { box: [-4.5, -6, 5.5, 3], k: 1.8 },
    wide: { box: [-5.5, -6.5, 6.5, 4.5], k: 1.3 },
    from: [0, 0],
    shade: '#12306b',
    on: 'card',
    // As fit() in notes.js: the anchor is the place on the paper over which the stamp rests. The eye hangs over the card, to the left of
    // the middle and below it, so what stands up leans the more the further away it is from there. On a narrow card it lies another way.
    fit(told, w, h) {
        const [card, mark] = places(told('card')), over = +told('over') || 0, aside = +told('aside') || 0, narrow = +told('narrow') === 1;
        if (!mark) return {};
        const u = mark.w / 5.9, W = w - aside, H = h + over, far = H / u / 0.4987;
        const x = card.x + card.w * (narrow ? 0.56 : 0.85), y = narrow ? card.y + card.h - 1.7 * u : card.y + card.h * 0.57;
        return { u, x, y, far, view: [4 * (x - aside - W / 2) / u / far, 4 * (y + over - H / 2) / u / far, +narrow] };
    },
};
