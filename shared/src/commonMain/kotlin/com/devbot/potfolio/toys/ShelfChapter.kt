package com.devbot.potfolio.toys

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.ShelfCopy
import com.devbot.potfolio.content.ShelfItem
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.WordsBehind
import com.devbot.potfolio.stage.knownHeading
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private val Scene = ToySection.Shelf.id

/**
 * Eleven side projects on a conveyor counter. Whichever is on the turntable has its name, its words and its keys on the
 * counter's front, or below it in a narrow window. Then the receipt for the lot, which is also the list to pick from.
 */
@Composable
internal fun ShelfChapter(page: ToyPageState, portfolio: Portfolio) {
    val m = LocalToyMetrics.current
    val items = remember(portfolio) { ShelfCopy.items(portfolio) }
    val shelf = remember(page.stage, items) { ShelfState(page.stage, items) }
    val sizes = remember(m) { ShelfSizes(m) }
    val receipt = remember(m, sizes) { ReceiptSizes(m, sizes.gap) }
    ToyChapter(page, ToySection.Shelf) {
        Column(Modifier.fillMaxWidth().padding(bottom = m.fluid(64f, 6.4f, 104f).dp + m.lap)) {
            if (page.stage.status(Scene) == SceneStatus.Off) {
                PlainShelf(items, sizes)
                Box(Modifier.fillMaxWidth()) {
                    Wrap(Modifier.padding(top = receipt.top.dp)) { MoreCard(ShelfCopy.repositories(portfolio), receipt) }
                }
            } else {
                Shelf(page, shelf, sizes)
                Box(Modifier.fillMaxWidth()) {
                    Wrap(Modifier.padding(top = receipt.top.dp)) { ReceiptPart(page, portfolio, shelf, receipt) }
                }
            }
        }
    }
}

/** What is on the turntable and which of its screens each project shows, as the scene tells it. */
@Stable
internal class ShelfState(private val stage: Stage, val items: List<ShelfItem>) {
    /** The project in front. */
    var front by mutableIntStateOf(Start)
        private set

    /** The screen each project shows, 0 being its first. */
    var shots by mutableStateOf(items.map { 0 })
        private set

    /** Every project that was in front so far. */
    var seen by mutableStateOf(setOf(Start))
        private set

    /** The project whose ticket lies still in the scene, for the page to write its words on; -1 while it turns. */
    var lying by mutableIntStateOf(-1)
        private set

    /** Where each project stands, and the two arrows in the ramp, in dp in the window onto the scene. */
    var phones by mutableStateOf(emptyList<Rect>())
        private set
    var pads by mutableStateOf(emptyList<Rect>())
        private set

    /** What is to be read out, and how many times something was. */
    var line by mutableStateOf("")
        private set
    var said by mutableIntStateOf(0)
        private set

    val item: ShelfItem get() = items[front]

    /** Where the keyboard stands on the belt. */
    val belt = FocusRequester()

    private val told = Told(stage, Scene)
    private val ready get() = stage.status(Scene) == SceneStatus.Ready

    /** What the scene last said is in front of it. */
    private var there = Start

    init {
        told.set("heading", ShelfCopy.Title)
        told.set("projects", items.joinToString("\n") { "${it.key},${it.screens},${it.name}" })
        remind()
    }

    /** What the scene starts with when it is built, for the first time or again. */
    private fun remind() = told.set("start", "$front;${shots.joinToString(",")}")

    private fun bring(i: Int) {
        front = i
        seen = seen + i
        remind()
    }

    /**
     * Has the scene do what one of the page's keys says: "next", "back", "screen", "again", or [go] to one. The first three
     * work before the scene is there.
     */
    fun press(key: String) {
        if (ready) return stage.set(Scene, "press", key)
        when (key) {
            "next" -> bring((front + 1) % items.size)
            "back" -> bring((front + items.lastIndex) % items.size)
            "screen" -> if (item.screens > 0) {
                shots = shots.mapIndexed { i, shot -> if (i == front) (shot + 1) % item.screens else shot }
                remind()
            }
        }
    }

    /** Brings project [i] to the front, the short way round. */
    fun go(i: Int) = if (ready) stage.set(Scene, "press", "go,$i") else bring(i)

    /** The scene may have been built with what was in front before. */
    fun sceneIsThere() {
        if (there != front) go(front)
    }

    /** Has the shelf start anew. The stage would remember it longer than this does. */
    fun forget() = stage.set(Scene, "kept", "")

