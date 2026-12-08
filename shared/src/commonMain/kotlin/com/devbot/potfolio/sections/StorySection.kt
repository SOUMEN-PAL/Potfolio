package com.devbot.potfolio.sections

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.construction.ConstructionSpacer
import com.devbot.potfolio.construction.DimensionLine
import com.devbot.potfolio.construction.TagSide
import com.devbot.potfolio.construction.construction
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.content.Profile
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalMetrics
import com.devbot.potfolio.theme.LocalType
import com.devbot.potfolio.ui.Label
import com.devbot.potfolio.ui.SheetSection
import com.devbot.potfolio.ui.Split
import com.devbot.potfolio.ui.Txt
import com.devbot.potfolio.ui.VSpace
import com.devbot.potfolio.ui.anchor
import com.devbot.potfolio.ui.bottomRule
import com.devbot.potfolio.ui.topRule
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import com.devbot.potfolio.content.Principle
import com.devbot.potfolio.ui.Callout
import com.devbot.potfolio.ui.Kicker
import com.devbot.potfolio.ui.dryBrush

/** Prologue: the headline, a short intro, the at-a-glance facts and the ideas I build by. */
@Composable
fun StorySection(profile: Profile, principles: List<Principle>) {
    val type = LocalType.current
    val m = LocalMetrics.current
    SheetSection(Modifier.anchor(PageSection.Prologue)) {
        DimensionLine("Modifier.fillMaxWidth()")
        VSpace(28.dp)
        Column(Modifier.fillMaxWidth().construction("Column")) {
            val prologue = "Prologue · ${profile.name}, mobile engineer"
            // On the manga page the opening line is the narration caption that starts a story.
            if (Drafting.isManga) {
                Kicker(prologue, Modifier.padding(bottom = 24.dp))
            } else {
                Txt(prologue.uppercase(), type.label.copy(fontSize = type.mono.fontSize), Modifier.padding(bottom = 20.dp))
            }
            Box(Modifier.construction("Text(style = displayLarge)", TagSide.End)) {
                BasicText(
                    text = buildAnnotatedString {
                        append(profile.headline)
                        // On the manga page the red words take an ink shadow, since a red one would vanish.
                        val accent = type.display.shadow?.let { SpanStyle(color = Drafting.Redline, shadow = it.copy(color = Drafting.Ink)) }
                            ?: SpanStyle(color = Drafting.Redline)
                        withStyle(accent) { append(profile.headlineAccent) }
                    },
                    modifier = Modifier.widthIn(max = 1100.dp).dryBrush().semantics { heading() },
                    style = type.display,
                )
            }
            ConstructionSpacer(56.dp)
            Split(
                stacked = !m.isWide,
                gap = 64.dp,
                stackedGap = 32.dp,
                modifier = Modifier.fillMaxWidth().construction("FlowRow(spacedBy(64.dp))"),
            ) {
                Txt(profile.story, type.lead, Modifier.share(2f))
                FactList(
                    listOf(
                        "Now" to "${profile.role} at ${profile.company}",
                        "Based" to "${profile.city} · remote-friendly",
                        "Status" to profile.availability,
                    ),
                    Modifier.share(1f),
                )
            }
        }
        VSpace(64.dp)
        Kicker("How I build", Modifier.padding(bottom = 20.dp))
        Split(stacked = !m.isWide, gap = 40.dp, stackedGap = 28.dp, modifier = Modifier.fillMaxWidth()) {
            principles.forEachIndexed { i, principle ->
                Column(Modifier.share(1f).topRule().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Callout("${i + 1}", size = 26.dp)
                        Txt(principle.title, type.boxTitleStrong, Modifier.semantics { heading() })
                    }
                    Txt(principle.body, type.body, color = Drafting.InkMuted)
                }
            }
        }
    }
}

@Composable
private fun FactList(facts: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    val type = LocalType.current
    Column(modifier.topRule()) {
        facts.forEachIndexed { i, (label, value) ->
            val last = i == facts.lastIndex
            Row(
                Modifier
                    .fillMaxWidth()
                    .bottomRule(if (last) Drafting.Ink else Drafting.Hairline)
                    .padding(vertical = 10.dp),
            ) {
                Label(label, Modifier.width(100.dp).alignByBaseline())
                Txt(value, type.body.copy(fontSize = type.body.fontSize * 0.94f), Modifier.weight(1f).alignByBaseline())
            }
        }
    }
}
