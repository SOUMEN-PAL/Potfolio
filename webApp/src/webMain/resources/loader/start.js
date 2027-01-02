/*
 * The loading screen: Pip puts a phone together while the app downloads and starts. This is the part that is on the page before
 * it is first painted: the first frame, and how he leaves. lap.js has all that moves in between, and is worked out after that paint.
 *
 * index.html has a plain screen, #loader, and that stays the one that the app knows: it gets the class "done" when the page is ready.
 * This screen has an element of its own, which goes when Pip has left, however long the app's next frame takes.
 */
(() => {
    // The room, and what fills the window in the end: Pip, who is the colour of the page's first chapter, or with the light off the dark.
    const [ROOM, GROUND] = document.documentElement.classList.contains('night') ? ['#131722', '#111011'] : ['#2347F5', '#FF5A36'];
    const el = (id) => document.getElementById('pl-' + id);

    /** What the browser paints its own bars in: Chrome goes by the tag, Safari by the page. '' for the page's own, see tint() in host.js. */
    function bars(color) {
        document.body.style.background = color;
        document.querySelector('meta[name=theme-color]').content = color || getComputedStyle(document.documentElement).backgroundColor;
    }

    // The phone's back is the black slab here until its picture has come, the parts of the last burst are still flying, and Pip falls:
    // loader.css has their places. The picture doesn't wait for the lap to be worked out, and scene.js keeps it.
    const shape = matchMedia('(orientation: portrait)').matches ? 'tall' : 'wide';
    const back = `<img class="pl-picture" id="pl-first" alt="" decoding="sync" fetchpriority="high" src="loader/${shape}-back.webp" onload="this.parentNode.classList.add('pl-here')">`;
    const slab = (id) => `<div class="pl-layer" id="pl-${id}"><i class="pl-dim"></i><i class="pl-plain"></i>${id === 'back' ? back : ''}</div>`;
    const FIRST_FRAME = `
        <div id="pl-room" aria-hidden="true">
            <i class="pl-ground"></i>
            <div class="pl-kick"><div id="pl-world">
                <div id="pl-floor"><div id="pl-low"><i class="pl-dim"></i></div><div id="pl-high"><i class="pl-dim"></i></div></div>
                <div id="pl-stack">${['back', 'transport', 'protocol', 'domain', 'state', 'glass'].map(slab).join('')}</div>
                <div id="pl-front"></div>
            </div></div>
            <div id="pl-pip"><div id="pl-x"><div id="pl-y"><div id="pl-leap">
                <div id="pl-sq">
                    <div id="pl-feet"><i id="pl-fl"></i><i id="pl-fr"></i></div>
                    <i class="pl-ball"></i>
                    <div id="pl-roll"><div id="pl-look"><div class="pl-eyes" id="pl-eyes"><i></i><i id="pl-wink"></i></div></div></div>
                </div>
                <i class="pl-flood"></i>
                <div class="pl-eyes pl-big"><i></i><i></i></div>
            </div></div></div></div>
        </div>`;

    let lap = null, leaving = false;
    document.documentElement.classList.add('pl-has');   // from now on the plain screen stays out of sight

    /**
     * Covers the page. plain: the element that the app tells when it is ready. The promise is for when everything moves, or never will:
     * the app's start-up should wait for it, or Pip hangs in the air until that is over.
     */
    window.showToysLoader = (plain) => {
        const screen = document.createElement('div');
        screen.id = 'pl-loader';
        screen.setAttribute('role', 'progressbar');     // without a value: busy, for who knows how long
        screen.setAttribute('aria-label', plain.getAttribute('aria-label'));
        screen.innerHTML = FIRST_FRAME;
        plain.after(screen);
        bars(ROOM);

        new MutationObserver((_, ready) => {
            if (!plain.classList.contains('done')) return;
            ready.disconnect();
            requestAnimationFrame(() => {
                try { leave(screen); } catch (e) { console.warn('No exit:', e); screen.remove(); bars(''); }  // whatever happens, the page must show
            });
        }).observe(plain, { attributeFilter: ['class'] });

        const painted = new Promise((then) => {
            if (document.hidden) then(); else requestAnimationFrame(() => setTimeout(then));    // a hidden tab has no frames
        });
        return Promise.all([import('./lap.js'), painted]).then(([it]) => {
            if (leaving) return;
            lap = it;
            return lap.play(el('room'));
        }).catch((e) => {
            console.warn('No lap:', e);
            screen.innerHTML = FIRST_FRAME;     // then he waits where he is
        });
    };

    /** He leaps at the camera, his colour fills the window, he blinks, and the page is there. loader.css has the moves. */
    function leave(screen) {
        const gone = () => { screen.remove(); bars(''); };
        leaving = true;
        lap?.stop();
        bars(GROUND);
        if (matchMedia('(prefers-reduced-motion: reduce)').matches) {
            screen.animate([{ opacity: 1 }, { opacity: 0 }], { duration: 250, fill: 'forwards' }).finished.then(gone, gone);
            return;
        }
        // He stops, and unwinds from whatever he was doing; the phone and the toys play on. All writes first and then all reads: Safari
        // works out every keyframe again at each read after a write.
        const late = performance.now() - document.timeline.currentTime;     // after a long frame he is further on than this thread knows
        const his = el('pip').getAnimations({ subtree: true });
        for (const a of his) { a.currentTime += late; a.pause(); }
        const parts = [el('sq'), ...el('sq').querySelectorAll('[id]')], poses = parts.map((part) => getComputedStyle(part).transform);
        aim();
        addEventListener('resize', aim);
        for (const a of his) if (parts.includes(a.effect.target)) a.cancel();
        const exit = parts.map((part, i) => part.animate(
            [{ transform: poses[i] }, { transform: 'none' }], { duration: 90, easing: 'ease-out', fill: 'forwards' }
        ));
        screen.classList.add('pl-leaving');
        exit.push(...screen.getAnimations({ subtree: true }).filter((a) => a.animationName));
        // Safari would start them at the time its frame began, which may be long ago: during a long frame the whole exit would be over
        // before it showed. Held, they start with the next frame.
        for (const a of exit) a.pause();
        requestAnimationFrame(() => {
            for (const a of exit) a.play();
            screen.left = performance.now();    // stage/scenes/top.js drops the phone in as his eyes shut
        });
        Promise.all(exit.map((a) => a.finished)).then(gone, gone).then(() => removeEventListener('resize', aim));
    }

    /** From where he is to the middle of the window. */
    function aim() {
        const from = el('y').getBoundingClientRect(), near = new DOMMatrix(getComputedStyle(el('pip')).transform).a, { style } = el('leap');
        style.setProperty('--dx', (innerWidth / 2 - from.left) / near + 'px');
        style.setProperty('--dy', (innerHeight / 2 - from.top) / near + 'px');
    }
})();
