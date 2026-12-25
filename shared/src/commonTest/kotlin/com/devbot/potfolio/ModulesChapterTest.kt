package com.devbot.potfolio

import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.ModulesCopy
import com.devbot.potfolio.content.ModulesVerdict.Kind
import com.devbot.potfolio.toys.ModulesAct
import com.devbot.potfolio.toys.ModulesListRoom
import com.devbot.potfolio.toys.ModulesPink
import com.devbot.potfolio.toys.ModulesRuleSizes
import com.devbot.potfolio.toys.ModulesSizes
import com.devbot.potfolio.toys.ModulesState
import com.devbot.potfolio.toys.ModulesState.End
import com.devbot.potfolio.toys.ModulesTyped
import com.devbot.potfolio.toys.ToyMetrics
import com.devbot.potfolio.toys.chipLines
import com.devbot.potfolio.toys.modulesPaint
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Modules chapter: what it says, how its game goes, and where it puts things. The places are the design's. */
class ModulesChapterTest {
    private val structure = Me.structure
    private val stage = ToldStage()
    private val state = game()

    private fun game(reduced: Boolean = false) = ModulesState(stage, structure, reduced)

    private fun told(name: String, scene: String = "modules") =
        stage.texts.last { it.startsWith("$scene.$name=") }.substringAfter('=')

    private fun ModulesState.number(): Int = when (val act = act) {
        is ModulesAct.Rest -> error("nothing goes on")
        is ModulesAct.Running -> act.n
        is ModulesAct.Judged -> act.n
        is ModulesAct.Leaning -> act.n
        is ModulesAct.Standing -> act.n
    }

    private fun ModulesState.hear(name: String) = report(name, number().toString())

    // What it says

    @Test
    fun theAppHasEightLayersAndTheServerIsSortedSoThatEveryImportPointsDown() {
        val layers = ModulesCopy.layers(structure)
        assertEquals((7 downTo 0).toList(), layers.map { it.n })
        assertEquals("L5 Features", layers.first { it.n == ModulesCopy.FeatureLayer }.title)
        val six = listOf("home", "scan to charge", "wallet", "bookings", "rfid", "profile")
        assertEquals(six, layers.first { it.n == 5 }.modules)
        assertEquals("+ 8 more", layers.first { it.n == 5 }.more)
        assertEquals(1, layers.count { it.more != null })
        val features = ModulesCopy.features(structure)
        assertEquals(structure.serverFeatures.size, features.size)
        features.forEachIndexed { i, feature ->
            val below = features.drop(i + 1).map { it.name }
            assertTrue(feature.needs.all { it in below }, "${feature.name} needs ${feature.needs}, and below it are $below")
        }
        assertEquals(listOf("identity"), features.filter { it.built }.map { it.name })
        assertEquals("Imports identity, show, theatre", features.first { it.name == "booking" }.imports)
        assertEquals("Imports no other feature", features.first { it.name == "movie" }.imports)
    }

    @Test
    fun theWordsAreThePortfoliosWithoutItsMarks() {
        assertEquals("Our EV app: eight enforced layers", ModulesCopy.appTitle(structure))
        assertEquals("The server: BookAMovie, a modular monolith", ModulesCopy.serverTitle(structure))
        assertEquals("The one Spring Boot process: Flyway, Postgres, Actuator.", ModulesCopy.shell(structure))
        val app = ModulesCopy.appRules(structure)
        assertEquals("No feature depends on another feature.", app.big)
        assertEquals("When one needs another, the shell passes a composable slot in.", app.under)
        assertEquals("A module depends only on its own layer or a lower one.", app.small.first())
        val server = ModulesCopy.serverRules(structure)
        assertEquals("Imports only point down the list, so there are no cycles.", server.big)
        val all = listOf(ModulesCopy.lead(structure)) + app.small + server.small
        assertTrue(all.none { '—' in it || '·' in it || '\'' in it }, all.toString())
    }

