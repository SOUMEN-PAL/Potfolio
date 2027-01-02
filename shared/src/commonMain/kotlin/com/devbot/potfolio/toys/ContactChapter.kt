package com.devbot.potfolio.toys

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.content.BeaconCopy
import com.devbot.potfolio.content.ContactCopy
import com.devbot.potfolio.content.ContactLink
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.Profile
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.PointerAct
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.evenLeading
import com.devbot.potfolio.stage.panelBehind
import kotlin.math.abs
import kotlinx.coroutines.delay

private val Scene = ToySection.Contact.id

/**
 * The last chapter: where to write to, on a panel of large keys. From behind it parts of all the other chapters fall into a
 * toy box, whose front is the page's foot.
 */
@Composable
internal fun ContactChapter(page: ToyPageState, portfolio: Portfolio) {
    val m = LocalToyMetrics.current
    val status = page.stage.status(Scene)
    val flat = status == SceneStatus.Off
    val sizes = remember(m, flat) { ContactSizes(m, flat) }
    val pile = remember(page.stage) { PileState(page.stage) }
    val profile = portfolio.profile
    val links = remember(profile) { ContactCopy.links(profile) }
    val found = LocalQuirks.current.found.toList()
    LaunchedEffect(pile, found) { pile.guests(found) }
    LaunchedEffect(pile, status) { if (status != SceneStatus.Ready) pile.rest() }
    // Should the page ever be put up anew, it starts from the beginning, and all ten may dance again.
    DisposableEffect(pile) { onDispose(pile::forget) }
    ToyChapter(page, ToySection.Contact) { Contact(page, pile, profile, links, sizes) }
}

/** What the scene tells about the pile, and what the page has it do. */
@Stable
internal class PileState(private val stage: Stage) {
    /** A part is in the visitor's hand. */
    var held by mutableStateOf(false)
        private set

    /** How far the box has jumped up, in dp. */
    var jolt by mutableFloatStateOf(0f)
        private set

    /** Pip is on his way through the air. */
    var flying by mutableStateOf(false)
        private set

    /** Where the part is that the keyboard is on, in dp in the window onto the scene. */
    var part by mutableStateOf<Rect?>(null)
        private set

    /** What is to be read out, and how many times something was. */
    var line by mutableStateOf("")
        private set
    var said by mutableIntStateOf(0)
        private set

    /** What the small Pips say. */
    private var guests = emptyList<String>()
    private val told = Told(stage, Scene)

    init {
        told.set("tags", ContactCopy.Tags.entries.joinToString("\n") { "${it.key}=${it.value}" })
    }

    /** One small Pip joins the pile for every chapter he was [found] in. */
    fun guests(found: List<ToySection>) {
        guests = found.map(ContactCopy::foundIn)
        told.set("guests", guests.joinToString("\n"))
    }

    /** "shake", "copied", or what the keyboard does with the parts: see scenes/contact.js. */
    fun press(key: String) = stage.set(Scene, "press", key)

    /** The scene is gone, maybe in the middle of a shake or with a part in the visitor's hand. It won't say any more that this is over. */
    fun rest() {
        held = false
        jolt = 0f
        flying = false
        part = null
    }

    /** Has the scene start anew. The stage would remember it longer than the page does. */
    fun forget() = stage.set(Scene, "partied", "")

    fun report(name: String, value: String) {
        when (name) {
            "held" -> held = value.toFloatOrNull() == 1f
            "jolt" -> jolt = value.toFloatOrNull() ?: 0f
            "flying" -> flying = value.toFloatOrNull() == 1f
            "part" -> part = rects(value.substringAfter(';')).firstOrNull()
            "say" -> {
                val kid = value.removePrefix("kid").toIntOrNull()
                line = (if (kid != null) guests.getOrNull(kid) else ContactCopy.Tags[value]) ?: return
                said++
            }
        }
    }
}

