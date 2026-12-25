package com.devbot.potfolio

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import com.devbot.potfolio.content.Me
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.platform.prefersReducedMotion
import com.devbot.potfolio.toys.Finds
import com.devbot.potfolio.toys.LocalReducedMotion
import com.devbot.potfolio.toys.ToyMetrics
import com.devbot.potfolio.toys.ToyPage
import com.devbot.potfolio.toys.ToyTheme

/** True once the bundled fonts have loaded, so the page never flashes in the fallback font. */
@Composable
internal expect fun rememberFontsReady(): Boolean

/**
 * The page, once its fonts are here. The loading screen in index.html covers it until then, and the page takes that away itself.
 * It paints its own ground, and cuts windows in it onto the 3D behind it.
 */
@Composable
@Preview
fun App(portfolio: Portfolio = Me) {
    val reducedMotion = remember { prefersReducedMotion() }
    val finds = remember { Finds() }
    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (rememberFontsReady()) {
                // Not maxWidth and maxHeight: browser zoom changes the density and can leave the window as many
                // pixels as before, and then those still say what they did.
                val density = LocalDensity.current.density
                val metrics = ToyMetrics(constraints.maxWidth / density, constraints.maxHeight / density)
                ToyTheme(metrics) { ToyPage(portfolio, finds) }
            }
        }
    }
}
