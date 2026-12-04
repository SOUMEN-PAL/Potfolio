package com.devbot.potfolio.platform

/**
 * Fades out and removes the SVG loading sheet in index.html, and hides the page's plain-HTML copy
 * (production builds) from screen readers and the Tab key: from here on they use Compose's own
 * accessibility tree, and would otherwise get everything twice. Safe to call more than once.
 */
internal expect fun hideHtmlLoader()

/** True when the visitor's system asks for reduced motion; the page then skips its animations. */
internal expect fun prefersReducedMotion(): Boolean

/** The theme the visitor last picked ("light" or "dark"), or null if they never chose. */
internal expect fun loadThemePreference(): String?

/** Remembers the visitor's theme choice and tells the HTML loading sheet to match it next time. */
internal expect fun saveThemePreference(theme: String)
