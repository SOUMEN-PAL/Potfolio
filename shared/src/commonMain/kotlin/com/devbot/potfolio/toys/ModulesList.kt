package com.devbot.potfolio.toys

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.content.ModulesCopy
import com.devbot.potfolio.content.ModulesFeature
import com.devbot.potfolio.content.ModulesLayer
import com.devbot.potfolio.content.StructureFigure
import kotlin.math.ceil

/*
 * The two lists that go with the machines. A row and its drawer, or its block on the server, light each other: what is picked
 * and what the pointer is on is in ModulesState, whichever of the two it was done to.
 */

/** The eight layers of the app, a drawer each. Without a [state] there is nothing to pick, and they are only words. */
@Composable
internal fun ModulesLayers(structure: StructureFigure, state: ModulesState?, sizes: ModulesSizes, onPick: (Int) -> Unit = {}) {
    val layers = state?.layers ?: remember(structure) { ModulesCopy.layers(structure) }
    Column {
        ListTitle(ModulesCopy.appTitle(structure), sizes)
        Cabinet(sizes) {
            for (layer in layers) {
                val row = state?.let { RowState(it.layer == layer.n, it.overLayer == layer.n) }
                val said = "${layer.title}, ${layer.note}. ${(layer.modules + listOfNotNull(layer.more)).joinToString()}"
                ListRow(row, said, sizes, { onPick(layer.n) }, { state?.hover(it, layer.n) }) { on ->
                    LayerRow(layer, on, sizes)
                }
            }
        }
    }
}

/** The server's seven modules, the ones above importing from those below, and the two slabs they all stand on. */
@Composable
internal fun ModulesFeatures(structure: StructureFigure, state: ModulesState?, sizes: ModulesSizes) {
    val features = state?.features ?: remember(structure) { ModulesCopy.features(structure) }
    Column {
        ListTitle(ModulesCopy.serverTitle(structure), sizes)
        Cabinet(sizes) {
            for (feature in features) {
                val row = state?.let { RowState(it.feature == feature.name, it.overFeature == feature.name) }
                val said = with(feature) { "$name, $holds. ${this.state}. $imports" }
                ListRow(row, said, sizes, { state?.pick(feature.name) }, { state?.hover(it, feature.name) }) { on ->
                    FeatureRow(feature, on, sizes)
                }
            }
        }
        Foundations(structure, sizes)
    }
}

@Composable
private fun ListTitle(text: String, sizes: ModulesSizes) {
    val style = LocalToyType.current.h2.copy(LocalGround.current.ink, sizes.listTitle.sp)
    val set = style.copy(lineHeight = 1.08.em, letterSpacing = (-0.02).em)
    ToyText(text, set, Modifier.padding(top = 56.dp, bottom = 16.dp), heading = true, balance = true, room = sizes.column)
}

/** The case around the rows. Of two columns the first is filled first, and rows next to each other are equally tall. */
@Composable
private fun Cabinet(sizes: ModulesSizes, rows: @Composable () -> Unit) {
    Layout(rows, Modifier.modulesCard(28.dp).padding(ModulesSizes.ListEdge.dp)) { measurables, _ ->
        val parts = measurables.map { it.measure(wide(sizes.row)) }
        val down = if (sizes.two) (parts.size + 1) / 2 else parts.size
        val tall = (0 until down).map { i -> maxOf(parts[i].height, parts.getOrNull(i + down)?.height ?: 0) }
        val tops = tall.runningFold(0) { y, height -> y + height + px(2f) }
        layout(px(sizes.column - ModulesSizes.ListEdge * 2), tops.last() - px(2f)) {
            parts.forEachIndexed { i, row -> row.place(i / down * px(sizes.row + ModulesSizes.ColumnGap), tops[i % down]) }
        }
    }
}

/** Whether a row is picked, and whether the pointer is on what it stands for. */
private data class RowState(val picked: Boolean, val over: Boolean)

