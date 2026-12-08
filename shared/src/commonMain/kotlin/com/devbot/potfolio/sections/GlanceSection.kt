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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.zIndex
import com.devbot.potfolio.construction.construction
import com.devbot.potfolio.content.Entry
import com.devbot.potfolio.content.GlanceFigure
import com.devbot.potfolio.content.Moment
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.Project
import com.devbot.potfolio.content.Screen
import com.devbot.potfolio.content.ShippedApp
import com.devbot.potfolio.content.timelinePoint
import com.devbot.potfolio.motion.LocalReducedMotion
import com.devbot.potfolio.motion.LocalRevealProgress
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalType
import com.devbot.potfolio.ui.mangaTone
import com.devbot.potfolio.ui.IndexTarget
import com.devbot.potfolio.ui.Label
import com.devbot.potfolio.ui.LinkArea
import com.devbot.potfolio.ui.LinkTarget
import com.devbot.potfolio.ui.LocalNavigator
import com.devbot.potfolio.ui.PageNavigator
import com.devbot.potfolio.ui.SectionHeading
import com.devbot.potfolio.ui.SheetSection
import com.devbot.potfolio.ui.Txt
import com.devbot.potfolio.ui.VSpace
import com.devbot.potfolio.ui.anchor
import com.devbot.potfolio.ui.cardTarget
import com.devbot.potfolio.ui.entryTarget
import kotlinx.coroutines.delay
import kotlin.math.floor
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.painterResource

/**
 * Fig. 0, the story as one drawing, for anyone who'd rather look than read: a column per year
 * holding the apps built that year, and the moments and the job underneath. It is also the page's
 * index: each chapter has a numbered marker on the year band, and every marker, phone and store
 * icon jumps to its place further down. Labels only; the chapters carry the words.
 */
