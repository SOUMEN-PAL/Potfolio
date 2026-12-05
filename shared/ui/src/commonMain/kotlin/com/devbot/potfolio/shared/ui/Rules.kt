package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.Drafting

fun Modifier.topRule(color: Color = Drafting.Ink, width: Dp = 1.dp): Modifier = drawBehind {
    val s = width.toPx()
    drawLine(color, Offset(0f, s / 2), Offset(size.width, s / 2), s)
}

fun Modifier.bottomRule(color: Color = Drafting.Ink, width: Dp = 1.dp): Modifier = drawBehind {
    val s = width.toPx()
    drawLine(color, Offset(0f, size.height - s / 2), Offset(size.width, size.height - s / 2), s)
}

fun Modifier.startRule(color: Color = Drafting.Ink, width: Dp = 1.dp): Modifier = drawBehind {
    val s = width.toPx()
    drawLine(color, Offset(s / 2, 0f), Offset(s / 2, size.height), s)
}

/** 45° hatching, the drawing convention for "something goes here". */
fun Modifier.hatched(color: Color = Drafting.Hatch, spacing: Dp = 10.dp): Modifier = clipToBounds().drawBehind {
    val step = spacing.toPx()
    val s = 1.dp.toPx()
    var x = -size.height
    while (x < size.width) {
        drawLine(color, Offset(x, size.height), Offset(x + size.height, 0f), s); x += step
    }
}

fun Modifier.dashedBorder(color: Color = Drafting.Ink, width: Dp = 1.dp): Modifier = drawBehind {
    val s = width.toPx()
    drawRect(
        color = color,
        topLeft = Offset(s / 2, s / 2),
        size = Size(size.width - s, size.height - s),
        style = Stroke(s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
    )
}
