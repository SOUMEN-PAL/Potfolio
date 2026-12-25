package com.devbot.potfolio.toys

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.floor

/*
 * Where everything in the lighthouse's chapter goes, in dp. As for the Bluetooth chapter, the
 * heights of its words come in and places come out, so all of it can be checked without a window.
 */

/** The first screen's sizes in one window. [flat] is without 3D, where only the word and the lead are left. */
@Immutable
internal data class BeaconSizes(val m: ToyMetrics, val flat: Boolean) {
    /**
     * The word, the scene, the box and the lead are under each other. Else all lie over a scene as large as the window, unless
     * that is so tall that it holds them all under each other too: the scene would float in nothing.
     */
    val stacked: Boolean = m.width <= 1000f || (m.width < 1200f && m.height >= 1100f)

    /** The control box's own parts are under each other too, and not next to each other. */
    val narrow: Boolean = m.width <= 640f

    /** A desk's window with little height, and one with even less. Both have a tighter control box. */
    val low: Boolean = !stacked && m.height <= 830f
    val lowest: Boolean = low && m.height < 748f

    private val left = if (stacked) m.gutter.value else m.inset.value
    val room: Float = m.width - left * 2

    /** The word is 4.3 times as wide as its letters are high, so this sets it from side to side. */
    val word: Float = room / 4.3f
    val top: Float = if (stacked) 80f else 74f
    private val wordHeight = word * WordLine

    /** The word's own box, moved out so that the B's stem and not the air before it is on the margin. */
    val wordBox: Rect = Rect(Offset(left - word * 0.045f, top), Size(word * 4.27f, wordHeight))

    val lead: Float = if (stacked) m.fluid(18f, 2.6f, 22f) else m.fluid(17f, 1.36f, 19.6f)
    val leadLine: Float = if (low) 1.34f else 1.4f
    val leadWidth: Float = if (stacked) room else minOf(m.width * 0.348f, 502f)
    val leadBalanced: Boolean = m.width <= 1280f

    val boxWidth: Float = if (stacked) room else m.fluid(344f, 27.5f, 396f)

    fun place(lead: Float, box: Float): BeaconPlaces {
        val under = top + wordHeight
        if (flat) {
            val at = Offset(left, under + if (stacked) 28f else 22f)
            return BeaconPlaces(wordBox.topLeft, at, null, null, 0f, at.y + lead)
        }
        if (stacked) {
            // The tray's foot goes a little under the box. Where the box would only just end below the window, the scene is a
            // little smaller, or what it says of a message couldn't be seen.
            val full = under + m.fluid(356f, 64.6f, 490f) + 24f
            val within = m.height - 14f - box
            val foot = if (within >= under + 380f) minOf(full, within) else full
            val boxAt = Offset(left, foot - if (narrow) 14f else 10f)
            val leadAt = Offset(left, boxAt.y + box + 44f)
            return BeaconPlaces(wordBox.topLeft, leadAt, boxAt, sceneTo(foot), foot, leadAt.y + lead)
        }
        val leadAt = Offset(left, under + if (lowest) 10f else if (low) 15f else 22f)
        val below = if (lowest) 15f else if (low) 19f else (m.height * 0.05f).coerceIn(20f, 50f)
        val height = maxOf(m.height.coerceIn(716f, 1000f), leadAt.y + lead + 8f + box + below)
        return BeaconPlaces(wordBox.topLeft, leadAt, Offset(left, height - below - box), sceneTo(height), height, height)
    }

    /** The scene goes on under what follows, or the tray's shadow would end in a straight line. */
    private fun sceneTo(foot: Float) = Rect(0f, 0f, m.width, foot + 70f)

    companion object {
        const val WordLine = 0.8f
    }
}

/**
 * The first screen's places. Without 3D there is no [scene], and no [box] to play it with. [foot] is where the scene's tray
 * ends.
 */
