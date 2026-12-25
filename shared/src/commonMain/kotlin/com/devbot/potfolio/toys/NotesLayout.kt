package com.devbot.potfolio.toys

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.ceil
import kotlin.math.max

/*
 * Where the parts of the chapter about writing go, and how large they are, in dp. All of it follows from the browser window and
 * from how tall the words turn out to be.
 */

/** The typewriter with the words, the articles and the keys beside it, or under and over it. [flat] is without the machine. */
@Immutable
internal data class NotesDeskSizes(val m: ToyMetrics, val flat: Boolean) {
    /** The words stand beside the machine. */
    val wide: Boolean = m.width > 1000f
    val narrow: Boolean = m.width <= 600f
    val left: Float = m.inset.value

    /** How wide the words' column is. */
    val column: Float = if (wide && !flat) (m.width - left) * 0.45f else m.width - left - m.gutter.value
    val headTop: Float = m.fluid(94f, 6.6f, 120f)
    val headline: Float = when {
        wide -> m.fluid(46f, 7.5f, 116f)
        narrow -> m.fluid(50f, 16.4f, 84f)
        else -> m.width * 0.107f
    }

    /** The wide letters start a little in from their own edge. */
    val headlineOut: Float = headline * 0.04f
    val leadTop: Float = m.fluid(16f, 1.5f, 28f)
    val lead: Float = m.fluid(17f, 1.32f, 20f)
    val leadRoom: Float = minOf(column, lead * 34f)

    /** The articles' coloured boxes reach out so far to the left of the words. */
    val listOut: Float = if (wide) 20f else 14f
    val list: Float = if (wide) column + 4f else column + 28f
    val article: Float = m.fluid(19f, 1.62f, 25f)
    val rowTop: Float = if (wide) 9f else 12f
    val rowFoot: Float = if (wide) 11f else 14f

    /** How wide the visitor's own page is, with what is around the field. */
    val own: Float = if (wide) column - 16f else m.width - (left - 8f) * 2
    val ownPadding: Float = if (wide) 0f else 20f
    val say: Float = m.fluid(26f, 2.7f, 42f)
    val letter: Float = m.fluid(21f, 2.1f, 32f)

    /** The picture of the machine alone. Its window reaches further to the left and below, so that nothing on the desk is cut. */
    private val picture = if (wide) m.fluid(740f, 86f, 1380f) else m.fluid(585f, 118f, 960f)
    private val reach = m.width * 0.14f

    /**
     * Places everything, given how tall the headline, the lead, the articles, the keys and the visitor's page are. [own] is null
     * unless they write.
     */
    fun place(headline: Float, lead: Float, list: Float, keys: Float, own: Float?): NotesDeskPlaces {
        val words = headTop + headline + leadTop
        val foot = words + lead
        val headlineAt = Offset(left - headlineOut, headTop)
        val leadAt = Offset(left, words)
        val listLeft = left - listOut
        if (wide || flat) {
            val listTop = foot + if (wide) m.fluid(14f, 1.4f, 28f) else 26f
            val keysTop = listTop + list + 18f
            if (flat) return NotesDeskPlaces(headlineAt, leadAt, Offset(listLeft, listTop), Offset.Zero, Offset.Zero, Rect.Zero, listTop + list)
            val height = max(keysTop + keys + m.fluid(76f, 8f, 120f), picture - m.fluid(40f, 16.4f, 262f))
            val ownAt = Offset(left, foot + m.fluid(14f, 1.6f, 30f))
            val scene = Rect(left + column - reach, 0f, m.width, picture + Below)
            return NotesDeskPlaces(headlineAt, leadAt, Offset(listLeft, listTop), Offset(left, keysTop), ownAt, scene, height)
        }
        val scene = Rect(Offset(0f, foot + 4f), Size(m.width, picture))
        val keysTop = scene.bottom + 18f
        val ownAt = Offset(left - 8f, scene.bottom - m.fluid(116f, 17f, 150f))
        val listTop = (if (own != null) ownAt.y + own else keysTop + keys) + 26f
        return NotesDeskPlaces(headlineAt, leadAt, Offset(listLeft, listTop), Offset(left, keysTop), ownAt, scene, listTop + list)
    }

