package com.devbot.potfolio.toys

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.devbot.potfolio.content.ModulesCopy
import com.devbot.potfolio.content.ModulesRules
import com.devbot.potfolio.content.ModulesVerdict
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.StructureFigure
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.panelBehind
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val Scene = "modules"
private const val RuleScene = "modules/rule"
private const val FirstTag = "toy-modules-first"
private const val SceneTag = "toy-modules-scene"

/**
 * The seventh chapter: the app as a tower of drawers and the server as a pile of blocks. In a game the visitor wires one
 * module to another, and the build says what it thinks of that. Then the list that goes with each, and its rules.
 */
@Composable
internal fun ModulesChapter(page: ToyPageState, portfolio: Portfolio) {
    val stage = page.stage
    val m = LocalToyMetrics.current
    val structure = portfolio.structure
    val flat = stage.status(Scene) == SceneStatus.Off
    ToyChapter(page, ToySection.Modules) {
        val foot = Modifier.fillMaxWidth().padding(bottom = m.fluid(72f, 7f, 104f).dp + m.lap)
        val app = remember(structure) { ModulesCopy.appRules(structure) }
        val server = remember(structure) { ModulesCopy.serverRules(structure) }
        val sizes = remember(m, flat) { ModulesSizes(m, flat) }
        // Out here, as a browser may take the graphics away and give them back in the middle of the game.
        val reduced = LocalReducedMotion.current
        val state = remember(stage, structure, reduced) { ModulesState(stage, structure, reduced) }
        val picking = remember { ModulesPicking() }
        if (flat) {
            // Without the machines both halves are plain words, one after the other.
            Column(foot.padding(horizontal = m.inset)) {
                Title(structure, sizes, Modifier.padding(top = sizes.top.dp))
                Lead(structure, sizes, Modifier.padding(top = sizes.leadTop.dp))
                ModulesLayers(structure, null, sizes)
                Rules(stage, app)
                Box(Modifier.padding(top = m.space)) { Shell(structure, sizes) }
                ModulesFeatures(structure, null, sizes)
                Rules(stage, server)
            }
        } else {
            Clock(state, there = stage.status(Scene) == SceneStatus.Ready)
            Column(foot.closing(picking)) {
                Machine(page, state, structure, picking, sizes)
                Box(Modifier.padding(horizontal = m.inset)) {
                    Rules(stage, if (state.server) server else app, spaced = !sizes.beside)
                }
            }
        }
    }
}

/** Has everything come to its end, though the scene is out of view, slow, or not there at all. */
@Composable
private fun Clock(state: ModulesState, there: Boolean) {
    val quirks = LocalQuirks.current
    LaunchedEffect(state, state.act, there) {
        val patience = state.patience(there) ?: return@LaunchedEffect
        delay((patience * quirks.scale).roundToLong())
        state.goOn()
    }
}

/** On a page where the machine is above its keys: has it in view, and then something happens in it. */
@Stable
private class Bringing(private val page: ToyPageState, private val scope: CoroutineScope) {
    /** Where the window onto the machine starts in its chapter, how tall it is, and where on the screen it should be, in dp. */
    var top = 0f
    var tall = 0f
    var brought = 0f
    private var way: Job? = null

    fun then(act: () -> Unit) {
        if (way?.isActive == true) return
        val chapter = page.topOf(ToySection.Modules) / page.density
        val at = chapter + top - page.scroll.value / page.density
        val screen = page.scroll.viewportSize / page.density
        val seen = at > 40f && at + tall < screen + 24f
        if (seen || abs(at - brought) < 24f) return act()
        way = scope.launch {
            page.glideTo(((chapter + top - brought) * page.density).roundToInt(), millis = 620)
            while (page.gliding) withFrameNanos {}
            act()
        }
    }
}

private enum class Part { Title, Lead, Halves, Play, Pull, List, Scene }

/**
 * The machine and the words that go with it. On a wide window the words go by at its left while it stays where it is; else it
 * has a place of its own under the head, and above what works it.
 */
