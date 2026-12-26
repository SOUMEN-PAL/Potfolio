package com.devbot.potfolio

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.ToyCopy
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.toys.BelowNav
import com.devbot.potfolio.toys.OpeningPlaces
import com.devbot.potfolio.toys.OpeningSizes
import com.devbot.potfolio.toys.PullShape
import com.devbot.potfolio.toys.Span
import com.devbot.potfolio.toys.Spot
import com.devbot.potfolio.toys.StepTrack
import com.devbot.potfolio.toys.ToyMetrics
import com.devbot.potfolio.toys.Way
import com.devbot.potfolio.toys.balancedBreaks
import com.devbot.potfolio.toys.bounceAt
import com.devbot.potfolio.toys.chapterOf
import com.devbot.potfolio.toys.chapterUnder
import com.devbot.potfolio.toys.columnsIn
import com.devbot.potfolio.toys.filledBreaks
import com.devbot.potfolio.toys.fixed
import com.devbot.potfolio.toys.glance
import com.devbot.potfolio.toys.gripCentre
import com.devbot.potfolio.toys.keyedScroll
import com.devbot.potfolio.toys.keyedTo
import com.devbot.potfolio.toys.nextChapter
import com.devbot.potfolio.toys.pinnedAt
import com.devbot.potfolio.toys.pulledTo
import com.devbot.potfolio.toys.rects
import com.devbot.potfolio.toys.smoothMillis
import com.devbot.potfolio.toys.spotBetween
import com.devbot.potfolio.toys.spotsNear
import com.devbot.potfolio.toys.toastLeft
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalFoundationApi::class)
class ToyPageTest {
    @Test
    fun everyChapterHasItsColoursAndTheFirstUnbuiltOneAStandIn() {
        assertEquals(10, ToySection.entries.size)
        for (section in ToySection.entries) assertNotEquals(chapterOf(section).ground.ground, chapterOf(section).ground.ink)
        assertNotNull(chapterOf(ToySection.Top).draw)
        assertNotNull(chapterOf(ToySection.Pair).draw)
        assertEquals(ToySection.entries.firstOrNull { chapterOf(it).draw == null }, nextChapter)
        assertEquals(ToySection.Notes, ToySection.of("notes"))
        assertNull(ToySection.of("nowhere"))
    }

    @Test
    fun aPinnedElementStaysInsideItsChapter() {
        assertEquals(0, pinnedAt(-200, room = 3000))
        assertEquals(1200, pinnedAt(1200, room = 3000))
        assertEquals(3000, pinnedAt(5000, room = 3000))
        assertEquals(0, pinnedAt(50, room = -10))
    }

    @Test
    fun theNavTakesTheChapterThatHasReachedIt() {
        val tops = listOf(0, 4438)
        assertEquals(0, chapterUnder(tops, scrolled = 0, line = 44))
        assertEquals(0, chapterUnder(tops, scrolled = 4393, line = 44))
        assertEquals(1, chapterUnder(tops, scrolled = 4394, line = 44))
        assertEquals(0, chapterUnder(emptyList(), scrolled = 10, line = 44))
    }

    /** "One command in flight, on purpose" as Chrome sets it at 56 px: the last word doesn't go alone. */
    @Test
    fun balancedLinesDoNotLeaveALastWordAlone() {
        val widths = listOf(127f, 318f, 76f, 162f, 76f, 272f)
        val starts = widths.indices.map { i -> widths.take(i).sum() + 14f * i }
        val ends = starts.mapIndexed { i, start -> start + widths[i] }
        assertEquals(listOf(1, 2, 4), balancedBreaks(starts, ends, room = 439f, em = 56f))
        assertEquals(emptyList(), balancedBreaks(starts, ends, room = 1200f, em = 56f))
        assertEquals(listOf(1, 2, 3, 4, 5), balancedBreaks(starts, ends, room = 20f, em = 56f))
        assertEquals(emptyList(), balancedBreaks(listOf(0f), listOf(100f), room = 50f, em = 56f))
    }

