package com.devbot.potfolio.toys

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.devbot.potfolio.content.Milestone
import com.devbot.potfolio.content.NotesCopy
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.content.Upstream
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.panelBehind
import com.devbot.potfolio.stage.scenePointer
import com.devbot.potfolio.stage.stageWindow
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.imageResource
import potfolio.shared.generated.resources.Res
import potfolio.shared.generated.resources.notes_worn
import potfolio.shared.generated.resources.notes_worn_small

private val Scene = "${ToySection.Notes.id}/stamp"
private const val CardTag = "toy-notes-card"
private const val StampTag = "toy-notes-stamp"

/** Words on the sky blue card. */
private val OnSky = Color(0xFF24344B)
private val IssueInk = Color(0xFF6A6E75)
private val InkByNight = Color(0xFF8EA2FF)

/** The big stamp on the card, and the visitor's small one. Pressed before the scene is there, they come down once it is. */
@Stable
internal class NotesStampState(private val stage: Stage) {
    /** The big one is on its way. */
    var busy by mutableStateOf(false)
        private set
    private val early = mutableListOf<String>()

    fun thump() = press("thump")

    /** Has the small one pick a spot. */
    fun dab() = press("dab")

    private fun press(what: String) {
        when (stage.status(Scene)) {
            SceneStatus.Ready -> stage.set(Scene, what, 1f)
            // Once is enough for the big one, which comes down by itself the first time.
            SceneStatus.Loading -> if (what == "dab") early += what
            SceneStatus.Off -> Unit
        }
    }

    fun sceneIs(status: SceneStatus) {
        if (status == SceneStatus.Ready) for (what in early) stage.set(Scene, what, 1f)
        if (status != SceneStatus.Loading) early.clear()
    }

    fun report(name: String, value: String) {
        if (name == "busy") busy = value == "1"
    }

    /** Has the card as it was before anybody saw it. */
    fun forget() {
        stage.set(Scene, "stamped", "")
        stage.set(Scene, "marks", "")
    }
}

private enum class NotesSourcePart { Title, Lead, Card, Cover, Words, Ink, Scene, Rows }

/**
 * What I sent to other people's projects, under the [desk], which is so tall. */