    /** What the machine's scene has to know of its window: how far that reaches past the picture, and the room over the paper. */
    val frame: String = if (wide) "${fixed(reach, 1)},${Below.toInt()},78" else "0,0,14"

    /** Where in the machine's window the sheet shows, from its end that is wound up to just under the line of type. */
    fun sheet(scene: Rect): ClosedFloatingPointRange<Float> = scene.top + picture * (if (wide) 0.06f else 0.02f)..scene.top + typing

    /** How far down the picture the line of type ends. */
    private val typing = picture * Typing

    /** The line of type in the machine's window, with a strip of the sheet over it. */
    fun line(scene: Rect): ClosedFloatingPointRange<Float> = scene.top + typing - Strip..scene.top + typing

    /** From the top of the visitor's page to the foot of its field: the label, four lines, and what is around them. */
    val fieldFoot: Float = ownPadding + say * 0.98f + NotesOwnGap + letter * 1.2f * 4 + if (wide) 38f else 30f

    /**
     * Where the visitor's page goes in one column, given the desk's [places] and what of the browser window is [shown]: up over the
     * machine's keys if there is no room for both the sheet and the field.
     */
    fun ownTop(places: NotesDeskPlaces, shown: ClosedFloatingPointRange<Float>): Float {
        val line = places.scene.top + typing
        return if (places.own.y + fieldFoot + 10f - (line - Strip) > shown.endInclusive - shown.start) line + 12f else places.own.y
    }

    /**
     * What to have in view while they write, with their page at [own]: a strip of the sheet, and as much of the page as goes with it.
     * Over a phone's keyboard, as much of the sheet as goes with the field, and what is under that only if there is still room.
     */
    fun writing(places: NotesDeskPlaces, own: Float, tall: Float, shown: ClosedFloatingPointRange<Float>): ClosedFloatingPointRange<Float> {
        val room = shown.endInclusive - shown.start
        val field = own + fieldFoot + 10f
        val all = max(field, own + tall + 16f)
        if (shown == notesShown(m.height)) return line(places.scene).start.let { from -> from..if (all - from <= room) all else field }
        val top = sheet(places.scene).start
        val end = (top + room).coerceIn(field, all)
        return max(top, end - room)..end
    }

    private companion object {
        /** The shadows and the pencil end so far below the picture. */
        const val Below = 150f
        /** What the scene's framing comes to: from 0.42 for a tall picture to 0.49 for a wide one. */
        const val Typing = 0.46f

        /** As much of the sheet as has to show over the line of type. */
        const val Strip = 110f
    }
}

/** Between the parts of the visitor's own page. */
internal const val NotesOwnGap = 14f

/** What the nav covers at the top of the browser window. */
private const val Nav = 66f

/**
 * What shows of a browser window so [high]: from below the nav down to a phone's own keyboard. That covers so much of the window's
 * [foot], and the phone may have moved so much of its [top] out of sight.
 */
internal fun notesShown(high: Float, top: Float = 0f, foot: Float = 0f): ClosedFloatingPointRange<Float> =
    max(Nav, if (top > 0f) top + 8f else 0f)..high - foot

/**
 * How far the page has to go for [part] to be in view, which is in dp from the top of the browser window, as is what of that is
 * [shown]. If it is too tall, its lower end counts. Null while all of it shows.
 */
internal fun notesToShow(part: ClosedFloatingPointRange<Float>, shown: ClosedFloatingPointRange<Float>): Float? {
    val over = part.start - shown.start
    val under = part.endInclusive - shown.endInclusive
    val by = if (under > 0f) under else if (over < 0f) max(over, under) else 0f
    return by.takeIf { it <= -1f || it >= 1f }
}

/** Where the desk's parts go. [scene] is the window onto the machine. */
@Immutable
internal data class NotesDeskPlaces(
    val headline: Offset,
    val lead: Offset,
    val list: Offset,
    val keys: Offset,
    val own: Offset,
    val scene: Rect,
    val height: Float,
)

/** The card about Kiwix with the stamp on it, the words over it and the rows under it. [flat] is without the stamp. */
@Immutable
internal data class NotesSourceSizes(val m: ToyMetrics, val flat: Boolean) {
    /** The mark stands under the words, not beside them. */
    val stacked: Boolean = m.width <= 860f
    val left: Float = m.inset.value
    val room: Float = m.width - left * 2
    val above: Float = if (flat) m.fluid(72f, 9f, 130f) else if (m.width > 1000f) 0f else m.fluid(64f, 9f, 96f)
    val title: Float = title(m)

