package com.devbot.potfolio.toys

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/*
 * Where everything in the Modules chapter goes, in dp. The heights of its words come in, and places come
 * out, so all of it can be checked without a window.
 */

/** The machine's and the words' sizes in one window. [flat] is without 3D, where only the words are left. */
@Immutable
internal data class ModulesSizes(val m: ToyMetrics, val flat: Boolean) {
    private val desk: Boolean = m.width >= 1000f

    /** The words go by at the left while the machine stays where it is. Narrower, it has a place of its own under the head. */
    val beside: Boolean = desk && !flat

    /** Between the two: the game has its screen and its keys next to each other, and the list has two columns. */
    val two: Boolean = m.width >= 700f && !desk
    val left: Float = m.inset.value
    val room: Float = m.width - left * 2
    val column: Float = if (beside) m.fluid(390f, 35f, 500f) else room

    /** On a laptop's screen the head is a little tighter, so that the game is on the first screen as a whole. */
    private val tight: Boolean = beside && m.height < 940f

    val title: Float = if (desk) m.fluid(64f, 5.95f, 96f) else m.fluid(52f, 13.4f, 104f)
    val titleWidth: Float = if (beside) minOf(title * 6f, room) else room
    val top: Float = if (tight) 92f else if (desk) m.fluid(98f, 7f, 112f) else m.fluid(104f, 7.4f, 112f)
    val lead: Float = if (desk) m.fluid(17f, 1.36f, 20f) else m.fluid(18f, 1.55f, 23f)
    val leadLine: Float = if (desk) 1.38f else 1.42f
    val leadTop: Float = if (tight) 12f else if (desk) 16f else 18f
    val halvesTop: Float = if (tight) 14f else if (desk) 18f else 22f
    val playTop: Float = if (tight) 16f else if (beside) 22f else 26f

    /** The game's card: how wide its screen and what is under it are, and how far those are in from its padding. */
    val screen: Float = if (two) (column - CardEdge - PlayGap * 2) / 2 else column - CardEdge * 2
    val keysInset: Float = if (two) 0f else 6f
    val keys: Float = screen - keysInset * 2
    val field: Float = (keys - FieldGap) / 2

    /** How wide the list's rows are, and the words in one, which start after its badge. */
    val row: Float = if (two) (column - ListEdge * 2 - ColumnGap) / 2 else column - ListEdge * 2
    val listTitle: Float = m.fluid(24f, 2.1f, 30f)

    /** How tall the window onto the machine is. On a phone held sideways all of it has to fit under the nav. */
    fun window(server: Boolean): Float = when {
        beside -> m.height.coerceIn(620f, 1040f)
        m.sideways -> maxOf(300f, m.height - 66f)
        server -> minOf(m.fluid(450f, 117f, 840f), maxOf(400f, m.height - 72f))
        else -> minOf(m.fluid(540f, 146f, 920f), maxOf(440f, m.height - 72f))
    }

    /** The dock lies under the machine, and beside it on a phone held sideways. */
    val dock: Float = if (m.sideways) minOf(m.width / 2, 330f) else minOf(room, 560f)

    /** From the left to the key for L0, where that has no dock to be in. */
    val pull: Float = left + column + RowOut + 4f

    /** Where in its window the machine may be: clear of the words, of a row that sticks out of the list, and of the dock. */
    fun machine(server: Boolean): Rect {
        val height = window(server)
        return when {
            beside -> {
                val all = Rect(left + column + RowOut + Clear, 88f, m.width - maxOf(18f, m.width * 0.022f), height - 26f)
                if (server) all else all.copy(bottom = all.bottom - overPull(all))
            }
            m.sideways -> Rect(left + dock + Clear, 14f, m.width * 0.98f, height - 14f)
            else -> Rect(m.width * 0.02f, 14f, m.width * 0.98f, height - DockHeight - DockFoot)
        }
    }

    /**
     * How much of [room] the tower leaves free below it, so that its cable doesn't come down on the key for L0. It stands in the
     * middle, 0.79 times as wide as it is tall: mostly there is room for the key beside or below it anyway.
     */
    private fun overPull(room: Rect): Float {
        val besideIt = (room.width - room.height * TowerShape) / 2
        val below = (room.height - room.width / TowerShape) / 2
        return if (besideIt > 85f) 0f else ((40f - below) * 2).coerceIn(0f, 62f)
    }

    /** How far down the screen the machine's window is brought for something to happen in it. */
    fun brought(server: Boolean): Float = (m.height - window(server)).coerceIn(0f, 66f)

    companion object {
        const val CardEdge = 14f
        const val PlayGap = 20f
        const val FieldGap = 12f
        const val ListEdge = 8f
        const val ColumnGap = 8f

        /** How far the picked row sticks out, and what stays free between it and the machine. */
        const val RowOut = 22f
        const val Clear = 16f
        const val DockHeight = 86f
        const val DockFoot = 6f
        private const val TowerShape = 0.79f

        /** Below the list, before what comes after it. */
        const val ListFoot = 24f
    }
}

