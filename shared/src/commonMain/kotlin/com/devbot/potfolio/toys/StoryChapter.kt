package com.devbot.potfolio.toys

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.StoryCopy
import com.devbot.potfolio.content.StoryLink
import com.devbot.potfolio.content.StoryStop
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.WordsBehind
import com.devbot.potfolio.stage.panelBehind
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.launch

private val Scene = ToySection.Story.id
private const val StoryTag = "toy-story-all"
private const val SceneTag = "toy-story-scene"

/**
 * Five years as one staircase. It stays in the window while the seven stops go by beside it, or under it on a phone, and a
 * small ball climbs from landing to landing as they are read.
 */
@Composable
internal fun StoryChapter(page: ToyPageState, portfolio: Portfolio) {
    ToyChapter(page, ToySection.Story) { Staircase(page, portfolio) }
}

/** Where the reader is on the stairs, the ways to another landing, and what the scene tells. */
@Stable
internal class StoryState(private val page: ToyPageState) {
    private val stage: Stage get() = page.stage

    /** Where everything is, once it has been laid out. */
    var places by mutableStateOf<StoryPlaces?>(null)

    /** For the keyboard of who comes to a stop by its address. */
    val landings = StoryCopy.Addresses.map { Landing() }

    /** The landing the climber is on, or nearest to. 0 is the foot of the stairs. */
    val current: Int by derivedStateOf { read.roundToInt() }

    /** How often he has tried two steps at a time. */
    var falls by mutableIntStateOf(0)
        private set

    /** The four windows in the walls, in dp from the scene's top left. One that is out of sight is empty. */
    var windows by mutableStateOf(emptyList<Rect>())
        private set

    /** The one the keyboard is on, or -1. */
    private var held = -1

    fun hold(window: Int, on: Boolean) {
        if (on) held = window else if (held == window) held = -1
    }

    /** What was pressed before the scene was there. */
    private var early: Pair<String, String>? = null

    /** Until when a tap on a wall counts for nothing, see [press]. */
    private var settling: TimeMark? = null

    /** How far the page is scrolled past the chapter's top, in pixels. */
    val scrolled: Int get() = page.scroll.value - page.topOf(ToySection.Story)

    /** How far the reader is, from 0 to 7. See [StoryPlaces.read]. */
    val read: Float get() = readAt(page.scroll.value)

    /** Has the scene hear it. That is done while the stairs are placed, so that he goes in the same frame as the page. */
    fun tellRead(told: Told) = told.set("read", read)

    private fun readAt(scroll: Int): Float = places?.read((scroll - page.topOf(ToySection.Story)) / page.density) ?: 0f

    /** How far the page is scrolled where stop [n] rests. */
    private fun StoryPlaces.scrollOf(n: Int): Int = page.topOf(ToySection.Story) + (restOf(n) * page.density).roundToInt()

    /** All of those, and the chapter's end. */
    fun rests(): List<Int> = places?.run {
        List(dates.size + 1) { scrollOf(it) } + (page.topOf(ToySection.Story) + (height * page.density).roundToInt())
    }.orEmpty()

    /** Goes to where stop [n] rests; 0 is the opening. Whatever leads to a landing does it with this. */
    fun goTo(n: Int) {
        val y = (places ?: return).scrollOf(n)
        val far = abs(y - page.scroll.value) / page.density
        page.glideTo(y, millis = (450 + far / 6).toInt().coerceIn(500, 900))
    }

    /** One landing up or down. Pressed again on the way, it counts from where the page is going. */
    fun step(by: Int) = goTo((readAt(page.bound).roundToInt() + by).coerceIn(0, places?.dates?.size ?: 0))

    /** Has the toy of stop [n] do its thing. He climbs there first, if he isn't there. */
    fun play(n: Int) {
        if (n != current) goTo(n)
        tell("next", "$n")
    }

    /** Opens the window in [wall], 1 being the lowest. */
    fun open(wall: Int) = tell("press", "window,$wall")

    /**
     * Has the scene do "trip" or "door", which are at the foot of the stairs. On a phone their window may still be half under
     * the screen's edge. It comes up first.
     */
    suspend fun press(what: String) {
        val foot = places?.foot
        val under = if (foot == null) 0f else (foot + 10f) * page.density - scrolled - page.scroll.viewportSize
        if (under > 12f * page.density) {
            // The key glides away from under the finger, and a wall comes to its place. Who knocks twice doesn't mean that wall.
            settling = TimeSource.Monotonic.markNow() + 1.5.seconds
            page.glideTo(page.scroll.value + under.roundToInt(), millis = 460)
            // It is there at once with reduced motion, and may be stopped by the reader.
            while (page.gliding) withFrameNanos {}
        }
        tell("press", what)
    }

