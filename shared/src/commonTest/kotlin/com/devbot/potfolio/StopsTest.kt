package com.devbot.potfolio

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.BroadcastFrameClock
import com.devbot.potfolio.toys.Heading
import com.devbot.potfolio.toys.StepTrack
import com.devbot.potfolio.toys.Stops
import com.devbot.potfolio.toys.Touch
import com.devbot.potfolio.toys.ToyPageState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** One swipe is one layer, in the opening of a narrow window. */
class StopsTest {
    /** Phones from small to large, in dp: how tall the window is, and how far down the first screen's words reach. */
    private val phones = listOf(568f to 440f, 640f to 445f, 664f to 470f, 793f to 480f, 844f to 470f, 932f to 520f).map { (window, words) ->
        StepTrack(window, words, caption = 190f, layers = 5)
    }
    private val phone = phones[4].stops()

    /** How far a thumb drags the page, and how far that would then go on by itself. From a slow short one to a quick long one, in dp. */
    private val swipes = listOf(110f to 60f, 200f to 260f, 260f to 400f, 292f to 580f, 292f to 1_075f, 330f to 1_300f, 60f to 700f, 250f to 2_100f)

    private fun StepTrack.stops() = stops(top = 0, density = 1f)

    private fun Stops.swiped(from: Float, drag: Float, swing: Float): Float {
        val at = from + follow(Touch(from), from, drag)
        // Left alone it scrolls on, though no further up than the page's top.
        return after(Touch(from), at, at + swing) ?: (at + swing).coerceAtLeast(0f)
    }

    @Test
    fun oneSwipeIsOneLayer() {
        for (track in phones) {
            val stops = track.stops()
            val way = listOf(0f) + stops.places
            for ((drag, swing) in swipes) {
                for (i in 0 until way.lastIndex) {
                    val what = "$i by $drag and $swing in ${track.window}"
                    if (i > 0 || drag + swing > stops.door) assertEquals(way[i + 1], stops.swiped(way[i], drag, swing), "down from $what")
                    assertEquals(way[i], stops.swiped(way[i + 1], -drag, -swing), "up to $what")
                }
            }
        }
    }

    @Test
    fun whoComesFromTheFirstScreenMeetsTheSentenceFirst() {
        for (track in phones) {
            val stops = track.stops()
            assertEquals(track.sentence, stops.swiped(0f, 292f, 900f))
            // A little one stays on the first screen, wherever that ends.
            assertNull(stops.after(Touch(0f), at = 90f, natural = 200f))
            assertTrue(stops.door > 200f)
        }
    }

    /** Between the first screen's words and the sentence there is nothing to read. */
    @Test
    fun thePageNeverRestsWithoutWords() {
        for (track in phones) {
            val stops = track.stops()
            assertTrue(track.words - stops.door > 150f, "the first screen's words still show at the door")
            for (y in stops.door.toInt() + 1 until track.sentence.toInt() - 5) {
                val at = y.toFloat()
                for (way in -1..1) assertTrue(stops.onwards(at, way) in listOf(0f, track.sentence), "a wheel left it at $y")
                for (from in listOf(0f, track.sentence)) {
                    assertTrue(stops.after(Touch(from), at, natural = at) in listOf(0f, track.sentence), "a finger from $from left it at $y")
                }
                assertEquals(0f, stops.after(Touch(track.sentence), at, natural = at - 60))
            }
            assertEquals(0f, stops.next(track.sentence, track.sentence - 40))
        }
    }

    /** Who reads the first screen in two gentle drags is not thrown back to its top. */
    @Test
    fun aSecondLittleDragStaysOnTheFirstScreen() {
        for (track in phones) {
            val stops = track.stops()
            for (from in 20..stops.door.toInt() step 10) {
                for (at in stops.door.toInt() + 1 until track.sentence.toInt() step 7) {
                    val goal = stops.after(Touch(from.toFloat()), at.toFloat(), natural = at.toFloat())
                    assertTrue(goal == stops.door || goal == track.sentence, "from $from to $at in ${track.window} ends at $goal")
                }
            }
            assertEquals(stops.door, stops.after(Touch(130f), at = stops.door - 4, natural = stops.door + 6))
        }
    }

    /** The page stands on whole pixels. Rounded to one, a place it was sent to must still be a place to stay. */
    @Test
    fun whereASwipeEndsThePageStays() {
        for (track in phones) for (density in listOf(1f, 2f, 2.625f, 3f)) for (words in 0..9) {
            val stops = track.copy(words = track.words + words * 0.37f).stops(top = 0, density)
            for (goal in stops.places + stops.door) for (way in -1..1) {
                assertNull(stops.onwards(goal.roundToInt().toFloat(), way), "$goal of $stops")
            }
        }
    }