@Composable
private fun Machine(
    page: ToyPageState,
    state: ModulesState,
    structure: StructureFigure,
    picking: ModulesPicking,
    sizes: ModulesSizes,
) {
    val stage = page.stage
    val m = LocalToyMetrics.current
    val screen = LocalDensity.current
    val told = remember(stage) { Told(stage, Scene) }
    val scope = rememberCoroutineScope()
    val bringing = remember(page, scope) { Bringing(page, scope) }
    val tall = sizes.window(state.server)
    val rules = remember(m) { ModulesRuleSizes(m, flat = false, small = 1) }
    fun seen(act: () -> Unit) = if (sizes.beside) act() else bringing.then(act)

    if (sizes.beside) ReadLast(FirstTag, last = SceneTag)
    Layout(
        content = {
            Title(structure, sizes, Modifier.layoutId(Part.Title))
            Lead(structure, sizes, Modifier.layoutId(Part.Lead))
            Halves(state, Modifier.layoutId(Part.Halves))

            @Composable
            fun Play() = Box(Modifier.layoutId(Part.Play).zIndex(if (picking.open != null) 2f else 0f)) {
                if (state.server) Shell(structure, sizes) else Game(state, picking, sizes) { seen(state::run) }
            }

            @Composable
            fun List() = Box(Modifier.layoutId(Part.List)) {
                if (state.server) {
                    ModulesFeatures(structure, state, sizes)
                } else {
                    ModulesLayers(structure, state, sizes) { n -> if (n == 0) seen(state::pull) else state.pick(n) }
                }
                Lesson(state)
            }

            @Composable
            fun Scene(modifier: Modifier, content: @Composable BoxScope.() -> Unit) = SceneWindow(
                stage,
                Scene,
                modifier.layoutId(Part.Scene),
                onEvent = state::report,
            ) {
                content()
                HiddenPip(page, ToySection.Modules)
            }

            if (sizes.beside) {
                // The scene is last for the keyboard, though drawn under the words. ReadLast makes it so for screen readers.
                val height = with(screen) { px(tall) }
                Play()
                Box(Modifier.layoutId(Part.Pull).pinned(page, ToySection.Modules, height)) {
                    if (!state.server) Pull(state, Modifier.align(Alignment.BottomStart).offset(sizes.pull.dp, (-30).dp))
                }
                List()
                Scene(Modifier.zIndex(-1f).pinned(page, ToySection.Modules, height).testTag(SceneTag)) {}
            } else {
                Scene(Modifier) { Dock(state, sizes) { if (state.out) state.pull() else seen(state::pull) } }
                Play()
                List()
            }
        },
        Modifier.fillMaxWidth().testTag(FirstTag),
    ) { measurables, constraints ->
        val parts = measurables.associateBy { it.layoutId }
        val title = parts.getValue(Part.Title).measure(wide(sizes.titleWidth))
        val lead = parts.getValue(Part.Lead).measure(wide(sizes.column))
        val halves = parts.getValue(Part.Halves).measure(constraints.copy(minWidth = 0, minHeight = 0))
        val play = parts.getValue(Part.Play).measure(wide(sizes.column))
        val list = parts.getValue(Part.List).measure(wide(sizes.column))
        val leadTop = sizes.top + inDp(title.height) + sizes.leadTop
        val halvesTop = leadTop + inDp(lead.height) + sizes.halvesTop
        val headFoot = halvesTop + inDp(halves.height)
        val sceneTop = if (sizes.beside) 0f else headFoot
        val playTop = (if (sizes.beside) headFoot else headFoot + tall) + sizes.playTop
        val listTop = playTop + inDp(play.height)
        // The machine stays until the rules come, whose own window would cut it off.
        val foot = listTop + inDp(list.height) + if (sizes.beside) ModulesSizes.ListFoot + rules.top else 0f
        val rail = Constraints.fixed(constraints.maxWidth, px(foot - rules.over))
        val scene = parts.getValue(Part.Scene).measure(
            if (sizes.beside) rail else Rect(0f, 0f, inDp(constraints.maxWidth), tall).fixed(this),
        )
        val pull = parts[Part.Pull]?.measure(rail)
        layout(constraints.maxWidth, px(foot)) {
            put(title, Offset(sizes.left, sizes.top))
            put(lead, Offset(sizes.left, leadTop))
            put(halves, Offset(sizes.left, halvesTop))
            put(play, Offset(sizes.left, playTop))
            put(list, Offset(sizes.left, listTop))
            put(scene, Offset(0f, sceneTop))
            pull?.place(0, 0)
            bringing.top = sceneTop
            bringing.tall = tall
            bringing.brought = sizes.brought(state.server)
            told.set("room", places(listOf(sizes.machine(state.server))))
            told.set("line", if (sizes.beside) sizes.pull + PullWidth else 0f)
        }
    }
}

