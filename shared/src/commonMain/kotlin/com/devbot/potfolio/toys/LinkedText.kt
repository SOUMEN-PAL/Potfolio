package com.devbot.potfolio.toys

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlin.math.roundToInt

/** A paragraph set like [ToyText], with a [link] somewhere in it that stays in one piece. */
@Composable
internal fun LinkedText(
    text: String,
    link: String,
    style: TextStyle,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    balance: Boolean = false,
    maxCh: Float? = null,
    room: Float? = null,
) {
    val place = LocalReadersPlace.current
    val ink = LocalGround.current.ink
    val measurer = rememberTextMeasurer()
    val setting = remember(measurer, text, link, style, ink, balance, maxCh) {
        val from = text.indexOf(link)
        val words = buildAnnotatedString {
            append(text)
            addStyle(SpanStyle(ink, fontWeight = FontWeight.Bold), from, from + link.length)
        }
        LinkedSetting(measurer, words, from until from + link.length, style, balance, maxCh)
    }
    var set by remember(setting) { mutableStateOf<LinkedLines?>(null) }
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val ringed = focused && LocalInputModeManager.current.inputMode == InputMode.Keyboard
    Layout(
        content = {
            Spacer(
                Modifier
                    .semantics { this.text = AnnotatedString(text) }
                    .outlined(words = true)
                    .seenBy(place, text)
                    .drawBehind {
                        val now = set ?: return@drawBehind
                        draw(now.words)
                        val under = Offset(now.link.left, now.baseline + 4.dp.toPx())
                        drawRect(ink, under, Size(now.link.width, 2.dp.toPx()))
                        if (ringed) ring(now, ink)
                    },
            )
            Spacer(
                Modifier
                    .semantics { contentDescription = link }
                    .press(source, onOpen),
            )
        },
        modifier,
    ) { (words, button), constraints ->
        val now = setting.lines(room?.let { it * density } ?: constraints.maxWidth.toFloat())
        set = now
        val height = (now.words.pitch * now.words.lines.size).roundToInt()
        val width = now.room.roundToInt().coerceAtMost(constraints.maxWidth)
        val all = words.measure(Constraints.fixed(width, height))
        val part = button.measure(Constraints.fixed(now.link.width.roundToInt(), now.link.height.roundToInt()))
        layout(width, height) {
            all.place(0, 0)
            part.place(now.link.left.roundToInt(), now.link.top.roundToInt())
        }
    }
}

/** What the keyboard is on. Closer than [focusRing], which would run through the words before, over and under the link. */
private fun DrawScope.ring(set: LinkedLines, ink: Color) {
    val out = 2.dp.toPx()
    val box = Rect(set.link.left, set.baseline - set.tall, set.stop, set.baseline + 6.dp.toPx()).inflate(out)
    drawRoundRect(ink, box.topLeft, box.size, CornerRadius(out * 2), Stroke(2.dp.toPx()))
}

/**
 * A text's lines in a [room] so many pixels wide, and where its [link] is: in a line of its whole height, with its letters on
 * [baseline] and as [tall] as the tallest. [stop] is the end of the mark that follows it, or its own.
 */
private class LinkedLines(
    val room: Float,
    val words: ToyLines,
    val link: Rect,
    val baseline: Float,
    val tall: Float,
    val stop: Float,
)

/** How to set one paragraph with a link. Like ToyText's own, it remembers the last answer. */
private class LinkedSetting(
    private val measurer: TextMeasurer,
    private val text: AnnotatedString,
    private val link: IntRange,
    style: TextStyle,
    private val balance: Boolean,
    private val maxCh: Float?,
) {
    /** As ToyText sets it: letters that have been moved closer or apart don't join. */
    private val style = if (style.letterSpacing.value == 0f) style else style.copy(fontFeatureSettings = "liga 0, clig 0")
    private var last: LinkedLines? = null
    private val ch by lazy { measurer.measure("0".repeat(50), style.copy(letterSpacing = 0.em), softWrap = false).size.width / 50f }

    fun lines(available: Float): LinkedLines {
        val room = if (maxCh == null) available else minOf(ch * maxCh, available)
        return last?.takeIf { it.room == room } ?: broken(room).also { last = it }
    }

    private fun broken(room: Float): LinkedLines {
        val whole = measurer.measure(text, style, softWrap = false)
        val words = Breakable.findAll(text.text).map { it.range }.toList()
        val starts = words.map { whole.getHorizontalPosition(it.first, usePrimaryDirection = true) }
        val ends = words.map { whole.getHorizontalPosition(it.last + 1, usePrimaryDirection = true) }
        val size = with(whole.layoutInput.density) { style.fontSize.toPx() }
        val first = listOf(0) + if (balance) balancedBreaks(starts, ends, room, size) else filledBreaks(starts, ends, room, size)
        val lines = first.mapIndexed { i, word -> words[word].first..words[first.getOrElse(i + 1) { words.size } - 1].last }
        val parts = lines.map { measurer.measure(text.subSequence(it.first, it.last + 1), style, softWrap = false) }
        val set = ToyLines(parts, style.lineHeight.value * size)
        val at = lines.indexOfFirst { link.first in it }
        fun x(letter: Int) = set.lines[at].getHorizontalPosition(letter - lines[at].first, usePrimaryDirection = true)
        val top = set.pitch * at
        val over = ((set.lines[at].size.height - set.pitch) / 2).coerceAtLeast(0f)
        var stop = link.last + 1
        while (stop <= lines[at].last && text[stop] != ' ') stop++
        return LinkedLines(
            room,
            set,
            Rect(x(link.first), top, x(link.last + 1), top + set.pitch),
            baseline = (top - over).roundToInt() + set.lines[at].firstBaseline,
            tall = size * 0.75f,
            stop = x(stop),
        )
    }
}
