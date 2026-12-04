package com.devbot.potfolio.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.UriHandler
import com.devbot.potfolio.content.PageSection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Where a link goes: another site (or mailto:), or a section of this page. */
sealed interface LinkTarget {
    /** A null [href] is a placeholder: the link renders but does nothing. */
    data class Url(val href: String?) : LinkTarget
    data class Section(val section: PageSection) : LinkTarget
}

/** Opens links and scrolls to sections; sections report their position with [anchor]. */
@Stable
class PageNavigator(
    private val scroll: ScrollState,
    private val scope: CoroutineScope,
    private val uriHandler: UriHandler,
) {
    private val anchors = mutableMapOf<PageSection, Float>()

    internal fun register(section: PageSection, rootY: Float) {
        anchors[section] = rootY + scroll.value
    }

    fun open(target: LinkTarget) {
        when (target) {
            is LinkTarget.Url -> target.href?.let { runCatching { uriHandler.openUri(it) } }
            is LinkTarget.Section -> anchors[target.section]?.let { y ->
                scope.launch { scroll.animateScrollTo(y.roundToInt()) }
            }
        }
    }
}

val LocalNavigator = staticCompositionLocalOf<PageNavigator> { error("PageNavigator is missing") }

/** Marks this element as the start of [section] so the index can scroll to it. */
fun Modifier.anchor(section: PageSection): Modifier = composed {
    val navigator = LocalNavigator.current
    onGloballyPositioned { navigator.register(section, it.positionInRoot().y) }
}
