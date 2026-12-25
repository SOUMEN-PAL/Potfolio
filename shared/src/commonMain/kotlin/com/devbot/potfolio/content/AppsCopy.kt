package com.devbot.potfolio.content

/** What the apps chapter says. The facts are Portfolio.kt's; some are worded or set differently here. */
object AppsCopy {
    const val Headline = "Apps I’ve shipped"

    /** What each of the chapter's scenes shows, for those who can't see it. */
    const val TableScene = "A round turntable with three stations: phones running the EV charging app beside a toy car " +
        "on charge with a cat on its bonnet, phones running the operations app beside a hard hat, and a blank phone beside " +
        "a charger still in its box."
    const val ReaderScene = "A toy card reader with a bank card beside it. When the payment callback finally comes, as a " +
        "telephone receiver on its own two cups, the reader prints a receipt."

    /** The same for the badge, which has a side for each of the two [halves]. */
    fun badgeScene(halves: List<JobHalf>): String {
        val (one, other) = halves.map { "${it.role}, ${it.kind.lowercase()}, ${it.dates}" }
        return "A chunky plastic staff badge on a woven lanyard, hanging from a hook. One side reads $one. The other reads $other."
    }

    const val TabsLabel = "Turn the table to an app"

    /** What the keys that turn the table call the three apps. */
    val Tabs = listOf("EV Charging", "Operations", "Z1")

    /** The stores that have [app], by name, and where it is there. */
    fun stores(app: ShippedApp): List<Pair<String, String>> =
        listOf("Google Play" to app.playStoreUrl, "App Store" to app.appStoreUrl)
            .mapNotNull { (store, url) -> url?.let { store to it } }

    const val ScreensLabel = "Bring a phone to the front"

    /** What each app's screens show. */
    val Screens = listOf(
        listOf("Find a charger near you", "Scan to charge", "Set a limit before you start", "Checked before it starts"),
        listOf("Login", "Site visits", "Tasks"),
        emptyList(),
    )

    const val Honk = "Honk"
    const val HonkLabel = "Honk the toy car’s horn"
    const val Nudge = "Nudge a cone"
    const val CatFiled = "The cat has filed a bug. Steps to reproduce: you."

    /** The link in the third app's summary. */
    val BleStack = whole("the BLE stack")

    fun summary(app: ShippedApp): String =
        set(app.summary).replace(" in Fig. 2", "").replace("the BLE stack", BleStack)
            .replace("site assessments", whole("site assessments"))

    /** Who I was there, for how long, and what it runs on. */
    fun about(app: ShippedApp): String =
        "${app.role.replace(" → ", ", then ")}. ${app.years.replace("–", " to ")}. ${app.platforms.replace(" · ", " and ")}."

    const val SidesLabel = "Which side of the badge to show"
    const val SameBadge = "Same person on both sides. I checked."

    fun joined(story: ChapterText): String = story.story[0].substringBefore(": ") + "."

    /** The two halves of the job: what it was called, who I was, when, what I did, and what came of it. */
    fun halves(phases: List<Phase>, story: ChapterText): List<JobHalf> {
        val (intern, engineer) = phases
        val did = story.story[0].substringAfter(": ").replaceFirstChar(Char::uppercase).replace(" — ", ": ")
        return listOf(
            half(intern, did, intern.points.drop(2)),
            half(engineer, story.story[1], engineer.points.drop(1)),
        )
    }

    private fun half(phase: Phase, lead: String, points: List<String>) = JobHalf(
        kind = phase.kind.substringBefore(" · "),
        role = phase.title,
        dates = phase.dates.replace(" — ", " to "),
        lead = bound(lead),
        points = points.map(::bound),
    )

    fun lesson(story: ChapterText): String = set(story.story[2].substringBefore(" A payment"))

    fun callback(story: ChapterText): String =
        "A payment" + set(story.story[2].substringAfter(" A payment").substringBefore(" And an"))

    /** What else shipping taught me, and the link at its end. */
    val AlsoLink = whole("See it frame by frame")
    val Also = "And an onboarding animation can hold ${whole("120 Hz")} on a budget phone, " +
        "if you rebuild it in Compose. $AlsoLink"

    const val TapCard = "Tap the card"
    const val PayAgain = "Pay again"

    /** The line beside the key, for what the scene says a payment is up to. */
    fun line(state: String): String = when (state) {
        "arrived" -> "Your money has arrived. The gateway’s callback has not. Nobody is panicking."
        "still" -> "Still confirming. No need to tap twice."
        "late", "done" -> "There it is. Late, and nobody noticed."
        else -> "Go on. The gateway will take its time."
    }

    /** With a printer's apostrophes, as the page sets all its words. */
    private fun set(text: String): String = text.replace('\'', '’')

    /** Never broken over two lines. */
    private fun whole(text: String): String = text.replace(' ', '\u00A0')

    /** Keeps words like "full-time" in one piece. A line may end after a hyphen, but not before a joiner, which shows nothing. */
    private fun bound(text: String): String = Pairs.fold(text) { all, pair -> all.replace(pair, pair.replace("-", "-$Joiner")) }

    /** [text] as it is read aloud, without word joiners. */
    fun spoken(text: String): String = text.replace(Joiner, "")

    private val Pairs = listOf("third-party", "frame-time", "full-time")
    private const val Joiner = "\u2060"
}

/** One of the two halves of the job at Zynetic, as its card says it. */
data class JobHalf(val kind: String, val role: String, val dates: String, val lead: String, val points: List<String>)
