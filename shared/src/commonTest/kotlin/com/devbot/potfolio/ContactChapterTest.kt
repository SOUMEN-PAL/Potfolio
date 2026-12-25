package com.devbot.potfolio

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.devbot.potfolio.content.ContactCopy
import com.devbot.potfolio.content.Handle
import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.toys.ContactPlaces
import com.devbot.potfolio.toys.ContactSizes
import com.devbot.potfolio.toys.PileState
import com.devbot.potfolio.toys.ToyMetrics
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The last chapter: its words, what page and scene tell each other, and where things go. The places are the design's. */
class ContactChapterTest {
    private val profile = Me.profile

    @Test
    fun theAddressesAreTheProfiles() {
        assertEquals(listOf("soumenpal3241", "@gmail.com"), ContactCopy.parts(profile.email))
        val links = ContactCopy.links(profile)
        assertEquals(listOf("GitHub", "LinkedIn", "Medium", "Résumé"), links.map { it.name })
        assertEquals(listOf("SOUMEN-PAL", "soumen-pal", "@soumenpal3241", "PDF"), links.map { it.who })
        assertEquals(listOf(profile.github.url, profile.linkedin.url, profile.medium.url, profile.resumeUrl), links.map { it.url })
        // What the profile leaves out has no key.
        val less = profile.copy(medium = Handle("later", null), resumeUrl = null)
        assertEquals(listOf("GitHub", "LinkedIn"), ContactCopy.links(less).map { it.name })
        assertEquals("Soumen Pal, Software Engineer (Mobile)", ContactCopy.who(profile))
        assertEquals("Delhi NCR. Busy learning and growing.", ContactCopy.where(profile))
    }

    @Test
    fun everyPartSaysWhereItIsFrom() {
        // The parts as scenes/contact.js calls them, by the chapter they are from.
        val from = mapOf(
            "Bluetooth" to "bluetooth plug",
            "Beacon" to "lighthouse bell lifebuoy cloud",
            "Modules" to "L1 L5 L7",
            "EV Charging" to "bolt ev car",
            "Operations App" to "helmet ops",
            "ApyLock" to "padlock key",
            "Story" to "stamp stairs",
            "Writing" to "pencil duck paper",
            "Calculator" to "equals",
            "Habito" to "habito",
            "QUOTIFY" to "quotify",
            "Country Quiz" to "country_quiz",
            "Veggito" to "veggito",
            "STOCK UP" to "stock_up",
        )
        val expected = from.flatMap { (place, parts) -> parts.split(' ').map { it to "Left over from $place" } }.toMap() + mapOf(
            "envelope" to "For your message",
            "S" to "S, for Soumen",
            "P" to "P, for Pal",
            "pill" to "No idea where this goes",
            "switch" to "Not connected to anything",
            ContactCopy.Yours to "This one’s yours.",
        )
        assertEquals(expected, ContactCopy.Tags)
        assertTrue(ContactCopy.Tags.values.none { '\n' in it || '\'' in it })
    }

    @Test
    fun theSmallPipsSayWhereHeWasFound() {
        val stage = ToldStage()
        val pile = PileState(stage)
        pile.guests(listOf(ToySection.Notes, ToySection.Top, ToySection.Contact))
        assertEquals("contact.guests=Found in Writing\nFound in the opening\nFound in this pile", stage.texts.last())
        // The scene knows them by their number, in the order he was found.
        pile.report("say", "kid1")
        assertEquals("Found in the opening" to 1, pile.line to pile.said)
        // Of one it doesn't know there is nothing to read out.
        pile.report("say", "kid3")
        pile.report("say", "spoon")
        assertEquals("Found in the opening" to 1, pile.line to pile.said)
    }

