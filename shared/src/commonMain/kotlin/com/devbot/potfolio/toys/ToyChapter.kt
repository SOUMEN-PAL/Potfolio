package com.devbot.potfolio.toys

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.content.ToyCopy
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.chapterGround
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** CSS's `ease`, which every colour and fade on the page changes with. */
internal val CssEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/** A little past the end and back, for things that pop into place. */
internal val Springy = CubicBezierEasing(0.2f, 1.5f, 0.4f, 1f)

/** How a browser scrolls to where a link leads: off quickly, and slower and slower as it gets there. */
private val Smooth = CubicBezierEasing(0.4f, 0f, 0f, 1f)

/** How long a browser takes to scroll so [far], in dp: longer for a longer way, up to a second and a half. */
internal fun smoothMillis(far: Float): Int = (sqrt(abs(far)).coerceAtMost(90f) / 60f * 1000f).roundToInt()

/** How far down the page is, where its chapters are, and the way to them. */
@Stable
class ToyPageState(
    val stage: Stage,
    val scroll: ScrollState,
    private val scope: CoroutineScope,
    internal val reduced: Boolean,
) {
    /** Kept up to date by the page. It changes with the browser's zoom, and on another screen. */
    var density by mutableFloatStateOf(1f)

    /** False once it is known that there will be no 3D. The page then says in words what the scenes show. */
    val has3d: Boolean get() = stage.status(ToySection.Top.id) != SceneStatus.Off

    /** The page was there before the opening's phone. What belongs to that then comes softly, for the visitor sees it come. */
    internal var openedFirst = false

    /** Pulls the cord of the light, as long as it hangs in the window. */
    internal var pullCord: (() -> Unit)? = null

    /** How the chapters come onto the page. They are all there, unless the page says otherwise. */
    internal var joining = Joining(atTop = false).apply { finish() }

    /** Where each chapter starts, in pixels down the page. The stand-in is under the chapter it stands in for. */
    private val tops = mutableStateMapOf<ToySection, Int>()

    /** The chapter behind the nav, whose colours the nav takes. */
    val under: ToySection by derivedStateOf {
        val placed = tops.entries.sortedBy { it.value }
        placed.getOrNull(chapterUnder(placed.map { it.value }, scroll.value, line = (44 * density).roundToInt()))?.key ?: ToySection.Top
    }

    fun placed(section: ToySection, top: Int) {
        tops[section] = top
    }

    private val landings = ToySection.entries.associateWith { Landing() }

    internal fun landing(section: ToySection): Landing = landings.getValue(section)

    fun topOf(section: ToySection): Int = tops[section] ?: 0

    /** The page is as long as it will be. */
    internal val whole: Boolean get() = topOf(lastChapter) > 0

    /** What waits for the page to be [whole], the first one first. */
    private val waiting = ArrayDeque<() -> Unit>()

    /** The page is about to go somewhere, but can't yet. */
    internal val held: Boolean get() = waiting.isNotEmpty()

    /** Does [go], for which the page has to be [whole], and first has all chapters come that are still missing. */
    internal fun whenWhole(go: () -> Unit) {
        // What was asked for later must not come before what still waits, or the page would end at the wrong one.
        if (whole && !held) return go()
        waiting += go
        if (waiting.size > 1) return
        joining.finish()
        scope.launch {
            snapshotFlow { whole }.first { it }
            while (held) waiting.removeFirst()()
        }
    }

    /**
     * Goes to [section] as a link in a web page does. It only changes the address: the page hears of that, as it does of one
     * typed by hand, and goes there (see ToyPage). The same address again is no change.
     */
    fun open(section: ToySection) {
        if (address() == section.id) arrive(section) else setAddress(section.id)
    }

    /** Goes to [section], or to the stand-in while it isn't built, and the keyboard with it. */
    internal fun arrive(section: ToySection) {
        val shown = if (chapterOf(section).draw != null) section else nextChapter ?: section
        stage.aim(shown.id)
        // Pressed behind the loading screen, before the chapter has joined the page: it goes there as soon as it has.
        if (shown !in tops) {
            glide?.cancel()
            glide = scope.launch {
                snapshotFlow { shown in tops }.first { it }
                scroll.scrollTo(topOf(shown))
                landing(shown).land()
            }
            return
        }
        glideTo(topOf(shown))
        landing(shown).land()
    }

    private var goal = 0
    private var glide: Job? = null

    /** The page is on its way to a chapter, or a key's step on. */
    internal val gliding: Boolean get() = glide?.isActive == true

    /** Where a swipe is taking the page. */
    private var carried: Int? = null

    /** Where the page is, or where it is on its way to. */
    internal val bound: Int get() = if (gliding) goal else carried ?: scroll.value

    /** Where the page comes to rest while a chapter shows one thing after the other in one place. Null while none does. */
    internal val stops: Stops? get() = stopsNow()
    internal var stopsNow: () -> Stops? = { null }

    /** Something is held down on the page, and where the page was when that began. */
    internal var pressed by mutableStateOf(false)
        private set
    internal var touch = Touch(0f)
        private set

    internal val heading = Heading(scroll.value)

    /** The page was last moved by a wheel, and no finger was on it since. */
    internal var wheeled = false
        private set

    /** Something is [down] on the page now, or nothing any more. Only a [finger] moves it: a mouse's key does not, right after its wheel. */
    internal fun press(down: Boolean, finger: Boolean) {
        if (down && !pressed) touch = Touch(scroll.value.toFloat(), to = bound.toFloat())
        if (down && finger) wheeled = false
        pressed = down
    }

    internal fun wheel() {
        wheeled = true
    }

    /**
     * Has [move] take the page to [y] at the end of a swipe. What Compose does for screen readers may end that halfway, see [slack].
     * Then it glides the rest, unless it was the reader who stopped it or sent the page somewhere else.
     */
    internal suspend fun carriedTo(y: Int, move: suspend () -> Unit) {
        // Two that move the page would take it too far.
        glide?.cancel()
        carried = y
        var there = false
        try {
            move()
            there = true
        } finally {
            carried = null
            if (!there && !pressed && !wheeled && !gliding) glideTo(y)
        }
    }

    /**
     * Moves the page [by] so many pixels, as a key does, or on to the next of its [stops]. One pressed again before the page is there
     * adds to it. One that is [held] down waits at each of the stops, or it would be past them all in no time.
     */
    fun nudge(by: Float, held: Boolean = false) {
        val at = bound.toFloat()
        if (held && gliding && stops?.has(at) == true) return
        val stop = stops?.takeIf { abs(by) <= it.window }?.next(at, at + by)
        if (stop != null) glideTo(stop.roundToInt(), millis = 320) else glideTo((at + by).roundToInt(), millis = 180)
    }

    /** Moves the page to [y] as a browser does when a link leads there. */
    fun glideTo(y: Int) = glideTo(y, smoothMillis((y.coerceIn(0, scroll.maxValue) - scroll.value) / density), Smooth)

    fun glideTo(y: Int, millis: Int, easing: Easing = EaseInOut) {
        goal = y.coerceIn(0, scroll.maxValue)
        stay = null
        glide?.cancel()
        glide = scope.launch { if (reduced) scroll.scrollTo(goal) else scroll.glideTo(goal, millis, easing) }
    }

    /** A key that moves the page [by] so much is one for its [stops], where it is now. */
    internal fun stopsKey(by: Float): Boolean {
        val stops = stops ?: return false
        val at = bound.toFloat()
        return gliding && stops.has(at) || stops.next(at, at + by) != null
    }

    /** Moves the page to [y] for something to be seen there. It stays, though that may be between two of its [stops]. */
    internal fun glideToSee(y: Int) {
        glideTo(y)
        stay = goal
    }

    private var stay: Int? = null
    internal fun staysAt(y: Int): Boolean = stay?.let { abs(y - it) < slack } == true

    /**
     * Fewer pixels than this are no move of anybody's. While the page moves, Compose sets its element for screen readers to where the
     * page is about once a second. That knows no parts of a dp, and the page is moved by what is missing.
     */
    internal val slack: Float get() = maxOf(density, 2f)

    /** Is at [y] from now on, and no longer on its way to anywhere. */
    internal fun jumpTo(y: Int) {
        glide?.cancel()
        stay = null
        scroll.dispatchRawDelta((y - scroll.value).toFloat())
        heading.put(scroll.value)
    }
}

