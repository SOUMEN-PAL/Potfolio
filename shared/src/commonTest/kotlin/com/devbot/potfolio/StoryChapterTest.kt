package com.devbot.potfolio

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntSize
import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.StoryCopy
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.toys.ReadersPlace
import com.devbot.potfolio.toys.StorySizes
import com.devbot.potfolio.toys.StoryState
import com.devbot.potfolio.toys.Told
import com.devbot.potfolio.toys.ToyMetrics
import com.devbot.potfolio.toys.ToyPageState
import com.devbot.potfolio.toys.Way
import com.devbot.potfolio.toys.linkBoxes
import com.devbot.potfolio.toys.spotBetween
import com.devbot.potfolio.toys.trayDown
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch

/** The Story chapter: what it says, where it puts things, and how far its reader is. The places are the design's. */
class StoryChapterTest {
    private val stops = StoryCopy.stops(Me)

    /** A window, how tall the design's words are in it, and where its seven dates are. */
    private class Sheet(val m: ToyMetrics, headline: Float, intro: Float, words: List<Float>, val dates: List<Float>) {
        val sizes = StorySizes(m, flat = false)
        val places = sizes.place(headline, intro, keys = 48f, said = sizes.said * 1.5f, words)
    }

    private val desk = Sheet(
        ToyMetrics(1440f, 900f), 388f, 63.6f,
        listOf(269.5f, 444f, 498.3f, 359.3f, 238.2f, 292.7f, 525f),
        listOf(936f, 1340.5f, 1919.4f, 2552.7f, 3047f, 3420.2f, 3847.9f),
    )
    private val phone = Sheet(
        ToyMetrics(390f, 844f), 194.9f, 74.5f,
        listOf(253.1f, 473.7f, 556.5f, 367.8f, 226.3f, 234.7f, 559.8f),
        listOf(965.4f, 1282.5f, 1820.2f, 2440.7f, 2872.5f, 3162.9f, 3461.6f),
    )
    private val turned = Sheet(
        ToyMetrics(844f, 390f), 225.4f, 49.7f,
        listOf(213.1f, 429f, 486.5f, 300.7f, 213.1f, 187.7f, 486.4f),
        listOf(550.1f, 827.3f, 1320.3f, 1870.8f, 2235.5f, 2512.6f, 2764.3f),
    )
    private val tablet = Sheet(
        ToyMetrics(820f, 1180f), 372.3f, 49.7f,
        listOf(221.2f, 391.9f, 425.1f, 284.9f, 221.2f, 194.4f, 473f),
        listOf(1216f, 1501.2f, 1957.2f, 2446.3f, 2795.2f, 3080.4f, 3338.8f),
    )
    private val sheets = listOf(desk, phone, turned, tablet)

    private fun near(expected: Float, actual: Float, what: String, by: Float = 0.6f) =
        assertTrue(abs(expected - actual) <= by, "$what: $actual, not $expected")

    @Test
    fun sevenLandingsFromTheFirstSemesterToNow() {
        assertEquals(listOf("2022", "2023", "2024", "Feb 2025", "Jun 2025", "May 2026", "Now"), stops.map { it.date })
        assertEquals(listOf("February 2025", "June 2025", "May 2026"), stops.subList(3, 6).map { it.spoken })
        val titles = listOf(
            "Hello, world", "My first app", "Learning in public", "First PR merged", "Joining Zynetic", "Software Engineer",
            "Busy learning and growing",
        )
        assertEquals(titles, stops.map { it.title })
        assertEquals(listOf(1, 2, 3, 2, 1, 1, 2), stops.map { it.parts.size })
        assertEquals(listOf(1, 6), stops.indices.filter { stops[it].quote != null })
    }

