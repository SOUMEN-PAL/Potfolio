package com.devbot.potfolio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.construction.ConstructionLines
import com.devbot.potfolio.construction.LocalConstructionLines
import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.sections.ContactSection
import com.devbot.potfolio.sections.FooterBlock
import com.devbot.potfolio.sections.GlanceSection
import com.devbot.potfolio.sections.IndexNav
import com.devbot.potfolio.sections.NotesSection
import com.devbot.potfolio.sections.ProjectsSection
import com.devbot.potfolio.sections.SdkSection
import com.devbot.potfolio.sections.StackSection
import com.devbot.potfolio.sections.StorySection
import com.devbot.potfolio.sections.StructureSection
import com.devbot.potfolio.sections.TitleBlock
import com.devbot.potfolio.sections.WorkSection
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalMetrics
import com.devbot.potfolio.theme.PortfolioTheme
import com.devbot.potfolio.ui.LocalNavigator
import com.devbot.potfolio.ui.PageNavigator
import com.devbot.potfolio.ui.Layer
import com.devbot.potfolio.ui.ScrollingGridPaper
import com.devbot.potfolio.ui.gridPaper
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import com.devbot.potfolio.motion.CursorReadout
import com.devbot.potfolio.motion.LocalReducedMotion
import com.devbot.potfolio.motion.LocalViewport
import com.devbot.potfolio.motion.PointerTracker
import com.devbot.potfolio.motion.ScrollProgressBar
import com.devbot.potfolio.motion.Viewport
import com.devbot.potfolio.motion.trackPointer
import com.devbot.potfolio.platform.hideHtmlLoader
import com.devbot.potfolio.platform.prefersReducedMotion
import com.devbot.potfolio.sections.BleSection
import com.devbot.potfolio.ui.registrationMarks
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.platform.loadThemePreference
import com.devbot.potfolio.sections.Chapter
import com.devbot.potfolio.sections.MilestoneSection
import com.devbot.potfolio.sections.PerfSection
import com.devbot.potfolio.sections.PhasesSection
import com.devbot.potfolio.sections.PracticeSection
import com.devbot.potfolio.theme.Palette
import androidx.compose.ui.graphics.rememberGraphicsLayer
import com.devbot.potfolio.motion.LocalThemeMorph
import com.devbot.potfolio.motion.ThemeMorph
import com.devbot.potfolio.motion.ThemeMorphOverlay
import com.devbot.potfolio.motion.ShaderWarmUp
import com.devbot.potfolio.motion.recordInto
import com.devbot.potfolio.ui.BackToTop
import com.devbot.potfolio.ui.PanelOnManga
import com.devbot.potfolio.ui.ResumeButton
import com.devbot.potfolio.ui.ResumeViewer
import com.devbot.potfolio.ui.ScrollingScreentone
import com.devbot.potfolio.ui.trimMarks
import com.devbot.potfolio.platform.loadLookPreference
import com.devbot.potfolio.theme.Look

/** True once the bundled fonts have loaded, so the page never flashes in the fallback font. */
@Composable
internal expect fun rememberFontsReady(): Boolean

@Composable
@Preview
fun App(portfolio: Portfolio = Me) {
    // Light unless the visitor has picked dark with the switch; the system's setting doesn't count.
    // Likewise the drawing sheet unless they have switched the page to manga.
    remember {
        val look = if (loadLookPreference() == "manga") Look.Manga else Look.Drafted
        Drafting.current = Palette.of(look, dark = loadThemePreference() == "dark")
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Drafting.Paper)) {
        val fontsReady = rememberFontsReady()
        // The HTML loading sheet in index.html stays on top until the real fonts are in.
        LaunchedEffect(fontsReady) { if (fontsReady) hideHtmlLoader() }
        if (fontsReady) {
            val density = LocalDensity.current
            val viewport = remember { Viewport(0f) }
            viewport.heightPx = with(density) { maxHeight.toPx() }
            val reducedMotion = remember { prefersReducedMotion() }
            PortfolioTheme(widthDp = maxWidth.value) {
                CompositionLocalProvider(LocalViewport provides viewport, LocalReducedMotion provides reducedMotion) {
                    PortfolioPage(portfolio)
                }
            }
        } else {
            Loading()
        }
    }
}

