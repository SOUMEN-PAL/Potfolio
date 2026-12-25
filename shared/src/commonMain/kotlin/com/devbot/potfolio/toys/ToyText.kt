package com.devbot.potfolio.toys

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.devbot.potfolio.stage.knownHeading
import kotlin.math.roundToInt

/**
 * A paragraph as the draft sets it: as wide as there is room for, up to [maxCh] of the font's
 * zeros. [balance] makes its lines about equally long, as CSS's `text-wrap: balance` does. A layout
 * has only whole pixels to give, so one that knows the [room] better says so, in dp: half a pixel
 * can decide whether a word still fits.
 *
 * What is [drawn] differently, such as somewhere else for a while, still has its place here for screen readers.
 *
 * It breaks and draws its lines itself. BasicText can't balance them in a browser, and makes each a
 * whole number of pixels tall, so a long text would push all below it out of place.
 */
@Composable
internal fun ToyText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    heading: Boolean = false,
    balance: Boolean = false,
    maxCh: Float? = null,
    room: Float? = null,
    drawn: Modifier = Modifier,
) {
    val place = LocalReadersPlace.current
    val measurer = rememberTextMeasurer()
    val setting = remember(measurer, text, style, balance, maxCh) { Setting(measurer, text, style, balance, maxCh) }
    // Only known in the layout, as the breaks follow from the width.
    var lines by remember(setting) { mutableStateOf<ToyLines?>(null) }
    Spacer(
        modifier
            .semantics {
                this.text = AnnotatedString(text)
                if (heading) heading()
            }
            .seenBy(place, text)
            .then(if (heading) Modifier.knownHeading(text) else Modifier)
            .then(drawn)
            .outlined(words = true)
            .layout { measurable, constraints ->
                val wide = setting.width(room?.let { it * density } ?: constraints.maxWidth.toFloat())
                val set = setting.lines(wide)
                lines = set
                val box = wide.roundToInt().coerceAtMost(constraints.maxWidth)
                val height = (set.pitch * set.lines.size).roundToInt()
                val words = measurable.measure(Constraints.fixed(box, height))
                layout(maxOf(box, constraints.minWidth), height) { words.place(0, 0) }
            }
            .drawBehind { lines?.let { draw(it) } },
    )
}

/** A text's lines, one [pitch] apart, in pixels. */
internal class ToyLines(val lines: List<TextLayoutResult>, val pitch: Float) {
    /** The text with its breaks put in, for WordsBehind, which breaks only where it is told to. */
    val text: String get() = lines.joinToString("\n") { it.layoutInput.text.text }
}

/** As in CSS, where a line is set closer than the font's own height, as much is off its top as off its foot. */
internal fun DrawScope.draw(set: ToyLines, color: Color = Color.Unspecified) = set.lines.forEachIndexed { i, line ->
    val over = ((line.size.height - set.pitch) / 2).coerceAtLeast(0f)
    drawText(line, color, topLeft = Offset(0f, (set.pitch * i - over).roundToInt().toFloat()))
}

/** How to set one paragraph. Remembers the last answer, since a page is laid out far more often than it changes size. */
private class Setting(
    private val measurer: TextMeasurer,
    private val text: String,
    private val style: TextStyle,
    private val balance: Boolean,
    private val maxCh: Float?,
) {
    private var room = -1f
    private var set: ToyLines? = null

    /** CSS's ch: one zero wide, without the tracking. Fifty of them, as a measured width is rounded up. */
    private val ch by lazy {
        measurer.measure("0".repeat(50), style.copy(letterSpacing = 0.em), softWrap = false).size.width / 50f
    }

    fun width(available: Float): Float = if (maxCh == null) available else minOf(ch * maxCh, available)

    fun lines(width: Float): ToyLines = set?.takeIf { room == width } ?: measurer.lines(text, style, width, balance).also {
        room = width
        set = it
    }
}

