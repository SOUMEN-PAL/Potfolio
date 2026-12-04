package com.devbot.potfolio.sections

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.construction.TagSide
import com.devbot.potfolio.construction.construction
import com.devbot.potfolio.content.PerfFigure
import com.devbot.potfolio.motion.LocalReducedMotion
import com.devbot.potfolio.motion.LocalRevealProgress
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalMetrics
import com.devbot.potfolio.theme.LocalType
import com.devbot.potfolio.ui.Label
import com.devbot.potfolio.ui.SectionHeading
import com.devbot.potfolio.ui.SheetSection
import com.devbot.potfolio.ui.Split
import com.devbot.potfolio.ui.Txt
import com.devbot.potfolio.ui.VSpace
import com.devbot.potfolio.ui.topRule
import kotlin.math.roundToInt

/** Frames shown in the trace: about 1.25 s at 120 Hz. */
private const val Frames = 150

/** The 120 Hz frame budget, and the top of the scale (one 60 Hz frame). */
private const val BudgetMs = 8.33f
private const val ScaleMs = 16.7f

/** Fig. 4.2 — the frame-timing trace, with the measured results above it. */
@Composable
fun PerfSection(fig: PerfFigure, kicker: String) {
    val type = LocalType.current
    val m = LocalMetrics.current
    SheetSection {
        SectionHeading(kicker = kicker, title = fig.title)
        VSpace(20.dp)
        Txt(fig.intro, type.bodyLarge, Modifier.widthIn(max = 860.dp), color = Drafting.InkMuted)
        VSpace(36.dp)
        Split(stacked = m.isCompact, gap = 40.dp, stackedGap = 20.dp, modifier = Modifier.fillMaxWidth()) {
            fig.stats.forEach { (value, label) ->
                Column(Modifier.share(1f).topRule().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Txt(value, type.h2Small, color = Drafting.Redline)
                    Txt(label, type.body, color = Drafting.InkMuted)
                }
            }
        }
        VSpace(40.dp)
        FrameTrace(fig)
        VSpace(14.dp)
        Label(fig.caption)
    }
}

/** Deterministic frame times (ms), so the figure is identical on every load. */
private fun frameTimes(seed: Int, firstFrameMs: Float): List<Float> {
    var state = seed
    fun next(): Float {
        state = (state * 1103515245 + 12345) and 0x7fffffff
        return state / 2147483647f
    }
    var drift = 0f
    return List(Frames) { i ->
        drift = (drift * 0.8f + (next() - 0.5f) * 0.9f)
        if (i == 0) firstFrameMs else (5.6f + drift + next() * 1.3f).coerceIn(3.8f, 7.6f)
    }
}

/**
 * Two tracks in the style of a Perfetto trace: frame time per frame against the 120 Hz budget.
 * A playhead sweeps across and reads out the frame under it; hovering moves it to the pointer.
 */
