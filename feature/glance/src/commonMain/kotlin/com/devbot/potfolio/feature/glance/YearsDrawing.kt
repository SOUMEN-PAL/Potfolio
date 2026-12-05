package com.devbot.potfolio.feature.glance

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.GlanceFigure
import com.devbot.potfolio.core.model.timelinePoint
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.motion.LocalRevealProgress
import kotlin.math.floor

/**
 * The year band and the shapes in the block under the phones: the job's bars and the posts' dots.
 * The words that link somewhere are composables on top ([WhatHappened]). All of this is drawn,
 * so revealing the figure only redraws, never recomposes.
 */
@Composable
internal fun rememberYearsDrawing(
    cols: YearColumns,
    fig: GlanceFigure,
    stints: List<Pair<Float, Float>>,
    posts: Map<Float, Int>,
): Modifier {
    val measurer = rememberTextMeasurer()
    val type = LocalType.current
    val reveal = LocalRevealProgress.current
    val chapters = remember(fig) { fig.chapters.map { timelinePoint(it.date) ?: fig.from.toFloat() } }
    return Modifier.drawWithCache {
        fun text(s: String, style: TextStyle = type.label): TextLayoutResult =
            measurer.measure(s.uppercase(), style, softWrap = false, maxLines = 1)
        val yearLabels = cols.years.map { text(it.toString()) }
        val nowLabel = text("Now")
        val stintLabels = fig.stints.map { text(it.label) }

        val s = 1.dp.toPx()
        val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
        fun x(t: Float) = cols.x(t).toPx()

        onDrawBehind {
            val p = reveal()
            val ink = Drafting.Ink
            val red = Drafting.Redline
            val hair = Drafting.Hairline
            val paper = Drafting.Paper
            // The years fill in from the left, then the block under the phones fades in.
            val below = ((p - 0.45f) / 0.45f).coerceIn(0f, 1f)

            // The year band: one block per column, the year under it, a divider down its left edge.
            val bandTop = cols.bandTop.toPx()
            val bandH = cols.bandH.toPx()
            val yearTop = cols.yearTop.toPx()
            val shown = (p / 0.5f * cols.years.size).coerceIn(0f, cols.years.size.toFloat())
            cols.years.indices.forEach { i ->
                val f = (shown - i).coerceIn(0f, 1f)
                if (f <= 0f) return@forEach
                val l = cols.starts[i].toPx()
                val w = cols.columnWidth(i).toPx() * f
                if (i % 2 == 0) drawRect(ink, Offset(l, bandTop), Size(w, bandH))
                drawRect(ink, Offset(l, bandTop), Size(w, bandH), style = Stroke(s))
                drawText(yearLabels[i], color = ink, topLeft = Offset(l + 8.dp.toPx(), yearTop), alpha = f)
                if (i > 0) drawLine(hair, Offset(l, yearTop), Offset(l, size.height), s, pathEffect = dash, alpha = f)
            }
            // Each chapter marker stands on a tick down to its date on the band.
            val markerBottom = cols.markerSize.toPx()
            chapters.forEach { t ->
                // From the marker's centre (pulled in at the edges) to the date itself.
                val mx = (cols.markerLeft(t) + cols.markerSize / 2).toPx()
                val f = (shown - cols.column(floor(t).toInt())).coerceIn(0f, 1f)
                drawLine(red, Offset(mx, markerBottom), Offset(x(t), bandTop), s, alpha = f)
            }
            // Now: a redline tick through the band, named at the end of the year row.
            if (shown >= cols.years.size) {
                val nowX = x(cols.now)
                drawLine(red, Offset(nowX, bandTop - 4.dp.toPx()), Offset(nowX, bandTop + bandH + 4.dp.toPx()), 2.dp.toPx())
                drawText(nowLabel, color = red, topLeft = Offset(nowX - nowLabel.size.width - 4.dp.toPx(), yearTop))
            }

            // The job: one bar per stint, hatched while an intern and redline for the job I have
            // now, with what I built in each stint tagged above it.
            val barTop = cols.barTop.toPx()
            val barH = cols.barH.toPx()
            stints.forEachIndexed { i, (start, end) ->
                val l = x(start)
                val rr = x(end)
                val current = fig.stints[i].to == null
                if (current) {
                    drawRect(red, Offset(l, barTop), Size(rr - l, barH), alpha = below)
                } else {
                    clipRect(l, barTop, rr, barTop + barH) {
                        val step = 6.dp.toPx()
                        var hx = l - barH
                        while (hx < rr) {
                            drawLine(ink.copy(alpha = 0.35f), Offset(hx, barTop + barH), Offset(hx + barH, barTop), s, alpha = below)
                            hx += step
                        }
                    }
                    drawRect(ink, Offset(l, barTop), Size(rr - l, barH), style = Stroke(s), alpha = below)
                }
                val label = stintLabels[i]
                val lx = (l + rr) / 2 - label.size.width / 2f
                val ly = barTop + (barH - label.size.height) / 2
                if (!current) {
                    drawRect(paper, Offset(lx - 4.dp.toPx(), ly), Size(label.size.width + 8.dp.toPx(), label.size.height.toFloat()), alpha = below)
                }
                drawText(label, color = if (current) paper else ink, topLeft = Offset(lx, ly), alpha = below)
                // A tick from what I built in the stint (named above the bar) down into it.
                val cx = (l + rr) / 2
                drawLine(ink, Offset(cx, (cols.builtTop + BuiltTagH).toPx()), Offset(cx, barTop), s, alpha = below)
            }

            // Posts: one dot each, stacked by month, and how many there are.
            val base = cols.postsBase.toPx()
            posts.forEach { (t, count) ->
                repeat(count) { k -> drawCircle(ink, 3.5.dp.toPx(), Offset(x(t), base - k * 10.dp.toPx()), alpha = below) }
            }
        }
    }
}
