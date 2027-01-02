package com.devbot.potfolio.toys

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.content.TapsToDeveloper
import com.devbot.potfolio.content.ToyCopy
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.Headings
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.evenLeading
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The scene name for what every scene listens to. */
private const val Everywhere = "page"

/**
 * What the visitor has found and switched on. App keeps it, so it is all still there when the page is
 * put up anew, as it is in the scenes, whose host remembers what it was told.
 */
@Stable
class Finds {
    internal val places = mutableStateListOf<ToySection>()
    internal var tapsLeft = TapsToDeveloper
    internal var bounds by mutableStateOf(false)
    internal var pointer by mutableStateOf(false)
    internal var bars by mutableStateOf(false)
    internal var scale by mutableFloatStateOf(1f)
}

/**
 * The page's sense of humour: the hide-and-seek with Pip, the lines he and the scenes say, and
 * developer options that really do something.
 */
@Stable
class Quirks(private val stage: Stage, val pip: PipFace, private val scope: CoroutineScope, private val finds: Finds) {
    /** The line in the toast, empty when there is nothing to say. */
    var line by mutableStateOf("")
        private set
    var saying by mutableStateOf(false)
        private set

    /** The line is Pip's own, so it hangs under him. */
    var byPip by mutableStateOf(false)
        private set

    /** What its middle stands over, in dp from the window's left, if that isn't the window's own middle. */
    internal var middle by mutableStateOf<Float?>(null)
        private set

    /** The chapters he was caught in. */
    val found: List<ToySection> get() = finds.places
    var panelOpen by mutableStateOf(false)

    /** The line would cover a heading in its own place, so it stands in the nav, beside Pip. */
    internal var aside by mutableStateOf(false)

    /** What the nav leaves free between Pip's key and the next one, in dp from the window's left. */
    internal var gap by mutableStateOf(0f..0f)

    val bounds: Boolean get() = finds.bounds
    val pointer: Boolean get() = finds.pointer
    val bars: Boolean get() = finds.bars
    val scale: Float get() = finds.scale

    private var talk: Job? = null

    fun say(text: String, millis: Int = 2600, own: Boolean = false, middle: Float? = null) {
        talk?.cancel()
        // Where the one before still stands, so it doesn't jump between them.
        if (line.isEmpty()) aside = false
        line = text
        byPip = own
        this.middle = middle
        saying = true
        talk = scope.launch {
            delay(millis.milliseconds)
            saying = false
            // The words go once they have faded out, so a screen reader hears the next ones as new.
            delay(400.milliseconds)
            line = ""
        }
    }

    /** Pip was tapped in the nav. Seven taps and, as on Android, you are a developer. */
    fun tapPip() {
        pip.bounce()
        if (finds.tapsLeft <= 0) {
            panelOpen = !panelOpen
            return
        }
        finds.tapsLeft--
        say(ToyCopy.pipTapped(finds.tapsLeft), own = true)
        if (finds.tapsLeft == 0) panelOpen = true
    }

    /** Pip was caught in [section]. */
    fun catchPip(section: ToySection) {
        if (section in found) return say(ToyCopy.PipAgain, 1800, own = true)
        finds.places += section
        pip.bounce()
        say(ToyCopy.pipCaught(found.size), if (found.size == ToySection.entries.size) 5200 else 2600, own = true)
    }

    /** Somebody pressed his key in [section], but something still covers him. */
    fun warmer(section: ToySection) = say(ToyCopy.pipWarmer(section), own = true)

    fun showBounds(on: Boolean) {
        finds.bounds = on
        stage.set(Everywhere, "bounds", if (on) 1f else 0f)
    }

    fun showPointer(on: Boolean) {
        finds.pointer = on
    }

    fun showBars(on: Boolean) {
        finds.bars = on
        stage.set(Everywhere, "frames", if (on) 1f else 0f)
    }

