package com.devbot.potfolio

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.toys.Lights
import com.devbot.potfolio.toys.Night
import com.devbot.potfolio.toys.Pink
import com.devbot.potfolio.toys.Toy
import com.devbot.potfolio.toys.ToyPageState
import com.devbot.potfolio.toys.Tugs
import com.devbot.potfolio.toys.chapterOf
import com.devbot.potfolio.toys.press
import kotlinx.coroutines.CoroutineScope
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The page with the light off, and the cord that puts it out. */
class NightTest {
    @Test
    fun everyChapterCanBeReadInTheDark() {
        for (section in ToySection.entries) {
            val night = chapterOf(section).night
            assertTrue(night.ground.luminance() < 0.02f, "$section isn't dark")
            for (under in listOf(night.ground, night.card)) {
                assertTrue(contrast(night.ink, under) >= 7f, "$section: the words")
                assertTrue(contrast(night.soft, under) >= 4.5f, "$section: the small print, ${contrast(night.soft, under)}")
            }
        }
    }

    @Test
    fun everyCardCanBeReadInTheDark() {
        for (plastic in listOf(Toy.Ink, Toy.Persimmon, Toy.Butter, Toy.Cobalt, Toy.Sky, Toy.Lilac, Pink, Toy.White)) {
            assertTrue(contrast(Night.on(plastic), Night.card(plastic)) >= 7f, "$plastic")
            assertTrue(contrast(Night.Faint, Night.card(Toy.White)) >= 4.5f)
        }
        assertTrue(contrast(Night.Moon, Night.Key) >= 7f)
        assertTrue(contrast(Night.Moon, Night.KeyOnSheet) >= 7f)
    }

    @Test
    fun theDayIsTheDefault() {
        val lights = Lights()
        assertFalse(lights.night)
        assertTrue(ToySection.entries.none { lights.nightIn(it) })
        assertTrue(lights.waiting(ToySection.Top).isEmpty())
    }

    @Test
    fun aVisitCanBeginInTheDark() {
        val lights = Lights(night = true)
        assertTrue(ToySection.entries.all { lights.nightIn(it) })
        assertTrue(lights.waiting(ToySection.Top).isEmpty())
    }

    @Test
    fun theOthersFollowOneByOneTheNextOnesFirst() {
        val lights = Lights()
        lights.turn(night = true, here = ToySection.Top)
        assertTrue(lights.nightIn(ToySection.Top))
        assertFalse(lights.nightIn(ToySection.Pair))
        assertEquals(ToySection.entries.drop(1), lights.waiting(ToySection.Top))
        val there = lights.waiting(ToySection.Frames)
        assertEquals(ToySection.Frames, there.first())
        assertEquals(ToySection.Contact, there[there.size - ToySection.entries.indexOf(ToySection.Frames)])
        while (true) lights.tell(lights.waiting(ToySection.Top).firstOrNull() ?: break)
        assertTrue(ToySection.entries.all { lights.nightIn(it) })
    }

    @Test
    fun calledBackOnTheWayNobodyIsLeftInTheDark() {
        val lights = Lights()
        lights.turn(night = true, here = ToySection.Top)
        lights.tell(ToySection.Pair)
        lights.turn(night = false, here = ToySection.Top)
        assertEquals(listOf(ToySection.Pair), lights.waiting(ToySection.Top))
        lights.tell(ToySection.Pair)
        assertTrue(ToySection.entries.none { lights.nightIn(it) })
    }

    @Test
    fun theSceneHearsOfTheHandOnTheCord() {
        val stage = ToldStage()
        val tugs = Tugs(stage)
        tugs.hold(Offset.Zero)
        tugs.hold(Offset(-3.26f, 48f))
        tugs.letGo()
        assertEquals(listOf("top.grab=0.0,0.0", "top.grab=-3.3,48.0", "top.grab="), stage.texts)
        // Another number each time, or the scene wouldn't hear of the second one.
        tugs.tug()
        val first = stage.values["top.tug"]
        tugs.tug()
        assertTrue(first != null && first != stage.values["top.tug"])
    }

    @Test
    fun theBarsSwitchPullsTheCordWhereThatHangs() {
        val page = ToyPageState(ToldStage(), ScrollState(0), CoroutineScope(EmptyCoroutineContext), reduced = false)
        val lights = Lights()
        var pulled = 0
        page.pullCord = { pulled++ }
        lights.press(page)
        assertEquals(1, pulled)
        // The scene says when the light goes.
        assertFalse(lights.night)
        page.pullCord = null
        lights.press(page)
        assertEquals(1, pulled)
        assertTrue(lights.night)
        assertTrue(lights.nightIn(page.under))
        lights.press(page)
        assertFalse(lights.night)
    }

    /** By the rules of WCAG. */
    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
