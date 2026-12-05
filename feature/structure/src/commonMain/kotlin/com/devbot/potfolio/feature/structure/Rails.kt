package com.devbot.potfolio.feature.structure

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.motion.LocalRevealProgress
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.topRule

@Composable
internal fun Rules(rules: List<String>) {
    val type = LocalType.current
    Column(Modifier.fillMaxWidth()) {
        rules.forEachIndexed { i, rule ->
            Row(
                Modifier.fillMaxWidth().topRule(Drafting.Hairline).padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Txt("${i + 1}.", type.mono, Modifier.width(22.dp).alignByBaseline(), color = Drafting.Redline)
                Txt(rule, type.body, Modifier.weight(1f).alignByBaseline())
            }
        }
    }
}

private val RailWidth = 26.dp
private val NodeY = 8.dp

/** A row on the rail: a node at its label, the line running on to the next row. */
@Composable
internal fun RailRow(first: Boolean, last: Boolean, highlight: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val reveal = LocalRevealProgress.current
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Spacer(
            Modifier.width(RailWidth).fillMaxHeight().drawBehind {
                val cx = size.width / 2
                val ny = NodeY.toPx()
                val s = 1.dp.toPx()
                val from = if (first) ny else 0f
                val to = if (last) ny else size.height
                if (to > from) drawLine(Drafting.Ink, Offset(cx, from), Offset(cx, from + (to - from) * reveal()), s)
                // A small arrowhead into the next row: dependencies only point down.
                if (!last && reveal() >= 1f) {
                    val ay = size.height - 2.dp.toPx()
                    val a = 4.dp.toPx()
                    drawLine(Drafting.Ink, Offset(cx, ay), Offset(cx - a, ay - a), s)
                    drawLine(Drafting.Ink, Offset(cx, ay), Offset(cx + a, ay - a), s)
                }
                railNode(cx, ny, highlight)
            },
        )
        Column(Modifier.weight(1f).padding(start = 12.dp, bottom = if (last) 0.dp else 18.dp), content = content)
    }
}

private fun DrawScope.railNode(x: Float, y: Float, highlight: Boolean) {
    val r = 5.dp.toPx()
    if (highlight) {
        drawCircle(Drafting.Redline, r, Offset(x, y))
    } else {
        drawCircle(Drafting.Paper, r, Offset(x, y))
        drawCircle(Drafting.Ink, r, Offset(x, y), style = Stroke(1.dp.toPx()))
    }
}