    @Test
    fun pageAndSceneTellEachOther() {
        val stage = ToldStage()
        val pile = PileState(stage)
        assertTrue("contact.tags=bluetooth=Left over from Bluetooth\n" in stage.texts.single() + "\n")
        assertTrue(stage.texts.single().endsWith("\nyours=This one’s yours."))
        pile.press("shake")
        pile.press("shake")
        assertEquals(List(2) { "contact.press=shake" }, stage.texts.takeLast(2))

        pile.report("held", "1")
        pile.report("jolt", "-3.5")
        pile.report("flying", "1")
        pile.report("part", "country_quiz;10,20,30,40")
        assertEquals(listOf(true, -3.5f, true, Rect(10f, 20f, 40f, 60f)), listOf(pile.held, pile.jolt, pile.flying, pile.part))
        pile.report("held", "0")
        pile.report("jolt", "0")
        pile.report("flying", "0")
        pile.report("part", "")
        assertEquals(listOf(false, 0f, false, null), listOf(pile.held, pile.jolt, pile.flying, pile.part))

        pile.report("say", "duck")
        pile.report("say", "duck")
        assertEquals("Left over from Writing" to 2, pile.line to pile.said)
        // A page that is put up anew is a new visit.
        pile.forget()
        assertEquals("contact.partied=", stage.texts.last())
    }

    @Test
    fun aSceneThatIsGoneLeavesNothingBehind() {
        // The visitor scrolled away with a part in hand, in the middle of a shake, and with the keyboard on another part.
        val pile = PileState(ToldStage())
        pile.report("held", "1")
        pile.report("jolt", "-5.7")
        pile.report("flying", "1")
        pile.report("part", "duck;10,20,30,40")
        pile.report("say", "duck")
        pile.rest()
        assertEquals(listOf(false, 0f, false, null), listOf(pile.held, pile.jolt, pile.flying, pile.part))
        // Nothing is read out for it.
        assertEquals("Left over from Writing" to 1, pile.line to pile.said)
    }

    /** Who and where, in twice as many lines if there isn't the room. */
    private fun names(sizes: ContactSizes, back: Float): Size {
        val one = if (sizes.m.width <= 1000f) Size(289f, 45.4f) else Size(306f, 48.2f)
        val room = sizes.footRoom(back)
        return if (one.width <= room) one else Size(room, one.height * 2)
    }

    /** The chapter in a window, with its texts as wide as the page's fonts make them. */
    private fun placed(width: Float, height: Float, lines: Int, flat: Boolean = false, links: Int = 4): Pair<ContactSizes, ContactPlaces> {
        val sizes = ContactSizes(ToyMetrics(width, height), flat)
        val small = width <= 1000f
        val heading = lines * sizes.title * ContactSizes.TitleLine
        val back = Size(if (small) 103f else 110f, 24f)
        return sizes to sizes.place(heading, sizes.address(if (sizes.phone) 8.98f else 15.66f), links, names(sizes, back.width), back)
    }

    private fun assertPlace(x: Double, y: Double, width: Double, height: Double, actual: Rect?) {
        assertNotNull(actual)
        val off = listOf(actual.left - x, actual.top - y, actual.width - width, actual.height - height)
        assertTrue(off.all { abs(it) < 0.35 }, "$actual is not at $x, $y, $width by $height")
    }

    @Test
    fun aWideWindowHasTheAddressAndItsKeyInOneRow() {
        val (sizes, at) = placed(1440f, 900f, lines = 2)
        assertEquals(72.6f, sizes.title, 0.05f)
        // A small key's words sit this much lower than its middle, the less the taller it is.
        assertEquals(listOf(0f, 2f, 3f), listOf(1440f to 900f, 1240f to 900f, 1024f to 768f).map { (w, h) -> ContactSizes(ToyMetrics(w, h), false).keyDrop })
        assertPlace(77.6, 245.4, 1284.8, 229.1, at.panel)
        assertPlace(89.6, 257.4, 1006.6, 121.3, at.keys[0])
        assertPlace(1106.2, 257.4, 244.2, 121.3, at.keys[1])
        assertPlace(89.6, 390.7, 307.7, 64.8, at.keys[2])
        assertPlace(407.3, 390.7, 307.7, 64.8, at.keys[3])
        assertPlace(725.0, 390.7, 371.2, 64.8, at.keys[4])
        assertPlace(1106.2, 390.7, 244.2, 64.8, at.keys[5])
        assertPlace(0.0, 785.8, 1440.0, 114.2, at.foot)
        assertPlace(615.0, 816.9, 210.0, 56.0, at.shake)
        // The link is in the middle of the row, not at its foot.
        assertEquals(at.shake!!.top + 22f + 17f, at.back.y + 12f, 0.1f)
        assertPlace(0.0, 245.4, 1440.0, 654.6, at.window)
    }

