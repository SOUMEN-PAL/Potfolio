package com.devbot.potfolio.toys

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.ShelfCopy
import com.devbot.potfolio.content.ShelfItem
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.evenLeading
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.imageResource
import potfolio.shared.generated.resources.Res
import potfolio.shared.generated.resources.shelf_apylock
import potfolio.shared.generated.resources.shelf_calculator
import potfolio.shared.generated.resources.shelf_country_quiz
import potfolio.shared.generated.resources.shelf_habito
import potfolio.shared.generated.resources.shelf_quotify
import potfolio.shared.generated.resources.shelf_stock_up
import potfolio.shared.generated.resources.shelf_this_website
import potfolio.shared.generated.resources.shelf_tip_calculator
import potfolio.shared.generated.resources.shelf_unit_converter
import potfolio.shared.generated.resources.shelf_veggito

/** The receipt for all eleven, which is the list to pick from, and what goes beside it. */
@Composable
internal fun ReceiptPart(page: ToyPageState, portfolio: Portfolio, shelf: ShelfState, sizes: ReceiptSizes) {
    val m = LocalToyMetrics.current
    val scope = rememberCoroutineScope()
    val input = LocalInputModeManager.current
    // How far down the page this is. A scroll doesn't change it.
    var top by remember { mutableFloatStateOf(Float.MAX_VALUE) }

    fun pick(i: Int) {
        shelf.go(i)
        // Up to the shelf, unless most of it shows. The keyboard goes with it, to where it can move on from.
        val shown = page.scroll.value - page.topOf(ToySection.Shelf)
        val keyboard = input.inputMode == InputMode.Keyboard
        if (shown > m.height * page.density * 0.3f) page.glideTo(page.topOf(ToySection.Shelf))
        if (!keyboard) return
        scope.launch {
            while (page.gliding) withFrameNanos {}
            shelf.belt.requestFocus()
        }
    }
    Layout(
        content = {
            Beside(ShelfCopy.repositories(portfolio), sizes)
            Till(shelf, sizes, ::pick)
        },
        Modifier.onPlaced { top = it.positionInRoot().y + page.scroll.value },
    ) { measurables, constraints ->
        val till = measurables[1].measure(wide(sizes.till))
        val beside = measurables[0].measure(wide(sizes.intro).copy(minHeight = px(sizes.introHeight)))
        val under = if (sizes.beside) 0 else beside.height + px(40f)
        layout(constraints.maxWidth, maxOf(beside.height, under + till.height)) {
            // It stops below the nav and stays there until the receipt ends. The keyboard goes by what is placed first.
            val past = inDp((page.scroll.value - top).roundToInt()) + 112f
            beside.place(0, px(sizes.held(past, inDp(beside.height), inDp(till.height))))
            till.place(px(sizes.tillLeft), under)
        }
    }
}

/** What the receipt is, and the card for all else there is. */
@Composable
private fun Beside(repositories: Pair<String, String>, sizes: ReceiptSizes) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    Column(verticalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.padding(bottom = if (sizes.beside) 32.dp else 28.dp)) {
            val title = type.h2.copy(color = ground.ink, fontSize = sizes.title.sp, lineHeight = 0.96.em)
            ToyText(ShelfCopy.ReceiptTitle, title, heading = true, balance = true, room = sizes.intro)
            val text = type.body.copy(color = ground.soft, fontSize = sizes.text.sp, lineHeight = 1.4.em)
            ToyText(ShelfCopy.ReceiptIntro, text, Modifier.padding(top = 18.dp), maxCh = 42f, room = sizes.intro)
        }
        MoreCard(repositories, sizes)
    }
}

