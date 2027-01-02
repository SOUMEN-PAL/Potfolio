package com.devbot.potfolio.toys

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.devbot.potfolio.content.Entry
import com.devbot.potfolio.content.NotesCopy
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private val Scene = ToySection.Notes.id
private const val DeskTag = "toy-notes-desk"
private const val MachineTag = "toy-notes-machine"

/**
 * The chapter about writing: a typewriter that types the article the visitor points at, or their own words; what I sent to other
 * people's projects, with the stamp that printed MERGED; and a rubber duck to explain a problem to.
 */
@Composable
internal fun NotesChapter(page: ToyPageState, portfolio: Portfolio) {
    val m = LocalToyMetrics.current
    val density = LocalDensity.current.density
    // How tall the desk is, in dp: what comes after it starts there.
    val desk = remember { mutableFloatStateOf(0f) }
    ToyChapter(page, ToySection.Notes) {
        Column(Modifier.fillMaxWidth().padding(bottom = m.fluid(64f, 6.6f, 104f).dp + m.lap)) {
            Desk(page, portfolio, Modifier.onSizeChanged { desk.floatValue = it.height / density })
            NotesSource(page, portfolio, desk::floatValue)
            NotesPractice(page, portfolio)
            NotesScore(portfolio)
        }
    }
}

/**
 * Brings part of a scene into view when something happens in it: on a phone, the keys can be out of its sight. The scene's part of
 * the chapter has so much [above] it, in dp.
 */
@Stable
internal class NotesInView(private val page: ToyPageState, private val scope: CoroutineScope, private val above: () -> Float = { 0f }) {
    /** The part, and what of the browser window shows, in dp. */
    var part: ClosedFloatingPointRange<Float> = 0f..0f
    var shown: ClosedFloatingPointRange<Float> = 0f..Float.MAX_VALUE

    /** [act]s once that [part] of it is in view. */
    fun then(part: ClosedFloatingPointRange<Float> = this.part, act: () -> Unit) {
        if (!show(part)) return act()
        scope.launch {
            while (page.gliding) withFrameNanos {}
            act()
        }
    }

    /** Glides there if need be, and says whether it was. */
    fun show(
        part: ClosedFloatingPointRange<Float> = this.part,
        shown: ClosedFloatingPointRange<Float> = this.shown,
        millis: Int = 500,
    ): Boolean {
        val top = (page.topOf(ToySection.Notes) - page.scroll.value) / page.density + above()
        val by = notesToShow(top + part.start..top + part.endInclusive, shown) ?: return false
        page.glideTo((page.scroll.value + by * page.density).roundToInt(), millis)
        return true
    }
}

/* ---- The desk -------------------------------------------------------------------------- */

