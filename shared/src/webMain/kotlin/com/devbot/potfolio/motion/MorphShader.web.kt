package com.devbot.potfolio.motion

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.asSkiaBitmap
import org.jetbrains.skia.Image
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Shader

/*
 * SkSL for the theme morph. For each pixel it finds its grid cell, works out how far the
 * wavefront has passed that cell (with a little per-cell noise so the front looks pixelated,
 * not like a perfect circle), and punches a hole in the old frame: a dot that grows from the
 * cell centre and squares off into the full pixel as the cell finishes.
 */
private const val SKSL = """
uniform shader image;
uniform float2 origin;
uniform float progress;
uniform float cell;
uniform float band;
uniform float maxDist;
uniform float2 gridOffset;

float hash(float2 v) {
    return fract(sin(dot(v, float2(12.9898, 78.233))) * 43758.5453);
}

half4 main(float2 p) {
    float2 idx = floor((p - gridOffset) / cell);
    float2 center = (idx + 0.5) * cell + gridOffset;
    float d = distance(center, origin) + hash(idx) * cell * 2.0;
    float front = progress * (maxDist + band + cell * 2.0);
    float lp = clamp((front - d) / band, 0.0, 1.0);

    float2 q = abs(p - center) / (cell * 0.5);
    float dotMetric = length(q);
    float pixelMetric = max(q.x, q.y);
    float metric = mix(dotMetric, pixelMetric, smoothstep(0.4, 0.95, lp));
    float radius = lp * 1.5;
    float hole = 1.0 - smoothstep(radius - 0.12, radius, metric);

    return image.eval(p) * (1.0 - hole);
}
"""

internal actual fun morphBrush(
    image: ImageBitmap,
    origin: Offset,
    progress: Float,
    cellPx: Float,
    bandPx: Float,
    maxDist: Float,
    gridOffset: Offset,
): Brush? {
    val shader = MorphShader.make(
        imageKey = image,
        imageShader = { Image.makeFromBitmap(image.asSkiaBitmap()).makeShader(null) },
        originX = origin.x,
        originY = origin.y,
        progress = progress,
        cellPx = cellPx,
        bandPx = bandPx,
        maxDist = maxDist,
        gridOffsetX = gridOffset.x,
        gridOffsetY = gridOffset.y,
    ) ?: return null
    return ShaderBrush(shader.asComposeShader())
}

/** Builds the morph shader in Skia terms, caching the compiled effect and the snapshot's shader. */
private object MorphShader {
    private val effect: RuntimeEffect? by lazy { runCatching { RuntimeEffect.makeForShader(SKSL) }.getOrNull() }

    // The image shader only changes when a new snapshot is taken, so keep the last one.
    private var cachedKey: Any? = null
    private var cachedImageShader: Shader? = null

    fun make(
        imageKey: Any,
        imageShader: () -> Shader,
        originX: Float,
        originY: Float,
        progress: Float,
        cellPx: Float,
        bandPx: Float,
        maxDist: Float,
        gridOffsetX: Float,
        gridOffsetY: Float,
    ): Shader? {
        val effect = effect ?: return null
        val image = if (cachedKey === imageKey) {
            cachedImageShader!!
        } else {
            imageShader().also {
                cachedKey = imageKey
                cachedImageShader = it
            }
        }
        val builder = RuntimeShaderBuilder(effect)
        builder.child("image", image)
        builder.uniform("origin", originX, originY)
        builder.uniform("progress", progress)
        builder.uniform("cell", cellPx)
        builder.uniform("band", bandPx)
        builder.uniform("maxDist", maxDist)
        builder.uniform("gridOffset", gridOffsetX, gridOffsetY)
        return builder.makeShader()
    }
}
