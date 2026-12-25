package com.devbot.potfolio

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.TextRange
import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.NotesCopy
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.toys.NotesDeskSizes
import com.devbot.potfolio.toys.NotesDeskState
import com.devbot.potfolio.toys.NotesDuckSizes
import com.devbot.potfolio.toys.NotesDuckState
import com.devbot.potfolio.toys.NotesInView
import com.devbot.potfolio.toys.NotesKeyWall
import com.devbot.potfolio.toys.NotesOnPaper
import com.devbot.potfolio.toys.NotesPaperLetters
import com.devbot.potfolio.toys.NotesPaperLines
import com.devbot.potfolio.toys.NotesRowSizes
import com.devbot.potfolio.toys.NotesSourceSizes
import com.devbot.potfolio.toys.NotesStampState
import com.devbot.potfolio.toys.Told
import com.devbot.potfolio.toys.ToyMetrics
import com.devbot.potfolio.toys.ToyPageState
import com.devbot.potfolio.toys.notesPaperLines
import com.devbot.potfolio.toys.notesShown
import com.devbot.potfolio.toys.notesToShow
import com.devbot.potfolio.toys.rects
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel

/** The chapter about writing: what it says, what its machines are told, and where it puts things. The places are the design's. */
class NotesChapterTest {
    private val desk = ToyMetrics(1440f, 900f)
    private val phone = ToyMetrics(390f, 844f)
    private val sizes = listOf(
        1920f to 1080f, 1440f to 900f, 1301f to 900f, 1300f to 900f, 1280f to 720f, 1073f to 937f, 1024f to 768f, 1001f to 900f,
        1000f to 900f, 950f to 1000f, 861f to 900f, 860f to 900f, 844f to 390f, 820f to 1180f, 701f to 900f, 700f to 900f,
        601f to 900f, 600f to 900f, 390f to 844f, 360f to 740f, 320f to 640f,
    ).map { (width, height) -> ToyMetrics(width, height) }

    private fun near(expected: Float, actual: Float, what: String = "") =
        assertTrue(abs(expected - actual) <= 1f, "$what: expected $expected, was $actual")

    private fun near(expected: Rect, actual: Rect, what: String = "") {
        near(expected.left, actual.left, "$what left")
        near(expected.top, actual.top, "$what top")
        near(expected.right, actual.right, "$what right")
        near(expected.bottom, actual.bottom, "$what bottom")
    }

    /* ---- The copy ---- */

    @Test
    fun theCopyIsThePortfoliosWithPrintersMarks() {
        val story = Me.chapter(PageSection.WritingItDown)
        assertEquals(
            "I started writing on Medium in 2025: DataStore on iOS, US_ASCII on Kotlin/Native, cinterop with Stripe. I also kept " +
                "posting the smaller lessons: api versus implementation, ViewModels versus callbacks, and removing SwiftKlib by " +
                "writing my own .def files.",
            NotesCopy.lead(story),
        )
        assertEquals("Writing it\u00A0down", NotesCopy.headline(story))
        assertEquals("US_ASCII in Compose Multiplatform\u00A0/ Kotlin Multiplatform", NotesCopy.title(Me.writing[2]))
        assertEquals("Changing status bar item colours in CMP\u00A0/\u00A0KMP", NotesCopy.title(Me.writing[3]))
        assertEquals("Printing: ${Me.writing[3].title}", NotesCopy.printing(Me.writing[3]))
        assertTrue(NotesCopy.practiceLead(Me.practice).let { "isn’t" in it && "questions, and the answers" in it })
        assertEquals("Kiwix Android" to "See PR #4217", NotesCopy.project(Me.firstPr) to NotesCopy.seePr(Me.firstPr))
        assertTrue(NotesCopy.PickSpot in NotesCopy.Hint)
    }

