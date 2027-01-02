package com.devbot.potfolio.content

/*
 * What the page says around its chapters, and in the opening. Facts, such as the role or a layer's
 * note, come from Portfolio.kt.
 */

/**
 * The toy page's chapters, in order. [label] is the chapter's name in the nav, and [hint] is
 * where Pip hides in it. What draws each is in toys/Chapters.kt.
 */
enum class ToySection(val label: String, val hint: String) {
    Top("Start", "Pull the phone all the way apart."),
    Pair("Bluetooth", "Somebody is behind the charger."),
    Apps("Apps", "Spin the table. He took the last seat."),
    Beacon("Beacon", "Every lighthouse has a keeper."),
    Frames("Frames", "Under the belt, near the noise."),
    Shelf("Shelf", "Look between two phones."),
    Story("Story", "There are two of him here. Try a window."),
    Modules("Modules", "In a drawer."),
    Notes("Writing", "He is reading what I wrote."),
    Contact("Contact", "At the bottom of the pile.");

    /** What the 3D calls the chapter. */
    val id: String get() = name.lowercase()

    /** Its name in the list of Pip's hiding places. */
    val place: String get() = if (this == Top) "Opening" else label

    companion object {
        fun of(id: String): ToySection? = entries.firstOrNull { it.id == id }
    }
}

/** One of the five layers under a screen: its [name], what it is [made] of, and a [note]. */
data class StackStep(val name: String, val made: String, val note: String)

object ToyCopy {
    /** Breaks only where the lines end here. */
    const val Headline = "I build\nthe layers\napps\nstand on."
    const val Intro = "I’m a mobile engineer who keeps ending up under the UI: the SDK every screen calls, " +
        "the code other developers build on."
    const val SeeApps = "See the apps"
    const val Resume = "Résumé"

    fun now(profile: Profile) = "${profile.name}. ${profile.role} at ${profile.company}, ${profile.city}."

    /** What the opening's scene shows, for those who can't see it. */
    const val PhoneScene = "A phone that comes apart into five layers"
    const val Pull = "Pull it apart"
    const val PullLabel = "Pull the phone apart"

    /** The switch in the bar, which is on by day, and the cord in the opening, which does the same. */
    const val Light = "Light"
    const val LightCord = "Light cord"

    /** Over the first of the five layers. */
    const val StackIntro = "These five are the Bluetooth stack I built to talk to EV chargers, from the screen down to the radio."

    /** The five layers, from what Portfolio.kt says of them; two are worded for this page. */
    fun stack(ble: BleShowcase): List<StackStep> = ble.layers.map { layer ->
        when (val name = layer.label.substringAfter(" · ")) {
            "UI" -> StackStep(name, "Compose screens and sheets", layer.note)
            "Transport" -> StackStep(
                name,
                "BluetoothGatt on Android, CoreBluetooth on iOS",
                "Behind one expect/actual transport. One link for the whole app.",
            )
            else -> StackStep(name, layer.boxes.first(), layer.note)
        }
    }

    /** What a bar of the small stack does that stands beside a layer's words on a phone. */
    fun showLayer(name: String) = "Show the $name layer"

    /** The buttons of the dialog the phone shows when it is pulled all the way apart, and what the scene calls them. */
    val Dialog = listOf("Close app" to "close", "Wait" to "wait")

    const val Unbuilt = "This chapter is being built."

    const val Menu = "Menu"
    const val Close = "Close"
    const val Chapters = "Chapters"

    const val Pip = "Pip, the ball"
    fun pipFound(count: Int) = "$Pip. Found $count of ${ToySection.entries.size}"
    fun pipCount(count: Int) = "$count/${ToySection.entries.size}"
    const val CatchPip = "Catch Pip"

    /** What Pip says when he is tapped, with [left] taps still to go. */
    fun pipTapped(left: Int): String = when {
        left <= 0 -> "You are now a developer!"
        left == TapsToDeveloper - 1 -> "Hi, I’m Pip. I’m hiding in every chapter, too."
        else -> "You are now $left ${if (left == 1) "step" else "steps"} away from being a developer."
    }

    /** What Pip says when he is found for the [count]th time. */
    fun pipCaught(count: Int): String = when (count) {
        ToySection.entries.size -> "That’s all ten. You’d be good at code review."
        1 -> "You found me. I hide once in every chapter."
        else -> "Found me. $count of ${ToySection.entries.size}."
    }

    const val PipAgain = "You found me here already."
    fun pipWarmer(section: ToySection) = "Getting warm. ${section.hint}"
    const val FoundHim = "Found him."

    const val Developer = "Developer options"
    val Bounds = "Show layout bounds" to "Outlines the page and every triangle"
    val Pointer = "Pointer location" to "Crosshairs and coordinates"
    val Bars = "Profile rendering on screen as bars" to "This page’s own frames, against 8.3 ms"
    const val Budget = "8.3 ms, one 120 Hz frame"
    const val Scale = "Animator duration scale"
    val Scales = listOf(0.5f to "0.5x", 1f to "1x", 2f to "2x", 5f to "5x")
    const val HidingPlaces = "Pip is hiding in ten places"

    /** For whoever opens the browser's console. */
    const val Console = "You opened the console. Pip approves. Tap him seven times."
}

/** As on Android. */
const val TapsToDeveloper = 7
