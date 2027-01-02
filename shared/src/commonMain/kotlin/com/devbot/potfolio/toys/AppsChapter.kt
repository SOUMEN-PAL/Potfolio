package com.devbot.potfolio.toys

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.devbot.potfolio.content.AppsCopy
import com.devbot.potfolio.content.ChapterText
import com.devbot.potfolio.content.JobHalf
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.Screenshot
import com.devbot.potfolio.content.ShippedApp
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.evenLeading
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.imageResource
import kotlin.math.roundToInt

private val Scene = ToySection.Apps.id
private val BadgeScene = "$Scene/badge"
private val ReaderScene = "$Scene/reader"
private const val TableTag = "toy-apps-table"
private const val SceneTag = "toy-apps-scene"
private const val LessonTag = "toy-apps-lesson"
private const val ReaderTag = "toy-apps-reader"


/**
 * The third chapter: a turntable with a station for each of the three apps, the job they came from as the two sides of a
 * staff badge, and a card reader that waits calmly for a late callback.
 */
@Composable
internal fun AppsChapter(page: ToyPageState, portfolio: Portfolio) {
    val m = LocalToyMetrics.current
    val story = remember(portfolio) { portfolio.chapter(PageSection.Zynetic) }
    ToyChapter(page, ToySection.Apps) {
        Column(Modifier.fillMaxWidth().padding(bottom = m.space + m.lap)) {
            Table(page, portfolio.apps)
            Tale(page, story, remember(portfolio) { AppsCopy.halves(portfolio.zyneticPhases, story) })
            Lesson(page, story)
        }
    }
}

/** Presses things in [scene]. One pressed before the scene is there works once it is, and never if the page goes on without it. */
private class Presses(private val stage: Stage, private val scene: String) {
    private val early = mutableSetOf<String>()

    fun press(thing: String) {
        if (stage.status(scene) == SceneStatus.Ready) stage.set(scene, thing, 1f) else early += thing
    }

    fun sceneIs(status: SceneStatus) {
        if (status == SceneStatus.Ready) for (thing in early) stage.set(scene, thing, 1f)
        if (status != SceneStatus.Loading) early.clear()
    }
}

/* ---- The turntable --------------------------------------------------------------------- */

/** Which app the table has in front, and which of each app's phones stands foremost. */
@Stable
internal class TableState(private val stage: Stage) {
    var station by mutableIntStateOf(0)
        private set
    private val phones = mutableStateListOf(2, 2, 0)
    private val told = Told(stage, Scene)
    private val presses = Presses(stage, Scene)

    fun phone(station: Int): Int = phones[station]

    fun turn(to: Int) {
        station = to
    }

    fun bring(station: Int, phone: Int) {
        phones[station] = phone
    }

    /** Has the table do what was chosen. It may be out of sight when that happens. */
    fun show() {
        told.set("names", AppsCopy.Tabs.joinToString("|"))
        told.set("station", station.toFloat())
        for (app in 0..1) told.set("phone$app", phones[app].toFloat())
    }

    /** Presses the car's "honk", or gives a cone a "nudge". */
    fun play(toy: String) = presses.press(toy)

    fun sceneIs(status: SceneStatus) = presses.sceneIs(status)

    /** Has the table turn in from afar again, as it does when the page opens. */
    fun forget() = stage.set(Scene, "spun", "")

    /** The visitor turned the table, or tapped a phone on it. */
    fun report(name: String, value: String) {
        val at = value.split(',').mapNotNull { it.toIntOrNull() }
        if (name == "station" && at.size == 1) turn(at[0]) else if (name == "phone" && at.size == 2) bring(at[0], at[1])
        show()
    }
}

/** Brings the table into view before something happens on it: on a phone, the keys are below it. */
@Stable
private class TableInView(private val page: ToyPageState, private val scope: CoroutineScope) {
    var sizes: TableSizes? = null

    /** The window onto the table, in dp from the chapter's top. */
    var table = Rect.Zero

    fun then(act: () -> Unit) {
        val top = (page.topOf(ToySection.Apps) - page.scroll.value) / page.density + table.top
        val by = sizes?.toSee(top, table.height) ?: return act()
        page.glideTo((page.scroll.value + by * page.density).roundToInt(), millis = 500)
        scope.launch {
            while (page.gliding) withFrameNanos {}
            act()
        }
    }
}

private enum class TablePart { Headline, Side, Tabs, Panel, Scene }

