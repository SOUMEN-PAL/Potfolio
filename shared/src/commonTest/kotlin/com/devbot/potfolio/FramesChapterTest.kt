package com.devbot.potfolio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.devbot.potfolio.content.FrameRun
import com.devbot.potfolio.content.FramesCopy
import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.toys.FramesFirst
import com.devbot.potfolio.toys.FramesMachine
import com.devbot.potfolio.toys.FramesPose
import com.devbot.potfolio.toys.FramesPresses
import com.devbot.potfolio.toys.FramesSizes
import com.devbot.potfolio.toys.FramesState
import com.devbot.potfolio.toys.FramesView
import com.devbot.potfolio.toys.Point3
import com.devbot.potfolio.toys.ToyMetrics
import com.devbot.potfolio.toys.floorSpots
import com.devbot.potfolio.toys.hopOf
import com.devbot.potfolio.toys.inkOf
import com.devbot.potfolio.toys.lowest
import com.devbot.potfolio.toys.slotAt
import com.devbot.potfolio.toys.tapeWords
import com.devbot.potfolio.toys.view
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The chapter on frame times: what it says, and where it puts things. The places are those of the design. */
class FramesChapterTest {
    @Test
    fun theTwoRunsAreAsLongAsEachOtherAndShowWhatTheCopySaysOfThem() {
        val (before, after) = FrameRun.entries
        assertEquals(listOf(64, 64), FrameRun.entries.map { it.ms.size })
        // "a long blank wait, then uneven frames, eleven of them over the 8.3 ms line"
        assertEquals(13, before.ms.takeWhile { it == 0f }.size)
        assertEquals(11, before.ms.count { it > FrameRun.Budget })
        // "every frame sits under the 8.3 ms line, from the first one"
        assertTrue(after.ms.all { it > 0f && it < FrameRun.Budget })
        // A late frame takes as many slots as the budget goes into it, and none of its own begin while it does.
        before.ms.forEachIndexed { slot, ms ->
            val next = (slot + 1 until slot + FrameRun.slotsOf(ms)).mapNotNull(before.ms::getOrNull)
            assertTrue(next.all { it == 0f }, "slot $slot")
        }
    }

    @Test
    fun aSlotShowsTheFrameThatIsOnThePhone() {
        val run = FrameRun.Before
        assertEquals(listOf(0f, 0f, 7.4f, 15.8f, 15.8f, 6.2f), listOf(0, 12, 13, 14, 15, 16).map(run::shown))
        // 18.9 ms is two slots late.
        assertEquals(listOf(18.9f, 18.9f, 18.9f, 6.6f), (22..25).map(run::shown))
        // From the first frame on, there is always one on the phone.
        assertTrue((13..63).all { run.shown(it) > 0f } && (0..63).all { FrameRun.After.shown(it) == FrameRun.After.ms[it] })
        assertEquals("Slot 15 of 64: 15.8 ms, late", FramesCopy.slot(14, run.shown(14)))
        assertEquals("Slot 14 of 64: 7.4 ms, on time", FramesCopy.slot(13, run.shown(13)))
        assertEquals("Slot 1 of 64: blank", FramesCopy.slot(0, run.shown(0)))
    }

    @Test
    fun theCopyIsSetWithPrintersMarksAndSaysWhatTheSheetSays() {
        val perf = Me.perf
        assertEquals("Performance before pixels", perf.title)
        assertEquals(
            listOf(
                "janky frames at 120 Hz on a budget Android phone: 0",
                "animation size after taking the file apart: 3 to 1.1 MB",
                "of pixels differ from the designer’s frames: < 1.3 %",
            ),
            perf.stats.map(FramesCopy::stat),
        )
        val said = FramesCopy.HowTo + FramesCopy.Signs.values + FrameRun.entries.flatMap(FramesCopy::snail) +
            listOf(FramesCopy.Scene, FramesCopy.Lead, FramesCopy.SmallPrint, FramesCopy.Claim, FramesCopy.Tape) +
            listOf(FramesCopy.tryIt(true), FramesCopy.slow(5), FramesCopy.smooth(5, 60), FramesCopy.measured(1234)) +
            Me.principles.map { FramesCopy.set(it.body) } + FramesCopy.set(Me.chapter(PageSection.Zynetic).quote!!)
        assertTrue(said.none { '\'' in it || '"' in it || '—' in it }, said.toString())
        assertEquals("That heading is 1,234 px wide. I checked.", FramesCopy.measured(1234))
        assertEquals("That heading is 635 px wide. I checked.", FramesCopy.measured(635))
        // The title doesn't play for a visitor who asked for less motion, so it isn't offered.
        assertTrue("Press the title" in FramesCopy.tryIt(true) && "title" !in FramesCopy.tryIt(false))
    }

