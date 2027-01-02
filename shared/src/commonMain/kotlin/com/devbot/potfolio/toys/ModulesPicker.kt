package com.devbot.potfolio.toys

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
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
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.devbot.potfolio.content.ModulesCopy
import com.devbot.potfolio.content.ModulesLayer
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/*
 * The two fields of the game. A browser's own list would have to lie over Compose's canvas, follow the page and hand the
 * keyboard back and forth, so the page has one of its own: as good with the keyboard, and with a thumb.
 */

/** Which of the two lists is open, and where it and its field are. */
@Stable
internal class ModulesPicking {
    var open by mutableStateOf<ModulesState.End?>(null)
        private set
    private var field: LayoutCoordinates? = null
    private var list: LayoutCoordinates? = null

    fun toggle(end: ModulesState.End) {
        open = end.takeIf { it != open }
    }

    fun close() {
        open = null
    }

    fun placed(field: LayoutCoordinates? = this.field, list: LayoutCoordinates? = this.list) {
        this.field = field
        this.list = list
    }

    /** Whether something at [point] in the window is neither on the list nor on its field. */
    fun beside(point: Offset): Boolean =
        open != null && listOfNotNull(field, list).none { it.isAttached && point in it.boundsInWindow() }
}

/** Closes the open list when anything else inside this is pressed. */
internal fun Modifier.closing(picking: ModulesPicking): Modifier {
    var here: LayoutCoordinates? = null
    return onPlaced { here = it }.pointerInput(picking) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val at = here?.takeIf { it.isAttached } ?: continue
                if (event.type != PointerEventType.Press) continue
                if (picking.beside(at.localToWindow(event.changes.first().position))) picking.close()
            }
        }
    }
}

/**
 * A field with one of the app's modules in it, [value]. Pressed, it opens the list of them all, layer by layer, below it or
 * above, where there is more room. It is [wide], and its list may be wider: then it goes on to the side the other field is on.
 */
@Composable
internal fun ModulesField(
    end: ModulesState.End,
    value: String,
    layers: List<ModulesLayer>,
    picking: ModulesPicking,
    wide: Float,
    onPick: (String) -> Unit,
) {
    val type = LocalToyType.current
    val label = if (end == ModulesState.End.From) ModulesCopy.From else ModulesCopy.To
    val open = picking.open == end
    val source = remember { MutableInteractionSource() }
    val focus = remember { FocusRequester() }
    var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val height = LocalToyMetrics.current.height

    fun done() {
        picking.close()
        focus.requestFocus()
    }
    Column(Modifier.zIndex(if (open) 1f else 0f)) {
        val words = type.body.copy(fontSize = 15.sp, lineHeight = 1.5.em, fontWeight = FontWeight.Bold)
        // Part of the field for those who can't see it.
        BasicText(label, Modifier.padding(start = 2.dp, bottom = 4.dp).clearAndSetSemantics {}, words, softWrap = false)
        Layout(
            content = {
                Row(
                    Modifier
                        .semantics { contentDescription = ModulesCopy.field(label, value) }
                        .onPlaced {
                            place = it
                            if (open) picking.placed(field = it)
                        }
                        .onPreviewKeyEvent { event ->
                            // As in a browser, an arrow opens it too.
                            val arrow = event.key == Key.DirectionDown || event.key == Key.DirectionUp
                            if (arrow && event.type == KeyEventType.KeyDown && !open) picking.toggle(end)
                            arrow
                        }
                        .focusRequester(focus)
                        .press(source, { picking.toggle(end) }, role = Role.Button)
                        .focusRing(source, corner = 14.dp)
                        .modulesPart(lit(Color.White, Night.Key), 14.dp, light = Toy.Ink.copy(alpha = lit(0.14f, 0.4f)), top = 2.dp)
                        .height(50.dp)
                        .padding(start = 14.dp, end = 13.dp),
                    Arrangement.spacedBy(8.dp),
                    Alignment.CenterVertically,
                ) {
                    val inside = type.key.copy(fontWeight = FontWeight.SemiBold)
                    val name = Modifier.weight(1f).raised().clearAndSetSemantics {}
                    BasicText(value, name, inside, softWrap = false, overflow = TextOverflow.Ellipsis)
                    Chevron(up = open)
                }
                if (open) {
                    ModulesOptions(label, value, layers, Modifier.onPlaced { picking.placed(list = it) }, ::done) {
                        onPick(it)
                        done()
                    }
                }
            },
        ) { measurables, _ ->
            val field = measurables[0].measure(Constraints.fixed(px(wide), px(50f)))
            val top = place?.takeIf { it.isAttached }?.boundsInWindow()?.top ?: 0f
            val room = ModulesListRoom(inDp(top.roundToInt()), height)
            val wider = px(maxOf(wide, LeastWide))
            val list = measurables.getOrNull(1)?.measure(Constraints(wider, wider, maxHeight = px(room.tallest)))
            layout(field.width, field.height) {
                field.place(0, 0)
                val x = if (end == ModulesState.End.From) 0 else field.width - (list?.width ?: 0)
                list?.place(x, px(room.top(inDp(list.height))))
            }
        }
    }
}

