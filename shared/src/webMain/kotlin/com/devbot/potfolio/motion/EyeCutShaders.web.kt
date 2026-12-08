package com.devbot.potfolio.motion

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeShader
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

/*
 * SkSL for a manga iris, inked flat: hard-edged regions rather than noise. A base tone; a lit
 * crescent low in the iris, cut by a disc set below the centre; radial striations drawn back in
 * ink across that crescent; optional concentric rings; a dashed ring in the spot red, turned by
 * [spin]; a dark rim; the pupil. Edges are antialiased over about a pixel.
 */
private val INK_IRIS = """
uniform float2 center;
uniform float radius;
uniform float pupil;
uniform float base;
uniform float crescent;
uniform float striae;
uniform float rings;
uniform float red;
uniform float spin;
uniform float4 ink;
uniform float4 paper;
uniform float4 redInk;

float edge(float x, float at, float aa) { return smoothstep(at - aa, at + aa, x); }

half4 main(float2 p) {
    float2 d = (p - center) / radius;
    float rn = length(d);
    float aa = 0.9 / radius;
    if (rn > 1.0 + aa) return half4(0.0);
    float pn = pupil / radius;
    float a = atan(d.y, d.x) / 6.2831853;

    float tone = base;
    // The lit crescent: inside a disc set low in the iris, and inside the rim.
    float lit = (1.0 - edge(length(d - float2(0.0, 0.46)), 0.52, aa)) * (1.0 - edge(rn, 0.8, aa)) * crescent;
    tone = mix(tone, 0.78, lit);
    // Striations: fine radial lines drawn back across the lit part.
    if (striae > 0.0) {
        float s = abs(fract(a * striae) - 0.5) * 2.0;
        float line = 1.0 - edge(s, 0.16, 0.08);
        tone = mix(tone, base, line * lit * edge(rn, pn + 0.08, aa));
    }
    // Concentric rings, fine and even.
    if (rings > 0.0) {
        float k = abs(fract((rn - pn) * 5.5) - 0.5) * 2.0;
        float ring = (1.0 - edge(k, 0.22, 0.12)) * edge(rn, pn + 0.06, aa) * (1.0 - edge(rn, 0.8, aa));
        tone = mix(tone, 0.0, ring * rings);
    }
    // The rim, and the pupil.
    tone = mix(tone, 0.0, edge(rn, 0.86, aa));
    tone = mix(0.0, tone, edge(rn, pn, aa));

    float4 col = mix(ink, paper, tone);
    // A dashed ring in the spot red.
    if (red > 0.0) {
        float band = edge(rn, 0.6, aa) * (1.0 - edge(rn, 0.66, aa));
        float dash = step(0.4, fract(a * 18.0 + spin * 0.5));
        col = mix(col, redInk, band * dash * red);
    }
    float alpha = 1.0 - edge(rn, 1.0, aa);
    return half4(half3(col.rgb) * alpha, alpha);
}
"""

private val inkIris: RuntimeEffect? by lazy { runCatching { RuntimeEffect.makeForShader(INK_IRIS) }.getOrNull() }

internal actual fun inkIrisBrush(
    center: Offset, radius: Float, pupil: Float,
    base: Float, crescent: Float, striae: Float, rings: Float, red: Float, spin: Float,
    ink: Color, paper: Color, redInk: Color,
): Brush? {
    val effect = inkIris ?: return null
    val builder = RuntimeShaderBuilder(effect)
    builder.uniform("center", floatArrayOf(center.x, center.y))
    builder.uniform("radius", radius)
    builder.uniform("pupil", pupil)
    builder.uniform("base", base)
    builder.uniform("crescent", crescent)
    builder.uniform("striae", striae)
    builder.uniform("rings", rings)
    builder.uniform("red", red)
    builder.uniform("spin", spin)
    builder.uniform("ink", floatArrayOf(ink.red, ink.green, ink.blue, 1f))
    builder.uniform("paper", floatArrayOf(paper.red, paper.green, paper.blue, 1f))
    builder.uniform("redInk", floatArrayOf(redInk.red, redInk.green, redInk.blue, 1f))
    return ShaderBrush(builder.makeShader().asComposeShader())
}

/*
 * SkSL for flat screentone: ink dots on a 45° screen, sized so they cover [cover] of the area,
 * merging into ink with paper dots left in it past half. The slabs' shading and the eye's lid
 * shadow are printed in it rather than in grey, as a manga page would be.
 */
private val TONE = """
uniform float cell;
uniform float cover;
uniform float4 ink;

const float PI = 3.14159265;

half4 main(float2 p) {
    if (cover <= 0.001) return half4(0.0);
    float2 q = float2(p.x + p.y, p.y - p.x) * 0.70710678 / cell;
    float aa = 0.75 / cell;
    float m;
    if (cover <= 0.5) {
        float r = sqrt(cover / PI);
        m = 1.0 - smoothstep(r - aa, r + aa, length(fract(q) - 0.5));
    } else {
        float r = sqrt((1.0 - cover) / PI);
        m = smoothstep(r - aa, r + aa, length(fract(q + 0.5) - 0.5));
    }
    return half4(half3(ink.rgb) * m, m);
}
"""

