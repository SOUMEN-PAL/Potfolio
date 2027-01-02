package com.devbot.potfolio.toys

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.content.ToyCopy
import kotlin.math.abs
import kotlin.math.roundToInt

/** The slider's box and grip in one of its four sizes, in dp. A [height] of 0 is as tall as what it holds. */
@Immutable
internal data class PullShape(
    val width: Float,
    val height: Float,
    val sides: Float,
    val corner: Float,
    val depth: Float,
    val gripWidth: Float,
    val gripHeight: Float,
    val gripDepth: Float,
    /** The words stand over the track, not beside it. */
    val stacked: Boolean = false,
    val gap: Float = 0f,
) {
    companion object {
        fun of(m: ToyMetrics): PullShape = when {
            m.sideways -> PullShape(236f, 44f, 14f, 16f, 7f, 54f, 36f, 5f, gap = 12f)
            m.short && m.width < 560f -> PullShape(264f, 44f, 12f, 16f, 4f, 46f, 30f, 3f, gap = 14f)
            m.narrow -> PullShape(300f, 54f, 16f, 20f, 7f, 54f, 36f, 5f, gap = 14f)
            else -> PullShape(minOf(300f, m.width * 0.42f), 0f, 20f, 24f, 7f, 54f, 36f, 5f, stacked = true)
        }
    }
}

