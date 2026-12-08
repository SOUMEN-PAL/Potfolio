package com.devbot.potfolio.motion

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * The way into the manga page, staged like a splash page (worked out first as a three.js
 * prototype, then drawn here with Skia, so it costs no extra download and no second GPU context):
 *
 * 1. Three slashes cross the sheet, left, right, left, each jolting the camera; one frame inverts.
 * 2. The sheet cracks along the cuts into four slabs, inked borders and white gutters opening.
 * 3. The slabs blast apart in perspective, each tumbling on its own axis; a face turned from the
 *    light shades in screentone, and a back shows the print faintly through the paper.
 * 4. Behind them is a montage of slanted strips, each a different close-up opening in turn: a
 *    cold, swept stare on tone; eyes wide awake in a black strip; half-lidded resolve, scarred and
 *    circled by red cuts, over speed lines; wide eyes of shock with pinprick pupils. In the middle strip the hero eye snaps open and awakens: a red pulse, rings
 *    rippling out and turning against each other, three brush cuts (the three slashes) orbiting the
 *    pupil faster and faster. Then its red-ringed pupil dilates until the manga page, live
 *    underneath, fills the screen.
 *
 * Times are in seconds of a [Duration]-long run. The scene is a page of height 2 "world units"
 * seen by a 35° camera, as in the prototype; one world unit is half the screen's height.
 */
internal class EyeCut(seed: Int) {
    private val boilSeed = seed * 31f

    /**
     * Draws the run at [progress]. Until [flipped] (the impact frame) the page underneath is the
     * live drafting sheet and only the blades are drawn over it, so nothing on it shifts; from the
     * impact on, the snapshot stands in for it and the whole scene is drawn.
     */
    fun draw(scope: DrawScope, snapshot: ImageBitmap, progress: Float, flipped: Boolean) = with(scope) {
        val t = progress * Duration
        val w = size.width
        val h = size.height
        val unit = h / 2
        val center = Offset(w / 2, h / 2)

        // The camera: a lean in from the impact, a jolt on each hit, then a long push with a little roll.
        val lean = if (flipped) easeOut3(window(t, Impact, Impact + 0.15f)) else 0f
        val push = easeInOut3(window(t, 0.45f, Duration))
        var jx = 0f
        var jy = 0f
        var jr = 0f
        for ((at, dx, dy) in Jolts) {
            val dt = t - at
            if (dt > 0f) {
                val k = 0.016f * exp(-dt / 0.045f) * cos(dt * 2 * PI.toFloat() * 16)
                jx += dx * k
                jy += dy * k
                jr += dx * k * 0.25f
            }
        }
        val camera = Camera(
            x = jx * unit,
            y = -jy * unit,
            z = (Focal * (1 - 0.045f * lean) - 1.7f * push) * unit,
            focal = Focal * unit,
            roll = jr + 0.05f * push,
            center = center,
        )

        if (!flipped) {
            drawSlashes(t, w, h, camera, unit)
            return@with
        }

        val pieces = pieces(w, h)
        val crack = easeOut3(window(t, 0.36f, 0.58f))

        // The backdrop: paper, focus lines and the eye, with the pupil open onto the live page.
        drawBackdrop(t, w, h)

        if (crack <= 0f) {
            // Until it cracks, the sheet is one piece: four abutting slabs would show their seams.
            drawWholeSheet(snapshot, camera, w, h)
        } else {
            // The slabs, farthest first.
            pieces.mapIndexed { i, piece -> piece to slabPose(i, piece, t, crack, unit) }
                .sortedBy { (_, pose) -> pose.position.z }
                .forEach { (piece, pose) -> drawSlab(snapshot, piece, pose, camera, crack, unit) }
        }

        drawSlashes(t, w, h, camera, unit)

        // The impact frame: everything on screen, inverted.
        if (t >= 0.33f && t < 0.37f) drawRect(Color.White, blendMode = BlendMode.Difference)
    }

    // ---- The pieces ---------------------------------------------------------------------

    /** One piece of the cut sheet: its outline on screen (as points and as a path) and its centroid. */
    private class Piece(val outline: List<Offset>, val centroid: Offset) {
        val path = polygon(outline)
    }

    private var cachedSize = 0f to 0f
    private var cachedPieces: List<Piece> = emptyList()

    /** The sheet cut along the three [Cuts], top piece first. */
    private fun pieces(w: Float, h: Float): List<Piece> {
        if (cachedSize == (w to h)) return cachedPieces
        var polys = listOf(listOf(Offset(0f, 0f), Offset(w, 0f), Offset(w, h), Offset(0f, h)))
        for (cut in Cuts) {
            val a = cut.a(w, h)
            val b = cut.b(w, h)
            polys = polys.flatMap { poly ->
                val (p, n) = split(poly, a, b)
                if (abs(area(p)) > 1f && abs(area(n)) > 1f) listOf(p, n) else listOf(poly)
            }
        }
        cachedPieces = polys
            .map { poly -> Piece(poly, Offset(poly.sumOf { it.x.toDouble() }.toFloat() / poly.size, poly.sumOf { it.y.toDouble() }.toFloat() / poly.size)) }
            .sortedBy { it.centroid.y }
        cachedSize = w to h
        return cachedPieces
    }

    /** Where a slab is at [t]: its rotation, and its centre relative to the screen's centre (px, z towards the viewer). */
    private class Pose(val rotation: Mat3, val position: V3)

    private fun slabPose(i: Int, piece: Piece, t: Float, crack: Float, unit: Float): Pose {
        val f = Flights[i % Flights.size]
        val blast = window(t, 0.58f + f.delay, 2.05f)
        val go = 1 - (1 - blast).pow(1.7f)
        // Out from the middle of the sheet, in world units with y up as the prototype has it.
        val cx = (piece.centroid.x - cachedSize.first / 2) / unit
        val cy = -(piece.centroid.y - cachedSize.second / 2) / unit
        val len = hypot(cx, cy)
        val ox = if (len > 0.1f) cx / len else 0f
        val oy = if (len > 0.1f) cy / len else 1f
        val reach = 0.035f * crack + f.dist * go
        val wx = cx + ox * reach
        val wy = cy + oy * reach
        val wz = f.dz * go + 0.04f * crack
        val angle = f.angle * (0.03f * crack + easeOut3(blast) * 0.97f)
        // The prototype's y is up and the screen's is down: mirroring y turns an axis's rotation the other way.
        val pageWidth = 2 * cachedSize.first / cachedSize.second
        val raw = f.axis(pageWidth)
        val axis = V3(raw.x, -raw.y, raw.z).normalized()
        return Pose(Mat3.rotation(axis, -angle), V3(wx * unit, -wy * unit, wz * unit))
    }

