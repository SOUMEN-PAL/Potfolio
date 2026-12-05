package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType

/** A circled reference letter, like "A" pointing from Fig. 1 to part 01. */
@Composable
fun Callout(letter: String, size: Dp = 30.dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).border(1.5.dp, Drafting.Redline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Txt(letter, LocalType.current.mono, color = Drafting.Redline)
    }
}
