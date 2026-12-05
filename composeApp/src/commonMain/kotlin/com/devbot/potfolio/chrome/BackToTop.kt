package com.devbot.potfolio.chrome

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.motion.LocalReducedMotion
import com.devbot.potfolio.shared.motion.LocalViewport
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import kotlinx.coroutines.launch
import com.devbot.potfolio.shared.ui.Label

/**
 * Takes the page back to the title block. It rises into the bottom-right corner once the page
 * has scrolled a screen down, drawn like the title block's switches: an inked box on paper,
 * with a dimension arrow up to a datum line. Ink, turning redline on hover, like the links.
 */
@Composable
fun BoxScope.BackToTop(scroll: ScrollState) {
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

    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val color = if (hovered) Drafting.Redline else Drafting.Ink
    // In the page's margin, clear of the sheet's edge when the margin is wide enough to hold it.
    val inset = LocalMetrics.current.pagePadding + 16.dp
    Row(
        Modifier
            .align(Alignment.BottomEnd)
            .padding(end = inset, bottom = inset)
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 12.dp.toPx()
            }
            .heightIn(min = 44.dp)
            .border(1.dp, color)
            .background(Drafting.Paper)
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(source)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = shown,
                onClickLabel = "Back to top",
                role = Role.Button,
            ) {
                scope.launch { if (reduced) scroll.scrollTo(0) else scroll.animateScrollTo(0) }
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // A dimension arrow up to a datum line, drawn so no font has to have the glyph.
        Spacer(
            Modifier.size(width = 10.dp, height = 16.dp).drawBehind {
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
            },
        )
        Label("Top", color = color, softWrap = false)
    }
}
