package com.devbot.potfolio.toys

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.Profile
import com.devbot.potfolio.content.StackStep
import com.devbot.potfolio.content.ToyCopy
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.WordsBehind
import com.devbot.potfolio.stage.scenePointer
import com.devbot.potfolio.stage.stageWindow
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

private val Scene = ToySection.Top.id
private const val SceneTag = "toy-top-scene"

/** The opening's sizes in one window, in dp. [flat] is without 3D, where the layers are a plain list. */
@Immutable
internal data class OpeningSizes(val m: ToyMetrics, val flat: Boolean) {
    val headline: Float = when {
        m.narrow -> minOf(m.width * 0.126f, m.height * 0.086f, 104f)
        m.sideways -> minOf(m.width * 0.052f, m.height * 0.094f)
        m.width <= 1200f -> minOf(m.width * 0.082f, m.height * 0.14f)
        else -> minOf(m.width * 0.091f, m.height * 0.14f, 140f)
    }
    val heroHeight: Float = when {
        m.sideways -> m.height
        m.narrow -> 0f
        else -> maxOf(m.height, 620f)
    }
    val heroTop: Float = if (m.narrow) 84f else if (m.sideways) 70f else (m.height * 0.13f).coerceIn(92f, 136f)
    val heroFoot: Float = if (m.narrow) 0f else if (m.sideways) 12f else foot
    val heroGap: Float = if (m.narrow) (if (m.short) 12f else 16f) else if (m.sideways) 8f else 20f

    /** From the window's foot to what stands there: the last words of the hero, and the slider. */
    private val foot: Float get() = (m.height * 0.05f).coerceIn(28f, 56f)

    val stepHeight: Float = m.height * 0.7f
    val stepsFoot: Float = m.height * 0.48f
    val stepName: Float = when {
        flat -> m.fluid(40f, 4.4f, 62f)
        m.narrow -> minOf(m.width * 0.122f, m.height * 0.064f, 76f).coerceAtLeast(38f)
        m.sideways -> m.fluid(40f, 6.6f, 64f)
        else -> m.fluid(48f, 6.6f, 96f)
    }
    val stepGap: Float = if (m.narrow) 6f else if (m.sideways) 8f else 14f

    /** How far the slider is from the window's right side and foot. In a narrow window it is in the middle. */
    val sliderSide: Float = minOf(m.inset.value, 100f)
    val sliderFoot: Float = when {
        m.narrow -> if (m.short) 14f else 22f
        m.sideways -> 14f
        else -> foot
    }

    /** The words that go with the headline and with a layer, in a narrow window. */
    fun narrowBody(type: ToyType): TextStyle = when {
        m.short -> type.lead.copy(fontSize = 16.sp, lineHeight = 1.4.em)
        m.width < 560f -> type.lead.copy(fontSize = 17.sp, lineHeight = 1.45.em)
        else -> type.lead
    }
}

/**
 * The first chapter: a phone that comes apart into the five layers under its screen. The headline
 * stands behind it, the visitor pulls it apart with the slider, and the layers' names pass beside it
 * while it stays where it is. In a narrow window it stands under the headline, and later over the
 * names, which change in their place: see [NarrowSteps].
 */
