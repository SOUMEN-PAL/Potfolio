package com.devbot.potfolio.core.model

import org.jetbrains.compose.resources.DrawableResource

data class Sdk(
    val part: String,
    val name: String,
    val wordmark: String,
    val summary: String,
    val targets: String,
    /** Blank hides the "REV" label in the parts list. */
    val version: String,
    /** One line for the note beside Fig. 1; defaults to [summary]. */
    val tagline: String = summary,
    val since: String = "",
    val install: String? = null,
    val docsUrl: String? = null,
    val caseStudyUrl: String? = null,
)

/** A store screenshot and its width ÷ height, so the frame can be sized before it loads. */
data class Screenshot(val image: DrawableResource, val aspect: Float)

data class ShippedApp(
    val code: String,
    /** The name as the stores list it. */
    val name: String,
    val company: String,
    val role: String,
    val summary: String,
    val platforms: String,
    val years: String,
    val playStoreUrl: String? = null,
    val appStoreUrl: String? = null,
    /** Shown after the years, e.g. "In development" for an app not in the stores yet. */
    val status: String? = null,
    /** A shorter name for the boxes in Fig. 1. */
    val shortName: String = name,
    /** Store icon and screenshots (public store assets only). */
    val icon: DrawableResource? = null,
    val screens: List<Screenshot> = emptyList(),
) {
    val inStores: Boolean get() = playStoreUrl != null || appStoreUrl != null
}
