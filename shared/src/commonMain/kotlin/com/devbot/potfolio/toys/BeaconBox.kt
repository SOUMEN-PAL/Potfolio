package com.devbot.potfolio.toys

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.content.BeaconCopy
import com.devbot.potfolio.content.BeaconMessageKind
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage

/** What the chapter's scene is called on the stage. */
internal val BeaconScene = ToySection.Beacon.id

/** The message in the control box, and how the last one is doing. Nothing of it leaves the page. */
@Stable
internal class BeaconState(private val stage: Stage) {
    /** What the dot beside the status is for. */
    enum class Light { Off, Busy, Done, Gull }

    val title = TextFieldState(BeaconMessageKind.Push.title)
    val message = TextFieldState(BeaconMessageKind.Push.message)
    var kind by mutableStateOf(BeaconMessageKind.Push)
        private set

    /** What there is to say, once there is more than where the kind goes. */
    private var said by mutableStateOf<String?>(null)
    var light by mutableStateOf(Light.Off)
        private set
    val status: String get() = said ?: kind.aim

    /** A press from before the scene was there. */
    private var early = false

    /** The visitor has changed the words. Even if they put them back, they are theirs, and stay for good. */
    private var typed = false

    /** Picks the [next] kind, with something to say in it unless the visitor has typed. */
    fun pick(next: BeaconMessageKind) {
        if (next == kind) return
        if (!typed) {
            title.setTextAndPlaceCursorAtEnd(next.title)
            message.setTextAndPlaceCursorAtEnd(next.message)
        }
        kind = next
        tell()
        // One that is on its way arrives as what it was sent as.
        if (light != Light.Busy) {
            said = null
            light = Light.Off
        }
    }

    fun typed() {
        typed = true
    }

    /** The key goes down, and the page says so at once: what the scene does with it can be out of view. */
    fun send() {
        said = BeaconCopy.Sending
        light = Light.Busy
        if (stage.status(BeaconScene) == SceneStatus.Ready) {
            tell()
            stage.set(BeaconScene, "send", "go")
        } else {
            early = true
        }
    }

    fun sceneIsThere() {
        if (early) stage.set(BeaconScene, "send", "go")
        early = false
    }

    /** Tells the scene what it would send, as it also sends by itself and when its tower is pressed. */
    fun tell() {
        stage.set(BeaconScene, "kind", kind.id)
        stage.set(BeaconScene, "title", title.text.trim().toString().ifEmpty { BeaconCopy.Untitled })
        stage.set(BeaconScene, "message", message.text.trim().toString())
    }

    /** Has the scene start anew too. It would remember the last message longer than this does. */
    fun forget() = stage.set(BeaconScene, "last", "")

    fun report(name: String, value: String) {
        if (name != "said") return
        when (value.substringBefore(',')) {
            "sending" -> say(BeaconCopy.Sending, Light.Busy)
            "delivered" -> say(BeaconMessageKind.of(value.substringAfter(',')).arrived, Light.Done)
            "staying" -> say(BeaconCopy.Staying, Light.Gull)
            "unmoved" -> say(BeaconCopy.Unmoved, Light.Gull)
        }
    }

    private fun say(what: String, with: Light) {
        said = what
        light = with
    }
}

/** The control box the lighthouse is wired to: a message to write, three kinds of it, and the key that sends it. */
@Composable
internal fun BeaconControlBox(box: BeaconState, sizes: BeaconSizes, modifier: Modifier, onSend: () -> Unit) {
    // Where the box is wide and low, what it says about the words is under them.
    val across = sizes.stacked && !sizes.narrow
    val cap = lit(Toy.White, LocalGround.current.card)
    val side = lit(Color(0xFFD9A21A), Night.KeySide)
    Box(
        modifier
            .semantics { contentDescription = BeaconCopy.Box }
            .drawBehind {
                val corner = CornerRadius(28.dp.toPx())
                drawRoundRect(side, Offset(0f, 11.dp.toPx()), size, corner)
                drawRoundRect(cap, cornerRadius = corner)
            }
            // The scene is behind it, and must not get what is meant for the box.
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(
                start = if (sizes.narrow || sizes.low) 12.dp else 14.dp,
                end = if (sizes.narrow || sizes.low) 12.dp else 14.dp,
                top = if (sizes.narrow || sizes.low) 12.dp else 14.dp,
                bottom = if (sizes.low) 9.dp else if (sizes.narrow) 10.dp else 12.dp,
            ),
    ) {
        if (across) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Fields(box, sizes, onSend)
                    StaysHere(Modifier.padding(top = 14.dp, start = 14.dp))
                }
                Column(Modifier.weight(1f)) { Controls(box, sizes, onSend) }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(if (sizes.narrow) 10.dp else if (sizes.low) 9.dp else 12.dp)) {
                Fields(box, sizes, onSend)
                Column {
                    Controls(box, sizes, onSend)
                    StaysHere(Modifier.padding(start = 24.dp))
                }
            }
        }
    }
}

