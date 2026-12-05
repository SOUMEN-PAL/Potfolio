package com.devbot.potfolio.shared.content

import com.devbot.potfolio.core.model.timelinePoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ContentTest {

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