    @Test
    fun theWordsAreThePortfoliosInOtherPortions() {
        val all = stops.flatMap { stop -> stop.parts.map { it.text } + listOfNotNull(stop.quote) }
        assertTrue(all.none { '—' in it || '\'' in it || '"' in it || it != it.trim() }, all.toString())
        val starts = listOf(
            "It started in my first semester", "Then came Java", "In 2023 I was", "“Doing a course is not enough", "2024 is when",
            "Every few weeks, a new post", "And because I wanted", "My first pull request to Kiwix", "After a few months",
            "Then, through LPU’s", "The internship became", "Lately I think in modules. I restructured", "BookAMovie, my Spring",
            "“Sometimes the technical debt",
        )
        starts.zip(all).forEach { (start, text) -> assertTrue(text.startsWith(start), text) }
        assertEquals(starts.size, all.size)
        assertTrue("with C++ (I was sure templates were the best idea anyone ever had) and a five-week" in all[0], all[0])
        // No line ends after "14,000-".
        assertTrue("a 14,000\u2011student intake" in all[1], all[1])
        assertTrue(all[4].endsWith("out loud."), all[4])
        assertTrue(all[5].endsWith("Hackathon 2024."), all[5])
        assertTrue("then Spring Boot. My first backend" in all[6], all[6])
        assertTrue("I joined Zynetic as an intern. A month in" in all[9], all[9])
        assertTrue(all[12].endsWith("native interop."), all[12])
        assertEquals("“A steady rate of speed is more valuable than taking two steps at a time.”", StoryCopy.quote(Me))
        assertEquals("From a 2022 post about the stairs to my room.", StoryCopy.source(Me))
    }

    @Test
    fun everyLinkIsInItsOwnWords() {
        val links = stops.flatMap { it.parts }.mapNotNull { part -> part.link?.let { part.text to it } }
        assertTrue(links.all { (text, link) -> link.words in text }, links.toString())
        val chapters = listOf(null, ToySection.Apps, ToySection.Beacon, ToySection.Modules)
        assertEquals(chapters, links.map { it.second.chapter })
        assertEquals(Me.firstPr.url, links.first().second.url)
    }

    @Test
    fun everythingIsWhereTheDesignHasIt() {
        for (sheet in sheets) {
            val at = sheet.places
            sheet.dates.forEachIndexed { i, y -> near(y, at.dates[i].y, "${sheet.m}, stop ${i + 1}") }
        }
        near(4629.9f, desk.places.height, "desk")
        near(4107.4f, phone.places.height, "phone")
        near(3406.7f, turned.places.height, "turned phone")
        near(517.6f, phone.places.window, "the stairs' window")
        near(171.9f, desk.places.headline.y, "the quote")
        near(686.1f, desk.places.keys.y, "the two keys")
        near(754.1f, desk.places.said.y, "the line under them")
        assertEquals(listOf(162f, 448f, 78f, 546f), sheets.map { it.sizes.rest })
        for (sheet in sheets) for (n in 1..7) {
            near(sheet.sizes.rest, sheet.places.dates[n - 1].y - sheet.places.restOf(n), "${sheet.m}, stop $n at rest")
        }
        near(554.4f, desk.sizes.column, "column")
        near(90f, tablet.places.dates[0].x, "the middle column")
    }

    @Test
    fun theTrayIsOnlyWhereItLeavesTheWordsAlone() {
        fun sizes(width: Float, height: Float) = StorySizes(ToyMetrics(width, height), flat = false)
        assertTrue(listOf(1920f, 1440f, 1181f, 1180f, 1024f, 960f).all { sizes(it, 900f).tray })
        for (width in 901..1400) {
            val at = sizes(width.toFloat(), 800f)
            // As wide as it is in a picture of the page.
            assertEquals(if (width <= 1180) 510f else 586f, at.trayWidth)
            if (at.tray) assertTrue(at.columnLeft + at.column <= width - at.m.gutter.value - at.trayWidth, "$width")
        }
        assertFalse(sizes(901f, 700f).tray || sizes(844f, 390f).tray || sizes(820f, 1180f).tray)
        // Without the stairs there is nothing to climb.
        assertFalse(StorySizes(ToyMetrics(1440f, 900f), flat = true).tray)
        // Under the window's edge, up, and above a message. That one stands over the stairs, not over the words.
        assertEquals(listOf(190f, 190f), listOf(false, true).map { trayDown(up = false, it) })
        assertEquals(listOf(0f, -34f), listOf(false, true).map { trayDown(up = true, it) })
        near((77.6f + 554.4f + 1440f) / 2, assertNotNull(desk.sizes.free), "a message's middle")
        assertNull(phone.sizes.free)
    }

