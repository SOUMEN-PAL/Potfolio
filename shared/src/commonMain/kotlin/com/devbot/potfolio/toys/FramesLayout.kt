package com.devbot.potfolio.toys

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/*
 * Where everything in the chapter on frame times goes, in dp. The heights of its words come in, and places come out, so all of it
 * can be checked without a window. The machine's own place is worked out in FramesView.kt.
 */

/** The chapter's sizes in one window. [flat] is without 3D, where both runs are drawn as graphs and there is nothing to play. */
@Immutable
internal data class FramesSizes(val m: ToyMetrics, val flat: Boolean) {
    /** The machine has the whole first screen, with title and controls on it. Narrower, the three are under each other. */
    val wide: Boolean = m.width > 1000f

    /** The controls have a card of their own there, as there is no empty floor for them to stand on. */
    val card: Boolean = wide && !flat && m.width <= 1300f

    /** The words' column, from side to side, and its twelve columns. */
    val room: Float = m.inset.value.let { m.width - it * 2 }
    private val twelfth = (room - Gap * 11) / 12
    private fun columns(count: Int): Float = twelfth * count + Gap * (count - 1)
    private val ninth = columns(8) + Gap

    // The first screen.
    val title: Float = if (wide) m.fluid(84f, 8.6f, 136f) else m.width * 0.12f
    val titleRoom: Float = if (wide) minOf(title * 9.4f, room) else room
    private val top: Float = if (wide) (m.height * 0.114f).coerceIn(92f, 124f) else if (m.small) 84f else 92f

    /** Where the title starts. It is as far down in a window onto the machine that begins at the chapter's top. */
    val titleAt: Offset = Offset(m.inset.value - title * Stem, top)
    private val screen: Float = maxOf(m.height.coerceIn(780f, 1080f), if (card) 860f else 0f)

    /** The controls' width, and the edge around what is in them. */
    val deck: Float = if (flat) room else if (card) 436f else if (wide) maxOf(412f, columns(4)) else m.width
    val deckEdge: Float = if (flat) 24f else if (card) 12f else if (wide) 0f else m.gutter.value
    val deckRoom: Float = deck - deckEdge * 2
    val keyGap: Float = if (card) 12f else 16f

    /** On a phone the keys for the two versions have two lines. */
    val lane: Float = if (m.small) 56f else 48f

    val lead: Float = if (wide) m.fluid(24f, 2.36f, 34f) else m.fluid(21f, 3.2f, 30f)
    val leadRoom: Float = if (wide) columns(7) else room
    val howRoom: Float = if (wide) columns(4) else room

    /** Places the first screen's parts and the words under it, given how tall they are. */
    fun first(title: Float, deck: Float, read: Float, how: Float): FramesFirst {
        val left = m.inset.value
        val under = top + title
        if (flat) {
            val graphs = Rect(Offset(left, under + 40f), Size(room, deck))
            val lead = Offset(left, graphs.bottom + if (wide) 40f else 80f)
            val list = if (wide) Offset(left + ninth, lead.y) else Offset(left, lead.y + read + 74f)
            return FramesFirst(titleAt, Rect.Zero, graphs, lead, list, maxOf(lead.y + read, list.y + how))
        }
        if (wide) {
            // The machine goes on below the first screen, so the belt leaves it by the side and not at a cut. The lead makes way.
            val end = m.width - left + if (card) 4f else 0f
            val controls = Rect(Offset(end - this.deck, screen - 28f - deck), Size(this.deck, deck))
            val lead = Offset(left, screen + 190f)
            val list = Offset(left + ninth, screen + 28f)
            val foot = maxOf(lead.y + read, list.y + how)
            return FramesFirst(titleAt, Rect(0f, 0f, m.width, screen + Spill), controls, lead, list, foot)
        }
        val tall = if (m.small) m.fluid(430f, 118f, 520f) else minOf(m.width * 0.84f, m.height * 0.58f).coerceIn(440f, 720f)
        val lap = if (m.small) 4f else (m.width * 0.04f).coerceIn(14f, 40f)
        val belt = Rect(Offset(0f, under - lap), Size(m.width, tall))
        val controls = Rect(Offset(0f, belt.bottom - ConsoleLap), Size(m.width, deck))
        val lead = Offset(left, controls.bottom + 40f)
        val list = Offset(left, lead.y + read + 34f)
        return FramesFirst(titleAt, belt, controls, lead, list, list.y + how)
    }

