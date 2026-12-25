package com.devbot.potfolio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.ShelfCopy
import com.devbot.potfolio.content.ShelfItem
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.toys.Minis
import com.devbot.potfolio.toys.Printed
import com.devbot.potfolio.toys.ReceiptSizes
import com.devbot.potfolio.toys.ShelfSizes
import com.devbot.potfolio.toys.ShelfState
import com.devbot.potfolio.toys.TicketWords
import com.devbot.potfolio.toys.ToyMetrics
import com.devbot.potfolio.toys.code39
import com.devbot.potfolio.toys.largest
import com.devbot.potfolio.toys.printed
import com.devbot.potfolio.toys.teeth
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Shelf chapter: what it says, what it remembers, and where it puts things. The places are the design's. */
class ShelfChapterTest {
    private val items = ShelfCopy.items(Me)
    private val desk = ToyMetrics(1440f, 900f)
    private val phone = ToyMetrics(390f, 844f)

    private fun item(name: String) = items.first { it.name == name }

    @Test
    fun elevenProjectsStandOnTheBeltOldestFirst() {
        val names = listOf(
            "Calculator", "Country Quiz", "Unit Converter", "Tip Calculator", "QUOTIFY", "Veggito",
            "STOCK UP", "ApyLock", "Habito", "My website", "BookAMovie",
        )
        assertEquals(names, items.map { it.name })
        assertEquals("Veggito", items[ShelfState.Start].name)
        // The ones the scene has pictures for, and how many. BookAMovie is a backend, and has none.
        assertEquals(listOf(2, 3, 3, 2, 3, 3, 3, 3, 3, 3, 0), items.map { it.screens })
        assertEquals(11, items.map { it.again }.toSet().size)
        assertTrue(items.none { it.again == ShelfCopy.NextScreen })
        assertTrue(items.all { it.url.startsWith("https://") })
    }

    @Test
    fun theWordsAreThePortfoliosSetAsOnTheTicket() {
        assertTrue(items.none { '—' in it.words || '\'' in it.words }, items.map { it.words }.toString())
        val tip = "Compose, Material 3 and MVVM: the first README where I explained my architecture."
        assertEquals(tip, item("Tip Calculator").words)
        assertTrue(item("Veggito").words.endsWith("Google sign-in. Our Smart India Hackathon 2024 entry."))
        assertTrue(item("STOCK UP").words.endsWith("by symbol. Built to handle every screen size and every error state."))
        // No line ends after "most-" or "role-".
        assertTrue("most\u2011starred" in item("ApyLock").words && "role\u2011based" in item("BookAMovie").words)
        // Of this site's, only what is true of this page.
        assertEquals("Compose Multiplatform compiled to Kotlin/Wasm.", item("My website").words)
    }

    @Test
    fun aProjectHasTwoTagsAndALinkThatSaysWhereItGoes() {
        assertEquals("Kotlin, SIH 2024", ShelfCopy.rowTags(item("Veggito")))
        assertTrue(items.all { it.tags.size in 1..2 && "repo" !in it.tags }, items.map { it.tags }.toString())
        val site = item("My website")
        val quiz = item("Country Quiz")
        fun links(of: ShelfItem) = with(ShelfCopy) { listOf(link(of), link(of, short = true), rowLink(of), rowLinkLabel(of)) }
        assertEquals(listOf("Code on GitHub", "GitHub", "Repo", "Country Quiz: code on GitHub"), links(quiz))
        assertEquals(listOf("Open the site", "Open the site", "Open", "My website: open the site"), links(site))
        val (number, url) = ShelfCopy.repositories(Me)
        assertEquals("65" to "https://github.com/SOUMEN-PAL", number to url.substringBefore('?'))
    }

    @Test
    fun everythingTheSceneReportsIsReadOutOnce() {
        val lock = item("ApyLock")
        assertEquals("ApyLock. Screen 1 of 3", ShelfCopy.spoken("front", lock, 0))
        assertEquals("ApyLock", ShelfCopy.spoken("past", lock, 0))
        assertEquals("ApyLock, screen 2 of 3", ShelfCopy.spoken("screen", lock, 1))
        assertEquals("ApyLock: lock it again", ShelfCopy.spoken("again", lock, 0))
        assertEquals("BookAMovie", ShelfCopy.spoken("front", item("BookAMovie"), 0))
        assertEquals("BookAMovie: a new ticket", ShelfCopy.spoken("ticket", item("BookAMovie"), 0))
        // These two pop up instead, which is read out as it is.
        for (news in listOf("measured", "locked")) {
            assertNull(ShelfCopy.spoken(news, lock, 0))
            assertTrue(ShelfCopy.toast(news) != null)
        }
        assertNull(ShelfCopy.toast("front"))
        assertEquals(listOf("1 of 11", "10 of 11", "all eleven"), listOf(1, 10, 11).map { ShelfCopy.pickedUp(it, items) })
    }