    /** Presses the scene's keys. One that is pressed before the scene is there is kept until it is. */
    private fun tell(name: String, value: String) {
        if (stage.status(Scene) == SceneStatus.Ready) stage.set(Scene, name, value) else early = name to value
    }

    fun sceneIsThere() {
        early?.let { (name, value) -> stage.set(Scene, name, value) }
        early = null
    }

    /** Has the crane take its brick back. The stage would remember it longer than this does. */
    fun forget() = stage.set(Scene, "laid", "")

    /** What the scene says that is only about the stairs. The page has words for the rest. */
    fun report(name: String, value: String) {
        when (name) {
            "stop" -> if (settling?.hasPassedNow() != false) value.toIntOrNull()?.let(::goTo)
            "fell" -> falls++
            "windows" -> {
                val now = rects(value)
                // The keyboard was on one that he has climbed past.
                if (now.getOrNull(held)?.isEmpty == true) page.landing(ToySection.Story).land()
                windows = now
            }
        }
    }
}

private enum class StairsPart { Headline, Intro, Keys, Said, Stop, Reach, Scene }

@Composable
private fun Staircase(page: ToyPageState, portfolio: Portfolio) {
    val stage = page.stage
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val ground = LocalGround.current
    val quirks = LocalQuirks.current
    val screen = LocalDensity.current
    val status = stage.status(Scene)
    val sizes = remember(m, status == SceneStatus.Off) { StorySizes(m, flat = status == SceneStatus.Off) }
    val stops = remember(portfolio) { StoryCopy.stops(portfolio) }
    val story = remember(page) { StoryState(page) }
    val told = remember(stage) { Told(stage, Scene) }
    // On a phone that is turned, he is on the same landing again.
    val place = LocalReadersPlace.current
    SideEffect { place?.restsAt(ToySection.Story, story.landings, story::rests) }
    LaunchedEffect(story, status) { if (status == SceneStatus.Ready) story.sceneIsThere() }
    // Should the page ever be put up anew, it starts from the beginning, and so must the stairs.
    DisposableEffect(story) { onDispose(story::forget) }

    val quote = remember(portfolio) { StoryCopy.quote(portfolio) }
    val headline = type.h2.copy(color = ground.ink, fontSize = sizes.headline.sp)
    val measurer = rememberTextMeasurer()
    val lines = remember(measurer, quote, headline, sizes, screen) {
        measurer.lines(quote, headline, sizes.headlineRoom * screen.density, balance = true)
    }
    // Behind the stairs, which keep clear of it. In a narrow window they are below it.
    val behind = !sizes.flat && !sizes.stacked
    ReadLast(StoryTag, last = SceneTag)
    Layout(
        content = {
            // The words go by beside the stairs, or under their window. The keyboard goes by the order all this is placed in.
            val words = Modifier.zIndex(if (sizes.stacked) 0f else 1f)
            if (behind) {
                Headline(stage, lines, headline, quote, sizes, words.layoutId(StairsPart.Headline))
            } else {
                val at = words.layoutId(StairsPart.Headline)
                ToyText(quote, headline, at, heading = true, balance = true, room = sizes.headlineRoom)
            }
            val intro = type.body.copy(color = ground.ink, fontSize = sizes.intro.sp, lineHeight = 1.38.em)
            val source = StoryCopy.source(portfolio)
            StoryText(
                "$source ${StoryCopy.Since}",
                intro,
                sizes.introRoom,
                words.layoutId(StairsPart.Intro),
                soft = ground.soft,
                from = source.length,
            )
            if (!sizes.flat) {
                Tries(story, sizes, words.layoutId(StairsPart.Keys))
                val line = type.body.copy(color = ground.soft, fontSize = sizes.said.sp)
                val said = Modifier.heightIn(min = (sizes.said * 1.5f).dp).semantics { liveRegion = LiveRegionMode.Polite }
                BasicText(StoryCopy.fell(story.falls), words.layoutId(StairsPart.Said).then(said), line)
            }
            stops.forEachIndexed { i, stop ->
                val lit = sizes.flat || sizes.loose || story.current == 0 || story.current == i + 1
                val reach = if (sizes.stacked && !sizes.loose) Modifier.reach((sizes.window + 20f - 84f).dp) else Modifier
                // In a layer of its own, or the words of all stops would be recorded anew in most frames of a scroll.
                val at = words.graphicsLayer().layoutId(StairsPart.Stop).then(reach).landing(story.landings[i])
                Stop(page, stop, i, lit, sizes, { story.play(i + 1) }, at)
            }
            if (!sizes.flat) {
                val over = Modifier.zIndex(2f).layoutId(StairsPart.Reach).along(story, sizes)
                Box(over) {
                    if (sizes.tray) Tray(story, stops, sizes, there = status == SceneStatus.Ready) else Arrows(story, stops.size)
                }
                val under = Modifier.zIndex(if (sizes.stacked) 1f else 0f).layoutId(StairsPart.Scene).testTag(SceneTag)
                Box(under.along(story, sizes, told)) {
                    // The stairs' own window has a card for its ground.
                    if (sizes.stacked) {
                        Spacer(Modifier.matchParentSize().panelBehind(stage, Scene, "card", ground.card, corner = 0.dp))
                    }
                    SceneWindow(stage, Scene, Modifier.fillMaxSize(), StoryCopy.Scene, onEvent = { name, value ->
                        story.report(name, value)
                        if (name == "me") quirks.say(StoryCopy.climber(ToySection.Story in quirks.found), middle = sizes.free)
                        val room = if (name == "window") value.toIntOrNull()?.let(StoryCopy::window) else null
                        if (room != null) quirks.say(room, 2400, middle = sizes.free)
                    }) {
                        if (sizes.stacked) RoundFoot(ground.ground)
                        Windows(story)
                        HiddenPip(page, ToySection.Story)
                    }
                }
            }
        },
        Modifier.fillMaxWidth().testTag(StoryTag),
    ) { measurables, constraints ->
        val parts = measurables.groupBy { it.layoutId }
        fun part(id: StairsPart) = parts[id]?.first()
        val title = part(StairsPart.Headline)!!.measure(if (behind) Constraints() else wide(sizes.headlineRoom))
        val intro = part(StairsPart.Intro)!!.measure(Constraints())
        val keys = part(StairsPart.Keys)?.measure(Constraints(maxWidth = px(sizes.introRoom)))
        val said = part(StairsPart.Said)?.measure(wide(sizes.introRoom))
        val stories = parts.getValue(StairsPart.Stop).map { it.measure(wide(sizes.column)) }
        val pitch = sizes.headline * headline.lineHeight.value
        val at = sizes.place(
            pitch * lines.lines.size,
            inDp(intro.height),
            inDp(keys?.height ?: 0),
            inDp(said?.height ?: 0),
            stories.map { inDp(it.height) },
        )
        story.places = at
        val rail = Constraints.fixed(constraints.maxWidth, px(at.held.endInclusive + sizes.window) - px(at.held.start))
        val over = part(StairsPart.Reach)?.measure(rail)
        val scene = part(StairsPart.Scene)?.measure(rail)
        layout(constraints.maxWidth, px(at.height)) {
            put(title, at.headline)
            put(intro, at.intro)
            if (keys != null) put(keys, at.keys)
            if (said != null) put(said, at.said)
            if (over != null) put(over, Offset(0f, at.window))
            stories.forEachIndexed { i, stop -> put(stop, at.dates[i]) }
            if (scene != null) put(scene, Offset(0f, at.window))

            // What the stairs keep clear of: the stops' column, and each line of the quote.
            told.set("stand", at.stand)
            told.set("heading", if (behind) at.heading(lines.lines.map { inDp(it.size.width) }, pitch) else "")
        }
    }
}