/** Breaks [text] into lines at most [room] pixels wide, and [balance]d ones if asked to. */
internal fun TextMeasurer.lines(text: String, style: TextStyle, room: Float, balance: Boolean): ToyLines {
    // As in a browser, letters that have been moved closer or apart don't join, such as the two in "off".
    val set = if (style.letterSpacing.value == 0f) style else style.copy(fontFeatureSettings = "liga 0, clig 0")
    // A hyphen that no line may end with. The page's fonts only have the other one, which looks the same.
    val shown = text.replace('\u2011', '-')
    val line = measure(shown, set, softWrap = false)
    val words = Breakable.findAll(text).map { it.range }.toList()
    val starts = words.map { line.getHorizontalPosition(it.first, usePrimaryDirection = true) }
    val ends = words.map { line.getHorizontalPosition(it.last + 1, usePrimaryDirection = true) }
    val size = with(line.layoutInput.density) { style.fontSize.toPx() }
    val breaks = if (balance) balancedBreaks(starts, ends, room, size) else filledBreaks(starts, ends, room, size)
    val first = listOf(0) + breaks
    val parts = first.mapIndexed { i, word ->
        val last = first.getOrElse(i + 1) { words.size } - 1
        shown.substring(words[word].first, words[last].last + 1)
    }
    return ToyLines(parts.map { measure(it, set, softWrap = false) }, style.lineHeight.value * size)
}

/** What stays together in a line: a word, or its part up to a hyphen, which may be the end of a line. */
internal val Breakable = Regex("[^ –—…-]*[–—…-]+(?=\\w)|[^ ]+")

/**
 * Which words to start a new line with when every line takes as many as fit in [room]. If that leaves the last word alone, and
 * it is no longer than a third of the room, the last four lines are broken anew so that it isn't, as Chrome does for CSS's
 * `text-wrap: pretty`. The rest is as for [balancedBreaks].
 */
internal fun filledBreaks(starts: List<Float>, ends: List<Float>, room: Float, em: Float): List<Int> {
    val lines = mutableListOf(0)
    for (word in 1 until starts.size) if (ends[word] - starts[lines.last()] > room) lines += word
    if (lines.last() == starts.lastIndex && ends.last() - starts.last() <= room / 3) {
        val from = lines[(lines.size - 4).coerceAtLeast(0)]
        lines.removeAll { it > from }
        lines += evenBreaks(starts.drop(from), ends.drop(from), room, alone = 2 * em * room, last = false).map { it + from }
    }
    return lines.drop(1)
}

/**
 * Which words to start a new line with, so that lines at most [room] wide are about equally long, as CSS's `text-wrap: balance`
 * does. [starts] and [ends] are the words' places when all of them are in one line, and [em] is the letters' size.
 */
internal fun balancedBreaks(starts: List<Float>, ends: List<Float>, room: Float, em: Float): List<Int> =
    evenBreaks(starts, ends, room, alone = 0.7f * em * room, last = true)

/**
 * Chrome's way to even lines, found by trying it: the squares of what they leave free add up to as little as possible, and it
 * costs [alone] when the last word is alone in its line. What the [last] line leaves free may not count.
 */
private fun evenBreaks(starts: List<Float>, ends: List<Float>, room: Float, alone: Float, last: Boolean): List<Int> {
    val count = starts.size
    // For the first so many words: the least they add up to, and the word their last line starts with.
    val least = FloatArray(count + 1) { if (it == 0) 0f else Float.MAX_VALUE }
    val from = IntArray(count + 1)
    for (end in 1..count) {
        for (start in end - 1 downTo 0) {
            val free = room - (ends[end - 1] - starts[start])
            // A word that is too long for any line gets one to itself.
            if (free < 0 && start < end - 1) break
            var sum = least[start]
            if (end < count || last) sum += free.coerceAtLeast(0f).let { it * it }
            if (end == count && start == end - 1) sum += alone
            if (sum < least[end]) {
                least[end] = sum
                from[end] = start
            }
        }
    }
    return generateSequence(from[count]) { from[it] }.takeWhile { it > 0 }.toList().reversed()
}

/**
 * While "Show layout bounds" is on, outlines this element as Android's own option does. [words]
 * marks the top left corner of a text as well, and [corner] is how round the element's own are.
 */
@Composable
internal fun Modifier.outlined(words: Boolean = false, corner: Dp = 0.dp): Modifier {
    val quirks = LocalQuirks.current
    return drawWithContent {
        val on = quirks.bounds
        if (on && words) {
            drawRect(Toy.Cobalt, size = Size(14.dp.toPx(), 3.dp.toPx()))
            drawRect(Toy.Cobalt, size = Size(3.dp.toPx(), 14.dp.toPx()))
        }
        drawContent()
        val line = 1.dp.toPx()
        if (on) {
            val inner = Size(size.width - line, size.height - line)
            val round = CornerRadius((corner.toPx() - line / 2).coerceAtLeast(0f))
            drawRoundRect(BoundsRed, Offset(line / 2, line / 2), inner, round, Stroke(line))
        }
    }
}

/** What developer options draw with, and a frame that took too long. */
internal val BoundsRed = Color(0xFFE5254B)