    /** 27 letters' heights of the lead. */
    fun leadRoom(size: Float): Float = minOf(room, size * 27f)

    val cardTop: Float = m.fluid(26f, 2.8f, 42f)
    val corner: Float = m.fluid(26f, 3f, 44f)
    val edge: Float = m.fluid(24f, 3.6f, 56f)
    val words: Float = (room - edge * 2) * if (stacked) 1f else 0.395f
    val project: Float = m.fluid(34f, 4.5f, 68f)

    /** Places everything on and around the card, given how tall the [words] on it are, from the card's top left. */
    fun place(words: Float): NotesCardPlaces {
        if (stacked) {
            val wide = minOf(this.words * 0.84f, 460f)
            val ink = Rect(Offset(edge + this.words * 0.03f, edge + words + m.fluid(44f, 8f, 64f)), Size(wide, wide * MarkShape))
            val height = ink.bottom + if (flat) 64f else m.fluid(270f, 58f, 430f)
            return NotesCardPlaces(Rect(0f, 0f, room, height), Offset(edge, edge), ink, Rect(-left, -30f, room + left, height + 50f), -150f)
        }
        val height = max(m.fluid(440f, 37f, 580f), words + edge * 2)
        val ink = Rect(Offset(room * 0.41f, height * 0.23f), Size(room * if (flat) 0.46f else 0.335f, 0f))
        val mark = ink.copy(bottom = ink.top + ink.width * MarkShape)
        // The stamp swings that high over the mark. Any higher, and the window would reach the keys of the typewriter.
        val swing = (mark.width * 1.15f + 10f - mark.center.y).coerceIn(30f, 330f)
        // The visitor can stamp from 0.39 of the room on, and half of a mark is up to 0.048 of it: room for that too. A whole number,
        // so that the picture stays on its pixels.
        val aside = ceil(room * 0.05f)
        val scene = Rect(room * 0.39f - aside, -swing, room + left, height + 70f)
        return NotesCardPlaces(Rect(0f, 0f, room, height), Offset(edge, (height - words) / 2), mark, scene, over = 460f - swing, aside)
    }

    /** Tells the stamp's scene [at] which places in its window it finds the card, the ink, and the words that are [written] there. */
    fun tell(told: Told, at: NotesCardPlaces, written: Rect) {
        told.set("corner", corner)
        told.set("narrow", if (stacked) 1f else 0f)
        told.set("over", at.over)
        told.set("aside", at.aside)
        told.set("card", places(listOf(at.card, at.ink, written).map { it.translate(-at.scene.topLeft) }))
    }

    companion object {
        /** How tall MERGED is for its width. */
        const val MarkShape = 230f / 760f

        /** How large "Open source" and "Problem solving" are. */
        fun title(m: ToyMetrics): Float = if (m.width <= 860f) m.fluid(34f, 9.4f, 72f) else m.fluid(38f, 5.6f, 84f)
    }
}

/**
 * Where the card's parts go, from its own top left: the [ink] of MERGED before it is turned, and the window onto the stamp, whose
 * picture starts [over] above it and [aside] from its left.
 */
@Immutable
internal data class NotesCardPlaces(val card: Rect, val words: Offset, val ink: Rect, val scene: Rect, val over: Float, val aside: Float = 0f)

/** One of the rows about what else went upstream. [number] is how wide the widest number is, with its arrow. */
@Immutable
internal data class NotesRowSizes(val m: ToyMetrics, val number: Float) {
    private val room = m.width - m.inset.value * 2
    private val columns = m.width > 860f
    private val narrow = m.width <= 600f
    private val markColumn = if (columns) m.fluid(116f, 12f, 172f) else if (narrow) 84f else 104f
    private val gap = if (columns) m.fluid(20f, 3f, 48f) else 18f
    private val last = if (columns) max(m.fluid(112f, 9f, 132f), number) else number
    private val rest = room - markColumn - last - gap * 3
    private val left = markColumn + gap
    val padding: Float = m.fluid(14f, 1.35f, 20f)
    val mark: Size = minOf(markColumn, 150f).let { Size(it, it * 112f / 300f) }
    val name: Float = m.fluid(20f, 2f, 30f)
    val nameRoom: Float = if (columns) rest * 1.3f / 2.3f else if (narrow) room - left else room - left - gap - last
    val about: Float = m.fluid(17f, 1.4f, 21f)
    val aboutRoom: Float = if (columns) rest / 2.3f else room - left