    /** "stacked,column,shown", and each of the heading's lines as "x,y,w,h", as scenes/story.js reads them. */
    @Test
    fun theSceneHearsWhereTheWordsAre() {
        assertEquals("0,632.0,900.0", desk.places.stand)
        assertEquals("1,374.0,326.6", phone.places.stand)
        // Its window is all there on the first screen of a tablet, but for its last bit.
        assertEquals("1,730.0,510.0", tablet.places.stand)
        val heading = desk.places.heading(listOf(700f, 650.5f), pitch = 77.6f)
        val lines = heading.split(' ').map { line -> line.split(',').map { it.toFloat() } }
        val (x, y) = desk.places.headline
        // The first one starts with the quote mark, which hangs out.
        val expected = listOf(x - desk.sizes.hang, y, 700f, 77.6f) + listOf(x, y + 77.6f, 650.5f, 77.6f)
        expected.zip(lines.flatten()).forEach { (a, b) -> near(a, b, "$lines", by = 0.06f) }
        assertEquals(listOf(4, 4), lines.map { it.size })
        assertTrue(desk.sizes.hang > 30f)
    }

    /** A link that goes over the end of a line has a box in both. A letter is 10 wide here. */
    @Test
    fun aLinkIsUnderItsWords() {
        val lines = listOf(0..19, 20..39, 40..59)
        fun boxes(link: IntRange) = linkBoxes(lines, link, pitch = 30f) { _, letter -> letter * 10f }
        assertEquals(mapOf(1 to Rect(50f, 30f, 100f, 60f)), boxes(25..29))
        assertEquals(mapOf(0 to Rect(150f, 0f, 200f, 30f), 1 to Rect(0f, 30f, 40f, 60f)), boxes(15..23))
        assertEquals(mapOf(2 to Rect(190f, 60f, 200f, 90f)), boxes(59..59))
    }

    @Test
    fun whereverAStopRestsHeIsOnItsLanding() {
        for (sheet in sheets) for (n in 0..7) {
            val rest = sheet.places.restOf(n)
            assertEquals(n.toFloat(), sheet.places.read(rest), "${sheet.m}, $n")
            // A pixel is rarely a whole dp, and nobody scrolls that exactly.
            for (off in listOf(-30f, -0.5f, 0.5f, 30f)) {
                assertEquals(n.toFloat(), sheet.places.read((rest + off).coerceAtLeast(0f)), "${sheet.m}, $n and $off")
            }
        }
        // Not even stops of one line each are skipped.
        val short = desk.sizes.place(100f, 60f, 48f, 25f, List(7) { 20f })
        for (n in 0..7) assertEquals(n.toFloat(), short.read(short.restOf(n)), "$n")
    }

    @Test
    fun heClimbsStepByStepAsThePageGoes() {
        for (sheet in sheets) {
            val end = sheet.places.height.toInt()
            val reads = (0..end).map { sheet.places.read(it.toFloat()) }
            assertTrue(reads.zipWithNext().all { (a, b) -> b >= a && b - a < 0.05f }, "${sheet.m}")
            assertEquals(listOf(0f, 7f), listOf(reads.first(), reads.last()))
            // Each stop is the one being read for a good while.
            val each = reads.groupBy { it.roundToInt() }
            for (n in 1..7) assertTrue(each.getValue(n).size > 150, "${sheet.m}, $n: ${each.getValue(n).size}")
        }
    }