    fun stretchTime(by: Float) {
        finds.scale = by
        stage.set(Everywhere, "scale", by)
    }

    /** Calls [onFrame] with the time each of the scenes' frames took, in ms, while the bars are on. */
    fun listenToFrames(onFrame: (move: Float, draw: Float) -> Unit): () -> Unit = stage.listen(Everywhere) { name, value ->
        if (name == "frame") {
            val (move, draw) = value.split(',').mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 2 } ?: return@listen
            onFrame(move, draw)
        }
    }
}

val LocalQuirks = staticCompositionLocalOf<Quirks> { error("ToyPage is missing") }

/**
 * The page's one short line of news. It is always there for screen readers, which skip words that
 * change while hidden; empty and clear when there is nothing to say. The page's own lines come up
 * from the foot of the window, and Pip's hang under him in the nav. Where [headings] are in the way,
 * and in a window with a solid strip behind the nav, both stand in there.
 */
@Composable
internal fun BoxScope.Toast(quirks: Quirks, scroll: ScrollState, headings: Headings) {
    val shown = animateFloatAsState(if (quirks.saying) 1f else 0f, timed(200))
    val place = animateFloatAsState(if (quirks.saying) 0f else 1f, timed(350, Springy))
    val m = LocalToyMetrics.current
    val free = m.linked && !quirks.aside
    val spot = remember { arrayOf(Rect.Zero) }
    val set = if (free) freeLine(quirks, shown, place, onPlace = { spot[0] = it }) else stripLine(quirks, shown, place)
    BasicText(
        set.words,
        Modifier
            // Said here, outside the layer: what is see-through is left out for screen readers.
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = quirks.line
            }
            .then(set.place),
        set.style,
    )
    if (!free || !quirks.saying) return
    val density = LocalDensity.current.density
    LaunchedEffect(scroll, headings, density, m) {
        snapshotFlow { quirks.line to scroll.value }.collect {
            // By the next frame all is where this one puts it, and the line has hardly begun to show.
            withFrameNanos { }
            val own = spot[0].deflate(4f * density)
            if (own.isEmpty) return@collect
            val nav = spotOf(m, quirks.byPip, quirks.gap)
            val there = Rect(Offset(nav.from, nav.top) * density, own.size)
            // Not if it is no better there: a tall heading may stand behind the nav too.
            if (headings.shareOf(own) > headings.shareOf(there)) quirks.aside = true
        }
    }
}

/** What the toast says and how, and [place]: where it stands, and all that is round the words. */
private class ToastLine(val words: String, val place: Modifier, val style: TextStyle)

/** The line in its own place, over the page. [onPlace] hears where that is, in pixels. */
@Composable
private fun BoxScope.freeLine(quirks: Quirks, shown: State<Float>, place: State<Float>, onPlace: (Rect) -> Unit): ToastLine {
    val own = quirks.byPip
    val shape = if (own) RoundedCornerShape(8.dp, 26.dp, 26.dp, 26.dp) else RoundedCornerShape(26.dp)
    return ToastLine(
        quirks.line,
        Modifier
            .align(if (own) Alignment.TopStart else Alignment.BottomCenter)
            .layout { measurable, constraints ->
                val edge = 16.dp.roundToPx()
                val most = minOf(460.dp.roundToPx(), constraints.maxWidth - edge * 2)
                val words = measurable.measure(Constraints(maxWidth = most))
                val half = constraints.maxWidth / 2
                val x = if (own) {
                    toastLeft((quirks.pip.place.x - PipKeyHalf).dp.roundToPx(), words.width, constraints.maxWidth, edge)
                } else {
                    (quirks.middle?.dp?.roundToPx() ?: half).coerceAtMost(constraints.maxWidth - edge - words.width / 2) - half
                }
                layout(words.width, words.height) { words.place(x, 0) }
            }
            .padding(top = if (own) 70.dp else 0.dp, bottom = if (own) 0.dp else 34.dp)
            .onPlaced { onPlace(it.boundsInRoot()) }
            .graphicsLayer {
                alpha = shown.value
                translationY = place.value * (if (own) -14f else 24f).dp.toPx()
            }
            .bubble(quirks, shape)
            .clearAndSetSemantics {}
            .padding(horizontal = 22.dp, vertical = 14.dp)
            .raised(),
        LocalToyType.current.key.copy(
            color = Toy.White,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 1.3.em,
            textAlign = if (own) TextAlign.Start else TextAlign.Center,
        ),
    )
}

