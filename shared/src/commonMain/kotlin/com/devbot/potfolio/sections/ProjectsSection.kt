package com.devbot.potfolio.sections

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.construction.construction
import com.devbot.potfolio.content.Creative
import com.devbot.potfolio.content.Project
import com.devbot.potfolio.motion.LocalRevealProgress
import com.devbot.potfolio.motion.Reveal
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalMetrics
import com.devbot.potfolio.theme.LocalType
import com.devbot.potfolio.ui.BlueprintSketch
import com.devbot.potfolio.ui.Grid
import com.devbot.potfolio.ui.LinkArea
import com.devbot.potfolio.ui.LinkTarget
import com.devbot.potfolio.ui.LocalNavigator
import com.devbot.potfolio.ui.anchor
import com.devbot.potfolio.ui.cardTarget
import com.devbot.potfolio.ui.SectionHeading
import com.devbot.potfolio.ui.SheetSection
import com.devbot.potfolio.ui.Txt
import com.devbot.potfolio.ui.VSpace
import com.devbot.potfolio.ui.hatched
import com.devbot.potfolio.ui.mangaTone
import org.jetbrains.compose.resources.painterResource

/** A figure of projects from one chapter: each project's creative, then its story. */
@Composable
fun ProjectsSection(projects: List<Project>, kicker: String, title: String) {
    val m = LocalMetrics.current
    val columns = when {
        m.isWide -> 3
        m.isCompact -> 1
        else -> 2
    }
    SheetSection {
        SectionHeading(kicker = kicker, title = title, titleStyle = LocalType.current.h2Small)
        VSpace(40.dp)
        Grid(
            items = projects,
            columns = columns,
            gap = 32.dp,
            modifier = Modifier.fillMaxWidth().construction("LazyVerticalGrid(GridCells.Adaptive(320.dp))"),
        ) { project ->
            Reveal(Modifier.fillMaxWidth(), delayMillis = 70 * projects.indexOf(project)) { ProjectCard(project) }
        }
    }
}

@Composable
private fun ProjectCard(project: Project) {
    val type = LocalType.current
    // Fig. 0 links here; the name lights up for a moment when it does.
    val arrived = LocalNavigator.current.arrived == project.cardTarget
    LinkArea(LinkTarget.Url(project.url), Modifier.fillMaxWidth().anchor(project.cardTarget)) { hovered ->
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Thumbnail(project)
            Txt("${project.code} · ${project.year}", type.monoSmall, color = if (project.isThisSite) Drafting.Redline else Drafting.InkMuted)
            Txt(project.name, type.title, color = if (hovered || arrived) Drafting.Redline else Drafting.Ink)
            Txt(project.summary, type.body, color = Drafting.InkMuted)
            Txt(project.stack + if (project.url != null) " ↗" else "", type.mono)
        }
    }
}

/**
 * The project's creative (its screens, captured on an emulator, on a drawing sheet), or its
 * blueprint drawing when there isn't one, or a type specimen for this site.
 */
@Composable
private fun Thumbnail(project: Project) {
    val type = LocalType.current
    // A manga panel inks its frames heavier.
    val frame = Modifier.fillMaxWidth().aspectRatio(4f / 3f).border(if (Drafting.isManga) 2.dp else 1.dp, Drafting.Ink)
    val sketch = project.sketch
    val creative = project.creative
    when {
        creative != null -> Box(frame) {
            CreativeImage(creative, project.name, Modifier.fillMaxSize().mangaTone())
        }
        project.isThisSite -> Box(frame.background(Drafting.Ink), contentAlignment = Alignment.Center) {
            Box(Modifier.border(1.dp, Drafting.RedlineSoft).padding(horizontal = 14.dp, vertical = 4.dp)) {
                Txt("Aa", type.h2.copy(fontSize = 48.sp), color = Drafting.Paper)
            }
        }
        sketch != null -> Box(frame) {
            BlueprintSketch(sketch, Modifier.fillMaxSize())
        }
        else -> Box(frame.hatched(), contentAlignment = Alignment.Center) {
            Box(Modifier.background(Drafting.Paper).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Txt(project.name, type.mono, color = Drafting.InkMuted)
            }
        }
    }
}

/**
 * The creative in the page's palette. Nothing loads with the page: both images are fetched once
 * the card starts to come into view, and both stay loaded, so switching theme never waits.
 */
@Composable
private fun CreativeImage(creative: Creative, name: String, modifier: Modifier) {
    val reveal = LocalRevealProgress.current
    val inView by remember { derivedStateOf { reveal() > 0f } }
    if (!inView) return
    val light = painterResource(creative.light)
    val dark = painterResource(creative.dark)
    Image(
        painter = if (Drafting.current.isDark) dark else light,
        contentDescription = "$name: screens from the app running on an Android emulator",
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}