@Composable
private fun Contact(page: ToyPageState, pile: PileState, profile: Profile, links: List<ContactLink>, sizes: ContactSizes) {
    val stage = page.stage
    val type = LocalToyType.current
    val ground = LocalGround.current
    val status = stage.status(Scene)
    val told = remember(stage) { Told(stage, Scene) }

    val measurer = rememberTextMeasurer()
    val heading = type.h2.copy(
        color = ground.ink,
        fontSize = sizes.title.sp,
        lineHeight = ContactSizes.TitleLine.em,
        letterSpacing = (-0.032).em,
    )
    val face = type.h2.copy(color = Toy.Ink, lineHeight = sizes.addressLine.em, letterSpacing = (-0.03).em)
    val address = remember(measurer, face, sizes, profile) {
        val lines = if (sizes.phone) ContactCopy.parts(profile.email) else listOf(profile.email)
        lines to sizes.address(lines.maxOf { measurer.ems(it, face) })
    }
    val size = address.second
    val copying = remember { Copying() }
    LaunchedEffect(copying.times) { copying.fade() }
    // Where the pile is, in the window onto it. The keyboard goes there before there is any part to go to.
    var seen by remember { mutableStateOf(Rect.Zero) }

    // On the panel and on the box, whatever the keyboard is on has a white ring.
    CompositionLocalProvider(LocalGround provides remember(ground) { ground.copy(ink = Toy.White) }) {
        Layout(
            content = {
                val out = sizes.room + sizes.titleOut
                ToyText(ContactCopy.Heading, heading, heading = true, balance = true, room = out)
                PileWindow(stage, pile, status)
                PanelShadow(sizes)
                Panel(sizes)
                Mail(profile.email, address.first, face.copy(fontSize = size.sp), copying.byHand, sizes)
                CopyKey(profile.email, copying, sizes) { pile.press("copied") }
                for (link in links) SmallKey(link, sizes)
                PileLabel(status)
                BoxFront(stage, status)
                Tape(pile, sizes)
                Names(profile, pile, sizes)
                ShakeKey(pile, sizes)
                BackToTop(page, pile, sizes)
                PileKeys(page, pile, status, seen = { seen })
                Spoken(pile)
            },
            Modifier.fillMaxWidth(),
        ) { measurables, constraints ->
            val any = Constraints()
            val parts = measurables.iterator()
            val title = parts.next().measure(wide(sizes.room + sizes.titleOut))
            val window = parts.next()
            val shadow = parts.next()
            val panel = parts.next()
            val keys = List(links.size + 2) { parts.next() }
            val label = parts.next()
            val front = parts.next()
            val tape = parts.next().measure(any)
            val names = parts.next()
            val shake = parts.next()
            val back = parts.next().measure(any)
            val overlay = parts.next()
            val spoken = parts.next().measure(any)

            val link = Size(inDp(back.width) - LinkOut.width * 2, inDp(back.height) - LinkOut.height * 2)
            val who = names.measure(Constraints(maxWidth = px(sizes.footRoom(link.width))))
            val at = sizes.place(inDp(title.height), size, links.size, Size(inDp(who.width), inDp(who.height)), link)
            val whole = at.window ?: Rect.Zero
            val pileAt = at.pile(sizes.edge) ?: Rect.Zero
            seen = pileAt
            // The scene goes by where the page has put things, which is on whole pixels.
            if (at.window != null) {
                told.set("panel", listOf(at.panel.left, at.panel.right, at.panel.height + sizes.edge).joinToString(",") { fixed(it, 1) })
                told.set("foot", sizes.front(at, inDp(tape.width), inDp(tape.height)))
            }
            layout(constraints.maxWidth, px(at.foot.bottom)) {
                put(title, at.heading)
                put(window.measure(whole.fixed(this@Layout)), whole.topLeft)
                put(shadow.measure(at.panel.fixed(this@Layout)), at.panel.topLeft)
                put(panel.measure(at.panel.fixed(this@Layout)), at.panel.topLeft)
                keys.forEachIndexed { i, key -> put(key.measure(at.keys[i].fixed(this@Layout)), at.keys[i].topLeft) }
                put(label.measure(pileAt.fixed(this@Layout)), whole.topLeft + pileAt.topLeft)
                put(front.measure(at.foot.fixed(this@Layout)), at.foot.topLeft)
                at.tape?.let { put(tape, it) }
                put(who, at.names)
                at.shake?.let { put(shake.measure(it.fixed(this@Layout)), it.topLeft) }
                put(back, at.back - Offset(LinkOut.width, LinkOut.height))
                put(overlay.measure(whole.fixed(this@Layout)), whole.topLeft)
                put(spoken, at.panel.topLeft)
            }
        }
    }
}

