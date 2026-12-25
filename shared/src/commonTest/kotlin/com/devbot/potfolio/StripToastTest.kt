package com.devbot.potfolio

import com.devbot.potfolio.toys.ToastSpot
import com.devbot.potfolio.toys.ToyMetrics
import com.devbot.potfolio.toys.inOneRow
import com.devbot.potfolio.toys.linked
import com.devbot.potfolio.toys.spotOf
import com.devbot.potfolio.toys.toastLeft
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Where the page's short lines stand in a window with a solid strip behind the nav (toys/Quirks.kt). */
class StripToastTest {
    private val phone = ToyMetrics(390f, 844f)
    private val phoneGap = 203f..299f

    /** The strip is 70 dp tall, and the nav in it ends at 60. */
    @Test
    fun aLineOfThePageStaysInTheStripOnAPhone() {
        assertEquals(ToastSpot(top = 12f, from = 16f, until = 374f, fills = true), spotOf(phone, own = false, phoneGap))
        assertEquals(328f, spotOf(ToyMetrics(360f, 740f), own = false, 180f..285f).run { until - from })
    }

    @Test
    fun pipsOwnLineLeavesHimAndTheHeadlineFree() {
        val spot = spotOf(phone, own = true, phoneGap)
        assertTrue(spot.slim)
        assertTrue(spot.top >= 60f)
        // Under him, but never off the window.
        assertEquals(16, toastLeft(pip = 159, width = 358, window = 390, edge = 16))
        assertEquals(159, toastLeft(pip = 159, width = 200, window = 390, edge = 16))
    }

    @Test
    fun bothStandBesidePipWhereTheNavHasRoom() {
        val sideways = ToyMetrics(844f, 390f)
        for (own in listOf(true, false)) {
            val spot = spotOf(sideways, own, 222f..737f)
            assertEquals(ToastSpot(top = 12f, from = 234f, until = 725f), spot)
        }
        // Not before the nav has said how much there is.
        assertTrue(spotOf(sideways, own = false, 0f..0f).fills)
    }

    /** Pip's longest hint is 341 pixels long at 14 sp, and 317 at 13. */
    @Test
    fun aLineALittleTooLongForAPhoneIsSetSmaller() {
        assertEquals(14f, inOneRow(14f, wide = 330, room = 330))
        assertEquals(13.5f, inOneRow(14f, wide = 341, room = 330))
        assertEquals(12.2f, inOneRow(13f, wide = 317, room = 300))
        // Two rows are better than letters nobody can read.
        assertEquals(12f, inOneRow(13f, wide = 317, room = 250))
    }

    /** Where a heading is in the way of the line's own place: beside Pip, over the links if they leave no room. */
    @Test
    fun aLineThatWouldCoverAHeadingStandsInTheNav() {
        for (own in listOf(true, false)) {
            assertEquals(ToastSpot(top = 12f, from = 280f, until = 630f), spotOf(ToyMetrics(1440f, 900f), own, 268f..642f))
            assertEquals(ToastSpot(top = 12f, from = 241f, until = 983.04f), spotOf(ToyMetrics(1024f, 768f), own, 229f..323f))
        }
    }

    @Test
    fun onlyANavWithLinksHasNoStrip() {
        assertTrue(ToyMetrics(1440f, 900f).linked)
        assertFalse(ToyMetrics(1000f, 900f).linked)
    }
}
