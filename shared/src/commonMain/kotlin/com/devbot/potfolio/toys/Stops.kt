package com.devbot.potfolio.toys

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.spring
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** A finger went down while the page was [at] some place, on its way [to] another. For a page that stood still both are the same. */
@Immutable
internal data class Touch(val at: Float, val to: Float = at)

/**
 * Where the page comes to rest while it shows one thing after the other in the same place, in pixels down the page, from the top.
 * One swipe goes on to the next of these [places], however short or quick it was: the reader sees each of them once, and none twice.
 *
 * Over the first of them is what the page shows at its [top]. Down to the [door] that is still to be seen, and the page may rest
 * anywhere; from there on it goes to one or the other. The last place looks the same as far as the [end], and under that the page
 * scrolls as always. A swipe that by itself would go further than [far] is a flick, and gets past all of this.
 */
@Immutable
internal data class Stops(
    val top: Float,
    val door: Float,
    val places: List<Float>,
    val end: Float,
    val window: Float,
    val far: Float,
) {
    private val all = listOf(top) + places
    private val last = places.last()
    private val hair = window * AtIt

    /** So far past the next place a long drag may have gone and still means that one. */
    private val spare = places.zipWithNext { a, b -> b - a }.min() * Further

    /** Where a finger that lets go of the page [at] some place sends it, when by itself it would go on to [natural]. Null leaves it alone. */
    fun after(touch: Touch, at: Float, natural: Float): Float? {
        val way = natural - at
        return when {
            abs(way) < window * Still -> when {
                // Hardly further, but over the edge of where it may rest.
                at <= door && natural > door -> door
                at >= last && natural < last -> last
                else -> let(touch, at)
            }
            abs(way) > far -> natural.takeIf { it > door && it < last }?.let(::nearest)
            way > 0 -> down(touch, at, natural)
            else -> up(touch, at, natural)
        }
    }

    /**
     * How far the page goes along with a finger that moves on [by] so much. All the way to the next place, but only a part of what
     * goes further: it would have to come back from there.
     */
    fun follow(touch: Touch, at: Float, by: Float): Float {
        val next = (if (by > 0) under(touch) else over(touch)) ?: return by
        val past = if (by > 0) (at + by - maxOf(at, next)).coerceAtLeast(0f) else (at + by - minOf(at, next)).coerceAtMost(0f)
        return by - past * (1 - Give)
    }

    /** One of its places is at [y]. */
    fun has(y: Float): Boolean = all.any { abs(it - y) < hair }

    /** Where a key takes the page that stands [at] some place and would go on [to] another. Null leaves it alone. */
    fun next(at: Float, to: Float): Float? = if (to > at) down(Touch(at), at, to) else up(Touch(at), at, to)

    /** The next place, for a page that stands [at] none of them and last went this [way], see [Heading]. Null where it may stay. */
    fun onwards(at: Float, way: Int): Float? = when {
        at <= door || at >= last || has(at) -> null
        way > 0 -> places.first { it > at }
        way < 0 -> all.last { it < at }
        else -> nearest(at)
    }

    /** The next place under the one a finger found, and the next over it. One found on its way to a place counts as there. */
    private fun under(touch: Touch): Float? = places.firstOrNull { it > maxOf(seen(touch.at), seen(touch.to)) + hair }
    private fun over(touch: Touch): Float? = all.lastOrNull { it < minOf(seen(touch.at), seen(touch.to)) - hair }

    /** The place a page [at] this point shows. Only the last one shows for longer. */
    private fun seen(at: Float): Float = if (at > last && at <= end + hair) last else at

    private fun down(touch: Touch, at: Float, natural: Float): Float? {
        if (natural <= door || at > last + spare) return null
        // The finger went the other way first and turned round: the reader wants to be back where they were.
        if (at < minOf(touch.at, touch.to) - hair) return places.firstOrNull { it >= seen(touch.to) - hair }
        val next = under(touch) ?: return null
        // A long drag may have brought it there and further already.
        return if (at < next + spare) next else places.firstOrNull { it > at }
    }

    private fun up(touch: Touch, at: Float, natural: Float): Float? {
        if (at <= door || (natural > end && (at > last + spare || seen(touch.to) > last + hair))) return null
        // The same here, and the first screen has more than its top to go back to.
        if (onFirst(touch.to)) return door.takeIf { natural > it }
        if (at > maxOf(touch.at, touch.to) + hair) return all.last { it <= seen(touch.to) + hair }
        val next = over(touch) ?: return null
        return if (at > next - spare) next else all.last { it < at }
    }

    /** Let go of without a swing: on to the next one if it was meant, or back. */
    private fun let(touch: Touch, at: Float): Float? {
        if (at <= door || at >= last) return null
        val under = all.last { it <= at }
        val over = all.first { it > at }
        val step = over - under
        val aim = all.firstOrNull { abs(it - touch.to) < hair }
        val left = touch.to - touch.at
        // Only caught on its way to a place, and not yet there: it goes on, unless the finger took it back.
        if (aim != null && abs(left) > hair && (aim - at) * left > 0) {
            return if ((touch.at - at) * sign(left) <= step * Meant) aim else if (left > 0) under else over
        }
        val from = seen(touch.to)
        // It began somewhere on the first screen. As much as still shows of that may stay.
        if (onFirst(from) && at < places.first()) return if (at - from > (over - from) * Meant) over else door
        val meant = if (abs(from - under) <= hair) Meant else if (abs(from - over) <= hair) 1 - Meant else 0.5f
        return if (at - under > step * meant) over else under
    }

    /** Somewhere on the first screen, and not at its top. */
    private fun onFirst(y: Float): Boolean = y > top + hair && y <= door

    private fun nearest(y: Float): Float = all.minBy { abs(it - y) }

    private companion object {
        /** Of a step: how far a slow drag has to go for the next place, and how far past it a long one for the one after that. */
        const val Meant = 0.28f
        const val Further = 0.6f

        /** So much of its way a finger takes the page along once that is past the next place. */
        const val Give = 0.3f

        /** Of the window: a finger that would send the page less far was at rest. */
        const val Still = 0.02f

        /** So close to a place, as a part of the window, is at it. */
        const val AtIt = 0.005f
    }
}

