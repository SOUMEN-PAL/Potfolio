package com.devbot.potfolio.motion

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.asSkiaBitmap
import org.jetbrains.skia.Image
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Shader

/*
 * SkSL for the theme morph. For each pixel and each wave it finds the pixel's grid cell, works
 * out how far that wave's front has passed the cell (with a little per-cell noise so the front
 * looks pixelated, not like a perfect circle), and punches a hole in the old frame: a dot that
 * grows from the cell centre and squares off into the full pixel as the cell finishes. With
 * several waves running, a pixel is cut as far as the wave that has cut it most.
 */
private val SKSL = """
uniform shader image;
// One per wave: origin x, origin y, front distance, grid offset y.
uniform float4 waves[$MaxWaves];
uniform int count;
uniform float cell;
uniform float band;

float hash(float2 v) {
    return fract(sin(dot(v, float2(12.9898, 78.233))) * 43758.5453);
}

float hole(float2 p, float4 w) {
    float2 gridOffset = float2(0.0, w.w);
    float2 idx = floor((p - gridOffset) / cell);
    float2 center = (idx + 0.5) * cell + gridOffset;
    float d = distance(center, w.xy) + hash(idx) * cell * 2.0;
    float lp = clamp((w.z - d) / band, 0.0, 1.0);

    float2 q = abs(p - center) / (cell * 0.5);
    float dotMetric = length(q);
    float pixelMetric = max(q.x, q.y);
    float metric = mix(dotMetric, pixelMetric, smoothstep(0.4, 0.95, lp));
    float radius = lp * 1.5;
    return 1.0 - smoothstep(radius - 0.12, radius, metric);
}

half4 main(float2 p) {
    // The waves come oldest first, and the oldest has spread furthest: once one has cut this
    // pixel right through, the rest can't cut it more, and the snapshot needn't be read at all.
    float h = 0.0;
    for (int i = 0; i < $MaxWaves; i++) {
        if (i >= count || h >= 1.0) break;
        h = max(h, hole(p, waves[i]));
    }
    if (h >= 1.0) return half4(0.0);
    return image.eval(p) * (1.0 - h);
}
"""

private val effect: RuntimeEffect? by lazy { runCatching { RuntimeEffect.makeForShader(SKSL) }.getOrNull() }

internal actual fun morphBrush(
    wave: MorphWave,
    cutBy: List<WaveFront>,
    cellPx: Float,
    bandPx: Float,
): Brush? {
    val effect = effect ?: return null
    val packed = FloatArray(MaxWaves * 4)
    val count = minOf(cutBy.size, MaxWaves)
    for (i in 0 until count) {
        val w = cutBy[i]
        packed[i * 4] = w.origin.x
        packed[i * 4 + 1] = w.origin.y
        packed[i * 4 + 2] = w.front
        packed[i * 4 + 3] = w.gridOffsetY
    }
    val builder = RuntimeShaderBuilder(effect)
    builder.child("image", wave.imageShader())
    builder.uniform("waves", packed)
    builder.uniform("count", count)
    builder.uniform("cell", cellPx)
    builder.uniform("band", bandPx)
    return ShaderBrush(builder.makeShader().asComposeShader())
}

/** The wave's snapshot as Skia's shader takes it: made once, on its first frame, and kept on the wave. */
internal fun MorphWave.imageShader(): Shader =
    prepared as? Shader ?: Image.makeFromBitmap(snapshot.asSkiaBitmap()).makeShader(null).also { prepared = it }
