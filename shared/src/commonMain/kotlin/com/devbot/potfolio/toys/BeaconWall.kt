package com.devbot.potfolio.toys

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.content.BeaconCopy
import com.devbot.potfolio.content.ChapterText
import com.devbot.potfolio.content.ToyCopy
import kotlinx.coroutines.delay
import potfolio.shared.generated.resources.Res
import potfolio.shared.generated.resources.gull_past
import potfolio.shared.generated.resources.gull_shut
import potfolio.shared.generated.resources.gull_you
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.random.Random

/** The wall and what goes with it: whether it is frozen, and whether its dialog is up. */
@Stable
internal class BeaconWallState(val pegs: BeaconPegWall, private val still: Boolean, before: BeaconWallState? = null) {
    var frozen by mutableStateOf(false)
        private set

    /** "The wall isn't responding" */
    var asks by mutableStateOf(false)

    /** Something in the wall moves, so it has to be given time. */
    var moving by mutableStateOf(false)
        private set

    /** Goes up with every move of the pegs. Only what draws them reads it, so nothing else is done again. */
    var moves by mutableIntStateOf(0)
        private set

    init {
        // The window has changed, and with it how many pegs are in a row. It is still the same wall.
        if (before != null && before.frozen) {
            pegs.freeze(pegs.cols / 2f, pegs.rows / 2f, still = true)
            frozen = true
            asks = before.asks
        }
    }

    fun push(x: Float, y: Float, hard: Boolean) {
        if (frozen) return
        pegs.push(x, y, hard)
        moving = true
    }

    /** The pegs that were held down have come to rest there, so they need time to come up again. */
    fun lift() {
        pegs.lift()
        moving = true
    }

    /** An unseen hand goes along the pegs, the first time they are seen. */
    fun greet() {
        if (still || frozen) return
        pegs.stroke(pegs = 38f)
        moving = true
    }

    fun freeze(x: Float = pegs.cols / 2f, y: Float = pegs.rows / 2f) {
        if (pegs.state != BeaconPegWall.State.Live) return
        pegs.freeze(x, y, still)
        frozen = true
        moving = true
    }

    fun thaw(close: Boolean = false) {
        pegs.thaw(close, still)
        frozen = false
        asks = false
        moving = true
    }

    fun advance(seconds: Float) {
        moving = pegs.advance(seconds)
        moves++
    }
}

