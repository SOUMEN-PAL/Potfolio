package com.devbot.potfolio.toys

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap

internal actual fun ImageBitmap.beaconFinished(): ImageBitmap = apply { asSkiaBitmap().setImmutable() }
