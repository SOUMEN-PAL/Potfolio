package com.devbot.potfolio

import com.devbot.potfolio.content.TapsToDeveloper
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.toys.Finds
import com.devbot.potfolio.toys.PipFace
import com.devbot.potfolio.toys.Quirks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the visitor finds and switches on (toys/Quirks.kt). */
class QuirksTest {
    private val stage = ToldStage()
    private val finds = Finds()

    /** A page's quirks. A page that is put up anew makes new ones, for the same visitor. */
    private fun quirks(): Quirks {
        val scope = CoroutineScope(Job())
        return Quirks(stage, PipFace(reduced = true, scope), scope, finds)
    }

    @Test
    fun thePanelStillSaysWhatTheScenesDoOnANewPage() {
        with(quirks()) {
            showBounds(true)
            stretchTime(5f)
        }
        val back = quirks()
        assertTrue(back.bounds)
        assertEquals(5f, back.scale)
        assertEquals(mapOf("page.bounds" to 1f, "page.scale" to 5f), stage.values)
    }

    @Test
    fun whoIsADeveloperStaysOne() {
        with(quirks()) { repeat(TapsToDeveloper) { tapPip() } }
        val back = quirks()
        assertFalse(back.panelOpen)
        back.tapPip()
        assertTrue(back.panelOpen)
    }

    @Test
    fun pipIsFoundOnceInEveryChapter() {
        repeat(2) { quirks().catchPip(ToySection.Top) }
        assertEquals(listOf(ToySection.Top), quirks().found.toList())
    }
}
