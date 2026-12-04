package com.devbot.potfolio.sections

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.construction.TagSide
import com.devbot.potfolio.construction.construction
import com.devbot.potfolio.content.PerfFigure
import com.devbot.potfolio.motion.LocalReducedMotion
import com.devbot.potfolio.motion.LocalRevealProgress
import com.devbot.potfolio.motion.LocalViewport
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
import kotlinx.coroutines.flow.first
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
 *
 * The bars and the playhead are drawn in separate layers: the bars redraw only while the figure
 * is being revealed, and the playhead's frames touch nothing but itself. The sweep runs only
 * while the trace is on screen, so the page goes fully idle once you scroll past it.
 */
@Composable
private fun FrameTrace(fig: PerfFigure) {
    val type = LocalType.current
    val m = LocalMetrics.current
    val reveal = LocalRevealProgress.current
    val reduced = LocalReducedMotion.current
    val viewport = LocalViewport.current
    val measurer = rememberTextMeasurer()
    val before = remember { frameTimes(seed = 7, firstFrameMs = 140f) }
    val after = remember { frameTimes(seed = 11, firstFrameMs = 6.1f) }
    var hoverX by remember { mutableFloatStateOf(-1f) }
    var onScreen by remember { mutableStateOf(false) }
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(onScreen, reduced) {
        if (!onScreen || reduced) return@LaunchedEffect
        // Wait for the bars to draw in, then loop, resuming wherever it paused.
        snapshotFlow { reveal() >= 1f }.first { it }
        while (true) {
            val remaining = ((1f - sweep.value) * SweepMillis).roundToInt().coerceAtLeast(1)
            sweep.animateTo(1f, tween(remaining, easing = LinearEasing))
            sweep.snapTo(0f)
        }
    }
    val labelWidth = if (m.isCompact) 0.dp else 200.dp
    val laneHeight = if (m.isCompact) 72.dp else 96.dp
    val annotation = type.annotation
    val label = type.label
    val mono = type.monoSmall

    Box(
        Modifier
            .fillMaxWidth()
            .height(28.dp + laneHeight * 2 + 64.dp + (if (m.isCompact) 40.dp else 0.dp))
            .construction("Canvas { FrameTrack(); Playhead() }", TagSide.End)
            .semantics {
                contentDescription = "Frame-timing schematic. ${fig.beforeLane}: a long blank first frame, then " +
                    "frames under the 8.3 millisecond budget. ${fig.afterLane}: every frame under budget."
            }
            .onGloballyPositioned { c ->
                // Only written when it changes, so scrolling doesn't redraw anything here.
                val top = c.positionInRoot().y
                val visible = top + c.size.height > 0f && top < viewport.heightPx
                if (visible != onScreen) onScreen = visible
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Main)
                        hoverX = if (e.type == PointerEventType.Exit) -1f else e.changes.firstOrNull()?.position?.x ?: -1f
                    }
                }
            },
    ) {
        // The ruler, lanes and bars.
        Spacer(
            Modifier.matchParentSize().drawWithCache {
                val g = TraceGeometry(this, labelWidth.toPx(), laneHeight.toPx(), m.isCompact)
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
                    val left = g.left

                    // Time ruler.
                    drawLine(hair, Offset(left, g.rulerH - 4.dp.toPx()), Offset(size.width, g.rulerH - 4.dp.toPx()), s)
                    ticks.forEach { (f, t) ->
                        val x = left + f * g.barW
                        drawLine(muted, Offset(x, g.rulerH - 10.dp.toPx()), Offset(x, g.rulerH - 4.dp.toPx()), s)
                        if (x + t.size.width < size.width) drawText(t, color = muted, topLeft = Offset(x + 3.dp.toPx(), 0f))
                    }

                    listOf(before, after).forEachIndexed { laneIndex, times ->
                        val top = g.laneTops[laneIndex]
                        val bottom = top + g.lane
                        // Track name: beside the lane, or above it on a phone.
                        val name = laneLabels[laneIndex]
                        if (m.isCompact) {
                            drawText(name, color = muted, topLeft = Offset(left, top - name.size.height - 4.dp.toPx()))
                        } else {
                            drawText(name, color = muted, topLeft = Offset(0f, top + g.lane / 2 - name.size.height / 2))
                        }
                        drawLine(hair, Offset(left, bottom), Offset(size.width, bottom), s)
                        drawLine(hair, Offset(left, top), Offset(size.width, top), s, pathEffect = dash)
                        drawText(scaleLabel, color = muted, topLeft = Offset(size.width - scaleLabel.size.width, top - scaleLabel.size.height))
                        // Bars grow in left to right as the figure is revealed.
                        times.forEachIndexed { i, ms ->
                            val lp = ((p * 1.6f) - i / Frames.toFloat()).coerceIn(0f, 1f)
                            if (lp <= 0f) return@forEachIndexed
                            val over = ms > BudgetMs
                            val h = (minOf(ms, ScaleMs) / ScaleMs) * g.lane * lp
                            drawRect(
                                color = if (over) red else ink.copy(alpha = 0.78f),
                                topLeft = Offset(left + i * g.barW + g.barW * 0.15f, bottom - h),
                                size = Size(g.barW * 0.7f, h),
                            )
                            if (ms > ScaleMs && lp >= 1f) {
                                // Off the scale: a break mark and a note, like a clipped slice.
                                drawLine(Drafting.Paper, Offset(left + i * g.barW, top + 10.dp.toPx()), Offset(left + (i + 1) * g.barW, top + 6.dp.toPx()), 2.dp.toPx())
                                drawText(noteLabel, color = red, topLeft = Offset(left + (i + 1.6f) * g.barW, top + 2.dp.toPx()))
                            }
                        }
                        // The budget line.
                        val budgetY = bottom - (BudgetMs / ScaleMs) * g.lane
                        drawLine(red, Offset(left, budgetY), Offset(size.width, budgetY), s, pathEffect = dash)
                        if (laneIndex == 1) {
                            drawText(budgetLabel, color = red, topLeft = Offset(size.width - budgetLabel.size.width, budgetY + 3.dp.toPx()))
                        }
                    }
                }
            },
        )
        // The playhead: follows the pointer when it's over the trace, otherwise sweeps.
        Spacer(
            Modifier.matchParentSize().graphicsLayer().drawWithCache {
                val g = TraceGeometry(this, labelWidth.toPx(), laneHeight.toPx(), m.isCompact)
                // One readout per frame, measured the first time the playhead lands on it.
                val readouts = arrayOfNulls<TextLayoutResult>(Frames)
                onDrawBehind {
                    val x = when {
                        hoverX >= g.left -> hoverX
                        !reduced && reveal() >= 1f -> g.left + g.trackW * sweep.value
                        else -> -1f
                    }
                    if (x < g.left) return@onDrawBehind
                    val red = Drafting.Redline
                    val frame = ((x - g.left) / g.barW).toInt().coerceIn(0, Frames - 1)
                    val fx = g.left + frame * g.barW + g.barW / 2
                    val lastLaneBottom = g.laneTops[1] + g.lane
                    drawLine(red, Offset(fx, g.rulerH - 4.dp.toPx()), Offset(fx, lastLaneBottom), 1.dp.toPx())
                    val readout = readouts[frame]
                        ?: measurer.measure("FRAME ${frame + 1} · ${after[frame].formatMs()} ms", annotation).also { readouts[frame] = it }
                    val rx = (fx + 6.dp.toPx()).coerceAtMost(size.width - readout.size.width)
                    val ry = lastLaneBottom + 8.dp.toPx()
                    drawRect(Drafting.Paper, Offset(rx - 3.dp.toPx(), ry), Size(readout.size.width + 6.dp.toPx(), readout.size.height.toFloat()))
                    drawText(readout, color = red, topLeft = Offset(rx, ry))
                }
            },
        )
    }
}

/** One full sweep of the playhead across the trace. */
private const val SweepMillis = 6000

/** Where the ruler, lanes and bars sit, shared by the bars and the playhead. */
private class TraceGeometry(scope: CacheDrawScope, labelWidthPx: Float, val lane: Float, compact: Boolean) {
    val left = labelWidthPx
    val trackW = scope.size.width - left
    val rulerH = with(scope) { 28.dp.toPx() }
    private val gapLabel = if (compact) with(scope) { 20.dp.toPx() } else 0f
    val laneTops = listOf(rulerH + gapLabel, rulerH + gapLabel * 2 + lane + with(scope) { 32.dp.toPx() })
    val barW = trackW / Frames
}

private fun Float.formatMs(): String {
    val tenths = (this * 10).roundToInt()
    return "${tenths / 10}.${tenths % 10}"
}
