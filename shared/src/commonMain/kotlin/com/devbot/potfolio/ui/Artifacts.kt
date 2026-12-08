package com.devbot.potfolio.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.motion.LocalRevealProgress
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalType

/**
 * A rubber stamp, as on an approved drawing. It lands (drops in from larger and fades up)
 * once its block is most of the way revealed. On the manga page it is a sound-effect burst
 * instead, slammed on in [color] with the word lettered across it.
 */
@Composable
fun Stamp(
    title: String,
    detail: String? = null,
    color: Color = Drafting.Redline,
    rotation: Float = -7f,
    modifier: Modifier = Modifier,
) {
    val type = LocalType.current
    val reveal = LocalRevealProgress.current
    if (Drafting.isManga) {
        MangaBurst(title, detail, color, rotation, modifier)
        return
    }
    Box(
        modifier
            .graphicsLayer {
                val p = ((reveal() - 0.55f) / 0.4f).coerceIn(0f, 1f)
                alpha = p * 0.9f
                val scale = 1.5f - 0.5f * p
                scaleX = scale
                scaleY = scale
                rotationZ = rotation
            }
            .border(2.dp, color)
            .padding(3.dp)
            .border(1.dp, color)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Txt(
                title.uppercase(),
                type.boxTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.14.em),
                color = color,
                softWrap = false,
            )
            if (detail != null) Txt(detail.uppercase(), type.label.copy(fontSize = 10.sp), color = color, softWrap = false)
        }
    }
}

@Composable
private fun MangaBurst(title: String, detail: String?, color: Color, rotation: Float, modifier: Modifier) {
    val type = LocalType.current
    val reveal = LocalRevealProgress.current
    Box(
        modifier
            .graphicsLayer {
                // Slams in: overshoots, then settles, with no fade.
                val p = ((reveal() - 0.55f) / 0.4f).coerceIn(0f, 1f)
                alpha = if (p > 0f) 1f else 0f
                val scale = if (p < 0.6f) 0.4f + p / 0.6f * 0.8f else 1.2f - (p - 0.6f) / 0.4f * 0.2f
                scaleX = scale
                scaleY = scale
                rotationZ = rotation * 1.4f
            }
            .burst(seed = title.length, fill = { color })
            .padding(horizontal = 40.dp, vertical = 18.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Txt(
                title.uppercase() + "!",
                // Brushed, like a sound effect lettered onto the art.
                type.h2.copy(fontSize = 30.sp, lineHeight = 1.1.em, letterSpacing = 0.02.em, shadow = Shadow(Drafting.Ink, Offset(3f, 3f), 0f)),
                color = Drafting.PaperRaised,
                softWrap = false,
            )
            if (detail != null) {
                Txt(detail.uppercase(), type.label.copy(fontSize = 10.sp), color = Drafting.PaperRaised, softWrap = false)
            }
        }
    }
}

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
