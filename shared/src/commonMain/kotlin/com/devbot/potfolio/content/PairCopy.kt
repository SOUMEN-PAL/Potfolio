package com.devbot.potfolio.content

/** One of the six steps to a paired charger: its [name], and what it is about. */
data class PairStep(val name: String, val about: String)

/** One of the two rules the link lives by. */
data class PairRule(val title: String, val body: String)

/** What the Bluetooth chapter says. The facts are Portfolio.kt's; some are worded or set differently here. */
object PairCopy {
    /** What the chapter's first scene shows, for those who can't see it. */
    const val Scene = "A toy wall charger with two eyes on its round LED display and a coiled cable, facing a phone in its dock"
    const val StepsLabel = "The six steps to a paired charger"

    const val Pair = "Pair"
    const val Pairing = "Pairing"
    const val Send = "Send a command"
    const val Reconnecting = "Reconnecting"
    const val Cut = "Cut the link"
    const val StartOver = "Start over"

    const val CommandTitle = "What a command does"
    const val LostTitle = "What a lost link does"
    const val Installer = "The installer"
    const val Customer = "The customer"

    fun lead(ble: BleShowcase): String = ble.intro.substringBefore(" The logic")

    fun once(ble: BleShowcase): String = "The logic" + set(ble.intro.substringAfter(" The logic")).replace(" — ", ": ")

    fun steps(ble: BleShowcase): List<PairStep> =
        ble.lifecycle.map { (name, about) -> PairStep(name, about.replace(" · ", ", ")) }

    /** A step for those who can't see which one is lit. */
    fun step(step: PairStep, now: Boolean, done: Boolean): String =
        step.name + ", " + step.about + if (now) ", now" else if (done) ", done" else ""

    fun rules(ble: BleShowcase): List<PairRule> = listOf(
        PairRule(CommandTitle, set(ble.commandLoop)),
        PairRule(LostTitle, ble.failurePath.replace("block — then", "block. Then").replace(" — ", ", ")),
    )

    fun notes(ble: BleShowcase): List<DesignNote> = ble.notes.map { DesignNote(set(it.title), set(it.body)) }

    fun installer(ble: BleShowcase): List<String> = ble.installerFlow.map(::set)

    fun customer(ble: BleShowcase): List<String> = ble.customerFlow.map { set(it).replace(" — ", ", ") }

    /** The line over the keys, for what the scene says is going on: a word, and for some a number of commands after a comma. */
    fun line(told: String): String {
        val count = told.substringAfter(',', "0").toIntOrNull() ?: 0
        return when (told.substringBefore(',')) {
            "scan" -> "Scan: looking for nearby chargers."
            "connect" -> "Connect: open the link, with a 20 s limit. No pressure."
            "prepare" -> "Prepare: discover what the charger offers, then turn notify on."
            "handshake" -> "Handshake: open the session. They are both a bit shy."
            "verify" -> "Verify: the charger password, please."
            "ready" -> "Ready: commands allowed. They get along."
            "full" -> "Four commands are waiting. Only one may be in flight."
            "waiting" -> "$count waiting. Only one command may be in flight."
            "sent" -> if (count > 0) {
                "One command out, $count waiting. Listening for the reply."
            } else {
                "One command out. Listening for the reply, 10 s at most."
            }
            "reply" -> if (count > 0) {
                "Reply back. $count still waiting, so the next one goes now."
            } else {
                "Reply back, as a typed result."
            }
            "lost" -> "Link lost. Disconnect and reset, always."
            "blame" -> "It’s not you. It’s the finally block."
            "again" -> "Reconnecting once, by itself."
            else -> "Not connected. One of them is bored."
        }
    }

    /** With a printer's quotes and apostrophes, as the page sets all its words. */
    private fun set(text: String): String = text.replace('\'', '’').replace(Regex("\"([^\"]*)\""), "“$1”")
}
