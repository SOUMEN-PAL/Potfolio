package com.devbot.potfolio.toys

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.stage.knownHeading
import kotlin.math.roundToInt

/** Words in a paragraph that lead somewhere. */
internal class WordLink(val words: String, val open: () -> Unit)

/**
 * A paragraph [room] wide, set like [ToyText], for words that step back while another stop is read: [color] is only asked for
 * while drawing, so nothing is laid out again. It may have a [link] in it, which is bold and may go over the end of a line.
 * What is before [from] is in the colour [soft].
 */
@Composable
internal fun StoryText(
    text: String,
    style: TextStyle,
    room: Float,
    modifier: Modifier = Modifier,
    color: () -> Color = { style.color },
    heading: Boolean = false,
    balance: Boolean = false,
    link: WordLink? = null,
    soft: Color = Color.Unspecified,
    from: Int = 0,
) {
    val place = LocalReadersPlace.current
    val measurer = rememberTextMeasurer()
    val setting = remember(measurer, text, style, balance, link?.words, soft, from) {
        val words = AnnotatedString.Builder(text.replace('\u2011', '-')).apply {
            if (from > 0) addStyle(SpanStyle(soft), 0, from)
            if (link != null) {
                val at = text.indexOf(link.words)
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), at, at + link.words.length)
            }
        }
        LinkSetting(measurer, text, words.toAnnotatedString(), link?.words, style, balance)
    }
    // Only known in the layout, as the breaks follow from the width.
    var set by remember(setting) { mutableStateOf<StoryLines?>(null) }
    val source = remember { MutableInteractionSource() }
    Layout(
        content = {
            Spacer(
                Modifier
                    .semantics {
                        this.text = AnnotatedString(text)
                        if (heading) heading()
                    }
                    .outlined(words = true)
                    .seenBy(place, text)
                    .then(if (heading) Modifier.knownHeading(text) else Modifier)
                    .drawBehind {
                        val now = set ?: return@drawBehind
                        val ink = color()
                        now.lines.lines.forEachIndexed { i, line ->
                            drawText(line, if (from > 0) Color.Unspecified else ink, Offset(0f, now.top(i)))
                        }
                        for (part in now.links) {
                            val under = Offset(part.box.left, part.baseline + 4.dp.toPx())
                            drawRect(ink, under, Size(part.box.width, 2.dp.toPx()))
                        }
                    },
            )
            // A link that goes on in the next line is still one for the keyboard and for screen readers.
            if (link != null) {
                Spacer(
                    Modifier
                        .semantics { contentDescription = link.words }
                        .press(source, link.open)
                        .focusRing(source, corner = 6.dp),
                )
                Spacer(
                    Modifier
                        .clearAndSetSemantics {}
                        .focusProperties { canFocus = false }
                        .press(source, link.open)
                        .focusRing(source, corner = 6.dp),
                )
            }
        },
        modifier,
    ) { measurables, constraints ->
        val now = setting.lines(room * density)
        set = now
        val height = (now.lines.pitch * now.lines.lines.size).roundToInt()
        val width = (room * density).roundToInt().coerceAtMost(constraints.maxWidth)
        val words = measurables[0].measure(Constraints.fixed(width, height))
        val keys = now.links.mapIndexed { i, part ->
            measurables[1 + i].measure(Constraints.fixed(part.box.width.roundToInt(), part.box.height.roundToInt()))
        }
        layout(maxOf(width, constraints.minWidth), height) {
            words.place(0, 0)
            keys.forEachIndexed { i, key -> key.place(now.links[i].box.left.roundToInt(), now.links[i].box.top.roundToInt()) }
        }
    }
}

/** A paragraph's lines, and the one or two parts of its link, in pixels. */
private class StoryLines(val lines: ToyLines, val links: List<LinkPart>) {
    /** Where line [i] is drawn from. As in CSS, it sticks out as far above its place as below. */
    fun top(i: Int): Float = top(lines, i)

    companion object {
        fun top(lines: ToyLines, i: Int): Float {
            val over = ((lines.lines[i].size.height - lines.pitch) / 2).coerceAtLeast(0f)
            return (lines.pitch * i - over).roundToInt().toFloat()
        }
    }
}

private class LinkPart(val box: Rect, val baseline: Float)

/** How to set one paragraph. Remembers the last answer, since a page is laid out far more often than it changes size. */
private class LinkSetting(
    private val measurer: TextMeasurer,
    /** With the hyphens that no line may end with, which [words] has as ordinary ones. */
    private val text: String,
    private val words: AnnotatedString,
    link: String?,
    style: TextStyle,
    private val balance: Boolean,
) {
    // As ToyText sets it: letters that have been moved closer or apart don't join.
    private val style = if (style.letterSpacing.value == 0f) style else style.copy(fontFeatureSettings = "liga 0, clig 0")
    private val link = link?.let { text.indexOf(it) until text.indexOf(it) + it.length }
    private var room = -1f
    private var last: StoryLines? = null

    fun lines(width: Float): StoryLines = last?.takeIf { room == width } ?: broken(width).also {
        room = width
        last = it
    }

    private fun broken(room: Float): StoryLines {
        val whole = measurer.measure(words, style, softWrap = false)
        val pieces = Breakable.findAll(text).map { it.range }.toList()
        val starts = pieces.map { whole.getHorizontalPosition(it.first, usePrimaryDirection = true) }
        val ends = pieces.map { whole.getHorizontalPosition(it.last + 1, usePrimaryDirection = true) }
        val size = with(whole.layoutInput.density) { style.fontSize.toPx() }
        val first = listOf(0) + if (balance) balancedBreaks(starts, ends, room, size) else filledBreaks(starts, ends, room, size)
        val ranges = first.mapIndexed { i, piece ->
            pieces[piece].first..pieces[first.getOrElse(i + 1) { pieces.size } - 1].last
        }
        val lines = ToyLines(
            ranges.map { measurer.measure(words.subSequence(it.first, it.last + 1), style, softWrap = false) },
            style.lineHeight.value * size,
        )
        fun x(line: Int, letter: Int) = lines.lines[line].getHorizontalPosition(letter, usePrimaryDirection = true)
        val boxes = if (link == null) emptyMap() else linkBoxes(ranges, link, lines.pitch, ::x)
        val links = boxes.map { (i, box) -> LinkPart(box, StoryLines.top(lines, i) + lines.lines[i].firstBaseline) }
        return StoryLines(lines, links)
    }
}

/**
 * Where a [link] is in its paragraph: a box in each line that has a part of it, by the line's number. Of the [lines], which are
 * one [pitch] apart, the letters in them are given. [x] is where a letter starts, counted from the first in its line.
 */
internal fun linkBoxes(
    lines: List<IntRange>,
    link: IntRange,
    pitch: Float,
    x: (line: Int, letter: Int) -> Float,
): Map<Int, Rect> = buildMap {
    lines.forEachIndexed { i, line ->
        val from = maxOf(link.first, line.first)
        val to = minOf(link.last, line.last)
        if (from <= to) put(i, Rect(x(i, from - line.first), pitch * i, x(i, to + 1 - line.first), pitch * (i + 1)))
    }
}