    @Test
    fun whatWentUpstreamComesFromThePortfolioWithoutTheMergedOne() {
        val rows = NotesCopy.upstream(Me.openSource, onCard = Me.firstPr)
        assertEquals(listOf("PR #110", "PR #108", "Issue #391", "Issue #306"), rows.map { it.label })
        assertEquals(listOf("OPEN", "OPEN", "ISSUE", "ISSUE"), rows.map { it.state.mark })
        assertEquals("Open pull request" to "Issue", rows.first().state.spoken to rows.last().state.spoken)
        assertEquals("Network International iOS SDK", rows[0].project)
        assertEquals("Fix a UIScreen() crash on Xcode 27; Swift 5, iOS 15", rows[1].about)
        assertTrue(rows.all { row -> row.url.endsWith("/" + row.number) }, rows.toString())
        // Only the one on the card is left out. Another that has been merged since is a row, and says so.
        val sent = Me.openSource.filter { it.meta != "GITHUB" }
        assertEquals(sent.size - 1, rows.size, "an entry has no row, since its kind or its form isn't known")
        val merged = NotesCopy.upstream(Me.openSource.map { it.copy(meta = "PR · MERGED") }, onCard = Me.firstPr)
        assertEquals(listOf("PR #110", "PR #108", "PR #391", "PR #306"), merged.map { it.label })
        assertEquals("MERGED" to "Merged pull request", merged[0].state.mark to merged[0].state.spoken)
    }

    @Test
    fun theNumbersAddUpAndEachHasItsKey() {
        val solved = NotesCopy.solved(Me.practice.profiles[0])
        assertEquals(listOf(47 to "easy", 96 to "medium", 28 to "hard"), solved.kinds)
        assertEquals(solved.all.toInt(), solved.kinds.sumOf { it.first })
        assertEquals(solved.all.toInt(), NotesKeyWall(700f, solved.kinds.map { it.first }).let { it.columns * it.rows })
        assertEquals("problems solved on LeetCode, one key for each", solved.words)
        assertEquals("1395" to "contest rating", solved.rating)
        assertEquals("soumenpal2341 on GeeksforGeeks", NotesCopy.handle(Me.practice.profiles[1]))
    }

    /* ---- The typewriter ---- */

    private class Machine(status: SceneStatus = SceneStatus.Ready) {
        val stage = ToldStage(status)
        val time = TestTimeSource()
        val said = mutableListOf<String>()
        val desk = NotesDeskState(stage, Me.writing, time) { said += it }.apply { show() }

        fun type(text: String) {
            desk.text.edit { append(text) }
            desk.written()
        }

        /** What the scene has been told since the last time. */
        fun heard(): List<String> = stage.texts.toList().also { stage.texts.clear() }
    }

    @Test
    fun theSceneIsToldTheArticlesAndWhichOneToType() {
        val machine = Machine()
        val (articles, sheet) = machine.heard()
        val lines = articles.removePrefix("notes.articles=").lines()
        assertEquals(5, lines.size)
        assertEquals("${NotesCopy.title(Me.writing[4])}|Sep 2025|lilac", lines[4])
        assertEquals("notes.sheet=0", sheet)

        machine.desk.printAnother()
        assertEquals(1, machine.desk.article)
        assertEquals(1f, machine.stage.values["notes.print"])
        assertEquals(NotesCopy.printing(Me.writing[1]), machine.desk.spoken)
        repeat(4) { machine.desk.report("next", "1") }
        assertEquals(0, machine.desk.article)
        assertEquals(listOf(1, 2, 3, 4, 0).map { "notes.sheet=$it" }, machine.heard())

        machine.desk.point(3)
        assertEquals("" to 3, machine.desk.spoken to machine.desk.article)
        machine.heard()
        machine.desk.point(3)
        assertEquals(emptyList(), machine.heard())
    }

    @Test
    fun moreArticlesThanColoursStartWithTheFirstColourAgain() {
        val stage = ToldStage()
        val articles = Me.writing + Me.writing[0]
        val desk = NotesDeskState(stage, articles) { }.apply { show() }
        // The names the scene knows them by, which are kit.js's.
        val papers = listOf("butter", "pink", "sky", "persimmon", "lilac", "butter")
        assertEquals(papers, stage.texts[0].lines().map { it.substringAfterLast('|') })
        repeat(5) { desk.printAnother() }
        assertEquals("notes.sheet=5", stage.texts.last())
        desk.printAnother()
        assertEquals(0, desk.article)
    }

    @Test
    fun theArticlesAreBackWhileThereIsNoMachineToWriteOn() {
        val machine = Machine()
        machine.desk.write()
        machine.type("Hello")
        assertTrue(machine.desk.own)
        machine.heard()
        machine.stage.status = SceneStatus.Off
        assertFalse(machine.desk.own)
        machine.desk.point(3)
        assertEquals(3, machine.desk.article)
        // It still has their page, for when it comes back.
        assertEquals(emptyList(), machine.heard())
        machine.stage.status = SceneStatus.Ready
        assertTrue(machine.desk.own)
        machine.desk.back()
        assertEquals("notes.sheet=3", machine.heard().last())
    }

