package com.devbot.potfolio.content

/** A paragraph, in which some words may be a [link]. */
data class StoryPart(val text: String, val link: StoryLink? = null)

/** Where [words] lead: to a [chapter] of this page, or to a [url] of another. */
data class StoryLink(val words: String, val chapter: ToySection? = null, val url: String? = null)

/**
 * A landing of the staircase, and what is told there. [date] is short, for its tile and its key; [spoken] is what it is read
 * out as. [toy] is what the key beside it does to the toy on the landing.
 */
data class StoryStop(
    val date: String,
    val toy: String,
    val title: String,
    val parts: List<StoryPart>,
    val quote: String? = null,
    val source: String = "",
    val spoken: String = date,
)

/** What the Story chapter says. Most of it is Portfolio.kt's, in other portions and set differently. */
object StoryCopy {
    /** What the scene shows, for those who can't see it. */
    const val Scene = "A staircase of five years. A small ball climbs it as you read."

    /** The second sentence of the opening, after where its quote is from. */
    const val Since = "This is the climb since then, with one flight for each year."
    const val TryTwo = "Try two at a time"
    const val Knock = "Knock on the door"

    const val Landings = "Landings on the staircase"
    const val Down = "Down to the previous landing"
    const val Up = "Up to the next landing"

    /** The keyboard's keys over the windows, the lowest first. */
    val Windows = listOf("The window of 2023", "The window of 2024", "The window of 2025", "The window of 2026")

    /** What the page's address has after its # for each of the seven landings, the lowest first. */
    val Addresses = listOf("2022", "2023", "2024", "first-pr", "zynetic", "engineer", "now").map { "story-$it" }

    fun quote(portfolio: Portfolio): String = quoted(portfolio.chapter(PageSection.HelloWorld).quote.orEmpty())

    fun source(portfolio: Portfolio): String = portfolio.chapter(PageSection.HelloWorld).quoteSource + "."

    /** What became of him, for the [count]th time he took two steps at once. Nothing before the first. */
    fun fell(count: Int): String = when {
        count <= 0 -> ""
        count == 1 -> "He missed the step and rolled back down."
        count == 2 -> "Same step. Same result."
        else -> "The quote has a point."
    }

    /** Who lives behind the window of the scene's [wall]; null for the one Pip is behind. */
    fun window(wall: Int): String? = when (wall) {
        2 -> "Nobody home. Just the plant."
        3 -> "Not here. He would never tidy the books."
        4 -> "Not here either. Try one with a door under it."
        else -> null
    }

    /** What the climber says when he is taken for Pip. */
    fun climber(pipFound: Boolean): String =
        if (pipFound) "You found the other one. I just climb." else "Not me. The other one."

    /** The seven landings, the lowest first. */
    fun stops(portfolio: Portfolio): List<StoryStop> {
        val hello = portfolio.chapter(PageSection.HelloWorld)
        val learning = portfolio.chapter(PageSection.Learning)
        val first = portfolio.chapter(PageSection.FirstPr)
        val now = portfolio.chapter(PageSection.Now)
        val (java, club) = hello.story[1].cut(" In 2023 ")
        val (aloud, posts) = learning.story[0].cut(" Every few weeks")
        val (hackathon, server) = learning.story[1].cut(" And because ")
        val (habito, intern) = first.story[1].cut(" Then, through ")
        val (modules, movie) = now.story[0].cut(" BookAMovie")
        return listOf(
            StoryStop(
                "2022",
                "Throw the hat",
                hello.title,
                // The dashes around an aside are brackets here.
                listOf(StoryPart(set(hello.story[0].replace(Regex(" — (.*) — "), " ($1) ")))),
            ),
            StoryStop(
                "2023",
                "Wave hello",
                "My first app",
                // The hyphen is one that no line may end with.
                listOf(StoryPart(set(java.replace("000-student", "000\u2011student"))), StoryPart(set(club))),
                quoted(learning.quote.orEmpty()),
                learning.quoteSource,
            ),
            StoryStop(
                "2024",
                "Lose a tomato",
                learning.title,
                listOf(
                    StoryPart(aloud),
                    StoryPart(set("$posts $hackathon")),
                    StoryPart(set(server.replace(" — my ", ". My "))),
                ),
            ),
            StoryStop(
                "Feb 2025",
                "Merge it",
                "First PR merged",
                listOf(StoryPart(set(first.story[0]), StoryLink("#4217", url = portfolio.firstPr.url)), StoryPart(set(habito))),
                spoken = "February 2025",
            ),
            StoryStop(
                "Jun 2025",
                "Spin the badge",
                portfolio.chapter(PageSection.Zynetic).title,
                listOf(
                    StoryPart(
                        set(intern.replace("a Junior Application Developer intern", "an intern")),
                        StoryLink("Zynetic", ToySection.Apps),
                    ),
                ),
                spoken = "June 2025",
            ),
            StoryStop(
                "May 2026",
                "Turn the key",
                "Software Engineer",
                listOf(StoryPart(FullTime, StoryLink("we built our own, Beacon", ToySection.Beacon))),
            ),
            StoryStop(
                "Now",
                "Drop the brick",
                now.title,
                listOf(
                    StoryPart(modules.replace(';', '.'), StoryLink("think in modules", ToySection.Modules)),
                    // The rest of it is about getting in touch, which has a chapter of its own.
                    StoryPart(set(movie + " " + now.story[1].cut(" If you").first)),
                ),
                quoted(now.quote.orEmpty()),
                now.quoteSource,
            ),
        )
    }

    private const val FullTime = "The internship became a full-time role. And when someone else’s push SDK froze our app, " +
        "we built our own, Beacon."

    /** What is before [mark], and the rest with it. */
    private fun String.cut(mark: String): Pair<String, String> = substringBefore(mark) to substring(indexOf(mark)).trim()

    /** With a printer's apostrophes, and commas for dashes. */
    private fun set(text: String): String = text.replace('\'', '’').replace(" — ", ", ")

    private fun quoted(text: String): String = "“${set(text)}”"
}
