package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.Sketch
import com.devbot.potfolio.shared.motion.LocalRevealProgress
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.navigation.anchor

/**
 * A line drawing of an app, in the style of the rest of the sheet: a phone outline, a simplified
 * sketch of the screen, and redline leader lines naming its parts. It draws itself in, stroke by
 * stroke, as its block scrolls into view, and follows the light/dark palette.
 */
@Composable
fun BlueprintSketch(sketch: Sketch, modifier: Modifier = Modifier) {
    val reveal = LocalRevealProgress.current
    val measurer = rememberTextMeasurer()
    val style = LocalType.current.annotation
    Spacer(
        modifier.drawWithCache {
            val built = buildSketch(sketch, size, density)
            val labels: List<TextLayoutResult> = built.notes.map { measurer.measure(it.text.uppercase(), style) }
            val measures = built.marks.map { mark -> PathMeasure().apply { setPath(mark.path, false) } }
            // Reused every frame of the draw-in, rather than a new Path per stroke per frame.
            val partials = built.marks.map { Path() }
            val thin = 1.2.dp.toPx()
            val thick = 2.2.dp.toPx()
            onDrawBehind {
                val p = reveal()
                built.marks.forEachIndexed { i, mark ->
                    val lp = ((p - mark.start) / Span).coerceIn(0f, 1f)
                    if (lp <= 0f) return@forEachIndexed
                    val color = if (mark.accent) Drafting.Redline else Drafting.Ink
                    when {
                        mark.fill -> drawPath(mark.path, color, alpha = lp)
                        lp >= 1f -> drawPath(mark.path, color, style = Stroke(if (mark.heavy) thick else thin))
                        else -> {
                            val partial = partials[i]
                            partial.rewind()
                            measures[i].getSegment(0f, measures[i].length * lp, partial, true)
                            drawPath(partial, color, style = Stroke(if (mark.heavy) thick else thin))
                        }
                    }
                }
                // Leader lines run out to the right of the drawing, then the label.
                built.notes.forEachIndexed { i, note ->
                    val lp = ((p - note.start) / Span).coerceIn(0f, 1f)
                    if (lp <= 0f) return@forEachIndexed
                    val label = labels[i]
                    val endX = built.labelX
                    val x = note.anchor.x + (endX - note.anchor.x) * lp
                    drawCircle(Drafting.Redline, 2.dp.toPx(), note.anchor, alpha = lp)
                    drawLine(Drafting.Redline, note.anchor, Offset(x, note.anchor.y), 1.dp.toPx(), alpha = lp)
                    if (lp > 0.6f) {
                        drawText(
                            label,
                            color = Drafting.Redline,
                            topLeft = Offset(endX + 6.dp.toPx(), note.anchor.y - label.size.height / 2f),
                            alpha = (lp - 0.6f) / 0.4f,
                        )
                    }
                }
            }
        },
    )
}

/** How much of the reveal each stroke takes to draw. */
private const val Span = 0.4f

private class Mark(val path: Path, val start: Float, val accent: Boolean, val fill: Boolean, val heavy: Boolean)
private class Note(val anchor: Offset, val text: String, val start: Float)
private class Built(val marks: List<Mark>, val notes: List<Note>, val labelX: Float)

/** Builds marks in "screen" coordinates: 0..1 across and down the phone's screen. */
private class Builder(private val screen: Rect, private val unit: Float) {
    val marks = mutableListOf<Mark>()
    val notes = mutableListOf<Note>()

    fun x(f: Float) = screen.left + screen.width * f
    fun y(f: Float) = screen.top + screen.height * f

