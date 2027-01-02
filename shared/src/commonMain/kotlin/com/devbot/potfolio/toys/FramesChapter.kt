package com.devbot.potfolio.toys

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.devbot.potfolio.content.FrameRun
import com.devbot.potfolio.content.FramesCopy
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.content.PerfFigure
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.Principle
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.WordsBehind
import com.devbot.potfolio.stage.evenLeading
import kotlin.math.roundToInt

private val Scene = ToySection.Frames.id
private val TapeScene = "$Scene/tape"

/** Where the belt starts: with a late bar and the snail in the middle of the picture. scenes/frames.js starts there, at `pos`. */
private const val FirstSlot = 34

/**
 * Frame times as a machine: a belt runs out from under a phone with a bar for each frame, a snail rides the late ones, and the
 * visitor stops it, moves it and has both versions of an animation on it. Then the measured numbers, and two principles that
 * prove themselves.
 */
@Composable
internal fun FramesChapter(page: ToyPageState, portfolio: Portfolio) {
    val m = LocalToyMetrics.current
    val flat = page.stage.status(Scene) == SceneStatus.Off
    val sizes = remember(m, flat) { FramesSizes(m, flat) }
    ToyChapter(page, ToySection.Frames) {
        Column(Modifier.fillMaxWidth().padding(bottom = sizes.foot.dp + m.lap)) {
            // The first principle is the title; the other two have their own places further down.
            FirstScreen(page, portfolio.perf, portfolio.principles[1], sizes)
            Box(Modifier.fillMaxWidth()) {
                Wrap {
                    Numbers(portfolio, sizes)
                    Creed(page.stage, portfolio.principles[0], portfolio.principles[2], sizes)
                }
            }
        }
    }
}

/** Passes on to [scene] what is pressed. The last thing pressed before the scene was there counts once it is. */
internal class FramesPresses(private val stage: Stage, private val scene: String) {
    private var early: Pair<String, String>? = null

    fun send(name: String, value: String) {
        if (stage.status(scene) == SceneStatus.Ready) stage.set(scene, name, value) else early = name to value
    }

    fun sceneIsThere() {
        early?.let { (name, value) -> stage.set(scene, name, value) }
        early = null
    }
}

/** [FramesPresses] for [scene], told by itself when the scene is there. */
@Composable
private fun rememberPresses(stage: Stage, scene: String): FramesPresses {
    val presses = remember(stage, scene) { FramesPresses(stage, scene) }
    val status = stage.status(scene)
    LaunchedEffect(presses, status) { if (status == SceneStatus.Ready) presses.sceneIsThere() }
    return presses
}

/** What the belt is up to. The scene runs it and tells; the page passes on what the visitor does. */
@Stable
internal class FramesState(private val stage: Stage, private val presses: FramesPresses, reduced: Boolean) {
    var run by mutableStateOf(FrameRun.Before)
        private set
    var playing by mutableStateOf(!reduced)
        private set

    /** The slot the phone and the drum are at. It changes a few times a second while the belt runs, and is all that does. */
    var slot by mutableIntStateOf(FirstSlot)
        private set

    /** The slot screen readers are told of. While the belt runs it is where the belt last stood, or they would never be done. */
    var heard by mutableIntStateOf(FirstSlot)
        private set

    /** The time shown while the belt stands: of the frame on the phone, or of the bar that was picked. Null while it moves. */
    var stands by mutableStateOf<Float?>(null)
        private set

    /** What the snail is saying. */
    var said by mutableStateOf("")
        private set

    /** Puts [run] on the belt. The scene goes by it from the start, so it need not be there yet. */
    fun pick(run: FrameRun) {
        if (run == this.run) return
        this.run = run
        stage.set(Scene, "lane", run.id)
    }

    /** "play", "step" or "poke". */
    fun press(key: String) = presses.send("press", key)

    fun scrub(to: Int) {
        slot = to
        heard = to
        presses.send("scrub", to.toString())
    }

    /** Someone wants to know where the belt is now. */
    fun hear() {
        heard = slot
    }

    /** Has the belt start afresh. The stage would remember it longer than this does. */
    fun forget() {
        stage.set(Scene, "lane", FrameRun.Before.id)
        stage.set(Scene, "kept", "")
    }

    fun report(name: String, value: String) {
        when (name) {
            // The scene tells them one by one, and only what is new: two frames may well have taken the same time.
            "slot" -> value.toIntOrNull()?.let {
                slot = it
                if (stands != null) hear()
            }
            "playing" -> playing = value == "1"
            "stands" -> {
                stands = value.toFloatOrNull()
                if (stands != null) hear()
            }
            "said" -> said = value
        }
    }
}

private enum class FramesPart { Title, Belt, Label, Deck, Read, How, Pip }