    fun report(name: String, value: String) {
        when (name) {
            "chosen" -> {
                there = value.toIntOrNull()?.takeIf { it in items.indices } ?: return
                if (ready) bring(there)
            }
            "shots" -> {
                val told = value.split(',').mapNotNull { it.toIntOrNull() }
                if (!ready || told.size != items.size) return
                shots = told
                remind()
            }
            "flat" -> {
                lying = value.toIntOrNull() ?: -1
                // From now on the page writes them, and the scene leaves them out.
                told.set("plain", lying.toFloat())
            }
            "phones" -> phones = rects(value)
            "pads" -> pads = rects(value)
            "news" -> {
                line = ShelfCopy.spoken(value, item, shots[front]) ?: return
                said++
            }
        }
    }

    companion object {
        /** Veggito. */
        const val Start = 5
    }
}

/** The heading, the counter behind and below it, and what goes with the project in front. */
@Composable
private fun Shelf(page: ToyPageState, shelf: ShelfState, sizes: ShelfSizes) {
    val stage = page.stage
    val type = LocalToyType.current
    val ground = LocalGround.current
    val quirks = LocalQuirks.current
    val status = stage.status(Scene)
    val told = remember(stage) { Told(stage, Scene) }
    LaunchedEffect(shelf, status) { if (status == SceneStatus.Ready) shelf.sceneIsThere() }
    // Should the page ever be put up anew, it starts from the beginning, and so must the shelf.
    DisposableEffect(shelf) { onDispose(shelf::forget) }

    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val heading = type.h2.copy(color = ground.ink, fontSize = sizes.title.sp, lineHeight = ShelfSizes.TitleLine.em)
    val lines = remember(measurer, heading, sizes, density) {
        measurer.lines(ShelfCopy.Title, heading, sizes.room * density.density, balance = false).lines.size
    }
    val ticket = if (sizes.signs) rememberTicket(shelf.item, sizes) else null
    Layout(
        content = {
            SceneWindow(
                stage,
                Scene,
                Modifier.wheels { stage.set(Scene, "wheel", it) },
                onEvent = { name, value ->
                    shelf.report(name, value)
                    if (name == "news") ShelfCopy.toast(value)?.let(quirks::say)
                },
            ) {
                val at = Modifier.padding(start = sizes.left.dp, top = sizes.titleTop.dp)
                if (sizes.signs) {
                    WordsBehind(stage, Scene, "title", ShelfCopy.Title, heading, at.outlined(words = true))
                } else {
                    ToyText(ShelfCopy.Title, heading, at, heading = true, room = sizes.room)
                }
                Belt(shelf, sizes, sizes.titleEnd(lines))
                HiddenPip(page, ToySection.Shelf)
            }
            if (ticket != null) {
                SignName(shelf.item, sizes, plain = status != SceneStatus.Ready)
                Ticket(shelf.item, ticket, shown = { status != SceneStatus.Ready || shelf.lying == shelf.front })
                Keys(shelf, sizes)
            } else {
                Keys(shelf, sizes)
                ItemWords(shelf.item, shelf.items, sizes)
            }
            Spoken(shelf)
        },
        Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val window = measurables[0].measure(sizes.window.fixed(this))
        val rest = measurables.drop(1)
        if (ticket != null) {
            val name = rest[0].measure(sizes.name.fixed(this))
            val paper = rest[1].measure(sizes.ticket.fixed(this))
            val keys = sizes.keys.mapIndexed { i, at -> rest[2 + i].measure(at.fixed(this)) }
            val spoken = rest.last().measure(Constraints())
            layout(constraints.maxWidth, px(sizes.window.bottom)) {
                put(window, Offset.Zero)
                put(name, sizes.name.topLeft)
                put(paper, sizes.ticket.topLeft)
                keys.forEachIndexed { i, key -> put(key, sizes.keys[i].topLeft) }
                put(spoken, sizes.name.topLeft)
                told.set("name", places(listOf(sizes.name)))
                // Where the page has put it, which is on whole pixels.
                val at = Offset(inDp(px(sizes.ticket.left)), inDp(px(sizes.ticket.top)))
                told.set("ticket", places(listOf(Rect(at, Size(inDp(paper.width), inDp(paper.height))))))
                told.set("print", ticket.print(shelf.front))
                told.set("title", sizes.titleEnd(lines))
                told.set("stand", sizes.stand)
            }
        } else {
            val keys = sizes.keys.mapIndexed { i, at -> rest[i].measure(at.fixed(this)) }
            val item = rest[keys.size].measure(wide(sizes.room))
            val spoken = rest.last().measure(Constraints())
            layout(constraints.maxWidth, px(sizes.itemTop) + item.height) {
                put(window, Offset.Zero)
                keys.forEachIndexed { i, key -> put(key, sizes.keys[i].topLeft) }
                put(item, Offset(sizes.left, sizes.itemTop))
                put(spoken, Offset(sizes.left, sizes.itemTop))
                told.set("name", "")
                told.set("ticket", "")
                told.set("print", "")
                told.set("title", sizes.titleEnd(lines))
                told.set("stand", sizes.stand)
            }
        }
    }
}