/** One row, [said] to those who can't see it. The picked one sticks out of its case, as its drawer does. */
@Composable
private fun ListRow(
    row: RowState?,
    said: String,
    sizes: ModulesSizes,
    onPick: () -> Unit,
    onHover: (Boolean) -> Unit,
    words: @Composable (on: Boolean) -> Unit,
) {
    val edges = Modifier.heightIn(min = 64.dp).padding(start = 10.dp, end = 14.dp, top = 11.dp, bottom = 12.dp)
    if (row == null) {
        Box(Modifier.clearAndSetSemantics { text = AnnotatedString(said) }.then(edges), Alignment.CenterStart) { words(false) }
        return
    }
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    if (hovered) {
        // Also when the row goes away under the pointer, as with the other half's key pressed on the keyboard.
        DisposableEffect(Unit) {
            onHover(true)
            onDispose { onHover(false) }
        }
    }
    val raised = lit(Toy.White, Night.Key)
    val cap = animateColorAsState(
        if (row.picked) lit(Toy.Ink, Night.KeyOnSheet) else if (hovered || row.over) raised else raised.copy(alpha = 0f),
        timed(150),
    )
    val out = animateFloatAsState(if (row.picked && sizes.beside) ModulesSizes.RowOut else 0f, timed(400, ModulesSpring))
    Box(
        Modifier
            .press(source, onPick, role = Role.Switch)
            .picked(row.picked)
            .semantics { contentDescription = said }
            .graphicsLayer { translationX = out.value.dp.toPx() }
            .focusRing(source, corner = 20.dp)
            .drawBehind { drawRoundRect(cap.value, cornerRadius = CornerRadius(20.dp.toPx())) }
            .then(edges),
        Alignment.CenterStart,
    ) {
        Box(Modifier.clearAndSetSemantics {}) { words(row.picked) }
    }
}

/** The draft's own spring, a little past the end and back. */
internal val ModulesSpring = CubicBezierEasing(0.3f, 1.7f, 0.45f, 1f)

private const val BadgeGap = 14f

/** A layer's badge, its name with its modules beside or below it, and what it is for. */
@Composable
private fun LayerRow(layer: ModulesLayer, on: Boolean, sizes: ModulesSizes) {
    val type = LocalToyType.current
    val ink = if (on) Toy.White else lit(Toy.Ink, Night.Moon)
    val (cap, print) = modulesPaint(layer.n)
    val badge = 54f
    val room = sizes.row - 24f - badge - BadgeGap
    val many = layer.modules.size > 2
    val small = LocalToyMetrics.current.small
    Row(horizontalArrangement = Arrangement.spacedBy(BadgeGap.dp)) {
        Box(
            Modifier.padding(top = 1.dp).size(badge.dp, 48.dp).badge(cap).padding(bottom = 5.dp),
            Alignment.Center,
        ) {
            BasicText(layer.level, style = type.h2.copy(print, 18.sp, lineHeight = 1.em, letterSpacing = 0.em), softWrap = false)
        }
        Layout(
            content = {
                BasicText(layer.name, style = rowName(type, ink), softWrap = false)
                Chips(layer.modules + listOfNotNull(layer.more), cap, print, room)
                val note = type.body.copy(ink, 16.sp, lineHeight = 1.3.em)
                ToyText(layer.note, note, balance = true, room = room)
            },
        ) { measurables, _ ->
            val name = measurables[0].measure(Constraints())
            val chips = measurables[1].measure(Constraints(maxWidth = px(room)))
            val note = measurables[2].measure(wide(room))
            val gap = 4f
            // Where a browser would place them: heights with decimals add up otherwise than whole pixels do.
            val line = 23f
            val chip = inDp(chips.height)
            if (!many && inDp(name.width) + 12f + inDp(chips.width) <= room) {
                val first = maxOf(line, chip)
                layout(px(room), px(first + gap) + note.height) {
                    name.place(0, px((first - line) / 2) - (name.height - px(line)) / 2)
                    chips.place(name.width + px(12f), px((first - chip) / 2))
                    note.place(0, px(first + gap))
                }
            } else if (many) {
                val under = line + gap + inDp(note.height) + gap + 3f
                layout(px(room), px(under + chip)) {
                    name.place(0, -(name.height - px(line)) / 2)
                    note.place(0, px(line + gap))
                    chips.place(0, px(under))
                }
            } else {
                layout(px(room), px(line + gap + chip + gap) + note.height) {
                    name.place(0, -(name.height - px(line)) / 2)
                    chips.place(0, px(line + gap))
                    note.place(0, px(line + gap + chip + gap))
                }
            }
        }
    }
}

private fun rowName(type: ToyType, ink: Color): TextStyle =
    type.h2.copy(ink, 20.sp, lineHeight = 1.15.em, letterSpacing = (-0.015).em)

