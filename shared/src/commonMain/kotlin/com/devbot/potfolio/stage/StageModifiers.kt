package com.devbot.potfolio.stage

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

/**
 * Makes this element the chapter that [scene] belongs to: paints its flat ground, with the top
 * corners rounded, and tells [stage] about it, which paints the same ground under the 3D.
 */
fun Modifier.chapterGround(stage: Stage, scene: String, color: Color, corner: Dp): Modifier =
    this then GroundElement(stage, scene, color, corner)

private data class GroundElement(val stage: Stage, val scene: String, val color: Color, val corner: Dp) :
    ModifierNodeElement<GroundNode>() {
    override fun create() = GroundNode(stage, scene, color, corner)
    override fun update(node: GroundNode) = node.update(this.stage, scene, color, corner)
}

private class GroundNode(var stage: Stage, var scene: String, var color: Color, var corner: Dp) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private val shape = Path()
    private var at: Rect? = null

    fun update(stage: Stage, scene: String, color: Color, corner: Dp) {
        if (stage !== this.stage || scene != this.scene) this.stage.remove(this.scene)
        this.stage = stage
        this.scene = scene
        this.color = color
        this.corner = corner
        tell()
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        val r = CornerRadius(corner.toPx())
        shape.rewind()
        shape.addRoundRect(RoundRect(Rect(Offset.Zero, size), topLeft = r, topRight = r))
        drawPath(shape, color)
        drawContent()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        at = coordinates.box(requireDensity().density)
        tell()
    }

    /** Also when only the colour is another one, as the light goes off. */
    private fun tell() {
        val at = at ?: return
        stage.ground(scene, at.left, at.top, at.width, at.height, color, corner.value)
    }

    override fun onDetach() = stage.remove(scene)
}

/** Where this is in the window, in dp. */
private fun LayoutCoordinates.box(density: Float) = Rect(positionInWindow() / density, Size(size.width / density, size.height / density))

/**
 * Cuts a window the size of this element in the page, through which [scene] shows. What the element
 * holds is drawn over the 3D, and still gets all the input. Without 3D there is no window, and the
 * chapter's own ground stays.
 *
 * It clears the pixels under it, so nothing between it and the root may be drawn offscreen first
 * (a layer with alpha, a render effect or an offscreen strategy): the hole would then end in that
 * layer, not in the page. Plain layers are fine.
 */
@Composable
fun Modifier.stageWindow(stage: Stage, scene: String): Modifier =
    this then WindowElement(stage, scene, open = stage.status(scene) != SceneStatus.Off)

private data class WindowElement(val stage: Stage, val scene: String, val open: Boolean) : ModifierNodeElement<WindowNode>() {
    override fun create() = WindowNode(stage, scene, open)
    override fun update(node: WindowNode) {
        node.stage = stage
        node.scene = scene
        node.open = open
        node.invalidateDraw()
    }
}

private class WindowNode(var stage: Stage, var scene: String, var open: Boolean) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    override fun ContentDrawScope.draw() {
        if (open) drawRect(Color.Transparent, blendMode = BlendMode.Clear)
        drawContent()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val density = requireDensity().density
        val at = coordinates.positionInWindow() / density
        stage.window(scene, at.x, at.y, coordinates.size.width / density, coordinates.size.height / density)
    }
}

/**
 * Hands the pointer over this element to [scene]. A mouse hovers and drags freely. A finger only taps
 * and drags sideways, so one that goes up or down still scrolls the page. Whatever a button or
 * another control inside the element takes stays its own.
 */
fun Modifier.scenePointer(stage: Stage, scene: String): Modifier = this
    .pointerInput(stage, scene) {
        awaitPointerEventScope {
            // The button is held on something over the scene, such as a slider. The scene goes on following the mouse then;
            // a press of its own is followed below.
            var elsewhere = false
            while (true) {
                // On the way down, so what stands over the scene doesn't hide the mouse from it.
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull() ?: continue
                if (change.type == PointerType.Touch) continue
                if (event.type == PointerEventType.Press) {
                    elsewhere = awaitPointerEvent(PointerEventPass.Final).changes.any { it.isConsumed }
                }
                if (change.pressed && !elsewhere) continue
                when (event.type) {
                    PointerEventType.Move, PointerEventType.Enter -> tell(stage, scene, PointerAct.Move, change)
                    PointerEventType.Exit -> tell(stage, scene, PointerAct.Leave, change)
                }
            }
        }
    }
    .pointerInput(stage, scene) {
        awaitEachGesture {
            val down = awaitFirstDown()
            tell(stage, scene, PointerAct.Down, down)
            var last = down
            val follow: (PointerInputChange) -> Unit = {
                last = it
                it.consume()
                tell(stage, scene, PointerAct.Move, it)
            }
            val lifted = if (down.type == PointerType.Touch) {
                val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> follow(change) }
                if (start != null) {
                    horizontalDrag(start.id, follow)
                } else {
                    // Lifted where it was is a tap; taken by the page is a scroll.
                    currentEvent.changes.firstOrNull { it.id == down.id }?.let { !it.pressed && !it.isConsumed } == true
                }
            } else {
                drag(down.id, follow)
            }
            tell(stage, scene, if (lifted) PointerAct.Up else PointerAct.Cancel, last)
        }
    }