/** The dark bubble round a line, while there is one. */
private fun Modifier.bubble(quirks: Quirks, shape: Shape): Modifier = drawBehind {
    if (quirks.line.isEmpty()) return@drawBehind
    val outline = shape.createOutline(size, layoutDirection, this)
    drawOutline(outline, Color.White, alpha = 0.16f, style = Stroke(4.dp.toPx()))
    drawOutline(outline, Toy.Ink)
}

/**
 * The same line in the nav. A window with a solid strip behind that, such as a phone's, has keys down to its foot, and the line
 * would lie on them. No chapter shows in the strip, so there it hides nothing that was pressed: see [spotOf].
 */
@Composable
private fun BoxScope.stripLine(quirks: Quirks, shown: State<Float>, place: State<Float>): ToastLine {
    val m = LocalToyMetrics.current
    val own = quirks.byPip
    val spot = spotOf(m, own, quirks.gap)
    val sides = if (spot.slim) 14.dp else 18.dp
    val size = if (!spot.slim) 15f else if (m.width < 390f) 13f else 14f
    val full = LocalToyType.current.key.copy(
        color = Toy.White,
        fontSize = size.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 1.3.em,
        textAlign = if (spot.fills) TextAlign.Center else TextAlign.Start,
    )
    val measurer = rememberTextMeasurer()
    val room = with(LocalDensity.current) { (spot.until - spot.from).dp.roundToPx() - sides.roundToPx() * 2 }
    val style = remember(quirks.line, full, room, measurer) {
        if (!spot.slim) full else full.copy(fontSize = inOneRow(size, measurer.measure(quirks.line, full, softWrap = false).size.width, room).sp)
    }
    val words = remember(quirks.line, style, room, measurer) {
        if (quirks.line.isEmpty()) "" else measurer.lines(quirks.line, style, room.toFloat(), balance = false).text
    }
    return ToastLine(
        words,
        Modifier
            .align(Alignment.TopStart)
            .layout { measurable, constraints ->
                val from = spot.from.dp.roundToPx()
                val most = room + sides.roundToPx() * 2
                val line = measurable.measure(Constraints(if (spot.fills) most else 0, most))
                val x = if (spot.slim) toastLeft((quirks.pip.place.x - PipKeyHalf).dp.roundToPx(), line.width, constraints.maxWidth, from) else from
                layout(line.width, line.height) { line.place(x, 0) }
            }
            .padding(top = spot.top.dp)
            .graphicsLayer {
                alpha = shown.value
                translationY = place.value * -14.dp.toPx()
            }
            .bubble(quirks, RoundedCornerShape(if (own) 8.dp else 24.dp, 24.dp, 24.dp, 24.dp))
            .clearAndSetSemantics {}
            .heightIn(min = if (spot.slim) 0.dp else 48.dp)
            .wrapContentHeight()
            .padding(horizontal = sides, vertical = 4.dp)
            .raised(),
        style,
    )
}

/** A line's place in the nav's strip, in dp. It is as wide as its words, or [fills] all [from] here [until] there. */
internal data class ToastSpot(val top: Float, val from: Float, val until: Float, val fills: Boolean = false, val slim: Boolean = false)

/**
 * The size of letters for a line that is [wide] pixels long at [size] and has [room]: a little smaller if that takes it into one
 * row. Pip's longest hint needs that on most phones, or its second row would reach into the headline.
 */