    @Test
    fun aParagraphFillsItsLinesButKeepsItsLastWordCompany() {
        // Seven words of 90 with 10 between them, and a shorter one at the end.
        val starts = List(8) { it * 100f }
        val ends = starts.map { it + 90f }.dropLast(1) + 740f
        assertEquals(listOf(3, 6), filledBreaks(starts, ends, room = 300f, em = 10f))
        assertEquals(listOf(4), filledBreaks(starts, ends, room = 420f, em = 10f))
        // Seven in the first line would leave the last alone.
        assertEquals(listOf(6), filledBreaks(starts, ends, room = 695f, em = 10f))
        assertEquals(emptyList(), filledBreaks(starts, ends, room = 740f, em = 10f))
        // A long one may stand alone.
        assertEquals(listOf(7), filledBreaks(starts, ends.dropLast(1) + 950f, room = 695f, em = 10f))
    }

    @Test
    fun theGripNeverLeavesTheTrack() {
        assertEquals(27f, gripCentre(0f, width = 260f, grip = 54f))
        assertEquals(233f, gripCentre(100f, width = 260f, grip = 54f))
        for (value in listOf(0f, 1f, 37f, 60f, 100f)) assertEquals(value, pulledTo(gripCentre(value, 260f, 54f), 260f, 54f))
        assertEquals(0f, pulledTo(-40f, 260f, 54f))
        assertEquals(100f, pulledTo(400f, 260f, 54f))
    }

    @Test
    fun theSliderAnswersToTheKeysOfABrowsersOwn() {
        assertEquals(61f, keyedTo(Key.DirectionRight, 60f))
        assertEquals(59f, keyedTo(Key.DirectionDown, 60f))
        assertEquals(100f, keyedTo(Key.PageUp, 95f))
        assertEquals(0f, keyedTo(Key.MoveHome, 60f))
        assertEquals(100f, keyedTo(Key.MoveEnd, 60f))
        assertNull(keyedTo(Key.Tab, 60f))
    }

    @Test
    fun theKeysScrollAsOnAnyWebPage() {
        fun scroll(key: Key, shift: Boolean = false) = keyedScroll(key, shift, window = 800f, line = 40f)
        assertEquals(40f, scroll(Key.DirectionDown))
        assertEquals(700f, scroll(Key.PageDown))
        assertEquals(700f, scroll(Key.Spacebar))
        assertEquals(-700f, scroll(Key.Spacebar, shift = true))
        assertTrue(scroll(Key.MoveEnd)!! > 100_000f)
        assertNull(scroll(Key.Tab))
    }

    /** With 84 pixels under the nav, in a window 900 high. */
    @Test
    fun whatTheKeyboardIsOnStaysClearOfTheNav() {
        val below = BelowNav(84f, foot = 0f, line = 40f, keys = { true })
        assertEquals(0f, below.calculateScrollDistance(offset = 200f, size = 48f, containerSize = 900f))
        assertEquals(-64f, below.calculateScrollDistance(offset = 20f, size = 48f, containerSize = 900f))
        assertEquals(48f, below.calculateScrollDistance(offset = 900f, size = 48f, containerSize = 900f))
        // Too tall to fit: its top counts.
        assertEquals(116f, below.calculateScrollDistance(offset = 200f, size = 2000f, containerSize = 900f))
    }

    @Test
    fun theKeyboardLeavesRoomUnderWhatItBringsUp() {
        val below = BelowNav(84f, foot = 96f, line = 40f, keys = { true })
        // One that shows already stays where it is, however near the foot.
        assertEquals(0f, below.calculateScrollDistance(offset = 852f, size = 48f, containerSize = 900f))
        // One from below doesn't stop there, but goes on, frame by frame.
        assertEquals(196f, below.calculateScrollDistance(offset = 952f, size = 48f, containerSize = 900f))
        assertEquals(96f, below.calculateScrollDistance(offset = 852f, size = 48f, containerSize = 900f))
        assertEquals(0f, below.calculateScrollDistance(offset = 756f, size = 48f, containerSize = 900f))
        assertEquals(0f, below.calculateScrollDistance(offset = 852f, size = 48f, containerSize = 900f))
        // Never so far that it would go under the nav.
        assertEquals(66f, below.calculateScrollDistance(offset = 150f, size = 760f, containerSize = 900f))
    }

