@file:OptIn(ExperimentalWasmJsInterop::class)

package com.devbot.potfolio.toys

internal actual fun address(): String = addressJs()

internal actual fun setAddress(id: String) = setAddressJs(id)

internal actual fun onAddress(onChange: () -> Unit): () -> Unit = onAddressJs(onChange)

internal actual fun keepPlace(place: () -> Float): () -> Unit = keepPlaceJs(place)

internal actual fun keptPlace(): Float = keptPlaceJs()

// Kotlin/Wasm only allows js("…") as the whole body of a top-level function.
private fun addressJs(): String = js("location.hash.slice(1)")

private fun setAddressJs(id: String): Unit = js("{ location.hash = id; }")

private fun onAddressJs(onChange: () -> Unit): () -> Unit = js(
    """{
    const heard = () => onChange();
    addEventListener('hashchange', heard);
    return () => removeEventListener('hashchange', heard);
}""",
)

// A browser does this by itself for a page that it scrolls. This one's document is only as tall as the window, and Compose
// scrolls inside it. Where the browser lets nothing be stored, the page starts at its address, or at the top.
// A phone that throws the page away in the background never says it goes, only that it is hidden.
private fun keepPlaceJs(place: () -> Float): () -> Unit = js(
    """{
    const keep = () => {
        const y = place();
        try { if (y >= 0) sessionStorage.setItem('toy-place#' + location.hash.slice(1), String(y)); } catch (e) {}
    };
    const hide = () => { if (document.visibilityState === 'hidden') keep(); };
    addEventListener('pagehide', keep);
    document.addEventListener('visibilitychange', hide);
    return () => {
        removeEventListener('pagehide', keep);
        document.removeEventListener('visibilitychange', hide);
    };
}""",
)

private fun keptPlaceJs(): Float = js(
    """{
    try {
        const came = performance.getEntriesByType('navigation')[0].type;
        const y = sessionStorage.getItem('toy-place#' + location.hash.slice(1));
        if (y !== null && (came === 'reload' || came === 'back_forward')) return Number(y);
    } catch (e) {}
    return -1;
}""",
)
