package com.devbot.potfolio.toys

import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.content.ToyCopy
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage
import com.devbot.potfolio.stage.scenePointer
import com.devbot.potfolio.stage.stageWindow
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * What every chapter needs to go with its 3D: a window onto a scene, the scene told what it should
 * know, keys over things in it, and Pip's hiding place. At the end is what puts a layout's parts
 * where a chapter's own sizes say, in dp with decimals as the draft has them.
 */

/**
 * A window the size of this element onto [scene], which gets the pointer there, and says what the
 * mouse looks like over it ("cursor"). Everything else it reports goes to [onEvent]. [content]
 * stands over the 3D. A window that shows more than the words around it do has a [label] for those
 * who can't see it.
 */
@Composable
internal fun SceneWindow(
    stage: Stage,
    scene: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    onEvent: (name: String, value: String) -> Unit = { _, _ -> },
    content: @Composable BoxScope.() -> Unit = {},
) {
    var cursor by remember(scene) { mutableStateOf("default") }
    val hear by rememberUpdatedState(onEvent)
    DisposableEffect(stage, scene) {
        onDispose(stage.listen(scene) { name, value -> if (name == "cursor") cursor = value else hear(name, value) })
    }
    Box(
        modifier
            .graphicsLayer()
            .stageWindow(stage, scene)
            .pointerHoverIcon(PointerIcon(cursor))
            .scenePointer(stage, scene),
    ) {
        if (label != null) SceneLabel(label)
        content()
    }
}

/** What a scene shows, as an image's description. An element of its own, since whatever is in an image is only part of it. */
@Composable
internal fun BoxScope.SceneLabel(label: String) {
    Spacer(
        Modifier.matchParentSize().semantics {
            role = Role.Image
            contentDescription = label
        },
    )
}

/** Sets what [scene] should know about the page, such as where words are. Something already set isn't set again. */
@Stable
internal class Told(private val stage: Stage, private val scene: String) {
    private val last = mutableMapOf<String, Any>()

    fun set(name: String, value: Float) {
        if (last.put(name, value) != value) stage.set(scene, name, value)
    }

    fun set(name: String, value: String) {
        if (last.put(name, value) != value) stage.set(scene, name, value)
    }
}

/**
 * Pip's hiding place in [section]. Put it in the window onto the [scene] that hides him, after all
 * else there: it counts him as found when he is caught, and lies over him as the keyboard's way to
 * do it. In the scene, stage.hide() is all there is to it.
 */
@Composable
internal fun BoxScope.HiddenPip(page: ToyPageState, section: ToySection, scene: String = section.id) {
    val quirks = LocalQuirks.current
    val spot = remember(page, section) { PipSpot(onLost = { page.landing(section).land() }) }
    val scope = rememberCoroutineScope()
    DisposableEffect(page, scene) {
        var resting: Job? = null
        val stop = page.stage.listen(scene) { name, value ->
            if (name != "pip") return@listen
            when (value) {
                "found" -> quirks.catchPip(section)
                "warmer" -> quirks.warmer(section)
                else -> {
                    spot.move(value)
                    // He tells of no new place for a while: that is where he stays, for those who feel their way over the screen.
                    resting?.cancel()
                    resting = scope.launch {
                        delay(300)
                        spot.rest()
                    }
                }
            }
        }
        onDispose(stop)
    }
    if (spot.at == null || page.stage.status(scene) != SceneStatus.Ready) return
    val size = 72f
    SceneKey(
        ToyCopy.CatchPip,
        corner = (size / 2).dp,
        { page.stage.set(scene, "catch", 1f) },
        Modifier.onFocusChanged { spot.hold(it.isFocused) }.placed { room ->
            val at = spot.at ?: Offset.Zero
            Rect(Offset((at.x - size / 2).coerceIn(4f, room - size - 4f), at.y - size / 2), Size(size, size))
        },
    )
}