/** The headline, the table, the keys that turn it, and the words about the app in front. Without 3D, those about all three. */
@Composable
private fun Table(page: ToyPageState, apps: List<ShippedApp>) {
    val stage = page.stage
    val m = LocalToyMetrics.current
    val ground = LocalGround.current
    val quirks = LocalQuirks.current
    val status = stage.status(Scene)
    val flat = status == SceneStatus.Off
    val sizes = remember(m, flat) { TableSizes(m, flat) }
    val table = remember(stage) { TableState(stage) }
    val told = remember(stage) { Told(stage, Scene) }
    val scope = rememberCoroutineScope()
    val view = remember(page, scope) { TableInView(page, scope) }
    SideEffect { view.sizes = sizes }
    LaunchedEffect(table, status) { table.sceneIs(status) }
    DisposableEffect(table) {
        table.show()
        onDispose(table::forget)
    }

    // The words change at once, and come up while the table is still turning.
    val shown = remember { Animatable(1f) }
    val fade = timed<Float>(250)
    LaunchedEffect(table) {
        var first = true
        snapshotFlow { table.station }.collect {
            if (!first) shown.snapTo(0f)
            first = false
            shown.animateTo(1f, fade)
        }
    }

    if (!flat) ReadLast(TableTag, last = SceneTag)
    Layout(
        content = {
            // Before the scene for the keyboard, and drawn over it. ReadLast makes it so for screen readers.
            val over = Modifier.zIndex(1f)
            val headline = LocalToyType.current.h2.copy(color = ground.ink, fontSize = sizes.headline.sp, lineHeight = 0.92.em)
            ToyText(
                AppsCopy.Headline,
                headline,
                over.layoutId(TablePart.Headline),
                heading = true,
                balance = true,
                room = sizes.headlineRoom,
            )
            if (!flat) {
                // The table only gets the pointer where it isn't covered by words.
                Spacer(over.layoutId(TablePart.Side).pointerHoverIcon(PointerIcon.Default))
                Tabs(table, sizes, over.layoutId(TablePart.Tabs)) { view.then(table::show) }
            }
            apps.forEachIndexed { i, app ->
                val panel = over.layoutId(TablePart.Panel).graphicsLayer { alpha = if (flat) 1f else shown.value }
                AppPanel(page, app, i, table, view, sizes, panel)
            }
            if (!flat) {
                SceneWindow(
                    stage,
                    Scene,
                    Modifier.layoutId(TablePart.Scene).testTag(SceneTag),
                    AppsCopy.TableScene,
                    onEvent = { name, value ->
                        if (name == "filed") quirks.say(AppsCopy.CatFiled, millis = 3600) else table.report(name, value)
                    },
                ) { HiddenPip(page, ToySection.Apps) }
            }
        },
        Modifier.fillMaxWidth().testTag(TableTag),
    ) { measurables, constraints ->
        val parts = measurables.groupBy { it.layoutId }
        val words = parts.getValue(TablePart.Headline).first().measure(wide(sizes.headlineRoom))
        val tabs = parts[TablePart.Tabs]?.first()?.measure(Constraints.fixed(px(sizes.tabs), px(TrayHeight)))
        val panels = parts.getValue(TablePart.Panel).map { it.measure(wide(sizes.panel)) }
        val at = sizes.place(inDp(words.height), panels.map { inDp(it.height) })
        val window = parts[TablePart.Scene]?.first()?.measure(at.scene.fixed(this))
        val side = Rect(at.tabs, Size(sizes.side, at.height - at.tabs.y))
        val cover = parts[TablePart.Side]?.first()?.measure(side.fixed(this))
        layout(constraints.maxWidth, px(at.height)) {
            put(words, at.headline)
            if (cover != null) put(cover, side.topLeft)
            if (tabs != null) put(tabs, at.tabs)
            // All three are measured, so the tallest decides and nothing below ever moves. The keyboard finds only what has
            // a place.
            panels.forEachIndexed { i, panel -> if (flat || i == table.station) put(panel, at.panels[i]) }
            if (window != null) {
                put(window, at.scene.topLeft)
                view.table = at.scene
                told.set("frame", sizes.frame(at.scene).told)
            }
        }
    }
}

