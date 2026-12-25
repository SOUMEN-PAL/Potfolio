package com.devbot.potfolio

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextRange
import com.devbot.potfolio.content.BeaconCopy
import com.devbot.potfolio.content.BeaconMessageKind
import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.toys.BeaconAtMost
import com.devbot.potfolio.toys.BeaconPartsSizes
import com.devbot.potfolio.toys.BeaconPegWall
import com.devbot.potfolio.toys.BeaconSizes
import com.devbot.potfolio.toys.BeaconState
import com.devbot.potfolio.toys.BeaconWallSizes
import com.devbot.potfolio.toys.BeaconWallState
import com.devbot.potfolio.toys.ToyMetrics
import com.devbot.potfolio.toys.beaconCodeLines
import com.devbot.potfolio.toys.beaconGullFalls
import com.devbot.potfolio.toys.beaconGullTurns
import com.devbot.potfolio.toys.beaconScrollTo
import com.devbot.potfolio.toys.beaconShares
import com.devbot.potfolio.toys.newLineFrom
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The lighthouse's chapter: what it says, where it puts things, and its wall. The places are those of the design. */
class BeaconChapterTest {
    private val sdk = Me.featuredSdk
    private val why = Me.chapter(PageSection.UnderTheUi)
    private val desk = ToyMetrics(1440f, 900f)
    private val phone = ToyMetrics(390f, 844f)

    /** Every size the chapter was drawn for, and some at the edges between two layouts. */
    private val windows = listOf(
        1920 to 1080, 1440 to 900, 1440 to 720, 1281 to 831, 1280 to 720, 1201 to 1100, 1199 to 1100, 1073 to 937, 1024 to 768,
        1001 to 748, 1000 to 900, 950 to 1000, 844 to 390, 820 to 1180, 641 to 900, 640 to 900, 561 to 800, 390 to 844,
        360 to 740,
    ).map { (w, h) -> ToyMetrics(w.toFloat(), h.toFloat()) }

    @Test
    fun theCopyIsThePortfoliosWithPrintersMarks() {
        val parts = Me.otherSdks.map(BeaconCopy::about)
        val said = listOf(BeaconCopy.lead(sdk), BeaconCopy.morning(why), BeaconCopy.mirrors(sdk)) + BeaconCopy.why(why) + parts
        assertTrue(said.none { '\'' in it || '"' in it || '—' in it }, said.toString())
        assertTrue(BeaconCopy.lead(sdk).startsWith("A Kotlin Multiplatform client for Beacon, our self-\u2060hosted"))
        assertTrue(BeaconCopy.lead(sdk).endsWith("messages on Android and iOS."))
        assertEquals("One morning our ANR rate jumped from 0.1% to 40%, on flagship phones.", BeaconCopy.morning(why))
        assertTrue(BeaconCopy.why(why)[0].startsWith("The cause was a third-party push SDK"))
        assertTrue("The Bluetooth stack comes from the same instinct" in BeaconCopy.why(why)[1])
        assertFalse("pairs a phone" in BeaconCopy.why(why)[1], "the chapter before has shown that")
        assertEquals("Its API mirrors OneSignal SDK\u00A05.", BeaconCopy.mirrors(sdk))
        assertEquals(listOf("1.2.2", "Android", "iOS"), BeaconCopy.tags(sdk))
        // The one for the web has no version to show.
        assertEquals(listOf("Web"), BeaconCopy.tags(Me.otherSdks[1]))
    }

    @Test
    fun theLineOfCodeBreaksOnlyWhereANameEnds() {
        val parts = BeaconCopy.codeParts(sdk.install!!)
        assertEquals(listOf("implementation(", "\"org.zynetic.beacon:", "beacon-core:1.2.2\")"), parts)
        assertEquals(sdk.install, parts.joinToString(""))
        assertEquals(1, beaconCodeLines(parts) { true }.size)
        assertEquals(listOf(parts[0], parts[1] + parts[2]), beaconCodeLines(parts) { it.length <= 39 })
        assertEquals(parts, beaconCodeLines(parts) { it.length <= 20 })
    }

