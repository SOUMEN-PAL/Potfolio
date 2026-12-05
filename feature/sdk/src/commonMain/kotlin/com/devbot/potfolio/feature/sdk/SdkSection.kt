package com.devbot.potfolio.feature.sdk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.ui.construction.construction
import com.devbot.potfolio.core.model.PageSection
import com.devbot.potfolio.core.model.Profile
import com.devbot.potfolio.core.model.Sdk
import com.devbot.potfolio.shared.motion.parallax
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.Callout
import com.devbot.potfolio.shared.ui.Kicker
import com.devbot.potfolio.shared.ui.Label
import com.devbot.potfolio.shared.ui.LinkArea
import com.devbot.potfolio.shared.ui.navigation.LinkTarget
import com.devbot.potfolio.shared.ui.SectionHeading
import com.devbot.potfolio.shared.ui.SheetSection
import com.devbot.potfolio.shared.ui.Split
import com.devbot.potfolio.shared.ui.TextLink
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.VSpace
import com.devbot.potfolio.shared.ui.navigation.anchor
import com.devbot.potfolio.shared.ui.bottomRule
import com.devbot.potfolio.shared.ui.topRule

/** 3 — Parts: Beacon as part 01, then the rest of the SDKs and libraries. */
@Composable
fun SdkSection(featured: Sdk, others: List<Sdk>, profile: Profile, kicker: String) {
    val m = LocalMetrics.current
    SheetSection {
        SectionHeading(kicker = kicker, title = "SDKs & libraries")
        VSpace(48.dp)
        Split(
            stacked = !m.isWide,
            gap = 64.dp,
            stackedGap = 40.dp,
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth(),
        ) {
            FeaturedWordmark(featured, profile, Modifier.share(3f))
            FeaturedSpec(featured, Modifier.share(2f))
        }
        VSpace(48.dp)
        Column(Modifier.fillMaxWidth().construction("LazyColumn").bottomRule()) {
            others.forEach { PartRow(it) }
        }
    }
}

@Composable
private fun FeaturedWordmark(sdk: Sdk, profile: Profile, modifier: Modifier) {
    val type = LocalType.current
    Column(modifier.construction("@Composable fun BeaconSdk()")) {
        Kicker("Part ${sdk.part} · built at ${profile.company}", Modifier.padding(bottom = 14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Txt(sdk.wordmark, type.partName, Modifier.weight(1f, fill = false).parallax(factor = -0.08f))
            Callout("A", size = 40.dp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeaturedSpec(sdk: Sdk, modifier: Modifier) {
    val type = LocalType.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(22.dp)) {
        Txt(sdk.summary, type.bodyLarge)
        Row(Modifier.fillMaxWidth().topRule().bottomRule().padding(vertical = 12.dp)) {
            listOf("Targets" to sdk.targets, "Rev" to sdk.version, "Since" to sdk.since).forEach { (label, value) ->
                Column(Modifier.weight(1f)) {
                    Label(label)
                    Txt(value, type.body)
                }
            }
        }
        sdk.install?.let { line ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Drafting.PaperRaised)
                    .border(1.dp, Drafting.Ink)
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 14.dp, horizontal = 16.dp),
            ) {
                SelectionContainer { Txt(line, type.code) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextLink("Read the docs ↗", LinkTarget.Url(sdk.docsUrl), type.link, underline = true)
            TextLink("Case study →", LinkTarget.Url(sdk.caseStudyUrl), type.link, underline = true)
        }
    }
}

@Composable
private fun PartRow(sdk: Sdk) {
    val type = LocalType.current
    val m = LocalMetrics.current
    LinkArea(LinkTarget.Url(sdk.docsUrl), Modifier.fillMaxWidth().topRule()) { hovered ->
        val nameColor = if (hovered) Drafting.Redline else Drafting.Ink
        val name = type.rowTitle.copy(fontSize = type.h2Small.fontSize * 0.75f)
        val meta = listOf(sdk.targets, sdk.version.takeIf { it.isNotBlank() }?.let { "REV $it" })
            .filterNotNull()
            .joinToString(" · ") + if (sdk.docsUrl != null) " ↗" else ""
        if (m.isCompact) {
            Column(Modifier.padding(vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Label(sdk.part)
                Txt(sdk.name, name, color = nameColor)
                Txt(sdk.summary, type.body, color = Drafting.InkMuted)
                Txt(meta.uppercase(), type.mono)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(vertical = 22.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Label(sdk.part, Modifier.width(40.dp).alignByBaseline())
                Txt(sdk.name, name, Modifier.weight(1f).alignByBaseline(), color = nameColor)
                Txt(sdk.summary, type.body, Modifier.weight(1.4f).alignByBaseline(), color = Drafting.InkMuted)
                // Fixed width so the name and summary columns line up from row to row.
                Txt(meta.uppercase(), type.mono.copy(textAlign = TextAlign.End), Modifier.width(270.dp).alignByBaseline())
            }
        }
    }
}