/** The three keys that turn the table. They share the width of their tray, and are one stop for the keyboard. */
@Composable
private fun Tabs(table: TableState, sizes: TableSizes, modifier: Modifier, onTurn: () -> Unit) {
    val stops = remember { AppsCopy.Tabs.map { FocusRequester() } }
    val input = LocalInputModeManager.current
    fun turn(to: Int) {
        table.turn(to)
        onTurn()
    }
    Layout(
        content = {
            AppsCopy.Tabs.forEachIndexed { i, name ->
                LatchKey(
                    name,
                    down = i == table.station,
                    onClick = {
                        turn(i)
                        // It can have the keyboard only from now on, and not yet when it was pressed.
                        stops[i].requestFocus()
                    },
                    Modifier
                        .semantics { selected = i == table.station }
                        .focusRequester(stops[i])
                        .focusProperties { canFocus = i == table.station },
                    Colours[i],
                    role = Role.Tab,
                    sides = sizes.tabSides.dp,
                )
            }
        },
        modifier
            .onKeyEvent { event ->
                val to = neighbour(event.key, table.station, stops.size) ?: return@onKeyEvent false
                if (event.type == KeyEventType.KeyDown) {
                    // After a click it shows no ring yet.
                    input.requestInputMode(InputMode.Keyboard)
                    turn(to)
                    stops[to].requestFocus()
                }
                true
            }
            .selectableGroup()
            .semantics { contentDescription = AppsCopy.TabsLabel }
            .tray(),
    ) { measurables, constraints ->
        val gap = px(TrayGap)
        val own = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val spare = (constraints.maxWidth - gap * (own.size - 1) - own.sum()) / own.size.toFloat()
        var x = 0f
        val keys = own.map { width ->
            val left = x.roundToInt()
            x += width + spare
            Pair(left, x.roundToInt() - left).also { x += gap }
        }
        val placed = measurables.mapIndexed { i, key -> key.measure(Constraints(keys[i].second, keys[i].second)) }
        layout(constraints.maxWidth, constraints.maxHeight) { placed.forEachIndexed { i, key -> key.place(keys[i].first, 0) } }
    }
}

/** The one of [count] tabs that [key] leads to from [from]: round and round with the arrows, or to either end. */
internal fun neighbour(key: Key, from: Int, count: Int): Int? = when (key) {
    Key.DirectionRight, Key.DirectionDown -> (from + 1) % count
    Key.DirectionLeft, Key.DirectionUp -> (from + count - 1) % count
    Key.MoveHome -> 0
    Key.MoveEnd -> count - 1
    else -> null
}

/** What the stations' keys are moulded from, like the stations themselves. */
private val Colours = listOf(Plastic(Toy.Persimmon, Toy.Ink), Plastic(Toy.Butter, Toy.Ink), Plastic(Pink, Toy.Ink))

private const val TrayGap = 8f

/** What a row of keys lies in. */
@Composable
private fun Modifier.tray(): Modifier {
    val card = LocalGround.current.card
    return drawBehind { drawRoundRect(card, cornerRadius = CornerRadius(24.dp.toPx())) }
        .padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 13.dp)
}

/**
 * A key that can stay [down], and may still be pressed there: the chosen one of several, or one whose work isn't done. [ToyKey]
 * is for all others.
 */
@Composable
private fun LatchKey(
    text: String,
    down: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    plastic: Plastic,
    role: Role = Role.Button,
    style: TextStyle = LocalToyType.current.key,
    minHeight: Dp = 48.dp,
    sides: Dp = 22.dp,
    corner: Dp = 16.dp,
) {
    val source = remember { MutableInteractionSource() }
    val held by source.pressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val pressed = down || held
    val depth = animateFloatAsState(if (pressed) 5f else if (hovered) 2f else 0f, timed(120))
    val inside = Shadow(5.dp, Color.Black.copy(alpha = 0.18f), offset = DpOffset(0.dp, 2.dp))
    Box(
        modifier
            .press(source, onClick, role = role)
            .graphicsLayer { translationY = depth.value.dp.toPx() }
            .focusRing(source, corner)
            .moulded(plastic, corner) { depth.value }
            .then(if (pressed) Modifier.innerShadow(RoundedCornerShape(corner), inside) else Modifier)
            .defaultMinSize(minHeight = minHeight)
            .padding(horizontal = sides),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, Modifier.raised(), style.copy(color = plastic.on), softWrap = false)
    }
}

