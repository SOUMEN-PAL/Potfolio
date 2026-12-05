package com.devbot.potfolio.shared.motion

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** Height of the visible page, so blocks know when they scroll into view. */
@Stable
class Viewport(height: Float) {
    var heightPx by mutableFloatStateOf(height)
}

val LocalViewport = staticCompositionLocalOf { Viewport(900f) }

/** Set from the browser's prefers-reduced-motion; every animation checks it. */
val LocalReducedMotion = staticCompositionLocalOf { false }
