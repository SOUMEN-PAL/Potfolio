package com.devbot.potfolio

import androidx.compose.ui.unit.dp
import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.content.timelinePoint
import com.devbot.potfolio.sections.MarkerSize
import com.devbot.potfolio.sections.YearColumns
import com.devbot.potfolio.sections.yearOf
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Fig. 0's year columns, laid out for the real portfolio at a narrow and a wide width. */
class FigZeroLayoutTest {

    private val years = Me.projectsByDate.map { yearOf(it.year)!! }
    private val widths = listOf(960.dp, 1188.dp)

    private fun columns(width: Float) =
        YearColumns(width.dp, Me.glance.from, timelinePoint(Me.glance.now)!!, years)

    @Test
    fun theColumnsTileTheWidthFromTheFirstYearToNow() {
        widths.forEach { w ->
            val cols = YearColumns(w, Me.glance.from, timelinePoint(Me.glance.now)!!, years)
            assertEquals(Me.glance.from, cols.years.first())
            assertEquals(2026, cols.years.last())
            assertEquals(0f, cols.starts.first().value)
            assertTrue(abs(cols.starts.last().value - w.value) < 0.01f, "columns end at ${cols.starts.last()}, not $w")
        }
    }

    @Test
    fun everyPhoneSitsInsideItsOwnYearWithoutTouchingAnother() {
        widths.forEach { w ->
            val cols = columns(w.value)
            val placed = IntArray(cols.years.size)
            val centers = years.map { year ->
                val c = cols.column(year)
                val center = cols.phoneCenter(c, placed[c]++)
                val left = center - cols.unit / 2
                val right = center + cols.unit / 2
                assertTrue(left >= cols.starts[c] - 0.01.dp && right <= cols.starts[c + 1] + 0.01.dp, "a $year phone spills out of its column")
                center
            }
            centers.zipWithNext().forEach { (a, b) -> assertTrue(b - a >= cols.unit - 0.01.dp, "phones overlap") }
            assertTrue(cols.phoneW < cols.unit, "a phone is wider than its slot")
        }
    }

    @Test
    fun aDateLandsInsideItsYearsColumn() {
        val cols = columns(1188f)
        listOf("2022", "Feb 2025", "Jun 2025", "May 2026", Me.glance.now).forEach { date ->
            val t = timelinePoint(date)!!
            val c = cols.column(yearOf(date)!!)
            val x = cols.x(t)
            assertTrue(x >= cols.starts[c] && x <= cols.starts[c + 1], "$date is drawn outside its year")
        }
    }

    @Test
    fun everySectionAfterThePrologueHasOneMarker() {
        // Fig. 0 is the page's only index, so nothing may be left out of it.
        val marked = Me.glance.chapters.map { it.section }
        assertEquals(PageSection.entries.filter { it != PageSection.Prologue }.toSet(), marked.toSet())
        assertEquals(marked.size, marked.toSet().size, "a section has two markers")
    }

    @Test
    fun noTwoChapterMarkersOverlap() {
        widths.forEach { w ->
            val cols = columns(w.value)
            val lefts = Me.glance.chapters.map { cols.markerLeft(timelinePoint(it.date)!!) }.sorted()
            lefts.zipWithNext().forEach { (a, b) ->
                assertTrue(b - a >= MarkerSize, "chapter markers overlap at $w")
            }
        }
    }

    @Test
    fun aBusyYearIsWiderThanAQuietOne() {
        val cols = columns(1188f)
        val busiest = cols.counts.indexOf(cols.counts.max())
        val quietest = cols.counts.indexOf(cols.counts.min())
        assertTrue(cols.columnWidth(busiest) > cols.columnWidth(quietest))
    }
}
