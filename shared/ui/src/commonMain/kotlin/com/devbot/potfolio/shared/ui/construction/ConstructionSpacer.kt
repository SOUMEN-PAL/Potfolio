package com.devbot.potfolio.shared.ui.construction

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.LocalType

/** A vertical gap that, with construction lines on, names itself (no box around it). */
@Composable
fun ConstructionSpacer(height: Dp, label: String = "Spacer(${height.value.toInt()}.dp)") {
    val lines = LocalConstructionLines.current
    val style = LocalType.current.annotation
    val measurer = rememberTextMeasurer()
    val text = remember(label, style, measurer) { measurer.measure(label, style, softWrap = false, maxLines = 1) }
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                if (!lines.visible) return@drawBehind
                drawText(text, topLeft = Offset(10.dp.toPx(), (size.height - text.size.height) / 2))
            },
    )
}
