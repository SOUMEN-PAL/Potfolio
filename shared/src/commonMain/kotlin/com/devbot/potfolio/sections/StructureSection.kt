package com.devbot.potfolio.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.construction.TagSide
import com.devbot.potfolio.construction.construction
import com.devbot.potfolio.content.ModuleLayer
import com.devbot.potfolio.content.ServerFeature
import com.devbot.potfolio.content.StructureFigure
import com.devbot.potfolio.motion.LocalRevealProgress
import com.devbot.potfolio.motion.Reveal
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalMetrics
import com.devbot.potfolio.theme.LocalType
import com.devbot.potfolio.ui.Kicker
import com.devbot.potfolio.ui.Label
import com.devbot.potfolio.ui.SectionHeading
import com.devbot.potfolio.ui.SheetSection
import com.devbot.potfolio.ui.Split
import com.devbot.potfolio.ui.Txt
import com.devbot.potfolio.ui.VSpace
import com.devbot.potfolio.ui.topRule

/**
 * How I structure an app and a backend: the app's eight enforced layers beside BookAMovie's
 * modular monolith. Drawn with a rail and type rather than boxes.
 */
@Composable
fun StructureSection(fig: StructureFigure, kicker: String) {
    val type = LocalType.current
    val m = LocalMetrics.current
    SheetSection {
        SectionHeading(kicker = kicker, title = fig.title)
        VSpace(20.dp)
        Txt(fig.intro, type.bodyLarge, Modifier.widthIn(max = 860.dp), color = Drafting.InkMuted)
        VSpace(48.dp)
        Split(stacked = !m.isWide, gap = 72.dp, stackedGap = 64.dp, modifier = Modifier.fillMaxWidth()) {
            Reveal(Modifier.share(1f)) { AppLayers(fig) }
            Reveal(Modifier.share(1f), delayMillis = 150) { ServerMap(fig) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppLayers(fig: StructureFigure) {
    val type = LocalType.current
    Column(Modifier.fillMaxWidth().construction("Layer(n) may depend on layers ≤ n", TagSide.Start, outline = false)) {
        Kicker(fig.appTitle, Modifier.padding(bottom = 20.dp))
        fig.appLayers.forEachIndexed { i, layer ->
            RailRow(first = i == 0, last = i == fig.appLayers.lastIndex, highlight = layer.highlight) {
                LayerContent(layer)
            }
        }
        VSpace(24.dp)
        Rules(fig.appRules)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LayerContent(layer: ModuleLayer) {
    val type = LocalType.current
    val accent = if (layer.highlight) Drafting.Redline else Drafting.Ink
    Label(layer.level, color = if (layer.highlight) Drafting.Redline else Drafting.InkMuted)
    FlowRow(
        Modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        layer.modules.forEachIndexed { i, module ->
            Txt(module, if (layer.modules.size == 1) type.boxTitle else type.monoLarge, color = accent)
            if (i < layer.modules.lastIndex) Txt("·", type.monoLarge, color = Drafting.InkMuted)
        }
    }
    Txt(layer.note, type.monoSmall, Modifier.padding(top = 2.dp), color = if (layer.highlight) Drafting.Redline else Drafting.InkMuted)
}

@Composable
private fun ServerMap(fig: StructureFigure) {
    val type = LocalType.current
    Column(Modifier.fillMaxWidth()) {
        Kicker(fig.serverTitle, Modifier.padding(bottom = 20.dp))
        RailRow(first = true, last = false) {
            Label("Clients")
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                fig.serverClients.forEach { (who, route) ->
                    Column {
                        Txt(who, type.boxTitle)
                        Txt(route, type.monoSmall, color = Drafting.InkMuted)
                    }
                }
            }
        }
        RailRow(first = false, last = false) {
            Label("Shell")
            Txt(fig.serverShell.first, type.boxTitle, Modifier.padding(top = 4.dp))
            Txt(fig.serverShell.second, type.monoSmall, color = Drafting.InkMuted)
        }
        RailRow(first = false, last = false, highlight = true) {
            Label("Features · one Maven module each", color = Drafting.Redline)
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                fig.serverFeatures.forEach { FeatureLine(it) }
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusDot(built = true)
                Txt("built", type.monoSmall, color = Drafting.InkMuted)
                StatusDot(built = false)
                Txt("planned", type.monoSmall, color = Drafting.InkMuted)
            }
        }
        RailRow(first = false, last = true) {
            Label("Foundations")
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                fig.serverFoundations.forEach { (name, holds) ->
                    Column {
                        Txt(name, type.boxTitle)
                        Txt(holds, type.monoSmall, color = Drafting.InkMuted)
                    }
                }
            }
        }
        VSpace(24.dp)
        Rules(fig.serverRules)
    }
}

/** One feature: a status dot, its name, what it holds, and the modules it may import. */
@Composable
private fun FeatureLine(feature: ServerFeature) {
    val type = LocalType.current
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatusDot(feature.built, Modifier.padding(top = 6.dp))
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Txt(feature.name, type.boxTitle.copy(fontSize = type.body.fontSize * 1.05f), Modifier.alignByBaseline())
                if (feature.imports.isNotEmpty()) {
                    Txt("→ " + feature.imports.joinToString(" · "), type.monoSmall, Modifier.alignByBaseline(), color = Drafting.Redline)
                }
            }
            Txt(feature.holds, type.monoSmall, color = Drafting.InkMuted)
        }
    }
}

