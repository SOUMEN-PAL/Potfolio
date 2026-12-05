package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/** Lets children of [Split] claim a share of a row, or the full width when stacked. */
interface SplitScope {
    fun Modifier.share(weight: Float = 1f): Modifier
}

private object StackedSplitScope : SplitScope {
    override fun Modifier.share(weight: Float): Modifier = fillMaxWidth()
}

private class RowSplitScope(private val row: RowScope) : SplitScope {
    override fun Modifier.share(weight: Float): Modifier = with(row) { this@share.weight(weight) }
}

/** A row of weighted columns that stacks into one column when [stacked]. */
@Composable
fun Split(
    stacked: Boolean,
    gap: Dp,
    modifier: Modifier = Modifier,
    stackedGap: Dp = gap,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    content: @Composable SplitScope.() -> Unit,
) {
    if (stacked) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(stackedGap)) { StackedSplitScope.content() }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = verticalAlignment) {
            RowSplitScope(this).content()
        }
    }
}