/** The machine with the title and the controls, and the words on how to read it. */
@Composable
private fun FirstScreen(page: ToyPageState, perf: PerfFigure, principle: Principle, sizes: FramesSizes) {
    val stage = page.stage
    val flat = sizes.flat
    val reduced = LocalReducedMotion.current
    val screen = LocalDensity.current
    val presses = rememberPresses(stage, Scene)
    val belt = remember(presses) { FramesState(stage, presses, reduced) }
    val told = remember(stage) { Told(stage, Scene) }
    // Before the scene is asked for, which happens as soon as its window has a place.
    remember(told) {
        for (run in FrameRun.entries) {
            told.set("run-${run.id}", run.ms.joinToString(","))
            told.set("snail-${run.id}", FramesCopy.snail(run).joinToString("\n"))
        }
        told.set("signs", FramesCopy.Signs.map { (name, words) -> "$name=$words" }.joinToString("\n"))
    }
    // Should the page ever be put up anew, it starts from the beginning, and so must the belt.
    DisposableEffect(belt) { onDispose(belt::forget) }

    val style = LocalToyType.current.h2.copy(fontSize = sizes.title.sp, letterSpacing = (-0.034).em)
    val measurer = rememberTextMeasurer()
    val letters = remember(measurer, style, sizes, screen) {
        measurer.letters(perf.title, style, sizes.titleRoom * screen.density, balance = false)
    }
    val machine = remember(letters, sizes) { FramesMachine(sizes, letters.ink(screen)) }

    // In a low window the floor the snail jumps down to is under the window's foot, and what happens there can't be seen.
    fun showFloor() {
        val low = page.topOf(ToySection.Frames) + screen.px(machine.lowest)
        if (machine.lowest > 0f && page.scroll.value < low) page.glideTo(low, millis = 700)
    }

    @Composable
    fun Title(modifier: Modifier) = HoppingTitle(perf.title, letters, sizes.titleRoom, modifier)
    Layout(
        content = {
            if (flat || !sizes.wide) Title(Modifier.layoutId(FramesPart.Title))
            if (!flat) {
                SceneWindow(stage, Scene, Modifier.layoutId(FramesPart.Belt).zIndex(-1f), onEvent = belt::report) {
                    // In the window, so that the camera goes on following the mouse over it.
                    if (sizes.wide) Title(Modifier.offset(sizes.titleAt.x.dp, sizes.titleAt.y.dp))
                }
                // Not the window's own label: on a wide page the title is in the window too, and a screen reader reads that first.
                Box(Modifier.layoutId(FramesPart.Label)) {
                    SceneLabel(FramesCopy.Scene)
                    Spacer(
                        Modifier.size(1.dp).semantics {
                            liveRegion = LiveRegionMode.Polite
                            text = AnnotatedString(belt.said)
                        },
                    )
                }
            }
            val deck = Modifier.layoutId(FramesPart.Deck)
            if (flat) Graphs(perf, sizes, deck) else Deck(belt, perf, sizes, ::showFloor, deck)
            Read(principle, sizes, Modifier.layoutId(FramesPart.Read))
            HowTo(sizes, Modifier.layoutId(FramesPart.How))
            if (!flat) Box(Modifier.layoutId(FramesPart.Pip)) { HiddenPip(page, ToySection.Frames) }
        },
    ) { measurables, constraints ->
        val parts = measurables.associateBy { it.layoutId }
        val title = parts[FramesPart.Title]?.measure(constraints.copy(minWidth = 0))
        val deck = parts.getValue(FramesPart.Deck).measure(wide(sizes.deck))
        val read = parts.getValue(FramesPart.Read).measure(wide(sizes.leadRoom))
        val how = parts.getValue(FramesPart.How).measure(wide(sizes.howRoom))
        val at = sizes.first(letters.height / density, inDp(deck.height), inDp(read.height), inDp(how.height))
        val window = at.belt.fixed(this)
        val over = listOf(FramesPart.Belt, FramesPart.Label, FramesPart.Pip).mapNotNull { parts[it]?.measure(window) }
        layout(constraints.maxWidth, px(at.height)) {
            if (title != null) put(title, at.title)
            for (part in over) put(part, at.belt.topLeft)
            put(deck, at.deck.topLeft)
            put(read, at.read)
            put(how, at.how)
            if (!flat) machine.at(at).forEach { (name, value) -> told.set(name, value) }
        }
    }
}

/** What the scene is told about where things are. Worked out once for each window, as it takes some looking for. */
internal class FramesMachine(private val sizes: FramesSizes, private val ink: List<Rect>) {
    private var places: FramesFirst? = null
    private var told = emptyMap<String, String>()

    /** How far down the chapter the page must be for the snail's place in After to show. */
    val lowest: Float get() = places?.takeIf { sizes.wide }?.lowest(sizes.m.height) ?: 0f

    fun at(places: FramesFirst): Map<String, String> {
        if (places.belt == this.places?.belt && places.deck == this.places?.deck) return told
        this.places = places
        val from = places.belt.topLeft
        val words = ink.map { it.translate(places.title - from) }
        val controls = places.deck.translate(-from)
        val view = places.view(sizes, ink)
        val (snail, pip) = view.floorSpots(controls)
        fun spot(at: Offset, size: Float) = listOf(at.x, at.y, size).joinToString(",") { fixed(it, 2) }
        told = mapOf(
            "view" to view.told(FramesView.longestRide(view, words)),
            "spots" to spot(snail, view.pose.onFloor) + " " + spot(pip, view.pose.pipSize),
            "words" to places(words),
            "deck" to places(listOf(controls)),
        )
        return told
    }
}

