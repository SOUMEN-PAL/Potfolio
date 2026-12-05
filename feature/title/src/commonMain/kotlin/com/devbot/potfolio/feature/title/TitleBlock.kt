package com.devbot.potfolio.feature.title

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.PageSection
import com.devbot.potfolio.core.model.Profile
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.Label
import com.devbot.potfolio.shared.ui.TextLink
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.bottomRule
import com.devbot.potfolio.shared.ui.navigation.LinkTarget

/**
 * The drawing's title block: what this sheet is, its discipline and revision, and the switch.
 * One row on desktop, two rows on a tablet, and a single column on a phone.
 */
@Composable
fun TitleBlock(profile: Profile) {
    val type = LocalType.current
    val m = LocalMetrics.current
    val drawing = TitleCell {
        Label("Drawing")
        TextLink("Portfolio — ${profile.name}", LinkTarget.Section(PageSection.Prologue), type.drawingTitle)
    }
    val discipline = TitleCell {
        Label("Discipline")
        Txt(profile.disciplines.uppercase(), type.code.copy(letterSpacing = type.label.letterSpacing))
    }
    val revision = TitleCell {
        Label("Rev")
        Txt(profile.revision, type.code, color = Drafting.Redline)
    }
    val toggle = TitleCell(padding = 10.dp, centered = true) { ConstructionToggle() }

    Column(Modifier.fillMaxWidth().bottomRule(width = 2.dp)) {
        when {
            // One row needs ~1280dp: below that the switch's one-line label would be clipped.
            m.widthDp >= 1280f -> CellRow(drawing to 2.8f, discipline to 2f, revision to 1f, toggle to 1.9f)
            m.isCompact -> listOf(drawing, discipline, revision, toggle).forEachIndexed { i, cell ->
                val ruled = if (i < 3) Modifier.bottomRule() else Modifier
                Box(ruled.fillMaxWidth()) { cell.Render(Modifier.fillMaxWidth()) }
            }
            else -> {
                CellRow(drawing to 2f, revision to 1f, modifier = Modifier.bottomRule())
                CellRow(discipline to 1f, toggle to 1f)
            }
        }
    }
}

private class TitleCell(
    val padding: Dp = 14.dp,
    val centered: Boolean = false,
    val content: @Composable ColumnScope.() -> Unit,
) {
    @Composable
    fun Render(modifier: Modifier) {
        Column(
            modifier.padding(horizontal = if (centered) 16.dp else 20.dp, vertical = padding),
            verticalArrangement = if (centered) Arrangement.Center else Arrangement.spacedBy(2.dp),
            content = content,
        )
    }
}

/** Title-block cells side by side, separated by vertical rules. */
@Composable
private fun CellRow(vararg cells: Pair<TitleCell, Float>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        cells.forEachIndexed { i, (cell, weight) ->
            cell.Render(Modifier.weight(weight).fillMaxHeight())
            if (i < cells.lastIndex) VerticalRule()
        }
    }
}

@Composable
private fun VerticalRule() {
    Box(Modifier.fillMaxHeight().width(1.dp).background(Drafting.Ink))
}
