package com.devbot.potfolio.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.platform.saveThemePreference
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.Palette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.hypot
import kotlin.math.max

/**
 * Switches light ↔ dark with a morph: the page is snapshotted in the old theme, the theme
 * flips underneath, and the snapshot dissolves through a grid of dots that grow into square
 * pixels, spreading out from where the switch was pressed with a few ripple rings on the front.
 *
 * Pressing again mid-morph starts another wave on top: the page is snapshotted in the theme it
 * is morphing to, the theme flips back, and the new wave spreads over the one still running,
 * which carries on underneath it.
 */
@Stable
class ThemeMorph(
    private val scope: CoroutineScope,
    private val layer: GraphicsLayer,
    private val reducedMotion: Boolean,
    private val scrollPx: () -> Int,
) {
    /** The waves playing now, oldest first; empty when no morph is running. */
    val waves = mutableStateListOf<MorphWave>()

    // Presses that are waiting for their snapshot or still playing. Each holds a full-page
    // snapshot, so spamming the switch stops adding waves at MaxWaves.
    private var pressed = 0

    // One snapshot at a time, so each press captures the theme the press before it flipped to.
    private val capture = Mutex()

    fun toggle(from: Offset) {
        if (reducedMotion) {
            flip()
            return
        }
        if (pressed >= MaxWaves) return
        pressed++
        scope.launch {
            try {
                val wave = capture.withLock {
                    // The last press flipped the theme but the page may not have drawn in it yet;
                    // give it two frames, or this snapshot would catch the theme before the flip.
                    if (waves.isNotEmpty()) repeat(2) { withFrameNanos { } }
                    // Capture first, then flip the colours beneath the captured frame.
                    MorphWave(layer.toImageBitmap(), from, scrollPx()).also {
                        waves += it
                        flip()
                    }
                }
                try {
                    wave.progress.animateTo(1f, tween(durationMillis = 1300, easing = MorphEasing))
                } finally {
                    // Every older wave is hidden under this one by now, so they all go with it.
                    repeat(waves.indexOf(wave) + 1) { waves.removeAt(0) }
                }
            } finally {
                pressed--
            }
        }
    }

    private fun flip() {
        val palette = if (Drafting.current.isDark) Palette.Light else Palette.Dark
        Drafting.current = palette
        saveThemePreference(if (palette.isDark) "dark" else "light")
    }

    private companion object {
        val MorphEasing = CubicBezierEasing(0.45f, 0.05f, 0.25f, 1f)
    }
}

/** One press of the switch: the page as it looked just before it, and the wave spreading from it. */
@Stable
class MorphWave internal constructor(
    val snapshot: ImageBitmap,
    val origin: Offset,
    /** How far the page was scrolled when the snapshot was taken, so the cells sit on the paper grid. */
    val scrolledPx: Int,
) {
    val progress = Animatable(0f)

    /**
     * The snapshot as the platform's shader takes it, made on the first frame that draws it.
     * It lives on the wave so it goes when the wave does; a full-page image is not small.
     */
    internal var prepared: Any? = null
}

/** The most waves that play at once; the morph shader has room for this many. */
internal const val MaxWaves = 5

val LocalThemeMorph = staticCompositionLocalOf<ThemeMorph?> { null }

/** Draws this content through [layer] so the theme morph can snapshot it. */
fun Modifier.recordInto(layer: GraphicsLayer): Modifier = drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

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
