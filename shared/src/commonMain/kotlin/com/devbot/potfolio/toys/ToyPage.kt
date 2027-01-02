package com.devbot.potfolio.toys

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.zIndex
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.ToyCopy
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.content.toyPlace
import com.devbot.potfolio.platform.hideHtmlLoader
import com.devbot.potfolio.stage.Headings
import com.devbot.potfolio.stage.LocalHeadings
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.rememberStage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * The page: one column of chapters, each a machine on its own flat ground, under a floating nav.
 * The machines are drawn by the platform behind the page (see Stage).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ToyPage(portfolio: Portfolio, finds: Finds) {
    val stage = rememberStage()
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val reduced = LocalReducedMotion.current
    val density = LocalDensity.current.density
    val m = LocalToyMetrics.current
    // Who opens the page at its top is to see the opening as soon as it can be; who comes to another place on it needs what is above.
    val joining = remember { Joining(atTop = keptPlace() <= 0f && toyPlace(address()) == null) }
    val page = remember(stage, scroll, scope, reduced) { ToyPageState(stage, scroll, scope, reduced) }
    page.density = density
    page.joining = joining
    val lights = remember { Lights(keptNight()) }
    val quirks = remember(stage, scope, reduced, finds) { Quirks(stage, PipFace(reduced, scope), scope, finds) }
    val pointer = remember { PointerTrail() }
    val keys = remember { Landing() }
    val pip = remember { FocusRequester() }
    val input = LocalInputModeManager.current
    val belowNav = remember(input) { BelowNav(84f, foot = 96f, line = 40f, keys = { input.inputMode == InputMode.Keyboard }) }
    belowNav.density = density
    val place = remember(page) { ReadersPlace(page) }
    val headings = remember(page) { Headings() }
    // For another height, too. Many chapters are as tall as the window, so whatever takes some of it, such as a phone's keyboard in
    // some browsers, makes all of them shorter, and what is under them is somewhere else.
    remember(place, m.width, m.height, density, page.has3d) { place.hold() }

    LaunchedEffect(stage) {
        if (!joining.atTop) {
            while (!joining.done) {
                withFrameNanos { }
                joining.chapter()
            }
            // Who comes with an address opens the page at its place, and who reloads it, or comes back to it, at theirs.
            snapshotFlow { page.whole }.first { it }
            val kept = keptPlace()
            if (kept >= 0f) page.jumpTo((kept * page.density).roundToInt()) else page.follow(address(), place, glide = false)
        }
        // The loading screen stays until the 3D that the visitor came for is built. Not for long: the words are here. In a chapter
        // unpainted toys stand in for it, but the opening takes the phone over from the loading screen, and that one is painted.
        val met = withTimeoutOrNull(if (joining.atTop) OpeningWaits else ChapterWaits) { snapshotFlow { stage.status(page.under.id) }.first { it != SceneStatus.Loading } }
        page.openedFirst = met == null || !joining.atTop
        hideHtmlLoader()
        // All eyes are on the phone until it has landed. Then the others come, with room between them. While the visitor scrolls
        // only those come that are needed soon: all at once made the page stutter for two seconds on a slow phone.
        val at = { scroll.value.takeIf { scroll.maxValue - it > scroll.viewportSize * WindowsAhead } }
        joining.rest(at) { if (it > 0) RoomMillis else LandingMillis }
        while (!joining.done) {
            withFrameNanos { }
            joining.step()
            if (joining.between) joining.rest(at) { RoomMillis }
        }
        // From now on the phone only comes anew if it was taken down for want of room.
        page.openedFirst = true
    }
    DisposableEffect(page, place) {
        val left = LeftAt(address())
        val stop = onAddress {
            // Some lead into the page as plain HTML too, which is hidden, and there the browser put the keyboard.
            focusPage()
            val now = address()
            val go = {
                val y = left.to(now, page.bound)
                if (y != null) page.glideTo(y) else page.follow(now, place)
            }
            if (joining.atTop) page.whenWhole(go) else go()
        }
        // Who reloads the page before it has gone to its place would lose that.
        val forget = keepPlace { if (!page.held && (joining.atTop || page.whole)) page.bound / page.density else -1f }
        onDispose {
            stop()
            forget()
        }
    }
    LaunchedEffect(Unit) {
        // So that the keys scroll the page before anything on it was clicked.
        focusPage()
        keys.land()
        println(ToyCopy.Console)
    }
    LightSwitch(page, lights)
    LaunchedEffect(scroll, quirks) {
        var last = scroll.value
        snapshotFlow { scroll.value }.collect {
            if (it != last) quirks.pip.ride((it - last) / page.density)
            last = it
        }
    }
    RestAtStops(page)
    val closePanel = {
        quirks.panelOpen = false
        pip.requestFocus()
        Unit
    }
    val window = m.height * density
    val line = 40f * density
    // The key that is held down: the browser goes on sending it.
    var down by remember { mutableStateOf<Key?>(null) }
    fun scrolled(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) {
            if (event.key == down) down = null
            return false
        }
        val held = event.key == down
        down = event.key
        if (event.key == Key.Escape && quirks.panelOpen) {
            closePanel()
            return true
        }
        val by = keyedScroll(event.key, event.isShiftPressed, window, line) ?: return false
        // While the page isn't as long as it will be yet, its end would be in the middle.
        when {
            joining.atTop && (event.key == Key.MoveEnd || page.held) -> page.whenWhole { page.nudge(by) }
            joining.atTop || page.whole -> page.nudge(by, held)
        }
        return true
    }
    ReadLast(PageTag, last = ChaptersTag)
    ForScreenReaders(ChaptersTag, opening = chapterTag(ToySection.Top), links = LinksTag)

    CompositionLocalProvider(LocalQuirks provides quirks, LocalBringIntoViewSpec provides belowNav) {
        Box(
            Modifier
                .fillMaxSize()
                .testTag(PageTag)
                .pointerInput(quirks, density) {
                    awaitPointerEventScope {
                        while (true) {
                            // On the way down, whoever takes it. This only looks.
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.type == PointerEventType.Scroll) page.wheel()
                            else page.press(event.changes.any { it.pressed }, finger = event.changes.any { it.pressed && it.type != PointerType.Mouse })
                            val at = event.changes.firstOrNull()?.position ?: continue
                            if (event.type == PointerEventType.Exit) continue
                            quirks.pip.watch(at / density)
                            pointer.move(at / density, shown = quirks.pointer)
                        }
                    }
                }
                .onPreviewKeyEvent { event ->
                    if (keyedScroll(event.key, shift = false, window = 0f, line = 0f) == null) joining.hurry()
                    quirks.pip.wake()
                    false
                }
                .onKeyEvent(::scrolled)
                .landing(keys)
                .pictured(stage, lights),
        ) {
            // First for the keyboard, though drawn over the page. ReadLast makes it so for screen readers.
            Lit(page.has3d && lights.nightIn(page.under)) {
                ToyNav(page, quirks, lights, portfolio.profile.name, pip, Modifier.zIndex(1f))
                // Always here, since it leaves by itself.
                Box(Modifier.zIndex(3f).fillMaxSize()) { DeveloperOptions(quirks, onOpen = page::open, onClose = closePanel) }
                Box(Modifier.zIndex(4f).fillMaxSize()) { Toast(quirks, scroll, headings) }
            }
            CompositionLocalProvider(LocalReadersPlace provides place, LocalHeadings provides headings) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .testTag(ChaptersTag)
                        .heldAtStops(page)
                        .verticalScroll(scroll, flingBehavior = rememberStopFling(page))
                        // With the focus on something in it, Compose would scroll it by a whole window with these two, past its stops.
                        .onKeyEvent { event ->
                            val by = if (event.key == Key.PageDown || event.key == Key.PageUp) keyedScroll(event.key, false, window, line) else null
                            by != null && event.type == KeyEventType.KeyDown && page.stopsKey(by) && scrolled(event)
                        }
                        .onGloballyPositioned(place::restore),
                    Arrangement.spacedBy(-m.lap),
                ) {
                    for (section in ToySection.entries.take(joining.chapters)) {
                        val draw = chapterOf(section).draw
                        // The cord hangs among the toys: without 3D nobody could pull it, and it is day.
                        Lit(page.has3d && lights.nightIn(section)) {
                            if (draw != null) draw(page, portfolio) else if (section == nextChapter) ComingChapter(page, section)
                        }
                    }
                }
            }
            Box(Modifier.zIndex(2f).fillMaxSize()) { DeveloperOverlay(quirks, pointer) }
        }
    }
}

