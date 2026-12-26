// The card reader, with the card beside it and nothing paid yet.
export default {
    name: 'apps/reader',
    sizes: ['412x823', '1440x900'],
    tall: { box: [-2.9, -2.2, 3, 3], k: 1.8 },
    wide: { box: [-3.4, -2.4, 3.6, 3.2], k: 1.3 },
    from: [0, -0.3],
    shade: '#0A1670',
    look: { mid: 0.35 }, // its large flat faces look away from one of the lamps, and would melt into the ground
    // "unit,x,y": the anchor is the point the camera looks at. In a small window the card lies closer to the reader.
    fit(told, w, h) {
        const [u, x, y] = numbers(told('frame'));
        return { u, x, y, far: h / u, narrow: +told('close') === 1 };
    },
};
