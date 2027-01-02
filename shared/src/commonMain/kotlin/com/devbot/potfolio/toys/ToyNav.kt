package com.devbot.potfolio.toys

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.devbot.potfolio.content.ToyCopy
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.evenLeading
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The nav's colours on their way to those of the chapter under it. Read them while drawing, so the change recomposes nothing. */
private class NavColors(val ground: () -> Color, val ink: () -> Color) {
    val bar: () -> Color = { mix(ground(), ink(), 0.08f) }
}

/**
 * The bar's measures. What marks a part of it, Pip's key, the current chapter, whatever a mouse or a finger is on, keeps the same
 * distance to the bar on every side, and its corners are rounder than that by just as much less. So both run side by side.
 */
private val BarHeight = 48.dp
private val BarCorner = 18.dp
private val BarEdge = 4.dp
private val KeyCorner = BarCorner - BarEdge
private val KeySize = BarHeight - BarEdge * 2

/** From the left edge of Pip's key to his middle, in dp. */
internal const val PipKeyHalf = 20f

/** From one mark to the one beside it, half of it on each. */
private val BetweenKeys = 2.dp

/** Has room in its nav for a link to every chapter. A narrower window has a menu, and a solid strip behind the nav. */
internal val ToyMetrics.linked: Boolean get() = width > 1000f

/**
 * The bar over the page: my name and Pip, and the way to the chapters, as links where there is room
 * for them and a menu where there isn't, with the switch for the light. It takes the colours of the
 * chapter under it. While the light in the opening goes there is nothing behind it, so that all of
 * that can be seen.
 */
@Composable
internal fun ToyNav(page: ToyPageState, quirks: Quirks, lights: Lights, name: String, pip: FocusRequester, modifier: Modifier = Modifier) {
    val m = LocalToyMetrics.current
    val night = LocalNight.current
    val under = chapterOf(page.under).ground(night)
    // From chapter to chapter they go over into each other. When the light changes they are others at once, as the page is.
    val colors = key(night) {
        val ground = animateColorAsState(under.ground, timed(350))
        val ink = animateColorAsState(under.ink, timed(350))
        remember { NavColors({ ground.value }, { ink.value }) }
    }
    val wide = m.linked
    val density = LocalDensity.current.density
    val strip = remember { Animatable(1f) }
    LaunchedEffect(lights.shown) { if (lights.shown) strip.snapTo(0f) else strip.animateTo(1f, tween(350)) }
    var menuOpen by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalGround provides under) {
        Row(
            modifier
                .fillMaxWidth()
                // On phones and tablets big type would show in slices between the bars: a solid strip hides it. In a narrow window,
                // where the machines go by under it too, they fade out at its edge.
                .drawBehind {
                    val there = if (lights.shown) 0f else strip.value
                    if (wide || there == 0f) return@drawBehind
                    val ground = colors.ground().copy(alpha = there)
                    val solid = (if (m.narrow) 62.dp else 70.dp).toPx()
                    drawRect(ground, size = Size(size.width, solid))
                    if (!m.narrow) return@drawBehind
                    val edge = 76.dp.toPx()
                    drawRect(Brush.verticalGradient(listOf(ground, ground.copy(alpha = 0f)), solid, edge), Offset(0f, solid), Size(size.width, edge - solid))
                }
                .padding(start = m.inset, end = m.inset, top = 12.dp)
                .height(BarHeight),
        ) {
            Row(Modifier.fillMaxHeight().bar(colors), verticalAlignment = Alignment.CenterVertically) {
                Name(name, colors, joined = page.has3d, onClick = { page.open(ToySection.Top) })
                if (page.has3d) PipKey(quirks, colors, Modifier.focusRequester(pip).padding(end = BarEdge))
            }
            Spacer(
                Modifier.weight(1f).onGloballyPositioned {
                    val left = it.positionInRoot().x / density
                    quirks.gap = left..left + it.size.width / density
                },
            )
            Row(
                Modifier.fillMaxHeight().bar(colors).padding(horizontal = BarEdge - BetweenKeys / 2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (wide) Links(page, colors)
                // Without 3D it is always day.
                if (page.has3d) {
                    if (wide) Seam(colors)
                    LightKey(colors, onClick = { lights.press(page) })
                }
                if (!wide) MenuKey(colors, onClick = { menuOpen = true; page.joining.hurry() })
            }
        }
    }
    if (menuOpen) {
        // Back leads to another chapter, which nobody would see behind the menu.
        DisposableEffect(Unit) { onDispose(onAddress { menuOpen = false }) }
        Menu(
            onOpen = {
                menuOpen = false
                page.open(it)
            },
            onClose = { menuOpen = false },
        )
    }
}

