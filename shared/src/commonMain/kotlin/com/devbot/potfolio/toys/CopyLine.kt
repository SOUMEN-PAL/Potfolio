package com.devbot.potfolio.toys

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.devbot.potfolio.content.BeaconCopy
import kotlinx.coroutines.delay

/** Puts [text] on the visitor's clipboard, and says with [done] whether the browser let it. Call it inside a click. */
internal expect fun copyLine(text: String, done: (Boolean) -> Unit)

/** What is left to do when the browser doesn't let the page copy. The text is selected by then. */
internal enum class ByHand { Touch, Mac, Keys }

/** How this visitor copies what is selected. */
internal expect fun byHand(): ByHand

/** What a key that copies something says about it. */
@Stable
internal class Copying {
    /** Null until it is pressed, and again a while later. */
    var word by mutableStateOf<String?>(null)
        private set
    var times by mutableIntStateOf(0)
        private set

    /** The browser won't let the page copy. The text is selected, and the visitor can. */
    val byHand: Boolean get() = word != null && word != BeaconCopy.Copied

    fun done(copied: Boolean) {
        word = when {
            copied -> BeaconCopy.Copied
            else -> when (byHand()) {
                ByHand.Touch -> BeaconCopy.SelectedByTouch
                ByHand.Mac -> BeaconCopy.SelectedOnMac
                ByHand.Keys -> BeaconCopy.SelectedForKeys
            }
        }
        times++
    }

    /** Takes the word back after a while. To be started anew whenever [times] changes. */
    suspend fun fade() {
        if (word == null) return
        delay(if (byHand) 6_000 else 1_600)
        word = null
    }
}