private val tone: RuntimeEffect? by lazy { runCatching { RuntimeEffect.makeForShader(TONE) }.getOrNull() }

// Tones are asked for every frame; there are only so many coverages worth telling apart.
private val tones = HashMap<Triple<Float, Int, Color>, Brush>()

internal actual fun toneBrush(cellPx: Float, cover: Float, ink: Color): Brush? {
    val effect = tone ?: return null
    val step = (cover.coerceIn(0f, 1f) * 48).toInt()
    return tones.getOrPut(Triple(cellPx, step, ink)) {
        val builder = RuntimeShaderBuilder(effect)
        builder.uniform("cell", cellPx)
        builder.uniform("cover", step / 48f)
        builder.uniform("ink", floatArrayOf(ink.red, ink.green, ink.blue, 1f))
        ShaderBrush(builder.makeShader().asComposeShader())
    }
}

/*
 * SkSL for focus lines: ink wedges converging on a point, clear in the middle and widening outward,
 * two layers of them, reshuffled by [boil] (the line art redrawn on twos). Computed per pixel, as
 * the three.js prototype did, so there is no geometry to build or upload.
 */
private val FOCUS = """
uniform float2 center;
uniform float unit;
uniform float boil;
uniform float4 ink;

float hash(float n) { return fract(sin(n * 127.1 + 311.7) * 43758.5453); }

half4 main(float2 p) {
    float2 d = (p - center) / unit;
    d.y = -d.y;
    float r = length(d);
    float a = atan(d.y, d.x) / 6.2831853 + 0.5;
    float rPx = max(r * unit, 1.0);
    float m = 0.0;
    for (int layer = 0; layer < 2; layer++) {
        float n = layer == 0 ? 96.0 : 173.0;
        float u = a * n;
        float k = floor(u);
        float h1 = hash(k + float(layer) * 91.0 + boil * 13.0);
        float h2 = hash(k * 3.7 + 17.0 + float(layer) * 7.0 + boil * 5.0);
        float r0 = 0.40 + 0.42 * h2;
        float w = (0.08 + 0.55 * h1) * smoothstep(r0, r0 + 0.5, r);
        float aa = 0.75 * n / (6.2831853 * rPx);
        float line = 1.0 - smoothstep(w * 0.5 - aa, w * 0.5 + aa, abs(fract(u) - 0.5));
        m = max(m, line * step(0.25, h1 + h2 * 0.5));
    }
    return half4(half3(ink.rgb) * m, m);
}
"""

private val focus: RuntimeEffect? by lazy { runCatching { RuntimeEffect.makeForShader(FOCUS) }.getOrNull() }

internal actual fun focusBrush(center: Offset, unit: Float, boil: Float, ink: Color): Brush? {
    val effect = focus ?: return null
    val builder = RuntimeShaderBuilder(effect)
    builder.uniform("center", floatArrayOf(center.x, center.y))
    builder.uniform("unit", unit)
    builder.uniform("boil", boil)
    builder.uniform("ink", floatArrayOf(ink.red, ink.green, ink.blue, 1f))
    return ShaderBrush(builder.makeShader().asComposeShader())
}

/*
 * SkSL for speed lines: rows a few dp apart along the strip's slant, each row one line of its own
 * weight, start and length, reshuffled by [boil]. Per pixel, like the focus lines.
 */
private val SPEED = """
uniform float slope;
uniform float width;
uniform float density;
uniform float boil;
uniform float4 ink;

float hash(float n) { return fract(sin(n * 127.1 + 311.7) * 43758.5453); }

half4 main(float2 p) {
    float y = p.y - (p.x - width * 0.5) * slope;
    float spacing = 4.5 * density;
    float row = floor(y / spacing);
    float h1 = hash(row * 1.7 + boil * 3.0);
    float h2 = hash(row * 4.1 + 9.0 + boil);
    float start = -width * 0.2 + h1 * width * 0.6;
    float end = start + width * (0.3 + 0.7 * h2);
    float hw = (0.3 + 1.1 * h2 * h1) * density;
    float off = abs(fract(y / spacing) - 0.5) * spacing;
    float m = (1.0 - smoothstep(hw - 0.6, hw + 0.6, off)) * step(start, p.x) * step(p.x, end);
    return half4(half3(ink.rgb) * m, m);
}
"""

private val speed: RuntimeEffect? by lazy { runCatching { RuntimeEffect.makeForShader(SPEED) }.getOrNull() }

internal actual fun speedBrush(slope: Float, width: Float, density: Float, boil: Float, ink: Color): Brush? {
    val effect = speed ?: return null
    val builder = RuntimeShaderBuilder(effect)
    builder.uniform("slope", slope)
    builder.uniform("width", width)
    builder.uniform("density", density)
    builder.uniform("boil", boil)
    builder.uniform("ink", floatArrayOf(ink.red, ink.green, ink.blue, 1f))
    return ShaderBrush(builder.makeShader().asComposeShader())
}