/** Hands over how far a wheel or a trackpad goes sideways, in dp. Up and down stays the page's. */
private fun Modifier.wheels(onSideways: (Float) -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type != PointerEventType.Scroll) continue
            val by = event.changes.first().scrollDelta
            if (abs(by.x) <= abs(by.y)) continue
            event.changes.forEach { it.consume() }
            onSideways(by.x)
        }
    }
}

/**
 * The way along the shelf for the keyboard and for screen readers. All of it lies over the scene, which gets the pointer itself.
 * The keyboard stops at the one in front, and moves the belt from there. Its ring stays below the heading, which ends at [under].
 */
@Composable
private fun BoxScope.Belt(shelf: ShelfState, sizes: ShelfSizes, under: Float) {
    // It stays where the ones in front stand while the belt runs, and isn't told of the way there.
    var place by remember { mutableStateOf(Rect.Zero) }
    val now = remember(shelf.phones) { shelf.phones.getOrNull(shelf.front) }
    if (now != null && !now.isEmpty) place = now.copy(top = maxOf(now.top, under + 9f))
    Box(Modifier.matchParentSize().semantics { contentDescription = ShelfCopy.Belt }) {
        if (place.isEmpty) return@Box
        SceneKey(
            shelf.item.name,
            corner = 30.dp,
            onPress = { shelf.press("screen") },
            // Where it is comes first, or screen readers would find it in the window's corner.
            Modifier
                .placed { place }
                .focusRequester(shelf.belt)
                .oneOfThem(on = true)
                .onKeyEvent { event ->
                    val act: () -> Unit = when (event.key) {
                        Key.DirectionLeft -> ({ shelf.press("back") })
                        Key.DirectionRight -> ({ shelf.press("next") })
                        Key.MoveHome -> ({ shelf.go(0) })
                        Key.MoveEnd -> ({ shelf.go(shelf.items.lastIndex) })
                        else -> return@onKeyEvent false
                    }
                    if (event.type == KeyEventType.KeyDown) act()
                    true
                },
        )
        shelf.items.forEachIndexed { i, item ->
            val at = shelf.phones.getOrNull(i)
            if (i == shelf.front || at == null || at.isEmpty) return@forEachIndexed
            key(i) { Other(item.name, { shelf.go(i) }, Modifier.placed { at }) }
        }
        if (sizes.signs && shelf.pads.size == 2) {
            SceneKey(ShelfCopy.Previous, corner = 28.dp, { shelf.press("back") }, Modifier.placed { shelf.pads[0] })
            SceneKey(ShelfCopy.Next, corner = 28.dp, { shelf.press("next") }, Modifier.placed { shelf.pads[1] })
        }
    }
}

/** One project of the eleven, of which one is [on] the turntable. */
private fun Modifier.oneOfThem(on: Boolean): Modifier = semantics { role = Role.RadioButton }.picked(on)

/** A project that waits its turn: to press for those who feel their way over the screen, and none of the keyboard's stops. */
@Composable
private fun Other(name: String, onPress: () -> Unit, modifier: Modifier) {
    Spacer(
        modifier.oneOfThem(on = false).semantics {
            contentDescription = name
            onClick {
                onPress()
                true
            }
        },
    )
}

/**
 * Reads out what has changed, once it has been quiet for a moment: running past five phones is one change. What happens a second
 * time is read out again, so it has to be another text for the browser: every other one ends with a space.
 */
@Composable
private fun Spoken(shelf: ShelfState) {
    var line by remember { mutableStateOf("") }
    LaunchedEffect(shelf.said) {
        delay(350)
        line = if (shelf.said % 2 == 0) shelf.line else shelf.line + "\u00A0"
    }
    Spacer(
        Modifier.size(1.dp).semantics {
            text = AnnotatedString(line)
            liveRegion = LiveRegionMode.Polite
        },
    )
}