    // ---- Drawing a slab -----------------------------------------------------------------

    // Drawing allocates nothing per frame that it can keep: the snapshot's brush, each piece's
    // outline and scratch paths are made once and reused (rewound, not reset).
    private var snapshotBrush: ShaderBrush? = null
    private var brushFor: ImageBitmap? = null
    private val scratch = Path()
    private val scratchOutline = Path()

    private fun brushOf(snapshot: ImageBitmap): ShaderBrush {
        if (brushFor !== snapshot) {
            snapshotBrush = ShaderBrush(ImageShader(snapshot))
            brushFor = snapshot
        }
        return snapshotBrush!!
    }

    private fun Path.setPolygon(points: List<Offset>): Path {
        rewind()
        points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        close()
        return this
    }

    private fun DrawScope.drawSlab(snapshot: ImageBitmap, piece: Piece, pose: Pose, camera: Camera, crack: Float, unit: Float) {
        val thick = Thickness * unit
        val local = piece.outline.map { it - piece.centroid }
        val front = local.map { pose.rotation * V3(it.x, it.y, 0f) + pose.position }
        val back = local.map { pose.rotation * V3(it.x, it.y, -thick) + pose.position }
        // Past the camera, or nearly: nothing sensible to draw.
        if ((front + back).any { camera.z - it.z < unit * 0.08f }) return
        val camPos = V3(camera.x, camera.y, camera.z)
        val normal = pose.rotation * V3(0f, 0f, 1f)
        val faceCentre = pose.position
        val frontVisible = normal.dot(camPos - faceCentre) > 0

        // The cut edges: solid ink, the ones facing the camera.
        val clockwise = area(local) > 0
        for (j in local.indices) {
            val k = (j + 1) % local.size
            val edge = local[k] - local[j]
            val outward = if (clockwise) V3(-edge.y, edge.x, 0f) else V3(edge.y, -edge.x, 0f)
            val n = pose.rotation * outward
            val mid = (front[j] + front[k] + back[j] + back[k]) * 0.25f
            if (n.dot(camPos - mid) <= 0) continue
            drawPath(scratch.setPolygon(listOf(front[j], front[k], back[k], back[j]).map { camera.project(it) }), SlabInk)
        }

        val face = if (frontVisible) front else back
        val outline = scratchOutline.setPolygon(face.map { camera.project(it) })
        val lam = (if (frontVisible) normal else -normal).dot(Light)
        val dark = smoothstep(0.04f, 0.9f, 1 - (lam / Light.z).coerceIn(0f, 1f))
        val depth = if (frontVisible) 0f else -thick

        // The face: the snapshot mapped onto it in perspective, painted through the piece's outline
        // with an image shader rather than clipped (a clip there would cost a mask every frame);
        // the back is paper with the print showing through.
        val image = faceMatrix(piece, pose, camera, depth)
        val brush = brushOf(snapshot)
        withTransform({ transform(image) }) {
            if (frontVisible) {
                drawPath(piece.path, brush)
            } else {
                drawPath(piece.path, SlabPaper)
                drawPath(piece.path, brush, alpha = 0.14f)
            }
        }
        // Turned from the light, the face darkens in screentone, dots set square to the screen.
        val cover = if (frontVisible) dark * 0.85f else 0.3f + 0.55f * dark
        val tone = toneBrush(5f * density, cover, SlabInk)
        if (cover > 0.01f && tone != null) drawPath(outline, tone)
        // The panel border, inked in as the sheet cracks: a line along each edge, not a stroked path.
        if (crack > 0f) {
            val corners = face.map { camera.project(it) }
            for (j in corners.indices) drawLine(SlabInk, corners[j], corners[(j + 1) % corners.size], 0.036f * unit * crack, StrokeCap.Square)
        }
    }

    private var wholeSheet: Piece? = null

    /** The snapshot as one flat sheet under the camera, before the cuts open. */
    private fun DrawScope.drawWholeSheet(snapshot: ImageBitmap, camera: Camera, w: Float, h: Float) {
        val sheet = wholeSheet?.takeIf { it.outline[2] == Offset(w, h) }
            ?: Piece(listOf(Offset(0f, 0f), Offset(w, 0f), Offset(w, h), Offset(0f, h)), Offset(w / 2, h / 2)).also { wholeSheet = it }
        val image = faceMatrix(sheet, Pose(Identity, V3(0f, 0f, 0f)), camera, 0f)
        withTransform({ transform(image) }) { drawImage(snapshot) }
    }

    /** The perspective that maps the snapshot's pixels onto a slab face at [depth] along the slab's normal. */
    private fun faceMatrix(piece: Piece, pose: Pose, camera: Camera, depth: Float): Matrix {
        val r = pose.rotation
        val p = pose.position + r * V3(0f, 0f, depth)
        val f = camera.focal
        // Snapshot pixel -> slab plane (x, y, 1), relative to the piece's centroid.
        val pre = Mat3(floatArrayOf(1f, 0f, -piece.centroid.x, 0f, 1f, -piece.centroid.y, 0f, 0f, 1f))
        // Slab plane -> camera, before the divide: (X', Y', W').
        val proj = Mat3(
            floatArrayOf(
                f * r[0, 0], f * r[0, 1], f * (p.x - camera.x),
                f * r[1, 0], f * r[1, 1], f * (p.y - camera.y),
                -r[2, 0], -r[2, 1], camera.z - p.z,
            ),
        )
        val c = cos(camera.roll)
        val s = sin(camera.roll)
        val post = Mat3(floatArrayOf(c, -s, camera.center.x, s, c, camera.center.y, 0f, 0f, 1f))
        val hm = post * proj * pre
        return Matrix().apply {
            values[Matrix.ScaleX] = hm[0, 0]
            values[Matrix.SkewX] = hm[0, 1]
            values[Matrix.TranslateX] = hm[0, 2]
            values[Matrix.SkewY] = hm[1, 0]
            values[Matrix.ScaleY] = hm[1, 1]
            values[Matrix.TranslateY] = hm[1, 2]
            values[Matrix.Perspective0] = hm[2, 0]
            values[Matrix.Perspective1] = hm[2, 1]
            values[Matrix.Perspective2] = hm[2, 2]
        }
    }

