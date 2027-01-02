package com.devbot.potfolio.toys

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.devbot.potfolio.content.BleShowcase
import com.devbot.potfolio.content.DesignNote
import com.devbot.potfolio.content.PairCopy
import com.devbot.potfolio.content.PairRule
import com.devbot.potfolio.content.PairStep
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.WordsBehind
import com.devbot.potfolio.stage.panelBehind

private val Scene = ToySection.Pair.id
private val NotesScene = "$Scene/notes"
private val RoadsScene = "$Scene/flows"
private const val FirstTag = "toy-pair-first"
private const val SceneTag = "toy-pair-scene"

/**
 * The second chapter: a toy charger on a first date with a phone, which the visitor pairs, sends
 * commands and cuts off; then the notes on how it works, each with a toy, and two roads with the
 * steps an installer and a customer take.
 */
@Composable
internal fun PairChapter(page: ToyPageState, portfolio: Portfolio) {
    val m = LocalToyMetrics.current
    ToyChapter(page, ToySection.Pair) {
        Column(Modifier.fillMaxWidth().padding(bottom = m.space + m.lap)) {
            FirstScreen(page, portfolio.ble)
            Box(Modifier.fillMaxWidth()) {
                Wrap {
                    Notes(page.stage, portfolio.ble)
                    Roads(page.stage, portfolio.ble)
                }
            }
        }
    }
}

/** What the phone and the charger are up to, as the scene tells it. */
@Stable
internal class PairState(private val stage: Stage) {
    enum class Link { Idle, Pairing, Ready, Broken }

    var link by mutableStateOf(Link.Idle)
        private set

    /** The one of the six steps they are at; -1 before the first. */
    var step by mutableIntStateOf(-1)
        private set
    var line by mutableStateOf(PairCopy.line("idle"))
        private set

    /** What the main key says. */
    val main: String
        get() = when (link) {
            Link.Idle -> PairCopy.Pair
            Link.Pairing -> PairCopy.Pairing
            Link.Ready -> PairCopy.Send
            Link.Broken -> PairCopy.Reconnecting
        }

    private var early = false

    /** Presses the scene's "main", "cut" or "again". The main key works before the scene is there: it is pressed once it is. */
    fun press(key: String) {
        if (stage.status(Scene) == SceneStatus.Ready) stage.set(Scene, "press", key) else early = key == "main"
    }

    fun sceneIsThere() {
        if (early) stage.set(Scene, "press", "main")
        early = false
    }

    /** Has them part. The stage would remember the link longer than this does. */
    fun forget() = stage.set(Scene, "linked", "")

    fun report(name: String, value: String) {
        when (name) {
            "state" -> link = Link.entries.firstOrNull { it.name.lowercase() == value } ?: Link.Idle
            "step" -> step = value.toIntOrNull() ?: -1
            "line" -> line = PairCopy.line(value)
        }
    }
}

private enum class FirstPart { Headline, Lead, Keys, Steps, Scene }