    @Test
    fun theVisitorsPageIsTypedAndFiledAndTheArticleComesBack() {
        val machine = Machine()
        machine.desk.point(2)
        machine.heard()
        machine.desk.write()
        machine.desk.write()
        assertEquals(listOf("notes.text=", "notes.sheet=own"), machine.heard())
        machine.type("Hello")
        machine.desk.point(4)
        machine.desk.report("next", "1")
        assertEquals(2, machine.desk.article)
        machine.desk.back()
        assertEquals(listOf("notes.text=Hello", "notes.sheet=2"), machine.heard())
        assertEquals(listOf(NotesCopy.Filed), machine.said)

        // The list comes back under the mouse.
        machine.time += 899.milliseconds
        machine.desk.point(4)
        assertEquals(2, machine.desk.article)
        machine.time += 1.milliseconds
        machine.desk.point(4)
        assertEquals(4, machine.desk.article)

        machine.desk.write()
        assertEquals("", machine.desk.text.text.toString())
        machine.type("  \n")
        machine.desk.back()
        assertEquals(1, machine.said.size)
        machine.heard()
        machine.desk.forget()
        assertEquals(listOf("notes.desk="), machine.heard())
    }

    @Test
    fun aTornSheetTakesItsWordsAndTheNextIsBlank() {
        val machine = Machine()
        machine.desk.report("tear", "1")
        machine.desk.write()
        machine.type("No")
        machine.heard()
        machine.desk.report("tear", "1")
        assertEquals(listOf("notes.tear=No", "notes.text="), machine.heard())
        assertTrue(machine.desk.writing)
        machine.desk.report("rim", "1")
        assertEquals(listOf(NotesCopy.OffTheRim), machine.said)
    }

    @Test
    fun capsTypeLastOfAllAndKeysWhereTheCursorIs() {
        val machine = Machine()
        val desk = machine.desk
        desk.report("letter", "x")
        assertEquals("", desk.text.text.toString())
        desk.write()
        machine.type("ac")
        desk.text.edit { selection = TextRange(1) }
        desk.report("typed", "b")
        assertEquals("abc" to TextRange(2), desk.text.text.toString() to desk.text.selection)
        desk.report("letter", "d")
        assertEquals("abcd" to TextRange(2), desk.text.text.toString() to desk.text.selection)
        desk.text.edit { selection = TextRange(4) }
        desk.report("letter", "e")
        assertEquals("abcde" to TextRange(5), desk.text.text.toString() to desk.text.selection)

        desk.holds = { it.length <= 5 }
        desk.report("letter", "f")
        desk.report("typed", "f")
        assertEquals("abcde", desk.text.text.toString())
        assertEquals(listOf(NotesCopy.EndOfPaper, NotesCopy.EndOfPaper), machine.said)
    }

    /* ---- The end of the paper ---- */

    /** Every letter is 60 wide, so eleven go on a line of 666. */
    private fun lines(text: String) = notesPaperLines(text, 666f) { it.length * 60f }

    @Test
    fun linesBreakLikeTheMachines() {
        assertEquals(listOf(""), lines(""))
        assertEquals(listOf("one", "", "two", ""), lines("one\n\ntwo\n"))
        assertEquals(listOf("hello there ", "you"), lines("hello there you"))
        assertEquals(listOf("abcdefghijk", "lmnopqrstuv", "wxyz"), lines("abcdefghijklmnopqrstuvwxyz"))
        assertEquals(listOf("so ", "abcdefghijk", "lm"), lines("so abcdefghijklm"))
        // An emoji is two letters long, and stays in one piece.
        val (first, second) = lines("abcdefghij\uD83D\uDE00k")
        assertEquals("abcdefghij" to "\uD83D\uDE00k", first to second)
    }

    private fun holds(text: String) = text.length <= NotesPaperLetters && lines(text).size <= NotesPaperLines

