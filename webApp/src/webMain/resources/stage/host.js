/*
 * The 3D behind the page. Compose draws the page on its own canvas (#app) with windows cut in it; this looks after what shows
 * through them, in #stage underneath: a coloured ground per chapter with the words that stand on it, one three.js canvas over
 * all of them (engine.js), and the name tags over that. Stage.kt and Stage.web.kt are the other side of window.toyStage.
 *
 * It is a small script that loads before the app, so nothing the app says is lost: everything told is kept here, and three.js
 * and the scenes are only fetched on open(), but for the opening's: see prepare(). Places are in CSS px from the browser
 * window's top left corner.
 *
 * A scene is named after its chapter: "pair" is the default export of scenes/pair.js. A chapter with more windows has a scene
 * for each, and "pair/notes" is the export called notes of the same file. They share the chapter's ground, words and panels.
 */
(() => {
    const root = document.getElementById('stage');
    // By name: { name, ground, window, words, panels, values, hear, last, box, night }. The engine reads the ground, the window and the values.
    const scenes = new Map();
    /** Whether the visitor left the light off the last time, see Night.web.kt. Until the page says how it is in a chapter, it is so there. */
    const kept = () => document.documentElement.classList.contains('night');
    const files = ['kit', 'state', 'three/three.module.min', 'three/RoundedBoxGeometry', 'three/SVGLoader', 'three/BufferGeometryUtils'];
    const base = document.currentScript.src;
    // Ad blockers stop any file whose name says beacon.
    const named = { beacon: 'lighthouse' };
    const fetched = new Set();
    // What a chapter's script imports itself, and the scripts that import those. The browser only finds out about each when it has the
    // one before, a trip to the server every time. One that is missing here just comes that much later.
    const needs = {
        pair: ['pair-wires'],
        apps: [
            'cat', 'cat-shape', 'car', 'car-shape', 'cable', '../moulded', '../clay',
            'badge', 'badge-shape', 'lanyard', 'hook-shape', 'weave', 'skins', 'skins-map', 'metal-paper', 'metal-paper-maps',
        ],
        beacon: ['gull', 'gull-shape', 'cloud', 'cloud-shape', 'pond', '../clay'],
        frames: ['belt', 'belt-grain', '../moulded'],
        shelf: ['shelf-front', 'shelf-letters', 'carrot', 'carrot-shape', '../clay'],
        story: ['robot', 'robot-shape', '../moulded', '../clay'],
        notes: ['duck', 'duck-shape', 'paper', 'paper-shape', '../clay'],
        contact: ['duck', 'duck-shape', 'car', 'car-shape', 'paper', 'paper-shape', 'cloud', 'cloud-shape', '../clay', 'contact-piles'],
    };
    // The addresses that aren't a chapter's own name, and the chapter where each leads: see toyPlace() in ToyAddresses.kt.
    const elsewhere = new Map(Object.entries({
        prologue: 'top', 'under-the-ui': 'beacon', 'writing-it-down': 'notes', practice: 'notes',
        'hello-world': 'story', learning: 'story', 'first-pr': 'story', zynetic: 'story', now: 'story',
    }));
    const chapters = ['top', 'pair', 'apps', 'beacon', 'frames', 'shelf', 'story', 'modules', 'notes', 'contact'];
    // The scenes that can be told everything late, and so be built before the page is there. The others are built from what it says.
    const late = ['top', 'pair', 'beacon', 'story', 'contact'];
    /*
     * The wide face's own line height, in ems. Lines set closer than that overlap: CSS lets the first one stick out of the top
     * of its box, and Compose makes the box taller instead, by half the difference above and below. The words go where Compose
     * puts them.
     */
    const FULL_LINE = 1.3;
    /** In ms, how long the page is there without the opening before clay is fetched for it. A start as usual never gets there. */
    const LATE = 900;
    let grounds = null;
    let tinted = '', wanted = '';
    let held = '';        // the colour of the browser's own bars while the light goes, see lights/lights.js
    let due = false;      // an apply() is on its way
    let said = [];        // what the scenes said since the last flush()
    let engine = null;
    let loading = null;
    let visit = 0;        // goes up with every open() and close(), so what an earlier one started knows it is late
    let onStatus = null;
    let ahead = false;    // prepare() is at work or done, and the page isn't there yet
    const early = new Map();    // how far the scenes got meanwhile
    let aim = '';         // the chapter that the page is about to be at, though it isn't there yet
    let aimed = 0;        // since when, on the clock of performance.now()
    let clays = null, moulding = null;    // what stands in for the scenes that aren't there, see unpainted.js
    const how = new Map();      // how far each scene is, for them

    function scene(name) {
        let s = scenes.get(name);
        if (!s) {
            s = { name, ground: null, window: null, words: new Map(), panels: new Map(), values: new Map(), hear: new Set(), last: new Map(), box: null, night: kept() };
            scenes.set(name, s);
        }
        return s;
    }

    /** Once the caller is done, and still in the same frame. The page tells several things in a row, so they go in together. */
    function changed() {
        if (due) return;
        due = true;
        queueMicrotask(apply);
    }

    function apply() {
        due = false;
        const chapters = [...scenes.values()].filter((s) => s.ground).sort((a, b) => a.ground.y - b.ground.y);
        const goal = scenes.get(aim)?.ground;
        if (goal && goal.y <= innerHeight / 2 && goal.y + goal.h > innerHeight / 2) aim = '';    // it is there
        if (chapters.length && !grounds) {
            grounds = element('grounds');
            root.prepend(grounds);
        }
        chapters.forEach((s, i) => {
            s.box ??= grounds.appendChild(element('ground'));
            const g = s.ground;
            style(s.box, `transform:translate(${g.x}px,${g.y}px);width:${g.w}px;height:${g.h}px;z-index:${i};` +
                `background:${g.color};border-radius:${g.corner}px ${g.corner}px 0 0`);
            for (const p of s.panels.values()) {
                p.box ??= s.box.appendChild(element('panel'));
                style(p.box, `transform:translate(${round(p.x - g.x)}px,${round(p.y - g.y)}px);width:${round(p.w)}px;` +
                    `height:${round(p.h)}px;background:${p.color};border-radius:${p.corner}px`);
            }
            for (const w of s.words.values()) {
                w.box ??= s.box.appendChild(element('words'));
                const spare = Math.max(0, FULL_LINE - w.lineHeight) / 2 * w.size;
                if (w.box.textContent !== w.text) w.box.textContent = w.text;
                style(w.box, `transform:translate(${round(w.x - g.x)}px,${round(w.y - g.y + spare)}px);color:${w.color};` +
                    `font-size:${w.size}px;line-height:${w.lineHeight};letter-spacing:${w.tracking}em`);
            }
        });
        tint(chapters.filter((s) => s.ground.y <= innerHeight / 2).pop()?.ground.color);
        clays?.place();
        engine?.wake();
    }

    /**
     * A phone's browser paints its own bars, over and under the page, in one colour: that of the chapter in the middle of the window,
     * or the opening's. While the loading screen is there they are in its colour, and it sets the tag itself when it goes.
     */
    function tint(color = '') {
        wanted = color;
        const now = color && held ? held : color;
        if (now === tinted) return;
        tinted = now;
        document.documentElement.style.background = now;
        if (!document.body.style.background) document.querySelector('meta[name=theme-color]').content = now || (kept() ? '#111011' : '#FF5A36');
    }

    /** They stay in this colour, whatever the chapter's is, until this is called with ''. */
    function hold(color) {
        held = color;
        tint(wanted);
    }

    function element(name) {
        const e = document.createElement('div');
        e.className = name;
        return e;
    }

    function style(e, css) {
        if (e.told !== css) e.style.cssText = e.told = css;
    }

    const round = (px) => +px.toFixed(3);

    function unground(s) {
        s.box?.remove();
        s.box = null;
        for (const thing of [...s.words.values(), ...s.panels.values()]) thing.box = null;
    }

    /** [state] is for how something is, not what happened: told only when it changes, and again to a new listener. */
    function emit(name, key, value, state) {
        const last = scene(name).last;
        if (state) {
            if (last.get(key) === value) return;
            last.set(key, value);
        }
        // Not in the middle of a frame or of what the page is doing.
        if (!said.length) queueMicrotask(flush);
        said.push([name, key, value]);
    }

    /** An [only] listener is a new one, who is told what the others know already. */
    function flush() {
        if (ahead) return;    // the page hears it when it opens the stage
        const now = said;
        said = [];
        for (const [name, key, value, only] of now) {
            const hear = scenes.get(name)?.hear ?? [];
            for (const f of [...hear]) if (!only || only === f) f(key, String(value));
        }
    }

    const chapterOf = (name) => name.split('/')[0];

    /** The script that a scene is in, from this folder. */
    function file(name) {
        const chapter = chapterOf(name);
        return `scenes/${named[chapter] ?? chapter}`;
    }

    /** Has the browser get a script before it is asked for. A failure counts for nothing here. */
    function fetchAhead(script, low) {
        if (fetched.has(script)) return;
        fetched.add(script);
        const link = document.createElement('link');
        link.rel = 'modulepreload';
        link.href = new URL(script + '.js', base).href;
        if (low) link.fetchPriority = 'low';
        document.head.append(link);
    }

    /** The script of a chapter, and all that it needs. [low]: after everything that is needed now. */
    function fetchChapter(name, low = ahead) {
        fetchAhead(file(name), low);
        for (const script of needs[chapterOf(name)] ?? []) fetchAhead(new URL(script, 'http://x/scenes/').pathname.slice(1), low);
    }

    /** All of the engine's files at once, and the scenes on screen, not one after another as each asks for the next. */
    function hurry() {
        for (const script of files) fetchAhead(script, ahead);    // the app itself goes first
        if (aim) fetchChapter(aim);
        for (const s of scenes.values()) if (s.window && s.window.y < innerHeight && !aim) fetchChapter(s.name);
    }

    /** The chapter that an address leads to, or ''. */
    function chapterAt(address) {
        if (chapters.includes(address)) return address;
        return address.startsWith('story-') ? 'story' : elsewhere.get(address) ?? '';
    }

    /** The page is about to go to a chapter, so that is what gets built next, and nothing of what it only passes. */
    function aimAt(name) {
        aim = name;
        aimed = performance.now();
        if (!name) return;
        if (engine || loading) {
            fetchChapter(name);
            mould();
            clays?.soon(name);
        }
        changed();
    }

    /**
     * Fetches the clay that stands in for a scene until it is there. A link to a chapter may need it as soon as the loading screen
     * goes, and a jump by the menu as soon as it begins. Else it lets the opening go first.
     */
    function mould() {
        if (moulding) return;
        const mine = visit;
        for (const script of ['unpainted', 'mix', 'paint']) fetchAhead(script, ahead);
        moulding = import('./unpainted.js').then(({ unpainted }) => {
            if (mine !== visit) return;
            clays = unpainted({ scenes, covered, going, reduced: matchMedia('(prefers-reduced-motion: reduce)').matches });
            for (const [name, value] of how) clays.status(name, value);
            if (aim) clays.soon(aim);
            clays.place();
        }).catch(() => {});    // without it a place is empty until its scene is there
    }

    /** What has become of a scene. Once the one that the visitor came for is there, the stills for the others are fetched. */
    function tellClays(name, value) {
        how.set(name, value);
        clays?.status(name, value);
        if (value !== 'ready' || ahead || clays?.early) return;
        const mine = visit, idle = window.requestIdleCallback ?? ((f) => setTimeout(f, 500));
        idle(() => {
            if (mine !== visit) return;    // closed meanwhile
            mould();
            moulding.then(() => clays?.ahead());
        }, { timeout: 3000 });
    }

    /** The loading screen is over the page: the class is how the app ends it, see hideHtmlLoader(). */
    const covered = () => !!document.querySelector('#loader:not(.done)');

    /**
     * The chapter that the page is on its way to, or ''. It may never get there, if somebody stops it or the window has another shape
     * than when it was left, so this is only believed for as long as the longest way takes. Behind the loading screen it hasn't begun.
     */
    function going() {
        if (aim && covered()) aimed = performance.now();
        if (aim && performance.now() - aimed > 2500) aim = '';
        return aim;
    }

    /** Asks once more, by another name, since browsers remember that a script failed. */
    function load() {
        hurry();
        loading ??= import('./engine.js')
            .catch(() => new Promise((r) => setTimeout(r, 1200)).then(() => import('./engine.js?again')))
            .catch((e) => { loading = null; throw e; });
        return loading;
    }

    function open(listener) {
        if (ahead) {
            ahead = false;
            onStatus = listener;
            changed();
            queueMicrotask(flush);
            for (const [name, value] of early) {
                tellClays(name, value);
                listener(name, value);
            }
            window.__ready = early.size > 0;
            early.clear();
            setTimeout(standIn, LATE, visit);
            return;
        }
        close();
        onStatus = listener;
        changed();
        begin();
        standIn(visit);
    }

    /** Clay and the paint for it, if nothing of the 3D is there yet. The opening comes without either, unless its file hangs or the phone is very slow. */
    function standIn(mine) {
        if (mine !== visit || [...how.values()].some((value) => value !== 'loading')) return;
        mould();
        loading?.then(() => { if (mine === visit) engine?.paint(); }, () => {});
    }

    /**
     * Whoever opens the page at its top sees a loading screen until the opening's phone stands. Most of that time the browser only
     * waits for the app to arrive, so the phone is built then, for a window as large as the browser's. The page says later where
     * everything really is, and nothing is drawn before that.
     */
    function prepare() {
        const kept = keptPlace(), there = kept > 0 ? keptChapter() : (kept < 0 && chapterAt(location.hash.slice(1))) || 'top';
        ahead = true;
        // Who comes to another place finds that built, not the opening.
        if (there && there !== 'top') aimAt(there);
        if (late.includes(there)) scene(there).window = { x: 0, y: 0, w: innerWidth, h: innerHeight };
        if (there === 'top') scene('top').values.set('pull', 60);    // as the page begins, see PhoneState in Opening.kt
        begin();
    }

    /** How far down the page starts when it is reloaded or come back to, as in Address.web.kt. -1 if its address says it. */
    function keptPlace() {
        try {
            const came = performance.getEntriesByType('navigation')[0].type, y = sessionStorage.getItem('toy-place' + (location.hash || '#'));
            if (y !== null && (came === 'reload' || came === 'back_forward')) return +y;
        } catch { /* Nothing may be stored here. */ }
        return -1;
    }

    /** The chapter that this place is in. It is kept beside it, for the page knows its own height only when it is laid out. */
    function keptChapter() {
        try { return sessionStorage.getItem('toy-chapter') ?? ''; } catch { return ''; }
    }

    function keepChapter() {
        const s = [...scenes.values()].reverse().find((s) => s.ground && s.ground.y <= innerHeight / 2 && s.ground.y + s.ground.h > innerHeight / 2);
        try { if (s) sessionStorage.setItem('toy-chapter', s.name); } catch { /* As above. */ }
    }
    addEventListener('pagehide', keepChapter);
    document.addEventListener('visibilitychange', () => { if (document.hidden) keepChapter(); });

    // The menu, a key and the browser's Back all change the address, and the page glides there for up to a second and a half.
    addEventListener('hashchange', () => aimAt(chapterAt(location.hash.slice(1))));
    // Who takes hold of the page meanwhile is going somewhere else. Behind the loading screen there is nothing to take hold of.
    for (const act of ['wheel', 'touchmove']) addEventListener(act, () => { if (aim && !covered()) aim = ''; }, { passive: true, capture: true });

    function begin() {
        const mine = ++visit;
        const status = (name, value) => {
            if (mine !== visit) return;
            if (ahead) return void early.set(name, value);
            window.__ready = true; // for the scripts that take pictures of the page
            tellClays(name, value);
            onStatus?.(name, value);
        };
        const forget = (name) => scenes.get(name)?.last.clear();
        if (aim) mould();
        load().then(({ start }) => {
            if (mine !== visit) return;
            engine = start({ root, scenes, emit, status, forget, file, fetchChapter, going, covered, hold, held: () => ahead, night: (chapter) => scene(chapter).night, clay: (name) => clays?.take(name) });
            if (!engine) throw new Error('no WebGL');
        }).catch((e) => {
            if (mine !== visit) return;
            console.info('3D is off.', e);
            status('', 'off');
        });
    }

    /** What the page has told stays, for the next open(). */
    function close() {
        visit++;
        ahead = false;
        early.clear();
        onStatus = null;
        engine?.close();
        engine = null;
        clays?.close();
        clays = moulding = null;
        how.clear();
        said = [];
        for (const s of scenes.values()) {
            s.last.clear();
            unground(s);
        }
        grounds?.remove();
        grounds = null;
        tint();
    }

    /*
     * Compose doesn't hold on to the mouse, so a button let go outside the window was never let go for it: the phone stayed in
     * a hand that was gone. Held, its canvas hears the rest of every drag, wherever it ends.
     */
    addEventListener('pointerdown', (e) => {
        const at = e.composedPath()[0];
        if ((engine || loading) && e.pointerType === 'mouse' && at instanceof HTMLCanvasElement) at.setPointerCapture(e.pointerId);
    }, true);

    window.toyStage = {
        open,
        close,
        ground(name, x, y, w, h, color, corner) {
            scene(name).ground = { x, y, w, h, color, corner };
            changed();
        },
        window(name, x, y, w, h) {
            scene(name).window = { x, y, w, h };
            changed();
        },
        /** Words on the ground of the scene's chapter, under the 3D. A key is one text in the whole chapter. */
        words(name, key, text, x, y, color, size, lineHeight, tracking) {
            const words = scene(chapterOf(name)).words;
            const box = words.get(key)?.box ?? null;
            if (text) {
                words.set(key, { text, x, y, color, size, lineHeight, tracking, box });
            } else {
                box?.remove();
                words.delete(key);
            }
            changed();
        },
        /** A flat box on that ground, under the words. A colour of '' takes it away. */
        panel(name, key, x, y, w, h, color, corner) {
            const panels = scene(chapterOf(name)).panels;
            const box = panels.get(key)?.box ?? null;
            if (color) {
                panels.set(key, { x, y, w, h, color, corner, box });
            } else {
                box?.remove();
                panels.delete(key);
            }
            changed();
        },
        /**
         * The chapter's places, words and panels go, and those of all its scenes. What was set stays: when a new layout
         * replaces the chapter, the new one may have been told things already, and state that didn't change isn't told again.
         */
        remove(chapter) {
            for (const s of scenes.values()) {
                if (chapterOf(s.name) !== chapter) continue;
                unground(s);
                s.words.clear();
                s.panels.clear();
                s.ground = s.window = null;
                engine?.drop(s.name);
            }
            changed();
        },
        set(name, key, value) {
            const { values } = scene(name), same = values.get(key) === value;
            values.set(key, value);
            // Before the page is there this is how it begins, and nobody has done anything.
            if (!ahead || !same) engine?.set(name, key, value);
            changed();
        },
        /** Whether the light is off in a chapter. Without 3D there is no cord, and it never is. */
        night(chapter, on) {
            const s = scene(chapter);
            if (s.night === on) return;
            s.night = on;
            engine?.night(chapter, on);
            changed();
        },
        /** The page is about to go to this chapter. It says so when its address doesn't: see hashchange above. */
        aim: aimAt,
        pointer(name, act, x, y, touch) {
            engine?.point(name, act, x, y, touch);
        },
        /** As many as like may listen to a scene. Returns what stops this one. */
        listen(name, hear) {
            const s = scene(name);
            s.hear.add(hear);
            if (s.last.size && !said.length) queueMicrotask(flush);
            for (const [key, value] of s.last) said.push([name, key, value, hear]);
            return () => s.hear.delete(hear);
        },
    };
    // For measuring by hand, in the console.
    window.__stats = () => (engine ? { ...engine.stats(), clay: clays?.weight() } : null);
    prepare();
})();
