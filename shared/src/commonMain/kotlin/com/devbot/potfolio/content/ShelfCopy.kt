package com.devbot.potfolio.content

/**
 * One of the eleven side projects on the shelf. The 3D goes by [key] for its pictures, its colours and its prop, and there are
 * [screens] pictures of it. [again] is what the key that sets off its prop says.
 */
data class ShelfItem(
    val key: String,
    val name: String,
    val year: String,
    val tags: List<String>,
    val words: String,
    val url: String,
    val screens: Int,
    val again: String,
    val isThisSite: Boolean,
)

/** What the Shelf chapter says. The facts are Portfolio.kt's; some are worded or set differently here. */
object ShelfCopy {
    const val Title = "Eleven side projects"

    /** The belt, for those who can't see it. */
    const val Belt = "Shelf of projects. Left and right arrow keys move along it."
    const val Previous = "Previous project"
    const val Next = "Next project"
    const val NextScreen = "Next screen"
    const val Print = "Print a ticket"

    /** When the tape has measured the phone again. */
    const val Measured = "Exactly one phone tall."

    /** When another screen is asked of ApyLock too early. */
    const val Locked = "Not now. ApyLock has locked itself."

    const val ReceiptTitle = "All eleven, oldest first"
    const val ReceiptIntro = "From a calculator in Kotlin with XML views to a site compiled to Kotlin/Wasm. " +
        "Pick one to bring it to the front of the shelf."
    const val MoreWords = "public repositories on GitHub, in case eleven isn’t enough"
    const val Total = "Total"
    const val PickedUp = "Picked up so far"
    const val Barcode = "SOUMEN-PAL"
    const val BarcodeLabel = "A barcode that reads $Barcode"
    const val Thanks = "Thank you for browsing"

    /** Where this site is. Portfolio.kt has no link to it. */
    private const val Site = "https://sudo-apt-install-brain.dev/"
    private const val ThisSite = "My website"

    private val Again = mapOf(
        "calculator" to "Press equals",
        "country_quiz" to "Spin the globe",
        "unit_converter" to "Measure the phone",
        "tip_calculator" to "Leave a tip",
        "quotify" to "Quote, unquote",
        "veggito" to "Drop a carrot",
        "stock_up" to "Move the market",
        "apylock" to "Lock it again",
        "habito" to "Tick it off",
        "this_website" to "Open the laptop",
        "bookamovie" to "Pop one",
    )

    /** The oldest first, as they stand on the belt. */
    fun items(portfolio: Portfolio): List<ShelfItem> = portfolio.projectsByDate.map { project ->
        val key = project.name.lowercase().replace(' ', '_')
        ShelfItem(
            key = key,
            name = if (project.isThisSite) ThisSite else project.name,
            year = project.year,
            tags = project.stack.split(" · ") - "repo",
            words = words(project),
            url = project.url ?: Site,
            screens = when (key) {
                "bookamovie" -> 0
                "calculator", "tip_calculator" -> 2
                else -> 3
            },
            again = Again[key] ?: NextScreen,
            isThisSite = project.isThisSite,
        )
    }

    private fun words(project: Project): String {
        // Of this site's, the rest is about a switch that this page doesn't have.
        if (project.isThisSite) return project.summary.substringBefore(" Flip ")
        return project.summary
            .replace('\'', '’')
            .replace(" — the ", ": the ")
            .replace(Regex(" — (\\w)")) { ". " + it.groupValues[1].uppercase() }
            // Hyphens that no line may end with.
            .replace("most-starred", "most\u2011starred")
            .replace("role-based", "role\u2011based")
    }

    /** The link of [item]. [short] is for a ticket with little room. */
    fun link(item: ShelfItem, short: Boolean = false): String =
        if (item.isThisSite) "Open the site" else if (short) "GitHub" else "Code on GitHub"

    /** The same on the receipt, and for those who can't see which line it is on. */
    fun rowLink(item: ShelfItem): String = if (item.isThisSite) "Open" else "Repo"

    fun rowLinkLabel(item: ShelfItem): String = item.name + if (item.isThisSite) ": open the site" else ": code on GitHub"

    fun rowTags(item: ShelfItem): String = item.tags.joinToString(", ")

    /** Which of its screens a project shows, [shot] being 0 for the first one. */
    fun count(item: ShelfItem, shot: Int): String = "${shot + 1} of ${item.screens}"

    fun total(items: List<ShelfItem>): String = "${items.size} side projects"

    fun pickedUp(seen: Int, items: List<ShelfItem>): String = if (seen >= items.size) "all eleven" else "$seen of ${items.size}"

    /** How many public repositories there are, and where. */
    fun repositories(portfolio: Portfolio): Pair<String, String> {
        val entry = portfolio.openSource.first { "public repositories" in it.title }
        return entry.title.substringBefore(" public").substringAfterLast(' ') to entry.url.orEmpty()
    }

    /** What is read out for what the 3D says has [happened] to [item]; null for nothing. */
    fun spoken(happened: String, item: ShelfItem, shot: Int): String? = when (happened) {
        "front" -> if (item.screens == 0) item.name else "${item.name}. Screen ${count(item, shot)}"
        "past" -> item.name
        "screen" -> "${item.name}, screen ${count(item, shot)}"
        "ticket" -> "${item.name}: a new ticket"
        "again" -> "${item.name}: ${item.again.lowercase()}"
        else -> null
    }

    /** What pops up for it. */
    fun toast(happened: String): String? = when (happened) {
        "measured" -> Measured
        "locked" -> Locked
        else -> null
    }
}