internal fun inOneRow(size: Float, wide: Int, room: Int): Float =
    if (wide <= room) size else (floor(size * (room - 1) / wide * 10) / 10).coerceAtLeast(12f)

/**
 * Beside Pip, where the nav leaves a [gap] for it. Where its links leave too little, it covers the first of them for a moment.
 * On a phone the page's lines cover the whole nav for a moment, and Pip's [own] ones, which mostly come from pressing him there,
 * hang under him, [ToastSpot.slim] enough to end where the headlines begin.
 */
internal fun spotOf(m: ToyMetrics, own: Boolean, gap: ClosedFloatingPointRange<Float>): ToastSpot = when {
    gap.endInclusive - gap.start >= GapForWords -> ToastSpot(12f, gap.start + 12f, gap.endInclusive - 12f)
    m.linked -> ToastSpot(12f, gap.start + 12f, m.width - m.inset.value)
    own -> ToastSpot(61f, 16f, m.width - 16f, slim = true)
    else -> ToastSpot(12f, m.inset.value, m.width - m.inset.value, fills = true)
}

/** Room for the longest line in two rows. */
private const val GapForWords = 270f

/** Where a line [width] wide starts to hang under Pip, whose key is at [pip], and still be [edge] in from the [window]'s sides. */
internal fun toastLeft(pip: Int, width: Int, window: Int, edge: Int): Int = maxOf(edge, minOf(pip, window - width - edge))

/**
 * Android's hidden settings page, for whoever tapped Pip seven times. On a phone it is a sheet that comes up from the window's
 * foot and is swiped down again by its head; elsewhere it hangs under the nav.
 *
 * Each part that moves by itself has a layer of its own: the shadow, which would be blurred anew for every frame of a scroll,
 * the panel, and the list, whose scroll then only moves it.
 */
@Composable
internal fun BoxScope.DeveloperOptions(quirks: Quirks, onOpen: (ToySection) -> Unit, onClose: () -> Unit) {
    val m = LocalToyMetrics.current
    val open = quirks.panelOpen
    // How far it is from its place, as a part of its height: at 1 it is out of the window, and its shadow with it.
    val away = remember { Animatable(1f) }
    val move = timed<Float>(if (open) 340 else 200, if (open) SheetComes else CssEase)
    // Not from away to away: that would make the panel for a moment as the page loads, and its key would take the keyboard along.
    LaunchedEffect(open) { if (open || away.value < 1f) away.animateTo(if (open) 0f else 1f, move) }
    val gone by remember { derivedStateOf { away.value >= 1f } }
    if (!open && gone) return

    val shape = if (m.small) RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp) else RoundedCornerShape(28.dp)
    val sheet = lit(Toy.White, Night.card(Toy.White))
    val shadow = if (m.small) {
        Shadow(60.dp, Color.Black.copy(alpha = 0.3f), offset = DpOffset(0.dp, (-20).dp))
    } else {
        Shadow(60.dp, Color.Black.copy(alpha = 0.28f), offset = DpOffset(0.dp, 30.dp))
    }
    val place = if (m.small) {
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = (m.height * 0.72f).dp)
            .graphicsLayer { translationY = away.value.coerceAtLeast(0f) * (size.height + ShadowReach.dp.toPx()) }
    } else {
        Modifier.align(Alignment.TopEnd).padding(top = 76.dp, end = m.inset)
            .width(minOf(400f, m.width - m.gutter.value * 2).dp).heightIn(max = (m.height - 100f).dp)
    }
    // Around all of the window, or the shadow and the side, which reach out of the panel, would be cut off while it fades.
    val comes = Modifier.graphicsLayer {
        alpha = 1 - away.value.coerceIn(0f, 1f)
        translationY = away.value * -16.dp.toPx()
    }
    Box(if (m.small) Modifier.fillMaxSize() else Modifier.fillMaxSize().then(comes)) {
        Box(place) {
            Spacer(Modifier.matchParentSize().graphicsLayer().softShadow(shape, shadow))
            // The panel's side, as a key has one.
            if (!m.small) Spacer(Modifier.matchParentSize().offset(y = 8.dp).background(lit(Toy.Putty, Night.KeySide), shape))
            Column(
                Modifier
                    .graphicsLayer {
                        this.shape = shape
                        clip = true
                    }
                    .background(sheet)
                    // Nothing behind the panel is pressed through it: listening is enough to take the pointer from there.
                    .pointerInput(Unit) {}
                    .semantics { paneTitle = ToyCopy.Developer },
            ) {
                val list = rememberScrollState()
                PanelHead(open, onClose, if (m.small) Modifier.swipedDown(away, open, onClose) else Modifier, scrolled = { list.value })
                Box(Modifier.weight(1f, fill = false)) {
                    Column(Modifier.verticalScroll(list).padding(start = 22.dp, end = 22.dp, bottom = 22.dp)) { PanelList(quirks, onOpen) }
                    Spacer(Modifier.matchParentSize().moreBelow(list, sheet))
                }
            }
        }
    }
}