/** What the keys lie on. */
private fun Modifier.bar(colors: NavColors) = drawBehind { drawRoundRect(colors.bar(), cornerRadius = CornerRadius(BarCorner.toPx())) }

/** The shape of whatever marks a part of the bar. */
private fun DrawScope.mark(color: Color, strength: Float = 1f) = drawRoundRect(color, cornerRadius = CornerRadius(KeyCorner.toPx()), alpha = strength)

/** The keyboard's ring, in the margin between a key and the edge of the bar. */
@Composable
private fun Modifier.barRing(source: InteractionSource, corner: Dp, away: Dp = BarEdge / 2) = focusRing(source, corner, away = away, line = BarEdge / 2)

/** How strongly a part of the bar is marked that a mouse or a finger is on. */
@Composable
private fun touched(source: MutableInteractionSource): State<Float> {
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.pressedAsState()
    return animateFloatAsState(if (pressed) 0.2f else if (hovered) 0.12f else 0f, timed(140))
}

/** My name, which leads back to the top. [joined]: Pip's key comes after it. */
@Composable
private fun Name(name: String, colors: NavColors, joined: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val narrow = LocalToyMetrics.current.width < 390f
    val type = LocalToyType.current
    val style = type.big.copy(fontSize = if (narrow) 13.sp else 16.sp, lineHeight = 1.5.em, letterSpacing = (-0.01).em)
    val side = if (narrow) 12.dp else 18.dp
    Box(
        Modifier
            .fillMaxHeight()
            .barRing(source, BarCorner, away = -BarEdge / 2)
            .press(source, onClick)
            .padding(start = side, end = if (joined) side - 4.dp else side),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(name, Modifier.raised(), style, color = { colors.ink() }, softWrap = false)
    }
}

/** Pip's own key, dark on the bar, with how many of him have been found. */
@Composable
private fun PipKey(quirks: Quirks, colors: NavColors, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    val width = LocalToyMetrics.current.width
    // Beside the light and the menu there is less room for the number, and on the narrowest phones none for how many there are in all.
    val small = width < 430f
    val tight = width < 350f
    val density = LocalDensity.current.density
    val count = quirks.found.size
    Row(
        modifier
            .height(KeySize)
            .onGloballyPositioned { quirks.pip.place = it.positionInRoot() / density + Offset(PipKeyHalf, PipKeyHalf) }
            .barRing(source, KeyCorner)
            .press(source, quirks::tapPip)
            .semantics { contentDescription = if (count == 0) ToyCopy.Pip else ToyCopy.pipFound(count) }
            .drawBehind { mark(colors.ink()) }
            .padding(horizontal = 4.dp),
        Arrangement.spacedBy(if (tight) 4.dp else 6.dp),
        Alignment.CenterVertically,
    ) {
        Pip(quirks.pip)
        if (count > 0) {
            BasicText(
                if (tight) count.toString() else ToyCopy.pipCount(count),
                Modifier.padding(end = if (tight) 3.dp else if (small) 5.dp else 8.dp),
                LocalToyType.current.key.copy(fontSize = if (small) 13.sp else 15.sp, fontFeatureSettings = "tnum"),
                color = { colors.ground() },
                softWrap = false,
            )
        }
    }
}

