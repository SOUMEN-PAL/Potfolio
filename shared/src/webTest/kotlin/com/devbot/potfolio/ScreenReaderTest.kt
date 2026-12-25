@file:OptIn(ExperimentalWasmJsInterop::class)

package com.devbot.potfolio

import com.devbot.potfolio.toys.correctElements
import com.devbot.potfolio.toys.readLast
import kotlin.js.Promise
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What screen readers get instead of what Compose writes for them (toys/ScreenReader.web.kt). */
class ScreenReaderTest {
    @AfterTest
    fun leaveNothingBehind() = takeAway()

    @Test
    fun headingsHaveLevels() {
        put(Page)
        assertTrue(correct())
        // The opening: the page's own, a layer and what it is made of, twice. Then a chapter with two parts.
        assertEquals("1 2 3 2 3 2 3 3", levels("#chapters"))
    }

    @Test
    fun aDialogIsNamedByItsTitle() {
        put("<div role='dialog' aria-modal='true'><div role='heading' aria-label='Menu'></div><div role='heading'>More</div></div>")
        correct()
        assertEquals("2 3", levels("[role=dialog]"))
        assertEquals("Menu", read("[role=dialog]", "aria-labelledby").let { read("#$it", "aria-label") })
    }

    @Test
    fun thePageHasLandmarks() {
        put(Page)
        correct()
        assertEquals("main", read("#chapters", "role"))
        assertEquals("navigation", read("#links", "role"))
        assertEquals("group", read("canvas", "role"))
        assertEquals("A title", read("canvas", "aria-label"))
        // Compose has it for all that scrolls.
        assertEquals("-", read("#chapters", "aria-orientation"))
    }

    @Test
    fun whatBelongsTogetherSaysSo() {
        put(Kinds)
        correct()
        assertEquals("list", read("#steps", "role"))
        assertEquals("listitem listitem", roles("#steps"))
        assertEquals("tablist", read("#tabs", "role"))
        assertEquals("radiogroup", read("#kinds", "role"))
        assertEquals("radiogroup", read("#receipt", "role"))
        assertEquals("radio button radio button", roles("#receipt"))
        // Buttons are no items, so what holds them is no list.
        assertEquals("group", read("#articles", "role"))
        assertEquals("-", read("#issues", "role"))
        assertEquals("status", read("#news", "role"))
        assertEquals("-", read("#words", "role"))
    }

    @Test
    fun nothingFlickersWhenComposeWritesAgain() {
        put(Kinds)
        correct()
        val before = html()
        assertEquals(0, rolesWrittenBy { compose() })
        assertEquals(before, html())
        // Something new is let through.
        write("#words", "role", "button")
        assertEquals("button", read("#words", "role"))
    }

    @Test
    fun onlyTheNavHasACurrentOne() {
        put(Page)
        write("#apps", "aria-selected", "true")
        correct()
        assertEquals("true", read("#apps", "aria-current"))
        write("#apps", "aria-selected", null)
        write("#story", "aria-selected", "true")
        assertEquals("story", all("[aria-current]"))
        write("#first", "aria-selected", "true")
        assertEquals("story", all("[aria-current]"))
        assertEquals("", all("[aria-selected]"))
    }

    @Test
    fun theChosenOneDescribesItsScene() {
        put(Page)
        write("#first", "aria-selected", "true")
        write("#second", "aria-selected", "false")
        correct()
        assertEquals("first", read("#scene", "aria-describedby"))
        // Compose goes through them in their order, whichever is chosen.
        write("#first", "aria-selected", "false")
        write("#second", "aria-selected", "true")
        assertEquals("second", read("#scene", "aria-describedby"))
        write("#first", "aria-selected", "true")
        write("#second", "aria-selected", "false")
        assertEquals("first", read("#scene", "aria-describedby"))
        write("#first", "aria-selected", "false")
        assertEquals("-", read("#scene", "aria-describedby"))
    }

