package com.devbot.potfolio

import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.content.StoryCopy
import com.devbot.potfolio.content.ToyPlace
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.content.anchor
import com.devbot.potfolio.content.toyPlace
import com.devbot.potfolio.toys.LeftAt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Where the part of an address after its # leads (content/ToyAddresses.kt). */
class ToyAddressesTest {
    private val stops = StoryCopy.stops(Me)

    @Test
    fun everyChapterHasAnAddress() {
        val ids = listOf("top", "pair", "apps", "beacon", "frames", "shelf", "story", "modules", "notes", "contact")
        assertEquals(ToySection.entries.map { ToyPlace(it) }, ids.map(::toyPlace))
    }

    @Test
    fun everyLandingOfTheStoryHasOne() {
        val dates = listOf(
            "story-2022" to "2022",
            "story-2023" to "2023",
            "story-2024" to "2024",
            "story-first-pr" to "Feb 2025",
            "story-zynetic" to "Jun 2025",
            "story-engineer" to "May 2026",
            "story-now" to "Now",
        )
        assertEquals(stops.map { it.date }, dates.map { it.second })
        dates.forEachIndexed { i, (address, _) -> assertEquals(ToyPlace(ToySection.Story, i + 1), toyPlace(address)) }
    }

    /** Those of the page as plain HTML lead to where the same is told. */
    @Test
    fun thePlainPagesAddressesLeadSomewhere() {
        for (section in PageSection.entries) assertNotNull(toyPlace(section.anchor), section.anchor)
        for ((address, section) in listOf(
            "hello-world" to PageSection.HelloWorld,
            "learning" to PageSection.Learning,
            "zynetic" to PageSection.Zynetic,
            "now" to PageSection.Now,
        )) {
            assertEquals(Me.chapter(section).title, stops[toyPlace(address)!!.stop - 1].title)
        }
        assertEquals("Feb 2025", stops[toyPlace("first-pr")!!.stop - 1].date)
        assertEquals(ToyPlace(ToySection.Beacon), toyPlace("under-the-ui"))
        assertEquals(ToyPlace(ToySection.Notes), toyPlace("writing-it-down"))
    }

    @Test
    fun anUnknownOneLeadsNowhere() {
        for (address in listOf("", "nonsense", "story-", "story-2021", "Apps", "content", "%E0%A4%A")) assertNull(toyPlace(address), address)
    }

    /** The page was at 3000 when a link was pressed, and later at 9000. */
    @Test
    fun backToNoAddressIsBackToWhereThePageWasLeft() {
        val left = LeftAt("")
        assertNull(left.to("apps", 3000))
        assertNull(left.to("contact", 9000))
        // The address says where that is.
        assertNull(left.to("apps", 20000))
        assertEquals(3000, left.to("", 9000))
        // Forward and back again, from somewhere else.
        assertNull(left.to("apps", 3400))
        assertEquals(3400, left.to("", 9000))
        // Two quick ones: the second is told while the page is still on its way.
        assertEquals(3400, left.to("", 3400))
    }

    @Test
    fun whoOpensAChapterAndTakesItsAddressAwayComesToTheTop() {
        assertEquals(0, LeftAt("contact").to("", 30000))
    }

    @Test
    fun anUnknownAddressMovesNothingButIsAWayBack() {
        val left = LeftAt("apps")
        assertNull(left.to("nonsense", 9000))
        assertNull(left.to("beacon", 9500))
        assertEquals(9500, left.to("nonsense", 15000))
    }
}