    @Test
    fun pickingAKindPutsSomethingToSayInTheFieldsUntilTheVisitorTypes() {
        val box = BeaconState(ToldStage())
        assertEquals("Push goes to Android, iOS and the web.", box.status)
        box.pick(BeaconMessageKind.Live)
        assertEquals("Charging your car", box.title.text.toString())
        assertEquals("Live notifications go to Android and iOS.", box.status)
        box.typed()
        box.title.setTextAndPlaceCursorAtEnd("Mine")
        box.pick(BeaconMessageKind.InApp)
        assertEquals("Mine" to BeaconMessageKind.Live.message, box.title.text.toString() to box.message.text.toString())
        assertEquals("In-app messages go to Android and iOS.", box.status)
    }

    /** The tower sends too when it is pressed, and with what is chosen by then. */
    @Test
    fun aKindIsToldToTheSceneAsSoonAsItIsPicked() {
        val stage = ToldStage()
        BeaconState(stage).pick(BeaconMessageKind.Live)
        val live = BeaconMessageKind.Live
        assertEquals(listOf("beacon.kind=live", "beacon.title=${live.title}", "beacon.message=${live.message}"), stage.texts)
    }

    @Test
    fun aFieldTakesOnlySoMuchAndCutsOffTheRest() {
        var typed = 0
        val most = BeaconAtMost(48) { typed++ }
        fun into(field: TextFieldState, text: String) = field.edit {
            append(text)
            with(most) { transformInput() }
        }
        val field = TextFieldState("a".repeat(47))
        into(field, "b")
        assertEquals("a".repeat(47) + "b", field.text.toString())
        into(field, "c")
        assertEquals("a".repeat(47) + "b", field.text.toString())
        val pasted = TextFieldState("Your ")
        into(pasted, "car ".repeat(40))
        assertEquals("Your " + "car ".repeat(40).take(43), pasted.text.toString())
        assertTrue(typed > 0)
    }

    @Test
    fun sendSaysSoAtOnceAndAPressBeforeTheSceneIsThereCountsOnce() {
        val stage = ToldStage(SceneStatus.Loading)
        val box = BeaconState(stage)
        repeat(2) { box.send() }
        assertEquals("Sending…" to BeaconState.Light.Busy, box.status to box.light)
        assertEquals(emptyList(), stage.texts)
        stage.status = SceneStatus.Ready
        repeat(2) { box.sceneIsThere() }
        assertEquals(listOf("beacon.send=go"), stage.texts)
        // The words go before the press.
        stage.texts.clear()
        box.title.setTextAndPlaceCursorAtEnd("   ")
        box.message.setTextAndPlaceCursorAtEnd(" Hello ")
        box.send()
        assertEquals(listOf("beacon.kind=push", "beacon.title=Untitled", "beacon.message=Hello", "beacon.send=go"), stage.texts)
        // The page takes it back when it goes, or the scene would still show the message when it is put up anew.
        box.forget()
        assertEquals("beacon.last=", stage.texts.last())
    }

    /** All that scenes/lighthouse.js says about a message. */
    @Test
    fun thePageSaysHowTheMessageIsDoing() {
        val box = BeaconState(ToldStage())
        val told = listOf(
            Triple("sending", "Sending…", BeaconState.Light.Busy),
            Triple("delivered,push", "Delivered to Android, iOS and the web.", BeaconState.Light.Done),
            Triple("delivered,live", "Delivered to Android and iOS.", BeaconState.Light.Done),
            Triple("delivered,inapp", "Delivered to Android and iOS.", BeaconState.Light.Done),
            Triple("staying", "Delivered. The gull is staying.", BeaconState.Light.Gull),
            Triple("unmoved", "Delivered. The gull has not moved.", BeaconState.Light.Gull),
        )
        for ((word, line, light) in told) {
            box.report("said", word)
            assertEquals(line to light, box.status to box.light)
        }
    }

    @Test
    fun aMessageOnItsWayArrivesAsWhatItWasSentAs() {
        val box = BeaconState(ToldStage())
        box.report("said", "sending")
        box.pick(BeaconMessageKind.InApp)
        assertEquals("Sending…", box.status)
        box.report("said", "delivered,push")
        assertEquals("Delivered to Android, iOS and the web.", box.status)
        // Only then does another kind say where it would go.
        box.pick(BeaconMessageKind.Live)
        assertEquals(BeaconMessageKind.Live.aim to BeaconState.Light.Off, box.status to box.light)
    }