/**
 * Listens to the cord in the opening. What is on screen goes along at once, and the chapters after it one by one when the light has
 * come or gone, or as soon as the visitor goes there.
 */
@Composable
private fun LightSwitch(page: ToyPageState, lights: Lights) {
    DisposableEffect(page, lights) {
        onDispose(
            page.stage.listen(ToySection.Top.id) { name, value ->
                when (name) {
                    "light" -> {
                        lights.turn(night = value == "off", here = ToySection.Top)
                        keepNight(lights.night)
                    }
                    "turning" -> {
                        lights.turning = value == "1"
                        if (!lights.turning) lights.shown = false
                    }
                    "still" -> {
                        lights.shown = true
                        lights.pictures = value.toIntOrNull() ?: 0
                    }
                }
            },
        )
    }
    LaunchedEffect(page, lights, lights.night) {
        val from = page.scroll.value
        while (true) {
            val next = lights.waiting(page.under).firstOrNull() ?: break
            snapshotFlow { !lights.turning || page.scroll.value != from }.first { it }
            withFrameNanos { }
            lights.tell(next)
            withFrameNanos { }
        }
    }
}

/** Says so when the page draws itself for a picture that the scene asked for: only then, and in that frame, is there something on its canvas. */
private fun Modifier.pictured(stage: Stage, lights: Lights): Modifier = drawBehind {
    val asked = lights.pictures
    if (asked != lights.taken) stage.set(ToySection.Top.id, "drawn", asked.toFloat())
    lights.taken = asked
}

