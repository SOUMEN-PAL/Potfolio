// The shop counter with the three phones on its belt.
export default {
    name: 'shelf',
    sizes: [
        '412x823', '734x300', '768x1024', '820x1180', '823x412', '932x360', '1024x768', '1180x820', '1280x720', '1280x800', '1366x768', '1440x789', '1440x900', '1470x840',
        '1512x860', '1680x1050', '1728x1000', '1920x1080', '2560x1440', '1920x950',
    ],
    tall: { box: [-2.4, -3.6, 2.4, 1.2], k: 1.8 },
    wide: { box: [-7.4, -4, 7.4, 2.6], k: 1.3 }, // a phone on its side sees both ends of the tray
    from: [0, -0.4],
    shade: '#8a1c45',
    // "tall,face,unit,front". What moves its parts against each other is how high the front is, and how far to the side the ticket stands.
    fit(told, w) {
        const [tall, y, u, front] = numbers(told('stand')), ticket = told('ticket');
        const aside = ticket ? (numbers(ticket)[0] - w / 2) / u : 0;
        return { u, x: w / 2, y, far: tall / u, view: [0.3 * Math.log(front / u || 1), 0.5 * aside], narrow: w < 700 };
    },
};