    /** A browser takes an empty last line for the end of the one before. */
    @Test
    fun onAnEmptyLastLineTheCursorIsOurs() {
        assertEquals(1, newLineFrom("A\n", TextRange(2)))
        assertEquals(2, newLineFrom("A\n\n", TextRange(3)))
        assertEquals(0, newLineFrom("A\n", TextRange(0, 2)), "all is selected")
        assertEquals(0, newLineFrom("A\n", TextRange(2, 0)))
        for ((text, at) in listOf("" to 0, "A" to 1, "A\n" to 1, "A\nB" to 3)) assertEquals(-1, newLineFrom(text, TextRange(at)))
    }

    @Test
    fun onADeskAllIsOnOneScreen() {
        val sizes = BeaconSizes(desk, flat = false)
        assertFalse(sizes.stacked)
        val at = sizes.place(lead = 82.3f, box = 358f)
        near(Offset(77.6f, 335f), at.lead)
        near(Offset(77.6f, 497f), at.box!!)
        assertEquals(900f, at.height)
        assertEquals(Rect(0f, 0f, 1440f, 970f), at.scene)
        for (m in windows) for (box in listOf(201f, 358f)) {
            val it = BeaconSizes(m, flat = false).place(lead = 80f, box)
            assertTrue(it.scene!!.bottom >= it.foot + 60f, "the scene ends under its tray, with room for a shadow, at $m")
        }
        // In a low window the box ends in it, side and all.
        val low = BeaconSizes(ToyMetrics(1280f, 720f), flat = false).place(lead = 69.9f, box = 324f)
        assertTrue(low.box!!.y + 324f + 11f <= 720f, "$low")
    }

    @Test
    fun narrowerThePartsAreUnderEachOther() {
        val at = BeaconSizes(phone, flat = false).place(lead = 100.8f, box = 324f)
        assertTrue(at.word.y < at.foot && at.box!!.y < at.foot && at.box.y + 324f + 11f < at.lead.y, "$at")
        assertEquals(at.lead.y + 100.8f, at.height, 0.01f)
        // So are those of a window that is wide enough, but so tall that a scene in it would float in nothing.
        fun stacked(width: Float, height: Float) = BeaconSizes(ToyMetrics(width, height), flat = false).stacked
        assertEquals(listOf(true, false), listOf(1000f, 1001f).map { stacked(it, 900f) })
        assertEquals(listOf(true, false), listOf(1199f, 1200f).map { stacked(it, 1100f) })
        assertEquals(listOf(false, true), listOf(1099f, 1100f).map { stacked(1073f, it) })
        assertFalse(stacked(1024f, 768f))
        assertTrue(stacked(1024f, 1366f))
    }

    /** What it says of a message is at the box's foot, and is the answer to a press. */
    @Test
    fun theBoxEndsInTheWindowWhereItOnlyJustWouldNot() {
        fun at(width: Float, height: Float, box: Float) =
            BeaconSizes(ToyMetrics(width, height), flat = false).place(lead = 60f, box)
        assertTrue(at(1000f, 900f, box = 201f).box!!.y + 201f + 11f <= 900f)
        assertTrue(at(1073f, 937f, box = 358f).box!!.y + 358f + 11f <= 937f)
        // Where there is room the scene keeps its size, and so it does where that would make it much too small.
        assertEquals(at(1000f, 1200f, box = 201f).foot, at(1000f, 1000f, box = 201f).foot)
        assertEquals(at(844f, 1180f, box = 201f).foot, at(844f, 390f, box = 201f).foot)
    }

    @Test
    fun nothingOfTheFirstScreenLiesOverSomethingElse() {
        for (m in windows) {
            val sizes = BeaconSizes(m, flat = false)
            // As tall as they are at most: four lines, and the largest box.
            val lead = sizes.lead * sizes.leadLine * 4
            val box = if (sizes.lowest) 324f else if (sizes.low) 332f else 358f
            val at = sizes.place(lead, box)
            val word = sizes.wordBox
            assertTrue(word.right <= m.width && word.left >= 0f, "word at $m")
            assertTrue(at.lead.y >= word.bottom, "lead at $m")
            val first = if (sizes.stacked) at.box!!.y + box to at.lead.y else at.lead.y + lead to at.box!!.y
            assertTrue(first.second >= first.first + 8f - 0.01f, "$at at $m")
            assertTrue(at.height >= at.box.y + box, "height at $m")
        }
    }

