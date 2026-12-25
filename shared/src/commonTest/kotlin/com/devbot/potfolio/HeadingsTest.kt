package com.devbot.potfolio

import androidx.compose.ui.geometry.Rect
import com.devbot.potfolio.stage.shareOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a line of news would cover of the page's headings (stage/Headings.kt). */
class HeadingsTest {
    private val line = Rect(200f, 70f, 600f, 120f)

    @Test
    fun aHeadingElsewhereIsNotCovered() {
        assertEquals(0f, shareOf(line, emptyList()))
        assertEquals(0f, shareOf(line, listOf(Rect(80f, 120f, 900f, 300f), Rect(80f, 0f, 200f, 300f))))
    }

    @Test
    fun theOneThatIsCoveredMostCounts() {
        assertEquals(1f, shareOf(line, listOf(Rect(80f, 0f, 900f, 300f))))
        assertEquals(0.5f, shareOf(line, listOf(Rect(80f, 95f, 900f, 300f), Rect(80f, 0f, 240f, 300f))))
    }
}
