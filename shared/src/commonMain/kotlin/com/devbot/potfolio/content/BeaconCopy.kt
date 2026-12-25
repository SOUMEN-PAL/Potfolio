package com.devbot.potfolio.content

/**
 * The three kinds of message the lighthouse sends. [id] is what its scene calls one, [title] and
 * [message] are what it starts with, and [aim] and [arrived] say where it goes and where it went.
 */
enum class BeaconMessageKind(
    val id: String,
    val label: String,
    val title: String,
    val message: String,
    val aim: String,
    val arrived: String,
) {
    Push(
        "push", "Push", "Your car is charged", "Unplug when you’re ready.",
        "Push goes to Android, iOS and the web.", "Delivered to Android, iOS and the web.",
    ),
    Live(
        "live", "Live notification", "Charging your car", "Time for a coffee. This bar keeps count.",
        "Live notifications go to Android and iOS.", "Delivered to Android and iOS.",
    ),
    InApp(
        "inapp", "In-app message", "Welcome back", "The charger you used last time is free.",
        "In-app messages go to Android and iOS.", "Delivered to Android and iOS.",
    ),
    ;

    companion object {
        fun of(id: String): BeaconMessageKind = entries.firstOrNull { it.id == id } ?: Push
    }
}

/** What the Beacon chapter says. The facts are Portfolio.kt's; some are worded or set differently here. */
object BeaconCopy {
    /** What the chapter's scene shows, for those who can't see it. */
    const val Scene = "A toy lighthouse on a round sea. An Android phone in a life ring, an iPhone in a boat and a browser " +
        "window on a raft float around it and show the message you send. A seagull keeps landing on them."
    const val Gull = "The seagull"

    const val Box = "Send a message from the lighthouse"
    const val Title = "Title"
    const val Message = "Message"
    const val Kinds = "Kind of message"
    const val Send = "Send"
    const val StaysHere = "Nothing you type leaves this page."

    const val Sending = "Sending…"
    const val Staying = "Delivered. The gull is staying."
    const val Unmoved = "Delivered. The gull has not moved."

    /** What a message without a title is sent as. */
    const val Untitled = "Untitled"

    /** The chart, for those who can't see it, and its two numbers. */
    const val Chart = "To scale: 0.1% is one peg, 40% is four hundred pegs."
    const val Before = "0.1%"
    const val After = "40%"
    const val GullAgain = "The seagull again"
    const val NotResponding = "The wall isn’t responding"
    const val Caption = "Drawn to scale: every peg is 0.1%. ANR is Android’s name for an app that has stopped responding."
    const val Freeze = "Freeze the wall"

    const val Copy = "Copy"
    const val Copied = "Copied"

    /** What the key says instead where the browser doesn't let the page copy, and the visitor has to. */
    const val SelectedByTouch = "Selected"
    const val SelectedOnMac = "Press Cmd+C"
    const val SelectedForKeys = "Press Ctrl+C"

    fun lead(sdk: Sdk): String = whole(sdk.summary.substringBefore(" Its API"))

    fun morning(chapter: ChapterText): String = chapter.story[0].substringBefore(" The cause").replace(" — ", ", ")

    fun why(chapter: ChapterText): List<String> = listOf(
        "The cause" + set(chapter.story[0].substringAfter(" The cause")),
        // The Bluetooth chapter has said by now what that stack is.
        set(chapter.story[1]).replace(" that pairs a phone with a charger", ""),
    )

    fun mirrors(sdk: Sdk): String =
        "Its API" + sdk.summary.substringAfter("Its API").substringBefore(", so").replace("SDK 5", "SDK\u00A05") + "."

    fun about(sdk: Sdk): String = whole(sdk.summary)

    /** The version, if it has one, and what it runs on. */
    fun tags(sdk: Sdk): List<String> = listOf(sdk.version).filter { it.isNotEmpty() } + sdk.targets.split(" · ")

    /** Where the line of code may break. Anywhere else, half a name would start the next line. */
    fun codeParts(install: String): List<String> = install.split(Regex("(?<=\\()|(?<=beacon:)"))

    /** With a printer's apostrophes, as the page sets all its words. */
    private fun set(text: String): String = text.replace('\'', '’')

    /** Keeps words with a hyphen that are too short to break in one piece, by a word joiner after it. */
    private fun whole(text: String): String =
        listOf("self-hosted", "in-app", "push-permission")
            .fold(text) { all, word -> all.replace(word, word.replace("-", "-\u2060")) }
}
