@file:OptIn(ExperimentalWasmJsInterop::class)

package com.devbot.potfolio.stage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

/**
 * The stage in a browser: three.js on a canvas of its own, under Compose's. index.html holds the
 * element it lives in and stage/host.js looks after it; this only passes the calls on.
 */
private class WebStage : Stage {
    private val scenes = mutableStateMapOf<String, SceneStatus>()

    /** For every scene, until one says otherwise. */
    private val all = ""

    fun open() = openJs { scene, status ->
        scenes[scene] = when (status) {
            "ready" -> SceneStatus.Ready
            "loading" -> SceneStatus.Loading
            else -> SceneStatus.Off
        }
    }

    override fun status(scene: String): SceneStatus = scenes[scene] ?: scenes[all] ?: SceneStatus.Loading

    override fun ground(scene: String, x: Float, y: Float, width: Float, height: Float, color: Color, corner: Float) =
        groundJs(scene, x, y, width, height, color.css(), corner)

    override fun window(scene: String, x: Float, y: Float, width: Float, height: Float) = windowJs(scene, x, y, width, height)

    override fun words(scene: String, key: String, text: String, style: TextStyle, x: Float, y: Float) =
        wordsJs(
            // The last two in ems, as the theme gives them and CSS takes them.
            scene, key, text, x, y, style.color.css(), style.fontSize.value, style.lineHeight.value, style.letterSpacing.value,
        )

    override fun panel(
        scene: String, key: String, x: Float, y: Float, width: Float, height: Float, color: Color, corner: Float,
    ) = panelJs(scene, key, x, y, width, height, if (width > 0f) color.css() else "", corner)

    override fun night(chapter: String, on: Boolean) = nightJs(chapter, on)

    override fun aim(chapter: String) = aimJs(chapter)

    override fun remove(chapter: String) = removeJs(chapter)

    override fun set(scene: String, name: String, value: Float) = setNumberJs(scene, name, value)

    override fun set(scene: String, name: String, value: String) = setTextJs(scene, name, value)

    override fun pointer(scene: String, act: PointerAct, x: Float, y: Float, touch: Boolean) =
        pointerJs(scene, act.name.lowercase(), x, y, touch)

    override fun listen(scene: String, onEvent: (name: String, value: String) -> Unit): () -> Unit {
        var on = true
        val stop = listenJs(scene) { name, value -> if (on) onEvent(name, value) }
        return {
            on = false
            stop()
        }
    }
}

private fun Color.css(): String = "#" + (toArgb() and 0xFFFFFF).toString(16).padStart(6, '0')

@Composable
internal actual fun rememberStage(): Stage {
    val stage = remember { WebStage() }
    // After the page's own first frames: the host then downloads three.js and the nearest scene.
    LaunchedEffect(stage) {
        repeat(2) { withFrameNanos { } }
        stage.open()
    }
    DisposableEffect(stage) { onDispose { closeJs() } }
    return stage
}

// Kotlin/Wasm only allows js("…") as the whole body of a top-level function. If host.js never arrived
// there is no 3D, and the page goes on without it.
private fun openJs(onStatus: (scene: String, status: String) -> Unit): Unit =
    js("{ if (window.toyStage) window.toyStage.open(onStatus); else onStatus('', 'off'); }")

private fun closeJs(): Unit = js("{ if (window.toyStage) window.toyStage.close(); }")

private fun groundJs(scene: String, x: Float, y: Float, w: Float, h: Float, color: String, corner: Float): Unit =
    js("{ if (window.toyStage) window.toyStage.ground(scene, x, y, w, h, color, corner); }")

private fun windowJs(scene: String, x: Float, y: Float, w: Float, h: Float): Unit =
    js("{ if (window.toyStage) window.toyStage.window(scene, x, y, w, h); }")

private fun wordsJs(
    scene: String, key: String, text: String, x: Float, y: Float, color: String, size: Float, lineHeight: Float, tracking: Float,
): Unit = js("{ if (window.toyStage) window.toyStage.words(scene, key, text, x, y, color, size, lineHeight, tracking); }")

private fun panelJs(
    scene: String, key: String, x: Float, y: Float, w: Float, h: Float, color: String, corner: Float,
): Unit = js("{ if (window.toyStage) window.toyStage.panel(scene, key, x, y, w, h, color, corner); }")

private fun nightJs(chapter: String, on: Boolean): Unit =
    js("{ if (window.toyStage) window.toyStage.night(chapter, on); }")

private fun aimJs(chapter: String): Unit = js("{ if (window.toyStage) window.toyStage.aim(chapter); }")

private fun removeJs(chapter: String): Unit = js("{ if (window.toyStage) window.toyStage.remove(chapter); }")

private fun setNumberJs(scene: String, name: String, value: Float): Unit =
    js("{ if (window.toyStage) window.toyStage.set(scene, name, value); }")

private fun setTextJs(scene: String, name: String, value: String): Unit =
    js("{ if (window.toyStage) window.toyStage.set(scene, name, value); }")

private fun pointerJs(scene: String, act: String, x: Float, y: Float, touch: Boolean): Unit =
    js("{ if (window.toyStage) window.toyStage.pointer(scene, act, x, y, touch); }")

private fun listenJs(scene: String, onEvent: (name: String, value: String) -> Unit): () -> Unit =
    js("window.toyStage ? window.toyStage.listen(scene, onEvent) : () => {}")