/** The words about one app, its ways to the stores, and what there is to play with. */
@Composable
private fun AppPanel(
    page: ToyPageState,
    app: ShippedApp,
    index: Int,
    table: TableState,
    view: TableInView,
    sizes: TableSizes,
    modifier: Modifier,
) {
    // Those behind have no place, but a screen reader would still find them.
    val here = sizes.flat || index == table.station
    val name = if (here) Modifier.semantics { contentDescription = AppsCopy.Tabs[index] } else Modifier.clearAndSetSemantics { }
    val toys: (@Composable () -> Unit)? = when {
        app.screens.isNotEmpty() -> {
            { Screens(app.screens, index, table, view, sizes) }
        }
        sizes.flat -> null
        else -> {
            { SmallKey(AppsCopy.Nudge, Plastic(Toy.Persimmon, Toy.Ink)) { view.then { table.play("nudge") } } }
        }
    }
    if (!sizes.split) {
        return Column(modifier.then(name)) {
            AppWords(page, app, sizes, room = sizes.panel)
            if (toys != null) Box(Modifier.padding(top = 26.dp)) { toys() }
        }
    }
    Layout(
        content = {
            Column { AppWords(page, app, sizes, room = null) }
            Box { toys?.invoke() }
        },
        modifier.then(name),
    ) { (words, play), constraints ->
        val beside = play.measure(Constraints())
        val text = words.measure(Constraints(maxWidth = constraints.maxWidth - beside.width - px(36f)))
        val top = px(4f)
        layout(constraints.maxWidth, maxOf(text.height, beside.height + top)) {
            text.place(0, 0)
            beside.place(constraints.maxWidth - beside.width, top)
        }
    }
}

@Composable
private fun ColumnScope.AppWords(page: ToyPageState, app: ShippedApp, sizes: TableSizes, room: Float?) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    ToyText(app.name, type.h3.copy(color = ground.ink, fontSize = sizes.title.sp), heading = true, balance = true, room = room)
    val body = type.body.copy(color = ground.ink, fontSize = sizes.about.sp, lineHeight = 1.42.em)
    val summary = remember(app) { AppsCopy.summary(app) }
    val under = Modifier.padding(top = 12.dp)
    if (AppsCopy.BleStack in summary) {
        LinkedText(summary, AppsCopy.BleStack, body, { page.open(ToySection.Pair) }, under, balance = true, room = room)
    } else {
        ToyText(summary, body, under, balance = true, room = room)
    }
    ToyText(
        remember(app) { AppsCopy.about(app) },
        body.copy(color = ground.soft, fontSize = 16.sp),
        Modifier.padding(top = 10.dp),
        balance = true,
        room = room,
    )
    val stores = remember(app) { AppsCopy.stores(app) }
    if (stores.isNotEmpty()) {
        val uriHandler = LocalUriHandler.current
        Row(Modifier.padding(top = 18.dp), Arrangement.spacedBy(10.dp)) {
            for ((store, url) in stores) {
                ToyKey(store, { runCatching { uriHandler.openUri(url) } }, plastic = Plastic.White, minHeight = 46.dp)
            }
        }
    }
    app.status?.let { Sticker(it, sizes) }
}

/** Stuck on by hand, so a little askew. */
@Composable
private fun Sticker(text: String, sizes: TableSizes) {
    val sheet = sheetOf(Pink)
    val style = LocalToyType.current.h2.copy(sheet.ink, sizes.sticker.sp, lineHeight = 1.em, letterSpacing = (-0.01).em)
    Box(
        Modifier
            .padding(top = 26.dp)
            .graphicsLayer { rotationZ = -2f }
            .drawBehind { drawRoundRect(sheet.ground, cornerRadius = CornerRadius(16.dp.toPx())) }
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        BasicText(text, Modifier.evenLeading(style), style, softWrap = false)
    }
}

/** The app's phones, small. The chosen one stands at the front of its station, and is named beside them. */
@Composable
private fun Screens(screens: List<Screenshot>, station: Int, table: TableState, view: TableInView, sizes: TableSizes) {
    val names = AppsCopy.Screens[station]
    val shots = ShotWidth * screens.size + ShotGap * (screens.size - 1)
    val row = @Composable {
        // Without 3D they are only pictures: there is no phone to bring.
        val phones = Modifier.selectableGroup().semantics { contentDescription = AppsCopy.ScreensLabel }
        val group = if (sizes.flat) Modifier else phones
        Row(group, Arrangement.spacedBy(ShotGap.dp)) {
            screens.forEachIndexed { i, screen ->
                val press = {
                    table.bring(station, i)
                    view.then(table::show)
                }
                Shot(screen, names[i], chosen = i == table.phone(station), onClick = if (sizes.flat) null else press)
            }
        }
    }
    if (sizes.flat) return row()

    val key: (@Composable () -> Unit)? = if (station == 0) {
        {
            val label = Modifier.semantics { contentDescription = AppsCopy.HonkLabel }
            SmallKey(AppsCopy.Honk, Plastic(Toy.Butter, Toy.Ink), label) { view.then { table.play("honk") } }
        }
    } else {
        null
    }
    val name = @Composable { modifier: Modifier, room: Float ->
        val style = LocalToyType.current.body.copy(LocalGround.current.ink, 16.sp, FontWeight.SemiBold, lineHeight = 1.25.em)
        val spoken = modifier.semantics { liveRegion = LiveRegionMode.Polite }
        ToyText(names[table.phone(station)], style, spoken, balance = true, room = room)
    }
    when {
        sizes.split -> Column(Modifier.width(shots.dp), Arrangement.spacedBy(16.dp)) {
            row()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                name(Modifier, shots)
                key?.invoke()
            }
        }
        sizes.across -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            row()
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                name(Modifier.weight(1f), sizes.panel - if (key == null) 0f else HonkRoom)
                key?.invoke()
            }
        }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            row()
            val room = sizes.panel - shots - 16f
            Column(Modifier.width(room.dp).height(ShotHeight.dp), Arrangement.SpaceBetween) {
                name(Modifier, room)
                key?.invoke()
            }
        }
    }
}

