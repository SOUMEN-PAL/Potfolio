package com.devbot.potfolio.shared.ui.construction

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.motion.LocalRevealProgress

/** A drafting dimension line spanning the full width, labelled in the middle. */
@Composable
fun DimensionLine(label: String, modifier: Modifier = Modifier) {
    val lines = LocalConstructionLines.current
    val style = LocalType.current.annotation
    val measurer = rememberTextMeasurer()
    val text = remember(label, style, measurer) { measurer.measure(label, style, softWrap = false, maxLines = 1) }
    val reveal = LocalRevealProgress.current
    Spacer(
        modifier
            .fillMaxWidth()
            .height(14.dp)
            .drawBehind {
                if (!lines.visible) return@drawBehind
                val p = reveal().coerceIn(0f, 1f)
                val s = 1.dp.toPx()
                val cy = size.height / 2
                val arrow = 6.dp.toPx()
                val red = Drafting.Redline
                // Grows out from the middle; the end ticks and arrowheads land when it arrives.
                val half = size.width / 2 * p
                val left = size.width / 2 - half
                val right = size.width / 2 + half
                drawLine(red, Offset(left, cy), Offset(right, cy), s)
                if (p > 0.98f) {
                    drawLine(red, Offset(s / 2, 0f), Offset(s / 2, size.height), s)
                    drawLine(red, Offset(size.width - s / 2, 0f), Offset(size.width - s / 2, size.height), s)
                    drawLine(red, Offset(0f, cy), Offset(arrow, cy - arrow / 2), s)
                    drawLine(red, Offset(0f, cy), Offset(arrow, cy + arrow / 2), s)
                    drawLine(red, Offset(size.width, cy), Offset(size.width - arrow, cy - arrow / 2), s)
                    drawLine(red, Offset(size.width, cy), Offset(size.width - arrow, cy + arrow / 2), s)
                }
                val pad = 10.dp.toPx()
                val w = text.size.width + pad * 2
                val x = (size.width - w) / 2
                val labelAlpha = ((p - 0.4f) / 0.4f).coerceIn(0f, 1f)
                drawRect(Drafting.Paper, Offset(x, 0f), Size(w, size.height), alpha = labelAlpha)
                drawText(text, topLeft = Offset(x + pad, cy - text.size.height / 2), alpha = labelAlpha)
            },
    )
}
