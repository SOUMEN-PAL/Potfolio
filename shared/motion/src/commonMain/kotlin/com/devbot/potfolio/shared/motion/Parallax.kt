package com.devbot.potfolio.shared.motion

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Drifts sideways as the element passes the middle of the screen. */
fun Modifier.parallax(factor: Float = 0.06f, maxShift: Dp = 48.dp): Modifier = composed {
    if (LocalReducedMotion.current) return@composed this
    val viewport = LocalViewport.current
    val maxPx = with(LocalDensity.current) { maxShift.toPx() }
    var centerY by remember { mutableFloatStateOf(viewport.heightPx / 2) }
    onGloballyPositioned { centerY = it.positionInRoot().y + it.size.height / 2f }
        .graphicsLayer { translationX = ((centerY - viewport.heightPx / 2) * factor).coerceIn(-maxPx, maxPx) }
}
