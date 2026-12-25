package com.devbot.potfolio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.devbot.potfolio.toys.ToyWeights
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.preloadFont
import potfolio.shared.generated.resources.Res
import potfolio.shared.generated.resources.special_gothic
import potfolio.shared.generated.resources.special_gothic_expanded_one

/**
 * Compose on the web loads font files asynchronously. Preloading them (with the same weights ToyTheme asks for, so the cache is
 * shared) lets App wait for the two files the page is set in. The mono only letters small print, so nothing waits for it. A file
 * that can't be had is given up on after a while: the page then opens in Compose's own face.
 */
@OptIn(ExperimentalResourceApi::class)
@Composable
internal actual fun rememberFontsReady(): Boolean {
    val display by preloadFont(Res.font.special_gothic_expanded_one, FontWeight.Normal)
    val text = ToyWeights.map { weight ->
        val font by preloadFont(Res.font.special_gothic, weight, FontStyle.Normal, FontVariation.Settings(weight, FontStyle.Normal))
        font
    }
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(PatienceMillis)
        late = true
    }
    return late || display != null && text.all { it != null }
}

/** Counted from when the app runs, and the fonts were asked for well before that. */
private const val PatienceMillis = 7_000L