/** While there is more of the [list] below, its end shows through. */
private fun Modifier.moreBelow(list: ScrollState, sheet: Color): Modifier = drawBehind {
    val fade = 40.dp.toPx()
    val left = (list.maxValue - list.value).toFloat()
    if (left <= 0f) return@drawBehind
    val top = size.height - fade
    val veil = Brush.verticalGradient(listOf(sheet.copy(alpha = 0f), sheet), top, size.height)
    drawRect(veil, Offset(0f, top), Size(size.width, fade), alpha = (left / fade).coerceAtMost(1f))
}

/** How far the shadow of the sheet reaches over its edge, in dp. */
private const val ShadowReach = 80f

/** Quick at first, then it settles, as a sheet does that was let go of. */
private val SheetComes = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** The panel's title and the key that closes it. They stay while the list goes by under them, and then have an edge. */
@Composable
private fun PanelHead(open: Boolean, onClose: () -> Unit, modifier: Modifier, scrolled: () -> Int) {
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val close = remember { FocusRequester() }
    val edge = lit(Toy.Putty, Night.KeyOnSheet)
    // Also when it is opened again before it was gone.
    LaunchedEffect(open) { if (open) close.requestFocus() }
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind {
                if (m.small) {
                    val handle = Size(40.dp.toPx(), 5.dp.toPx())
                    drawRoundRect(edge, Offset((size.width - handle.width) / 2, 9.dp.toPx()), handle, CornerRadius(handle.height / 2))
                }
                val line = 1.dp.toPx()
                drawRect(edge, Offset(0f, size.height - line), Size(size.width, line), alpha = (scrolled() / 16.dp.toPx()).coerceAtMost(1f))
            }
            .padding(start = 22.dp, end = 22.dp, top = if (m.small) 26.dp else 22.dp, bottom = 16.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        BasicText(
            ToyCopy.Developer,
            Modifier.weight(1f, fill = false).semantics { heading() },
            type.h2.copy(fontSize = 22.sp, lineHeight = 1.1.em),
        )
        ToyKey(
            ToyCopy.Close,
            onClose,
            Modifier.padding(start = 12.dp).focusRequester(close),
            Plastic.Pale,
            type.key.copy(fontSize = 15.sp),
            minHeight = 44.dp,
            sides = 16.dp,
        )
    }
}

/** The ink on the panel. */
@Composable
@ReadOnlyComposable
private fun onSheet(): Color = lit(Toy.Ink, Night.Moon)

