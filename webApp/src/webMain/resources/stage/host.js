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
    // By name: { name, ground, window, words, panels, values, hear, last, box }. The engine reads the ground, the window and the values.
    const scenes = new Map();
    const files = ['kit', 'state', 'three/three.module.min', 'three/three.core.min', 'three/RoundedBoxGeometry', 'three/SVGLoader', 'three/BufferGeometryUtils'];
    const base = document.currentScript.src;
    // Ad blockers stop any file whose name says beacon.
    const named = { beacon: 'lighthouse' };
    const fetched = new Set();
    /*
     * The wide face's own line height, in ems. Lines set closer than that overlap: CSS lets the first one stick out of the top
     * of its box, and Compose makes the box taller instead, by half the difference above and below. The words go where Compose
     * puts them.
     */
    const FULL_LINE = 1.3;
    let grounds = null;
    let tinted = '';
    let due = false;      // an apply() is on its way
    let said = [];        // what the scenes said since the last flush()
    let engine = null;
    let loading = null;
    let visit = 0;        // goes up with every open() and close(), so what an earlier one started knows it is late
    let onStatus = null;
    let ahead = false;    // prepare() is at work or done, and the page isn't there yet
    const early = new Map();    // how far the scenes got meanwhile

    function scene(name) {
        let s = scenes.get(name);
        if (!s) {
            s = { name, ground: null, window: null, words: new Map(), panels: new Map(), values: new Map(), hear: new Set(), last: new Map(), box: null };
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
        engine?.wake();
    }

    /**
     * A phone's browser paints its own bars, over and under the page, in one colour: that of the chapter in the middle of the window,
     * or the opening's. While the loading screen is there they are in its colour, and it sets the tag itself when it goes.
     */
    function tint(color = '') {
        if (color === tinted) return;
        tinted = color;
        document.documentElement.style.background = color;
        if (!document.body.style.background) document.querySelector('meta[name=theme-color]').content = color || '#FF5A36';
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
    function fetchAhead(script) {
        if (fetched.has(script)) return;
        fetched.add(script);
        const link = document.createElement('link');
        link.rel = 'modulepreload';
        link.href = new URL(script + '.js', base).href;
        document.head.append(link);
    }

    /** All of the engine's files at once, and the scenes on screen, not one after another as each asks for the next. */
    function hurry() {
        files.forEach(fetchAhead);
        for (const s of scenes.values()) if (s.window && s.window.y < innerHeight) fetchAhead(file(s.name));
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
            for (const [name, value] of early) listener(name, value);
            window.__ready = early.size > 0;
            early.clear();
            return;
        }
        close();
        onStatus = listener;
        changed();
        begin();
    }

    /**
     * Whoever opens the page at its top sees a loading screen until the opening's phone stands. Most of that time the browser only
     * waits for the app to arrive, so the phone is built then, for a window as large as the browser's. The page says later where
     * everything really is, and nothing is drawn before that.
     */
    function prepare() {
        if (location.hash || keptPlace() > 0) return;
        const top = scene('top');
        top.window = { x: 0, y: 0, w: innerWidth, h: innerHeight };
        top.values.set('pull', 60);    // as the page begins, see PhoneState in Opening.kt
        ahead = true;
        begin();
    }

    /** How far down the page starts when it is reloaded or come back to, as in Address.web.kt. */
    function keptPlace() {
        try {
            const came = performance.getEntriesByType('navigation')[0].type;
            return came === 'reload' || came === 'back_forward' ? +sessionStorage.getItem('toy-place#') : 0;
        } catch { return 0; }
    }

    function begin() {
        const mine = ++visit;
        const status = (name, value) => {
            if (mine !== visit) return;
            if (ahead) return void early.set(name, value);
            window.__ready = true; // for the scripts that take pictures of the page
            onStatus?.(name, value);
        };
        const forget = (name) => scenes.get(name)?.last.clear();
        load().then(({ start }) => {
            if (mine !== visit) return;
            engine = start({ root, scenes, emit, status, forget, file, fetchAhead, held: () => ahead });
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
    window.__stats = () => engine?.stats() ?? null;
    prepare();
})();
