package com.devbot.potfolio.shared.motion

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.Drafting
import kotlin.math.hypot
import kotlin.math.max

/**
 * One morph cell is one square of the drafting-paper grid (see Modifier.gridPaper), so each dot
 * grows into exactly one square of the paper behind it.
 */
private val Cell = 24.dp

/** Width of the band over which a cell goes from dot to full pixel. */
private val Band = 220.dp

/** The overlay that plays the morph; draws nothing when no morph is running. */
@Composable
fun ThemeMorphOverlay(morph: ThemeMorph) {
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val waves = morph.waves.toList()
            if (waves.isEmpty()) return@drawBehind
            val band = Band.toPx()
            val cell = Cell.toPx()
            // How far each wave has to travel: from where it was pressed to the farthest corner.
            val maxDists = waves.map { wave ->
                val o = wave.origin
                maxOf(
                    hypot(o.x, o.y),
                    hypot(size.width - o.x, o.y),
                    hypot(o.x, size.height - o.y),
                    hypot(size.width - o.x, size.height - o.y),
                )
            }
            val fronts = waves.mapIndexed { i, wave ->
                WaveFront(
                    origin = wave.origin,
                    front = wave.progress.value * (maxDists[i] + band + cell * 2),
                    // The paper grid scrolls with the page: its lines sit at multiples of the cell
                    // size, offset by however far the page was scrolled.
                    gridOffsetY = -(wave.scrolledPx % cell),
                )
            }
            // Each snapshot is the page as it was when its press came. Its own wave and every
            // later one spread over it, so all of them punch through it. The oldest goes on top:
            // wherever no wave has reached yet, the page still looks as it did before the first press.
            for (k in waves.indices.reversed()) {
                val brush = morphBrush(waves[k], fronts.subList(k, fronts.size), cell, band)
                if (brush != null) {
                    drawRect(brush, size = size)
                } else {
                    // No shader support: fall back to a plain fade of the old frames.
                    val alpha = waves.subList(k, waves.size).fold(1f) { a, w -> a * (1f - w.progress.value) }
                    drawImage(waves[k].snapshot, alpha = alpha)
                }
            }
            // Ripple rings riding the leading edge of each wave's dots, fading as it reaches the corners.
            val stroke = 2.dp.toPx()
            waves.forEachIndexed { i, wave ->
                val p = wave.progress.value
                val front = p * (maxDists[i] + band)
                val fade = kotlin.math.sqrt((1f - p).coerceIn(0f, 1f))
                for (k in 0 until 3) {
                    val r = front - k * 26.dp.toPx()
                    if (r <= 0f) continue
                    val a = 0.75f * fade * (1f - k / 3f)
                    drawCircle(Drafting.Redline.copy(alpha = a), r, wave.origin, style = Stroke(max(stroke * (1f - k * 0.25f), 1f)))
                }
            }
        },
    )
}

/** Where one wave's dots have got to: its origin, its front's distance from it, and the paper grid's offset. */
internal class WaveFront(val origin: Offset, val front: Float, val gridOffsetY: Float)

/**
 * A brush that paints [wave]'s snapshot with a dot-grid hole punched in it wherever any of
 * [cutBy] (at most [MaxWaves], oldest first) has passed. Null when shaders aren't available, in
 * which case the overlay just fades.
 */
internal expect fun morphBrush(
    wave: MorphWave,
    cutBy: List<WaveFront>,
    cellPx: Float,
    bandPx: Float,
): Brush?
