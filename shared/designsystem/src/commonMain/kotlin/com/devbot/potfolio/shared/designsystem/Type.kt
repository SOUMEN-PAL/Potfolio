package com.devbot.potfolio.shared.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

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

val LocalType = staticCompositionLocalOf<DraftingType> { error("PortfolioTheme is missing") }

internal fun draftingType(sans: FontFamily, mono: FontFamily, m: Metrics): DraftingType {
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
