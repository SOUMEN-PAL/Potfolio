package com.devbot.potfolio.motion

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.ui.dryBrushEffect
import com.devbot.potfolio.ui.grayscaleEffect
import com.devbot.potfolio.ui.halftoneEffect
import kotlinx.coroutines.delay

/**
 * Draws every shader the switch into manga and the manga page's ink splash use, once, a moment
 * after the page has settled, in a corner too small and faint to see, and then goes away. WebGL compiles a shader program the first
 * time it is drawn, which can take a long frame; done here, that frame lands while nothing moves,
 * not in the middle of the transition.
 */
@Composable
fun ShaderWarmUp() {
    var warming by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1500)
        warming = true
        repeat(3) { withFrameNanos { } }
        warming = false
    }
    if (!warming) return
    val pixel = remember { ImageBitmap(2, 2) }
    val inkWave = remember { MorphWave(pixel, Offset.Zero, 0, MorphStyle.Ink) }
    val ink = Drafting.Ink
    val paper = Drafting.PaperRaised
    Box(Modifier.size(2.dp).graphicsLayer { alpha = 0.01f }) {
        Spacer(
            Modifier.size(2.dp).drawBehind {
                toneBrush(5f, 0.4f, ink)?.let { drawRect(it) }
                inkIrisBrush(center, size.minDimension, 1f, 0.1f, 0.8f, 16f, 1f, 1f, 0f, ink, paper, Color.Red)?.let { drawRect(it) }
                focusBrush(center, size.minDimension, 0f, ink)?.let { drawRect(it) }
                speedBrush(-0.07f, size.width, density, 0f, ink)?.let { drawRect(it) }
                inkWave.paint?.let { p ->
                    inkBrush(inkWave, listOf(InkFrame(p, p.layout(center, size), 0.5f, paper)), density)?.let { drawRect(it) }
                }
                // The round-capped stroke runs and the gradient through an eye's white.
                drawLine(ink, Offset.Zero, Offset(size.width, size.height), 1f, androidx.compose.ui.graphics.StrokeCap.Round)
                drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(ink, Color.Transparent)))
                // The slabs' faces: an image shader drawn under a perspective matrix.
                val tilt = Matrix().apply { values[Matrix.Perspective0] = 0.001f }
                withTransform({ transform(tilt) }) {
                    drawPath(Path().apply { addRect(androidx.compose.ui.geometry.Rect(Offset.Zero, size)) }, ShaderBrush(ImageShader(pixel)))
                }
            },
        )
        Spacer(Modifier.size(2.dp).graphicsLayer { renderEffect = halftoneEffect(4f, ink, paper, false, size.width, size.height) }.drawBehind { drawRect(ink) })
        Spacer(Modifier.size(2.dp).graphicsLayer { renderEffect = dryBrushEffect(density, size.width, size.height) }.drawBehind { drawRect(ink) })
        Spacer(Modifier.size(2.dp).graphicsLayer { renderEffect = grayscaleEffect() }.drawBehind { drawRect(ink) })
    }
}
