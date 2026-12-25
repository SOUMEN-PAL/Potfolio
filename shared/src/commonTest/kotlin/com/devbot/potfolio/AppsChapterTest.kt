package com.devbot.potfolio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import com.devbot.potfolio.content.AppsCopy
import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.toys.BadgeState
import com.devbot.potfolio.toys.LessonSizes
import com.devbot.potfolio.toys.ReaderState
import com.devbot.potfolio.toys.TableSizes
import com.devbot.potfolio.toys.TableState
import com.devbot.potfolio.toys.TaleSizes
import com.devbot.potfolio.toys.ToyMetrics
import com.devbot.potfolio.toys.cardAt
import com.devbot.potfolio.toys.neighbour
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The apps chapter: what it says, what it does with a press, and where it puts things. The places are those of the design. */
class AppsChapterTest {
    private val desk = ToyMetrics(1440f, 900f)
    private val phone = ToyMetrics(390f, 844f)
    private val sizes = listOf(
        1920f to 1080f, 1440f to 900f, 1280f to 720f, 1073f to 937f, 1024f to 768f, 1001f to 900f, 1000f to 900f, 999f to 900f,
        950f to 1000f, 820f to 1180f, 844f to 390f, 768f to 1024f, 744f to 1133f, 700f to 900f, 640f to 900f, 639f to 900f,
        390f to 844f, 360f to 740f, 320f to 640f,
    ).map { (width, height) -> ToyMetrics(width, height) }

    /** About as tall as the panels are at every size. */
    private val panels = listOf(345f, 300f, 285f)

    @Test
    fun theCopyIsThePortfoliosWithPrintersMarks() {
        val story = Me.chapter(PageSection.Zynetic)
        val halves = AppsCopy.halves(Me.zyneticPhases, story)
        val said = Me.apps.flatMap { listOf(AppsCopy.summary(it), AppsCopy.about(it)) } + AppsCopy.joined(story) +
            halves.flatMap { listOf(it.kind, it.role, it.dates, it.lead) + it.points } +
            listOf(AppsCopy.lesson(story), AppsCopy.callback(story))
        assertTrue(said.none { '\'' in it || '—' in it || '→' in it || "Fig." in it }, said.toString())
        assertEquals("Intern, then Software Engineer. 2025 to now. Android and iOS.", AppsCopy.about(Me.apps[0]))
        assertTrue(AppsCopy.BleStack in AppsCopy.summary(Me.apps[2]))
        assertEquals(listOf("Internship", "Full-time"), halves.map { it.kind })
        assertEquals(listOf("Jun 2025 to May 2026", "May 2026 to now"), halves.map { it.dates })
        assertEquals(listOf(1, 2), halves.map { it.points.size })
        assertTrue(AppsCopy.joined(story).endsWith("the whole mobile ecosystem."))
        assertTrue(halves[0].lead.startsWith("The EV-charging app on Android and iOS"), halves[0].lead)
        assertEquals("Shipping taught me what side projects couldn’t.", AppsCopy.lesson(story))
        assertTrue(AppsCopy.callback(story).let { it.startsWith("A payment gateway’s") && it.endsWith("confirmation screen.") })
    }

    @Test
    fun theBadgeSaysWhatTheCardsSay() {
        val halves = AppsCopy.halves(Me.zyneticPhases, Me.chapter(PageSection.Zynetic))
        val stage = ToldStage()
        BadgeState(stage) {}.print(halves)
        val sides = "Internship|Junior Application Developer|Jun 2025 to May 2026\nFull-time|Software Engineer|May 2026 to now"
        assertEquals("apps/badge.sides=$sides", stage.texts.single())
        val spoken = AppsCopy.badgeScene(halves)
        assertTrue("One side reads Junior Application Developer, internship, Jun 2025 to May 2026." in spoken, spoken)
        assertTrue("The other reads Software Engineer, full-time, May 2026 to now." in spoken, spoken)
    }

    @Test
    fun theKeysNameTheirAppsAndLeadToTheRightStores() {
        // In the order of the apps: each key turns to the one it names.
        val named = listOf("EV Charging", "Operations", "Z1")
        assertEquals(named, AppsCopy.Tabs)
        assertTrue(Me.apps.zip(named).all { (app, name) -> name in app.name }, Me.apps.map { it.name }.toString())
        val stores = Me.apps.map(AppsCopy::stores)
        val names = stores.map { all -> all.map { it.first } }
        assertEquals(listOf(listOf("Google Play", "App Store"), listOf("Google Play"), emptyList()), names)
        val sites = mapOf("Google Play" to "https://play.google.com/", "App Store" to "https://apps.apple.com/")
        for ((store, url) in stores.flatten()) assertTrue(url.startsWith(sites.getValue(store)), "$store $url")
        assertEquals(3, stores.flatten().map { it.second }.toSet().size)
    }

