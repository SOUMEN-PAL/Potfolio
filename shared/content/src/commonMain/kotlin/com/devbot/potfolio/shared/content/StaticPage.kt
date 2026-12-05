package com.devbot.potfolio.shared.content

import com.devbot.potfolio.core.model.BleShowcase
import com.devbot.potfolio.core.model.ChapterText
import com.devbot.potfolio.core.model.Entry
import com.devbot.potfolio.core.model.Handle
import com.devbot.potfolio.core.model.Milestone
import com.devbot.potfolio.core.model.PageSection
import com.devbot.potfolio.core.model.PerfFigure
import com.devbot.potfolio.core.model.Phase
import com.devbot.potfolio.core.model.Portfolio
import com.devbot.potfolio.core.model.PracticeFigure
import com.devbot.potfolio.core.model.Principle
import com.devbot.potfolio.core.model.Profile
import com.devbot.potfolio.core.model.Project
import com.devbot.potfolio.core.model.Sdk
import com.devbot.potfolio.core.model.ShippedApp
import com.devbot.potfolio.core.model.StructureFigure

/*
 * The portfolio as plain HTML, for everything that can't read the canvas Compose draws on:
 * search engines, link previews, and browsers without JavaScript. The production build writes
 * both of these into index.html (see seo/build.gradle.kts); the dev server shows the page without
 * them. Same words in the same order as the page, so nothing here should be written by hand:
 * change Me.kt and this follows.
 */

/** The page as semantic HTML: an `<h1>`, a section per chapter and every link as a real `<a href>`. */
fun Portfolio.staticHtml(): String = Html(indent = 1).apply { page(this@staticHtml) }.toString()

/** The `id` each chapter's section gets, e.g. "under-the-ui", so the index can link to it. */
val PageSection.anchor: String
    get() = name.replace(Regex("([a-z])([A-Z])"), "$1-$2").lowercase()

private fun Html.page(p: Portfolio) = block("<main id=\"content\" class=\"static-copy\">", "</main>") {
    prologue(p.profile, p.principles)
    nav(p)
    chapter(p.chapter(PageSection.HelloWorld)) {
        projects("First apps", p.firstApps)
    }
    chapter(p.chapter(PageSection.Learning)) {
        projects("Learning by building", p.learningProjects)
    }
    chapter(p.chapter(PageSection.FirstPr)) {
        firstPr(p.firstPr)
    }
    chapter(p.chapter(PageSection.Zynetic)) {
        phases(p.zyneticPhases)
        apps(p.apps)
        perf(p.perf)
    }
    chapter(p.chapter(PageSection.UnderTheUi)) {
        h(3, "Where my work sits")
        text("p", "${p.featuredSdk.tagline} It sits between the platform and the apps above it.")
        sdks(p.featuredSdk, p.otherSdks, p.profile.company)
        ble(p.ble)
    }
    chapter(p.chapter(PageSection.WritingItDown)) {
        notes(p.writing, p.openSource, p.profile.medium)
    }
    chapter(p.chapter(PageSection.Now)) {
        projects("Building now", p.nowProjects)
        structure(p.structure)
        contact(p.profile)
    }
    practice(p.practice)
    block("<footer>", "</footer>") {
        text("p", "Drawn with Compose Multiplatform · Kotlin/Wasm · © ${p.profile.year} ${p.profile.name}")
    }
}

private fun Html.prologue(profile: Profile, principles: List<Principle>) =
    block("<header id=\"${PageSection.Prologue.anchor}\">", "</header>") {
        h(1, profile.name)
        text("p", "${profile.role} at ${profile.company} · ${profile.city} · ${profile.disciplines}")
        text("p", profile.headline + profile.headlineAccent)
        text("p", profile.story)
        h(2, "How I build")
        principles.forEach { (title, body) ->
            h(3, title)
            text("p", body)
        }
    }

/** The chapters in page order, like the page's own index (Fig. 0). */
private fun Html.nav(p: Portfolio) = block("<nav aria-label=\"Chapters\">", "</nav>") {
    list("ol", p.chapters.map { it.section } + PageSection.Practice) { section ->
        "<a href=\"#${section.anchor}\">${esc(section.title)}</a>"
    }
}

private fun Html.chapter(chapter: ChapterText, figures: Html.() -> Unit) =
    block("<section id=\"${chapter.section.anchor}\">", "</section>") {
        text("p", "Chapter ${chapter.section.number} · ${chapter.years}")
        h(2, chapter.title)
        chapter.story.forEach { text("p", it) }
        chapter.quote?.let { quote ->
            block("<blockquote>", "</blockquote>") {
                text("p", "“$quote”")
                if (chapter.quoteSource.isNotBlank()) text("footer", chapter.quoteSource)
            }
        }
        figures()
    }

private fun Html.projects(title: String, projects: List<Project>) {
    h(3, title)
    list("ul", projects) { project ->
        val name = link(project.name, project.url)
        "$name (${esc(project.year)}): ${esc(project.summary)} <small>${esc(project.stack)}</small>"
    }
}

private fun Html.firstPr(m: Milestone) {
    h(3, "First merged PR")
    line("<p>${link(m.title, m.url)}: ${esc(m.body)}</p>")
}

private fun Html.phases(phases: List<Phase>) {
    h(3, "Two phases, one ecosystem")
    phases.forEach { phase ->
        h(4, "${phase.title} · ${phase.kind}")
        text("p", phase.dates)
        list("ul", phase.points) { esc(it) }
    }
}