/** The window onto the box and what falls into it. The panel and the words on the box lie over it. */
@Composable
private fun PileWindow(stage: Stage, pile: PileState, status: SceneStatus) {
    if (status == SceneStatus.Off) return Spacer(Modifier)
    SceneWindow(stage, Scene, onEvent = pile::report) { Spacer(Modifier.matchParentSize().picksUp(stage) { pile.held }) }
}

/**
 * Hands a finger over to the scene. One that rests on a part for a moment picks it up, and the scene says so: from then on it
 * is the part's, and moves it wherever it goes. One that goes sideways picks it up at once, and one that goes up or down
 * before that scrolls the page. The mouse is none of this one's business.
 */
private fun Modifier.picksUp(stage: Stage, held: () -> Boolean): Modifier = pointerInput(stage) {
    awaitEachGesture {
        val down = awaitFirstDown()
        if (down.type != PointerType.Touch) return@awaitEachGesture
        down.consume()
        var at = down.position
        fun tell(act: PointerAct) = stage.pointer(Scene, act, at.x / density, at.y / density, touch = true)
        tell(PointerAct.Down)
        var mine = false
        var lifted = false
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            mine = mine || held()
            if (change.isConsumed && !mine) break
            at = change.position
            if (change.changedToUpIgnoreConsumed()) {
                change.consume()
                lifted = true
                break
            }
            val by = at - down.position
            if (!mine && by.getDistance() > Resting * density) {
                if (abs(by.x) <= abs(by.y)) break
                mine = true
            }
            if (mine) change.consume()
            tell(PointerAct.Move)
        }
        tell(if (lifted) PointerAct.Up else PointerAct.Cancel)
    }
}

/** How far a finger may stray and still be at rest, in dp. The scene has the same. */
private const val Resting = 6f

/** It has a layer of its own, which is kept, or all of it would be blurred again for every frame of a scroll. */
@Composable
private fun PanelShadow(sizes: ContactSizes) {
    val low = sizes.edge < 10f
    val soft = Shadow(
        radius = if (low) 34.dp else 40.dp,
        color = lit(Color(0xFF4A1507), Color.Black).copy(alpha = 0.5f),
        spread = (-8).dp,
        offset = DpOffset(0.dp, if (low) 20.dp else 26.dp),
    )
    Spacer(Modifier.graphicsLayer().softShadow(RoundedCornerShape(sizes.corner.dp), soft))
}

/** What the keys are set in. Nothing goes through it to the scene behind. */
@Composable
private fun Panel(sizes: ContactSizes) {
    val cap = lit(Toy.Ink, Night.card(Toy.Ink))
    Spacer(
        Modifier
            .outlined(corner = sizes.corner.dp)
            .pointerInput(Unit) {}
            .drawBehind {
                val round = CornerRadius(sizes.corner.dp.toPx())
                drawRoundRect(Color.Black, Offset(0f, sizes.edge.dp.toPx()), size, round)
                drawRoundRect(PanelLight, cornerRadius = round)
                val line = 1.dp.toPx()
                drawRoundRect(cap, Offset(0f, line), Size(size.width, size.height - line), round)
            },
    )
}

/** Along the panel's upper edge. */
private val PanelLight = mix(Toy.Ink, Color.White, 0.16f)

