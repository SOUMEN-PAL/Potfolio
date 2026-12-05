package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.motion.Reveal

/** A full-width section of the sheet, ruled off at the bottom and registered for the index. */
@Composable
fun SheetSection(
    modifier: Modifier = Modifier,
    bottomRuleWidth: Dp = 1.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val m = LocalMetrics.current
    Column(
        modifier
            .fillMaxWidth()
            .bottomRule(width = bottomRuleWidth)
            .padding(horizontal = m.sectionPaddingH, vertical = m.sectionPaddingV),
    ) {
        // The whole section slides in once, and its construction lines trace with it.
        Reveal(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
fun VSpace(height: Dp) = Spacer(Modifier.size(width = 0.dp, height = height))
