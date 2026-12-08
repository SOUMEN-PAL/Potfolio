package com.devbot.potfolio.motion

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The manga page's switch between light and dark, played in ink (t runs 0 to 1, linear in time).
 * First a few splats land across the page one after another, the first where the switch was
 * pressed, each throwing tendrils and drops. Then a brush paints the page into its new theme in
 * [StrokeCount] quick strokes going every way: three broad ones along the screen's long side,
 * back and forth from the switch's side, and between them two across it and one on the slant.
 *
 * Everything is laid down in the new page's paper. The splats and drops are solid ink. A stroke
 * is solid for a band behind its bristly front and along its dry, streaky edges; through the
 * middle of it, behind that band, the new page shows. The three long strokes overlap, so between
 * them they paint the whole page, whatever the others leave; anything left over fades into it in
 * the last moments.
 *
 * The overlay's shader draws the splats and strokes (see [inkBrush]); this class lays them out on
 * a screen, times them, and draws the drops.
 */
internal class InkPaint(private val seed: Int) {
    /**
     * A tendril of a splat: its direction, its angular half-width at its root, and its length and
     * the radius of the drop at its end (zero for none), as shares of the splat's radius at rest.
     */
    internal class Finger(val angle: Float, val width: Float, val reach: Float, val tip: Float)

    /** A drop a splat throws: when and where it flies, and the splat it leaves, in shares of the splat's radius. */
    internal class Drop(
        val angle: Float,
        val delay: Float,
        val flight: Float,
        val distance: Float,
        val size: Float,
        val stretch: Float,
        val specks: Int,
    )

    /** One splat: its radius at rest as a share of the screen's short side, when it lands, its shape and its drops. */
    internal class Splat(
        val size: Float,
        val land: Float,
        val phases: FloatArray,
        val fingers: List<Finger>,
        val drops: List<Drop>,
    )

    /** Where everything goes on one screen, for one place the switch was pressed. */
    internal class Layout(
        val origin: Offset,
        val size: Size,
        val centres: List<Offset>,
        val radii: List<Float>,
        val strokes: List<BrushStroke>,
    )

    /** Where a stroke goes before it's timed: a point its path passes through, its direction, its half-width. */
    private class Sweep(val through: Offset, val angle: Float, val half: Float)

    /**
     * One sweep of the brush: a band [half] either side of a path [length] long from [start] along
     * [angle], bowed sideways by [bend] at its middle. Its front sets off at [begin] and takes
     * [time] to run the path. [grain] seeds its bristles.
     */
    internal class BrushStroke(
        val start: Offset,
        val angle: Float,
        val half: Float,
        val length: Float,
        val bend: Float,
        val begin: Float,
        val time: Float,
        val grain: Float,
    ) {
        private val axis = Offset(cos(angle), sin(angle))

        /** How far along its path the middle of the front has got at [t]: it speeds up, then eases off. */
        fun head(t: Float): Float {
            val x = ((t - begin) / time).coerceIn(0f, 1f)
            return length * (0.5f - 0.5f * cos(PI.toFloat() * x))
        }

        /** Whether the brush has painted over [p] by [t], leaving aside its bristles. */
        fun covers(p: Offset, t: Float): Boolean {
            val q = p - start
            val u = q.x * axis.x + q.y * axis.y
            if (u < 0f) return false
            val x = (u / length).coerceIn(0f, 1f)
            val v = (q.y * axis.x - q.x * axis.y - bend * 4f * x * (1f - x)) / half
            if (abs(v) >= 1f) return false
            return u <= head(t) - half * FrontRound * (1f - sqrt(1f - v * v))
        }
    }

    private val rnd = Random(seed * 7919 + 17)

