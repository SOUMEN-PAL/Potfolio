package com.devbot.potfolio.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.theme.Drafting
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// The manga look's drawing kit. Every colour is read from Drafting inside the draw lambdas, so a
// theme switch redraws these without recomposing anything.

/**
 * A manga panel: a block of paper inside a heavy ink border. With a [slant] its top and bottom
 * edges run uphill to the right by that much, so stacked panels leave parallel slanted gutters,
 * the way an action page is cut. The content needs at least [slant] of padding top and bottom.
 */
fun Modifier.mangaPanel(slant: Dp = 0.dp, border: Dp = 3.dp): Modifier = drawWithCache {
    val s = border.toPx()
    val k = slant.toPx()
    val outline = Path().apply {
        moveTo(s / 2, k + s / 2)
        lineTo(size.width - s / 2, s / 2)
        lineTo(size.width - s / 2, size.height - k - s / 2)
        lineTo(s / 2, size.height - s / 2)
        close()
    }
    val stroke = Stroke(s, join = StrokeJoin.Miter)
    onDrawBehind {
        drawPath(outline, Drafting.PaperRaised)
        drawPath(outline, Drafting.Ink, style = stroke)
    }
}

/**
 * Screentone: a field of halftone dots on the classic 45° screen, clipped to this element.
 * With [fade] the dots shrink towards the top, as a gradient tone does.
 */
fun Modifier.screentone(step: Dp = 7.dp, dot: Dp = 2.4.dp, fade: Boolean = false, color: () -> Color = { Drafting.Hatch }): Modifier =
    drawWithCache {
        val px = step.toPx()
        // Rows of dots, each row offset half a step from the last: a 45° screen.
        val bands = if (fade) 6 else 1
        val rows = (size.height / px).toInt() + 1
        val points = List(bands) { ArrayList<Offset>() }
        for (r in 0..rows) {
            val y = r * px
            val band = if (fade) (y / size.height * bands).toInt().coerceIn(0, bands - 1) else 0
            var x = if (r % 2 == 0) 0f else px / 2
            while (x <= size.width) {
                points[band] += Offset(x, y); x += px
            }
        }
        val dotPx = dot.toPx()
        onDrawBehind {
            clipRect {
                val c = color()
                points.forEachIndexed { i, band ->
                    val w = if (fade) dotPx * (0.25f + 0.75f * (i + 1) / bands) else dotPx
                    drawPoints(band, PointMode.Points, c, strokeWidth = w, cap = StrokeCap.Round)
                }
            }
        }
    }

/**
 * The backdrop the manga page sits on: a light screentone that, like the drafting grid, is
 * drawn once per window and slid by the scroll in its own layer.
 */
@Composable
fun ScrollingScreentone(scrollPx: () -> Int, modifier: Modifier = Modifier, step: Dp = 9.dp) {
    Spacer(
        modifier
            .fillMaxSize()
            // The pattern repeats every two rows (alternate rows are offset), so slide by that.
            .graphicsLayer { translationY = -(scrollPx() % (step.toPx() * 2)) }
            .screentone(step = step, dot = 2.dp) { Drafting.GridLine },
    )
}

/**
 * Focus lines (shūchūsen): tapering ink wedges that run in from beyond the edges and stop short
 * of an ellipse around the middle, pulling the eye to whatever sits there. [clear] is how much
 * of the element, from the middle out, stays free of lines (1 = the ellipse touches the edges).
 */
fun Modifier.focusLines(
    count: Int = 120,
    clear: Float = 0.72f,
    seed: Int = 7,
    color: () -> Color = { Drafting.Ink },
): Modifier = drawWithCache {
    val rnd = Random(seed)
    val cx = size.width / 2
    val cy = size.height / 2
    val rx = size.width / 2
    val ry = size.height / 2
    val wedges = Path()
    repeat(count) { i ->
        val a = ((i + rnd.nextFloat() * 0.8f) / count * 2 * PI).toFloat()
        val tip = clear * (0.88f + rnd.nextFloat() * 0.3f)
        val half = 0.003f + rnd.nextFloat() * rnd.nextFloat() * 0.016f
        wedges.moveTo(cx + cos(a) * rx * tip, cy + sin(a) * ry * tip)
        wedges.lineTo(cx + cos(a - half) * rx * 1.6f, cy + sin(a - half) * ry * 1.6f)
        wedges.lineTo(cx + cos(a + half) * rx * 1.6f, cy + sin(a + half) * ry * 1.6f)
        wedges.close()
    }
    onDrawBehind { clipRect { drawPath(wedges, color()) } }
}

/**
 * An SFX burst: a jagged starburst around this element, filled and inked, for the stamps.
 * Its valleys clear an ellipse a little inside the bounds and its spikes reach about a fifth
 * past them, so give the content generous padding, wider than it is tall.
 */