/** A key that is only for play. */
@Composable
private fun SmallKey(text: String, plastic: Plastic, modifier: Modifier = Modifier, onClick: () -> Unit) =
    ToyKey(text, onClick, modifier, plastic, minHeight = 44.dp, sides = 20.dp)

private const val ShotWidth = 58f
private const val ShotHeight = 94f
private const val ShotGap = 10f
private val ShotSide = Color(0xFF0F2499)

/** How much lighter than the chapter's ground a phone's screen is until its picture is there: unpainted, as the toys are (stage/unpainted.js). */
private const val Unpainted = 0.22f

/**
 * Where the app is in the EV app's store pictures, which show a phone on a page: from edge to edge and down to the foot, as parts
 * of the whole. scenes/apps.js cuts out the same.
 */
private val StoreScreen = Rect(67f / 405f, 257f / 720f, 338f / 405f, 1f)

/** One of an app's screens as a small phone, called [name]. Without an [onClick] it is only a picture. */
@Composable
private fun Shot(screen: Screenshot, name: String, chosen: Boolean, onClick: (() -> Unit)?) {
    val image = imageResource(screen.image)
    val part = if (screen.aspect > 0.5f) StoreScreen else Rect(0f, 0f, 1f, 1f)
    val source = remember { MutableInteractionSource() }
    val picked = chosen && onClick != null
    val down = animateFloatAsState(if (picked) 4f else 0f, timed(140))
    // Compose has an empty one until the file is there. One that is there from the start doesn't fade in.
    val there = animateFloatAsState(if (image.width > 1) 1f else 0f, timed(250))
    val clay = lerp(LocalGround.current.ground, Color.White, Unpainted)
    val under = lit(ShotSide, Night.KeySide)
    val button = if (onClick == null) {
        Modifier.semantics { role = Role.Image }
    } else {
        Modifier.press(source, onClick, role = Role.RadioButton).picked(chosen)
    }
    Spacer(
        Modifier
            .semantics { contentDescription = name }
            .then(button)
            .graphicsLayer { translationY = down.value.dp.toPx() }
            .focusRing(source, 13.dp)
            .size(ShotWidth.dp, ShotHeight.dp)
            .drawBehind {
                val corner = CornerRadius(13.dp.toPx())
                drawRoundRect(under, Offset(0f, (5f - down.value).dp.toPx()), size, corner)
                val ring = down.value.dp.toPx()
                if (ring > 0f) {
                    val around = Size(size.width + ring * 2, size.height + ring * 2)
                    drawRoundRect(Toy.Butter, Offset(-ring, -ring), around, CornerRadius(corner.x + ring))
                }
                drawRoundRect(Toy.Ink, cornerRadius = corner)
                val edge = 3.dp.toPx()
                val glass = Rect(edge, edge, size.width - edge, size.height - edge)
                val inside = Path().apply { addRoundRect(RoundRect(glass, CornerRadius(corner.x - edge))) }
                clipPath(inside) {
                    if (there.value < 1f) drawRect(clay, glass.topLeft, glass.size)
                    if (image.width > 1) picture(image, part, glass, there.value)
                }
            },
    )
}

/** Fills [to] with the upper end of [part] of the [image], from side to side. */
private fun DrawScope.picture(image: ImageBitmap, part: Rect, to: Rect, alpha: Float) {
    val wide = part.width * image.width
    val tall = minOf(wide * to.height / to.width, part.height * image.height)
    drawImage(
        image,
        srcOffset = IntOffset((part.left * image.width).roundToInt(), (part.top * image.height).roundToInt()),
        srcSize = IntSize(wide.roundToInt(), tall.roundToInt()),
        dstOffset = IntOffset(to.left.roundToInt(), to.top.roundToInt()),
        dstSize = IntSize(to.width.roundToInt(), to.height.roundToInt()),
        alpha = alpha,
        filterQuality = FilterQuality.Medium,
    )
}

