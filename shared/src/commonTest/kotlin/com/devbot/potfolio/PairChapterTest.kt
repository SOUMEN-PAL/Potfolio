package com.devbot.potfolio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.PairCopy
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.toys.NotesSizes
import com.devbot.potfolio.toys.PairSizes
import com.devbot.potfolio.toys.PairState
import com.devbot.potfolio.toys.RoadsSizes
import com.devbot.potfolio.toys.ToyMetrics
import com.devbot.potfolio.toys.lineEnds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Bluetooth chapter: what it says, and where it puts things. The places are those of the design at 1440 by 900. */
class PairChapterTest {
    private val ble = Me.ble
    private val desk = ToyMetrics(1440f, 900f)
    private val phone = ToyMetrics(390f, 844f)

    @Test
    fun theCopyIsThePortfoliosWithPrintersMarks() {
        val said = listOf(PairCopy.lead(ble), PairCopy.once(ble)) + PairCopy.rules(ble).flatMap { listOf(it.title, it.body) } +
            PairCopy.notes(ble).flatMap { listOf(it.title, it.body) } + PairCopy.installer(ble) + PairCopy.customer(ble)
        assertTrue(said.drop(1).none { '\'' in it || '"' in it || '—' in it }, said.toString())
        assertTrue(PairCopy.lead(ble).endsWith("from a phone."))
        assertTrue(PairCopy.once(ble).startsWith("The logic is written once; the radios stay native: "))
        assertEquals(
            listOf(
                "Scan, nearby chargers", "Connect, 20 s limit", "Prepare, discover, notify",
                "Handshake, open the session", "Verify, charger password", "Ready, commands allowed",
            ),
            PairCopy.steps(ble).map { PairCopy.step(it, now = false, done = false) },
        )
        assertEquals(listOf(5, 5, 5), listOf(PairCopy.notes(ble).size, PairCopy.installer(ble).size, PairCopy.customer(ble).size))
    }

    @Test
    fun theLineCountsTheCommandsThatWait() {
        assertEquals("One command out. Listening for the reply, 10 s at most.", PairCopy.line("sent"))
        assertEquals("One command out. Listening for the reply, 10 s at most.", PairCopy.line("sent,0"))
        assertEquals("One command out, 3 waiting. Listening for the reply.", PairCopy.line("sent,3"))
        assertEquals("Reply back. 2 still waiting, so the next one goes now.", PairCopy.line("reply,2"))
        assertEquals(PairCopy.line("idle"), PairCopy.line("a word it doesn't know"))
    }

    /** All that scenes/pair.js speaks. One it has and PairCopy doesn't would say that nothing is connected. */
    @Test
    fun everyWordOfTheScenesHasItsOwnLine() {
        val words = listOf(
            "idle", "scan", "connect", "prepare", "handshake", "verify", "ready",
            "full", "waiting,2", "sent,1", "reply,1", "lost", "blame", "again",
        )
        assertEquals("Not connected. One of them is bored.", PairCopy.line("idle"))
        assertEquals(words.size, words.map(PairCopy::line).toSet().size)
    }

    @Test
    fun aStepSaysWhichOneIsLit() {
        val step = PairCopy.steps(ble)[1]
        assertEquals("Connect, 20 s limit, now", PairCopy.step(step, now = true, done = false))
        assertEquals("Connect, 20 s limit, done", PairCopy.step(step, now = false, done = true))
    }

    @Test
    fun aPressBeforeTheSceneIsThereCountsOnce() {
        val stage = ToldStage(SceneStatus.Loading)
        val pair = PairState(stage)
        repeat(2) { pair.press("main") }
        assertEquals(emptyList(), stage.texts)
        stage.status = SceneStatus.Ready
        repeat(2) { pair.sceneIsThere() }
        assertEquals(listOf("pair.press=main"), stage.texts)
        pair.press("cut")
        assertEquals("pair.press=cut", stage.texts.last())
        // The others have nothing to do yet, and cancel nothing that would.
        val idle = ToldStage(SceneStatus.Loading)
        with(PairState(idle)) {
            press("cut")
            sceneIsThere()
        }
        assertEquals(emptyList(), idle.texts)
    }

