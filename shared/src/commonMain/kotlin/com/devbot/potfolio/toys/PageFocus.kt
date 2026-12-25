package com.devbot.potfolio.toys

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * Gives the page the keyboard when it opens, unless something else has it. A web page has it from the
 * start, but Compose's canvas only once it is clicked, so until then the keys wouldn't scroll.
 */
internal expect fun focusPage()

/**
 * A place the keyboard is put, as a browser does when a link leads down the page: Tab goes on from
 * there. It is no stop of its own on the way, since there is nothing to press.
 */
@Stable
internal class Landing {
    val requester = FocusRequester()
    var open by mutableStateOf(false)

    fun land() {
        open = true
        requester.requestFocus()
    }
}

internal fun Modifier.landing(place: Landing): Modifier = this
    .focusRequester(place.requester)
    .onFocusChanged { place.open = it.isFocused }
    .focusProperties { canFocus = place.open }
    .focusTarget()

/**
 * Has screen readers come to the element tagged [last] after everything else in the one tagged [parent].
 * They go by the order things are drawn in, so a page under its nav would otherwise come before it. In a
 * browser, Compose doesn't pass on traversalIndex, which is meant for this.
 */
@Composable
internal fun ReadLast(parent: String, last: String) {
    LaunchedEffect(parent, last) {
        // The elements for screen readers come a little after the page itself.
        repeat(100) {
            if (readLast(parent, last)) return@LaunchedEffect
            delay(200.milliseconds)
        }
    }
}

/** False while there is no element tagged [parent] yet. */
internal expect fun readLast(parent: String, last: String): Boolean
