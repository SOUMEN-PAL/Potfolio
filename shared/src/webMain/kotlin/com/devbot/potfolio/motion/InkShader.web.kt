package com.devbot.potfolio.motion

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeShader
import kotlin.math.max
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

private const val Waves = MaxInkWaves
private const val Splats = InkPaint.SplatCount
private const val Fingers = InkPaint.FingersPerSplat
private const val Strokes = InkPaint.StrokeCount

/*
 * SkSL for the ink switch: the snapshot of the old page, with each switch's splats and brush
 * strokes laid over it in the new page's paper, in the order they came.
 *
 * A splat is worked out per pixel, so its edge is smooth at any size: a body of three lobes,
 * tapered fingers, and the drops some fingers end in. The distance to its edge is divided by the
 * length of its gradient, from the shape's derivative, so the edge is antialiased over a pixel even
 * along a finger's steep sides; a little noise fixed to the screen roughens it like ink soaking in.
 *
 * A stroke is a band along a gently bowed path. Its front is rounded, its edges trailing the
 * middle, and bristly: noise across the stroke sets some bristles ahead and others behind. Along
 * its outer quarter the brush runs dry: streaks (noise stretched along the stroke) thin out towards
 * the edge, and the dry edge bristles trail further. The paint is solid in a band behind the front
 * and along those dry edges; through the middle, behind the band, the new page shows. Where an
 * earlier stroke has already opened the page, a later one's front still sweeps across, but its
 * dry edges lay no paint.
 *
 * Pixels well inside a splat or a stroke's open middle skip the noise and the shape altogether.
 */
private val SKSL = """
uniform shader image;
uniform int count;
// Per switch and splat: centre x, y, radius, and a radius past which nothing of it reaches.
uniform float4 splats[${Waves * Splats}];
// Per switch and splat: its body's three lobe phases.
uniform float4 lobes[${Waves * Splats}];
// Per switch, splat and finger: angle, half-width at the root, length (a share of the splat's
// radius), and the radius of its end drop in pixels.
uniform float4 fingers[${Waves * Splats * Fingers}];
// Per switch and stroke: start x, y, angle, half-width.
uniform float4 strokes[${Waves * Strokes}];
// Per switch and stroke: path length, how far the front has got, bow, bristle seed.
uniform float4 fronts[${Waves * Strokes}];
// Per switch: its paper, and how far the rest has faded into the new page.
uniform float4 papers[$Waves];
uniform float fades[$Waves];
uniform float dp;

const float PI = 3.14159265;

float hash(float2 v) {
    return fract(sin(dot(v, float2(12.9898, 78.233))) * 43758.5453);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), f.x),
               mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x), f.y);
}

float lobe(float th, float4 l) {
    return 1.0 + 0.07 * sin(3.0 * th + l.x) + 0.05 * sin(5.0 * th + l.y) + 0.03 * sin(11.0 * th + l.z);
}

half4 main(float2 p) {
    float hole = 0.0;
    float4 ink = float4(0.0);
    for (int i = 0; i < $Waves; i++) {
        if (i >= count) break;
        float4 paper = papers[i];

        for (int k = 0; k < $Splats; k++) {
            float4 s = splats[i * $Splats + k];
            float2 d = p - s.xy;
            float dist = length(d);
            if (s.z > 0.0 && dist < s.w) {
                float c = 1.0;
                if (dist > s.z * 0.84 - 4.0 * dp) {
                    float4 l = lobes[i * $Splats + k];
                    float th = atan(d.y, d.x);
                    float r = lobe(th, l);
                    float dr = 0.21 * cos(3.0 * th + l.x) + 0.25 * cos(5.0 * th + l.y) + 0.33 * cos(11.0 * th + l.z);
                    float drops = -1.0e9;
                    for (int j = 0; j < $Fingers; j++) {
                        float4 f = fingers[(i * $Splats + k) * $Fingers + j];
                        float delta = mod(th - f.x + PI, 2.0 * PI) - PI;
                        float x = abs(delta) / f.y;
                        if (x < 1.0) {
                            r += f.z * (1.0 - x) * (1.0 - x);
                            dr -= f.z * 2.0 * (1.0 - x) * sign(delta) / f.y;
                        }
                        if (f.w > 0.0) {
                            float2 at = s.xy + float2(cos(f.x), sin(f.x)) * (s.z * (lobe(f.x, l) + f.z));
                            drops = max(drops, f.w - length(p - at));
                        }
                    }
                    float slope = s.z * dr / max(dist, 1.0);
                    float sd = max((s.z * r - dist) / sqrt(1.0 + slope * slope), drops);
                    if (abs(sd) < 6.0 * dp) {
                        sd += (noise(p / (14.0 * dp)) - 0.5) * 3.5 * dp
                            + (noise(p / (4.0 * dp) + 17.0) - 0.5) * 1.6 * dp
                            + (noise(p / (1.6 * dp) + 41.0) - 0.5) * 0.8 * dp;
                    }
                    c = smoothstep(-0.7, 0.7, sd);
                }
                ink = ink * (1.0 - c) + paper * c;
                hole = max(hole, c);
            }
        }

        // Where this switch's earlier strokes have opened the page. A later stroke's front still
        // sweeps across it (the page opens again behind it), but its dry edges don't paint there,
        // or they'd leave streaks over the finished page.
        float opened = 0.0;
        for (int k = 0; k < $Strokes; k++) {
            float4 s = strokes[i * $Strokes + k];
            float4 h = fronts[i * $Strokes + k];
            if (h.y > 0.0) {
                float2 a = float2(cos(s.z), sin(s.z));
                float2 q = p - s.xy;
                float u = dot(q, a);
                float hw = s.w;
                float x = clamp(u / h.x, 0.0, 1.0);
                float vpx = q.y * a.x - q.x * a.y - h.z * 4.0 * x * (1.0 - x);
                float v = vpx / hw;
                float av = abs(v);
                if (av < 1.1 && u < h.y + hw) {
                    // Behind the front, leaving its rounding aside.
                    float rounding = hw * ${InkPaint.FrontRound} * (1.0 - sqrt(max(1.0 - v * v, 0.0)));
                    float behind = h.y - rounding - u;
                    float c;
                    float open;
                    float front = 0.0;
                    if (av < 0.6 && behind > hw * 0.75) {
                        // Well inside the open middle.
                        c = 1.0;
                        open = 1.0;
                    } else if (behind < -hw * 0.3) {
                        c = 0.0;
                        open = 0.0;
                    } else {
                        float e = av + (noise(float2(u / (120.0 * dp), h.w)) - 0.5) * 0.12;
                        float streak = 0.65 * noise(float2(vpx / (2.6 * dp), u / (90.0 * dp) + h.w))
                                     + 0.35 * noise(float2(vpx / (7.0 * dp) + 31.0, u / (35.0 * dp) + h.w));
                        float dry = smoothstep(0.75, 1.0, e);
                        float wet = dry * 1.1 - 0.1;
                        float across = smoothstep(-0.7, 0.7, (1.0 - e) * hw) * smoothstep(wet - 0.06, wet + 0.06, streak);
                        float lag = hw * (0.12 * (noise(float2(vpx / (3.5 * dp), h.w + 7.0)) - 0.5) + 0.35 * dry * streak);
                        float b = behind - lag;
                        c = across * smoothstep(-0.7, 0.7, b);
                        float band = hw * (0.28 + 0.3 * streak);
                        float middle = 1.0 - smoothstep(-0.03, 0.03, e - 0.77 + (streak - 0.5) * 0.08);
                        float behindBand = smoothstep(-0.7, 0.7, b - band);
                        open = c * middle * behindBand;
                        front = c * middle * (1.0 - behindBand);
                    }
                    ink = ink * (1.0 - c) + paper * (front + (c - open - front) * (1.0 - opened));
                    hole = max(hole, c);
                    opened = max(opened, open);
                }
            }
        }

        // In the last moments, anything still unpainted fades into the new page.
        float f = fades[i];
        ink *= 1.0 - f;
        hole = max(hole, f);
    }
    if (hole >= 1.0) return half4(ink);
    return half4(ink + image.eval(p) * (1.0 - hole));
}
"""