/**
 * As `animateScrollTo`, but without holding on to the scroll. While something does, Compose takes a finger put down anywhere as
 * one that stops it, and the key under it does nothing. The reader's own scrolling still ends this.
 */
private suspend fun ScrollState.glideTo(goal: Int, millis: Int, easing: Easing) = coroutineScope {
    var at = value.toFloat()
    animate(at, goal.toFloat(), animationSpec = tween(millis, easing = easing)) { y, _ ->
        // Not where this left it, so the reader has scrolled. isScrollInProgress doesn't tell: about once a second Compose sets its
        // element for screen readers to where the page is, which knows no parts of a dp, and scrolls the page by what is missing.
        if (abs(value - at) > 8f) this@coroutineScope.cancel() else at += dispatchRawDelta(y - at)
    }
}

/** The last of the chapters starting at [tops] that has reached [line] below the window's top, with the page [scrolled]. */
internal fun chapterUnder(tops: List<Int>, scrolled: Int, line: Int): Int =
    tops.indexOfLast { it - scrolled <= line }.coerceAtLeast(0)

/** How far down its chapter a pinned element is, [scrolled] past the chapter's top, with [room] to slide in. */
internal fun pinnedAt(scrolled: Int, room: Int): Int = scrolled.coerceIn(0, room.coerceAtLeast(0))

