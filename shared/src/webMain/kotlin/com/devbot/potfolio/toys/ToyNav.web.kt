package com.devbot.potfolio.toys

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.DialogProperties

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun wholeWindow() =
    DialogProperties(usePlatformDefaultWidth = false, scrimColor = Color.Transparent, animateTransition = false)