/** The headline, the two of them behind and beside the words, and what to play with them. */
@Composable
private fun FirstScreen(page: ToyPageState, ble: BleShowcase) {
    val stage = page.stage
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val ground = LocalGround.current
    val screen = LocalDensity.current
    val status = stage.status(Scene)
    val sizes = remember(m, status == SceneStatus.Off) { PairSizes(m, flat = status == SceneStatus.Off) }
    val pair = remember(stage) { PairState(stage) }
    val told = remember(stage) { Told(stage, Scene) }
    LaunchedEffect(pair, status) { if (status == SceneStatus.Ready) pair.sceneIsThere() }
    // Should the page ever be put up anew, it starts from the beginning, and so must they.
    DisposableEffect(pair) { onDispose(pair::forget) }

    val headline = type.h2.copy(color = ground.ink, fontSize = sizes.headline.sp)
    val measurer = rememberTextMeasurer()
    val title = remember(measurer, headline, sizes, screen) {
        val room = if (sizes.poster) minOf(sizes.headline * 11f, m.width - m.inset.value) else sizes.room
        measurer.lines(ble.title, headline, room * screen.density, balance = true)
    }
    ReadLast(FirstTag, last = SceneTag)
    Layout(
        content = {
            // Before the scene for the keyboard, and drawn over it. ReadLast makes it so for screen readers.
            val over = Modifier.zIndex(1f)
            if (sizes.poster) {
                val behind = over.layoutId(FirstPart.Headline).outlined(words = true)
                WordsBehind(stage, Scene, "headline", title.text, headline, behind)
            } else {
                ToyText(ble.title, headline, over.layoutId(FirstPart.Headline), heading = true, balance = true, room = sizes.room)
            }
            val lead = type.lead.copy(color = ground.ink, fontSize = sizes.lead.sp)
            ToyText(PairCopy.lead(ble), lead, over.layoutId(FirstPart.Lead), maxCh = 56f, room = sizes.leadWidth)
            if (!sizes.flat) Keys(pair, sizes, over.layoutId(FirstPart.Keys))
            Steps(remember(ble) { PairCopy.steps(ble) }, pair.step, sizes, over.layoutId(FirstPart.Steps))
            if (!sizes.flat) {
                val scene = Modifier.layoutId(FirstPart.Scene).testTag(SceneTag)
                SceneWindow(stage, Scene, scene, PairCopy.Scene, pair::report) { HiddenPip(page, ToySection.Pair) }
            }
        },
        Modifier.fillMaxWidth().testTag(FirstTag),
    ) { measurables, constraints ->
        val parts = measurables.associateBy { it.layoutId }
        val words = parts.getValue(FirstPart.Headline).measure(if (sizes.poster) Constraints() else wide(sizes.room))
        val lead = parts.getValue(FirstPart.Lead).measure(wide(sizes.leadWidth))
        val steps = parts.getValue(FirstPart.Steps).measure(wide(sizes.stepsWidth))
        val keys = parts[FirstPart.Keys]?.measure(wide(sizes.keysWidth))
        // Its real height, not the one rounded to pixels line by line.
        val line = sizes.headline * headline.lineHeight.value
        val at = sizes.first(line * title.lines.size, inDp(lead.height), inDp(steps.height), inDp(keys?.height ?: 0))
        val scene = parts[FirstPart.Scene]?.measure(at.scene.fixed(this))
        layout(constraints.maxWidth, px(at.height)) {
            put(words, at.headline)
            put(lead, at.lead)
            put(steps, at.steps)
            if (keys != null && at.keys != null) put(keys, at.keys)
            if (scene != null) put(scene, at.scene.topLeft)

            // The scene keeps clear of the headline, line by line.
            told.set("poster", if (sizes.poster) 1f else 0f)
            told.set("headline", lineEnds(at.headline - at.scene.topLeft, title.lines.map { inDp(it.size.width) }, line))
        }
    }
}

/** Where each line of a headline at [origin] ends, at its foot: "x,y" for lines so [wide], each [tall]. */
internal fun lineEnds(origin: Offset, wide: List<Float>, tall: Float): String =
    wide.mapIndexed { i, width -> fixed(origin.x + width, 1) + "," + fixed(origin.y + tall * (i + 1), 1) }.joinToString(" ")

/** What is going on, and the three keys: one that always takes it a step on, and two that only work once there is a link. */
@Composable
private fun Keys(pair: PairState, sizes: PairSizes, modifier: Modifier) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    val main = remember { FocusRequester() }
    val ready = pair.link == PairState.Link.Ready
    Column(modifier) {
        Box(Modifier.padding(bottom = 12.dp).heightIn(min = 45.dp), Alignment.BottomStart) {
            val line = type.key.copy(color = ground.ink, fontSize = 18.sp, lineHeight = 1.25.em)
            val spoken = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            ToyText(pair.line, line, spoken, balance = true, room = sizes.keysWidth)
        }
        Column(verticalArrangement = Arrangement.spacedBy(sizes.keyGap.dp)) {
            ToyKey(
                pair.main,
                { pair.press("main") },
                Modifier.fillMaxWidth().focusRequester(main),
                style = type.key.copy(fontSize = 22.sp),
                minHeight = sizes.mainKey.dp,
                corner = 22.dp,
                state = if (ready || pair.link == PairState.Link.Idle) KeyState.Up else KeyState.Busy,
            )
            val white = Plastic.White.lit()
            val cap by animateColorAsState(if (ready) white.cap else lit(SunkCap, ground.card), timed(200))
            val on by animateColorAsState(if (ready) white.on else ground.soft, timed(200))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for ((label, key) in listOf(PairCopy.Cut to "cut", PairCopy.StartOver to "again")) {
                    ToyKey(
                        label,
                        {
                            pair.press(key)
                            // Both sink back at once, so the keyboard goes to the one that is left.
                            main.requestFocus()
                        },
                        Modifier.weight(1f),
                        Plastic(cap, on, white.side),
                        sides = 8.dp,
                        state = if (ready) KeyState.Up else KeyState.Sunk,
                    )
                }
            }
        }
    }
}

private val SunkCap = Color(0xFFA9CDEE)