@Composable
private fun PortfolioPage(portfolio: Portfolio) {
    val metrics = LocalMetrics.current
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val navigator = remember(scroll, scope, uriHandler) { PageNavigator(scroll, scope, uriHandler) }
    val lines = remember { ConstructionLines(on = true) }
    val manga = Drafting.isManga
    val pointer = remember { PointerTracker() }
    var resumeOpen by remember { mutableStateOf(false) }
    // The page renders through this layer so the theme switch can snapshot it for the morph.
    val pageLayer = rememberGraphicsLayer()
    val reducedMotion = LocalReducedMotion.current
    val morph = remember(scope, pageLayer, reducedMotion) { ThemeMorph(scope, pageLayer, reducedMotion) { scroll.value } }
    // A crosshair cursor while the construction lines are showing, like a CAD view.
    val cursor = if (lines.visible && !metrics.isCompact) PointerIcon.Crosshair else PointerIcon.Default
    // The first frame composes only the top of the sheet, the part a visitor sees first; the
    // other blocks join one per frame after it. Composing the whole page in that first frame
    // took about 0.6 s on a throttled phone: one long task that held up the first paint and any
    // input. Links to a block that isn't there yet do nothing, and it is there within a second.
    var blocks by remember { mutableIntStateOf(FirstFrameBlocks) }
    LaunchedEffect(Unit) {
        while (blocks < PageBlocks) {
            withFrameNanos { }
            blocks++
        }
    }

    CompositionLocalProvider(
        LocalNavigator provides navigator,
        LocalConstructionLines provides lines,
        LocalThemeMorph provides morph,
    ) {
        Box(Modifier.fillMaxSize().trackPointer(pointer)) {
          Box(Modifier.fillMaxSize().recordInto(pageLayer, hidden = { morph.coversPage }).background(Drafting.Paper)) {
            // The paper grid (screentone on the manga page) sits behind the page in the window
            // and slides with the scroll.
            if (manga) ScrollingScreentone(scrollPx = { scroll.value }) else ScrollingGridPaper(scrollPx = { scroll.value })
            Column(
                Modifier
                    .fillMaxSize()
                    .pointerHoverIcon(cursor)
                    .verticalScroll(scroll)
                    // The manga page reaches one gutter further out than the drawing sheet, so its
                    // panels' outer edges land where the sheet's border was and nothing moves on the switch.
                    .padding(if (manga) metrics.pagePadding - metrics.gutter else metrics.pagePadding),
            ) {
                // The drawing sheet: a 2dp border around everything, on slightly lighter paper,
                // with registration marks in the margin when there is room for them. The manga
                // page has no border, since its panels are inked, and trim marks instead.
                val room = metrics.pagePadding >= 24.dp
                val sheet = when {
                    manga -> Modifier
                        .then(if (room) Modifier.trimMarks(inset = metrics.gutter) else Modifier)
                        .background(Drafting.Paper)
                        .padding(vertical = metrics.gutter / 2)
                    else -> Modifier
                        .then(if (room) Modifier.registrationMarks() else Modifier)
                        .border(2.dp, Drafting.Ink)
                        .background(Drafting.Paper.copy(alpha = 0.7f))
                }
                Column(
                    Modifier
                        .widthIn(max = if (manga) 1300.dp + metrics.gutter * 2 else 1300.dp)
                        .fillMaxWidth()
                        .align(Alignment.CenterHorizontally)
                        .then(sheet),
                ) {
                    // Every top-level block is its own layer (chapters make their own), so an animation
                    // or hover in one block redraws that block, not the whole sheet.
                    Layer {
                        PanelOnManga {
                            TitleBlock(portfolio.profile)
                            IndexNav()
                        }
                    }
                    Layer { StorySection(portfolio.profile, portfolio.principles) }
                    // FirstFrameBlocks ends here; each block below waits for its turn.
                    if (blocks > 2) Layer { GlanceSection(portfolio, kicker = "Fig. 0 · Index") }
                    if (blocks > 3) Chapter(portfolio.chapter(PageSection.HelloWorld)) {
                        ProjectsSection(portfolio.firstApps, kicker = "Fig. 1.1", title = "First apps")
                    }
                    if (blocks > 4) Chapter(portfolio.chapter(PageSection.Learning)) {
                        ProjectsSection(portfolio.learningProjects, kicker = "Fig. 2.1", title = "Learning by building")
                    }
                    if (blocks > 5) Chapter(portfolio.chapter(PageSection.FirstPr)) {
                        MilestoneSection(portfolio.firstPr, kicker = "Fig. 3.1 · First merged PR")
                    }
                    if (blocks > 6) Chapter(portfolio.chapter(PageSection.Zynetic)) {
                        PhasesSection(portfolio.zyneticPhases, kicker = "Fig. 4.1", title = "Two phases, one ecosystem")
                        WorkSection(portfolio.apps, kicker = "Fig. 4.2")
                        PerfSection(portfolio.perf, kicker = "Fig. 4.3")
                    }
                    if (blocks > 7) Chapter(portfolio.chapter(PageSection.UnderTheUi)) {
                        StackSection(portfolio, kicker = "Fig. 5.1")
                        SdkSection(portfolio.featuredSdk, portfolio.otherSdks, portfolio.profile, kicker = "Fig. 5.2 · Parts")
                        BleSection(portfolio.ble, kicker = "Fig. 5.3 · BLE")
                    }
                    if (blocks > 8) Chapter(portfolio.chapter(PageSection.WritingItDown)) {
                        NotesSection(portfolio.writing, portfolio.openSource, portfolio.profile.medium, kicker = "Fig. 6.1")
                    }
                    if (blocks > 9) Chapter(portfolio.chapter(PageSection.Now)) {
                        ProjectsSection(portfolio.nowProjects, kicker = "Fig. 7.1", title = "Building now")
                        StructureSection(portfolio.structure, kicker = "Fig. 7.2")
                        ContactSection(portfolio.profile, kicker = "Fig. 7.3 · Contact")
                    }
                    if (blocks > 10) Layer { PracticeSection(portfolio.practice, kicker = "Appendix A") }
                    if (blocks > 11) Layer { PanelOnManga { FooterBlock(portfolio.profile) } }
                }
            }
            ScrollProgressBar(scroll)
            // In the page's margin, clear of the sheet's edge when the margin is wide enough to hold them.
            Row(
                Modifier.align(Alignment.BottomEnd).padding(metrics.pagePadding + 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BackToTop(scroll)
                if (portfolio.profile.resumeUrl != null) ResumeButton(onClick = { resumeOpen = true })
            }
            if (!metrics.isCompact) CursorReadout(pointer, scroll)
          }
          ThemeMorphOverlay(morph)
          ShaderWarmUp()
        }
        portfolio.profile.resumeUrl?.let { url -> if (resumeOpen) ResumeViewer(url, onClose = { resumeOpen = false }) }
    }
}

/** The title block and the prologue: what the first frame composes. */
private const val FirstFrameBlocks = 2

/** Every top-level block of the sheet, the footer included. */
private const val PageBlocks = 12

/** Shown under the HTML loading sheet while the fonts arrive. */
@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize().gridPaper())
}