fun Modifier.burst(spikes: Int = 16, seed: Int = 3, fill: () -> Color, ink: () -> Color = { Drafting.Ink }): Modifier =
    drawWithCache {
        val rnd = Random(seed)
        val cx = size.width / 2
        val cy = size.height / 2
        // An ellipse that clears the corners of the content, with spikes out from it.
        val rx = size.width / 2 * 1.06f
        val ry = size.height / 2 * 1.2f
        val star = Path()
        val n = spikes * 2
        for (i in 0 until n) {
            val a = (i.toFloat() / n * 2 * PI).toFloat() - PI.toFloat() / 2
            val r = if (i % 2 == 0) 1.05f + rnd.nextFloat() * 0.12f else 0.88f + rnd.nextFloat() * 0.05f
            val x = cx + cos(a) * rx * r
            val y = cy + sin(a) * ry * r
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        val stroke = Stroke(2.5.dp.toPx(), join = StrokeJoin.Miter)
        onDrawBehind {
            drawPath(star, fill())
            drawPath(star, ink(), style = stroke)
        }
    }

/**
 * A speech bubble around [content], with its tail at [tailAt] along the bottom edge (0 is the
 * left end) pointing down and to the left, at whatever is said to be speaking.
 */
@Composable
fun SpeechBubble(modifier: Modifier = Modifier, tailAt: Float = 0.16f, content: @Composable BoxScope.() -> Unit) {
    val tail = 26.dp
    Box(
        modifier
            .drawWithCache {
                val s = 2.5.dp.toPx()
                val t = tail.toPx()
                val body = size.height - t
                val radius = minOf(body / 2, 44.dp.toPx())
                val round = Path().apply {
                    addRoundRect(RoundRect(s / 2, s / 2, size.width - s / 2, body, CornerRadius(radius)))
                }
                val x = size.width * tailAt
                val point = Path().apply {
                    moveTo(x, body - s * 3)
                    lineTo(x + t * 1.1f, body - s * 3)
                    lineTo(x - t * 0.5f, size.height - s / 2)
                    close()
                }
                val bubble = Path().apply { op(round, point, PathOperation.Union) }
                val stroke = Stroke(s, join = StrokeJoin.Round)
                onDrawBehind {
                    drawPath(bubble, Drafting.PaperRaised)
                    drawPath(bubble, Drafting.Ink, style = stroke)
                }
            }
            .padding(start = 30.dp, end = 30.dp, top = 22.dp, bottom = 22.dp + tail),
        content = content,
    )
}

/**
 * Prints this element's pictures the way a manga is printed, in one ink: every tone becomes
 * screentone dots, near-white stays paper and near-black solid ink. Does nothing on the drawing
 * sheet, or where the platform has no shaders.
 */
fun Modifier.mangaTone(cell: Dp = 3.5.dp): Modifier =
    if (!Drafting.isManga) {
        this
    } else {
        graphicsLayer {
            renderEffect = if (MangaEffects.capturing) {
                grayscaleEffect()
            } else {
                halftoneEffect(cell.toPx(), Drafting.Ink, Drafting.PaperRaised, Drafting.current.isDark, size.width, size.height)
            }
        }
    }

/**
 * The morph snapshots the page into a bitmap on the CPU, where a runtime shader is interpreted
 * pixel by pixel: with the halftone and the dry brush in it, a snapshot took long enough to freeze
 * the tab. For the frame the snapshot is taken, the shaders step aside: pictures print in plain
 * grey (a colour matrix, cheap anywhere) and the brushed titles go without their streaks.
 */
internal object MangaEffects {
    var capturing by mutableStateOf(false)
}

/** Pictures in grey: [mangaTone]'s stand-in while the page is being snapshotted. */
internal expect fun grayscaleEffect(): RenderEffect?

/**
 * Dry-brush ink for the brushed titles: ragged edges, and streaks of paper running through the
 * strokes where the brush ran dry. Does nothing on the drawing sheet.
 */
fun Modifier.dryBrush(): Modifier =
    if (!Drafting.isManga) this else graphicsLayer { renderEffect = if (MangaEffects.capturing) null else dryBrushEffect(density, size.width, size.height) }

/** The effect for [dryBrush] on a [width] × [height] element, or null where the platform can't run shaders. */
internal expect fun dryBrushEffect(density: Float, width: Float, height: Float): RenderEffect?

/** The screentone print for [mangaTone] on a [width] × [height] element, or null where the platform can't run shaders. */
internal expect fun halftoneEffect(cellPx: Float, ink: Color, paper: Color, dark: Boolean, width: Float, height: Float): RenderEffect?

/**
 * Printer's trim marks (tombo) outside each corner of the manga page: a pair of corner lines,
 * one on the trim and one on the bleed. Drawn into the margin, like [registrationMarks]. The
 * trim sits [inset] inside this element's bounds, where the panels' outer edges are.
 */
fun Modifier.trimMarks(reach: Dp = 18.dp, inset: Dp = 0.dp): Modifier = drawBehind {
    val color = Drafting.Ink.copy(alpha = 0.6f)
    val s = 1.dp.toPx()
    val d = reach.toPx()
    val arm = 14.dp.toPx()
    val bleed = 6.dp.toPx()
    val i = inset.toPx()
    val w = size.width - i
    val h = size.height - i
    // For each corner: which way is "out" along x and y.
    listOf(Offset(i, i) to Offset(-1f, -1f), Offset(w, i) to Offset(1f, -1f), Offset(i, h) to Offset(-1f, 1f), Offset(w, h) to Offset(1f, 1f))
        .forEach { (c, out) ->
            for (inset in listOf(0f, bleed)) {
                // A horizontal mark level with the edge, and a vertical one in line with it.
                val y = c.y - out.y * inset
                drawLine(color, Offset(c.x + out.x * (d - arm), y), Offset(c.x + out.x * d, y), s)
                val x = c.x - out.x * inset
                drawLine(color, Offset(x, c.y + out.y * (d - arm)), Offset(x, c.y + out.y * d), s)
            }
        }
}