@Composable
private fun Title(structure: StructureFigure, sizes: ModulesSizes, modifier: Modifier) {
    val style = LocalToyType.current.h2.copy(color = LocalGround.current.ink, fontSize = sizes.title.sp)
    ToyText(structure.title, style, modifier, heading = true, balance = true, room = sizes.titleWidth)
}

@Composable
private fun Lead(structure: StructureFigure, sizes: ModulesSizes, modifier: Modifier) {
    val style = LocalToyType.current.lead.copy(LocalGround.current.ink, sizes.lead.sp, lineHeight = sizes.leadLine.em)
    // In a narrow column its last two words would be a line of their own.
    ToyText(ModulesCopy.lead(structure), style, modifier, balance = sizes.column < 400f, maxCh = 52f, room = sizes.column)
}

/** The two keys for the two machines. The one that is shown is ink. */
@Composable
private fun Halves(state: ModulesState, modifier: Modifier) {
    val tray = lit(Toy.Ink, Night.Moon)
    Row(
        modifier
            .semantics { contentDescription = ModulesCopy.Halves }
            .drawBehind { drawRoundRect(tray, cornerRadius = CornerRadius(24.dp.toPx()), alpha = 0.12f) }
            .padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 13.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        for ((label, server) in listOf(ModulesCopy.App to false, ModulesCopy.Server to true)) {
            HalfKey(label, on = state.server == server) { state.show(server) }
        }
    }
}

/** One of the two. The one that is shown stays down. */
@Composable
private fun HalfKey(label: String, on: Boolean, onPick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val held by source.pressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val pressed = on || held
    val down = animateFloatAsState(if (pressed) 5f else if (hovered) 2f else 0f, timed(120))
    val plastic = (if (on) Plastic.Ink else Plastic.White).lit()
    Box(
        Modifier
            .defaultMinSize(128.dp, 48.dp)
            .press(source, onPick, role = Role.RadioButton)
            .picked(on)
            .graphicsLayer { translationY = down.value.dp.toPx() }
            .focusRing(source, corner = 16.dp)
            .moulded(plastic) { down.value }
            .then(if (pressed) Modifier.sunk(16.dp, blur = 5.dp, Color.Black.copy(alpha = 0.18f)) else Modifier)
            .padding(horizontal = 22.dp),
        Alignment.Center,
    ) {
        BasicText(label, Modifier.raised(), LocalToyType.current.key.copy(color = plastic.on), softWrap = false)
    }
}

/** What has been learned from pulling out L0 is on a sign in the scene. This says it to those who can't see that. */
@Composable
private fun Lesson(state: ModulesState) {
    Spacer(
        Modifier.size(1.dp).semantics {
            text = AnnotatedString(if (state.standing) ModulesCopy.Standing else "")
            liveRegion = LiveRegionMode.Polite
        },
    )
}

/** What is picked, or how the build went, and the key for the one drawer that shouldn't be pulled. */
@Composable
private fun BoxScope.Dock(state: ModulesState, sizes: ModulesSizes, onPull: () -> Unit) {
    val type = LocalToyType.current
    val sideways = sizes.m.sideways
    val box = lit(Toy.Ink, LocalGround.current.card)
    Row(
        Modifier
            .align(if (sideways) Alignment.BottomStart else Alignment.BottomCenter)
            .offset(if (sideways) sizes.left.dp else 0.dp, (-ModulesSizes.DockFoot).dp)
            .width(sizes.dock.dp)
            .heightIn(min = ModulesSizes.DockHeight.dp)
            .drawBehind { drawRoundRect(box, cornerRadius = CornerRadius(22.dp.toPx())) }
            .padding(start = 18.dp, top = 10.dp, end = 10.dp, bottom = 14.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        val said = state.dock
        val line = type.body.copy(Toy.White, 15.sp, lineHeight = 1.3.em)
        // The list, the screen and the scene say it all to those who can't see this.
        Column(Modifier.weight(1f).clearAndSetSemantics {}) {
            if (said == null) {
                ToyText(if (state.server) ModulesCopy.TapBlock else ModulesCopy.TapDrawer, line)
            } else {
                ToyText(said.first, line.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold))
                ToyText(said.second, line, balance = true)
            }
        }
        if (!state.server) Pull(state, onPull = onPull)
    }
}