@Composable
private fun StaysHere(modifier: Modifier) =
    ToyText(BeaconCopy.StaysHere, LocalToyType.current.small.copy(color = LocalGround.current.soft), modifier)

@Composable
private fun Fields(box: BeaconState, sizes: BeaconSizes, onSend: () -> Unit) {
    val tall = if (sizes.narrow) 62f else if (sizes.lowest) 58f else if (sizes.low) 66f else if (sizes.stacked) 84f else 68f
    val short = if (sizes.narrow || sizes.low) 44f else 48f
    Column(verticalArrangement = Arrangement.spacedBy(if (sizes.narrow) 7.dp else 8.dp)) {
        Field(BeaconCopy.Title, box.title, most = 48, lines = 1, short, sizes, box::typed, onSend)
        val lines = if (sizes.stacked && !sizes.narrow) 3 else 2
        Field(BeaconCopy.Message, box.message, most = 110, lines, tall, sizes, box::typed)
    }
}

private val FieldPlastic = Color(0xFFF0EEE6)
private val FieldInk = Color(0xFF5A5648)
private val FieldByNight = Color(0xFF15110D)

/**
 * How far the words in a field scroll to show the cursor: only as far as they must. The page's own rule keeps clear of its
 * nav.
 */
@OptIn(ExperimentalFoundationApi::class)
internal val InAField = object : BringIntoViewSpec {}

/**
 * Lets the visitor go on writing on a new line at the end of the field with the keyboard on it: a browser would go back to
 * the line before. [from] says where what the next Backspace takes away starts if the cursor is on such a line, and else -1.
 * What this gives back ends it.
 */
internal expect fun keepNewLine(from: () -> Int): () -> Unit

/** For [keepNewLine]. */
internal fun newLineFrom(text: CharSequence, selection: TextRange): Int =
    if (text.endsWith('\n') && selection.max == text.length) minOf(selection.min, text.length - 1) else -1

