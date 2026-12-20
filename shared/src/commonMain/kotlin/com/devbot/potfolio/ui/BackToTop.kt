package com.devbot.potfolio.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.motion.LocalReducedMotion
import com.devbot.potfolio.motion.LocalViewport
import kotlinx.coroutines.launch

/**
 * Takes the page back to the title block. It rises into place once the page has scrolled a
 * screen down, with a dimension arrow up to a datum line.
 */
@Composable
fun BackToTop(scroll: ScrollState) {
    val viewport = LocalViewport.current
    val reduced = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val shown by remember(scroll, viewport) { derivedStateOf { scroll.value > viewport.heightPx } }
    // Read only in the graphics layer below, so the fade's frames redraw the box without recomposing it.
    val appear = remember { Animatable(0f) }
    LaunchedEffect(shown, reduced) {
        val target = if (shown) 1f else 0f
        if (reduced) appear.snapTo(target) else appear.animateTo(target, tween(durationMillis = 240, easing = FastOutSlowInEasing))
    }
    // On the page while shown or still fading out; gone once it has faded away.
    val present by remember(scroll, viewport) { derivedStateOf { shown || appear.value > 0f } }
    if (!present) return

    SheetButton(
        text = "Top",
        onClickLabel = "Back to top",
        onClick = { scope.launch { if (reduced) scroll.scrollTo(0) else scroll.animateScrollTo(0) } },
        modifier = Modifier.graphicsLayer {
            alpha = appear.value
            translationY = (1f - appear.value) * 12.dp.toPx()
        },
        enabled = shown,
    ) { color ->
        val s = 1.5.dp.toPx()
        val cx = size.width / 2
        val headLength = 6.dp.toPx()
        drawLine(color, Offset(0f, s / 2), Offset(size.width, s / 2), s)
        drawLine(color, Offset(cx, size.height), Offset(cx, s + headLength), s)
        val head = Path().apply {
            moveTo(cx, s)
            lineTo(cx - size.width * 0.4f, s + headLength)
            lineTo(cx + size.width * 0.4f, s + headLength)
            close()
        }
        drawPath(head, color)
    }
}