    // ---- The slashes --------------------------------------------------------------------

    private fun DrawScope.drawSlashes(t: Float, w: Float, h: Float, camera: Camera, unit: Float) {
        val life = window(t, 0.37f, 0.47f)
        if (life >= 1f) return
        Cuts.forEachIndexed { i, cut ->
            val (from, to) = SlashTimes[i]
            if (t <= from) return@forEachIndexed
            val head = easeOut3(window(t, from, to)) * 1.15f
            var start = cut.a(w, h)
            var end = cut.b(w, h)
            if (cut.entersFrom > 0) start = end.also { end = start }
            // A little past both edges, like the prototype's blade.
            val dir = (end - start) / (end - start).getDistance()
            start -= dir * (0.06f * w)
            end += dir * (0.06f * w)
            val length = (end - start).getDistance()
            val halfWidth = 0.055f * unit
            val steps = 16
            fun widthAt(k: Int): Float {
                val sAlong = k / steps.toFloat()
                val tail = smoothstep(0f, 0.3f, sAlong) * (1 - smoothstep(0.82f, 1f, sAlong))
                val tip = smoothstep(0f, 0.1f, head - sAlong)
                return (tail * tip).pow(0.6f) * (1 - life)
            }
            fun at(k: Int): Offset {
                val o = start + dir * (length * k / steps)
                return camera.project(V3(o.x - w / 2, o.y - h / 2, 0f))
            }
            // The blade as a run of round-capped strokes, ink with a white-hot core.
            strokeRun(steps, SlabInk, ::at) { k -> 2 * halfWidth * widthAt(k) }
            strokeRun(steps, Color.White, ::at) { k -> 2 * halfWidth * widthAt(k) * 0.62f }
        }
    }

    // ---- The backdrop: a montage of eyes ------------------------------------------------

    /** What fills a strip of the montage. */
    private enum class Ground { Paper, Tone, Ink, Speed }

    /**
     * Who is looking out of a strip: a cold stare, eyes wide awake in the dark, half-lidded resolve,
     * a shock, or the hero eye in the middle.
     */
    private enum class Gaze { Cold, Wide, Resolve, Shock, Hero }

    private enum class Brow { None, Angry, Straight, Raised }

    /** A panel border across the screen: its height at the left edge and at the right, as shares of the height. */
    private class Border(val left: Float, val right: Float) {
        fun y(x: Float, w: Float, h: Float) = (left + (right - left) * x / w) * h
    }

    /** One panel of the montage, between two borders that each run at their own angle. */
    private class Strip(val top: Border, val bottom: Border, val ground: Ground, val gaze: Gaze)

    /**
     * How an eye is inked, in eye units with y up: half its width, how high the upper lid arches
     * and how deep the lower one dips, how far its outer corner sweeps up ([tilt]), the lash line's
     * heaviest weight and how far it flicks past the outer corner, whether a crease shows, the
     * iris's radius, how far it sinks under the upper lid, the pupil, and the brow; and where a
     * strip puts the pair ([spread], a share of the width) and how big ([size]).
     */
    private class EyeShape(
        val half: Float, val upper: Float, val lower: Float, val tilt: Float,
        val lash: Float, val flick: Float, val crease: Boolean,
        val iris: Float, val irisDrop: Float, val pupil: Float, val brow: Brow,
        val spread: Float, val size: Float,
    )

    private fun shapeOf(gaze: Gaze) = when (gaze) {
        Gaze.Cold -> EyeShape(0.72f, 0.15f, 0.085f, 0.15f, 0.06f, 0.17f, crease = false, iris = 0.19f, irisDrop = 0.04f, pupil = 0f, brow = Brow.Angry, spread = 0.24f, size = 1f)
        Gaze.Wide -> EyeShape(0.58f, 0.31f, 0.24f, 0f, 0.035f, 0.06f, crease = true, iris = 0.2f, irisDrop = 0f, pupil = 0.06f, brow = Brow.None, spread = 0.2f, size = 0.95f)
        Gaze.Resolve -> EyeShape(0.68f, 0.13f, 0.16f, 0.04f, 0.065f, 0.1f, crease = true, iris = 0.22f, irisDrop = 0.07f, pupil = 0.075f, brow = Brow.Straight, spread = 0.22f, size = 1f)
        Gaze.Shock -> EyeShape(0.6f, 0.3f, 0.25f, -0.05f, 0.025f, 0.04f, crease = false, iris = 0.13f, irisDrop = 0f, pupil = 0.022f, brow = Brow.Raised, spread = 0.18f, size = 0.92f)
        Gaze.Hero -> EyeShape(EyeHalfWidth, 0.27f, 0.165f, 0.09f, 0.045f, 0.1f, crease = true, iris = 0.205f, irisDrop = 0.02f, pupil = 0.075f, brow = Brow.None, spread = 0f, size = 1f)
    }

    /**
     * An eye opening as animation does it, in held drawings rather than a smooth tween: shut, a
     * slit, a snap past open, then open. Each eye's shapes change three times, not every frame.
     */
    private fun snapOpen(t: Float, start: Float): Float {
        val p = window(t, start, start + 0.2f)
        return when {
            p <= 0f -> 0f
            p < 0.34f -> 0.3f
            p < 0.67f -> 1.12f
            else -> 1f
        }
    }