    // The measured numbers, the quote and the claim.
    val cardCorner: Float = if (wide) 40f else 32f
    val statEdge: Float = m.fluid(22f, 2.4f, 36f)
    val quoteEdge: Float = m.fluid(24f, 2.9f, 44f)
    val stat: Float = if (wide) m.fluid(56f, 7.6f, 118f) else m.width * if (m.small) 0.145f else 0.071f
    val zero: Float = if (wide) m.fluid(230f, 36f, 530f) else m.width * if (m.small) 0.78f else 0.33f
    val label: Float = m.fluid(18f, 1.85f, 27f)
    val quote: Float = if (wide) m.fluid(27f, 3.55f, 52f) else m.width * if (m.small) 0.071f else 0.046f
    val claim: Float = if (wide) m.fluid(20f, 1.95f, 28f) else m.fluid(20f, 2.8f, 26f)
    val zeroRoom: Float = if (m.small) room else columns(5)
    val statRoom: Float = if (m.small) room else columns(7)
    val quoteRoom: Float = if (wide) columns(7) else room
    val claimRoom: Float = if (wide) columns(5) else room

    /** The tiles under the zero, one for each frame of a second, are this many across; the other way there are 120 to share. */
    val across: Int = if (wide || m.small) 20 else 12
    val tileGap: Float = if (wide) m.fluid(3f, 0.45f, 6f) else if (m.small) 3f else 6f
    val tile: Float = (zeroRoom - statEdge * 2 - tileGap * (across - 1)) / across
    private val tiles: Float = (120 / across).let { tile * it + tileGap * (it - 1) }
    val brick: Float = m.fluid(26f, 2.9f, 42f)

    /** The three cards' own heights with labels so [tall]: what is on them, a gap and the label. */
    private fun stats(tall: List<Float>): List<Float> {
        val number = stat * 0.92f
        return listOf(zero * 0.8f + 18f + 14f + tiles, number + 18f + brick * 2 + 10f + 8f, number)
            .mapIndexed { i, art -> art + 22f + tall[i] + statEdge * 2 }
    }

    /** Places the five cards, given how tall the three labels, the quote with its source, and the claim are. */
    fun numbers(labels: List<Float>, quote: Float, claim: Float): FramesNumbers {
        val start = m.fluid(72f, 7f, 104f)
        val (zero, size, diff) = stats(labels)
        val said = quote + quoteEdge * 2
        val claimed = claim + quoteEdge * 2
        if (m.small) {
            var y = start
            val cards = listOf(zero, size, diff, said, claimed).map { tall ->
                Rect(Offset(0f, y), Size(room, tall)).also { y = it.bottom + 28f }
            }
            return FramesNumbers(cards, cards.last().bottom)
        }
        val gap = 32f
        val height = maxOf(zero, size + gap + diff)
        // What the two on the right have too little is shared between them.
        val more = (height - size - gap - diff) / 2
        val x = zeroRoom + Gap
        val first = Rect(Offset(0f, start), Size(zeroRoom, height))
        val second = Rect(Offset(x, start), Size(statRoom, size + more))
        val third = Rect(Offset(x, second.bottom + gap), Size(statRoom, diff + more))
        val row = first.bottom + gap
        val fourth = Rect(Offset(0f, row), Size(quoteRoom, if (wide) maxOf(said, claimed) else said))
        val fifth = if (wide) {
            Rect(Offset(quoteRoom + Gap, row), Size(claimRoom, fourth.height))
        } else {
            Rect(Offset(0f, fourth.bottom + gap), Size(room, claimed))
        }
        return FramesNumbers(listOf(first, second, third, fourth, fifth), fifth.bottom)
    }

    // The two principles.
    val principle: Float = if (wide) m.fluid(46f, 6.3f, 91f) else m.width * 0.1f
    val principleRoom: Float = if (wide) columns(8) else room
    private val noteLeft: Float = if (wide) ninth else if (m.small) 0f else columns(4) + Gap
    val noteRoom: Float = room - noteLeft

