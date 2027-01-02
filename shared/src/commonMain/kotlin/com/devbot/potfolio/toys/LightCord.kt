package com.devbot.potfolio.toys

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.content.ToyCopy
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage

private val Scene = ToySection.Top.id

/** How large the ball is to a finger, in dp. It looks half as large. */
private const val Reach = 56f

/** So much further to the right as long as the scene has its label there: whoever reads it presses that. In dp. */
private const val Label = 92f

/** A press that goes no further than this is a tap, in dp: the cord pulls itself then. */
private const val TapSlop = 6f

/**
 * The cord that the light hangs on, in the window onto the opening. The scene draws it, lets it swing and says when it was pulled
 * (stage/lights/lights.js). This is the hand on it: a finger or the mouse takes the ball anywhere, and for a tap, the keyboard and
 * a screen reader it is a switch. The scene hangs it in the gap that the page's bar leaves, and it goes up with the page.
 */
@Composable
internal fun BoxScope.LightCord(page: ToyPageState) {
    val stage = page.stage
    val quirks = LocalQuirks.current
    var ball by remember(stage) { mutableStateOf<Offset?>(null) }
    LaunchedEffect(stage, quirks) {
        snapshotFlow { quirks.gap }.collect { if (it.endInclusive > it.start) stage.set(Scene, "gap", "${fixed(it.start, 1)},${fixed(it.endInclusive, 1)}") }
    }
    DisposableEffect(stage) {
        onDispose(
            stage.listen(Scene) { name, value ->
                if (name != "cord") return@listen
                val at = value.split(',').mapNotNull { it.toFloatOrNull() }
                ball = if (at.size == 2) Offset(at[0], at[1]) else null
            },
        )
    }
    // Once it was used nobody needs the label any more, wherever they have been meanwhile.
    val night = LocalNight.current
    val first = remember(stage) { night }
    var used by remember(stage) { mutableStateOf(false) }
    if (night != first) used = true
    val at = ball ?: return
    if (stage.status(Scene) != SceneStatus.Ready) return
    val scrolled = { (page.scroll.value - page.topOf(ToySection.Top)) / page.density }
    val there by remember(page, at) { derivedStateOf { scrolled() < at.y } }
    if (!there) return
    var held by remember { mutableStateOf(false) }
    val tugs = remember(stage) { Tugs(stage) }
    DisposableEffect(page, tugs) {
        page.pullCord = tugs::tug
        onDispose { page.pullCord = null }
    }
    SceneKey(
        ToyCopy.LightCord,
        corner = (Reach / 2).dp,
        tugs::tug,
        Modifier
            .placed { Rect(Offset(at.x - Reach / 2, at.y - scrolled() - Reach / 2), Size(if (used) Reach else Reach + Label, Reach)) }
            .pointerHoverIcon(PointerIcon(if (held) "grabbing" else "grab"))
            .pointerInput(tugs) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // The page isn't to scroll with it, nor the phone behind it to turn.
                    down.consume()
                    var far = 0f
                    var lifted = false
                    held = true
                    try {
                        tugs.hold(Offset.Zero)
                        while (!lifted) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            val by = (change.position - down.position) / density
                            far = maxOf(far, by.getDistance())
                            lifted = !change.pressed
                            change.consume()
                            if (!lifted) tugs.hold(by)
                        }
                    } finally {
                        held = false
                        tugs.letGo()
                    }
                    if (lifted && far < TapSlop) tugs.tug()
                }
            },
        on = !night,
    )
}

/** What the hand does to the cord. */
internal class Tugs(private val stage: Stage) {
    private var count = 0

    /** It pulls itself once. */
    fun tug() = stage.set(Scene, "tug", (++count).toFloat())

    /** The ball is held so far from where it was taken hold of, in dp. */
    fun hold(by: Offset) = stage.set(Scene, "grab", "${fixed(by.x, 1)},${fixed(by.y, 1)}")

    fun letGo() = stage.set(Scene, "grab", "")
}
