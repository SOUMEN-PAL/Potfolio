package com.devbot.potfolio.stage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced

/** Knows where the page's headings are, so that what comes up over the page for a moment can keep off their words. */
@Stable
class Headings {
    private val places = mutableMapOf<String, LayoutCoordinates>()

    internal fun placed(text: String, at: LayoutCoordinates) {
        places[text] = at
    }

    /** How much of this [area] of the window, in pixels, one of them takes: from 0 to 1. */
    fun shareOf(area: Rect): Float = shareOf(area, places.values.filter { it.isAttached }.map { it.boundsInRoot() })
}

internal fun shareOf(area: Rect, headings: List<Rect>): Float =
    headings.filter { it.overlaps(area) }.maxOfOrNull { it.intersect(area).run { width * height } / (area.width * area.height) } ?: 0f

val LocalHeadings = staticCompositionLocalOf<Headings?> { null }

/** Put this on what shows a heading's [text]. */
@Composable
internal fun Modifier.knownHeading(text: String): Modifier {
    val headings = LocalHeadings.current ?: return this
    return onPlaced { headings.placed(text, it) }
}