/** The morning it all began, on a dark card: how often our app stopped responding before and after, as pegs to push. */
@Composable
internal fun BeaconWallCard(chapter: ChapterText, room: Float, near: Boolean) {
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val quirks = LocalQuirks.current
    val still = LocalReducedMotion.current
    val screen = LocalDensity.current
    val sizes = remember(m, room) { BeaconWallSizes(m, room) }
    val last = remember { arrayOfNulls<BeaconWallState>(1) }
    val wall = remember(sizes.cols, still) {
        BeaconWallState(BeaconPegWall(sizes.cols, sizes.rows), still, before = last[0]).also { last[0] = it }
    }
    val freeze = remember { FocusRequester() }
    var gullIsSeen by remember { mutableStateOf(false) }
    var wallIsSeen by remember { mutableStateOf(false) }
    LaunchedEffect(wall, wall.moving) {
        if (!wall.moving) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (wall.moving) {
            val now = withFrameNanos { it }
            wall.advance((now - last) / 1e9f / quirks.scale)
            last = now
        }
    }
    LaunchedEffect(wall, wall.frozen) {
        if (!wall.frozen) return@LaunchedEffect
        delay((BeaconPegWall.AsksAfterMillis * quirks.scale).roundToLong())
        wall.asks = true
        delay(((BeaconPegWall.ThawsAfterMillis - BeaconPegWall.AsksAfterMillis) * quirks.scale).roundToLong())
        wall.thaw()
    }
    LaunchedEffect(wall, wallIsSeen) { if (wallIsSeen) wall.greet() }

    val number = type.h2.copy(
        color = Toy.White,
        fontSize = sizes.number.sp,
        lineHeight = BeaconWallSizes.NumberLine.em,
        letterSpacing = (-0.03).em,
    )
    val measurer = rememberTextMeasurer()
    val numbers = remember(measurer, number, screen) {
        listOf(BeaconCopy.Before, BeaconCopy.After)
            .map { measurer.measure(it, number, softWrap = false).size.width / screen.density }
    }
    val at = remember(sizes, screen, numbers) { sizes.place(screen.density, numbers[0]) }
    val ground = LocalGround.current
    val sheet = lit(Toy.Ink, ground.card)
    val dark = remember(ground, sheet) { ground.copy(ground = sheet, ink = Toy.White, soft = CaptionInk, card = TrayPlastic) }

    CompositionLocalProvider(LocalGround provides dark) {
        Column(
            Modifier
                .fillMaxWidth()
                .drawBehind { drawRoundRect(sheet, cornerRadius = CornerRadius(sizes.corner.dp.toPx())) }
                .onKeyEvent { event ->
                    val mine = event.key == Key.Escape && wall.asks
                    if (mine && event.type == KeyEventType.KeyDown) {
                        freeze.requestFocus()
                        wall.thaw()
                    }
                    mine
                }
                .padding(sizes.edge.dp),
        ) {
            val title = type.h2.copy(color = Toy.White, fontSize = sizes.title.sp, lineHeight = 1.04.em)
            ToyText(BeaconCopy.morning(chapter), title, heading = true, balance = true, room = sizes.inner)
            Layout(
                content = {
                    for (i in 0..1) {
                        ToyText(
                            if (i == 0) BeaconCopy.Before else BeaconCopy.After,
                            number,
                            Modifier.clearAndSetSemantics { },
                            room = numbers[i] + 1f,
                        )
                    }
                    Spacer(Modifier.tray(sizes, screen.density).drawBehind { onePeg(sizes) })
                    Pegs(
                        wall,
                        sizes,
                        Modifier.onGloballyPositioned {
                            val shown = it.boundsInWindow().height / it.size.height.coerceAtLeast(1)
                            gullIsSeen = shown >= 0.4f
                            if (shown >= 0.55f) wallIsSeen = true
                        },
                    )
                    GullOnTheWall(wall, near, seen = gullIsSeen)
                    Foot(wall, sizes, freeze)
                    // After the key that freezes the wall, so that it is the next stop from there.
                    NotResponding(wall, freeze)
                },
                Modifier.padding(top = m.fluid(40f, 4.4f, 64f).dp),
            ) { parts, constraints ->
                val texts = parts.take(2).mapIndexed { i, part -> part.measure(wide(numbers[i] + 1f)) }
                val one = parts[2].measure(at.one.fixed(this))
                val pegs = parts[3].measure(at.wall.fixed(this))
                val gull = parts[4].measure(at.gull.fixed(this))
                val foot = parts[5].measure(Constraints.fixedWidth(constraints.maxWidth))
                val dialog = parts[6].measure(wide(minOf(320f, sizes.inner - 24f)))
                val footTop = at.height + m.fluid(20f, 2.2f, 32f)
                layout(constraints.maxWidth, px(footTop) + foot.height) {
                    put(texts[0], at.before)
                    put(texts[1], at.after)
                    put(one, at.one.topLeft)
                    put(pegs, at.wall.topLeft)
                    put(gull, at.gull.topLeft)
                    put(foot, Offset(0f, footTop))
                    put(dialog, at.wall.center - Offset(inDp(dialog.width), inDp(dialog.height)) / 2f)
                }
            }
        }
    }
}

private val CaptionInk = Color(0xFFC4C7C9)
private val TrayPlastic = Color(0xFF2B2D34)

/** A tray of pegs: sunk into the card, with a little light on its lower edge. */
private fun Modifier.tray(sizes: BeaconWallSizes, density: Float): Modifier {
    val corner = (sizes.peg(density) / density * 0.35f + sizes.rim).dp
    return this
        .drawBehind {
            val round = CornerRadius(corner.toPx())
            drawRoundRect(Color(0xFF3B3E47), Offset(0f, 1.dp.toPx()), size, round)
            drawRoundRect(TrayPlastic, cornerRadius = round)
        }
        .sunk(corner, blur = 5.dp, Color.Black.copy(alpha = 0.53f))
}

