package com.devbot.potfolio

import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.content.anchor
import com.devbot.potfolio.content.esc
import com.devbot.potfolio.content.staticHtml
import com.devbot.potfolio.content.structuredDataJson
import com.devbot.potfolio.content.structuredDataScript
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The plain-HTML copy of the page that search engines read (content/StaticPage.kt). */
class StaticPageTest {

    private val html = Me.staticHtml()

    @Test
    fun theNameIsTheOnlyTopHeading() {
        assertEquals(listOf("<h1>${Me.profile.name}</h1>"), Regex("<h1>.*?</h1>").findAll(html).map { it.value }.toList())
    }

    @Test
    fun everyChapterIsASectionWithItsTitle() {
        Me.chapters.forEach { chapter ->
            assertTrue("<section id=\"${chapter.section.anchor}\">" in html, "no section for ${chapter.section}")
            assertTrue("<h2>${esc(chapter.title)}</h2>" in html, "no heading \"${chapter.title}\"")
        }
        assertTrue("<h2>${esc(Me.practice.title)}</h2>" in html)
    }

    @Test
    fun anchorsAreKebabCase() {
        assertEquals("under-the-ui", PageSection.UnderTheUi.anchor)
        assertEquals("prologue", PageSection.Prologue.anchor)
        assertEquals(PageSection.entries.size, PageSection.entries.map { it.anchor }.toSet().size)
    }

    @Test
    fun everyLinkOnThePageIsARealLink() {
        val p = Me.profile
        val urls = listOfNotNull(p.github.url, p.linkedin.url, p.medium.url, p.resumeUrl, Me.firstPr.url) +
            (Me.firstApps + Me.learningProjects + Me.nowProjects).mapNotNull { it.url } +
            Me.apps.flatMap { listOfNotNull(it.playStoreUrl, it.appStoreUrl) } +
            (Me.writing + Me.openSource).mapNotNull { it.url } +
            Me.practice.profiles.map { it.url } +
            "mailto:${p.email}"
        urls.forEach { url -> assertTrue("href=\"${esc(url)}\"" in html, "no link to $url") }
    }

    @Test
    fun textIsEscaped() {
        assertEquals("&lt;a href=&quot;x&quot;&gt;Q&amp;A&lt;/a&gt;", esc("<a href=\"x\">Q&A</a>"))
        assertTrue("SDKs &amp; libraries" in html)
        assertFalse("& " in html.replace(Regex("&(amp|lt|gt|quot);"), ""), "an unescaped & in the page")
    }

    @Test
    fun structuredDataNamesThePersonAndTheirProfiles() {
        val json = Me.structuredDataJson("https://example.dev/")
        assertTrue("\"@type\":\"Person\"" in json)
        assertTrue("\"name\":\"${Me.profile.name}\"" in json)
        (listOfNotNull(Me.profile.github.url, Me.profile.linkedin.url) + Me.practice.profiles.map { it.url })
            .forEach { assertTrue("\"$it\"" in json, "$it isn't in sameAs") }
    }

    @Test
    fun structuredDataCantEndItsScriptEarly() {
        val script = Me.structuredDataScript("https://example.dev/")
        val body = script.substringAfter('>').substringBeforeLast("</script>")
        assertFalse("</" in body)
    }
}
