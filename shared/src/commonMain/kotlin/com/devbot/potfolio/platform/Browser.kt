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

/** The look the visitor last picked ("drafted" or "manga"), or null if they never chose. */
internal expect fun loadLookPreference(): String?

/** Remembers the visitor's look, drafted or manga, for their next visit. */
internal expect fun saveLookPreference(look: String)

/**
 * Wakes the page's audio. Browsers only let sound start from a user's gesture, so this is called
 * inside the click on the manga switch; the effects themselves are scheduled a moment later.
 */
internal expect fun primeSound()

/**
 * The sound of the switch into manga, synthesised (no audio files), in two parts timed to EyeCut:
 * part 1, on the click, is the three blade swishes; part 2, on the impact frame, is the impact and
 * the page cracking, a whoosh as the slabs fly, a swell and a chime as the eye opens and awakens,
 * and a rising whoosh into a last hit as the pupil opens onto the page.
 */
internal expect fun playMangaEntrance(part: Int)

/** Saves the file at [url], which must be on this site, to the visitor's downloads as [fileName]. */
internal expect fun downloadFile(url: String, fileName: String)