@Composable
private fun PanelList(quirks: Quirks, onOpen: (ToySection) -> Unit) {
    Option(ToyCopy.Bounds, quirks.bounds, quirks::showBounds)
    Option(ToyCopy.Pointer, quirks.pointer, quirks::showPointer)
    Option(ToyCopy.Bars, quirks.bars, quirks::showBars)
    TimeScale(quirks)
    val places = LocalToyType.current.h3.copy(fontSize = 17.sp)
    BasicText(
        ToyCopy.HidingPlaces,
        Modifier.padding(top = 20.dp, bottom = 6.dp).semantics { heading() }.evenLeading(places),
        places,
    )
    for (section in ToySection.entries) HidingPlace(section, found = section in quirks.found, onClick = { onOpen(section) })
}

/** Follows a finger down, [away] from the panel's place, and closes it if it went far or fast enough. */
@Composable
private fun Modifier.swipedDown(away: Animatable<Float, AnimationVector1D>, open: Boolean, onClose: () -> Unit): Modifier {
    val scope = rememberCoroutineScope()
    val stays by rememberUpdatedState(open)
    val density = LocalDensity.current
    val panel = LocalToyMetrics.current.height * 0.72f + ShadowReach
    val back = timed<Float>(280, SheetComes)
    val drag = rememberDraggableState { by -> scope.launch { away.snapTo((away.value + by / (panel * density.density)).coerceAtLeast(0f)) } }
    return draggable(
        drag,
        Orientation.Vertical,
        // A hand on a panel that is leaving would hold it here, closed and in the way.
        enabled = open,
        onDragStopped = { speed ->
            when {
                !stays -> away.animateTo(1f, back)
                away.value > 0.22f || (away.value > 0.02f && speed > 700 * density.density) -> onClose()
                else -> away.animateTo(0f, back)
            }
        },
    )
}

/** One developer option: its name, what it does, and its switch. The whole row turns it. */
@Composable
private fun Option(words: Pair<String, String>, on: Boolean, onChange: (Boolean) -> Unit) {
    val type = LocalToyType.current
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp)
            .focusRing(source, corner = 8.dp, color = onSheet())
            .pointerHoverIcon(PointerIcon.Hand)
            .swipeIsNoTap()
            .toggleable(on, source, indication = null, role = Role.Switch, onValueChange = onChange)
            .defaultMinSize(minHeight = 44.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            RowWords(words.first, type.body.copy(fontWeight = FontWeight.Bold))
            RowWords(words.second, type.small.copy(color = lit(Toy.Slate, Night.Faint), lineHeight = 1.35.em))
        }
        Switch(on)
    }
}

/** Words in one of the panel's rows. There are so many rows that a pixel too much in each would show at the end. */
@Composable
private fun RowWords(text: String, style: TextStyle) = BasicText(text, Modifier.evenLeading(style), style)

@Composable
private fun TimeScale(quirks: Quirks) {
    val type = LocalToyType.current
    val bold = type.body.copy(fontWeight = FontWeight.Bold)
    Column(Modifier.padding(vertical = 11.dp)) {
        RowWords(ToyCopy.Scale, bold)
        Row(
            Modifier
                .padding(top = 8.dp)
                .fillMaxWidth()
                .background(lit(Toy.Pale, Color(0xFF17181B)), RoundedCornerShape(16.dp))
                .padding(5.dp)
                .selectableGroup(),
            Arrangement.spacedBy(6.dp),
        ) {
            for ((scale, label) in ToyCopy.Scales) {
                val source = remember { MutableInteractionSource() }
                val on = quirks.scale == scale
                Box(
                    Modifier
                        .weight(1f)
                        .focusRing(source, corner = 12.dp, color = onSheet())
                        .pointerHoverIcon(PointerIcon.Hand)
                        .swipeIsNoTap()
                        .selectable(on, source, indication = null, role = Role.RadioButton) { quirks.stretchTime(scale) }
                        .picked(on)
                        .background(if (on) lit(Toy.Ink, Night.Moon) else Color.Transparent, RoundedCornerShape(12.dp))
                        .defaultMinSize(minHeight = 44.dp),
                    Alignment.Center,
                ) { BasicText(label, style = bold.copy(color = if (on) lit(Toy.White, Toy.Ink) else onSheet()), softWrap = false) }
            }
        }
    }
}

