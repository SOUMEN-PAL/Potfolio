package com.devbot.potfolio.shared.ui.navigation

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.PageSection

/** Marks this element as the start of [section] so the index can scroll to it. */
fun Modifier.anchor(section: PageSection): Modifier = this then AnchorElement(LinkTarget.Section(section), 0.dp)

/**
 * Marks this element as [item]. A link to it stops [margin] above it, so it doesn't sit flush
 * against the top of the window.
 */
fun Modifier.anchor(item: LinkTarget.Item, margin: Dp = 32.dp): Modifier = this then AnchorElement(item, margin)

private data class AnchorElement(val target: LinkTarget, val margin: Dp) : ModifierNodeElement<AnchorNode>() {
    override fun create() = AnchorNode(target, margin)
    override fun update(node: AnchorNode) = node.update(target, margin)
}

/**
 * Registers its element with the page's navigator while it's on the page. It never tracks its
 * own position: scrolling costs it nothing, and [pageY] reads the position when a link is opened.
 */
internal class AnchorNode(private var target: LinkTarget, private var margin: Dp) :
    Modifier.Node(), CompositionLocalConsumerModifierNode {
    private var navigator: PageNavigator? = null

    override fun onAttach() {
        navigator = currentValueOf(LocalNavigator).also { it.register(target, this) }
    }

    override fun onDetach() {
        navigator?.unregister(target, this)
        navigator = null
    }

    fun update(target: LinkTarget, margin: Dp) {
        if (target != this.target) {
            navigator?.unregister(this.target, this)
            navigator?.register(target, this)
            this.target = target
        }
        this.margin = margin
    }

    /** Where to scroll the page, [scrolled] being how far it's scrolled now, to show this element. */
    fun pageY(scrolled: Int): Float =
        requireLayoutCoordinates().positionInRoot().y + scrolled - with(requireDensity()) { margin.toPx() }
}
