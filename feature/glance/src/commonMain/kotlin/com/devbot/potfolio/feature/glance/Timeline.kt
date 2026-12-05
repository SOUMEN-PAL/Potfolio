package com.devbot.potfolio.feature.glance

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import com.devbot.potfolio.core.model.GlanceFigure
import com.devbot.potfolio.core.model.Moment
import com.devbot.potfolio.core.model.PageSection
import com.devbot.potfolio.core.model.timelinePoint
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.motion.LocalRevealProgress
import com.devbot.potfolio.shared.ui.LinkArea
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.navigation.LinkTarget
import com.devbot.potfolio.shared.ui.navigation.LocalNavigator

/** Half a milestone diamond's width. */
private val DiamondR = 5.dp

/** One line of label text: the height of a "built" tag over the job's bar. */
internal val BuiltTagH = 18.dp

/**
 * The parts of the block under the phones that link into the page: each milestone to its chapter,
 * the company and its bars to the job's chapter, what I built to where it's told, and the posts to
 * the writing. Each is a word, or an invisible area over a drawn shape, pinned to the drawing and
 * turning redline under the pointer. The job and the posts are composables of their own, so
 * hovering one recomposes only that link.
 */
@Composable
internal fun WhatHappened(fig: GlanceFigure, stints: List<Pair<Float, Float>>, posts: Map<Float, Int>, cols: YearColumns) {
    val reveal = LocalRevealProgress.current
    // These fade in with the rest of the block, after the years.
    val fade = remember(reveal) { Modifier.graphicsLayer { alpha = ((reveal() - 0.45f) / 0.45f).coerceIn(0f, 1f) } }
    fig.milestones.forEach { moment ->
        val t = timelinePoint(moment.date) ?: return@forEach
        Milestone(moment, Modifier.pin(cols.x(t) - DiamondR, cols.milestoneY, ay = 0.5f).then(fade))
    }
    if (stints.isNotEmpty()) Job(fig, stints, cols, fade)
    if (posts.isNotEmpty()) Posts(fig.postsChapter, posts, cols, fade)
}

/** The company and its bars, one link to the job's chapter, and what I built in each stint. */
@Composable
private fun Job(fig: GlanceFigure, stints: List<Pair<Float, Float>>, cols: YearColumns, fade: Modifier) {
    val type = LocalType.current
    val navigator = LocalNavigator.current
    val job = remember { MutableInteractionSource() }
    val hovered by job.collectIsHoveredAsState()
    val company = LinkTarget.Section(fig.companyChapter)
    val start = cols.x(stints.first().first)
    val end = cols.x(stints.last().second)
    Txt(
        fig.company.uppercase(),
        type.label,
        Modifier.pin(start - 10.dp, cols.barTop + cols.barH / 2, ax = 1f, ay = 0.5f).then(fade).jump(company, job, navigator),
        color = if (hovered) Drafting.Redline else Drafting.Ink,
        softWrap = false,
    )
    // The bars are drawn; this is the part of the link that sits over them.
    Spacer(
        Modifier
            .pin(start, cols.barTop)
            .size(end - start, cols.barH)
            .jump(company, job, navigator)
            .then(if (hovered) Modifier.border(2.dp, Drafting.Redline) else Modifier),
    )
    fig.stints.forEachIndexed { i, stint ->
        val (from, to) = stints[i]
        LinkArea(
            LinkTarget.Section(stint.builtChapter),
            Modifier.pin((cols.x(from) + cols.x(to)) / 2, cols.builtTop, ax = 0.5f).then(fade),
        ) { builtHovered ->
            Txt(
                stint.built.uppercase(),
                type.label,
                Modifier.height(BuiltTagH),
                color = if (builtHovered) Drafting.Redline else Drafting.Ink,
                softWrap = false,
            )
        }
    }
}

/** The posts: an area over their drawn dots and the count beside them, one link to the writing. */
@Composable
private fun Posts(chapter: PageSection, posts: Map<Float, Int>, cols: YearColumns, fade: Modifier) {
    val type = LocalType.current
    val navigator = LocalNavigator.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val target = LinkTarget.Section(chapter)
    val first = cols.x(posts.keys.min())
    val last = cols.x(posts.keys.max())
    val top = cols.postsBase - 10.dp * (posts.values.max() - 1) - 6.dp
    Spacer(Modifier.pin(first - 6.dp, top).size(last - first + 12.dp, cols.postsBase + 6.dp - top).jump(target, source, navigator))
    Txt(
        "${posts.values.sum()} posts".uppercase(),
        type.label,
        Modifier.pin(last + 12.dp, cols.postsBase, ay = 0.5f).then(fade).jump(target, source, navigator),
        color = if (hovered) Drafting.Redline else Drafting.InkMuted,
        softWrap = false,
    )
}

/** A milestone: a redline diamond at its month and its name beside it, linking to its chapter. */
@Composable
private fun Milestone(moment: Moment, modifier: Modifier) {
    val type = LocalType.current
    LinkArea(LinkTarget.Section(moment.chapter), modifier) { hovered ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Spacer(
                Modifier.size(DiamondR * 2).drawWithCache {
                    val r = size.width / 2
                    val diamond = Path().apply {
                        moveTo(r, 0f); lineTo(2 * r, r); lineTo(r, 2 * r); lineTo(0f, r); close()
                    }
                    onDrawBehind { drawPath(diamond, Drafting.Redline) }
                },
            )
            Txt(moment.label.uppercase(), type.label, color = if (hovered) Drafting.Redline else Drafting.Ink, softWrap = false)
        }
    }
}
