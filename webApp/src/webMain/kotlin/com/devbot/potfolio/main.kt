package com.devbot.potfolio

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    // Mount into #app rather than <body>: ComposeViewport clears its container, and the
    // SVG loading sheet in index.html must survive until App() hides it.
    ComposeViewport(viewportContainerId = "app") {
        App()
    }
}
