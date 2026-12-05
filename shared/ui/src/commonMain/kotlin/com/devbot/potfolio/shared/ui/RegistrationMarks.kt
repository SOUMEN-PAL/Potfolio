package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.Drafting

/**
 * Printer's registration marks just outside each corner of the sheet — a circle and a cross.
 * Drawn into the page margin, so only use it when that margin is at least [reach] wide.
 */
fun Modifier.registrationMarks(reach: Dp = 18.dp, color: Color = Drafting.Ink.copy(alpha = 0.55f)): Modifier =
    drawBehind {
        val r = 6.dp.toPx()
        val arm = 10.dp.toPx()
        val d = reach.toPx()
        val s = 1.dp.toPx()
        listOf(
            Offset(-d, -d), Offset(size.width + d, -d),
            Offset(-d, size.height + d), Offset(size.width + d, size.height + d),
        ).forEach { c ->
            drawCircle(color, r, c, style = Stroke(s))
            drawLine(color, Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), s)
            drawLine(color, Offset(c.x, c.y - arm), Offset(c.x, c.y + arm), s)
        }
    }
