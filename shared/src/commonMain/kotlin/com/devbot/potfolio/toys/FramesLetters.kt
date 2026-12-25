package com.devbot.potfolio.toys

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.devbot.potfolio.content.FramesCopy
import com.devbot.potfolio.stage.knownHeading
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/*
 * The two headings of the chapter on frame times whose letters move one by one. Each is a single element, a heading with one
 * button in it, and draws all its letters itself: nothing is composed or laid out while they move, and nothing is drawn once
 * they rest.
 */

/** One letter of a heading: where it and its [word] start in its [line], in pixels, and how wide it is. */
internal class LooseLetter(
    val char: Char,
    val set: TextLayoutResult,
    val x: Float,
    val word: Float,
    val width: Float,
    val line: Int,
)

/** A heading in the wide face, set letter by letter and so without kerning. Everything is in pixels. */
@Stable
internal class LooseLetters(val all: List<LooseLetter>, val widths: List<Float>, val pitch: Float, val size: Float) {
    val width: Float = widths.max()
    val height: Float = pitch * widths.size

    /** Where the line box of [letter] starts for its text layout, which is as tall as the font. */
    fun top(letter: LooseLetter): Float = (pitch * letter.line - (letter.set.size.height - pitch) / 2).roundToInt().toFloat()

    /** What the letters cover, in dp: each line down to its foot, and what hangs below it by itself. */
    fun ink(density: Density): List<Rect> = widths.indices.flatMap { line ->
        val row = all.filter { it.line == line }
        inkOf(row.map { Triple(it.char, it.x, it.width) }, foot = top(row[0]) + row[0].set.firstBaseline, size)
    }.map { with(density) { Rect(inDp(it.left), inDp(it.top), inDp(it.right), inDp(it.bottom)) } }

    private fun Density.inDp(px: Float) = px / density
}

/** What one line of the wide face covers that stands on [foot], given each letter with where it starts and how wide it is. */
internal fun inkOf(row: List<Triple<Char, Float, Float>>, foot: Float, size: Float): List<Rect> {
    val end = row.last().let { (_, x, width) -> x + width }
    val hanging = row.filter { (char) -> char in "gjpqy," }.map { (char, x, width) ->
        // Of a p, only the stem goes down.
        Rect(x, foot, x + if (char == 'p') size * 0.3f else width, foot + size * 0.177f)
    }
    return listOf(Rect(row[0].second, foot - size * 0.722f, end, foot + size * 0.012f)) + hanging
}

/** Sets [text] letter by letter in lines at most [room] pixels wide, and [balance]d ones if asked to. */
internal fun TextMeasurer.letters(text: String, style: TextStyle, room: Float, balance: Boolean): LooseLetters {
    val size = with(measure("n", style).layoutInput.density) { style.fontSize.toPx() }
    val plain = style.copy(letterSpacing = 0.em)
    val tracking = style.letterSpacing.value * size
    val sets = text.toSet().associateWith { measure(it.toString(), plain, softWrap = false) }
    fun wide(signs: String) = measure(signs, plain, softWrap = false).getLineRight(0)
    val widths = text.map { char ->
        // A space alone counts as nothing at the end of a line, so it is measured between two letters.
        val set = sets.getValue(char)
        tracking + if (char == ' ') wide("n n") - 2 * wide("n") else set.getLineRight(0)
    }
    val ends = widths.runningReduce(Float::plus)
    val words = Regex("[^ ]+").findAll(text).map { it.range }.toList()
    val starts = words.map { ends[it.first] - widths[it.first] }
    val stops = words.map { ends[it.last] }
    val breaks = listOf(0) + if (balance) balancedBreaks(starts, stops, room, size) else filledBreaks(starts, stops, room, size)
    val letters = words.flatMapIndexed { i, word ->
        val line = breaks.indexOfLast { it <= i }
        val from = starts[breaks[line]]
        word.map { LooseLetter(text[it], sets.getValue(text[it]), ends[it] - widths[it] - from, starts[i] - from, widths[it], line) }
    }
    val lines = breaks.indices.map { line -> letters.last { it.line == line }.let { it.x + it.width } }
    return LooseLetters(letters, lines, style.lineHeight.value * size, size)
}