    @Test
    fun theBuildGoesByTheRules() {
        fun says(from: String, to: String) = ModulesCopy.verdict(from, to, structure).let { it.kind to it.text }
        val own = "A module depends only on its own layer or a lower one."
        assertEquals(Kind.Same to "auth is on both ends of that cable.", says("auth", "auth"))
        assertEquals(
            Kind.Fail to "wallet and bookings are both features. No feature depends on another feature. " +
                "When one needs another, the shell passes a composable slot in.",
            says("wallet", "bookings"),
        )
        assertEquals(Kind.Fail to "home is in L5, above shared:ui in L4. $own", says("shared:ui", "home"))
        assertEquals(Kind.Pass to "shared:ui is in L4, below home in L5. $own", says("home", "shared:ui"))
        assertEquals(Kind.Pass to "auth and database are both in L1. $own", says("auth", "database"))
        // Of all the pairs there are, only those that point up or go from feature to feature fail.
        val at = ModulesCopy.layers(structure).flatMap { layer -> layer.modules.map { it to layer.n } }
        for ((from, a) in at) for ((to, b) in at) if (from != to) {
            assertEquals(if (b > a || (a == 5 && b == 5)) Kind.Fail else Kind.Pass, says(from, to).first, "$from to $to")
        }
    }

    // How the game goes

    @Test
    fun aRunEndsWithTheVerdictAndThenTheTowerComesToRest() {
        assertEquals("rest", told("act"))
        state.run()
        assertTrue(state.running)
        assertNull(state.verdict)
        assertNull(state.layer, "the open drawer closes")
        assertEquals("Try a dependency" to "wallet to bookings", state.dock)
        assertEquals("run,${state.number()},fail", told("act"))
        state.hear("verdict")
        assertEquals("The build fails", state.verdict?.title)
        assertEquals("The build fails" to "wallet to bookings", state.dock)
        assertTrue(state.running, "its cable is still flying")
        state.hear("ran")
        assertFalse(state.running)
        assertEquals("done,${state.number()},fail", told("act"))
        state.run()
        assertNull(state.verdict, "a second run starts with a clean screen")
        assertEquals("run,${state.number()},fail", told("act"))
    }

    @Test
    fun pressedAgainARunGoesOnAndIsNotStartedAnew() {
        state.run()
        val first = state.number()
        state.run()
        assertEquals(first, state.number())
        state.goOn()
        state.run()
        assertIs<ModulesAct.Judged>(state.act, "the tower is still shaking")
        state.pick(3)
        assertEquals(first, state.number(), "a row opened meanwhile changes nothing about the run")
        assertEquals(3, state.layer)
    }

    @Test
    fun whatComesLateFromAnEarlierRunChangesNothing() {
        state.run()
        val old = state.number().toString()
        state.swap()
        assertIs<ModulesAct.Rest>(state.act)
        state.report("verdict", old)
        state.report("ran", old)
        assertNull(state.verdict)
        state.choose(End.To, "core:common")
        state.run()
        state.report("verdict", old)
        assertNull(state.verdict, "the first run's verdict is not the second one's")
        state.hear("verdict")
        assertEquals(Kind.Pass, state.verdict?.kind)
        state.report("back", state.number().toString())
        state.report("stands", state.number().toString())
        assertEquals(Kind.Pass, state.verdict?.kind)
        // Nor does what comes late from an earlier pull.
        state.pull()
        state.report("back", "${state.number() - 1}")
        assertTrue(state.out)
        state.hear("back")
        state.report("stands", "${state.number() - 1}")
        assertTrue(state.returning)
    }

    @Test
    fun anotherPairLeavesNoOldVerdict() {
        val changes: List<Pair<String, (ModulesState) -> Unit>> = listOf(
            "from" to { it.choose(End.From, "home") },
            "to" to { it.choose(End.To, "auth") },
            "swap" to { it.swap() },
            "a block" to { it.report("tap", "block,rfid") },
        )
        for (judged in listOf(false, true)) for ((what, change) in changes) {
            val state = game()
            state.run()
            if (judged) state.hear("verdict")
            change(state)
            assertIs<ModulesAct.Rest>(state.act, what)
            assertNull(state.verdict, what)
            assertFalse(state.running, what)
            assertEquals("rest", told("act"), what)
        }
    }

    @Test
    fun swappingTurnsTheAnswerRound() {
        state.choose(End.From, "home")
        state.choose(End.To, "shared:ui")
        state.run()
        state.goOn()
        assertEquals(Kind.Pass, state.verdict?.kind)
        state.swap()
        assertEquals("shared:ui" to "home", state.from to state.to)
        assertEquals("shared:ui,home", told("pair"))
        state.run()
        state.goOn()
        assertEquals(Kind.Fail, state.verdict?.kind)
    }

