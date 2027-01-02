package com.devbot.potfolio

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.devbot.potfolio.stage.PointerAct
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.Stage

/** A stage without scenes. It only remembers what was set, as the real one does while it is closed. */
internal class ToldStage(var status: SceneStatus = SceneStatus.Ready) : Stage {
    val values = mutableMapOf<String, Float>()

    /** Every text that was set, in turn: "scene.name=value". */
    val texts = mutableListOf<String>()

    /** The chapters that the page was on its way to, in turn. */
    val aims = mutableListOf<String>()

    /** The chapters where the light is off. */
    val dark = mutableSetOf<String>()

    override fun night(chapter: String, on: Boolean) {
        if (on) dark += chapter else dark -= chapter
    }

    override fun aim(chapter: String) {
        aims += chapter
    }

    override fun set(scene: String, name: String, value: Float) {
        values["$scene.$name"] = value
    }

    override fun set(scene: String, name: String, value: String) {
        texts += "$scene.$name=$value"
    }

    override fun status(scene: String) = status
    override fun ground(scene: String, x: Float, y: Float, width: Float, height: Float, color: Color, corner: Float) = Unit
    override fun window(scene: String, x: Float, y: Float, width: Float, height: Float) = Unit
    override fun words(scene: String, key: String, text: String, style: TextStyle, x: Float, y: Float) = Unit
    override fun panel(scene: String, key: String, x: Float, y: Float, width: Float, height: Float, color: Color, corner: Float) =
        Unit

    override fun remove(chapter: String) = Unit
    override fun pointer(scene: String, act: PointerAct, x: Float, y: Float, touch: Boolean) = Unit
    override fun listen(scene: String, onEvent: (name: String, value: String) -> Unit): () -> Unit = {}
}
