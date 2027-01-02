package com.devbot.potfolio.toys

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.devbot.potfolio.content.NotesCopy
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.panelBehind
import kotlin.math.roundToInt

private val Scene = "${ToySection.Notes.id}/duck"
private const val FieldTag = "toy-notes-practice"
private const val DuckTag = "toy-notes-duck"

/** Which of the [questions] the duck is asking. She knows no others. */
@Stable
internal class NotesDuckState(private val stage: Stage, private val questions: List<String>, private val say: (String) -> Unit) {
    var asking by mutableIntStateOf(0)
        private set

    /** What is read out. */
    var spoken by mutableStateOf("")
        private set
    private val told = Told(stage, Scene)
    private var through = false

    /** She squeaks, and asks the next one. */
    fun squeak() {
        stage.set(Scene, "poke", 1f)
        if (asking == questions.lastIndex && !through) {
            through = true
            say(NotesCopy.NoMoreQuestions)
        }
        asking = (asking + 1) % questions.size
        spoken = questions[asking]
        told.set("ask", asking.toFloat())
    }

    /** What [look] calls the key: it comes after the questions. */
    val key: Int get() = questions.size

    /** The visitor's mouse is on a question, or on the [key]. Null when it has left. */
    fun look(at: Int?) = told.set("look", (at ?: -1).toFloat())

    fun report(name: String) {
        if (name == "squeak") squeak()
    }

    /** Has her ask the first one again. The scene would remember longer than this does. */
    fun forget() = stage.set(Scene, "ask", 0f)
}

private enum class NotesDuckPart { Field, Corner, Cover, Title, Lead, Balloon, Question, Key, Scene }