@Composable
private fun StatusDot(built: Boolean, modifier: Modifier = Modifier) {
    Spacer(
        modifier.size(10.dp).drawBehind {
            val r = size.minDimension / 2 - 0.5.dp.toPx()
            if (built) {
                drawCircle(Drafting.Ink, r)
            } else {
                drawCircle(
                    Drafting.InkMuted,
                    r,
                    style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx()))),
                )
            }
        },
    )
}

@Composable
private fun Rules(rules: List<String>) {
    val type = LocalType.current
    Column(Modifier.fillMaxWidth()) {
        rules.forEachIndexed { i, rule ->
            Row(
                Modifier.fillMaxWidth().topRule(Drafting.Hairline).padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Txt("${i + 1}.", type.mono, Modifier.width(22.dp).alignByBaseline(), color = Drafting.Redline)
                Txt(rule, type.body, Modifier.weight(1f).alignByBaseline())
            }
        }
    }
}

private val RailWidth = 26.dp
private val NodeY = 8.dp

/** A row on the rail: a node at its label, the line running on to the next row. */
@Composable
private fun RailRow(first: Boolean, last: Boolean, highlight: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val reveal = LocalRevealProgress.current
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Spacer(
            Modifier.width(RailWidth).fillMaxHeight().drawBehind {
                val cx = size.width / 2
                val ny = NodeY.toPx()
                val s = 1.dp.toPx()
                val from = if (first) ny else 0f
                val to = if (last) ny else size.height
                if (to > from) drawLine(Drafting.Ink, Offset(cx, from), Offset(cx, from + (to - from) * reveal()), s)
                // A small arrowhead into the next row: dependencies only point down.
                if (!last && reveal() >= 1f) {
                    val ay = size.height - 2.dp.toPx()
                    val a = 4.dp.toPx()
                    drawLine(Drafting.Ink, Offset(cx, ay), Offset(cx - a, ay - a), s)
                    drawLine(Drafting.Ink, Offset(cx, ay), Offset(cx + a, ay - a), s)
                }
                railNode(cx, ny, highlight)
            },
        )
        Column(Modifier.weight(1f).padding(start = 12.dp, bottom = if (last) 0.dp else 18.dp), content = content)
    }
}

private fun DrawScope.railNode(x: Float, y: Float, highlight: Boolean) {
    val r = 5.dp.toPx()
    if (highlight) {
        drawCircle(Drafting.Redline, r, Offset(x, y))
    } else {
        drawCircle(Drafting.Paper, r, Offset(x, y))
        drawCircle(Drafting.Ink, r, Offset(x, y), style = Stroke(1.dp.toPx()))
    }
}
