package com.devbot.potfolio.toys

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/*
 * Where everything in the Story chapter goes, in dp, and how far its reader is. The heights of its words come in, and places
 * come out, so all of it can be checked without a window.
 */

/** The chapter's sizes in one window. [flat] is without 3D, where only the words are left. */
@Immutable
internal data class StorySizes(val m: ToyMetrics, val flat: Boolean) {
    /** Too narrow for the words to stand beside the stairs. */
    private val narrow: Boolean = m.width < 560f || (m.width <= 900f && m.height > 600f)

    /** A phone held sideways. */
    private val low: Boolean = !narrow && m.width <= 900f

    /** The stairs have a window of their own, under the heading. It stays at the top, and the words slide away beneath it. */
    val stacked: Boolean = narrow && !flat

    /** In a window that is small in both directions, the stairs scroll away with the page. */
    val loose: Boolean = stacked && m.height <= 420f

    /** The stops stand in two columns. There are no stairs beside them then. */
    val pairs: Boolean = flat && m.width > 900f

    /** How tall the window onto the stairs is. */
    val window: Float = when {
        !stacked -> m.height
        loose -> 300f
        m.width < 560f && m.height <= 600f -> maxOf(m.height * 0.43f, 190f)
        else -> (m.height * 0.5f).coerceIn(330f, 520f)
    }

    /** How far down the browser's window a stop's date rests while it is read. */
    val rest: Float = when {
        loose -> 84f
        stacked -> window + StackGap
        low -> 78f
        else -> (m.height * 0.18f).coerceIn(100f, 200f)
    }

    /** What the reader's eyes are on. A stop that comes up to it soon has the climber on his way. */
    val line: Float = if (stacked && !loose) window + (m.height - window) * 0.42f else minOf(m.height * 0.5f, rest + 330f)

    /** The words of the opening, from side to side of the page. */
    val left: Float = m.inset.value
    val room: Float = m.width - left * 2
    private val between: Float = m.fluid(40f, 6f, 100f)

    /** The stops' own column. */
    val column: Float = when {
        pairs -> (room - between) / 2
        narrow -> minOf(room, 640f)
        flat -> minOf(room, 680f)
        low -> m.fluid(300f, 50f, 430f)
        else -> m.fluid(344f, 38.5f, 640f)
    }
    val columnLeft: Float = if (narrow) (m.width - column) / 2 else left

    /** The middle of what that leaves free. Messages come up there, rather than over the words. */
    val free: Float? = if (stacked || flat) null else (columnLeft + column + m.width) / 2

    val headline: Float = if (narrow) m.fluid(33f, 10.2f, 76f) else if (low) m.fluid(32f, 5.5f, 46f) else m.fluid(38f, 5.5f, 98f)

    /** How far the quote mark before the heading hangs out into the margin. */
    val hang: Float = if (narrow) 0f else headline * 0.5f
    val headlineRoom: Float = if (narrow) room else minOf(headline * 9.4f, room)
    val intro: Float = m.fluid(18f, 1.6f, 24f)
    val introRoom: Float = when {
        narrow -> minOf(if (m.small) 544f else 578f, room)
        low -> m.fluid(300f, 50f, 430f) - 8f
        else -> minOf(m.width * 0.44f, 560f)
    }

    /** The two keys under it. */
    val keySides: Float = if (m.width <= 400f) 15f else 22f
    val keyGap: Float = if (m.width <= 400f) 10f else 12f
    val said: Float = if (narrow) 16f else 17f

    val date: Float = m.fluid(22f, 1.75f, 27f)
    private val tight: Boolean = m.width <= 1180f
    val toySides: Float = if (tight) 14f else 18f
    val toyText: Float = if (tight) 15f else 16f
    val title: Float = if (narrow) m.fluid(33f, 9.2f, 58f) else m.fluid(34f, 3.86f, 64f)
    val titleTop: Float = if (narrow) 20f else if (low) 16f else 22f
    val titleFoot: Float = if (narrow) 14f else if (low) 12f else 18f
    val first: Float = if (narrow) 20f else if (low) 19f else m.fluid(19f, 1.62f, 25f)
    val body: Float = if (narrow) 17f else m.fluid(16.5f, 1.24f, 19f)
    val quote: Float = if (narrow) 21f else m.fluid(20f, 1.62f, 25f)

    /** How wide the black tray with a key for each landing is. Where it doesn't fit beside the words, there are two arrows. */
    val trayWidth: Float = if (tight) 510f else 586f
    val tray: Boolean = !flat && !stacked && !low && m.width - m.gutter.value - trayWidth >= left + column
    val traySides: Float = if (tight) 10f else 13f
    val trayText: Float = if (tight) 14f else 15f
    val trayGap: Float = if (tight) 6f else 8f