/**
 * The rules of one half: a big one, which two blocks out of the machine stand on, and [small] others. [flat] is without the
 * blocks, which then need no place.
 */
@Immutable
internal data class ModulesRuleSizes(val m: ToyMetrics, val flat: Boolean, val small: Int) {
    val room: Float = m.width - m.inset.value * 2

    /** Above all of them. */
    val top: Float = top(m)
    val title: Float = m.fluid(26f, 2.5f, 38f)
    val bigRoom: Float = room - m.fluid(22f, 2.9f, 44f) - m.fluid(24f, 4f, 60f)

    /** On a phone as large as leaves room for "another feature." on one line. */
    val big: Float = m.fluid(34f, 6.1f, 92f).coerceAtMost(if (m.width < 700f) bigRoom / 9.4f else 92f)
    val bigWidth: Float = minOf(big * 12f, bigRoom)
    val under: Float = m.fluid(18f, 1.75f, 26f)
    val underTop: Float = m.fluid(14f, 1.6f, 24f)
    val words: Float = m.fluid(21f, 1.85f, 28f)
    val corner: Float = m.fluid(26f, 2.8f, 40f)
    val edge: Float = m.fluid(22f, 2.2f, 34f)

    private val across: Boolean = m.width >= 760f
    private val gap = m.fluid(12f, 1.4f, 20f)
    private val card: Float = if (across) (room - gap * (small - 1)) / small else room
    val smallWidth: Float = card - edge * 2

    /** Between the title and the big card, and how far above that the window onto the blocks begins. */
    private val above = if (flat) m.fluid(22f, 2.2f, 32f) else m.fluid(106f, 9.4f, 148f)
    private val lift = m.fluid(112f, 15.4f, 236f)

    /** How far that window reaches up beyond the title, if this is one line. */
    val over: Float = (lift - above - title * 1.08f).coerceAtLeast(0f)

    /** Places them below their title, which is so tall. [big] and [others] are the heights of the words on the cards. */
    fun place(title: Float, big: Float, others: List<Float>): ModulesRulePlaces {
        val first = Rect(0f, title + above, room, title + above + m.fluid(34f, 4.2f, 64f) + big + m.fluid(30f, 3.4f, 52f))
        val down = m.fluid(24f, 1.9f, 28f)
        val tall = others.map { it + edge * 2 }
        var y = first.bottom + down
        val rest = others.indices.map { i ->
            if (across) {
                Rect(Offset(i * (card + gap), y), Size(card, maxOf(tall.max(), m.fluid(140f, 12f, 176f))))
            } else {
                Rect(Offset(0f, y), Size(card, tall[i])).also { y = it.bottom + down }
            }
        }
        val gutter = m.gutter.value
        val right = room + m.fluid(8f, 1.4f, 26f)
        val wide = minOf(room * 0.74f, m.fluid(276f, 52f, 740f))
        return ModulesRulePlaces(
            big = first,
            bigWords = Offset(m.fluid(22f, 2.9f, 44f), first.top + m.fluid(34f, 4.2f, 64f)),
            small = rest,
            blocks = Rect(right - wide, first.top - lift, right, first.top - lift + m.fluid(250f, 34f, 520f)),
            window = Rect(-gutter, first.top - lift, room + gutter, first.bottom + Edge + 4f),
            height = rest.last().bottom,
        )
    }

    /**
     * How far down their window the server's two blocks may hop up to, below a title so [tall]. On a wide page they stand beside
     * its words, which are up to 11.4 em long, and have all of the window.
     */
    fun ceiling(at: ModulesRulePlaces, tall: Float): Float {
        // They are drawn as large as the card is far down, and stand at the right.
        val left = at.blocks.right - (at.big.top - at.blocks.top) / 2.5f * 3.4f
        return if (left > title * 12f) 0f else tall - at.window.top
    }

    companion object {
        /** How thick the cards are. */
        const val Edge = 12f

        fun top(m: ToyMetrics): Float = m.fluid(56f, 6f, 96f)
    }
}

/** The places of the rules: the cards and the words on the big one, where its two [blocks] are, and the [window] onto them. */
internal data class ModulesRulePlaces(
    val big: Rect,
    val bigWords: Offset,
    val small: List<Rect>,
    val blocks: Rect,
    val window: Rect,
    val height: Float,
)

/**
 * How many of the chips so [wide] go into each line, [gap] apart in so much [room]. As many as fit, unless that leaves the last
 * one alone: then the lines are about equally long.
 */
internal fun chipLines(wide: List<Float>, gap: Float, room: Float): List<IntRange> {
    val starts = wide.runningFold(0f) { x, chip -> x + chip + gap }.dropLast(1)
    val ends = starts.zip(wide) { x, chip -> x + chip }
    val full = mutableListOf(0)
    for (chip in 1 until wide.size) if (ends[chip] - starts[full.last()] > room) full += chip
    val first = if (full.size > 1 && full.last() == wide.lastIndex) {
        listOf(0) + balancedBreaks(starts, ends, room, em = room)
    } else {
        full
    }
    return first.mapIndexed { i, chip -> chip..(first.getOrNull(i + 1) ?: wide.size) - 1 }
}
