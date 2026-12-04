package com.devbot.potfolio.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.construction.LocalConstructionLines
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalType
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Height of the visible page, so blocks know when they scroll into view. */
@Stable
class Viewport(height: Float) {
    var heightPx by mutableFloatStateOf(height)
}

val LocalViewport = staticCompositionLocalOf { Viewport(900f) }

/** Set from the browser's prefers-reduced-motion; every animation checks it. */
val LocalReducedMotion = staticCompositionLocalOf { false }

/**
 * How far the nearest enclosing [Reveal] has come in, 0 to 1. Read it inside draw or
 * graphicsLayer lambdas only, so animation frames never recompose.
 */
val LocalRevealProgress = staticCompositionLocalOf<() -> Float> { { 1f } }

/**
 * Fades and slides its content up the first time it scrolls into view, and hands its
 * progress to everything inside — construction outlines trace themselves with it.
 */
@Composable
fun Reveal(
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
    distance: Dp = 28.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val reduced = LocalReducedMotion.current
    val viewport = LocalViewport.current
    var shown by remember { mutableStateOf(reduced) }
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(shown) {
        if (shown && progress.value < 1f) {
            delay(delayMillis.toLong())
            progress.animateTo(1f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
        }
    }
    val distancePx = with(LocalDensity.current) { distance.toPx() }
    Box(
        modifier
            .onGloballyPositioned { if (!shown && it.positionInRoot().y < viewport.heightPx * 0.92f) shown = true }
            .graphicsLayer {
                val p = progress.value
                alpha = (p * 1.4f).coerceIn(0f, 1f)
                translationY = (1f - p) * distancePx
                // Fade by applying alpha to each draw call instead of rendering the whole block
                // into an offscreen buffer every frame; the content barely overlaps itself.
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
    ) {
        CompositionLocalProvider(LocalRevealProgress provides { progress.value }) { content() }
    }
}

/** Drifts sideways as the element passes the middle of the screen. */
fun Modifier.parallax(factor: Float = 0.06f, maxShift: Dp = 48.dp): Modifier = composed {
    if (LocalReducedMotion.current) return@composed this
    val viewport = LocalViewport.current
    val maxPx = with(LocalDensity.current) { maxShift.toPx() }
    var centerY by remember { mutableFloatStateOf(viewport.heightPx / 2) }
    onGloballyPositioned { centerY = it.positionInRoot().y + it.size.height / 2f }
        .graphicsLayer { translationX = ((centerY - viewport.heightPx / 2) * factor).coerceIn(-maxPx, maxPx) }
}

/** A thin redline bar across the top of the window showing how far down the page you are. */
@Composable
fun BoxScope.ScrollProgressBar(scroll: ScrollState) {
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(3.dp)
            .graphicsLayer()
            .drawBehind {
                val max = scroll.maxValue
                val fraction = if (max <= 0 || max == Int.MAX_VALUE) 0f else scroll.value / max.toFloat()
                drawRect(Drafting.Redline, size = Size(size.width * fraction, size.height))
            },
    )
}

/** Where the pointer is over the page, in window pixels; null when it is outside. */
@Stable
class PointerTracker {
    var position by mutableStateOf<Offset?>(null)
}

/** Records pointer moves without consuming them, so everything underneath still gets them. */
fun Modifier.trackPointer(tracker: PointerTracker): Modifier = pointerInput(tracker) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            tracker.position = when (event.type) {
                PointerEventType.Exit -> null
                else -> event.changes.firstOrNull()?.position
            }
        }
    }
}

/**
 * CAD-style crosshair and coordinate readout that follows the pointer while construction
 * lines are on. Drawn only — it takes no input, so links underneath stay clickable.
 */
@Composable
fun BoxScope.CursorReadout(tracker: PointerTracker, scroll: ScrollState) {
    val lines = LocalConstructionLines.current
    val style = LocalType.current.annotation
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current.density
    Spacer(
        Modifier
            .fillMaxSize()
            // Its own layer: pointer moves redraw the crosshair, nothing else.
            .graphicsLayer()
            .drawWithCache {
                val s = 1.dp.toPx()
                val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
                val pad = 6.dp.toPx()
                val gap = 14.dp.toPx()
                onDrawBehind {
                    val p = tracker.position ?: return@onDrawBehind
                    if (!lines.visible) return@onDrawBehind
                    val faint = Drafting.Redline.copy(alpha = 0.35f)
                    drawLine(faint, Offset(0f, p.y), Offset(size.width, p.y), s, pathEffect = dash)
                    drawLine(faint, Offset(p.x, 0f), Offset(p.x, size.height), s, pathEffect = dash)
                    val x = (p.x / density).roundToInt()
                    val y = ((p.y + scroll.value) / density).roundToInt()
                    val label = measurer.measure("X ${x.toString().padStart(4, '0')}  Y ${y.toString().padStart(4, '0')} dp", style)
                    var lx = p.x + gap
                    var ly = p.y + gap
                    if (lx + label.size.width + pad * 2 > size.width) lx = p.x - label.size.width - pad * 2 - gap
                    if (ly + label.size.height + pad > size.height) ly = p.y - label.size.height - pad - gap
                    drawRect(Drafting.Paper, Offset(lx, ly), Size(label.size.width + pad * 2, label.size.height + pad))
                    drawText(label, topLeft = Offset(lx + pad, ly + pad / 2))
                }
            },
    )
}