/** The key for the bottom drawer: out, and in again. While the tower is on its way back there is nothing to press. */
@Composable
private fun Pull(state: ModulesState, modifier: Modifier = Modifier, onPull: () -> Unit = state::pull) {
    ToyKey(
        if (state.out) ModulesCopy.PutBack else ModulesCopy.Pull,
        onPull,
        modifier.widthIn(min = PullWidth.dp),
        if (state.out) AlarmKey else CobaltKey,
        sides = 16.dp,
        state = if (state.returning) KeyState.Busy else KeyState.Up,
    )
}

private const val PullWidth = 134f
private val CobaltKey = Plastic(Toy.Cobalt, Toy.White, Color(0xFF0D2196))
private val AlarmKey = Plastic(Toy.Persimmon, Toy.Ink, Color(0xFFA83A22))

/** The game: a small console with its screen above its keys, or beside them. */
@Composable
private fun Game(state: ModulesState, picking: ModulesPicking, sizes: ModulesSizes, onRun: () -> Unit) {
    @Composable
    fun Fields() = Row(horizontalArrangement = Arrangement.spacedBy(ModulesSizes.FieldGap.dp)) {
        for (end in ModulesState.End.entries) {
            val value = if (end == ModulesState.End.From) state.from else state.to
            ModulesField(end, value, state.layers, picking, sizes.field) { state.choose(end, it) }
        }
    }

    @Composable
    fun Keys() = Row(Modifier.width(sizes.keys.dp), Arrangement.spacedBy(12.dp)) {
        ToyKey(
            ModulesCopy.Add,
            onRun,
            Modifier.weight(1f),
            AlarmKey,
            minHeight = 54.dp,
            sides = 8.dp,
            state = if (state.running) KeyState.Busy else KeyState.Up,
        )
        var swapped by remember { mutableStateOf(false) }
        val turn = animateFloatAsState(if (swapped) 180f else 0f, timed(350, ModulesSpring))
        ToyKey(
            {
                swapped = !swapped
                state.swap()
            },
            Modifier.width(58.dp).semantics { contentDescription = ModulesCopy.Swap },
            Plastic.White,
            minHeight = 54.dp,
            sides = 0.dp,
        ) { Arrows(Swapping, 2.4f, it.color, Modifier.graphicsLayer { rotationZ = turn.value }) }
    }
    // An open list lies over the keys. Closed, the fields aren't raised, or screen readers would come to them after the keys.
    val raised = if (picking.open != null) 1f else 0f
    val edge = ModulesSizes.CardEdge.dp
    val card = Modifier.modulesCard(32.dp).padding(edge, edge, end = if (sizes.two) 20.dp else edge, bottom = 20.dp)
    if (sizes.two) {
        Layout(
            {
                Screen(state, sizes)
                Fields()
                Keys()
            },
            card,
        ) { (screen, fields, keys), constraints ->
            val right = listOf(fields, keys).map { it.measure(wide(sizes.keys)) }
            val foot = maxOf(px(12f) + right[0].height + px(14f) + right[1].height, px(138f))
            val left = screen.measure(wide(sizes.screen).copy(minHeight = foot))
            val x = px(sizes.screen + ModulesSizes.PlayGap)
            layout(constraints.maxWidth, left.height) {
                left.place(0, 0)
                right[0].place(x, px(12f), zIndex = raised)
                right[1].place(x, left.height - right[1].height)
            }
        }
    } else {
        Column(card) {
            Screen(state, sizes)
            Box(Modifier.padding(start = sizes.keysInset.dp, top = 12.dp).zIndex(raised)) { Fields() }
            Box(Modifier.padding(start = sizes.keysInset.dp, top = 14.dp)) { Keys() }
        }
    }
}

