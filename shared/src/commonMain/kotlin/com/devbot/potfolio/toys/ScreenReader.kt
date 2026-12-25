package com.devbot.potfolio.toys

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * Tells screen readers what Compose has no words for: how deep a heading is, which part of the page is the main one, and
 * what belongs together as a list or a choice. The three are test tags: the column of all [chapters], the [opening] in it,
 * whose first heading is the page's, and the nav's [links]. Without it the page is read out as Compose has it.
 */
@Composable
internal fun ForScreenReaders(chapters: String, opening: String, links: String) {
    LaunchedEffect(chapters, opening, links) {
        // As in ReadLast, the elements come a little after the page itself.
        repeat(100) {
            if (correctElements(chapters, opening, links)) return@LaunchedEffect
            delay(200.milliseconds)
        }
    }
}

/** Corrects the elements for screen readers from now on. False while there are none yet. */
internal expect fun correctElements(chapters: String, opening: String, links: String): Boolean