/**
 * One chapter of the page on its own ground, which everything inside takes its colours from. Each
 * but the first lies over the end of the one before it, with round top corners.
 */
@Composable
fun ToyChapter(
    page: ToyPageState,
    section: ToySection,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val night = LocalNight.current
    val ground = chapterOf(section).ground(night)
    SideEffect { page.stage.night(section.id, night) }
    val corner = if (section == ToySection.Top) 0.dp else LocalToyMetrics.current.lap
    Box(
        Modifier
            .joins(page.joining, section, corner)
            .then(modifier)
            .fillMaxWidth()
            .testTag(chapterTag(section))
            .landing(page.landing(section))
            .onPlaced { page.placed(section, it.positionInParent().y.roundToInt()) }
            // Nothing sticks out of a chapter, and with an edge it is passed over whole while it is out of the window. Without
            // one every frame of a scroll drew all chapters, which a slow computer couldn't keep up with.
            .clipToBounds()
            .chapterGround(page.stage, section.id, ground.ground, corner),
    ) {
        CompositionLocalProvider(LocalGround provides ground) { content() }
    }
}

/** What the chapter is called in the tree for screen readers (see ReadLast). */
internal fun chapterTag(section: ToySection): String = "toy-${section.id}"

/**
 * Keeps what it holds at the window's top while its chapter goes by, as CSS's `position: sticky`
 * does. Put it on an element as tall as the chapter; what follows in the chain is [height] pixels tall.
 *
 * The scroll is read while placing, so a scroll moves it in the same frame and recomposes nothing. It is held in a layer
 * of its own, which a scroll only moves: without one, all that the chapter shows would be drawn again.
 */
internal fun Modifier.pinned(page: ToyPageState, section: ToySection, height: Int): Modifier = layout { measurable, constraints ->
    val held = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
    val rail = constraints.maxHeight
    layout(held.width, rail) {
        held.placeWithLayer(0, pinnedAt(page.scroll.value - page.topOf(section), rail - height))
    }
}

/** The page's column for words: at most 1400 dp wide, and a gutter in from the window's edges. */
@Composable
internal fun BoxScope.Wrap(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val gutter = LocalToyMetrics.current.gutter
    Column(Modifier.align(Alignment.TopCenter).widthIn(max = 1400.dp).fillMaxWidth().padding(horizontal = gutter).then(modifier)) { content() }
}

/** Stands in for [section] until it is built. As tall as the window, so the chapter before can be scrolled out. */
@Composable
internal fun ComingChapter(page: ToyPageState, section: ToySection) {
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    ToyChapter(page, section, Modifier.heightIn(min = m.height.dp)) {
        val ground = LocalGround.current
        Wrap(Modifier.padding(top = m.space, bottom = m.space + m.lap)) {
            ToyText(section.label, type.h2.copy(color = ground.ink), heading = true, balance = true)
            ToyText(
                ToyCopy.Unbuilt,
                type.lead.copy(color = ground.soft),
                Modifier.padding(top = 22.dp),
                maxCh = 56f,
            )
        }
    }
}