private val SkySide = Color(0xFF86A5C4)
private val ButterSide = Color(0xFFB78400)
private val PersimmonSide = Color(0xFFA8321A)
private val KeyCap = Color(0xFF3B3F4A)
private val DarkKey = Plastic(KeyCap, Toy.White, Color(0xFF1F2127))
private val LaneKey = Plastic(KeyCap, Toy.White, Color(0xFF1B1D22))
private val LateLane = Plastic(Toy.Persimmon, Toy.Ink, PersimmonSide)
private val TimelyLane = Plastic(Toy.Sky, Toy.Ink, Color(0xFF7C98B5))

/** What the tray and the graph lie in: a shade lighter than the floor, or as dark as it where they are on a card. */
@Composable
private fun wellOf(sizes: FramesSizes): Color =
    if (sizes.flat || (sizes.wide && !sizes.card)) lit(Color(0xFF2B2E36), Color(0xFF26282D)) else LocalGround.current.ground

/**
 * Which version is on the belt, three keys to play with it, and the whole run to scrub through. [onFloor] is for what happens on
 * the floor beside the belt, where the snail is in After.
 */
@Composable
private fun Deck(belt: FramesState, perf: PerfFigure, sizes: FramesSizes, onFloor: () -> Unit, modifier: Modifier) {
    val m = LocalToyMetrics.current
    val ground = LocalGround.current
    val type = LocalToyType.current
    val well = wellOf(sizes)
    val edge = sizes.deckEdge.dp
    val box = when {
        sizes.card -> Modifier.drawBehind {
            val corner = CornerRadius(34.dp.toPx())
            drawRoundRect(Color(0xFF0C0D0F), Offset(0f, 8.dp.toPx()), size, corner)
            drawRoundRect(ground.card, cornerRadius = corner)
        }.padding(edge)
        sizes.wide -> Modifier
        else -> Modifier.drawBehind {
            val corner = 30.dp.toPx()
            // Its foot is square: it goes on to the window's edges.
            drawRoundRect(ground.card, size = Size(size.width, size.height), cornerRadius = CornerRadius(corner))
            drawRect(ground.card, Offset(0f, corner), Size(size.width, size.height - corner))
        }.padding(start = edge, end = edge, top = 16.dp, bottom = 24.dp)
    }
    // What isn't a key here must not be pressed through to the machine.
    Column(modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown() } }.then(box)) {
        Row(
            Modifier
                .fillMaxWidth()
                .selectableGroup()
                .semantics { contentDescription = FramesCopy.Lanes }
                .drawBehind { drawRoundRect(well, cornerRadius = CornerRadius((if (m.small) 22 else 24).dp.toPx())) }
                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 13.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            val inside = sizes.deckRoom - 24f
            val shares = if (sizes.wide) null else if (m.small) listOf(4f / 9f, 5f / 9f) else listOf(0.5f, 0.5f)
            for (run in FrameRun.entries) {
                val width = when {
                    shares != null -> Modifier.width((inside * shares[run.ordinal]).dp)
                    run == FrameRun.Before -> Modifier
                    else -> Modifier.weight(1f)
                }
                val room = shares?.let { inside * it[run.ordinal] - 20f }.takeIf { m.small }
                val lit = if (run == FrameRun.Before) LateLane else TimelyLane
                Lane(FramesCopy.lane(perf, run), belt.run == run, lit, sizes, room, width) {
                    belt.pick(run)
                    if (run == FrameRun.After) onFloor()
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = sizes.keyGap.dp, bottom = 16.dp), Arrangement.spacedBy(8.dp)) {
            // Between a phone and a desk they are as wide as each other. "Pause" keeps its place when it says "Play".
            val row = sizes.deckRoom + 8f
            val even = if (sizes.wide || m.small) null else row / (row / 118.5f).toInt() - 8f
            val last = if (even == null) Modifier.weight(1f) else Modifier.width(even.dp)
            val first = if (even == null) Modifier else Modifier.width(even.dp)
            // Under 360 dp all three only fit with less room beside their words.
            val tight = m.small && sizes.deckRoom < 328f
            val sides = if (tight) 6.dp else if (even == null) 14.dp else 4.dp
            ToyKey(
                if (belt.playing) FramesCopy.Pause else FramesCopy.Play,
                { belt.press("play") },
                first.widthIn(min = if (tight) 56.dp else 72.dp),
                DarkKey,
                sides = sides,
            )
            ToyKey(FramesCopy.Step, { belt.press("step") }, first, DarkKey, sides = sides)
            val poke = {
                belt.press("poke")
                if (belt.run == FrameRun.After) onFloor()
            }
            ToyKey(FramesCopy.Poke, poke, last, DarkKey, sides = sides)
        }
        val line = type.small.copy(color = ground.ink, lineHeight = 1.3.em)
        Row(Modifier.fillMaxWidth().height(27.5.dp), Arrangement.SpaceBetween) {
            // The slider has the same name.
            val name = line.copy(fontWeight = FontWeight.SemiBold)
            BasicText(FramesCopy.Scrub, Modifier.clearAndSetSemantics {}, name, softWrap = false)
            val now = belt.stands?.let(FramesCopy::time).orEmpty()
            val live = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            BasicText(now, live, line.copy(color = ground.soft), softWrap = false)
        }
        Film(belt, well)
    }
}