/**
 * Stays in the window while the stops go by. What follows in the chain is as tall as the window on the stairs, and this as the
 * way it goes. With [told], the scene hears how far the reader is in the same frame.
 */
private fun Modifier.along(story: StoryState, sizes: StorySizes, told: Told? = null) = layout { measurable, constraints ->
    val height = px(sizes.window)
    val held = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
    layout(held.width, constraints.maxHeight) {
        val from = px(story.places?.window ?: 0f)
        // In a layer of its own, or a scroll would have the whole page around it recorded anew in each frame.
        held.placeWithLayer(0, if (sizes.loose) 0 else pinnedAt(story.scrolled - from, constraints.maxHeight - height))
        if (told != null) story.tellRead(told)
    }
}

/** The quote, whose opening mark hangs out into the margin, so its lines start under each other. */
@Composable
private fun Headline(stage: Stage, lines: ToyLines, style: TextStyle, whole: String, sizes: StorySizes, modifier: Modifier) {
    val rows = lines.text.split('\n')
    Layout(
        content = {
            WordsBehind(stage, Scene, "quote", rows.first(), style, Modifier.outlined(words = true))
            if (rows.size > 1) {
                WordsBehind(stage, Scene, "rest", rows.drop(1).joinToString("\n"), style, Modifier.outlined(words = true))
            }
        },
        // One sentence, not two.
        modifier.clearAndSetSemantics {
            heading()
            text = AnnotatedString(whole)
        },
    ) { measurables, _ ->
        val parts = measurables.map { it.measure(Constraints()) }
        val pitch = sizes.headline * style.lineHeight.value
        layout(parts.maxOf { it.width }, px(pitch * rows.size)) {
            put(parts[0], Offset(-sizes.hang, 0f))
            if (parts.size > 1) put(parts[1], Offset(0f, pitch))
        }
    }
}

