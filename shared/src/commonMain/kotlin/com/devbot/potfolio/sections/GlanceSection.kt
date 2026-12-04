package com.devbot.potfolio.sections

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import com.devbot.potfolio.construction.construction
import com.devbot.potfolio.content.Entry
import com.devbot.potfolio.content.GlanceFigure
import com.devbot.potfolio.content.GlanceStat
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.Project
import com.devbot.potfolio.content.Screen
import com.devbot.potfolio.content.ShippedApp
import com.devbot.potfolio.content.StatChart
import com.devbot.potfolio.content.timelinePoint
import com.devbot.potfolio.motion.LocalReducedMotion
import com.devbot.potfolio.motion.LocalRevealProgress
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalMetrics
import com.devbot.potfolio.theme.LocalType
import com.devbot.potfolio.ui.Label
import com.devbot.potfolio.ui.LinkArea
import com.devbot.potfolio.ui.LinkTarget
import com.devbot.potfolio.ui.LocalNavigator
import com.devbot.potfolio.ui.SectionHeading
import com.devbot.potfolio.ui.SheetSection
import com.devbot.potfolio.ui.Txt
import com.devbot.potfolio.ui.VSpace
import com.devbot.potfolio.ui.startRule
import com.devbot.potfolio.ui.topRule
import kotlin.math.floor
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.painterResource

/**
 * Fig. 0, the story as one drawing, for anyone who'd rather look than read: a column per year
 * holding the apps built that year, the moments and the job underneath, then four numbers, each
 * over a small drawing of itself. Labels only; the chapters below carry the words.
 */
@Composable
fun GlanceSection(portfolio: Portfolio, kicker: String) {
    val fig = portfolio.glance
    SheetSection {
        SectionHeading(
            kicker = kicker,
            title = fig.title,
            titleStyle = LocalType.current.h2Small,
            trailing = { Label("${fig.from} → now", it) },
        )
        VSpace(44.dp)
        Years(fig, portfolio.projectsByDate, portfolio.apps.filter { it.inStores }, portfolio.writing)
        VSpace(56.dp)
        Numbers(fig.stats)
    }
}

// ---- The years ---------------------------------------------------------------------------

/** Below this the drawing keeps its width and scrolls sideways, so the phones and names stay legible. */
private val MinWidth = 960.dp

/** The phone's bezel, and its screen's width ÷ height (the creatives' screens are 269 × 600). */
private val Bezel = 3.dp
private const val ScreenAspect = 269f / 600f

/**
 * How many phones wide a year's column is: one per phone, but at least two in a year with any, so
 * its moments fit beside them, and just one in a year with none.
 */
private fun phonesWide(count: Int): Int = if (count == 0) 1 else maxOf(count, 2)

/** The year a date such as "2023" or "Dec 2023" falls in. */
internal fun yearOf(date: String): Int? = timelinePoint(date)?.let { floor(it).toInt() }

/**
 * Where everything in the drawing goes, for one width. Each year is a column as wide as the phones
 * built in it ([phonesWide]), so a busy year gets room and a quiet one doesn't sit empty. Phones
 * sit side by side in their year's column; anything with a month ([x]) runs left to right through
 * its own column.
 */
internal class YearColumns(val width: Dp, val from: Int, val now: Float, projectYears: List<Int>) {
    val years: List<Int> = (from..floor(now).toInt()).toList()
    val counts: List<Int> = years.map { year -> projectYears.count { it == year } }

    /** One phone's share of the width. */
    val unit: Dp = width / counts.sumOf { phonesWide(it) }

    /** The left edge of each column, and the right edge of the last one. */
    val starts: List<Dp> = counts.runningFold(0.dp) { left, n -> left + unit * phonesWide(n) }

    fun column(year: Int): Int = (year - from).coerceIn(0, years.lastIndex)
    fun columnWidth(i: Int): Dp = starts[i + 1] - starts[i]

