@file:OptIn(ExperimentalWasmJsInterop::class)

package com.devbot.potfolio.toys

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

internal actual fun keptNight(): Boolean = keptNightJs()

internal actual fun keepNight(night: Boolean) = keepNightJs(night)

// Kotlin/Wasm only allows js("…") as the whole body of a top-level function. Where the browser lets nothing be stored, the
// page opens with the light on.
private fun keptNightJs(): Boolean = js("{ try { return localStorage.getItem('toy-light') === 'off'; } catch (e) { return false; } }")

private fun keepNightJs(night: Boolean): Unit = js(
    """{
    try { if (night) localStorage.setItem('toy-light', 'off'); else localStorage.removeItem('toy-light'); } catch (e) {}
    document.documentElement.classList.toggle('night', night);
}""",
)