    /** The number has its arrow at the far end of this. */
    val numberRoom: Float = if (narrow) room - left else last

    /** Places the mark, the name, what it is about and the number, given how tall the last three are. */
    fun place(name: Float, about: Float, number: Float): NotesRowPlaces {
        if (columns) {
            val tall = maxOf(mark.height, name, about, max(number, 44f))
            fun middle(height: Float) = padding + (tall - height) / 2
            val numberAt = Offset(room - last, middle(number))
            val aboutAt = Offset(left + nameRoom + gap, middle(about))
            return NotesRowPlaces(Offset(0f, middle(mark.height)), Offset(left, middle(name)), aboutAt, numberAt, tall + padding * 2)
        }
        val aboutTop = padding + (if (narrow) name else max(name, number)) + 4f
        val numberTop = if (narrow) aboutTop + about + 8f else padding
        val end = max(if (narrow) numberTop + number else aboutTop + about, padding + 4f + mark.height)
        return NotesRowPlaces(
            Offset(0f, padding + 4f),
            Offset(left, padding),
            Offset(left, aboutTop),
            Offset(if (narrow) left else room - last, numberTop),
            end + padding,
        )
    }
}

@Immutable
internal data class NotesRowPlaces(val mark: Offset, val name: Offset, val about: Offset, val number: Offset, val height: Float)

/** How far the ring round what has the keyboard reaches. */
private const val Ring = 6f

/** The cobalt field with the duck in it. [flat] is without her. */
@Immutable
internal data class NotesDuckSizes(val m: ToyMetrics, val flat: Boolean) {
    /** The duck stands between the lead and the questions, not beside them. */
    val stacked: Boolean = m.width <= 860f
    val left: Float = m.inset.value
    private val room = m.width - left * 2
    val words: Float = if (stacked || flat) room else room * 0.575f

    /** Between the rows and the field. */
    val above: Float = m.fluid(56f, 6f, 96f)
    val top: Float = if (stacked) 52f else m.fluid(56f, 5.6f, 92f)
    private val foot = if (stacked) 44f else m.fluid(52f, 5f, 80f)
    val title: Float = NotesSourceSizes.title(m)

    /** The heading stays on its one line, which can be a little longer than the questions' lines. */
    val titleRoom: Float = minOf(room, max(words, title * 9.2f))
    val lead: Float = m.fluid(18f, 1.42f, 21f)
    val leadRoom: Float = minOf(words, lead * 33f)
    val question: Float = if (stacked) m.fluid(27f, 7.4f, 56f) else m.fluid(27f, 4f, 64f)

    /** Wide enough for the balloon round one question to stay clear of the next. */
    val gap: Float = if (stacked) m.fluid(30f, 5.4f, 44f) else m.fluid(36f, 2.9f, 46f)

    /** The balloon's rim to the left, above and below, and to the right of a question, whose letters are taller than its lines. */
    private val rim = (question * 0.141f).let { if (stacked) Rect(10f, 12f + it, 16f, 12f + it) else Rect(20f, 17f + it, 24f, 17f + it) }
    val round: Float = m.fluid(20f, 2f, 32f)
    val tail: Float = if (stacked) m.fluid(15f, 3.7f, 30f) else m.fluid(28f, 3f, 44f)

    /** Places everything, given how tall the heading, the lead, each of the [questions] and the key with its line are. */
    fun place(title: Float, lead: Float, questions: List<Float>, key: Float): NotesDuckPlaces {
        val titleAt = Offset(left, top)
        val leadAt = Offset(left, top + title + 16f)
        val end = leadAt.y + lead
        val tall = (m.width * 0.92f + 44f).coerceIn(394f, 604f)
        var y = end + when {
            stacked && flat -> 40f
            stacked -> tall - 44f + 26f
            else -> m.fluid(30f, 3.6f, 58f)
        }
        val asked = questions.map { height -> Offset(left, y).also { y += height + gap } }
        val keyAt = Offset(left, y - gap + m.fluid(34f, 3.6f, 56f))
        val height = foot + if (flat) y - gap else keyAt.y + key
        val scene = if (stacked) Rect(0f, end, m.width, end + tall) else Rect(m.width * 0.38f, Ring - above, m.width, height)
        return NotesDuckPlaces(titleAt, leadAt, asked, keyAt, scene, height)
    }

