package com.devbot.potfolio.toys

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import com.devbot.potfolio.content.ToySection
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest

/**
 * How the chapters come onto the page. All in one frame took over a second on a slow computer, so the first frame has the
 * opening alone, and the others join it one after another.
 *
 * With [atTop], the visitor is to see the opening first. It doesn't wait for the others then: they join while it is looked at, in
 * three steps each, so that no frame of the 3D has to wait long: a chapter is composed, laid out, and drawn. Otherwise
 * they are all there before the page can be seen, a whole one in each frame.
 */
@Stable
internal class Joining(val atTop: Boolean) {
    private class Part(there: Boolean) {
        var laidOut by mutableStateOf(there)
        var drawn by mutableStateOf(there)
    }

    private val parts = ToySection.entries.map { Part(there = it == ToySection.Top) }

    /** So many are on the page, or about to be, from the first one on. */
    var chapters by mutableIntStateOf(1)
        private set

    /** Somebody goes by keys or by the menu, and may want any chapter next. */
    private var hurried by mutableStateOf(false)

    /** Every chapter is composed, laid out and drawn. */
    val done: Boolean get() = chapters == parts.size && parts.last().drawn

    fun isLaidOut(section: ToySection): Boolean = parts[section.ordinal].laidOut

    fun isDrawn(section: ToySection): Boolean = parts[section.ordinal].drawn

    /** The next chapter, all of it. */
    fun chapter() {
        do step() while (!parts[chapters - 1].drawn)
    }

    /** The next step. */
    fun step() {
        val last = parts[chapters - 1]
        when {
            !last.laidOut -> last.laidOut = true
            !last.drawn -> last.drawn = true
            chapters < parts.size -> chapters++
        }
    }

    /** All that is missing, in the next frame. */
    fun finish() {
        while (!done) step()
    }

    /** From now on nothing waits for a quiet moment. */
    fun hurry() {
        hurried = true
    }

    /**
     * Waits until the page has stood still for so many [millis]. It is [at] so many pixels, or at null when it soon comes to the
     * end of what is there: then there is no waiting, nor when somebody is in a hurry.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun rest(at: () -> Int?, millis: (Int) -> Long) {
        snapshotFlow { if (hurried) null else at() }.mapLatest { if (it != null) delay(millis(it)) }.first()
    }

    /** The last step was the end of a chapter. */
    val between: Boolean get() = parts[chapters - 1].drawn
}

/**
 * Keeps a chapter that is still [joining] from being laid out and drawn until it is its turn. Its place is as high as the
 * [lap] that it lies over the one before, so the page keeps its length.
 */
internal fun Modifier.joins(joining: Joining, section: ToySection, lap: Dp): Modifier = this
    .layout { measurable, constraints ->
        if (!joining.isLaidOut(section)) return@layout layout(constraints.maxWidth, lap.roundToPx()) { }
        val chapter = measurable.measure(constraints)
        layout(chapter.width, chapter.height) { chapter.place(0, 0) }
    }
    .drawWithContent { if (joining.isDrawn(section)) drawContent() }
