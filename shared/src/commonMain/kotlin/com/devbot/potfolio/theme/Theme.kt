package com.devbot.potfolio.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font
import potfolio.shared.generated.resources.Res
import potfolio.shared.generated.resources.ibm_plex_mono_regular
import potfolio.shared.generated.resources.inter_tight_bold
import potfolio.shared.generated.resources.inter_tight_extrabold
import potfolio.shared.generated.resources.inter_tight_medium
import potfolio.shared.generated.resources.inter_tight_regular

/** One set of drafting colours. [Light] is navy ink on paper; [Dark] is grey and mustard on a graphite sheet. */
@Immutable
data class Palette(
    val isDark: Boolean,
    val paper: Color,
    val paperRaised: Color,
    val ink: Color,
    val inkMuted: Color,
    val redline: Color,
    val redlineSoft: Color,
    val hairline: Color,
    val gridLine: Color,
    val hatch: Color,
    val switchOff: Color,
) {
    companion object {
        val Light = Palette(
            isDark = false,
            paper = Color(0xFFF4F6F8),
            paperRaised = Color(0xFFFBFCFD),
            ink = Color(0xFF0F2A47),
            inkMuted = Color(0xFF3D5A78),
            redline = Color(0xFFC4410F),
            redlineSoft = Color(0xFFF08A5D),
            hairline = Color(0xFFC7D2DE),
            gridLine = Color(0x0F0F2A47),
            hatch = Color(0x240F2A47),
            switchOff = Color(0xFF8A99AA),
        )
        val Dark = Palette(
            isDark = true,
            // Soft graphite: a CAD screen after dark, on a lifted graphite sheet rather than pure
            // black, with soft grey linework (about 10:1, so it reads calm) and a muted mustard
            // markup pen in place of the redline.
            paper = Color(0xFF1E1F21),
            paperRaised = Color(0xFF26272A),
            ink = Color(0xFFC9CACC),
            inkMuted = Color(0xFF909296),
            redline = Color(0xFFD9BC4C),
            redlineSoft = Color(0xFFA88F35),
            hairline = Color(0xFF35373A),
            gridLine = Color(0x0DC9CACC),
            hatch = Color(0x1CC9CACC),
            switchOff = Color(0xFF55575B),
        )
    }
}

/**
 * The drafting colours in use right now. Each getter reads [current], which is snapshot state,
 * so anything drawn or composed with these colours updates when the theme switches.
 */
object Drafting {
    var current by mutableStateOf(Palette.Light)
    val Paper: Color get() = current.paper
    val PaperRaised: Color get() = current.paperRaised
    val Ink: Color get() = current.ink
    val InkMuted: Color get() = current.inkMuted
    val Redline: Color get() = current.redline
    val RedlineSoft: Color get() = current.redlineSoft
    val Hairline: Color get() = current.hairline
    val GridLine: Color get() = current.gridLine
    val Hatch: Color get() = current.hatch
    val SwitchOff: Color get() = current.switchOff
}

val LocalPalette = staticCompositionLocalOf { Palette.Light }

/**
 * Window-dependent measurements. [fluid] mirrors CSS `clamp(min, vw, max)`,
 * so sizes scale with the browser width the same way the design canvas did.
 */
@Immutable
data class Metrics(val widthDp: Float) {
    val isCompact: Boolean get() = widthDp < 720f
    val isWide: Boolean get() = widthDp >= 1024f

    fun fluid(min: Float, vw: Float, max: Float): Float = (widthDp * vw / 100f).coerceIn(min, max)
    fun fluidDp(min: Float, vw: Float, max: Float): Dp = fluid(min, vw, max).dp
    fun fluidSp(min: Float, vw: Float, max: Float): TextUnit = fluid(min, vw, max).sp

    val pagePadding: Dp get() = fluidDp(12f, 2.4f, 32f)
    val sectionPaddingH: Dp get() = fluidDp(20f, 4f, 56f)
    val sectionPaddingV: Dp get() = fluidDp(40f, 6f, 80f)
}