    fun box(l: Float, t: Float, r: Float, b: Float, start: Float, accent: Boolean = false, radius: Float = 0.05f, heavy: Boolean = false) {
        val path = Path().apply { addRoundRect(RoundRect(x(l), y(t), x(r), y(b), CornerRadius(screen.width * radius))) }
        marks += Mark(path, start, accent, fill = false, heavy = heavy)
    }

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, start: Float, accent: Boolean = false, heavy: Boolean = false) {
        val path = Path().apply { moveTo(x(x1), y(y1)); lineTo(x(x2), y(y2)) }
        marks += Mark(path, start, accent, fill = false, heavy = heavy)
    }

    fun poly(points: List<Pair<Float, Float>>, start: Float, accent: Boolean = false, heavy: Boolean = false) {
        val path = Path().apply {
            points.forEachIndexed { i, (px, py) -> if (i == 0) moveTo(x(px), y(py)) else lineTo(x(px), y(py)) }
        }
        marks += Mark(path, start, accent, fill = false, heavy = heavy)
    }

    /** A circle; [r] is a fraction of the screen's width. */
    fun circle(cx: Float, cy: Float, r: Float, start: Float, accent: Boolean = false, fill: Boolean = false) {
        val rr = screen.width * r
        val path = Path().apply { addOval(Rect(Offset(x(cx), y(cy)), rr)) }
        marks += Mark(path, start, accent, fill, heavy = false)
    }

    /** An arc of the oval inside l,t,r,b, in degrees (0 = 3 o'clock, clockwise). */
    fun arc(l: Float, t: Float, r: Float, b: Float, from: Float, sweep: Float, start: Float, accent: Boolean = false, heavy: Boolean = false) {
        val path = Path().apply { addArc(Rect(x(l), y(t), x(r), y(b)), from, sweep) }
        marks += Mark(path, start, accent, fill = false, heavy = heavy)
    }

    fun note(ax: Float, ay: Float, text: String, start: Float) {
        notes += Note(Offset(x(ax), y(ay)), text, start)
    }
}