    /** The scene takes them apart by these marks. */
    @Test
    fun whatTheSceneIsToldHasNoMarkOfItsListsInIt() {
        val lines = FramesCopy.Signs.values + FrameRun.entries.flatMap(FramesCopy::snail)
        // The scene looks its signs up by these names, and has a number put in place of the #.
        assertEquals(setOf("blank", "none", "waiting", "limit", "why", "under", "over"), FramesCopy.Signs.keys)
        assertTrue(lines.none { '\n' in it || it.isBlank() } && '#' in FramesCopy.Signs.getValue("over"))
        assertEquals(
            listOf("Blank wait while the file parses", "no frame yet", "waiting", "8.3 ms", "under budget", "# ms over budget"),
            listOf("blank", "none", "waiting", "limit", "under", "over").map(FramesCopy.Signs::getValue),
        )
    }

    @Test
    fun aPressBeforeTheSceneIsThereCountsOnce() {
        val stage = ToldStage(SceneStatus.Loading)
        val presses = FramesPresses(stage, "frames")
        val belt = FramesState(stage, presses, reduced = false)
        belt.press("poke")
        belt.press("play")
        assertEquals(emptyList(), stage.texts)
        // Which run it starts with, it reads when it is built.
        belt.pick(FrameRun.After)
        assertEquals(listOf("frames.lane=after"), stage.texts)
        stage.status = SceneStatus.Ready
        repeat(2) { presses.sceneIsThere() }
        assertEquals(listOf("frames.lane=after", "frames.press=play"), stage.texts)
        belt.press("step")
        belt.scrub(12)
        assertEquals(listOf("frames.press=step", "frames.scrub=12"), stage.texts.takeLast(2))
        assertEquals(12, belt.slot)
        // The run that is on already isn't put on again.
        belt.pick(FrameRun.After)
        assertEquals(4, stage.texts.size)
    }

    @Test
    fun theTapeMeasuresOnceItIsThereAsWell() {
        val stage = ToldStage(SceneStatus.Loading)
        val presses = FramesPresses(stage, "frames/tape")
        presses.send("press", "measure")
        assertEquals(emptyList(), stage.texts)
        stage.status = SceneStatus.Ready
        repeat(2) { presses.sceneIsThere() }
        assertEquals(listOf("frames/tape.press=measure"), stage.texts)
        presses.send("press", "measure")
        assertEquals(2, stage.texts.size)
    }

    /** Or it would read out where the belt was before, for as long as the belt stands. */
    @Test
    fun aScreenReaderIsToldTheSlotTheBeltStandsAt() {
        val stage = ToldStage()
        val belt = FramesState(stage, FramesPresses(stage, "frames"), reduced = false)
        val first = belt.heard
        assertEquals(belt.slot, first)
        // While it runs, a new slot all the time would never let the reader finish.
        belt.report("slot", "40")
        assertEquals(first, belt.heard)
        belt.hear()
        assertEquals(40, belt.heard)
        // It stops: the scene tells the slot, then the time there.
        belt.report("playing", "0")
        belt.report("slot", "42")
        belt.report("stands", "8.1")
        assertEquals(42, belt.heard)
        // The next frame took as long, so the time isn't told again.
        belt.report("slot", "43")
        assertEquals(43, belt.heard)
        belt.scrub(12)
        assertEquals(12 to 12, belt.slot to belt.heard)
        belt.report("playing", "1")
        belt.report("stands", "")
        belt.report("slot", "13")
        assertEquals(12, belt.heard)
    }