/** "Pull it apart": how far the phone's layers are from each other, 0 to 100. [onChange] is only what the visitor does. */
@Composable
internal fun PullSlider(value: () -> Float, onChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    val m = LocalToyMetrics.current
    val shape = remember(m) { PullShape.of(m) }
    val type = LocalToyType.current
    val sheet = lit(Toy.Ink, LocalGround.current.card)
    val box = modifier
        .width(shape.width.dp)
        .outlined()
        .drawBehind {
            val corner = CornerRadius(shape.corner.dp.toPx())
            drawRoundRect(Color.Black, Offset(0f, shape.depth.dp.toPx()), size, corner)
            drawRoundRect(sheet, cornerRadius = corner)
        }
        // The scene behind must not take a press on the box for its own.
        .pointerHoverIcon(PointerIcon.Default)
        .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
    val label = type.key.copy(color = Toy.White, fontSize = if (shape.stacked) type.body.fontSize else 15.sp)
    if (shape.stacked) {
        Column(box.padding(start = shape.sides.dp, end = shape.sides.dp, top = 14.dp, bottom = 10.dp), Arrangement.spacedBy(2.dp)) {
            // Without its last half pixel, so that the box, which stands on its foot, is as tall as in the draft.
            val line = with(LocalDensity.current) { (label.fontSize.toPx() * label.lineHeight.value).toInt().toDp() }
            BasicText(ToyCopy.Pull, Modifier.height(line).raised(), label, softWrap = false)
            Track(shape, value, onChange, Modifier.fillMaxWidth())
        }
    } else {
        Row(
            box.height(shape.height.dp).padding(horizontal = shape.sides.dp),
            Arrangement.spacedBy(shape.gap.dp),
            Alignment.CenterVertically,
        ) {
            BasicText(ToyCopy.Pull, Modifier.raised(), label, softWrap = false)
            Track(shape, value, onChange, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Track(shape: PullShape, value: () -> Float, onChange: (Float) -> Unit, modifier: Modifier) {
    val change by rememberUpdatedState(onChange)
    val lamp = LocalGround.current.lamp
    val night = LocalNight.current
    val grip = remember(night, lamp) { if (night) Plastic(lamp, mix(lamp, Color.Black, 0.55f), mix(lamp, Color.Black, 0.38f)) else Plastic(Color.White, Toy.Putty, Toy.Putty) }
    val source = remember { MutableInteractionSource() }
    val focus = remember { FocusRequester() }
    Box(
        modifier
            .height(44.dp)
            .focusRing(source, corner = 0.dp, color = Toy.White)
            .semantics {
                contentDescription = ToyCopy.PullLabel
                progressBarRangeInfo = ProgressBarRangeInfo(value(), 0f..100f)
                setProgress {
                    change(it.coerceIn(0f, 100f).roundToInt().toFloat())
                    true
                }
            }
            .onKeyEvent { event ->
                val to = keyedTo(event.key, value()) ?: return@onKeyEvent false
                if (event.type == KeyEventType.KeyDown) change(to)
                true
            }
            .focusRequester(focus)
            .focusable(interactionSource = source)
            .pointerHoverIcon(EastWest)
            .pointerInput(shape) {
                val grip = shape.gripWidth.dp.toPx()
                followSideways(focus) { down ->
                    val at = gripCentre(value(), size.width.toFloat(), grip)
                    // Taken by the grip, it keeps its place under the pointer; anywhere else it comes to it.
                    val hold = if (abs(down.x - at) <= grip / 2) down.x - at else 0f
                    { x -> change(pulledTo(x - hold, size.width.toFloat(), grip)) }
                }
            }
            .drawBehind {
                drawGroove()
                drawGrip(shape, grip, gripCentre(value(), size.width, shape.gripWidth.dp.toPx()))
            },
    )
}

/**
 * Follows each press on a slider from side to side. [begin] gets the place of the press and returns what follows x from there on.
 * A press here is never the scene's. A mouse is followed at once; a finger's moves stay free until they go sideways, so it can
 * still scroll the page, and one that is lifted where it came down counts too.
 */
internal suspend fun PointerInputScope.followSideways(focus: FocusRequester, begin: (Offset) -> (Float) -> Unit) =
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        focus.requestFocus()
        val follow = begin(down.position)
        if (down.type == PointerType.Touch) {
            val start = awaitHorizontalTouchSlopOrCancellation(down.id) { move, _ ->
                move.consume()
                follow(move.position.x)
            }
            if (start != null) {
                horizontalDrag(start.id) {
                    it.consume()
                    follow(it.position.x)
                }
            } else {
                val end = currentEvent.changes.firstOrNull { it.id == down.id }
                if (end != null && !end.pressed && !end.isConsumed) follow(end.position.x)
            }
        } else {
            follow(down.position.x)
            drag(down.id) {
                it.consume()
                follow(it.position.x)
            }
        }
    }

/** The groove the grip runs in, with the shadow of its upper edge. */
private fun DrawScope.drawGroove() {
    val top = 14.dp.toPx()
    val height = 16.dp.toPx()
    val corner = CornerRadius(9.dp.toPx())
    val groove = Path().apply { addRoundRect(RoundRect(0f, top, size.width, top + height, corner)) }
    val lit = Path().apply { addPath(groove, Offset(0f, 3.dp.toPx())) }
    drawPath(groove, Color(0xFF3A3C43))
    drawPath(Path.combine(PathOperation.Difference, groove, lit), Color.Black, alpha = 0.35f)
}

private fun DrawScope.drawGrip(shape: PullShape, grip: Plastic, centre: Float) {
    val width = shape.gripWidth.dp.toPx()
    val height = shape.gripHeight.dp.toPx()
    val left = centre - width / 2
    // 1 dp above the middle, as far as the draft's side pulls it up.
    val top = (if (shape.gripHeight == 36f) 1f else 4f).dp.toPx()
    val corner = CornerRadius(12.dp.toPx())
    drawRoundRect(grip.side, Offset(left, top + shape.gripDepth.dp.toPx()), Size(width, height), corner)
    drawRoundRect(grip.cap, Offset(left, top), Size(width, height), corner)
    val line = Size(4.dp.toPx(), 14.dp.toPx())
    drawRect(grip.on, Offset(centre - line.width / 2, top + (height - line.height) / 2), line)
}

/** Where the middle of the [grip] is for [value], on a track [width] wide: the grip never leaves the track. */
internal fun gripCentre(value: Float, width: Float, grip: Float): Float = grip / 2 + (width - grip) * value / 100f

/** The value, in whole steps, that puts the grip's middle at [x]. */
internal fun pulledTo(x: Float, width: Float, grip: Float): Float =
    ((x - grip / 2) / (width - grip).coerceAtLeast(1f) * 100f).coerceIn(0f, 100f).roundToInt().toFloat()

/** Where [key] moves the slider from [value], as a browser's own slider answers it; null when it doesn't. */
internal fun keyedTo(key: Key, value: Float): Float? = when (key) {
    Key.DirectionRight, Key.DirectionUp -> value + 1f
    Key.DirectionLeft, Key.DirectionDown -> value - 1f
    Key.PageUp -> value + 10f
    Key.PageDown -> value - 10f
    Key.MoveHome -> 0f
    Key.MoveEnd -> 100f
    else -> null
}?.coerceIn(0f, 100f)?.roundToInt()?.toFloat()

internal val EastWest = PointerIcon("ew-resize")