    @Test
    fun without3dTheLeadFollowsTheWordAndThereIsNoGap() {
        for (m in windows) {
            val sizes = BeaconSizes(m, flat = true)
            val at = sizes.place(lead = 80f, box = 0f)
            assertNull(at.scene)
            assertNull(at.box)
            assertEquals(at.lead.y + 80f, at.height, 0.01f)
            assertTrue(at.lead.y - sizes.wordBox.bottom < 28.1f, "$at at $m")
        }
    }

    @Test
    fun aSentMessageIsBroughtIntoTheWindowAndNoFurther() {
        fun to(scrolled: Float) = beaconScrollTo(700f, 1670f, 1300f, 1600f, scrolled, window = 800f, nav = 76f)
        assertEquals(1000f, to(1000f))
        assertEquals(1224f, to(1400f))
        assertEquals(800f, to(500f))
        // A phone has room for the whole scene, so the lamp and the gull come back too.
        assertEquals(1000f, beaconScrollTo(1000f, 1610f, 1230f, 1540f, 1300f, window = 844f, nav = 76f))
        assertEquals(1220f, beaconScrollTo(1000f, 1610f, 1230f, 1540f, 1220f, window = 844f, nav = 76f))
        assertEquals(1100f, beaconScrollTo(1000f, 1610f, 1230f, 1540f, 1100f, window = 844f, nav = 76f))
        // Held sideways it has no room even for all that a message lands on, and shows the top of that.
        assertEquals(1224f, beaconScrollTo(1000f, 1770f, 1300f, 1700f, 1500f, window = 390f, nav = 76f))
        assertEquals(1224f, beaconScrollTo(1000f, 1770f, 1300f, 1700f, 1000f, window = 390f, nav = 76f))
    }

    @Test
    fun theKindsShareTheirTray() {
        val wide = listOf(50f, 130f, 120f)
        assertEquals(listOf(60f, 140f, 130f), beaconShares(wide, listOf(50f, 90f, 70f), 330f))
        val tight = beaconShares(wide, listOf(20f, 90f, 70f), 270f)
        assertEquals(270f, tight.sum(), 0.01f)
        assertEquals(45f, tight[0], 0.01f)
        // "Push" is one word, so the others have to break.
        val whole = beaconShares(wide, listOf(50f, 90f, 70f), 270f)
        assertEquals(270f, whole.sum(), 0.01f)
        assertEquals(50f, whole[0])
        assertTrue(whole[1] >= 90f && whole[2] >= 70f, "$whole")
    }

    @Test
    fun theWallIsWhereTheDesignHasIt() {
        val sizes = BeaconWallSizes(desk, room = 1284.8f)
        val at = sizes.place(density = 1f, wide = 213f)
        assertEquals(40 to 10, sizes.cols to sizes.rows)
        assertEquals(22, sizes.peg(1f))
        assertEquals(898f, at.wall.width)
        assertEquals(sizes.inner, at.wall.right, 0.01f)
        assertEquals(at.wall.left, at.one.left)
        assertEquals(at.wall.top + 5f, at.gull.bottom, 1f)
        // On a phone it is a square under both numbers, and the one peg is beside the first.
        val hand = BeaconWallSizes(phone, room = 358f)
        val small = hand.place(density = 3f, wide = 122f)
        assertEquals(20 to 20, hand.cols to hand.rows)
        assertEquals(306f, small.wall.width, 0.01f)
        assertTrue(small.one.left > 122f && small.after.y > small.one.bottom && small.wall.top > small.after.y + 43f, "$small")
    }

    @Test
    fun theWallsPegsFitTheirTrayOnEveryScreen() {
        for (m in windows) for (density in listOf(1f, 1.25f, 1.5f, 2f, 2.625f, 3f)) {
            val sizes = BeaconWallSizes(m, minOf(m.width, 1400f) - m.gutter.value * 2)
            val at = sizes.place(density, wide = 213f)
            assertEquals(400, sizes.cols * sizes.rows)
            val pegs = sizes.peg(density) / density
            assertTrue(pegs * sizes.cols + sizes.rim * 2 <= at.wall.width + 0.05f, "across at $m, $density")
            assertTrue(pegs * sizes.rows + sizes.rim * 2 <= at.wall.height + 0.05f, "down at $m, $density")
            assertTrue(at.wall.left >= -0.01f, "$at at $m")
        }
    }

