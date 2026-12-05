package com.devbot.potfolio.feature.structure

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.ModuleLayer
import com.devbot.potfolio.core.model.StructureFigure
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.Kicker
import com.devbot.potfolio.shared.ui.Label
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.VSpace
import com.devbot.potfolio.shared.ui.construction.TagSide
import com.devbot.potfolio.shared.ui.construction.construction

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppLayers(fig: StructureFigure) {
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