/* ---- The staff badge ------------------------------------------------------------------------- */

/** Which side of the badge shows. [onFifth] is for the visitor who has turned it five times. */
@Stable
internal class BadgeState(private val stage: Stage, private val onFifth: () -> Unit) {
    var side by mutableIntStateOf(0)
        private set
    private var turns = 0

    /** Tells the badge what its sides say: who I was in each of the two [halves] of the job. */
    fun print(halves: List<JobHalf>) =
        stage.set(BadgeScene, "sides", halves.joinToString("\n") { "${it.kind}|${it.role}|${it.dates}" })

    /** The key of [side] was pressed. The badge gets a push even if that is the one it shows. */
    fun press(side: Int) {
        turned(side)
        stage.set(BadgeScene, "turn", "$side,key")
    }

    /** The words about [side] came by. That is no turn of the visitor's. */
    fun read(side: Int) {
        if (side == this.side) return
        this.side = side
        stage.set(BadgeScene, "turn", "$side,scroll")
    }

    fun report(name: String, value: String) {
        if (name == "side") turned(value.toIntOrNull() ?: return)
    }

    /** Has it hang there as at first, and swing in again. */
    fun forget() {
        stage.set(BadgeScene, "turn", "0,scroll")
        stage.set(BadgeScene, "swung", "")
    }

    private fun turned(to: Int) {
        if (to != side && ++turns == 5) onFifth()
        side = to
    }
}

/** How the job began, and its two halves, each on a card. The badge hangs beside them and turns to the one that is being read. */
@Composable
private fun Tale(page: ToyPageState, story: ChapterText, halves: List<JobHalf>) {
    val stage = page.stage
    val m = LocalToyMetrics.current
    val ground = LocalGround.current
    val quirks = LocalQuirks.current
    val flat = stage.status(BadgeScene) == SceneStatus.Off
    val sizes = remember(m, flat) { TaleSizes(m, flat) }
    val badge = remember(stage, quirks) { BadgeState(stage) { quirks.say(AppsCopy.SameBadge) } }
    val told = remember(stage) { Told(stage, BadgeScene) }
    DisposableEffect(badge, halves) {
        badge.print(halves)
        onDispose(badge::forget)
    }

    // Where the tale starts down the chapter, in pixels, and its cards down the tale, in dp.
    var start by remember { mutableIntStateOf(0) }
    var cards by remember { mutableStateOf(emptyList<Rect>()) }
    val stays = sizes.wide && !flat
    LaunchedEffect(page, badge, stays, m.height) {
        if (!stays) return@LaunchedEffect
        snapshotFlow {
            val top = (page.scroll.value - page.topOf(ToySection.Apps) - start) / page.density
            cardAt(top + m.height / 2, cards)
        }.collect { if (it != null) badge.read(it) }
    }

    Layout(
        content = {
            if (!flat) BadgeWindow(stage, badge, halves, sizes)
            val over = Modifier.zIndex(1f)
            val first = LocalToyType.current.h3
                .copy(ground.ink, sizes.first.sp, lineHeight = 1.04.em, letterSpacing = (-0.022).em)
            ToyText(AppsCopy.joined(story), first, over, balance = true, room = sizes.room)
            HalfCard(halves[0], sizes, Plastic(Toy.Sky, Toy.Ink, SkySide).card(), over)
            HalfCard(halves[1], sizes, Plastic(Toy.Persimmon, Toy.Ink, PersimmonSide).card(), over)
        },
        Modifier.padding(top = sizes.above.dp).fillMaxWidth().onPlaced { start = it.positionInParent().y.roundToInt() },
    ) { measurables, constraints ->
        val words = measurables.takeLast(3).map { it.measure(wide(sizes.room)) }
        val at = sizes.place(inDp(words[0].height), words.drop(1).map { inDp(it.height) })
        val window = if (flat) null else measurables[0].measure(Constraints.fixed(constraints.maxWidth, px(sizes.badge)))
        val height = px(at.height)
        cards = at.cards
        if (window != null) told.set("frame", sizes.told)
        layout(constraints.maxWidth, height) {
            // Reading how far the page is scrolled places all of this again for every pixel, so only a badge that stays does it.
            fun passed() = page.scroll.value - page.topOf(ToySection.Apps) - start
            window?.place(0, if (stays) pinnedAt(passed(), height - window.height) else px(at.badge))
            put(words[0], at.first)
            words.drop(1).forEachIndexed { i, card -> put(card, at.cards[i].topLeft) }
        }
    }
}