    @Test
    fun thePageSaysWhatTheSceneReports() {
        val stage = ToldStage()
        val pair = PairState(stage)
        assertEquals("Pair" to -1, pair.main to pair.step)
        val keys = listOf("pairing" to "Pairing", "ready" to "Send a command", "broken" to "Reconnecting", "idle" to "Pair")
        for ((state, key) in keys) {
            pair.report("state", state)
            assertEquals(key, pair.main)
        }
        pair.report("step", "3")
        pair.report("line", "waiting,2")
        assertEquals(3 to "2 waiting. Only one command may be in flight.", pair.step to pair.line)
        // The page takes it back when it goes, or the scene would still be paired when it is put up anew.
        pair.forget()
        assertEquals(listOf("pair.linked="), stage.texts)
    }

    @Test
    fun theSceneIsToldWhereEachLineEndsAndItsFoot() {
        assertEquals("610.0,150.5 420.5,241.0", lineEnds(Offset(10f, 60f), wide = listOf(600f, 410.5f), tall = 90.5f))
    }

    @Test
    fun onADeskTheFirstScreenIsAsTallAsTheWindowAndTheKeysStandOnItsFoot() {
        val at = PairSizes(desk, flat = false).first(headline = 169.3f, lead = 112.4f, steps = 205.2f, keys = 186.9f)
        near(Offset(77.6f, 108f), at.headline)
        near(Offset(77.6f, 296.2f), at.lead)
        near(Offset(77.6f, 470.1f), at.steps)
        near(Offset(77.6f, 687.9f), at.keys!!)
        assertEquals(900f, at.height)
        // The scene has all of it, and goes on a little under the notes.
        assertEquals(Rect(0f, 0f, 1440f, 964f), at.scene)
        // More words than there is room for push the keys down; they never run into each other.
        val full = PairSizes(ToyMetrics(1024f, 768f), flat = false).first(headline = 145f, lead = 300f, steps = 174f, keys = 172f)
        assertTrue(full.steps.y >= full.lead.y + 300f && full.keys!!.y >= full.steps.y + 174f, "$full")
    }

    @Test
    fun narrowerTheSceneIsUnderTheWordsAndThePartsUnderIt() {
        val hand = PairSizes(phone, flat = false).first(headline = 111.7f, lead = 127.7f, steps = 232f, keys = 195f)
        assertEquals(hand.lead.y + 127.7f, hand.scene.top, 0.01f)
        assertEquals(hand.scene.bottom - 8f, hand.keys!!.y, 0.01f)
        assertTrue(hand.steps.y > hand.keys.y + 195f, "$hand")
        val tablet = PairSizes(ToyMetrics(820f, 1180f), flat = false)
            .first(headline = 128.6f, lead = 76.6f, steps = 244f, keys = 195f)
        assertEquals(tablet.steps.y + 244f, tablet.keys!!.y + 195f, 0.01f)
        val still = PairSizes(phone, flat = true).first(headline = 111.7f, lead = 127.7f, steps = 232f, keys = 0f)
        assertNull(still.keys)
        assertEquals(Rect.Zero, still.scene)
    }

    @Test
    fun theFiveNotesShareTwoColumnsWithoutTouching() {
        val room = 1440f - desk.gutter.value * 2
        val at = NotesSizes(desk, flat = false, room)
            .place(once = 285.9f, rules = 110.7f, notes = listOf(453f, 243.3f, 293.4f, 334.1f, 206.6f))
        // Counted from the end of the first screen, which is 900 tall here.
        val tops = listOf(589.3f, 1084.5f, 1084.5f, 1716.7f, 1647.8f)
        val heights = listOf(475.2f, 543.3f, 612.3f, 467.6f, 536.6f)
        at.cards.forEachIndexed { i, card ->
            assertEquals(tops[i], card.top, 1.5f)
            assertEquals(heights[i], card.height, 1.5f)
        }
        for (size in listOf(desk, phone, ToyMetrics(950f, 1000f), ToyMetrics(820f, 1180f))) {
            for (flat in listOf(true, false)) {
                val tall = listOf(453f, 243f, 293f, 334f, 207f)
                val notes = NotesSizes(size, flat, size.width - size.gutter.value * 2).place(300f, 110f, tall)
                notes.cards.forEachIndexed { i, card ->
                    assertTrue(notes.cards.take(i).none { it.overlaps(card) }, "$size $flat $i")
                    // Its words are all on it.
                    val words = notes.words[i].y
                    assertTrue(words >= card.top - 0.01f && words + tall[i] <= card.bottom + 0.01f, "$size $flat $i")
                }
            }
        }
    }

