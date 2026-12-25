@file:OptIn(ExperimentalWasmJsInterop::class)

package com.devbot.potfolio.toys

internal actual fun correctElements(chapters: String, opening: String, links: String): Boolean =
    correctElementsJs(chapters, opening, links)

// Compose 1.13 gives headings no level, whatever scrolls an orientation, a chosen button "selected", a list no items, and what
// holds tabs, choices or a name no role. ARIA allows none of that, and Kotlin has no way to say it right.
//
// Compose writes all attributes anew each time, once a second while the page scrolls. If they were only put right afterwards, a
// role would go and come back each time, and WebKit makes an element anew for that, so VoiceOver could lose its place. So each
// element has a setAttribute and a removeAttribute of its own, which hold back only what is wrong. Beyond that this only runs
// when elements come or go.
//
// It leans on how Compose works inside: look at it again with every new version. If the elements aren't where they were, nothing
// happens, and if anything goes wrong, they are Compose's again. PageFocus still gives the first heading its level then.
private fun correctElementsJs(chapters: String, opening: String, links: String): Boolean = js(
    """{
    const root = [...document.querySelectorAll('#app, #app *')].map((e) => e.shadowRoot).find(Boolean);
    const tree = root && root.getElementById('cmp_a11y_root'), canvas = root && root.querySelector('canvas');
    if (!tree) return false;
    if (tree.corrected) return true;
    tree.corrected = true;
    const set = Element.prototype.setAttribute, remove = Element.prototype.removeAttribute;
    const put = (element, name, value) => {
        if (value === null) remove.call(element, name);
        else if (element.getAttribute(name) !== value) set.call(element, name, value);
    };

    // "Selected" is only for tabs. A radio button is checked as well, and a link in the nav is the current one. For an article or
    // a question there is no such word, but the scene beside them shows which one it is, so that is what describes the scene.
    let named = 0;
    const choose = (element) => {
        const on = element.chosen === 'true';
        if (element.said === 'radio') return;
        if (element.closest('#' + links)) return put(element, 'aria-current', on ? 'true' : null);
        const part = element.closest('#' + chapters + ' > * > *'), scene = part && part.querySelector('[role=img]');
        if (!scene) return;
        if (on) {
            element.id = element.id || 'toy-chosen-' + ++named;
            put(scene, 'aria-describedby', element.id);
        } else if (element.id && scene.getAttribute('aria-describedby') === element.id) put(scene, 'aria-describedby', null);
    };

    // What Compose calls. `said` is the role it wants, and `given` the one the element has instead, or '' for none.
    const say = function (name, value) {
        if (name === 'role') {
            if (this.said === value && this.given !== undefined) return;
            this.said = value;
            this.given = undefined;
        }
        if (name === 'aria-orientation') return;
        if (name === 'aria-selected' && this.said !== 'tab') {
            this.chosen = value;
            choose(this);
        } else set.call(this, name, value);
    };
    const unsay = function (name) {
        if (name === 'role') {
            if (this.said === '' && this.given !== undefined) return;
            this.said = '';
            this.given = undefined;
        }
        if (name === 'aria-selected' && this.chosen) {
            this.chosen = null;
            choose(this);
        }
        remove.call(this, name);
    };
    const meet = (element) => {
        element.said = element.getAttribute('role') || '';
        element.setAttribute = say;
        element.removeAttribute = unsay;
        for (const name of ['aria-orientation', 'aria-selected']) {
            const value = element.getAttribute(name);
            if (value === null) continue;
            remove.call(element, name);
            element.setAttribute(name, value);
        }
    };

    // The role of what has none, or is a list.
    const roleOf = (element) => {
        const parent = element.parentElement, inside = [...element.children].filter((child) => !child.hasAttribute('aria-hidden'));
        const all = (role) => inside.length > 0 && inside.every((child) => child.said === role);
        if (!element.said && parent.said === 'list' && parent.given === 'list') return 'listitem';
        // Buttons or headings can't be items.
        if (element.said === 'list' && inside.every((child) => !child.said)) return 'list';
        if (element.id === chapters) return 'main';
        if (element.id === links) return 'navigation';
        if (all('tab')) return 'tablist';
        const label = element.hasAttribute('aria-label');
        if (all('radio') || label && inside.some((child) => child.said === 'radio')) return 'radiogroup';
        // A line of news keeps its role while it has nothing to say.
        return !label ? '' : element.getAttribute('aria-live') === 'polite' ? 'status' : 'group';
    };
    const level = () => {
        const met = new Set();
        let first = true;
        for (const heading of tree.querySelectorAll('[role=heading]')) {
            const part = heading.closest('#' + chapters + ' > *, [role=dialog]'), before = heading.previousElementSibling;
            // The first of a chapter, a dialog or a panel is its title, unless it only parts a list.
            const title = !met.has(part) && heading.parentElement.said !== 'list', top = !!part && part.id === opening;
            met.add(part);
            // In the opening each layer of the phone has a title, and what it is made of the one right after.
            const layer = top && !(before && before.said === 'heading');
            put(heading, 'aria-level', top && first ? '1' : title || layer ? '2' : '3');
            if (top) first = false;
            if (title && part && part.said === 'dialog' && !part.hasAttribute('aria-label')) {
                heading.id = heading.id || 'toy-dialog-title';
                put(part, 'aria-labelledby', heading.id);
            }
        }
    };
    const correct = () => {
        // The hidden ones only give what scrolls its height.
        const elements = [...tree.querySelectorAll('div:not([aria-hidden])')];
        for (const element of elements) if (element.said === undefined) meet(element);
        for (const element of elements) {
            // Its scene may have come later.
            if (element.chosen === 'true') choose(element);
            if (element.said && element.said !== 'list') continue;
            element.given = roleOf(element);
            put(element, 'role', element.given || null);
        }
        level();
    };

    const leave = () => {
        observer.disconnect();
        for (const element of tree.getElementsByTagName('div')) {
            if (element.said === undefined) continue;
            // Unlike delete, this never throws.
            Reflect.deleteProperty(element, 'setAttribute');
            Reflect.deleteProperty(element, 'removeAttribute');
            put(element, 'role', element.said || null);
        }
    };
    const run = () => {
        try {
            correct();
        } catch (problem) {
            console.warn('Screen readers get what Compose says', problem);
            leave();
        }
    };
    const observer = new MutationObserver(run);
    observer.observe(tree, { childList: true, subtree: true });
    run();
    if (canvas) {
        // It has the focus, so it needs a name, and "generic", as Compose has it, is no role to write down.
        put(canvas, 'role', 'group');
        put(canvas, 'aria-label', document.title);
    }
    return true;
}""",
)