    @Test
    fun oneModuleOnBothEndsIsToldAtOnceAndNotTried() {
        state.choose(End.To, "wallet")
        state.run()
        assertEquals("Pick two different modules", state.verdict?.title)
        assertFalse(state.running)
        assertEquals("rest", told("act"))
        state.choose(End.To, "auth")
        assertNull(state.verdict)
    }

    @Test
    fun theOtherHalfTakesABrokenOffRunWithItAndKeepsAFinishedOne() {
        state.run()
        state.show(server = true)
        assertIs<ModulesAct.Rest>(state.act)
        state.run()
        assertIs<ModulesAct.Rest>(state.act, "there is no game on the server")
        state.show(server = false)
        assertEquals("rest", told("act"))
        // The verdict is there, but the tower is still at it.
        state.run()
        state.goOn()
        state.show(server = true)
        assertNull(state.verdict)
        state.show(server = false)
        state.run()
        state.goOn()
        state.goOn()
        state.show(server = true)
        assertEquals("booking" to "Imports identity, show, theatre", state.dock)
        state.show(server = false)
        assertEquals("The build fails", state.verdict?.title)
    }

    @Test
    fun theBottomDrawerGoesOutAndComesBackWithItsLesson() {
        state.pull()
        assertTrue(state.out)
        assertEquals(0, state.layer)
        assertEquals("L0 Common" to "Config, logging, validation", state.dock)
        state.hear("back")
        assertTrue(state.returning)
        state.hear("stands")
        assertTrue(state.standing)
        assertEquals("L0 Common" to ModulesCopy.Standing, state.dock)
        assertEquals("stand,${state.number()}", told("act"))
        state.goOn()
        assertIs<ModulesAct.Rest>(state.act)
        assertEquals("L0 Common" to "Config, logging, validation", state.dock)
        // Who has opened another drawer is done with the lesson.
        state.pull()
        state.hear("back")
        state.hear("stands")
        state.pick(3)
        assertEquals("rest", told("act"))
        assertEquals(3, state.layer)
    }

    @Test
    fun aRunWaitsUntilTheTowerStandsAgain() {
        state.pull()
        state.run()
        assertTrue(state.running && state.returning)
        state.choose(End.From, "home")
        state.choose(End.To, "auth")
        state.run()
        val pull = state.number().toString()
        state.report("stands", pull)
        assertEquals("run,${state.number()},pass", told("act"), "it is the pair there is now that is tried")
        state.report("stands", pull)
        assertIs<ModulesAct.Running>(state.act)
        assertNull(state.layer)
    }

    @Test
    fun aDrawerOpenedWhileARunWaitsStaysOpen() {
        state.pull()
        state.run()
        state.pick(4)
        assertTrue(state.running, "the run still comes")
        state.hear("stands")
        assertIs<ModulesAct.Running>(state.act)
        assertEquals(4, state.layer)
        // Opened before the run was asked for, it closes as any other.
        val other = game()
        other.pull()
        other.pick(4)
        other.run()
        other.hear("stands")
        assertIs<ModulesAct.Running>(other.act)
        assertNull(other.layer)
    }

    @Test
    fun anythingElseWhileItLeansPutsItBackQuietly() {
        val others: List<(ModulesState) -> Unit> = listOf({ it.pick(4) }, { it.show(server = true) })
        for (other in others) {
            val state = game()
            state.pull()
            other(state)
            assertTrue(state.returning)
            state.hear("stands")
            assertIs<ModulesAct.Rest>(state.act, "nobody waits for the lesson any more")
        }
        // A tap anywhere on the leaning tower is for what leans.
        val state = game()
        state.pull()
        state.report("tap", "block,wallet")
        assertTrue(state.returning)
        assertEquals("wallet" to "bookings", state.from to state.to)
        // But the server's blocks are free at once, though the tower isn't back yet.
        state.show(server = true)
        assertTrue(state.returning)
        state.report("tap", "feature,show")
        assertEquals("show", state.feature)
    }

    @Test
    fun pullingInARunGivesUpTheRun() {
        state.run()
        val run = state.number().toString()
        state.pull()
        assertTrue(state.out)
        state.report("verdict", run)
        assertNull(state.verdict)
        assertTrue(state.out)
    }