/** Which article the machine has typed, or what the visitor writes on their own sheet. None of that leaves the page. */
@Stable
internal class NotesDeskState(
    private val stage: Stage,
    private val articles: List<Entry>,
    private val clock: TimeSource = TimeSource.Monotonic,
    private val say: (String) -> Unit,
) {
    var article by mutableIntStateOf(0)
        private set
    var writing by mutableStateOf(false)
        private set

    /** Their page shows instead of the articles, which it doesn't while there is no machine to type it. */
    val own: Boolean get() = writing && stage.status(Scene) != SceneStatus.Off
    val text = TextFieldState()

    /** What is read out. */
    var spoken by mutableStateOf("")
        private set

    /** How much of the browser window's top and foot a phone hides while its own keyboard is up, in dp. */
    var hidden by mutableStateOf(0f to 0f)
        private set

    /** Whether so many words fit on the sheet. */
    var holds: (String) -> Boolean = { it.length <= NotesPaperLetters }
    private val told = Told(stage, Scene)
    private var closed: TimeMark? = null

    /** Tells the scene what it needs to be built. */
    fun show() {
        val lines = articles.mapIndexed { i, a -> "${NotesCopy.title(a)}|${a.meta}|${Papers[i % Papers.size].first}" }
        told.set("articles", lines.joinToString("\n"))
        told.set("sheet", if (writing) Own else "$article")
    }

    /** The mouse rests on [article], or the keyboard is on it. */
    fun point(article: Int) {
        // The list comes back under the mouse when the visitor's page closes, which isn't meant.
        val settling = closed?.let { it.elapsedNow() < 900.milliseconds } == true
        if (own || settling || article == this.article) return
        choose(article)
        spoken = ""
    }

    /** The key on the page. The one on the machine goes down with it. */
    fun printAnother() {
        stage.set(Scene, "print", 1f)
        next()
    }

    private fun next() {
        if (writing) return
        choose((article + 1) % articles.size)
        spoken = NotesCopy.printing(articles[article])
    }

    private fun choose(next: Int) {
        article = next
        if (!writing) told.set("sheet", "$next")
    }

    fun write() {
        if (writing) return
        text.clearText()
        written()
        writing = true
        spoken = ""
        told.set("sheet", Own)
    }

    fun back() {
        if (!writing) return
        written()
        writing = false
        closed = clock.markNow()
        told.set("sheet", "$article")
        if (text.text.isNotBlank()) say(NotesCopy.Filed)
    }

    /** The sheet flies with what is on it now, and the next one is blank. */
    fun tear() {
        stage.set(Scene, "tear", text.text.toString())
        text.clearText()
        written()
    }

    /** Has the machine type what is in the field. */
    fun written() = told.set("text", text.text.toString())

    /** Types [letter] for a cap of the toy, [last] of all, or for a key pressed beside the field, where its cursor is. */
    fun type(letter: String, last: Boolean) {
        val at = if (last) TextRange(text.text.length) else text.selection
        val next = text.text.replaceRange(at.min, at.max, letter).toString()
        if (!writing || next.length > NotesPaperLetters) return
        if (!holds(next)) return say(NotesCopy.EndOfPaper)
        val follows = text.selection.max >= at.min
        text.edit {
            replace(at.min, at.max, letter)
            if (follows) selection = TextRange(at.min + letter.length)
        }
    }

    fun report(name: String, value: String) {
        when (name) {
            "next" -> next()
            "letter" -> type(value, last = true)
            "typed" -> type(value, last = false)
            "tear" -> if (writing) tear()
            "rim" -> say(NotesCopy.OffTheRim)
            "hidden" -> value.split(',').mapNotNull { it.toFloatOrNull() }.let { if (it.size == 2) hidden = it[0] to it[1] }
        }
    }

    /** Has the desk as it was when nobody had been there. It would remember longer than this does. */
    fun forget() = stage.set(Scene, "desk", "")

    private companion object {
        const val Own = "own"
    }
}

/** The colour of the paper for each article, and what the scene calls it. */
private val Papers = listOf(
    "butter" to Toy.Butter,
    "pink" to Color(0xFFFFB5CC),
    "sky" to Toy.Sky,
    "persimmon" to Toy.Persimmon,
    "lilac" to Color(0xFFCDBDFF),
)

private enum class NotesDeskPart { Headline, Lead, List, Keys, Own, Cover, Scene }

