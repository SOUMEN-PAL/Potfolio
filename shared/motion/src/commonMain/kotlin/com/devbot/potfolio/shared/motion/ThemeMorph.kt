package com.devbot.potfolio.shared.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import com.devbot.potfolio.core.platform.saveThemePreference
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.Palette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
