@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.devbot.potfolio.platform

// Kotlin/Wasm only allows js("…") as the whole body of a top-level function.
private fun hideLoaderJs(): Unit = js(
    "(function () { var l = document.getElementById('loader'), c = document.getElementById('content'); " +
        "if (l) l.classList.add('done'); " +
        "setTimeout(function () { if (l) l.remove(); " +
        "if (c) { c.setAttribute('aria-hidden', 'true'); c.inert = true; } }, 600); })()",
)

private fun reducedMotionJs(): Boolean = js(
    "!!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches)",
)

internal actual fun hideHtmlLoader() = hideLoaderJs()

internal actual fun prefersReducedMotion(): Boolean = reducedMotionJs()
