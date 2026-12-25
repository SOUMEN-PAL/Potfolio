package com.devbot.potfolio.toys

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.devbot.potfolio.content.ToyCopy
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.evenLeading
import kotlin.math.roundToInt

/** The nav's colours on their way to those of the chapter under it. Read them while drawing, so the change recomposes nothing. */
private class NavColors(val ground: () -> Color, val ink: () -> Color) {
    val bar: () -> Color = { mix(ground(), ink(), 0.08f) }
}

/** Has room in its nav for a link to every chapter. A narrower window has a menu, and a solid strip behind the nav. */
internal val ToyMetrics.linked: Boolean get() = width > 1000f

/**
 * The bar over the page: my name and Pip, and the way to the chapters, as links where there is room
 * for them and a menu where there isn't. It takes the colours of the chapter under it.
 */
@Composable
internal fun ToyNav(page: ToyPageState, quirks: Quirks, name: String, pip: FocusRequester, modifier: Modifier = Modifier) {
    val m = LocalToyMetrics.current
    val under = chapterOf(page.under).ground
    val ground = animateColorAsState(under.ground, timed(350))
    val ink = animateColorAsState(under.ink, timed(350))
    val colors = remember { NavColors({ ground.value }, { ink.value }) }
    val wide = m.linked
    val density = LocalDensity.current.density
    var menuOpen by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalGround provides under) {
        Row(
            modifier
                .fillMaxWidth()
                // On phones and tablets big type would show in slices between the bars: a solid strip hides it. In a narrow window,
                // where the machines go by under it too, they fade out at its edge.
                .drawBehind {
                    if (wide) return@drawBehind
                    val ground = colors.ground()
                    val solid = (if (m.narrow) 62.dp else 70.dp).toPx()
                    drawRect(ground, size = Size(size.width, solid))
                    if (!m.narrow) return@drawBehind
                    val edge = 76.dp.toPx()
                    drawRect(Brush.verticalGradient(listOf(ground, ground.copy(alpha = 0f)), solid, edge), Offset(0f, solid), Size(size.width, edge - solid))
                }
                .padding(start = m.inset, end = m.inset, top = 12.dp)
                .height(48.dp),
        ) {
            Name(name, colors, joined = page.has3d, onClick = { page.open(ToySection.Top) })
            if (page.has3d) PipKey(quirks, colors, Modifier.focusRequester(pip))
            Spacer(
                Modifier.weight(1f).onGloballyPositioned {
                    val left = it.positionInRoot().x / density
                    quirks.gap = left..left + it.size.width / density
                },
            )
            if (wide) Links(page, colors) else MenuKey(colors, onClick = { menuOpen = true; page.joining.hurry() })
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

/** My name, on a bar that runs on under Pip's key when it is [joined] to it. */
@Composable
private fun Name(name: String, colors: NavColors, joined: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val narrow = LocalToyMetrics.current.width < 390f
    val type = LocalToyType.current
    val style = type.big.copy(fontSize = if (narrow) 13.sp else 16.sp, lineHeight = 1.5.em, letterSpacing = (-0.01).em)
    Box(
        Modifier
            .fillMaxHeight()
            .focusRing(source, corner = 16.dp)
            .press(source, onClick)
            .drawBehind {
                val round = CornerRadius(16.dp.toPx())
                val end = if (joined) CornerRadius.Zero else round
                val bar = Rect(0f, 0f, size.width + if (joined) 18.dp.toPx() else 0f, size.height)
                drawPath(Path().apply { addRoundRect(RoundRect(bar, topLeft = round, bottomLeft = round, topRight = end, bottomRight = end)) }, colors.bar())
            }
            .padding(start = if (narrow) 12.dp else 18.dp, end = if (!joined) 18.dp else if (narrow) 10.dp else 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(name, Modifier.raised(), style, color = { colors.ink() }, softWrap = false)
    }
}

/** Pip's own key, dark on the bar, with how many of him have been found. */
@Composable
private fun PipKey(quirks: Quirks, colors: NavColors, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    val narrow = LocalToyMetrics.current.width < 390f
    val density = LocalDensity.current.density
    val count = quirks.found.size
    Row(
        modifier
            .padding(vertical = 2.dp)
            .height(44.dp)
            .onGloballyPositioned { quirks.pip.place = it.positionInRoot() / density + Offset(22f, 22f) }
            .focusRing(source, corner = 14.dp)
            .press(source, quirks::tapPip)
            .semantics { contentDescription = if (count == 0) ToyCopy.Pip else ToyCopy.pipFound(count) }
            .drawBehind {
                val ring = 2.dp.toPx()
                drawRoundRect(
                    colors.bar(),
                    Offset(-ring, -ring),
                    Size(size.width + ring * 2, size.height + ring * 2),
                    CornerRadius(16.dp.toPx()),
                )
                drawRoundRect(colors.ink(), cornerRadius = CornerRadius(14.dp.toPx()))
            }
            .padding(horizontal = 7.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Pip(quirks.pip)
        if (count > 0) {
            BasicText(
                ToyCopy.pipCount(count),
                Modifier.padding(end = if (narrow) 2.dp else 6.dp),
                LocalToyType.current.key.copy(fontSize = if (narrow) 13.sp else 15.sp, fontFeatureSettings = "tnum"),
                color = { colors.ground() },
                softWrap = false,
            )
        }
    }
}

/** What screen readers know as the page's navigation, see [ForScreenReaders]. */
internal const val LinksTag = "toy-links"

/** Every chapter's link in one bar, the current one marked. */
@Composable
private fun Links(page: ToyPageState, colors: NavColors) {
    // In the narrowest windows that have the bar, its links stand closer.
    val sides = if (LocalToyMetrics.current.width < 1100f) 9.dp else 12.dp
    Row(
        Modifier
            .fillMaxHeight()
            .testTag(LinksTag)
            .semantics {
                contentDescription = ToyCopy.Chapters
                isTraversalGroup = true
            }
            .drawBehind { drawRoundRect(colors.bar(), cornerRadius = CornerRadius(16.dp.toPx())) }
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (section in ToySection.entries) {
            if (section == ToySection.Top) continue
            BarLink(section.label, colors, sides, current = page.under == section, onClick = { page.open(section) })
        }
    }
}

@Composable
private fun BarLink(text: String, colors: NavColors, sides: Dp, current: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Box(
        modifier
            .height(44.dp)
            .focusRing(source, corner = 12.dp)
            .press(source, onClick)
            .semantics { if (current) selected = true }
            .drawBehind {
                val corner = CornerRadius(12.dp.toPx())
                if (current) drawRoundRect(colors.ink(), cornerRadius = corner)
                else if (hovered) drawRoundRect(colors.ink(), cornerRadius = corner, alpha = 0.12f)
            }
            .padding(horizontal = sides),
        Alignment.Center,
    ) {
        BasicText(
            text,
            Modifier.raised(),
            LocalToyType.current.nav,
            color = { if (current) colors.ground() else colors.ink() },
            softWrap = false,
        )
    }
}

@Composable
private fun MenuKey(colors: NavColors, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val narrow = LocalToyMetrics.current.width < 390f
    Box(
        Modifier
            .fillMaxHeight()
            .focusRing(source, corner = 16.dp)
            .press(source, onClick)
            .drawBehind { drawRoundRect(colors.bar(), cornerRadius = CornerRadius(16.dp.toPx())) }
            .padding(horizontal = if (narrow) 12.dp else 18.dp),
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