private val effect: RuntimeEffect? by lazy { runCatching { RuntimeEffect.makeForShader(SKSL) }.getOrNull() }

internal actual fun inkBrush(wave: MorphWave, frames: List<InkFrame>, dpPx: Float): Brush? {
    val effect = effect ?: return null
    val count = minOf(frames.size, Waves)
    val splats = FloatArray(Waves * Splats * 4)
    val lobes = FloatArray(Waves * Splats * 4)
    val fingers = FloatArray(Waves * Splats * Fingers * 4)
    val strokes = FloatArray(Waves * Strokes * 4)
    val fronts = FloatArray(Waves * Strokes * 4)
    val papers = FloatArray(Waves * 4)
    val fades = FloatArray(Waves)
    // The newest switches, if there are more than the shader has room for.
    val shown = frames.takeLast(count)
    for (i in 0 until count) {
        val frame = shown[i]
        val paint = frame.paint
        val layout = frame.layout
        paint.splats.forEachIndexed { k, s ->
            val n = i * Splats + k
            val rest = layout.radii[k]
            val radius = paint.radius(s, rest, frame.t)
            val out = paint.fingersOut(s, frame.t)
            var farthest = 0f
            s.fingers.forEachIndexed { j, f ->
                val m = (n * Fingers + j) * 4
                val length = f.reach * rest * out
                val tip = f.tip * rest * out
                fingers[m] = f.angle
                fingers[m + 1] = f.width
                fingers[m + 2] = if (radius > 0f) length / radius else 0f
                fingers[m + 3] = tip
                farthest = max(farthest, length + 2 * tip)
            }
            val centre = layout.centres[k]
            splats[n * 4] = centre.x
            splats[n * 4 + 1] = centre.y
            splats[n * 4 + 2] = radius
            splats[n * 4 + 3] = radius * 1.16f + farthest + 6f * dpPx
            for (j in 0 until 3) lobes[n * 4 + j] = s.phases[j]
        }
        layout.strokes.forEachIndexed { k, stroke ->
            val n = (i * Strokes + k) * 4
            strokes[n] = stroke.start.x
            strokes[n + 1] = stroke.start.y
            strokes[n + 2] = stroke.angle
            strokes[n + 3] = stroke.half
            fronts[n] = stroke.length
            fronts[n + 1] = stroke.head(frame.t)
            fronts[n + 2] = stroke.bend
            fronts[n + 3] = stroke.grain
        }
        val paper = frame.paper
        papers[i * 4] = paper.red * paper.alpha
        papers[i * 4 + 1] = paper.green * paper.alpha
        papers[i * 4 + 2] = paper.blue * paper.alpha
        papers[i * 4 + 3] = paper.alpha
        fades[i] = frame.fade
    }
    val builder = RuntimeShaderBuilder(effect)
    builder.child("image", wave.imageShader())
    builder.uniform("count", count)
    builder.uniform("splats", splats)
    builder.uniform("lobes", lobes)
    builder.uniform("fingers", fingers)
    builder.uniform("strokes", strokes)
    builder.uniform("fronts", fronts)
    builder.uniform("papers", papers)
    builder.uniform("fades", fades)
    builder.uniform("dp", dpPx)
    return ShaderBrush(builder.makeShader().asComposeShader())
}