    @Test
    fun tabsStaySelected() {
        put(Kinds)
        correct()
        assertEquals("true", read("#tabs > :first-child", "aria-selected"))
        assertEquals("-", read("#kinds > :first-child", "aria-selected"))
        assertEquals("true", read("#kinds > :first-child", "aria-checked"))
    }

    @Test
    fun whatComesLaterIsCorrectedToo(): Promise<JsAny?> {
        put(Page)
        correct()
        add("#chapters", "<div id='late' aria-orientation='vertical'><div role='heading'>A</div><div role='heading'>B</div></div>")
        return soon().then {
            assertEquals("2 3", levels("#late"))
            assertEquals("-", read("#late", "aria-orientation"))
            // Asked for once more, all stays as it is.
            assertTrue(correct())
            assertEquals("1 2 3 2 3 2 3 3 2 3", levels("#chapters"))
            null
        }
    }

    @Test
    fun withoutComposesElementsNothingHappens() {
        assertFalse(correct())
        put(Page, root = "another")
        val before = html()
        assertFalse(correct())
        assertEquals(before, html())
        // The first heading still has its level, as before.
        assertTrue(readLast("chapters", "top"))
        assertEquals("1 - - - - - - -", levels("#chapters"))
    }

    @Test
    fun withoutACanvasTheRestIsCorrected() {
        put(Page)
        drop("canvas")
        assertTrue(correct())
        assertEquals("main", read("#chapters", "role"))
    }

    @Test
    fun whenItFailsComposeHasItsWay(): Promise<JsAny?> {
        put(Kinds)
        correct()
        assertEquals("tablist", read("#tabs", "role"))
        breakIt()
        add("#words", "<div>More</div>")
        return soon().then {
            assertEquals("-", read("#tabs", "role"))
            assertEquals("list", read("#articles", "role"))
            assertEquals("- -", roles("#steps"))
            write("#kinds > :first-child", "aria-selected", "true")
            assertEquals("true", read("#kinds > :first-child", "aria-selected"))
            null
        }
    }

    @Test
    fun whenAnElementCantBeCorrectedComposeHasItsWay() {
        put(Page + Kinds)
        lock("#tabs")
        assertTrue(correct())
        assertEquals("-", read("#chapters", "role"))
        assertEquals("-", read("#tabs", "role"))
        write("#chapters", "aria-orientation", "vertical")
        assertEquals("vertical", read("#chapters", "aria-orientation"))
    }

    private fun correct() = correctElements("chapters", opening = "top", links = "links")
}

private const val Page = """
    <div id="chapters" aria-orientation="vertical">
        <div id="top">
            <div role="heading">Page</div><div>Words</div>
            <div role="heading">Layer</div><div role="heading">Part</div><div>Words</div>
            <div role="heading">Layer</div><div role="heading">Part</div>
        </div>
        <div id="writing">
            <div id="desk">
                <div role="img" id="scene" aria-label="A scene"></div>
                <div role="heading">Chapter</div>
                <div role="list" aria-label="Articles"><div role="button" id="first">1</div><div role="button" id="second">2</div></div>
            </div>
            <div role="heading">Part</div><div role="heading">Part</div>
        </div>
    </div>
    <div id="links" aria-label="Chapters"><div role="button" id="apps">Apps</div><div role="button" id="story">Story</div></div>"""

private const val Kinds = """
    <div id="steps" role="list" aria-label="Steps"><div aria-hidden="true"></div><div>One</div><div>Two</div></div>
    <div id="tabs" aria-label="Tabs"><div role="tab" aria-selected="true">A</div><div role="tab" aria-selected="false">B</div></div>
    <div id="kinds"><div role="radio" aria-selected="true" aria-checked="true">A</div><div role="radio" aria-checked="false">B</div></div>
    <div id="receipt" aria-label="All"><div role="radio">A</div><div role="button">Repo</div><div role="radio">B</div><div role="button">Repo</div></div>
    <div id="articles" role="list" aria-label="Articles" aria-live="off"><div role="button">A</div></div>
    <div id="issues" role="list"><div role="button">A</div></div>
    <div id="news" aria-live="polite" aria-label=""></div>
    <div id="words">Words</div>"""

