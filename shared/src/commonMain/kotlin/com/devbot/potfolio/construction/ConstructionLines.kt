package com.devbot.potfolio.construction

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.motion.LocalRevealProgress
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalType
import kotlin.math.abs

/**
 * Whether the page shows its "construction lines": red outlines and tags that name
 * the Compose layout behind each block. Toggled from the title block, on the drawing sheet only.
 *
 * Everything here is drawn on the canvas only, so it never enters the semantics tree
 * (screen readers skip it) and hiding it doesn't move the layout.
 */
@Stable
class ConstructionLines(on: Boolean = true) {
    /** Whether the reader wants them, from the switch in the title block. */
    var on by mutableStateOf(on)

    /**
     * Whether they're drawn: as the reader chose, but never on the manga page, where tags naming
     * Compose layouts would read as debugging over the artwork. The choice is kept for the
     * drawing sheet. Read in draw lambdas, so a switch of look just redraws them.
     */
    val visible: Boolean get() = on && !Drafting.isManga
}

val LocalConstructionLines = staticCompositionLocalOf { ConstructionLines() }

enum class TagSide { Start, End }

/**
 * Outlines this element in redline and draws a small tag above it reading [label].
 * Pass `outline = false` for an element that already has its own red border.
 */
fun Modifier.construction(
    label: String,
    side: TagSide = TagSide.Start,
    outline: Boolean = true,
): Modifier = composed {
    val lines = LocalConstructionLines.current
    val style = LocalType.current.annotation
    val measurer = rememberTextMeasurer()
    val reveal = LocalRevealProgress.current
    val tag = remember(label, style, measurer) { measurer.measure(label, style, softWrap = false, maxLines = 1) }
    drawWithContent {
        drawContent()
        if (!lines.visible) return@drawWithContent
        val p = reveal()
        val stroke = 1.dp.toPx()
        // The outline traces itself clockwise from the top-left as its block scrolls in.
        if (outline) drawTracedRect(Drafting.Pencil, stroke, p)
        val tagAlpha = ((p - 0.55f) / 0.35f).coerceIn(0f, 1f)
        if (tagAlpha > 0f) drawTag(tag, side, stroke, tagAlpha)
    }
}

/** Draws the first [progress] of this element's outline, clockwise from the top-left corner. */
private fun DrawScope.drawTracedRect(color: Color, stroke: Float, progress: Float) {
    val l = stroke / 2
    val t = stroke / 2
    val r = size.width - stroke / 2
    val b = size.height - stroke / 2
    if (progress >= 1f) {
        drawRect(color, Offset(l, t), Size(r - l, b - t), style = Stroke(stroke))
        return
    }
    // Top, right, bottom, left: each edge draws once the one before it is done.
    var remaining = 2 * ((r - l) + (b - t)) * progress.coerceIn(0f, 1f)
    fun edge(x0: Float, y0: Float, x1: Float, y1: Float) {
        if (remaining <= 0f) return
        val length = abs(x1 - x0) + abs(y1 - y0)
        val f = (remaining / length).coerceAtMost(1f)
        drawLine(color, Offset(x0, y0), Offset(x0 + (x1 - x0) * f, y0 + (y1 - y0) * f), stroke)
        remaining -= length
    }
    edge(l, t, r, t)
    edge(r, t, r, b)
    edge(r, b, l, b)
    edge(l, b, l, t)
}

private fun DrawScope.drawTag(tag: TextLayoutResult, side: TagSide, stroke: Float, alpha: Float) {
    val padH = 6.dp.toPx()
    val padV = 1.dp.toPx()
    val w = tag.size.width + padH * 2
    val h = tag.size.height + padV * 2
    val x = if (side == TagSide.Start) 0f else size.width - w
    val y = -h + stroke
    drawRect(Drafting.Paper, Offset(x, y), Size(w, h), alpha = alpha)
    drawRect(
        color = Drafting.Pencil,
        topLeft = Offset(x + stroke / 2, y + stroke / 2),
        size = Size(w - stroke, h - stroke),
        style = Stroke(stroke),
        alpha = alpha,
    )
    drawText(tag, topLeft = Offset(x + padH, y + padV), alpha = alpha)
}

/** A drafting dimension line spanning the full width, labelled in the middle. */
@Composable
fun DimensionLine(label: String, modifier: Modifier = Modifier) {
    val lines = LocalConstructionLines.current
    val style = LocalType.current.annotation
    val measurer = rememberTextMeasurer()
    val text = remember(label, style, measurer) { measurer.measure(label, style, softWrap = false, maxLines = 1) }
    val reveal = LocalRevealProgress.current
    Spacer(
        modifier
            .fillMaxWidth()
            .height(14.dp)
            .drawBehind {
                if (!lines.visible) return@drawBehind
                val p = reveal().coerceIn(0f, 1f)
                val s = 1.dp.toPx()
                val cy = size.height / 2
                val arrow = 6.dp.toPx()
                val red = Drafting.Pencil
                // Grows out from the middle; the end ticks and arrowheads land when it arrives.
                val half = size.width / 2 * p
                val left = size.width / 2 - half
                val right = size.width / 2 + half
                drawLine(red, Offset(left, cy), Offset(right, cy), s)
                if (p > 0.98f) {
                    drawLine(red, Offset(s / 2, 0f), Offset(s / 2, size.height), s)
                    drawLine(red, Offset(size.width - s / 2, 0f), Offset(size.width - s / 2, size.height), s)
                    drawLine(red, Offset(0f, cy), Offset(arrow, cy - arrow / 2), s)
                    drawLine(red, Offset(0f, cy), Offset(arrow, cy + arrow / 2), s)
                    drawLine(red, Offset(size.width, cy), Offset(size.width - arrow, cy - arrow / 2), s)
                    drawLine(red, Offset(size.width, cy), Offset(size.width - arrow, cy + arrow / 2), s)
                }
                val pad = 10.dp.toPx()
                val w = text.size.width + pad * 2
                val x = (size.width - w) / 2
                val labelAlpha = ((p - 0.4f) / 0.4f).coerceIn(0f, 1f)
                drawRect(Drafting.Paper, Offset(x, 0f), Size(w, size.height), alpha = labelAlpha)
                drawText(text, topLeft = Offset(x + pad, cy - text.size.height / 2), alpha = labelAlpha)
            },
    )
}

/** A vertical gap that, with construction lines on, names itself (no box around it). */
@Composable
fun ConstructionSpacer(height: Dp, label: String = "Spacer(${height.value.toInt()}.dp)") {
    val lines = LocalConstructionLines.current
    val style = LocalType.current.annotation
    val measurer = rememberTextMeasurer()
    val text = remember(label, style, measurer) { measurer.measure(label, style, softWrap = false, maxLines = 1) }
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                if (!lines.visible) return@drawBehind
                drawText(text, topLeft = Offset(10.dp.toPx(), (size.height - text.size.height) / 2))
            },
    )
}