@Composable
fun GlanceSection(portfolio: Portfolio, kicker: String) {
    val fig = portfolio.glance
    SheetSection(Modifier.anchor(IndexTarget, margin = 0.dp)) {
        SectionHeading(
            kicker = kicker,
            title = fig.title,
            titleStyle = LocalType.current.h2Small,
            trailing = { Label("${fig.from} → now", it) },
        )
        VSpace(44.dp)
        Years(fig, portfolio.projectsByDate, portfolio.apps.filter { it.inStores }, portfolio.writing)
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

/** A chapter marker's diameter. */
internal val MarkerSize = 22.dp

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

    /** The left edge of a chapter marker centred on [t], kept inside the drawing. */
    fun markerLeft(t: Float): Dp = (x(t) - MarkerSize / 2).coerceIn(0.dp, width - MarkerSize)

    /** The centre of the [k]th phone in [column]; the column's phones are centred as a group. */
    fun phoneCenter(column: Int, k: Int): Dp =
        starts[column] + (columnWidth(column) - unit * counts[column]) / 2 + unit * (k + 0.5f)

    val phoneW: Dp = min(unit * 0.74f, 72.dp)
    val phoneH: Dp = (phoneW - Bezel * 2) / ScreenAspect + Bezel * 2

    // Top to bottom: the chapter markers, the year band, the phones and their names, then one
    // block for what happened.
    val markerSize = MarkerSize
    val bandTop = markerSize + 8.dp
    val bandH = 6.dp
    val yearTop = bandTop + bandH + 8.dp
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
        // The job's stints and the posts by month, worked out once for the drawing and the links.
        val stints = remember(fig, cols) {
            fig.stints.map { (timelinePoint(it.from) ?: cols.from.toFloat()) to (it.to?.let(::timelinePoint) ?: cols.now) }
        }
        val posts = remember(writing) { writing.mapNotNull { timelinePoint(it.meta) }.groupingBy { it }.eachCount() }
        val drawing = rememberYearsDrawing(cols, fig, stints, posts)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            Box(Modifier.fillMaxWidth().then(scroll)) {
                Pinned(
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
                    WhatHappened(fig, stints, posts, cols)
                    // Chapter markers last, so a hovered marker's name draws over the phones.
                    fig.chapters.forEach { mark ->
                        val t = timelinePoint(mark.date) ?: cols.from.toFloat()
                        val left = cols.markerLeft(t)
                        ChapterMarker(
                            mark.section,
                            // Near the right edge the name opens to the left of the marker instead.
                            nameOnLeft = left > width - 200.dp,
                            modifier = Modifier.offset(x = left),
                        )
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
 * The year band and the shapes in the block under the phones: the job's bars and the posts' dots.
 * The words that link somewhere are composables on top ([WhatHappened]). All of this is drawn,
 * so revealing the figure only redraws, never recomposes.
 */
@Composable
private fun rememberYearsDrawing(
    cols: YearColumns,
    fig: GlanceFigure,
    stints: List<Pair<Float, Float>>,
    posts: Map<Float, Int>,
): Modifier {
    val measurer = rememberTextMeasurer()
    val type = LocalType.current
    val reveal = LocalRevealProgress.current
    val chapters = remember(fig) { fig.chapters.map { timelinePoint(it.date) ?: fig.from.toFloat() } }
    return Modifier.drawWithCache {
        fun text(s: String, style: TextStyle = type.label): TextLayoutResult =
            measurer.measure(s.uppercase(), style, softWrap = false, maxLines = 1)
        val yearLabels = cols.years.map { text(it.toString()) }
        val nowLabel = text("Now")
        val stintLabels = fig.stints.map { text(it.label) }

        val s = 1.dp.toPx()
        val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
        fun x(t: Float) = cols.x(t).toPx()

        onDrawBehind {
            val p = reveal()
            val ink = Drafting.Ink
            val red = Drafting.Redline
            val hair = Drafting.Hairline
            val paper = Drafting.Paper
            // The years fill in from the left, then the block under the phones fades in.
            val below = ((p - 0.45f) / 0.45f).coerceIn(0f, 1f)

            // The year band: one block per column, the year under it, a divider down its left edge.
            val bandTop = cols.bandTop.toPx()
            val bandH = cols.bandH.toPx()
            val yearTop = cols.yearTop.toPx()
            val shown = (p / 0.5f * cols.years.size).coerceIn(0f, cols.years.size.toFloat())
            cols.years.indices.forEach { i ->
                val f = (shown - i).coerceIn(0f, 1f)
                if (f <= 0f) return@forEach
                val l = cols.starts[i].toPx()
                val w = cols.columnWidth(i).toPx() * f
                if (i % 2 == 0) drawRect(ink, Offset(l, bandTop), Size(w, bandH))
                drawRect(ink, Offset(l, bandTop), Size(w, bandH), style = Stroke(s))
                drawText(yearLabels[i], color = ink, topLeft = Offset(l + 8.dp.toPx(), yearTop), alpha = f)
                if (i > 0) drawLine(hair, Offset(l, yearTop), Offset(l, size.height), s, pathEffect = dash, alpha = f)
            }
            // Each chapter marker stands on a tick down to its date on the band.
            val markerBottom = cols.markerSize.toPx()
            chapters.forEach { t ->
                // From the marker's centre (pulled in at the edges) to the date itself.
                val mx = (cols.markerLeft(t) + cols.markerSize / 2).toPx()
                val f = (shown - cols.column(floor(t).toInt())).coerceIn(0f, 1f)
                drawLine(red, Offset(mx, markerBottom), Offset(x(t), bandTop), s, alpha = f)
            }
            // Now: a redline tick through the band, named at the end of the year row.
            if (shown >= cols.years.size) {
                val nowX = x(cols.now)
                drawLine(red, Offset(nowX, bandTop - 4.dp.toPx()), Offset(nowX, bandTop + bandH + 4.dp.toPx()), 2.dp.toPx())
                drawText(nowLabel, color = red, topLeft = Offset(nowX - nowLabel.size.width - 4.dp.toPx(), yearTop))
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
                // A tick from what I built in the stint (named above the bar) down into it.
                val cx = (l + rr) / 2
                drawLine(ink, Offset(cx, (cols.builtTop + BuiltTagH).toPx()), Offset(cx, barTop), s, alpha = below)
            }

            // Posts: one dot each, stacked by month, and how many there are.
            val base = cols.postsBase.toPx()
            posts.forEach { (t, count) ->
                repeat(count) { k -> drawCircle(ink, 3.5.dp.toPx(), Offset(x(t), base - k * 10.dp.toPx()), alpha = below) }
            }
        }
    }
}

/**
 * One project: a small phone showing its main screen (or a server, for a backend) with its name
 * underneath. It lifts and turns redline under the pointer, and scrolls to the project's card
 * (its full creative) when clicked.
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
    val screen = project.screen
    val shape = if (screen != null) RoundedCornerShape(cols.phoneW * 0.17f) else RoundedCornerShape(4.dp)
    Column(
        modifier
            .width(cols.unit)
            .graphicsLayer {
                // Each phone arrives a beat after the one before it.
                val shown = ((reveal() - 0.05f - index * PhoneStagger) / 0.3f).coerceIn(0f, 1f)
                alpha = shown
                translationY = (1f - shown) * 12.dp.toPx()
            }
            .hoverable(source)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(source, indication = null, role = Role.Button) { navigator.open(project.cardTarget) },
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
                ScreenImage(screen, project.name, index, Modifier.fillMaxSize().clip(RoundedCornerShape(cols.phoneW * 0.13f)))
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

/**
 * The screen for the page's palette. Decoding all of them at once cost the figure a dropped frame
 * as it came into view, so each phone loads its screen just as it starts to fade in (they arrive one
 * after another), and the other palette's a moment later, one phone at a time, so switching theme
 * still never waits.
 */
@Composable
private fun ScreenImage(screen: Screen, name: String, index: Int, modifier: Modifier) {
    val reveal = LocalRevealProgress.current
    // Checked on every frame of the reveal; computedStateOf re-checks without derivedStateOf's caching cost.
    val inView by remember(index) { computedStateOf { reveal() > index * PhoneStagger } }
    if (!inView) return
    var bothPalettes by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(OtherPaletteDelayMs + index * OtherPaletteStepMs)
        bothPalettes = true
    }
    val dark = Drafting.current.isDark
    val shown = painterResource(if (dark) screen.dark else screen.light)
    // Loaded, not drawn: it's ready in the resource cache for when the theme switches.
    if (bothPalettes) painterResource(if (dark) screen.light else screen.dark)
    Image(
        painter = shown,
        contentDescription = "$name, its main screen",
        modifier = modifier.mangaTone(cell = 2.5.dp),
        contentScale = ContentScale.Crop,
    )
}

/** How far into the figure's reveal each phone starts after the one before it. */
private const val PhoneStagger = 0.03f

/** When the other palette's screens start loading, and the gap between one phone's and the next. */
private const val OtherPaletteDelayMs = 1500L
private const val OtherPaletteStepMs = 120L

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

/** A shipped app's store icon, linking to its entry in "Apps I've shipped". */
@Composable
private fun AppMark(app: ShippedApp, size: Dp, modifier: Modifier) {
    val icon = app.icon ?: return
    val shape = RoundedCornerShape(size * 0.24f)
    LinkArea(app.entryTarget, modifier.size(size)) { hovered ->
        Image(
            painterResource(icon),
            contentDescription = "${app.name} icon",
            modifier = Modifier
                .fillMaxSize()
                .mangaTone(cell = 2.5.dp)
                .clip(shape)
                .border(if (hovered) 2.dp else 1.dp, if (hovered) Drafting.Redline else Drafting.Hairline, shape),
            contentScale = ContentScale.Crop,
        )
    }
}

/**
 * A chapter's numbered marker on the year band. Under the pointer it fills with redline and shows
 * the chapter's name beside it; clicked, it scrolls to the chapter.
 */
@Composable
private fun ChapterMarker(section: PageSection, nameOnLeft: Boolean, modifier: Modifier) {
    val type = LocalType.current
    val navigator = LocalNavigator.current
    val reveal = LocalRevealProgress.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Box(
        modifier
            .zIndex(if (hovered) 1f else 0f)
            .size(MarkerSize)
            .graphicsLayer { alpha = ((reveal() - 0.2f) / 0.4f).coerceIn(0f, 1f) }
            .hoverable(source)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(source, indication = null, role = Role.Button) { navigator.open(LinkTarget.Section(section)) }
            .semantics { contentDescription = "Chapter ${section.number}: ${section.title}" }
            .background(if (hovered) Drafting.Redline else Drafting.Paper, CircleShape)
            .border(1.5.dp, Drafting.Redline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Txt("${section.number}", type.monoSmall, color = if (hovered) Drafting.Paper else Drafting.Redline, softWrap = false)
        if (hovered) MarkerName(section, nameOnLeft)
    }
}

/**
 * The chapter's name in a tag beside its marker. It takes no space of its own, so showing it
 * never moves anything; it is placed from the marker's centre, to the right or the left.
 */
@Composable
private fun MarkerName(section: PageSection, onLeft: Boolean) {
    val type = LocalType.current
    Box(
        Modifier
            .layout { measurable, _ ->
                val tag = measurable.measure(Constraints())
                val reach = (MarkerSize / 2 + 6.dp).roundToPx()
                layout(0, 0) {
                    tag.place(x = if (onLeft) -reach - tag.width else reach, y = -tag.height / 2)
                }
            }
            .background(Drafting.Paper)
            .border(1.dp, Drafting.Redline)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Txt("${section.number} · ${section.title}".uppercase(), type.annotation, softWrap = false)
    }
}

// ---- Placing things on the drawing ---------------------------------------------------------

/** Where a child of [Pinned] goes: the point ([ax], [ay]) of its own size lands on ([x], [y]). */
private data class Pin(val x: Dp, val y: Dp, val ax: Float = 0f, val ay: Float = 0f)

private fun Modifier.pin(x: Dp, y: Dp, ax: Float = 0f, ay: Float = 0f): Modifier = layoutId(Pin(x, y, ax, ay))

/**
 * A box whose children sit at the drawing's own coordinates: a pinned child at its [Pin], with its
 * size taken into account (right- or centre-aligned to a point); any other child at the origin.
 */
@Composable
private fun Pinned(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val placed = measurables.map { it.measure(Constraints()) to (it.layoutId as? Pin) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            placed.forEach { (child, pin) ->
                if (pin == null) {
                    child.place(0, 0)
                } else {
                    child.place(
                        (pin.x.toPx() - child.width * pin.ax).roundToInt(),
                        (pin.y.toPx() - child.height * pin.ay).roundToInt(),
                    )
                }
            }
        }
    }
}

/** Hover and click for one part of a link to [target]; parts that share [source] light up together. */
private fun Modifier.jump(target: LinkTarget, source: MutableInteractionSource, navigator: PageNavigator): Modifier =
    hoverable(source)
        .pointerHoverIcon(PointerIcon.Hand)
        .clickable(source, indication = null, role = Role.Button) { navigator.open(target) }

// ---- What happened -------------------------------------------------------------------------

/** Half a milestone diamond's width. */
private val DiamondR = 5.dp

/** One line of label text: the height of a "built" tag over the job's bar. */
private val BuiltTagH = 18.dp

/**
 * The parts of the block under the phones that link into the page: each milestone to its chapter,
 * the company and its bars to the job's chapter, what I built to where it's told, and the posts to
 * the writing. Each is a word, or an invisible area over a drawn shape, pinned to the drawing and
 * turning redline under the pointer. The job and the posts are composables of their own, so
 * hovering one recomposes only that link.
 */
@Composable
private fun WhatHappened(fig: GlanceFigure, stints: List<Pair<Float, Float>>, posts: Map<Float, Int>, cols: YearColumns) {
    val reveal = LocalRevealProgress.current
    // These fade in with the rest of the block, after the years.
    val fade = remember(reveal) { Modifier.graphicsLayer { alpha = ((reveal() - 0.45f) / 0.45f).coerceIn(0f, 1f) } }
    fig.milestones.forEach { moment ->
        val t = timelinePoint(moment.date) ?: return@forEach
        Milestone(moment, Modifier.pin(cols.x(t) - DiamondR, cols.milestoneY, ay = 0.5f).then(fade))
    }
    if (stints.isNotEmpty()) Job(fig, stints, cols, fade)
    if (posts.isNotEmpty()) Posts(fig.postsChapter, posts, cols, fade)
}

/** The company and its bars, one link to the job's chapter, and what I built in each stint. */
@Composable
private fun Job(fig: GlanceFigure, stints: List<Pair<Float, Float>>, cols: YearColumns, fade: Modifier) {
    val type = LocalType.current
    val navigator = LocalNavigator.current
    val job = remember { MutableInteractionSource() }
    val hovered by job.collectIsHoveredAsState()
    val company = LinkTarget.Section(fig.companyChapter)
    val start = cols.x(stints.first().first)
    val end = cols.x(stints.last().second)
    Txt(
        fig.company.uppercase(),
        type.label,
        Modifier.pin(start - 10.dp, cols.barTop + cols.barH / 2, ax = 1f, ay = 0.5f).then(fade).jump(company, job, navigator),
        color = if (hovered) Drafting.Redline else Drafting.Ink,
        softWrap = false,
    )
    // The bars are drawn; this is the part of the link that sits over them.
    Spacer(
        Modifier
            .pin(start, cols.barTop)
            .size(end - start, cols.barH)
            .jump(company, job, navigator)
            .then(if (hovered) Modifier.border(2.dp, Drafting.Redline) else Modifier),
    )
    fig.stints.forEachIndexed { i, stint ->
        val (from, to) = stints[i]
        LinkArea(
            LinkTarget.Section(stint.builtChapter),
            Modifier.pin((cols.x(from) + cols.x(to)) / 2, cols.builtTop, ax = 0.5f).then(fade),
        ) { builtHovered ->
            Txt(
                stint.built.uppercase(),
                type.label,
                Modifier.height(BuiltTagH),
                color = if (builtHovered) Drafting.Redline else Drafting.Ink,
                softWrap = false,
            )
        }
    }
}

/** The posts: an area over their drawn dots and the count beside them, one link to the writing. */
@Composable
private fun Posts(chapter: PageSection, posts: Map<Float, Int>, cols: YearColumns, fade: Modifier) {
    val type = LocalType.current
    val navigator = LocalNavigator.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val target = LinkTarget.Section(chapter)
    val first = cols.x(posts.keys.min())
    val last = cols.x(posts.keys.max())
    val top = cols.postsBase - 10.dp * (posts.values.max() - 1) - 6.dp
    Spacer(Modifier.pin(first - 6.dp, top).size(last - first + 12.dp, cols.postsBase + 6.dp - top).jump(target, source, navigator))
    Txt(
        "${posts.values.sum()} posts".uppercase(),
        type.label,
        Modifier.pin(last + 12.dp, cols.postsBase, ay = 0.5f).then(fade).jump(target, source, navigator),
        color = if (hovered) Drafting.Redline else Drafting.InkMuted,
        softWrap = false,
    )
}

/** A milestone: a redline diamond at its month and its name beside it, linking to its chapter. */
@Composable
private fun Milestone(moment: Moment, modifier: Modifier) {
    val type = LocalType.current
    LinkArea(LinkTarget.Section(moment.chapter), modifier) { hovered ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Spacer(
                Modifier.size(DiamondR * 2).drawWithCache {
                    val r = size.width / 2
                    val diamond = Path().apply {
                        moveTo(r, 0f); lineTo(2 * r, r); lineTo(r, 2 * r); lineTo(0f, r); close()
                    }
                    onDrawBehind { drawPath(diamond, Drafting.Redline) }
                },
            )
            Txt(moment.label.uppercase(), type.label, color = if (hovered) Drafting.Redline else Drafting.Ink, softWrap = false)
        }
    }
}