/** One of the ten hints, which goes to its chapter. */
@Composable
private fun HidingPlace(section: ToySection, found: Boolean, onClick: () -> Unit) {
    val type = LocalToyType.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Column(
        Modifier
            // The row's ground reaches 12 dp further out than its words, which line up with the rest.
            .layout { measurable, constraints ->
                val out = 12.dp.roundToPx()
                val row = measurable.measure(Constraints.fixedWidth(constraints.maxWidth + out * 2))
                layout(constraints.maxWidth, row.height) { row.place(-out, 0) }
            }
            .focusRing(source, corner = 14.dp, color = onSheet())
            .press(source, onClick)
            .background(if (hovered) lit(Toy.Pale, Night.Key) else Color.Transparent, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            RowWords(section.place, type.body.copy(fontWeight = FontWeight.Bold))
            if (found) Spacer(Modifier.size(14.dp).background(Toy.Persimmon, CircleShape))
        }
        RowWords(if (found) ToyCopy.FoundHim else section.hint, type.small.copy(color = lit(Toy.Slate, Night.Faint), lineHeight = 1.35.em))
    }
}

/** Where the pointer is and has been, in dp, and how fast it goes, in dp per ms. */
@Stable
class PointerTrail {
    var at by mutableStateOf(Offset.Zero)
        private set
    var speed by mutableStateOf(Offset.Zero)
        private set
    val trail = ArrayDeque<Offset>()
    private var since = TimeSource.Monotonic.markNow()

    /** The pointer came to [to]. The trail only grows while it is [shown]. */
    fun move(to: Offset, shown: Boolean) {
        if (to == at) return
        if (shown) {
            val millis = (since.elapsedNow().inWholeMicroseconds / 1000f).coerceAtLeast(1f)
            speed = (to - (trail.lastOrNull() ?: to)) / millis
            since = TimeSource.Monotonic.markNow()
            trail.addLast(to)
            if (trail.size > 90) trail.removeFirst()
        }
        at = to
    }

    /** Lets the speed run out, as the draft does, and stops asking for frames when it has. */
    suspend fun settle() {
        while (true) {
            val still = withFrameNanos {
                speed *= 0.9f
                abs(speed.x) < 0.005f && abs(speed.y) < 0.005f
            }
            if (still) {
                speed = Offset.Zero
                return
            }
        }
    }
}

/** The two options that draw over the whole page: the pointer's crosshairs, and a bar for every frame. */
@Composable
internal fun DeveloperOverlay(quirks: Quirks, pointer: PointerTrail) {
    if (!quirks.pointer && !quirks.bars) return
    val measurer = rememberTextMeasurer()
    val type = LocalToyType.current
    val bars = remember(quirks.bars) { FrameBars() }
    if (quirks.pointer) {
        LaunchedEffect(Unit) { pointer.trail.clear() }
        LaunchedEffect(pointer.at) { pointer.settle() }
    }
    if (quirks.bars) {
        LaunchedEffect(bars) {
            val stop = quirks.listenToFrames(bars::add)
            try {
                // Runs before Compose lays out and draws a frame; the overlay, drawn last, sees how long that took.
                while (true) withFrameNanos { bars.starts() }
            } finally {
                stop()
            }
        }
    }
    Spacer(
        Modifier.fillMaxSize().graphicsLayer().drawBehind {
            val foot = if (quirks.pointer) 26.dp.toPx() else 0f
            if (quirks.pointer) drawPointer(pointer, measurer, type.mono.copy(color = Toy.White, fontSize = 13.sp))
            if (quirks.bars) drawBars(bars, foot, measurer, type.nav.copy(color = Toy.White, fontSize = 13.sp))
        },
    )
}

