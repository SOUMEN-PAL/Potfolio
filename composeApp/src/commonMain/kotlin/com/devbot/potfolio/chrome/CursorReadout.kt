package com.devbot.potfolio.chrome

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.construction.LocalConstructionLines
import kotlin.math.roundToInt

/** Where the pointer is over the page, in window pixels; null when it is outside. */
@Stable
class PointerTracker {
    var position by mutableStateOf<Offset?>(null)
}

/** Records pointer moves without consuming them, so everything underneath still gets them. */
fun Modifier.trackPointer(tracker: PointerTracker): Modifier = pointerInput(tracker) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            tracker.position = when (event.type) {
                PointerEventType.Exit -> null
                else -> event.changes.firstOrNull()?.position
            }
        }
    }
}

/**
 * CAD-style crosshair and coordinate readout that follows the pointer while construction
 * lines are on. Drawn only — it takes no input, so links underneath stay clickable.
 */
@Composable
fun BoxScope.CursorReadout(tracker: PointerTracker, scroll: ScrollState) {
    val lines = LocalConstructionLines.current
    val style = LocalType.current.annotation
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current.density
    Spacer(
        Modifier
            .fillMaxSize()
            // Its own layer: pointer moves redraw the crosshair, nothing else.
            .graphicsLayer()
            .drawWithCache {
                val s = 1.dp.toPx()
                val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
                val pad = 6.dp.toPx()
                val gap = 14.dp.toPx()
                onDrawBehind {
                    val p = tracker.position ?: return@onDrawBehind
                    if (!lines.visible) return@onDrawBehind
                    val faint = Drafting.Redline.copy(alpha = 0.35f)
                    drawLine(faint, Offset(0f, p.y), Offset(size.width, p.y), s, pathEffect = dash)
                    drawLine(faint, Offset(p.x, 0f), Offset(p.x, size.height), s, pathEffect = dash)
                    val x = (p.x / density).roundToInt()
                    val y = ((p.y + scroll.value) / density).roundToInt()
                    val label = measurer.measure("X ${x.toString().padStart(4, '0')}  Y ${y.toString().padStart(4, '0')} dp", style)
                    var lx = p.x + gap
                    var ly = p.y + gap
                    if (lx + label.size.width + pad * 2 > size.width) lx = p.x - label.size.width - pad * 2 - gap
                    if (ly + label.size.height + pad > size.height) ly = p.y - label.size.height - pad - gap
                    drawRect(Drafting.Paper, Offset(lx, ly), Size(label.size.width + pad * 2, label.size.height + pad))
                    drawText(label, topLeft = Offset(lx + pad, ly + pad / 2))
                }
            },
    )
}