    /** Its toy is on every note's card, give or take what sticks out on purpose, and clear of the words. */
    @Test
    fun everyToyIsOnItsCardBesideTheWords() {
        val tall = listOf(453f, 243f, 293f, 334f, 207f)
        for (size in listOf(desk, ToyMetrics(1000f, 900f), ToyMetrics(1920f, 1080f), phone, ToyMetrics(820f, 1180f))) {
            val sizes = NotesSizes(size, flat = false, minOf(size.width, 1400f) - size.gutter.value * 2)
            val at = sizes.place(once = 286f, rules = 111f, notes = tall)
            assertEquals(6, at.toys.size)
            at.cards.forEachIndexed { i, card ->
                val toy = at.toys[i + 1]
                assertTrue(toy.width > 100f && toy.height > 100f, "$size $i $toy")
                val around = card.inflate(27f)
                assertTrue(around.contains(toy.topLeft), "$size $i: $toy")
                assertTrue(toy.right <= around.right && toy.bottom <= around.bottom, "$size $i: $toy")
                // The words without their edges. As in the draft, a toy may reach a little into their box, where no letters are.
                val top = at.words[i].y + sizes.edgeTop
                val bottom = at.words[i].y + tall[i] - sizes.edge
                val end = at.words[i].x + sizes.words[i] - if (sizes.wide && i == 3) 0f else sizes.edge
                assertTrue(toy.left > end - 27f || toy.top > bottom - 13f || toy.bottom < top + 3f, "$size $i: $toy")
            }
        }
    }

    @Test
    fun withoutToysTheWordsStartAtTheTopOfTheirCards() {
        val at = NotesSizes(desk, flat = true, room = 1284.8f).place(286f, 111f, listOf(453f, 243f, 293f, 334f, 207f))
        for (i in listOf(1, 2, 4)) assertEquals(at.cards[i].top, at.words[i].y)
    }

    @Test
    fun theWindowDecidesHowTheRoadsRun() {
        fun roads(width: Float) = ToyMetrics(width, 900f).let { m -> RoadsSizes(m, flat = false, width - m.gutter.value * 2) }
        assertEquals(listOf(false, true, true, false), listOf(679f, 680f, 899f, 900f).map { roads(it).pair })
        assertEquals(listOf(false, false, false, true), listOf(679f, 680f, 899f, 900f).map { roads(it).wide })
        // Next to each other they share the room, and under each other they have all of it.
        with(roads(680f)) { assertEquals(room, roadWidth * 2 + gap, 0.01f) }
        with(roads(679f)) { assertEquals(room, roadWidth) }
    }

    @Test
    fun aRoadRunsAcrossThePageOrDownAList() {
        val across = RoadsSizes(desk, flat = false, room = 1284.8f)
            .road(0f, 100.8f, title = 56.2f, stops = listOf(70.9f, 70.9f, 70.9f, 49f, 70.9f))
        near(Offset(-14f, 400.7f), across.stops[0])
        near(Offset(246.9f, 400.7f), across.stops[1])
        val down = RoadsSizes(phone, flat = false, room = 358f)
            .road(0f, 64f, title = 28f, stops = listOf(66f, 150f, 66f, 66f, 66f))
        // A stop of three lines or more makes its place taller, and its prop stays in the middle.
        assertEquals(listOf(131f, 131f, 112f, 112f), down.props.zipWithNext { a, b -> b.center.y - a.center.y })
        assertTrue(down.stops.zip(down.props).all { (words, prop) -> words.x > prop.right })
    }

    private fun near(want: Offset, got: Offset) = assertTrue((want - got).getDistance() < 1.5f, "wanted $want, got $got")
}
