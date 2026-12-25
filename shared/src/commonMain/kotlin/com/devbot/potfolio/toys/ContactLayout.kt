package com.devbot.potfolio.toys

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Where everything in the last chapter goes, in dp: the heading, the panel of keys, and what stands on the front of the toy
 * box. Its width sizes the widest two lines so that they fill it, and its height how much room the pile gets.
 */

/** The chapter's sizes in one window. [flat] is without 3D, where there is no box to shake. */
@Immutable
internal data class ContactSizes(val m: ToyMetrics, val flat: Boolean) {
    /** The keys are under each other, or two by two. A phone held sideways has too little height for that. */
    val narrow: Boolean = m.width <= 900f && !m.sideways

    /** The address takes two lines, and so does the foot. */
    val phone: Boolean = narrow && m.width <= 560f

    /** A short window. Heading, panel and pile still fit in it, or on a phone held sideways the first two. */
    private val tight = !narrow && m.height <= 830f

    /** The name of a small key is over who I am there, not beside it. */
    val stacked: Boolean = m.width <= 1240f

    val left: Float = m.inset.value
    val room: Float = m.width - left * 2

    // ---- the heading ----
    val title: Float = when {
        phone -> room * 0.0925f
        narrow -> room * 0.0815f
        else -> minOf(room * 0.0565f, m.height * 0.086f)
    }

    /** The letters begin a little further left than their first line's box, or they would seem set in. */
    val titleOut: Float = title * 0.04f
    val top: Float = if (narrow) 92f else if (tight) 78f else (m.height * 0.096f).coerceIn(82f, 120f)
    private val gap = if (narrow) 24f else if (tight) 14f else (m.height * 0.025f).coerceIn(16f, 32f)

    // ---- the panel ----
    val corner: Float = if (narrow || tight) 30f else 34f

    /** How thick the panel is, below its keys. */
    val edge: Float = if (tight) 8f else 10f
    private val side = if (narrow) 9f else if (tight) 10f else 12f
    private val foot = if (narrow || tight) 16f else 19f
    private val down = if (tight) 10f else 12f
    private val across = if (narrow) 9f else 10f
    private val column = (room - side * 2 - across * 19) / 20
    private fun span(columns: Int) = columns * column + (columns - 1) * across

    // ---- the address, and the key that copies it ----
    val ask: Float = m.fluid(17f, 1.45f, 21f)
    val mailCorner: Float = if (narrow) 22f else if (tight) 20f else 24f
    val mailSides: Float = if (narrow) 22f else if (tight) 24f else 28f
    val mailTop: Float = if (narrow) 16f else if (tight) 9f else 14f
    private val mailFoot = if (narrow) 18f else if (tight) 12f else 16f
    val addressLine: Float = if (phone) 1.2f else 1.04f

    /** From the line above to the address's own box. In two lines, that has more room than it needs at both ends. */
    private val askGap = if (narrow) 6f else 2f
    private val over = if (phone) 0.16f else 0f
    val copy: Float = if (narrow) 21f else m.fluid(20f, 2.4f, 36f)
    val copyCorner: Float = if (narrow || tight) 20f else 24f

    /** How large the address is set whose widest line is [wide] of its own letters' heights. It doesn't quite fill the key. */
    fun address(wide: Float): Float {
        val inside = (if (narrow) room - side * 2 else span(16)) - mailSides * 2
        val largest = if (phone) 46f else if (narrow) minOf(m.width * 0.0515f, 46f) else minOf(room * 0.0512f - 6f, m.height * 0.074f)
        return minOf(largest, inside * 0.984f / wide)
    }

    fun addressTop(address: Float): Float = ask * AskLine + askGap - over * address

    private fun mailHeight(address: Float) =
        mailTop + addressTop(address) + address * (addressLine * (if (phone) 2 else 1) - over) + mailFoot

    // ---- the small keys ----
    val name: Float = if (narrow) minOf(21f, m.width * 0.066f) else minOf(m.fluid(19f, 1.72f, 27f), m.width * 0.023f)
    val nameLine: Float = if (stacked) 1.1f else 0.98f
    val who: Float = if (m.width <= 359f) 14f else if (m.width <= 389f) 15f else m.fluid(16f, 1.2f, 19f)
    val keyCorner: Float = if (tight) 17f else 20f
    val keySides: Float = when {
        narrow -> if (m.width <= 359f) 10f else if (m.width <= 389f) 14f else 18f
        stacked -> 20f
        else -> 24f
    }

    /** How much more room is above a small key's words than below. Wide letters without a tail sit high in their line. */
    val keyDrop: Float = if (tight) 3f else if (stacked) 2f else 0f
    private val keyHeight: Float = run {
        val least = when {
            tight -> 52f
            narrow -> 70f
            stacked -> 64f
            else -> (m.height * 0.072f).coerceIn(56f, 76f)
        }
        val words = if (stacked) name * nameLine + 1f + who * WhoLine else maxOf(name * nameLine, who * WhoLine)
        maxOf(least, words + if (tight) 19f else if (narrow) 18f else if (stacked) 14f else 12f)
    }

    // ---- the front of the box ----
    /** The room under the panel in which the pile shows. */
    private val pile = when {
        flat -> 90f
        phone -> 284f
        narrow -> 310f
        m.sideways -> maxOf(204f, m.height - 180f)
        tight -> 204f
        else -> (m.height * 0.33f).coerceIn(214f, 440f)
    }
    private val footTop = if (flat) 20f else if (narrow) 40f else if (tight) 38f else 46f
    private val footFoot = if (tight) 14f else 20f
    val footName: Float = if (m.width <= 1000f) 16f else 17f
    val footText: Float = if (m.width <= 1000f) 15f else 16f
    private val shakeWidth = if (m.width <= 1000f) 180f else 210f
    private val shakeHeight = if (tight) 52f else 56f
    val tape: Float = if (phone) 16f else 17f
    val tapeSides: Float = if (phone) 18f else 22f
    val tapeTop: Float = if (phone) 7f else 8f
    val tapeUp: Float = if (phone) 11f else 19f

