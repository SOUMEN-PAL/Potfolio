// The phone with the EV app, and the cat and the car round it.
export default {
    name: 'apps',
    sizes: ['412x823', '1024x768', '1440x900'],
    tall: { box: [-4.8, -4.4, 4.8, 5.4], k: 1.8 },
    wide: { box: [-6.6, -4.6, 6.6, 5.4], k: 1.3 },
    from: [0, 0.2],
    shade: '#0A1670',
    // "unit,x,y": the page has worked it out
    fit(told, w, h) {
        const [u, x, y] = numbers(told('frame'));
        return { u, x, y, far: h / u };
    },
};
