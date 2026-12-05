package com.devbot.potfolio.shared.ui.navigation

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.UriHandler
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Opens links and scrolls to sections and items. Each section and item marks itself with
 * [anchor]; where it is on the page is looked up only when a link to it is opened.
 */
@Stable
class PageNavigator(
    private val scroll: ScrollState,
    private val scope: CoroutineScope,
    private val uriHandler: UriHandler,
) {
    private val anchors = mutableMapOf<LinkTarget, AnchorNode>()

    /** The item a link has just scrolled to, for a moment, so it can mark itself; null otherwise. */
    var arrived by mutableStateOf<LinkTarget.Item?>(null)
        private set

    internal fun register(target: LinkTarget, node: AnchorNode) {
        anchors[target] = node
    }

    internal fun unregister(target: LinkTarget, node: AnchorNode) {
        if (anchors[target] === node) anchors.remove(target)
    }

    fun open(target: LinkTarget) {
        when (target) {
            is LinkTarget.Url -> target.href?.let { runCatching { uriHandler.openUri(it) } }
            is LinkTarget.Section, is LinkTarget.Item -> anchors[target]?.takeIf { it.isAttached }?.let { node ->
                val y = node.pageY(scroll.value)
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