private fun PointerInputScope.tell(stage: Stage, scene: String, act: PointerAct, change: PointerInputChange) =
    stage.pointer(scene, act, change.position.x / density, change.position.y / density, change.type == PointerType.Touch)

/**
 * A heading in the wide face that stands behind the 3D: the scene passes in front of its letters. Compose lays it out
 * and reads it to a screen reader, and [stage] draws it under the 3D. Without 3D it is an ordinary
 * heading. [text] breaks only where it says so.
 */
@Composable
fun WordsBehind(stage: Stage, scene: String, key: String, text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val behind = stage.status(scene) != SceneStatus.Off
    BasicText(
        text,
        // The stage is told where the text's own, taller box is, and does the same sum as evenLeading to place its copy.
        modifier.semantics { heading() }.knownHeading(text).evenLeading(style).then(if (behind) WordsElement(stage, scene, key, text, style) else Modifier),
        if (behind) style.copy(color = Color.Transparent) else style,
        softWrap = false,
    )
    DisposableEffect(stage, scene, key, behind) {
        onDispose { if (behind) stage.words(scene, key, "", style, 0f, 0f) }
    }
}

/**
 * Puts a card in [color], the size of this element, behind [scene], so the scene's things lie on it. Without 3D it is an
 * ordinary background.
 */
@Composable
fun Modifier.panelBehind(stage: Stage, scene: String, key: String, color: Color, corner: Dp): Modifier =
    if (stage.status(scene) == SceneStatus.Off) {
        background(color, RoundedCornerShape(corner))
    } else {
        this then PanelElement(stage, scene, key, color, corner)
    }

private data class PanelElement(val stage: Stage, val scene: String, val key: String, val color: Color, val corner: Dp) :
    ModifierNodeElement<PanelNode>() {
    override fun create() = PanelNode(this)
    override fun update(node: PanelNode) {
        node.panel = this
        node.tell()
    }
}

private class PanelNode(var panel: PanelElement) : Modifier.Node(), GlobalPositionAwareModifierNode {
    private var at: Rect? = null

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        at = coordinates.box(requireDensity().density)
        tell()
    }

    fun tell() {
        val at = at ?: return
        with(panel) { stage.panel(scene, key, at.left, at.top, at.width, at.height, color, corner.value) }
    }

    override fun onDetach() = with(panel) { stage.panel(scene, key, 0f, 0f, 0f, 0f, color, 0f) }
}

/**
 * Gives a text the height it has in CSS. Where the line height of [style] is less than the font's own,
 * Compose in a browser leaves the first line's top and the last line's bottom as tall as the font makes
 * them, and it rounds every height up; this takes the difference off, half above and half below.
 */
fun Modifier.evenLeading(style: TextStyle): Modifier = layout { measurable, constraints ->
    val text = measurable.measure(constraints)
    val first = text[FirstBaseline]
    val last = text[LastBaseline]
    val line = style.lineHeight.value * style.fontSize.toPx()
    val extra = if (first == AlignmentLine.Unspecified) 0f else (first + text.height - last - line).coerceAtLeast(0f)
    layout(text.width, (text.height - extra).roundToInt()) { text.place(0, -(extra / 2).roundToInt()) }
}

private data class WordsElement(val stage: Stage, val scene: String, val key: String, val text: String, val style: TextStyle) :
    ModifierNodeElement<WordsNode>() {
    override fun create() = WordsNode(this)
    override fun update(node: WordsNode) {
        node.words = this
        node.tell()
    }
}

private class WordsNode(var words: WordsElement) : Modifier.Node(), GlobalPositionAwareModifierNode, LayoutAwareModifierNode {
    private var at: Offset? = null

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        at = coordinates.positionInWindow() / requireDensity().density
        tell()
    }

    fun tell() {
        val at = at ?: return
        words.stage.words(words.scene, words.key, words.text, words.style, at.x, at.y)
    }
}