/** The two things to try before the climb. */
@Composable
private fun Tries(story: StoryState, sizes: StorySizes, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val gap = sizes.keyGap.dp
    FlowRow(modifier, Arrangement.spacedBy(gap), Arrangement.spacedBy(gap)) {
        ToyKey(
            StoryCopy.TryTwo,
            { scope.launch { story.press("trip") } },
            plastic = Plastic(Toy.Persimmon, Toy.Ink),
            sides = sizes.keySides.dp,
        )
        ToyKey(StoryCopy.Knock, { scope.launch { story.press("door") } }, plastic = Plastic.White, sides = sizes.keySides.dp)
    }
}

/** What is told on one landing. While another is read it isn't [lit], and steps back. */
@Composable
private fun Stop(
    page: ToyPageState,
    stop: StoryStop,
    index: Int,
    lit: Boolean,
    sizes: StorySizes,
    onPlay: () -> Unit,
    modifier: Modifier,
) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    val ink = animateColorAsState(if (lit) ground.ink else ground.soft, timed(400))
    Column(modifier) {
        Row(Modifier.fillMaxWidth().heightIn(min = 50.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Tile(stop, index, lit, sizes)
            if (!sizes.flat && !sizes.loose) PlayKey(stop.toy, lit, sizes, onPlay)
        }
        val room = sizes.column
        val title = type.h2.copy(fontSize = sizes.title.sp, letterSpacing = (-0.024).em)
        val under = Modifier.padding(top = sizes.titleTop.dp, bottom = sizes.titleFoot.dp)
        StoryText(stop.title, title, room, under, { ink.value }, heading = true, balance = true)
        val first = type.body.copy(fontSize = sizes.first.sp, lineHeight = 1.34.em, letterSpacing = (-0.006).em)
        val body = type.body.copy(fontSize = sizes.body.sp)
        stop.parts.forEachIndexed { i, part ->
            val gap = Modifier.padding(top = if (i == 0) 0.dp else 14.dp)
            val link = part.link?.let { wordLink(page, it) }
            StoryText(part.text, if (i == 0) first else body, room, gap, { ink.value }, link = link)
        }
        if (stop.quote != null) {
            val quote = type.body.copy(
                fontSize = sizes.quote.sp,
                lineHeight = 1.22.em,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.015).em,
            )
            StoryText(stop.quote, quote, room, Modifier.padding(top = 24.dp), { ink.value }, balance = true)
            val source = type.body.copy(color = ground.soft, fontSize = 15.sp)
            ToyText(stop.source, source, Modifier.padding(top = 8.dp), room = room)
        }
    }
}

@Composable
private fun wordLink(page: ToyPageState, link: StoryLink): WordLink {
    val site = link.url?.let { opens(it) }
    return WordLink(link.words) { if (site != null) site() else link.chapter?.let(page::open) }
}

/** A stop's date, in the colour of its wall on the stairs. */
@Composable
private fun Tile(stop: StoryStop, index: Int, lit: Boolean, sizes: StorySizes) {
    val ground = LocalGround.current
    val (tile, words) = tileOf(index)
    val cap = animateColorAsState(if (lit) tile else ground.card, timed(400))
    val on = animateColorAsState(if (lit) words else ground.soft, timed(400))
    Box(
        Modifier
            .outlined(corner = 15.dp)
            .drawBehind { drawRoundRect(cap.value, cornerRadius = CornerRadius(15.dp.toPx())) }
            .clearAndSetSemantics { text = AnnotatedString(stop.spoken) }
            .heightIn(min = 50.dp)
            .padding(start = 18.dp, end = 18.dp, top = 1.dp),
        Alignment.Center,
    ) {
        val style = LocalToyType.current.h2.copy(fontSize = sizes.date.sp, lineHeight = 1.5.em, letterSpacing = (-0.02).em)
        BasicText(stop.date, style = style, color = { on.value }, softWrap = false)
    }
}