/** The caption, and the key that does to the wall what our app did to its users. */
@Composable
private fun Foot(wall: BeaconWallState, sizes: BeaconWallSizes, focus: FocusRequester) {
    val caption = LocalToyType.current.body.copy(color = CaptionInk, fontSize = 16.sp, lineHeight = 1.45.em)
    if (sizes.narrow) {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            ToyText(BeaconCopy.Caption, caption, balance = true, maxCh = 56f, room = sizes.inner)
            FreezeKey(wall, Modifier.fillMaxWidth().focusRequester(focus))
        }
    } else {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(40.dp), Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ToyText(BeaconCopy.Caption, caption, balance = true, maxCh = 56f) }
            FreezeKey(wall, Modifier.focusRequester(focus))
        }
    }
}

/** A key that stays down as long as the wall is frozen, and lets it go when it is pressed again. */
@Composable
private fun FreezeKey(wall: BeaconWallState, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.pressedAsState()
    val down = animateFloatAsState(if (pressed || wall.frozen) 5f else if (hovered) 2f else 0f, timed(120))
    Box(
        modifier
            .heightIn(min = 48.dp)
            // A browser says of a switch whether it is on, and not of a key.
            .press(source, { if (wall.frozen) wall.thaw() else wall.freeze() }, role = Role.Switch)
            .picked(wall.frozen)
            .graphicsLayer { translationY = down.value.dp.toPx() }
            .focusRing(source, corner = 16.dp)
            .moulded(Plastic.White.lit()) { down.value }
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(BeaconCopy.Freeze, Modifier.raised(), LocalToyType.current.key, softWrap = false)
    }
}

/**
 * The wall. A mouse over it presses the pegs a little, a press all the way. A finger strokes them
 * sideways; up and down it scrolls the page. A click, or a tap, freezes the wall from there on.
 */
@Composable
private fun Pegs(wall: BeaconWallState, sizes: BeaconWallSizes, modifier: Modifier) {
    val density = LocalDensity.current.density
    val peg = sizes.peg(density)
    val sprites = remember(peg) { PegSprites(peg) }
    Box(
        modifier
            .tray(sizes, density)
            .pointerHoverIcon(if (wall.frozen) PointerIcon("wait") else PointerIcon.Hand)
            .semantics {
                role = Role.Image
                contentDescription = BeaconCopy.Chart
            }
            .pointerInput(wall, peg) {
                fun push(change: PointerInputChange, hard: Boolean) {
                    val pegs = change.position - pegsIn(size.width, size.height, wall.pegs, peg)
                    wall.push(pegs.x / peg, pegs.y / peg, hard)
                }
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: continue
                        if (change.type == PointerType.Touch || change.pressed) continue
                        when (event.type) {
                            // Not when it enters: that comes too when the dialog goes from under a mouse that rests.
                            PointerEventType.Move -> push(change, hard = false)
                            PointerEventType.Exit -> wall.lift()
                        }
                    }
                }
            }
            .pointerInput(wall, peg) {
                fun at(change: PointerInputChange) =
                    (change.position - pegsIn(size.width, size.height, wall.pegs, peg)) / peg.toFloat()
                fun push(change: PointerInputChange) = at(change).let { wall.push(it.x, it.y, hard = true) }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    push(down)
                    var last = down
                    val follow: (PointerInputChange) -> Unit = {
                        last = it
                        it.consume()
                        push(it)
                    }
                    val clicked = if (down.type == PointerType.Touch) {
                        val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> follow(change) }
                        if (start != null) {
                            horizontalDrag(start.id, follow)
                            false
                        } else {
                            // Lifted where it was is a tap; taken by the page is a scroll.
                            currentEvent.changes.firstOrNull { it.id == down.id }?.let { !it.pressed && !it.isConsumed } == true
                        }
                    } else {
                        drag(down.id, follow) && currentEvent.changes.firstOrNull { it.id == down.id }?.let {
                            last = it
                            it.position.x in 0f..size.width.toFloat() && it.position.y in 0f..size.height.toFloat()
                        } == true
                    }
                    wall.lift()
                    if (clicked) at(last).let { wall.freeze(it.x, it.y) }
                }
            },
    ) {
        val paint = remember { Paint().apply { filterQuality = FilterQuality.None } }
        // A layer of its own, or each move of a peg would draw the whole card again.
        Spacer(
            Modifier.fillMaxSize().graphicsLayer().drawBehind {
                wall.moves
                val from = pegsIn(size.width.roundToInt(), size.height.roundToInt(), wall.pegs, peg)
                sprites.draw(this, wall.pegs, IntOffset(from.x.roundToInt(), from.y.roundToInt()), paint)
            },
        )
    }
}