    @Test
    fun everythingEndsByItselfWithoutTheScene() {
        for (there in listOf(true, false)) for (reduced in listOf(true, false)) {
            val state = game(reduced)
            fun wait() {
                assertNotNull(state.patience(there))
                state.goOn()
            }
            state.run()
            wait()
            assertNotNull(state.verdict)
            wait()
            assertNull(state.patience(there), "a verdict stays")
            state.pull()
            while (state.patience(there) != null) state.goOn()
            assertIs<ModulesAct.Rest>(state.act)
        }
    }

    /** The times are those of the scene: play(), HANG and joke() in stage/scenes/modules.js. Whoever changes one changes both. */
    @Test
    fun theClockGoesAsTheSceneDoes() {
        // With a scene there it is only for when that is late.
        fun goesOnAfter(millis: Int, what: String) {
            assertEquals(millis, state.patience(there = false), what)
            assertEquals(millis + 700, state.patience(there = true), what)
            state.goOn()
        }
        state.run()
        goesOnAfter(1340, "a block spits the plug out")
        goesOnAfter(460, "the tower comes to rest")
        state.choose(End.To, "shared:ui")
        state.run()
        goesOnAfter(840, "a block gulps")
        goesOnAfter(960, "the tower comes to rest")
        state.pull()
        goesOnAfter(3550, "L0 stays out")
        goesOnAfter(2100, "L0 goes back")
        assertEquals(4600, state.patience(there = true), "the lesson, which no scene ends")
    }

    @Test
    fun withLessMotionTheLessonComesWithoutTheJoke() {
        val calm = game(reduced = true)
        calm.pull()
        assertTrue(calm.standing)
        assertEquals("L0 Common" to ModulesCopy.Standing, calm.dock)
        calm.run()
        assertEquals(0, calm.patience(false))
    }

    @Test
    fun blocksTappedInTurnAreTheTwoEnds() {
        state.report("tap", "block,home")
        assertEquals("home" to "bookings", state.from to state.to)
        state.report("tap", "block,auth")
        assertEquals("home" to "auth", state.from to state.to)
        assertEquals(1, state.layer, "the drawer it came from is the open one")
        state.report("tap", "block,widget")
        assertEquals("widget" to "auth", state.from to state.to)
        // A choice in a field counts too.
        state.choose(End.From, "rfid")
        state.report("tap", "block,shared:ui")
        assertEquals("rfid" to "shared:ui", state.from to state.to)
    }

    @Test
    fun aRowAndItsDrawerAreOne() {
        state.pick(4)
        assertEquals(4, state.layer)
        assertEquals(4f, stage.values["modules.layer"])
        state.report("tap", "layer,4")
        assertNull(state.layer)
        assertNull(state.dock)
        state.report("tap", "layer,2")
        assertEquals("L2 Logic", state.dock?.first)
        // The pointer on a block is on its layer's row, and the other way round.
        state.report("over", "block,shared:maps")
        assertEquals(4, state.overLayer)
        state.report("over", "layer,7")
        assertEquals(7, state.overLayer)
        state.report("over", "")
        assertNull(state.overLayer)

        state.show(server = true)
        state.report("over", "feature,show")
        assertEquals("show", state.overFeature)
        state.report("tap", "feature,show")
        assertEquals("show" to "Imports movie, theatre", state.dock)
        state.report("tap", "feature,show")
        assertNull(state.dock)
        state.show(server = false)
        assertNull(state.overFeature, "the pointer is no longer on it")
    }

    @Test
    fun theDrawerOfTheRowUnderThePointerComesOutWhicheverWayThePointerGoes() {
        fun row() = stage.values["modules.row"]
        assertEquals(-1f, row())
        state.hover(true, 3)
        assertEquals(3f, row())
        state.hover(false, 3)
        assertEquals(-1f, row())
        // Down the list a row hears that it is left before the next one is reached, up the list after that.
        state.hover(true, 0)
        state.hover(true, 3)
        state.hover(false, 0)
        assertEquals(3f, row())
        state.hover(false, 3)
        assertEquals(-1f, row())

        state.show(server = true)
        assertEquals("", told("rowFeature"))
        state.hover(true, "booking")
        assertEquals("booking", told("rowFeature"))
        state.hover(true, "payment")
        state.hover(false, "booking")
        assertEquals("payment", told("rowFeature"))
        state.hover(false, "payment")
        assertEquals("", told("rowFeature"))
        assertEquals(-1f, row(), "the two lists have nothing to do with each other")
    }