    @Test
    fun aLetterTooManyIsNotTakenAndTheCursorStays() {
        var ends = 0
        val limit = NotesOnPaper(::holds) { ends++ }
        fun TextFieldState.put(text: String) = edit {
            replace(selection.min, selection.max, text)
            with(limit) { transformInput() }
        }
        val full = "abcdefghijk".repeat(8) // eight full lines
        val field = TextFieldState(full, TextRange(4))
        field.put("\n")
        assertEquals(full.take(4) + "\n" + full.drop(4) to 0, field.text.toString() to ends)

        val nine = TextFieldState("a\n".repeat(8) + "b", TextRange(6))
        nine.put("\n")
        assertEquals("a\n".repeat(8) + "b" to TextRange(6), nine.text.toString() to nine.selection)
        assertEquals(1, ends)
        nine.put("z")
        assertEquals(7, nine.selection.max)
        assertEquals(1, ends)

        // Chrome can say that a letter took the place of all that comes after it, too, and give the same back again.
        fun TextFieldState.putAsChrome(letter: String) = edit {
            val at = selection.max
            replace(at, length, letter + asCharSequence().substring(at))
            selection = TextRange(at + letter.length)
            with(limit) { transformInput() }
        }
        val before = nine.text.toString()
        nine.edit { selection = TextRange(4) }
        nine.putAsChrome("\n")
        assertEquals(before to TextRange(4), nine.text.toString() to nine.selection)
        assertEquals(2, ends)
        nine.putAsChrome("y")
        assertEquals(before.take(4) + "y" + before.drop(4) to TextRange(5), nine.text.toString() to nine.selection)
        assertEquals(2, ends)
        ends = 1

        // Over the limit of letters a browser says nothing.
        val long = TextFieldState("ab ".repeat(30), TextRange(3))
        long.put("c")
        assertEquals("ab ".repeat(30) to TextRange(3), long.text.toString() to long.selection)
        long.putAsChrome("c")
        assertEquals("ab ".repeat(30) to TextRange(3), long.text.toString() to long.selection)
        assertEquals(1, ends)
    }

    @Test
    fun theBrowserIsToldOfALetterTooManyBeforeItHasIt() {
        var ends = 0
        val limit = NotesOnPaper(::holds) { ends++ }
        assertTrue(limit.takes("a\n".repeat(8) + "bc"))
        assertTrue(limit.takes("a".repeat(NotesPaperLetters)))
        assertFalse(limit.takes("a".repeat(NotesPaperLetters + 1)))
        assertEquals(0, ends)
        assertFalse(limit.takes("a\n".repeat(7) + "abcdefghijklmnopqrstuvwxyz"))
        assertEquals(1, ends)
    }

    @Test
    fun asMuchOfAPasteIsTakenAsFits() {
        var ends = 0
        val limit = NotesOnPaper(::holds) { ends++ }
        val field = TextFieldState("ab", TextRange(1))
        field.edit {
            insert(1, "x\n".repeat(12))
            with(limit) { transformInput() }
        }
        assertEquals("a" + "x\n".repeat(8) + "xb", field.text.toString())
        assertEquals(1, ends)
        val letters = TextFieldState("")
        letters.edit {
            append("ab ".repeat(29) + "ab\uD83D\uDE00\uD83D\uDE00")
            with(limit) { transformInput() }
        }
        assertEquals("ab ".repeat(29) + "ab", letters.text.toString())
    }

    /* ---- The stamp and the duck ---- */

    @Test
    fun theKeyStaysDownWhileTheStampIsBusyAndAnEarlySpotCountsOnce() {
        val stage = ToldStage(SceneStatus.Loading)
        val stamp = NotesStampState(stage)
        stamp.thump()
        stamp.dab()
        assertTrue(stage.values.isEmpty())
        stage.status = SceneStatus.Ready
        stamp.sceneIs(SceneStatus.Ready)
        assertEquals(mapOf("notes/stamp.dab" to 1f), stage.values)
        stage.values.clear()
        stamp.sceneIs(SceneStatus.Ready)
        assertTrue(stage.values.isEmpty())
        stamp.thump()
        assertEquals(mapOf("notes/stamp.thump" to 1f), stage.values)
        assertFalse(stamp.busy)
        stamp.report("busy", "1")
        assertTrue(stamp.busy)
        stamp.report("busy", "0")
        assertFalse(stamp.busy)
        stamp.forget()
        assertEquals(listOf("notes/stamp.stamped=", "notes/stamp.marks="), stage.texts)
    }

