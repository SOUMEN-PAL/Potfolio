@file:OptIn(ExperimentalWasmJsInterop::class)

package com.devbot.potfolio

import com.devbot.potfolio.toys.address
import com.devbot.potfolio.toys.keepPlace
import com.devbot.potfolio.toys.keptPlace
import com.devbot.potfolio.toys.readLast
import com.devbot.potfolio.toys.setAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the toy page asks of the browser it is in (toys/Address.web.kt, toys/PageFocus.web.kt). */
class PageInABrowserTest {
    @AfterTest
    fun leaveNothingBehind() {
        setAddress("")
        takeAway()
    }

    @Test
    fun aLinkWritesTheAddress() {
        setAddress("beacon")
        assertEquals("beacon", address())
        setAddress("story-2024")
        assertEquals("story-2024", address())
    }

    @Test
    fun thePlaceIsKeptWhenThePageGoes() {
        var place = -1f
        val stop = keepPlace { place }
        setAddress("beacon")
        go()
        assertEquals("", stored("beacon"))
        place = 1200.5f
        go()
        assertEquals("1200.5", stored("beacon"))
        // One that isn't as long as it will be yet doesn't know, and what was kept stays.
        place = -1f
        go()
        assertEquals("1200.5", stored("beacon"))
        // A phone may throw a page away that it has hidden, and says no more.
        place = 800f
        see("visible")
        assertEquals("1200.5", stored("beacon"))
        see("hidden")
        assertEquals("800", stored("beacon").removeSuffix(".0"))
        // Each address has its own.
        assertEquals("", stored(""))
        stop()
        place = 7f
        go()
        see("hidden")
        assertEquals("800", stored("beacon").removeSuffix(".0"))
        // Who opens the page, as a test does, starts at its address, whatever was kept here before.
        assertEquals(-1f, keptPlace())
    }

    @Test
    fun theFirstHeadingIsTheMainOne() {
        assertFalse(readLast("page", "chapters"))
        put()
        assertTrue(readLast("page", "chapters"))
        assertEquals("1,,", levels())
        // It is asked for again by every chapter.
        assertTrue(readLast("chapter", "scene"))
        assertEquals("1,,", levels())
    }
}

private fun go(): Unit = js("{ dispatchEvent(new Event('pagehide')); }")

/** The page is now [state], "visible" or "hidden", and hears of it. */
private fun see(state: String): Unit = js(
    """{
    Object.defineProperty(document, 'visibilityState', { configurable: true, get: () => state });
    document.dispatchEvent(new Event('visibilitychange'));
}""",
)

private fun stored(address: String): String = js("sessionStorage.getItem('toy-place#' + address) || ''")

/** The elements for screen readers, as Compose has them. */
private fun put(): Unit = js(
    """{
    const app = document.createElement('div');
    app.id = 'app';
    document.body.append(app);
    app.attachShadow({ mode: 'open' }).innerHTML =
        '<div id="page"><b role="heading">One</b><div id="chapter"><b role="heading">Two</b><b role="heading">Three</b></div></div>';
}""",
)

private fun levels(): String =
    js("[...document.getElementById('app').shadowRoot.querySelectorAll('[role=heading]')].map((e) => e.getAttribute('aria-level')).join()")

private fun takeAway(): Unit = js(
    """{
    const app = document.getElementById('app');
    if (app) app.remove();
    sessionStorage.clear();
    delete document.visibilityState;
}""",
)
