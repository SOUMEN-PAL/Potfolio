package com.devbot.potfolio.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TimelinePointTest {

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
}
