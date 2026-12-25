@file:OptIn(ExperimentalWasmJsInterop::class)

package com.devbot.potfolio.toys

internal actual fun mailTo(address: String): Unit = js("{ location.href = 'mailto:' + address; }")