    @Test
    fun thePaymentsLinesGoWithItsStates() {
        val starts = listOf(
            "ready" to "Go on.", "arrived" to "Your money has arrived.", "still" to "Still confirming.",
            "late" to "There it is.", "done" to "There it is.",
        )
        for ((state, start) in starts) assertTrue(AppsCopy.line(state).startsWith(start), state)
    }

    @Test
    fun everyScreenHasAName() = assertEquals(Me.apps.map { it.screens.size }, AppsCopy.Screens.map { it.size })

    @Test
    fun aKeyMayTurnTheTableOnlyLater() {
        val stage = ToldStage()
        val table = TableState(stage)
        table.show()
        assertEquals("apps.names=EV Charging|Operations|Z1", stage.texts.single())
        assertEquals(listOf(0f, 2f, 2f), listOf("station", "phone0", "phone1").map { stage.values["apps.$it"] })
        table.turn(2)
        table.bring(0, 1)
        // The words are there already. The table waits until it is in view.
        assertEquals(2 to 0f, table.station to stage.values["apps.station"])
        table.show()
        assertEquals(2f to 1f, stage.values["apps.station"] to stage.values["apps.phone0"])
    }

    @Test
    fun whatIsDoneOnTheTableShowsBesideIt() {
        val table = TableState(ToldStage())
        table.report("station", "1")
        table.report("phone", "1,0")
        assertEquals(1 to 0, table.station to table.phone(1))
        table.report("phone", "")
        table.report("cursor", "2")
        assertEquals(1 to 0, table.station to table.phone(1))
    }

    @Test
    fun aPressBeforeTheSceneIsThereCountsOnce() {
        val stage = ToldStage(SceneStatus.Loading)
        val table = TableState(stage)
        repeat(2) { table.play("honk") }
        assertNull(stage.values["apps.honk"])
        table.sceneIs(SceneStatus.Loading)
        assertNull(stage.values["apps.honk"])
        stage.status = SceneStatus.Ready
        table.sceneIs(SceneStatus.Ready)
        assertEquals(1f, stage.values.remove("apps.honk"))
        table.sceneIs(SceneStatus.Ready)
        assertNull(stage.values["apps.honk"])
        table.play("nudge")
        assertEquals(1f, stage.values["apps.nudge"])
    }

    @Test
    fun aPaymentCanBeAskedForBeforeTheReaderIsThere() {
        val stage = ToldStage(SceneStatus.Loading)
        val reader = ReaderState(stage)
        reader.pay()
        reader.sceneIs(SceneStatus.Ready)
        assertEquals(1f, stage.values.remove("apps/reader.pay"))
        // But not after the page has gone on without it: nobody would expect it any more.
        reader.pay()
        reader.sceneIs(SceneStatus.Off)
        reader.sceneIs(SceneStatus.Ready)
        assertNull(stage.values["apps/reader.pay"])
    }

    @Test
    fun theNextVisitStartsAfresh() {
        val stage = ToldStage()
        TableState(stage).forget()
        BadgeState(stage) {}.forget()
        ReaderState(stage).forget()
        assertEquals(listOf("apps.spun=", "apps/badge.turn=0,scroll", "apps/badge.swung=", "apps/reader.paid="), stage.texts)
    }

    @Test
    fun theArrowsGoRoundAndRound() {
        val keys = listOf(Key.DirectionRight, Key.DirectionLeft, Key.DirectionDown, Key.DirectionUp, Key.MoveHome, Key.MoveEnd)
        assertEquals(listOf<Int?>(1, 2, 1, 2, 0, 2), keys.map { neighbour(it, 0, 3) })
        assertEquals(listOf<Int?>(0, 1, 0, 1, 0, 2), keys.map { neighbour(it, 2, 3) })
        assertNull(neighbour(Key.Tab, 0, 3))
    }

    @Test
    fun onlyTheVisitorsTurnsOfTheBadgeCount() {
        val stage = ToldStage()
        var jokes = 0
        val badge = BadgeState(stage) { jokes++ }
        badge.press(0)
        assertEquals("apps/badge.turn=0,key", stage.texts.last())
        repeat(3) {
            badge.read(1)
            badge.read(0)
        }
        assertEquals("apps/badge.turn=0,scroll", stage.texts.last())
        val told = stage.texts.size
        badge.read(0)
        assertEquals(told, stage.texts.size)
        badge.press(1)
        badge.report("side", "0")
        badge.press(1)
        badge.press(1)
        badge.report("side", "0")
        assertEquals(0, jokes)
        badge.press(1)
        assertEquals(1, jokes)
        repeat(6) { badge.press(it % 2) }
        assertEquals(1, jokes)
    }