    @Test
    fun thePageSaysWhatTheSceneReports() {
        val stage = ToldStage()
        val belt = FramesState(stage, FramesPresses(stage, "frames"), reduced = false)
        assertEquals(true to null, belt.playing to belt.stands)
        belt.report("slot", "41")
        belt.report("playing", "0")
        // It is still running out: no time to show yet.
        belt.report("stands", "")
        assertEquals(Triple(41, false, null), Triple(belt.slot, belt.playing, belt.stands))
        belt.report("stands", "20.6")
        assertEquals("20.6 ms, late", belt.stands?.let(FramesCopy::time))
        belt.report("stands", "0")
        assertEquals("blank", belt.stands?.let(FramesCopy::time))
        belt.report("playing", "1")
        belt.report("stands", "")
        assertEquals(true to null, belt.playing to belt.stands)
        belt.report("said", "Still parsing.")
        assertEquals("Still parsing.", belt.said)
        assertEquals(false, FramesState(stage, FramesPresses(stage, "frames"), reduced = true).playing)
        // The page takes it back when it goes, or the belt would be found as it was left when it is put up anew.
        belt.forget()
        assertEquals(listOf("frames.lane=before", "frames.kept="), stage.texts)
    }

    @Test
    fun everySlotCanBeFoundOnTheGraph() {
        assertEquals((0..63).toList(), (0..63).map { slotAt(it * 6.5f + 3f, 416f) })
        assertEquals(listOf(0, 0, 63, 63), listOf(-20f, 0f, 416f, 900f).map { slotAt(it, 416f) })
        assertTrue(slotAt(5f, 0f) in 0..63)
    }

    @Test
    fun onADeskTheMachineHasTheFirstScreenAndTheControlsStandInItsCorner() {
        val (sizes, at) = first(1440f, 900f)
        near(Rect(0f, 0f, 1440f, 1110f), at.belt)
        near(Rect(947.5f, 637.5f, 1362.4f, 872f), at.deck)
        near(Offset(77.6f, 1090f), at.read)
        near(Offset(947.5f, 928f), at.how)
        assertEquals(123.84f, sizes.title, 0.01f)
        // Up to 1300 there is no empty floor for them, so they have a card, which stands out by 4 to each side.
        val (small, card) = first(1280f, 720f)
        assertTrue(small.card && !sizes.card)
        assertEquals(436f, card.deck.width, 0.01f)
        assertEquals(1280f - 51.2f + 4f, card.deck.right, 0.01f)
        assertEquals(860f - 28f, card.deck.bottom, 0.01f)
    }

    @Test
    fun narrowerTheControlsAreUnderTheMachineAndTheWordsUnderThem() {
        val (_, tablet) = first(820f, 1180f)
        near(Rect(0f, 252f, 820f, 936.4f), tablet.belt)
        assertEquals(902.4f, tablet.deck.top, 0.5f)
        val (_, hand) = first(390f, 844f)
        near(Rect(0f, 171.7f, 390f, 632f), hand.belt)
        assertEquals(598f, hand.deck.top, 0.5f)
        for (at in listOf(tablet, hand)) {
            assertEquals(at.belt.bottom - 34f, at.deck.top, 0.01f)
            assertEquals(at.deck.bottom + 40f, at.read.y, 0.01f)
            assertTrue(at.how.y > at.read.y + Read && at.height == at.how.y + HowTo)
        }
    }

    @Test
    fun without3dBothGraphsStandUnderTheTitle() {
        for ((width, height) in listOf(1440f to 900f, 820f to 1180f, 390f to 844f)) {
            val (sizes, at) = first(width, height, flat = true)
            assertEquals(Rect.Zero, at.belt)
            assertEquals(sizes.room, at.deck.width, 0.01f)
            assertTrue(at.deck.top >= at.title.y + sizes.title * 1.96f && at.read.y >= at.deck.bottom + 40f, "$width $at")
        }
    }

    /** In every window there is, with the camera leaning after the mouse to any side. */
    @Test
    fun nothingOnTheBeltReachesTheTitle() = everywhere { sizes, at, where ->
        val ink = ink(sizes)
        val view = at.view(sizes, ink)
        val words = ink.map { it.translate(at.title - at.belt.topLeft) }
        if (sizes.wide) {
            val ride = FramesView.longestRide(view, words)
            assertTrue(view.clearance(words, ride) >= FramesView.Gap, "$where: ${view.clearance(words, ride)}")
            // The snail still has late bars to ride on, and more than one of them.
            assertTrue(FrameRun.Before.ms.count { it > FrameRun.Budget && it <= ride } >= 4, "$where: up to $ride ms")
        }
        // The phone is beside the title, or under it with some air between.
        for (word in words) {
            val beside = word.right <= view.phone.left || word.left >= view.phone.right
            assertTrue(beside || view.phone.top >= word.bottom + FramesView.PhoneGap - 0.1f, "$where: ${view.phone} $word")
        }
        // It is never made so small that it is lost.
        assertTrue(view.zoom in 0.75f..1f && view.scale in 0.076f..0.128f, "$where: ${view.zoom} ${view.scale}")
    }