/** The address, which is the widest key and starts a mail. [marked] is while the visitor has to copy it themselves. */
@Composable
private fun Mail(email: String, lines: List<String>, style: TextStyle, marked: Boolean, sizes: ContactSizes) {
    val ask = LocalToyType.current.key.copy(color = Toy.Ink, fontSize = sizes.ask.sp, lineHeight = ContactSizes.AskLine.em)
    ToyKey(
        { mailTo(email) },
        Modifier.outlined(corner = sizes.mailCorner.dp).semantics { contentDescription = "${ContactCopy.Ask} $email" },
        // With the light off it is the one that glows.
        if (LocalNight.current) Plastic.Ink else Plastic.White,
        sides = sizes.mailSides.dp,
        corner = sizes.mailCorner.dp,
    ) {
        Box(Modifier.weight(1f).align(Alignment.Top).clearAndSetSemantics { }) {
            Column(Modifier.padding(top = (sizes.mailTop + sizes.addressTop(style.fontSize.value)).dp)) {
                for (line in lines) {
                    val mark = if (marked) Modifier.drawBehind { drawRect(Toy.Butter) } else Modifier
                    BasicText(line, Modifier.evenLeading(style).then(mark), style, softWrap = false)
                }
            }
            BasicText(ContactCopy.Ask, Modifier.padding(top = sizes.mailTop.dp), ask, softWrap = false)
        }
    }
}

@Composable
private fun CopyKey(email: String, copying: Copying, sizes: ContactSizes, onCopied: () -> Unit) {
    val type = LocalToyType.current
    val style = type.h2.copy(
        fontSize = sizes.copy.sp,
        lineHeight = 1.05.em,
        letterSpacing = (-0.02).em,
        textAlign = TextAlign.Center,
    )
    ToyKey(
        {
            copyLine(email) { copied ->
                copying.done(copied)
                if (copied) onCopied()
            }
        },
        Modifier.outlined(corner = sizes.copyCorner.dp).semantics { liveRegion = LiveRegionMode.Polite },
        Butter,
        style,
        sides = 8.dp,
        corner = sizes.copyCorner.dp,
    ) {
        val spoken = copying.word ?: "${BeaconCopy.Copy}, $email"
        BasicText(copying.word ?: BeaconCopy.Copy, Modifier.evenLeading(it).clearAndSetSemantics { text = AnnotatedString(spoken) }, it)
    }
}

private val Butter = Plastic(Toy.Butter, Toy.Ink)

@Composable
private fun SmallKey(link: ContactLink, sizes: ContactSizes) {
    val type = LocalToyType.current
    val name = type.h2.copy(fontSize = sizes.name.sp, lineHeight = sizes.nameLine.em, letterSpacing = (-0.025).em)
    val who = type.body.copy(fontSize = sizes.who.sp, lineHeight = ContactSizes.WhoLine.em, fontWeight = FontWeight.SemiBold)
    val plastic = Plastics[link.name] ?: Lilac
    ToyKey(
        opens(link.url),
        Modifier.outlined(corner = sizes.keyCorner.dp),
        plastic,
        sides = sizes.keySides.dp,
        corner = sizes.keyCorner.dp,
    ) { KeyWords(link, name.copy(color = plastic.on), who.copy(color = plastic.on), sizes) }
}

/** The name and who I am there: over each other, or at the two ends of the key. */
@Composable
private fun RowScope.KeyWords(link: ContactLink, name: TextStyle, who: TextStyle, sizes: ContactSizes) {
    val words = Modifier.weight(1f).padding(top = sizes.keyDrop.dp)
    if (sizes.stacked) {
        Column(words, Arrangement.spacedBy(1.dp)) {
            BasicText(link.name, Modifier.evenLeading(name), name, softWrap = false)
            BasicText(link.who, style = who, softWrap = false)
        }
    } else {
        Row(words, Arrangement.SpaceBetween, Alignment.CenterVertically) {
            BasicText(link.name, Modifier.evenLeading(name), name, softWrap = false)
            BasicText(link.who, style = who, softWrap = false)
        }
    }
}

