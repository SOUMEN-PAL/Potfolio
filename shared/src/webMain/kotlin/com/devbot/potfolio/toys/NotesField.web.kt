package com.devbot.potfolio.toys

internal actual fun notesInStep(take: (String) -> Boolean, text: () -> String, start: () -> Int, end: () -> Int): () -> Unit =
    inStepJs(take, text, start, end)

// The browser puts a letter into its element at once, and Compose hears of it with the next frame. Had the field no room for it, the
// next letters and Backspace would then go by a cursor that is one too far. So the field is asked first, for what is in the element now.
// A word that is being composed, as most phones do it, can't be stopped: Compose is told of as much of it as there is room for, and
// goes by its own cursor from there. The element is put right when the word is done. So is it if anything else has slipped through,
// such as a letter in the same frame as an Enter, which Compose only knows of by then.
private fun inStepJs(take: (String) -> Boolean, text: () -> String, start: () -> Int, end: () -> Int): () -> Unit = js(
    """{
    let composing = false, last = 0, word = null;
    const settle = (field) => {
        const mine = ++last;
        requestAnimationFrame(() => setTimeout(() => {
            if (mine !== last || composing || !field.isConnected || field.textContent === text()) return;
            field.textContent = text();
            if (field.firstChild) document.getSelection().setBaseAndExtent(field.firstChild, start(), field.firstChild, end());
        }));
    };
    const around = (event) => {
        const range = event.getTargetRanges()[0], now = range ? event.currentTarget.textContent : text();
        const at = (node, offset) => node.nodeType === 3 ? offset : offset && now.length;
        return {
            before: now.slice(0, range ? at(range.startContainer, range.startOffset) : start()),
            after: now.slice(range ? at(range.endContainer, range.endOffset) : end()),
            cut: false,
        };
    };
    const cut = (event) => {
        const letters = Array.from(event.data || '');
        while (letters.length && !take(word.before + letters.join('') + word.after)) letters.pop();
        const data = letters.join('');
        if (data === (event.data || '')) return;
        word.cut = true;
        Object.defineProperty(event, 'data', { value: data });
    };
    const letter = (event) => {
        const { before, after } = around(event);
        if (take(before + event.data + after)) return;
        event.preventDefault();
        event.stopImmediatePropagation();
    };
    const compose = (event) => {
        // Android goes on with a word that is there already without saying that it starts.
        composing = true;
        if (!word) word = around(event);
        else if (word.cut) event.getTargetRanges = () => [];
        cut(event);
    };
    const input = (event) => {
        const field = event.composedPath()[0], type = event.inputType;
        settle(field);
        // Where it goes, the browser only says at the element itself.
        const ask = type === 'insertCompositionText' ? compose
            : type === 'insertText' && !event.isComposing && Array.from(event.data || '').length === 1 ? letter : null;
        if (ask) field.addEventListener('beforeinput', ask, { capture: true, once: true });
        else if (word && word.cut) event.stopImmediatePropagation();
    };
    const begin = () => {
        composing = true;
        word = null;
    };
    const done = (event) => {
        composing = false;
        if (word) cut(event);
        word = null;
        settle(event.composedPath()[0]);
    };
    const all = [['beforeinput', input], ['compositionstart', begin], ['compositionend', done]];
    for (const [name, listener] of all) document.addEventListener(name, listener, true);
    return () => {
        last++;
        for (const [name, listener] of all) document.removeEventListener(name, listener, true);
    };
}""",
)