@Composable
internal fun NotesSource(page: ToyPageState, portfolio: Portfolio, desk: () -> Float) {
    val stage = page.stage
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val ground = LocalGround.current
    val status = stage.status(Scene)
    val flat = status == SceneStatus.Off
    val sizes = remember(m, flat) { NotesSourceSizes(m, flat) }
    val stamp = remember(stage) { NotesStampState(stage) }
    val told = remember(stage) { Told(stage, Scene) }
    val scope = rememberCoroutineScope()
    val view = remember(page, scope) { NotesInView(page, scope, above = desk) }
    val rows = remember(portfolio) { NotesCopy.upstream(portfolio.openSource, onCard = portfolio.firstPr) }
    var swing by remember { mutableFloatStateOf(0f) }
    var aside by remember { mutableFloatStateOf(0f) }
    var free by remember { mutableStateOf(0f..0f) }
    LaunchedEffect(stamp, status) { stamp.sceneIs(status) }
    DisposableEffect(stamp) { onDispose(stamp::forget) }

    val sky = sheetOf(Toy.Sky, ground.ink, OnSky)
    if (!flat) ReadLast(CardTag, last = StampTag)
    Layout(
        content = {
            val over = Modifier.zIndex(1f)
            val title = type.h2.copy(ground.ink, sizes.title.sp, lineHeight = 0.95.em)
            ToyText(NotesCopy.OpenSource, title, over.layoutId(NotesSourcePart.Title), heading = true)
            val lead = type.lead.copy(ground.ink)
            val leadRoom = sizes.leadRoom(type.lead.fontSize.value)
            ToyText(NotesCopy.OpenSourceLead, lead, over.layoutId(NotesSourcePart.Lead), balance = true, room = leadRoom)
            // Drawn here, and in the ground under the window too, where the stamp stands on it.
            Spacer(
                Modifier
                    .layoutId(NotesSourcePart.Card)
                    .background(sky.ground, RoundedCornerShape(sizes.corner.dp))
                    .panelBehind(stage, Scene, "card", sky.ground, sizes.corner.dp)
                    .outlined(corner = sizes.corner.dp),
            )
            if (!flat) Spacer(over.layoutId(NotesSourcePart.Cover).pointerHoverIcon(PointerIcon.Default))
            // Its rings stay as they are by day, when the card has no ground of its own.
            CompositionLocalProvider(LocalGround provides if (LocalNight.current) sky else ground) {
                CardWords(portfolio.firstPr, sizes, stamp, view, { free }, over.layoutId(NotesSourcePart.Words))
            }
            if (flat) {
                NotesInk(NotesMark.Merged, NotesCopy.Merged, lit(Toy.Cobalt, InkByNight), Modifier.layoutId(NotesSourcePart.Ink), turn = { -8f })
            } else {
                Spacer(Modifier.layoutId(NotesSourcePart.Ink))
                StampWindow(stage, stamp, above = { swing }, aside = { aside }, Modifier.layoutId(NotesSourcePart.Scene).testTag(StampTag))
            }
            Column(over.layoutId(NotesSourcePart.Rows).semantics { collectionInfo = CollectionInfo(rows.size, 1) }) {
                Rows(rows, m)
            }
        },
        Modifier.fillMaxWidth().testTag(CardTag),
    ) { measurables, constraints ->
        val parts = measurables.associateBy { it.layoutId }
        val title = parts.getValue(NotesSourcePart.Title).measure(wide(sizes.room))
        val lead = parts.getValue(NotesSourcePart.Lead).measure(wide(sizes.leadRoom(type.lead.fontSize.value)))
        val words = parts.getValue(NotesSourcePart.Words).measure(wide(sizes.words))
        val list = parts.getValue(NotesSourcePart.Rows).measure(wide(sizes.room))
        val at = sizes.place(inDp(words.height))
        val top = sizes.above + inDp(title.height) + 16f + inDp(lead.height) + sizes.cardTop
        swing = -at.scene.top
        aside = at.aside
        val box = Offset(sizes.left, top)
        val card = parts.getValue(NotesSourcePart.Card).measure(at.card.fixed(this))
        val ink = parts.getValue(NotesSourcePart.Ink).measure(at.ink.fixed(this))
        val scene = parts[NotesSourcePart.Scene]?.measure(at.scene.fixed(this))
        // A little more than the words, so that no stamp comes down on their edge.
        val written = Rect(at.words, Size(sizes.words, inDp(words.height)))
        val cover = parts[NotesSourcePart.Cover]?.measure(written.inflate(8f).fixed(this))
        val under = top + at.card.height + m.fluid(16f, 2f, 30f)
        layout(constraints.maxWidth, px(under) + list.height) {
            put(title, Offset(sizes.left, sizes.above))
            put(lead, Offset(sizes.left, sizes.above + inDp(title.height) + 16f))
            put(card, box)
            put(ink, box + at.ink.topLeft)
            if (cover != null) put(cover, box + written.inflate(8f).topLeft)
            put(words, box + at.words)
            put(list, Offset(sizes.left, under))
            if (scene != null) {
                put(scene, box + at.scene.topLeft)
                sizes.tell(told, at, written)
                view.shown = notesShown(m.height)
                view.part = top + at.ink.top - 40f..top + at.ink.bottom + 20f
                free = if (sizes.stacked) top + at.ink.top..top + at.card.height + 10f else top + at.card.height * 0.08f..top + at.card.height * 0.92f
            }
        }
    }
}

/**
 * The window onto the stamp, which swings high over the card. What it passes there is the typewriter's desk, so the pointer is its
 * own only from 30 dp over the card down, [above] being how much of the window is over that. What it has at its left, [aside], is
 * only room for the visitor's marks.
 */
@Composable
private fun StampWindow(stage: Stage, stamp: NotesStampState, above: () -> Float, aside: () -> Float, modifier: Modifier) {
    var cursor by remember { mutableStateOf("default") }
    DisposableEffect(stage, stamp) {
        onDispose(stage.listen(Scene) { name, value -> if (name == "cursor") cursor = value else stamp.report(name, value) })
    }
    Box(modifier.graphicsLayer().stageWindow(stage, Scene)) {
        Spacer(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    val left = aside().dp.toPx()
                    val top = (above() - 30f).dp.toPx()
                    clip = true
                    shape = GenericShape { all, _ -> addRect(Rect(left, top, all.width, all.height)) }
                }
                .pointerHoverIcon(PointerIcon(cursor))
                .scenePointer(stage, Scene),
        )
        SceneLabel(NotesCopy.StampScene)
    }
}

