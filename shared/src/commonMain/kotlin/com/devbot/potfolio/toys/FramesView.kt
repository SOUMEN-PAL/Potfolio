package com.devbot.potfolio.toys

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.devbot.potfolio.content.FrameRun
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/*
 * Where the frame machine stands in its window, and where it is seen from. The page works it out and tells the scene, so that
 * the title, the controls and the 3D are placed by one hand, and it can be checked without a window that nothing covers a word.
 * Lengths are the machine's own; places on the screen are in dp from the top left of its window.
 *
 * What is clear of the words is worked out with the scene's own measures: how far apart the bars are, how high the belt and the
 * snail, where the phone stands, and the camera's lens. They are in stage/scenes/frames.js as well (a note there says which), so
 * change both.
 */

/** A place in the machine's world: y is up, and the floor is at 0. */
internal data class Point3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Point3) = Point3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Point3) = Point3(x - o.x, y - o.y, z - o.z)
    operator fun times(by: Float) = Point3(x * by, y * by, z * by)
    infix fun dot(o: Point3): Float = x * o.x + y * o.y + z * o.z
    infix fun cross(o: Point3) = Point3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun unit(): Point3 = this * (1f / sqrt(this dot this))
}

/**
 * How the machine is set up for one shape of window: the camera's place ([eye]) and what it looks at ([aim]), how far the belt is
 * turned, where the drum stands, and how far the drum's front and its read-out are turned from there. The snail is [onBar] large
 * as it rides and [onFloor] as it watches, and Pip [pipSize]; their [snail] and [pip] places are shares of the window, and null
 * where the controls decide.
 */
internal data class FramesPose(
    val eye: Point3, val aim: Point3,
    val yaw: Float, val drum: Point3, val look: Float, val turn: Float,
    val onBar: Float, val onFloor: Float, val pipSize: Float,
    val snail: Offset? = null, val pip: Offset? = null,
) {
    /** A pose [k] of the way from this one to [o]. */
    fun to(o: FramesPose, k: Float): FramesPose {
        fun mid(a: Float, b: Float) = a + (b - a) * k
        fun mid(a: Point3, b: Point3) = a + (b - a) * k
        fun mid(a: Offset?, b: Offset?) = if (a == null || b == null) null else Offset(mid(a.x, b.x), mid(a.y, b.y))
        return FramesPose(
            mid(eye, o.eye), mid(aim, o.aim), mid(yaw, o.yaw), mid(drum, o.drum), mid(look, o.look), mid(turn, o.turn),
            mid(onBar, o.onBar), mid(onFloor, o.onFloor), mid(pipSize, o.pipSize), mid(snail, o.snail), mid(pip, o.pip),
        )
    }

    companion object {
        /** It fills the first screen, with the words and the controls on it. */
        val Wide = FramesPose(
            Point3(-1.2f, 5.6f, 15.2f), Point3(-1f, 2.1f, 0f),
            yaw = 0.72f, Point3(3.9f, 0f, -2.6f), look = 0.2f, turn = 0.36f, onBar = 1.05f, onFloor = 0.8f, pipSize = 1.15f,
        )

        /** It has a place of its own between them: a broad one, or a tall one. */
        val Broad = FramesPose(
            Point3(-0.2f, 6.2f, 11.6f), Point3(0f, 1.95f, -3f),
            yaw = 0.8f, Point3(2.7f, 0f, -3f), look = 0.18f, turn = 0.46f, onBar = 1.05f, onFloor = 0.95f, pipSize = 1.2f,
            snail = Offset(0.84f, 0.88f), pip = Offset(0.62f, 0.9f),
        )
        val Tall = FramesPose(
            Point3(0f, 7f, 11f), Point3(0f, 1.75f, -3f),
            yaw = 1.06f, Point3(1.25f, 0f, -3f), look = 0.12f, turn = 0.62f, onBar = 1.1f, onFloor = 0.92f, pipSize = 1.4f,
            snail = Offset(0.87f, 0.875f), pip = Offset(0.635f, 0.91f),
        )
    }
}

/**
 * The machine as it is seen in a [window], of which the lowest [spill] is under the first screen. The picture is [zoom] times as
 * large as the pose makes it and moved by [shift]; one ms is [scale] high on the belt. The snail on its bar is [snailShare] as
 * large as in the pose, and it is that large [snailGrown] slots out of the drum: where the title is close, it takes its time.
 */