private val SkySide = Color(0xFF8DB4DC)
private val PersimmonSide = Color(0xFFB8371A)

/** The badge on its lanyard, and the two keys that turn it to one of the two [halves]. */
@Composable
private fun BadgeWindow(stage: Stage, badge: BadgeState, halves: List<JobHalf>, sizes: TaleSizes) {
    SceneWindow(stage, BadgeScene, label = remember(halves) { AppsCopy.badgeScene(halves) }, onEvent = badge::report) {
        Row(
            Modifier
                .layout { measurable, constraints ->
                    val keys = measurable.measure(Constraints())
                    layout(constraints.maxWidth, keys.height) { keys.place(px(sizes.middle) - keys.width / 2, px(sizes.keysTop)) }
                }
                .selectableGroup()
                .semantics { contentDescription = AppsCopy.SidesLabel }
                .tray(),
            Arrangement.spacedBy(TrayGap.dp),
        ) {
            halves.forEachIndexed { i, half ->
                val down = i == badge.side
                LatchKey(half.kind, down, { badge.press(i) }, Modifier.picked(down), SideColours[i], Role.RadioButton)
            }
        }
    }
}

private val SideColours = listOf(Plastic(Toy.Sky, Toy.Ink), Plastic(Toy.Persimmon, Toy.Ink))

/** One [half] of the job on a card as thick as a key. */
@Composable
private fun HalfCard(half: JobHalf, sizes: TaleSizes, plastic: Plastic, modifier: Modifier) {
    val type = LocalToyType.current
    val room = sizes.room - sizes.edge * 2
    Column(
        modifier
            .drawBehind {
                val corner = CornerRadius(sizes.corner.dp.toPx())
                drawRoundRect(plastic.side, Offset(0f, 12.dp.toPx()), size, corner)
                drawRoundRect(plastic.cap, cornerRadius = corner)
            }
            .padding(sizes.edge.dp),
    ) {
        val kind = type.big.copy(color = plastic.on, fontSize = sizes.kind.sp, lineHeight = 0.95.em, letterSpacing = (-0.03).em)
        ToyText(half.kind, kind, heading = true, balance = true, room = room)

        val who = type.body.copy(fontSize = sizes.who.sp, lineHeight = 1.5.em)
        val role = @Composable { BasicText(half.role, style = who.copy(fontWeight = FontWeight.Bold), softWrap = false) }
        val dates = @Composable { BasicText(half.dates, style = who, softWrap = false) }
        if (sizes.m.small) {
            Column(Modifier.padding(top = 14.dp), Arrangement.spacedBy(2.dp)) {
                role()
                dates()
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), Arrangement.SpaceBetween) {
                role()
                dates()
            }
        }
        ToyText(half.lead, type.lead, Modifier.padding(top = sizes.gap.dp).saying(half.lead), maxCh = 56f, room = room)
        val list = Modifier.semantics { collectionInfo = CollectionInfo(rowCount = half.points.size, columnCount = 1) }
        Column(list.padding(top = sizes.gap.dp)) {
            half.points.forEachIndexed { i, point ->
                val rule = Modifier.fillMaxWidth().drawBehind { drawRect(plastic.on, size = Size(size.width, 2.dp.toPx()), alpha = 0.16f) }
                val line = type.lead.copy(
                    color = plastic.on,
                    fontSize = sizes.point.sp,
                    lineHeight = 1.2.em,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.01).em,
                )
                Box(rule.padding(top = 16.dp, bottom = if (i == half.points.lastIndex) 0.dp else 14.dp)) {
                    ToyText(point, line, Modifier.saying(point), balance = true, room = room)
                }
            }
        }
    }
}

/** Says [text] without what only keeps its lines together. */
private fun Modifier.saying(text: String): Modifier = semantics { this.text = AnnotatedString(AppsCopy.spoken(text)) }

/* ---- The card reader --------------------------------------------------------------------------- */

/** How far the payment is, as the scene tells it. */
@Stable
internal class ReaderState(private val stage: Stage) {
    /** The key stays down until the receipt is out. */
    var busy by mutableStateOf(false)
        private set