/** One of the two big keys. The one that is on the belt stays down. [room] is for the words, where they may take two lines. */
@Composable
private fun Lane(
    text: String,
    on: Boolean,
    lit: Plastic,
    sizes: FramesSizes,
    room: Float?,
    modifier: Modifier,
    onPick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val held by source.pressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val pressed = on || held
    val down = animateFloatAsState(if (pressed) 5f else if (hovered) 2f else 0f, timed(120))
    val plastic = if (on) lit else LaneKey
    val type = LocalToyType.current
    val style = if (room == null) type.key else type.key.copy(fontSize = 15.sp, lineHeight = 1.15.em)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current.density
    val lines = remember(measurer, text, style, room, density) {
        if (room == null) text else measurer.lines(text, style, room * density, balance = true).text
    }
    val inside = Shadow(5.dp, Color.Black.copy(alpha = 0.18f), offset = DpOffset(0.dp, 2.dp))
    Box(
        modifier
            .press(source, onPick, role = Role.RadioButton)
            .picked(on)
            .graphicsLayer { translationY = down.value.dp.toPx() }
            .focusRing(source, corner = 16.dp)
            .moulded(plastic) { down.value }
            .then(if (pressed) Modifier.innerShadow(RoundedCornerShape(16.dp), inside) else Modifier)
            .defaultMinSize(minHeight = sizes.lane.dp)
            .padding(horizontal = if (room == null) 14.dp else 10.dp),
        Alignment.Center,
    ) {
        BasicText(
            lines,
            Modifier.semantics { this.text = AnnotatedString(text) }.raised().evenLeading(style),
            style.copy(color = plastic.on, textAlign = TextAlign.Center),
            softWrap = false,
        )
    }
}

/** The whole run as a graph, to scrub through: the white line is after the slot the belt is at. */
@Composable
private fun Film(belt: FramesState, well: Color) {
    val source = remember { MutableInteractionSource() }
    val focus = remember { FocusRequester() }
    fun to(slot: Int) = belt.scrub(slot.coerceIn(0, Last))
    Box(
        Modifier
            .fillMaxWidth()
            .height(58.dp)
            .focusRing(source, corner = 14.dp)
            .semantics {
                contentDescription = FramesCopy.Scrub
                progressBarRangeInfo = ProgressBarRangeInfo(belt.heard.toFloat(), 0f..Last.toFloat(), steps = Last - 1)
                stateDescription = FramesCopy.slot(belt.heard, belt.run.shown(belt.heard))
                setProgress {
                    to(it.roundToInt())
                    true
                }
            }
            .onKeyEvent { event ->
                val slot = keyedTo(event.key, belt.slot.toFloat()) ?: return@onKeyEvent false
                if (event.type == KeyEventType.KeyDown) to(slot.toInt())
                true
            }
            .focusRequester(focus)
            .onFocusChanged { if (it.isFocused) belt.hear() }
            .focusable(interactionSource = source)
            .pointerHoverIcon(EastWest)
            .pointerInput(belt) { followSideways(focus) { { x -> to(slotAt(x, size.width.toFloat())) } } }
            .clip(RoundedCornerShape(14.dp))
            .drawBehind { drawRect(well) },
    ) {
        val bars = if (belt.run == FrameRun.Before) Color(0xFF7E8AA0) else Toy.Sky
        Graph(belt.run, bars, Modifier.fillMaxSize().padding(top = 7.dp))
        Spacer(
            Modifier.fillMaxSize().drawBehind {
                val x = size.width * (belt.slot + 1) / (Last + 1)
                val half = 3.dp.toPx()
                drawRoundRect(well, Offset(x - half * 2, -half), Size(half * 4, size.height + half * 2), CornerRadius(half * 2))
                drawRoundRect(Toy.White, Offset(x - half, 0f), Size(half * 2, size.height), CornerRadius(half))
            },
        )
    }
}

private val Last = FrameRun.Before.ms.lastIndex

/** The slot under [x] on a graph [width] wide. */
internal fun slotAt(x: Float, width: Float): Int = (x / width.coerceAtLeast(1f) * (Last + 1)).toInt().coerceIn(0, Last)

/** One bar for each frame of [run], [timely] ones in their own colour, with a line at 8.3 ms. */
@Composable
private fun Graph(run: FrameRun, timely: Color, modifier: Modifier) {
    Spacer(
        modifier
            .semantics {
                role = Role.Image
                contentDescription = FramesCopy.graph(run)
            }
            .drawBehind {
                // As in the draft: 320 by 48, a slot is 5 of it wide and a ms 1.8 high.
                val x = size.width / 320f
                val y = size.height / 48f
                run.ms.forEachIndexed { slot, ms ->
                    val color = if (ms > FrameRun.Budget) Toy.Persimmon else timely
                    if (ms == 0f) return@forEachIndexed
                    drawRect(color, Offset((slot * 5 + 0.7f) * x, (48 - ms * 1.8f) * y), Size(3.6f * x, ms * 1.8f * y))
                }
                drawLine(Toy.Butter, Offset(0f, 33 * y), Offset(size.width, 33 * y), 1.5.dp.toPx())
            },
    )
}