/** The typewriter, the articles it can type, and the visitor's own page. The machine's window goes on below it, behind what comes next. */
@Composable
private fun Desk(page: ToyPageState, portfolio: Portfolio, modifier: Modifier) {
    val stage = page.stage
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val ground = LocalGround.current
    val quirks = LocalQuirks.current
    val flat = stage.status(Scene) == SceneStatus.Off
    val sizes = remember(m, flat) { NotesDeskSizes(m, flat) }
    val articles = portfolio.writing
    val desk = remember(stage, articles) { NotesDeskState(stage, articles) { quirks.say(it) } }
    val told = remember(stage) { Told(stage, Scene) }
    val scope = rememberCoroutineScope()
    val view = remember(page, scope) { NotesInView(page, scope) }
    val field = remember { FocusRequester() }
    val writeKey = remember { FocusRequester() }
    val story = remember(portfolio) { portfolio.chapter(PageSection.WritingItDown) }
    DisposableEffect(desk) {
        desk.show()
        onDispose(desk::forget)
    }
    LaunchedEffect(desk) { snapshotFlow { desk.text.text.toString() }.collect { desk.written() } }
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(desk.writing) {
        if (desk.writing) field.requestFocus() else if (opened) writeKey.requestFocus()
        opened = desk.writing
    }

    // A phone's own keyboard lies over the page, which has to make room for it.
    val seen = { notesShown(m.height, desk.hidden.first, desk.hidden.second) }
    val part = remember { NotesWritingPart() }
    if (desk.writing && !sizes.wide) {
        LaunchedEffect(sizes) {
            snapshotFlow(seen).collectLatest { shown ->
                delay(60)
                part.view(shown)?.let { view.show(it, shown, millis = 350) }
            }
        }
    }

    if (!flat) ReadLast(DeskTag, last = MachineTag)
    Layout(
        content = {
            // Before the scene for the keyboard, and drawn over it. ReadLast makes it so for screen readers.
            val over = Modifier.zIndex(1f)
            val headline = type.h2.copy(ground.ink, sizes.headline.sp, lineHeight = 0.9.em)
            ToyText(NotesCopy.headline(story), headline, over.layoutId(NotesDeskPart.Headline), heading = true, balance = true)
            val lead = type.lead.copy(ground.ink, sizes.lead.sp)
            ToyText(NotesCopy.lead(story), lead, over.layoutId(NotesDeskPart.Lead), room = sizes.leadRoom)
            // The machine only gets the pointer where it isn't covered by words.
            if (sizes.wide && !flat) Spacer(over.layoutId(NotesDeskPart.Cover).pointerHoverIcon(PointerIcon.Default))
            // Tab follows the eye: beside the machine the list comes before the keys, under it the keys come first.
            val order = listOf(NotesDeskPart.List, NotesDeskPart.Keys)
            // While the visitor's page has their place, the articles are only there to say how tall they are.
            val silent = if (sizes.wide && desk.own) Modifier.clearAndSetSemantics { } else Modifier
            for (now in if (sizes.wide) order else order.reversed()) {
                key(now) {
                    if (now == NotesDeskPart.List) {
                        Articles(desk, articles, sizes, over.layoutId(NotesDeskPart.List).then(silent))
                    } else if (desk.own) {
                        NotesOwnPage(desk, sizes, field, over.layoutId(NotesDeskPart.Own))
                    } else if (!flat) {
                        Keys(desk, articles[desk.article], sizes, view, writeKey, over.layoutId(NotesDeskPart.Keys))
                    }
                }
            }
            if (!flat) {
                SceneWindow(
                    stage,
                    Scene,
                    Modifier.layoutId(NotesDeskPart.Scene).testTag(MachineTag),
                    NotesCopy.MachineScene,
                    onEvent = { name, value ->
                        if (desk.writing && (name == "write" || name == "typed")) field.requestFocus()
                        desk.report(name, value)
                    },
                ) { HiddenPip(page, ToySection.Notes) }
            }
        },
        modifier.fillMaxWidth().testTag(DeskTag),
    ) { measurables, constraints ->
        val parts = measurables.associateBy { it.layoutId }
        val headline = parts.getValue(NotesDeskPart.Headline).measure(wide(sizes.column + sizes.headlineOut))
        val lead = parts.getValue(NotesDeskPart.Lead).measure(wide(sizes.leadRoom))
        val list = parts.getValue(NotesDeskPart.List).measure(wide(sizes.list))
        val keys = parts[NotesDeskPart.Keys]?.measure(wide(sizes.column))
        val own = parts[NotesDeskPart.Own]?.measure(wide(sizes.own))
        // While the visitor writes the keys are gone, but nothing below moves for that.
        if (keys != null) part.keys = inDp(keys.height)
        val at = sizes.place(inDp(headline.height), inDp(lead.height), inDp(list.height), part.keys, own?.let { inDp(it.height) })
        val window = parts[NotesDeskPart.Scene]?.measure(at.scene.fixed(this))
        val side = Rect(0f, 0f, sizes.left + sizes.column - 16f, at.keys.y + part.keys)
        val cover = parts[NotesDeskPart.Cover]?.measure(side.fixed(this))
        val ownTop = if (own == null || sizes.wide) at.own.y else sizes.ownTop(at, seen())
        part.view = { shown -> own?.let { sizes.writing(at, ownTop, inDp(it.height), shown) } }
        view.shown = seen()
        layout(constraints.maxWidth, px(at.height)) {
            put(headline, at.headline)
            put(lead, at.lead)
            if (cover != null) put(cover, Offset.Zero)
            // The keyboard finds only what has a place, and screen readers read in the order of these.
            if (own == null && sizes.wide) put(list, at.list)
            if (keys != null) put(keys, at.keys)
            if (own != null) put(own, Offset(at.own.x, ownTop))
            if (!sizes.wide) put(list, at.list)
            if (window != null) {
                put(window, at.scene.topLeft)
                view.part = sizes.line(at.scene)
                told.set("frame", sizes.frame)
            }
        }
    }
}

/** What the desk's layout knows for when the visitor writes. */
private class NotesWritingPart {
    /** How tall the keys were. */
    var keys = 0f

    /** What to have in view, given what of the browser window shows. */
    var view: (shown: ClosedFloatingPointRange<Float>) -> ClosedFloatingPointRange<Float>? = { null }
}

/** The articles. The one the machine has typed lies on the colour of its paper. Each opens on Medium. */
@Composable
private fun Articles(desk: NotesDeskState, articles: List<Entry>, sizes: NotesDeskSizes, modifier: Modifier) {
    val list = Modifier.semantics {
        contentDescription = NotesCopy.Articles
        collectionInfo = CollectionInfo(rowCount = articles.size, columnCount = 1)
    }
    Column(modifier.then(list)) {
        articles.forEachIndexed { i, article -> Article(desk, article, i, sizes) }
    }
}

