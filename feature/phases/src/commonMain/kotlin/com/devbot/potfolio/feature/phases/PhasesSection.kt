package com.devbot.potfolio.feature.phases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.Phase
import com.devbot.potfolio.shared.motion.LocalRevealProgress
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.Label
import com.devbot.potfolio.shared.ui.SectionHeading
import com.devbot.potfolio.shared.ui.SheetSection
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.VSpace

/** The phases of a job on one rail: a node per phase, the current one in redline. */
@Composable
fun PhasesSection(phases: List<Phase>, kicker: String, title: String) {
    val m = LocalMetrics.current
    SheetSection {
        SectionHeading(kicker = kicker, title = title, titleStyle = LocalType.current.h2Small)
        VSpace(32.dp)
        if (m.isCompact) {
            Column(Modifier.fillMaxWidth()) {
                phases.forEachIndexed { i, phase ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Spacer(
                            Modifier.width(24.dp).fillMaxHeight().phaseRail(
                                horizontal = false,
                                first = i == 0,
                                last = i == phases.lastIndex,
                                current = phase.current,
                                index = i,
                                count = phases.size,
                            ),
                        )
                        PhaseText(phase, Modifier.weight(1f).padding(start = 14.dp, bottom = if (i == phases.lastIndex) 0.dp else 28.dp))
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                phases.forEachIndexed { i, phase ->
                    Column(Modifier.weight(1f)) {
                        Spacer(
                            Modifier.fillMaxWidth().height(20.dp).phaseRail(
                                horizontal = true,
                                first = i == 0,
                                last = i == phases.lastIndex,
                                current = phase.current,
                                index = i,
                                count = phases.size,
                            ),
                        )
                        PhaseText(phase, Modifier.padding(top = 14.dp, end = 40.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PhaseText(phase: Phase, modifier: Modifier) {
    val type = LocalType.current
    val accent = if (phase.current) Drafting.Redline else Drafting.Ink
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(phase.dates, color = if (phase.current) Drafting.Redline else Drafting.InkMuted)
        Txt(phase.title, type.boxTitleStrong, color = accent)
        Label(phase.kind)
        Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            phase.points.forEach { point ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Txt("—", type.body, color = Drafting.InkMuted)
                    Txt(point, type.body, Modifier.weight(1f))
                }
            }
        }
    }
}

/** The rail and node for one phase; the line draws on as the figure is revealed. */
private fun Modifier.phaseRail(
    horizontal: Boolean,
    first: Boolean,
    last: Boolean,
    current: Boolean,
    index: Int,
    count: Int,
): Modifier = composed {
    val reveal = LocalRevealProgress.current
    Modifier.drawBehind {
        val s = 1.dp.toPx()
        val node = 9.dp.toPx()
        // Each segment fills in turn, so the rail runs from the first phase to the current one.
        val segment = ((reveal() * count) - index).coerceIn(0f, 1f)
        if (horizontal) {
            val cy = size.height / 2
            if (!last) {
                drawLine(Drafting.Hairline, Offset(node, cy), Offset(size.width, cy), s)
                drawLine(Drafting.Ink, Offset(node, cy), Offset(node + (size.width - node) * segment, cy), s)
            }
            phaseNode(node, cy, current)
        } else {
            val cx = size.width / 2
            if (!last) {
                drawLine(Drafting.Hairline, Offset(cx, node), Offset(cx, size.height), s)
                drawLine(Drafting.Ink, Offset(cx, node), Offset(cx, node + (size.height - node) * segment), s)
            }
            phaseNode(cx, node, current)
        }
    }
}

private fun DrawScope.phaseNode(x: Float, y: Float, current: Boolean) {
    val r = 7.dp.toPx()
    if (current) {
        drawCircle(Drafting.Redline, r, Offset(x, y))
        drawCircle(Drafting.Redline.copy(alpha = 0.25f), r * 1.9f, Offset(x, y), style = Stroke(1.5.dp.toPx()))
    } else {
        drawCircle(Drafting.Paper, r, Offset(x, y))
        drawCircle(Drafting.Ink, r, Offset(x, y), style = Stroke(1.dp.toPx()))
    }
}