/** Where the first peg starts in a tray so [wide] and [tall], in pixels. The pegs are in the middle, on whole pixels. */
private fun pegsIn(wide: Int, tall: Int, pegs: BeaconPegWall, peg: Int): Offset =
    Offset(((wide - pegs.cols * peg) / 2).toFloat(), ((tall - pegs.rows * peg) / 2).toFloat())

/**
 * This picture, which nothing will be drawn on any more. Skia copies one that may still change each time it is drawn, and
 * hands the copy to the graphics card: four hundred times a frame for the wall.
 */
internal expect fun ImageBitmap.beaconFinished(): ImageBitmap

/** One peg, [wide] pixels wide, at every depth, drawn once in red and once in ice. The wall is made of copies of these. */
private class PegSprites(private val wide: Int) {
    private val warm = sheet(Toy.Persimmon, Color(0xFFA82F14), Color(0xFFFF9A80))
    private val cold = sheet(Color(0xFF8A91A1), Color(0xFF4F5563), Color(0xFFB9BFCC))
    private val one = IntSize(wide, wide)

    private fun sheet(cap: Color, side: Color, light: Color): ImageBitmap {
        val image = ImageBitmap(wide * Across, wide * (Depths / Across))
        val whole = Size(image.width.toFloat(), image.height.toFloat())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), whole) {
            repeat(Depths) { i ->
                val depth = BeaconPegWall.Out + i / (Depths - 1f) * (1f - BeaconPegWall.Out)
                translate((i % Across) * wide.toFloat(), (i / Across) * wide.toFloat()) {
                    clipRect(0f, 0f, wide.toFloat(), wide.toFloat()) {
                        scale(wide / PegUnits, Offset.Zero) { peg(depth, cap, side, light, hole = true) }
                    }
                }
            }
        }
        return image.beaconFinished()
    }

    fun draw(scope: DrawScope, pegs: BeaconPegWall, from: IntOffset, paint: Paint) = scope.drawIntoCanvas { canvas ->
        for (j in 0 until pegs.rows) for (i in 0 until pegs.cols) {
            val k = j * pegs.cols + i
            val down = (pegs.depth[k] - BeaconPegWall.Out) / (1f - BeaconPegWall.Out)
            val deep = (down * (Depths - 1)).roundToInt().coerceIn(0, Depths - 1)
            val source = IntOffset(deep % Across * wide, deep / Across * wide)
            val place = IntOffset(from.x + i * wide, from.y + j * wide)
            val ice = pegs.ice[k]
            paint.alpha = 1f
            if (ice < 0.99f) canvas.drawImageRect(warm, source, one, place, one, paint)
            if (ice > 0.01f) {
                paint.alpha = ice
                canvas.drawImageRect(cold, source, one, place, one, paint)
            }
        }
    }

    private companion object {
        const val Depths = 24
        const val Across = 8
    }
}

/** A peg is drawn on a square so many units wide. */
private const val PegUnits = 24f

private fun DrawScope.peg(depth: Float, cap: Color, side: Color, light: Color, hole: Boolean) {
    fun box(x: Float, y: Float, wide: Float, tall: Float, round: Float, color: Color, alpha: Float = 1f) =
        drawRoundRect(color, Offset(x, y), Size(wide, tall), CornerRadius(round), alpha = alpha)

    val down = depth.coerceAtLeast(0f)
    val top = 1f + 2.7f * depth + down * 0.6f
    val inset = 1.5f + down * 1.5f
    val wide = PegUnits - inset * 2
    if (hole) box(1.1f, 1.6f, 21.8f, 21.8f, 6.4f, Color(0xFF0C0D10))
    box(inset, 3.4f + down * 1.2f, wide, 19.8f - down * 2.4f, 6f, side)
    box(inset, top, wide, 19.4f - down * 1.6f, 6f, cap)
    if (down > 0f) box(inset, top, wide, 19.4f - down * 1.6f, 6f, Color(0xFF100A0C), alpha = 0.55f * down)
    box(5f, top + 2f, 14f, 2.4f, 1.2f, light, alpha = 1f - 0.85f * down)
}

