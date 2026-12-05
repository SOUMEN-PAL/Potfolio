package com.devbot.potfolio.shared.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.devbot.potfolio.shared.designsystem.resources.Res
import com.devbot.potfolio.shared.designsystem.resources.ibm_plex_mono_regular
import com.devbot.potfolio.shared.designsystem.resources.inter_tight_bold
import com.devbot.potfolio.shared.designsystem.resources.inter_tight_extrabold
import com.devbot.potfolio.shared.designsystem.resources.inter_tight_medium
import com.devbot.potfolio.shared.designsystem.resources.inter_tight_regular
import org.jetbrains.compose.resources.Font

@Composable
fun PortfolioTheme(widthDp: Float, content: @Composable () -> Unit) {
    val sans = FontFamily(
        Font(Res.font.inter_tight_regular, FontWeight.Normal),
        Font(Res.font.inter_tight_medium, FontWeight.Medium),
        Font(Res.font.inter_tight_bold, FontWeight.Bold),
        Font(Res.font.inter_tight_extrabold, FontWeight.ExtraBold),
    )
    val mono = FontFamily(Font(Res.font.ibm_plex_mono_regular, FontWeight.Normal))
    val metrics = remember(widthDp) { Metrics(widthDp) }
    val palette = Drafting.current
    val type = remember(sans, mono, metrics, palette) { draftingType(sans, mono, metrics) }
    CompositionLocalProvider(LocalMetrics provides metrics, LocalType provides type, LocalPalette provides palette) {
        content()
    }
}
