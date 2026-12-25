package com.devbot.potfolio.toys

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.roundToInt

/*
 * Where everything of the Shelf chapter goes, in dp. The numbers are the approved draft's.
 */

/**
 * The shelf itself: its heading, the window onto the 3D, and what is on the turntable. In a wide window the counter has a high
 * front with [signs] on it, the project's name in 3D letters and a ticket with its words. In others, both stand below it.
 */
internal class ShelfSizes(private val m: ToyMetrics) {
    val signs = m.width >= 1100f

    /** The keys in one row, and the words beside the name. */
    val across = m.width >= 620f

    val left = m.inset.value
    val room = minOf(m.width, 1400f) - m.gutter.value * 2

    /** How high the machine is. Held sideways, a phone shows all of it at once. */
    val tall: Float = when {
        signs -> m.height.coerceIn(740f, 1120f)
        m.sideways -> m.height * 0.9f
        across -> (m.height * 0.69f).coerceIn(560f, 700f)
        else -> (m.height * 0.67f).coerceIn(530f, 650f)
    }
    private val top = if (signs) 0f else if (across) 134f else 150f

    val title: Float = when {
        signs -> minOf(room / 11.5f, tall * 0.1155f)
        across -> m.fluid(44f, 7.9f, 104f)
        else -> m.fluid(44f, 12.6f, 84f)
    }
    val titleTop = if (signs) tall * 0.09f else 92f

    /** Where the ink of a heading of so many [lines] ends, with the stem of its p. */
    fun titleEnd(lines: Int): Float = titleTop + title * (TitleLine * (lines - 1) + 0.99f)

    /** The window onto the 3D, which begins with the chapter: things may fly up there. */
    val window = Rect(0f, 0f, m.width, top + tall)

    /** How far down the window the counter's front begins, how high it is, and how big one of the scene's units is there. */
    private val face = window.bottom - if (signs) Desk + DeskFoot + 4f else if (across) 116f else 104f
    private val front = if (signs) Desk + 24f else 0f
    private val unit = if (signs) (face - titleEnd(1) - 6f) / 2.947f else (face - top - if (m.sideways) 22f else 14f) / 3.12f

    /** The same for the scene. See scenes/shelf.js. */
    val stand: String = listOf(tall to 1, face to 1, unit to 3, front to 1)
        .joinToString(",") { (value, digits) -> fixed(value, digits) }

    /** Between the name and the ticket, for the keys: about as wide as the turntable over them. */
    val gap: Float = ((face - titleTop - title * 0.715f) / 2.947f * 1.2f + 84f).coerceAtLeast(244f).roundToInt().toFloat()
    val column = (room - gap) / 2

    /** The counter's front from its first to its last thing. */
    private val desk = window.bottom - DeskFoot - Desk

    /** Where the name's letters may go, on a counter with [signs]. Their backs are a little larger than they are. */
    val name = Rect(left + 6f, desk, left + column - 22f, desk + Desk)

    /** The paper of the ticket. The knobs on its sides end where the page's column does. */
    val ticket: Rect = run {
        val start = left + column + gap + if (shortLink) 22f else 26f
        Rect(start, desk + 6f, left + room - 33f, desk + 166f)
    }
    val shortLink: Boolean get() = signs && m.width < 1260f

    /** From the ticket's sides to its words. */
    val ticketSides: Float get() = if (shortLink) 18f else 22f

    /** The most the ticket's words may be. They get smaller until they fit. */
    val ticketWords = m.fluid(21f, 1.95f, 31f)

    /** The keys in their order: back, next screen, on, again. The arrows of a counter with [signs] are in its ramp. */
    val keys: List<Rect> = run {
        val y = if (signs) desk + 60f else window.bottom - 18f
        fun key(x: Float, width: Float, row: Int = 0) = Rect(Offset(left + x, y + row * (Key + 16f)), Size(width, Key))
        val side = if (across) 64f else 56f
        val main = if (across) (room - side * 2 - 30f) / 2 else room - side * 2 - 20f
        when {
            signs -> listOf(key(column + 26f, gap - 52f), key(column + 26f, gap - 52f, row = 1))
            across -> listOf(key(0f, side), key(side + 10f, main), key(side + main + 20f, side), key(side * 2 + main + 30f, main))
            else -> listOf(key(0f, side), key(side + 10f, main), key(side + main + 20f, side), key(0f, room, row = 1))
        }
    }

    /** From a key's sides to what is on it, and between the words on the yellow one. */
    val keySides = if (m.width < 340f) 8f else 14f
    val keyGap = if (m.width < 340f) 4f else 10f

