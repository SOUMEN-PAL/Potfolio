package com.devbot.potfolio.platform

internal actual fun hideHtmlLoader() {
    js(
        "(function () { var l = document.getElementById('loader'); " +
            "if (l) { l.classList.add('done'); setTimeout(function () { l.remove(); }, 600); } " +
            "var c = document.getElementById('content'); " +
            "if (c) { c.setAttribute('aria-hidden', 'true'); c.inert = true; } })()",
    )
}

internal actual fun prefersReducedMotion(): Boolean =
    js("!!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches)") as Boolean

internal actual fun loadThemePreference(): String? =
    js("(function () { try { return localStorage.getItem('theme'); } catch (e) { return null; } })()") as String?

internal actual fun saveThemePreference(theme: String) {
    val value = theme
    js(
        "(function (t) { try { localStorage.setItem('theme', t); } catch (e) {} " +
            "document.documentElement.setAttribute('data-theme', t); " +
            "var m = document.querySelector('meta[name=theme-color]'); " +
            "if (m) m.setAttribute('content', t === 'dark' ? '#1E1F21' : '#F4F6F8'); })(value)",
    )
}
