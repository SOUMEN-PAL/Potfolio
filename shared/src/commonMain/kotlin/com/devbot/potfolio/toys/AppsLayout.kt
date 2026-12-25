package com.devbot.potfolio.toys

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/*
 * Where everything in the Apps chapter goes, in dp. The heights of its words come in, and places come
 * out, so all of it can be checked without a window. How large the three scenes' toys are and where
 * they stand is worked out here too: the page and its 3D then go by the same width of the window.
 */

/** How large a scene shows its world: [unit] dp for one of its units, with its middle at ([x], [y]) in the window onto it. */
@Immutable
internal data class SceneFrame(val unit: Float, val x: Float, val y: Float) {
    /** As scenes/apps.js reads it. */
    val told: String get() = listOf(unit, x, y).joinToString(",") { fixed(it, 2) }
}

/** From here on, the toys stand beside the words and not between them. */
private const val Wide = 1000f

/** How tall a row of keys in its tray is. */
internal const val TrayHeight = 69f

/** What the key that honks takes from the line beside it, with the gap between them. */
internal const val HonkRoom = 110f

/** The turntable, and the words about whichever app it has in front. [flat] is without 3D: then all three are shown. */
@Immutable
internal data class TableSizes(val m: ToyMetrics, val flat: Boolean) {
    private val left = m.inset.value
    private val room = m.width - left * 2
    val wide: Boolean = m.width >= Wide

    /** What there is to play with stands beside an app's words, in a column of its own. */
    val split: Boolean = !flat && !wide && m.width >= 640f

    /** The line and the key that go with the small screens are in a row under them, not beside or below each other. */
    val across: Boolean = m.width < 640f || (wide && m.width < 1340f)

    /** The headline's letters. Between a phone and a desk it is one line. */
    private val oneLine = !wide && m.width >= 640f
    val headline: Float = if (wide) m.fluid(46f, 8.9f, 128f) else if (oneLine) m.width * 0.092f else m.fluid(46f, 13.2f, 112f)
    val headlineRoom: Float = if (oneLine) m.width - left else minOf(headline * 6.4f, room)
    val headlineTop: Float = if (wide) 104f else 92f

    /** How wide an app's words are, and the keys over them. */
    val side: Float = if (wide && !flat) m.fluid(330f, 29.5f, 424f) else room
    val tabs: Float = if (wide) side else minOf(side, 460f)

    /** What a key leaves free beside its word, at least. */
    val tabSides: Float = if (m.width < 360f) 8f else 14f
    val title: Float = m.fluid(22f, 2f, 29f)
    val about: Float = m.fluid(17f, 1.3f, 19f)
    val sticker: Float = m.fluid(20f, 1.9f, 27f)

    /** Without 3D the three apps are next to each other, as many as fit. */
    val columns: Int = if (flat) ((room + Gap) / (300f + Gap)).toInt().coerceIn(1, 3) else 1
    val panel: Float = if (flat) (room - Gap * (columns - 1)) / columns else side

    /** Places everything, given how tall the headline and each app's [panels] are. */
    fun place(headline: Float, panels: List<Float>): TablePlaces {
        val foot = headlineTop + headline
        if (flat) {
            var y = foot + (if (wide) 30f else 26f) + 22f
            val at = panels.chunked(columns).flatMap { row ->
                val top = y
                y += row.max() + Gap
                row.indices.map { Offset(left + it * (panel + Gap), top) }
            }
            return TablePlaces(Offset(left, headlineTop), Rect.Zero, Offset.Zero, at, y - Gap)
        }
        // No taller than what is as wide as the window, or it would leave a gap over the keys.
        val table = if (wide) 0f else minOf(m.fluid(480f, 84f, 660f), m.width / Across * Tall)
        val tabsTop = if (wide) foot + 30f else foot - 4f + table + 26f
        val panelTop = tabsTop + TrayHeight + 22f
        val end = panelTop + panels.max()
        // The table's shadow reaches on under what comes next.
        val height = if (wide) maxOf(m.height.coerceIn(860f, 1100f), end) else end
        val scene = if (wide) Rect(0f, 0f, m.width, height + 150f) else Rect(Offset(0f, foot - 4f), Size(m.width, table + 70f))
        return TablePlaces(Offset(left, headlineTop), scene, Offset(left, tabsTop), panels.map { Offset(left, panelTop) }, height)
    }