/**
 * The chapter's title, which proves itself when it is pressed: the same little hop twice, first with dropped frames. For a
 * visitor who asked for less motion it is only a heading.
 */
@Composable
internal fun HoppingTitle(text: String, letters: LooseLetters, room: Float, modifier: Modifier = Modifier) {
    val color = LocalGround.current.ink
    val quirks = LocalQuirks.current
    val scope = rememberCoroutineScope()
    val hop = remember(quirks) { TitleHop(quirks) }
    HeadingKey(text, letters.width, letters.height, modifier, onClick = { scope.launch { hop.play() } }) {
        drawHop(letters, color, hop.at, room * density)
    }
}

/** Two hops of the title: one at [Few] pictures a second, a rest, and one at whatever this browser can do. */
@Stable
private class TitleHop(private val quirks: Quirks) {
    /** How far through a hop it is, 0 to 1; null at rest. Only drawing reads it. */
    var at by mutableStateOf<Float?>(null)
        private set
    private var playing = false

    suspend fun play() {
        if (playing) return
        playing = true
        try {
            quirks.say(FramesCopy.slow(Few))
            var time = 0f
            var last = withFrameNanos { it }
            var first = 0L
            var shown = 0
            while (time < Long * 2 + Rest) {
                val now = withFrameNanos { it }
                time += minOf(0.05f, (now - last) / 1e9f) / quirks.scale
                last = now
                val smooth = (time - Long - Rest) / Long
                at = when {
                    time < Long -> (floor(time * Few) + 0.5f) / (Long * Few)
                    smooth in 0f..1f -> smooth
                    else -> null
                }
                if (smooth < 0f) continue
                // The first one only starts the clock.
                if (first == 0L) first = now else shown++
            }
            quirks.say(FramesCopy.smooth(Few, (shown / ((last - first) / 1e9)).roundToInt()), millis = 4200)
        } finally {
            at = null
            playing = false
        }
    }

    private companion object {
        const val Few = 5
        const val Long = 1.15f
        const val Rest = 0.35f
    }
}

/**
 * How far through its hop a letter is that starts at [x], in a word that starts at [word], when [at] of all of it is over. A word
 * further on in its line waits longer than its place says: "pixels" hops last, and nearly as one.
 */
internal fun hopOf(x: Float, word: Float, room: Float, at: Float): Float =
    ((at * 1.6f - ((x + word) / room + 0.06f).coerceAtMost(1f)) / 0.6f).coerceIn(0f, 1f)

/** The letters in the middle of a wave from left to right, [at] so much of it, over a heading with [room] pixels. */
private fun DrawScope.drawHop(letters: LooseLetters, color: Color, at: Float?, room: Float) = letters.all.forEach { letter ->
    val place = Offset(letter.x, letters.top(letter))
    val through = if (at == null) 0f else hopOf(letter.x, letter.word, room, at)
    if (through <= 0f || through >= 1f) {
        drawText(letter.set, color, place)
    } else {
        val up = sin(through * PI.toFloat())
        val lean = sin(through * PI.toFloat() * 2)
        val pivot = Offset(letter.x + letter.width / 2, letters.pitch * (letter.line + 0.8f))
        withTransform({
            translate(0f, -0.3f * up * letters.size)
            rotate(-7f * lean, pivot)
            scale(1f - 0.1f * lean, 1f + 0.16f * lean, pivot)
        }) { drawText(letter.set, color, place) }
    }
}

/**
 * A heading of moulded keys. They go down under the pointer, the nearest most; pressed, a wave runs out from there; and with the
 * keyboard on it, it can be typed on. [onTouch] is for a finger's press.
 */