    private class Climb(
        sheet: Sheet,
        status: SceneStatus = SceneStatus.Ready,
        reduced: Boolean = true,
        private val scope: CoroutineScope = CoroutineScope(Dispatchers.Unconfined),
    ) {
        val stage = ToldStage(status)
        val scroll = ScrollState(0)
        val page = ToyPageState(stage, scroll, scope, reduced)
        val story = StoryState(page).also { it.places = sheet.places }

        init {
            page.placed(ToySection.Story, 5000)
            scroll.dispatchRawDelta(5000f)
        }

        /** Presses one of the two keys under the quote. */
        fun foot(what: String) = scope.launch { story.press(what) }
    }

    @Test
    fun everyWayToALandingEndsAtTheSamePlace() {
        for (sheet in sheets) for (n in 1..7) {
            val there = 5000 + sheet.places.restOf(n).roundToInt()
            val ways = listOf<(StoryState) -> Unit>(
                { it.goTo(n) },
                { it.report("stop", "$n") },
                { it.play(n) },
                { story -> repeat(n) { story.step(1) } },
            )
            for (way in ways) with(Climb(sheet)) {
                way(story)
                assertEquals(there to n, scroll.value to story.current)
                // And the scene hears it.
                story.tellRead(Told(stage, "story"))
                assertEquals(n.toFloat(), stage.values["story.read"])
            }
        }
    }

    @Test
    fun theArrowsStopAtTheEnds() = with(Climb(phone)) {
        story.step(-1)
        assertEquals(5000 to 0, scroll.value to story.current)
        story.goTo(7)
        story.step(1)
        assertEquals(7, story.current)
        repeat(7) { story.step(-1) }
        assertEquals(5000 to 0, scroll.value to story.current)
    }

    /** On the way to a landing the page isn't being scrolled, or a finger on the next key would only stop it. */
    @Test
    fun aKeyPressedOnTheWayCounts() {
        val clock = BroadcastFrameClock()
        val scroll = ScrollState(0)
        val scope = CoroutineScope(Dispatchers.Unconfined + clock)
        val page = ToyPageState(ToldStage(SceneStatus.Ready), scroll, scope, reduced = false)
        val story = StoryState(page).also { it.places = phone.places }
        page.placed(ToySection.Story, 5000)
        scroll.dispatchRawDelta(5000f)
        var now = 0L
        fun wait(millis: Int) = repeat(millis / 20) {
            now += 20_000_000
            clock.sendFrame(now)
            Snapshot.sendApplyNotifications()
        }
        val rests = List(8) { 5000 + phone.places.restOf(it).roundToInt() }

        repeat(3) {
            story.step(1)
            wait(100)
            assertFalse(scroll.isScrollInProgress)
        }
        assertTrue(scroll.value in rests[0] + 1..<rests[3])
        wait(1200)
        assertEquals(rests[3], scroll.value)

        // The reader's own scrolling goes before it.
        story.step(1)
        wait(200)
        val reader = scope.launch { scroll.scroll(MutatePriority.UserInput) { scrollBy(20f); awaitCancellation() } }
        wait(40)
        val here = scroll.value
        assertTrue(here in rests[3] + 1..<rests[4])
        wait(1200)
        assertEquals(here, scroll.value)
        reader.cancel()

        // Nor does it go on when the page was put somewhere else.
        story.goTo(6)
        wait(200)
        page.jumpTo(rests[2])
        wait(1200)
        assertEquals(rests[2], scroll.value)
    }

    /** What is at the foot of the stairs happens in view: on a phone their window comes up first. */
    @Test
    fun theFootOfTheStairsComesUpFirst() {
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(Dispatchers.Unconfined + clock)
        with(Climb(desk, scope = scope)) {
            foot("trip")
            assertEquals(5000 to "story.press=trip", scroll.value to stage.texts.last())
        }
        // A test's browser window has no height, so all of the stairs' own is under its edge.
        val up = 5000 + (assertNotNull(phone.places.foot) + 10f).roundToInt()
        near(939.6f, phone.places.foot!!, "the window's foot")
        // With reduced motion it is there in the next frame.
        with(Climb(phone, scope = scope)) {
            foot("door")
            clock.sendFrame(0)
            assertEquals(up to "story.press=door", scroll.value to stage.texts.last())
        }
        // Else it isn't pressed before the page is there, and no later.
        with(Climb(phone, reduced = false, scope = scope)) {
            foot("trip")
            var frames = 0L
            while (scroll.value < up && frames < 100) {
                assertEquals(emptyList(), stage.texts, "at ${scroll.value}")
                clock.sendFrame(++frames * 20_000_000)
            }
            repeat(2) { clock.sendFrame(++frames * 20_000_000) }
            assertEquals(up to listOf("story.press=trip"), scroll.value to stage.texts)
        }
    }