/** The one peg that is 0.1%, in its tray. */
private fun DrawScope.onePeg(sizes: BeaconWallSizes) {
    val peg = sizes.peg(density).toFloat()
    translate((size.width - peg) / 2, (size.height - peg) / 2) {
        scale(peg / PegUnits, Offset.Zero) { peg(0f, Toy.White, Color(0xFF8D9297), Toy.White, hole = false) }
    }
}

private enum class Gaze { Past, You, Shut }

/** The gull followed the visitor down, and stands on the wall. He looks past them, or at them. */
@Composable
private fun GullOnTheWall(wall: BeaconWallState, near: Boolean, seen: Boolean) {
    // The keyboard may get to him before he has landed.
    var focused by remember { mutableStateOf(false) }
    val awaited = seen || focused
    val still = LocalReducedMotion.current
    val quirks = LocalQuirks.current
    val pictures = listOf(Res.drawable.gull_past, Res.drawable.gull_you, Res.drawable.gull_shut).map { rememberPicture(it, near) }
    val here = pictures.all { it != null }
    var landed by remember { mutableStateOf(false) }
    var pose by remember { mutableStateOf(Gaze.Past) }
    var stared by remember { mutableIntStateOf(0) }
    val drop = remember { Animatable(0f) }
    val turn = remember { Animatable(1f) }
    val frozen by rememberUpdatedState(wall.frozen)

    LaunchedEffect(here, awaited) {
        if (!here || !awaited) return@LaunchedEffect
        if (!landed) {
            landed = true
            if (still) drop.snapTo(1f)
        }
        drop.animateTo(1f, tween((850 * (1f - drop.value)).roundToInt(), easing = LinearEasing))
    }
    LaunchedEffect(here, awaited, wall.frozen, stared) {
        if (!here || !awaited) return@LaunchedEffect
        suspend fun rest(millis: Int) = delay((millis * quirks.scale).roundToLong())
        if (wall.frozen) pose = Gaze.You
        if (stared > 0) {
            // Tapped, he looks at whoever it was, and winks.
            pose = Gaze.You
            rest(1_300)
            pose = Gaze.Shut
            rest(260)
            pose = Gaze.You
            rest(1_640)
            stared = 0
        }
        if (still && !frozen) pose = Gaze.Past
        // He looks about for as long as he is seen.
        while (!still) {
            rest(2_100)
            pose = if (frozen || (pose == Gaze.Past && Random.nextFloat() < 0.4f)) Gaze.You else Gaze.Past
        }
    }
    LaunchedEffect(pose) {
        if (still || !landed) return@LaunchedEffect
        turn.snapTo(0f)
        turn.animateTo(1f, tween(240, easing = LinearEasing))
    }
    if (!here) return Spacer(Modifier)

    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .press(source, { stared++ })
            .semantics { contentDescription = BeaconCopy.GullAgain }
            .focusRing(source, corner = 68.dp, color = Toy.White),
    ) {
        Spacer(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val fall = beaconGullFalls(drop.value)
                    val squash = beaconGullTurns(turn.value)
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    translationX = fall.x.dp.toPx()
                    translationY = fall.y.dp.toPx()
                    rotationZ = fall.tilt
                    scaleX = fall.wide * squash.wide
                    scaleY = fall.tall * squash.tall
                    alpha = fall.alpha
                }
                .drawBehind { pictures[pose.ordinal]?.let { beaconPicture(it, Rect(Offset.Zero, size)) } },
        )
    }
}

/** How the gull stands while he moves: [x] and [y] dp from his place, tilted, stretched and see-through. */
internal data class BeaconGullShape(
    val x: Float = 0f,
    val y: Float = 0f,
    val tilt: Float = 0f,
    val wide: Float = 1f,
    val tall: Float = 1f,
    val alpha: Float = 1f,
)