/** The first pull request that was merged, with the key that stamps it. The visitor's own stamps go to the [free] part of its card. */
@Composable
private fun CardWords(
    pr: Milestone,
    sizes: NotesSourceSizes,
    stamp: NotesStampState,
    view: NotesInView,
    free: () -> ClosedFloatingPointRange<Float>,
    modifier: Modifier,
) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    Column(modifier) {
        val project = type.h2.copy(ground.ink, sizes.project.sp, lineHeight = 0.95.em)
        ToyText(NotesCopy.project(pr), project, heading = true, balance = true, room = sizes.words)
        ToyText(pr.body, type.lead.copy(lit(OnSky, ground.soft)), Modifier.padding(top = 18.dp), room = sizes.words)
        FlowRow(
            Modifier.padding(top = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ToyKey(NotesCopy.seePr(pr), opens(pr.url.orEmpty()), plastic = Plastic(Toy.Cobalt, Toy.White))
            if (!sizes.flat) {
                val state = if (stamp.busy) KeyState.Busy else KeyState.Up
                ToyKey(NotesCopy.StampAgain, { view.then(act = stamp::thump) }, plastic = Plastic.White, state = state)
            }
        }
        if (!sizes.flat) {
            LinkedText(
                NotesCopy.Hint,
                NotesCopy.PickSpot,
                type.body.copy(lit(OnSky, ground.soft)),
                { view.then(free(), stamp::dab) },
                Modifier.padding(top = 26.dp),
                room = minOf(sizes.words, type.body.fontSize.value * 25f),
            )
        }
        Spacer(Modifier.semantics { text = AnnotatedString(NotesCopy.MergedPr) })
    }
}

/* ---- What else went upstream ----------------------------------------------------------- */

@Composable
private fun Rows(rows: List<Upstream>, m: ToyMetrics) {
    val measurer = rememberTextMeasurer()
    val style = LocalToyType.current.body.copy(fontWeight = FontWeight.Bold)
    val wide = remember(measurer, rows, style) { rows.map { measurer.ems(it.label, style) * style.fontSize.value + 30f } }
    rows.forEachIndexed { i, row ->
        // Beside each other, their numbers all start at the same place.
        val sizes = remember(m, wide) { NotesRowSizes(m, if (m.width > 860f) wide.max() else wide[i]) }
        UpstreamRow(row, sizes, lean = if (i % 2 == 0) -5f else 3f, last = i == rows.lastIndex)
    }
}

private val MarkSpring = CubicBezierEasing(0.3f, 1.6f, 0.5f, 1f)

/** One of them, all of it a link: its mark, which project, what it is about, and its number. */
@Composable
private fun UpstreamRow(row: Upstream, sizes: NotesRowSizes, lean: Float, last: Boolean) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val turn = animateFloatAsState(if (hovered) -9f else lean, timed(250, MarkSpring))
    val grown = animateFloatAsState(if (hovered) 1.09f else 1f, timed(250, MarkSpring))
    val away = animateFloatAsState(if (hovered) 3f else 0f, timed(200))
    val name = type.h2.copy(ground.ink, sizes.name.sp, lineHeight = 1.08.em, letterSpacing = (-0.02).em)
    val about = type.body.copy(ground.soft, sizes.about.sp, lineHeight = 1.3.em)
    val number = type.body.copy(ground.ink, fontWeight = FontWeight.Bold)
    val cut = if (row.state == Upstream.State.Merged) NotesMark.Merged else NotesMark.Small
    val markTall = sizes.mark.width * cut.tall / cut.wide
    Layout(
        content = {
            val mark = Modifier.size(sizes.mark.width.dp, markTall.dp).semantics { text = AnnotatedString(row.state.spoken) }
            NotesInk(cut, row.state.mark, if (row.state == Upstream.State.Issue) lit(IssueInk, Night.Faint) else lit(Toy.Cobalt, InkByNight), mark, turn::value, grown::value)
            Underlined(row.project, name, sizes.nameRoom, hovered)
            ToyText(row.about, about, balance = true, room = sizes.aboutRoom)
            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BasicText(row.label, Modifier.raised().outlined(words = true), number, softWrap = false)
                Spacer(Modifier.size(22.dp).drawBehind { arrow(ground.ink, away.value.dp.toPx()) })
            }
        },
        Modifier
            .fillMaxWidth()
            .press(source, opens(row.url))
            .focusRing(source, corner = 8.dp)
            .drawBehind {
                val line = 2.dp.toPx()
                if (!last) drawRect(ground.ink.copy(alpha = 0.13f), Offset(0f, size.height - line), Size(size.width, line))
            },
    ) { (mark, title, what, link), constraints ->
        val words = title.measure(wide(sizes.nameRoom))
        val under = what.measure(wide(sizes.aboutRoom))
        val end = link.measure(wide(sizes.numberRoom))
        val at = sizes.place(inDp(words.height), inDp(under.height), inDp(end.height))
        val stamped = mark.measure(Constraints())
        layout(constraints.maxWidth, px(at.height + if (last) 0f else 2f)) {
            put(stamped, at.mark + Offset(0f, (sizes.mark.height - markTall) / 2))
            put(words, at.name)
            put(under, at.about)
            put(end, at.number)
        }
    }
}

