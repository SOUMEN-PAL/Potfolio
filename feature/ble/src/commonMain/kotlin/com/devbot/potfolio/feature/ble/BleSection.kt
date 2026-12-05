package com.devbot.potfolio.feature.ble

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.ui.construction.TagSide
import com.devbot.potfolio.shared.ui.construction.construction
import com.devbot.potfolio.core.model.BleLayer
import com.devbot.potfolio.core.model.BleShowcase
import com.devbot.potfolio.shared.motion.LocalRevealProgress
import com.devbot.potfolio.shared.motion.Reveal
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.Callout
import com.devbot.potfolio.shared.ui.Kicker
import com.devbot.potfolio.shared.ui.Label
import com.devbot.potfolio.shared.ui.SectionHeading
import com.devbot.potfolio.shared.ui.SheetSection
import com.devbot.potfolio.shared.ui.Split
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.VSpace
import com.devbot.potfolio.shared.ui.bottomRule
import com.devbot.potfolio.shared.ui.topRule

/**
 * The BLE stack, drawn with lines rather than boxes: a rail through the layers, a timeline of
 * one connection, the two flows and the design notes. No product screens, no protocol details.
 */
@Composable
fun BleSection(ble: BleShowcase, kicker: String) {
    val type = LocalType.current
    val m = LocalMetrics.current
    SheetSection {
        SectionHeading(kicker = kicker, title = ble.title)
        VSpace(24.dp)
        Txt(ble.intro, type.lead, Modifier.widthIn(max = 900.dp))
        VSpace(56.dp)

        Split(stacked = !m.isWide, gap = 72.dp, stackedGap = 56.dp, modifier = Modifier.fillMaxWidth()) {
            Reveal(Modifier.share(1f)) {
                Column(Modifier.fillMaxWidth().construction("Column { Layer(); Rail() }")) {
                    Kicker("Fig. 2a — The stack", Modifier.padding(bottom = 20.dp))
                    ble.layers.forEachIndexed { i, layer -> LayerRow(layer, first = i == 0, last = i == ble.layers.lastIndex) }
                }
            }
            Reveal(Modifier.share(1f), delayMillis = 120) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(40.dp)) {
                    FlowSteps("Installer", "Set up a charger", ble.installerFlow)
                    FlowSteps("Customer", "Pair your charger", ble.customerFlow)
                }
            }
        }

        VSpace(64.dp)
        Reveal(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth()) {
                Kicker("Fig. 2b — One connection, start to finish", Modifier.padding(bottom = 24.dp))
                Timeline(ble.lifecycle)
                VSpace(32.dp)
                Split(stacked = m.isCompact, gap = 48.dp, stackedGap = 24.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.share(1f).construction("Mutex.withLock { write(); awaitReply() }", TagSide.Start, outline = false),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Label("At Ready · the command loop", color = Drafting.Redline)
                        Txt(ble.commandLoop, type.body)
                    }
                    Column(Modifier.share(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Label("From any state · the way out")
                        Txt(ble.failurePath, type.body, color = Drafting.InkMuted)
                    }
                }
            }
        }

        VSpace(64.dp)
        Kicker("Notes on the design", Modifier.padding(bottom = 12.dp))
        Column(Modifier.fillMaxWidth().bottomRule(Drafting.Hairline)) {
            ble.notes.forEachIndexed { i, note ->
                Reveal(Modifier.fillMaxWidth(), delayMillis = 60 * i, distance = 16.dp) {
                    Split(
                        stacked = m.isCompact,
                        gap = 32.dp,
                        stackedGap = 8.dp,
                        modifier = Modifier.fillMaxWidth().topRule(Drafting.Hairline).padding(vertical = 22.dp),
                    ) {
                        Row(Modifier.share(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Callout("${i + 1}", size = 28.dp)
                            Txt(note.title, type.boxTitle, Modifier.weight(1f))
                        }
                        Txt(note.body, type.body, Modifier.share(1.6f), color = Drafting.InkMuted)
                    }
                }
            }
        }
    }
}

private val RailWidth = 28.dp
private val NodeY = 9.dp

