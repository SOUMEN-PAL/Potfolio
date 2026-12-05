package com.devbot.potfolio.core.model

/** An article or open-source entry. [meta] is a date, or a kind such as "PR · MERGED". */
data class Entry(val title: String, val meta: String, val url: String?)

/** One phase of a job, drawn as a node on the chapter-4 timeline. */
data class Phase(val dates: String, val title: String, val kind: String, val points: List<String>, val current: Boolean = false)

/** The opening words of one chapter of the story. */
data class ChapterText(
    val section: PageSection,
    val years: String,
    val title: String,
    val story: List<String>,
    /** A line from one of my own posts, shown as a pull quote, and where it came from. */
    val quote: String? = null,
    val quoteSource: String = "",
)

/** A single moment worth a figure of its own, like a first merged pull request. */
data class Milestone(val title: String, val body: String, val stamp: String, val stampDetail: String, val url: String?)