/** What a landing's tile is moulded from, and what is written on it. */
private fun tileOf(stop: Int): Pair<Color, Color> = when (stop) {
    0, 5 -> Toy.Cobalt to Toy.White
    1 -> Toy.Butter to Toy.Ink
    2 -> chapterOf(ToySection.Shelf).day.ground to Toy.Ink
    3, 4 -> chapterOf(ToySection.Modules).day.ground to Toy.Ink
    else -> Toy.Persimmon to Toy.Ink
}

/** The key that plays with the toy on a landing. It steps back with its words, but not while somebody is about to press it. */
@Composable
private fun PlayKey(label: String, lit: Boolean, sizes: StorySizes, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    val here = lit || hovered || (focused && LocalInputModeManager.current.inputMode == InputMode.Keyboard)
    ToyKey(
        label,
        onClick,
        Modifier.hoverable(source).onFocusChanged { focused = it.isFocused }.outlined(corner = 16.dp),
        if (here) Plastic.White else Plastic(lit(Color(0xFFFBFBF8), LocalGround.current.card), LocalGround.current.soft, lit(Color(0xFFD9DAD6), Night.KeySide)),
        LocalToyType.current.key.copy(fontSize = sizes.toyText.sp),
        minHeight = 46.dp,
        sides = sizes.toySides.dp,
    )
}

/**
 * A key for each landing, in a tray at the window's foot. It comes up with the first of them, once the stairs are [there], and
 * whenever the keyboard is on it. It makes room for a message.
 */
@Composable
private fun BoxScope.Tray(story: StoryState, stops: List<StoryStop>, sizes: StorySizes, there: Boolean) {
    if (!there) return
    val quirks = LocalQuirks.current
    var focused by remember { mutableStateOf(false) }
    val up = story.current > 0 || (focused && LocalInputModeManager.current.inputMode == InputMode.Keyboard)
    // Where the page's bar is a strip, messages come up under that.
    val hush = sizes.m.linked && quirks.saying && !quirks.byPip
    val y = animateFloatAsState(trayDown(up, hush), timed(450, Slide))
    val box = lit(Toy.Ink, LocalGround.current.card)
    Row(
        Modifier
            .align(Alignment.BottomEnd)
            .padding(end = sizes.m.gutter, bottom = sizes.m.lap + 22.dp)
            // It is where it should be, or on its way there. The page needn't move for it.
            .reach(null)
            .onFocusChanged { focused = it.hasFocus }
            .graphicsLayer { translationY = y.value.dp.toPx() }
            .drawBehind { drawRoundRect(box, cornerRadius = CornerRadius(24.dp.toPx())) }
            // Nothing in the scene is pressed through it.
            .pointerInput(Unit) {}
            .semantics { contentDescription = StoryCopy.Landings }
            .padding(start = 9.dp, end = 9.dp, top = 9.dp, bottom = 14.dp),
        Arrangement.spacedBy(sizes.trayGap.dp),
    ) {
        stops.forEachIndexed { i, stop -> LandingKey(stop, here = story.current == i + 1, sizes) { story.goTo(i + 1) } }
    }
}

private val Slide = CubicBezierEasing(0.2f, 1.2f, 0.4f, 1f)

/** The way to one landing. The key of the one the climber is on stays down, but still leads to where its stop starts. */
@Composable
private fun LandingKey(stop: StoryStop, here: Boolean, sizes: StorySizes, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.pressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val low = here || pressed
    val down = animateFloatAsState(if (low) 5f else if (hovered) 2f else 0f, timed(120))
    val inside = Shadow(5.dp, Color.Black.copy(alpha = 0.18f), offset = DpOffset(0.dp, 2.dp))
    val plastic = if (here) HereKey else if (LocalNight.current) Plastic.Pale.lit() else TrayKey
    Box(
        Modifier
            .press(source, onClick, role = Role.RadioButton)
            .picked(here)
            .semantics { contentDescription = stop.spoken }
            .graphicsLayer { translationY = down.value.dp.toPx() }
            .focusRing(source, corner = 14.dp, color = Toy.Butter)
            .moulded(plastic, 14.dp) { down.value }
            .then(if (low) Modifier.innerShadow(RoundedCornerShape(14.dp), inside) else Modifier)
            .heightIn(min = 44.dp)
            .padding(horizontal = sizes.traySides.dp),
        Alignment.Center,
    ) {
        val style = LocalToyType.current.key.copy(color = plastic.on, fontSize = sizes.trayText.sp)
        BasicText(stop.date, Modifier.raised().clearAndSetSemantics {}, style, softWrap = false)
    }
}