private fun buildSketch(sketch: Sketch, size: Size, density: Float): Built {
    val dp = density
    // The phone sits left of centre so the labels have room on the right.
    val ph = size.height * 0.84f
    val pw = if (sketch == Sketch.Backend) ph * 0.62f else ph * 0.5f
    val cx = size.width * 0.34f
    val phone = Rect(cx - pw / 2, (size.height - ph) / 2, cx + pw / 2, (size.height + ph) / 2)
    val screen = if (sketch == Sketch.Backend) {
        phone
    } else {
        Rect(phone.left + pw * 0.07f, phone.top + pw * 0.16f, phone.right - pw * 0.07f, phone.bottom - pw * 0.12f)
    }
    val b = Builder(screen, dp)
    val labelX = phone.right + 18 * dp

    if (sketch != Sketch.Backend) {
        // The phone itself: body, earpiece and home bar.
        val body = Path().apply { addRoundRect(RoundRect(phone, CornerRadius(pw * 0.14f))) }
        b.marks += Mark(body, 0f, accent = false, fill = false, heavy = true)
        val ear = Path().apply {
            addRoundRect(RoundRect(Rect(cx - pw * 0.12f, phone.top + pw * 0.06f, cx + pw * 0.12f, phone.top + pw * 0.09f), CornerRadius(pw * 0.02f)))
        }
        b.marks += Mark(ear, 0.08f, accent = false, fill = false, heavy = false)
        val bar = Path().apply { moveTo(cx - pw * 0.15f, phone.bottom - pw * 0.06f); lineTo(cx + pw * 0.15f, phone.bottom - pw * 0.06f) }
        b.marks += Mark(bar, 0.1f, accent = false, fill = false, heavy = false)
    }

    when (sketch) {
        Sketch.Calculator -> {
            b.box(0.04f, 0.03f, 0.96f, 0.24f, 0.18f)
            b.line(0.55f, 0.10f, 0.88f, 0.10f, 0.28f)
            b.line(0.40f, 0.18f, 0.88f, 0.18f, 0.32f, accent = true, heavy = true)
            val cols = 4
            val rows = 5
            for (r in 0 until rows) for (c in 0 until cols) {
                val kx = 0.14f + c * 0.24f
                val ky = 0.36f + r * 0.13f
                val last = r == rows - 1 && c == cols - 1
                b.circle(kx, ky, 0.085f, 0.22f + (r * cols + c) * 0.012f, accent = last, fill = false)
            }
            b.note(0.96f, 0.14f, "Display", 0.6f)
            b.note(0.95f, 0.62f, "4 × 5 keypad", 0.66f)
        }
        Sketch.Quiz -> {
            b.line(0.25f, 0.05f, 0.75f, 0.05f, 0.18f, heavy = true)
            b.box(0.14f, 0.12f, 0.86f, 0.38f, 0.22f, radius = 0.02f)
            b.line(0.14f, 0.207f, 0.86f, 0.207f, 0.3f)
            b.line(0.14f, 0.293f, 0.86f, 0.293f, 0.32f)
            listOf(0.46f, 0.58f, 0.70f, 0.82f).forEachIndexed { i, top ->
                b.box(0.06f, top, 0.94f, top + 0.085f, 0.34f + i * 0.05f, accent = i == 1, radius = 0.12f, heavy = i == 1)
            }
            b.note(0.86f, 0.25f, "Flag", 0.62f)
            b.note(0.94f, 0.62f, "Your answer", 0.68f)
        }
        Sketch.UnitConverter -> {
            b.line(0.06f, 0.05f, 0.55f, 0.05f, 0.18f, heavy = true)
            b.box(0.04f, 0.12f, 0.96f, 0.27f, 0.22f)
            b.poly(listOf(0.78f to 0.18f, 0.83f to 0.22f, 0.88f to 0.18f), 0.3f)
            b.line(0.42f, 0.32f, 0.42f, 0.42f, 0.34f, accent = true, heavy = true)
            b.poly(listOf(0.38f to 0.38f, 0.42f to 0.42f, 0.46f to 0.38f), 0.36f, accent = true, heavy = true)
            b.line(0.58f, 0.42f, 0.58f, 0.32f, 0.36f, accent = true, heavy = true)
            b.poly(listOf(0.54f to 0.36f, 0.58f to 0.32f, 0.62f to 0.36f), 0.38f, accent = true, heavy = true)
            b.box(0.04f, 0.47f, 0.96f, 0.62f, 0.4f)
            b.poly(listOf(0.78f to 0.53f, 0.83f to 0.57f, 0.88f to 0.53f), 0.44f)
            b.line(0.18f, 0.75f, 0.82f, 0.75f, 0.46f, heavy = true)
            b.line(0.32f, 0.83f, 0.68f, 0.83f, 0.5f)
            b.note(0.96f, 0.2f, "From", 0.6f)
            b.note(0.62f, 0.37f, "Convert", 0.64f)
            b.note(0.96f, 0.55f, "To", 0.68f)
        }
        Sketch.TipCalculator -> {
            b.box(0.04f, 0.03f, 0.96f, 0.23f, 0.18f)
            b.line(0.28f, 0.10f, 0.72f, 0.10f, 0.26f)
            b.line(0.36f, 0.17f, 0.64f, 0.17f, 0.3f, accent = true, heavy = true)
            b.box(0.04f, 0.30f, 0.96f, 0.40f, 0.3f)
            b.line(0.06f, 0.50f, 0.34f, 0.50f, 0.36f)
            b.circle(0.70f, 0.50f, 0.05f, 0.38f)
            b.circle(0.86f, 0.50f, 0.05f, 0.4f)
            b.line(0.06f, 0.64f, 0.94f, 0.64f, 0.42f)
            b.line(0.06f, 0.64f, 0.52f, 0.64f, 0.46f, accent = true, heavy = true)
            b.circle(0.52f, 0.64f, 0.05f, 0.5f, accent = true, fill = true)
            b.line(0.06f, 0.73f, 0.30f, 0.73f, 0.5f)
            b.note(0.92f, 0.50f, "Split", 0.62f)
            b.note(0.94f, 0.64f, "Tip %", 0.68f)
        }
        Sketch.Quotes -> {
            b.circle(0.14f, 0.15f, 0.045f, 0.2f, accent = true, fill = true)
            b.circle(0.27f, 0.15f, 0.045f, 0.22f, accent = true, fill = true)
            b.line(0.12f, 0.17f, 0.10f, 0.23f, 0.24f, accent = true, heavy = true)
            b.line(0.25f, 0.17f, 0.23f, 0.23f, 0.25f, accent = true, heavy = true)
            b.box(0.04f, 0.28f, 0.96f, 0.66f, 0.26f)
            b.line(0.10f, 0.36f, 0.90f, 0.36f, 0.32f)
            b.line(0.10f, 0.43f, 0.82f, 0.43f, 0.35f)
            b.line(0.10f, 0.50f, 0.66f, 0.50f, 0.38f)
            b.line(0.10f, 0.59f, 0.40f, 0.59f, 0.42f, accent = true, heavy = true)
            b.poly(listOf(0.16f to 0.83f, 0.10f to 0.88f, 0.16f to 0.93f), 0.46f, heavy = true)
            b.poly(listOf(0.84f to 0.83f, 0.90f to 0.88f, 0.84f to 0.93f), 0.48f, heavy = true)
            b.note(0.96f, 0.47f, "Cached in Room", 0.62f)
            b.note(0.90f, 0.88f, "Previous / next", 0.68f)
        }
        Sketch.Marketplace -> {
            b.box(0.04f, 0.03f, 0.96f, 0.20f, 0.18f)
            b.line(0.10f, 0.09f, 0.40f, 0.09f, 0.24f)
            b.line(0.10f, 0.15f, 0.30f, 0.15f, 0.26f, accent = true, heavy = true)
            listOf(0.2f, 0.5f, 0.8f).forEachIndexed { i, rx ->
                b.circle(rx, 0.32f, 0.09f, 0.28f + i * 0.03f)
                b.arc(rx - 0.09f, 0.32f - 0.09f * 0.5f, rx + 0.09f, 0.32f + 0.09f * 0.5f, -90f, 110f + i * 60f, 0.34f + i * 0.03f, accent = true, heavy = true)
            }
            listOf(0.45f, 0.57f, 0.69f).forEachIndexed { i, top ->
                b.box(0.04f, top, 0.96f, top + 0.09f, 0.4f + i * 0.04f, radius = 0.06f)
                b.circle(0.13f, top + 0.045f, 0.035f, 0.44f + i * 0.04f)
                b.line(0.22f, top + 0.045f, 0.55f, top + 0.045f, 0.46f + i * 0.04f)
            }
            b.line(0.0f, 0.90f, 1.0f, 0.90f, 0.52f)
            b.circle(0.5f, 0.90f, 0.08f, 0.54f, accent = true, fill = true)
            b.note(0.89f, 0.32f, "Orders", 0.62f)
            b.note(0.96f, 0.62f, "Transactions", 0.66f)
            b.note(0.58f, 0.90f, "Add produce", 0.7f)
        }
        Sketch.Stocks -> {
            b.box(0.04f, 0.03f, 0.96f, 0.13f, 0.18f, radius = 0.1f)
            b.circle(0.12f, 0.08f, 0.028f, 0.22f)
            b.line(0.14f, 0.10f, 0.17f, 0.12f, 0.24f)
            b.box(0.04f, 0.19f, 0.96f, 0.60f, 0.26f)
            b.box(0.10f, 0.24f, 0.28f, 0.34f, 0.3f, radius = 0.03f)
            b.line(0.34f, 0.27f, 0.84f, 0.27f, 0.32f)
            b.line(0.34f, 0.32f, 0.62f, 0.32f, 0.34f)
            b.poly(
                listOf(0.10f to 0.53f, 0.22f to 0.50f, 0.34f to 0.52f, 0.46f to 0.45f, 0.58f to 0.47f, 0.70f to 0.41f, 0.82f to 0.43f, 0.90f to 0.39f),
                0.38f, accent = true, heavy = true,
            )
            listOf(0.68f, 0.76f, 0.84f).forEachIndexed { i, ly -> b.line(0.06f, ly, 0.94f, ly, 0.46f + i * 0.03f) }
            b.note(0.96f, 0.08f, "Symbol search", 0.62f)
            b.note(0.90f, 0.39f, "Price", 0.68f)
        }
        Sketch.AppLock -> {
            val xs = listOf(0.08f, 0.40f, 0.72f)
            val ys = listOf(0.05f, 0.21f, 0.37f)
            ys.forEachIndexed { r, ty ->
                xs.forEachIndexed { c, tx ->
                    val blocked = r == 1 && c == 2
                    b.box(tx, ty, tx + 0.20f, ty + 0.11f, 0.2f + (r * 3 + c) * 0.02f, accent = blocked, radius = 0.05f, heavy = blocked)
                    if (blocked) {
                        b.line(tx + 0.03f, ty + 0.02f, tx + 0.17f, ty + 0.09f, 0.42f, accent = true, heavy = true)
                        b.line(tx + 0.17f, ty + 0.02f, tx + 0.03f, ty + 0.09f, 0.44f, accent = true, heavy = true)
                    }
                }
            }
            b.arc(0.36f, 0.56f, 0.64f, 0.80f, 180f, 180f, 0.44f, accent = true, heavy = true)
            b.line(0.36f, 0.68f, 0.36f, 0.70f, 0.46f, accent = true, heavy = true)
            b.line(0.64f, 0.68f, 0.64f, 0.70f, 0.46f, accent = true, heavy = true)
            b.box(0.28f, 0.70f, 0.72f, 0.92f, 0.48f, accent = true, radius = 0.06f, heavy = true)
            b.circle(0.5f, 0.80f, 0.03f, 0.54f, accent = true, fill = true)
            b.note(0.92f, 0.265f, "Blocked app", 0.62f)
            b.note(0.72f, 0.81f, "Accessibility service", 0.68f)
        }
        Sketch.Backend -> {
            listOf(0.04f, 0.30f, 0.56f).forEachIndexed { i, top ->
                b.box(0.04f, top, 0.96f, top + 0.16f, 0.1f + i * 0.08f, accent = i == 1, radius = 0.04f, heavy = i == 1)
                b.line(0.12f, top + 0.06f, 0.48f, top + 0.06f, 0.18f + i * 0.08f)
                b.line(0.12f, top + 0.11f, 0.34f, top + 0.11f, 0.2f + i * 0.08f)
                if (i < 2) b.line(0.5f, top + 0.16f, 0.5f, top + 0.26f, 0.24f + i * 0.08f)
            }
            b.line(0.5f, 0.72f, 0.5f, 0.80f, 0.42f)
            b.arc(0.22f, 0.80f, 0.78f, 0.86f, 0f, 360f, 0.44f)
            b.line(0.22f, 0.83f, 0.22f, 0.95f, 0.46f)
            b.line(0.78f, 0.83f, 0.78f, 0.95f, 0.46f)
            b.arc(0.22f, 0.92f, 0.78f, 0.98f, 0f, 180f, 0.48f)
            b.note(0.96f, 0.12f, "Modules", 0.6f)
            b.note(0.96f, 0.38f, "JWT sessions", 0.64f)
            b.note(0.96f, 0.64f, "Roles", 0.68f)
            b.note(0.78f, 0.89f, "Database", 0.72f)
        }
    }
    return Built(b.marks, b.notes, labelX)
}