    /**
     * How large the table is in its window [scene]. Beside the words it fills all there is, and runs a
     * little off the edge. On its own it is as wide as the window and more, but all that stands on the
     * front station shows.
     */
    fun frame(scene: Rect): SceneFrame {
        if (!wide) {
            val unit = minOf(m.width / Across, (scene.height - 70f) / Tall)
            return SceneFrame(unit, m.width / 2 - 0.3f * unit, 3.44f * unit + 14f)
        }
        val start = left + side + 26f
        val unit = minOf((m.width * 1.06f - start) / 9f, (scene.height - 150f) / 8.7f)
        return SceneFrame(unit, maxOf(start + unit * 4.5f, m.width - unit * 4.15f), 88f + unit * 3.44f)
    }

    /**
     * How far down the page has to go before something happens on the table, which is [height] tall and
     * starts [top] below the browser window's top. Null while enough of it is in view already.
     */
    fun toSee(top: Float, height: Float): Float? {
        val seen = minOf(top + height - 70f, m.height) - maxOf(top, 60f)
        return if (seen > minOf(height - 70f, m.height - 60f) * 0.62f) null else top - if (wide) 0f else 74f
    }

    private companion object {
        /** Between two apps without 3D. */
        const val Gap = 36f

        /** What a window onto nothing but the table shows of it, in units of the scene. */
        const val Across = 6.3f
        const val Tall = 7.75f
    }
}

/** Where the turntable's parts go. All three [panels] have a place, though with 3D only one shows. */
@Immutable
internal data class TablePlaces(
    val headline: Offset,
    val scene: Rect,
    val tabs: Offset,
    val panels: List<Offset>,
    val height: Float,
)

/**
 * The staff badge and the two cards about the job. Beside them, the badge stays in the browser window
 * while the cards go by; narrower, it hangs above them. [flat] is without it.
 */
@Immutable
internal data class TaleSizes(val m: ToyMetrics, val flat: Boolean) {
    private val left = m.inset.value
    val wide: Boolean = m.width >= Wide
    val above: Float = if (wide) m.fluid(20f, 3f, 56f) else 64f

    private val start = if (wide && !flat) left + minOf(m.width * 0.434f, 610f) else left

    /** How wide the words and the cards are. */
    val room: Float = m.width - start - left
    val first: Float = if (wide) m.fluid(28f, 3.5f, 50f) else m.fluid(28f, 5.6f, 50f)
    val edge: Float = m.fluid(24f, 3f, 46f)
    val corner: Float = m.fluid(26f, 3f, 44f)
    val kind: Float = if (wide) m.fluid(38f, 6.1f, 92f) else m.fluid(38f, 9.6f, 84f)
    val who: Float = m.fluid(17f, 1.4f, 20f)
    val gap: Float = m.fluid(20f, 2.2f, 32f)
    val point: Float = m.fluid(18f, 1.6f, 23f)

    /** The window onto the badge. */
    val badge: Float = if (wide) m.height.coerceIn(620f, 1000f) else m.fluid(630f, 102f, 760f)

    /** The middle of the badge, and of the two keys under it. */
    val middle: Float = if (wide) left + minOf(m.width * 0.205f, 287f) else m.width / 2
    val keysTop: Float = badge - TrayHeight - if (wide) (m.height * 0.034f).coerceIn(18f, 36f) else 44f

    /** Places everything, given how tall the words and the two [cards] are. */
    fun place(first: Float, cards: List<Float>): TalePlaces {
        val over = if (wide) 104f else 0f
        val after = over + first
        val beside = m.fluid(20f, 2f, 28f)
        val firstCard = if (wide || flat) after + m.fluid(28f, 3.4f, 52f) + beside else after + 18f + badge
        val second = firstCard + cards[0] + if (wide) beside else 28f
        val places = listOf(firstCard, second).mapIndexed { i, top -> Rect(Offset(start, top), Size(room, cards[i])) }
        val end = if (wide && !flat) maxOf(places.last().bottom, badge) else places.last().bottom
        return TalePlaces(Offset(start, over), if (wide || flat) 0f else after + 18f, places, end)
    }

    /** How long the lanyard is, in units of the scene: shorter where the badge hangs on its own. */
    val strap: Float = if (wide) 1.8f else 1.4f

    /** All that hangs there, from the peg's top to the badge's foot. */
    private val tall = Peg + strap + 0.1f + 3.06f + 0.12f

