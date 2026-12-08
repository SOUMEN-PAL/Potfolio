package com.devbot.potfolio.sections

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import com.devbot.potfolio.theme.LocalDraftedType
import com.devbot.potfolio.ui.draftedHeight
import com.devbot.potfolio.ui.screentone
import com.devbot.potfolio.theme.LocalMetrics
import com.devbot.potfolio.theme.LocalType
import com.devbot.potfolio.ui.Label
import com.devbot.potfolio.ui.IndexTarget
import com.devbot.potfolio.ui.LinkTarget
import com.devbot.potfolio.ui.TextLink
import com.devbot.potfolio.ui.Txt
import com.devbot.potfolio.ui.bottomRule
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import com.devbot.potfolio.motion.MorphStyle
import com.devbot.potfolio.theme.MangaFontPrefetch
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import com.devbot.potfolio.platform.playMangaEntrance
import com.devbot.potfolio.platform.primeSound
import com.devbot.potfolio.motion.flipLook
import com.devbot.potfolio.motion.flipTheme
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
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
    val sheet = LocalDraftedType.current
    val m = LocalMetrics.current
    // On the manga page the labels and the title are lettered in the mincho, which sits taller
    // than the sheet's type: each keeps the sheet's height, so the switches below stay put.
    @Composable
    fun CellLabel(text: String) = Label(text, Modifier.draftedHeight(text.uppercase(), sheet.label))
    val title = "Portfolio — ${profile.name}"
    val drawing = TitleCell {
        CellLabel("Drawing")
        TextLink(title, LinkTarget.Section(PageSection.Prologue), type.drawingTitle, Modifier.draftedHeight(title, sheet.drawingTitle))
    }
    val discipline = TitleCell {
        CellLabel("Discipline")
        Txt(profile.disciplines.uppercase(), type.code.copy(letterSpacing = type.label.letterSpacing))
    }
    val revision = TitleCell {
        CellLabel("Rev")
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

/**
 * Shows or hides the construction lines across the whole page. The manga page has none, so there
 * the switch gives way to a panel of screentone the same size, and the title block keeps its shape.
 */
@Composable
fun ConstructionToggle(modifier: Modifier = Modifier) {
    if (Drafting.isManga) {
        Box(modifier.fillMaxWidth().height(44.dp).border(1.dp, Drafting.Ink).screentone())
        return
    }
    val lines = LocalConstructionLines.current
    val on = lines.on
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
                onValueChange = { lines.on = it },
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(width = 34.dp, height = 16.dp).background(if (on) Drafting.Pencil else Drafting.SwitchOff)) {
            Box(Modifier.padding(3.dp).offset(x = knobOffset).size(10.dp).background(Drafting.Paper))
        }
        SwitchLabel("Construction lines · ${if (on) "on" else "off"}")
    }
}

/**
 * The sheet's index bar: one link down to Fig. 0, which is the index, and the look and theme
 * switches. On a phone the switches get a row of their own under the link.
 */
@Composable
fun IndexNav() {
    val type = LocalType.current
    val linkStyle = type.mono.copy(letterSpacing = type.label.letterSpacing)
    val index: @Composable (Modifier) -> Unit = { modifier ->
        Row(
            modifier.padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Txt("INDEX —", linkStyle, color = Drafting.InkMuted)
            TextLink("FIG. 0 ↓", IndexTarget, linkStyle)
        }
    }
    val bar = Modifier.fillMaxWidth().bottomRule().padding(horizontal = 20.dp, vertical = 10.dp)
    if (LocalMetrics.current.isCompact) {
        Column(bar) {
            index(Modifier)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                LookToggle()
                ThemeToggle()
            }
        }
    } else {
        Row(bar, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            index(Modifier.weight(1f))
            LookToggle()
            ThemeToggle()
        }
    }
}

/**
 * Switches the whole page between the drawing sheet and the manga page, and remembers the
 * choice. Into manga the sheet is slashed into slabs that tumble away in 3D while an eye opens
 * behind them, and the manga page is in its pupil; back to the drawing sheet it plays the dot wave.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun LookToggle(modifier: Modifier = Modifier) {
    val manga = Drafting.isManga
    val morph = LocalThemeMorph.current
    var center by remember { mutableStateOf(Offset.Zero) }
    // Shut while any morph plays: a switch between looks plays alone, start to finish.
    val enabled = morph?.isRunning != true
    Row(
        modifier
            .heightIn(min = 44.dp)
            .onGloballyPositioned { center = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f) }
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            // The pointer on the switch is the cue to start loading the manga fonts.
            .onPointerEvent(PointerEventType.Enter) { MangaFontPrefetch.wanted = true }
            .toggleable(
                value = manga,
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onValueChange = { on ->
                    val style = if (on) MorphStyle.EyeCut else MorphStyle.Dots
                    // Into manga it plays with sound; the browser only allows that from this click.
                    if (on) primeSound()
                    if (morph != null) {
                        morph.toggle(
                            center, style, exclusive = true,
                            onStart = { if (on) playMangaEntrance(1) },
                            onFlip = { if (on) playMangaEntrance(2) },
                            flip = ::flipLook,
                        )
                    } else {
                        flipLook()
                    }
                },
            )
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // A speech bubble, filled while the page is manga.
        Spacer(
            Modifier.size(width = 18.dp, height = 16.dp).drawBehind {
                val s = 1.dp.toPx()
                val body = size.height * 0.74f
                val bubble = Path().apply {
                    addOval(Rect(s, s, size.width - s, body))
                    moveTo(size.width * 0.3f, body - s * 2)
                    lineTo(size.width * 0.12f, size.height - s / 2)
                    lineTo(size.width * 0.52f, body - s * 2)
                    close()
                }
                if (manga) drawPath(bubble, Drafting.Ink) else drawPath(bubble, Drafting.Ink, style = Stroke(s))
            },
        )
        // Fixed width, so the switch stays put whichever state it names.
        Box(Modifier.width(92.dp)) { SwitchLabel("Manga · ${if (manga) "on" else "off"}") }
    }
}

/** Switches between the paper sheet and the blueprint-at-night sheet, and remembers the choice. */
@Composable
fun ThemeToggle(modifier: Modifier = Modifier) {
    val dark = Drafting.current.isDark
    val morph = LocalThemeMorph.current
    // Shut only while the look is switching; theme presses may layer over each other.
    val enabled = morph?.isExclusive != true
    // Where the switch sits on screen, so the morph's ripple starts from it.
    var center by remember { mutableStateOf(Offset.Zero) }
    Row(
        modifier
            .heightIn(min = 44.dp)
            .onGloballyPositioned { center = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f) }
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .toggleable(
                value = dark,
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onValueChange = {
                    // On the manga page the new theme splashes over the old one like thrown ink.
                    val style = if (Drafting.isManga) MorphStyle.Ink else MorphStyle.Dots
                    if (morph != null) morph.toggle(center, style) else flipTheme()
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
        Box(Modifier.width(46.dp)) { SwitchLabel(if (dark) "Dark" else "Light") }
    }
}

/** A switch's label, set the same in both looks so the switch keeps its size and place. */
@Composable
private fun SwitchLabel(text: String) {
    Txt(text.uppercase(), LocalType.current.control, softWrap = false)
}
