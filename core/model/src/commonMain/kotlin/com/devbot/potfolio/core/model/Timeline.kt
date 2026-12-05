package com.devbot.potfolio.core.model

/**
 * Where a date such as "2023" or "Dec 2023" falls on a timeline, in years: the middle of its
 * month, or the middle of a bare year. Null when it isn't a date, like "PR · MERGED".
 */
fun timelinePoint(date: String): Float? {
    val parts = date.trim().split(' ')
    val year = parts.last().toIntOrNull() ?: return null
    if (parts.size == 1) return year + 0.5f
    if (parts.size != 2) return null
    val month = Months.indexOf(parts.first().take(3).lowercase())
    if (month < 0) return null
    return year + (month + 0.5f) / 12f
}

private val Months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

/** Something that happened on a [date] ("2023", "Feb 2025"), named in a couple of words; Fig. 0 links it to [chapter]. */
data class Moment(val date: String, val label: String, val chapter: PageSection)

/**
 * A stretch of a job: from [from] to [to] (null is now), and what I built in it, which Fig. 0
 * links to [builtChapter].
 */
data class Stint(val from: String, val to: String?, val label: String, val built: String, val builtChapter: PageSection)

/** A chapter's numbered marker on Fig. 0's year band, at the [date] its story starts. */
data class ChapterMark(val section: PageSection, val date: String)

/**
 * Fig. 0, the page's index, drawn as the story: a column per year with the projects built in it
 * as phones, the moments and the job underneath, and a numbered marker for each chapter. Every
 * phone, icon and marker links to its place further down. Projects and posts come from the rest
 * of the portfolio.
 */
data class GlanceFigure(
    val title: String,
    /** The year the timeline starts. */
    val from: Int,
    /** Where the timeline ends, e.g. "Dec 2026". */
    val now: String,
    val milestones: List<Moment>,
    val company: String,
    val stints: List<Stint>,
    /** Where the company's bar links to. */
    val companyChapter: PageSection,
    /** Where the posts link to. */
    val postsChapter: PageSection,
    /** One per section after the prologue: this figure is the page's only index. */
    val chapters: List<ChapterMark>,
)