    @Test
    fun theKeyStaysDownWhileThePaymentIsOnItsWay() {
        val stage = ToldStage()
        val reader = ReaderState(stage)
        val first = reader.line
        reader.report("state", "ready")
        assertEquals(Triple(false, false, first), Triple(reader.busy, reader.paid, reader.line))
        reader.report("state", "tapped")
        assertEquals(true to first, reader.busy to reader.line)
        val lines = listOf("arrived", "still", "late").map {
            reader.report("state", it)
            assertTrue(reader.busy && !reader.paid, it)
            reader.line
        }
        assertEquals(3, (lines - first).toSet().size)
        reader.report("state", "done")
        assertEquals(Triple(false, true, lines.last()), Triple(reader.busy, reader.paid, reader.line))
        // It stays "Pay again" all through the next one, and then nobody has paid in the next visit.
        reader.report("state", "arrived")
        assertTrue(reader.busy && reader.paid)
        reader.forget()
        assertEquals("apps/reader.paid=", stage.texts.last())
    }

    @Test
    fun onADeskTheTableStandsBesideTheWords() {
        val table = TableSizes(desk, flat = false)
        val at = table.place(headline = 235.5f, panels)
        near(Offset(77.6f, 104f), at.headline)
        near(Offset(77.6f, 369.5f), at.tabs)
        near(Offset(77.6f, 460.5f), at.panels[0])
        assertEquals(900f, at.height)
        assertEquals(Rect(0f, 0f, 1440f, 1050f), at.scene)
        val frame = table.frame(at.scene)
        assertEquals("103.45,1010.69,443.86", frame.told)
    }

    @Test
    fun theTableNeverReachesTheWordsAndItsFrontIsAlwaysInTheWindow() {
        for (m in sizes) {
            val table = TableSizes(m, flat = false)
            val at = table.place(headline = 150f, panels)
            val frame = table.frame(at.scene)
            // The rim is 4.5 units from the middle, and the front station's phones and charger within 2.9.
            if (table.wide) assertTrue(frame.x - 4.5f * frame.unit >= m.inset.value + table.side, "$m $frame")
            assertTrue(frame.x - 2.8f * frame.unit >= 0f && frame.x + 2.8f * frame.unit <= m.width, "$m $frame")
            assertTrue(at.tabs.y + 69f < at.panels[0].y && at.panels[0].y + panels.max() <= at.height + 0.01f, "$m $at")
        }
    }

    @Test
    fun onItsOwnTheTableIsWholeAndRightAboveItsKeys() {
        for (m in sizes.filter { it.width < 1000f }) {
            val table = TableSizes(m, flat = false)
            val at = table.place(headline = 150f, panels)
            val (unit, _, y) = table.frame(at.scene)
            // The sign ends 3.44 units over the middle, and the foot is 4.3 under it. The window's last 70 are for the shadow.
            assertTrue(y - 3.44f * unit >= 0f && y + 4.3f * unit <= at.scene.height - 56f, "$m $unit $y $at")
            val foot = at.scene.top + y + 4.3f * unit
            assertTrue(at.tabs.y >= at.scene.bottom - 70f && at.tabs.y - foot in 0f..20f, "$m $foot $at")
        }
        assertEquals("61.90,176.43,226.95", TableSizes(phone, flat = false).let { it.frame(it.place(95f, panels).scene).told })
    }

    @Test
    fun withoutTheTableTheAppsStandSideBySide() {
        val places = TableSizes(desk, flat = true).place(headline = 235.5f, panels)
        assertEquals(1, places.panels.map { it.y }.toSet().size)
        assertEquals(Rect.Zero, places.scene)
        assertEquals(places.panels[0].y + 345f, places.height, 0.01f)
        assertEquals(listOf(3, 2, 1), listOf(desk, ToyMetrics(820f, 1180f), phone).map { TableSizes(it, flat = true).columns })
        val list = TableSizes(phone, flat = true).place(headline = 95f, panels).panels
        assertTrue(list[1].y >= list[0].y + 345f && list[2].y >= list[1].y + 300f, "$list")
    }

    @Test
    fun thePageOnlyMovesWhenTheTableIsOutOfSight() {
        val hand = TableSizes(phone, flat = false)
        assertNull(hand.toSee(top = 180f, height = 550f))
        // Two thirds of it are enough.
        assertNull(hand.toSee(top = -60f, height = 550f))
        // Its keys are in view, but it has left at the top: it comes back to just under the nav.
        assertEquals(-374f, hand.toSee(top = -300f, height = 550f))
        assertEquals(526f, hand.toSee(top = 600f, height = 550f))
        assertNull(TableSizes(desk, flat = false).toSee(top = 0f, height = 1050f))
        assertEquals(-600f, TableSizes(desk, flat = false).toSee(top = -600f, height = 1050f))
        // A window lower than the table still counts it as seen when it is full of it.
        assertNull(TableSizes(ToyMetrics(844f, 390f), flat = false).toSee(top = -100f, height = 730f))
    }

