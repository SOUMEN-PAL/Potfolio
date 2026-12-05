package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.Drafting

/** Faint drafting-paper grid, scrolling with the content it's applied to. */
fun Modifier.gridPaper(step: Dp = 24.dp, color: Color = Drafting.GridLine): Modifier = drawBehind {
    val px = step.toPx()
    val s = 1.dp.toPx()
    var x = 0f
    while (x < size.width) {
        drawLine(color, Offset(x, 0f), Offset(x, size.height), s); x += px
    }
    var y = 0f
    while (y < size.height) {
        drawLine(color, Offset(0f, y), Offset(size.width, y), s); y += px
    }
}

/**
 * The drafting-paper grid behind a scrolling page. Rather than ruling the whole page, it draws
 * one window's worth of lines once and slides them by the scroll offset in its own layer, so
 * scrolling only moves a layer and never redraws a line. The lines land where [gridPaper]'s
 * would on the page, which the theme morph's cells rely on.
 */
@Composable
fun ScrollingGridPaper(scrollPx: () -> Int, modifier: Modifier = Modifier, step: Dp = 24.dp) {
    Spacer(
        modifier
            .fillMaxSize()
            .graphicsLayer { translationY = -(scrollPx() % step.toPx()) }
            .drawBehind {
                val px = step.toPx()
                val s = 1.dp.toPx()
                val color = Drafting.GridLine
                // One extra row below, so the slide never uncovers the bottom edge.
                val bottom = size.height + px
                var x = 0f
                while (x < size.width) {
                    drawLine(color, Offset(x, 0f), Offset(x, bottom), s); x += px
                }
                var y = 0f
                while (y < bottom) {
                    drawLine(color, Offset(0f, y), Offset(size.width, y), s); y += px
                }
            },
    )
}