    /** Places the chapter's parts, given how tall the opening's are and each stop from its date to its last word. */
    fun place(headline: Float, intro: Float, keys: Float, said: Float, stops: List<Float>): StoryPlaces {
        val gap = m.fluid(22f, 2.4f, 36f)
        val keysGap = if (flat) 0f else if (narrow) 22f else 28f
        val saidGap = if (flat) 0f else if (narrow) 14f else 20f
        val words = headline + gap + intro + keysGap + keys + saidGap + said
        val head = if (narrow) 104f else if (low) 84f else 96f
        val foot = if (narrow) 14f else if (low) 32f else 44f
        val opening = if (narrow || flat) head + words + foot else maxOf(m.height, head + words + foot)
        val top = head + (opening - head - foot - words) / 2
        val introTop = top + headline + gap
        val keysTop = introTop + intro + keysGap
        val from = opening + if (stacked) window else 0f

        val under = if (narrow || low || flat) 64f else (m.height * 0.15f).coerceIn(92f, 150f)
        val dates = mutableListOf<Offset>()
        var y = from + if (pairs) 0f else if (narrow) StackGap else m.height * 0.04f
        var foots = y
        stops.forEachIndexed { i, tall ->
            val second = pairs && i % 2 == 1
            if (i > 0 && !second) y = foots
            dates += Offset(if (second) columnLeft + column + between else columnLeft, y)
            val last = i == stops.lastIndex
            val space = if (!last || flat) under else if (narrow) 56f else 112f
            // The last one can come to rest at the same place as the others.
            val least = if (last && !narrow && !flat) m.height - rest else 0f
            foots = maxOf(if (second) foots else 0f, y + maxOf(tall + space, least))
        }
        return StoryPlaces(
            sizes = this,
            headline = Offset(left, top),
            intro = Offset(left, introTop),
            keys = Offset(left, keysTop),
            said = Offset(left, keysTop + keys + saidGap),
            window = if (stacked) opening else 0f,
            dates = dates,
            height = foots + m.lap.value,
        )
    }

    companion object {
        /** From the window's foot to the date that rests under it. */
        private const val StackGap = 26f

        /** How round its lower corners are. */
        const val Corner = 28f
    }
}

/**
 * The chapter's places, from its top left. The stairs' [window] starts so far down it, and goes along from there. The [dates]
 * are where the stops begin.
 */
@Immutable
internal data class StoryPlaces(
    private val sizes: StorySizes,
    val headline: Offset,
    val intro: Offset,
    val keys: Offset,
    val said: Offset,
    val window: Float,
    val dates: List<Offset>,
    val height: Float,
) {
    /** How much further the page goes while the window onto the stairs stands still. */
    val held: ClosedFloatingPointRange<Float> get() = window..(height - sizes.m.lap.value - sizes.window).coerceAtLeast(window)

    /** How far down the chapter that window ends while it hasn't moved yet. Null beside the words, where it is always in view. */
    val foot: Float? get() = if (sizes.stacked) window + sizes.window else null

    /**
     * What the scene should know about the words: 1 if its window is over them, the right edge of their column, and how much of
     * the window shows before the page is scrolled on.
     */
    val stand: String get() = listOf(sizes.columnLeft + sizes.column, minOf(sizes.m.height - window, sizes.window))
        .joinToString(",", prefix = if (sizes.stacked) "1," else "0,") { fixed(it, 1) }

    /** Where the quote's lines are, for the scene to keep clear of. They are so [wide], and one [pitch] apart. */
    fun heading(wide: List<Float>, pitch: Float): String = places(
        wide.mapIndexed { i, width -> Rect(headline + Offset(if (i == 0) -sizes.hang else 0f, pitch * i), Size(width, pitch)) },
    )

    /** How far the page is scrolled into the chapter while stop [n] rests. Every way to it leads there. 0 is the opening. */
    fun restOf(n: Int): Float = if (n <= 0) 0f else dates[n - 1].y - sizes.rest

    /**
     * How far the reader is with the page [scrolled] so far into the chapter: 0 at the opening, n with stop n at rest, and in
     * between while the climber is on his way.
     *
     * He stands still while a stop is read, sets off once enough of it has gone past its place, and is there when the next one
     * comes up to the line the eyes are on. Near a resting place it is always the whole number, however short the stop: the
     * stairs, the keys and what is lit all go by this.
     */
    fun read(scrolled: Float): Float {
        val at = List(dates.size + 1, ::restOf)
        val n = at.indexOfLast { scrolled >= it }.coerceAtLeast(0)
        if (n == dates.size) return n.toFloat()
        val way = at[n + 1] - at[n]
        val early = sizes.line - sizes.rest
        val still = minOf(Still, way / 4)
        val off = if (n == 0) (way - early) * 0.3f else maxOf(still, way * (if (sizes.stacked) 0.56f else 0.3f) - early)
        // Not in too short a time, or he would be rushed past a stop of a few lines.
        val there = if (n == 0) (way - early) * 0.98f else maxOf(way * 0.98f - early, off + way * 0.4f)
        val start = off.coerceIn(0f, way - still)
        return n + ((scrolled - at[n] - start) / (there.coerceAtMost(way - still) - start).coerceAtLeast(1f)).coerceIn(0f, 1f)
    }

    private companion object {
        /** Within so much of its resting place, a stop counts as at rest. */
        const val Still = 36f
    }
}

/** How far under its place the tray is, in dp: past the window's edge until it is [up], and higher while a message is [said]. */
internal fun trayDown(up: Boolean, said: Boolean): Float = if (!up) 190f else if (said) -34f else 0f