    @Test
    fun theDuckAsksItsThreeQuestionsAndSaysOnceThatThereAreNoMore() {
        val stage = ToldStage()
        val said = mutableListOf<String>()
        val duck = NotesDuckState(stage, Me.practice.questions) { said += it }
        repeat(2) { duck.report("squeak") }
        assertEquals(2 to Me.practice.questions[2], duck.asking to duck.spoken)
        assertEquals(2f to 1f, stage.values["notes/duck.ask"] to stage.values["notes/duck.poke"])
        assertTrue(said.isEmpty())
        repeat(4) { duck.squeak() }
        assertEquals(0, duck.asking)
        assertEquals(listOf(NotesCopy.NoMoreQuestions), said)
        duck.look(duck.key)
        assertEquals(3f, stage.values["notes/duck.look"])
        duck.look(null)
        assertEquals(-1f, stage.values["notes/duck.look"])
        duck.squeak()
        // The chapter's next visitor starts with the first question, and so must the duck.
        duck.forget()
        assertEquals(0f, stage.values["notes/duck.ask"])
    }

    @Test
    fun whatHasToBeSeenComesIntoViewBeforeTheStampFalls() {
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(Dispatchers.Unconfined + clock)
        val page = ToyPageState(ToldStage(), ScrollState(1000), scope, reduced = false).apply { placed(ToySection.Notes, 800) }
        val view = NotesInView(page, scope, above = { 500f }).apply { shown = notesShown(800f) }
        var falls = 0
        view.then(200f..400f) { falls++ }
        assertEquals(1, falls, "it shows already: 500 to 700 of 66 to 800")
        assertFalse(page.gliding)

        view.then(400f..600f) { falls++ }
        assertEquals(1 to true, falls to page.gliding)
        var time = 0L
        while (page.gliding && time < 5_000) clock.sendFrame(16_000_000L * time++)
        assertEquals(1100, page.scroll.value)
        clock.sendFrame(16_000_000L * time++)
        assertEquals(2, falls)
        // Not again: it is there.
        assertFalse(view.show(400f..600f))
        scope.cancel()
    }

    /* ---- The places ---- */

    @Test
    fun theDeskIsWhereTheDesignHasIt() {
        val wide = NotesDeskSizes(desk, flat = false)
        val at = wide.place(headline = 194.4f, lead = 108f, list = 398f, keys = 48f, own = null)
        near(73.3f, at.headline.x)
        near(311f, at.lead.y)
        near(439.2f, at.list.y)
        near(57.6f, at.list.x)
        near(855.1f, at.keys.y)
        near(1018.3f, at.height)
        near(442f, at.own.y)
        near(Rect(489.1f, 0f, 1440f, 1388.4f), at.scene, "machine")
        // Left of the picture and below it, and the room over the paper: what fit() in scenes/notes.js reads.
        assertEquals("201.6,150,78", wide.frame)

        val tall = NotesDeskSizes(phone, flat = false)
        val on = tall.place(115.1f, 144.8f, 548.9f, 106f, own = null)
        near(Rect(0f, 373.8f, 390f, 958.8f), on.scene, "machine")
        near(976.8f, on.keys.y)
        near(1108.8f, on.list.y)
        near(2f, on.list.x)
        near(1657.8f, on.height)
        val writing = tall.place(115.1f, 144.8f, 548.9f, 106f, own = 320f)
        near(843f, writing.own.y)
        near(1189f, writing.list.y)
        assertEquals("0,0,14", tall.frame)
    }

    @Test
    fun wordsAndKeysAreClearOfEachOtherAtEverySize() {
        for (m in sizes) for (flat in listOf(false, true)) {
            val s = NotesDeskSizes(m, flat)
            val at = s.place(150f, 120f, 400f, 110f, own = null)
            val name = "${m.width}, flat $flat"
            assertTrue(at.lead.y >= at.headline.y + 150f, name)
            assertTrue(at.list.x >= 0f && at.list.x + s.list <= m.width, name)
            if (flat) continue
            assertTrue(at.scene.right == m.width && at.scene.left >= 0f, name)
            assertTrue(at.keys.y + 110f <= at.height, name)
            if (s.wide) {
                assertTrue(at.keys.y >= at.list.y + 400f && at.height >= at.keys.y + 110f + 76f, name)
            } else {
                assertTrue(at.scene.top >= at.lead.y + 120f && at.keys.y >= at.scene.bottom && at.list.y >= at.keys.y + 110f, name)
            }
        }
    }