    /** The picture starts so much above its window, which has no more room over it than there is between the last row's ring and the field. */
    val over: Float = if (stacked) 0f else m.fluid(60f, 7.4f, 124f) - above + Ring

    /** Tells the duck's scene [at] which places there is something to [read]: the strokes of a squeak keep clear of that. */
    fun tell(told: Told, at: NotesDuckPlaces, read: List<Rect>) {
        told.set("words", places(read.map { it.translate(-at.scene.topLeft) }))
        told.set("over", over)
    }

    /** The balloon round a question that is so [wide] and [tall], and starts at [at]. */
    fun balloon(at: Offset, wide: Float, tall: Float): Rect =
        Rect(at.x - rim.left, at.y - rim.top, at.x + wide + rim.right, at.y + tall + rim.bottom)
}

@Immutable
internal data class NotesDuckPlaces(
    val title: Offset,
    val lead: Offset,
    val questions: List<Offset>,
    val key: Offset,
    val scene: Rect,
    val height: Float,
)

/** The numbers: a key for each problem on LeetCode, and a card with those from GeeksforGeeks. */
@Immutable
internal data class NotesScoreSizes(val m: ToyMetrics) {
    val stacked: Boolean = m.width <= 860f
    val narrow: Boolean = m.width <= 600f
    private val room = m.width - m.inset.value * 2
    val above: Float = m.fluid(56f, 6f, 96f)
    val gap: Float = m.fluid(32f, 4.4f, 68f)
    val card: Float = if (stacked) room else m.fluid(320f, 31f, 440f)
    val wall: Float = if (stacked) room else room - card - gap
    val all: Float = if (narrow) m.width * 0.27f else m.fluid(76f, 10.4f, 160f)
    val other: Float = if (narrow) m.width * 0.3f else m.fluid(92f, 10.3f, 156f)
    val words: Float = m.fluid(18f, 1.55f, 23f)
    val wallTop: Float = m.fluid(28f, 2.8f, 44f)
    val label: Float = m.fluid(16f, 1.35f, 20f)
    val count: Float = m.fluid(24f, 2.3f, 34f)
    val rateTop: Float = m.fluid(20f, 2f, 30f)
    val rate: Float = m.fluid(28f, 2.7f, 40f)
    val small: Float = m.fluid(17f, 1.35f, 20f)
    val corner: Float = m.fluid(26f, 3f, 44f)
    val edge: Float = m.fluid(24f, 2.6f, 40f)
    val stat: Float = m.fluid(40f, 4.4f, 66f)
}

/** A wall of keys [wide] dp wide, so many of each kind in [kinds], in so many [rows] and filled column by column. */
@Immutable
internal data class NotesKeyWall(val wide: Float, val kinds: List<Int>, val rows: Int = 9) {
    /** Where each kind ends. */
    val ends: List<Int> = kinds.runningReduce(Int::plus)
    val columns: Int = (ends.last() + rows - 1) / rows
    val gap: Float = (wide * 0.0095f).coerceIn(3f, 8f)
    val key: Float = (wide - gap * (columns - 1)) / columns
    private val down = gap * 1.3f

    /** With the side of the lowest row. */
    val height: Float = (key + down) * rows - down + key * 0.11f

    fun at(index: Int): Offset = Offset((key + gap) * (index / rows), (key + down) * (index % rows))

    /** How far in the first column starts that has only keys of [kind] at its top: there its label stands. */
    fun label(kind: Int): Float = wide * (((ends[kind] - kinds[kind]) + rows - 1) / rows) / columns

    /** Which key is at [at], or null between them. */
    fun under(at: Offset): Int? {
        val column = (at.x / (key + gap)).toInt()
        val row = (at.y / (key + down)).toInt()
        val on = at.x >= 0f && at.y >= 0f && row < rows && column * rows + row < ends.last()
        return if (on && at.x - column * (key + gap) <= key && at.y - row * (key + down) <= key) column * rows + row else null
    }
}