/**
 * For a field: Tab leaves it, as in any form, where one with more than one line would type it. And the page knows that somebody is
 * typing (see BelowNav), so this goes where the page's own [LocalBringIntoViewSpec] holds.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.fieldKeys(): Modifier {
    val page = LocalFocusManager.current
    val input = LocalInputModeManager.current
    val view = LocalBringIntoViewSpec.current as? BelowNav
    val field = remember { Any() }
    // The next field may say that it has the focus before this one says that it lost it.
    return onFocusChanged { if (it.hasFocus) view?.typing = field else if (view?.typing === field) view.typing = null }.onPreviewKeyEvent { event ->
        if (event.key != Key.Tab) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown) {
            // As Tab does everywhere else. Without it, what it lands on would show no ring.
            input.requestInputMode(InputMode.Keyboard)
            page.moveFocus(if (event.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
        }
        true
    }
        // What the field has no use for, such as the arrows at its ends, isn't for the page to scroll with either.
        .onKeyEvent { it.key != Key.Escape }
}

/** A field with its name in it. Enter sends a title ([onEnter]), and starts a new line in a message. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Field(
    name: String,
    state: TextFieldState,
    most: Int,
    lines: Int,
    height: Float,
    sizes: BeaconSizes,
    onTyped: () -> Unit,
    onEnter: (() -> Unit)? = null,
) {
    val type = LocalToyType.current
    val focus = remember { FocusRequester() }
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val style = type.body.copy(
        fontSize = if (sizes.narrow) 16.sp else 17.sp,
        lineHeight = 1.3.em,
        fontWeight = FontWeight.Medium,
    )
    val plastic = lit(FieldPlastic, FieldByNight)
    val ink = LocalGround.current.ink
    val limit = remember(most) { BeaconAtMost(most, onTyped) }
    if (lines > 1 && focused) {
        DisposableEffect(state) {
            val end = keepNewLine { newLineFrom(state.text, state.selection) }
            onDispose(end)
        }
    }
    val above = ((if (lines == 1) height else if (sizes.low || sizes.narrow) 44f else 48f) - 22.1f) / 2
    Row(
        Modifier
            .fillMaxWidth()
            .height(height.dp)
            .drawBehind {
                val corner = 16.dp.toPx()
                drawRoundRect(plastic, cornerRadius = CornerRadius(corner))
                if (!focused) return@drawBehind
                val out = 2.5.dp.toPx()
                drawRoundRect(
                    ink,
                    Offset(-out, -out),
                    Size(size.width + out * 2, size.height + out * 2),
                    CornerRadius(corner + out),
                    Stroke(3.dp.toPx()),
                )
            }
            .sunk(corner = 16.dp, blur = 4.dp, Color(0xFF3C2800).copy(alpha = 0.16f))
            .fieldKeys(),
    ) {
        val label = type.small.copy(color = lit(FieldInk, Night.Faint), fontWeight = FontWeight.Bold, lineHeight = 1.466.em)
        Box(
            Modifier
                .width(86.dp)
                .height(height.dp)
                .pointerHoverIcon(PointerIcon.Text)
                .pointerInput(focus) { detectTapGestures { focus.requestFocus() } }
                .clearAndSetSemantics { }
                .padding(start = if (sizes.narrow) 13.dp else 14.dp, top = above.dp),
        ) {
            BasicText(name, style = label, softWrap = false)
        }
        CompositionLocalProvider(LocalTextSelectionColors provides Selected, LocalBringIntoViewSpec provides InAField) {
            BasicTextField(
                state,
                Modifier
                    .weight(1f)
                    .padding(end = 14.dp)
                    .focusRequester(focus)
                    .semantics { contentDescription = name },
                inputTransformation = limit,
                textStyle = style,
                keyboardOptions = KeyboardOptions(imeAction = if (onEnter == null) ImeAction.Default else ImeAction.Send),
                onKeyboardAction = onEnter?.let { enter -> KeyboardActionHandler { enter() } },
                lineLimits = if (lines == 1) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(lines, lines),
                interactionSource = source,
                cursorBrush = SolidColor(ink),
                decorator = { field ->
                    Box(Modifier.height(height.dp).padding(top = above.dp)) {
                        // At rest, words that go on out of sight end in a "…".
                        Box(Modifier.alpha(if (focused) 1f else 0f)) { field() }
                        if (!focused) {
                            BasicText(
                                state.text.toString(),
                                Modifier.clearAndSetSemantics { },
                                style,
                                overflow = TextOverflow.Ellipsis,
                                maxLines = lines,
                            )
                        }
                    }
                },
            )
        }
    }
}

private val Selected = TextSelectionColors(handleColor = Toy.Cobalt, backgroundColor = Toy.Cobalt.copy(alpha = 0.28f))

/** Lets no more than [most] letters in. What is typed or pasted is cut off where the field is full, as a browser does. */
@OptIn(ExperimentalFoundationApi::class)
internal class BeaconAtMost(private val most: Int, private val onTyped: () -> Unit) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val over = length - most
        if (over > 0) {
            val added = if (changes.changeCount == 1) changes.getRange(0) else null
            if (added != null && added.length > over) delete(added.max - over, added.max) else revertAllChanges()
        }
        if (changes.changeCount > 0) onTyped()
    }
}

@Composable
private fun Controls(box: BeaconState, sizes: BeaconSizes, onSend: () -> Unit) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    Column {
        Kinds(box, sizes)
        Spacer(Modifier.height(if (sizes.narrow || sizes.low) 9.dp else 12.dp))
        ToyKey(
            BeaconCopy.Send,
            onSend,
            Modifier.fillMaxWidth(),
            Plastic(Toy.Persimmon, Toy.Ink),
            type.h2.copy(fontSize = if (sizes.narrow) 23.sp else 25.sp, lineHeight = 1.2.em, letterSpacing = (-0.01).em),
            minHeight = if (sizes.narrow) 54.dp else if (sizes.low) 56.dp else 62.dp,
            corner = 19.dp,
        )
        Spacer(Modifier.height(if (sizes.narrow) 13.dp else if (sizes.low) 14.dp else 17.dp))
        val light = animateColorAsState(
            when (box.light) {
                BeaconState.Light.Off -> lit(KeyPutty, Night.KeyOnSheet)
                BeaconState.Light.Busy -> Toy.Butter
                BeaconState.Light.Done -> Color(0xFF1FA463)
                BeaconState.Light.Gull -> Toy.Persimmon
            },
            timed(200),
        )
        ToyText(
            box.status,
            type.small.copy(color = ground.ink, fontWeight = FontWeight.Bold),
            Modifier
                .semantics { liveRegion = LiveRegionMode.Polite }
                .drawBehind { drawCircle(light.value, 5.5.dp.toPx(), Offset(9.5.dp.toPx(), 11.8.dp.toPx())) }
                .padding(start = 24.dp),
        )
    }
}

