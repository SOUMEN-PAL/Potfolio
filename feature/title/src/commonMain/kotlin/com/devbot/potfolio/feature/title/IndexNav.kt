package com.devbot.potfolio.feature.title

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.TextLink
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.bottomRule
import com.devbot.potfolio.shared.ui.navigation.IndexTarget

/** The sheet's index bar: one link down to Fig. 0, which is the index, and the theme switch. */
@Composable
fun IndexNav() {
    val type = LocalType.current
    val linkStyle = type.mono.copy(letterSpacing = type.label.letterSpacing)
    Row(
        Modifier.fillMaxWidth().bottomRule().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            Modifier.weight(1f).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Txt("INDEX —", linkStyle, color = Drafting.InkMuted)
            TextLink("FIG. 0 ↓", IndexTarget, linkStyle)
        }
        ThemeToggle()
    }
}