@Composable
private fun FrameTrace(fig: PerfFigure) {
    val type = LocalType.current
    val m = LocalMetrics.current
    val reveal = LocalRevealProgress.current
    val reduced = LocalReducedMotion.current
    val measurer = rememberTextMeasurer()
    val before = remember { frameTimes(seed = 7, firstFrameMs = 140f) }
    val after = remember { frameTimes(seed = 11, firstFrameMs = 6.1f) }
    var hoverX by remember { mutableFloatStateOf(-1f) }
    val sweep = if (reduced) {
        null
    } else {
        rememberInfiniteTransition().animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
        )
    }
    val labelWidth = if (m.isCompact) 0.dp else 200.dp
    val laneHeight = if (m.isCompact) 72.dp else 96.dp
    val annotation = type.annotation
    val label = type.label
    val mono = type.monoSmall

    Spacer(
        Modifier
            .fillMaxWidth()
            .height(28.dp + laneHeight * 2 + 64.dp + (if (m.isCompact) 40.dp else 0.dp))
            .construction("Canvas { FrameTrack(); Playhead() }", TagSide.End)
            .semantics {
                contentDescription = "Frame-timing schematic. ${fig.beforeLane}: a long blank first frame, then " +
                    "frames under the 8.3 millisecond budget. ${fig.afterLane}: every frame under budget."
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Main)
                        hoverX = if (e.type == PointerEventType.Exit) -1f else e.changes.firstOrNull()?.position?.x ?: -1f
                    }
                }
            }
            .drawWithCache {
                val left = labelWidth.toPx()
                val trackW = size.width - left
                val lane = laneHeight.toPx()
                val rulerH = 28.dp.toPx()
                val gapLabel = if (m.isCompact) 20.dp.toPx() else 0f
                val laneTops = listOf(rulerH + gapLabel, rulerH + gapLabel * 2 + lane + 32.dp.toPx())
                val barW = trackW / Frames
                val laneLabels = listOf(fig.beforeLane, fig.afterLane).map { measurer.measure(it.uppercase(), label) }
                val budgetLabel = measurer.measure("8.3 ms · 120 Hz BUDGET", annotation)
                val scaleLabel = measurer.measure("16.7 ms", mono)
                val noteLabel = measurer.measure(fig.beforeNote, annotation)
                val ticks = (0..Frames step 25).map { f -> f to measurer.measure("${(f * BudgetMs).roundToInt()} ms", mono) }
                val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
                onDrawBehind {
                    val p = reveal()
                    val ink = Drafting.Ink
                    val muted = Drafting.InkMuted
                    val red = Drafting.Redline
                    val hair = Drafting.Hairline
                    val s = 1.dp.toPx()

                    // Time ruler.
                    drawLine(hair, Offset(left, rulerH - 4.dp.toPx()), Offset(size.width, rulerH - 4.dp.toPx()), s)
                    ticks.forEach { (f, t) ->
                        val x = left + f * barW
                        drawLine(muted, Offset(x, rulerH - 10.dp.toPx()), Offset(x, rulerH - 4.dp.toPx()), s)
                        if (x + t.size.width < size.width) drawText(t, color = muted, topLeft = Offset(x + 3.dp.toPx(), 0f))
                    }

                    listOf(before, after).forEachIndexed { laneIndex, times ->
                        val top = laneTops[laneIndex]
                        val bottom = top + lane
                        // Track name: beside the lane, or above it on a phone.
                        val name = laneLabels[laneIndex]
                        if (m.isCompact) {
                            drawText(name, color = muted, topLeft = Offset(left, top - name.size.height - 4.dp.toPx()))
                        } else {
                            drawText(name, color = muted, topLeft = Offset(0f, top + lane / 2 - name.size.height / 2))
                        }
                        drawLine(hair, Offset(left, bottom), Offset(size.width, bottom), s)
                        drawLine(hair, Offset(left, top), Offset(size.width, top), s, pathEffect = dash)
                        drawText(scaleLabel, color = muted, topLeft = Offset(size.width - scaleLabel.size.width, top - scaleLabel.size.height))
                        // Bars grow in left to right as the figure is revealed.
                        times.forEachIndexed { i, ms ->
                            val lp = ((p * 1.6f) - i / Frames.toFloat()).coerceIn(0f, 1f)
                            if (lp <= 0f) return@forEachIndexed
                            val over = ms > BudgetMs
                            val h = (minOf(ms, ScaleMs) / ScaleMs) * lane * lp
                            drawRect(
                                color = if (over) red else ink.copy(alpha = 0.78f),
                                topLeft = Offset(left + i * barW + barW * 0.15f, bottom - h),
                                size = Size(barW * 0.7f, h),
                            )
                            if (ms > ScaleMs && lp >= 1f) {
                                // Off the scale: a break mark and a note, like a clipped slice.
                                drawLine(Drafting.Paper, Offset(left + i * barW, top + 10.dp.toPx()), Offset(left + (i + 1) * barW, top + 6.dp.toPx()), 2.dp.toPx())
                                drawText(noteLabel, color = red, topLeft = Offset(left + (i + 1.6f) * barW, top + 2.dp.toPx()))
                            }
                        }
                        // The budget line.
                        val budgetY = bottom - (BudgetMs / ScaleMs) * lane
                        drawLine(red, Offset(left, budgetY), Offset(size.width, budgetY), s, pathEffect = dash)
                        if (laneIndex == 1) {
                            drawText(budgetLabel, color = red, topLeft = Offset(size.width - budgetLabel.size.width, budgetY + 3.dp.toPx()))
                        }
                    }

                    // Playhead: follows the pointer when it's over the trace, otherwise sweeps.
                    val x = when {
                        hoverX >= left -> hoverX
                        sweep != null && p >= 1f -> left + trackW * sweep.value
                        else -> -1f
                    }
                    if (x >= left) {
                        val frame = ((x - left) / barW).toInt().coerceIn(0, Frames - 1)
                        val fx = left + frame * barW + barW / 2
                        val lastLaneBottom = laneTops[1] + lane
                        drawLine(red, Offset(fx, rulerH - 4.dp.toPx()), Offset(fx, lastLaneBottom), s)
                        val readout = measurer.measure(
                            "FRAME ${frame + 1} · ${after[frame].formatMs()} ms",
                            annotation,
                        )
                        val rx = (fx + 6.dp.toPx()).coerceAtMost(size.width - readout.size.width)
                        val ry = lastLaneBottom + 8.dp.toPx()
                        drawRect(Drafting.Paper, Offset(rx - 3.dp.toPx(), ry), Size(readout.size.width + 6.dp.toPx(), readout.size.height.toFloat()))
                        drawText(readout, color = red, topLeft = Offset(rx, ry))
                    }
                }
            },
    )
}

private fun Float.formatMs(): String {
    val tenths = (this * 10).roundToInt()
    return "${tenths / 10}.${tenths % 10}"
}
