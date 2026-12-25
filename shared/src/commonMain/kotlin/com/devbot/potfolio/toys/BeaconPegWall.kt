package com.devbot.potfolio.toys

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * The wall's pegs, [cols] by [rows] of them. Each is a spring tied to its neighbours, so whatever is
 * done to one runs on through the rest. It only does sums: BeaconWall draws it, and tells it how the
 * time goes by.
 */
internal class BeaconPegWall(val cols: Int, val rows: Int) {
    /** [Closed] is after "Close app": the pegs are down their holes until the wall starts anew. */
    enum class State { Live, Frozen, Closed }

    var state = State.Live
        private set

    /** How far down each peg is: 1 is all the way in its hole, and below 0 it sticks out. */
    val depth = FloatArray(cols * rows)

    /** How frozen each peg is, from 0 to 1. */
    val ice = FloatArray(cols * rows)
    private val speed = FloatArray(cols * rows)

    /** Since the wall last froze or thawed. That spreads as a circle from [originX], [originY]. */
    private var age = 0f
    private var originX = 0f
    private var originY = 0f

    /** The hand on the wall: where it is, in pegs, and how hard it presses. */
    private var handX = 0f
    private var handY = 0f
    private var hand = 0f

    /** The column that is being stroked by nobody, and how fast that goes. */
    private var stroke = Float.NaN
    private var strokeSpeed = 0f

    /** A mouse over the pegs, or with [hard] a press on them. */
    fun push(x: Float, y: Float, hard: Boolean) {
        if (state != State.Live) return
        handX = x
        handY = y
        hand = if (hard) 1f else 0.8f
    }

    fun lift() {
        hand = 0f
    }

    /** A hand goes along the pegs once, from the left, [pegs] of them in a second. */
    fun stroke(pegs: Float) {
        stroke = -2f
        strokeSpeed = pegs
    }

    /** Freezes the wall from a point on. With [still] it is frozen at once, for a visitor who asked for less motion. */
    fun freeze(x: Float, y: Float, still: Boolean = false) {
        if (state != State.Live) return
        state = State.Frozen
        age = 0f
        originX = x
        originY = y
        hand = 0f
        if (still) ice.fill(1f)
    }

    /** Lets it go again, from the same point on. With [close] the pegs first fall down their holes. */
    fun thaw(close: Boolean = false, still: Boolean = false) {
        if (state != State.Frozen) return
        state = if (close && !still) State.Closed else State.Live
        age = 0f
        if (still) {
            ice.fill(0f)
            depth.fill(0f)
            speed.fill(0f)
            stroke = Float.NaN
        }
    }

    /** Lets [seconds] go by, but never more than a slow frame. False once everything has come to rest. */
    fun advance(seconds: Float): Boolean {
        val time = seconds.coerceIn(0f, LongestFrame)
        // The springs are too stiff for longer steps.
        val steps = maxOf(1, ceil(time / LongestStep).toInt())
        var moving = false
        repeat(steps) { moving = step(time / steps) }
        return moving
    }

    private fun step(dt: Float): Boolean {
        age += dt
        var moving = state == State.Closed
        if (!stroke.isNaN()) {
            moving = true
            stroke += dt * strokeSpeed
            if (stroke > cols + 4) stroke = Float.NaN
        }
        val front = age * FrontSpeed
        for (j in 0 until rows) for (i in 0 until cols) {
            val k = j * cols + i
            val away = hypot(i - originX, j - originY)
            val reached = front > away
            if (state == State.Frozen) {
                if (reached) ice[k] = minOf(1f, ice[k] + dt * 9)
                if (ice[k] < 1f) moving = true
                if (ice[k] > 0.2f) {
                    speed[k] = 0f
                    continue
                }
            } else if (ice[k] > 0f) {
                moving = true
                if (!reached) continue
                // Each jumps out as it is let go, or drops.
                if (front - FrontSpeed * dt <= away) speed[k] = if (state == State.Closed) 6f else -9f
                ice[k] = maxOf(0f, ice[k] - dt * 7)
            }
            if (spring(i, j, k, dt, home = if (state == State.Closed && reached) 1f else 0f)) moving = true
        }
        if (state == State.Closed && front > (cols + rows) * 1.1f + ClosedFor) {
            state = State.Live
            speed.fill(0f)
            ice.fill(0f)
            stroke(pegs = 44f)
        }
        return moving
    }

    /** Moves the peg at [i], [j], which is the [k]th. True until it is at rest at its [home], or where a hand holds it. */
    private fun spring(i: Int, j: Int, k: Int, dt: Float, home: Float): Boolean {
        val at = depth[k]
        val left = if (i > 0) depth[k - 1] else at
        val right = if (i < cols - 1) depth[k + 1] else at
        val above = if (j > 0) depth[k - cols] else at
        val below = if (j < rows - 1) depth[k + cols] else at
        // A little slanted, as a hand would be.
        if (!stroke.isNaN() && abs(i + j * 0.35f - stroke) < 0.6f) speed[k] += 240f * dt
        speed[k] += (170f * (home - at) + 330f * ((left + right + above + below) / 4 - at) - 6.8f * speed[k]) * dt
        var next = at + speed[k] * dt
        if (next > 1f) {
            next = 1f
            speed[k] *= -0.3f
        } else if (next < Out) {
            next = Out
            speed[k] *= -0.4f
        }
        if (hand > 0f && state == State.Live) {
            val under = 1f - hypot(i + 0.5f - handX, j + 0.5f - handY) / (HandSize + hand * 0.5f)
            val pressed = if (under > 0f) hand * minOf(1f, under * 1.9f) else 0f
            if (next < pressed) {
                next = pressed
                speed[k] = 0f
            }
        }
        depth[k] = next
        return abs(speed[k]) > 0.02f || (hand == 0f && abs(next - home) > 0.012f)
    }

    companion object {
        /** How far a peg can stick out. */
        const val Out = -0.35f

        /** When a frozen wall says that it isn't responding, and when it comes back by itself. */
        const val AsksAfterMillis = 1_250L
        const val ThawsAfterMillis = 8_000L

        /** In pegs a second. */
        private const val FrontSpeed = 46f
        private const val ClosedFor = 34f
        private const val HandSize = 1.9f
        private const val LongestFrame = 0.04f
        private const val LongestStep = 0.009f
    }
}
