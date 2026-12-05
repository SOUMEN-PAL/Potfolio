package com.devbot.potfolio.feature.title

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.ui.Label
import com.devbot.potfolio.shared.ui.construction.LocalConstructionLines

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
