// The belt with the phone, the drum and the snail. Pip stays out of it: the clay would give away where he hides.
export default {
    name: 'frames',
    // The page makes the bars lower where the title needs the room, so nearly every shape of wide window has a height of its own.
    sizes: ['320x568', '412x823', '600x960', '768x1024', '1024x768', '1024x1366', '1112x834', '1180x820', '1280x720', '1366x768', '1440x900', '1512x860', '1536x730', '1920x950', '1920x1080'],
    tall: { box: [-5.1, -4.2, 5.1, 4.4], k: 1.8 },
    wide: { box: [-15.1, -5.6, 10.5, 8.4], k: 1 }, // low and wide windows see a long stretch of the belt
    reach: 14,
    from: [1.2, 0],
    quality: 84,
    grain: 0.8, // on so dark a ground one step of grey shows, and the big phone's face had patches
    lamps: 1500, // on a nearly black ground the edge of every lamp's shadow shows, and more of them are finer
    shade: '#000000',
    look: { mid: 0.23, dark: 0.3, light: 0.8 }, // on a nearly black ground there is no room for shade, so most of the clay is lighter than it
    changes: {
        '/stage/scenes/belt.js': [
            // studio.js then gives the clay this shader too. It keeps the lids of tall blocks from being stretched.
            ['m.onBeforeCompile = (s) => {', 'm.userData.moves = true; m.onBeforeCompile = (s) => {'],
        ],
        '/stage/scenes/frames.js': [
            ['scene.add(pip); stage.hide(pip);', 'scene.add(pip); stage.hide(pip); pip.visible = false;'],
        ],
    },
    // As lay() in frames.js. The anchor is the point the camera looks at. The page gives all of it in `view`; what makes a difference
    // besides the distance is how the machine is turned, and how high a ms is. A belt that stands elsewhere, or that shows the other
    // run, looks like no still.
    fit(told, w) {
        const v = numbers(told('view'));
        const stood = /"pos":([-\d.]+),"shift":(-?\d+),"playing":false/.exec(told('kept') ?? ''); // the scene writes this itself, in its first frame too
        if (v.length < 19 || told('lane') === 'after' || (stood && (+stood[1] !== 34.55 || +stood[2]))) return {};
        const [ex, ey, ez, ax, ay, az, yaw, , , , , zoom, dx, dy, tall, scale] = v, far = Math.hypot(ex - ax, ey - ay, ez - az);
        return { u: tall / 2 / Math.tan(31 * Math.PI / 360) * zoom / far, x: w / 2 + dx, y: tall / 2 + dy, far, view: [4 * yaw, 12 * scale] };
    },
    anchor(s, { Vector3 }) {
        const v = s.told.values.get('view').split(',').map(Number), aim = new Vector3(v[3], v[4], v[5]);
        const half = new Vector3(0.5, 0, 0).applyQuaternion(s.camera.quaternion), o = s.project(aim);
        return [s.project(aim.clone().add(half)).x - s.project(aim.clone().sub(half)).x, o.x, o.y];
    },
};
