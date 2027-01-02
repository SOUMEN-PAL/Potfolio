package com.devbot.potfolio.toys

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * What Pip is up to in the nav: he looks at the pointer, leans when the page scrolls fast, blinks,
 * and nods off when nothing happens for a while.
 *
 * Whoever asks for a frame has the whole page drawn anew, and the pointer moves all the time. So his
 * eyes don't ask for any: they go their way beside the page, and it is drawn when one can see that they moved.
 */
@Stable
class PipFace(private val reduced: Boolean, private val scope: CoroutineScope) {
    /** His middle, in dp from the window's top left corner. */
    var place = Offset.Zero

    /** Where his eyes are, and where they are drawn. */
    private var eyes = Offset.Zero
    private var look by mutableStateOf(Offset.Zero)
    private val lids = Animatable(1f)
    private var asleep by mutableStateOf(false)
    private var bounced by mutableFloatStateOf(1f)

    private var pointer = Offset.Zero
    private var scrolled = 0f
    private var lean = 0f
    private var quiet = TimeSource.Monotonic.markNow()
    private val stirred = Channel<Unit>(Channel.CONFLATED)
    private val woken = Channel<Unit>(Channel.CONFLATED)
    private var bouncing: Job? = null

    /** The pointer is at [at], in dp. Compose also says so when only the page under it changed, which doesn't wake him. */
    fun watch(at: Offset) {
        if (at == pointer) return
        pointer = at
        wake()
        stirred.trySend(Unit)
    }

    /** The page moved [by] dp. */
    fun ride(by: Float) {
        scrolled += by
        wake()
        stirred.trySend(Unit)
    }

    fun wake() {
        quiet = TimeSource.Monotonic.markNow()
        woken.trySend(Unit)
    }

    fun bounce() {
        if (reduced) return
        bouncing?.cancel()
        bouncing = scope.launch { Animatable(0f).animateTo(1f, tween(520, easing = EaseOut)) { bounced = value } }
    }

    /** Runs him, for as long as he is on the page. */
    suspend fun live() = coroutineScope {
        launch { doze() }
        launch { snapshotFlow { asleep }.collectLatest { if (!it) blinkNowAndThen() } }
        if (!reduced) launch { follow() }
    }

    private suspend fun doze() {
        while (true) {
            var left = NodOff - quiet.elapsedNow()
            while (left.isPositive()) {
                delay(left)
                left = NodOff - quiet.elapsedNow()
            }
            woken.tryReceive()
            asleep = true
            woken.receive()
            asleep = false
        }
    }

    private suspend fun blinkNowAndThen() {
        lids.snapTo(1f)
        delay(2.seconds)
        while (true) {
            if (reduced) lids.snapTo(0.1f) else lids.animateTo(0.1f, tween(80, easing = CssEase))
            delay(if (reduced) 130.milliseconds else 50.milliseconds)
            if (reduced) lids.snapTo(1f) else lids.animateTo(1f, tween(80, easing = CssEase))
            delay(Random.nextInt(2200, 4800).milliseconds)
        }
    }

    private suspend fun follow() {
        // Until the pointer comes, he looks at the page's top left corner.
        stirred.trySend(Unit)
        while (true) {
            stirred.receive()
            var last = TimeSource.Monotonic.markNow()
            do {
                delay(Tick)
                // In sixtieths of a second. At least a bit of one, or he would never get there where time stands still.
                val steps = (last.elapsedNow() / Tick).toFloat().coerceIn(0.25f, 4f)
                last = TimeSource.Monotonic.markNow()
                val there = step(steps)
            } while (!there)
        }
    }

    /** Moves his eyes on by [steps] sixtieths of a second. True once they are where they are looking. */
    private fun step(steps: Float): Boolean {
        val perStep = if (steps > 0f) scrolled / steps else 0f
        scrolled = 0f
        lean += ((perStep * 0.35f).coerceIn(-26f, 26f) - lean) * share(0.18f, steps)
        val goal = glance(pointer - place) + Offset(0f, lean * 0.1f)
        val next = eyes + (goal - eyes) * share(0.2f, steps)
        val there = (goal - next).getDistance() < 0.02f && abs(lean) < 0.05f
        if (there) lean = 0f
        eyes = if (there) goal else next
        if ((eyes - look).getDistance() > (if (there) Seen / 3 else Seen)) look = eyes
        return there
    }

    /** He is drawn on the draft's 40 units, whatever the size. */
    fun DrawScope.draw() {
        val unit = size.width / 40f
        scale(unit, Offset.Zero) {
            val pose = bounceAt(bounced)
            scale(pose.x, pose.y, Offset(20f, 37f)) {
                translate(top = pose.drop) {
                    drawCircle(Toy.Persimmon, 17f, Offset(20f, 20f))
                    translate(look.x, look.y) { if (asleep) drawShut() else drawEyes(lids.value) }
                }
            }
        }
    }

    private fun DrawScope.drawEyes(open: Float) = scale(1f, open, Offset(20f, 17f)) {
        for (x in floatArrayOf(14.5f, 25.5f)) drawOval(Toy.Ink, Offset(x - 2.9f, 17f - 4.9f), Size(5.8f, 9.8f))
    }

    private fun DrawScope.drawShut() = drawPath(Shut, Toy.Ink, style = Stroke(2.2f, cap = StrokeCap.Round))

    private companion object {
        val NodOff = 25.seconds
        val Tick = (1.0 / 60).seconds

        /** As far as his eyes go before he is drawn again, on the draft's 40 units: half a pixel on a sharp screen. And a third of it once they rest. */
        const val Seen = 0.3f

        val Shut by lazy {
            Path().apply {
                for (x in floatArrayOf(11.5f, 22.5f)) {
                    moveTo(x, 18.5f)
                    relativeQuadraticTo(3f, 2f, 6f, 0f)
                }
            }
        }
    }
}

/** The part of the way covered in [steps] steps, when one step covers [each]. */
internal fun share(each: Float, steps: Float): Float = 1f - (1f - each).pow(steps)

/** How far his eyes go to look [towards] something that many dp away: further off, further round, up to a point. */
internal fun glance(towards: Offset): Offset {
    val distance = hypot(towards.x, towards.y)
    if (distance == 0f) return Offset.Zero
    val reach = (distance / 220f).coerceAtMost(1f)
    return Offset(towards.x / distance * 5.5f * reach, towards.y / distance * 4.5f * reach)
}

/** Squashed and stretched by [x] and [y], and [drop] below where he stands. */
internal data class Pose(val x: Float, val y: Float, val drop: Float)

private val Bounce = listOf(
    0f to Pose(1f, 1f, 0f),
    0.18f to Pose(1.18f, 0.72f, 5f),
    0.45f to Pose(0.88f, 1.14f, -6f),
    0.75f to Pose(1.06f, 0.95f, 0f),
    1f to Pose(1f, 1f, 0f),
)

/** Pip [part] of the way through a bounce. */
internal fun bounceAt(part: Float): Pose {
    val next = Bounce.indexOfFirst { it.first >= part }.coerceAtLeast(1)
    val (start, from) = Bounce[next - 1]
    val (end, to) = Bounce[next]
    val t = ((part - start) / (end - start)).coerceIn(0f, 1f)
    return Pose(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t, from.drop + (to.drop - from.drop) * t)
}

/** Pip himself. */
@Composable
internal fun Pip(face: PipFace) {
    LaunchedEffect(face) { face.live() }
    Spacer(Modifier.size(32.dp).drawBehind { with(face) { draw() } })
}
