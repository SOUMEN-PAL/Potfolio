@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.devbot.potfolio.platform

// Kotlin/Wasm only allows js("…") as the whole body of a top-level function.
private fun hideLoaderJs(): Unit = js(
    "(function () { var l = document.getElementById('loader'); " +
        "if (l) { l.classList.add('done'); setTimeout(function () { l.remove(); }, 600); } })()",
)

private fun reducedMotionJs(): Boolean = js(
    "!!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches)",
)

internal actual fun hideHtmlLoader() = hideLoaderJs()

internal actual fun prefersReducedMotion(): Boolean = reducedMotionJs()

private fun darkSchemeJs(): Boolean = js(
    "!!(window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches)",
)

private fun loadThemeJs(): String? = js(
    "(function () { try { return localStorage.getItem('theme'); } catch (e) { return null; } })()",
)

private fun saveThemeJs(theme: String): Unit = js(
    "(function () { try { localStorage.setItem('theme', theme); } catch (e) {} " +
        "document.documentElement.setAttribute('data-theme', theme); })()",
)

internal actual fun prefersDarkScheme(): Boolean = darkSchemeJs()

internal actual fun loadThemePreference(): String? = loadThemeJs()

internal actual fun saveThemePreference(theme: String) = saveThemeJs(theme)