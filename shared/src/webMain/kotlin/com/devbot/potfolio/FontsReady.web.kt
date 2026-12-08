package com.devbot.potfolio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.preloadFont
import potfolio.shared.generated.resources.Res
import potfolio.shared.generated.resources.ibm_plex_mono_regular
import potfolio.shared.generated.resources.inter_tight_bold
import potfolio.shared.generated.resources.inter_tight_extrabold
import potfolio.shared.generated.resources.inter_tight_medium
import potfolio.shared.generated.resources.inter_tight_regular
import potfolio.shared.generated.resources.ma_shan_zheng_regular
import potfolio.shared.generated.resources.shippori_mincho_extrabold
import potfolio.shared.generated.resources.shippori_mincho_medium
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.MangaFontPrefetch

/**
 * Compose on the web loads font files asynchronously. Preloading them (with the same
 * weights PortfolioTheme asks for, so the cache is shared) lets App wait for all five, and for
 * the manga look's three when the page opens in it.
 */
@OptIn(ExperimentalResourceApi::class)
@Composable
internal actual fun rememberFontsReady(): Boolean {
    val regular by preloadFont(Res.font.inter_tight_regular, FontWeight.Normal)
    val medium by preloadFont(Res.font.inter_tight_medium, FontWeight.Medium)
    val bold by preloadFont(Res.font.inter_tight_bold, FontWeight.Bold)
    val extraBold by preloadFont(Res.font.inter_tight_extrabold, FontWeight.ExtraBold)
    val mono by preloadFont(Res.font.ibm_plex_mono_regular, FontWeight.Normal)
    var fonts = listOf(regular, medium, bold, extraBold, mono)
    // A visitor who left the page as manga gets the manga fonts before the first frame too.
    if (Drafting.isManga || MangaFontPrefetch.wanted) {
        val brush by preloadFont(Res.font.ma_shan_zheng_regular, FontWeight.Normal)
        val minchoMedium by preloadFont(Res.font.shippori_mincho_medium, FontWeight.Medium)
        val minchoExtraBold by preloadFont(Res.font.shippori_mincho_extrabold, FontWeight.ExtraBold)
        if (Drafting.isManga) fonts = fonts + listOf(brush, minchoMedium, minchoExtraBold)
    }
    // Once the page is up it stays up. Switching to manga later asks for fonts that aren't here
    // yet; waiting for them then would take the page down mid-switch, so they swap in where
    // they're used as they arrive (behind the switch's morph).
    val shown = remember { BooleanArray(1) }
    if (fonts.all { it != null }) shown[0] = true
    return shown[0]
}
