package com.devbot.potfolio.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

/**
 * Switches light ↔ dark with a morph: the page is snapshotted in the old theme, the theme
 * flips underneath, and the snapshot dissolves through a grid of dots that grow into square
 * pixels, spreading out from where the switch was pressed with a few ripple rings on the front.
 */
@Stable
class ThemeMorph(
    private val scope: CoroutineScope,
    private val layer: GraphicsLayer,
    private val reducedMotion: Boolean,
    private val scrollPx: () -> Int,
) {
    /** The page as it looked in the old theme, while the morph runs; null otherwise. */
    var snapshot by mutableStateOf<ImageBitmap?>(null)
        private set
    var origin by mutableStateOf(Offset.Zero)
        private set

    /** How far the page was scrolled when the snapshot was taken, so the cells sit on the paper grid. */
    var scrolledPx by mutableStateOf(0)
        private set
    val progress = Animatable(0f)
    private var job: Job? = null

    fun toggle(from: Offset) {
        val next = if (Drafting.current.isDark) Palette.Light else Palette.Dark
        if (reducedMotion) {
            apply(next)
            return
        }
        job?.cancel()
        job = scope.launch {
            // Capture first, then flip the colours beneath the captured frame.
            val frame = layer.toImageBitmap()
            snapshot = frame
            origin = from
            scrolledPx = scrollPx()
            progress.snapTo(0f)
            apply(next)
            try {
                progress.animateTo(1f, tween(durationMillis = 1300, easing = MorphEasing))
            } finally {
                snapshot = null
            }
        }
    }

    private fun apply(palette: Palette) {
        Drafting.current = palette
        saveThemePreference(if (palette.isDark) "dark" else "light")
    }

    private companion object {
        val MorphEasing = CubicBezierEasing(0.45f, 0.05f, 0.25f, 1f)
    }
}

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
            val image = morph.snapshot ?: return@drawBehind
            val p = morph.progress.value
            val o = morph.origin
            val maxDist = maxOf(
                hypot(o.x, o.y),
                hypot(size.width - o.x, o.y),
                hypot(o.x, size.height - o.y),
                hypot(size.width - o.x, size.height - o.y),
            )
            val band = Band.toPx()
            val cell = Cell.toPx()
            // The paper grid scrolls with the page: its lines sit at multiples of the cell size,
            // offset by however far the page was scrolled.
            val gridOffsetY = -(morph.scrolledPx % cell)
            val brush = morphBrush(image, o, p, cell, band, maxDist, Offset(0f, gridOffsetY))
            if (brush != null) {
                drawRect(brush, size = Size(size.width, size.height))
            } else {
                // No shader support: fall back to a plain fade of the old frame.
                drawImage(image, alpha = 1f - p)
            }
            // Ripple rings riding the leading edge of the dots, fading as the wave reaches the corners.
            val front = p * (maxDist + band)
            val stroke = 2.dp.toPx()
            val fade = kotlin.math.sqrt((1f - p).coerceIn(0f, 1f))
            for (k in 0 until 3) {
                val r = front - k * 26.dp.toPx()
                if (r <= 0f) continue
                val a = 0.75f * fade * (1f - k / 3f)
                drawCircle(Drafting.Redline.copy(alpha = a), r, o, style = Stroke(max(stroke * (1f - k * 0.25f), 1f)))
            }
        },
    )
}

/**
 * A brush that paints [image] with a dot-grid hole punched in it wherever the morph has
 * passed. Null when shaders aren't available, in which case the overlay just fades.
 */
internal expect fun morphBrush(
    image: ImageBitmap,
    origin: Offset,
    progress: Float,
    cellPx: Float,
    bandPx: Float,
    maxDist: Float,
    gridOffset: Offset,
): Brush?