/** Both runs, for a page without the machine. */
@Composable
private fun Graphs(perf: PerfFigure, sizes: FramesSizes, modifier: Modifier) {
    val well = wellOf(sizes)
    val height = LocalToyMetrics.current.fluid(90f, 14f, 190f)
    Column(
        modifier
            .drawBehind { drawRoundRect(well, cornerRadius = CornerRadius(14.dp.toPx())) }
            .padding(start = sizes.deckEdge.dp, end = sizes.deckEdge.dp, top = sizes.deckEdge.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        for (run in FrameRun.entries) {
            val name = LocalToyType.current.key.copy(color = LocalGround.current.ink, fontSize = 17.sp)
            ToyText(FramesCopy.lane(perf, run), name, room = sizes.deckRoom)
            Graph(run, Toy.Sky, Modifier.fillMaxWidth().height(height.dp))
        }
    }
}

/** What the visitor has just seen, and what follows from it. */
@Composable
private fun Read(principle: Principle, sizes: FramesSizes, modifier: Modifier) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    Column(modifier) {
        val lead = type.lead.copy(color = ground.ink, fontSize = sizes.lead.sp, lineHeight = 1.28.em, letterSpacing = (-0.012).em)
        ToyText(FramesCopy.Lead, lead, room = sizes.leadRoom)
        val rule = type.lead.copy(color = ground.soft, fontSize = sizes.rule.sp)
        ToyText(FramesCopy.set(principle.body), rule, Modifier.padding(top = 24.dp), maxCh = 46f, room = sizes.leadRoom)
    }
}

/** How to read the belt, and what to try on it. */
@Composable
private fun HowTo(sizes: FramesSizes, modifier: Modifier) {
    val ground = LocalGround.current
    val body = LocalToyType.current.body.copy(color = ground.ink, fontSize = 17.sp, lineHeight = 1.42.em)
    val small = body.copy(color = ground.soft, fontSize = 16.sp)
    Column(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            FramesCopy.HowTo.forEachIndexed { i, text -> HowRow(FrameSign.entries[i], text, body, sizes.howRoom - 60f) }
        }
        if (!sizes.flat) {
            val bold = body.copy(fontWeight = FontWeight.Bold)
            val text = FramesCopy.tryIt(titlePlays = !LocalReducedMotion.current)
            ToyText(text, bold, Modifier.padding(top = 26.dp), balance = true, room = sizes.howRoom)
        }
        ToyText(FramesCopy.SmallPrint, small, Modifier.padding(top = if (sizes.flat) 26.dp else 8.dp), room = sizes.howRoom)
    }
}

/** What a line of the list is about, as a small piece of the machine. */
private enum class FrameSign(val size: Size, val top: Float, val round: Float, val cap: Color, val side: Color) {
    Frame(Size(26f, 44f), 0f, 12f, Toy.Sky, SkySide),
    Rail(Size(44f, 14f), 14f, 7f, Toy.Butter, ButterSide),
    Late(Size(26f, 58f), 0f, 12f, Toy.Persimmon, PersimmonSide),
}

@Composable
private fun HowRow(sign: FrameSign, text: String, style: TextStyle, room: Float) {
    Layout(
        content = {
            Spacer(
                Modifier.size(sign.size.width.dp, sign.size.height.dp).drawBehind {
                    val corner = CornerRadius(sign.round.dp.toPx())
                    drawRoundRect(sign.side, Offset(0f, 5.dp.toPx()), size, corner)
                    drawRoundRect(sign.cap, cornerRadius = corner)
                },
            )
            ToyText(text, style, room = room)
        },
    ) { (shape, text), constraints ->
        val chip = shape.measure(constraints.copy(minWidth = 0))
        val words = text.measure(wide(room))
        val tall = inDp(words.height)
        val high = sign.size.height
        // A single line goes with the middle of its sign; more of them start at the top with it.
        val single = tall < style.fontSize.value * 2
        val row = if (single) maxOf(high, tall) else maxOf(high + sign.top, tall)
        layout(constraints.maxWidth, px(row)) {
            put(chip, Offset((44f - sign.size.width) / 2, if (single) (row - high) / 2 else sign.top))
            put(words, Offset(60f, if (single) (row - tall) / 2 else 0f))
        }
    }
}

private val StatCaps = listOf(
    Plastic(Toy.Sky, Toy.Ink, SkySide),
    Plastic(Color(0xFFF5F5F1), Toy.Ink, Color(0xFFB4B5B0)),
    Plastic(Toy.Butter, Toy.Ink, ButterSide),
)