    @Test
    fun aClickDoesNotMoveThePage() {
        var keys = false
        val below = BelowNav(84f, foot = 96f, line = 40f, keys = { keys })
        fun to(offset: Float) = below.calculateScrollDistance(offset, size = 48f, containerSize = 900f)
        // Partly under the nav, all under it, and cut at the window's foot: whoever pressed it saw it.
        for (offset in listOf(60f, 20f, -30f, 880f)) assertEquals(0f, to(offset))
        // A cursor behind a phone's keyboard comes into the window, all of it but no further.
        assertEquals(148f, to(1000f))
        assertEquals(20f, to(872f))
        assertEquals(0f, to(852f))
        assertEquals(0f, to(872f))
        // So does what is above it.
        assertEquals(-184f, to(-100f))
        assertEquals(-64f, to(20f))
        assertEquals(0f, to(84f))
        assertEquals(0f, to(20f))
        // A low link is no line that is being typed, and stays where it is under the pointer.
        assertEquals(0f, below.calculateScrollDistance(offset = 62f, size = 31f, containerSize = 900f))
        assertEquals(0f, below.calculateScrollDistance(offset = 880f, size = 26f, containerSize = 900f))
        below.typing = this
        assertEquals(0f, to(60f))
        // The line that is being typed is brought clear of both.
        assertEquals(4f, below.calculateScrollDistance(offset = 880f, size = 24f, containerSize = 900f))
        assertEquals(0f, below.calculateScrollDistance(offset = 876f, size = 24f, containerSize = 900f))
        assertEquals(-44f, below.calculateScrollDistance(offset = 40f, size = 24f, containerSize = 900f))
        assertEquals(0f, below.calculateScrollDistance(offset = 84f, size = 24f, containerSize = 900f))
        // Zoomed to twice the size, it still knows what is being typed.
        below.density = 2f
        assertEquals(-88f, below.calculateScrollDistance(offset = 80f, size = 48f, containerSize = 1800f))
        below.density = 1f
        // The mouse and the keyboard take turns, so it is asked for each time.
        keys = true
        assertEquals(-64f, to(20f))
    }

    /** Tab, the wheel at once, and then a click on a low link near the nav. */
    @Test
    fun whatAKeyBroughtHalfwayDoesNotMoveTheNextClick() {
        var keys = true
        val below = BelowNav(84f, foot = 96f, line = 40f, keys = { keys })
        fun link(offset: Float) = below.calculateScrollDistance(offset, size = 26f, containerSize = 900f)
        assertEquals(222f, link(1000f))
        keys = false
        assertEquals(0f, link(70f))
        assertEquals(0f, link(886f))
        // What a click brings comes all the way.
        assertEquals(126f, link(1000f))
        assertEquals(10f, link(884f))
        assertEquals(0f, link(874f))
    }

    /** The times Chrome took for the draft's links. */
    @Test
    fun aLongerWayTakesLonger() {
        assertEquals(1110, smoothMillis(4438f))
        assertEquals(1110, smoothMillis(-4438f))
        assertEquals(1500, smoothMillis(8581f))
        assertEquals(1500, smoothMillis(17931f))
        assertEquals(0, smoothMillis(0f))
    }

    /** A phone turned over and back: the same words are as far down the window, whatever the page's height does. */
    @Test
    fun theReaderKeepsTheirPlace() {
        val before = listOf("far" to Span(0f, 40f), "near" to Span(2300f, 200f), "next" to Span(2900f, 40f))
        val spot = spotsNear(before, scrolled = 2000, window = 800).first()
        assertEquals(Spot("near", through = 0.5f, down = 0.5f), spot)
        assertEquals(1100, spot.scroll(Span(1250f, 100f), window = 400))
        assertEquals(2000, spot.scroll(Span(2300f, 200f), window = 800))
        // With no words in the middle it goes by the edge nearest to it, and still ends where it began.
        val gap = spotsNear(before, scrolled = 2250, window = 800)
        assertEquals(listOf<Any>("near", "next", "far"), gap.map { it.of })
        for (it in gap) assertEquals(2250, it.scroll(before.toMap().getValue(it.of as String), window = 800))
    }

    /** As the draft's media queries have it. */
    @Test
    fun theWindowDecidesTheLayout() {
        fun layout(width: Float, height: Float) = ToyMetrics(width, height).let { it.narrow to it.sideways }
        assertEquals(true to false, layout(390f, 844f))
        assertEquals(true to false, layout(559f, 400f))
        assertEquals(true to false, layout(900f, 501f))
        assertEquals(false to false, layout(901f, 501f))
        assertEquals(false to true, layout(560f, 500f))
        assertEquals(false to true, layout(844f, 390f))
    }