    /** Below the keys: how wide the name is and the words are, and where both begin. */
    val itemTop = keys.last().bottom + 26f
    private val between = if (signs) 40f else 28f
    val nameWidth = if (across) (room - between) / 2 else room
    val wordsLeft = if (across) nameWidth + between else 0f
    val words = if (signs) m.fluid(19f, 1.68f, 26f) else if (across) m.fluid(20f, 2.6f, 24f) else 20f
    val wordsLine = if (signs) 1.28f else if (across) 1.32f else 1.36f

    /** How big a name can be that is [em] times as wide as its letters are high. */
    fun nameSize(em: Float): Float = minOf(if (signs) minOf(88f, m.height * 0.1f) else 64f, nameWidth * 0.99f / em)

    companion object {
        const val TitleLine = 0.94f
        const val Key = 52f
        private const val Desk = 206f
        private const val DeskFoot = 78f
    }
}

/** The receipt and the words beside or above it. [gap] is what the shelf has between its columns. */
internal class ReceiptSizes(private val m: ToyMetrics, gap: Float) {
    val room = minOf(m.width, 1400f) - m.gutter.value * 2
    val top = m.fluid(64f, 6f, 96f)

    /** The words beside the receipt, where they stay while it goes by. */
    val beside = m.width >= 900f
    private val wide = m.width >= 1360f

    val till: Float = when {
        wide -> (room - gap) / 2
        m.width >= 1100f -> 560f
        beside -> (room - 40f) / 2
        else -> room
    }
    val tillLeft = room - till
    val intro: Float = when {
        wide -> room - till
        m.width >= 1100f -> room - till - m.fluid(40f, 8f, 140f)
        else -> till
    }

    /** The least the words and the red card at their foot take up. */
    val introHeight = if (beside) minOf(m.height - 184f, 860f) else 0f

    private val size = if (wide) m.fluid(38f, 7f, 124f) else if (beside) m.fluid(38f, 5f, 124f) else m.fluid(38f, 10.4f, 92f)
    val title = if (beside) m.fluid(38f, 5f, 90f) else if (m.width >= 620f) m.width * 0.066f else size
    val text = if (wide) 22f else 20f

    /** The red card: how wide it is, its number and its words, and whether those stand under it. */
    val card = if (beside) minOf(intro, maxOf(300f, size * 6.4f)) else intro
    val upright = beside && !wide
    val number = size * if (wide) 2.4f else if (beside) 3.3f else if (m.width >= 620f) 1.7f else 2.2f
    val cardWords = (size * 0.25f).coerceIn(17f, 30f)
    val cardGap = if (wide) 28f else if (upright) 12f else if (m.width >= 620f) 20f else 18f

    /** From the paper to the sides of the bar it hangs from, and from its sides to what is printed on it. */
    val drop = if (m.width < 620f) 12f else 24f
    val paperSides = if (m.width < 380f) 14f else if (m.width < 620f) 18f else 24f

    /** How far a line reaches over its words at both sides. */
    val rowSides = if (m.width < 620f) 10f else 14f

    /** The date under the name, where it wouldn't fit beside it. */
    val stacked = m.width < 620f || till < 470f
    val rowGap = if (m.width < 380f) 9f else if (stacked) 12f else 14f
    val rowName = if (m.width < 620f) 18f else 19f
    val rowText = if (m.width < 380f) 14f else 15f

    /** How wide the place for a row's link is, and how much of that keeps it clear of the date. */
    val rowLink = if (m.width < 380f) 44f else if (m.width < 620f) 52f else 64f
    val rowClear = if (m.width < 380f) 2f else 8f

    /** How far down its place the held column is, once its top is [past] the line it stops at, in a receipt [height] tall. */
    fun held(past: Float, own: Float, height: Float): Float =
        if (beside) past.coerceIn(0f, (height - own).coerceAtLeast(0f)) else 0f
}

/** The dark bars of [text] in Code 39, a barcode any scanner reads: from where to where each goes, in widths of the narrowest. */
internal fun code39(text: String): List<IntRange> {
    val bars = mutableListOf<IntRange>()
    var at = 0
    for (letter in "*$text*") {
        Code39.getValue(letter).forEachIndexed { i, kind ->
            val wide = if (kind == 'w') 3 else 1
            if (i % 2 == 0) bars += at until at + wide
            at += wide
        }
        at++
    }
    return bars
}

/** Bar, space, bar and so on, wide or narrow, for the letters in the site owner's handle and the star at both ends. */
private val Code39 = mapOf(
    'A' to "wnnnnwnnw",
    'E' to "wnnnwwnnn",
    'L' to "nnwnnnnww",
    'M' to "wnwnnnnwn",
    'N' to "nnnnwnnww",
    'O' to "wnnnwnnwn",
    'P' to "nnwnwnnwn",
    'S' to "nnwnnnwwn",
    'U' to "wwnnnnnnw",
    '-' to "nwnnnnwnw",
    '*' to "nwnnwnwnn",
)