private val TrayKey = Plastic(Toy.White, Toy.Ink, Color(0xFFA9ABAD))
private val HereKey = Plastic(Toy.Persimmon, Toy.Ink, Color(0xFFA83219))

/** One landing down and one up, where there is no room for the tray. */
@Composable
private fun BoxScope.Arrows(story: StoryState, last: Int) {
    Row(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 20.dp), Arrangement.spacedBy(10.dp)) {
        for ((by, label) in listOf(-1 to StoryCopy.Down, 1 to StoryCopy.Up)) {
            // It goes grey at its end of the stairs, but keeps the keyboard.
            val done = story.current == if (by < 0) 0 else last
            ToyKey(
                { story.step(by) },
                Modifier.width(48.dp).semantics {
                    contentDescription = label
                    if (done) disabled()
                },
                if (done) Plastic.White.lit().copy(on = lit(Color(0xFFA9ABAD), Color(0xFF6C6D73))) else Plastic.White,
                sides = 0.dp,
            ) { Arrow(by, it.color) }
        }
    }
}

/** Up for 1, down for -1. */
@Composable
private fun Arrow(way: Int, color: Color) {
    Spacer(
        Modifier.size(22.dp).drawBehind {
            val u = size.width / 24f
            fun y(down: Float) = (12f - way * down) * u
            val path = Path().apply {
                moveTo(12f * u, y(-8f))
                lineTo(12f * u, y(7f))
                moveTo(5f * u, y(0.5f))
                lineTo(12f * u, y(7.5f))
                lineTo(19f * u, y(0.5f))
            }
            drawPath(path, color, style = Stroke(3.2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        },
    )
}

/** Rounds the lower corners of the stairs' own window with the [ground] around it. */
@Composable
private fun BoxScope.RoundFoot(ground: Color) {
    Spacer(
        Modifier.matchParentSize().drawWithCache {
            val r = StorySizes.Corner.dp.toPx()
            // A pixel lower than the window, which may end between two.
            val foot = Path().apply { addRect(Rect(0f, size.height - r, size.width, size.height + 1f)) }
            val round = CornerRadius(r)
            val window = Path().apply {
                val all = Rect(Offset(0f, -r), Size(size.width, size.height + r))
                addRoundRect(RoundRect(all, bottomLeft = round, bottomRight = round))
            }
            val corners = Path.combine(PathOperation.Difference, foot, window)
            onDrawBehind { drawPath(corners, ground) }
        },
    )
}

/** The keyboard's way to the windows in the walls. */
@Composable
private fun BoxScope.Windows(story: StoryState) {
    StoryCopy.Windows.forEachIndexed { i, label ->
        val at = story.windows.getOrNull(i)
        if (at == null || at.isEmpty) return@forEachIndexed
        val place = Modifier.onFocusChanged { story.hold(i, it.isFocused) }.placed { at }
        key(i) { SceneKey(label, corner = 14.dp, { story.open(i + 1) }, place) }
    }
}

/**
 * Has whatever the keyboard lands on in here stop [more] further down than anywhere else on the page: not under the window that
 * lies over it. With null the page doesn't move for it at all.
 */
private fun Modifier.reach(more: Dp?): Modifier = this then ReachElement(more)

private data class ReachElement(val more: Dp?) : ModifierNodeElement<ReachNode>() {
    override fun create() = ReachNode(more)
    override fun update(node: ReachNode) {
        node.more = more
    }
}

private class ReachNode(var more: Dp?) : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        val more = more ?: return
        bringIntoView {
            val part = boundsProvider() ?: return@bringIntoView null
            val at = requireLayoutCoordinates().localPositionOf(childCoordinates, part.topLeft)
            Rect(at.x, at.y - with(requireDensity()) { more.toPx() }, at.x + part.width, at.y + part.height)
        }
    }
}