internal data class BeaconPlaces(
    val word: Offset,
    val lead: Offset,
    val box: Offset?,
    val scene: Rect?,
    val foot: Float,
    val height: Float,
)

/**
 * How far to scroll, from [scrolled], so that what is from [top] to [bottom] of the page is all between the nav and the
 * window's end. If it has gone under the nav, the page goes back to [start], where the chapter starts, as long as that shows
 * all of it too: then the lamp and the gull are in the window as well.
 */
internal fun beaconScrollTo(start: Float, foot: Float, top: Float, bottom: Float, scrolled: Float, window: Float, nav: Float): Float = when {
    top < scrolled + nav && bottom - start <= window ->
        if (minOf(foot, scrolled + window) - maxOf(start, scrolled) < (foot - start) * 0.55f) start else scrolled
    // What is too tall for that shows its top.
    top < scrolled + nav || bottom - top > window - nav -> top - nav
    bottom > scrolled + window -> bottom - window
    else -> scrolled
}

/**
 * Shares [room] among keys that want to be so [wide]: each gets as much more, or gives up its share of what is missing. None
 * gets less than its longest word needs, which is in [least].
 */
internal fun beaconShares(wide: List<Float>, least: List<Float>, room: Float): List<Float> {
    val free = room - wide.sum()
    if (free >= 0) return wide.map { it + free / wide.size }
    // Those that can't give any more leave the rest to the others.
    val done = mutableSetOf<Int>()
    while (true) {
        val rest = wide.indices - done
        val over = wide.sum() - room - done.sumOf { (wide[it] - least[it]).toDouble() }.toFloat()
        val whole = rest.sumOf { wide[it].toDouble() }.toFloat()
        val now = wide.indices.map { if (it in done) least[it] else wide[it] - over * wide[it] / whole }
        val short = rest.filter { now[it] < least[it] }
        if (short.isEmpty() || short.size == rest.size) return now
        done += short
    }
}

/** The dark card with its two numbers and the wall of 400 pegs, in a column [room] wide. */
@Immutable
internal data class BeaconWallSizes(val m: ToyMetrics, val room: Float) {
    private val wide = m.width > 1000f
    val narrow: Boolean = m.width <= 640f
    val edge: Float = m.fluid(26f, 4f, 58f)
    val corner: Float = m.fluid(26f, 3f, 44f)
    val inner: Float = room - edge * 2
    val title: Float = if (wide) m.fluid(30f, 3.72f, 53f) else m.fluid(29f, 5.1f, 48f)

    val cols: Int = if (wide) 40 else if (narrow) 20 else 25
    val rows: Int = 400 / cols

    /** A tray's rim. */
    val rim: Float = if (narrow) 8f else 9f
    val number: Float = if (wide) m.fluid(44f, 5.9f, 84f) else if (narrow) 50f else m.width * 0.074f
    val gull: Float = if (narrow) 112f else m.fluid(104f, 9.4f, 136f)

    /** How much room a peg has. */
    private val cell: Float = when {
        wide -> (inner - minOf(m.width * 0.198f, 284f)) / 40
        narrow -> (inner - rim * 2) / 20
        else -> (inner - m.width * 0.26f) / 25
    }

    /** The pegs are drawn once and then copied, so each has whole pixels. */
    fun peg(density: Float): Int = maxOf(4, floor(cell * density + 0.02f).toInt())

