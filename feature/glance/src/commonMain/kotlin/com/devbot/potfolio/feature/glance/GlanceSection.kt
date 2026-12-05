package com.devbot.potfolio.feature.glance

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.devbot.potfolio.core.model.Entry
import com.devbot.potfolio.core.model.GlanceFigure
import com.devbot.potfolio.core.model.Portfolio
import com.devbot.potfolio.core.model.Project
import com.devbot.potfolio.core.model.ShippedApp
import com.devbot.potfolio.core.model.timelinePoint
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.Label
import com.devbot.potfolio.shared.ui.SectionHeading
import com.devbot.potfolio.shared.ui.SheetSection
import com.devbot.potfolio.shared.ui.VSpace
import com.devbot.potfolio.shared.ui.construction.construction
import com.devbot.potfolio.shared.ui.navigation.IndexTarget
import com.devbot.potfolio.shared.ui.navigation.anchor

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

/** Below this the drawing keeps its width and scrolls sideways, so the phones and names stay legible. */
private val MinWidth = 960.dp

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
