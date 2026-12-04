package com.devbot.potfolio.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.motion.Reveal
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalMetrics
import com.devbot.potfolio.theme.LocalType

// ---- Rules, paper and hatching -------------------------------------------------------

fun Modifier.topRule(color: Color = Drafting.Ink, width: Dp = 1.dp): Modifier = drawBehind {
    val s = width.toPx()
    drawLine(color, Offset(0f, s / 2), Offset(size.width, s / 2), s)
}

fun Modifier.bottomRule(color: Color = Drafting.Ink, width: Dp = 1.dp): Modifier = drawBehind {
    val s = width.toPx()
    drawLine(color, Offset(0f, size.height - s / 2), Offset(size.width, size.height - s / 2), s)
}

fun Modifier.startRule(color: Color = Drafting.Ink, width: Dp = 1.dp): Modifier = drawBehind {
    val s = width.toPx()
    drawLine(color, Offset(s / 2, 0f), Offset(s / 2, size.height), s)
}

/** Faint drafting-paper grid, scrolling with the content it's applied to. */
fun Modifier.gridPaper(step: Dp = 24.dp, color: Color = Drafting.GridLine): Modifier = drawBehind {
    val px = step.toPx()
    val s = 1.dp.toPx()
    var x = 0f
    while (x < size.width) {
        drawLine(color, Offset(x, 0f), Offset(x, size.height), s); x += px
    }
    var y = 0f
    while (y < size.height) {
        drawLine(color, Offset(0f, y), Offset(size.width, y), s); y += px
    }
}

/**
 * The drafting-paper grid behind a scrolling page. Rather than ruling the whole page, it draws
 * one window's worth of lines once and slides them by the scroll offset in its own layer, so
 * scrolling only moves a layer and never redraws a line. The lines land where [gridPaper]'s
 * would on the page, which the theme morph's cells rely on.
 */
@Composable
fun ScrollingGridPaper(scrollPx: () -> Int, modifier: Modifier = Modifier, step: Dp = 24.dp) {
    Spacer(
        modifier
            .fillMaxSize()
            .graphicsLayer { translationY = -(scrollPx() % step.toPx()) }
            .drawBehind {
                val px = step.toPx()
                val s = 1.dp.toPx()
                val color = Drafting.GridLine
                // One extra row below, so the slide never uncovers the bottom edge.
                val bottom = size.height + px
                var x = 0f
                while (x < size.width) {
                    drawLine(color, Offset(x, 0f), Offset(x, bottom), s); x += px
                }
                var y = 0f
                while (y < bottom) {
                    drawLine(color, Offset(0f, y), Offset(size.width, y), s); y += px
                }
            },
    )
}

/** Gives [content] a layer of its own, so redrawing it never redraws what's around it. */
@Composable
fun Layer(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().graphicsLayer(), content = content)
}

/** 45° hatching, the drawing convention for "something goes here". */
fun Modifier.hatched(color: Color = Drafting.Hatch, spacing: Dp = 10.dp): Modifier = clipToBounds().drawBehind {
    val step = spacing.toPx()
    val s = 1.dp.toPx()
    var x = -size.height
    while (x < size.width) {
        drawLine(color, Offset(x, size.height), Offset(x + size.height, 0f), s); x += step
    }
}

fun Modifier.dashedBorder(color: Color = Drafting.Ink, width: Dp = 1.dp): Modifier = drawBehind {
    val s = width.toPx()
    drawRect(
        color = color,
        topLeft = Offset(s / 2, s / 2),
        size = Size(size.width - s, size.height - s),
        style = Stroke(s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
    )
}

// ---- Text ----------------------------------------------------------------------------

@Composable
fun Txt(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    softWrap: Boolean = true,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = if (color == Color.Unspecified) style else style.copy(color = color),
        softWrap = softWrap,
        maxLines = if (softWrap) Int.MAX_VALUE else 1,
    )
}

/** Mono, upper-case annotation text such as "DRAWING" or "TARGETS". */
@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Drafting.InkMuted,
    softWrap: Boolean = true,
) {
    Txt(text.uppercase(), LocalType.current.label, modifier, color, softWrap)
}

/** Red section number, e.g. "3 — PARTS". */
@Composable
fun Kicker(text: String, modifier: Modifier = Modifier) {
    Txt(text.uppercase(), LocalType.current.kicker, modifier)
}

/** Text with a hand-drawn underline under every line, e.g. the big email address. */
@Composable
fun UnderlinedText(
    text: String,
    style: TextStyle,
    underline: Color,
    thickness: Dp,
    offset: Dp,
    modifier: Modifier = Modifier,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    BasicText(
        text = text,
        modifier = modifier.drawBehind {
            val l = layout ?: return@drawBehind
            val t = thickness.toPx()
            for (i in 0 until l.lineCount) {
                val y = l.getLineBaseline(i) + offset.toPx()
                drawLine(underline, Offset(l.getLineLeft(i), y), Offset(l.getLineRight(i), y), t)
            }
        },
        style = style,
        onTextLayout = { layout = it },
    )
}