@Composable
private fun Article(desk: NotesDeskState, article: Entry, index: Int, sizes: NotesDeskSizes) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    val measurer = rememberTextMeasurer()
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val keyboard = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    LaunchedEffect(desk, hovered) {
        if (!hovered) return@LaunchedEffect
        delay(110)
        desk.point(index)
    }
    LaunchedEffect(desk, focused, keyboard) { if (focused && keyboard) desk.point(index) }
    // Without the machine nothing is chosen. The first one keeps its colour.
    val on = !desk.own && index == desk.article
    val paper = sheetOf(Papers[index % Papers.size].second)
    val back = animateColorAsState(if (on) paper.ground else paper.ground.copy(alpha = 0f), timed(200))
    val name = type.lead.copy(ground.ink, sizes.article.sp, FontWeight.Bold, lineHeight = 1.16.em, letterSpacing = (-0.012).em)
    val small = type.body.copy(if (on) ground.ink else ground.soft, 15.sp)
    val date = remember(measurer, article, small.fontFamily) { measurer.ems(article.meta, small) * 15f }
    val room = sizes.list - sizes.listOut * 2 - if (sizes.narrow) 0f else date + 24f
    Layout(
        content = {
            ToyText(NotesCopy.title(article), name, balance = true, room = room)
            BasicText(article.meta, Modifier.outlined(words = true), small, softWrap = false)
        },
        Modifier
            .fillMaxWidth()
            .semantics { selected = on }
            .press(source, opens(article.url.orEmpty()))
            .focusRing(source, corner = 18.dp)
            .drawBehind { drawRoundRect(back.value, cornerRadius = CornerRadius(18.dp.toPx())) },
    ) { (title, day), constraints ->
        val words = title.measure(wide(room))
        val under = day.measure(Constraints())
        val top = sizes.rowTop
        // Beside the title it stands on the same line as that one's first.
        val at = if (sizes.narrow) {
            Offset(sizes.listOut, top + inDp(words.height) + 4f)
        } else {
            Offset(sizes.list - sizes.listOut - inDp(under.width), top + sizes.article * (0.58f + Middle) - 15f * (0.75f + Middle))
        }
        val height = max(top + inDp(words.height), at.y + 22.5f) + sizes.rowFoot
        layout(constraints.maxWidth, px(height)) {
            put(words, Offset(sizes.listOut, top))
            put(under, at)
        }
    }
}

/** What to have typed next, and the way to the article itself. */
@Composable
private fun Keys(
    desk: NotesDeskState,
    article: Entry,
    sizes: NotesDeskSizes,
    view: NotesInView,
    writeKey: FocusRequester,
    modifier: Modifier,
) {
    val sides = if (sizes.narrow) 12.dp else 22.dp
    // Beside the machine the page stays where it is, or the key would leave the mouse, and an article come under it.
    val printAnother = {
        desk.printAnother()
        if (!sizes.wide) view.show()
    }
    val print = @Composable { size: Modifier -> ToyKey(NotesCopy.PrintAnother, printAnother, size, NotesOrange, sides = sides) }
    val write = @Composable { size: Modifier ->
        ToyKey(NotesCopy.WriteYourOwn, desk::write, size.focusRequester(writeKey), NotesBlue, sides = sides)
    }
    val read = @Composable { size: Modifier ->
        val link = LocalToyType.current.body.copy(LocalGround.current.ink, fontWeight = FontWeight.Bold)
        ShelfLink(NotesCopy.ReadThis, article.url.orEmpty(), link, size.height(44.dp))
    }
    Box(modifier) {
        NotesSaidLine(desk.spoken)
        if (sizes.narrow) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    print(Modifier.weight(1f))
                    write(Modifier.weight(1f))
                }
                read(Modifier)
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                print(Modifier)
                write(Modifier)
                read(Modifier.padding(start = if (sizes.m.width > 1300f) 14.dp else 0.dp))
            }
        }
    }
}

/** What the keys of this chapter are made of. */
internal val NotesOrange = Plastic(Toy.Persimmon, Toy.Ink)
internal val NotesBlue = Plastic(Toy.Sky, Toy.Ink)

/** Read out, and not seen. */
@Composable
internal fun NotesSaidLine(line: String) = Spacer(
    Modifier.size(1.dp).semantics {
        text = AnnotatedString(line)
        liveRegion = LiveRegionMode.Polite
    },
)