private val Lilac = Plastic(Color(0xFFCDBDFF), Toy.Ink)
private val Plastics = mapOf(
    "GitHub" to Plastic(Toy.Sky, Toy.Ink),
    "LinkedIn" to Plastic(Toy.Cobalt, Toy.White),
    "Medium" to Plastic(Color(0xFFFFB5CC), Toy.Ink),
)

/** What the pile shows, for those who can't see it. */
@Composable
private fun PileLabel(status: SceneStatus) {
    Box { if (status != SceneStatus.Off) SceneLabel(ContactCopy.PileScene) }
}

/**
 * The box's front wall. The scene has one of its own, which takes over once it is there. Behind that is another flat one, below
 * its rim: if the browser takes the graphics away, the white words still stand on something dark.
 */
@Composable
private fun BoxFront(stage: Stage, status: SceneStatus) {
    val wall = lit(Toy.Ink, Night.card(Toy.Ink))
    Spacer(
        Modifier
            .drawBehind { if (status != SceneStatus.Ready) drawRect(wall) }
            .padding(top = 12.dp)
            .panelBehind(stage, Scene, "front", wall, 0.dp),
    )
}

/** What is on the front of the box jumps with it. */
private fun Modifier.jolted(pile: PileState): Modifier = graphicsLayer { translationY = -pile.jolt * density }

/** Masking tape across the rim, the way everybody labels a box. */
@Composable
private fun Tape(pile: PileState, sizes: ContactSizes) {
    if (sizes.flat) return Spacer(Modifier)
    val type = LocalToyType.current
    val style = type.body.copy(color = Color(0xFF3E3318), fontSize = sizes.tape.sp, lineHeight = 1.3.em, fontWeight = FontWeight.SemiBold)
    val large = type.h2.toSpanStyle().copy(color = Toy.Ink, fontSize = sizes.tape.sp, letterSpacing = (-0.02).em)
    val tape = lit(Color(0xFFF3E7C4), Color(0xFFCFC29C))
    val words = remember(large) {
        buildAnnotatedString {
            withStyle(large) { append(ContactCopy.Tape) }
            append(" ${ContactCopy.TapeSmall}")
        }
    }
    Box(
        Modifier
            .jolted(pile)
            .graphicsLayer {
                rotationZ = -ContactSizes.TapeTurn
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .outlined()
            .dropShadow(TornTape, Shadow(4.dp, Color.Black.copy(alpha = 0.4f), offset = DpOffset(0.dp, 3.dp)))
            .drawBehind { drawOutline(TornTape.createOutline(size, layoutDirection, this), tape) }
            .padding(start = sizes.tapeSides.dp, end = sizes.tapeSides.dp, top = sizes.tapeTop.dp, bottom = (sizes.tapeTop + 1f).dp),
    ) { BasicText(words, style = style, softWrap = false) }
}

/** Straight along its sides and torn off at both ends. */
private object TornTape : Shape {
    /** How far in each point is, in dp, and how far down. Down the right end, then up the left. */
    private val Right = listOf(0f to 0f, 6f to 0.14f, 0f to 0.29f, 7f to 0.43f, 0f to 0.58f, 5f to 0.72f, 0f to 0.86f, 6f to 1f)
    private val Left = listOf(5f to 1f, 0f to 0.85f, 6f to 0.7f, 0f to 0.56f, 7f to 0.42f, 1f to 0.28f, 6f to 0.13f, 0f to 0f)

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val right = Right.map { (x, y) -> Offset(size.width - x * density.density, size.height * y) }
        val left = Left.map { (x, y) -> Offset(x * density.density, size.height * y) }
        return Outline.Generic(Path().apply { addPoints(right + left) })
    }

    private fun Path.addPoints(points: List<Offset>) {
        points.forEachIndexed { i, at -> if (i == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y) }
        close()
    }
}