/** The modules of a layer, in its color. None is left alone in the last line. */
@Composable
private fun Chips(names: List<String>, cap: Color, on: Color, room: Float) {
    Layout(content = { for (name in names) ModulesChip(name, cap, on) }) { measurables, _ ->
        val chips = measurables.map { it.measure(Constraints()) }
        val lines = chipLines(chips.map { inDp(it.width) }, gap = 5f, room)
        fun wide(line: IntRange) = line.sumOf { chips[it].width } + px(5f) * (line.count() - 1)
        val pitch = ChipHeight + 5f
        layout(lines.maxOf(::wide), px(pitch * lines.size - 5f)) {
            lines.forEachIndexed { i, line ->
                var x = 0
                for (chip in line) {
                    chips[chip].place(x, px(pitch * i))
                    x += chips[chip].width + px(5f)
                }
            }
        }
    }
}

private const val ChipHeight = 26.2f

/** A small block with a module's name on it. */
@Composable
internal fun ModulesChip(name: String, cap: Color, on: Color) {
    val style = LocalToyType.current.key.copy(on, 14.sp, lineHeight = 1.3.em)
    Layout(
        { BasicText(name, style = style, softWrap = false) },
        Modifier.modulesPart(cap, 7.dp, Light, 1.dp, Color.Black.copy(alpha = 0.18f), 2.dp),
    ) { measurables, _ ->
        val word = measurables[0].measure(Constraints())
        val line = 14f * 1.3f
        layout(word.width + px(18f), px(ChipHeight)) { word.place(px(9f), px(3f + line / 2) - (word.height + 1) / 2) }
    }
}

/** A module of the server: a frame if it is only planned, or a block; its name, what it holds and what it imports. */
@Composable
private fun FeatureRow(feature: ModulesFeature, on: Boolean, sizes: ModulesSizes) {
    val type = LocalToyType.current
    val measurer = rememberTextMeasurer()
    val ink = if (on) Toy.White else lit(Toy.Ink, Night.Moon)
    val name = rowName(type, ink)
    val body = type.body.copy(ink, 16.sp, lineHeight = 1.3.em)
    val tag = type.body.copy(ink, 15.sp, if (feature.built) FontWeight.Bold else FontWeight.SemiBold, lineHeight = 1.3.em)
    val tagWidth = remember(measurer, feature, tag) { measurer.wide(feature.state, tag) } + if (feature.built) 24f else 0f
    val room = sizes.row - 24f - 48f - BadgeGap * 2 - ceil(tagWidth)
    val gap = 8f
    val fits = remember(measurer, feature, name, body, room) {
        // Within a pixel, as the tag beside them has a whole number of those.
        measurer.wide(feature.name, name) + gap + measurer.wide(feature.holds, body) <= room + 1f
    }
    Row(horizontalArrangement = Arrangement.spacedBy(BadgeGap.dp), verticalAlignment = Alignment.CenterVertically) {
        val block = Modifier.padding(start = 2.dp).size(46.dp, 42.dp)
        if (feature.built) {
            Spacer(block.badge(Toy.Persimmon))
        } else {
            Spacer(
                block.drawBehind {
                    val line = 5.dp.toPx()
                    drawRoundRect(Toy.Persimmon, alpha = 0.22f, cornerRadius = CornerRadius(13.dp.toPx()))
                    val inner = Size(size.width - line, size.height - line)
                    drawRoundRect(Toy.Persimmon, Offset(line / 2, line / 2), inner, CornerRadius(10.5.dp.toPx()), Stroke(line))
                },
            )
        }
        Column(Modifier.width(room.dp)) {
            val holds = body.copy(color = if (on) ModulesLilac else LocalGround.current.soft)
            if (fits) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
                    BasicText(feature.name, Modifier.alignByBaseline(), name, softWrap = false)
                    BasicText(feature.holds, Modifier.alignByBaseline(), holds, softWrap = false, overflow = TextOverflow.Visible)
                }
            } else {
                BasicText(feature.name, style = name, softWrap = false)
                ToyText(feature.holds, holds, balance = true, room = room)
            }
            // Three of them import nothing, and the reader's place goes by texts that are there once.
            CompositionLocalProvider(LocalReadersPlace provides null) {
                ToyText(feature.imports, body, balance = true, room = room)
            }
        }
        if (feature.built) {
            val chip = Modifier.modulesPart(Toy.Persimmon, 10.dp).padding(start = 12.dp, end = 12.dp, top = 5.dp, bottom = 6.dp)
            BasicText(feature.state, chip, tag.copy(color = Toy.Ink), softWrap = false)
        } else {
            BasicText(feature.state, style = tag, softWrap = false)
        }
    }
}

