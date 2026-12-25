@file:OptIn(ExperimentalWasmJsInterop::class)

package com.devbot.potfolio.toys

internal actual fun copyLine(text: String, done: (Boolean) -> Unit) = copyLineJs(text, done)

internal actual fun byHand(): ByHand = ByHand.entries[byHandJs()]

// The page has no text a browser could select. So where it may not copy, the text is put in a field out of sight,
// selected and with the keyboard on it: the visitor's own Ctrl+C, or the phone's menu, then finds it. The keyboard goes
// back to the page after six seconds, or once the visitor presses anything else.
private fun copyLineJs(text: String, done: (Boolean) -> Unit): Unit = js(
    """{
    const byHand = () => {
        const back = document.activeElement, field = document.createElement('textarea');
        field.value = text; field.readOnly = true; field.setAttribute('aria-label', text);
        field.style.cssText = 'position:fixed;left:0;top:0;width:1px;height:1px;opacity:0;border:0;padding:0';
        const gone = () => { if (!field.isConnected) return; const mine = document.activeElement === field; field.remove(); if (mine && back) back.focus({ preventScroll: true }); };
        document.body.append(field); field.focus({ preventScroll: true }); field.select();
        field.addEventListener('copy', () => setTimeout(gone)); setTimeout(gone, 6000);
        field.addEventListener('keydown', (e) => { if (!e.metaKey && !e.ctrlKey) { e.preventDefault(); gone(); } });
        done(false);
    };
    try { navigator.clipboard.writeText(text).then(() => done(true), byHand); } catch (e) { byHand(); }
}""",
)

private fun byHandJs(): Int = js(
    """(!matchMedia('(hover:hover) and (pointer:fine)').matches ? 0 : /mac/i.test(navigator.platform) ? 1 : 2)""",
)
