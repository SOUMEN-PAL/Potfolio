package com.devbot.potfolio.toys

import androidx.compose.runtime.Stable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import com.devbot.potfolio.content.ToySection
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Keeps the reader at what they were reading when the window gets another size, as when a phone is turned, or when the
 * 3D goes away. The page is another height then, so its old scroll is somewhere else in it: a whole chapter away on a phone.
 *
 * A browser does this for its own elements, but this page is only a picture to it. So every [ToyText] on the page says where
 * it is, and the one nearest the middle of the window comes back to where it was.
 */
@Stable
internal class ReadersPlace(private val page: ToyPageState) {
    private val words = mutableMapOf<String, LayoutCoordinates>()
    private val rests = mutableMapOf<ToySection, () -> List<Int>>()
    private val landings = mutableMapOf<ToySection, List<Landing>>()
    private var column: LayoutCoordinates? = null

    /** What to put back, the likeliest first, and where the scroll was left the last time. */
    private var spots = emptyList<Spot>()

    /** The chapter they are in. Putting them back never takes them up out of it. */
    private var chapter = ToySection.Top
    private var left = Int.MIN_VALUE / 2
    private var due = false

    fun saw(text: String, at: LayoutCoordinates) {
        words[text] = at
    }

    /**
     * For a chapter whose words go by under something that stands still, so that the middle of the window says little. It has
     * [places] of its own to rest at, down the page in pixels: who is between two of them stays as far between them. The first is
     * the chapter's start and the last its end. Each of the others has one of the [landings], for the keyboard of who comes there.
     */
    fun restsAt(section: ToySection, landings: List<Landing>, places: () -> List<Int>) {
        rests[section] = places
        this.landings[section] = landings
    }

    /** The [n]th of those places, or null if the chapter has none, or not so many. */
    fun restOf(section: ToySection, n: Int): Int? = rests[section]?.invoke()?.getOrNull(n)

    /** Where the keyboard goes there. Null for the chapter's start: that has the chapter's own. */
    fun landingOf(section: ToySection, n: Int): Landing? = landings[section]?.getOrNull(n - 1)

    /** Takes down where the reader is. The page calls it while it is composed anew, when all is still where they last saw it. */
    fun hold() = Snapshot.withoutReadObservation {
        if (column == null) return@withoutReadObservation
        // On the way to a chapter, they are there as good as already.
        val at = page.bound
        // While they don't scroll, it stays the same spot, or a window dragged by its edge would wear it down. A pixel or two is
        // no scroll of theirs: Compose keeps an element for screen readers in step, which knows no parts of a dp.
        if (abs(at - left) > 2) {
            spots = look(at)
            chapter = ToySection.entries.lastOrNull { section -> placeOf(section)?.let { it.top <= at } == true } ?: ToySection.Top
        }
        due = spots.isNotEmpty()
    }

    /** Goes there again. For when everything is in its new place in the page's [column]. */
    fun restore(column: LayoutCoordinates) {
        this.column = column
        if (!due) return
        due = false
        val window = page.scroll.viewportSize
        val y = spots.firstNotNullOfOrNull { spot -> placeOf(spot.of)?.let { spot.scroll(it, window) } } ?: return
        page.jumpTo(maxOf(y, page.topOf(chapter)))
        left = page.scroll.value
        // Or the page would be drawn once with the old scroll.
        Snapshot.sendApplyNotifications()
    }

    private fun look(at: Int): List<Spot> {
        words.entries.removeAll { !it.value.isAttached }
        // At the top of a chapter it is the chapter they came for.
        ToySection.entries.firstOrNull { section -> placeOf(section)?.let { abs(it.top - at) <= 1f } == true }
            ?.let { return listOf(Spot(it, through = 0f, down = 0f)) }
        val way = rests.firstNotNullOfOrNull { (section, places) -> spotBetween(section, places(), at) }
        // Without 3D a chapter may have no such places any more. Then the words say it.
        val places = words.keys.mapNotNull { text -> placeOf(text)?.let { text to it } }
        return listOfNotNull(way) + spotsNear(places, at, page.scroll.viewportSize)
    }

    private fun placeOf(of: Any): Span? {
        if (of is ToySection) return page.topOf(of).takeIf { it > 0 || of == ToySection.Top }?.let { Span(it.toFloat(), 0f) }
        if (of is Way) return rests[of.section]?.invoke()?.let(of::span)
        val at = words[of]?.takeIf { it.isAttached } ?: return null
        val top = column?.takeIf { it.isAttached }?.positionInRoot()?.y ?: return null
        return Span(at.positionInRoot().y - top, at.size.height.toFloat())
    }
}

/** From where to where something goes down the page, in pixels. */
internal data class Span(val top: Float, val height: Float)

/** The part of a chapter from its resting place [n] to the next. */
internal data class Way(val section: ToySection, val n: Int) {
    fun span(places: List<Int>): Span? =
        if (n + 1 < places.size) Span(places[n].toFloat(), (places[n + 1] - places[n]).toFloat()) else null
}

/** A point [through] so much of the words or chapter it is [of], which is [down] so much of the window. Both are 0 to 1. */
internal data class Spot(val of: Any, val through: Float, val down: Float) {
    /** How far to scroll so that it is there again, now that it is [at] a new place. */
    fun scroll(at: Span, window: Int): Int = (at.top + at.height * through - window * down).roundToInt()
}

/** Where a page scrolled to [scrolled] is between the resting [places] of this [section]. Null before and after them. */
internal fun spotBetween(section: ToySection, places: List<Int>, scrolled: Int): Spot? {
    val way = Way(section, places.indexOfLast { it <= scrolled }.takeIf { it >= 0 } ?: return null)
    val at = way.span(places)?.takeIf { it.height > 0f } ?: return null
    return Spot(way, through = (scrolled - at.top) / at.height, down = 0f)
}

/**
 * Where a page scrolled to [scrolled] is, by the [places] nearest the middle of its [window]. Any of them will do, and the
 * first is best.
 */
internal fun spotsNear(places: List<Pair<Any, Span>>, scrolled: Int, window: Int): List<Spot> {
    val middle = scrolled + window / 2f
    return places
        .map { (of, at) -> Triple(of, at, middle.coerceIn(at.top, at.top + at.height)) }
        .sortedBy { (_, _, point) -> abs(point - middle) }
        .take(8)
        .map { (of, at, point) ->
            Spot(of, through = if (at.height > 0f) (point - at.top) / at.height else 0f, down = (point - scrolled) / window)
        }
}

/** The page's own, for the words on it. Words that don't go by with the page, such as the nav's, have none. */
internal val LocalReadersPlace = staticCompositionLocalOf<ReadersPlace?> { null }

/** Tells the [place] where this is, which is called [text]. */
internal fun Modifier.seenBy(place: ReadersPlace?, text: String): Modifier =
    if (place == null) this else onPlaced { place.saw(text, it) }