    @Test
    fun aShortWindowStillHasAllOfItOnOneScreen() {
        val (sizes, at) = placed(1024f, 768f, lines = 2)
        assertPlace(41.0, 192.1, 942.1, 189.9, at.panel)
        assertPlace(51.0, 202.1, 735.7, 89.0, at.keys[0])
        assertPlace(796.6, 301.1, 176.4, 64.9, at.keys[5])
        assertEquals(listOf(17f, 20f), listOf(sizes.keyCorner, sizes.mailCorner))
        assertEquals(768f, at.foot.bottom, 0.1f)
        // Two pixels more or less than what counts as short.
        assertEquals(listOf(8f, 10f), listOf(830f, 832f).map { ContactSizes(ToyMetrics(1024f, it), false).edge })
    }

    @Test
    fun aTabletHasTheKeysUnderEachOther() {
        val (_, at) = placed(820f, 1180f, lines = 3)
        assertPlace(32.8, 289.3, 754.4, 365.0, at.panel)
        assertPlace(41.8, 298.3, 736.4, 106.0, at.keys[0])
        assertPlace(41.8, 416.4, 736.4, 58.0, at.keys[1])
        assertPlace(414.5, 486.4, 363.7, 70.0, at.keys[3])
        assertPlace(41.8, 568.4, 363.7, 70.0, at.keys[4])
        assertPlace(32.8, 1041.0 + 1.6, 754.4, 56.0, at.shake)
        assertEquals(listOf(true, false), listOf(900f, 901f).map { ContactSizes(ToyMetrics(it, 900f), false).narrow })
        assertEquals(listOf(true, false), listOf(1240f, 1241f).map { ContactSizes(ToyMetrics(it, 900f), false).stacked })
    }

    @Test
    fun aPhoneBreaksTheAddressAndStacksTheFoot() {
        val (_, at) = placed(390f, 844f, lines = 4)
        assertPlace(16.0, 240.4, 358.0, 388.6, at.panel)
        assertPlace(25.0, 249.4, 340.0, 129.6, at.keys[0])
        assertPlace(25.0, 391.0, 340.0, 58.0, at.keys[1])
        assertPlace(199.5, 543.0, 165.5, 70.0, at.keys[5])
        assertPlace(16.0, 953.0, 358.0, 56.0, at.shake)
        assertEquals(16f, at.names.x)
        assertEquals(1025f, at.names.y, 0.35f)
        assertEquals(at.foot.top - 11f, at.tape!!.y, 0.1f)
        assertTrue(at.back.y > at.names.y + 45f && at.back.x == 16f)
        assertEquals(listOf(true, false), listOf(560f, 561f).map { ContactSizes(ToyMetrics(it, 900f), false).phone })
        assertEquals(29.1f, ContactSizes(ToyMetrics(360f, 740f), false).address(8.98f), 0.05f)
        assertEquals(listOf(14f, 15f, 15f, 16f), listOf(359f, 360f, 389f, 390f).map { ContactSizes(ToyMetrics(it, 740f), false).who })
        assertEquals(listOf(10f, 14f, 14f, 18f), listOf(359f, 360f, 389f, 390f).map { ContactSizes(ToyMetrics(it, 740f), false).keySides })
    }