/** The six steps as six beads on a string. The one they are at, [now], is lit. */
@Composable
private fun Steps(steps: List<PairStep>, now: Int, sizes: PairSizes, modifier: Modifier) {
    val card = LocalGround.current.card
    Layout(
        content = {
            steps.forEachIndexed { i, step ->
                // The last step is where they stay, so it is done as soon as it is reached.
                val done = i < now || (i == now && i == steps.lastIndex)
                StepRow(step, done, now = i == now && !done, last = i == steps.lastIndex)
            }
        },
        modifier
            .semantics {
                contentDescription = PairCopy.StepsLabel
                // A list also isn't read out when a step of it is lit. The line over the keys says that already.
                collectionInfo = CollectionInfo(rowCount = steps.size, columnCount = 1)
            }
            .drawBehind { drawRoundRect(card, cornerRadius = CornerRadius(24.dp.toPx())) }
            .padding(sizes.cardEdge.dp),
    ) { measurables, constraints ->
        // Not a Column, which would round every row's height, and be some pixels out in the end.
        val rows = measurables.map { it.measure(Constraints.fixed(constraints.maxWidth, px(sizes.row))) }
        layout(constraints.maxWidth, px(sizes.row * rows.size)) {
            rows.forEachIndexed { i, row -> row.place(0, px(sizes.row * i)) }
        }
    }
}

@Composable
private fun StepRow(step: PairStep, done: Boolean, now: Boolean, last: Boolean) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    val now1 = lit(Toy.Ink, Night.KeyOnSheet)
    val row = animateColorAsState(if (now) now1 else now1.copy(alpha = 0f), timed(150))
    val name = animateColorAsState(if (now) Toy.White else ground.ink, timed(150))
    val about = animateColorAsState(if (now) Color(0xFFD5DAE2) else ground.soft, timed(150))
    val string = animateColorAsState(if (done) lit(Toy.Cobalt, ground.lamp) else lit(Color(0xFFC4D9ED), Night.Line), timed(300))
    val bead = animateColorAsState(if (done) lit(Toy.Cobalt, ground.lamp) else if (now) Toy.Butter else lit(Color(0xFF94B4D2), Color(0xFF41525F)), timed(150))
    val swell = animateFloatAsState(if (now) 1.35f else 1f, timed(400, Pop))
    Row(
        Modifier
            .clearAndSetSemantics { this.text = AnnotatedString(PairCopy.step(step, now, done)) }
            .drawBehind {
                // Down to the next bead, which the next row draws over its end.
                if (!last) drawRect(string.value, Offset(17.dp.toPx(), size.height / 2), Size(4.dp.toPx(), size.height))
                drawRoundRect(row.value, cornerRadius = CornerRadius(16.dp.toPx()))
            }
            .padding(horizontal = 12.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Spacer(
            Modifier
                .size(14.dp)
                .graphicsLayer {
                    scaleX = swell.value
                    scaleY = swell.value
                }
                .drawBehind { drawCircle(bead.value) }
                .innerShadow(CircleShape, Shadow(3.dp, Color.Black.copy(alpha = 0.16f), offset = DpOffset((-2).dp, (-2).dp))),
        )
        val line = type.body.copy(fontSize = 17.sp, lineHeight = 1.em)
        val bold = line.copy(fontWeight = FontWeight.Bold)
        BasicText(step.name, Modifier.width(100.3.dp), bold, color = { name.value }, softWrap = false)
        BasicText(step.about, style = line.copy(fontSize = 16.sp), color = { about.value }, softWrap = false)
    }
}

