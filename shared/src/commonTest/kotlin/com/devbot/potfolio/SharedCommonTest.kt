package com.devbot.potfolio

import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.timelinePoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SharedCommonTest {

    @Test
    fun aBareYearIsItsMiddle() {
        assertEquals(2023.5f, timelinePoint("2023"))
    }

    @Test
    fun aMonthIsTheMiddleOfThatMonth() {
        assertEquals(2024f + 0.5f / 12f, timelinePoint("Jan 2024"))
        assertEquals(2023f + 11.5f / 12f, timelinePoint("Dec 2023"))
    }

    @Test
    fun anythingElseIsNotADate() {
        assertNull(timelinePoint("PR · MERGED"))
        assertNull(timelinePoint("GITHUB"))
        assertNull(timelinePoint("Early 2025"))
    }

    @Test
    fun everyDateInFigZeroIsOnTheTimeline() {
        val fig = Me.glance
        val now = assertNotNull(timelinePoint(fig.now))
        val dates = Me.projectsByDate.map { it.year } + fig.milestones.map { it.date } +
            fig.stints.flatMap { listOfNotNull(it.from, it.to) }
        dates.forEach { date ->
            val t = assertNotNull(timelinePoint(date), "\"$date\" isn't a date")
            assertTrue(t >= fig.from && t <= now, "\"$date\" is outside ${fig.from} → ${fig.now}")
        }
    }

    @Test
    fun projectsRunOldestFirst() {
        val points = Me.projectsByDate.map { timelinePoint(it.year)!! }
        assertEquals(points.sorted(), points)
    }
}