/** The red card with how many more there are: their number and where they are. */
@Composable
internal fun MoreCard(repositories: Pair<String, String>, sizes: ReceiptSizes) {
    val (number, url) = repositories
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.pressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val down = animateFloatAsState(if (pressed) 8f else if (hovered) 3f else 0f, timed(120))
    val edges = when {
        m.width < 620f -> Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp)
        sizes.upright -> Modifier.padding(start = 26.dp, end = 26.dp, top = 20.dp, bottom = 26.dp)
        m.width >= 1360f -> Modifier.padding(start = 30.dp, end = 34.dp, top = 26.dp, bottom = 30.dp)
        else -> Modifier.padding(start = 24.dp, end = 26.dp, top = 16.dp, bottom = 16.dp)
    }
    val card = Modifier
        .width(sizes.card.dp)
        .semantics { contentDescription = "$number ${ShelfCopy.MoreWords}" }
        .press(source, opens(url))
        .graphicsLayer { translationY = down.value.dp.toPx() }
        .focusRing(source, corner = 28.dp)
        .redPlastic(corner = 28f) { 9f - down.value }
        .outlined(corner = 28.dp)
        .then(edges)

    @Composable
    fun Number() {
        val style = type.h2.copy(color = Toy.Ink, fontSize = sizes.number.sp, lineHeight = 0.9.em, letterSpacing = (-0.05).em)
        BasicText(number, Modifier.clearAndSetSemantics {}.evenLeading(style), style, softWrap = false)
    }

    @Composable
    fun Words() {
        val style = type.body.copy(Toy.Ink, sizes.cardWords.sp, FontWeight.Bold, lineHeight = 1.22.em)
        UnderlinedText(ShelfCopy.MoreWords, style, maxCh = if (sizes.upright) null else 15f)
    }
    if (sizes.upright) {
        Column(card, Arrangement.spacedBy(sizes.cardGap.dp)) {
            Number()
            Words()
        }
    } else {
        Row(card, Arrangement.spacedBy(sizes.cardGap.dp), Alignment.CenterVertically) {
            Number()
            Words()
        }
    }
}

/** Several lines of words, each with a line under it. They are read out with what they stand on. */
@Composable
private fun UnderlinedText(text: String, style: TextStyle, maxCh: Float?) {
    val measurer = rememberTextMeasurer()
    val zero = remember(measurer, style) { measurer.ems("0".repeat(50), style) / 50f * style.fontSize.value }
    // Set while it is laid out, as the lines follow from the width.
    val set = remember(measurer, text, style) { arrayOfNulls<ToyLines>(1) }
    Layout(
        {},
        Modifier.drawBehind {
            val lines = set[0] ?: return@drawBehind
            lines.lines.forEachIndexed { i, line ->
                val middle = lines.pitch * (i + 0.5f)
                val base = middle + style.fontSize.toPx() * Middle
                drawText(line, topLeft = Offset(0f, base - line.firstBaseline))
                drawRect(style.color, Offset(0f, base + 4.dp.toPx()), Size(line.size.width.toFloat(), 2.dp.toPx()))
            }
        },
    ) { _, constraints ->
        val room = minOf(constraints.maxWidth.toFloat(), (maxCh ?: 1000f) * zero * density)
        val lines = measurer.lines(text, style, room, balance = false)
        set[0] = lines
        val wide = lines.lines.maxOf { it.size.width }.coerceAtMost(constraints.maxWidth)
        layout(wide, (lines.pitch * lines.lines.size).roundToInt()) {}
    }
}

/** The counter's red plastic as a flat thing: its side shows [side] dp below it, and light lies along its top edge. */
private fun Modifier.redPlastic(corner: Float, side: () -> Float): Modifier = drawWithCache {
    val round = CornerRadius(corner.dp.toPx())
    val cap = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, round)) }
    val lower = Path().apply { addPath(cap, Offset(0f, 2.dp.toPx())) }
    val edge = Path.combine(PathOperation.Difference, cap, lower)
    onDrawBehind {
        drawRoundRect(RedSide, Offset(0f, side().dp.toPx()), size, round)
        drawPath(cap, Toy.Persimmon)
        // Pressed all the way, it is in its own shade instead.
        drawPath(edge, if (side() < 3f) Color.Black.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.3f))
    }
}

private val RedSide = Color(0xFFB33416)

/** The printer's red bar, and the receipt that hangs out of it. */
@Composable
private fun Till(shelf: ShelfState, sizes: ReceiptSizes, onPick: (Int) -> Unit) {
    val shade = lit(Color(0xFF8A1C45), Color.Black)
    Box {
        Spacer(
            Modifier.fillMaxWidth().height(46.dp).redPlastic(corner = 20f) { 9f }.drawBehind {
                val slot = Size(size.width - 24.dp.toPx(), 16.dp.toPx())
                val round = CornerRadius(8.dp.toPx())
                translate(12.dp.toPx(), 15.dp.toPx()) {
                    drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(0f, 1.dp.toPx()), slot, round)
                    drawRoundRect(Toy.Ink, size = slot, cornerRadius = round)
                }
            },
        )
        Box(Modifier.padding(start = sizes.drop.dp, end = sizes.drop.dp, top = 24.dp)) {
            // Its shadow has a layer of its own, which is kept. Without, all of it would be blurred again for every frame of a
            // scroll, anywhere on the page: 20 ms each on a sharp screen.
            val soft = Shadow(30.dp, shade.copy(alpha = 0.26f), offset = DpOffset(0.dp, 14.dp))
            Spacer(Modifier.matchParentSize().graphicsLayer().softShadow(Torn, soft))
            Paper(shelf, sizes, onPick)
        }
    }
}