/** How the link was built: a statement and two rules, then five notes on their own cards, each with its toy on it. */
@Composable
private fun Notes(stage: Stage, ble: BleShowcase) {
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val flat = stage.status(NotesScene) == SceneStatus.Off
    val room = minOf(m.width, 1400f) - m.gutter.value * 2
    val sizes = remember(m, flat) { NotesSizes(m, flat, room) }
    val told = remember(stage) { Told(stage, NotesScene) }
    val rules = remember(ble) { PairCopy.rules(ble) }
    val notes = remember(ble) { PairCopy.notes(ble) }
    Layout(
        content = {
            for (i in notes.indices) Spacer(Modifier.panelBehind(stage, NotesScene, "note$i", sheetOf(noteColor(i)).ground, sizes.corner.dp))
            ToyText(
                PairCopy.once(ble),
                type.lead.copy(
                    fontSize = sizes.once.sp,
                    lineHeight = 1.07.em,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.024).em,
                ),
                balance = true,
                room = sizes.onceWidth,
            )
            Rules(rules, sizes)
            notes.forEachIndexed { i, note -> NoteWords(note, i, sizes) }
            if (!flat) SceneWindow(stage, NotesScene, Modifier.zIndex(-1f))
        },
    ) { measurables, constraints ->
        // In the order they are in above: the cards, the statement, the rules, the notes' words, the scene.
        val count = notes.size
        val once = measurables[count].measure(wide(sizes.onceWidth))
        val rule = measurables[count + 1].measure(wide(sizes.onceWidth))
        val words = List(count) { measurables[count + 2 + it].measure(wide(sizes.words[it])) }
        val at = sizes.place(inDp(once.height), inDp(rule.height), words.map { inDp(it.height) })
        val panels = List(count) { measurables[it].measure(at.cards[it].fixed(this)) }
        val gutter = m.gutter.value
        val view = Rect(-gutter, NotesSizes.Head, room + gutter, at.height + NotesSizes.Foot)
        val window = if (flat) null else measurables.last().measure(view.fixed(this))
        layout(constraints.maxWidth, px(at.height)) {
            panels.forEachIndexed { i, panel -> put(panel, at.cards[i].topLeft) }
            put(once, at.once)
            put(rule, at.rules)
            words.forEachIndexed { i, note -> put(note, at.words[i]) }
            if (window != null) put(window, view.topLeft)
            told.set("slots", places(at.toys.map { it.translate(-view.topLeft) }))
        }
    }
}

/** What a note's card is moulded from by day. */
private fun noteColor(note: Int): Color = when (note) {
    0 -> Toy.Ink
    1 -> Toy.Butter
    2 -> Toy.Cobalt
    3 -> Toy.White
    else -> chapterOf(ToySection.Pair).day.card
}

@Composable
private fun Rules(rules: List<PairRule>, sizes: NotesSizes) {
    val type = LocalToyType.current
    val room = if (sizes.rulesAcross) (sizes.onceWidth - 32f) / 2 else sizes.onceWidth
    @Composable
    fun Rule(rule: PairRule, modifier: Modifier = Modifier) = Column(modifier, Arrangement.spacedBy(6.dp)) {
        ToyText(rule.title, type.h3, heading = true, balance = true, room = room)
        ToyText(rule.body, type.body, maxCh = 44f, room = room)
    }
    if (sizes.rulesAcross) {
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) { for (rule in rules) Rule(rule, Modifier.weight(1f)) }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(22.dp)) { for (rule in rules) Rule(rule) }
    }
}