/** The three measured numbers, each with a picture of itself, then the quote and what it comes down to. */
@Composable
private fun Numbers(portfolio: Portfolio, sizes: FramesSizes) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    val stats = portfolio.perf.stats
    val measurer = rememberTextMeasurer()
    val screen = LocalDensity.current
    val late = LateLane.card()
    val label = type.key.copy(
        color = Toy.Ink,
        fontSize = sizes.label.sp,
        lineHeight = 1.22.em,
        letterSpacing = (-0.01).em,
        fontWeight = FontWeight.SemiBold,
    )
    val quote = type.lead.copy(
        color = late.on,
        fontSize = sizes.quote.sp,
        lineHeight = 1.06.em,
        letterSpacing = (-0.025).em,
        fontWeight = FontWeight.SemiBold,
    )
    val source = type.key.copy(color = late.on, fontWeight = FontWeight.SemiBold)
    val claim = type.lead.copy(
        color = ground.ink,
        fontSize = sizes.claim.sp,
        lineHeight = 1.3.em,
        letterSpacing = (-0.01).em,
        fontWeight = FontWeight.Medium,
    )
    val said = remember(portfolio) { portfolio.said() }
    val rooms = listOf(sizes.zeroRoom, sizes.statRoom, sizes.statRoom).map { it - sizes.statEdge * 2 }
    val quoteRoom = sizes.quoteRoom - sizes.quoteEdge * 2
    val claimRoom = sizes.claimRoom - sizes.quoteEdge * 2
    // How tall the words are decides how tall the cards are, which are then drawn to fit.
    val at = remember(measurer, sizes, screen, type, portfolio) {
        fun tall(text: String, style: TextStyle, room: Float, balance: Boolean = false, maxCh: Float? = null): Float {
            val most = if (maxCh == null) room else minOf(room, maxCh * measurer.zero(style) / screen.density)
            return measurer.lines(text, style, most * screen.density, balance).let { it.pitch * it.lines.size / screen.density }
        }
        sizes.numbers(
            stats.mapIndexed { i, stat -> tall(FramesCopy.set(stat.second), label, rooms[i], balance = true, maxCh = LabelCh) },
            quote = tall(said.first, quote, quoteRoom, balance = true) + 28f +
                tall(said.second, source, quoteRoom, balance = true),
            claim = tall(FramesCopy.Claim, claim, claimRoom),
        )
    }
    Layout(
        content = {
            stats.forEachIndexed { i, stat ->
                val on = StatCaps[i].card().on
                val figure = type.h2.copy(color = on)
                Card(StatCaps[i].card(), sizes, Modifier.clearAndSetSemantics { text = AnnotatedString(FramesCopy.stat(stat)) }) {
                    when (i) {
                        0 -> Zero(stat.first, figure, sizes)
                        1 -> Smaller(stat.first, figure, sizes)
                        else -> Difference(stat.first, figure, sizes)
                    }
                    val words = Modifier.align(Alignment.BottomStart).padding(sizes.statEdge.dp)
                    ToyText(FramesCopy.set(stat.second), label.copy(color = on), words, balance = true, maxCh = LabelCh, room = rooms[i])
                }
            }
            Card(late, sizes) {
                val edge = Modifier.padding(sizes.quoteEdge.dp)
                ToyText(said.first, quote, edge, balance = true, room = quoteRoom)
                ToyText(said.second, source, edge.align(Alignment.BottomStart), balance = true, room = quoteRoom)
            }
            Card(Plastic(ground.card, ground.ink, Color(0xFF0C0D0F)), sizes, gives = false) {
                val foot = Modifier.align(Alignment.BottomStart).padding(sizes.quoteEdge.dp)
                ToyText(FramesCopy.Claim, claim, foot, room = claimRoom)
            }
        },
    ) { measurables, constraints ->
        val cards = measurables.mapIndexed { i, card -> card.measure(at.cards[i].fixed(this)) }
        layout(constraints.maxWidth, px(at.height)) { cards.forEachIndexed { i, card -> put(card, at.cards[i].topLeft) } }
    }
}

private const val LabelCh = 24f

/** CSS's ch, in pixels. */
private fun TextMeasurer.zero(style: TextStyle): Float =
    measure("0".repeat(50), style.copy(letterSpacing = 0.em), softWrap = false).size.width / 50f

/** What I wrote about the animation, and where. */
private fun Portfolio.said(): Pair<String, String> =
    chapter(PageSection.Zynetic).let { FramesCopy.set(it.quote.orEmpty()) to FramesCopy.set(it.quoteSource) }

/** A thick card, which gives way under a press and springs back if it [gives]. */
@Composable
private fun Card(
    plastic: Plastic,
    sizes: FramesSizes,
    modifier: Modifier = Modifier,
    gives: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    var held by remember { mutableStateOf(false) }
    val down = animateFloatAsState(if (held) 9f else 0f, if (held) timed(80) else timed(500, GiveBack))
    val give = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            held = true
            // Ends as well when the page takes the finger for a scroll.
            waitForUpOrCancellation()
            held = false
        }
    }
    Box(
        modifier
            .then(if (gives) give else Modifier)
            .graphicsLayer { translationY = down.value.dp.toPx() }
            .outlined(corner = sizes.cardCorner.dp)
            .drawBehind {
                val corner = CornerRadius(sizes.cardCorner.dp.toPx())
                drawRoundRect(plastic.side, Offset(0f, (12f - down.value).dp.toPx()), size, corner)
                drawRoundRect(plastic.cap, cornerRadius = corner)
            },
        content = content,
    )
}