/** Where Pip can be caught, in dp from the window's top left. [onLost] is for the keyboard, when he goes while it is on him. */
@Stable
private class PipSpot(private val onLost: () -> Unit) {
    /** Null while he hides. */
    var at by mutableStateOf<Offset?>(null)
        private set

    // He moves with what he hides behind. That is only followed while the keyboard is on him, so the page
    // isn't drawn again for a key nobody sees; until then, what the page knows is where he last came to rest.
    private var now: Offset? = null
    private var held = false

    fun hold(on: Boolean) {
        held = on
        if (on && at != null) at = now
    }

    fun rest() {
        at = now
    }

    /** To "x,y", or anything else when he is gone. */
    fun move(value: String) {
        val place = value.split(',').mapNotNull { it.toFloatOrNull() }
        now = if (place.size == 2) Offset(place[0], place[1]) else null
        if (now == null && held) onLost()
        if (held || at == null || now == null) at = now
    }
}

/** Puts this over [at], in dp from the top left of the window onto the scene, which is [at]'s argument wide. */
internal fun Modifier.placed(at: (room: Float) -> Rect): Modifier = layout { measurable, constraints ->
    val place = at(constraints.maxWidth / density)
    val key = measurable.measure(Constraints.fixed(place.width.dp.roundToPx(), place.height.dp.roundToPx()))
    layout(key.width, key.height) { key.place(place.left.dp.roundToPx(), place.top.dp.roundToPx()) }
}

/**
 * The keyboard's way to something in the scene. It lies over it and shows only when the keyboard is on
 * it. It takes no clicks, since those are for the scene itself. One that is [on] or off is a switch.
 */
@Composable
internal fun SceneKey(label: String, corner: Dp, onPress: () -> Unit, modifier: Modifier, on: Boolean? = null) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shown = focused && LocalInputModeManager.current.inputMode == InputMode.Keyboard
    Spacer(
        modifier
            .drawBehind {
                if (!shown) return@drawBehind
                val line = 4.dp.toPx()
                for ((color, out) in listOf(Toy.Butter to line * 1.5f, Toy.Ink to line / 2)) {
                    val round = CornerRadius(corner.toPx() + out)
                    val around = Size(size.width + out * 2, size.height + out * 2)
                    drawRoundRect(color, Offset(-out, -out), around, round, Stroke(line))
                }
            }
            .semantics {
                role = if (on == null) Role.Button else Role.Switch
                contentDescription = label
                if (on != null) toggleableState = ToggleableState(on)
                onClick {
                    onPress()
                    true
                }
            }
            .onKeyEvent { event ->
                val mine = event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.Spacebar
                if (mine && event.type == KeyEventType.KeyDown) onPress()
                mine
            }
            .focusable(interactionSource = source),
    )
}

/** Places [part] at [at], in dp from the layout's top left. */
internal fun Placeable.PlacementScope.put(part: Placeable, at: Offset) = part.place(px(at.x), px(at.y))

internal fun Density.px(dp: Float): Int = (dp * density).roundToInt()

internal fun Density.inDp(px: Int): Float = px / density

/** As wide as [dp], and as tall as it likes. */
internal fun Density.wide(dp: Float): Constraints = Constraints(minWidth = px(dp), maxWidth = px(dp))

internal fun Rect.fixed(density: Density): Constraints = Constraints.fixed(density.px(width), density.px(height))

/** "x,y,width,height" for each, as a scene reads them with K.places. The other way round is [rects]. */
internal fun places(rects: List<Rect>): String =
    rects.joinToString(" ") { r -> listOf(r.left, r.top, r.width, r.height).joinToString(",") { fixed(it, 1) } }

/** Reads "x,y,width,height" for each of several places. */
internal fun rects(value: String): List<Rect> = value.split(' ').mapNotNull { place ->
    val at = place.split(',').mapNotNull { it.toFloatOrNull() }
    if (at.size == 4) Rect(Offset(at[0], at[1]), Size(at[2], at[3])) else null
}
