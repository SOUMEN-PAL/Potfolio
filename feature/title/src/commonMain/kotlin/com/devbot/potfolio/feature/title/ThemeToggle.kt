package com.devbot.potfolio.feature.title

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.platform.saveThemePreference
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.Palette
import com.devbot.potfolio.shared.motion.LocalThemeMorph
import com.devbot.potfolio.shared.ui.Label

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
            Label(if (dark) "Dark" else "Light", color = Drafting.Ink, softWrap = false)
        }
    }
}