    /** Where a moment falls: in its year's column, as far across as it is through the year. */
    fun x(t: Float): Dp {
        val i = column(floor(t).toInt())
        return starts[i] + columnWidth(i) * (t - years[i]).coerceIn(0f, 1f)
    }

    /** The centre of the [k]th phone in [column]; the column's phones are centred as a group. */
    fun phoneCenter(column: Int, k: Int): Dp =
        starts[column] + (columnWidth(column) - unit * counts[column]) / 2 + unit * (k + 0.5f)

    val phoneW: Dp = min(unit * 0.74f, 72.dp)
    val phoneH: Dp = (phoneW - Bezel * 2) / ScreenAspect + Bezel * 2

    // Top to bottom: the year band, the phones and their names, then one block for what happened.
    val bandH = 6.dp
    val yearTop = bandH + 8.dp
    val phoneTop = yearTop + 34.dp
    val nameGap = 8.dp
    val nameH = 32.dp
    val milestoneY = phoneTop + phoneH + nameGap + nameH + 30.dp
    val builtTop = milestoneY + 30.dp
    val barTop = builtTop + 26.dp
    val barH = 20.dp
    val iconsTop = barTop + barH + 10.dp
    val iconSize = 28.dp
    val postsBase = iconsTop + iconSize + 40.dp
    val height = postsBase + 14.dp
}

@Composable
private fun Years(fig: GlanceFigure, projects: List<Project>, apps: List<ShippedApp>, writing: List<Entry>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = max(maxWidth, MinWidth)
        val years = remember(projects, fig) { projects.map { yearOf(it.year) ?: fig.from } }
        val cols = remember(width, fig, years) {
            YearColumns(width, fig.from, timelinePoint(fig.now) ?: (fig.from + 5f), years)
        }
        val scrolls = maxWidth < MinWidth
        val scroll = if (scrolls) Modifier.horizontalScroll(rememberScrollState()) else Modifier
        val summary = remember(fig, projects, writing) { describe(fig, projects, writing) }
        val drawing = rememberYearsDrawing(cols, fig, writing)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            Box(Modifier.fillMaxWidth().then(scroll)) {
                Box(
                    Modifier
                        .width(width)
                        .height(cols.height)
                        .construction("Row { YearColumn(Modifier.weight(phones)) }")
                        .semantics { contentDescription = summary }
                        .then(drawing),
                ) {
                    // Each phone takes the next place in its year's column.
                    val placed = IntArray(cols.years.size)
                    projects.forEachIndexed { i, project ->
                        val column = cols.column(years[i])
                        val center = cols.phoneCenter(column, placed[column]++)
                        PhoneCard(project, i, cols, Modifier.offset(x = center - cols.unit / 2, y = cols.phoneTop))
                    }
                    val barStart = cols.x(fig.stints.firstOrNull()?.from?.let(::timelinePoint) ?: cols.now)
                    apps.forEachIndexed { i, app ->
                        AppMark(app, cols.iconSize, Modifier.offset(x = barStart + (cols.iconSize + 8.dp) * i, y = cols.iconsTop))
                    }
                }
            }
            // A drawing wider than the screen says so, the way a sheet points to the next one.
            if (scrolls) Label("Sheet continues →", Modifier.padding(top = 10.dp), color = Drafting.Redline)
        }
    }
}

/** What the drawing shows, in a few sentences, for screen readers (the canvas text isn't in the tree). */
private fun describe(fig: GlanceFigure, projects: List<Project>, writing: List<Entry>): String = buildString {
    append("Built, year by year from ${fig.from}: ")
    append(
        projects.groupBy { yearOf(it.year) }.entries.joinToString("; ") { (year, built) ->
            "$year, ${built.joinToString { it.name }}"
        },
    )
    append(". ")
    append(fig.milestones.joinToString(postfix = ". ") { "${it.label}, ${it.date}" })
    append(fig.stints.joinToString(postfix = ". ") { "${fig.company} ${it.label} from ${it.from}, built ${it.built}" })
    append("${writing.count { timelinePoint(it.meta) != null }} posts written.")
}