/** The elements for screen readers, as Compose has them. */
private fun put(elements: String, root: String = "cmp_a11y_root"): Unit = js(
    """{
    document.title = 'A title';
    const app = document.createElement('div');
    app.id = 'app';
    document.body.append(app);
    app.attachShadow({ mode: 'open' }).innerHTML =
        '<canvas role="generic"></canvas><div id="' + root + '" role="presentation"><div>' + elements.replace(/>\s+</g, '><') + '</div></div>';
}""",
)

private fun find(at: String): JsAny? = js("document.getElementById('app').shadowRoot.querySelector(at)")

private fun read(at: String, name: String): String = readJs(find(at), name)

private fun readJs(element: JsAny?, name: String): String = js("element.hasAttribute(name) ? element.getAttribute(name) : '-'")

/** Writes as Compose does, by the element's own functions. Null takes it away. */
private fun write(at: String, name: String, value: String?) = writeJs(find(at), name, value)

private fun writeJs(element: JsAny?, name: String, value: String?): Unit =
    js("{ if (value == null) element.removeAttribute(name); else element.setAttribute(name, value); }")

/** Writes the roles of [Kinds] once more, as Compose does it whenever something on the page has moved. */
private fun compose(): Unit = js(
    """{
    const root = document.getElementById('app').shadowRoot;
    for (const id of ['steps', 'articles', 'issues']) root.getElementById(id).setAttribute('role', 'list');
    for (const e of root.querySelectorAll('#tabs, #kinds, #receipt, #news, #words, #steps > :not([aria-hidden])')) e.removeAttribute('role');
    for (const e of root.querySelectorAll('#tabs > *')) e.setAttribute('role', 'tab');
}""",
)

/** How often a role came or went while [work] was done. */
private fun rolesWrittenBy(work: () -> Unit): Int = js(
    """{
    const seen = new MutationObserver(() => {});
    seen.observe(document.getElementById('app').shadowRoot, { attributes: true, attributeOldValue: true, attributeFilter: ['role'], subtree: true });
    work();
    const changes = seen.takeRecords().filter((one) => one.oldValue !== one.target.getAttribute('role')).length;
    seen.disconnect();
    return changes;
}""",
)

private fun html(): String = js("document.getElementById('app').shadowRoot.innerHTML")

private fun levels(at: String): String = eachJs(find(at), "[role=heading]", "aria-level")

private fun roles(at: String): String = eachJs(find(at), ":scope > :not([aria-hidden])", "role")

private fun eachJs(element: JsAny?, which: String, name: String): String =
    js("[...element.querySelectorAll(which)].map((e) => e.getAttribute(name) || '-').join(' ')")

private fun all(which: String): String =
    js("[...document.getElementById('app').shadowRoot.querySelectorAll(which)].map((e) => e.id).join(' ')")

private fun add(at: String, elements: String) = addJs(find(at), elements)

private fun addJs(element: JsAny?, elements: String): Unit = js("{ element.insertAdjacentHTML('beforeend', elements); }")

private fun drop(at: String) = dropJs(find(at))

private fun dropJs(element: JsAny?): Unit = js("{ element.remove(); }")

/** From now on the elements can't be looked for, as if a new version of Compose had something else there. */
private fun breakIt(): Unit =
    js("{ document.getElementById('app').shadowRoot.getElementById('cmp_a11y_root').querySelectorAll = () => { throw new Error('On purpose'); }; }")

/** Nobody can give this element a setAttribute of its own. */
private fun lock(at: String) = lockJs(find(at))

private fun lockJs(element: JsAny?): Unit =
    js("{ Object.defineProperty(element, 'setAttribute', { value: Element.prototype.setAttribute, writable: false }); }")

/** After whatever waits for the elements to change. */
private fun soon(): Promise<JsAny?> = js("new Promise((done) => setTimeout(done, 20))")

private fun takeAway(): Unit = js("{ const app = document.getElementById('app'); if (app) app.remove(); }")