    @Test
    fun bothScenesAreToldWhichHalfItIs() {
        for (server in listOf(true, false)) {
            state.show(server)
            for (scene in listOf("modules", "modules/rule")) assertEquals(if (server) 1f else 0f, stage.values["$scene.server"], scene)
        }
        assertEquals("wallet,bookings", told("app", "modules/rule"))
        // The first stands on the second, so it has to be the one that imports the other.
        val (upper, lower) = told("both", "modules/rule").split(',')
        assertTrue(lower in ModulesCopy.features(structure).first { it.name == upper }.needs, "$upper on $lower")
    }

    /** What the scene has places for. Another module or import needs one there: SPOT and slot in stage/scenes/modules.js. */
    @Test
    fun theSceneHasAPlaceForEveryModuleOfTheServerAndForEveryImport() {
        val places = setOf("identity", "movie", "theatre", "review", "show", "booking", "payment")
        assertEquals(places, structure.serverFeatures.map { it.name }.toSet(), "see SPOT in modules.js, and ServerOrder in ModulesCopy")
        val sockets = setOf(
            "show>movie", "show>theatre", "booking>identity", "booking>show", "booking>theatre", "payment>booking",
            "review>identity", "review>movie",
        )
        val imports = structure.serverFeatures.flatMap { feature -> feature.imports.map { "${feature.name}>$it" } }
        assertEquals(sockets, imports.toSet(), "see slot in modules.js")
    }

    @Test
    fun aSceneBuiltAnewIsToldEverything() {
        val names = stage.texts.map { it.substringAfter("modules.").substringBefore('=') }
        val all = listOf("layers", "features", "shell", "floors", "words", "pair", "act", "feature")
        assertTrue(names.containsAll(all), names.toString())
        assertEquals(0f, stage.values["modules.server"])
        assertEquals(5f, stage.values["modules.layer"])
        assertEquals("app;/api/v1/app;/api/v1/web", told("shell"))
        assertEquals("From\nTo\nEverything above stands on this one.", told("words"))
        assertEquals(structure.serverFoundations.map { (name, note) -> "$name;$note" }, told("floors").lines())
        assertEquals("shared", told("floors").substringBefore(';'))
        assertTrue("booking;identity,show,theatre;0" in told("features").lines())
        assertTrue("5;Features;home,scan to charge,wallet,bookings,rfid,profile;+ 8 more" in told("layers").lines())
    }

    @Test
    fun aListStaysBetweenTheBarAndTheFoot() {
        for (height in listOf(390f, 740f, 844f, 900f, 1180f)) {
            for (top in 80..(height - 60f).toInt() step 10) {
                val room = ModulesListRoom(top.toFloat(), height)
                val from = top + room.top(room.tallest)
                assertTrue(room.tallest >= 199f, "$top of $height leaves the list ${room.tallest}")
                assertTrue(from >= ModulesListRoom.Bar - 1f, "$top of $height starts it at $from")
                val end = from + room.tallest
                assertTrue(end <= height - ModulesListRoom.Foot + 1f, "$top of $height ends it at $end")
            }
        }
    }

    @Test
    fun aListIsSearchedByTyping() {
        var now = 0L
        val typed = ModulesTyped { now }
        val names = listOf("home", "scan to charge", "shared:ui", "shared:maps", "platform", "profile")
        fun type(letter: Char, from: Int, after: Long): Int? {
            now += after
            return typed.find(letter, names, from)
        }
        assertEquals(1, type('s', from = 0, after = 5000))
        assertEquals(2, type('h', from = 1, after = 200))
        // The same letter again goes on to the next, and round.
        assertEquals(4, type('p', from = 2, after = 5000))
        assertEquals(5, type('p', from = 4, after = 200))
        assertEquals(4, type('P', from = 5, after = 200))
        assertNull(type('z', from = 4, after = 5000))
    }

    // Where things are

    private fun near(want: Float, got: Float, what: String, by: Float = 0.6f) =
        assertTrue(abs(want - got) <= by, "$what: $got, not $want")