    /** Places the principles, given how tall their headings and the words that go with them are. */
    fun creed(soft: Float, softNote: Float, measured: Float, measuredNote: Float): FramesCreed {
        val start = m.fluid(84f, 8.4f, 128f)
        val between = m.fluid(52f, 5.8f, 84f)
        val row = if (m.small) 18f else 22f
        val floor = measured + principle * 0.92f
        if (!wide) {
            val foot = if (m.small) 0f else rule * 0.5f
            val note = start + soft + row
            val second = note + softNote + foot + between
            val tape = Rect(-m.gutter.value, second - principle * 0.45f, room + m.gutter.value, second + floor)
            val last = second + (if (flat) measured else floor) + row
            return FramesCreed(
                Offset(-principle * SoftStem, start),
                Offset(noteLeft, note),
                Offset(-principle * Stem, second),
                Offset(noteLeft, last),
                tape,
                last + measuredNote + foot,
            )
        }
        // The words stand on the level of the heading's last line; the tape under the second heading lifts them by as much.
        val first = maxOf(soft, softNote + rule * 0.5f)
        val second = start + first + between
        val lift = if (flat) rule * 0.5f else rule * 1.4f
        val tall = maxOf(if (flat) measured else floor, measuredNote + lift)
        return FramesCreed(
            Offset(-principle * SoftStem, start + first - soft),
            Offset(noteLeft, start + first - rule * 0.5f - softNote),
            Offset(-principle * Stem, second + tall - if (flat) measured else floor),
            Offset(noteLeft, second + tall - lift - measuredNote),
            Rect(-m.gutter.value, second - principle * 0.45f, principleRoom + Gap, second + tall),
            second + tall,
        )
    }

    /** The size of the words that go with a rule or a principle. */
    val rule: Float get() = m.fluid(18f, 1.45f, 21f)

    val foot: Float = m.fluid(64f, 6.4f, 104f)

    companion object {
        const val Gap = 20f

        /** How far the machine's window goes on under the first screen, where the title and the controls are on it. */
        const val Spill = 210f

        /** How far the controls lie over the machine where they are under it. */
        const val ConsoleLap = 34f

        /** What is left of the first letter's stem, as a share of its size: moved by it, it stands on the column's edge. */
        const val Stem = 0.045f
        private const val SoftStem = 0.01f
    }
}

/** The first screen's places. Without 3D there is no [belt], and the [deck] has the two graphs. */
internal data class FramesFirst(
    val title: Offset,
    val belt: Rect,
    val deck: Rect,
    val read: Offset,
    val how: Offset,
    val height: Float,
)

/** The zero, the size, the difference, the quote and the claim, from the top left of their column. */
internal data class FramesNumbers(val cards: List<Rect>, val height: Float)

/** The two headings, the words that go with each, and the [tape]'s window, which the second heading lies on. */
internal data class FramesCreed(
    val soft: Offset,
    val softNote: Offset,
    val measured: Offset,
    val measuredNote: Offset,
    val tape: Rect,
    val height: Float,
)

/**
 * How far the page must be scrolled down the chapter, where the machine has the first screen, for a window [tall] to show the
 * snail's place in After and all of the controls. In a low one they are under its foot at first.
 */
internal fun FramesFirst.lowest(tall: Float): Float = (deck.bottom + 14f - tall).coerceAtLeast(0f)

/** What the scene of the tape is told of its heading: from where to where it goes in the window, and its font size. */
internal fun tapeWords(left: Float, width: Float, size: Float): String =
    listOf(left, left + width, size).joinToString(",") { fixed(it, 2) }

/** The machine for these places, given the [ink] of the title from its own top left. */
internal fun FramesFirst.view(sizes: FramesSizes, ink: List<Rect>): FramesView {
    val from = belt.topLeft
    return FramesView.of(
        belt.size,
        if (sizes.wide) FramesSizes.Spill else 0f,
        ink.map { it.translate(title - from) },
        deck.translate(-from),
        sizes.card,
    )
}

/** The belt's first legs are this far from the middle of the drum, and the next ones as far again: `legs` in the scene. */
private const val LegsApart = 3.1f

/** Where the snail sits in After, and where Pip hides: their feet on the screen, clear of the controls. */
internal fun FramesView.floorSpots(controls: Rect): Pair<Offset, Offset> {
    val snail = pose.snail
    val pip = pose.pip
    if (snail == null || pip == null) {
        val sits = Offset(controls.left - 165f, window.height - spill - 34f)
        // Under the near edge of the belt, as near to the controls as he can be seen, but not at one of its legs or by the snail.
        val gap = generateSequence(-4f) { it - 0.1f }
            .filter { (it + LegsApart) % LegsApart in -LegsApart + 0.6f..-0.6f }
            .map { see(onBelt(it, 0f, 0.8f)) }
            .first { it.x <= controls.left - 55f && (it - sits).getDistance() > 110f }
        return sits to gap
    }
    // Shares of the picture as the pose makes it. They stay on their spot of the floor when it is made smaller.
    fun placed(share: Offset) = copy(zoom = 1f, shift = Offset.Zero)
        .floorAt(Offset(window.width * share.x, window.height * share.y)).let(::see)
    return placed(snail) to placed(pip)
}
