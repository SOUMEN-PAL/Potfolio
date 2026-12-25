@file:OptIn(ExperimentalWasmJsInterop::class)

package com.devbot.potfolio.toys

internal actual fun focusPage() = focusPageJs()

internal actual fun readLast(parent: String, last: String): Boolean = readLastJs(parent, last)

// Kotlin/Wasm only allows js("…") as the whole body of a top-level function. Compose keeps its canvas in the
// shadow root of an element inside #app.
private fun focusPageJs(): Unit = js(
    """{
    const canvas = [...document.querySelectorAll('#app, #app *')].map((e) => e.shadowRoot && e.shadowRoot.querySelector('canvas')).find(Boolean);
    if (canvas && document.activeElement === document.body) canvas.focus({ preventScroll: true });
}""",
)

// The elements Compose makes for screen readers are in that shadow root too, and a test tag is their id. What an
// element owns by aria-owns comes after its other children. Compose gives no heading a level, and a browser then takes
// all of them for the second. The page's first is its main one, so it is told so here, where the elements are at hand.
// ScreenReader.web.kt gives every heading its level. Where it can't, the page still has this one.
private fun readLastJs(parent: String, last: String): Boolean = js(
    """{
    const root = [...document.querySelectorAll('#app, #app *')].map((e) => e.shadowRoot).find(Boolean);
    const element = root && root.getElementById(parent);
    if (element) element.setAttribute('aria-owns', last);
    const main = root && root.querySelector('[role=heading]');
    if (main) main.setAttribute('aria-level', '1');
    return !!element;
}""",
)
