package com.devbot.potfolio.feature.structure

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.StructureFigure
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.motion.Reveal
import com.devbot.potfolio.shared.ui.SectionHeading
import com.devbot.potfolio.shared.ui.SheetSection
import com.devbot.potfolio.shared.ui.Split
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.VSpace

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