    @Test
    fun thePageFollowsTheScene() {
        val stage = ToldStage()
        val shelf = ShelfState(stage, items)
        assertEquals("shelf.heading=Eleven side projects", stage.texts.first())
        assertEquals("shelf.projects=calculator,2,Calculator", stage.texts[1].substringBefore('\n'))
        assertEquals("shelf.start=5;0,0,0,0,0,0,0,0,0,0,0", stage.texts.last())
        shelf.report("chosen", "7")
        shelf.report("news", "front")
        shelf.report("shots", "0,0,0,0,0,0,0,2,0,0,0")
        assertEquals("ApyLock" to "ApyLock. Screen 1 of 3", shelf.item.name to shelf.line)
        // Built again, the scene starts where it was.
        assertEquals("shelf.start=7;0,0,0,0,0,0,0,2,0,0,0", stage.texts.last())
        shelf.report("chosen", "5")
        assertEquals(setOf(5, 7), shelf.seen)
        assertEquals("shelf.start=5;0,0,0,0,0,0,0,2,0,0,0", stage.texts.last())
        // The page writes on the ticket that lies still, and the scene leaves that one blank.
        shelf.report("flat", "5")
        assertEquals(5 to 5f, shelf.lying to stage.values["shelf.plain"])
        shelf.report("flat", "-1")
        assertEquals(-1 to -1f, shelf.lying to stage.values["shelf.plain"])
        // What makes no sense changes nothing.
        shelf.report("chosen", "11")
        shelf.report("shots", "1,2")
        assertEquals(5 to 2, shelf.front to shelf.shots[7])
    }

    @Test
    fun theSamePropAskedForTwiceIsReadOutTwice() {
        val shelf = ShelfState(ToldStage(), items)
        shelf.report("news", "again")
        assertEquals("Veggito: drop a carrot" to 1, shelf.line to shelf.said)
        shelf.report("news", "again")
        assertEquals("Veggito: drop a carrot" to 2, shelf.line to shelf.said)
        // What only pops up is read out as it does, and the line before it isn't read again.
        shelf.report("news", "locked")
        assertEquals("Veggito: drop a carrot" to 2, shelf.line to shelf.said)
    }

    @Test
    fun theSceneSaysWhereThePhonesAndTheArrowsAre() {
        val stage = ToldStage()
        val shelf = ShelfState(stage, items)
        shelf.report("phones", "1,2,3,4 0,0,0,0")
        shelf.report("pads", "5,6,7,8 9,10,11,12")
        assertEquals(listOf(Rect(1f, 2f, 4f, 6f), Rect.Zero), shelf.phones)
        assertEquals(listOf(Rect(5f, 6f, 12f, 14f), Rect(9f, 10f, 20f, 22f)), shelf.pads)
        // A page that is put up anew is a new visit.
        shelf.forget()
        assertEquals("shelf.kept=", stage.texts.last())
    }

    @Test
    fun theSceneIsToldWhatIsPrintedWhere() {
        assertEquals("T 22.00 38.50 28.25 500 most-starred", printed(Offset(22f, 38.5f), 28.25f, FontWeight.Medium, "most-starred"))
        val box = Printed.Box(Rect(1f, 2f, 4f, 6f), Color.Red, corner = 3f)
        assertEquals("5\nR 1.00 2.00 3.00 4.00 3.00 #ff0000", TicketWords(listOf(box), Rect.Zero).print(5))
        assertEquals("900.0,612.0,143.227,230.0", ShelfSizes(desk).stand)
        assertEquals("565.5,611.5,143.423,0.0", ShelfSizes(phone).stand)
        // Where the heading ends, in one line and in two.
        assertEquals(listOf(183.9f, 281.6f), listOf(1, 2).map { (ShelfSizes(desk).titleEnd(it) * 10).roundToInt() / 10f })
    }