    @Test
    fun aLongSlowDragFromTheFirstScreenMeetsTheSentenceToo() {
        for (track in phones) {
            val stops = track.stops()
            val further = track.sentence + (stops.places[1] - track.sentence) * 0.4f
            for (at in listOf(track.sentence + 2, further)) for (from in listOf(stops.door, stops.door * 0.6f)) {
                assertEquals(track.sentence, stops.after(Touch(from), at, natural = at), "from $from to $at in ${track.window}")
            }
        }
    }

    /** Down past the first screen's end, and a little back: not all the way to the top. */
    @Test
    fun aFingerThatTurnsRoundThereStaysOnTheFirstScreen() {
        for (track in phones) {
            val stops = track.stops()
            for (from in listOf(stops.door, stops.door - 50)) {
                assertEquals(stops.door, stops.after(Touch(from), at = stops.door + 36, natural = stops.door + 16))
                assertNull(stops.after(Touch(from), at = stops.door + 36, natural = stops.door - 24))
            }
            assertEquals(0f, stops.after(Touch(0f), at = stops.door + 36, natural = stops.door + 16))
        }
    }

    @Test
    fun aSlowPullOfTheLastLayerPutsItInPlace() {
        val last = phone.places.last()
        for (from in listOf(last + 49, last + 300)) assertEquals(last, phone.after(Touch(from), at = last + 10, natural = last - 5))
    }

    /** On the way back to a layer from far below, a swipe there is one of that chapter. */
    @Test
    fun whoCatchesThePageFarBelowScrollsThere() {
        assertNull(phone.after(Touch(at = 9_000f, to = phone.places[2]), at = 8_900f, natural = 8_600f))
        assertNull(phone.after(Touch(at = 9_000f, to = 0f), at = 9_040f, natural = 9_010f))
    }

    @Test
    fun whoLeavesIsLetGo() {
        val last = phone.places.last()
        // Down to the next chapter.
        assertNull(phone.after(Touch(last), at = last + 200, natural = last + 700))
        // Within the next chapter the page is as always, and from there the last layer comes first.
        assertNull(phone.after(Touch(last + 900), at = last + 700, natural = last + 300))
        assertEquals(last, phone.after(Touch(last + 500), at = last + 250, natural = last - 400))
        // It doesn't end with a strip of that chapter under the last layer.
        assertEquals(last, phone.after(Touch(last + 800), at = last + 500, natural = last + 25))
    }

    /** The last layer's words stand still a little longer, so there the page is still about it. */
    @Test
    fun aLittleUnderTheLastLayerIsTheLastLayer() {
        val (before, last) = phone.places.takeLast(2)
        for (from in listOf(last + 20, last + 58)) {
            assertEquals(before, phone.swiped(from, -110f, -60f))
            assertEquals(before, phone.next(from, from - 40))
        }
    }

    @Test
    fun aHardFlickGetsPastAllOfThem() {
        val last = phone.places.last()
        assertNull(phone.after(Touch(0f), at = 300f, natural = 4_000f))
        // One that would end among them ends at one of them.
        assertEquals(phone.places[2], phone.after(Touch(last + 3_000), at = last + 2_700, natural = phone.places[2] + 90))
    }

    /** What counts as one is the finger's speed. In a lower window it is no other. */
    @Test
    fun aQuickThumbSkipsNothingOnAShortPhone() {
        for (track in phones) {
            val stops = track.stops()
            assertEquals(track.sentence, stops.swiped(0f, 250f, 2_600f))
            assertEquals(track.rest(1), stops.swiped(track.rest(0), 250f, 2_600f))
        }
        val dense = StepTrack(664f * 3, 470f * 3, 190f * 3, layers = 5).stops(top = 0, density = 3f)
        assertEquals(dense.places[2], dense.swiped(dense.places[1], 750f, 7_800f))
    }

    @Test
    fun aSlowDragGoesOnOrBack() {
        val (a, b) = phone.places.subList(2, 4)
        fun let(from: Float, at: Float) = phone.after(Touch(from), at, natural = at)
        assertEquals(a, let(a, a + 50))
        assertEquals(b, let(a, a + 150))
        assertEquals(b, let(b, b - 50))
        assertEquals(a, let(b, b - 150))
        assertNull(let(0f, 100f))
    }