    @Test
    fun theColumnTheCardAndTheMachineAreWhereTheDesignHasThem() {
        // Width and height, then the column's left and width, and the window's height for the app and for the server.
        val design = listOf(
            listOf(1920f, 1040f, 320f, 500f, 1040f, 1040f),
            listOf(1024f, 768f, 41f, 390f, 768f, 768f),
            listOf(950f, 1000f, 38f, 874f, 920f, 840f),
            listOf(820f, 1180f, 32.8f, 754.4f, 920f, 840f),
            listOf(390f, 844f, 16f, 358f, 569.4f, 456.3f),
            listOf(360f, 740f, 16f, 328f, 540f, 450f),
        )
        for ((w, h, left, column, app, server) in design) {
            val sizes = ModulesSizes(ToyMetrics(w, h), flat = false)
            near(left, sizes.left, "left at $w")
            near(column, sizes.column, "column at $w")
            near(app, sizes.window(server = false), "the app's window at $w")
            near(server, sizes.window(server = true), "the server's window at $w")
        }
        near(169f, ModulesSizes(ToyMetrics(1000f, 900f), false).field, "a field at 1000")
        near(199f, ModulesSizes(ToyMetrics(950f, 1000f), false).field, "a field at 950")
        near(153f, ModulesSizes(ToyMetrics(390f, 844f), false).field, "a field at 390")
        // On a lower screen than that the game needs what room there is.
        near(112f, ModulesSizes(ToyMetrics(1920f, 1040f), false).top, "above the title on a tall screen")
        near(92f, ModulesSizes(ToyMetrics(1440f, 900f), false).top, "above the title on a laptop")
    }

    private operator fun <T> List<T>.component6(): T = this[5]

    @Test
    fun theMachineKeepsClearOfWordsAndDock() {
        for (w in 360..2000 step 20) for (h in listOf(390, 640, 740, 900, 1180)) for (server in listOf(false, true)) {
            val m = ToyMetrics(w.toFloat(), h.toFloat())
            val sizes = ModulesSizes(m, flat = false)
            val at = sizes.machine(server)
            val tall = sizes.window(server)
            assertTrue(at.left >= 0 && at.right <= w && at.top >= 0 && at.bottom <= tall, "$w x $h: $at in $tall")
            assertTrue(at.width > 200 && at.height > 250, "$w x $h: $at")
            if (sizes.beside) {
                assertTrue(at.left > sizes.left + sizes.column + ModulesSizes.RowOut, "$w x $h: under the picked row")
                assertTrue(sizes.pull >= sizes.left + sizes.column + ModulesSizes.RowOut, "$w x $h: the key on the picked row")
            } else {
                val dock = tall - ModulesSizes.DockHeight - ModulesSizes.DockFoot
                assertTrue(at.bottom <= dock || at.left >= sizes.left + sizes.dock, "$w x $h: behind the dock")
            }
            if (m.sideways && !sizes.beside) assertTrue(tall <= h, "$w x $h: all of it on the screen")
        }
    }

    @Test
    fun whereTheTowerWouldComeDownOnTheKeyForL0ItStandsAboveIt() {
        fun foot(w: Float, h: Float, server: Boolean = false) = h - ModulesSizes(ToyMetrics(w, h), flat = false).machine(server).bottom
        for ((w, h) in listOf(1024f to 768f, 1024f to 640f, 1190f to 950f)) near(88f, foot(w, h), "below the tower at $w x $h")
        // Elsewhere the key is beside it, or below it as it is.
        for ((w, h) in listOf(1000f to 900f, 1073f to 937f, 1280f to 720f, 1440f to 900f, 1920f to 1040f)) near(26f, foot(w, h), "at $w x $h")
        near(26f, foot(1024f, 768f, server = true), "the server has no such key")
    }

    @Test
    fun onAPhoneTheMachineIsBroughtUnderTheBar() {
        fun brought(w: Float, h: Float, server: Boolean = false) = ModulesSizes(ToyMetrics(w, h), flat = false).brought(server)
        assertEquals(66f, brought(390f, 844f))
        assertEquals(66f, brought(844f, 390f), "held sideways it fills what is left")
        assertEquals(66f, brought(950f, 1000f, server = true))
        // On a screen lower than all of it, its dock counts more than its top.
        assertEquals(40f, brought(390f, 480f))
    }