/** One layer: a node on the rail, then its label, name and a line about what it does. */
@Composable
private fun LayerRow(layer: BleLayer, first: Boolean, last: Boolean) {
    val type = LocalType.current
    val accent = if (layer.highlight) Drafting.Redline else Drafting.Ink
    val reveal = LocalRevealProgress.current
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Spacer(
            Modifier.width(RailWidth).fillMaxHeight().drawBehind {
                val cx = size.width / 2
                val ny = NodeY.toPx()
                val s = 1.dp.toPx()
                // The rail draws downward as the figure comes in.
                val from = if (first) ny else 0f
                val to = if (last) ny else size.height
                if (to > from) drawLine(Drafting.Ink, Offset(cx, from), Offset(cx, from + (to - from) * reveal()), s)
                node(cx, ny, filled = layer.highlight)
            },
        )
        Column(
            Modifier.weight(1f).padding(start = 14.dp, bottom = if (last) 0.dp else 26.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Label(layer.label, color = if (layer.highlight) Drafting.Redline else Drafting.InkMuted)
            Txt(layer.boxes.joinToString("   /   "), if (layer.highlight) type.boxTitleStrong else type.boxTitle, color = accent)
            Txt(layer.note, type.body, color = Drafting.InkMuted)
        }
    }
}

/** Scan → … → Ready on one line with a node per state; a vertical rail on phones. */
@Composable
private fun Timeline(steps: List<Pair<String, String>>) {
    val type = LocalType.current
    val m = LocalMetrics.current
    val reveal = LocalRevealProgress.current
    if (m.isCompact) {
        Column(Modifier.fillMaxWidth()) {
            steps.forEachIndexed { i, (name, detail) ->
                LayerRow(
                    BleLayer("${i + 1}", listOf(name), detail, highlight = i == steps.lastIndex),
                    first = i == 0,
                    last = i == steps.lastIndex,
                )
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth().construction("StateFlow<ConnectionState>", TagSide.End, outline = false)) {
        steps.forEachIndexed { i, (name, detail) ->
            val last = i == steps.lastIndex
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Spacer(
                    Modifier.fillMaxWidth().height(18.dp).drawBehind {
                        val cy = size.height / 2
                        val nx = 7.dp.toPx()
                        val s = 1.dp.toPx()
                        // Each segment fills in turn, so the line runs left to right.
                        val segment = ((reveal() * steps.size) - i).coerceIn(0f, 1f)
                        if (!last) {
                            drawLine(Drafting.Hairline, Offset(nx, cy), Offset(size.width, cy), s)
                            drawLine(Drafting.Ink, Offset(nx, cy), Offset(nx + (size.width - nx) * segment, cy), s)
                        }
                        node(nx, cy, filled = last)
                    },
                )
                Txt("${i + 1}", type.monoSmall, color = if (last) Drafting.Redline else Drafting.InkMuted)
                Txt(name, type.boxTitle.copy(fontSize = type.body.fontSize * 1.05f), color = if (last) Drafting.Redline else Drafting.Ink)
                Txt(detail, type.monoSmall, Modifier.padding(end = 12.dp), color = Drafting.InkMuted)
            }
        }
    }
}

private fun DrawScope.node(x: Float, y: Float, filled: Boolean) {
    val r = 6.dp.toPx()
    if (filled) {
        drawCircle(Drafting.Redline, r, Offset(x, y))
    } else {
        drawCircle(Drafting.Paper, r, Offset(x, y))
        drawCircle(Drafting.Ink, r, Offset(x, y), style = Stroke(1.dp.toPx()))
    }
}

@Composable
private fun FlowSteps(kicker: String, title: String, steps: List<String>) {
    val type = LocalType.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Kicker(kicker)
        Txt(title, type.title)
        Column(Modifier.fillMaxWidth()) {
            steps.forEachIndexed { i, step ->
                Row(
                    Modifier.fillMaxWidth().topRule(Drafting.Hairline).padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Txt("${i + 1}.", type.mono, Modifier.width(24.dp).alignByBaseline(), color = Drafting.Redline)
                    Txt(step, type.body, Modifier.weight(1f).alignByBaseline())
                }
            }
        }
    }
}
