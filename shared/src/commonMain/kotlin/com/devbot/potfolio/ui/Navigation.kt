package com.devbot.potfolio.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.content.Project
import com.devbot.potfolio.content.ShippedApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Where a link goes: another site (or mailto:), a section of this page, or one item on it. */
sealed interface LinkTarget {
    /** A null [href] is a placeholder: the link renders but does nothing. */
    data class Url(val href: String?) : LinkTarget
    data class Section(val section: PageSection) : LinkTarget

    /** One thing on this page, such as a project's card, marked with [anchor]. */
    data class Item(val id: String) : LinkTarget
}

/** Fig. 0, the page's index. */
val IndexTarget = LinkTarget.Item("index")

/** A project's card, where its creative is. */
val Project.cardTarget: LinkTarget.Item get() = LinkTarget.Item("project ${code}")

/** A shipped app's entry in "Apps I've shipped". */
val ShippedApp.entryTarget: LinkTarget.Item get() = LinkTarget.Item("app ${code}")

/** Opens links and scrolls to sections and items; they report their position with [anchor]. */
@Stable
class PageNavigator(
    private val scroll: ScrollState,
    private val scope: CoroutineScope,
    private val uriHandler: UriHandler,
) {
    private val anchors = mutableMapOf<LinkTarget, Float>()

    /** The item a link has just scrolled to, for a moment, so it can mark itself; null otherwise. */
    var arrived by mutableStateOf<LinkTarget.Item?>(null)
        private set

    internal fun register(target: LinkTarget, rootY: Float) {
        anchors[target] = rootY + scroll.value
    }

    fun open(target: LinkTarget) {
        when (target) {
            is LinkTarget.Url -> target.href?.let { runCatching { uriHandler.openUri(it) } }
            is LinkTarget.Section, is LinkTarget.Item -> anchors[target]?.let { y ->
                scope.launch {
                    scroll.animateScrollTo(y.roundToInt().coerceAtLeast(0))
                    if (target is LinkTarget.Item) {
                        arrived = target
                        delay(1600)
                        if (arrived == target) arrived = null
                    }
                }
            }
        }
    }
}

val LocalNavigator = staticCompositionLocalOf<PageNavigator> { error("PageNavigator is missing") }

/** Marks this element as the start of [section] so the index can scroll to it. */
fun Modifier.anchor(section: PageSection): Modifier = anchorAt(LinkTarget.Section(section), 0.dp)

/**
 * Marks this element as [item]. A link to it stops [margin] above it, so it doesn't sit flush
 * against the top of the window.
 */
fun Modifier.anchor(item: LinkTarget.Item, margin: Dp = 32.dp): Modifier = anchorAt(item, margin)

private fun Modifier.anchorAt(target: LinkTarget, margin: Dp): Modifier = composed {
    val navigator = LocalNavigator.current
    val marginPx = with(LocalDensity.current) { margin.toPx() }
    onGloballyPositioned { navigator.register(target, it.positionInRoot().y - marginPx) }
}