    /**
     * Behind the slabs, a montage of close-ups: wedge panels, each border at its own angle, each
     * holding a glare; in the middle the hero eye awakens, then opens its pupil onto the manga page.
     */
    private fun DrawScope.drawBackdrop(t: Float, w: Float, h: Float) {
        val heroStrip = Montage.first { it.gaze == Gaze.Hero }
        val heroTop = heroStrip.top.y(w / 2, w, h)
        val heroBottom = heroStrip.bottom.y(w / 2, w, h)
        val heroCentre = Offset(w * 0.5f, (heroTop + heroBottom) / 2 + (heroBottom - heroTop) * 0.06f)
        // The hero eye's unit: sized to its panel, or narrower on a narrow screen.
        val u = min((heroBottom - heroTop) * 1.5f, w / 1.6f)
        val lid = snapOpen(t, 0.48f)
        val dil = window(t, 1.15f, 2.2f)
        val heroIris = irisCentreOf(heroCentre, u, shapeOf(Gaze.Hero).tilt, false, shapeOf(Gaze.Hero).irisDrop)
        // At the end the pupil must reach every corner.
        val corner = maxOf(
            hypot(heroIris.x, heroIris.y), hypot(w - heroIris.x, heroIris.y),
            hypot(heroIris.x, h - heroIris.y), hypot(w - heroIris.x, h - heroIris.y),
        )
        val cover = corner / (u * 0.86f)
        val pupil = (0.075f - 0.015f * easeOut3(window(t, 0.6f, 1.0f))) + (cover - 0.06f) * dil.pow(2.3f)
        val reveal = if (dil > 0f) pupil * (1 - 0.14f * (1 - dil)) - 0.012f - 0.02f * (1 - dil) else -1f
        // The hero eye awakens once it is open, and its marks spin up until the pupil swallows them.
        val awaken = smoothstep(0.72f, 0.98f, t)
        val spinUp = (t - 0.72f).coerceAtLeast(0f)
        val spin = 7f * spinUp * spinUp + 1.5f * spinUp

        val hole = Path().apply { if (reveal > 0f) addOval(Rect(heroIris, reveal * u)) }
        clipPath(hole, ClipOp.Difference) {
            drawRect(SlabPaper)
            var order = 0
            Montage.forEachIndexed { index, strip ->
                val band = stripPath(index, strip, w, h)
                drawGround(band, strip, t, w, h)
                // Each panel is a convex quad: a clip Skia does analytically, with no mask.
                clipPath(band) {
                    if (strip.gaze == Gaze.Hero) {
                        // Focus lines, drawn per pixel by a shader through the panel (no geometry).
                        focusBrush(heroCentre, u * 0.75f, floor(t * 12) + boilSeed, SlabInk)?.let { drawPath(band, it) }
                        drawEye(HeroId, heroCentre, u, lid, mirror = false, gaze = Gaze.Hero, pupil = pupil, awaken = awaken, spin = spin)
                    } else {
                        // Tight close-ups, cropped by their panel; a pair sized to the panel where it sits.
                        val shape = shapeOf(strip.gaze)
                        fun top(x: Float) = strip.top.y(x, w, h).coerceIn(0f, h)
                        fun bottom(x: Float) = strip.bottom.y(x, w, h).coerceIn(0f, h)
                        val xs = listOf(w / 2 - w * shape.spread, w / 2 + w * shape.spread)
                        val local = xs.map { bottom(it) - top(it) }.average().toFloat().coerceAtMost(0.22f * h)
                        val eu = min(local * 1.6f, w * 0.25f) * shape.size
                        val eyeLid = snapOpen(t, 0.5f + 0.07f * order)
                        xs.forEachIndexed { side, x ->
                            // A little below the panel's middle, so the brows stay in frame.
                            val y = (top(x) + bottom(x)) / 2 + local * 0.14f
                            drawEye(index * 2 + side, Offset(x, y), eu, eyeLid, mirror = side == 1, gaze = strip.gaze, pupil = shape.pupil, awaken = 1f, spin = t * 2.5f)
                        }
                        order++
                    }
                }
            }
            // The gutters: a strip of paper between two ink rules, along each border.
            for (k in 1 until Montage.size) {
                val b = Montage[k].top
                val a = Offset(-w * 0.1f, b.y(-w * 0.1f, w, h))
                val c = Offset(w * 1.1f, b.y(w * 1.1f, w, h))
                val gap = 0.007f * h
                drawLine(SlabInk, a, c, gap * 2 + 0.008f * h)
                drawLine(SlabPaper, a, c, gap * 2)
            }
            // The hero's pupil, ringed in red, over the panels, so it can break out of them as it dilates.
            drawPupil(heroIris, pupil, u, lid)
            drawAwakening(t, heroIris, pupil, u, awaken, spin, fade = 1 - (dil * 2.5f).coerceIn(0f, 1f))
            val catchA = (1 - (dil * 4).coerceIn(0f, 1f)) * lid.coerceIn(0f, 1f)
            if (catchA > 0f) drawHighlights(heroIris, 0.205f * u, mirror = false, alpha = catchA)
        }
    }

    private val stripPaths = HashMap<Int, Path>()
    private var stripsFor = 0f to 0f

    /** A panel's outline: a quad well past the screen's sides, made once per screen size. */
    private fun stripPath(index: Int, strip: Strip, w: Float, h: Float): Path {
        if (stripsFor != (w to h)) {
            stripPaths.clear()
            stripsFor = w to h
        }
        return stripPaths.getOrPut(index) {
            val x0 = -w * 0.5f
            val x1 = w * 1.5f
            polygon(listOf(Offset(x0, strip.top.y(x0, w, h)), Offset(x1, strip.top.y(x1, w, h)), Offset(x1, strip.bottom.y(x1, w, h)), Offset(x0, strip.bottom.y(x0, w, h))))
        }
    }