/** The console's screen: which two are to be joined, and then in color what the build says to it. */
@Composable
private fun Screen(state: ModulesState, sizes: ModulesSizes) {
    val type = LocalToyType.current
    val verdict = state.verdict
    val kind = verdict?.kind
    val glass = animateColorAsState(
        when (kind) {
            ModulesVerdict.Kind.Fail -> Toy.Persimmon
            ModulesVerdict.Kind.Pass -> Toy.Cobalt
            else -> lit(Toy.Ink, GlassByNight)
        },
        timed(160),
    )
    val ink = animateColorAsState(if (kind == ModulesVerdict.Kind.Fail) Toy.Ink else Toy.White, timed(160))
    val edge = when (kind) {
        ModulesVerdict.Kind.Fail -> Toy.Ink.copy(alpha = 0.24f)
        ModulesVerdict.Kind.Pass -> Toy.Ink.copy(alpha = 0.3f)
        else -> Color.Black
    }
    // It shakes its head at one, and jumps for joy at the other.
    val still = LocalReducedMotion.current
    val scale = LocalQuirks.current.scale
    val shake = remember { Animatable(0f) }
    val tilt = remember { Animatable(0f) }
    val rise = remember { Animatable(0f) }
    LaunchedEffect(verdict, still) {
        shake.snapTo(0f)
        tilt.snapTo(0f)
        rise.snapTo(0f)
        if (still) return@LaunchedEffect
        val millis = (420 * scale).roundToInt()
        fun at(share: Float) = (millis * share).roundToInt()
        when (kind) {
            ModulesVerdict.Kind.Fail -> {
                launch {
                    tilt.animateTo(0f, keyframes {
                        durationMillis = millis
                        -0.5f at at(0.18f) using LinearEasing
                        0.4f at at(0.4f) using LinearEasing
                        0f at at(0.62f) using LinearEasing
                    })
                }
                shake.animateTo(0f, keyframes {
                    durationMillis = millis
                    -9f at at(0.18f) using LinearEasing
                    7f at at(0.4f) using LinearEasing
                    -4f at at(0.62f) using LinearEasing
                    2f at at(0.82f) using LinearEasing
                })
            }
            ModulesVerdict.Kind.Pass -> {
                rise.snapTo(10f)
                rise.animateTo(0f, tween((450 * scale).roundToInt(), easing = ModulesSpring))
            }
            else -> Unit
        }
    }
    val room = sizes.screen - 44f
    Column(
        Modifier
            .width(sizes.screen.dp)
            .graphicsLayer {
                translationX = shake.value.dp.toPx()
                rotationZ = tilt.value
            }
            .modulesScreen(edge) { glass.value }
            .heightIn(min = 138.dp)
            .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
        val title = screenTitle(25f)
        val words = type.body.copy(fontSize = 16.sp, lineHeight = 1.4.em)
        // Its name stays there for screen readers, whatever it shows.
        Spacer(
            Modifier.size(1.dp, 0.dp).semantics {
                heading()
                text = AnnotatedString(ModulesCopy.Try)
            },
        )
        val said = verdict?.let { "${it.title}. ${it.text}" } ?: ModulesCopy.Idle
        Column(
            Modifier
                .clearAndSetSemantics {
                    text = AnnotatedString(said)
                    liveRegion = LiveRegionMode.Polite
                }
                .graphicsLayer { translationY = rise.value.dp.toPx() },
        ) {
            ToyText(verdict?.title ?: ModulesCopy.Try, title.copy(color = ink.value), balance = true, room = room)
            val text = verdict?.text ?: ModulesCopy.Idle
            ToyText(text, words.copy(color = ink.value), Modifier.padding(top = 7.dp), balance = true, room = room)
        }
        if (verdict == null) {
            FlowRow(
                Modifier.padding(top = 12.dp).clearAndSetSemantics {},
                Arrangement.spacedBy(10.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                val name = type.h2.copy(ModulesLilac, 21.sp, lineHeight = 1.15.em, letterSpacing = (-0.015).em)
                BasicText(state.from, style = name, softWrap = false)
                Arrows(Onward, 3f, ModulesLilac)
                BasicText(state.to, style = name, softWrap = false)
            }
        }
    }
}

@Composable
private fun screenTitle(size: Float) =
    LocalToyType.current.h2.copy(Toy.White, size.sp, lineHeight = 1.08.em, letterSpacing = (-0.02).em)

private val GlassByNight = Color(0xFF0C0B10)

/** Black glass let into a card: a hard shadow under its upper edge. */
private fun Modifier.modulesScreen(edge: Color, glass: () -> Color): Modifier = drawBehind {
    val corner = CornerRadius(22.dp.toPx())
    val deep = 3.dp.toPx()
    drawRoundRect(edge.compositeOver(glass()), cornerRadius = corner)
    drawRoundRect(glass(), Offset(0f, deep), Size(size.width, size.height - deep), corner)
}

/** Lines on a square of 24 by 24. */
private val Onward = listOf(listOf(3f, 12f, 20f, 12f), listOf(14f, 5.5f, 20.5f, 12f, 14f, 18.5f))
private val Swapping = listOf(
    listOf(4f, 8.5f, 18f, 8.5f),
    listOf(14f, 4f, 18.5f, 8.5f, 14f, 13f),
    listOf(20f, 15.5f, 6f, 15.5f),
    listOf(10f, 11f, 5.5f, 15.5f, 10f, 20f),
)

@Composable
private fun Arrows(lines: List<List<Float>>, thick: Float, color: Color, modifier: Modifier = Modifier) {
    Spacer(
        modifier.size(24.dp).drawBehind {
            val path = Path()
            for (line in lines) line.chunked(2).forEachIndexed { i, (x, y) ->
                if (i == 0) path.moveTo(x.dp.toPx(), y.dp.toPx()) else path.lineTo(x.dp.toPx(), y.dp.toPx())
            }
            drawPath(path, color, style = Stroke(thick.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        },
    )
}

/** The one process the server is, with a socket for each of the two kinds of app that talk to it. */
@Composable
private fun Shell(structure: StructureFigure, sizes: ModulesSizes) {
    val type = LocalToyType.current
    val inside = sizes.column - ModulesSizes.CardEdge * 2
    val glass = lit(Toy.Ink, GlassByNight)
    Column(Modifier.width(sizes.column.dp).modulesCard(32.dp).padding(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 20.dp)) {
        Column(Modifier.width(inside.dp).modulesScreen(Color.Black) { glass }.padding(horizontal = 22.dp, vertical = 18.dp)) {
            ToyText(structure.serverShell.first, screenTitle(34f), heading = true, room = inside - 44f)
            val words = type.body.copy(Toy.White, 16.sp, lineHeight = 1.4.em)
            ToyText(ModulesCopy.shell(structure), words, Modifier.padding(top = 7.dp), balance = true, room = inside - 44f)
        }
        Row(Modifier.padding(start = 6.dp, top = 14.dp, end = 6.dp), Arrangement.spacedBy(10.dp)) {
            val wide = (inside - 12f - 10f) / 2
            for ((client, path) in structure.serverClients) {
                Column(
                    Modifier.width(wide.dp).drawBehind {
                        val at = Offset(17.dp.toPx(), 25.dp.toPx())
                        drawCircle(Color(0xFF8D9297), 15.3f.dp.toPx(), at)
                        drawCircle(Color(0xFFC4C7C9), 13.3f.dp.toPx(), at)
                        drawCircle(Color(0xFF050506), 7.35f.dp.toPx(), at)
                    }.padding(start = 44.dp, top = 2.dp),
                ) {
                    ToyText(client, type.body.copy(fontWeight = FontWeight.Bold), room = wide - 44f)
                    // Smaller letters on a line as tall as the one above.
                    val route = type.mono.copy(LocalGround.current.ink, type.body.fontSize * 0.88f, lineHeight = (1.5f / 0.88f).em)
                    ToyText(path, route, room = wide - 44f)
                }
            }
        }
    }
}

/** A half's rules on thick cards. Two blocks out of its machine stand on the big one. They are [spaced] from what is above. */
@Composable
private fun Rules(stage: Stage, rules: ModulesRules, spaced: Boolean = true) {
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val flat = stage.status(RuleScene) == SceneStatus.Off
    val sizes = remember(m, flat, rules) { ModulesRuleSizes(m, flat, rules.small.size) }
    val told = remember(stage) { Told(stage, RuleScene) }
    val display = type.h2.copy(letterSpacing = (-0.026).em)
    Layout(
        content = {
            val title = type.h2.copy(LocalGround.current.ink, sizes.title.sp, lineHeight = 1.08.em, letterSpacing = (-0.02).em)
            ToyText(rules.title, title, heading = true, balance = true, room = sizes.room)
            Spacer(Modifier.panelBehind(stage, RuleScene, "edge", Color.Black, sizes.corner.dp))
            Spacer(Modifier.panelBehind(stage, RuleScene, "card", lit(Toy.Ink, LocalGround.current.card), sizes.corner.dp))
            Column {
                ToyText(rules.big, display.copy(Toy.White, sizes.big.sp), balance = true, room = sizes.bigWidth)
                rules.under?.let {
                    val under = type.lead.copy(
                        color = ModulesLilac,
                        fontSize = sizes.under.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 1.28.em,
                        // Set for the cards, whose words are larger.
                        letterSpacing = (-0.012f * sizes.words).sp,
                    )
                    val room = minOf(sizes.under * 34f, sizes.bigRoom)
                    ToyText(it, under, Modifier.padding(top = sizes.underTop.dp), room = room)
                }
            }
            rules.small.forEachIndexed { i, rule ->
                val pink = i == 1
                val card = (if (pink) Plastic(ModulesPink, Toy.Ink, PinkSide) else Plastic(Toy.Cobalt, Toy.White, CobaltSide)).card()
                val words = type.lead.copy(
                    color = card.on,
                    fontSize = sizes.words.sp,
                    lineHeight = 1.2.em,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.012).em,
                )
                Box(Modifier.thick(card.cap, card.side, sizes.corner.dp).padding(sizes.edge.dp)) {
                    ToyText(rule, words, balance = true, room = sizes.smallWidth)
                }
            }
            if (!flat) SceneWindow(stage, RuleScene, Modifier.zIndex(-1f))
        },
        Modifier.padding(top = if (spaced) sizes.top.dp else 0.dp),
    ) { measurables, constraints ->
        val title = measurables[0].measure(wide(sizes.room))
        val words = measurables[3].measure(wide(sizes.bigRoom))
        val cards = measurables.subList(4, 4 + rules.small.size)
        val heights = cards.map { inDp(it.maxIntrinsicHeight(px(sizes.smallWidth + sizes.edge * 2))) - sizes.edge * 2 }
        val at = sizes.place(inDp(title.height), inDp(words.height), heights)
        val panels = measurables.subList(1, 3).map { it.measure(at.big.fixed(this)) }
        val small = cards.mapIndexed { i, card -> card.measure(at.small[i].fixed(this)) }
        val window = if (flat) null else measurables.last().measure(at.window.fixed(this))
        layout(constraints.maxWidth, px(at.height)) {
            title.place(0, 0)
            put(panels[0], at.big.topLeft + Offset(0f, ModulesRuleSizes.Edge))
            put(panels[1], at.big.topLeft)
            put(words, at.bigWords)
            small.forEachIndexed { i, card -> put(card, at.small[i].topLeft) }
            if (window != null) put(window, at.window.topLeft)
            told.set("spot", places(listOf(at.blocks.translate(-at.window.topLeft))))
            told.set("edge", fixed(at.big.top - at.window.top, 1) + "," + fixed(sizes.ceiling(at, inDp(title.height)), 1))
        }
    }
}

private val CobaltSide = Color(0xFF12278F)
private val PinkSide = Color(0xFFD07E98)

/** A card [ModulesRuleSizes.Edge] thick. */
private fun Modifier.thick(cap: Color, side: Color, round: Dp): Modifier = drawBehind {
    val corner = CornerRadius(round.toPx())
    drawRoundRect(side, Offset(0f, ModulesRuleSizes.Edge.dp.toPx()), Size(size.width, size.height), corner)
    drawRoundRect(cap, cornerRadius = corner)
}
