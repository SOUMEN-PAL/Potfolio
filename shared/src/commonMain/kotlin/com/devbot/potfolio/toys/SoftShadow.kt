package com.devbot.potfolio.toys

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.shadow.DropShadowPainter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection

/**
 * A drop shadow for something large, with a soft edge.
 *
 * Compose blurs a drop shadow point by point on the processor, and the one under the shelf's receipt took 40 ms on a fast
 * computer. Nothing in it is smaller than its soft edge, so this one is blurred in a sixteenth of the points and drawn larger,
 * which looks the same. As with Compose's own, it should have a layer to itself, or it is blurred again for every frame.
 */
internal fun Modifier.softShadow(shape: Shape, shadow: Shadow): Modifier = drawWithCache {
    val small = Shadow(
        radius = shadow.radius / Larger,
        color = shadow.color,
        spread = shadow.spread / Larger,
        offset = DpOffset(shadow.offset.x / Larger, shadow.offset.y / Larger),
        alpha = shadow.alpha,
        blendMode = shadow.blendMode,
    )
    val painter = DropShadowPainter(Small(shape), small)
    val color = toNothing(shadow.color)
    onDrawBehind {
        scale(Larger, Offset.Zero) { with(painter) { draw(size / Larger, colorFilter = color) } }
    }
}

private const val Larger = 4f

/**
 * The shadow's color. Compose's blur ends where a twentieth of the shadow is still there, and that is a line on anything white
 * behind it. So this takes as much away everywhere, and makes up for it where the shadow is dark.
 */
private fun toNothing(color: Color): ColorFilter {
    val more = color.alpha / (1f - Rest)
    return ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0f, 0f, 0f, 0f, color.red * 255f,
                0f, 0f, 0f, 0f, color.green * 255f,
                0f, 0f, 0f, 0f, color.blue * 255f,
                0f, 0f, 0f, more, -Rest * more * 255f,
            ),
        ),
    )
}

private const val Rest = 0.056f

/** The [shape] for a size that many times smaller. */
private class Small(private val shape: Shape) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        shape.createOutline(size, layoutDirection, Density(density.density / Larger, density.fontScale))
}
