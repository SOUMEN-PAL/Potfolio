package com.devbot.potfolio.shared.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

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

val LocalPalette = staticCompositionLocalOf { Palette.Light }
