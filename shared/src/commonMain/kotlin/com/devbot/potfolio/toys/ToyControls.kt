package com.devbot.potfolio.toys

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

/** CSS's `color-mix(in srgb, a, b)`, with [share] of [b]. Compose's lerp mixes in another colour space. */
internal fun mix(a: Color, b: Color, share: Float) = Color(
    red = a.red + (b.red - a.red) * share,
    green = a.green + (b.green - a.green) * share,
    blue = a.blue + (b.blue - a.blue) * share,
)

/** True when the visitor's system asks for less motion. App sets it, and every animation goes by it. */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Takes [millis], or no time for a visitor who asked for less motion. */
@Composable
internal fun <T> timed(millis: Int, easing: Easing = CssEase): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else tween(millis, easing = easing)

/** What a key is moulded from: its [cap], the words [on] it, and its [side]. */
@Immutable
internal data class Plastic(val cap: Color, val on: Color, val side: Color = mix(cap, Color.Black, 0.38f)) {
    companion object {
        val Ink = Plastic(Toy.Ink, Toy.White)
        val White = Plastic(Toy.White, Toy.Ink, Toy.Putty)

        /** A white key on a white sheet. */
        val Pale = Plastic(Toy.Pale, Toy.Ink, Color(0xFFC2C5CA))
    }

    /** The key in the light that there is. With none, a dark one glows in the chapter's own color, a white one goes dark, and any other stays as it is. */
    @Composable
    @ReadOnlyComposable
    fun lit(): Plastic = if (!LocalNight.current) this else when (this) {
        Ink -> LocalGround.current.lamp.let { Plastic(it, Toy.Ink) }
        White -> Plastic(Night.Key, Night.Moon, Night.KeySide)
        Pale -> Plastic(Night.KeyOnSheet, Night.Moon, Night.KeySide)
        else -> this
    }

    /** A large card of it, not a key. */
    @Composable
    @ReadOnlyComposable
    fun card(): Plastic = if (!LocalNight.current) this else Night.card(cap).let { Plastic(it, Night.on(cap), mix(it, Color.Black, 0.5f)) }
}

/**
 * How a key stands. A [Busy] one stays down while what it started goes on: the keyboard may stay on
 * it, but pressing it does nothing. A [Sunk] one has nothing to do yet, and sits flat in its socket.
 */
internal enum class KeyState { Up, Busy, Sunk }

/** A moulded cap that goes down when pressed. Every button on the page is one. */
@Composable
internal fun ToyKey(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    plastic: Plastic = Plastic.Ink,
    style: TextStyle = LocalToyType.current.key,
    minHeight: Dp = 48.dp,
    sides: Dp = 22.dp,
    corner: Dp = 16.dp,
    state: KeyState = KeyState.Up,
) = ToyKey(onClick, modifier, plastic, style, minHeight, sides, corner, state) { set ->
    BasicText(text, Modifier.raised(), set, softWrap = false)
}

/** The same key with something else than one plain line on it, [gap] apart. [content] gets the style of the words on it. */
@Composable
internal fun ToyKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    plastic: Plastic = Plastic.Ink,
    style: TextStyle = LocalToyType.current.key,
    minHeight: Dp = 48.dp,
    sides: Dp = 22.dp,
    corner: Dp = 16.dp,
    state: KeyState = KeyState.Up,
    gap: Dp = 10.dp,
    content: @Composable RowScope.(TextStyle) -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val held by source.pressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val pressed = state == KeyState.Busy || (held && state == KeyState.Up)
    val sunk = state == KeyState.Sunk
    // Out of its socket it pops up; under a finger it just follows.
    var popped by remember { mutableStateOf(sunk) }
    val down = animateFloatAsState(
        if (sunk) 6f else if (pressed) 5f else if (hovered) 2f else 0f,
        if (sunk || popped) timed(380, Pop) else timed(120),
    ) { popped = sunk }
    val shape = RoundedCornerShape(corner)
    val made = plastic.lit()
    val inside = when {
        sunk -> Shadow(0.dp, Toy.Ink.copy(alpha = 0.13f), offset = DpOffset(0.dp, 3.dp))
        pressed -> Shadow(5.dp, Color.Black.copy(alpha = 0.18f), offset = DpOffset(0.dp, 2.dp))
        else -> null
    }
    Row(
        modifier
            .then(if (state == KeyState.Busy) Modifier.semantics { disabled() } else Modifier)
            .press(source, { if (state == KeyState.Up) onClick() }, state)
            .graphicsLayer { translationY = down.value.dp.toPx() }
            .focusRing(source, corner)
            .moulded(made, corner) { down.value }
            .then(if (inside != null) Modifier.innerShadow(shape, inside) else Modifier)
            .defaultMinSize(minHeight = minHeight)
            .padding(horizontal = sides),
        Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        content(style.copy(color = made.on))
    }
}

/** Well past the end and back, for things that jump out. */
internal val Pop = CubicBezierEasing(0.3f, 1.9f, 0.5f, 1f)

