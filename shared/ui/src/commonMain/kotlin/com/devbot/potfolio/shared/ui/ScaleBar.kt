package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.motion.LocalRevealProgress

/** A drawing's scale bar: alternating blocks with distances in dp underneath. */
@Composable
fun ScaleBar(modifier: Modifier = Modifier, segment: Dp = 48.dp, segments: Int = 4) {
    val type = LocalType.current
    val reveal = LocalRevealProgress.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Label("Scale 1:1")
        Spacer(
            Modifier
                .width(segment * segments)
                .height(8.dp)
                .drawBehind {
                    val w = size.width / segments
                    val shown = (reveal() * segments).coerceIn(0f, segments.toFloat())
                    val s = 1.dp.toPx()
                    for (i in 0 until segments) {
                        if (i >= shown) break
                        val x = i * w
                        if (i % 2 == 0) drawRect(Drafting.Ink, Offset(x, 0f), Size(w, size.height))
                        drawRect(Drafting.Ink, Offset(x, 0f), Size(w, size.height), style = Stroke(s))
                    }
                },
        )
        Row(Modifier.width(segment * segments + 24.dp)) {
            for (i in 0..segments) {
                Box(Modifier.width(if (i < segments) segment else 24.dp)) {
                    Txt("${(segment.value * i).toInt()}", type.label.copy(fontSize = 10.sp))
                }
            }
        }
        Label("dp")
    }
}