@Composable
internal fun Opening(page: ToyPageState, portfolio: Portfolio) {
    val stage = page.stage
    val m = LocalToyMetrics.current
    val quirks = LocalQuirks.current
    val flat = !page.has3d
    val sizes = remember(m, flat) { OpeningSizes(m, flat) }
    val density = LocalDensity.current.density
    val steps = remember(portfolio) { ToyCopy.stack(portfolio.ble) }
    val phone = remember(stage, page) { PhoneState(stage, onLost = { page.landing(ToySection.Top).land() }) }
    val places = remember(stage, density, m) { OpeningPlaces(stage, density, m.height, steps.size) }
    // On a phone that is turned, the reader is at the same layer again.
    val place = LocalReadersPlace.current
    SideEffect { place?.restsAt(ToySection.Top, emptyList()) { if (flat) emptyList() else places.rests() } }

    LaunchedEffect(phone, m, steps) {
        stage.set(Scene, "names", steps.joinToString("\n") { it.name })
        stage.set(Scene, "narrow", if (m.narrow) 1f else 0f)
        stage.set(Scene, "sideways", if (m.sideways) 1f else 0f)
    }
    DisposableEffect(phone) {
        stage.set(Scene, "pull", phone.pull)
        val stop = stage.listen(Scene) { name, value ->
            when (name) {
                "open" -> ToySection.of(value)?.let(page::open)
                "say" -> quirks.say(value)
                else -> phone.report(name, value)
            }
        }
        onDispose(stop)
    }

    // Only in a narrow window do the layers change in their place. In a wide one their names go by with the page.
    DisposableEffect(page, places, m.narrow && !flat) {
        val stops = { places.track?.stops(page.topOf(ToySection.Top), page.density) }
        if (m.narrow && !flat) page.stopsNow = stops
        onDispose { if (page.stopsNow === stops) page.stopsNow = { null } }
    }

    ReadLast(chapterTag(ToySection.Top), last = SceneTag)
    ToyChapter(page, ToySection.Top) {
        // Before the scene for the keyboard, and drawn over it. ReadLast makes it so for screen readers.
        if (m.narrow && !flat) {
            Box(Modifier.zIndex(1f)) { NarrowSteps(page, steps, sizes, places) { Hero(page, portfolio.profile, sizes, places) } }
            Box(Modifier.zIndex(1f).matchParentSize().pinned(page, ToySection.Top, with(LocalDensity.current) { m.height.dp.roundToPx() })) {
                if (phone.layered) LayerIndex(page, steps, places, Modifier.onFocusChanged { phone.hold(PhoneState.Control.Layers, it.hasFocus) })
            }
        } else {
            Column(Modifier.zIndex(1f).fillMaxWidth().graphicsLayer()) {
                Hero(page, portfolio.profile, sizes, places)
                if (flat) {
                    StepList(steps, sizes)
                } else {
                    steps.forEachIndexed { i, step -> PassingStep(step, first = i == 0, sizes) { top, height -> places.step(i, top, height) } }
                    Spacer(Modifier.size(0.dp, sizes.stepsFoot.dp))
                }
            }
        }
        if (!flat) PhoneWindow(page, phone, sizes, places)
    }
}

/** What the scene says about itself, and where the slider is. [onLost] is for the keyboard, when what it was on goes away. */
@Stable
private class PhoneState(private val stage: Stage, private val onLost: () -> Unit) {
    /** What stands over the phone for the keyboard to be on. */
    enum class Control { Slider, Dialog, Layers }

    /** How far the phone is pulled apart, 0 to 100. The scene slides it too, when the phone falls over and starts again. */
    var pull by mutableFloatStateOf(60f)
        private set
    var cursor by mutableStateOf("grab")
        private set

    /** The page is past the hero, where the scroll pulls the phone apart and the slider has nothing to do. */
    var past by mutableStateOf(false)
        private set

    /** So much of the phone shows under the words that there is something to pull. In a low window it takes a little scroll. */
    var roomy by mutableStateOf(true)
        private set

    /** The page is about one of the layers, in a narrow window: the index of them all is there. */
    var layered by mutableStateOf(false)
        private set

    fun shows(roomy: Boolean, layered: Boolean) {
        if (!roomy) lose(Control.Slider)
        if (!layered) lose(Control.Layers)
        this.roomy = roomy
        this.layered = layered
    }

    /** Where the dialog's buttons are drawn on the phone, in the order of ToyCopy.Dialog. Empty without one. */
    var dialog by mutableStateOf(emptyList<Rect>())
        private set