/** He drops in from the upper right, squashes as he lands and gets up again, all while [time] goes from 0 to 1. */
internal fun beaconGullFalls(time: Float): BeaconGullShape {
    fun part(from: Float, to: Float) = ((time - from) / (to - from)).coerceIn(0f, 1f)
    if (time < 0.52f) {
        val left = 1f - CssEase.transform(part(0f, 0.52f))
        return BeaconGullShape(70f * left, -260f * left, 10f * left, alpha = CssEase.transform(part(0f, 0.2f)))
    }
    val squash = EaseOut.transform(part(0.52f, 0.64f))
    val up = EaseInOut.transform(part(0.64f, 0.8f))
    val rest = CssEase.transform(part(0.8f, 1f))
    return BeaconGullShape(
        wide = 1f + 0.14f * squash - 0.19f * up + 0.05f * rest,
        tall = 1f - 0.2f * squash + 0.26f * up - 0.06f * rest,
    )
}

/** Whenever he looks elsewhere he shifts his weight. */
internal fun beaconGullTurns(time: Float): BeaconGullShape {
    val there = if (time < 0.4f) CssEase.transform(time / 0.4f) else 1f - CssEase.transform((time - 0.4f) / 0.6f)
    return BeaconGullShape(wide = 1f + 0.03f * there, tall = 1f - 0.045f * there)
}

/**
 * Android's own question, about the wall. It is read out when it comes up, and its keys are the next stop after the one that
 * froze it.
 */
@Composable
private fun NotResponding(wall: BeaconWallState, freeze: FocusRequester) {
    val type = LocalToyType.current
    val still = LocalReducedMotion.current
    val ground = LocalGround.current
    val pop = remember { Animatable(0f) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(wall.asks) {
        pop.snapTo(if (still) 1f else 0f)
        if (wall.asks) pop.animateTo(1f, tween(420, easing = LinearEasing))
    }
    fun answer(close: Boolean) {
        // The dialog goes, so the keyboard returns to the key that brought it up.
        if (focused) freeze.requestFocus()
        wall.thaw(close)
    }
    val shape = RoundedCornerShape(28.dp)
    val sheet = lit(Toy.White, Night.card(Toy.White))
    val card = Modifier
        .graphicsLayer {
            val size = 0.6f + 0.4f * DialogPop.transform(pop.value)
            scaleX = size
            scaleY = size
            alpha = CssEase.transform((pop.value / 0.4f).coerceAtMost(1f))
        }
        .dropShadow(shape, Shadow(40.dp, Color.Black.copy(alpha = 0.6f), offset = DpOffset(0.dp, 18.dp)))
        .drawBehind { drawRoundRect(sheet, cornerRadius = CornerRadius(28.dp.toPx())) }
        // Or a click between its keys would go to the wall behind. Being here is enough for that, and what it consumed, such as
        // the mouse moving while the button is down, would cost the keys their click.
        .pointerInput(Unit) { }
        .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 24.dp)
    Column(
        Modifier.onFocusChanged { focused = it.hasFocus }.then(if (wall.asks) card else Modifier),
        Arrangement.spacedBy(16.dp),
    ) {
        BasicText(
            if (wall.asks) BeaconCopy.NotResponding else "",
            Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            type.key.copy(fontSize = 19.sp, lineHeight = 1.25.em, textAlign = TextAlign.Center),
        )
        if (wall.asks) {
            // On white the rings are blue.
            CompositionLocalProvider(LocalGround provides ground.copy(ink = lit(Toy.Cobalt, ground.lamp))) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((label, key) in ToyCopy.Dialog) {
                        val close = key == "close"
                        val pale = if (LocalNight.current) Plastic.Pale else Plastic(Color(0xFFECEAE2), Toy.Ink, Toy.Putty)
                        val plastic = if (close) pale else if (LocalNight.current) Plastic.Ink else Plastic(Toy.Ink, Toy.White, Color.Black)
                        ToyKey(label, { answer(close) }, Modifier.weight(1f), plastic, sides = 12.dp)
                    }
                }
            }
        }
    }
}

private val DialogPop = CubicBezierEasing(0.3f, 1.7f, 0.5f, 1f)