    @Test
    fun theKeysWorkBeforeTheSceneIsThere() {
        val stage = ToldStage(SceneStatus.Loading)
        val shelf = ShelfState(stage, items)
        shelf.go(0)
        shelf.press("back")
        shelf.press("screen")
        assertEquals("BookAMovie", shelf.item.name)
        shelf.press("next")
        repeat(3) { shelf.press("screen") }
        assertEquals("Calculator" to 1, shelf.item.name to shelf.shots[0])
        assertEquals("shelf.start=0;1,0,0,0,0,0,0,0,0,0,0", stage.texts.last())
        assertTrue(stage.texts.none { ".press=" in it })
        // One that was being built meanwhile has the first one in front, and is told.
        shelf.report("chosen", "5")
        assertEquals("Calculator", shelf.item.name)
        stage.status = SceneStatus.Ready
        shelf.sceneIsThere()
        assertEquals("shelf.press=go,0", stage.texts.last())
        shelf.press("next")
        assertEquals("shelf.press=next", stage.texts.last())
    }

    @Test
    fun onADeskTheCounterFillsTheWindowAndItsFrontHoldsTheKeys() {
        val at = ShelfSizes(desk)
        assertTrue(at.signs)
        near(Rect(0f, 0f, 1440f, 900f), at.window)
        near(Rect(611f, 676f, 829f, 728f), at.keys[0])
        near(Rect(611f, 744f, 829f, 796f), at.keys[1])
        assertEquals(2, at.keys.size)
        assertEquals(104f, at.title, 0.1f)
        // The backs of the letters and the knobs of the ticket end where the words of the page do.
        assertTrue(at.name.left > at.left && at.name.right < at.keys[0].left)
        near(Rect(881f, 622f, 1329f, 782f), at.ticket)
        assertTrue(at.keys[0].right < at.ticket.left)
        // Low windows scroll rather than lose the foot of it, and high ones aren't filled.
        assertEquals(listOf(740f, 1120f), listOf(600f, 1400f).map { ShelfSizes(ToyMetrics(1440f, it)).window.bottom })
    }

    @Test
    fun belowThatTheWordsAndFourKeysStandUnderTheMachine() {
        val tablet = ShelfSizes(ToyMetrics(1024f, 768f))
        assertFalse(tablet.signs)
        near(Rect(41f, 676f, 105f, 728f), tablet.keys[0])
        near(Rect(591f, 676f, 983f, 728f), tablet.keys[3])
        assertEquals(1, tablet.keys.map { it.top }.toSet().size)
        near(Rect(16f, 697f, 72f, 749f), ShelfSizes(phone).keys[0])
        near(Rect(82f, 697f, 308f, 749f), ShelfSizes(phone).keys[1])
        near(Rect(16f, 765f, 374f, 817f), ShelfSizes(phone).keys[3])
        assertEquals(843f, ShelfSizes(phone).itemTop, 1.5f)
        // On both sides of each width where something changes.
        fun at(width: Float) = ShelfSizes(ToyMetrics(width, 900f))
        assertEquals(listOf(2, 1), listOf(619f, 620f).map { width -> at(width).keys.map { it.top }.toSet().size })
        assertEquals(listOf(4, 2), listOf(1099f, 1100f).map { at(it).keys.size })
        assertEquals(listOf(false, true, true, false), listOf(1099f, 1100f, 1259f, 1260f).map { at(it).shortLink })
    }

    @Test
    fun aPhoneHeldSidewaysShowsAllOfTheMachine() {
        val at = ShelfSizes(ToyMetrics(844f, 390f))
        assertTrue(at.window.height - at.titleTop <= 395f, "${at.window}")
        assertTrue(at.keys.all { it.right <= 844f - 16f })
    }

    @Test
    fun aNameIsAsLargeAsItsColumnTakes() {
        val at = ShelfSizes(phone)
        assertEquals(64f, at.nameSize(4.43f))
        assertEquals(at.nameWidth * 0.99f, at.nameSize(8.44f) * 8.44f, 0.01f)
    }