/** How I work through a problem: three questions, and somebody to ask them. */
@Composable
internal fun NotesPractice(page: ToyPageState, portfolio: Portfolio) {
    val stage = page.stage
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val quirks = LocalQuirks.current
    val flat = stage.status(Scene) == SceneStatus.Off
    val sizes = remember(m, flat) { NotesDuckSizes(m, flat) }
    val practice = portfolio.practice
    val duck = remember(stage, practice) { NotesDuckState(stage, practice.questions) { quirks.say(it) } }
    val told = remember(stage) { Told(stage, Scene) }
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val question = type.h2.copy(Toy.White, sizes.question.sp, lineHeight = 1.02.em, letterSpacing = (-0.024).em)
    // How wide each question really is, for the balloon round it.
    val asked = remember(measurer, sizes, question, density) {
        practice.questions.map { measurer.lines(it, question, sizes.words * density.density, balance = true) }
    }
    val balloon = remember(sizes) { NotesBalloon() }
    DisposableEffect(duck) { onDispose(duck::forget) }

    if (!flat) ReadLast(FieldTag, last = DuckTag)
    val around = LocalGround.current.ground
    val field = sheetOf(Toy.Cobalt, Toy.White)
    CompositionLocalProvider(LocalGround provides field) {
        Layout(
            content = {
                val over = Modifier.zIndex(1f)
                // Drawn here, and in the ground under the window too, where the duck floats on it.
                Spacer(
                    Modifier
                        .layoutId(NotesDuckPart.Field)
                        .background(field.ground, RoundedCornerShape(m.lap))
                        .panelBehind(stage, Scene, "field", field.ground, m.lap)
                        .outlined(corner = m.lap),
                )
                if (!flat && !sizes.stacked) {
                    // Her shadow ends with the field, round corner and all.
                    Spacer(over.layoutId(NotesDuckPart.Corner).size(m.lap).drawBehind { drawPath(aroundCorner(), around) })
                    Spacer(over.layoutId(NotesDuckPart.Cover).pointerHoverIcon(PointerIcon.Default))
                }
                val title = type.h2.copy(Toy.White, sizes.title.sp, lineHeight = 0.95.em)
                ToyText(practice.title, title, over.layoutId(NotesDuckPart.Title), heading = true)
                val lead = type.lead.copy(Toy.White, sizes.lead.sp)
                ToyText(NotesCopy.practiceLead(practice), lead, over.layoutId(NotesDuckPart.Lead), room = sizes.leadRoom)
                if (!flat) BalloonShape(balloon, duck.asking, sizes, over.layoutId(NotesDuckPart.Balloon))
                practice.questions.forEachIndexed { i, words ->
                    val on = !flat && i == duck.asking
                    val ink = animateColorAsState(if (on) Toy.Ink else Toy.White, timed(220))
                    Question(
                        words,
                        asked[i],
                        ink::value,
                        over.layoutId(NotesDuckPart.Question).semantics { selected = on }.notesWatched { duck.look(if (it) i else null) },
                    )
                }
                if (!flat) Ask(duck, sizes, over.layoutId(NotesDuckPart.Key))
                if (!flat) {
                    SceneWindow(
                        stage,
                        Scene,
                        Modifier.layoutId(NotesDuckPart.Scene).testTag(DuckTag),
                        NotesCopy.DuckScene,
                        onEvent = { name, _ -> duck.report(name) },
                    )
                }
            },
            Modifier.fillMaxWidth().testTag(FieldTag),
        ) { measurables, constraints ->
            val parts = measurables.groupBy { it.layoutId }
            val title = parts.getValue(NotesDuckPart.Title).first().measure(wide(sizes.titleRoom))
            val lead = parts.getValue(NotesDuckPart.Lead).first().measure(wide(sizes.leadRoom))
            val questions = parts.getValue(NotesDuckPart.Question).map { it.measure(wide(sizes.words)) }
            val key = parts[NotesDuckPart.Key]?.first()?.measure(wide(sizes.words))
            val at = sizes.place(inDp(title.height), inDp(lead.height), questions.map { inDp(it.height) }, key?.let { inDp(it.height) } ?: 0f)
            val field = parts.getValue(NotesDuckPart.Field).first().measure(Rect(0f, 0f, m.width, at.height).fixed(this))
            val scene = parts[NotesDuckPart.Scene]?.first()?.measure(at.scene.fixed(this))
            val round = parts[NotesDuckPart.Balloon]?.first()?.measure(Rect(0f, 0f, m.width, at.height).fixed(this))
            val side = Rect(0f, 0f, sizes.left + sizes.words, at.height)
            val corner = parts[NotesDuckPart.Corner]?.first()?.measure(Constraints())
            val cover = parts[NotesDuckPart.Cover]?.first()?.measure(side.fixed(this))
            val wides = asked.map { set -> inDp(set.lines.maxOf { it.size.width }) }
            val balloons = at.questions.mapIndexed { i, place -> sizes.balloon(place, wides[i], inDp(questions[i].height)) }
            balloon.places = balloons
            layout(constraints.maxWidth, px(sizes.above + at.height)) {
                val top = Offset(0f, sizes.above)
                put(field, top)
                if (cover != null) put(cover, top)
                put(title, top + at.title)
                put(lead, top + at.lead)
                if (round != null) put(round, top)
                questions.forEachIndexed { i, words -> put(words, top + at.questions[i]) }
                if (key != null) put(key, top + at.key)
                if (scene != null) {
                    put(scene, top + at.scene.topLeft)
                    val read = listOf(
                        Rect(at.title, Size(sizes.titleRoom, inDp(title.height))),
                        Rect(at.lead, Size(inDp(lead.width), inDp(lead.height))),
                    ) + balloons
                    sizes.tell(told, at, read)
                    if (corner != null) put(corner, top + Offset(m.width, at.height) - Offset(m.lap.value, m.lap.value))
                }
            }
        }
    }
}

/** What of a square is outside the round corner at its lower right, whose middle is its upper left. */
private fun DrawScope.aroundCorner() = Path().apply {
    moveTo(size.width, 0f)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    arcTo(Rect(Offset.Zero, size.width), startAngleDegrees = 90f, sweepAngleDegrees = -90f, forceMoveTo = false)
    close()
}

