package com.devbot.potfolio.shared.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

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