    // They sway with the phone. That is only followed while the keyboard is on them, so the page isn't
    // drawn again for a key nobody sees; until then, what the page knows is where they turned up, or went to with the phone.
    private var dialogNow = emptyList<Rect>()

    /** Where the lower one of them ends now, in dp down the window. */
    val dialogFoot: Float? get() = dialogNow.maxOfOrNull { it.bottom }
    private var held: Control? = null

    fun hold(control: Control, on: Boolean) {
        if (on) held = control else if (held == control) held = null
        if (on && dialog.isNotEmpty()) dialog = dialogNow
    }

    fun pullTo(value: Float) {
        pull = value
        stage.set(Scene, "pull", value)
    }

    fun report(name: String, value: String) {
        when (name) {
            "pull" -> value.toFloatOrNull()?.let { pull = it.coerceIn(0f, 100f) }
            "cursor" -> cursor = value
            "past" -> {
                if (value == "1") lose(Control.Slider)
                past = value == "1"
            }
            "dialog" -> {
                dialogNow = rects(value)
                if (dialogNow.isEmpty()) lose(Control.Dialog)
                if (held == Control.Dialog || dialog.isEmpty() || dialogNow.isEmpty() || farFrom(dialog, dialogNow)) dialog = dialogNow
            }
        }
    }

    /** More than the phone sways. */
    private fun farFrom(before: List<Rect>, now: List<Rect>) = (before.first().center - now.first().center).getDistance() > 24f

    private fun lose(control: Control) {
        if (held == control) onLost()
    }
}

/** Tells the scene where the words are, down from the chapter's top, whenever that changes. */
@Stable
internal class OpeningPlaces(stage: Stage, private val density: Float, private val window: Float, steps: Int) {
    private val mids = FloatArray(steps)
    private val told = Told(stage, Scene)
    private var intro = 0f
    private var keys = Offset.Zero

    /** The way down through the layers in a narrow window, once that is laid out. */
    var track by mutableStateOf<StepTrack?>(null)
        private set

    /** Where the headline ends, below and at the right, and how tall a line of it is. The phone and the small toys stand clear of it. */
    fun headline(bottom: Float, right: Float, line: Float) {
        told.set("headlineBottom", bottom / density)
        told.set("headlineRight", right / density)
        told.set("headlineLine", line / density)
    }

    fun intro(top: Float) {
        intro = top
        tellKeys()
    }

    /** Where the two keys end at the right, and their middle down from the intro's top. */
    fun keys(end: Offset) {
        keys = end
        tellKeys()
    }

    private fun tellKeys() {
        told.set("keysRight", keys.x / density)
        told.set("keysMiddle", (intro + keys.y) / density)
    }

    fun step(index: Int, top: Float, height: Int) {
        mids[index] = (top + height / 2f) / density
        if (mids.all { it > 0f }) tellMids()
    }

    fun track(track: StepTrack) {
        this.track = track
        for (i in mids.indices) mids[i] = (track.rest(i) + track.window / 2) / density
        tellMids()
        told.set("wordsBottom", track.words / density)
        told.set("captionTop", track.captionTop / density)
    }

    /**
     * How far the page is scrolled when it is about each of the layers, in pixels, and before and after them where they begin and
     * end. Empty until that is known.
     */
    fun rests(): List<Int> {
        if (mids.size < 2 || mids.any { it <= 0f }) return emptyList()
        val rests = mids.map { it - window / 2 }
        val half = (rests[1] - rests[0]) / 2
        return (listOf(rests.first() - half) + rests + (rests.last() + half)).map { (it * density).roundToInt() }
    }

    private fun tellMids() = told.set("mids", mids.joinToString(",") { fixed(it, 1) })
}