    @Test
    fun aToyWaitsForTheClimberAndForTheScene() {
        with(Climb(desk)) {
            story.play(3)
            assertEquals(3 to "story.next=3", story.current to stage.texts.last())
            // He is there already, so the page stays where it is.
            scroll.dispatchRawDelta(20f)
            val here = scroll.value
            story.play(3)
            assertEquals(here to 2, scroll.value to stage.texts.count { it == "story.next=3" })
        }
        with(Climb(desk, SceneStatus.Loading)) {
            story.play(3)
            story.play(4)
            assertEquals(emptyList(), stage.texts)
            stage.status = SceneStatus.Ready
            story.sceneIsThere()
            story.sceneIsThere()
            assertEquals(listOf("story.next=4"), stage.texts)
        }
    }

    @Test
    fun theSceneSaysWhatHappened() = with(Climb(desk)) {
        val lines = (0..4).map { StoryCopy.fell(story.falls).also { story.report("fell", "") } }
        val expected = listOf("", "He missed the step and rolled back down.", "Same step. Same result.")
        assertEquals(expected + List(2) { "The quote has a point." }, lines)
        story.report("windows", "1,2,3,4 0,0,0,0")
        assertEquals(listOf(Rect(1f, 2f, 4f, 6f), Rect.Zero), story.windows)
        story.report("stop", "")
        assertEquals(0, story.current)
        // Pip has a line of his own. The plant is in the second window, the books are in the third.
        val rooms = listOf(
            null,
            "Nobody home. Just the plant.",
            "Not here. He would never tidy the books.",
            "Not here either. Try one with a door under it.",
        )
        assertEquals(rooms, (1..4).map(StoryCopy::window))
        assertEquals("Not me. The other one.", StoryCopy.climber(pipFound = false))
        assertEquals("You found the other one. I just climb.", StoryCopy.climber(pipFound = true))
    }

    @Test
    fun theKeyboardOpensTheWindowItIsOn() = with(Climb(desk)) {
        assertEquals((2023..2026).map { "The window of $it" }, StoryCopy.Windows)
        for (wall in 1..4) story.open(wall)
        assertEquals((1..4).map { "story.press=window,$it" }, stage.texts)
        val landing = page.landing(ToySection.Story)
        story.report("windows", "1,2,3,4 5,6,7,8")
        story.hold(1, on = true)
        story.report("windows", "0,0,0,0 5,6,7,8")
        assertFalse(landing.open)
        // Its own goes out of sight. There is nothing to put the keyboard on in a test, which is all that may go wrong.
        runCatching { story.report("windows", "1,2,3,4 0,0,0,0") }
        assertTrue(landing.open)
    }

    /** When the page is put up anew it starts from the beginning, and so must the crane. */
    @Test
    fun theCraneTakesItsBrickBack() = with(Climb(desk)) {
        story.forget()
        assertEquals(listOf("story.laid="), stage.texts)
    }

