package com.devbot.potfolio.feature.glance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.devbot.potfolio.core.model.PageSection
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.motion.LocalRevealProgress
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.navigation.LinkTarget
import com.devbot.potfolio.shared.ui.navigation.LocalNavigator

/**
 * A chapter's numbered marker on the year band. Under the pointer it fills with redline and shows
 * the chapter's name beside it; clicked, it scrolls to the chapter.
 */
@Composable
internal fun ChapterMarker(section: PageSection, nameOnLeft: Boolean, modifier: Modifier) {
    val type = LocalType.current
    val navigator = LocalNavigator.current
    val reveal = LocalRevealProgress.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Box(
        modifier
            .zIndex(if (hovered) 1f else 0f)
            .size(MarkerSize)
            .graphicsLayer { alpha = ((reveal() - 0.2f) / 0.4f).coerceIn(0f, 1f) }
            .hoverable(source)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(source, indication = null, role = Role.Button) { navigator.open(LinkTarget.Section(section)) }
            .semantics { contentDescription = "Chapter ${section.number}: ${section.title}" }
            .background(if (hovered) Drafting.Redline else Drafting.Paper, CircleShape)
            .border(1.5.dp, Drafting.Redline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Txt("${section.number}", type.monoSmall, color = if (hovered) Drafting.Paper else Drafting.Redline, softWrap = false)
        if (hovered) MarkerName(section, nameOnLeft)
    }
}

/**
 * The chapter's name in a tag beside its marker. It takes no space of its own, so showing it
 * never moves anything; it is placed from the marker's centre, to the right or the left.
 */
@Composable
private fun MarkerName(section: PageSection, onLeft: Boolean) {
    val type = LocalType.current
    Box(
        Modifier
            .layout { measurable, _ ->
                val tag = measurable.measure(Constraints())
                val reach = (MarkerSize / 2 + 6.dp).roundToPx()
                layout(0, 0) {
                    tag.place(x = if (onLeft) -reach - tag.width else reach, y = -tag.height / 2)
                }
            }
            .background(Drafting.Paper)
            .border(1.dp, Drafting.Redline)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Txt("${section.number} · ${section.title}".uppercase(), type.annotation, softWrap = false)
    }
}
