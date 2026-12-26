// The staff badge on its peg, its first side to the front. One that is to show the other side turns over once it is painted, see `fresh` in apps.js.
export default {
    name: 'apps/badge',
    sizes: ['412x823', '1440x900'],
    tall: { box: [-2.2, -0.9, 2.6, 5.6], k: 1.8 },
    wide: { box: [-2.3, -1, 2.9, 6.2], k: 1.3 },
    from: [0, 0.1],
    shade: '#0A1670',
    look: { mid: 0.31 }, // its large flat faces look away from one of the lamps, and would melt into the ground
    // "unit,x,y,lanyard,middle": x and y are where the peg is. A page under 1000 px has a shorter lanyard, and with it the phone's still.
    fit(told, w, h) {
        const [u, x, y, strap] = numbers(told('frame'));
        return { u, x, y, far: h / u, narrow: strap < 1.6 };
    },
};