@Composable
private fun Paper(shelf: ShelfState, sizes: ReceiptSizes, onPick: (Int) -> Unit) {
    val sides = sizes.paperSides.dp
    Column(
        Modifier
            .fillMaxWidth()
            .background(lit(Toy.White, LocalGround.current.card), Torn)
            .drawBehind {
                // The bar's shade on it.
                val dark = listOf(Toy.Ink.copy(alpha = 0.24f), Toy.Ink.copy(alpha = 0f))
                val shade = Brush.verticalGradient(dark, 0f, 14.dp.toPx())
                drawRect(shade, size = Size(size.width, 14.dp.toPx()))
            }
            .padding(start = sides, end = sides, top = 36.dp, bottom = 46.dp),
    ) {
        // The eleven are one choice, so they need a name together.
        Column(Modifier.semantics { contentDescription = ShelfCopy.ReceiptTitle }) {
            shelf.items.forEachIndexed { i, item -> ReceiptRow(item, on = i == shelf.front, sizes) { onPick(i) } }
        }
        Sum(shelf)
        Bars()
        val foot = LocalToyType.current.body.copy(color = printed(), fontWeight = FontWeight.SemiBold)
        FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.SpaceBetween) {
            BasicText(ShelfCopy.Barcode, style = foot, softWrap = false)
            BasicText(ShelfCopy.Thanks, style = foot, softWrap = false)
        }
    }
}

/** What the receipt is printed in. */
@Composable
@ReadOnlyComposable
private fun printed(): Color = lit(Toy.Ink, Night.Moon)

/** Paper torn off along a printer's teeth. */
private object Torn : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = Outline.Generic(
        Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            for ((x, y) in teeth(size.width, with(density) { 14.dp.toPx() })) lineTo(x, size.height - y)
            close()
        },
    )
}

/** The foot of a paper so [wide], from its right end to its left: teeth as [deep] as half their width, with one in the middle. */
internal fun teeth(wide: Float, deep: Float): List<Offset> {
    val half = (wide / deep / 2).toInt()
    val turns = (-half..half).map { wide / 2 + deep * it }.filter { it > 0f && it < wide }
    return (listOf(wide) + turns.reversed() + 0f).map { x ->
        // How far it is to the nearest point of a tooth.
        val away = abs(x - wide / 2) % (deep * 2)
        Offset(x, minOf(away, deep * 2 - away))
    }
}