    /** What the words on the box's front may take, next to a link [back] wide. */
    fun footRoom(back: Float): Float = when {
        phone -> room
        narrow || flat -> room - back - 20f
        else -> room - back - shakeWidth - 40f
    }

    /** Places it all: [heading] is how tall that is, [address] how large its letters are, [links] how many small keys there are. */
    fun place(heading: Float, address: Float, links: Int, names: Size, back: Size): ContactPlaces {
        val mail = mailHeight(address)
        val rows = keyRows(links)
        val keys = if (narrow) mail + down + NarrowCopy else mail
        val tall = side + keys + (down + keyHeight) * rows.size + foot
        val nameRow = maxOf(names.height, back.height)
        val front = footTop + footFoot + when {
            phone && flat -> names.height + 16f + back.height
            phone -> shakeHeight + 16f + names.height + 16f + back.height
            narrow && !flat -> shakeHeight + 16f + nameRow
            else -> nameRow
        }
        val least = if (m.sideways) 0f else maxOf(m.height, 680f)
        val need = top + heading + gap + tall + pile + front
        val height = maxOf(least, need)
        // Without a pile, the words are in the middle of what is left.
        val start = if (flat) top + (height - need) / 2 else top

        val panel = Rect(Offset(left, start + heading + gap), Size(room, tall))
        val x = panel.left + side
        val y = panel.top + side
        val mailAt = Rect(Offset(x, y), Size(if (narrow) room - side * 2 else span(16), mail))
        val copyAt = if (narrow) {
            Rect(Offset(x, mailAt.bottom + down), Size(mailAt.width, NarrowCopy))
        } else {
            Rect(Offset(mailAt.right + across, y), Size(span(4), mail))
        }
        val small = rows.flatMapIndexed { row, spans ->
            val rowTop = copyAt.bottom + down + (keyHeight + down) * row
            spans.indices.map { i ->
                val before = spans.take(i).sum()
                Rect(Offset(x + before * (column + across), rowTop), Size(span(spans[i]), keyHeight))
            }
        }

        val foot = Rect(0f, height - front, m.width, height)
        val rowTop = foot.top + footTop
        val shake = when {
            flat -> null
            narrow -> Rect(Offset(left, rowTop), Size(room, shakeHeight))
            // It stands up over the row it is in, to be pressed down on. In the middle, if the name leaves it that.
            else -> Rect(
                Offset(maxOf((m.width - shakeWidth) / 2, left + names.width + 20f), rowTop + (nameRow - (shakeHeight - ShakeUp)) / 2 - ShakeUp),
                Size(shakeWidth, shakeHeight),
            )
        }
        val wordsTop = if (narrow && shake != null) shake.bottom + 16f else rowTop
        val right = left + room - back.width
        return ContactPlaces(
            heading = Offset(left - titleOut, start),
            panel = panel,
            keys = listOf(mailAt, copyAt) + small,
            foot = foot,
            tape = if (flat) null else Offset(left - 8f, foot.top - tapeUp),
            names = Offset(left, wordsTop + if (phone) 0f else (nameRow - names.height) / 2),
            shake = shake,
            back = if (phone) Offset(left, wordsTop + names.height + 16f) else Offset(right, wordsTop + (nameRow - back.height) / 2),
            // From the panel down, so that nothing in the scene can ever be behind the heading.
            window = if (flat) null else Rect(0f, panel.top, m.width, height),
        )
    }

    /** How many of the panel's twenty columns each of the [links] small keys takes, row by row. */
    private fun keyRows(links: Int): List<List<Int>> = when {
        narrow -> List(links) { 10 }.chunked(2).map { if (it.size == 1) listOf(20) else it }
        links == 0 -> emptyList()
        links == 4 -> listOf(listOf(5, 5, 6, 4))
        else -> listOf(List(links) { 20 / links + if (it < 20 % links) 1 else 0 })
    }

    /** What the scene has to know of the box's front: how tall it is, how far in its words begin, and where a tape [wide] by [tall] ends. */
    fun front(places: ContactPlaces, wide: Float, tall: Float): String {
        val turn = TapeTurn * PI.toFloat() / 180
        val end = left - 8f + wide * cos(turn) + tall / 2 * sin(turn)
        val up = tapeUp + wide * sin(turn) - tall / 2 * (1 - cos(turn))
        return listOf(places.foot.height, left, end, up).joinToString(",") { fixed(it, 1) }
    }

    companion object {
        const val TitleLine = 0.94f
        const val AskLine = 1.3f
        const val WhoLine = 1.5f

        /** How far the tape is turned, in degrees. */
        const val TapeTurn = 1.8f
        private const val NarrowCopy = 58f
        private const val ShakeUp = 22f
    }
}

/** The chapter's places. The [keys] are the address, the one that copies it, and the small ones. Without 3D there is no box. */
internal data class ContactPlaces(
    val heading: Offset,
    val panel: Rect,
    val keys: List<Rect>,
    val foot: Rect,
    val tape: Offset?,
    val names: Offset,
    val shake: Rect?,
    val back: Offset,
    val window: Rect?,
) {
    /** Where the pile can be seen, from the panel's lower edge to the box's front, in the window onto the scene. */
    fun pile(edge: Float): Rect? = window?.let { Rect(0f, panel.height + edge, it.width, foot.top - it.top) }
}