/** A line of words centred in a control, a pixel up: a browser rounds the place of a line up the page, and Compose down. */
internal fun Modifier.raised(): Modifier = offset { IntOffset(0, -1) }

/** One of several to choose from. Compose says which one is [on] in a way that browsers only heed on tabs and lists. */
internal fun Modifier.picked(on: Boolean): Modifier = semantics { toggleableState = ToggleableState(on) }

/** The cap, its side below it, and the light along its top edge. [down] is how far the key is pressed, in dp. */
internal fun Modifier.moulded(plastic: Plastic, round: Dp = 16.dp, down: () -> Float): Modifier = drawWithCache {
    val corner = CornerRadius(round.toPx())
    val cap = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner)) }
    val lower = Path().apply { addPath(cap, Offset(0f, 1.dp.toPx())) }
    val edge = Path.combine(PathOperation.Difference, cap, lower)
    onDrawBehind {
        if (down() < 6f) drawRoundRect(plastic.side, Offset(0f, (6f - down()).dp.toPx()), size, corner)
        drawPath(cap, plastic.cap)
        if (down() <= 2f) drawPath(edge, Color.White, alpha = 0.28f)
    }
}

/** Makes this a button: pointer, finger, keyboard and screen reader. How it looks while pressed is up to the caller. */
@Composable
internal fun Modifier.press(
    source: MutableInteractionSource,
    onClick: () -> Unit,
    state: KeyState = KeyState.Up,
    role: Role = Role.Button,
): Modifier = this
    .pointerHoverIcon(if (state == KeyState.Up) PointerIcon.Hand else PointerIcon.Default)
    .swipeIsNoTap()
    .clickable(source, indication = null, enabled = state != KeyState.Sunk, role = role, onClick = onClick)

/**
 * A finger that wanders off before it lifts was a swipe, as in a browser. Compose takes it for a tap if it is still on the key,
 * and a wide key is easily swiped across. This goes right before what listens for the tap, which gives up when it sees the
 * finger's move used up; whatever scrolls or drags around it has had that already.
 */
internal fun Modifier.swipeIsNoTap(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.type != PointerType.Touch) return@awaitEachGesture
        do {
            val finger = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: break
            if ((finger.position - down.position).getDistance() > viewConfiguration.touchSlop) finger.consume()
        } while (finger.pressed)
    }
}

/**
 * Whether this is pressed. On a page that scrolls, Compose tells of a finger late, and of a quick tap only when it is over. So a key
 * stays down for a moment after that, as in a browser, or a tap would show nothing. Under a mouse it just follows the button.
 */
@Composable
internal fun InteractionSource.pressedAsState(): State<Boolean> {
    val hovered = collectIsHoveredAsState()
    val pressed = remember(this) { mutableStateOf(false) }
    LaunchedEffect(this) {
        var since = TimeSource.Monotonic.markNow()
        interactions.filterIsInstance<PressInteraction>().collectLatest {
            if (it is PressInteraction.Press) since = TimeSource.Monotonic.markNow()
            if (it is PressInteraction.Release && !hovered.value) delay(150.milliseconds - since.elapsedNow())
            pressed.value = it is PressInteraction.Press
        }
    }
    return pressed
}

/** A ring around whatever the keyboard is on, its middle [away] from the edge. A click focuses too, but shows no ring. */
@Composable
internal fun Modifier.focusRing(
    source: InteractionSource,
    corner: Dp,
    color: Color = LocalGround.current.ink,
    away: Dp = 4.5.dp,
    line: Dp = 3.dp,
): Modifier {
    val focused by source.collectIsFocusedAsState()
    if (!focused || LocalInputModeManager.current.inputMode != InputMode.Keyboard) return this
    return drawWithContent {
        drawContent()
        val out = away.toPx()
        drawRoundRect(
            color,
            Offset(-out, -out),
            Size(size.width + out * 2, size.height + out * 2),
            CornerRadius(corner.toPx() + out),
            Stroke(line.toPx()),
        )
    }
}

/** The knob of a developer option. The row around it is what is pressed. */
@Composable
internal fun Switch(on: Boolean, modifier: Modifier = Modifier) {
    val place = animateFloatAsState(if (on) 1f else 0f, timed(250, Springy))
    val lit = animateFloatAsState(if (on) 1f else 0f, timed(200))
    Box(
        modifier.defaultMinSize(56.dp, 32.dp).drawBehind {
            drawRoundRect(mix(SwitchOff, Toy.Cobalt, lit.value), cornerRadius = CornerRadius(16.dp.toPx()))
            val knob = Offset((16f + 24f * place.value).dp.toPx(), 16.dp.toPx())
            drawCircle(Color.Black.copy(alpha = 0.18f), 12.dp.toPx(), knob + Offset(0f, 2.dp.toPx()))
            drawCircle(Color.White, 12.dp.toPx(), knob)
        },
    )
}

private val SwitchOff = Color(0xFFC9CBD0)
