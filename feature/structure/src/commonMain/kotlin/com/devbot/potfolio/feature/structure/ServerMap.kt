package com.devbot.potfolio.feature.structure

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.ServerFeature
import com.devbot.potfolio.core.model.StructureFigure
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.Kicker
import com.devbot.potfolio.shared.ui.Label
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.VSpace

@Composable
internal fun ServerMap(fig: StructureFigure) {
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