    @Test
    fun onAPhoneHeldSidewaysTheWordsFillOneScreenAndThePileTheNext() {
        val (sizes, at) = placed(844f, 390f, lines = 2)
        assertEquals(listOf(false, false), listOf(sizes.narrow, sizes.phone))
        assertTrue(at.panel.bottom + sizes.edge <= 390f, at.panel.toString())
        val pile = assertNotNull(at.pile(sizes.edge)).translate(at.window!!.topLeft)
        // With the page at its end, all of the pile is below the floating nav.
        assertTrue(pile.top - (at.foot.bottom - 390f) >= 72f && pile.height >= 200f, "$pile, foot ${at.foot}")
    }

    @Test
    fun nothingEverOverlaps() {
        for (width in listOf(280f, 320f, 359f, 390f, 560f, 561f, 700f, 844f, 900f, 901f, 1000f, 1240f, 1241f, 1440f, 1920f, 2560f)) {
            for (height in listOf(360f, 500f, 501f, 680f, 830f, 831f, 1180f, 1440f)) {
                for (flat in listOf(false, true)) for (links in 2..4) {
                    val (sizes, at) = placed(width, height, lines = 3, flat = flat, links = links)
                    val name = "$width by $height, flat $flat, $links links"
                    assertEquals(links + 2, at.keys.size, name)
                    for ((i, one) in at.keys.withIndex()) {
                        assertTrue(one.left >= at.panel.left && one.right <= at.panel.right && one.bottom < at.panel.bottom, "$name: key $i")
                        assertTrue(at.keys.drop(i + 1).none { it.overlaps(one) }, "$name: key $i lies over another")
                    }
                    assertEquals(at.keys[0].right.coerceAtLeast(at.keys[1].right), at.keys.last().right, 0.1f, name)
                    assertTrue(at.foot.top >= at.panel.bottom + if (flat) 89f else 203f, "$name: no room under the panel")
                    val back = if (width <= 1000f) 103f else 110f
                    assertTrue(at.names.x + names(sizes, back).width <= width - sizes.left + 1f, "$name: the name leaves the page")
                    assertTrue(at.back.x + 103f <= width - sizes.left + 1f && at.back.y + 24f < at.foot.bottom, name)
                    val shake = at.shake
                    if (flat) {
                        assertNull(shake)
                        assertNull(at.window)
                        assertNull(at.pile(sizes.edge))
                    } else {
                        assertNotNull(shake)
                        val words = Rect(at.names, names(sizes, back))
                        assertTrue(!words.overlaps(shake), "$name: the name is under the key")
                        assertTrue(at.back.y >= shake.bottom || at.back.x >= shake.right + 19f, "$name: the link is under the key")
                        assertTrue(shake.top > at.foot.top && shake.bottom < at.foot.bottom, "$name: the key hangs over the box")
                    }
                }
            }
        }
    }

    @Test
    fun without3DTheWordsAreInTheMiddle() {
        val (_, at) = placed(1440f, 900f, lines = 2, flat = true)
        assertEquals(900f, at.foot.bottom)
        val above = at.heading.y - 86.4f
        val below = at.foot.top - at.panel.bottom - 90f
        assertEquals(above, below, 0.1f)
        assertTrue(above > 20f, "$above")
    }

    @Test
    fun theSceneKnowsWhereTheTapeEnds() {
        val (sizes, at) = placed(1440f, 900f, lines = 2)
        // Its bounds in the design: 69 to 363.1, and 28.2 over the rim.
        val (high, side, end, up) = sizes.front(at, wide = 293f, tall = 39.1f).split(',').map { it.toFloat() }
        assertEquals(listOf(114.2f, 77.6f), listOf(high, side))
        assertEquals(363.1f, end, 0.3f)
        assertEquals(28.2f, up, 0.3f)
    }
}
