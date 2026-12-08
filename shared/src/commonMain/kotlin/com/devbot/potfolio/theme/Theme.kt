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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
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
import potfolio.shared.generated.resources.ma_shan_zheng_regular
import potfolio.shared.generated.resources.shippori_mincho_extrabold
import potfolio.shared.generated.resources.shippori_mincho_medium

/**
 * The page's two looks. [Drafted] is the engineering drawing sheet; [Manga] redraws the same
 * sheet as a manga page: inked panels with gutters, screentone, speed lines and speech bubbles.
 */
enum class Look { Drafted, Manga }

/** One set of drafting colours. [Light] is navy ink on paper; [Dark] is grey and mustard on a graphite sheet. */
@Immutable
data class Palette(
    val isDark: Boolean,
    val look: Look = Look.Drafted,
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
    /** Construction lines and their tags. The redline on the drawing sheet; blue pencil on the manga page. */
    val pencil: Color,
) {
    val isManga: Boolean get() = look == Look.Manga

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
            pencil = Color(0xFFC4410F),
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
            pencil = Color(0xFFD9BC4C),
        )

        /**
         * A printed manga page: sumi-black ink on cream tankōbon paper, panels a shade whiter than
         * the gutters, and one spot red, the colour a magazine prints its title pages in. The
         * construction lines become the artist's non-photo-blue pencils, which never print.
         */
        val MangaLight = Palette(
            isDark = false,
            look = Look.Manga,
            paper = Color(0xFFEFEBE1),
            paperRaised = Color(0xFFFFFDF7),
            ink = Color(0xFF111111),
            inkMuted = Color(0xFF4B4844),
            redline = Color(0xFFD7261E),
            redlineSoft = Color(0xFFF0796E),
            hairline = Color(0xFFCBC5B8),
            gridLine = Color(0x2E111111),
            hatch = Color(0x4D111111),
            switchOff = Color(0xFF9A958C),
            pencil = Color(0xFF3E9BD6),
        )

        /** The manga page printed negative: white ink on black panels, as a night or flashback scene is. */
        val MangaDark = Palette(
            isDark = true,
            look = Look.Manga,
            paper = Color(0xFF070708),
            paperRaised = Color(0xFF151517),
            ink = Color(0xFFF3F0E8),
            inkMuted = Color(0xFFA9A59D),
            redline = Color(0xFFFF4D3F),
            redlineSoft = Color(0xFFB7372D),
            hairline = Color(0xFF34343A),
            gridLine = Color(0x24F3F0E8),
            hatch = Color(0x3DF3F0E8),
            switchOff = Color(0xFF55555B),
            pencil = Color(0xFF5DB3EA),
        )

        /** The palette for [look] in light or [dark]. */
        fun of(look: Look, dark: Boolean): Palette = when (look) {
            Look.Drafted -> if (dark) Dark else Light
            Look.Manga -> if (dark) MangaDark else MangaLight
        }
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
    val Pencil: Color get() = current.pencil
    val isManga: Boolean get() = current.isManga
}

val LocalPalette = staticCompositionLocalOf { Palette.Light }

/**
 * Set once a visitor shows intent to switch to manga (the pointer reaches its switch), so the
 * manga fonts start loading before the click rather than during the transition.
 */
object MangaFontPrefetch {
    var wanted by mutableStateOf(false)
}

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

    /** The white gap between two manga panels. */
    val gutter: Dp get() = fluidDp(8f, 1.1f, 16f)

    /** How far a manga panel's top and bottom edges climb across its width. */
    val panelSlant: Dp get() = fluidDp(6f, 1f, 16f)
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
    /** The switches' labels: the same in every look, so a switch never changes size or moves. */
    val control: TextStyle,
)

val LocalMetrics = compositionLocalOf { Metrics(1440f) }
val LocalType = staticCompositionLocalOf<DraftingType> { error("PortfolioTheme is missing") }

/**
 * The drawing sheet's type, whichever look the page is in: on the manga page, what the lettering
 * would have been, so a block can keep the size it has on the sheet (see Modifier.draftedHeight).
 */
