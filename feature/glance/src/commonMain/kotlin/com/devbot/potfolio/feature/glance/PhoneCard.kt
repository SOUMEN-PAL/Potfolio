package com.devbot.potfolio.feature.glance

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.Project
import com.devbot.potfolio.core.model.Screen
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.motion.LocalReducedMotion
import com.devbot.potfolio.shared.motion.LocalRevealProgress
import com.devbot.potfolio.shared.ui.navigation.LocalNavigator
import com.devbot.potfolio.shared.ui.navigation.cardTarget
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

/**
 * One project: a small phone showing its main screen (or a server, for a backend) with its name
 * underneath. It lifts and turns redline under the pointer, and scrolls to the project's card
 * (its full creative) when clicked.
 */
@Composable
internal fun PhoneCard(project: Project, index: Int, cols: YearColumns, modifier: Modifier) {
    val type = LocalType.current
    val navigator = LocalNavigator.current
    val reveal = LocalRevealProgress.current
    val reduced = LocalReducedMotion.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    // Read only inside graphicsLayer, so the lift animates without recomposing.
    val lift = animateFloatAsState(if (hovered && !reduced) 1f else 0f, tween(220), label = "lift")
    val screen = project.screen
    val shape = if (screen != null) RoundedCornerShape(cols.phoneW * 0.17f) else RoundedCornerShape(4.dp)
    Column(
        modifier
            .width(cols.unit)
            .graphicsLayer {
                // Each phone arrives a beat after the one before it.
                val shown = ((reveal() - 0.05f - index * PhoneStagger) / 0.3f).coerceIn(0f, 1f)
                alpha = shown
                translationY = (1f - shown) * 12.dp.toPx()
            }
            .hoverable(source)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(source, indication = null, role = Role.Button) { navigator.open(project.cardTarget) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(cols.nameGap),
    ) {
        Box(
            Modifier
                .size(cols.phoneW, cols.phoneH)
                .graphicsLayer { translationY = -lift.value * 6.dp.toPx() }
                .background(Drafting.Paper, shape)
                .border(if (hovered) 2.dp else 1.5.dp, if (hovered) Drafting.Redline else Drafting.Ink, shape)
                .padding(Bezel),
        ) {
            if (screen != null) {
                ScreenImage(screen, project.name, index, Modifier.fillMaxSize().clip(RoundedCornerShape(cols.phoneW * 0.13f)))
            } else {
                ServerGlyph(Modifier.fillMaxSize())
            }
        }
        BasicText(
            text = project.name.uppercase(),
            modifier = Modifier.fillMaxWidth().height(cols.nameH),
            style = type.annotation.copy(
                color = if (hovered) Drafting.Redline else Drafting.InkMuted,
                textAlign = TextAlign.Center,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The screen for the page's palette. Decoding all of them at once cost the figure a dropped frame
 * as it came into view, so each phone loads its screen just as it starts to fade in (they arrive one
 * after another), and the other palette's a moment later, one phone at a time, so switching theme
 * still never waits.
 */
@Composable
private fun ScreenImage(screen: Screen, name: String, index: Int, modifier: Modifier) {
    val reveal = LocalRevealProgress.current
    // Checked on every frame of the reveal; computedStateOf re-checks without derivedStateOf's caching cost.
    val inView by remember(index) { computedStateOf { reveal() > index * PhoneStagger } }
    if (!inView) return
    var bothPalettes by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(OtherPaletteDelayMs + index * OtherPaletteStepMs)
        bothPalettes = true
    }
    val dark = Drafting.current.isDark
    val shown = painterResource(if (dark) screen.dark else screen.light)
    // Loaded, not drawn: it's ready in the resource cache for when the theme switches.
    if (bothPalettes) painterResource(if (dark) screen.light else screen.dark)
    Image(
        painter = shown,
        contentDescription = "$name, its main screen",
        modifier = modifier,
        contentScale = ContentScale.Crop,
    )
}

/** How far into the figure's reveal each phone starts after the one before it. */
private const val PhoneStagger = 0.03f

/** When the other palette's screens start loading, and the gap between one phone's and the next. */
private const val OtherPaletteDelayMs = 1500L
private const val OtherPaletteStepMs = 120L
