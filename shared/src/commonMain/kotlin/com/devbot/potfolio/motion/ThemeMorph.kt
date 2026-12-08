package com.devbot.potfolio.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.platform.saveLookPreference
import com.devbot.potfolio.platform.saveThemePreference
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.Look
import com.devbot.potfolio.ui.MangaEffects
import com.devbot.potfolio.theme.Palette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.hypot
import kotlin.math.max

/**
 * Switches light ↔ dark, or drafted ↔ manga, with a morph: the page is snapshotted in the old
 * theme, the theme flips underneath, and the snapshot dissolves through a grid of dots that grow
 * into square pixels, spreading out from where the switch was pressed with a few ripple rings on
 * the front. (Into the manga look, the dots read as screentone.)
 *
 * On the manga page, light ↔ dark plays [MorphStyle.Ink] instead: a few ink splats land across
 * the page, the first on the switch, and then a brush paints the page into its new theme in a few
 * broad strokes, back and forth (see InkPaint).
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
    private var pressed by mutableIntStateOf(0)

    /** True while any morph is waiting for its snapshot or playing. */
    val isRunning: Boolean get() = pressed > 0

    /**
     * True while a switch into manga hides the page completely (until its pupil opens onto it), so
     * the page needn't be drawn underneath. Read in the draw phase; it changes twice per switch, so
     * the page is invalidated twice rather than every frame.
     */
    val coversPage: Boolean get() = covered.value

    private val covered = computedStateOf {
        val top = waves.lastOrNull()
        // Not before the flip (the live page is the picture then), nor in the frames held on the
        // impact: the page is drawn there once in its new look, so its first-draw costs land in the
        // flash. From then until the pupil opens, nothing of it shows.
        top != null && waves.size == 1 && top.style == MorphStyle.EyeCut &&
            top.flipped && top.progress.value > EyeCutImpactShare && top.progress.value < EyeCutCoveredShare
    }

    /**
     * True while a press that must play alone (the switch between looks) is waiting or playing.
     * Nothing else may start meanwhile: the look's switch and the theme's are both shut.
     */
    var isExclusive by mutableStateOf(false)
        private set

    // One snapshot at a time, so each press captures the theme the press before it flipped to.
    private val capture = Mutex()

    /**
     * Morphs from the page as it is now to the page after [flip], spreading out from [from].
     * An [exclusive] morph only starts when nothing else is playing, and nothing starts over it;
     * otherwise a press layers a new wave over the ones still playing. [onStart] runs as the
     * morph starts to play (for its sound), after the snapshot and the flip.
     */
    fun toggle(
        from: Offset,
        style: MorphStyle = MorphStyle.Dots,
        exclusive: Boolean = false,
        onStart: () -> Unit = {},
        onFlip: () -> Unit = {},
        flip: () -> Unit = ::flipTheme,
    ) {
        if (reducedMotion) {
            flip()
            return
        }
        if (isExclusive || (exclusive && pressed > 0)) return
        if (pressed >= MaxWaves) return
        if (style == MorphStyle.Ink && pressed >= MaxInkWaves) return
        pressed++
        if (exclusive) isExclusive = true
        scope.launch {
            try {
                val wave = capture.withLock {
                    // The last press flipped the theme but the page may not have drawn in it yet;
                    // give it two frames, or this snapshot would catch the theme before the flip.
                    if (waves.isNotEmpty()) repeat(2) { withFrameNanos { } }
                    // Capture first, then flip the colours beneath the captured frame. The snapshot is
                    // drawn on the CPU, so the page's shaders step aside for it (see MangaEffects):
                    // two frames for the page to draw without them, then the capture.
                    MangaEffects.capturing = true
                    val shot = try {
                        repeat(2) { withFrameNanos { } }
                        layer.toImageBitmap()
                    } finally {
                        MangaEffects.capturing = false
                    }
                    MorphWave(shot, from, scrollPx(), style, seed = ++presses).also {
                        waves += it
                        // A switch into manga flips later, on its impact frame (below).
                        if (style != MorphStyle.EyeCut) flipUnder(it, flip)
                    }
                }
                try {
                    if (style == MorphStyle.EyeCut) {
                        // The slashes cross the live page; nothing is swapped yet, so nothing shifts.
                        // On the impact frame, when the whole screen inverts, the page flips and the
                        // snapshot takes over: the swap and the flip's long frame hide in the flash,
                        // held for a couple of frames.
                        onStart()
                        wave.progress.animateTo(EyeCutImpactShare, tween((2300 * EyeCutImpactShare).toInt(), easing = LinearEasing))
                        flipUnder(wave, flip)
                        onFlip()
                        repeat(2) { withFrameNanos { } }
                        wave.progress.animateTo(1f, tween((2300 * (1 - EyeCutImpactShare)).toInt(), easing = LinearEasing))
                    } else {
                        // The flip recomposes the whole page in its new look: a long frame or two. Let
                        // those pass with the morph held at its start, so they don't eat into its first beats.
                        repeat(2) { withFrameNanos { } }
                        onStart()
                        // Ink runs in linear time: its splats and strokes are timed in InkPaint.
                        val spec = when (style) {
                            MorphStyle.Ink -> tween<Float>(durationMillis = InkMillis, easing = LinearEasing)
                            else -> tween(durationMillis = 1300, easing = MorphEasing)
                        }
                        wave.progress.animateTo(1f, spec)
                    }
                } finally {
                    // Every older wave is hidden under this one by now, so they all go with it.
                    repeat(waves.indexOf(wave) + 1) { waves.removeAt(0) }
                }
            } finally {
                pressed--
                if (exclusive) isExclusive = false
            }
        }
    }

    // Seeds each wave's ink, so no two switches splat and paint alike.
    private var presses = 0

    /** Flips the page under [wave], and notes the new page's colours on it. */
    private fun flipUnder(wave: MorphWave, flip: () -> Unit) {
        flip()
        wave.flipped = true
        // Ink is laid down in the new page's paper, so the paint and the page it uncovers are one
        // colour; the eye and the cut panels are inked in its ink.
        wave.paper = Drafting.Paper
        wave.ink = Drafting.Ink
    }

    private companion object {
        val MorphEasing = CubicBezierEasing(0.45f, 0.05f, 0.25f, 1f)

        /** How long an ink switch takes, from its first splat until the last stroke has painted the page. */
        const val InkMillis = 2400
    }
}

