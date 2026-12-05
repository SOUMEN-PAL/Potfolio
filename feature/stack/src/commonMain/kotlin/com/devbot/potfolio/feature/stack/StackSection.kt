package com.devbot.potfolio.feature.stack

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.ui.construction.TagSide
import com.devbot.potfolio.shared.ui.construction.construction
import com.devbot.potfolio.core.model.PageSection
import com.devbot.potfolio.core.model.Portfolio
import com.devbot.potfolio.shared.motion.LocalRevealProgress
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.Callout
import com.devbot.potfolio.shared.ui.Label
import com.devbot.potfolio.shared.ui.navigation.LinkTarget
import com.devbot.potfolio.shared.ui.SectionHeading
import com.devbot.potfolio.shared.ui.SheetSection
import com.devbot.potfolio.shared.ui.Split
import com.devbot.potfolio.shared.ui.TextLink
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.VSpace
import com.devbot.potfolio.shared.ui.navigation.anchor
import com.devbot.potfolio.shared.ui.dashedBorder
import com.devbot.potfolio.shared.ui.startRule
import com.devbot.potfolio.shared.ui.topRule

private val LayerLabelWidth = 104.dp
private val BandPadding = 16.dp
private val BandGap = 12.dp

/** 2 — Fig. 1: apps on top, the SDK layer (Beacon) in the middle, platforms underneath. */
@Composable
fun StackSection(portfolio: Portfolio, kicker: String) {
    val type = LocalType.current
    val m = LocalMetrics.current
    SheetSection {
        SectionHeading(
            kicker = kicker,
            title = "Where my work sits",
            trailing = { modifier -> Label("Not to scale", modifier) },
        )
        VSpace(40.dp)
        Split(stacked = !m.isWide, gap = 48.dp, stackedGap = 32.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.share(3f)) {
                LayerBand("L3 · Apps") { scope ->
                    portfolio.apps.take(3).forEach { app -> PlainBox(app.shortName, scope = scope) }
                }
                Connectors()
                LayerBand("L2 · SDKs") { scope ->
                    BeaconBox(portfolio.featuredSdk.name, scope)
                    portfolio.otherSdks.firstOrNull()?.let { sdk ->
                        Box(
                            Modifier.boxWidth(scope, 1f).dashedBorder().padding(vertical = 14.dp, horizontal = 16.dp),
                        ) { Txt(sdk.name, type.boxTitle) }
                    }
                }
                Connectors()
                LayerBand("L1 · Platform") { scope ->
                    portfolio.platforms.forEach { platform -> PlainBox(platform, mono = true, scope = scope) }
                }
            }
            val asideModifier = if (m.isWide) {
                Modifier.startRule().padding(start = 24.dp)
            } else {
                Modifier.topRule().padding(top = 24.dp)
            }
            Column(asideModifier.share(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Callout("A", size = 24.dp)
                    Label(portfolio.featuredSdk.name, color = Drafting.Redline)
                }
                Txt(
                    "${portfolio.featuredSdk.tagline} It sits between the platform and the apps above it.",
                    type.bodyMedium,
                )
                TextLink(
                    "SEE PART ${portfolio.featuredSdk.part} →",
                    LinkTarget.Section(PageSection.UnderTheUi),
                    type.label.copy(color = Drafting.Ink),
                    underline = true,
                )
            }
        }
    }
}

/**
 * Where a box sits inside a band: an equal share of the row when the band is a row,
 * full width when it is stacked (scope == null).
 */
private fun Modifier.boxWidth(scope: RowScope?, weight: Float): Modifier =
    if (scope == null) fillMaxWidth() else with(scope) { this@boxWidth.weight(weight).fillMaxHeight() }

@Composable
private fun LayerBand(label: String, boxes: @Composable (RowScope?) -> Unit) {
    val m = LocalMetrics.current
    val band = Modifier
        .fillMaxWidth()
        .border(1.dp, Drafting.Ink)
        .background(Drafting.PaperRaised)
        .padding(BandPadding)
    if (m.isCompact) {
        Column(band, verticalArrangement = Arrangement.spacedBy(BandGap)) {
            // Extra room under the label so a construction tag above the first box can't cover it.
            Label(label, Modifier.padding(bottom = 12.dp))
            boxes(null)
        }
    } else {
        Row(band.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(BandGap)) {
            Label(label, Modifier.width(LayerLabelWidth).align(Alignment.CenterVertically))
            boxes(this)
        }
    }
}

@Composable
private fun PlainBox(text: String, mono: Boolean = false, scope: RowScope?) {
    val type = LocalType.current
    Box(Modifier.boxWidth(scope, 1f).border(1.dp, Drafting.Ink).padding(vertical = 14.dp, horizontal = 16.dp)) {
        Txt(text, if (mono) type.monoLarge else type.boxTitle)
    }
}

@Composable
private fun BeaconBox(name: String, scope: RowScope?) {
    val type = LocalType.current
    Row(
        Modifier
            .boxWidth(scope, 2f)
            .construction("Modifier.border(2.dp, Redline)", TagSide.End, outline = false)
            .border(2.dp, Drafting.Redline)
            .padding(vertical = 14.dp, horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(name, type.boxTitleStrong)
        Callout("A")
    }
}

/** Three short vertical strokes joining one layer to the next. */
@Composable
private fun Connectors() {
    val m = LocalMetrics.current
    val inset: Dp = if (m.isCompact) 0.dp else LayerLabelWidth + BandPadding + BandGap
    Row(
        Modifier.fillMaxWidth().padding(start = inset),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        // Each stroke draws downward as the figure scrolls in.
        val reveal = LocalRevealProgress.current
        repeat(3) {
            Spacer(
                Modifier.width(1.dp).height(36.dp).drawBehind {
                    drawLine(Drafting.Ink, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height * reveal()), size.width)
                },
            )
        }
    }
}