    internal val splats: List<Splat> = List(SplatCount) { i ->
        val fingers = List(FingersPerSplat) {
            val reach = 0.3f + rnd.nextFloat() * rnd.nextFloat() * 1.1f
            Finger(
                angle = rnd.nextFloat() * TwoPi,
                width = 0.08f + rnd.nextFloat() * 0.14f,
                reach = reach,
                // The longer ones are likelier to end in a drop.
                tip = if (rnd.nextFloat() < 0.2f + reach * 0.5f) 0.07f + rnd.nextFloat() * 0.08f else 0f,
            )
        }
        val drops = List(DropsPerSplat) {
            // Most fly off along a finger.
            val angle = if (rnd.nextFloat() < 0.6f) {
                val f = fingers[rnd.nextInt(fingers.size)]
                f.angle + (rnd.nextFloat() - 0.5f) * f.width * 1.4f
            } else {
                rnd.nextFloat() * TwoPi
            }
            Drop(
                angle = angle,
                delay = rnd.nextFloat() * 0.012f,
                flight = 0.03f + rnd.nextFloat() * 0.05f,
                distance = 1.2f + rnd.nextFloat() * rnd.nextFloat() * 1.8f,
                size = 0.03f + rnd.nextFloat() * rnd.nextFloat() * 0.07f,
                stretch = 1.1f + rnd.nextFloat() * 1.1f,
                specks = rnd.nextInt(3),
            )
        }
        Splat(
            // The first, on the switch, is the biggest.
            size = if (i == 0) 0.13f + rnd.nextFloat() * 0.03f else 0.07f + rnd.nextFloat() * 0.04f,
            land = SplatLands[i],
            phases = FloatArray(3) { rnd.nextFloat() * TwoPi },
            fingers = fingers,
            drops = drops,
        )
    }

    // The long strokes all lean the same way, a degree or two, and each stroke bows a little.
    private val tilt = (if (rnd.nextBoolean()) 1f else -1f) * (0.015f + rnd.nextFloat() * 0.025f)
    private val bends = FloatArray(StrokeCount) { (rnd.nextFloat() - 0.5f) * 0.1f }
    private val grains = FloatArray(StrokeCount) { rnd.nextFloat() * 97f }

    /** Splat [s]'s radius at [t], for a splat [rest] pixels in radius once it has landed. */
    fun radius(s: Splat, rest: Float, t: Float): Float {
        val age = t - s.land
        if (age <= 0f) return 0f
        // A hit with a little overshoot, then a short spread.
        val hit = easeOutBack((age / 0.022f).coerceIn(0f, 1f))
        val spread = 1f - (1f - (age / 0.13f).coerceIn(0f, 1f)).pow(2.5f)
        return rest * (0.45f * hit + 0.55f * spread)
    }

    /** How far splat [s]'s fingers have shot out at [t], as a share of their full length. */
    fun fingersOut(s: Splat, t: Float): Float {
        val u = ((t - s.land) / 0.05f).coerceIn(0f, 1f)
        return 1f - (1f - u) * (1f - u) * (1f - u)
    }

    /** How far splat [s]'s body reaches at [angle], as a share of its radius. */
    fun body(s: Splat, angle: Float): Float = 1f +
        0.07f * sin(3 * angle + s.phases[0]) +
        0.05f * sin(5 * angle + s.phases[1]) +
        0.03f * sin(11 * angle + s.phases[2])

    private var laid: Layout? = null

    /** Where everything goes on a screen of [size], for a press at [origin]. */
    fun layout(origin: Offset, size: Size): Layout =
        laid?.takeIf { it.origin == origin && it.size == size } ?: lay(origin, size).also { laid = it }