    @Test
    fun theSceneSaysWhereItsButtonsAre() {
        assertEquals(listOf(Rect(10f, 20f, 110f, 50f), Rect(10f, 60f, 110f, 90f)), rects("10,20,100,30 10,60,100,30"))
        assertEquals(emptyList(), rects(""))
    }

    /** The draft's four sizes of the slider. */
    @Test
    fun theSliderHasFourSizes() {
        assertEquals(300f, PullShape.of(ToyMetrics(1440f, 900f)).width)
        assertEquals(54f, PullShape.of(ToyMetrics(390f, 844f)).height)
        assertEquals(264f, PullShape.of(ToyMetrics(360f, 640f)).width)
        assertEquals(236f, PullShape.of(ToyMetrics(844f, 390f)).width)
    }

    /** Sizes the browser computed for the draft. */
    @Test
    fun theHeadlineIsAsBigAsInTheDraft() {
        fun headline(width: Float, height: Float) = OpeningSizes(ToyMetrics(width, height), flat = false).headline
        assertEquals(126f, headline(1440f, 900f), 0.05f)
        assertEquals(140f, headline(1920f, 1080f), 0.05f)
        assertEquals(49.14f, headline(390f, 844f), 0.05f)
        assertEquals(36.66f, headline(844f, 390f), 0.05f)
    }

    /** A phone 412 wide and 793 high, in dp. */
    private val track = StepTrack(window = 793f, words = 480f, caption = 190f, layers = 5)

    @Test
    fun theWayThroughTheLayersIsCountedAsTheSceneCountsIt() {
        assertEquals(0f, track.at(0f))
        for (layer in 0..4) assertEquals(layer + 1f, track.at(track.rest(layer)), 0.001f)
        // As stepAt in scenes/top.js: from the middles of the steps, which the page tells it.
        val mids = List(5) { track.rest(it) + track.window / 2 }
        val y = track.rest(2) + 100
        assertEquals(3 + (y + track.window / 2 - mids[2]) / (mids[3] - mids[2]), track.at(y), 0.001f)
    }

    @Test
    fun theFirstScreensWordsAreGoneBeforeTheLayersAreNamed() {
        // In a low window they reach under its foot.
        for (words in listOf(480f, 793f, 900f)) {
            val track = StepTrack(window = 793f, words = words, caption = 190f, layers = 5)
            // The sentence begins to come halfway to the first layer, where they are.
            assertTrue(words - track.rest(0) / 2 < track.captionTop)
            assertTrue(track.sentence > words)
        }
    }

    @Test
    fun whoTurnsThePhoneIsAtTheSameLayerAgain() {
        val upright = OpeningPlaces(ToldStage(), density = 2f, window = 844f, steps = 5)
        assertEquals(emptyList(), upright.rests())
        upright.track(StepTrack(window = 1688f, words = 1200f, caption = 380f, layers = 5))
        // On its side the layers pass by, each as tall as 0.7 of the window, under a first screen of its height.
        val sideways = OpeningPlaces(ToldStage(), density = 2f, window = 390f, steps = 5)
        for (i in 0..4) sideways.step(i, top = 780f + 546f * i, height = 546)
        val from = upright.rests()
        val to = sideways.rests()
        assertEquals(7, from.size)
        for (layer in 1..5) {
            // Not only in the middle of a layer, also a little before and after it.
            for (off in listOf(-60, 0, 60)) {
                val spot = assertNotNull(spotBetween(ToySection.Top, from, from[layer] + off))
                val there = spot.scroll(assertNotNull((spot.of as Way).span(to)), window = 780)
                assertEquals(layer, to.indices.minBy { abs(to[it] - there) })
                if (off == 0) assertEquals(to[layer], there)
            }
        }
    }

    @Test
    fun wordsStandStillInTheWindowUntilTheNextChapterComes() {
        val rest = track.rest(4)
        assertEquals(0f, track.hold(rest, rest))
        assertEquals(-120f, track.hold(rest, rest - 120))
        assertEquals(track.height - track.window - rest, track.hold(rest, track.height))
    }