/** Which [way] the page went last: 1 is down and -1 is up. 0 is neither, when it was only put to where it is. */
internal class Heading(private var last: Int) {
    var way = 0
        private set

    /** The page is at [y] now. Less than [slack] pixels is nobody's way: Compose moves it by so much now and then. */
    fun went(y: Int, slack: Float) {
        if (abs(y - last) < slack) return
        way = if (y > last) 1 else -1
        last = y
    }

    fun put(y: Int) {
        way = 0
        last = y
    }
}

/** Ends a swipe at the next of the page's [stops][ToyPageState.stops], and is the platform's own scrolling wherever there is none. */
@Composable
internal fun rememberStopFling(page: ToyPageState): FlingBehavior {
    val usual = ScrollableDefaults.flingBehavior()
    val decay = rememberSplineBasedDecay<Float>()
    return remember(page, usual, decay) { StopFling(page, usual, decay) }
}

private class StopFling(
    private val page: ToyPageState,
    private val usual: FlingBehavior,
    private val decay: DecayAnimationSpec<Float>,
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        // A wheel ends here too, without a swing. The page goes on from there by itself, see RestAtStops.
        if (page.wheeled) return initialVelocity
        val at = page.scroll.value.toFloat()
        val goal = page.stops?.after(page.touch, at, decay.calculateTargetValue(at, initialVelocity))
            ?: return with(usual) { performFling(initialVelocity) }
        page.carriedTo(goal.roundToInt()) {
            val way = goal - at
            // As fast as the finger, if the page can stop there without running past it.
            val speed = initialVelocity.coerceIn(minOf(0f, way) * Pull, maxOf(0f, way) * Pull)
            var done = 0f
            if (page.reduced) scrollBy(way) else AnimationState(0f, speed).animateTo(way, spring(stiffness = Pull * Pull, visibilityThreshold = 0.5f)) {
                done += scrollBy(value - done)
            }
        }
        return 0f
    }

    private companion object {
        /** How hard a place pulls, as the root of the spring's stiffness. */
        const val Pull = 15f
    }
}

/** Holds the page back under a finger that takes it past the next of its stops. */
@Composable
internal fun Modifier.heldAtStops(page: ToyPageState): Modifier = nestedScroll(remember(page) { HeldAtStops(page) })

private class HeldAtStops(private val page: ToyPageState) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || !page.pressed || page.wheeled) return Offset.Zero
        val stops = page.stops ?: return Offset.Zero
        return Offset(0f, available.y + stops.follow(page.touch, page.scroll.value.toFloat(), -available.y))
    }
}

/** Brings a page that was left between two of its stops on to the next one: after a mouse wheel, or in a window of another size. */
@Composable
internal fun RestAtStops(page: ToyPageState) {
    LaunchedEffect(page) {
        snapshotFlow { Triple(page.scroll.value, page.scroll.isScrollInProgress, page.pressed) }.collectLatest { (y, scrolling, pressed) ->
            page.heading.went(y, page.slack)
            if (scrolling || pressed) return@collectLatest
            delay(RestMillis)
            if (!page.gliding && !page.staysAt(y)) page.stops?.onwards(y.toFloat(), page.heading.way)?.let { page.glideTo(it.roundToInt()) }
        }
    }
}

/** So long after the last turn of a wheel the page goes on by itself. */
private const val RestMillis = 170L