/** Every text style the page uses, derived from the two bundled families. */
@Immutable
data class DraftingType(
    val display: TextStyle,
    val h2: TextStyle,
    val h2Small: TextStyle,
    val partName: TextStyle,
    val rowTitle: TextStyle,
    val title: TextStyle,
    val boxTitle: TextStyle,
    val boxTitleStrong: TextStyle,
    val drawingTitle: TextStyle,
    val contactLine: TextStyle,
    val email: TextStyle,
    val lead: TextStyle,
    val bodyLarge: TextStyle,
    val bodyMedium: TextStyle,
    val body: TextStyle,
    val link: TextStyle,
    val noteTitle: TextStyle,
    val mono: TextStyle,
    val monoSmall: TextStyle,
    val monoLarge: TextStyle,
    val label: TextStyle,
    val kicker: TextStyle,
    val annotation: TextStyle,
    val code: TextStyle,
)

val LocalMetrics = compositionLocalOf { Metrics(1440f) }
val LocalType = staticCompositionLocalOf<DraftingType> { error("PortfolioTheme is missing") }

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

private fun draftingType(sans: FontFamily, mono: FontFamily, m: Metrics): DraftingType {
    val ink = Drafting.Ink
    fun sans(size: TextUnit, weight: FontWeight, lineHeight: Float, tracking: Float) = TextStyle(
        color = ink,
        fontFamily = sans,
        fontWeight = weight,
        fontSize = size,
        lineHeight = lineHeight.em,
        letterSpacing = tracking.em,
    )
    fun mono(size: Float, tracking: Float = 0f, color: Color = ink, lineHeight: Float = 1.5f) = TextStyle(
        color = color,
        fontFamily = mono,
        fontWeight = FontWeight.Normal,
        fontSize = size.sp,
        lineHeight = lineHeight.em,
        letterSpacing = tracking.em,
    )
    return DraftingType(
        display = sans(m.fluidSp(56f, 9.4f, 140f), FontWeight.ExtraBold, 0.88f, -0.06f),
        h2 = sans(m.fluidSp(36f, 4.6f, 64f), FontWeight.ExtraBold, 1.0f, -0.045f),
        h2Small = sans(m.fluidSp(30f, 3.4f, 44f), FontWeight.ExtraBold, 1.0f, -0.04f),
        partName = sans(m.fluidSp(84f, 13f, 196f), FontWeight.ExtraBold, 0.82f, -0.07f),
        rowTitle = sans(m.fluidSp(30f, 3.2f, 46f), FontWeight.Bold, 1.05f, -0.04f),
        title = sans(26.sp, FontWeight.Bold, 1.2f, -0.03f),
        boxTitle = sans(20.sp, FontWeight.Bold, 1.3f, -0.02f),
        boxTitleStrong = sans(24.sp, FontWeight.ExtraBold, 1.2f, -0.03f),
        drawingTitle = sans(20.sp, FontWeight.ExtraBold, 1.3f, -0.02f),
        contactLine = sans(24.sp, FontWeight.Bold, 1.25f, -0.02f),
        email = sans(m.fluidSp(22f, 5.6f, 80f), FontWeight.ExtraBold, 1.0f, -0.05f),
        lead = sans(m.fluidSp(20f, 1.9f, 26f), FontWeight.Medium, 1.38f, -0.015f),
        bodyLarge = sans(20.sp, FontWeight.Normal, 1.45f, -0.01f),
        bodyMedium = sans(18.sp, FontWeight.Normal, 1.5f, 0f),
        body = sans(17.sp, FontWeight.Normal, 1.55f, 0f),
        link = sans(17.sp, FontWeight.Bold, 1.55f, 0f),
        noteTitle = sans(20.sp, FontWeight.Bold, 1.35f, -0.015f),
        mono = mono(13f),
        monoSmall = mono(12f),
        monoLarge = mono(15f),
        label = mono(12f, tracking = 0.06f, color = Drafting.InkMuted),
        kicker = mono(13f, tracking = 0.06f, color = Drafting.Redline),
        annotation = mono(11f, color = Drafting.Redline, lineHeight = 1.4f),
        code = mono(14f),
    )
}