    @Test
    fun theCardsShareTheRoomAndTheLongestNameFitsInItsCard() {
        for (m in windows) {
            val room = minOf(m.width, 1400f) - m.gutter.value * 2
            val sizes = BeaconPartsSizes(m, room)
            val row = when {
                sizes.wide -> sizes.cards.sum() + 40f
                sizes.narrow -> sizes.cards[0]
                else -> sizes.cards.drop(1).sum() + 20f
            }
            assertEquals(room, row, 0.02f, "$m")
            assertTrue(sizes.title * BeaconPartsSizes.LongName <= sizes.cards[1] - sizes.edge * 2 + 0.01f, "$m")
            assertTrue(sizes.quoteX + sizes.quoteWidth <= room + 0.01f, "$m")
        }
        assertEquals(26f, BeaconPartsSizes(desk, 1284.8f).title)
    }

    @Test
    fun theTowerStandsOutOfItsCard() {
        val wide = BeaconPartsSizes(desk, 1284.8f)
        assertEquals(322f, wide.tower, 2f)
        val narrow = BeaconPartsSizes(phone, 358f)
        assertEquals(358f, narrow.tower)
        assertEquals(-92f, narrow.towerTop, 2f)
    }

    private fun BeaconPegWall.run(seconds: Float): Boolean {
        var moving = true
        repeat((seconds * 60).toInt()) { moving = advance(1f / 60) }
        return moving
    }

    @Test
    fun aPushedPegTakesItsNeighboursAlongAndAllComeToRest() {
        val wall = BeaconPegWall(40, 10)
        assertFalse(wall.advance(1f / 60), "it starts at rest")
        wall.push(20.5f, 5.5f, hard = true)
        assertTrue(wall.run(0.2f))
        val pressed = 5 * 40 + 20
        assertEquals(1f, wall.depth[pressed])
        assertTrue(wall.depth[pressed + 4] > 0.02f, "one out of reach moves too")
        wall.push(20.5f, 5.5f, hard = false)
        assertFalse(wall.run(4f), "a hand that stays holds them, and nothing has to be drawn")
        assertTrue(wall.depth[pressed] >= 0.8f)
        wall.lift()
        assertTrue(wall.run(0.1f), "they come up without it")
        assertFalse(wall.run(6f), "and they come to rest without it")
        assertTrue(wall.depth.all { abs(it) < 0.02f })
    }

    @Test
    fun frozenItStaysAsItWasAndThawsFromTheSamePoint() {
        val wall = BeaconPegWall(40, 10)
        wall.push(5.5f, 5.5f, hard = true)
        wall.run(0.2f)
        wall.freeze(5.5f, 5.5f)
        assertEquals(BeaconPegWall.State.Frozen, wall.state)
        wall.advance(1f / 60)
        assertTrue(wall.ice[5 * 40 + 5] > 0f && wall.ice[5 * 40 + 39] == 0f, "it spreads")
        assertFalse(wall.run(1.2f), "and is then still")
        assertTrue(wall.ice.all { it == 1f })
        val dent = wall.depth[5 * 40 + 5]
        assertTrue(dent > 0.7f, "the dent froze too: $dent")
        wall.push(30f, 5f, hard = true)
        wall.stroke(38f)
        wall.run(0.5f)
        assertEquals(dent, wall.depth[5 * 40 + 5], "nothing moves in ice")
        wall.thaw()
        assertEquals(BeaconPegWall.State.Live, wall.state)
        assertFalse(wall.run(9f))
        assertTrue(wall.ice.all { it == 0f } && wall.depth.all { abs(it) < 0.02f })
    }