    @Test
    fun theBadgeHangsBetweenTheNavAndItsKeys() {
        for (m in sizes) {
            val tale = TaleSizes(m, flat = false)
            val frame = tale.frame()
            val foot = frame.y + (tale.strap + 0.1f + 3.06f) * frame.unit
            // Up to 1000 the nav is a bar 70 high.
            val nav = if (m.width == 1000f) 74f else if (tale.wide && m.width < 1300f) 66f else 10f
            assertTrue(frame.y - 0.42f * frame.unit >= nav, "$m $frame")
            assertTrue(foot < tale.keysTop, "$m $frame")
            // It is 2.62 wide.
            assertTrue(frame.x - 1.31f * frame.unit > 0f, "$m $frame")
            if (tale.wide) assertTrue(frame.x + 1.31f * frame.unit < tale.place(200f, listOf(400f, 400f)).first.x, "$m $frame")
        }
    }

    @Test
    fun theSceneHearsHowLongTheLanyardIsAndWhereTheMiddleHangs() {
        assertEquals(TaleSizes(desk, flat = false).run { frame().told + ",1.80,2.33" }, TaleSizes(desk, flat = false).told)
        assertEquals(TaleSizes(phone, flat = false).run { frame().told + ",1.40,2.13" }, TaleSizes(phone, flat = false).told)
    }

    @Test
    fun theCardsAreBesideTheBadgeOrUnderIt() {
        val at = TaleSizes(desk, flat = false).place(first = 208f, cards = listOf(416f, 470f))
        near(Offset(687.6f, 104f), at.first)
        near(Offset(687.6f, 389.4f), at.cards[0].topLeft)
        assertEquals(at.cards[0].bottom + 28f, at.cards[1].top, 1f)
        val hand = TaleSizes(phone, flat = false)
        val under = hand.place(first = 146f, cards = listOf(380f, 420f))
        assertEquals(under.badge + hand.badge, under.cards[0].top, 0.01f)
        // Without the badge there is still room between the words and the first card.
        val flat = TaleSizes(phone, flat = true).place(first = 146f, cards = listOf(380f, 420f))
        assertTrue(flat.cards[0].top >= 146f + 40f, "$flat")
    }

    @Test
    fun theBadgeTurnsToTheCardThatIsBeingRead() {
        val cards = listOf(Rect(0f, 100f, 9f, 500f), Rect(0f, 530f, 9f, 900f))
        assertEquals(listOf(null, 0, null, 1, null), listOf(99f, 100f, 515f, 899f, 900f).map { cardAt(it, cards) })
    }

    @Test
    fun theLessonsWordsStandOnTheReadersFloor() {
        val lesson = LessonSizes(desk, flat = false)
        val at = lesson.place(headline = 199f, words = 260f)
        assertEquals(at.height, at.words.y + 260f, 0.01f)
        assertEquals(1440f, at.reader.right, 0.01f)
        assertTrue(at.reader.left > at.words.x + lesson.words - 100f, "$at")
        val tall = lesson.place(headline = 199f, words = 700f)
        assertEquals(239f, tall.words.y, 0.01f)
        assertEquals(LessonSizes(desk, flat = true).place(199f, 260f).height, 499f, 0.01f)
    }

    @Test
    fun onAPhoneAllOfTheCardAndTheReceiverShow() {
        for (m in sizes) {
            val lesson = LessonSizes(m, flat = false)
            val reader = lesson.place(headline = 100f, words = 260f).reader
            val frame = lesson.frame(reader)
            // Seen from the front, the card starts 2.88 units left of the middle, close to it 2.36 right the receiver ends.
            val (left, right) = if (lesson.close) 2.88f to 2.45f else 3.35f to 2.68f
            assertTrue(frame.x - left * frame.unit >= 0f, "$m $frame")
            assertTrue(frame.x + right * frame.unit <= reader.width, "$m $frame")
            assertTrue(frame.y - 2.5f * frame.unit >= 0f && frame.y + 2.5f * frame.unit <= reader.height, "$m $frame")
        }
    }

    @Test
    fun theLineStandsBesideTheKeyWhereItFits() {
        val beside = listOf(1920f, 1440f, 1101f, 1073f, 820f, 639f, 390f, 360f)
            .associateWith { LessonSizes(ToyMetrics(it, 900f), flat = false).beside }
        assertEquals(listOf(1073f, 390f, 360f), beside.filterValues { !it }.keys.toList())
    }

    private fun near(want: Offset, got: Offset) = assertTrue((want - got).getDistance() < 1.5f, "wanted $want, got $got")
}