    @Test
    fun theDrumTheSnailAndPipAreClearOfTheControls() = everywhere { sizes, at, where ->
        val view = at.view(sizes, ink(sizes))
        val deck = at.deck.translate(-at.belt.topLeft)
        val (snail, pip) = view.floorSpots(deck)
        val window = Rect(Offset.Zero, view.window)
        for (spot in listOf(snail, pip)) {
            assertTrue(window.contains(spot), "$where: $spot is out of $window")
            // Their feet are over the controls, or left of them.
            assertTrue(spot.y < deck.top + 2f || spot.x < deck.left - 50f, "$where: $spot is behind $deck")
        }
        assertTrue((snail - pip).getDistance() > 60f, "$where: $snail $pip")
        // At its widest the card covered the drum's foot in the design as well, by no more than this.
        assertTrue(view.foot.y <= deck.top + 24f, "$where: ${view.foot} $deck")
    }

    @Test
    fun theViewIsTheDesignsWhereNothingIsInItsWay() {
        val (sizes, at) = first(1440f, 900f)
        val view = at.view(sizes, emptyList())
        assertEquals(1f to Offset.Zero, view.zoom to view.shift)
        // Measured in the design: the phone, and the snail's place in After.
        near(Rect(1075f, 73f, 1287f, 470f), view.phone, by = 6f)
        near(Offset(782.5f, 866f), view.floorSpots(at.deck).first)
        // What is seen at a place of the floor is that place again.
        val spot = Offset(300f, 800f)
        near(spot, view.see(view.floorAt(spot)))
        near(spot, view.copy(zoom = 0.9f, shift = Offset(12f, 30f)).let { it.see(it.floorAt(spot)) })
    }

    /** Every one is another number here, so none can stand in the place of the next. The scene reads them in this order. */
    @Test
    fun theSceneIsToldTheViewInNumbers() {
        val pose = FramesPose(
            Point3(-1.5f, 5.5f, 15.5f), Point3(-1f, 2.5f, 0.5f),
            yaw = 0.75f, Point3(3.5f, 0f, -2.5f), look = 0.25f, turn = 0.375f,
            onBar = 1.25f, onFloor = 0.875f, pipSize = 1.125f,
        )
        val view = FramesView(
            pose, Size(1440f, 1110f), spill = 210f, zoom = 0.9375f, shift = Offset(12f, 34f), scale = 0.0625f,
            snailShare = 0.8f, snailGrown = 4.5f,
        )
        assertEquals(
            "-1.5,5.5,15.5,-1,2.5,0.5,0.75,3.5,-2.5,0.25,0.375,0.9375,12,34,900,0.0625,1,4.5,13.1",
            view.told(13.1f).split(',').joinToString(",") { it.toFloat().toString().removeSuffix(".0") },
        )
    }

    /** The other three the scene takes apart by their order, with their windows. */
    @Test
    fun theSceneIsToldWhereTheWordsTheControlsAndTheSnailAre() {
        for ((width, height) in listOf(1440f to 900f, 390f to 844f)) {
            val (sizes, at) = first(width, height)
            val told = FramesMachine(sizes, ink(sizes)).at(at).mapValues { (_, list) ->
                list.split(' ').map { place -> place.split(',').map(String::toFloat) }
            }
            val (snail, pip) = at.view(sizes, ink(sizes)).floorSpots(at.deck.translate(-at.belt.topLeft))
            assertEquals(2, told.getValue("spots").size)
            near(snail, told.getValue("spots")[0].let { Offset(it[0], it[1]) }, by = 0.1f)
            near(pip, told.getValue("spots")[1].let { Offset(it[0], it[1]) }, by = 0.1f)
            fun places(name: String) = told.getValue(name).map { (x, y, w, h) -> Rect(x, y, x + w, y + h) }
            near(at.deck.translate(-at.belt.topLeft), places("deck").single(), by = 0.1f)
            val words = ink(sizes).map { it.translate(at.title - at.belt.topLeft) }
            assertEquals(words.size, places("words").size)
            words.zip(places("words")).forEach { (want, got) -> near(want, got, by = 0.1f) }
        }
    }