/** An arrow up and away, [by] so many pixels further than it stands. It is 24 units wide, as the design's icons are. */
private fun DrawScope.arrow(color: Color, by: Float) {
    val unit = size.width / 24f
    fun at(x: Float, y: Float) = Offset(x * unit + by, y * unit - by)
    val line = Path().apply {
        for ((from, to) in listOf(at(7f, 17f) to at(17f, 7f), at(8.5f, 7f) to at(17f, 7f))) {
            moveTo(from.x, from.y)
            lineTo(to.x, to.y)
        }
        at(17f, 15.5f).let { lineTo(it.x, it.y) }
    }
    drawPath(line, color, style = Stroke(2.6f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Words as [ToyText] balances them, with a thick line under each of theirs while they are [on]. */
@Composable
private fun Underlined(words: String, style: TextStyle, room: Float, on: Boolean) {
    val measurer = rememberTextMeasurer()
    val lines = remember(measurer, words, style, room) { measurer.linesIn(words, style, room) }
    Box(
        Modifier.drawBehind {
            if (!on) return@drawBehind
            val base = style.fontSize.toPx() * (style.lineHeight.value / 2 + WideMiddle)
            lines.lines.forEachIndexed { i, line ->
                drawRect(style.color, Offset(0f, lines.pitch * i + base + 5.dp.toPx()), Size(line.size.width.toFloat(), 3.dp.toPx()))
            }
        },
    ) { ToyText(words, style, balance = true, room = room) }
}

private fun TextMeasurer.linesIn(text: String, style: TextStyle, room: Float): ToyLines {
    val density = measure("0", style).layoutInput.density.density
    return lines(text, style, room * density, balance = true)
}

/** From the middle of a line in the wide face down to its baseline, in letter heights. */
private const val WideMiddle = 0.35f

/* ---- Ink ------------------------------------------------------------------------------- */

/**
 * The shape of a stamped mark on a sheet [wide] by [tall]: two frames or one, and a word that is made [word] wide. The stamp's
 * scene prints them with the same numbers: inked() in scenes/notes.js.
 */
internal enum class NotesMark(
    val wide: Float,
    val tall: Float,
    val base: Float,
    val letter: Float,
    val word: Float,
    val frames: List<NotesInkFrame>,
) {
    Merged(760f, 230f, 160.7f, 128.8f, 617.4f, listOf(NotesInkFrame(13.8f, 732.4f, 202.4f, 36.8f, 17.2f), NotesInkFrame(38f, 684.1f, 154.1f, 19.6f, 5.1f))),
    Small(300f, 112f, 78.3f, 62.7f, 230.6f, listOf(NotesInkFrame(6.7f, 286.6f, 98.6f, 17.9f, 8.4f))),
}

/** A line round a mark, [inset] from its corner. */
internal class NotesInkFrame(val inset: Float, val wide: Float, val tall: Float, val corner: Float, val line: Float)

/** [word] as a rubber stamp leaves it: worn, and [turn]ed so many degrees. */
@Composable
internal fun NotesInk(
    cut: NotesMark,
    word: String,
    color: Color,
    modifier: Modifier,
    turn: () -> Float,
    grown: () -> Float = { 1f },
) {
    val worn = imageResource(if (cut == NotesMark.Merged) Res.drawable.notes_worn else Res.drawable.notes_worn_small)
    val measurer = rememberTextMeasurer()
    val style = LocalToyType.current.h2.copy(color, 100.sp, letterSpacing = 0.em)
    val set = remember(measurer, word, style) { measurer.measure(word, style, softWrap = false) }
    Spacer(
        modifier
            .graphicsLayer {
                rotationZ = turn()
                scaleX = grown()
                scaleY = grown()
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawBehind {
                val unit = size.width / cut.wide
                for (frame in cut.frames) {
                    drawRoundRect(
                        color,
                        Offset(frame.inset, frame.inset) * unit,
                        Size(frame.wide, frame.tall) * unit,
                        CornerRadius(frame.corner * unit),
                        Stroke(frame.line * unit),
                    )
                }
                // Set at any size, then made as wide and as tall as the mark has it.
                val across = cut.word * unit / set.getHorizontalPosition(word.length, usePrimaryDirection = true)
                val up = cut.letter * unit / 100.sp.toPx()
                val left = (cut.wide - cut.word) / 2 * unit
                scale(across, up, Offset(left, cut.base * unit)) {
                    drawText(set, topLeft = Offset(left, cut.base * unit - set.firstBaseline))
                }
                wear(worn)
            },
    )
}

/** Takes the ink off where [worn] is clear. That is nowhere until it has been loaded. */
private fun DrawScope.wear(worn: ImageBitmap) {
    if (worn.width <= 1) return
    drawImage(
        worn,
        IntOffset.Zero,
        IntSize(worn.width, worn.height),
        IntOffset.Zero,
        IntSize(size.width.roundToInt(), size.height.roundToInt()),
        blendMode = BlendMode.DstIn,
    )
}
