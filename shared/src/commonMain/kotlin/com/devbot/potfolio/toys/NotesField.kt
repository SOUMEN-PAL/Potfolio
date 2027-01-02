package com.devbot.potfolio.toys

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.content.NotesCopy

/**
 * The visitor's own page: a field whose words the machine types. Beside the machine it takes the place of the articles; under it,
 * it is a card that lies over the pile of paper, so the sheet stays in view above it.
 */
@Composable
internal fun NotesOwnPage(desk: NotesDeskState, sizes: NotesDeskSizes, field: FocusRequester, modifier: Modifier) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    val label = type.h2.copy(ground.ink, sizes.say.sp)
    val side = lit(CardSide, Night.KeySide)
    val edge = lit(CardLine, Color(0xFF2C2D31))
    val sheet = lit(Toy.White, Color(0xFF17181A))
    val card = if (sizes.wide) {
        Modifier
    } else {
        Modifier
            .drawBehind {
                val corner = 28.dp.toPx()
                val line = 2.dp.toPx()
                drawRoundRect(side, Offset(0f, 8.dp.toPx()), size, CornerRadius(corner))
                drawRoundRect(edge, Offset(-line, -line), Size(size.width + line * 2, size.height + line * 2), CornerRadius(corner + line))
                drawRoundRect(sheet, cornerRadius = CornerRadius(corner))
            }
            // The machine is behind it, and must not get what is meant for the card.
            .pointerHoverIcon(PointerIcon.Default)
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(20.dp)
    }
    Column(modifier.semantics { contentDescription = NotesCopy.OwnPage }.then(card), Arrangement.spacedBy(NotesOwnGap.dp)) {
        ToyText(NotesCopy.Say, label, Modifier.pointerInput(field) { detectTapGestures { field.requestFocus() } }.clearAndSetSemantics { })
        PageField(desk, sizes, field)
        ToyText(NotesCopy.StaysHere, type.body.copy(ground.soft))
        Sharing(gap = 12f, grow = sizes.narrow, Modifier.padding(top = 4.dp, bottom = 6.dp)) {
            val sides = if (sizes.narrow) 12.dp else 22.dp
            ToyKey(NotesCopy.TearOut, desk::tear, plastic = NotesOrange, sides = sides)
            ToyKey(NotesCopy.Back, desk::back, plastic = NotesBlue, sides = sides)
        }
    }
}

private val CardLine = Color(0xFFD9DBDF)
private val CardSide = Color(0xFFC9CAC8)
private val Placeholder = Color(0xFF6A6E75)

/** Keys in a row, [gap] apart. If they are to [grow], they share what is left of its width. */
@Composable
private fun Sharing(gap: Float, grow: Boolean, modifier: Modifier, keys: @Composable () -> Unit) =
    Layout(keys, modifier.fillMaxWidth()) { measurables, constraints ->
        val natural = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val free = constraints.maxWidth - natural.sum() - px(gap) * (natural.size - 1)
        val more = if (grow && free > 0) free / natural.size else 0
        val placed = measurables.mapIndexed { i, key -> key.measure(Constraints.fixedWidth(natural[i] + more)) }
        layout(constraints.maxWidth, placed.maxOf { it.height }) {
            var x = 0
            for (key in placed) {
                key.place(x, 0)
                x += key.width + px(gap)
            }
        }
    }

private val Marked = TextSelectionColors(handleColor = Toy.Persimmon, backgroundColor = Toy.Persimmon.copy(alpha = 0.3f))

/**
 * Keeps the element of the page that the browser types into in step with the field: a letter that the field wouldn't [take] doesn't get
 * there either. What has got there all the same is replaced by the field's [text], with what is marked from [start] to [end]. Returns
 * what ends that.
 */
internal expect fun notesInStep(take: (String) -> Boolean, text: () -> String, start: () -> Int, end: () -> Int): () -> Unit

/** The field. It owns the words; the sheet in the machine follows it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PageField(desk: NotesDeskState, sizes: NotesDeskSizes, field: FocusRequester) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    val quirks = LocalQuirks.current
    val measurer = rememberTextMeasurer()
    val paper = remember(measurer, type) { NotesPaper(measurer, type.h2) }
    SideEffect { desk.holds = paper::holds }
    val limit = remember(paper, quirks) { NotesOnPaper(paper::holds) { quirks.say(NotesCopy.EndOfPaper) } }
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    if (focused) {
        DisposableEffect(desk, limit) {
            val words = desk.text
            val lines = keepNewLine { newLineFrom(words.text, words.selection) }
            val step = notesInStep(limit::takes, { words.text.toString() }, { words.selection.min }, { words.selection.max })
            onDispose {
                lines()
                step()
            }
        }
    }
    val style = type.body.copy(
        ground.ink, sizes.letter.sp, FontWeight.Bold, lineHeight = 1.2.em, letterSpacing = (-0.012).em,
        fontFeatureSettings = "liga 0, clig 0",
    )
    val shade = lit(ShadeInField, Color(0xFF08090A))
    val hint = lit(Placeholder, Night.Faint)
    val lines = 4
    val height = sizes.letter * 1.2f * lines
    val inside = if (sizes.wide) Modifier.padding(20.dp, 18.dp, 20.dp, 20.dp) else Modifier.padding(16.dp, 14.dp, 16.dp, 16.dp)
    // Beside the machine, its words line up with the label's.
    val out = if (sizes.wide) Modifier.requiredWidth((sizes.own + 20f).dp).offset(x = (-10).dp) else Modifier.fillMaxWidth()
    val keys = Modifier.fieldKeys()
    CompositionLocalProvider(LocalTextSelectionColors provides Marked, LocalBringIntoViewSpec provides InAField) {
        BasicTextField(
            desk.text,
            out
                .focusRequester(field)
                .semantics { contentDescription = NotesCopy.Say }
                .then(keys),
            inputTransformation = limit,
            textStyle = style,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, autoCorrectEnabled = false),
            lineLimits = TextFieldLineLimits.MultiLine(lines, lines),
            interactionSource = source,
            cursorBrush = SolidColor(Toy.Persimmon),
            decorator = { words ->
                Box(
                    Modifier
                        .drawBehind {
                            val corner = CornerRadius(24.dp.toPx())
                            drawRoundRect(shade, cornerRadius = corner)
                            // Its shade is one flat step, under the top edge.
                            val step = 5.dp.toPx()
                            drawRoundRect(ground.card, Offset(0f, step), Size(size.width, size.height - step), corner)
                            if (!focused) return@drawBehind
                            val ring = 4.5.dp.toPx()
                            drawRoundRect(
                                ground.ink,
                                Offset(-ring, -ring),
                                Size(size.width + ring * 2, size.height + ring * 2),
                                CornerRadius(24.dp.toPx() + ring),
                                Stroke(3.dp.toPx()),
                            )
                        }
                        .then(inside)
                        .height(height.dp),
                ) {
                    if (desk.text.text.isEmpty()) {
                        BasicText(NotesCopy.TypeHere, Modifier.clearAndSetSemantics { }, style.copy(hint), softWrap = false)
                    }
                    words()
                }
            },
        )
    }
}

/** 9 % ink on the field's own grey. */
private val ShadeInField = Color(0xFFDCDDDF)