    /** A panel's ground, painted through its outline (no clip needed). */
    private fun DrawScope.drawGround(band: Path, strip: Strip, t: Float, w: Float, h: Float) {
        when (strip.ground) {
            Ground.Paper -> Unit
            Ground.Tone -> toneBrush(5f * density, if (strip.top.left < 0f) 0.2f else 0.4f, SlabInk)?.let { drawPath(band, it) }
            Ground.Ink -> drawPath(band, SlabInk)
            Ground.Speed -> {
                // Speed lines along the panel's own slant, drawn per pixel, reshuffled twelve times a second.
                val slope = ((strip.top.right - strip.top.left) + (strip.bottom.right - strip.bottom.left)) / 2 * h / w
                speedBrush(slope, w, density, floor(t * 12) + boilSeed, SlabInk)?.let { drawPath(band, it) }
            }
        }
    }

    /** Where an eye's iris sits, for the eye drawn at [centre]: a touch towards the nose, sunk by [drop]. */
    private fun irisCentreOf(centre: Offset, u: Float, tilt: Float, mirror: Boolean, drop: Float = 0f): Offset {
        val ex = if (mirror) -0.03f else 0.03f
        val ey = 0.005f - drop
        val px = cos(tilt) * ex + sin(tilt) * ey
        val py = -sin(tilt) * ex + cos(tilt) * ey
        return Offset(centre.x + px * u, centre.y - py * u)
    }

    /**
     * Draws a curve as a run of short round-capped lines of varying width. Skia draws each as a
     * plain analytic shape and batches them; the slashes use it, since they change every frame.
     */
    private fun DrawScope.strokeRun(count: Int, color: Color, point: (Int) -> Offset, width: (Int) -> Float) {
        var prev = point(0)
        var prevW = width(0)
        for (i in 1..count) {
            val next = point(i)
            val w = width(i)
            val mid = (prevW + w) / 2
            if (mid > 0.3f) drawLine(color, prev, next, mid, StrokeCap.Round)
            prev = next
            prevW = w
        }
    }

    /**
     * One eye's inked shapes, kept until its lids snap to a new drawing: the almond (convex), the
     * shadow under the lid, the tapered lash line with its flick, the broken lower lid, the crease
     * and the brow. Each is a filled outline, so its weight can swell and taper like a brush line.
     */
    private class EyeInk(
        val key: List<Any>,
        val almond: Path, val shadow: Path, val lash: Path, val lower: Path,
        val crease: Path?, val brow: Path?, val iris: Offset,
    )

    private val eyeInks = HashMap<Int, EyeInk>()
    private val irisBrushes = HashMap<Int, Pair<List<Any>, Brush?>>()

    /** Eye space (y up, in [u]) to the screen, tilted, and mirrored for a right eye. */
    private fun toEyeScreen(centre: Offset, u: Float, tilt: Float, mirror: Boolean, ex0: Float, ey: Float): Offset {
        val ex = if (mirror) -ex0 else ex0
        val ct = cos(tilt)
        val st = sin(tilt)
        return Offset(centre.x + (ct * ex + st * ey) * u, centre.y - (-st * ex + ct * ey) * u)
    }

    private fun eyeInk(id: Int, centre: Offset, u: Float, lid: Float, mirror: Boolean, gaze: Gaze, shape: EyeShape): EyeInk {
        val key = listOf(centre, u, lid, mirror, gaze)
        eyeInks[id]?.let { if (it.key == key) return it }
        val tilt = if (mirror) -shape.tilt else shape.tilt
        fun at(ex: Float, ey: Float) = toEyeScreen(centre, u, tilt, mirror, ex, ey)
        val half = shape.half
        fun sx(x: Float) = (1 - (x / half) * (x / half)).coerceIn(0f, 1f)
        val arch = if (gaze == Gaze.Resolve) 0.45f else 0.8f
        fun up(x: Float) = mix(0.012f * sx(x), shape.upper * sx(x).pow(arch), lid)
        fun lo(x: Float) = mix(0.009f * sx(x), -shape.lower * sx(x).pow(1.25f), lid)
        val n = 24
        // x runs from the inner corner (+half, by the nose) to the outer (-half).
        fun xAt(i: Int, from: Float, to: Float) = from + (to - from) * i / n
        val almond = polygon(List(n + 1) { at(xAt(it, -half, half), up(xAt(it, -half, half))) } + List(n + 1) { at(xAt(it, half, -half), lo(xAt(it, half, -half))) })
        // The lash line: thin at the inner corner, heaviest over the outer third, then a flick.
        fun weight(x: Float) = shape.lash * (0.15f + 0.85f * smoothstep(half, -0.4f * half, x))
        val lashTop = List(n + 1) { xAt(it, half, -half).let { x -> at(x, up(x) + weight(x)) } }
        val flick = at(-half - shape.flick, up(-half) + shape.lash * 0.6f + shape.flick * 0.45f)
        val lashBottom = List(n + 1) { xAt(it, -half, half).let { x -> at(x, up(x) - 0.004f) } }
        val lash = polygon(lashTop + flick + lashBottom)
        // The lower lid: only its outer part, tapering away towards the nose.
        val lowerTo = half * 0.2f
        fun lowWeight(x: Float) = 0.016f * (1 - smoothstep(-half, lowerTo, x)) + 0.002f
        val lower = polygon(List(n + 1) { xAt(it, -half, lowerTo).let { x -> at(x, lo(x)) } } + List(n + 1) { xAt(it, lowerTo, -half).let { x -> at(x, lo(x) - lowWeight(x)) } })
        // The lid's shadow on the eyeball, a band under the lash line.
        val depth = if (gaze == Gaze.Resolve) 0.12f else 0.085f
        val shadow = polygon(List(n + 1) { xAt(it, -half, half).let { x -> at(x, up(x)) } } + List(n + 1) { xAt(it, half, -half).let { x -> at(x, up(x) - depth * sx(x) * lid.coerceIn(0f, 1f)) } })
        // The crease above the lid: a fine line, tapering at both ends.
        val crease = if (shape.crease && lid > 0.5f) {
            val from = -half * 0.85f
            val to = half * 0.35f
            fun cy(x: Float) = up(x) + (if (gaze == Gaze.Resolve) 0.05f else 0.08f) * sx(x).pow(0.6f)
            fun cw(i: Int) = 0.009f * sin(PI.toFloat() * i / n)
            polygon(List(n + 1) { xAt(it, from, to).let { x -> at(x, cy(x) + cw(it)) } } + List(n + 1) { i -> (n - i).let { j -> xAt(j, from, to).let { x -> at(x, cy(x)) } } })
        } else {
            null
        }
        val brow = browInk(shape.brow, ::at)
        return EyeInk(key, almond, shadow, lash, lower, crease, brow, irisCentreOf(centre, u, tilt, mirror, shape.irisDrop)).also { eyeInks[id] = it }
    }

