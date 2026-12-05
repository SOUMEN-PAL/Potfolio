package com.devbot.potfolio.feature.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.CodingProfile
import com.devbot.potfolio.core.model.PageSection
import com.devbot.potfolio.core.model.PracticeFigure
import com.devbot.potfolio.shared.motion.Reveal
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.Label
import com.devbot.potfolio.shared.ui.navigation.LinkTarget
import com.devbot.potfolio.shared.ui.SectionHeading
import com.devbot.potfolio.shared.ui.SheetSection
import com.devbot.potfolio.shared.ui.Split
import com.devbot.potfolio.shared.ui.TextLink
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.VSpace
import com.devbot.potfolio.shared.ui.navigation.anchor
import com.devbot.potfolio.shared.ui.topRule

/** Appendix A — the three questions I ask of every problem, then the profiles where the practice lives. */
@Composable
fun PracticeSection(fig: PracticeFigure, kicker: String) {
    val type = LocalType.current
    val m = LocalMetrics.current
    SheetSection(Modifier.anchor(PageSection.Practice)) {
        SectionHeading(kicker = kicker, title = fig.title)
        VSpace(20.dp)
        Txt(fig.intro, type.lead, Modifier.widthIn(max = 860.dp))
        VSpace(40.dp)
        Split(stacked = !m.isWide, gap = 40.dp, stackedGap = 24.dp, modifier = Modifier.fillMaxWidth()) {
            fig.questions.forEachIndexed { i, question ->
                Reveal(Modifier.share(1f), delayMillis = 100 * i) {
                    Column(Modifier.fillMaxWidth().topRule(Drafting.Ink).padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Label("Question ${i + 1}", color = Drafting.Redline)
                        Txt(question, type.h2Small, Modifier.semantics { heading() })
                    }
                }
            }
        }
        VSpace(56.dp)
        Split(stacked = m.isCompact, gap = 56.dp, stackedGap = 40.dp, modifier = Modifier.fillMaxWidth()) {
            fig.profiles.forEachIndexed { i, profile ->
                Reveal(Modifier.share(1f), delayMillis = 120 * i) { Profile(profile) }
            }
        }
    }
}

@Composable
private fun Profile(profile: CodingProfile) {
    val type = LocalType.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Txt(profile.site, type.title)
        TextLink("${profile.handle} ↗", LinkTarget.Url(profile.url), type.code, underline = true)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            profile.stats.forEach { (value, label) ->
                Column(Modifier.weight(1f).topRule(Drafting.Hairline).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Txt(value, type.boxTitleStrong, color = Drafting.Redline)
                    Txt(label, type.monoSmall, color = Drafting.InkMuted)
                }
            }
        }
    }
}
