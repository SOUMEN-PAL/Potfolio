package com.devbot.potfolio.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.IRect
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import kotlin.math.ceil

/*
 * SkSL for the manga print. Each pixel's brightness becomes the size of a dot on a 45° screen of
 * [cell]-pixel cells: light tones are small ink dots on paper, dark tones run together into ink
 * with small paper dots left in it. Near-white prints as plain paper and near-black as solid ink,
 * so backgrounds stay clean and text stays sharp. On the negative (dark) page the roles swap: the
 * dots are white ink on black, so the picture keeps its own light and dark.
 */
private val SKSL = """
uniform shader content;
uniform float cell;
uniform float dark;
uniform float4 ink;
uniform float4 paper;

const float PI = 3.14159265;

float screenDots(float2 p, float cover) {
    float2 q = float2(p.x + p.y, p.y - p.x) * 0.70710678 / cell;
    float aa = 0.75 / cell;
    if (cover <= 0.5) {
        float r = sqrt(cover / PI);
        return 1.0 - smoothstep(r - aa, r + aa, length(fract(q) - 0.5));
    }
    float r = sqrt((1.0 - cover) / PI);
    return smoothstep(r - aa, r + aa, length(fract(q + 0.5) - 0.5));
}

half4 main(float2 p) {
    half4 c = content.eval(p);
    if (c.a <= 0.0) return half4(0.0);
    float3 rgb = float3(c.rgb) / float(c.a);
    float l = smoothstep(0.06, 0.94, dot(rgb, float3(0.299, 0.587, 0.114)));
    float cover = mix(1.0 - l, l, dark);
    float4 col = mix(paper, ink, screenDots(p, cover));
    return half4(half3(col.rgb) * c.a, c.a);
}
"""

private val effect: RuntimeEffect? by lazy { runCatching { RuntimeEffect.makeForShader(SKSL) }.getOrNull() }

/*
 * Skia can't tell what a runtime shader does with transparent pixels, so on its own a shader
 * filter's output is as big as the screen: every element with one was filtered across the whole
 * screen, off-screen ones too, on every frame the page was drawn (each frame of a theme switch,
 * say). Cropping the output to the element bounds it again. The filters are kept per palette and
 * element size; there are only ever a few dozen, and the cache starts over if a resize piles up more.
 */
private val cache = HashMap<List<Any>, RenderEffect>()

private fun cached(key: List<Any>, make: () -> RenderEffect): RenderEffect {
    if (cache.size > 96) cache.clear()
    return cache.getOrPut(key, make)
}

/** [filter]'s output cropped to a [width] × [height] element, [pad] pixels to spare all round. */
private fun cropped(filter: ImageFilter, width: Float, height: Float, pad: Int = 0): RenderEffect =
    ImageFilter.makeOffset(0f, 0f, filter, IRect.makeLTRB(-pad, -pad, ceil(width).toInt() + pad, ceil(height).toInt() + pad))
        .asComposeRenderEffect()

internal actual fun halftoneEffect(cellPx: Float, ink: Color, paper: Color, dark: Boolean, width: Float, height: Float): RenderEffect? {
    val effect = effect ?: return null
    return cached(listOf(cellPx, ink, paper, dark, width, height)) {
        val builder = RuntimeShaderBuilder(effect)
        builder.uniform("cell", cellPx)
        builder.uniform("dark", if (dark) 1f else 0f)
        builder.uniform("ink", floatArrayOf(ink.red, ink.green, ink.blue, 1f))
        builder.uniform("paper", floatArrayOf(paper.red, paper.green, paper.blue, 1f))
        cropped(ImageFilter.makeRuntimeShader(builder, "content", null), width, height)
    }
}

/*
 * SkSL for dry-brush ink on the brushed titles. The text is looked up a little off its place,
 * by noise, so its edges go ragged like ink soaking into paper; and in patches, thin streaks of
 * paper run through the strokes, drawn out along a brush pulled left to right and a touch uphill:
 * the "flying white" a dry brush leaves. Units are dp, so it looks the same at any density.
 */
private val DRY_BRUSH = """
uniform shader content;
uniform float density;

float hash(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), u.x),
               mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x), u.y);
}

half4 main(float2 p) {
    float2 q = p / density;
    float2 jitter = float2(noise(q * 0.55) - 0.5, noise(q * 0.55 + 31.0) - 0.5) * 1.8 * density;
    half4 c = content.eval(p + jitter);
    if (c.a <= 0.0) return c;
    // Only some strokes ran dry: patches about a word wide, a fifth of the area.
    float patch = smoothstep(0.62, 0.78, noise(q * 0.022 + 3.0));
    // Within them, a few long streaks a few dp apart rather than an even scan.
    float2 s = float2(q.x * 0.028 - q.y * 0.01, q.y * 0.32);
    float streak = noise(s) * 0.7 + noise(s * 2.3 + 7.0) * 0.3;
    float dry = smoothstep(0.64, 0.74, streak) * patch;
    return c * half(1.0 - 0.95 * dry);
}
"""

private val dryBrush: RuntimeEffect? by lazy { runCatching { RuntimeEffect.makeForShader(DRY_BRUSH) }.getOrNull() }

internal actual fun dryBrushEffect(density: Float, width: Float, height: Float): RenderEffect? {
    val effect = dryBrush ?: return null
    return cached(listOf("dry", density, width, height)) {
        val builder = RuntimeShaderBuilder(effect)
        builder.uniform("density", density)
        // The ragged edges reach a dp or so past the letters.
        cropped(ImageFilter.makeRuntimeShader(builder, "content", null), width, height, pad = ceil(3 * density).toInt())
    }
}

private val grayscale: RenderEffect? by lazy {
    runCatching {
        // Rec. 601 luma into every channel, alpha kept.
        val luma = floatArrayOf(
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
        ImageFilter.makeColorFilter(ColorFilter.makeMatrix(ColorMatrix(luma)), null, null).asComposeRenderEffect()
    }.getOrNull()
}

internal actual fun grayscaleEffect(): RenderEffect? = grayscale