    @Test
    fun theTapeIsToldFromWhereToWhereItsHeadingGoes() =
        assertEquals("77.60,712.85,92.50", tapeWords(left = 77.6f, width = 635.25f, size = 92.5f))

    /** A descender hangs under the line, and of a p only the stem does. */
    @Test
    fun onlyWhatHangsUnderTheLineAddsToTheInkOfAWord() {
        val row = listOf(Triple('p', 0f, 60f), Triple('i', 60f, 30f), Triple('x', 90f, 55f))
        val ink = inkOf(row, foot = 200f, size = 100f)
        near(Rect(0f, 127.8f, 145f, 201.2f), ink[0], by = 0.01f)
        near(Rect(0f, 200f, 30f, 217.7f), ink[1], by = 0.01f)
        assertEquals(2, ink.size)
        assertEquals(1, inkOf(row.drop(1), foot = 200f, size = 100f).size)
    }

    @Test
    fun theTitlesLastWordHopsLast() {
        // Where "Performance", "before" and "pixels" stand in the design, as shares of its room.
        fun hop(x: Float, word: Float, at: Float) = hopOf(x * 1000f, word * 1000f, room = 1000f, at)
        val before = 0.35f
        val pixels = listOf(0.434f, 0.51f, 0.54f, 0.61f, 0.68f, 0.71f)
        assertEquals(0f, hop(0f, 0f, at = 0.03f))
        assertTrue(hop(0f, 0f, at = 0.05f) > 0f, "the first letter goes at once")
        // They are down when the last of "before" is all but down, and all but the first go as one.
        for (x in pixels) assertEquals(0f, hop(x, 0.434f, at = 0.57f), "$x")
        assertTrue(hop(before, 0f, at = 0.57f) > 0.8f)
        assertEquals(1, pixels.drop(1).map { hop(it, 0.434f, at = 0.8f) }.distinct().size)
        for (x in pixels) assertEquals(1f, hop(x, 0.434f, at = 1f), "$x is down at the end")
    }

    /**
     * The scene has these measures too. What is wanted here was measured in the running scene, at 1440 by 900 with nothing in the
     * way: the caps and the eyes as its own camera saw them. The snail is never quite still, so its eyes have some more room.
     */
    @Test
    fun theViewIsWhatTheSceneDraws() {
        val (sizes, at) = first(1440f, 900f)
        val view = at.view(sizes, emptyList())
        fun List<Offset>.box() = Rect(minOf { it.x }, minOf { it.y }, maxOf { it.x }, maxOf { it.y })
        val bar = view.bar(6f, 20.6f).box()
        near(Offset(824.3f, 295.4f), bar.topCenter, by = 4f)
        val eyes = view.eyes(8f, 13.1f).box()
        assertEquals(294f, eyes.top, 6f)
        assertTrue(633f in eyes.left - 6f..eyes.right + 6f, "$eyes")
    }

    /** What happens on the floor beside the belt is under a low window's foot at first. */
    @Test
    fun thePageGoesJustFarEnoughToShowTheFloor() {
        val far = listOf(1280f to 720f, 1024f to 768f, 1366f to 768f, 1440f to 900f, 1920f to 1080f)
            .map { (width, height) -> first(width, height).second.lowest(height) }
        assertTrue(far[0] in 80f..140f && far[1] in 40f..100f, "$far")
        assertEquals(listOf(0f, 0f, 0f), far.drop(2).map { if (it < 0.5f) 0f else it }, "$far")
    }

    @Test
    fun theThreeCardsFitEachOther() {
        val at = FramesSizes(ToyMetrics(1440f, 900f), flat = false).numbers(listOf(65f, 65f, 65f), quote = 268.8f, claim = 218.4f)
        val top = 1491.6f - 1390.8f
        near(Rect(0f, top, 523.7f, top + 735f), at.cards[0], by = 1.5f)
        near(Rect(543.7f, top, 1284.8f, top + 411.3f), at.cards[1], by = 1.5f)
        near(Rect(543.7f, 1934.8f - 1390.8f, 1284.8f, 1934.8f - 1390.8f + 291.8f), at.cards[2], by = 1.5f)
        near(Rect(0f, 2258.6f - 1390.8f, 741.1f, 2258.6f - 1390.8f + 352.3f), at.cards[3], by = 1.5f)
        // On a phone they are under each other, each as tall as it needs to be.
        val hand = FramesSizes(ToyMetrics(390f, 844f), flat = false).numbers(listOf(44f, 44f, 44f), quote = 223f, claim = 182f)
        for ((over, under) in hand.cards.zipWithNext()) assertEquals(over.bottom + 28f, under.top, 0.01f)
        assertTrue(hand.cards.all { it.left == 0f && it.width == 358f } && hand.height == hand.cards.last().bottom)
    }

