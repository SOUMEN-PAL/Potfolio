package com.devbot.potfolio.platform

internal actual fun hideHtmlLoader() {
    js(
        "(function () { var l = document.getElementById('loader'), c = document.getElementById('content'); " +
            "if (l) l.classList.add('done'); " +
            "setTimeout(function () { if (l) l.remove(); " +
            "if (c) { c.setAttribute('aria-hidden', 'true'); c.inert = true; } }, 600); })()",
    )
}

internal actual fun prefersReducedMotion(): Boolean =
    js("!!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches)") as Boolean