    /** A brow as a brush stroke: square where it starts by the nose, tapering to a point outward. */
    private fun browInk(brow: Brow, at: (Float, Float) -> Offset): Path? {
        if (brow == Brow.None) return null
        val n = 16
        val top = ArrayList<Offset>()
        val bottom = ArrayList<Offset>()
        for (i in 0..n) {
            val f = i / n.toFloat()
            val (x, y, thick) = when (brow) {
                Brow.Angry -> Triple(mix(0.62f, -0.78f, f), mix(0.25f, 0.5f, f) + 0.05f * sin(f * PI.toFloat()), 0.1f * (1 - f).pow(0.8f) + 0.004f)
                Brow.Straight -> Triple(mix(0.62f, -0.78f, f), mix(0.23f, 0.27f, f) + 0.02f * sin(f * PI.toFloat()), 0.085f * (1 - f * f) + 0.004f)
                else -> Triple(mix(0.55f, -0.72f, f), mix(0.42f, 0.38f, f) + 0.13f * sin(f * PI.toFloat()), 0.032f * (1 - f) + 0.004f)
            }
            top += at(x, y + thick)
            bottom += at(x, y)
        }
        return polygon(top + bottom.asReversed())
    }

    /**
     * One eye, inked: the white, the iris in its gaze's style (flat, hard-edged regions: no noise),
     * its highlights, the lid's shadow in screentone, then the lash line, lower lid, crease and brow.
     * The white and the iris are painted through the almond (convex), so nothing is clipped. The
     * hero's pupil and highlights are drawn by [drawBackdrop], over the panels.
     */
    private fun DrawScope.drawEye(id: Int, centre: Offset, u: Float, lid: Float, mirror: Boolean, gaze: Gaze, pupil: Float, awaken: Float, spin: Float) {
        val shape = shapeOf(gaze)
        val ink = eyeInk(id, centre, u, lid, mirror, gaze, shape)
        val r = shape.iris * u
        val iris = ink.iris
        val opened = lid.coerceIn(0f, 1f)

        drawPath(ink.almond, SlabPaper)
        if (gaze == Gaze.Shock) {
            // Shock: a white iris ringed in ink, the pupil shrunk to a pinprick.
            drawCircle(SlabInk, r, iris, style = Stroke(0.016f * u))
            drawCircle(SlabInk, shape.pupil * u, iris)
        } else {
            val brush = irisFor(id, gaze, iris, r, pupil * u, awaken, spin)
            if (brush != null) drawPath(ink.almond, brush) else drawCircle(SlabInk, r, iris)
        }
        toneBrush(5f * density, 0.5f, SlabInk)?.let { drawPath(ink.shadow, it) }
        if (gaze != Gaze.Hero && gaze != Gaze.Shock && opened > 0f) {
            if (gaze == Gaze.Cold) {
                // One hard glint, slanted.
                val g = iris + Offset(if (mirror) 0.3f * r else -0.3f * r, -0.35f * r)
                drawLine(SlabPaper.copy(alpha = opened), g - Offset(0.2f * r, -0.08f * r), g + Offset(0.2f * r, -0.08f * r), 0.12f * r, StrokeCap.Round)
            } else {
                drawHighlights(iris, r, mirror, opened)
            }
        }
        drawPath(ink.lower, SlabInk.copy(alpha = opened))
        drawPath(ink.lash, SlabInk)
        ink.crease?.let { drawPath(it, SlabInk.copy(alpha = opened)) }
        ink.brow?.let { drawPath(it, SlabInk) }
        if (gaze == Gaze.Shock && opened > 0.5f) {
            // Tremble lines off the outer corner.
            val tilt = if (mirror) -shape.tilt else shape.tilt
            for (k in 0..2) {
                val y = 0.16f - k * 0.15f
                drawLine(SlabInk, toEyeScreen(centre, u, tilt, mirror, -shape.half - 0.06f, y), toEyeScreen(centre, u, tilt, mirror, -shape.half - 0.18f - 0.04f * (k % 2), y + 0.03f), 0.012f * u, StrokeCap.Round)
            }
        }
    }

    /** An iris brush in [gaze]'s style; the side eyes' never change, so theirs are made once. */
    private fun irisFor(id: Int, gaze: Gaze, centre: Offset, radius: Float, pupil: Float, awaken: Float, spin: Float): Brush? {
        val (base, crescent, striae, rings, red) = when (gaze) {
            Gaze.Cold -> listOf(0.03f, 0f, 0f, 0f, 0f)
            Gaze.Wide -> listOf(0.5f, 0f, 0f, 1f, 1f)
            Gaze.Resolve -> listOf(0.1f, 0.9f, 16f, 0f, 0f)
            Gaze.Hero -> listOf(0.1f, 0.85f, 22f, awaken * 0.7f, awaken)
            Gaze.Shock -> listOf(1f, 0f, 0f, 0f, 0f)
        }
        if (gaze == Gaze.Hero) return inkIrisBrush(centre, radius, pupil, base, crescent, striae, rings, red, spin, SlabInk, SlabPaper, SpotRed)
        val want = listOf(centre, radius, pupil)
        irisBrushes[id]?.let { (key, brush) -> if (key == want) return brush }
        return inkIrisBrush(centre, radius, pupil, base, crescent, striae, rings, red, 0.6f * id, SlabInk, SlabPaper, SpotRed).also { irisBrushes[id] = want to it }
    }

