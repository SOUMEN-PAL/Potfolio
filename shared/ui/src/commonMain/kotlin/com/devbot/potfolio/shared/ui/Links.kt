package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.ui.navigation.LinkTarget
import com.devbot.potfolio.shared.ui.navigation.LocalNavigator

/** A link with no URL yet: shown as plain content, never as something clickable. */
val LinkTarget.isPlaceholder: Boolean get() = this is LinkTarget.Url && href == null

/**
 * A clickable region that opens [target]. [content] gets whether the pointer is over it,
 * so rows and cards can colour their title on hover. A placeholder target renders the
 * content as-is, with no pointer cursor and no hover.
 */
@Composable
fun LinkArea(
    target: LinkTarget,
    modifier: Modifier = Modifier,
    content: @Composable (hovered: Boolean) -> Unit,
) {
    if (target.isPlaceholder) {
        Box(modifier) { content(false) }
        return
    }
    val navigator = LocalNavigator.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Box(
        modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(source)
            .clickable(interactionSource = source, indication = null, role = Role.Button) { navigator.open(target) },
    ) {
        content(hovered)
    }
}

/** An inline text link: ink, turning redline on hover. Not drawn at all until it has a URL. */
@Composable
fun TextLink(
    text: String,
    target: LinkTarget,
    style: TextStyle,
    modifier: Modifier = Modifier,
    underline: Boolean = false,
) {
    if (target.isPlaceholder) return
    LinkArea(target, modifier) { hovered ->
        Txt(
            text = text,
            style = style.copy(
                color = if (hovered) Drafting.Redline else style.color,
                textDecoration = if (underline) TextDecoration.Underline else null,
            ),
        )
    }
}