    /** A phone turned over: at rest on the same landing, or as far from it to the next. And turned back, where it was. */
    @Test
    fun aTurnedPhoneShowsTheSameLanding() {
        // The chapters above are another height then, too.
        fun Sheet.rests(top: Int) = List(8) { top + places.restOf(it).roundToInt() } + (top + places.height.roundToInt())
        val upright = phone.rests(top = 14471)
        val sideways = turned.rests(top = 9909)
        for (n in 0..7) for (part in listOf(0f, 0.3f, 0.8f)) {
            val from = upright[n] + ((upright[n + 1] - upright[n]) * part).roundToInt()
            val spot = assertNotNull(spotBetween(ToySection.Story, upright, from))
            val to = spot.scroll(assertNotNull(Way(ToySection.Story, n).span(sideways)), window = 390)
            if (part == 0f) assertEquals(sideways[n], to) else assertTrue(to in sideways[n] + 1..<sideways[n + 1])
            val back = assertNotNull(spotBetween(ToySection.Story, sideways, to))
            val again = back.scroll(assertNotNull(Way(ToySection.Story, n).span(upright)), window = 844)
            assertTrue(abs(again - from) <= 2, "stop $n + $part: $again, not $from")
        }
        assertNull(spotBetween(ToySection.Story, upright, upright.first() - 1))
        assertNull(spotBetween(ToySection.Story, upright, upright.last()))
        assertNull(spotBetween(ToySection.Story, emptyList(), 100))

        // The page does it so while it is laid out anew.
        with(Climb(phone)) {
            val place = ReadersPlace(page).also { it.restsAt(ToySection.Story, story.landings, story::rests) }
            place.restore(Column)
            page.jumpTo(story.rests()[3] + 90)
            place.hold()
            val part = 90f / (story.rests()[4] - story.rests()[3])
            story.places = turned.places
            page.placed(ToySection.Story, 3400)
            place.restore(Column)
            val (from, to) = story.rests().subList(3, 5)
            assertEquals((from + (to - from) * part).roundToInt(), scroll.value)
            assertEquals(3400 + turned.places.restOf(3).roundToInt(), from)
        }
    }

    /** A keyboard goes, and the page is taller: what they were reading may be further down the window than its chapter allows. */
    @Test
    fun aTallerWindowDoesNotTakeTheReaderToTheChapterBefore() = with(Climb(phone)) {
        var rests = listOf(5100, 5500)
        val place = ReadersPlace(page).also { it.restsAt(ToySection.Story, story.landings) { rests } }
        page.placed(ToySection.Shelf, 2000)
        place.restore(Column)
        page.jumpTo(5300)
        place.hold()
        rests = listOf(2700, 3100)
        page.placed(ToySection.Story, 3000)
        place.restore(Column)
        assertEquals(3000, scroll.value)
        // And back.
        place.hold()
        rests = listOf(5100, 5500)
        page.placed(ToySection.Story, 5000)
        place.restore(Column)
        assertEquals(5300, scroll.value)
    }

    /** Who comes to a stop by its address goes on from there with the keyboard, not from the chapter's start. */
    @Test
    fun everyStopHasAPlaceForTheKeyboard() = with(Climb(desk)) {
        val place = ReadersPlace(page)
        assertNull(place.landingOf(ToySection.Story, 1))
        place.restsAt(ToySection.Story, story.landings, story::rests)
        assertEquals(StoryCopy.stops(Me).size, story.landings.size)
        assertEquals(story.landings, (1..7).map { place.landingOf(ToySection.Story, it) })
        // The chapter's start, and its end.
        for (n in listOf(0, 8)) assertNull(place.landingOf(ToySection.Story, n))
        assertNull(place.landingOf(ToySection.Apps, 1))
    }

    /** The page's column, of which nothing is asked here. */
    private object Column : LayoutCoordinates {
        override val size = IntSize.Zero
        override val providedAlignmentLines = emptySet<AlignmentLine>()
        override val parentLayoutCoordinates = null
        override val parentCoordinates = null
        override val isAttached = true
        override fun windowToLocal(relativeToWindow: Offset) = relativeToWindow
        override fun localToWindow(relativeToLocal: Offset) = relativeToLocal
        override fun localToRoot(relativeToLocal: Offset) = relativeToLocal
        override fun localPositionOf(sourceCoordinates: LayoutCoordinates, relativeToSource: Offset) = relativeToSource
        override fun localBoundingBoxOf(sourceCoordinates: LayoutCoordinates, clipBounds: Boolean) = Rect.Zero
        override fun get(alignmentLine: AlignmentLine) = AlignmentLine.Unspecified
    }
}
