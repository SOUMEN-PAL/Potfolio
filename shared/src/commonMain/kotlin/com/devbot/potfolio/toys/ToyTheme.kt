package com.devbot.potfolio.toys

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.FontHinting
import androidx.compose.ui.text.FontRasterizationSettings
import androidx.compose.ui.text.FontSmoothing
import androidx.compose.ui.text.PlatformParagraphStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.content.ToySection
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.FontResource
import potfolio.shared.generated.resources.Res
import potfolio.shared.generated.resources.special_gothic
import potfolio.shared.generated.resources.special_gothic_expanded_one
import potfolio.shared.generated.resources.spline_sans_mono

/** The toy box: the plastics everything on the page is moulded from. The 3D parts use the same ones. */
object Toy {
    val Persimmon = Color(0xFFFF5A36)
    val Ink = Color(0xFF17181C)
    val White = Color.White
    val Butter = Color(0xFFFFC42E)
    val Cobalt = Color(0xFF2347F5)
    val Sky = Color(0xFFBFE0FF)
    val Leaf = Color(0xFF2FA36B)
    val Lilac = Color(0xFFCDBDFF)

    /** The side of a white key, and the grip on a slider. */
    val Putty = Color(0xFFC9CAC8)

    /** A key or a tray on white. */
    val Pale = Color(0xFFECEDEF)

    /** Small print on white. */
    val Slate = Color(0xFF55585F)
}

/**
 * What a chapter paints with. [soft] is its small print, and [card] what lies on the ground a shade away from it. [lamp] is for its
 * first key: ink by day, and with the light off the colour that glows there.
 */
@Immutable
data class ToyGround(val ground: Color, val ink: Color, val soft: Color, val card: Color = ground, val lamp: Color = ink)

val LocalGround = staticCompositionLocalOf { chapterOf(ToySection.Top).day }

/** The window, and the sizes that follow from it, in dp. [fluid] is CSS's `clamp(min, vw, max)`. */
@Immutable
data class ToyMetrics(val width: Float, val height: Float) {
    fun fluid(min: Float, vw: Float, max: Float): Float = (width * vw / 100f).coerceIn(min, max)

    /** A phone, or a tablet held upright: the opening's words have no room beside the phone, and stand over and under it. */
    val narrow: Boolean get() = width < 560f || (width <= 900f && height > 500f)

    /** A narrow window so low that all in it has to stand closer, as on most phones while the browser shows its bars. */
    val short: Boolean get() = narrow && height < 740f

    /** A phone held sideways. */
    val sideways: Boolean get() = height <= 500f && width >= 560f

    val small: Boolean get() = width <= 700f

    /** From the window's edge to the words, and from the edge to anything outside their 1400 dp column. */
    val gutter: Dp get() = fluid(16f, 4f, 60f).dp
    val inset: Dp get() = maxOf(gutter.value, width / 2 - 700f + gutter.value).dp

    /** Above and below what a chapter holds. */
    val space: Dp get() = fluid(88f, 10f, 160f).dp

    /** How far each chapter lies over the one before, and how round its top corners are. */
    val lap: Dp get() = if (small) 30.dp else 44.dp
}

val LocalToyMetrics = compositionLocalOf { ToyMetrics(1440f, 900f) }

/** The page's lettering: one wide face for the big words, one plain face for the rest, one mono. Its words are in ink by day. */
@Immutable
data class ToyType(
    val big: TextStyle,
    val h2: TextStyle,
    val h3: TextStyle,
    val lead: TextStyle,
    val body: TextStyle,
    val small: TextStyle,
    val key: TextStyle,
    val nav: TextStyle,
    val mono: TextStyle,
) {
    /** The same with the light off: the big words shine, and the others are a little fainter. */
    internal fun byNight() = ToyType(
        big.copy(color = Night.Moon),
        h2.copy(color = Night.Moon),
        h3.copy(color = Night.Moon),
        lead.copy(color = Night.Print),
        body.copy(color = Night.Print),
        small.copy(color = Night.Print),
        key.copy(color = Night.Moon),
        nav.copy(color = Night.Moon),
        mono.copy(color = Night.Print),
    )
}

val LocalToyType = staticCompositionLocalOf<ToyType> { error("ToyTheme is missing") }

/** The same in the colours of the day, whatever the light is: see Lit. */
internal val LocalDayType = staticCompositionLocalOf<ToyType> { error("ToyTheme is missing") }

@Composable
fun ToyTheme(metrics: ToyMetrics, content: @Composable () -> Unit) {
    val display = FontFamily(Font(Res.font.special_gothic_expanded_one, FontWeight.Normal))
    val text = FontFamily(ToyWeights.map { variable(Res.font.special_gothic, it) })
    val mono = FontFamily(variable(Res.font.spline_sans_mono, FontWeight.Medium))
    val type = remember(display, text, mono, metrics) { toyType(display, text, mono, metrics) }
    CompositionLocalProvider(LocalToyMetrics provides metrics, LocalToyType provides type, LocalDayType provides type, content = content)
}

/** The weights the page uses, all from one variable font file. FontsReady loads the same ones. */
internal val ToyWeights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

@Composable
private fun variable(font: FontResource, weight: FontWeight): Font =
    Font(font, weight, FontStyle.Normal, FontVariation.Settings(weight, FontStyle.Normal))

@OptIn(ExperimentalTextApi::class)
private fun toyType(display: FontFamily, text: FontFamily, mono: FontFamily, m: ToyMetrics): ToyType {
    // As CSS sets a line: the leading is shared above and below it, on the first and last lines too.
    val leading = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
    // Unhinted, so letters are as wide as the font says and lines break where the browser would break them.
    // Compose's own default rounds every letter to whole pixels, which sets small text about 5% wider.
    val exact = PlatformTextStyle(
        spanStyle = null,
        paragraphStyle = PlatformParagraphStyle(
            FontRasterizationSettings(FontSmoothing.AntiAlias, FontHinting.None, subpixelPositioning = true, autoHintingForced = false),
        ),
    )
    fun style(family: FontFamily, weight: FontWeight, size: TextUnit, lineHeight: Float, tracking: Float = 0f) = TextStyle(
        color = Toy.Ink,
        fontFamily = family,
        fontWeight = weight,
        fontSize = size,
        lineHeight = lineHeight.em,
        letterSpacing = tracking.em,
        lineHeightStyle = leading,
        platformStyle = exact,
    )
    val body = if (m.small) 16f else 17f
    return ToyType(
        big = style(display, FontWeight.Normal, m.fluid(34f, 5.4f, 84f).sp, 0.98f, -0.022f),
        h2 = style(display, FontWeight.Normal, m.fluid(34f, 5.4f, 84f).sp, 0.98f, -0.022f),
        h3 = style(text, FontWeight.Bold, m.fluid(20f, 1.7f, 26f).sp, 1.15f, -0.01f),
        lead = style(text, FontWeight.Normal, m.fluid(18f, 1.55f, 23f).sp, 1.42f),
        body = style(text, FontWeight.Normal, body.sp, 1.5f),
        small = style(text, FontWeight.Normal, 15.sp, 1.45f),
        key = style(text, FontWeight.Bold, 16.sp, 1.5f),
        nav = style(text, FontWeight.SemiBold, 15.sp, 1.5f),
        mono = style(mono, FontWeight.Medium, 14.sp, 1.5f),
    )
}