/** Goes where an [address] leads, on a [glide] or at once, and the keyboard with it. One that leads nowhere does nothing. */
private fun ToyPageState.follow(address: String, places: ReadersPlace, glide: Boolean = true) {
    val (chapter, stop) = toyPlace(address) ?: return
    val y = places.restOf(chapter, stop).takeIf { stop > 0 }
    if (y == null && glide) return arrive(chapter)
    if (glide) glideTo(y ?: 0) else jumpTo(y ?: topOf(chapter))
    (places.landingOf(chapter, stop) ?: landing(chapter)).land()
}

/**
 * Where the page was left at an address that is no place on it: the empty one, or one that leads nowhere. Back to that is back to
 * there, as a browser does it. [before] is the address it opens with.
 */
internal class LeftAt(private var before: String) {
    private val places = mutableMapOf("" to 0)

    /** The address is [now] another one, with the page at [y]. Returns where to go, or null if the address has to say it. */
    fun to(now: String, y: Int): Int? {
        if (toyPlace(before) == null) places[before] = y
        before = now
        return places[now]
    }
}

/** The one the page ends with: a stand-in while not all are built. */
internal val lastChapter: ToySection get() = nextChapter ?: ToySection.entries.last()

/** How long the loading screen waits for the opening's 3D, in ms. A slow phone needs 1.7 s, and would show bare ground for that long. */
private const val OpeningWaits = 2_500L

/** The same for a chapter's. */
private const val ChapterWaits = 700L

/** From when the loading screen begins to leave until the phone has landed and its toys hang still (see scenes/top.js), in ms. */
private const val LandingMillis = 3_000L

/** Between two chapters that join the page while it is looked at, in ms. */
private const val RoomMillis = 120L

/** With less than so many windows of the page left below, the next chapter is needed soon. */
private const val WindowsAhead = 2.5f

private const val PageTag = "toy-page"
private const val ChaptersTag = "toy-chapters"

/** How far a [key] scrolls the page, as it would a web page; null for any other key. */
internal fun keyedScroll(key: Key, shift: Boolean, window: Float, line: Float): Float? = when (key) {
    Key.DirectionDown -> line
    Key.DirectionUp -> -line
    Key.PageDown -> window * 0.875f
    Key.PageUp -> window * -0.875f
    Key.Spacebar -> window * (if (shift) -0.875f else 0.875f)
    Key.MoveHome -> -1e7f
    Key.MoveEnd -> 1e7f
    else -> null
}

/**
 * Whatever the keyboard lands on stops [nav] dp down, below the floating nav, not under it. What comes up from under the
 * window's foot comes [foot] dp further, so what goes with it shows too. That is only while the visitor goes by [keys]: a
 * click also puts the focus there, and must not move the page, or the link is gone from under the pointer before it is let go.
 * Then only what doesn't show at all comes into the window, and the [line], or what is lower, that somebody is [typing].
 */
@OptIn(ExperimentalFoundationApi::class)
internal class BelowNav(private val nav: Float, private val foot: Float, private val line: Float, private val keys: () -> Boolean) : BringIntoViewSpec {
    /** Kept up to date by the page. This stays the same one through a zoom, or it would forget the field. */
    var density = 1f

    /** The text field that has the focus. It says so itself, see fieldKeys. */
    var typing: Any? = null

    /** Something is on its way. It is asked for anew in each frame, and would stop as soon as it is all in the window. */
    private var coming = false

    /** It was asked for by keyboard. */
    private var byKeys = false

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val keyed = keys()
        // The wheel may have broken off what a key brought. That never arrives, and must not move what is clicked next.
        if (keyed != byKeys) coming = false
        byKeys = keyed
        val typed = typing != null && size <= line * density
        if (!coming && !keyed && !typed && offset + size > 0f && offset < containerSize) return 0f
        val nav = nav * density
        val under = offset + size - containerSize
        val rest = if (keyed && (coming || under > 0f)) under + foot * density else under
        val way = if (offset < nav) offset - nav else if (rest > 0.5f) rest.coerceAtMost(offset - nav) else 0f
        coming = way != 0f
        return way
    }
}