// ---- Links ---------------------------------------------------------------------------

/** A link with no URL yet: shown as plain content, never as something clickable. */
val LinkTarget.isPlaceholder: Boolean get() = this is LinkTarget.Url && href == null

/**
 * A clickable region that opens [target]. [content] gets whether the pointer is over it,
 * so rows and cards can colour their title on hover. A placeholder target renders the
 * content as-is, with no pointer cursor and no hover.
 */
@Composable
fun LinkArea(
    target: LinkTarget,
    modifier: Modifier = Modifier,
    content: @Composable (hovered: Boolean) -> Unit,
) {
    if (target.isPlaceholder) {
        Box(modifier) { content(false) }
        return
    }
    val navigator = LocalNavigator.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Box(
        modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(source)
            .clickable(interactionSource = source, indication = null, role = Role.Button) { navigator.open(target) },
    ) {
        content(hovered)
    }
}

/** An inline text link: ink, turning redline on hover. Not drawn at all until it has a URL. */
@Composable
fun TextLink(
    text: String,
    target: LinkTarget,
    style: TextStyle,
    modifier: Modifier = Modifier,
    underline: Boolean = false,
) {
    if (target.isPlaceholder) return
    LinkArea(target, modifier) { hovered ->
        Txt(
            text = text,
            style = style.copy(
                color = if (hovered) Drafting.Redline else style.color,
                textDecoration = if (underline) TextDecoration.Underline else null,
            ),
        )
    }
}

// ---- Drawing furniture ---------------------------------------------------------------

/** A circled reference letter, like "A" pointing from Fig. 1 to part 01. */
@Composable
fun Callout(letter: String, size: Dp = 30.dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).border(1.5.dp, Drafting.Redline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Txt(letter, LocalType.current.mono, color = Drafting.Redline)
    }
}

/**
 * The heading every section opens with: a red kicker beside a large title,
 * plus optional [trailing] content pushed to the far end (it receives the modifier to apply).
 */
@Composable
fun SectionHeading(
    kicker: String,
    title: String,
    titleStyle: TextStyle = LocalType.current.h2,
    trailing: (@Composable (Modifier) -> Unit)? = null,
) {
    val heading = Modifier.semantics { heading() }
    if (LocalMetrics.current.isCompact) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Kicker(kicker)
            Txt(title, titleStyle, heading)
            trailing?.invoke(Modifier)
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Kicker(kicker, Modifier.alignByBaseline())
            Txt(title, titleStyle, heading.weight(1f).alignByBaseline())
            trailing?.invoke(Modifier.alignByBaseline())
        }
    }
}

/** A full-width section of the sheet, ruled off at the bottom and registered for the index. */
@Composable
fun SheetSection(
    modifier: Modifier = Modifier,
    bottomRuleWidth: Dp = 1.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val m = LocalMetrics.current
    Column(
        modifier
            .fillMaxWidth()
            .bottomRule(width = bottomRuleWidth)
            .padding(horizontal = m.sectionPaddingH, vertical = m.sectionPaddingV),
    ) {
        // The whole section slides in once, and its construction lines trace with it.
        Reveal(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
fun VSpace(height: Dp) = Spacer(Modifier.size(width = 0.dp, height = height))

// ---- Responsive layout ---------------------------------------------------------------

/** Lets children of [Split] claim a share of a row, or the full width when stacked. */
interface SplitScope {
    fun Modifier.share(weight: Float = 1f): Modifier
}

private object StackedSplitScope : SplitScope {
    override fun Modifier.share(weight: Float): Modifier = fillMaxWidth()
}

private class RowSplitScope(private val row: RowScope) : SplitScope {
    override fun Modifier.share(weight: Float): Modifier = with(row) { this@share.weight(weight) }
}

/** A row of weighted columns that stacks into one column when [stacked]. */
@Composable
fun Split(
    stacked: Boolean,
    gap: Dp,
    modifier: Modifier = Modifier,
    stackedGap: Dp = gap,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    content: @Composable SplitScope.() -> Unit,
) {
    if (stacked) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(stackedGap)) { StackedSplitScope.content() }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = verticalAlignment) {
            RowSplitScope(this).content()
        }
    }
}

/** A simple grid: [items] in rows of [columns], each cell an equal share. */
@Composable
fun <T> Grid(
    items: List<T>,
    columns: Int,
    gap: Dp,
    modifier: Modifier = Modifier,
    cell: @Composable (T) -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { Box(Modifier.weight(1f)) { cell(it) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
