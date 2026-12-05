package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType

@Composable
fun Txt(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    softWrap: Boolean = true,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = if (color == Color.Unspecified) style else style.copy(color = color),
        softWrap = softWrap,
        maxLines = if (softWrap) Int.MAX_VALUE else 1,
    )
}

/** Mono, upper-case annotation text such as "DRAWING" or "TARGETS". */
@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Drafting.InkMuted,
    softWrap: Boolean = true,
) {
    Txt(text.uppercase(), LocalType.current.label, modifier, color, softWrap)
}

/** Red section number, e.g. "3 — PARTS". */
@Composable
fun Kicker(text: String, modifier: Modifier = Modifier) {
    Txt(text.uppercase(), LocalType.current.kicker, modifier)
}

/** Text with a hand-drawn underline under every line, e.g. the big email address. */
@Composable
fun UnderlinedText(
    text: String,
    style: TextStyle,
    underline: Color,
    thickness: Dp,
    offset: Dp,
    modifier: Modifier = Modifier,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    BasicText(
        text = text,
        modifier = modifier.drawBehind {
            val l = layout ?: return@drawBehind
            val t = thickness.toPx()
            for (i in 0 until l.lineCount) {
                val y = l.getLineBaseline(i) + offset.toPx()
                drawLine(underline, Offset(l.getLineLeft(i), y), Offset(l.getLineRight(i), y), t)
            }
        },
        style = style,
        onTextLayout = { layout = it },
    )
}