    @Test
    fun fieldAndSheetStayAboveAPhonesKeyboard() {
        val keyboard = 0.42f
        // None, one that lies over the window's foot, and one for which the phone has moved the window up.
        val hidden = listOf(0f to 0f, 0f to keyboard, keyboard to 0f)
        for (m in sizes.filter { it.width <= 1000f }) for ((above, below) in hidden) {
            val s = NotesDeskSizes(m, flat = false)
            val shown = notesShown(m.height, m.height * above, m.height * below)
            val at = s.place(115f, 145f, 549f, 106f, own = 320f)
            val top = s.ownTop(at, shown)
            val scrolled = notesToShow(s.writing(at, top, 320f, shown), shown) ?: 0f
            val name = "${m.width}x${m.height}, hidden $above $below"
            assertTrue(top + s.fieldFoot - scrolled <= shown.endInclusive, "$name: the field")
            // The line of type shows above the page they write on, and below the nav if there is any room at all.
            val line = s.sheet(at.scene).endInclusive
            assertTrue(line < top, "$name: the line is behind the page")
            if (shown.endInclusive - shown.start > s.fieldFoot + 132f) {
                assertTrue(line - 111f - scrolled >= shown.start, "$name: the sheet is under the nav")
            }
        }
    }

    @Test
    fun roomThatAPhonesKeyboardLeavesIsTheSheets() {
        val s = NotesDeskSizes(phone, flat = false)
        val at = s.place(115.1f, 144.8f, 548.9f, 106f, own = 320f)
        val top = s.sheet(at.scene).start
        val field = 843f + s.fieldFoot + 10f
        fun seen(from: Float, to: Float, shown: ClosedFloatingPointRange<Float>) {
            val part = s.writing(at, 843f, 320f, shown)
            near(from, part.start, "from, with $shown")
            near(to, part.endInclusive, "to, with $shown")
        }
        // Without a keyboard, only as much as has to.
        seen(s.line(at.scene).start, 1179f, notesShown(844f))
        // With one, all of the sheet, and then of their page what goes with it.
        seen(top, top + 720f, 66f..786f)
        seen(top, 1179f, 0f..1000f)
        // The field counts for more than the sheet's upper end.
        seen(field - 442f, field, notesShown(844f, 0f, 336f))
    }

    @Test
    fun theSceneSaysHowMuchAPhonesKeyboardHides() {
        val machine = Machine()
        machine.desk.report("hidden", "0,336")
        assertEquals(0f to 336f, machine.desk.hidden)
        assertEquals(66f..508f, notesShown(844f, 0f, 336f))
        assertEquals(344f..844f, notesShown(844f, 336f, 0f))
        machine.desk.report("hidden", "")
        assertEquals(0f to 336f, machine.desk.hidden)
    }

    @Test
    fun thePageGoesOnlyAsFarAsItMust() {
        val shown = notesShown(800f)
        assertNull(notesToShow(70f..500f, shown))
        assertEquals(100f, notesToShow(300f..900f, shown))
        assertEquals(-66f, notesToShow(0f..500f, shown))
        // Too tall: its foot counts.
        assertEquals(200f, notesToShow(0f..1000f, shown))
        assertNull(notesToShow(-100f..800f, shown))
    }