/**
 * The year band and the block under the phones: milestones, the job and the posts. All of it is
 * drawn, so revealing the figure only redraws, never recomposes.
 */
@Composable
private fun rememberYearsDrawing(cols: YearColumns, fig: GlanceFigure, writing: List<Entry>): Modifier {
    val measurer = rememberTextMeasurer()
    val type = LocalType.current
    val reveal = LocalRevealProgress.current
    // Posts in the same month stack up as dots.
    val posts = remember(writing) { writing.mapNotNull { timelinePoint(it.meta) }.groupingBy { it }.eachCount() }
    val stints = remember(fig, cols) {
        fig.stints.map { (timelinePoint(it.from) ?: cols.from.toFloat()) to (it.to?.let(::timelinePoint) ?: cols.now) }
    }
    val milestones = remember(fig) { fig.milestones.map { timelinePoint(it.date) ?: fig.from.toFloat() } }
    return Modifier.drawWithCache {
        fun text(s: String, style: TextStyle = type.label): TextLayoutResult =
            measurer.measure(s.uppercase(), style, softWrap = false, maxLines = 1)
        val yearLabels = cols.years.map { text(it.toString()) }
        val nowLabel = text("Now")
        val milestoneLabels = fig.milestones.map { text(it.label) }
        val company = text(fig.company)
        val stintLabels = fig.stints.map { text(it.label) }
        val builtLabels = fig.stints.map { text(it.built) }
        val postsLabel = text("${posts.values.sum()} posts")

        val s = 1.dp.toPx()
        val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
        val diamond = Path()
        fun x(t: Float) = cols.x(t).toPx()

        onDrawBehind {
            val p = reveal()
            val ink = Drafting.Ink
            val muted = Drafting.InkMuted
            val red = Drafting.Redline
            val hair = Drafting.Hairline
            val paper = Drafting.Paper
            // The years fill in from the left, then the block under the phones fades in.
            val below = ((p - 0.45f) / 0.45f).coerceIn(0f, 1f)

            // The year band: one block per column, the year under it, a divider down its left edge.
            val bandH = cols.bandH.toPx()
            val yearTop = cols.yearTop.toPx()
            val shown = (p / 0.5f * cols.years.size).coerceIn(0f, cols.years.size.toFloat())
            cols.years.indices.forEach { i ->
                val f = (shown - i).coerceIn(0f, 1f)
                if (f <= 0f) return@forEach
                val l = cols.starts[i].toPx()
                val w = cols.columnWidth(i).toPx() * f
                if (i % 2 == 0) drawRect(ink, Offset(l, 0f), Size(w, bandH))
                drawRect(ink, Offset(l, 0f), Size(w, bandH), style = Stroke(s))
                drawText(yearLabels[i], color = ink, topLeft = Offset(l + 8.dp.toPx(), yearTop), alpha = f)
                if (i > 0) drawLine(hair, Offset(l, yearTop), Offset(l, size.height), s, pathEffect = dash, alpha = f)
            }
            // Now: a redline tick through the band, named at the end of the year row.
            if (shown >= cols.years.size) {
                val nowX = x(cols.now)
                drawLine(red, Offset(nowX, -4.dp.toPx()), Offset(nowX, bandH + 4.dp.toPx()), 2.dp.toPx())
                drawText(nowLabel, color = red, topLeft = Offset(nowX - nowLabel.size.width - 4.dp.toPx(), yearTop))
            }

            // Milestones: a redline diamond at the month, its name beside it.
            val my = cols.milestoneY.toPx()
            val r = 5.dp.toPx()
            milestones.forEachIndexed { i, t ->
                val mx = x(t)
                diamond.rewind()
                diamond.moveTo(mx, my - r)
                diamond.lineTo(mx + r, my)
                diamond.lineTo(mx, my + r)
                diamond.lineTo(mx - r, my)
                diamond.close()
                drawPath(diamond, red, alpha = below)
                val label = milestoneLabels[i]
                drawText(label, color = ink, topLeft = Offset(mx + r + 6.dp.toPx(), my - label.size.height / 2f), alpha = below)
            }

            // The job: one bar per stint, hatched while an intern and redline for the job I have
            // now, with what I built in each stint tagged above it.
            val barTop = cols.barTop.toPx()
            val barH = cols.barH.toPx()
            stints.forEachIndexed { i, (start, end) ->
                val l = x(start)
                val rr = x(end)
                val current = fig.stints[i].to == null
                if (current) {
                    drawRect(red, Offset(l, barTop), Size(rr - l, barH), alpha = below)
                } else {
                    clipRect(l, barTop, rr, barTop + barH) {
                        val step = 6.dp.toPx()
                        var hx = l - barH
                        while (hx < rr) {
                            drawLine(ink.copy(alpha = 0.35f), Offset(hx, barTop + barH), Offset(hx + barH, barTop), s, alpha = below)
                            hx += step
                        }
                    }
                    drawRect(ink, Offset(l, barTop), Size(rr - l, barH), style = Stroke(s), alpha = below)
                }
                val label = stintLabels[i]
                val lx = (l + rr) / 2 - label.size.width / 2f
                val ly = barTop + (barH - label.size.height) / 2
                if (!current) {
                    drawRect(paper, Offset(lx - 4.dp.toPx(), ly), Size(label.size.width + 8.dp.toPx(), label.size.height.toFloat()), alpha = below)
                }
                drawText(label, color = if (current) paper else ink, topLeft = Offset(lx, ly), alpha = below)
                val built = builtLabels[i]
                val cx = (l + rr) / 2
                val by = cols.builtTop.toPx()
                drawText(built, color = ink, topLeft = Offset(cx - built.size.width / 2f, by), alpha = below)
                drawLine(ink, Offset(cx, by + built.size.height + 2.dp.toPx()), Offset(cx, barTop), s, alpha = below)
            }
            stints.firstOrNull()?.let { (start, _) ->
                drawText(
                    company,
                    color = ink,
                    topLeft = Offset(x(start) - company.size.width - 10.dp.toPx(), barTop + (barH - company.size.height) / 2),
                    alpha = below,
                )
            }

            // Posts: one dot each, stacked by month, and how many there are.
            val base = cols.postsBase.toPx()
            posts.forEach { (t, count) ->
                repeat(count) { k -> drawCircle(ink, 3.5.dp.toPx(), Offset(x(t), base - k * 10.dp.toPx()), alpha = below) }
            }
            posts.keys.maxOrNull()?.let { last ->
                drawText(
                    postsLabel,
                    color = muted,
                    topLeft = Offset(x(last) + 12.dp.toPx(), base - postsLabel.size.height / 2f),
                    alpha = below,
                )
            }
        }
    }
}