/** The name of the project in front, which stands there in 3D letters. Until they are cut it is [plain] to see. */
@Composable
private fun SignName(item: ShelfItem, sizes: ShelfSizes, plain: Boolean) {
    val style = LocalToyType.current.h2
    val measurer = rememberTextMeasurer()
    val em = remember(measurer, item, style) { measurer.ems(item.name, style) }
    val size = minOf(88f, sizes.name.width * 0.99f / em)
    Box(Modifier.semantics { heading() }.knownHeading(item.name).wrapContentHeight()) {
        BasicText(
            item.name,
            style = style.copy(color = if (plain) LocalGround.current.ink else Color.Transparent, fontSize = size.sp),
            softWrap = false,
        )
    }
}

/** What is on the turntable's keys: the next screen, or a ticket from the one that has no screens, and the prop. */
@Composable
private fun Keys(shelf: ShelfState, sizes: ShelfSizes) {
    val item = shelf.item
    @Composable
    fun Cap(
        onPress: () -> Unit,
        plastic: Plastic,
        modifier: Modifier = Modifier,
        content: @Composable RowScope.(TextStyle) -> Unit,
    ) {
        val outline = modifier.outlined(corner = 16.dp)
        val sides = sizes.keySides.dp
        ToyKey(onPress, outline, plastic, minHeight = ShelfSizes.Key.dp, sides = sides, gap = sizes.keyGap.dp, content = content)
    }

    @Composable
    fun Screen() = Cap({ shelf.press("screen") }, YellowKey) { style ->
        BasicText(if (item.screens > 0) ShelfCopy.NextScreen else ShelfCopy.Print, Modifier.raised(), style, softWrap = false)
        if (item.screens > 0) {
            val count = ShelfCopy.count(item, shelf.shots[shelf.front])
            BasicText(count, Modifier.raised(), style.copy(fontWeight = FontWeight.Medium), softWrap = false)
        }
    }

    @Composable
    fun Again() = Cap({ shelf.press("again") }, Plastic.Ink) {
        BasicText(item.again, Modifier.raised(), it, softWrap = false)
    }

    @Composable
    fun Step(label: String, by: Int, key: String) =
        Cap({ shelf.press(key) }, Plastic.White, Modifier.semantics { contentDescription = label }) { Chevron(by, it.color) }

    if (!sizes.signs) Step(ShelfCopy.Previous, -1, "back")
    Screen()
    if (!sizes.signs) Step(ShelfCopy.Next, 1, "next")
    Again()
}

private val YellowKey = Plastic(Toy.Butter, Toy.Ink)