    @Test
    fun closedThePegsFallInAndTheWallStartsAnew() {
        val wall = BeaconPegWall(20, 20)
        wall.thaw(close = true)
        assertEquals(BeaconPegWall.State.Live, wall.state, "only a frozen one can be closed")
        wall.freeze(10f, 10f)
        wall.run(1.4f)
        wall.thaw(close = true)
        assertEquals(BeaconPegWall.State.Closed, wall.state)
        wall.run(1f)
        assertTrue(wall.depth.all { it > 0.9f }, "all are down")
        wall.freeze(3f, 3f)
        assertEquals(BeaconPegWall.State.Closed, wall.state)
        assertFalse(wall.run(12f))
        assertEquals(BeaconPegWall.State.Live, wall.state)
        assertTrue(wall.depth.all { abs(it) < 0.02f })
    }

    @Test
    fun withLessMotionItFreezesAndThawsAtOnce() {
        val wall = BeaconPegWall(25, 16)
        wall.freeze(3f, 3f, still = true)
        assertTrue(wall.ice.all { it == 1f })
        wall.thaw(close = true, still = true)
        assertEquals(BeaconPegWall.State.Live, wall.state)
        assertTrue(wall.ice.all { it == 0f } && wall.depth.all { it == 0f })
    }

    private fun BeaconWallState.run(seconds: Float) = repeat((seconds * 60).toInt()) { if (moving) advance(1f / 60) }

    @Test
    fun aFrozenWallAsksOnceAndCannotBePushed() {
        assertEquals(1_250L to 8_000L, BeaconPegWall.AsksAfterMillis to BeaconPegWall.ThawsAfterMillis)
        val wall = BeaconWallState(BeaconPegWall(40, 10), still = false)
        wall.push(20f, 5f, hard = false)
        wall.run(3f)
        assertFalse(wall.moving)
        wall.lift()
        assertTrue(wall.moving, "they have to come up again")
        wall.run(8f)
        wall.freeze()
        wall.run(2f)
        assertTrue(wall.frozen && !wall.moving)
        wall.push(20f, 5f, hard = true)
        assertFalse(wall.moving)
        wall.greet()
        assertFalse(wall.moving)
        wall.asks = true
        wall.thaw()
        assertFalse(wall.frozen || wall.asks)
        assertTrue(wall.moving)
    }

    @Test
    fun withLessMotionNoHandGoesAlongThePegs() {
        assertFalse(BeaconWallState(BeaconPegWall(40, 10), still = true).apply { greet() }.moving)
        assertTrue(BeaconWallState(BeaconPegWall(40, 10), still = false).apply { greet() }.moving)
    }

    /** A phone is turned, and the wall has other rows. */
    @Test
    fun aFrozenWallStaysFrozenWhenTheWindowChanges() {
        val before = BeaconWallState(BeaconPegWall(40, 10), still = false)
        assertFalse(BeaconWallState(BeaconPegWall(25, 16), still = false, before).frozen)
        before.freeze()
        before.asks = true
        val wall = BeaconWallState(BeaconPegWall(25, 16), still = false, before)
        assertTrue(wall.frozen && wall.asks && wall.pegs.ice.all { it == 1f })
        wall.thaw()
        wall.run(9f)
        assertTrue(wall.pegs.ice.all { it == 0f } && !wall.moving)
    }

    /** A page that was in the background comes back with one long frame. */
    @Test
    fun aLongFrameDoesNotThrowThePegsAbout() {
        val wall = BeaconPegWall(40, 10)
        wall.stroke(38f)
        repeat(200) { wall.advance(30f) }
        assertTrue(wall.depth.all { it in BeaconPegWall.Out..1f && !it.isNaN() })
    }

    @Test
    fun theGullLandsOnBothFeet() {
        assertEquals(0f, beaconGullFalls(0f).alpha)
        assertEquals(-260f, beaconGullFalls(0f).y)
        val landed = beaconGullFalls(1f)
        assertTrue(landed.y == 0f && landed.tilt == 0f && landed.alpha == 1f)
        assertEquals(1f, landed.wide, 0.001f)
        assertEquals(1f, landed.tall, 0.001f)
        assertEquals(0.8f, beaconGullFalls(0.64f).tall, 0.001f)
        for (end in listOf(0f, 1f)) assertEquals(1f, beaconGullTurns(end).tall, 0.001f)
    }

    private fun near(expected: Offset, actual: Offset) =
        assertTrue((expected - actual).getDistance() < 1.5f, "expected $expected, got $actual")
}
