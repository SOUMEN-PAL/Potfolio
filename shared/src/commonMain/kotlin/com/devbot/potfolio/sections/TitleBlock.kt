package com.devbot.potfolio.sections

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.construction.LocalConstructionLines
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.content.Profile
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalMetrics
import com.devbot.potfolio.theme.LocalType
import com.devbot.potfolio.ui.Label
import com.devbot.potfolio.ui.LinkTarget
import com.devbot.potfolio.ui.TextLink
import com.devbot.potfolio.ui.Txt
import com.devbot.potfolio.ui.bottomRule
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import com.devbot.potfolio.platform.saveThemePreference
import com.devbot.potfolio.theme.Palette
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.devbot.potfolio.motion.LocalThemeMorph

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

/** Shows or hides the construction lines across the whole page. */
@Composable
fun ConstructionToggle(modifier: Modifier = Modifier) {
    val lines = LocalConstructionLines.current
    val on = lines.visible
    val knobOffset by animateDpAsState(if (on) 18.dp else 0.dp)
    Row(
        modifier
            .heightIn(min = 44.dp)
            .border(1.dp, Drafting.Ink)
            .background(Drafting.Paper)
            .pointerHoverIcon(PointerIcon.Hand)
            .toggleable(
                value = on,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onValueChange = { lines.visible = it },
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(width = 34.dp, height = 16.dp).background(if (on) Drafting.Redline else Drafting.SwitchOff)) {
            Box(Modifier.padding(3.dp).offset(x = knobOffset).size(10.dp).background(Drafting.Paper))
        }
        Label("Construction lines · ${if (on) "on" else "off"}", color = Drafting.Ink, softWrap = false)
    }
}

/** The sheet's index: one link per section. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IndexNav() {
    val type = LocalType.current
    val linkStyle = type.mono.copy(letterSpacing = type.label.letterSpacing)
    Row(
        Modifier.fillMaxWidth().bottomRule().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FlowRow(
            Modifier.weight(1f).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Txt("INDEX —", linkStyle, color = Drafting.InkMuted)
            PageSection.entries.forEach { section ->
                TextLink("${section.number} ${section.title}".uppercase(), LinkTarget.Section(section), linkStyle)
            }
        }
        ThemeToggle()
    }
}

/** Switches between the paper sheet and the blueprint-at-night sheet, and remembers the choice. */
@Composable
fun ThemeToggle(modifier: Modifier = Modifier) {
    val dark = Drafting.current.isDark
    val morph = LocalThemeMorph.current
    // Where the switch sits on screen, so the morph's ripple starts from it.
    var center by remember { mutableStateOf(Offset.Zero) }
    Row(
        modifier
            .heightIn(min = 44.dp)
            .onGloballyPositioned { center = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f) }
            .pointerHoverIcon(PointerIcon.Hand)
            .toggleable(
                value = dark,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onValueChange = { on ->
                    if (morph != null) {
                        morph.toggle(center)
                    } else {
                        Drafting.current = if (on) Palette.Dark else Palette.Light
                        saveThemePreference(if (on) "dark" else "light")
                    }
                },
            )
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // A half-filled circle: the usual light/dark glyph, drawn so no font has to have it.
        Spacer(
            Modifier.size(16.dp).drawBehind {
                val r = size.minDimension / 2
                drawCircle(Drafting.Ink, r - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
                drawArc(Drafting.Ink, startAngle = 90f, sweepAngle = 180f, useCenter = true)
            },
        )
        // Fixed-width slot: "LIGHT" and "DARK" differ in length, and the switch must not move
        // (the theme morph lines the old snapshot up with the new page).
        Box(Modifier.width(46.dp)) {
            Label(if (dark) "Light" else "Dark", color = Drafting.Ink, softWrap = false)
        }
    }
}