/** An arrow head that points left for -1 and right for 1. */
@Composable
private fun Chevron(way: Int, ink: Color) {
    Spacer(
        Modifier.size(22.dp).drawBehind {
            val u = size.width / 24f
            val path = Path().apply {
                moveTo((12f - 2.5f * way) * u, 5f * u)
                lineTo((12f + 4.5f * way) * u, 12f * u)
                lineTo((12f - 2.5f * way) * u, 19f * u)
            }
            drawPath(path, ink, style = Stroke(3.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        },
    )
}

/** The name, the small print and the words of the project in front, under the keys. They come up when it changes. */
@Composable
private fun ItemWords(item: ShelfItem, items: List<ShelfItem>, sizes: ShelfSizes) {
    val apart = rememberApart(items, sizes)
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(item) { first = false }
    // What is below goes up or down with the height of these words, but doesn't jump. In a window of another size it is there at
    // once, or the page couldn't put its reader back where they were (see ReadersPlace).
    val still = LocalReducedMotion.current
    val tall = remember(sizes) { Animatable(0f) }
    var goal by remember(sizes) { mutableIntStateOf(0) }
    LaunchedEffect(goal) {
        val to = goal.toFloat()
        if (still || tall.value == 0f) tall.snapTo(to) else tall.animateTo(to, tween(320, easing = Settle))
    }
    Box(
        Modifier.outlined().layout { measurable, constraints ->
            val words = measurable.measure(constraints)
            goal = words.height
            layout(words.width, if (tall.value == 0f) words.height else tall.value.roundToInt()) { words.place(0, 0) }
        },
    ) {
        key(item.key) {
            val fresh = remember { !first }
            ItemParts(item, apart, sizes, Modifier.comesUp(fresh, late = 0), Modifier.comesUp(fresh, late = 50))
        }
    }
}

private val Settle = CubicBezierEasing(0.3f, 1.2f, 0.5f, 1f)

/** Whether the links get a line of their own: for all or for none, or the words below would jump from one project to the next. */
@Composable
private fun rememberApart(items: List<ShelfItem>, sizes: ShelfSizes): Boolean {
    val measurer = rememberTextMeasurer()
    val type = LocalToyType.current
    return remember(measurer, type, items, sizes) { items.any { measurer.smallPrint(it, type) > sizes.nameWidth } }
}

/** One project in words: its name with the small print, and what it is, beside that or below. */
@Composable
private fun ItemParts(item: ShelfItem, apart: Boolean, sizes: ShelfSizes, name: Modifier = Modifier, words: Modifier = Modifier) {
    val type = LocalToyType.current
    val measurer = rememberTextMeasurer()
    Layout(
        content = {
            Column(name) {
                val style = type.h2.copy(lineHeight = 0.96.em)
                val em = remember(measurer, item, style) { measurer.ems(item.name, style) }
                ToyText(item.name, style.copy(fontSize = sizes.nameSize(em).sp), heading = true)
                SmallPrint(item, apart, Modifier.padding(top = 12.dp))
            }
            val style = type.body.copy(fontSize = sizes.words.sp, lineHeight = sizes.wordsLine.em)
            ToyText(item.words, style, words, maxCh = 44f)
        },
    ) { measurables, constraints ->
        val (left, right) = measurables.map { it.measure(wide(sizes.nameWidth)) }
        val below = if (sizes.across) 0 else left.height + px(14f)
        layout(constraints.maxWidth, maxOf(left.height, below + right.height)) {
            left.place(0, 0)
            right.place(px(sizes.wordsLeft), below)
        }
    }
}

/** The date, what it is made with, and the link: in a line, or the link [apart] in one of its own. */
@Composable
private fun SmallPrint(item: ShelfItem, apart: Boolean, modifier: Modifier) {
    val type = LocalToyType.current
    val style = type.body.copy(fontWeight = FontWeight.SemiBold)

    @Composable
    fun Facts() {
        BasicText(item.year, style = style, softWrap = false)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (tag in item.tags) Tag(tag) }
    }

    @Composable
    fun Link() {
        ShelfLink(ShelfCopy.link(item), item.url, style.copy(fontWeight = FontWeight.Bold), Modifier.heightIn(min = 44.dp))
    }
    if (apart) {
        Column(modifier, Arrangement.spacedBy(2.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Facts()
            }
            Link()
        }
    } else {
        Row(modifier, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Facts()
            Link()
        }
    }
}

@Composable
private fun Tag(text: String) {
    val ink = LocalGround.current.ink
    val style = LocalToyType.current.body.copy(fontSize = 14.sp, lineHeight = 1.5.em, fontWeight = FontWeight.SemiBold)
    Box(
        Modifier
            .drawBehind { drawRoundRect(ink.copy(alpha = 0.11f), cornerRadius = CornerRadius(size.height / 2)) }
            .defaultMinSize(minHeight = 30.dp)
            .padding(horizontal = 12.dp),
        Alignment.Center,
    ) {
        BasicText(text, Modifier.raised(), style, softWrap = false)
    }
}

/** Comes up from below as it fades in, [late] by so many milliseconds. */
@Composable
private fun Modifier.comesUp(fresh: Boolean, late: Int): Modifier {
    val still = LocalReducedMotion.current
    val shown = remember { Animatable(if (fresh && !still) 0f else 1f) }
    LaunchedEffect(shown) { shown.animateTo(1f, tween(420, late, ComeUp)) }
    return graphicsLayer {
        alpha = shown.value.coerceIn(0f, 1f)
        translationY = 16.dp.toPx() * (1f - shown.value)
    }
}

private val ComeUp = CubicBezierEasing(0.3f, 1.4f, 0.5f, 1f)

/** Without 3D: every project written out, the oldest first. */
@Composable
private fun PlainShelf(items: List<ShelfItem>, sizes: ShelfSizes) {
    val apart = rememberApart(items, sizes)
    Box(Modifier.fillMaxWidth()) {
        Wrap(Modifier.padding(top = sizes.titleTop.dp)) {
            val title = LocalToyType.current.h2.copy(fontSize = sizes.title.sp, lineHeight = ShelfSizes.TitleLine.em)
            ToyText(ShelfCopy.Title, title, Modifier.padding(bottom = 40.dp), heading = true, room = sizes.room)
            Column(verticalArrangement = Arrangement.spacedBy(40.dp)) {
                for (item in items) {
                    // Called what its row on the receipt is, so that a reader stays at it when the 3D goes away or comes back.
                    val spot = Modifier.seenBy(LocalReadersPlace.current, ShelfCopy.rowLinkLabel(item))
                    Box(spot) { ItemParts(item, apart, sizes) }
                }
            }
        }
    }
}