    @Test
    fun theReceiptStandsBesideItsWordsOrUnderThem() {
        fun at(width: Float, height: Float) = ToyMetrics(width, height).let { ReceiptSizes(it, ShelfSizes(it).gap) }
        val wide = at(1440f, 900f)
        assertEquals(listOf(507f, 645f, 242f), listOf(wide.till, wide.card, wide.number).map { (it + 0.5f).toInt().toFloat() })
        assertTrue(wide.beside && !wide.upright && !wide.stacked)
        val tablet = at(1024f, 768f)
        assertTrue(tablet.beside && tablet.upright)
        assertEquals(451f, tablet.till, 1f)
        val upright = at(820f, 1180f)
        assertTrue(!upright.beside && upright.till == upright.room)
        assertEquals(listOf(false, true), listOf(899f, 900f).map { at(it, 900f).beside })
        assertEquals(listOf(true, false), listOf(1359f, 1360f).map { at(it, 900f).upright })
        // The date goes under the name where "Unit Converter" leaves it no room.
        assertEquals(listOf(true, true, false, false), listOf(390f, 1024f, 820f, 1280f).map { at(it, 900f).stacked })
    }

    @Test
    fun theReceiptHasAPhoneForEveryProjectWithScreens() {
        assertEquals(items.filter { it.screens > 0 }.map { it.key }.toSet(), Minis.keys)
    }

    @Test
    fun theNarrowestPhonesHaveRoomForTheLinksAndTheCount() {
        // As wide as "Repo" and "Open" are, set bold and 16 high.
        val words = 38.6f
        for (width in listOf(320f, 340f, 360f, 375f, 379f, 380f, 390f, 620f)) {
            val at = ReceiptSizes(ToyMetrics(width, 740f), gap = 244f)
            assertTrue(at.rowLink - at.rowClear >= words, "$width: ${at.rowLink} - ${at.rowClear}")
        }
        // "Next screen" and "2 of 3" with what is between and beside them.
        for (width in listOf(320f, 339f, 340f, 360f, 390f)) {
            val at = ShelfSizes(ToyMetrics(width, 740f))
            assertTrue(at.keys[1].width >= 125.3f + at.keyGap + at.keySides * 2, "$width: ${at.keys[1].width}")
        }
    }

    @Test
    fun theWordsBesideTheReceiptStayInViewUntilItEnds() {
        val beside = ReceiptSizes(desk, gap = 270f)
        val held = listOf(-900f, 0f, 200f, 450f, 2000f).map { beside.held(it, own = 700f, height = 1150f) }
        assertEquals(listOf(0f, 0f, 200f, 450f, 450f), held)
        // Under them, or beside a shorter one, they stay where they are.
        assertEquals(0f, ReceiptSizes(phone, gap = 244f).held(200f, own = 700f, height = 1150f))
        assertEquals(0f, beside.held(200f, own = 700f, height = 600f))
    }

    @Test
    fun theBarcodeReadsTheHandle() {
        val bars = (
            "0+1 4+1 6+3 10+3 14+1 16+1 18+3 22+1 24+3 30+1 32+3 36+1 38+3 42+1 46+1 48+3 54+1 56+1 58+1 60+3 64+3 " +
            "68+3 72+1 74+1 78+1 80+3 84+1 86+3 92+1 94+1 96+1 98+1 100+3 104+1 108+3 112+1 116+1 118+1 120+3 124+3 " +
            "128+1 130+3 134+3 138+1 142+1 144+3 148+1 150+1 154+1 156+3 160+1 162+3 166+1 168+1 172+3 176+1 180+1 " +
            "182+3 186+3 190+1 "
            ).trim().split(' ')
        assertEquals(bars, code39(ShelfCopy.Barcode).map { "${it.first}+${it.count()}" })
    }

    @Test
    fun wordsAreAsLargeAsFits() {
        assertEquals(28f, largest(28f, least = 13f) { true })
        assertEquals(13f, largest(28f, least = 13f) { false })
        assertEquals(21.5f, largest(28f, least = 13f) { it <= 21.7f })
    }

    @Test
    fun theReceiptIsTornIntoEvenTeeth() {
        val foot = teeth(wide = 459f, deep = 14f)
        assertEquals(459f to 0f, foot.first().x to foot.last().x)
        assertTrue(foot.zipWithNext().all { (a, b) -> a.x > b.x && abs(abs(a.y - b.y) - (a.x - b.x)) < 0.01f }, foot.toString())
        // The same at both ends.
        foot.zip(foot.reversed()).forEach { (a, b) -> assertEquals(a.y, b.y, 0.01f) }
        assertEquals(14f, foot.maxOf { it.y }, 0.01f)
    }

    private fun near(want: Rect, got: Rect) {
        fun sides(of: Rect) = listOf(of.left, of.top, of.right, of.bottom)
        assertTrue(sides(want).zip(sides(got)).all { (a, b) -> abs(a - b) < 1.5f }, "wanted $want, got $got")
    }
}