    private fun lay(origin: Offset, size: Size): Layout {
        val short = min(size.width, size.height)
        // The first splat lands on the switch; the rest pick, from a few random spots, the ones
        // farthest from the splats already down, so they scatter across the page.
        val spots = Random(seed * 31 + 5)
        val candidates = List(16) {
            Offset(size.width * (0.12f + spots.nextFloat() * 0.76f), size.height * (0.14f + spots.nextFloat() * 0.72f))
        }
        val centres = mutableListOf(origin)
        while (centres.size < splats.size) {
            centres += candidates.maxBy { c -> centres.minOf { (it - c).getDistance() } * (0.8f + 0.4f * hash(c)) }
        }
        val radii = splats.map { it.size * short }

        // Three broad strokes run along the screen's long side, in bands across its short side
        // that overlap, the outer two reaching past its edges: between them they paint it all.
        val horizontal = size.width >= size.height
        val long = if (horizontal) size.width else size.height
        val along = if (horizontal) 0f else Pi / 2
        val width = short / (Bands - (Bands - 1) * Overlap - 2 * Margin)
        val half = width / 2
        // The first band is the one on the switch's side, and its stroke sets off from the switch's end.
        val nearFirst = if (horizontal) origin.y < size.height / 2 else origin.x < size.width / 2
        val fromFarEnd = if (horizontal) origin.x > size.width / 2 else origin.y > size.height / 2
        val bands = List(Bands) { i ->
            val c = -Margin * width + half + i * width * (1 - Overlap)
            val across = if (nearFirst) c else short - c
            // Back and forth.
            val backwards = (i % 2 == 0) == fromFarEnd
            Sweep(
                through = if (horizontal) Offset(long / 2, across) else Offset(across, long / 2),
                angle = along + tilt + (if (backwards) Pi else 0f),
                half = half,
            )
        }
        // Between them, two narrower strokes across the screen and one on the slant, each going
        // whichever way.
        val pick = Random(seed * 13 + 7)
        fun flip() = if (pick.nextBoolean()) Pi else 0f
        fun acrossAt(f: Float) = if (horizontal) Offset(long * f, short / 2) else Offset(short / 2, long * f)
        val crossA = Sweep(acrossAt(0.2f + pick.nextFloat() * 0.12f), along + Pi / 2 + (pick.nextFloat() - 0.5f) * 0.08f + flip(), half * 0.8f)
        val crossB = Sweep(acrossAt(0.64f + pick.nextFloat() * 0.14f), along + Pi / 2 + (pick.nextFloat() - 0.5f) * 0.08f + flip(), half * 0.8f)
        val slantBy = (if (pick.nextBoolean()) 1f else -1f) * (0.5f + pick.nextFloat() * 0.25f)
        val slant = Sweep(
            Offset(size.width * (0.35f + pick.nextFloat() * 0.3f), size.height * (0.35f + pick.nextFloat() * 0.3f)),
            along + slantBy + flip(),
            half * 0.85f,
        )
        val order = if (pick.nextBoolean()) {
            listOf(bands[0], crossA, slant, bands[1], crossB, bands[2])
        } else {
            listOf(bands[0], slant, crossA, bands[1], crossB, bands[2])
        }

        // Each runs from off one side of the screen to off the other; a longer path takes a
        // little longer, so they all move at much the same speed.
        val corners = listOf(Offset.Zero, Offset(size.width, 0f), Offset(0f, size.height), Offset(size.width, size.height))
        val paths = order.map { sweep ->
            val axis = Offset(cos(sweep.angle), sin(sweep.angle))
            val reach = corners.map { it.x * axis.x + it.y * axis.y }
            val runway = sweep.half * 1.4f + long * 0.04f
            val from = reach.min() - runway
            val through = sweep.through.x * axis.x + sweep.through.y * axis.y
            Triple(sweep, sweep.through + axis * (from - through), reach.max() + runway - from)
        }
        val longest = paths.maxOf { it.third }
        val strokes = paths.mapIndexed { i, (sweep, start, length) ->
            BrushStroke(
                start = start,
                angle = sweep.angle,
                half = sweep.half,
                length = length,
                bend = bends[i] * sweep.half,
                begin = FirstStroke + i * StrokeGap,
                time = StrokeTime * (0.55f + 0.45f * length / longest),
                grain = grains[i],
            )
        }
        return Layout(origin, size, centres, radii, strokes)
    }

    // One flying drop's tail, reused for each.
    private val teardrop = Path()

