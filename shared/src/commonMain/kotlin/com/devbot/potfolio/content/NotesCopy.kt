package com.devbot.potfolio.content

/** What the chapter about writing says. The facts are Portfolio.kt's; some are worded or set differently here. */
object NotesCopy {
    fun headline(story: ChapterText): String = story.title.replace("it down", whole("it down"))

    /** The chapter's story, without its dashes. */
    fun lead(story: ChapterText): String =
        set(story.story[0]).replaceFirst(" — ", ": ").replace(Regex(" — and (\\w+)"), ". I also $1")

    /** What each of the chapter's scenes shows, for those who can't see it. */
    const val MachineScene =
        "A toy typewriter that types the title of the chosen article, or your own words, onto a sheet of paper"
    const val StampScene = "A rubber stamp"
    const val DuckScene = "A big yellow rubber duck. It is listening."

    const val Articles = "Articles on Medium"

    /** An article's name. No line may start with a slash. */
    fun title(article: Entry): String = article.title.replace(" / ", "\u00A0/ ").replace("\u00A0/ KMP", "\u00A0/\u00A0KMP")

    const val PrintAnother = "Print another"
    const val WriteYourOwn = "Write your own"
    const val ReadThis = "Read this one on Medium"
    fun printing(article: Entry): String = "Printing: ${article.title}"

    const val OwnPage = "Write your own page"
    const val Say = "What should it\u00A0say?"
    const val TypeHere = "Type here"
    const val StaysHere = "It stays on this page. Nothing is stored or sent."
    const val TearOut = "Tear it out"
    const val Back = "Back to the articles"

    /** What pops up. */
    const val EndOfPaper = "That is the end of the paper."
    const val Filed = "Filed on the pile, next to mine."
    const val OffTheRim = "Off the rim. Nobody saw that."
    const val NoMoreQuestions = "The duck has no further questions."

    const val OpenSource = "Open source"
    const val OpenSourceLead = "When an SDK I depend on falls behind, I say so constructively and send what I can upstream, " +
        "like a write-up and video on making Razorpay work in single-Activity Compose apps."

    fun project(pr: Milestone): String = pr.title.substringBefore(" #")
    fun seePr(pr: Milestone): String = "See PR #${number(pr)}"
    private fun number(pr: Milestone): String = pr.title.substringAfter('#')
    const val StampAgain = "Stamp it again"
    /** Stays in one piece, wherever the hint is broken. */
    const val PickSpot = "let\u00A0me\u00A0pick\u00A0the\u00A0spot"
    const val Hint = "There is room left on this sheet. Tap it to add a stamp of your own, or $PickSpot."
    const val Merged = "MERGED"
    const val MergedPr = "Merged pull request"

    /**
     * What else went upstream than the pull request that is [onCard], from Portfolio.kt's "Project — what it is about (#number)".
     * The way to my own profile isn't one of them. NotesChapterTest says so if an entry is left out for any other reason.
     */
    fun upstream(entries: List<Entry>, onCard: Milestone): List<Upstream> = entries.mapNotNull { entry ->
        val (project, about, number) = Contribution.matchEntire(entry.title)?.destructured ?: return@mapNotNull null
        val state = Upstream.State.entries.find { it.meta == entry.meta } ?: return@mapNotNull null
        if (state == Upstream.State.Merged && number == number(onCard)) return@mapNotNull null
        Upstream(state, project, about.replaceFirstChar(Char::uppercase), number, entry.url.orEmpty())
    }

    private val Contribution = Regex("(.+) — (.+) \\(#(\\d+)\\)")

    fun practiceLead(practice: PracticeFigure): String = set(practice.intro).replace(" — and", ", and")
    const val Explain = "Explain it to the duck"
    const val OnlyThese = "It only knows these three questions."

    /** The problems solved on LeetCode: how many, and the easy, medium and hard ones among them. */
    fun solved(leetCode: CodingProfile): Solved {
        val (all, kinds, rating) = leetCode.stats
        val counts = kinds.first.split(" · ").map(String::toInt)
        return Solved(all.first, "${on(leetCode, all)}, one key for each", counts.zip(kinds.second.split(" · ")), rating)
    }

    /** "problems solved on LeetCode". */
    fun on(profile: CodingProfile, stat: Pair<String, String>): String = "${stat.second} on ${profile.site}"

    fun handle(profile: CodingProfile): String = "${profile.handle} on ${profile.site}"

    /** With a printer's apostrophes, as the page sets all its words. */
    private fun set(text: String): String = text.replace('\'', '’')

    /** Never broken over two lines. */
    private fun whole(text: String): String = text.replace(' ', '\u00A0')
}

/** Something I sent to somebody else's project, and what became of it. */
data class Upstream(val state: State, val project: String, val about: String, val number: String, val url: String) {
    val label: String get() = "${state.kind} #$number"

    /** [meta] is what Portfolio.kt calls it, and [mark] is stamped on it. */
    enum class State(val meta: String, val mark: String, val spoken: String, val kind: String) {
        Open("PR · OPEN", "OPEN", "Open pull request", "PR"),
        Merged("PR · MERGED", NotesCopy.Merged, NotesCopy.MergedPr, "PR"),
        Issue("ISSUE", "ISSUE", "Issue", "Issue"),
    }
}

/** How many problems, in words too, how many of each kind, and what they are worth. */
data class Solved(val all: String, val words: String, val kinds: List<Pair<Int, String>>, val rating: Pair<String, String>)