/** One of the eleven: pick it to have it in front, or follow its link. A highlighter pen marks the one in front, [on]. */
@Composable
private fun ReceiptRow(item: ShelfItem, on: Boolean, sizes: ReceiptSizes, onPick: () -> Unit) {
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val over = remember { MutableInteractionSource() }
    val rowHovered by over.collectIsHoveredAsState()
    val stroke = animateFloatAsState(if (on) 1f else 0f, timed(420, PenEase))
    val ink = printed()
    val marker = lit(Toy.Butter, Color(0xFF6A4E10))
    Row(
        Modifier
            .seenBy(LocalReadersPlace.current, ShelfCopy.rowLinkLabel(item))
            .height(72.dp)
            .hoverable(over)
            .drawBehind { pen(marker, stroke.value, sizes.rowSides.dp.toPx()) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val semi = type.body.copy(color = ink, fontWeight = FontWeight.SemiBold)
        Layout(
            content = {
                Mini(item, tilted = on || rowHovered)
                val name = type.h2.copy(ink, sizes.rowName.sp, letterSpacing = (-0.012).em, lineHeight = 1.15.em)
                BasicText(item.name, if (hovered) Modifier.underlined(name) else Modifier, name, softWrap = false)
                val small = type.body.copy(if (on) ink else lit(RowSoft, Night.Faint), sizes.rowText.sp, lineHeight = 1.35.em)
                BasicText(ShelfCopy.rowTags(item), style = small, softWrap = false, overflow = TextOverflow.Ellipsis)
                val date = if (m.width < 620f) semi.copy(fontSize = sizes.rowText.sp, lineHeight = 1.35.em) else semi
                BasicText(item.year, style = date.copy(fontFeatureSettings = "tnum"), softWrap = false)
            },
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .press(source, onPick, role = Role.RadioButton)
                .picked(on)
                .padding(vertical = 8.dp)
                .focusRing(source, corner = 10.dp, color = ink),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val start = px(32f + sizes.rowGap)
            val (mini, name) = measurables.take(2).map { it.measure(Constraints()) }
            val date = measurables[3].measure(Constraints())
            // On the narrowest of phones they leave the date its place.
            val room = width - start - if (sizes.stacked) date.width + px(sizes.rowGap) else 0
            val tags = measurables[2].measure(Constraints(maxWidth = room.coerceAtLeast(0)))
            val top = (height - name.height - tags.height) / 2
            layout(width, height) {
                mini.place((px(32f) - mini.width) / 2, (height - mini.height) / 2)
                name.place(start, top)
                tags.place(start, top + name.height)
                if (sizes.stacked) {
                    val line = top + name.height + tags[FirstBaseline] - date[FirstBaseline]
                    date.place(start + tags.width + px(sizes.rowGap), line)
                } else {
                    date.place(width - date.width, (height - date.height) / 2)
                }
            }
        }
        val link = semi.copy(fontWeight = FontWeight.Bold)
        val end = Modifier.width(sizes.rowLink.dp).heightIn(min = 48.dp)
        val label = ShelfCopy.rowLinkLabel(item)
        ShelfLink(ShelfCopy.rowLink(item), item.url, link, end, label, Alignment.CenterEnd, sizes.rowClear.dp)
    }
}

private val RowSoft = Color(0xFF5B5D66)
private val PenEase = CubicBezierEasing(0.6f, 0f, 0.2f, 1f)

/** A stroke of a highlighter pen over the row and [sides] further, [drawn] so far from its left end. */
private fun DrawScope.pen(color: Color, drawn: Float, sides: Float) {
    if (drawn <= 0f) return
    val at = Offset(2.dp.toPx() - sides, 5.dp.toPx())
    val far = Size(size.width + sides * 2 - 4.dp.toPx(), size.height - 11.dp.toPx())
    fun corner(x: Float, y: Float) = CornerRadius(x.dp.toPx(), y.dp.toPx())
    val stroke = Path().apply {
        addRoundRect(RoundRect(Rect(at, far), corner(10f, 20f), corner(22f, 10f), corner(12f, 24f), corner(26f, 9f)))
    }
    withTransform({
        scale(drawn, 1f, Offset(at.x, size.height / 2))
        rotate(-0.35f, Offset(at.x, size.height / 2))
    }) { drawPath(stroke, color) }
}

/** The project as a small phone, or a small stack of servers. The one in front, or under the pointer, is [tilted]. */
@Composable
private fun Mini(item: ShelfItem, tilted: Boolean) {
    val lean = animateFloatAsState(if (tilted) 1f else 0f, timed(300, Pop))
    val tilt = Modifier.graphicsLayer {
        rotationZ = -7f * lean.value
        scaleX = 1f + 0.08f * lean.value
        scaleY = scaleX
    }
    val (case, picture) = Minis[item.key] ?: return Spacer(tilt.size(32.dp, 47.dp).drawBehind { tower() })
    val ring = lit(Toy.Ink.copy(alpha = 0.14f), Color.White.copy(alpha = 0.16f))
    Box(
        tilt.size(32.dp, 60.dp).drawBehind {
            val out = 1.dp.toPx()
            val around = Size(size.width + out * 2, size.height + out * 2)
            drawRoundRect(ring, Offset(-out, -out), around, CornerRadius(9.dp.toPx()))
            drawRoundRect(case, cornerRadius = CornerRadius(8.dp.toPx()))
        }.padding(3.dp),
    ) {
        // Until it is there, the screen is off.
        val screen = Modifier.fillMaxSize().clip(RoundedCornerShape(5.dp)).background(Toy.Putty)
        val image = imageResource(picture)
        val painter = remember(image) { BitmapPainter(image, filterQuality = FilterQuality.Medium) }
        Image(painter, null, screen, Alignment.TopCenter, ContentScale.Crop)
    }
}

/** The colour of each project's case, as in the scene, and the first of its screens. The one without has no phone. */
internal val Minis: Map<String, Pair<Color, DrawableResource>> = mapOf(
    "calculator" to (Toy.White to Res.drawable.shelf_calculator),
    "country_quiz" to (Toy.Sky to Res.drawable.shelf_country_quiz),
    "unit_converter" to (Toy.Ink to Res.drawable.shelf_unit_converter),
    "tip_calculator" to (Color(0xFFCDBDFF) to Res.drawable.shelf_tip_calculator),
    "quotify" to (Toy.Butter to Res.drawable.shelf_quotify),
    "veggito" to (Toy.Cobalt to Res.drawable.shelf_veggito),
    "stock_up" to (Toy.White to Res.drawable.shelf_stock_up),
    "apylock" to (Toy.Sky to Res.drawable.shelf_apylock),
    "habito" to (Toy.Butter to Res.drawable.shelf_habito),
    "this_website" to (Toy.Ink to Res.drawable.shelf_this_website),
)

/** BookAMovie: a film reel on two servers, the upper one printing a ticket. Drawn 48 wide and 70 high. */
private fun DrawScope.tower() {
    val u = size.width / 48f
    fun box(color: Color, x: Float, y: Float, width: Float, height: Float, corner: Float) =
        drawRoundRect(color, Offset(x, y) * u, Size(width, height) * u, CornerRadius(corner * u))
    drawCircle(Toy.Butter, 13f * u, Offset(24f, 15f) * u)
    drawCircle(Toy.Ink, 2.6f * u, Offset(24f, 15f) * u)
    for ((x, y) in listOf(24f to 7.6f, 31f to 12.7f, 28.3f to 21f, 19.7f to 21f, 17f to 12.7f)) {
        drawCircle(Toy.Ink, 2.9f * u, Offset(x, y) * u)
    }
    box(Toy.Cobalt, 4f, 29f, 40f, 19f, 5f)
    clipRect(bottom = 70f * u) { box(Toy.Cobalt, 4f, 50f, 40f, 26f, 5f) }
    box(Toy.Ink, 11f, 36f, 26f, 4f, 2f)
    val ticket = Path().apply {
        moveTo(14f * u, 38f * u)
        val foot = listOf(
            34f to 38f, 34f to 61f, 30.7f to 58.6f, 27.3f to 61f, 24f to 58.6f, 20.7f to 61f, 17.3f to 58.6f, 14f to 61f,
        )
        for ((x, y) in foot) lineTo(x * u, y * u)
        close()
    }
    drawPath(ticket, Color.White)
}

@Composable
private fun Sum(shelf: ShelfState) {
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val ink = printed()
    Column(
        Modifier
            .padding(top = 16.dp)
            .drawBehind {
                val line = 3.dp.toPx()
                val dash = PathEffect.dashPathEffect(floatArrayOf(line * 2, line))
                drawLine(ink.copy(alpha = 0.3f), Offset(0f, line / 2), Offset(size.width, line / 2), line, pathEffect = dash)
            }
            .padding(top = 19.dp),
        Arrangement.spacedBy(6.dp),
    ) {
        val big = type.h2.copy(ink, if (m.width < 620f) 19.sp else 22.sp, letterSpacing = (-0.015).em, lineHeight = 1.2.em)
        val body = type.body.copy(color = ink)
        @Composable
        fun Line(what: String, sum: String, style: TextStyle, sumStyle: TextStyle) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                BasicText(what, style = style, softWrap = false)
                BasicText(sum, style = sumStyle, softWrap = false)
            }
        }
        Line(ShelfCopy.Total, ShelfCopy.total(shelf.items), big, big)
        val seen = ShelfCopy.pickedUp(shelf.seen.size, shelf.items)
        Line(ShelfCopy.PickedUp, seen, body, body.copy(fontWeight = FontWeight.SemiBold))
    }
}

/** The barcode, as wide as the receipt, each bar from one whole pixel to another. */
@Composable
private fun Bars() {
    val bars = remember { code39(ShelfCopy.Barcode) }
    val ink = printed()
    Spacer(
        Modifier
            .padding(top = 22.dp)
            .fillMaxWidth()
            .height(64.dp)
            .semantics {
                role = Role.Image
                contentDescription = ShelfCopy.BarcodeLabel
            }
            .drawBehind {
                val unit = size.width / (bars.last().last + 1)
                for (bar in bars) {
                    val from = (bar.first * unit).roundToInt().toFloat()
                    val to = ((bar.last + 1) * unit).roundToInt().toFloat()
                    drawRect(ink, Offset(from, 0f), Size(to - from, size.height))
                }
            },
    )
}