    @Test
    fun theLayoutTurnsWhereTheDesignDoes() {
        fun at(w: Float) = ModulesSizes(ToyMetrics(w, 900f), flat = false)
        assertFalse(at(699f).two)
        assertTrue(at(700f).two && at(999f).two)
        assertTrue(at(1000f).beside && !at(1000f).two)
        val held = ModulesSizes(ToyMetrics(844f, 390f), flat = false)
        near(330f, held.dock, "the dock beside the tower")
        fun across(w: Float) = ModulesRuleSizes(ToyMetrics(w, 900f), flat = false, small = 2)
            .place(28f, 190f, listOf(50f, 50f)).small.let { (a, b) -> a.top == b.top }
        assertFalse(across(759f))
        assertTrue(across(760f))
        // The drawers' colors, which the scene has too.
        assertEquals(listOf(1, 3, 6), (0..7).filter { modulesPaint(it).first == ModulesPink })
    }

    @Test
    fun onAPhoneTheBigRuleHasRoomForItsLongestLine() {
        // "another feature." is 9.36 em wide.
        for (w in 320..699) {
            val sizes = ModulesRuleSizes(ToyMetrics(w.toFloat(), 800f), flat = false, small = 3)
            assertTrue(sizes.big * 9.38f <= sizes.bigRoom, "$w: ${sizes.big} in ${sizes.bigRoom}")
        }
        near(33.2f, ModulesRuleSizes(ToyMetrics(390f, 844f), flat = false, small = 3).big, "its size at 390")
        near(87.8f, ModulesRuleSizes(ToyMetrics(1440f, 900f), flat = false, small = 3).big, "its size at 1440")
    }

    @Test
    fun theRulesAreWhereTheDesignHasThem() {
        val sizes = ModulesRuleSizes(ToyMetrics(1440f, 900f), flat = false, small = 3)
        val at = sizes.place(title = 39f, big = 210f, others = listOf(96f, 64f, 96f))
        near(174f, at.big.top, "the big card", by = 1f)
        near(1284.8f, at.big.width, "the big card")
        near(434.6f, at.small[1].left, "the second small card", by = 1f)
        near(172.8f, at.small[1].height, "the least a small card has")
        assertEquals(at.small[0].top, at.small[2].top)
        near(740f, at.blocks.width, "the blocks' window", by = 1f)
        near(1305f, at.blocks.right, "the blocks' window", by = 1f)
        near(-48f, at.blocks.top, "the blocks' window", by = 1f)
        assertTrue(at.window.left <= -57f && at.window.right >= 1284.8f + 57f)
        // On a phone they are below each other, each as tall as its words need.
        val phone = ModulesRuleSizes(ToyMetrics(390f, 844f), flat = false, small = 3).place(28f, 190f, listOf(50f, 50f, 76f))
        assertTrue(phone.small.zipWithNext().all { (a, b) -> b.top == a.bottom + 24f })
        near(94f, phone.small[0].height, "a small card on a phone")
        near(120f, phone.small[2].height, "a small card on a phone")
        // Without the blocks, there is no empty place for them.
        val flat = ModulesRuleSizes(ToyMetrics(1440f, 900f), flat = true, small = 3).place(39f, 210f, listOf(96f, 64f, 96f))
        assertTrue(flat.big.top < at.big.top - 80f)
    }

    @Test
    fun theServersBlocksHopBesideTheTitleAndBelowItOnAPhone() {
        fun ceiling(w: Float, title: Float) = ModulesRuleSizes(ToyMetrics(w, 900f), flat = false, small = 2).run {
            ceiling(place(title, 200f, listOf(50f, 50f)), title)
        }
        for (w in listOf(768f, 1000f, 1440f, 1920f)) assertEquals(0f, ceiling(w, 39f), "$w wide")
        // On a phone it reaches over them: it ends 106 above the card, in a window that begins 112 above it.
        for (w in listOf(320f, 360f, 390f)) near(6f, ceiling(w, 28f), "$w wide")
    }

    @Test
    fun noChipIsLeftAloneInTheLastLine() {
        assertEquals(listOf(0..2), chipLines(listOf(50f, 50f, 50f), gap = 5f, room = 160f))
        assertEquals(listOf(0..1, 2..3), chipLines(listOf(50f, 50f, 50f, 50f), gap = 5f, room = 160f))
        assertEquals(listOf(0..2, 3..4), chipLines(listOf(50f, 50f, 50f, 50f, 50f), gap = 5f, room = 160f))
        assertEquals(listOf(0..0), chipLines(listOf(200f), gap = 5f, room = 160f))
    }
}
