package com.devbot.potfolio.toys

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.pow

/**
 * The shadow in something sunk into the page, with corners of [corner] and an edge as soft as [blur]. It lies on the
 * background and under what is inside.
 *
 * Compose's own inner shadow is a picture as large as the thing itself, and Skia copies it whenever the page is drawn, also
 * with the thing far out of sight. For the wall that was 17 ms in every frame of the opening. These are a few lines.
 */
internal fun Modifier.sunk(corner: Dp, blur: Dp, color: Color, down: Dp = 2.dp): Modifier = drawWithCache {
    val soft = blur.toPx() / 2
    val beyond = down.toPx() + soft * 2
    val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(corner.toPx()))) }
    // The lines lie over each other, and are as dark as the color where all of them do.
    val one = color.copy(alpha = 1f - (1f - color.alpha).pow(1f / Reaches.size))
    onDrawBehind {
        clipPath(shape) {
            for (reach in Reaches) {
                val inner = reach * soft
                val middle = (inner - beyond) / 2
                drawRoundRect(
                    one,
                    Offset(middle, middle + down.toPx()),
                    Size(size.width - middle * 2, size.height - middle * 2),
                    CornerRadius((corner.toPx() - middle).coerceAtLeast(0f)),
                    Stroke(inner + beyond),
                )
            }
        }
    }
}

/** How far in each line reaches, so that together they fade as a blurred edge does. */
private val Reaches = floatArrayOf(-1.534f, -0.887f, -0.489f, -0.157f, 0.157f, 0.489f, 0.887f, 1.534f)