    /** An eye's highlights: a big one up and towards the outer corner, a small one low and inward. */
    private fun DrawScope.drawHighlights(iris: Offset, r: Float, mirror: Boolean, alpha: Float) {
        val side = if (mirror) 1f else -1f
        drawCircle(SlabPaper.copy(alpha = alpha), 0.27f * r, iris + Offset(side * 0.32f * r, -0.34f * r))
        drawCircle(SlabPaper.copy(alpha = alpha), 0.1f * r, iris + Offset(-side * 0.36f * r, 0.3f * r))
    }

    /**
     * The awakening: a red pulse rings out from the pupil as it starts, then three red blades,
     * the transition's three slashes, turn on a ring around the pupil, faster and faster, until
     * the pupil dilates. Each blade is an arc: clean geometry on the ring, not marks across it.
     */
    private fun DrawScope.drawAwakening(t: Float, centre: Offset, pupil: Float, scale: Float, awaken: Float, spin: Float, fade: Float) {
        if (awaken <= 0f || fade <= 0f) return
        val pulse = window(t, 0.72f, 0.95f)
        if (pulse in 0.001f..0.999f) {
            val r = (pupil + 0.02f + 0.3f * easeOut3(pulse)) * scale
            drawCircle(SpotRed.copy(alpha = (1 - pulse) * fade), r, centre, style = Stroke(0.02f * scale * (1 - pulse) + 1f))
        }
        val orbit = (pupil + 0.045f) * scale
        val box = Rect(centre, orbit)
        val degrees = spin * 180f / PI.toFloat()
        val colour = SpotRed.copy(alpha = awaken * fade)
        for (k in 0 until 3) {
            val start = degrees + k * 120f
            // A blade thickening along its sweep: three overlapping arcs, each a little heavier.
            for ((share, weight) in listOf(1f to 0.006f, 0.66f to 0.011f, 0.33f to 0.016f)) {
                drawArc(colour, start + 34f * (1 - share), 34f * share, useCenter = false, topLeft = box.topLeft, size = box.size, style = Stroke(weight * scale, cap = StrokeCap.Round))
            }
        }
    }

    private fun DrawScope.drawPupil(centre: Offset, pupil: Float, scale: Float, lid: Float, alpha: Float = 1f) {
        val ring = (0.011f + pupil * 0.035f) * scale
        drawCircle(SpotRed.copy(alpha = alpha * lid.coerceIn(0f, 1f)), pupil * scale + ring, centre)
        drawCircle(SlabInk.copy(alpha = alpha), pupil * scale, centre)
    }

    // ---- Geometry -----------------------------------------------------------------------

    /** The camera: where it is (px, from the screen's centre, z towards the viewer), its focal length and roll. */
    private class Camera(val x: Float, val y: Float, val z: Float, val focal: Float, val roll: Float, val center: Offset) {
        private val c = cos(roll)
        private val s = sin(roll)

        fun project(p: V3): Offset {
            val depth = z - p.z
            val px = focal * (p.x - x) / depth
            val py = focal * (p.y - y) / depth
            return Offset(center.x + c * px - s * py, center.y + s * px + c * py)
        }
    }

    private class Cut(val ax: Float, val ay: Float, val bx: Float, val by: Float, val entersFrom: Int) {
        // Page fractions with y up, as the prototype has them; the screen's y is down.
        fun a(w: Float, h: Float) = Offset(ax * w, (1 - ay) * h)
        fun b(w: Float, h: Float) = Offset(bx * w, (1 - by) * h)
    }

    /** How one slab flies; its axis may depend on the page's width in world units (two units high). */
    private class Flight(val axis: (pageWidth: Float) -> V3, val angle: Float, val dist: Float, val dz: Float, val delay: Float)

    private companion object {
        const val Duration = 2.3f
        const val Thickness = 0.05f
        const val EyeHalfWidth = 0.66f

        /** The camera's distance for a 35° field of view over a page two units high. */
        val Focal = (1 / tan(17.5 * PI / 180)).toFloat()

        val SlabInk = Color(0xFF111113)
        val SlabPaper = Color(0xFFF6F4EE)
        val SpotRed = Color(0xFFD1291F)

        /** The light the slabs are shaded by: up and to the left, towards the viewer (screen space, y down). */
        val Light = V3(-0.35f, -0.55f, 1f).normalized()

        val Cuts = listOf(
            Cut(0f, 0.97f, 1f, 0.50f, entersFrom = -1),
            Cut(0f, 0.80f, 1f, 0.10f, entersFrom = 1),
            Cut(0f, 0.33f, 1f, 0.02f, entersFrom = -1),
        )
        /** The hero eye's slot in the per-eye caches; the side eyes use strip * 2 + side. */
        const val HeroId = 99

        // The montage's panels, top to bottom: each border at its own angle, so each panel is a
        // wedge that widens or narrows across the screen, as a page of close-ups is cut.
        val Montage = listOf(
            Strip(Border(-0.3f, -0.3f), Border(0.17f, 0.09f), Ground.Tone, Gaze.Cold),
            Strip(Border(0.17f, 0.09f), Border(0.27f, 0.36f), Ground.Ink, Gaze.Wide),
            Strip(Border(0.27f, 0.36f), Border(0.71f, 0.62f), Ground.Paper, Gaze.Hero),
            Strip(Border(0.71f, 0.62f), Border(0.81f, 0.9f), Ground.Speed, Gaze.Resolve),
            Strip(Border(0.81f, 0.9f), Border(1.3f, 1.3f), Ground.Tone, Gaze.Shock),
        )

        val SlashTimes = listOf(0.10f to 0.21f, 0.17f to 0.28f, 0.24f to 0.34f)
        val Jolts = listOf(Triple(0.15f, 1f, 0.6f), Triple(0.22f, -1f, 0.4f), Triple(0.29f, 0.7f, -1f), Triple(Impact + 0.01f, -0.8f, 0.9f))

        /** The impact frame, in seconds: the screen inverts, and the page flips under the morph. */
        const val Impact = 0.33f

        val Identity = Mat3(floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f))