@Composable
internal fun SoftKeys(text: String, letters: LooseLetters, modifier: Modifier = Modifier, onTouch: () -> Unit) {
    val quirks = LocalQuirks.current
    val scope = rememberCoroutineScope()
    val keys = remember(letters, scope, quirks) { SoftKeyBed(letters, scope, quirks) }
    val touched by rememberUpdatedState(onTouch)
    val reduced = LocalReducedMotion.current
    val play = Modifier
        .onPreviewKeyEvent { event ->
            // Pressed with the keyboard, the wave starts at the first letter.
            if (event.key in listOf(Key.Enter, Key.NumPadEnter, Key.Spacebar)) keys.press(null, finger = false)
            event.typed()?.let(keys::type)
            false
        }
        .pointerInput(keys) {
            awaitPointerEventScope {
                while (true) {
                    // Before the button, which takes the press.
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull() ?: continue
                    val finger = change.type == PointerType.Touch
                    when (event.type) {
                        PointerEventType.Press -> {
                            keys.press(change.position, finger)
                            keys.under(change.position)
                        }
                        PointerEventType.Move, PointerEventType.Enter ->
                            if (!finger || change.pressed) keys.under(change.position)
                        PointerEventType.Release -> if (finger) keys.under(null)
                        PointerEventType.Exit -> keys.under(null)
                    }
                    if (finger && change.isConsumed) keys.under(null)
                }
            }
        }
    HeadingKey(
        text, letters.width, letters.height, if (reduced) modifier else modifier.then(play),
        onClick = {
            if (keys.byFinger) touched()
            keys.wave()
        },
    ) { drawKeys(letters, keys, sides = !reduced) }
}

/** The letter an event types, for one without Ctrl, Alt or Meta. */
private fun KeyEvent.typed(): Char? {
    if (type != KeyEventType.KeyDown || isCtrlPressed || isAltPressed || isMetaPressed) return null
    return utf16CodePoint.toChar().takeIf { it.isLetter() }?.lowercaseChar()
}

/** How far down each letter is, 0 to 1 and a little past both. They are springs, and only move while something pushes them. */
@Stable
private class SoftKeyBed(private val letters: LooseLetters, private val scope: CoroutineScope, private val quirks: Quirks) {
    private val count = letters.all.size
    private val down = FloatArray(count)
    private val speed = FloatArray(count)
    private val under = FloatArray(count)

    /** Seconds each is still held for, after so many seconds to go. */
    private val held = FloatArray(count)
    private val due = FloatArray(count) { -1f }
    private var moving = false

    /** Counts what has been moved, so that drawing knows. */
    private var step by mutableIntStateOf(0)

    /** Where the last press was; null for one with the keyboard. */
    private var pressed: Offset? = null
    var byFinger = false
        private set

    fun down(letter: Int): Float = step.let { down[letter].coerceIn(-0.55f, 1.12f) }

    private fun middle(letter: LooseLetter) = Offset(letter.x + letter.width / 2, letters.pitch * (letter.line + 0.5f))

    fun press(at: Offset?, finger: Boolean) {
        pressed = at
        byFinger = finger
    }

    /** The pointer is over [at], or gone. */
    fun under(at: Offset?) {
        letters.all.forEachIndexed { i, letter ->
            under[i] = if (at == null) 0f else {
                val far = (at - middle(letter)) / letters.size
                (1.25f - hypot(far.x, far.y * 0.8f) * 1.35f).coerceIn(0f, 1f)
            }
        }
        run()
    }

    fun wave() {
        val from = pressed ?: middle(letters.all[0])
        letters.all.forEachIndexed { i, letter -> due[i] = (middle(letter) - from).getDistance() / letters.size * 0.055f }
        run()
    }

    fun type(char: Char) {
        letters.all.forEachIndexed { i, letter -> if (letter.char.lowercaseChar() == char) held[i] = 0.14f }
        run()
    }

