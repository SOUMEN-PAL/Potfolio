package com.devbot.potfolio.chrome

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.Drafting

/** A thin redline bar across the top of the window showing how far down the page you are. */
@Composable
fun BoxScope.ScrollProgressBar(scroll: ScrollState) {
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(3.dp)
            .graphicsLayer()
            .drawBehind {
                val max = scroll.maxValue
                val fraction = if (max <= 0 || max == Int.MAX_VALUE) 0f else scroll.value / max.toFloat()
                drawRect(Drafting.Redline, size = Size(size.width * fraction, size.height))
            },
    )
}
