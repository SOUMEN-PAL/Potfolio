package com.devbot.potfolio.platform

/** Fades out and removes the SVG loading sheet in index.html. Safe to call more than once. */
internal expect fun hideHtmlLoader()

/** True when the visitor's system asks for reduced motion; the page then skips its animations. */
internal expect fun prefersReducedMotion(): Boolean

/** True when the visitor's system is in dark mode. */
internal expect fun prefersDarkScheme(): Boolean

/** The theme the visitor last picked ("light" or "dark"), or null if they never chose. */
internal expect fun loadThemePreference(): String?

/** Remembers the visitor's theme choice and tells the HTML loading sheet to match it next time. */
internal expect fun saveThemePreference(theme: String)