    @Test
    fun aPrinciplesWordsEndWithItsHeading() {
        val at = FramesSizes(ToyMetrics(1440f, 900f), flat = false).creed(188.7f, 153.4f, 177.8f, 123.5f)
        val top = 2610.8f
        near(Offset(-0.9f, 2731.8f - top), at.soft, by = 1f)
        near(Offset(869.9f, 2756.8f - top), at.softNote, by = 1.5f)
        near(Offset(-4.1f, 3004f - top), at.measured, by = 1f)
        near(Rect(-57.6f, 2963.2f - top, 869.9f, 3265.2f - top), at.tape, by = 1f)
        val hand = FramesSizes(ToyMetrics(390f, 844f), flat = false).creed(81.1f, 136.9f, 76.4f, 111.6f)
        assertTrue(hand.softNote.y >= hand.soft.y + 81.1f && hand.measured.y >= hand.softNote.y + 136.9f)
        assertTrue(hand.measuredNote.y >= hand.tape.bottom && hand.softNote.x == 0f)
        assertNull(listOf(hand.soft, hand.measured).firstOrNull { it.x > 0f })
    }

    /** They are drawn below the tape's window, which would cut them off, so that they are read first. */
    @Test
    fun theTapesWindowIsClearOfTheFirstPrinciple() {
        for (width in 320..2560 step 20) {
            val sizes = FramesSizes(ToyMetrics(width.toFloat(), 900f), flat = false)
            for (note in listOf(90f, 154f, 260f)) {
                val at = sizes.creed(sizes.principle * 2.1f, note, sizes.principle * 1.96f, note)
                val foot = maxOf(at.soft.y + sizes.principle * 2.1f, at.softNote.y + note)
                assertTrue(at.tape.top >= foot + 6f, "$width $note: $at")
            }
        }
    }

    private fun first(width: Float, height: Float, flat: Boolean = false): Pair<FramesSizes, FramesFirst> {
        val sizes = FramesSizes(ToyMetrics(width, height), flat)
        val deck = when {
            flat -> 485f
            sizes.card -> 250.5f
            sizes.wide -> 234.5f
            else -> if (sizes.m.small) 282f else 274f
        }
        return sizes to sizes.first(sizes.title * 1.96f, deck, Read, HowTo)
    }

    /** About what the title covers, from its own top left: two lines, and the foot of the p in "pixels". */
    private fun ink(sizes: FramesSizes): List<Rect> = with(sizes.title) {
        listOf(
            Rect(0f, 0.12f * this, 7.45f * this, 0.86f * this),
            Rect(0f, 1.1f * this, 7.33f * this, 1.84f * this),
            Rect(4.08f * this, 1.83f * this, 4.38f * this, 2f * this),
        )
    }

    private fun everywhere(check: (FramesSizes, FramesFirst, String) -> Unit) {
        val widths = listOf(320, 360, 390, 700, 701, 820, 1000, 1001, 1073, 1280, 1300, 1301, 1440, 1680, 1920, 2560)
        for (width in widths) {
            for (height in listOf(390, 600, 720, 780, 844, 900, 1000, 1080, 1440)) {
                val (sizes, at) = first(width.toFloat(), height.toFloat())
                check(sizes, at, "$width by $height")
            }
        }
    }

    private fun near(want: Offset, got: Offset, by: Float = 0.6f) =
        assertTrue((want - got).getDistance() <= by, "want $want, got $got")

    private fun near(want: Rect, got: Rect, by: Float = 0.6f) {
        near(want.topLeft, got.topLeft, by * 1.5f)
        near(want.bottomRight, got.bottomRight, by * 1.5f)
    }

    private companion object {
        const val Read = 300f
        const val HowTo = 384f
    }
}