    private fun run() {
        if (moving) return
        moving = true
        scope.launch {
            try {
                var last = withFrameNanos { it }
                do {
                    val now = withFrameNanos { it }
                    val more = move(minOf(0.05f, (now - last) / 1e9f) / quirks.scale)
                    last = now
                    step++
                } while (more)
            } finally {
                moving = false
            }
        }
    }

    private fun move(time: Float): Boolean {
        var more = false
        for (i in 0 until count) {
            if (due[i] >= 0f) {
                due[i] -= time
                if (due[i] < 0f) held[i] = 0.09f
                more = true
            }
            if (held[i] > 0f) held[i] -= time
            val goal = if (held[i] > 0f) 1f else under[i]
            repeat(Slices) {
                speed[i] += ((goal - down[i]) * Stiffness - speed[i] * Damping) * time / Slices
                down[i] += speed[i] * time / Slices
            }
            if (abs(down[i] - goal) + abs(speed[i]) > 0.004f || held[i] > 0f) {
                more = true
            } else {
                down[i] = goal
                speed[i] = 0f
            }
        }
        return more
    }

    private companion object {
        const val Stiffness = 420f
        const val Damping = 13f
        const val Slices = 6
    }
}

/** Each letter on ten layers of its own side, as deep as it still stands up. */
private fun DrawScope.drawKeys(letters: LooseLetters, keys: SoftKeyBed, sides: Boolean) {
    fun top(i: Int, letter: LooseLetter) = letters.top(letter) + keys.down(i) * 0.082f * letters.size
    if (sides) {
        letters.all.forEachIndexed { i, letter ->
            val layer = (1 - keys.down(i)) * 0.0082f * letters.size
            for (n in 10 downTo 1) drawText(letter.set, KeySide, Offset(letter.x, top(i, letter) + layer * n))
        }
    }
    letters.all.forEachIndexed { i, letter -> drawText(letter.set, Toy.Sky, Offset(letter.x, top(i, letter))) }
}

private val KeySide = Color(0xFF7497B9)

/**
 * A heading [width] by [height] pixels that [draw]s itself, with one button in it that has its name. If not [pressable], it is
 * only a heading.
 */
@Composable
internal fun HeadingKey(
    text: String,
    width: Float,
    height: Float,
    modifier: Modifier,
    onClick: () -> Unit,
    pressable: Boolean = !LocalReducedMotion.current,
    draw: DrawScope.() -> Unit,
) {
    val place = LocalReadersPlace.current
    val box = with(LocalDensity.current) { modifier.size(width.toDp(), height.toDp()) }
    if (!pressable) {
        val words = Modifier.semantics {
            this.text = AnnotatedString(text)
            heading()
        }
        return Spacer(box.then(words).outlined(words = true).seenBy(place, text).knownHeading(text).drawBehind(draw))
    }
    val source = remember { MutableInteractionSource() }
    Box(box.semantics { heading() }.outlined(words = true).seenBy(place, text).knownHeading(text)) {
        Spacer(
            Modifier
                .fillMaxSize()
                .wideRing(source)
                .pointerHoverIcon(PointerIcon.Hand)
                .swipeIsNoTap()
                .clickable(source, indication = null, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = text }
                .drawBehind(draw),
        )
    }
}

/** The ring of the keyboard around big letters: further out than around a key, so it doesn't cut the ones that hang low. */
@Composable
private fun Modifier.wideRing(source: MutableInteractionSource): Modifier {
    val focused by source.collectIsFocusedAsState()
    if (!focused || LocalInputModeManager.current.inputMode != InputMode.Keyboard) return this
    val color = LocalGround.current.ink
    return drawWithContent {
        drawContent()
        val out = 13.5.dp.toPx()
        val around = Size(size.width + out * 2, size.height + out * 2)
        drawRoundRect(color, Offset(-out, -out), around, CornerRadius(24.dp.toPx()), Stroke(3.dp.toPx()))
    }
}