    /**
     * The drops each splat throws, on [frame]: each flies out with a tail behind it, lands as a
     * splat stretched along its throw (flicking a speck or two ahead), and stays until the brush
     * paints over it. [hidden] says whether a later switch has already painted over a point.
     */
    fun drawSpatter(scope: DrawScope, frame: InkFrame, hidden: (Offset) -> Boolean) = with(scope) {
        val t = frame.t
        val color = frame.paper.copy(alpha = frame.paper.alpha * (1f - frame.fade))
        splats.forEachIndexed { k, s ->
            val centre = frame.layout.centres[k]
            val rest = frame.layout.radii[k]
            for (d in s.drops) {
                val launch = s.land + d.delay
                if (t < launch) continue
                val dir = Offset(cos(d.angle), sin(d.angle))
                val land = launch + d.flight
                val dist = rest * d.distance
                val r = rest * d.size
                if (t < land) {
                    val u = (t - launch) / d.flight
                    val travelled = 1f - (1f - u) * (1f - u) * (1f - u)
                    val head = centre + dir * (dist * travelled)
                    if (frame.painted(head) || hidden(head)) continue
                    // A teardrop while it flies, its tail shrinking as it slows.
                    val tail = dist * 0.22f * (1f - u) * (1f - u) + r * 1.5f
                    val side = Offset(-dir.y, dir.x) * (r * 0.97f)
                    val end = head - dir * tail
                    teardrop.rewind()
                    teardrop.moveTo(head.x + side.x, head.y + side.y)
                    teardrop.lineTo(end.x, end.y)
                    teardrop.lineTo(head.x - side.x, head.y - side.y)
                    teardrop.close()
                    drawPath(teardrop, color)
                    drawCircle(color, r, head)
                } else {
                    val head = centre + dir * dist
                    if (frame.painted(head) || hidden(head)) continue
                    val g = easeOutBack(((t - land) / 0.025f).coerceIn(0f, 1f))
                    val reach = r * (d.stretch - 1f) * g
                    drawLine(color, head - dir * (r * 0.15f), head + dir * reach, strokeWidth = r * (2f + 0.3f * g), cap = StrokeCap.Round)
                    val side = Offset(-dir.y, dir.x)
                    for (n in 0 until d.specks) {
                        val at = head + dir * (r * (d.stretch + 1.4f + n * 1.3f) * g) + side * (r * (if (n == 0) 0.5f else -0.7f))
                        drawCircle(color, r * (0.34f - n * 0.08f) * g, at)
                    }
                }
            }
        }
    }

    companion object {
        const val SplatCount = 4
        const val FingersPerSplat = 6
        const val StrokeCount = 6

        private const val DropsPerSplat = 9

        /** The broad strokes along the screen's long side, which between them paint all of it. */
        private const val Bands = 3

        /** When each splat lands. */
        private val SplatLands = floatArrayOf(0f, 0.045f, 0.085f, 0.12f)

        /** When the first stroke sets off, how far apart the strokes start, and how long the longest takes. */
        const val FirstStroke = 0.18f
        private const val StrokeGap = 0.1f
        private const val StrokeTime = 0.25f

        /** When anything still unpainted starts to fade into the new page. */
        const val FadeFrom = 0.95f

        /** How much neighbouring long strokes overlap, and how far the outer two reach past the screen, as shares of a stroke's width. */
        private const val Overlap = 0.36f
        private const val Margin = 0.22f

        /** How far the front's edges trail its middle, as a share of the stroke's half-width. */
        const val FrontRound = 0.42f

        private const val TwoPi = (2 * PI).toFloat()
        private const val Pi = PI.toFloat()

        private fun hash(p: Offset): Float {
            val h = sin(p.x * 12.9898f + p.y * 78.233f) * 43758.5453f
            return h - kotlin.math.floor(h)
        }

        private fun easeOutBack(x: Float): Float {
            val c = 1.7f
            val u = x - 1f
            return 1f + (c + 1f) * u * u * u + c * u * u
        }
    }
}

/** The most ink switches that play at once; the ink shader has room for this many. */
internal const val MaxInkWaves = 3

/** One ink switch on this frame: its splats and strokes, how far into its run it is, and the paper it paints in. */
internal class InkFrame(val paint: InkPaint, val layout: InkPaint.Layout, val t: Float, val paper: Color) {
    /** How far anything still unpainted has faded into the new page. */
    val fade: Float = ((t - InkPaint.FadeFrom) / (1f - InkPaint.FadeFrom)).coerceIn(0f, 1f)

    /** Whether one of this switch's strokes has painted over [p]. */
    fun painted(p: Offset): Boolean = layout.strokes.any { it.covers(p, t) }

    /** Whether this switch has laid ink over [p], with a splat or a stroke. */
    fun covers(p: Offset): Boolean = painted(p) || paint.splats.indices.any { k ->
        (p - layout.centres[k]).getDistance() < paint.radius(paint.splats[k], layout.radii[k], t) * 0.85f
    }
}

/**
 * A brush that paints [wave]'s snapshot with every one of [frames] (oldest first, at most
 * [MaxInkWaves]) laid over it: each one's splats solid in its paper, and its strokes solid at their
 * fronts and edges and open onto the page beneath through their middles. Null without shader support.
 */
internal expect fun inkBrush(wave: MorphWave, frames: List<InkFrame>, dpPx: Float): Brush?