/** A question, broken into [lines], in a color that changes as the balloon comes and goes. */
@Composable
private fun Question(words: String, lines: ToyLines, color: () -> Color, modifier: Modifier) {
    val place = LocalReadersPlace.current
    Spacer(
        modifier
            .semantics { text = AnnotatedString(words) }
            .outlined(words = true)
            .seenBy(place, words)
            .layout { measurable, constraints ->
                val height = (lines.pitch * lines.lines.size).roundToInt()
                val box = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
                layout(box.width, height) { box.place(0, 0) }
            }
            .drawBehind { draw(lines, color()) },
    )
}

/** Says whether the mouse is on this element. */
internal fun Modifier.notesWatched(on: (Boolean) -> Unit): Modifier = pointerInput(on) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            if (event.changes.firstOrNull()?.type != PointerType.Mouse) continue
            when (event.type) {
                PointerEventType.Enter -> on(true)
                PointerEventType.Exit -> on(false)
            }
        }
    }
}

@Composable
private fun Ask(duck: NotesDuckState, sizes: NotesDuckSizes, modifier: Modifier) = Box(modifier) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        val key = Modifier.notesWatched { duck.look(if (it) duck.key else null) }
        ToyKey(NotesCopy.Explain, duck::squeak, key, Plastic(Toy.Butter, Toy.Ink))
        BasicText(NotesCopy.OnlyThese, Modifier.raised().outlined(words = true), LocalToyType.current.body.copy(Toy.White), softWrap = false)
    }
    NotesSaidLine(duck.spoken)
}

/* ---- The balloon ----------------------------------------------------------------------- */

/** Where the balloon goes round each question, once they have been laid out. It is new for every size of the window. */
@Stable
private class NotesBalloon {
    var places by mutableStateOf<List<Rect>?>(null)

    /** Where it is, once it has gone from one question to another. */
    var moving by mutableStateOf<Animatable<Rect, AnimationVector4D>?>(null)

    suspend fun go(to: Int, how: AnimationSpec<Rect>) {
        val all = places ?: return
        val from = moving ?: Animatable(all[(to + all.size - 1) % all.size], Rect.VectorConverter).also { moving = it }
        from.animateTo(all[to], how)
        moving = null
    }
}

private val BalloonEase = CubicBezierEasing(0.3f, 1.45f, 0.45f, 1f)

/** White, with a tail that points at the duck: to the right of it, or above. */
@Composable
private fun BalloonShape(balloon: NotesBalloon, asking: Int, sizes: NotesDuckSizes, modifier: Modifier) {
    val spec = timed<Rect>(500, BalloonEase)
    val white = lit(Toy.White, Night.on(Toy.Cobalt))
    var last by remember { mutableIntStateOf(asking) }
    LaunchedEffect(balloon, asking) {
        val next = asking != last
        last = asking
        if (next) balloon.go(asking, spec)
    }
    Spacer(
        modifier.drawWithCache {
            val tail = tail(sizes.tail.dp.toPx(), up = sizes.stacked)
            onDrawBehind {
                // Until the effect above has started, it is still round the one before.
                val at = balloon.moving?.value ?: balloon.places?.get(last) ?: return@onDrawBehind
                val box = Rect(at.topLeft * density, at.size * density)
                drawRoundRect(white, box.topLeft, box.size, CornerRadius(sizes.round.dp.toPx()))
                val into = 3.dp.toPx()
                val foot = if (sizes.stacked) Offset(box.left + box.width * 0.62f, box.top + into) else Offset(box.right - into, box.center.y)
                translate(foot.x, foot.y) { drawPath(tail, white) }
            }
        },
    )
}

/** The tail, [wide] pixels long, from the middle of its foot at 0, 0: to the right, or [up] with its tip leaning to the right. */
private fun tail(wide: Float, up: Boolean): Path {
    val unit = wide / 44f
    fun at(x: Float, y: Float) = if (up) Offset(y, -x) * unit else Offset(x, y - 20f) * unit
    return Path().apply {
        fun curve(a: Offset, b: Offset, to: Offset) = cubicTo(a.x, a.y, b.x, b.y, to.x, to.y)
        at(0f, 2f).let { moveTo(it.x, it.y) }
        curve(at(15f, 7f), at(31f, 8f), at(44f, 3f))
        curve(at(35f, 19f), at(19f, 33f), at(0f, 37f))
        close()
    }
}