/** Whose box this is. */
@Composable
private fun Names(profile: Profile, pile: PileState, sizes: ContactSizes) {
    val body = LocalToyType.current.body.copy(lineHeight = 1.4.em)
    val name = body.copy(color = Toy.White, fontSize = sizes.footName.sp, fontWeight = FontWeight.Bold)
    val place = body.copy(color = Color(0xFFD3D6DB), fontSize = sizes.footText.sp)
    Column(Modifier.jolted(pile), Arrangement.spacedBy(2.dp)) {
        BasicText(ContactCopy.who(profile), Modifier.outlined(words = true), name)
        BasicText(ContactCopy.where(profile), Modifier.outlined(words = true), place)
    }
}

@Composable
private fun ShakeKey(pile: PileState, sizes: ContactSizes) {
    if (sizes.flat) return Spacer(Modifier)
    val style = LocalToyType.current.key.copy(fontSize = 18.sp)
    ToyKey(ContactCopy.Shake, { pile.press("shake") }, Modifier.jolted(pile).outlined(corner = 16.dp), Butter, style)
}

@Composable
private fun BackToTop(page: ToyPageState, pile: PileState, sizes: ContactSizes) {
    val style = LocalToyType.current.key.copy(color = Toy.White, fontSize = sizes.footText.sp, lineHeight = 1.4.em)
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .jolted(pile)
            .press(source, { page.open(ToySection.Top) })
            .padding(horizontal = LinkOut.width.dp, vertical = LinkOut.height.dp)
            .outlined()
            .focusRing(source, corner = 8.dp)
            .height(24.dp),
        Alignment.Center,
    ) { BasicText(ContactCopy.BackToTop, Modifier.underlined(style), style, softWrap = false) }
}

/** How far around the link a finger may hit it. */
private val LinkOut = Size(10f, 11f)

/**
 * The keyboard's way to the parts, and to Pip. All of it lies over the window without taking the pointer from it, and comes
 * after the rest of the page. The pile is one stop: the arrow keys go along it from part to part, and Enter has one hop.
 */
@Composable
private fun PileKeys(page: ToyPageState, pile: PileState, status: SceneStatus, seen: () -> Rect) {
    Box {
        if (status != SceneStatus.Ready) return@Box
        Parts(pile, seen)
        // His ring would hang in the air where he took off.
        Box(Modifier.matchParentSize().graphicsLayer { alpha = if (pile.flying) 0f else 1f }) { HiddenPip(page, ToySection.Contact) }
    }
}

@Composable
private fun BoxScope.Parts(pile: PileState, seen: () -> Rect) {
    var on by remember { mutableStateOf(false) }
    SceneKey(
        ContactCopy.Tape,
        corner = 14.dp,
        onPress = { pile.press("hop") },
        Modifier
            .placed { pile.part?.takeIf { on } ?: Rect(seen().center, radius = 40f) }
            .onFocusChanged {
                if (it.isFocused == on) return@onFocusChanged
                on = it.isFocused
                pile.press(if (on) "here" else "leave")
            }
            .onKeyEvent { event ->
                val way = Ways[event.key] ?: return@onKeyEvent false
                if (event.type == KeyEventType.KeyDown) pile.press(way)
                true
            },
    )
}

private val Ways = mapOf(Key.DirectionLeft to "left", Key.DirectionRight to "right", Key.MoveHome to "first", Key.MoveEnd to "last")

/**
 * Reads out the tag of the part the keyboard is on, once it rests there. The same words a second time have to be another text
 * for the browser: every other one ends with a space.
 */
@Composable
private fun Spoken(pile: PileState) {
    var line by remember { mutableStateOf("") }
    LaunchedEffect(pile.said) {
        delay(350)
        line = if (pile.said % 2 == 0) pile.line else pile.line + "\u00A0"
    }
    Spacer(
        Modifier.size(1.dp).semantics {
            text = AnnotatedString(line)
            liveRegion = LiveRegionMode.Polite
        },
    )
}