    /** Places them, given the [density] of the screen and how [wide] the first number is. */
    fun place(density: Float, wide: Float): BeaconWallPlaces {
        val peg = peg(density) / density
        val tall = number * NumberLine
        val one = peg + rim * 2
        val gap = m.fluid(18f, 1.9f, 28f)
        // The tray keeps its height when its pegs are rounded down, and has them in its middle.
        val wall = Size(if (narrow) inner else peg * cols + rim * 2, cell * rows + rim * 2)
        val x = inner - wall.width
        val first = maxOf(tall, one)
        val secondTop = first + gap
        val wallTop = if (narrow) secondTop + tall + gap else secondTop
        val wallAt = Rect(Offset(x, wallTop), wall)
        val rounded = (wall.height - rim * 2 - peg * rows) / 2
        val right = if (narrow) 2f else m.fluid(10f, 3f, 40f)
        return BeaconWallPlaces(
            before = Offset(0f, (first - tall) / 2),
            one = Rect(Offset(if (narrow) wide + 18f else x, (first - one) / 2), Size(one, one)),
            after = Offset(0f, if (narrow) secondTop else wallTop + (wall.height - tall) / 2),
            wall = wallAt,
            // He stands on the first row.
            gull = Rect(Offset(inner - right - gull, wallTop + rounded + 5f - gull), Size(gull, gull)),
            height = wallAt.bottom,
        )
    }

    companion object {
        const val NumberLine = 0.86f
    }
}

/** From the board's top left: the two numbers, the tray with [one] peg, the wall, and the gull on it. */
internal data class BeaconWallPlaces(
    val before: Offset,
    val one: Rect,
    val after: Offset,
    val wall: Rect,
    val gull: Rect,
    val height: Float,
)

/** The story behind it and the three parts, which share the edges of their columns on a desk. */
@Immutable
internal data class BeaconPartsSizes(val m: ToyMetrics, val room: Float) {
    val wide: Boolean = m.width > 1000f
    val narrow: Boolean = m.width <= 640f
    private val first = (room - Gap) * 1.72f / 3.75f

    val storySize: Float = if (wide) m.fluid(17f, 1.53f, 22f) else m.fluid(17f, 2.4f, 21f)
    val storyWidth: Float = if (wide) first - m.fluid(12f, 3.4f, 48f) else if (narrow) room else (room - 32f) / 2
    val quoteSize: Float = if (wide) m.fluid(26f, 3.45f, 49f) else m.fluid(27f, 5.1f, 50f)

    /** Between the two widths, the tower on the first card reaches up past the quote, whose words keep to its left. */
    val quoteWidth: Float = if (wide) room - first - Gap else if (narrow) room else room * 0.62f
    val quoteX: Float = if (wide) first + Gap else 0f

    val edge: Float = if (narrow) 26f else 30f

    /** How wide the three cards are. */
    val cards: List<Float> = when {
        wide -> ((room - Gap * 2) / 3.72f).let { listOf(it * 1.72f, it, it) }
        narrow -> List(3) { room }
        else -> listOf(room, (room - Gap) / 2, (room - Gap) / 2)
    }
    val sdkTitle: Float = if (narrow) 35f else m.fluid(34f, 3.8f, 54f)
    val sdkWords: Float = (cards[0] - edge * 2) * if (wide) 0.51f else if (narrow) 1f else 0.54f

    /** The names of the two small cards, the longer of which just fits in its card. */
    val title: Float = minOf(if (narrow) 25f else m.fluid(20f, 1.86f, 26f), (cards[1] - edge * 2) / LongName)

    /**
     * The tower, on the card's box of code or, on a phone, on top of all the card holds. It is 3 wide and 4 high, and always
     * tall enough to stand out of its card.
     */
    val tower: Float = if (narrow) room else if (wide) maxOf(cards[0] * 0.56f, 272f) else cards[0] * 0.44f

    /** On a phone the tower stands on top of all else in its card, and starts this far above it. */
    val towerTop: Float = -(room - edge * 2) * 0.3f

    /** How far the pictures of the two small cards stand out of them, and how much of each is empty at its foot. */
    val rise: Float = (cards[1] - edge * 2) * if (wide) 0.3f else 0.24f
    val pictureFoot: Float = (cards[1] - edge * 2) * 0.06f

    companion object {
        const val Gap = 20f

        /** How wide "beacon-compose" and "Beacon Web SDK" are at most, for the height of their letters. */
        const val LongName = 10.15f
    }
}
