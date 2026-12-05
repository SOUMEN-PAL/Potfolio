package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/** Gives [content] a layer of its own, so redrawing it never redraws what's around it. */
@Composable
fun Layer(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().graphicsLayer(), content = content)
}
