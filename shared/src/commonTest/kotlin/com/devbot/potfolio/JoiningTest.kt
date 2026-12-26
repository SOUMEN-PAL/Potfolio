package com.devbot.potfolio

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.toys.Joining
import com.devbot.potfolio.toys.ToyPageState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** How the chapters come onto the toy page (toys/Joining.kt). */
class JoiningTest {
    private val all = ToySection.entries.size

    @Test
    fun theOpeningIsThereFromTheStartAndAlone() {
        for (atTop in listOf(true, false)) {
            val joining = Joining(atTop)
            assertEquals(1, joining.chapters)
            assertTrue(joining.isLaidOut(ToySection.Top) && joining.isDrawn(ToySection.Top))
            assertTrue(ToySection.entries.drop(1).none { joining.isLaidOut(it) || joining.isDrawn(it) })
            assertTrue(joining.between)
            assertFalse(joining.done)
        }
    }

    @Test
    fun aChapterIsComposedThenLaidOutThenDrawn() {
        val joining = Joining(atTop = true)
        val second = ToySection.entries[1]
        fun state() = Triple(joining.chapters, joining.isLaidOut(second), joining.isDrawn(second))
        joining.step()
        assertEquals(Triple(2, false, false), state())
        assertFalse(joining.between)
        joining.step()
        assertEquals(Triple(2, true, false), state())
        assertFalse(joining.between)
        joining.step()
        assertEquals(Triple(2, true, true), state())
        assertTrue(joining.between)
    }

    @Test
    fun theyJoinInTheirOrderAndNoneIsLeftOut() {
        val joining = Joining(atTop = true)
        var steps = 0
        while (!joining.done) {
            joining.step()
            steps++
            // Whatever is drawn has all chapters above it drawn, too.
            val drawn = ToySection.entries.map(joining::isDrawn)
            assertEquals(drawn.sortedDescending(), drawn)
        }
        assertEquals((all - 1) * 3, steps)
        joining.step()
        assertEquals(all, joining.chapters)
    }

    @Test
    fun awayFromTheTopEachFrameBringsAWholeOne() {
        val joining = Joining(atTop = false)
        for (n in 2..all) {
            joining.chapter()
            assertEquals(n, joining.chapters)
            assertTrue(joining.between)
        }
        assertTrue(joining.done)
    }

    @Test
    fun whoFollowsALinkGetsAllThatIsMissing() {
        val fresh = Joining(atTop = true)
        // In the middle of a chapter, too.
        val halfway = Joining(atTop = true).apply { repeat(5) { step() } }
        for (joining in listOf(fresh, halfway)) {
            joining.finish()
            assertTrue(joining.done)
            assertTrue(ToySection.entries.all { joining.isLaidOut(it) && joining.isDrawn(it) })
        }
    }

    @Test
    fun theNextOneWaitsWhileThePageMovesUnlessItIsNeeded() {
        for (hurry in listOf(false, true)) {
            val at = mutableStateOf<Int?>(0)
            val joining = Joining(atTop = true)
            val scope = CoroutineScope(Dispatchers.Unconfined)
            val rest = scope.launch { joining.rest({ at.value }) { 60_000 } }
            for (y in 0..100 step 10) {
                at.value = y
                Snapshot.sendApplyNotifications()
                assertTrue(rest.isActive, "at $y")
            }
            if (hurry) joining.hurry() else at.value = null
            Snapshot.sendApplyNotifications()
            assertTrue(rest.isCompleted)
            scope.cancel()
        }
    }

    @Test
    fun thePageGoesWhereItWasSentInThatOrder() {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val page = ToyPageState(ToldStage(), ScrollState(0), scope, reduced = false).apply { joining = Joining(atTop = true) }
        val went = mutableListOf<Int>()
        page.whenWhole { went += 1 }
        assertTrue(page.joining.done && page.held && went.isEmpty())
        page.placed(ToySection.entries.last(), 9000)
        // It is whole, but the first one hasn't heard of that yet.
        page.whenWhole { went += 2 }
        assertTrue(went.isEmpty())
        Snapshot.sendApplyNotifications()
        assertEquals(listOf(1, 2), went)
        assertFalse(page.held)
        page.whenWhole { went += 3 }
        assertEquals(listOf(1, 2, 3), went)
        scope.cancel()
    }

    @Test
    fun theStageHearsAtOnceWhereThePageIsGoing() {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val stage = ToldStage()
        val page = ToyPageState(stage, ScrollState(0), scope, reduced = false)
        // The chapter isn't on the page yet, so the way there hasn't begun.
        page.arrive(ToySection.Shelf)
        assertEquals(listOf(ToySection.Shelf.id), stage.aims)
        scope.cancel()
    }
}