    /** Who looks at the next layer and changes their mind is back at the one they were reading. */
    @Test
    fun aFingerThatTurnsRoundPutsItBack() {
        for (place in phone.places.drop(1)) {
            assertEquals(place, phone.after(Touch(place), at = place + 90, natural = place - 300))
            assertEquals(place, phone.after(Touch(place), at = place - 60, natural = place + 300))
        }
    }

    @Test
    fun aPageCaughtOnItsWayGoesOn() {
        val (a, b, c) = phone.places.subList(2, 5)
        fun let(touch: Touch, at: Float) = phone.after(touch, at, natural = at)
        val caught = Touch(at = a + 200, to = b)
        assertEquals(b, let(caught, a + 200))
        assertEquals(b, let(caught, a + 240))
        assertEquals(b, let(Touch(at = a + 30, to = b), a + 30))
        // Taken back on purpose, and the same the other way.
        assertEquals(a, let(caught, a + 90))
        val back = Touch(at = b - 200, to = a)
        assertEquals(a, let(back, b - 200))
        assertEquals(b, let(back, b - 90))
        // A second swipe while it is on its way is a second layer.
        assertEquals(c, phone.after(caught, at = a + 260, natural = a + 700))
        assertEquals(a, phone.after(caught, at = a + 140, natural = a - 100))
        // One that was only passing by, to a chapter further down, stays with the reader.
        assertEquals(a, let(Touch(at = a + 60, to = 9_000f), a + 40))
    }

    /** What a long finger takes further than the next place would have to come back. */
    @Test
    fun aLongDragIsHeldAtTheNextPlace() {
        val (a, b) = phone.places.subList(2, 4)
        assertEquals(100f, phone.follow(Touch(a), a, 100f))
        assertEquals(b - a, phone.follow(Touch(a), a, b - a))
        val long = phone.follow(Touch(a), a, b - a + 100)
        assertTrue(long > b - a && long < b - a + 40)
        assertEquals(-long, phone.follow(Touch(b), b, a - b - 100))
        assertTrue(phone.follow(Touch(a), b + 10, 20f) < 10f)
        // On the way back to it the page goes along again, and where no place comes it always does.
        assertEquals(-20f, phone.follow(Touch(a), b + 30, -20f))
        assertEquals(500f, phone.follow(Touch(phone.places.last()), phone.places.last(), 500f))
        assertEquals(-300f, phone.follow(Touch(9_000f), 9_000f, -300f))
    }

    @Test
    fun aWheelIsBroughtOnTheWayItWent() {
        val (a, b) = phone.places.subList(2, 4)
        assertEquals(b, phone.onwards(a + 100, way = 1))
        assertEquals(a, phone.onwards(b - 100, way = -1))
        for (place in phone.places) assertNull(phone.onwards(place + 1, way = 1))
        assertNull(phone.onwards(phone.door - 1, way = 1))
        assertNull(phone.onwards(phone.places.last() + 40, way = 1))
        // In a window of another size the page was only put somewhere near.
        assertEquals(a, phone.onwards(a + 12, way = 0))
        assertEquals(a, phone.onwards(a - 12, way = 0))
    }

    @Test
    fun theSmallestStepsAddUpToAWay() {
        val heading = Heading(1_000)
        heading.went(1_001, slack = 2f)
        assertEquals(0, heading.way)
        heading.went(1_100, slack = 2f)
        assertEquals(1, heading.way)
        for (y in 1_099 downTo 1_090) heading.went(y, slack = 2f)
        assertEquals(-1, heading.way)
        heading.put(1_200)
        heading.went(1_200, slack = 2f)
        assertEquals(0, heading.way)
        // On a dense screen what Compose does to it is more pixels.
        heading.went(1_198, slack = 3f)
        assertEquals(0, heading.way)
    }

    @Test
    fun aKeyIsOneLayer() {
        // The arrows' 40 dp, and a page.
        for (by in listOf(40f, 750f)) {
            for (i in 0 until phone.places.lastIndex) {
                assertEquals(phone.places[i + 1], phone.next(phone.places[i], phone.places[i] + by))
                assertEquals(phone.places[i], phone.next(phone.places[i + 1], phone.places[i + 1] - by))
            }
            assertNull(phone.next(phone.places.last(), phone.places.last() + by))
        }
        assertNull(phone.next(0f, 40f))
        assertEquals(phone.places[0], phone.next(0f, 750f))
    }

    /* ---- The page itself ---- */

    private fun page(at: Int, check: ToyPageState.(CoroutineScope) -> Unit) {
        val scope = CoroutineScope(Dispatchers.Unconfined + BroadcastFrameClock())
        ToyPageState(ToldStage(), ScrollState(at), scope, reduced = false).check(scope)
        scope.cancel()
    }

