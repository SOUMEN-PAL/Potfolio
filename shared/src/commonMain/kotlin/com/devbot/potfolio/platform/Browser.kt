package com.devbot.potfolio.platform

/**
 * Takes away the loading screen in index.html. Once that is gone it hides the page's plain-HTML copy
 * (production builds) from screen readers and the Tab key: they use Compose's own accessibility tree
 * from then on, which comes a moment after the page, and would otherwise get everything twice. Safe to
 * call more than once.
 */
internal expect fun hideHtmlLoader()

/** True when the visitor's system asks for reduced motion; the page then skips its animations. */
internal expect fun prefersReducedMotion(): Boolean