/** What screen readers know as the page's navigation, see [ForScreenReaders]. */
internal const val LinksTag = "toy-links"

/**
 * The mark of the current chapter. It glides from link to link, the end that goes ahead quicker than the other, so it stretches on
 * its way. Where there is no current one, at the top of the page, it draws together and is gone.
 */
private class Mark {
    val left = Animatable(0f)
    val right = Animatable(0f)
    val there = Animatable(0f)
    private var on: ToySection? = null

    /** [spot]: where the link to [section] is. */
    suspend fun move(section: ToySection?, spot: ClosedFloatingPointRange<Float>?, still: Boolean) = coroutineScope {
        val before = on
        on = section
        if (section == null || spot == null) {
            if (still) there.snapTo(0f) else there.animateTo(0f, tween(160))
            return@coroutineScope
        }
        // The bar was laid out afresh, or nothing was marked: then it is just there.
        if (still || before == section || before == null) {
            left.snapTo(spot.start)
            right.snapTo(spot.endInclusive)
            if (still) there.snapTo(1f) else there.animateTo(1f, tween(200))
            return@coroutineScope
        }
        val ahead = spring<Float>(dampingRatio = 0.86f, stiffness = 620f)
        val behind = spring<Float>(dampingRatio = 0.92f, stiffness = 300f)
        val forth = spot.start > left.value
        launch { left.animateTo(spot.start, if (forth) behind else ahead) }
        launch { right.animateTo(spot.endInclusive, if (forth) ahead else behind) }
        launch { there.animateTo(1f, tween(120)) }
    }

    /** How much of a link it covers. */
    fun over(spot: ClosedFloatingPointRange<Float>?): Float {
        if (spot == null || there.value == 0f) return 0f
        val shared = minOf(right.value, spot.endInclusive) - maxOf(left.value, spot.start)
        return (shared / (spot.endInclusive - spot.start)).coerceIn(0f, 1f) * there.value
    }
}

