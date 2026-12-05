package com.devbot.potfolio.shared.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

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
