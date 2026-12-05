package com.devbot.potfolio.shared.designsystem

import androidx.compose.runtime.Composable

/** True once the bundled fonts have loaded, so the page never flashes in the fallback font. */
@Composable
expect fun rememberFontsReady(): Boolean