/** How wide it is to a fraction of a pixel. The size of a text is a whole number of them. */
private fun TextMeasurer.wide(text: String, style: TextStyle): Float =
    measure(text, style, softWrap = false).let { (it.getLineRight(0) - it.getLineLeft(0)) / it.layoutInput.density.density }

/** What all of the server's modules stand on: two slabs, as under the blocks. */
@Composable
private fun Foundations(structure: StructureFigure, sizes: ModulesSizes) {
    val type = LocalToyType.current
    val slabs: @Composable (Modifier) -> Unit = { modifier ->
        structure.serverFoundations.forEachIndexed { i, (name, note) ->
            val made = (if (i == 0) Plastic(ModulesPink, Toy.Ink) else Plastic(Toy.Ink, Toy.White)).card()
            val ink = made.on
            val slab = if (i == 0) {
                Modifier.modulesPart(made.cap, 12.dp, Light.copy(alpha = lit(0.4f, 0.12f)), 2.dp, Color.Black.copy(alpha = 0.12f), 5.dp)
            } else {
                Modifier.modulesPart(made.cap, 12.dp, Color.White.copy(alpha = 0.16f), 2.dp)
            }
            Row(
                modifier
                    .clearAndSetSemantics { text = AnnotatedString("$name: $note") }
                    .then(slab)
                    .padding(start = 20.dp, end = 20.dp, top = 13.dp, bottom = 15.dp),
                Arrangement.spacedBy(8.dp),
            ) {
                val title = type.h2.copy(ink, 19.sp, lineHeight = 1.5.em, letterSpacing = (-0.015).em)
                BasicText(name, Modifier.alignByBaseline(), title, softWrap = false)
                BasicText(note, Modifier.alignByBaseline(), type.body.copy(color = ink), softWrap = false)
            }
        }
    }
    Box(Modifier.padding(top = 15.dp).width(sizes.column.dp)) {
        if (sizes.two) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { slabs(Modifier.weight(1f)) }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { slabs(Modifier.width(sizes.column.dp)) }
        }
    }
}

internal val ModulesPink = Color(0xFFFFB5CC)
internal val ModulesLilac = Color(0xFFCDBDFF)
private val CardSide = Color(0xFFB6A4EC)

/** The color of layer [n]'s blocks, and of what is printed on them. */
internal fun modulesPaint(n: Int): Pair<Color, Color> = when (n) {
    ModulesCopy.FeatureLayer -> Toy.Persimmon to Toy.Ink
    1, 3, 6 -> ModulesPink to Toy.Ink
    else -> Toy.Cobalt to Toy.White
}

private val Light = Color.White.copy(alpha = 0.32f)

/** A row's badge, moulded like the blocks it stands for. */
private fun Modifier.badge(cap: Color) = modulesPart(cap, 13.dp, Light, 2.dp, Color.Black.copy(alpha = 0.16f), 5.dp)

/*
 * What follows is made of round rectangles that lie on each other. The hard lines along their edges could be paths, but there are
 * dozens of them, and drawing a path costs far more whenever the page moves.
 */

/** A card as this chapter has them: thick, and with a hard light along its top edge. */
@Composable
internal fun Modifier.modulesCard(round: Dp): Modifier {
    val card = LocalGround.current.card
    val side = lit(CardSide, Night.KeySide)
    val edge = lit(Color.White, mix(card, Color.White, 0.14f))
    return drawBehind {
        val corner = CornerRadius(round.toPx())
        val light = 1.dp.toPx()
        drawRoundRect(side, Offset(0f, 7.dp.toPx()), size, corner)
        drawRoundRect(edge, cornerRadius = corner)
        drawRoundRect(card, Offset(0f, light), Size(size.width, size.height - light), corner)
    }
}

/** Something flat in [cap], with a hard [light] along its [top] edge and a [shade] along its [foot], as if it were moulded. */
internal fun Modifier.modulesPart(
    cap: Color,
    round: Dp,
    light: Color = Color.Transparent,
    top: Dp = 0.dp,
    shade: Color = Color.Transparent,
    foot: Dp = 0.dp,
): Modifier = drawBehind {
    val corner = CornerRadius(round.toPx())
    val over = top.toPx()
    val under = foot.toPx()
    if (foot > 0.dp) drawRoundRect(shade.compositeOver(cap), cornerRadius = corner)
    if (top > 0.dp) drawRoundRect(light.compositeOver(cap), size = Size(size.width, size.height - under), cornerRadius = corner)
    drawRoundRect(cap, Offset(0f, over), Size(size.width, size.height - over - under), corner)
}