/**
 * One project: a small phone showing its main screen (or a server, for a backend) with its name
 * underneath. It lifts and turns redline under the pointer, and opens the repo when clicked.
 */
@Composable
private fun PhoneCard(project: Project, index: Int, cols: YearColumns, modifier: Modifier) {
    val type = LocalType.current
    val navigator = LocalNavigator.current
    val reveal = LocalRevealProgress.current
    val reduced = LocalReducedMotion.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    // Read only inside graphicsLayer, so the lift animates without recomposing.
    val lift = animateFloatAsState(if (hovered && !reduced) 1f else 0f, tween(220), label = "lift")
    val url = project.url
    val click = if (url != null) {
        Modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(source, indication = null, role = Role.Button) { navigator.open(LinkTarget.Url(url)) }
    } else {
        Modifier
    }
    val screen = project.screen
    val shape = if (screen != null) RoundedCornerShape(cols.phoneW * 0.17f) else RoundedCornerShape(4.dp)
    Column(
        modifier
            .width(cols.unit)
            .graphicsLayer {
                // Each phone arrives a beat after the one before it.
                val shown = ((reveal() - 0.05f - index * 0.03f) / 0.3f).coerceIn(0f, 1f)
                alpha = shown
                translationY = (1f - shown) * 12.dp.toPx()
            }
            .hoverable(source)
            .then(click),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(cols.nameGap),
    ) {
        Box(
            Modifier
                .size(cols.phoneW, cols.phoneH)
                .graphicsLayer { translationY = -lift.value * 6.dp.toPx() }
                .background(Drafting.Paper, shape)
                .border(if (hovered) 2.dp else 1.5.dp, if (hovered) Drafting.Redline else Drafting.Ink, shape)
                .padding(Bezel),
        ) {
            if (screen != null) {
                ScreenImage(screen, project.name, Modifier.fillMaxSize().clip(RoundedCornerShape(cols.phoneW * 0.13f)))
            } else {
                ServerGlyph(Modifier.fillMaxSize())
            }
        }
        BasicText(
            text = project.name.uppercase(),
            modifier = Modifier.fillMaxWidth().height(cols.nameH),
            style = type.annotation.copy(
                color = if (hovered) Drafting.Redline else Drafting.InkMuted,
                textAlign = TextAlign.Center,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The screen for the page's palette. Both load once the figure starts to come into view. */
@Composable
private fun ScreenImage(screen: Screen, name: String, modifier: Modifier) {
    val reveal = LocalRevealProgress.current
    val inView by remember { derivedStateOf { reveal() > 0f } }
    if (!inView) return
    val light = painterResource(screen.light)
    val dark = painterResource(screen.dark)
    Image(
        painter = if (Drafting.current.isDark) dark else light,
        contentDescription = "$name, its main screen",
        modifier = modifier,
        contentScale = ContentScale.Crop,
    )
}

/** Three rack units, for a project that's a backend rather than an app. */
@Composable
private fun ServerGlyph(modifier: Modifier) {
    Spacer(
        modifier.drawBehind {
            val s = 1.dp.toPx()
            val pad = size.width * 0.14f
            val unit = size.width * 0.38f
            val gap = size.width * 0.12f
            var y = (size.height - unit * 3 - gap * 2) / 2
            repeat(3) { i ->
                drawRect(Drafting.Ink, Offset(pad, y), Size(size.width - pad * 2, unit), style = Stroke(s))
                drawCircle(if (i == 0) Drafting.Redline else Drafting.Ink, unit * 0.13f, Offset(pad + unit * 0.4f, y + unit / 2))
                val vx = size.width - pad - unit * 0.35f
                drawLine(Drafting.Ink, Offset(vx - unit * 0.5f, y + unit * 0.4f), Offset(vx, y + unit * 0.4f), s)
                drawLine(Drafting.Ink, Offset(vx - unit * 0.5f, y + unit * 0.6f), Offset(vx, y + unit * 0.6f), s)
                y += unit + gap
            }
        },
    )
}

/** A shipped app's store icon, linking to its listing. */
@Composable
private fun AppMark(app: ShippedApp, size: Dp, modifier: Modifier) {
    val icon = app.icon ?: return
    val shape = RoundedCornerShape(size * 0.24f)
    LinkArea(LinkTarget.Url(app.playStoreUrl ?: app.appStoreUrl), modifier.size(size)) { hovered ->
        Image(
            painterResource(icon),
            contentDescription = "${app.name} icon",
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .border(if (hovered) 2.dp else 1.dp, if (hovered) Drafting.Redline else Drafting.Hairline, shape),
            contentScale = ContentScale.Crop,
        )
    }
}

// ---- The numbers -------------------------------------------------------------------------

/** Four numbers in a row of cells (two by two on a phone), each over a small drawing of itself. */
@Composable
private fun Numbers(stats: List<GlanceStat>) {
    val columns = if (LocalMetrics.current.isCompact) 2 else stats.size.coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().topRule().construction("Row { NumberCell(Modifier.weight(1f)) }")) {
        stats.chunked(columns).forEachIndexed { r, row ->
            val rule = if (r > 0) Modifier.topRule(Drafting.Hairline) else Modifier
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).then(rule)) {
                row.forEachIndexed { i, stat ->
                    val divider = if (i > 0) Modifier.startRule(Drafting.Hairline) else Modifier
                    NumberCell(stat, first = i == 0, Modifier.weight(1f).fillMaxHeight().then(divider))
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun NumberCell(stat: GlanceStat, first: Boolean, modifier: Modifier) {
    val type = LocalType.current
    // A unit after the number ("1.1 MB") is set smaller, on the same baseline.
    val number = stat.value.substringBefore(' ')
    val unit = stat.value.substringAfter(' ', missingDelimiterValue = "")
    Column(
        modifier.padding(start = if (first) 0.dp else 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Txt(number, type.h2, Modifier.alignByBaseline(), softWrap = false)
            if (unit.isNotEmpty()) Txt(unit, type.title, Modifier.alignByBaseline(), softWrap = false)
        }
        StatDrawing(stat.chart, Modifier.fillMaxWidth().height(44.dp))
        Label(stat.caption)
    }
}

/**
 * The small drawing under a number. Each one draws only what the number says — no invented
 * values — and draws itself in as the figure is revealed.
 */
@Composable
private fun StatDrawing(chart: StatChart, modifier: Modifier) {
    val reveal = LocalRevealProgress.current
    val measurer = rememberTextMeasurer()
    val style = LocalType.current.annotation
    Spacer(
        modifier.drawWithCache {
            fun text(s: String) = measurer.measure(s.uppercase(), style, softWrap = false, maxLines = 1)
            val labels: List<TextLayoutResult> = when (chart) {
                is StatChart.Budget -> listOf(text("${tenths(chart.budgetMs)} ms budget"), text("0"), text("${tenths(chart.scaleMs)} ms"))
                is StatChart.Shrink -> listOf(text(tenths(chart.before)), text(tenths(chart.after)))
                is StatChart.Layers -> emptyList()
                is StatChart.Parts -> chart.parts.map { (name, n) -> text("$name $n") }
            }
            onDrawBehind {
                val p = ((reveal() - 0.35f) / 0.55f).coerceIn(0f, 1f)
                when (chart) {
                    is StatChart.Budget -> drawBudget(p, chart, labels)
                    is StatChart.Shrink -> drawShrink(p, chart, labels)
                    is StatChart.Layers -> drawLayers(p, chart)
                    is StatChart.Parts -> drawParts(p, chart, labels)
                }
            }
        },
    )
}

/** A value to one decimal place, without a trailing ".0": 3 → "3", 1.1 → "1.1". */
private fun tenths(v: Float): String {
    val t = (v * 10).roundToInt()
    return if (t % 10 == 0) "${t / 10}" else "${t / 10}.${t % 10}"
}

/**
 * A frame-time scale with the budget marked: every frame lands in the filled part, left of the
 * redline. It shows the claim (none over budget), not a made-up spread of frames.
 */
private fun DrawScope.drawBudget(p: Float, chart: StatChart.Budget, labels: List<TextLayoutResult>) {
    val s = 1.dp.toPx()
    val (budget, zero, scale) = labels
    val top = budget.size.height + 2.dp.toPx()
    val barH = 12.dp.toPx()
    val bx = size.width * (chart.budgetMs / chart.scaleMs)
    drawRect(Drafting.Ink, Offset(0f, top), Size(size.width, barH), style = Stroke(s), alpha = 0.5f)
    drawRect(Drafting.Ink, Offset(0f, top), Size(bx * p, barH))
    drawLine(Drafting.Redline, Offset(bx, top - 2.dp.toPx()), Offset(bx, top + barH + 2.dp.toPx()), 2.dp.toPx(), alpha = p)
    drawText(budget, color = Drafting.Redline, topLeft = Offset((bx - budget.size.width / 2f).coerceIn(0f, size.width - budget.size.width), 0f), alpha = p)
    val ly = top + barH + 4.dp.toPx()
    drawText(zero, color = Drafting.InkMuted, topLeft = Offset(0f, ly), alpha = p)
    drawText(scale, color = Drafting.InkMuted, topLeft = Offset(size.width - scale.size.width, ly), alpha = p)
}

/** Before, hatched, over after, in redline, to the same scale. */
private fun DrawScope.drawShrink(p: Float, chart: StatChart.Shrink, labels: List<TextLayoutResult>) {
    val s = 1.dp.toPx()
    val barH = 12.dp.toPx()
    val room = size.width - labels.maxOf { it.size.width } - 8.dp.toPx()
    val top = 4.dp.toPx()
    val before = room * p
    val after = room * (chart.after / chart.before) * p
    clipRect(0f, top, before, top + barH) {
        var hx = -barH
        while (hx < before) {
            drawLine(Drafting.Ink.copy(alpha = 0.4f), Offset(hx, top + barH), Offset(hx + barH, top), s)
            hx += 5.dp.toPx()
        }
    }
    drawRect(Drafting.Ink, Offset(0f, top), Size(before, barH), style = Stroke(s))
    val second = top + barH + 8.dp.toPx()
    drawRect(Drafting.Redline, Offset(0f, second), Size(after, barH))
    drawText(labels[0], color = Drafting.InkMuted, topLeft = Offset(before + 6.dp.toPx(), top + (barH - labels[0].size.height) / 2), alpha = p)
    drawText(labels[1], color = Drafting.Redline, topLeft = Offset(after + 6.dp.toPx(), second + (barH - labels[1].size.height) / 2), alpha = p)
}

/** One bar per layer, all the same width, building up from the bottom; one is in redline. */
private fun DrawScope.drawLayers(p: Float, chart: StatChart.Layers) {
    val n = chart.count
    val gap = 2.dp.toPx()
    val lh = (size.height - gap * (n - 1)) / n
    for (i in 0 until n) {
        // Layer i counts from the top; the bottom one appears first.
        val f = (p * n - (n - 1 - i)).coerceIn(0f, 1f)
        if (f <= 0f) continue
        drawRect(if (i == chart.highlight) Drafting.Redline else Drafting.Ink, Offset(0f, i * (lh + gap)), Size(size.width, lh), alpha = f)
    }
}

/** One bar split into its parts, in proportion, named at either end. */
private fun DrawScope.drawParts(p: Float, chart: StatChart.Parts, labels: List<TextLayoutResult>) {
    val s = 1.dp.toPx()
    val total = chart.parts.sumOf { it.second }.coerceAtLeast(1)
    val barH = 14.dp.toPx()
    val top = 4.dp.toPx()
    var x = 0f
    chart.parts.forEachIndexed { i, (_, n) ->
        val w = size.width * n / total * p
        if (i == 0) {
            drawRect(Drafting.Ink, Offset(x, top), Size(w, barH))
        } else {
            clipRect(x, top, x + w, top + barH) {
                var hx = x - barH
                while (hx < x + w) {
                    drawLine(Drafting.Ink.copy(alpha = 0.4f), Offset(hx, top + barH), Offset(hx + barH, top), s)
                    hx += 5.dp.toPx()
                }
            }
            drawRect(Drafting.Ink, Offset(x, top), Size(w, barH), style = Stroke(s))
        }
        x += w
    }
    val ly = top + barH + 6.dp.toPx()
    val first = labels.firstOrNull() ?: return
    drawText(first, color = Drafting.InkMuted, topLeft = Offset(0f, ly), alpha = p)
    if (labels.size > 1) {
        val last = labels.last()
        // Side by side when there's room; in a narrow cell the second name goes under the first.
        val fits = first.size.width + last.size.width + 12.dp.toPx() <= size.width
        val at = if (fits) Offset(size.width - last.size.width, ly) else Offset(0f, ly + first.size.height)
        drawText(last, color = Drafting.InkMuted, topLeft = at, alpha = p)
    }
}
