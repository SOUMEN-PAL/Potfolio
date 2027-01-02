package com.devbot.potfolio.stage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

/**
 * How far a scene has got. One that is far up or down the page is [Loading] again, until the visitor comes back.
 * [Off] means there is no 3D here, and the page has to do without it. That is for good, unless the browser took the
 * graphics away and gives them back.
 */
enum class SceneStatus { Loading, Ready, Off }

/** What the pointer did over a scene. [Leave] is a mouse going away; [Cancel] is a touch the page took for scrolling. */
enum class PointerAct { Move, Down, Up, Cancel, Leave }

/**
 * The 3D behind the page. The platform draws it under Compose's own drawing, and the page cuts a
 * window onto each scene (see [stageWindow]).
 *
 * The page and the scenes share as little as possible. Compose owns the layout, every word and
 * control, and the state behind them: it says where things are and what they are set to. A scene owns
 * its models, its light and its motion. What a scene has to know goes in through [set], and what
 * happens in it comes back through [listen]; each scene's script lists its names at the top.
 *
 * A chapter's scene is called what its [chapter][com.devbot.potfolio.content.ToySection.id] is. One with several
 * windows has a scene for each, called "pair/notes" after the first one's "pair". The platform builds a scene when its
 * window comes near, and takes it down again when it is far away.
 *
 * Every place is in dp from the top left of the app's window, and is told during layout, on each
 * step of a scroll, so the 3D moves in the same frame as the page.
 */
@Stable
interface Stage {
    /** Snapshot state, so what depends on it recomposes when the scene arrives. */
    fun status(scene: String): SceneStatus

    /** The chapter that [scene] belongs to: a flat [color] with its top corners rounded by [corner]. Later ones lie over earlier ones. */
    fun ground(scene: String, x: Float, y: Float, width: Float, height: Float, color: Color, corner: Float)

    /** Where the window onto [scene] is. */
    fun window(scene: String, x: Float, y: Float, width: Float, height: Float)

    /**
     * Words in the wide face that stand between the ground and the 3D, so the scene passes in front
     * of them. [text] has its line breaks already; an empty one takes the words away.
     */
    fun words(scene: String, key: String, text: String, style: TextStyle, x: Float, y: Float)

    /**
     * A flat box that stands between the ground and the 3D, under the words: a card with a scene on it. One without a
     * width goes away. As with [words], [key] is the only one of its name in the chapter.
     */
    fun panel(scene: String, key: String, x: Float, y: Float, width: Float, height: Float, color: Color, corner: Float)

    /** Whether the light is off in [chapter]. Its scenes go by it. */
    fun night(chapter: String, on: Boolean)

    /** The page is on its way to [chapter]: its scene is needed next, and none of those that the way leads past. */
    fun aim(chapter: String)

    /** The chapter has left the page, with everything told about it and all its scenes. */
    fun remove(chapter: String)

    fun set(scene: String, name: String, value: Float)

    fun set(scene: String, name: String, value: String)

    fun pointer(scene: String, act: PointerAct, x: Float, y: Float, touch: Boolean)

    /** Calls [onEvent] with everything [scene] reports, until the result is called. Any number may listen to the same one. */
    fun listen(scene: String, onEvent: (name: String, value: String) -> Unit): () -> Unit
}

/** The page's one stage, for as long as the caller is on the page. It starts to load once the page has drawn itself. */
@Composable
internal expect fun rememberStage(): Stage
