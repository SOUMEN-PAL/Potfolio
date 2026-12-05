package com.devbot.potfolio.feature.perf

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.PerfFigure
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.Label
import com.devbot.potfolio.shared.ui.SectionHeading
import com.devbot.potfolio.shared.ui.SheetSection
import com.devbot.potfolio.shared.ui.Split
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.VSpace
import com.devbot.potfolio.shared.ui.topRule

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