private const val LeastWide = 224f

/**
 * Where the list of a field [top] dp down a window of [height] goes, between the page's bar and the window's foot: under the
 * field, above it where there is more room, or over it, as a phone held sideways has too little on either side.
 */
internal class ModulesListRoom(private val top: Float, private val height: Float) {
    private val above = top - Bar - 12f
    private val below = height - top - Field - 24f
    private val over = maxOf(above, below) < 200f
    private val under = below >= minOf(MostTall, above)

    val tallest = (if (over) height - Bar - Foot else if (under) below else above).coerceIn(120f, MostTall)

    /** The list's top, from the field's, when it is [tall]. */
    fun top(tall: Float): Float = when {
        over -> (Field / 2 - tall / 2).coerceAtMost(height - Foot - tall - top).coerceAtLeast(Bar - top)
        under -> Field + 8f
        else -> -tall - 12f
    }

    companion object {
        const val Bar = 76f
        const val Foot = 14f
        const val Field = 50f
        private const val MostTall = 420f
    }
}

/** An arrow head at the field's end, which points at its list. */
@Composable
private fun Chevron(up: Boolean) {
    val ink = lit(Toy.Ink, Night.Moon)
    Spacer(
        Modifier.size(12.dp, 8.dp).drawBehind {
            val way = if (up) floatArrayOf(6.5f, 2f) else floatArrayOf(1.5f, 6f)
            val path = Path().apply {
                moveTo(1.5.dp.toPx(), way[0].dp.toPx())
                lineTo(6.dp.toPx(), way[1].dp.toPx())
                lineTo(10.5.dp.toPx(), way[0].dp.toPx())
            }
            drawPath(path, ink, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        },
    )
}

/**
 * All the modules, those of one layer after another. The keyboard goes to the one that is [chosen], moves with the arrows,
 * Home and End, and with the first letters of a name, as in a browser's list.
 */
@Composable
private fun ModulesOptions(
    label: String,
    chosen: String,
    layers: List<ModulesLayer>,
    modifier: Modifier,
    onClose: () -> Unit,
    onPick: (String) -> Unit,
) {
    val type = LocalToyType.current
    val names = remember(layers) { layers.flatMap { it.modules } }
    val focus = remember(names) { names.associateWith { FocusRequester() } }
    var at by remember { mutableStateOf(chosen) }
    // Compose still counts the click that opened the list as the last input when an arrow is pressed.
    var keyed by remember { mutableStateOf(false) }
    val typed = remember { ModulesTyped() }
    val scroll = rememberScrollState()
    var middle by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(Unit) {
        // It opens with the chosen one in its middle, so there is something to see on either side of that.
        val y = snapshotFlow { middle }.filterNotNull().first()
        scroll.scrollTo((y - scroll.viewportSize / 2).roundToInt())
        focus[chosen]?.requestFocus()
    }

    fun go(to: Int) {
        keyed = true
        at = names[to.coerceIn(names.indices)]
        focus.getValue(at).requestFocus()
    }

    fun key(event: KeyEvent): Boolean {
        // With one of these held down it is the browser's.
        if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return false
        val now = names.indexOf(at)
        val act: () -> Unit = when (event.key) {
            Key.DirectionDown -> ({ go(now + 1) })
            Key.DirectionUp -> ({ go(now - 1) })
            Key.PageDown -> ({ go(now + 6) })
            Key.PageUp -> ({ go(now - 6) })
            Key.MoveHome -> ({ go(0) })
            Key.MoveEnd -> ({ go(names.lastIndex) })
            Key.Escape, Key.Tab -> onClose
            Key.Enter, Key.NumPadEnter, Key.Spacebar -> ({ onPick(at) })
            else -> {
                val letter = event.utf16CodePoint.takeIf { it > 32 }?.toChar() ?: return false
                ({ typed.find(letter, names, now)?.let(::go) })
            }
        }
        if (event.type == KeyEventType.KeyDown) act()
        return true
    }
    val round = 18.dp
    val shape = RoundedCornerShape(round)
    Box(modifier.onPreviewKeyEvent(::key).nestedScroll(StaysInside)) {
        // Its shadow has a layer of its own, which is kept while the list scrolls.
        val soft = Shadow(34.dp, Toy.Ink.copy(alpha = 0.3f), offset = DpOffset(0.dp, 16.dp))
        Spacer(Modifier.matchParentSize().graphicsLayer().dropShadow(shape, soft))
        Column(
            Modifier
                .moulded(Plastic.White.lit(), round) { 0f }
                .clip(shape)
                .semantics {
                    contentDescription = label
                    collectionInfo = CollectionInfo(names.size, 1)
                }
                .verticalScroll(scroll)
                .padding(6.dp),
        ) {
            for (layer in layers) {
                val (cap, on) = modulesPaint(layer.n)
                Row(
                    Modifier.padding(start = 6.dp, top = 8.dp, bottom = 3.dp).clearAndSetSemantics {
                        heading()
                        text = AnnotatedString(layer.title)
                    },
                    Arrangement.spacedBy(8.dp),
                    Alignment.CenterVertically,
                ) {
                    ModulesChip(layer.level, cap, on)
                    BasicText(layer.name, style = type.key.copy(color = lit(Toy.Slate, Night.Faint), fontSize = 15.sp), softWrap = false)
                }
                for (name in layer.modules) {
                    val on = name == chosen
                    val placed = if (on) Modifier.onPlaced { middle = it.boundsInParent().center.y } else Modifier
                    ModulesOption(name, on, keyed && name == at, placed.focusRequester(focus.getValue(name))) { onPick(name) }
                }
            }
        }
    }
}

/** One module: [on] if the field has it now, [reached] if keys have gone to it. */
@Composable
private fun ModulesOption(name: String, on: Boolean, reached: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    // A finger that only scrolls the list leaves the focus where it came down: that is no place to show.
    val tabbed = source.collectIsFocusedAsState().value && LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val focused = reached || tabbed
    val chosen = lit(Toy.Ink, LocalGround.current.lamp)
    val mark = lit(Toy.Butter, Toy.Ink)
    val near = lit(Toy.Pale, Night.KeyOnSheet)
    Box(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .pointerHoverIcon(PointerIcon.Hand)
            .drawBehind {
                val cap = if (on) chosen else if (hovered || focused) near else return@drawBehind
                drawRoundRect(cap, cornerRadius = CornerRadius(12.dp.toPx()))
                // The keyboard's place shows on the chosen one too.
                if (on && focused) drawCircle(mark, 4.dp.toPx(), Offset(size.width - 16.dp.toPx(), size.height / 2))
            }
            .picked(on)
            .swipeIsNoTap()
            .clickable(source, indication = null, role = Role.RadioButton, onClick = onPick)
            .padding(horizontal = 12.dp),
        Alignment.CenterStart,
    ) {
        val style = LocalToyType.current.key.copy(color = if (on) lit(Toy.White, Toy.Ink) else lit(Toy.Ink, Night.Moon), fontWeight = FontWeight.SemiBold)
        BasicText(name, Modifier.raised(), style, softWrap = false)
    }
}

/** A list that is at its end keeps the wheel to itself, or the page would go on under it. */
private val StaysInside = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = available
}

/** What has been typed in the last second, to find a module by. */
internal class ModulesTyped(private val now: () -> Long = { kotlin.time.Clock.System.now().toEpochMilliseconds() }) {
    private var word = ""
    private var last = 0L

    /** The one of [names] to go to from [from]: the same letter again goes on to the next one that starts with it. */
    fun find(letter: Char, names: List<String>, from: Int): Int? {
        val time = now()
        val small = letter.lowercaseChar()
        word = if (time - last > 1000) "$small" else word + small
        last = time
        val same = word.all { it == word[0] }
        val start = if (same) from + 1 else from
        val sought = if (same) "$small" else word
        return names.indices.map { (start + it) % names.size }.firstOrNull { names[it].startsWith(sought, ignoreCase = true) }
    }
}