/** Light ↔ dark, in whichever look the page is in, and remembers the choice. */
fun flipTheme() {
    val palette = Palette.of(Drafting.current.look, dark = !Drafting.current.isDark)
    Drafting.current = palette
    saveThemePreference(if (palette.isDark) "dark" else "light")
}

/** Drafted ↔ manga, keeping light or dark as it is, and remembers the choice. */
fun flipLook() {
    val look = if (Drafting.isManga) Look.Drafted else Look.Manga
    Drafting.current = Palette.of(look, dark = Drafting.current.isDark)
    saveLookPreference(if (look == Look.Manga) "manga" else "drafted")
}

/**
 * How a morph uncovers the new page: a pixel-dot wave, ink splats and brush strokes, or (into the manga page)
 * the old page slashed into slabs that tumble away in 3D, and an eye opening behind them.
 */
enum class MorphStyle { Dots, Ink, EyeCut }

/** One press of the switch: the page as it looked just before it, and the wave spreading from it. */
@Stable
class MorphWave internal constructor(
    val snapshot: ImageBitmap,
    val origin: Offset,
    /** How far the page was scrolled when the snapshot was taken, so the cells sit on the paper grid. */
    val scrolledPx: Int,
    val style: MorphStyle = MorphStyle.Dots,
    seed: Int = 0,
) {
    val progress = Animatable(0f)

    /** The splats and strokes, for an [MorphStyle.Ink] wave. */
    internal val paint: InkPaint? = if (style == MorphStyle.Ink) InkPaint(seed) else null

    /** The eye and the cuts, for an [MorphStyle.EyeCut] wave. */
    internal val eye: EyeCut? = if (style == MorphStyle.EyeCut) EyeCut(seed) else null

    /** The paper and the ink of the page this wave uncovers. */
    internal var paper: Color = Color.White

    /** Whether the page under this wave has flipped yet (a switch into manga flips partway through). */
    internal var flipped by mutableStateOf(false)
    internal var ink: Color = Color.Black

    /**
     * The snapshot as the platform's shader takes it, made on the first frame that draws it.
     * It lives on the wave so it goes when the wave does; a full-page image is not small.
     */
    internal var prepared: Any? = null
}

/** The most waves that play at once; the morph shader has room for this many. */
internal const val MaxWaves = 5

val LocalThemeMorph = staticCompositionLocalOf<ThemeMorph?> { null }

/**
 * Draws this content through [layer] so the theme morph can snapshot it. While [hidden] (a morph
 * covers the whole page), it isn't drawn at all.
 */
fun Modifier.recordInto(layer: GraphicsLayer, hidden: () -> Boolean = { false }): Modifier = drawWithContent {
    if (hidden()) return@drawWithContent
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
        // Its own layer: the morph repaints every frame, and without one each repaint would
        // re-record the page beside it too.
        Modifier.fillMaxSize().graphicsLayer().drawBehind {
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
            // Each ink wave on this frame; null for other waves.
            val inks = waves.map { wave ->
                wave.paint?.let { InkFrame(it, it.layout(wave.origin, size), wave.progress.value, wave.paper) }
            }
            // Each snapshot is the page as it was when its press came. Its own wave and every
            // later one spread over it, so all of them punch through it. The oldest goes on top:
            // wherever no wave has reached yet, the page still looks as it did before the first press.
            for (k in waves.indices.reversed()) {
                val cutters = waves.subList(k, waves.size)
                val brush = if (cutters.all { it.style == MorphStyle.Dots }) {
                    morphBrush(waves[k], fronts.subList(k, fronts.size), cell, band)
                } else {
                    null
                }
                val eye = waves[k].eye
                when {
                    brush != null -> drawRect(brush, size = size)
                    cutters.all { it.style == MorphStyle.Ink } -> {
                        val ink = inkBrush(waves[k], inks.subList(k, inks.size).filterNotNull(), density)
                        if (ink != null) {
                            drawRect(ink, size = size)
                        } else {
                            drawImage(waves[k].snapshot, alpha = cutters.fold(1f) { a, w -> a * (1f - w.progress.value) })
                        }
                    }
                    eye != null && cutters.size == 1 ->
                        eye.draw(this, waves[k].snapshot, waves[k].progress.value, waves[k].flipped)
                    else -> {
                        // No shader support, or dots and ink mixed: fall back to a plain fade of the old frames.
                        val alpha = cutters.fold(1f) { a, w -> a * (1f - w.progress.value) }
                        drawImage(waves[k].snapshot, alpha = alpha)
                    }
                }
            }
            // The drops each wave's splats throw, until its own brush or a later wave paints over them.
            inks.forEachIndexed { i, ink ->
                if (ink == null) return@forEachIndexed
                val later = inks.subList(i + 1, inks.size).filterNotNull()
                ink.paint.drawSpatter(this, ink) { p -> later.any { it.covers(p) } }
            }
            // Ripple rings riding the leading edge of each wave's dots, fading as it reaches the corners.
            val stroke = 2.dp.toPx()
            waves.forEachIndexed { i, wave ->
                if (wave.style != MorphStyle.Dots) return@forEachIndexed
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