/** Well past the end and back. */
private val GiveBack = CubicBezierEasing(0.3f, 2.2f, 0.5f, 1f)

/** Draws one line of figures in a row [tall] high, whose top is at [top]. */
private fun DrawScope.figure(set: TextLayoutResult, x: Float, top: Float, tall: Float) =
    drawText(set, topLeft = Offset(x, top - (set.size.height - tall) / 2))

/** A zero as big as its card, over a tile for each of the 120 frames of a second. */
@Composable
private fun Zero(number: String, style: TextStyle, sizes: FramesSizes) {
    val measurer = rememberTextMeasurer()
    val tileCap = lit(Toy.White, Toy.Sky)
    val tileSide = lit(StatCaps[0].side, Color(0xFF0C151D))
    val set = remember(measurer, number, style, sizes) {
        measurer.measure(number, style.copy(fontSize = sizes.zero.sp, letterSpacing = 0.em), softWrap = false)
    }
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val edge = sizes.statEdge.dp.toPx()
            val em = sizes.zero.dp.toPx()
            figure(set, (size.width - set.getLineRight(0)) / 2, edge + 0.04f * em, 0.76f * em)
            val tile = sizes.tile.dp.toPx()
            val step = tile + sizes.tileGap.dp.toPx()
            val top = edge + 0.8f * em + 32.dp.toPx()
            repeat(120) { i ->
                val at = Offset(edge + i % sizes.across * step, top + i / sizes.across * step)
                val corner = CornerRadius(tile * 0.28f)
                drawRoundRect(tileSide, at + Offset(0f, 2.dp.toPx()), Size(tile, tile), corner)
                drawRoundRect(tileCap, at, Size(tile, tile), corner)
            }
        },
    )
}

/** "3 → 1.1 MB", with a drawn arrow, over two bars that are as long as the files were large. */
@Composable
private fun Smaller(number: String, style: TextStyle, sizes: FramesSizes) {
    val measurer = rememberTextMeasurer()
    val (from, to) = remember(number) { number.split(" → ") }
    val figures = style.copy(fontSize = sizes.stat.sp, letterSpacing = FigureTracking.em)
    val sets = remember(measurer, number, figures) {
        listOf(from, to, "n n", "n").map { measurer.measure(it, figures, softWrap = false) }
    }
    val old = Plastic(Color(0xFFC4C7C9), Toy.Ink, Color(0xFF9B9FA2)).let { if (LocalNight.current) Plastic.Pale.lit() else it }
    val new = if (LocalNight.current) Plastic(Color(0xFFECE9E2), Toy.Ink, Color(0xFF8E8B84)) else Plastic(Toy.Ink, Toy.White, Color.Black)
    val share = remember(number) { to.substringBefore(' ').toFloat() / from.toFloat() }
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val edge = sizes.statEdge.dp.toPx()
            val em = sizes.stat.dp.toPx()
            val row = 0.92f * em
            val space = sets[2].getLineRight(0) - sets[3].getLineRight(0) * 2
            figure(sets[0], edge, edge, row)
            val arrow = edge + sets[0].getLineRight(0) + space + 0.08f * em
            val foot = edge - (sets[0].size.height - row) / 2 + sets[0].firstBaseline
            drawPath(arrow(Offset(arrow, foot - ArrowTall * em), ArrowTall * em / 60f), style.color)
            figure(sets[1], arrow + ArrowTall * em * 70f / 60f + 0.1f * em + space, edge, row)
            val brick = sizes.brick.dp.toPx()
            val room = size.width - edge * 2
            val corner = CornerRadius(12.dp.toPx())
            val first = edge + row + 18.dp.toPx()
            val sticks = listOf(Triple(1f, old.cap, old.side), Triple(share, new.cap, new.side))
            sticks.forEachIndexed { i, (part, cap, side) ->
                val at = Offset(edge, first + i * (brick + 10.dp.toPx()))
                drawRoundRect(side, at + Offset(0f, 5.dp.toPx()), Size(room * part, brick), corner)
                drawRoundRect(cap, at, Size(room * part, brick), corner)
            }
        },
    )
}

private const val FigureTracking = -0.045f
private const val ArrowTall = 0.52f

private fun arrow(at: Offset, unit: Float) = Path().apply {
    val points = listOf(0f to 22f, 36f to 22f, 36f to 0f, 70f to 30f, 36f to 60f, 36f to 38f, 0f to 38f)
    val spots = points.map { (x, y) -> Offset(at.x + x * unit, at.y + y * unit) }
    spots.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) }
    close()
}