    /** Somebody has paid before. */
    var paid by mutableStateOf(false)
        private set
    var line by mutableStateOf(AppsCopy.line("ready"))
        private set
    private val presses = Presses(stage, ReaderScene)

    fun pay() = presses.press("pay")

    fun sceneIs(status: SceneStatus) = presses.sceneIs(status)

    /** Has nobody have paid. The stage would remember the receipt longer than this does. */
    fun forget() = stage.set(ReaderScene, "paid", "")

    fun report(name: String, value: String) {
        if (name != "state") return
        busy = value != "ready" && value != "done"
        paid = value == "done" || (paid && value != "ready")
        // The card is only on its way: nothing new to say.
        if (value != "tapped") line = AppsCopy.line(value)
    }
}

private enum class LessonPart { Headline, Words, Reader }

/** What shipping taught me, with a card reader that shows it. */
@Composable
private fun Lesson(page: ToyPageState, story: ChapterText) {
    val stage = page.stage
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val ground = LocalGround.current
    val status = stage.status(ReaderScene)
    val flat = status == SceneStatus.Off
    val sizes = remember(m, flat) { LessonSizes(m, flat) }
    val reader = remember(stage) { ReaderState(stage) }
    val told = remember(stage) { Told(stage, ReaderScene) }
    LaunchedEffect(reader, status) { reader.sceneIs(status) }
    DisposableEffect(reader) { onDispose(reader::forget) }

    if (!flat) ReadLast(LessonTag, last = ReaderTag)
    Layout(
        content = {
            val over = Modifier.zIndex(1f)
            val headline = type.big.copy(color = ground.ink, fontSize = sizes.headline.sp, lineHeight = 1.em)
            ToyText(
                AppsCopy.lesson(story),
                headline,
                over.layoutId(LessonPart.Headline),
                heading = true,
                balance = true,
                room = sizes.headlineRoom,
            )
            Column(over.layoutId(LessonPart.Words), Arrangement.spacedBy(26.dp)) {
                ToyText(AppsCopy.callback(story), type.lead.copy(color = ground.ink), maxCh = 56f, room = sizes.lead)
                if (!flat) Payment(reader, sizes)
                LinkedText(
                    AppsCopy.Also,
                    AppsCopy.AlsoLink,
                    type.body.copy(color = ground.soft),
                    { page.open(ToySection.Frames) },
                    maxCh = 46f,
                    room = sizes.words,
                )
            }
            if (!flat) {
                val window = Modifier.layoutId(LessonPart.Reader).testTag(ReaderTag)
                SceneWindow(stage, ReaderScene, window, AppsCopy.ReaderScene, reader::report)
            }
        },
        Modifier.padding(top = sizes.above.dp).fillMaxWidth().testTag(LessonTag),
    ) { measurables, constraints ->
        val parts = measurables.associateBy { it.layoutId }
        val headline = parts.getValue(LessonPart.Headline).measure(wide(sizes.headlineRoom))
        val words = parts.getValue(LessonPart.Words).measure(wide(sizes.words))
        val at = sizes.place(inDp(headline.height), inDp(words.height))
        val window = parts[LessonPart.Reader]?.measure(at.reader.fixed(this))
        layout(constraints.maxWidth, px(at.height)) {
            put(headline, at.headline)
            put(words, at.words)
            if (window != null) {
                put(window, at.reader.topLeft)
                told.set("close", if (sizes.close) 1f else 0f)
                told.set("frame", sizes.frame(at.reader).told)
            }
        }
    }
}

/** The key that pays, and what became of the payment. */
@Composable
private fun Payment(reader: ReaderState, sizes: LessonSizes) {
    val type = LocalToyType.current
    val ink = LocalGround.current.ink
    val room = if (sizes.beside) null else sizes.words
    val key = @Composable {
        LatchKey(
            if (reader.paid) AppsCopy.PayAgain else AppsCopy.TapCard,
            down = reader.busy,
            onClick = reader::pay,
            Modifier,
            Plastic(Toy.Butter, Toy.Ink),
            style = type.key.copy(fontSize = 18.sp),
            minHeight = 60.dp,
            sides = 28.dp,
            corner = 20.dp,
        )
    }
    val line = @Composable { modifier: Modifier ->
        Box(modifier.heightIn(min = 43.5.dp), Alignment.CenterStart) {
            val style = type.small.copy(ink, fontWeight = FontWeight.SemiBold, lineHeight = 1.4.em)
            ToyText(reader.line, style, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, room = room)
        }
    }
    if (sizes.beside) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
            key()
            line(Modifier.weight(1f))
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            key()
            line(Modifier)
        }
    }
}
