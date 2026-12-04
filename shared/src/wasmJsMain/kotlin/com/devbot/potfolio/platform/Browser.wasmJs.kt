@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.devbot.potfolio.platform

// Kotlin/Wasm only allows js("…") as the whole body of a top-level function.
private fun hideLoaderJs(): Unit = js(
    "(function () { var l = document.getElementById('loader'); " +
        "if (l) { l.classList.add('done'); setTimeout(function () { l.remove(); }, 600); } " +
        "var c = document.getElementById('content'); " +
        "if (c) { c.setAttribute('aria-hidden', 'true'); c.inert = true; } })()",
)

private fun reducedMotionJs(): Boolean = js(
    "!!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches)",
)

internal actual fun hideHtmlLoader() = hideLoaderJs()

internal actual fun prefersReducedMotion(): Boolean = reducedMotionJs()

private fun loadThemeJs(): String? = js(
    "(function () { try { return localStorage.getItem('theme'); } catch (e) { return null; } })()",
)

// Also recolours the browser's toolbar (theme-color) to the sheet, as index.html does on load.
private fun saveThemeJs(theme: String): Unit = js(
    "(function () { try { localStorage.setItem('theme', theme); } catch (e) {} " +
        "document.documentElement.setAttribute('data-theme', theme); " +
        "var m = document.querySelector('meta[name=theme-color]'); " +
        "if (m) m.setAttribute('content', theme === 'dark' ? '#1E1F21' : '#F4F6F8'); })()",
)

internal actual fun loadThemePreference(): String? = loadThemeJs()

internal actual fun saveThemePreference(theme: String) = saveThemeJs(theme)