@Composable
private fun NoteWords(note: DesignNote, index: Int, sizes: NotesSizes) {
    val type = LocalToyType.current
    val ink = sheetOf(noteColor(index), if (index == 0 || index == 2) Toy.White else Toy.Ink).ink
    // Beside its toy, the fourth's words go right up to it.
    val end = if (sizes.wide && index == 3) 0f else sizes.edge
    val room = sizes.words[index] - sizes.edge - end
    Column(
        Modifier.padding(start = sizes.edge.dp, end = end.dp, top = sizes.edgeTop.dp, bottom = sizes.edge.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        val title = type.h2.copy(color = ink, fontSize = sizes.title(index).sp, lineHeight = 1.02.em, letterSpacing = (-0.02).em)
        ToyText(note.title, title, heading = true, balance = true, room = room)
        ToyText(note.body, type.body.copy(color = ink, fontSize = sizes.body(index).sp), maxCh = 54f, room = room)
    }
}

/** The two roads. Picking a stop sends its driver there; until then they go by themselves. */
@Composable
private fun Roads(stage: Stage, ble: BleShowcase) {
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val flat = stage.status(RoadsScene) == SceneStatus.Off
    val room = minOf(m.width, 1400f) - m.gutter.value * 2
    val sizes = remember(m, flat) { RoadsSizes(m, flat, room) }
    val told = remember(stage) { Told(stage, RoadsScene) }
    val roads = remember(ble) {
        listOf(PairCopy.Installer to PairCopy.installer(ble), PairCopy.Customer to PairCopy.customer(ble))
    }
    val picked = remember { mutableStateListOf(-1, -1) }
    fun pick(road: Int, stop: Int) {
        picked[road] = stop
        // Even when it is the same one: its prop then plays again.
        stage.set(RoadsScene, "stop$road", stop.toFloat())
    }
    // The stop under the mouse. On the way to another, that one may say so before the one that is left says it is.
    var over by remember { mutableStateOf("") }
    fun hover(stop: String, on: Boolean) {
        if (!on && over != stop) return
        over = if (on) stop else ""
        stage.set(RoadsScene, "over", over)
    }
    // The scene remembers what was picked when it was last on the page.
    LaunchedEffect(stage) { picked.forEachIndexed { road, stop -> stage.set(RoadsScene, "stop$road", stop.toFloat()) } }

    Layout(
        content = {
            val big = type.h2.copy(fontSize = sizes.title.sp, lineHeight = 1.em, letterSpacing = (-0.022).em)
            roads.forEachIndexed { r, (title, stops) ->
                ToyText(title, big, heading = true, balance = true, room = sizes.roadWidth)
                stops.forEachIndexed { i, stop ->
                    Stop(
                        stop,
                        sizes.stopWidth,
                        picked = picked[r] == i,
                        onPick = if (flat) null else ({ pick(r, i) }),
                        onHover = { on -> hover("$r,$i", on) },
                    )
                }
            }
            if (!flat) {
                SceneWindow(stage, RoadsScene, Modifier.zIndex(-1f), onEvent = { name, value ->
                    val at = value.split(',').mapNotNull { it.toIntOrNull() }
                    if (name == "pick" && at.size == 2) pick(at[0], at[1])
                })
            }
        },
    ) { measurables, constraints ->
        // Each road's title and its stops, then the scene.
        val parts = measurables.take(roads.sumOf { it.second.size + 1 }).chunked(roads[0].second.size + 1)
        val titles = parts.map { it.first().measure(wide(sizes.roadWidth)) }
        val stops = parts.map { road -> road.drop(1).map { it.measure(wide(sizes.stopWidth)) } }
        var y = sizes.top
        val at = roads.indices.map { r ->
            val x = if (sizes.pair) r * (sizes.roadWidth + sizes.gap) else 0f
            val road = sizes.road(x, y, inDp(titles[r].height), stops[r].map { inDp(it.height) })
            if (!sizes.pair) y = road.bottom + sizes.gap
            road
        }
        val height = at.maxOf { it.bottom }
        val gutter = m.gutter.value
        val view = Rect(-gutter, 0f, room + gutter, height + RoadsSizes.Foot)
        val window = if (flat) null else measurables.last().measure(view.fixed(this))
        layout(constraints.maxWidth, px(height)) {
            at.forEachIndexed { r, road ->
                put(titles[r], road.title)
                stops[r].forEachIndexed { i, stop -> put(stop, road.stops[i]) }
                told.set("spots$r", places(road.props.map { it.translate(-view.topLeft) }))
            }
            if (window != null) put(window, view.topLeft)
            told.set("wide", if (sizes.wide) 1f else 0f)
        }
    }
}

/** The words of one stop, [width] wide with the edges of their key. Without the scene there is nothing to pick: only words. */
@Composable
private fun Stop(text: String, width: Float, picked: Boolean, onPick: (() -> Unit)?, onHover: (Boolean) -> Unit) {
    val m = LocalToyMetrics.current
    val style = LocalToyType.current.body.copy(fontSize = m.fluid(16f, 1.3f, 18f).sp, lineHeight = 1.36.em)
    val edges = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 12.dp)
    val room = width - 28f
    if (onPick == null) return ToyText(text, style, edges, balance = true, room = room)

    val source = remember { MutableInteractionSource() }
    val pressed by source.pressedAsState()
    val hovered by source.collectIsHoveredAsState()
    LaunchedEffect(source) {
        var on = false
        snapshotFlow { hovered }.collect {
            if (it != on) onHover(it)
            on = it
        }
    }
    val card = LocalGround.current.card
    val cap = animateColorAsState(if (picked) lit(Toy.White, Night.Key) else if (hovered || pressed) card else card.copy(alpha = 0f), timed(150))
    val side = animateFloatAsState(if (pressed) 1f else if (picked) 5f else 0f, timed(150))
    val edge = lit(StopSide, Night.KeySide)
    val down = animateFloatAsState(if (pressed) 3f else if (picked) -2f else 0f, timed(300, Pop))
    Box(
        Modifier
            .press(source, onPick, role = Role.RadioButton)
            .picked(picked)
            .graphicsLayer { translationY = down.value.dp.toPx() }
            .focusRing(source, corner = 18.dp)
            .drawBehind {
                val corner = CornerRadius(18.dp.toPx())
                val drop = Offset(0f, side.value.dp.toPx())
                if (side.value > 0f) drawRoundRect(edge, drop, size, corner, alpha = cap.value.alpha)
                drawRoundRect(cap.value, cornerRadius = corner)
            }
            .heightIn(min = 44.dp)
            .then(edges),
        Alignment.CenterStart,
    ) {
        ToyText(text, style, balance = true, room = room)
    }
}

private val StopSide = Color(0xFF9CC3E8)