private fun Html.apps(apps: List<ShippedApp>) {
    h(3, "Apps I've shipped")
    apps.forEach { app ->
        h(4, app.name)
        text("p", "${app.company} · ${app.role}")
        text("p", app.summary)
        text("p", listOfNotNull(app.platforms, app.years, app.status).joinToString(" · "))
        val stores = listOfNotNull(
            app.playStoreUrl?.let { link("Google Play", it) },
            app.appStoreUrl?.let { link("App Store", it) },
        )
        if (stores.isNotEmpty()) line("<p>${stores.joinToString(" · ")}</p>")
    }
}

private fun Html.perf(fig: PerfFigure) {
    h(3, fig.title)
    text("p", fig.intro)
    list("ul", fig.stats) { (value, label) -> "<strong>${esc(value)}</strong> ${esc(label)}" }
}

private fun Html.sdks(featured: Sdk, others: List<Sdk>, company: String) {
    h(3, "SDKs & libraries")
    h(4, featured.name)
    text("p", "Part ${featured.part} · built at $company")
    text("p", featured.summary)
    val facts = listOf("Targets" to featured.targets, "Rev" to featured.version, "Since" to featured.since)
        .filter { it.second.isNotBlank() }
    text("p", facts.joinToString(" · ") { (label, value) -> "$label $value" })
    featured.install?.let { line("<pre><code>${esc(it)}</code></pre>") }
    val links = listOfNotNull(
        featured.docsUrl?.let { link("Read the docs", it) },
        featured.caseStudyUrl?.let { link("Case study", it) },
    )
    if (links.isNotEmpty()) line("<p>${links.joinToString(" · ")}</p>")
    others.forEach { sdk ->
        h(4, sdk.name)
        line("<p>${esc(sdk.summary)} <small>${link(sdkMeta(sdk), sdk.docsUrl)}</small></p>")
    }
}

private fun sdkMeta(sdk: Sdk) = listOfNotNull(sdk.targets, sdk.version.takeIf { it.isNotBlank() }?.let { "Rev $it" })
    .joinToString(" · ")

private fun Html.ble(ble: BleShowcase) {
    h(3, ble.title)
    text("p", ble.intro)
    h(4, "The stack")
    list("ol", ble.layers) { layer -> esc("${layer.label}: ${layer.boxes.joinToString(" / ")}. ${layer.note}") }
    h(4, "One connection, start to finish")
    list("ol", ble.lifecycle) { (step, detail) -> esc("$step: $detail") }
    text("p", "At Ready, the command loop: ${ble.commandLoop}")
    text("p", "From any state, the way out: ${ble.failurePath}")
    h(4, "Installer: set up a charger")
    list("ol", ble.installerFlow) { esc(it) }
    h(4, "Customer: pair your charger")
    list("ol", ble.customerFlow) { esc(it) }
    h(4, "Notes on the design")
    ble.notes.forEach { note ->
        h(5, note.title)
        text("p", note.body)
    }
}

private fun Html.notes(writing: List<Entry>, openSource: List<Entry>, medium: Handle) {
    h(3, "Writing on Medium")
    list("ul", writing) { entry -> "${link(entry.title, entry.url)} · ${esc(entry.meta)}" }
    medium.url?.let { line("<p>${link("All posts on Medium", it)}</p>") }
    h(3, "Open source")
    list("ul", openSource) { entry -> "${link(entry.title, entry.url)} · ${esc(entry.meta)}" }
}

private fun Html.structure(fig: StructureFigure) {
    h(3, fig.title)
    text("p", fig.intro)
    h(4, fig.appTitle)
    list("ol", fig.appLayers) { layer -> esc("${layer.level}: ${layer.modules.joinToString(", ")}. ${layer.note}") }
    list("ul", fig.appRules) { esc(it) }
    h(4, fig.serverTitle)
    list("ul", fig.serverClients) { (client, route) -> esc("$client: $route") }
    text("p", "${fig.serverShell.first}: ${fig.serverShell.second}")
    list("ul", fig.serverFeatures) { feature ->
        val imports = if (feature.imports.isEmpty()) "" else " Imports ${feature.imports.joinToString(", ")}."
        esc("${feature.name}: ${feature.holds}.$imports ${if (feature.built) "Built" else "Planned"}.")
    }
    list("ul", fig.serverFoundations) { (module, holds) -> esc("$module: $holds") }
    list("ul", fig.serverRules) { esc(it) }
}

private fun Html.contact(profile: Profile) {
    h(3, "Need a layer built? Let's draw it up.")
    list("ul", listOfNotNull(
        "Email" to link(profile.email, "mailto:${profile.email}"),
        "GitHub" to link(profile.github.label, profile.github.url),
        "LinkedIn" to link(profile.linkedin.label, profile.linkedin.url),
        "Medium" to link(profile.medium.label, profile.medium.url),
        profile.resumeUrl?.let { "Résumé" to link("Download", it) },
        "Status" to esc(profile.availability),
    )) { (label, value) -> "$label: $value" }
}

private fun Html.practice(fig: PracticeFigure) =
    block("<section id=\"${PageSection.Practice.anchor}\">", "</section>") {
        text("p", "Appendix A")
        h(2, fig.title)
        text("p", fig.intro)
        list("ol", fig.questions) { esc(it) }
        fig.profiles.forEach { profile ->
            line("<h3>${link("${profile.site} · ${profile.handle}", profile.url)}</h3>")
            list("ul", profile.stats) { (value, label) -> "<strong>${esc(value)}</strong> ${esc(label)}" }
        }
    }

/** [text] as a link to [url], or as plain text when there is no url yet. */
private fun link(text: String, url: String?): String =
    if (url == null) esc(text) else "<a href=\"${esc(url)}\">${esc(text)}</a>"