/** The first screen: the headline, who I am, and where to go. */
@Composable
private fun Hero(page: ToyPageState, profile: Profile, sizes: OpeningSizes, places: OpeningPlaces) {
    val m = sizes.m
    val headline = LocalToyType.current.big.copy(
        color = LocalGround.current.ink,
        fontSize = sizes.headline.sp,
        lineHeight = 0.93.em,
        letterSpacing = (-0.035).em,
    )
    // What is placed in the column is measured from under its padding.
    val top = with(LocalDensity.current) { sizes.heroTop.dp.toPx() }
    // The phone stands under the words' real height, not the one rounded to pixels.
    val line = with(LocalDensity.current) { headline.fontSize.toPx() } * headline.lineHeight.value
    val tall = line * ToyCopy.Headline.lines().size
    val measurer = rememberTextMeasurer()
    val right = with(LocalDensity.current) { (m.inset - (sizes.headline * Outdent).dp).toPx() } +
        remember(measurer, headline) { measurer.measure(ToyCopy.Headline, headline, softWrap = false).size.width }
    val column = if (m.narrow) Modifier else Modifier.widthIn(max = 1400.dp).padding(horizontal = m.gutter)
    Box(Modifier.fillMaxWidth(), Alignment.TopCenter) {
        Column(
            column
                .fillMaxWidth()
                .heightIn(min = sizes.heroHeight.dp)
                .padding(top = sizes.heroTop.dp, bottom = sizes.heroFoot.dp),
            Arrangement.SpaceBetween,
        ) {
            WordsBehind(
                page.stage,
                Scene,
                "headline",
                ToyCopy.Headline,
                headline,
                Modifier
                    .onPlaced { places.headline(top + it.positionInParent().y + tall, right, line) }
                    .padding(start = if (m.narrow) m.gutter else 0.dp)
                    .outdent(sizes.headline)
                    .outlined(words = true)
                    .fillMaxWidth(),
            )
            Intro(page, profile, sizes, places, Modifier.padding(top = sizes.heroGap.dp).onPlaced { places.intro(top + it.positionInParent().y) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Intro(page: ToyPageState, profile: Profile, sizes: OpeningSizes, places: OpeningPlaces, modifier: Modifier) {
    val m = sizes.m
    val type = LocalToyType.current
    val uriHandler = LocalUriHandler.current
    val width = when {
        m.narrow -> Modifier.fillMaxWidth().padding(horizontal = m.gutter)
        m.sideways -> Modifier.widthIn(max = (m.width * 0.44f).dp)
        else -> Modifier.widthIn(max = 480.dp)
    }
    val gap = if (m.narrow) (if (m.short) 12f else 16f) else if (m.sideways) 6f else 22f
    Column(modifier.then(width).outlined()) {
        val lead = when {
            m.narrow -> sizes.narrowBody(type)
            m.sideways -> type.lead.copy(fontSize = 15.sp, lineHeight = 1.32.em)
            else -> type.lead
        }
        ToyText(ToyCopy.Intro, lead, maxCh = 56f)
        val height = if (m.sideways) 44.dp else 48.dp
        val sides = if (m.sideways) 18.dp else 22.dp
        val gutter = with(LocalDensity.current) { if (m.narrow) m.gutter.toPx() else 0f }
        FlowRow(
            Modifier.padding(top = gap.dp, bottom = (gap + 6f).dp)
                .onPlaced { places.keys(Offset(gutter + it.size.width, it.positionInParent().y + it.size.height / 2f)) },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val outline = Modifier.outlined(corner = 16.dp)
            ToyKey(ToyCopy.SeeApps, { page.open(ToySection.Apps) }, outline, minHeight = height, sides = sides)
            profile.resumeUrl?.let { url ->
                ToyKey(ToyCopy.Resume, { runCatching { uriHandler.openUri(url) } }, outline, Plastic.White, minHeight = height, sides = sides)
            }
        }
        val now = type.small.copy(color = LocalGround.current.soft, fontWeight = FontWeight.SemiBold)
        if (m.sideways) {
            ToyText(ToyCopy.now(profile), now.copy(fontSize = 14.sp, lineHeight = 1.35.em), Modifier.widthIn(max = (m.width * 0.36f).dp), balance = true)
        } else {
            ToyText(ToyCopy.now(profile), if (m.width < 560f) now.copy(fontSize = 14.sp) else now)
        }
    }
}

/** The room the wide face has at the left of its letters, in em. */
private const val Outdent = 0.04f

/** Moves words of [size] out by that room, so their stems line up with the text below. */
internal fun Modifier.outdent(size: Float): Modifier = layout { measurable, constraints ->
    val out = (size * Outdent).dp.roundToPx()
    val words = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + out))
    layout(words.width - out, words.height) { words.place(-out, 0) }
}

/** One layer's words, passing beside the phone. [onPlaced] is told its top, in the chapter, and its height. */
@Composable
private fun ColumnScope.PassingStep(step: StackStep, first: Boolean, sizes: OpeningSizes, onPlaced: (top: Float, height: Int) -> Unit) {
    val m = sizes.m
    Column(
        Modifier
            .align(Alignment.CenterHorizontally)
            .widthIn(max = 1400.dp)
            .padding(horizontal = m.gutter)
            .fillMaxWidth()
            .heightIn(min = sizes.stepHeight.dp)
            .onPlaced { onPlaced(it.positionInParent().y, it.size.height) },
        Arrangement.Center,
    ) {
        StepWords(step, first, sizes, Modifier.widthIn(max = minOf(500f, m.width * 0.4f).dp))
    }
}

/** The five layers when there is no phone to show them on: the first across the page, the rest in columns. */
@Composable
private fun ColumnScope.StepList(steps: List<StackStep>, sizes: OpeningSizes) {
    val m = sizes.m
    val room = minOf(m.width, 1400f) - m.gutter.value * 2
    val columns = columnsIn(room, least = 300f, gap = 40f)
    Column(
        Modifier.align(Alignment.CenterHorizontally).widthIn(max = 1400.dp).fillMaxWidth()
            .padding(start = m.gutter, end = m.gutter, top = 28.dp, bottom = 100.dp),
        Arrangement.spacedBy(44.dp),
    ) {
        StepWords(steps.first(), first = true, sizes)
        for (row in steps.drop(1).chunked(columns)) {
            Row(horizontalArrangement = Arrangement.spacedBy(40.dp), verticalAlignment = Alignment.Bottom) {
                for (step in row) StepWords(step, first = false, sizes, Modifier.weight(1f))
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** How many columns at [least] so wide fit in [room], as CSS's `repeat(auto-fit, minmax(…, 1fr))` counts them. */
internal fun columnsIn(room: Float, least: Float, gap: Float): Int = ((room + gap) / (least + gap)).toInt().coerceAtLeast(1)

@Composable
private fun StepWords(step: StackStep, first: Boolean, sizes: OpeningSizes, modifier: Modifier = Modifier) {
    val m = sizes.m
    val type = LocalToyType.current
    Column(modifier.outlined(), Arrangement.spacedBy(sizes.stepGap.dp)) {
        if (first) {
            val which = type.lead.copy(fontWeight = FontWeight.Bold, lineHeight = 1.3.em)
            ToyText(
                ToyCopy.StackIntro,
                if (m.narrow) which.copy(fontSize = 17.sp) else if (m.sideways) which.copy(fontSize = 16.sp) else which,
                Modifier.padding(bottom = if (m.narrow) 8.dp else if (m.sideways) 2.dp else 10.dp),
                balance = true,
                maxCh = if (m.narrow) null else 27f,
            )
        }
        ToyText(
            step.name,
            type.h2.copy(fontSize = sizes.stepName.sp),
            Modifier.outdent(sizes.stepName),
            heading = true,
            balance = true,
        )
        ToyText(step.made, type.h3, heading = true, balance = true)
        ToyText(step.note, if (m.narrow) type.lead.copy(fontSize = 17.sp) else type.lead, maxCh = if (m.narrow) 44f else 26f)
    }
}

/** The window onto the phone. It stays in the browser's window while the chapter passes, with the slider on it. */
@Composable
private fun BoxScope.PhoneWindow(page: ToyPageState, phone: PhoneState, sizes: OpeningSizes, places: OpeningPlaces) {
    val m = sizes.m
    val height = with(LocalDensity.current) { m.height.dp.roundToPx() }
    var held by remember { mutableStateOf(false) }
    LaunchedEffect(page, phone, places) {
        snapshotFlow {
            val scrolled = (page.scroll.value - page.topOf(ToySection.Top)).toFloat()
            // Room for the slider, and as much of the phone over it.
            places.track?.run { (window - words + scrolled > PhoneShows * page.density) to (layer(at(scrolled)) >= 0) } ?: (true to false)
        }.collect { (roomy, layered) -> phone.shows(roomy, layered) }
    }
    Box(
        Modifier
            .matchParentSize()
            .pinned(page, ToySection.Top, height)
            .graphicsLayer()
            .stageWindow(page.stage, Scene)
            .testTag(SceneTag)
            .pointerHoverIcon(PointerIcon(if (held) "grabbing" else phone.cursor))
            .pointerInput(Unit) {
                awaitPointerEventScope { while (true) held = awaitPointerEvent(PointerEventPass.Final).changes.any { it.pressed } }
            }
            .scenePointer(page.stage, Scene),
    ) {
        SceneLabel(ToyCopy.PhoneScene)
        // The slider belongs to the phone: until that is there, there is nothing to pull.
        if (page.stage.status(Scene) == SceneStatus.Ready) {
            val fade = remember { Animatable(if (page.openedFirst) 0f else 1f) }
            val reduced = LocalReducedMotion.current
            // As in the draft it goes at once, and fades in when it comes back. So it does after a phone that came late.
            val there = !phone.past && phone.roomy
            LaunchedEffect(there) { if (!there) fade.snapTo(0f) else if (reduced) fade.snapTo(1f) else fade.animateTo(1f, tween(300, easing = CssEase)) }
            if (there) {
                val place = if (m.narrow) Modifier.align(Alignment.BottomCenter) else Modifier.align(Alignment.BottomEnd).padding(end = sizes.sliderSide.dp)
                val held = Modifier.onFocusChanged { phone.hold(PhoneState.Control.Slider, it.hasFocus) }
                PullSlider({ phone.pull }, phone::pullTo, place.padding(bottom = sizes.sliderFoot.dp).then(held).graphicsLayer { alpha = fade.value })
            }
            // Only the phone's upper part shows in a narrow window, so its dialog comes up behind the slider or under the window's
            // foot. As soon as the slider is let go of, the page goes on until both of its buttons are free.
            if (m.narrow && phone.dialog.isNotEmpty()) {
                LaunchedEffect(sizes) {
                    snapshotFlow { held }.first { !it }
                    val free = m.height - sizes.sliderFoot - PullShape.of(m).height - DialogGap
                    val under = (phone.dialogFoot ?: 0f) - free
                    if (under > 0f) page.glideToSee(page.bound + (under * page.density).roundToInt())
                }
            }
            phone.dialog.forEachIndexed { i, at ->
                val (label, answer) = ToyCopy.Dialog[i]
                val held = Modifier.onFocusChanged { phone.hold(PhoneState.Control.Dialog, it.isFocused) }
                SceneKey(label, corner = 10.dp, { page.stage.set(Scene, "answer", answer) }, held.placed { at })
            }
        }
        HiddenPip(page, ToySection.Top)
        LightCord(page)
    }
}

/** So much of the phone shows under the words, in dp, before the slider comes. */
private const val PhoneShows = 150f

/** Between the phone's dialog and the slider, in dp. */
private const val DialogGap = 14f
