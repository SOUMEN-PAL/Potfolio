package com.devbot.potfolio.toys

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.getDrawableResourceBytes
import org.jetbrains.compose.resources.getSystemResourceEnvironment

/*
 * The photographs of the scene's own toys that lie on the chapter's cards, and what is drawn in
 * their place until they are there, or if they never come.
 */

/** The picture in [resource], fetched once it is [near]. Null until it is there, and for good if it can't be had. */
@OptIn(ExperimentalResourceApi::class)
@Composable
internal fun rememberPicture(resource: DrawableResource, near: Boolean): ImageBitmap? {
    var picture by remember(resource) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(resource, near) {
        if (!near) return@LaunchedEffect
        // Asked for a second time, as the scenes are: a phone on the move drops a request now and then.
        repeat(2) { again ->
            if (picture != null) return@LaunchedEffect
            if (again > 0) delay(2_000)
            picture = try {
                getDrawableResourceBytes(getSystemResourceEnvironment(), resource).decodeToImageBitmap()
            } catch (gone: CancellationException) {
                throw gone
            } catch (_: Exception) {
                null
            }
        }
    }
    return picture
}

/** Draws [image] smaller than it is, and still smooth. */
internal fun DrawScope.beaconPicture(image: ImageBitmap, at: Rect, dim: ColorFilter? = null) = drawImage(
    image,
    dstOffset = IntOffset(at.left.roundToInt(), at.top.roundToInt()),
    dstSize = IntSize(at.width.roundToInt(), at.height.roundToInt()),
    colorFilter = dim,
    filterQuality = FilterQuality.Medium,
)

/** The lighthouse, flat, on the middle of [at]: the shapes of the picture in the colours of the toy. */
internal fun DrawScope.beaconFlatTower(at: Rect) {
    fun x(part: Float) = at.left + at.width * part
    fun y(part: Float) = at.top + at.height * part
    fun band(top: Float, foot: Float, color: Color) {
        // It gets narrower towards its lamp.
        fun half(down: Float) = 0.075f + 0.12f * (down - 0.34f)
        drawPath(
            Path().apply {
                moveTo(x(0.5f - half(top) - 0.03f), y(top))
                lineTo(x(0.5f + half(top) + 0.03f), y(top))
                lineTo(x(0.5f + half(foot) + 0.03f), y(foot))
                lineTo(x(0.5f - half(foot) - 0.03f), y(foot))
                close()
            },
            color,
        )
    }
    drawOval(Color(0xFF6B6F7A), Offset(x(0.17f), y(0.86f)), Size(at.width * 0.66f, at.height * 0.13f))
    for (i in 0 until 5) band(0.34f + i * 0.11f, 0.452f + i * 0.11f, if (i % 2 == 0) Toy.Persimmon else Toy.White)
    drawRect(Toy.Butter, Offset(x(0.42f), y(0.19f)), Size(at.width * 0.16f, at.height * 0.12f))
    val rail = Size(at.width * 0.34f, at.height * 0.04f)
    drawRoundRect(Toy.White, Offset(x(0.33f), y(0.305f)), rail, CornerRadius(at.width * 0.02f))
    drawPath(
        Path().apply {
            moveTo(x(0.5f), y(0.07f))
            lineTo(x(0.65f), y(0.195f))
            lineTo(x(0.35f), y(0.195f))
            close()
        },
        Toy.Persimmon,
    )
}

/** A phone in a life ring, flat. */
internal fun DrawScope.beaconFlatPhone(at: Rect) {
    val round = CornerRadius(at.width * 0.05f)
    val phone = at.part(0.32f, 0.16f, 0.65f, 0.76f)
    drawRoundRect(Toy.Ink, phone.topLeft, phone.size, round)
    drawRoundRect(Color(0xFFCDBDFF), phone.deflate(at.width * 0.015f).topLeft, phone.deflate(at.width * 0.015f).size, round)
    val ring = at.width * 0.09f
    drawOval(
        Toy.Persimmon,
        Offset(at.left + at.width * 0.24f, at.top + at.height * 0.66f),
        Size(at.width * 0.48f, at.height * 0.16f),
        style = Stroke(ring),
    )
}

/** A browser's window, flat. */
internal fun DrawScope.beaconFlatBrowser(at: Rect) {
    val round = CornerRadius(at.width * 0.04f)
    val window = at.part(0.09f, 0.22f, 0.78f, 0.66f)
    drawRoundRect(Toy.White, window.topLeft, window.size, round)
    drawRoundRect(Toy.Ink, window.topLeft, Size(window.width, at.height * 0.08f), round)
    drawRoundRect(
        Color(0xFFFFB5CC),
        Offset(at.left + at.width * 0.08f, window.bottom + at.height * 0.02f),
        Size(at.width * 0.72f, at.height * 0.1f),
        CornerRadius(at.height * 0.05f),
    )
}

/** From where to where in this, in shares of its size. */
private fun Rect.part(left: Float, top: Float, right: Float, bottom: Float) =
    Rect(this.left + width * left, this.top + height * top, this.left + width * right, this.top + height * bottom)
