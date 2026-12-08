package com.devbot.potfolio.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.content.ChapterText
import com.devbot.potfolio.content.Milestone
import com.devbot.potfolio.motion.LocalViewport
import com.devbot.potfolio.motion.Reveal
import com.devbot.potfolio.theme.LocalMetrics
import com.devbot.potfolio.theme.LocalPalette
import com.devbot.potfolio.theme.LocalType
import com.devbot.potfolio.ui.Kicker
import com.devbot.potfolio.ui.Label
import com.devbot.potfolio.ui.LinkTarget
import com.devbot.potfolio.ui.SectionHeading
import com.devbot.potfolio.ui.SheetSection
import com.devbot.potfolio.ui.Split
import com.devbot.potfolio.ui.Stamp
import com.devbot.potfolio.ui.TextLink
import com.devbot.potfolio.ui.Txt
import com.devbot.potfolio.ui.VSpace
import com.devbot.potfolio.ui.anchor
import com.devbot.potfolio.ui.bottomRule
import com.devbot.potfolio.ui.focusLines
import com.devbot.potfolio.ui.dryBrush
import com.devbot.potfolio.ui.mangaPanel
import com.devbot.potfolio.ui.panelFrame
import com.devbot.potfolio.ui.SpeechBubble
import androidx.compose.foundation.layout.height

/**
 * One chapter of the story: its opening words and pull quote, then the figures that belong to it.
 * Each chapter is its own layer, so anything animating inside it redraws only this chapter.
 */
@Composable
fun Chapter(text: ChapterText, figures: @Composable ColumnScope.() -> Unit = {}) {
    val m = LocalMetrics.current
    val palette = LocalPalette.current
    Box(Modifier.fillMaxWidth().anchor(text.section).graphicsLayer()) {
        // The manga page has gutters between its panels, where a spine would only show in pieces.
        if (!m.isCompact && !palette.isManga) StorySpine(m.sectionPaddingH / 2, Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth()) {
            ChapterOpening(text)
            figures()
        }
    }
}

