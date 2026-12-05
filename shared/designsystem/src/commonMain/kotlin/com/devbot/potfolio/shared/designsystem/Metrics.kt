package com.devbot.potfolio.shared.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

val LocalMetrics = compositionLocalOf { Metrics(1440f) }