        // Per slab, top to bottom: the axis it tumbles on (prototype space, y up), how far it turns,
        // how far it flies and towards the camera, and how long it waits. No two move alike. The
        // first and last tumble along the cut above and below them, so their axes follow the page.
        val Flights = listOf(
            Flight({ w -> V3(w, (0.50f - 0.97f) * 2, 0f) }, -2.1f, 1.9f, 0.55f, 0.00f),
            Flight({ V3(0.25f, 1f, 0.4f) }, 2.5f, 2.1f, 1.15f, 0.05f),
            Flight({ V3(1f, -0.45f, 0.7f) }, -2.9f, 2.3f, -0.35f, 0.02f),
            Flight({ w -> V3(w, (0.02f - 0.33f) * 2, 0.3f) }, 1.8f, 1.9f, 0.8f, 0.07f),
        )

        fun window(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
        fun easeOut3(x: Float) = 1 - (1 - x).pow(3)
        fun easeInOut3(x: Float) = if (x < 0.5f) 4 * x * x * x else 1 - (-2 * x + 2).pow(3) / 2
        fun easeOutBack(x: Float): Float {
            val c = 1.9f
            return 1 + (c + 1) * (x - 1).pow(3) + c * (x - 1).pow(2)
        }
        fun smoothstep(a: Float, b: Float, x: Float): Float {
            val k = ((x - a) / (b - a)).coerceIn(0f, 1f)
            return k * k * (3 - 2 * k)
        }
        fun mix(a: Float, b: Float, k: Float) = a + (b - a) * k
        fun hash(n: Float): Float {
            val v = sin(n * 127.1f + 311.7f) * 43758.5453f
            return v - floor(v)
        }

        fun polygon(points: List<Offset>) = Path().apply {
            points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            close()
        }

        fun area(poly: List<Offset>): Float {
            var s = 0f
            for (i in poly.indices) {
                val p = poly[i]
                val q = poly[(i + 1) % poly.size]
                s += p.x * q.y - q.x * p.y
            }
            return s / 2
        }

        /** [poly] split by the line through [a] and [b]: the part on one side, and the part on the other. */
        fun split(poly: List<Offset>, a: Offset, b: Offset): Pair<List<Offset>, List<Offset>> {
            fun side(p: Offset) = (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x)
            val pos = ArrayList<Offset>()
            val neg = ArrayList<Offset>()
            for (i in poly.indices) {
                val p = poly[i]
                val q = poly[(i + 1) % poly.size]
                val sp = side(p)
                val sq = side(q)
                if (sp >= 0) pos += p
                if (sp <= 0) neg += p
                if ((sp > 0 && sq < 0) || (sp < 0 && sq > 0)) {
                    val k = sp / (sp - sq)
                    val x = Offset(p.x + (q.x - p.x) * k, p.y + (q.y - p.y) * k)
                    pos += x
                    neg += x
                }
            }
            return pos to neg
        }
    }
}

/**
 * How much of an [EyeCut] run (as a share of its progress) hides the page completely: until its
 * pupil starts to open onto it. Until then the page underneath needn't be drawn at all.
 */
internal const val EyeCutCoveredShare = 1.14f / 2.3f

/** The share of an [EyeCut] run at its impact frame, where the page flips under it. */
internal const val EyeCutImpactShare = 0.33f / 2.3f

/** A point or direction in the slab scene. */
internal class V3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = V3(x * k, y * k, z * k)
    operator fun unaryMinus() = V3(-x, -y, -z)
    fun dot(o: V3) = x * o.x + y * o.y + z * o.z
    fun normalized(): V3 {
        val l = sqrt(dot(this))
        return if (l == 0f) this else V3(x / l, y / l, z / l)
    }
}

/** A 3×3 matrix, row-major. */
internal class Mat3(val m: FloatArray) {
    operator fun get(row: Int, col: Int) = m[row * 3 + col]

    operator fun times(v: V3) = V3(
        m[0] * v.x + m[1] * v.y + m[2] * v.z,
        m[3] * v.x + m[4] * v.y + m[5] * v.z,
        m[6] * v.x + m[7] * v.y + m[8] * v.z,
    )

    operator fun times(o: Mat3): Mat3 {
        val r = FloatArray(9)
        for (i in 0..2) for (j in 0..2) r[i * 3 + j] = this[i, 0] * o[0, j] + this[i, 1] * o[1, j] + this[i, 2] * o[2, j]
        return Mat3(r)
    }

    companion object {
        /** A rotation by [angle] radians about [axis] (unit length). */
        fun rotation(axis: V3, angle: Float): Mat3 {
            val c = cos(angle)
            val s = sin(angle)
            val k = 1 - c
            val (x, y, z) = Triple(axis.x, axis.y, axis.z)
            return Mat3(
                floatArrayOf(
                    c + x * x * k, x * y * k - z * s, x * z * k + y * s,
                    y * x * k + z * s, c + y * y * k, y * z * k - x * s,
                    z * x * k - y * s, z * y * k + x * s, c + z * z * k,
                ),
            )
        }
    }
}

/**
 * A manga iris, inked flat: [base] tone (0 ink to 1 paper), a lit lower [crescent], [striae]
 * radial lines across it, concentric [rings], a dashed [red] ring turned by [spin], a dark rim
 * and the [pupil]. Hard-edged regions, no noise. Null where shaders aren't available.
 */
internal expect fun inkIrisBrush(
    center: Offset, radius: Float, pupil: Float,
    base: Float, crescent: Float, striae: Float, rings: Float, red: Float, spin: Float,
    ink: Color, paper: Color, redInk: Color,
): Brush?

/** Flat screentone in [ink] covering [cover] of the area (0 to 1), on a 45° screen of [cellPx] cells. */
internal expect fun toneBrush(cellPx: Float, cover: Float, ink: Color): Brush?

/** Focus lines converging on [center] (drawn per pixel), reshuffled by [boil]; [unit] scales them. */
internal expect fun focusBrush(center: Offset, unit: Float, boil: Float, ink: Color): Brush?

/** Speed lines along a strip of the given [slope] across [width], reshuffled by [boil]. */
internal expect fun speedBrush(slope: Float, width: Float, density: Float, boil: Float, ink: Color): Brush?