    @Test
    fun everyBitOfASwipeShows() {
        // From one layer to the next there is no stretch of a tenth of the window in which no word moves, nor a bar of the index.
        val bit = track.window * 0.1f
        var y = track.rest(0)
        while (y + bit <= track.rest(4)) {
            fun words(y: Float) = (0..4).map { track.away(it, track.at(y)) }
            fun bars(y: Float) = (0..4).map { track.share(it, track.at(y)) }
            assertTrue(words(y) != words(y + bit), "words at $y")
            assertTrue(bars(y) != bars(y + bit), "bars at $y")
            y += 7
        }
    }

    @Test
    fun oneThingAtATimeStandsUnderTheStack() {
        for (n in 0..600) {
            val at = n / 100f
            val shown = (0..4).filter { abs(track.away(it, at)) < 0.5f }
            assertTrue(shown.size + (if (abs(track.sentenceAway(at)) < 0.5f) 1 else 0) <= 1, "at $at")
            if (at < 0.8f) assertTrue(shown.isEmpty())
        }
        for (layer in 0..4) assertEquals(0f, track.away(layer, layer + 1f))
        assertEquals(0f, track.sentenceAway(track.at(track.sentence)), 0.001f)
        // The last one stays, and goes with the page.
        assertEquals(0f, track.away(4, 7f))
    }

    @Test
    fun theIndexComesWithTheFirstLayer() {
        assertEquals(listOf(-1, -1, 0, 0, 1, 4, 4), listOf(0f, 0.8f, 0.9f, 1.4f, 1.6f, 5f, 9f).map(track::layer))
    }

    @Test
    fun theListWithout3dHasAsManyColumnsAsFit() {
        assertEquals(3, columnsIn(1280f, least = 300f, gap = 40f))
        assertEquals(2, columnsIn(640f, least = 300f, gap = 40f))
        assertEquals(1, columnsIn(280f, least = 300f, gap = 40f))
    }

    @Test
    fun pipLooksFurtherRoundTheFurtherAwayThingsAre() {
        assertEquals(Offset.Zero, glance(Offset.Zero))
        assertEquals(Offset(5.5f, 0f), glance(Offset(900f, 0f)))
        assertEquals(2.25f, glance(Offset(0f, 110f)).y, 0.001f)
    }

    @Test
    fun aBounceStartsAndEndsAtRest() {
        for (end in listOf(0f, 1f)) with(bounceAt(end)) { assertEquals(listOf(1f, 1f, 0f), listOf(x, y, drop)) }
        assertEquals(0.72f, bounceAt(0.18f).y, 0.001f)
    }

    @Test
    fun aLineOfPipsStaysInTheWindow() {
        assertEquals(158, toastLeft(pip = 158, width = 200, window = 390, edge = 16))
        assertEquals(16, toastLeft(pip = 158, width = 358, window = 390, edge = 16))
        assertEquals(74, toastLeft(pip = 158, width = 300, window = 390, edge = 16))
    }

    @Test
    fun sevenTapsMakeADeveloper() {
        assertEquals("Hi, I’m Pip. I’m hiding in every chapter, too.", ToyCopy.pipTapped(6))
        assertEquals("You are now 2 steps away from being a developer.", ToyCopy.pipTapped(2))
        assertEquals("You are now 1 step away from being a developer.", ToyCopy.pipTapped(1))
        assertEquals("You are now a developer!", ToyCopy.pipTapped(0))
        assertEquals("Found me. 4 of 10.", ToyCopy.pipCaught(4))
    }

    @Test
    fun theFiveLayersComeFromThePortfolio() {
        val stack = ToyCopy.stack(Me.ble)
        assertEquals(listOf("UI", "State", "Domain", "Protocol", "Transport"), stack.map { it.name })
        assertEquals("ViewModels", stack[1].made)
        assertEquals("Exceptions become Result values here.", stack[2].note)
        assertEquals("Soumen Pal. Software Engineer (Mobile) at Zynetic, Delhi NCR.", ToyCopy.now(Me.profile))
    }

    @Test
    fun numbersKeepTheirDecimals() {
        assertEquals("12.0", fixed(12f, 1))
        assertEquals("-0.05", fixed(-0.05f, 2))
        assertEquals("0.00", fixed(-0.001f, 2))
        assertEquals("1.30", fixed(1.299f, 2))
    }
}
