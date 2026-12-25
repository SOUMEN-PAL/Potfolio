package com.devbot.potfolio.content

import kotlin.math.ceil

/**
 * One of the two runs on the belt: what each frame took, in [ms], in one of 64 slots of 8.3 ms. 0 is a slot without a frame of
 * its own: the run is still blank, or the last frame is late and not ready yet. The times only show the pattern.
 */
enum class FrameRun(val ms: List<Float>) {
    Before(
        listOf(
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 7.4f, 15.8f, 0f,
            6.2f, 7.9f, 10.4f, 0f, 5.6f, 7.1f, 18.9f, 0f, 0f, 6.6f, 7.8f, 5.9f, 13.1f, 0f, 7.2f, 6.4f,
            18.6f, 0f, 0f, 7.7f, 5.8f, 9.7f, 0f, 6.9f, 7.5f, 20.6f, 0f, 0f, 6.1f, 7.6f, 11.8f, 0f,
            5.7f, 7.3f, 16.2f, 0f, 6.5f, 7.9f, 12.4f, 0f, 6f, 17.6f, 0f, 0f, 6.7f, 7.1f, 5.8f, 7.6f,
        ),
    ),
    After(
        listOf(
            5.4f, 5.6f, 5.4f, 5.8f, 6.1f, 5.5f, 4.8f, 4.9f, 4.8f, 4.2f, 4.2f, 5f, 5.3f, 5.1f, 5.6f, 6.2f,
            5.8f, 5.2f, 5.2f, 5.1f, 4.3f, 4.1f, 4.6f, 4.9f, 4.7f, 5.3f, 6f, 5.9f, 5.4f, 5.6f, 5.5f, 4.7f,
            4.2f, 4.5f, 4.7f, 4.4f, 4.8f, 5.7f, 5.8f, 5.5f, 5.8f, 5.9f, 5.2f, 4.5f, 4.7f, 4.7f, 4.2f, 4.4f,
            5.2f, 5.5f, 5.3f, 5.7f, 6.2f, 5.6f, 4.9f, 4.9f, 4.9f, 4.2f, 4.1f, 4.8f, 5.2f, 5f, 5.5f, 6.2f,
        ),
    );

    /** What the 3D calls it. */
    val id: String get() = name.lowercase()

    /** What the frame took that is on the phone in [slot]: a late one stays for as many slots as it took. 0 while it is blank. */
    fun shown(slot: Int): Float = (slot downTo 0).firstOrNull { ms[it] > 0f }
        ?.takeIf { it == slot || it + slotsOf(ms[it]) > slot }
        ?.let { ms[it] } ?: 0f

    companion object {
        /** What a frame may take at 120 Hz, in ms. */
        const val Budget = 1000f / 120f

        fun slotsOf(ms: Float): Int = ceil(ms / Budget).toInt()
    }
}

/** What the chapter on frame times says that Portfolio.kt doesn't, or says in other words. */
object FramesCopy {
    /** What the machine shows, for those who can't see it. */
    const val Scene =
        "A conveyor belt running out from under a phone. Each bar on it is one frame, and its height is how long the " +
            "frame took. A yellow rail above the belt marks the 8.3 ms budget. In Before, a snail rides along on top of the " +
            "late bars. In After, it sits beside the belt and watches."
    const val Lanes = "Which version is on the belt"
    const val Pause = "Pause"
    const val Play = "Play"
    const val Step = "Next frame"
    const val Poke = "Poke the snail"
    const val Scrub = "Scrub the run"

    const val Lead =
        "An onboarding animation, the way I look at it: frame by frame against the 120 Hz budget. The designer’s file " +
            "made the first frame wait while it parsed. Drawn in Compose, the scene is there on its first frame and every " +
            "frame stays under budget."
    val HowTo = listOf(
        "One bar is one frame, slowed down so you can follow it. Its height is how long the frame took.",
        "The yellow rail is 8.3 ms, all the time a frame gets at 120 Hz.",
        "An orange bar took longer, so the phone is stuck on the old picture.",
    )
    const val SmallPrint =
        "The car on the phone is a stand-in for the real animation, and the belt is a schematic in the style of a " +
            "Perfetto trace, so its times only show the pattern. The numbers below are the measured results."

    /** The spaces inside the three amounts don't break. */
    const val Claim =
        "An onboarding animation can go from 3\u00A0MB to 1.1\u00A0MB, draw on its first frame and hold 120\u00A0Hz on a budget phone, " +
            "if you take the designer’s Lottie apart and rebuild it in Compose, matched to their frames pixel by pixel."
    const val Stroke = "Run a finger over it."
    const val Tape = "A tape measure, pulled out under the heading to read its width. The snail is riding on it."
    const val Unmeasured = "Don’t take my word for it."

    /** What to play with. The title only plays for a visitor who hasn't asked for less motion. */
    fun tryIt(titlePlays: Boolean): String = "Tap a bar for its time, or drag the belt. " +
        (if (titlePlays) "Press the title: it gets worse, then it gets better. " else "") + "Please don’t poke the snail."

    /** What the snail says each time it is poked. It stays with the last one. */
    fun snail(run: FrameRun): List<String> = when (run) {
        FrameRun.Before -> listOf("Give it a moment. It’s parsing.", "Still parsing.", "Poking doesn’t make it faster.")
        FrameRun.After -> listOf("It’s off the belt. Nobody has to wait.", "It’s only watching.")
    }

    /** What is written in the machine itself, by the names the scene has for them. In the last one, # is a number. */
    val Signs = mapOf(
        "blank" to "Blank wait while the file parses",
        "none" to "no frame yet",
        "waiting" to "waiting",
        "limit" to "8.3 ms",
        "why" to "a frame, at 120 Hz",
        "under" to "under budget",
        "over" to "# ms over budget",
    )

    fun lane(perf: PerfFigure, run: FrameRun): String = if (run == FrameRun.Before) perf.beforeLane else perf.afterLane

    /** What one frame took, as the drum shows it. */
    fun time(ms: Float): String = when {
        ms <= 0f -> "blank"
        ms > FrameRun.Budget -> "${tenths(ms)} ms, late"
        else -> "${tenths(ms)} ms, on time"
    }

    fun slot(slot: Int, ms: Float): String = "Slot ${slot + 1} of ${FrameRun.Before.ms.size}: ${time(ms)}"

    /** What the small graph of a run shows, for those who can't see it. */
    fun graph(run: FrameRun): String = when (run) {
        FrameRun.Before -> "Before: a long blank wait, then uneven frames, eleven of them over the 8.3 ms line."
        FrameRun.After -> "After: every frame sits under the 8.3 ms line, from the first one."
    }

    /** Where these need two lines, the second sentence has the second one to itself. */
    fun slow(few: Int): String = "$few frames a second. Lovely\u00A0in\u00A0a\u00A0screenshot."
    fun smooth(few: Int, many: Int): String = "$few frames a second, then $many here. Same\u00A0animation."
    fun measured(px: Int): String = "That heading is ${thousands(px)} px wide. I checked."

    /** A figure with its label first, as a list of them is read out. */
    fun stat(stat: Pair<String, String>): String = "${set(stat.second)}: ${stat.first.replace("→", "to")}"

    /** With a printer's quotes and apostrophes, as the page sets all its words. */
    fun set(text: String): String = text.replace('\'', '’')

    private fun thousands(number: Int): String = number.toString().reversed().chunked(3).joinToString(",").reversed()

    private fun tenths(ms: Float): String = (ms * 10).let { (it + 0.5f).toInt() }.let { "${it / 10}.${it % 10}" }
}