private val KeyPutty = Color(0xFFC9C6BA)

/**
 * The three kinds, as keys in a tray of which one is always down. They are one stop for the keyboard: its arrows pick
 * another.
 */
@Composable
private fun Kinds(box: BeaconState, sizes: BeaconSizes) {
    val rim = if (sizes.narrow) 5.dp else 6.dp
    val focus = remember { BeaconMessageKind.entries.map { FocusRequester() } }
    val input = LocalInputModeManager.current
    val tray = lit(Color(0xFFE4E1D6), FieldByNight)
    Layout(
        content = {
            for (kind in BeaconMessageKind.entries) KindKey(box, kind, sizes, focus[kind.ordinal])
        },
        Modifier
            .fillMaxWidth()
            .selectableGroup()
            .semantics { contentDescription = BeaconCopy.Kinds }
            .onKeyEvent { event ->
                val by = when (event.key) {
                    Key.DirectionLeft, Key.DirectionUp -> -1
                    Key.DirectionRight, Key.DirectionDown -> 1
                    else -> return@onKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) {
                    val next = BeaconMessageKind.entries[(box.kind.ordinal + by).mod(BeaconMessageKind.entries.size)]
                    // After a click it shows no ring yet.
                    input.requestInputMode(InputMode.Keyboard)
                    box.pick(next)
                    focus[next.ordinal].requestFocus()
                }
                true
            }
            .drawBehind { drawRoundRect(tray, cornerRadius = CornerRadius(19.dp.toPx())) }
            .padding(start = rim, end = rim, top = rim, bottom = rim + 5.dp),
    ) { keys, constraints ->
        val gap = rim.toPx()
        val room = constraints.maxWidth - gap * (keys.size - 1)
        val wide = beaconShares(
            keys.map { it.maxIntrinsicWidth(Constraints.Infinity).toFloat() },
            keys.map { it.minIntrinsicWidth(Constraints.Infinity).toFloat() },
            room,
        )
        val tall = keys.mapIndexed { i, key -> key.minIntrinsicHeight(wide[i].toInt()) }.max()
        val placed = keys.mapIndexed { i, key -> key.measure(Constraints.fixed(wide[i].toInt(), tall)) }
        layout(constraints.maxWidth, tall) {
            placed.forEachIndexed { i, key -> key.place((wide.take(i).sum() + gap * i).toInt(), 0) }
        }
    }
}

@Composable
private fun KindKey(box: BeaconState, kind: BeaconMessageKind, sizes: BeaconSizes, focus: FocusRequester) {
    val on = box.kind == kind
    val source = remember { MutableInteractionSource() }
    val plastic = if (on) Plastic(Toy.Ink, Toy.White, Color.Black) else Plastic(Toy.White, Toy.Ink, KeyPutty)
    val made = if (!LocalNight.current) plastic else (if (on) Plastic.Ink else Plastic.White).lit()
    val cap = animateColorAsState(made.cap, timed(120))
    val words = animateColorAsState(made.on, timed(120))
    val down = animateFloatAsState(if (on) 4f else 0f, timed(160, Pop))
    Box(
        Modifier
            .focusRequester(focus)
            .focusProperties { canFocus = box.kind == kind }
            .pointerHoverIcon(PointerIcon.Hand)
            .swipeIsNoTap()
            .selectable(on, source, indication = null, role = Role.RadioButton) {
                box.pick(kind)
                // It can have the keyboard only from now on, and not yet when it was pressed.
                focus.requestFocus()
            }
            .picked(on)
            .graphicsLayer { translationY = down.value.dp.toPx() }
            .focusRing(source, corner = 13.dp, color = Toy.Cobalt)
            .drawBehind {
                val corner = CornerRadius(13.dp.toPx())
                val side = (5f - down.value).coerceAtLeast(1f)
                drawRoundRect(made.side, Offset(0f, side.dp.toPx()), size, corner)
                drawRoundRect(cap.value, cornerRadius = corner)
            }
            .height(44.dp)
            .padding(horizontal = if (sizes.narrow) 6.dp else 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            kind.label,
            Modifier.raised(),
            LocalToyType.current.key.copy(
                fontSize = if (sizes.narrow) 14.sp else 15.sp,
                lineHeight = 1.1.em,
                textAlign = TextAlign.Center,
            ),
            color = { words.value },
        )
    }
}