/** Every chapter's link in one bar, the current one marked. */
@Composable
private fun Links(page: ToyPageState, colors: NavColors) {
    // In the narrowest windows that have the bar, its links stand closer.
    val sides = if (LocalToyMetrics.current.width < 1100f) 8.dp else 13.dp
    val still = LocalReducedMotion.current
    val spots = remember { mutableStateMapOf<ToySection, ClosedFloatingPointRange<Float>>() }
    val mark = remember { Mark() }
    val current = page.under.takeIf { it != ToySection.Top }
    LaunchedEffect(current, spots[current]) { mark.move(current, spots[current], still) }
    Row(
        Modifier
            .fillMaxHeight()
            .testTag(LinksTag)
            .semantics {
                contentDescription = ToyCopy.Chapters
                isTraversalGroup = true
            }
            .drawBehind {
                val there = mark.there.value
                if (there == 0f) return@drawBehind
                val drawn = (1f - there) * 5.dp.toPx()
                val edge = BarEdge.toPx() + drawn
                val left = mark.left.value + drawn
                drawRoundRect(
                    colors.ink(),
                    Offset(left, edge),
                    Size((mark.right.value - drawn - left).coerceAtLeast(0f), size.height - edge * 2),
                    CornerRadius(KeyCorner.toPx()),
                    alpha = there,
                )
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (section in ToySection.entries) {
            if (section == ToySection.Top) continue
            BarLink(
                section.label,
                colors,
                sides,
                current = page.under == section,
                marked = { mark.over(spots[section]) },
                onPlaced = { spots[section] = it },
                onClick = { page.open(section) },
            )
        }
    }
}

/** [marked]: how much of it the mark covers, read while drawing. [onPlaced] hears where in the bar its own mark would be. */
@Composable
private fun BarLink(
    text: String,
    colors: NavColors,
    sides: Dp,
    current: Boolean,
    marked: () -> Float,
    onPlaced: (ClosedFloatingPointRange<Float>) -> Unit,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val touched = touched(source)
    // A click counts anywhere between two links and over the bar's whole height.
    Box(
        Modifier
            .fillMaxHeight()
            .onPlaced {
                val half = BetweenKeys.value / 2 * (it.size.height / BarHeight.value)
                val at = it.positionInParent().x
                onPlaced(at + half..at + it.size.width - half)
            }
            .press(source, onClick)
            .semantics { if (current) selected = true }
            .padding(horizontal = BetweenKeys / 2),
        Alignment.Center,
    ) {
        Box(
            Modifier
                .height(KeySize)
                .barRing(source, KeyCorner)
                .drawBehind { mark(colors.ink(), touched.value * (1f - marked())) }
                .padding(horizontal = sides),
            Alignment.Center,
        ) {
            BasicText(
                text,
                Modifier.raised(),
                LocalToyType.current.nav,
                color = { mix(colors.ink(), colors.ground(), marked()) },
                softWrap = false,
            )
        }
    }
}

/** Between the chapters and what is none. */
@Composable
private fun Seam(colors: NavColors) = Spacer(
    Modifier.padding(horizontal = 5.dp).size(1.5.dp, 18.dp).drawBehind { drawRoundRect(colors.ink(), cornerRadius = CornerRadius(size.width / 2), alpha = 0.2f) },
)

/**
 * The switch for the light: the bulb of the opening's cord, hanging from the bar. It shines by day and is only an outline by
 * night, and swings when the light has changed. It sits in its end of the bar as Pip's key does in the other. Under a mouse or a
 * finger the key fills with the colour of its bulb, from the bulb out.
 */
@Composable
private fun LightKey(colors: NavColors, onClick: () -> Unit) {
    val night = LocalNight.current
    val reduced = LocalReducedMotion.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.pressedAsState()
    val full = animateFloatAsState(if (hovered || pressed) 1f else 0f, timed(if (hovered || pressed) 240 else 180))
    val lit = animateFloatAsState(if (night) 0f else 1f, timed(200))
    val swing = remember { Animatable(0f) }
    val first = remember { night }
    var turned by remember { mutableStateOf(false) }
    if (night != first) turned = true
    LaunchedEffect(night) {
        if (!turned || reduced) return@LaunchedEffect
        swing.animateTo(0f, spring(dampingRatio = 0.22f, stiffness = 130f), initialVelocity = 190f)
    }
    Spacer(
        Modifier
            .fillMaxHeight()
            .press(source, onClick, role = Role.Switch)
            .semantics {
                contentDescription = ToyCopy.Light
                toggleableState = ToggleableState(!night)
            }
            .padding(horizontal = BetweenKeys / 2, vertical = BarEdge)
            .size(KeySize)
            .barRing(source, KeyCorner)
            .drawBehind {
                // It hangs from the bar's edge, which is that much higher than the key.
                val hang = Offset(center.x, -BarEdge.toPx())
                val spread = full.value
                if (spread < 1f) rotate(swing.value, hang) { bulb(colors.ink(), lit.value) }
                if (spread == 0f) return@drawBehind
                val key = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(KeyCorner.toPx()))) }
                val light = Path().apply { addOval(Rect(Offset(center.x, BulbMiddle.toPx()), 31.dp.toPx() * spread)) }
                clipPath(light) {
                    drawPath(key, colors.ink())
                    clipPath(key) { rotate(swing.value, hang) { bulb(colors.ground(), lit.value) } }
                }
            },
    )
}

private val BulbMiddle = 21.dp

