package com.devbot.potfolio.feature.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.Entry
import com.devbot.potfolio.core.model.Handle
import com.devbot.potfolio.core.model.PageSection
import com.devbot.potfolio.shared.motion.Reveal
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.LinkArea
import com.devbot.potfolio.shared.ui.navigation.LinkTarget
import com.devbot.potfolio.shared.ui.SectionHeading
import com.devbot.potfolio.shared.ui.SheetSection
import com.devbot.potfolio.shared.ui.Split
import com.devbot.potfolio.shared.ui.TextLink
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.navigation.anchor
import com.devbot.potfolio.shared.ui.bottomRule
import com.devbot.potfolio.shared.ui.topRule

/** Notes: Medium articles on one side, open-source work on the other, numbered as one list. */
@Composable
fun NotesSection(
    writing: List<Entry>,
    openSource: List<Entry>,
    medium: Handle,
    kicker: String,
) {
    val type = LocalType.current
    val m = LocalMetrics.current
    SheetSection {
        Split(stacked = !m.isWide, gap = 64.dp, stackedGap = 56.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.share(1f), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                SectionHeading(kicker = kicker, title = "Writing on Medium", titleStyle = type.h2Small)
                NoteList(writing, firstNumber = 1)
                TextLink("All posts on Medium →", LinkTarget.Url(medium.url), type.link, underline = true)
            }
            Column(Modifier.share(1f), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                SectionHeading(kicker = kicker, title = "Open source", titleStyle = type.h2Small)
                NoteList(openSource, firstNumber = writing.size + 1)
            }
        }
    }
}

@Composable
private fun NoteList(entries: List<Entry>, firstNumber: Int) {
    val type = LocalType.current
    val m = LocalMetrics.current
    Column(Modifier.fillMaxWidth().bottomRule()) {
        entries.forEachIndexed { i, entry ->
            val meta = entry.meta + if (entry.url != null) " ↗" else ""
            Reveal(Modifier.fillMaxWidth(), delayMillis = 50 * i, distance = 16.dp) {
                LinkArea(LinkTarget.Url(entry.url), Modifier.fillMaxWidth().topRule(Drafting.Hairline)) { hovered ->
                    val titleColor = if (hovered) Drafting.Redline else Drafting.Ink
                    if (m.isCompact) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Txt("${firstNumber + i}. $meta", type.mono, color = Drafting.InkMuted)
                            Txt(entry.title, type.noteTitle, color = titleColor)
                        }
                    } else {
                        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Txt("${firstNumber + i}.", type.mono, Modifier.width(28.dp).alignByBaseline(), color = Drafting.InkMuted)
                            Txt(entry.title, type.noteTitle, Modifier.weight(1f).alignByBaseline(), color = titleColor)
                            Txt(meta, type.mono, Modifier.alignByBaseline(), color = Drafting.InkMuted)
                        }
                    }
                }
            }
        }
    }
}