/** "< 1.3 %" beside a hundred squares, of which so many are dark. */
@Composable
private fun Difference(number: String, style: TextStyle, sizes: FramesSizes) {
    val m = LocalToyMetrics.current
    val measurer = rememberTextMeasurer()
    val figures = style.copy(fontSize = sizes.stat.sp, letterSpacing = FigureTracking.em)
    val set = remember(measurer, number, figures) { measurer.measure(number, figures, softWrap = false) }
    val one = lit(Toy.Ink, Toy.Butter)
    val others = lit(Color(0xFFE2A100), Color(0xFF5E4814))
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val edge = sizes.statEdge.dp.toPx()
            figure(set, edge, edge, 0.92f * sizes.stat.dp.toPx())
            val side = if (sizes.wide) size.height - edge * 2 else (m.width * if (m.small) 0.23f else 0.15f).dp.toPx()
            val unit = side / 100f
            val corner = Offset(size.width - edge - side, edge)
            repeat(100) { i ->
                val at = corner + Offset(i % 10 * 10f + 1f, i / 10 * 10f + 1f) * unit
                drawRect(if (i == 27) one else others, at, Size(8f, 8f) * unit)
                if (i == 64) drawRect(one, at, Size(2.4f, 8f) * unit)
            }
        },
    )
}

/** Two principles that prove themselves: a heading that feels like keys, and one that is measured. */
@Composable
private fun Creed(stage: Stage, soft: Principle, measured: Principle, sizes: FramesSizes) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    val screen = LocalDensity.current
    val flat = sizes.flat || stage.status(TapeScene) == SceneStatus.Off
    val told = remember(stage) { Told(stage, TapeScene) }
    val presses = rememberPresses(stage, TapeScene)
    val measurer = rememberTextMeasurer()
    val big = type.h2.copy(color = Toy.Butter, fontSize = sizes.principle.sp, letterSpacing = (-0.03).em)
    val room = sizes.principleRoom * screen.density
    val keys = remember(measurer, big, room) {
        measurer.letters(soft.title, big.copy(lineHeight = 1.04.em), room, balance = sizes.m.small)
    }
    val lines = remember(measurer, big, room) { measurer.lines(measured.title, big, room, balance = true) }
    val lineWidth = lines.lines.maxOf { it.getLineRight(0) }
    // What the tape read, once it has been asked. In another window the heading has another width, and it must be asked again.
    var width by remember(lineWidth, screen) { mutableIntStateOf(0) }
    val places = remember(sizes, keys) { sizes.creed(0f, 0f, lines.pitch * lines.lines.size / screen.density, 0f) }

    @Composable
    fun Measured(modifier: Modifier) = HeadingKey(
        measured.title, lineWidth, lines.pitch * lines.lines.size, modifier,
        onClick = { presses.send("press", "measure") }, pressable = !flat,
    ) {
        if (flat) draw(lines)
    }
    Layout(
        content = {
            // Further down than the window under them, though they never meet: a screen reader goes from the bottom to the top.
            SoftKeys(soft.title, keys, Modifier.zIndex(-2f)) { stage.set(TapeScene, "buzz", 1f) }
            Note(soft.body, FramesCopy.Stroke.takeUnless { LocalReducedMotion.current }, sizes, Modifier.zIndex(-2f))
            if (flat) {
                Measured(Modifier)
            } else {
                SceneWindow(stage, TapeScene, Modifier.zIndex(-1f), onEvent = { name, value ->
                    if (name == "measured") width = value.toIntOrNull() ?: 0
                }) {
                    // In the window, so that a press on either counts and the snail sees the mouse over both.
                    val at = places.measured - places.tape.topLeft
                    val here = Modifier.offset(at.x.dp, sizes.principle.dp * 0.45f)
                    // The case runs along in front of the words. The key over them has their name.
                    WordsBehind(stage, TapeScene, "measured", lines.text, big, here.clearAndSetSemantics {})
                    Measured(here)
                    SceneLabel(FramesCopy.Tape)
                }
            }
            val read = if (width > 0) FramesCopy.measured(width) else FramesCopy.Unmeasured
            Note(measured.body, read.takeUnless { flat }, sizes, spoken = true)
        },
    ) { (first, firstNote, second, secondNote), constraints ->
        val loose = constraints.copy(minWidth = 0)
        val top = first.measure(loose)
        val beside = firstNote.measure(wide(sizes.noteRoom))
        val note = secondNote.measure(wide(sizes.noteRoom))
        val heading = lines.pitch * lines.lines.size / density
        val at = sizes.creed(keys.height / density, inDp(beside.height), heading, inDp(note.height))
        val under = second.measure(if (flat) loose else at.tape.fixed(this))
        layout(constraints.maxWidth, px(at.height)) {
            put(top, at.soft)
            put(beside, at.softNote)
            put(under, if (flat) at.measured else at.tape.topLeft)
            put(note, at.measuredNote)
            val left = at.measured.x - at.tape.left
            told.set("words", tapeWords(left, lineWidth / density, sizes.principle))
        }
    }
}

/** What a principle comes down to, and a [hint] at what its heading can do. */
@Composable
private fun Note(text: String, hint: String?, sizes: FramesSizes, modifier: Modifier = Modifier, spoken: Boolean = false) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    Column(modifier) {
        ToyText(FramesCopy.set(text), type.lead.copy(color = ground.ink, fontSize = sizes.rule.sp), room = sizes.noteRoom)
        if (hint != null) {
            val live = if (spoken) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier
            ToyText(hint, type.lead.copy(color = ground.soft, fontSize = 16.sp), live.padding(top = 12.dp), room = sizes.noteRoom)
        }
    }
}