private fun DrawScope.drawPointer(pointer: PointerTrail, measurer: TextMeasurer, style: TextStyle) {
    val line = 1.dp.toPx()
    val at = pointer.at * density
    drawLine(Toy.Cobalt, Offset(at.x + line / 2, 0f), Offset(at.x + line / 2, size.height), line)
    drawLine(Toy.Cobalt, Offset(0f, at.y + line / 2), Offset(size.width, at.y + line / 2), line)
    val path = Path()
    pointer.trail.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x * density, p.y * density) else path.lineTo(p.x * density, p.y * density) }
    drawPath(path, BoundsRed, style = Stroke(2.dp.toPx()))
    val height = 26.dp.toPx()
    drawRect(Toy.Ink, Offset(0f, size.height - height), Size(size.width, height))
    val speed = pointer.speed
    val words = "X: ${fixed(pointer.at.x, 1)}   Y: ${fixed(pointer.at.y, 1)}   Xv: ${fixed(speed.x, 2)}   Yv: ${fixed(speed.y, 2)}"
    val text = measurer.measure(words, style, softWrap = false)
    drawText(text, topLeft = Offset(14.dp.toPx(), size.height - (height + text.size.height) / 2))
}

/** Every frame's time, newest last: what the scenes report, with Compose's own time for the page on top. */
private class FrameBars {
    private val times = ArrayDeque<Offset>()
    private var started: TimeSource.Monotonic.ValueTimeMark? = null
    private var page = 0f

    /** Read while drawing, so a new bar is drawn. */
    var count by mutableIntStateOf(0)
        private set

    fun add(move: Float, draw: Float) {
        times.addLast(Offset(move, draw + page))
        count++
    }

    fun starts() {
        started = TimeSource.Monotonic.markNow()
    }

    fun drawn() {
        page = (started?.elapsedNow()?.inWholeMicroseconds ?: 0L) / 1000f
    }

    /** The last [room] frames: x is what moving things took, y drawing them. */
    fun last(room: Int): List<Offset> {
        while (times.size > room) times.removeFirst()
        return times
    }
}

private fun DrawScope.drawBars(bars: FrameBars, foot: Float, measurer: TextMeasurer, style: TextStyle) {
    if (bars.count < 0) return
    val scale = 12.dp.toPx()
    val base = size.height - foot
    val width = 4.dp.toPx()
    bars.last((size.width / 5.dp.toPx()).toInt()).forEachIndexed { i, time ->
        val x = i * 5.dp.toPx()
        val move = (time.x * scale).coerceAtLeast(1f)
        val draw = (time.y * scale).coerceAtLeast(1f)
        drawRect(if (time.x + time.y > Budget) BoundsRed else Toy.Cobalt, Offset(x, base - move), Size(width, move))
        drawRect(Toy.Leaf, Offset(x, base - move - draw), Size(width, draw))
    }
    val y = base - Budget * scale
    drawRect(Toy.Ink, Offset(0f, y - 1.dp.toPx()), Size(size.width, 2.dp.toPx()))
    drawRect(Toy.Ink, Offset(8.dp.toPx(), y - 25.dp.toPx()), Size(172.dp.toPx(), 22.dp.toPx()))
    val text = measurer.measure(ToyCopy.Budget, style, softWrap = false)
    drawText(text, topLeft = Offset(16.dp.toPx(), y - 14.dp.toPx() - text.size.height / 2f))
    bars.drawn()
}

/** One frame at 120 Hz, in ms. */
private const val Budget = 8.3f

/** [value] with exactly [places] decimals, as JavaScript's toFixed writes it. */
internal fun fixed(value: Float, places: Int): String {
    var unit = 1
    repeat(places) { unit *= 10 }
    val whole = (abs(value) * unit).roundToInt()
    val sign = if (value < 0 && whole > 0) "-" else ""
    return if (places == 0) "$sign$whole" else "$sign${whole / unit}.${(whole % unit).toString().padStart(places, '0')}"
}