val LocalDraftedType = staticCompositionLocalOf<DraftingType> { error("PortfolioTheme is missing") }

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
    // The manga page's fonts load only once a visitor turns the page to manga.
    val manga = if (palette.isManga) MangaFonts(brush = mangaBrushFamily(), mincho = mangaMinchoFamily()) else null
    val drafted = remember(sans, mono, metrics, palette) { draftingType(sans, mono, metrics) }
    val type = remember(drafted, palette, manga) {
        if (manga != null) mangaType(drafted, manga.brush, manga.mincho, palette) else drafted
    }
    CompositionLocalProvider(
        LocalMetrics provides metrics,
        LocalType provides type,
        LocalDraftedType provides drafted,
        LocalPalette provides palette,
    ) {
        content()
    }
}

private data class MangaFonts(val brush: FontFamily, val mincho: FontFamily)

/** Ma Shan Zheng: a Chinese brush face whose Latin letters are written in sumi strokes. */
@Composable
private fun mangaBrushFamily() = FontFamily(Font(Res.font.ma_shan_zheng_regular, FontWeight.Normal))

/** Shippori Mincho, in the two weights the manga page uses. */
@Composable
private fun mangaMinchoFamily() = FontFamily(
    Font(Res.font.shippori_mincho_medium, FontWeight.Medium),
    Font(Res.font.shippori_mincho_extrabold, FontWeight.ExtraBold),
)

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
        annotation = mono(11f, color = Drafting.Pencil, lineHeight = 1.4f),
        code = mono(14f),
        control = mono(12f, tracking = 0.06f),
    )
}

/**
 * The manga page's lettering, after the way a seinen cover is lettered: the big titles are brushed
 * in sumi ink (Ma Shan Zheng), plain black with no shadow, and the smaller titles, labels and
 * captions are set in a mincho serif (Shippori Mincho), as a cover sets its credits. Body copy,
 * code and the construction tags keep their drafted styles, so long reading stays easy.
 *
 * Ma Shan Zheng has no arrows or middle dot, so it is kept to titles that never use them; anything
 * that might (the performance figures, labels, kickers) is set in the mincho, which has them.
 */
private fun mangaType(d: DraftingType, brush: FontFamily, mincho: FontFamily, p: Palette): DraftingType {
    fun brushed(style: TextStyle, lineHeight: Float, tracking: Float = 0.01f) = style.copy(
        fontFamily = brush,
        fontWeight = FontWeight.Normal,
        fontStyle = FontStyle.Normal,
        fontSynthesis = FontSynthesis.None,
        lineHeight = lineHeight.em,
        letterSpacing = tracking.em,
        shadow = null,
    )
    fun set(style: TextStyle, tracking: Float = -0.005f) = style.copy(
        fontFamily = mincho,
        fontWeight = FontWeight.ExtraBold,
        fontStyle = FontStyle.Normal,
        fontSynthesis = FontSynthesis.None,
        letterSpacing = tracking.em,
        shadow = null,
    )
    // Line height as the mono labels have it, so the title block keeps its height across looks.
    fun caps(size: Float, tracking: Float, color: Color) = TextStyle(
        color = color,
        fontFamily = mincho,
        fontWeight = FontWeight.ExtraBold,
        fontSynthesis = FontSynthesis.None,
        fontSize = size.sp,
        lineHeight = 1.5.em,
        letterSpacing = tracking.em,
    )
    return d.copy(
        display = brushed(d.display, 1.0f),
        h2 = brushed(d.h2, 1.05f),
        h2Small = set(d.h2Small, -0.015f),
        partName = brushed(d.partName, 0.9f, 0f),
        rowTitle = brushed(d.rowTitle, 1.1f),
        email = brushed(d.email, 1.1f),
        title = set(d.title),
        boxTitle = set(d.boxTitle),
        boxTitleStrong = set(d.boxTitleStrong),
        drawingTitle = set(d.drawingTitle),
        contactLine = set(d.contactLine),
        noteTitle = set(d.noteTitle),
        label = caps(12f, 0.1f, p.inkMuted),
        kicker = caps(13f, 0.14f, p.paperRaised),
    )
}