    @Test
    fun onlyAFingerTakesThePageFromTheWheel() = page(at = 1_000) {
        wheel()
        press(down = true, finger = false)
        assertTrue(wheeled, "a mouse's key right after its wheel")
        press(down = false, finger = false)
        press(down = true, finger = true)
        assertFalse(wheeled)
    }

    @Test
    fun aFingerKnowsWhereItCaughtThePage() = page(at = 1_000) { scope ->
        press(down = true, finger = true)
        assertEquals(Touch(1_000f), touch)
        press(down = false, finger = false)
        val swipe = scope.launch(start = CoroutineStart.UNDISPATCHED) { carriedTo(1_400) { awaitCancellation() } }
        scroll.dispatchRawDelta(150f)
        press(down = true, finger = true)
        assertEquals(Touch(1_150f, to = 1_400f), touch)
        // It is the same touch until all fingers are gone.
        swipe.cancel()
        press(down = true, finger = true)
        assertEquals(1_400f, touch.to)
    }

    /** Compose may take the scroll away from a swipe, for its element for screen readers. A finger may too, and then has it. */
    @Test
    fun aSwipeThatIsCutOffGetsThere() {
        for (finger in listOf(false, true)) page(at = 1_000) { scope ->
            val swipe = scope.launch(start = CoroutineStart.UNDISPATCHED) { carriedTo(1_400) { awaitCancellation() } }
            if (finger) press(down = true, finger = true)
            swipe.cancel()
            assertEquals(if (finger) 1_000 else 1_400, bound)
        }
    }

    /** A tap may stop a glide and end as a swipe. Two that move the page at once would take it too far. */
    @Test
    fun aSwipeTakesOverFromAGlide() = page(at = 1_000) { scope ->
        glideTo(1_400)
        scope.launch(start = CoroutineStart.UNDISPATCHED) { carriedTo(1_400) { awaitCancellation() } }
        assertFalse(gliding)
        assertEquals(1_400, bound)
    }

    /** A key or a link takes the page from under a swipe that is still coming to rest. It goes where that leads. */
    @Test
    fun aSwipeDoesNotTakeThePageBackFromALink() = page(at = 1_000) { scope ->
        val swipe = scope.launch(start = CoroutineStart.UNDISPATCHED) { carriedTo(1_400) { awaitCancellation() } }
        glideTo(3_000)
        swipe.cancel()
        assertEquals(3_000, bound)
    }

    @Test
    fun onlyWhatIsToBeSeenKeepsThePageBetweenItsStops() = page(at = 1_000) {
        glideToSee(1_200)
        assertTrue(staysAt(1_201))
        glideTo(1_200)
        assertFalse(staysAt(1_200))
    }

    @Test
    fun aPagesKeyIsForTheStopsWhileThereAreAny() = page(at = phone.places[1].roundToInt()) {
        assertFalse(stopsKey(750f))
        stopsNow = { phone }
        assertTrue(stopsKey(750f))
        jumpTo(phone.places.last().roundToInt())
        assertFalse(stopsKey(750f))
        assertTrue(stopsKey(-750f))
    }

    @Test
    fun aJumpIsNobodysWay() = page(at = 1_000) {
        heading.went(1_300, slack)
        jumpTo(1_290)
        heading.went(scroll.value, slack)
        assertEquals(1_290 to 0, scroll.value to heading.way)
    }

    /** A browser sends a held key some thirty times a second. */
    @Test
    fun aHeldKeyWaitsAtEachLayer() {
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(Dispatchers.Unconfined + clock)
        val page = ToyPageState(ToldStage(), ScrollState(phone.places[1].roundToInt()), scope, reduced = false).apply { stopsNow = { phone } }
        page.nudge(40f)
        repeat(15) { page.nudge(40f, held = true) }
        assertEquals(phone.places[2].roundToInt(), page.bound)
        // Pressed anew it is meant.
        page.nudge(40f)
        assertEquals(phone.places[3].roundToInt(), page.bound)
        var time = 0L
        while (page.gliding && time < 5_000) clock.sendFrame(16_000_000L * time++)
        assertEquals(phone.places[3].roundToInt(), page.scroll.value)
        page.nudge(40f, held = true)
        assertEquals(phone.places[4].roundToInt(), page.bound)
        scope.cancel()
    }

    @Test
    fun withoutStopsThePageScrollsAsAlways() = page(at = 1_000) {
        assertNull(stops)
        stopsNow = { phone }
        assertTrue(abs(phone.places[1] - (stops?.next(phone.places[0], phone.places[0] + 40) ?: 0f)) < 1f)
    }
}