@Composable
private fun ChapterOpening(text: ChapterText) {
    val type = LocalType.current
    val m = LocalMetrics.current
    val palette = LocalPalette.current
    val frame = if (palette.isManga) Modifier.panelFrame(m, slant = m.panelSlant) else Modifier.bottomRule(palette.ink)
    Column(
        Modifier
            .fillMaxWidth()
            .then(frame)
            .padding(horizontal = m.sectionPaddingH, vertical = m.sectionPaddingV),
    ) {
        Reveal(Modifier.fillMaxWidth()) {
            Split(stacked = !m.isWide, gap = 56.dp, stackedGap = 12.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.share(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Kicker("Chapter ${text.section.number} · ${text.years}")
                    if (palette.isManga) {
                        ChapterSplash(text.section.number)
                    } else {
                        // The big sheet numeral: a solid, opaque tint mixed from paper and ink, so the grid
                        // never shows through it — a touch stronger on dark paper, where a faint tint disappears.
                        Txt(
                            text.section.number.toString().padStart(2, '0'),
                            type.display.copy(
                                fontSize = if (m.isCompact) 72.sp else 132.sp,
                                color = lerp(palette.paper, palette.ink, if (palette.isDark) 0.24f else 0.12f),
                            ),
                        )
                    }
                }
                Column(Modifier.share(2.4f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Txt(text.title, type.h2, Modifier.dryBrush().semantics { heading() })
                    text.story.forEachIndexed { i, paragraph ->
                        Txt(
                            paragraph,
                            if (i == 0) type.lead else type.bodyLarge,
                            Modifier.widthIn(max = 780.dp),
                            color = if (i == 0) palette.ink else palette.inkMuted,
                        )
                    }
                    text.quote?.let { PullQuote(it, text.quoteSource) }
                }
            }
        }
    }
}

/**
 * The manga chapter's number: lettered huge in solid ink inside its own small panel, with focus
 * lines rushing in at it, as a chapter's title page announces itself.
 */
@Composable
private fun ChapterSplash(number: Int) {
    val type = LocalType.current
    val m = LocalMetrics.current
    Box(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .widthIn(max = 360.dp)
            .height(if (m.isCompact) 130.dp else 200.dp)
            .mangaPanel(border = 2.dp)
            .focusLines(count = 140, clear = 0.5f, seed = number * 31),
        contentAlignment = Alignment.Center,
    ) {
        Txt(
            number.toString().padStart(2, '0'),
            type.display.copy(fontSize = if (m.isCompact) 76.sp else 128.sp),
            Modifier.dryBrush(),
        )
    }
}

/** A line from one of the posts, set large with an oversized redline quotation mark. A speech bubble on the manga page. */
@Composable
private fun PullQuote(quote: String, source: String) {
    val type = LocalType.current
    val palette = LocalPalette.current
    if (palette.isManga) {
        Column(Modifier.padding(top = 16.dp).widthIn(max = 780.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SpeechBubble {
                // Set in the mincho, as a line of dialogue is set in a manga.
                Txt(quote, type.title.copy(fontSize = type.lead.fontSize, lineHeight = 1.45.em), color = palette.ink)
            }
            if (source.isNotBlank()) Label(source, Modifier.padding(start = 8.dp))
        }
        return
    }
    Row(Modifier.padding(top = 12.dp).widthIn(max = 780.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Txt("“", type.display.copy(fontSize = 72.sp, lineHeight = 0.9.em), color = palette.redline)
        Column(Modifier.weight(1f).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Txt(quote, type.lead.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em), color = palette.ink)
            if (source.isNotBlank()) Label(source)
        }
    }
}

/** A single moment with a rubber stamp beside it — the first merged pull request. */
@Composable
fun MilestoneSection(milestone: Milestone, kicker: String) {
    val type = LocalType.current
    val m = LocalMetrics.current
    val palette = LocalPalette.current
    SheetSection {
        SectionHeading(kicker = kicker, title = milestone.title, titleStyle = type.h2Small)
        VSpace(28.dp)
        Split(stacked = m.isCompact, gap = 48.dp, stackedGap = 28.dp, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.share(2f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Txt(milestone.body, type.bodyLarge, color = palette.inkMuted)
                TextLink("View the pull request ↗", LinkTarget.Url(milestone.url), type.link, underline = true)
            }
            Box(Modifier.share(1f).padding(16.dp), contentAlignment = Alignment.Center) {
                Stamp(milestone.stamp, milestone.stampDetail, rotation = -9f)
            }
        }
    }
}

/**
 * The story's spine: a line down the left margin of each chapter that fills with redline
 * as the reader scrolls through it, with a node where the chapter opens.
 *
 * It sits in its own layer and only redraws when its fill changes, so scrolling past finished
 * or unread chapters costs nothing.
 */
@Composable
private fun StorySpine(x: Dp, modifier: Modifier) {
    val viewport = LocalViewport.current
    val palette = LocalPalette.current
    var filled by remember { mutableFloatStateOf(0f) }
    Spacer(
        modifier
            .onGloballyPositioned {
                // How far the middle of the screen has travelled into this chapter.
                val f = (viewport.heightPx * 0.55f - it.positionInRoot().y).coerceIn(0f, it.size.height.toFloat())
                if (f != filled) filled = f
            }
            .graphicsLayer()
            .drawWithCache {
                val cx = x.toPx()
                val s = 1.dp.toPx()
                val nodeY = 96.dp.toPx()
                val r = 6.dp.toPx()
                val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                onDrawBehind {
                    drawLine(palette.hairline, Offset(cx, 0f), Offset(cx, size.height), s, pathEffect = dash)
                    if (filled > 0f) drawLine(palette.redline, Offset(cx, 0f), Offset(cx, filled), 2.dp.toPx())
                    if (filled >= nodeY) {
                        drawCircle(palette.redline, r, Offset(cx, nodeY))
                    } else {
                        drawCircle(palette.paper, r, Offset(cx, nodeY))
                        drawCircle(palette.ink, r, Offset(cx, nodeY), style = Stroke(s))
                    }
                }
            },
    )
}