/** A bulb on its cord, as much alight as [lit] says, from 0 to 1. */
private fun DrawScope.bulb(ink: Color, lit: Float) {
    val dp = 1.dp.toPx()
    val x = center.x
    val middle = Offset(x, BulbMiddle.toPx())
    val round = 6.2f * dp
    val line = 1.8f * dp
    drawLine(ink, Offset(x, -BarEdge.toPx()), Offset(x, 9 * dp), 1.4f * dp)
    drawRoundRect(ink, Offset(x - 3 * dp, 8.4f * dp), Size(6 * dp, 4 * dp), CornerRadius(1.4f * dp))
    val glass = Path().apply {
        moveTo(x - 2.6f * dp, 13 * dp)
        cubicTo(x - 2.6f * dp, 15.6f * dp, x - round, 16.4f * dp, x - round, middle.y)
        arcTo(Rect(middle, round), 180f, -180f, forceMoveTo = false)
        cubicTo(x + round, 16.4f * dp, x + 2.6f * dp, 15.6f * dp, x + 2.6f * dp, 13 * dp)
        close()
    }
    drawPath(glass, ink, alpha = lit)
    drawPath(glass, ink, style = Stroke(line, join = StrokeJoin.Round))
    if (lit == 0f) return
    for (i in 0..4) {
        val turn = (PI * i / 4).toFloat()
        val way = Offset(cos(turn), sin(turn))
        drawLine(ink, middle + way * (9.6f * dp), middle + way * ((9.6f + 2.6f * lit) * dp), line, StrokeCap.Round, alpha = lit)
    }
}

@Composable
private fun MenuKey(colors: NavColors, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val touched = touched(source)
    val narrow = LocalToyMetrics.current.width < 390f
    Box(
        Modifier
            .fillMaxHeight()
            .press(source, onClick)
            .padding(horizontal = BetweenKeys / 2, vertical = BarEdge)
            .barRing(source, KeyCorner)
            .drawBehind { mark(colors.ink(), touched.value) }
            .padding(horizontal = if (narrow) 9.dp else 14.dp),
        Alignment.Center,
    ) {
        BasicText(ToyCopy.Menu, Modifier.raised(), LocalToyType.current.key, color = { colors.ink() }, softWrap = false)
    }
}

/** For a dialog as large as the window, which is there at once and gone at once. Compose would fade and zoom it. */
internal expect fun wholeWindow(): DialogProperties

/** The menu: a dark sheet over the whole window, with every chapter in big type. */
@Composable
private fun Menu(onOpen: (ToySection) -> Unit, onClose: () -> Unit) {
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val close = remember { FocusRequester() }
    Dialog(onClose, wholeWindow()) {
        // Even then Compose shows the first frame of a dialog faint and small, so the menu stays out of that one.
        var there by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            there = true
            close.requestFocus()
        }
        CompositionLocalProvider(LocalGround provides ToyGround(Toy.Ink, Toy.White, Color(0xFFAEB3BB))) {
            Column(
                Modifier
                    .fillMaxSize()
                    .drawWithContent { if (there) drawContent() }
                    .background(Toy.Ink)
                    .semantics { paneTitle = ToyCopy.Menu }
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = m.gutter, vertical = 24.dp),
            ) {
                // Says where one is: a pane's title doesn't reach a browser.
                Spacer(
                    Modifier.semantics {
                        heading()
                        contentDescription = ToyCopy.Menu
                    },
                )
                ToyKey(ToyCopy.Close, onClose, Modifier.focusRequester(close), Plastic.White)
                Column(Modifier.padding(top = 20.dp).fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                    val big = type.big.copy(color = Toy.White, fontSize = m.fluid(28f, 8.6f, 44f).sp, lineHeight = 1.28.em, letterSpacing = (-0.02).em)
                    val line = with(LocalDensity.current) { big.fontSize.toPx() * big.lineHeight.value }
                    ToySection.entries.forEachIndexed { i, section ->
                        val source = remember { MutableInteractionSource() }
                        // Every row is rounded where it starts, not in its height, or the last would end up pixels lower.
                        val pixels = (line * (i + 1)).roundToInt() - (line * i).roundToInt()
                        val height = with(LocalDensity.current) { pixels.toDp() }
                        val row = Modifier.fillMaxWidth().height(height)
                        Box(row.focusRing(source, corner = 0.dp).press(source, { onOpen(section) })) {
                            BasicText(section.label, Modifier.raised().evenLeading(big), big, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
