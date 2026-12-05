package com.devbot.potfolio.feature.milestone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.Milestone
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.designsystem.LocalPalette
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.SectionHeading
import com.devbot.potfolio.shared.ui.SheetSection
import com.devbot.potfolio.shared.ui.Split
import com.devbot.potfolio.shared.ui.Stamp
import com.devbot.potfolio.shared.ui.TextLink
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.VSpace
import com.devbot.potfolio.shared.ui.navigation.LinkTarget

/** A single moment with a rubber stamp beside it — the first merged pull request. */
@Composable
fun MilestoneSection(milestone: Milestone, kicker: String) {
    val type = LocalType.current
    val m = LocalMetrics.current
    val palette = LocalPalette.current
    SheetSection {
        SectionHeading(kicker = kicker, title = milestone.title, titleStyle = type.h2Small)
        VSpace(28.dp)
        Split(stacked = m.isCompact, gap = 48.dp, stackedGap = 28.dp, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.share(2f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Txt(milestone.body, type.bodyLarge, color = palette.inkMuted)
                TextLink("View the pull request ↗", LinkTarget.Url(milestone.url), type.link, underline = true)
            }
            Box(Modifier.share(1f).padding(16.dp), contentAlignment = Alignment.Center) {
                Stamp(milestone.stamp, milestone.stampDetail, rotation = -9f)
            }
        }
    }
}