    /** How large the badge is, and where its peg goes. It hangs between the nav and its keys. */
    fun frame(): SceneFrame {
        // Up to 1000 the nav is a bar right across, which would cut off the peg.
        val top = if (m.width >= 1300f) 26f else if (m.width > Wide) 66f else if (wide) 80f else 10f
        val foot = keysTop - 18f
        val unit = minOf((foot - top) / tall, m.width / 3.4f)
        return SceneFrame(unit, middle, (top + foot - unit * tall) / 2 + Peg * unit)
    }

    /** [frame] as scenes/apps.js reads it, with the lanyard's length and how far below the peg the middle of it all is. */
    val told: String get() = listOf(frame().told, fixed(strap, 2), fixed(tall / 2 - Peg, 2)).joinToString(",")

    private companion object {
        /** From the peg's middle to its top. */
        const val Peg = 0.42f
    }
}

/** Where the tale's parts go. Beside the cards, [badge] is where its window starts out; it stays in view from there. */
@Immutable
internal data class TalePlaces(val first: Offset, val badge: Float, val cards: List<Rect>, val height: Float)

/** Which of the [cards], going by from top to bottom, is over [line]. Null in between them. */
internal fun cardAt(line: Float, cards: List<Rect>): Int? =
    cards.indexOfFirst { line >= it.top && line < it.bottom }.takeIf { it >= 0 }

/** The lesson and the card reader that goes with it. [flat] is without the reader. */
@Immutable
internal data class LessonSizes(val m: ToyMetrics, val flat: Boolean) {
    private val left = m.inset.value
    private val room = m.width - left * 2
    private val column = minOf(m.width * 0.47f, 660f)
    val wide: Boolean = m.width >= Wide
    val above: Float = m.fluid(84f, 10f, 160f)
    val headline: Float = if (wide) m.fluid(34f, 4.6f, 66f) else m.fluid(26f, 8.3f, 72f)
    val headlineRoom: Float = if (wide) column else minOf(room, headline * 12f)
    val words: Float = if (wide) minOf(540f, m.width * 0.36f) else minOf(room, 600f)

    /** Any wider, and the lesson's last word would be alone in its line. */
    val lead: Float = if (wide) minOf(words, 500f) else words

    /** There is room for the line beside the key, whatever the key says. */
    val beside: Boolean = words >= 396f

    /** Places everything, given how tall the headline and the words under it are. */
    fun place(headline: Float, words: Float): LessonPlaces {
        val under = headline + if (wide) 40f else 18f
        if (flat) return LessonPlaces(Offset(left, 0f), Rect.Zero, Offset(left, under), under + words)
        if (!wide) {
            val reader = Rect(Offset(0f, headline + 4f), Size(m.width, m.fluid(420f, 96f, 640f)))
            val top = reader.bottom + 18f
            return LessonPlaces(Offset(left, 0f), reader, Offset(left, top), top + words)
        }
        // It reaches back over the words' column, which leaves it empty there, and a little above and below the rest.
        val start = left + column - 220f
        val reader = Rect(Offset(start, -64f), Size(m.width - start, m.fluid(580f, 54f, 790f)))
        val height = maxOf(reader.height - 104f, under + words)
        return LessonPlaces(Offset(left, 0f), reader, Offset(left, height - words), height)
    }

    /** The card and the receiver stand nearer to the reader. */
    val close: Boolean = m.width < 640f

    /** How large the reader is in its window. */
    fun frame(reader: Rect): SceneFrame {
        val tall = if (close) 5.15f else 5.2f
        val across = if (close) 5.4f else 5.7f
        val far = maxOf(tall, across * reader.height / reader.width) / 2 / HalfView + 1f
        val unit = reader.height / (2 * HalfView * far)
        // As far to the right as the receiver, which stands there in the end, still shows whole.
        val aside = if (close) 0f else minOf(70f, reader.width / 2 - Receiver * unit - 6f)
        return SceneFrame(unit, reader.width / 2 + aside, reader.height / 2)
    }

    private companion object {
        /** The tangent of half the angle the scene's camera takes in. */
        const val HalfView = 0.249328f

        /** From the middle to the receiver's right cup. */
        const val Receiver = 2.68f
    }
}

/** Where the lesson's parts go. The [reader]'s window may start above the headline. */
@Immutable
internal data class LessonPlaces(val headline: Offset, val reader: Rect, val words: Offset, val height: Float)