    @Test
    fun theCardAndItsInkAreWhereTheDesignHasThem() {
        val s = NotesSourceSizes(desk, flat = false)
        near(1284.8f, s.room)
        near(466.5f, s.words)
        val at = s.place(389.1f)
        near(532.8f, at.card.height)
        near(71.9f, at.words.y)
        // The design's box is that of the turned mark; its middle doesn't turn.
        near(819.6f - 77.6f, at.ink.center.x)
        near(1433.9f - 1246.2f, at.ink.center.y)
        near(Rect(578.7f - 77.6f - at.aside, -317.3f, 1362.4f, 602.8f), at.scene, "stamp")
        // Its picture starts where the design's does, wherever the window does.
        near(460f, at.over - at.scene.top)

        val small = NotesSourceSizes(phone, flat = false).place(302.5f)
        near(719.3f, small.card.height)
        near(179.5f - 16f, small.ink.center.x)
        near(2310.6f - 1900.8f, small.ink.center.y)
        near(0f, small.scene.left + 16f)
        near(390f, small.scene.right + 16f)
        // The window reaches as high as the stamp swings, but not to the typewriter's keys, which are over the heading and the lead.
        for (m in sizes) {
            val it = NotesSourceSizes(m, flat = false)
            val top = it.place(300f).scene.top
            assertTrue(top <= -30f && -top <= it.above + it.title * 0.95f + 16f + 80f + it.cardTop + 110f, "${m.width}: $top")
        }
        // At some widths between those too, it would otherwise swing higher than there is room for.
        for (width in 861..2560) {
            val it = NotesSourceSizes(ToyMetrics(width.toFloat(), 900f), flat = false).place(300f)
            assertTrue(it.scene.top in -330f..-30f, "$width: ${it.scene.top}")
            near(460f, it.over - it.scene.top, "$width: the picture")
            // A tap counts from 0.39 of the card on, and the window has room for the whole mark it leaves, turned by up to 13 degrees.
            val half = it.ink.width / 5.9f * 0.8f
            near(it.card.width * 0.39f, it.scene.left + it.aside, "$width: where a tap counts")
            assertTrue(it.aside > half * 0.975f + half * 112f / 300f * 0.225f && it.aside % 1f == 0f, "$width: ${it.aside}")
        }
    }

    @Test
    fun theStampIsToldItsCardAndTheDuckWhatThereIsToRead() {
        val stage = ToldStage()
        val stamp = Told(stage, "notes/stamp")
        val s = NotesSourceSizes(desk, flat = false)
        val at = s.place(389.1f)
        s.tell(stamp, at, Rect(at.words, Size(s.words, 389.1f)))
        assertEquals(mapOf("notes/stamp.corner" to s.corner, "notes/stamp.narrow" to 0f, "notes/stamp.over" to at.over, "notes/stamp.aside" to at.aside), stage.values)
        val (card, ink, words) = rects(stage.texts.single().removePrefix("notes/stamp.card="))
        // From the window's own corner, which is over the card's and to the right of it.
        near(at.card.translate(-at.scene.left, -at.scene.top), card, "card")
        near(at.ink.translate(-at.scene.left, -at.scene.top), ink, "ink")
        near(Rect(at.words - at.scene.topLeft, Size(s.words, 389.1f)), words, "words")
        val small = NotesSourceSizes(phone, flat = false)
        small.tell(stamp, small.place(302.5f), Rect.Zero)
        assertEquals(1f to -150f, stage.values["notes/stamp.narrow"] to stage.values["notes/stamp.over"])

        stage.texts.clear()
        val duck = NotesDuckSizes(desk, flat = false)
        val places = duck.place(76.6f, 58.1f, listOf(58.7f, 117.5f, 176.2f), 48f)
        duck.tell(Told(stage, "notes/duck"), places, listOf(Rect(places.title, Size(600f, 76.6f)), Rect(places.questions[2], Size(500f, 176.2f))))
        assertEquals(duck.over, stage.values["notes/duck.over"])
        val (title, last) = rects(stage.texts.single().removePrefix("notes/duck.words="))
        near(Rect(places.title - places.scene.topLeft, Size(600f, 76.6f)), title, "title")
        near(Rect(places.questions[2] - places.scene.topLeft, Size(500f, 176.2f)), last, "the last question")
    }

    @Test
    fun theMarkIsClearOfTheWordsAtEverySize() {
        for (m in sizes) for (flat in listOf(false, true)) {
            val s = NotesSourceSizes(m, flat)
            val at = s.place(350f)
            val clear = if (s.stacked) at.ink.top >= at.words.y + 350f else at.ink.left >= at.words.x + s.words - 40f
            assertTrue(clear && at.ink.right <= at.card.right && at.ink.bottom <= at.card.bottom, "${m.width}, flat $flat: $at")
        }
    }