internal data class FramesView(
    val pose: FramesPose,
    val window: Size,
    val spill: Float,
    val zoom: Float = 1f,
    val shift: Offset = Offset.Zero,
    val scale: Float = Scale,
    val snailShare: Float = 1f,
    val snailGrown: Float = SoonGrown,
) {
    val wide: Boolean get() = spill > 0f
    private val tall = window.height - spill
    private val lens = tall / 2 / tan(Lens / 2) * zoom
    private val ahead = (pose.aim - pose.eye).unit()
    private val right = (ahead cross Point3(0f, 1f, 0f)).unit()
    private val up = right cross ahead

    /** The rail lies as high as a frame may take. */
    private val rail = Top + FrameRun.Budget * scale

    /** Where [at] is on the screen. */
    fun see(at: Point3): Offset {
        val to = at - pose.eye
        val deep = to dot ahead
        return Offset(window.width / 2 + shift.x + (to dot right) / deep * lens, tall / 2 + shift.y - (to dot up) / deep * lens)
    }

    /** The place on the floor that is seen at [at]. */
    fun floorAt(at: Offset): Point3 {
        val ray = ahead + right * ((at.x - shift.x - window.width / 2) / lens) - up * ((at.y - shift.y - tall / 2) / lens)
        return pose.eye + ray * (-pose.eye.y / ray.y)
    }

    /** A place on the machine: x runs along the belt from the middle of the drum, and z across it. */
    fun onBelt(x: Float, y: Float, z: Float): Point3 = turned(Point3(x, y, z), pose.yaw) + pose.drum

    /** The same on the drum's front, which faces the visitor whichever way the belt goes. */
    private fun onDrum(x: Float, y: Float, z: Float) = turned(Point3(x, y, z), -pose.look) + pose.drum

    /** What the phone on the drum covers. It is tipped back a little. */
    val phone: Rect by lazy {
        val corners = listOf(-1f, 1f).flatMap { side ->
            listOf(-1f, 1f).map { end ->
                val far = end * PhoneTall / 2
                see(onDrum(0.18f + side * PhoneWide / 2, PhoneFoot + PhoneTall / 2 + far * cos(0.05f), -0.1f - far * sin(0.05f)))
            }
        }
        Rect(corners.minOf { it.x }, corners.minOf { it.y }, corners.maxOf { it.x }, corners.maxOf { it.y })
    }

    /** The lowest thing on the screen that is still the drum. */
    val foot: Offset by lazy {
        val rim = (-20..20).maxOf { see(onDrum(sin(it / 10f) * DrumFoot, 0f, cos(it / 10f) * DrumFoot)).y }
        Offset(see(onDrum(0f, 0f, 0f)).x, rim)
    }

    /** The top of a bar for a frame of [ms], so many [slots] after it began. */
    fun bar(slots: Float, ms: Float): List<Offset> = listOf(-1f, 1f).flatMap { x ->
        listOf(-1f, 1f).map { z -> see(onBelt(along(slots) + x * 0.22f, Top + ms * scale * grown(slots), z * 0.58f)) }
    }

    /** The eyes of the snail as it rides on that bar: the wind lays them back while the belt runs, or they are further in front. */
    fun eyes(slots: Float, ms: Float): List<Offset> {
        val size = snailSize * (0.45f + 0.55f * ((slots - 0.5f) / (snailGrown - 0.5f)).coerceIn(0f, 1f))
        val seat = maxOf(Top + ms * scale * grown(slots), if (slots > 2.5f) rail + 0.045f else 0f)
        return listOf(0.6f, 0.9f).flatMap { x ->
            listOf(-0.15f, 0.15f).map { z -> see(onBelt(along(slots) - x * size, seat + EyesHigh * size, z * size)) }
        }
    }

    private val snailSize: Float get() = pose.onBar * snailShare

    /** The same view with the camera leaning after the pointer: [x] and [y] are -1 to 1, from side to side and up. */
    fun leaning(x: Float, y: Float): FramesView = copy(pose = pose.copy(eye = pose.eye + Point3(x * 0.5f, y * 0.28f, 0f)))

    /**
     * How far below the [ink] of the title everything on the belt stays, when the snail rides bars of up to [ms]. The first
     * place with less than [enough] will do for an answer.
     */
    fun clearance(ink: List<Rect>, ms: Float, enough: Float = Float.NEGATIVE_INFINITY): Float {
        var least = Float.MAX_VALUE
        for ((x, y) in Leans) {
            val view = leaning(x, y)
            var slots = 0.75f
            while (slots < 26f) {
                for (point in view.bar(slots, Tallest) + view.eyes(slots, ms)) {
                    for (word in ink) {
                        if (point.x > word.left - Gap && point.x < word.right + Gap) least = minOf(least, point.y - word.bottom)
                    }
                }
                if (least < enough) return least
                slots += 0.5f
            }
        }
        return least
    }

    /** All of it for the scene, which takes it apart in the same order. */
    fun told(ms: Float): String = with(pose) {
        listOf(
            eye.x, eye.y, eye.z, aim.x, aim.y, aim.z, yaw, drum.x, drum.z, look, turn,
            zoom, shift.x, shift.y, tall, scale, snailSize, snailGrown, ms,
        ).joinToString(",") { fixed(it, 4) }
    }

    private fun along(slots: Float) = -1.61f - slots * Pitch

    companion object {
        /** How tall one ms is on the belt where nothing is in its way. */
        const val Scale = 0.128f

        /** The snail is as large as it gets this soon where nothing is over it, and this late under the title at the most. */
        private const val SoonGrown = 1.9f
        private const val LateGrown = 5.5f

        /** From the ink of a word to a thing below it. */
        const val Gap = 6f

        /** From the title down to the phone, where that is under it. */
        const val PhoneGap = 16f

        private const val Lens = (31 * PI / 180).toFloat()
        private const val Pitch = 0.62f
        private const val Top = 1f
        private const val DrumFoot = 1.68f

        /** From the snail's foot to the top of its eyes, when it reaches as high as it does. */
        private const val EyesHigh = 1.16f
        private const val PhoneWide = 2.06f
        private const val PhoneTall = 2.145f * 2.06f
        private const val PhoneFoot = 1.21f
        private val Tallest = FrameRun.Before.ms.max()
        private val Leans = listOf(0f to 0f, 1f to 1f, -1f to 1f, 1f to -1f, -1f to -1f)

        /** The late frames the snail may ride on, the longest first. Any longer, and it would be out of the picture. */
        private val Rides = FrameRun.Before.ms.filter { it > 9f && it < 18f }.sortedDescending()

        /** What it rides on at least: with these it has the bar it starts on, and seldom waits long for the next one. */
        private val Riding = Rides.last { it > 13f }

        private fun turned(at: Point3, by: Float) =
            Point3(at.x * cos(by) + at.z * sin(by), at.y, -at.x * sin(by) + at.z * cos(by))

        /** How much of a bar is there: it shoots up as it leaves the drum, a little too far at first. */
        private fun grown(slots: Float): Float {
            val t = slots / 1.4f - 1
            return if (slots <= 0f) 0f else if (t >= 0f) 1f else 1 + 2.4f * t.pow(3) + 1.4f * t.pow(2)
        }

        /**
         * The view for a [window] with the title's [ink] in it or over it, and the [controls] on it. It starts from the pose and
         * gives way step by step, standing on the same spot, until the machine is clear of the words.
         */
        fun of(window: Size, spill: Float, ink: List<Rect>, controls: Rect, card: Boolean): FramesView {
            val shape = window.width / (window.height - spill)
            if (spill <= 0f) {
                val pose = FramesPose.Tall.to(FramesPose.Broad, ((shape - 0.8f) / 0.38f).coerceIn(0f, 1f))
                val as0 = FramesView(pose, window, spill)
                // Only what is over the phone counts: beside it, a letter may hang lower.
                val over = ink.filter { it.right > as0.phone.left - PhoneGap && it.left < as0.phone.right + PhoneGap }
                val top = (over.maxOfOrNull { it.bottom } ?: -PhoneGap) + PhoneGap
                val zoom = if (as0.phone.top >= top) 1f else (as0.foot.y - top) / (as0.foot.y - as0.phone.top)
                return as0.smaller(zoom.coerceIn(0.8f, 1f), Scale, down = 0f)
            }
            // A window that is less broad than the picture has it seen from further away.
            val back = maxOf(1f, 1.42f / shape)
            val pose = with(FramesPose.Wide) { copy(eye = aim + (eye - aim) * back) }
            val as0 = FramesView(pose, window, spill)
            // It may go down as far as the controls, and to the right until the phone ends with them, or a little further where
            // the window does. That costs nothing, so it comes first. Lower bars cost less than a smaller machine, so they give
            // way most; the rail is as much lower, so what is late stays plain to see. Only where that isn't enough does the
            // snail get smaller too. In a low window the machine goes up instead, until it stands on the controls' upper edge,
            // or a little behind their card.
            val room = controls.top - as0.foot.y
            val down = if (card) room + 20f else if (room > 12f) room - 12f else minOf(room, 0f)
            val end = controls.right + (window.width - controls.right - 96f).coerceIn(0f, 56f)
            fun step(k: Float): FramesView {
                val first = minOf(1f, k)
                val then = k - first
                val moved = minOf(1f, k * 3)
                val view = as0.smaller(
                    1 - 0.06f * first - 0.08f * then,
                    Scale - 0.036f * first - 0.007f * then,
                    if (down < 0) down else down * moved,
                )
                val aside = (end - view.phone.right).coerceAtLeast(0f) * moved
                return view.copy(shift = view.shift + Offset(aside, 0f), snailShare = 1 - 0.08f * then, snailGrown = LateGrown)
            }
            val view = (0..64).asSequence().map { step(it / 20f) }
                .firstOrNull { it.clearance(ink, Riding, Gap) >= Gap } ?: step(3.2f)
            return generateSequence(SoonGrown) { it + 0.4f }.takeWhile { it < LateGrown }.map { view.copy(snailGrown = it) }
                .firstOrNull { it.clearance(ink, Riding, Gap) >= Gap } ?: view
        }

        /** The longest frame the snail may ride on in [view] without its eyes in the title's [ink]. */
        fun longestRide(view: FramesView, ink: List<Rect>): Float =
            if (!view.wide) Rides.first() else Rides.firstOrNull { view.clearance(ink, it, Gap) >= Gap } ?: Rides.last()
    }

    /** The picture [zoom] times as large, with the foot of the drum where it is now, or so much further [down]. */
    private fun smaller(zoom: Float, scale: Float, down: Float): FramesView {
        val middle = Offset(window.width / 2, tall / 2)
        return copy(zoom = zoom, scale = scale, shift = (foot - middle) * (1 - zoom) + Offset(0f, down))
    }
}
