package com.devbot.potfolio.feature.glance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.devbot.potfolio.shared.ui.navigation.LinkTarget
import com.devbot.potfolio.shared.ui.navigation.PageNavigator
import kotlin.math.roundToInt

/** Where a child of [Pinned] goes: the point ([ax], [ay]) of its own size lands on ([x], [y]). */
private data class Pin(val x: Dp, val y: Dp, val ax: Float = 0f, val ay: Float = 0f)

internal fun Modifier.pin(x: Dp, y: Dp, ax: Float = 0f, ay: Float = 0f): Modifier = layoutId(Pin(x, y, ax, ay))

/**
 * A box whose children sit at the drawing's own coordinates: a pinned child at its [Pin], with its
 * size taken into account (right- or centre-aligned to a point); any other child at the origin.
 */
@Composable
internal fun Pinned(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val placed = measurables.map { it.measure(Constraints()) to (it.layoutId as? Pin) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            placed.forEach { (child, pin) ->
                if (pin == null) {
                    child.place(0, 0)
                } else {
                    child.place(
                        (pin.x.toPx() - child.width * pin.ax).roundToInt(),
                        (pin.y.toPx() - child.height * pin.ay).roundToInt(),
                    )
                }
            }
        }
    }
}

/** Hover and click for one part of a link to [target]; parts that share [source] light up together. */
internal fun Modifier.jump(target: LinkTarget, source: MutableInteractionSource, navigator: PageNavigator): Modifier =
    hoverable(source)
        .pointerHoverIcon(PointerIcon.Hand)
        .clickable(source, indication = null, role = Role.Button) { navigator.open(target) }
