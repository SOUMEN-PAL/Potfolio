package com.devbot.potfolio.shared.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.preloadFont
import com.devbot.potfolio.shared.designsystem.resources.Res
import com.devbot.potfolio.shared.designsystem.resources.ibm_plex_mono_regular
import com.devbot.potfolio.shared.designsystem.resources.inter_tight_bold
import com.devbot.potfolio.shared.designsystem.resources.inter_tight_extrabold
import com.devbot.potfolio.shared.designsystem.resources.inter_tight_medium
import com.devbot.potfolio.shared.designsystem.resources.inter_tight_regular

/**
 * Compose on the web loads font files asynchronously. Preloading them (with the same
 * weights PortfolioTheme asks for, so the cache is shared) lets App wait for all five.
 */
@OptIn(ExperimentalResourceApi::class)
@Composable
actual fun rememberFontsReady(): Boolean {
    val regular by preloadFont(Res.font.inter_tight_regular, FontWeight.Normal)
    val medium by preloadFont(Res.font.inter_tight_medium, FontWeight.Medium)
    val bold by preloadFont(Res.font.inter_tight_bold, FontWeight.Bold)
    val extraBold by preloadFont(Res.font.inter_tight_extrabold, FontWeight.ExtraBold)
    val mono by preloadFont(Res.font.ibm_plex_mono_regular, FontWeight.Normal)
    return listOf(regular, medium, bold, extraBold, mono).all { it != null }
}
