package com.devbot.potfolio.toys

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.delete
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/*
 * The sheet of paper a visitor may write on. The typewriter breaks their lines by the same rules (compose() in scenes/notes.js),
 * but where the paper ends has to be known here, before a letter is taken.
 */

/** As many letters and lines as a sheet has room for. */
internal const val NotesPaperLetters = 90
internal const val NotesPaperLines = 9

/** How large the letters are on a sheet, and how wide a line may be. */
private const val PaperLetter = 82f
private const val PaperRoom = 666f

/** Breaks [text] into lines at most [room] wide. A word too long for any line is broken where the line is full. */
internal fun notesPaperLines(text: String, room: Float, width: (String) -> Float): List<String> = text.split('\n').flatMap { paragraph ->
    val lines = mutableListOf<String>()
    var line = ""
    for (part in Words.findAll(paragraph)) {
        var word = part.value
        if (width((line + word).trimEnd()) <= room) {
            line += word
            continue
        }
        if (line.isNotEmpty()) lines += line
        while (width(word.trimEnd()) > room) {
            var fits = word.length - 1
            while (fits > 1 && width(word.take(fits)) > room) fits--
            // Not through the middle of an emoji.
            if (fits > 1 && word[fits - 1].isHighSurrogate()) fits--
            lines += word.take(fits)
            word = word.drop(fits)
        }
        line = word
    }
    lines + line
}

private val Words = Regex("\\S+\\s?|\\s")

/** Knows whether what a visitor writes fits on their sheet, whose letters are in [style]. */
internal class NotesPaper(private val measurer: TextMeasurer, style: TextStyle) {
    private val style = style.copy(fontSize = PaperLetter.sp, letterSpacing = (-0.02).em, fontFeatureSettings = "liga 0, clig 0")
    private val known = mutableMapOf<String, Float>()

    fun holds(text: String): Boolean = text.length <= NotesPaperLetters && notesPaperLines(text, PaperRoom, ::width).size <= NotesPaperLines

    private fun width(line: String): Float = known.getOrPut(line) {
        val set = measurer.measure(line, style, softWrap = false)
        set.getHorizontalPosition(line.length, usePrimaryDirection = true) / set.layoutInput.density.run { 1.sp.toPx() }
    }
}

/**
 * Takes only what [holds] says there is room for on the paper. A letter too many is not taken, and the cursor stays where it is.
 * Of something pasted, as much as fits is; [onEnd] says that it wasn't all.
 */
@OptIn(ExperimentalFoundationApi::class)
internal class NotesOnPaper(private val holds: (String) -> Boolean, private val onEnd: () -> Unit) : InputTransformation {
    /** Whether [text] is what the field may hold after one more letter. */
    fun takes(text: String): Boolean {
        val fits = holds(text)
        // A browser says nothing of letters over the limit.
        if (!fits && text.length <= NotesPaperLetters) onEnd()
        return fits
    }

    override fun TextFieldBuffer.transformInput() {
        val over = length - NotesPaperLetters
        if (over > 0 && !shorten(over)) return revertAllChanges()
        if (holds(asCharSequence().toString())) return
        while (shorten(1)) if (holds(asCharSequence().toString())) return onEnd()
        revertAllChanges()
        onEnd()
    }

    /** Takes [letters] off the end of what has been put in, if that leaves some of it. */
    private fun TextFieldBuffer.shorten(letters: Int): Boolean {
        val put = put() ?: return false
        val half = put.max - letters > 0 && put.max - letters < length && asCharSequence()[put.max - letters].isLowSurrogate()
        val off = letters + if (half) 1 else 0
        if (put.length <= off) return false
        delete(put.max - off, put.max)
        return true
    }

    /**
     * What has been put in before the cursor. The list of changes doesn't say: for one letter in the middle of the text, Chrome can
     * replace all that comes after it too, by the same again. Null if what comes after the cursor is not as it was.
     */
    private fun TextFieldBuffer.put(): TextRange? {
        val was = originalText
        val now = asCharSequence()
        val end = selection.max
        val after = now.length - end
        if (after > was.length || was.takeLast(after).toString() != now.takeLast(after).toString()) return null
        var start = 0
        while (start < end && start < was.length - after && was[start] == now[start]) start++
        return TextRange(start, end)
    }
}