    @Test
    fun theRowsAreWhereTheDesignHasThem() {
        val wide = NotesRowSizes(desk, 95f)
        val at = wide.place(name = 62.2f, about = 26.2f, number = 25.5f)
        near(101.1f, at.height)
        near(292.8f - 77.6f, at.name.x)
        near(818.5f - 77.6f, at.about.x)
        near(1232.8f - 77.6f, at.number.x)
        near(482.5f, wide.nameRoom)
        // A number that is wider than its column makes that one wider, so its arrow isn't squeezed.
        assertEquals(140f, NotesRowSizes(ToyMetrics(950f, 1000f), 140f).numberRoom)

        val small = NotesRowSizes(phone, 95f).place(43.2f, 22.1f, 24f)
        near(129.3f, small.height)
        near(102f, small.about.x)
        near(61.2f, small.about.y)
        near(91.3f, small.number.y)
        for (m in sizes) {
            val s = NotesRowSizes(m, 110f)
            val it = s.place(44f, 44f, 25f)
            assertTrue(it.name.x >= s.mark.width && it.number.x + s.numberRoom <= m.width - m.inset.value * 2 + 1f, "${m.width}")
        }
    }

    @Test
    fun theDuckHasRoomForItsTuftAndTheBalloonsForEachOther() {
        val s = NotesDuckSizes(desk, flat = false)
        val at = s.place(76.6f, 58.1f, listOf(58.7f, 117.5f, 176.2f), 48f)
        near(890.8f, at.height)
        near(2575.2f - 2292.1f, at.questions[0].y)
        near(2834.9f - 2292.1f, at.questions[2].y)
        near(3062.9f - 2292.1f, at.key.y)
        near(Rect(57.6f, 257.9f, 672.6f, 366.9f), s.balloon(at.questions[0], 571f, 58.7f), "balloon")
        val small = NotesDuckSizes(phone, flat = false).place(34.8f, 102.2f, listOf(29.4f, 58.8f, 88.3f), 86f)
        near(990.3f, small.height)
        near(3849.6f - 3259.8f, small.questions[0].y)
        near(3464.8f - 3259.8f, small.scene.top)
        for (m in sizes) {
            val it = NotesDuckSizes(m, flat = false)
            val places = it.place(60f, 80f, listOf(60f, 120f, 180f), 48f)
            if (!it.stacked) assertTrue(places.scene.top + it.above in 4.5f..12f, "${m.width}: the window starts under the last row and its ring")
            val balloons = places.questions.zip(listOf(60f, 120f, 180f)) { place, tall -> it.balloon(place, 200f, tall) }
            for (i in 0..1) assertTrue(places.questions[i + 1].y - balloons[i].bottom >= 11f, "${m.width}: balloon $i")
        }
    }

    @Test
    fun everyKeyOfTheWallIsFoundUnderTheMouse() {
        for (wide in listOf(328f, 358f, 512f, 781.5f)) {
            val wall = NotesKeyWall(wide, listOf(47, 96, 28))
            for (key in 0 until 171) {
                val at = wall.at(key)
                assertEquals(key, wall.under(at + Offset(1f, 1f)))
                assertEquals(key, wall.under(at + Offset(wall.key - 1f, wall.key - 1f)))
                assertNull(wall.under(at + Offset(wall.key + 1f, 1f)))
            }
            assertNull(wall.under(Offset(-1f, 5f)))
            assertNull(wall.under(Offset(5f, wall.height + 5f)))
            near(wide, wall.at(170).x + wall.key)
        }
        val wall = NotesKeyWall(781.5f, listOf(47, 96, 28))
        near(387.7f, wall.height)
        near(34.1f, wall.key)
    }

    @Test
    fun aLabelStandsOverTheFirstWholeColumnOfItsKeys() {
        assertEquals(listOf(0f, 60f, 160f), NotesKeyWall(190f, listOf(47, 96, 28)).let { wall -> wall.kinds.indices.map(wall::label) })
        // One day there are more: the wall gets the columns it needs, and the last one isn't full.
        val more = NotesKeyWall(200f, listOf(50, 100, 30))
        assertEquals(20, more.columns)
        assertEquals(listOf(0f, 60f, 170f), more.kinds.indices.map(more::label))
        val odd = NotesKeyWall(200f, listOf(50, 100, 25))
        assertEquals(listOf(50, 150, 175) to 20, odd.ends to odd.columns)
        assertEquals(174, odd.under(odd.at(174) + Offset(1f, 1f)))
        assertNull(odd.under(odd.at(175) + Offset(1f, 1f)))
    }
}
