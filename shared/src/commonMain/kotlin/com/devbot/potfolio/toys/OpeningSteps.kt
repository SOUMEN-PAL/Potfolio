package com.devbot.potfolio.toys

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.content.StackStep
import com.devbot.potfolio.content.ToyCopy
import com.devbot.potfolio.content.ToySection
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign

/*
 * The opening in a narrow window. The words about a layer stand still at the window's foot, straight on the ground, while the
 * layer comes out of the stack over them; the scroll changes them in their place. Nothing lies over the phone.
 *
 * One swipe is one layer (see Stops), and on the way there all of it follows the finger: the layer, its name, and its bar in the index.
 */

/**
 * The way down through the layers in a narrow window, in pixels: how tall the window is, how far down the first screen's [words]
 * reach, and how much room the tallest layer's words take at the window's foot, its [caption].
 *
 * The page comes to rest at one layer after the other. Where it is between them is counted from 0, the chapter's top, over 1, the
 * first layer, to [layers]. The scene counts the same way, see stepAt in scenes/top.js.
 */
@Immutable
internal data class StepTrack(val window: Float, val words: Float, val caption: Float, val layers: Int) {
    /** The first screen's words are gone by then, and there was time for the opening sentence. */
    private val first: Float = max(window * 1.2f, words + window * 0.6f)

    /** About as far as a thumb goes. */
    private val step: Float = window * 0.4f

    /** From here on all goes by with the page: the next chapter comes. */
    private val end: Float = rest(layers - 1) + window * 0.07f
    val height: Float = end + window

    /** From the window's top to the words. */
    val captionTop: Float = window - caption

    /** How far the page is scrolled when it is all about the [layer]th, from 0. */
    fun rest(layer: Int): Float = first + step * layer

    /** The same for the sentence over them all. */
    val sentence: Float = first * 0.72f

    /**
     * Where the page comes to rest, with the chapter's top at [top]: at the sentence, and then at each of the layers. From where the
     * better half of the first screen's words is gone it goes on to the sentence: in between there would be nothing to read.
     */
    fun stops(top: Int, density: Float) = Stops(
        top = top.toFloat(),
        // A whole pixel, or the page would stand past it when it was sent there.
        door = floor(top + words * 0.55f),
        places = listOf(top + sentence) + List(layers) { top + rest(it) },
        end = top + end,
        window = window,
        // How far a finger's speed takes the page has nothing to do with the window. A quick thumb gets to 2600 dp.
        far = 3_000 * density,
    )

    fun at(scrolled: Float): Float = if (scrolled < first) scrolled / first else 1 + (scrolled - first) / step

    /** How far words whose place is at [rest] have to move to stand still in the window, with the page [scrolled]. */
    fun hold(rest: Float, scrolled: Float): Float = scrolled.coerceIn(0f, end) - rest

    /** How far the words of a [layer] are from their place [at] this point: 0 there, 1 not come yet, and -1 gone by. */
    fun away(layer: Int, at: Float): Float {
        val left = layer + 1 - at
        return when {
            layer == 0 && left > 0 -> ((left - 0.02f) / (SentenceEnds - 0.02f)).coerceIn(0f, 1f)
            layer == layers - 1 && left < 0 -> 0f
            // One name goes as the next one comes, all the way between their places. Only close to those they stand still.
            else -> sign(left) * ((abs(left) - 0.1f) / 0.8f).coerceIn(0f, 1f)
        }
    }

    /** The same for the sentence. */
    fun sentenceAway(at: Float): Float = when {
        at < 0.7f -> ((0.64f - at) / 0.14f).coerceIn(0f, 1f)
        // Words are gone halfway out of their place, so it makes room just as the first name begins to roll in.
        else -> -((at - (1 - SentenceEnds - 0.08f)) / 0.16f).coerceIn(0f, 1f)
    }

    /** The layer it is about [at] this point, or -1 before the first. */
    fun layer(at: Float): Int = if (at < 1 - SentenceEnds) -1 else (at.roundToInt() - 1).coerceIn(0, layers - 1)

    /** How much it is about this [layer] at this point, from 0 to 1. Between two of them it is about both. */
    fun share(layer: Int, at: Float): Float = (1 - abs(at.coerceIn(1f, layers.toFloat()) - 1 - layer)).coerceAtLeast(0f)

    private companion object {
        /** So long before the first layer the sentence has gone, and the first name begins to come. */
        const val SentenceEnds = 0.14f
    }
}

/**
 * The first screen's words, [hero], and under them the way down through the [steps]. Every layer's words have their place down
 * the page where the page is all about them, for screen readers and for whoever is brought back there. They are only drawn
 * somewhere else: held at the window's foot, where one name rolls on to the next like the numbers of a counter.
 */
@Composable
internal fun NarrowSteps(page: ToyPageState, steps: List<StackStep>, sizes: OpeningSizes, places: OpeningPlaces, hero: @Composable () -> Unit) {
    val m = sizes.m
    val type = LocalToyType.current
    val still = LocalReducedMotion.current
    val short = m.short
    val window = with(LocalDensity.current) { m.height.dp.toPx() }
    val name = nameStyle(steps, type.h2, sizes)

    /** Held in the window, and so far from its place there as [away] says: of its own height if it [rolls], or else of 26 dp. */
    fun held(rest: (StepTrack) -> Float, away: (StepTrack, Float) -> Float, rolls: Boolean): Modifier {
        fun scrolled() = (page.scroll.value - page.topOf(ToySection.Top)).toFloat()
        val inPlace = Modifier.graphicsLayer {
            val track = places.track ?: return@graphicsLayer
            translationY = track.hold(rest(track), scrolled())
            clip = rolls
        }
        return inPlace.graphicsLayer {
            val track = places.track ?: return@graphicsLayer
            val off = away(track, track.at(scrolled()))
            // Whoever asked for less motion sees one go and the next one come.
            alpha = if (rolls && !still) (if (abs(off) < 1f) 1f else 0f) else (1 - abs(off) * 2).coerceAtLeast(0f)
            if (!still) translationY = off * if (rolls) size.height else 26.dp.toPx()
        }
    }

    Layout(
        content = {
            hero()
            ToyText(
                ToyCopy.StackIntro,
                type.lead.copy(fontSize = if (short) 20.sp else maxOf(22f, type.lead.fontSize.value).sp, fontWeight = FontWeight.Bold, lineHeight = 1.25.em),
                balance = true,
                maxCh = 40f,
                drawn = held(StepTrack::sentence, StepTrack::sentenceAway, rolls = false),
            )
            steps.forEachIndexed { i, step ->
                val rest = { track: StepTrack -> track.rest(i) }
                val away = { track: StepTrack, at: Float -> track.away(i, at) }
                Column(verticalArrangement = Arrangement.spacedBy(if (short) 3.dp else 5.dp)) {
                    ToyText(step.name, name, Modifier.outdent(name.fontSize.value), heading = true, drawn = held(rest, away, rolls = true))
                    val made = type.h3.copy(lineHeight = 1.22.em)
                    ToyText(step.made, if (short) made.copy(fontSize = 18.sp) else made, heading = true, balance = true, drawn = held(rest, away, rolls = false))
                    ToyText(step.note, sizes.narrowBody(type), maxCh = 44f, drawn = held(rest, away, rolls = false))
                }
            }
        },
        Modifier.graphicsLayer(),
    ) { measurables, constraints ->
        val side = m.gutter.roundToPx()
        val room = constraints.maxWidth - side * 2
        val words = measurables.mapIndexed { i, it ->
            it.measure(Constraints(maxWidth = if (i == 0) constraints.maxWidth else if (i == 1) room else room - IndexRoom.dp.roundToPx()))
        }
        val foot = (if (short) 14.dp else 24.dp).roundToPx()
        val track = StepTrack(window, words[0].height.toFloat(), words.drop(1).maxOf { it.height + foot }.toFloat(), steps.size)
        places.track(track)
        layout(constraints.maxWidth, track.height.roundToInt()) {
            words[0].place(0, 0)
            words.drop(1).forEachIndexed { i, it ->
                it.place(side, ((if (i == 0) track.sentence else track.rest(i - 1)) + track.captionTop).roundToInt())
            }
        }
    }
}

/** The names' style, small enough for the longest of them to have room beside the index. Their line is tall enough for all of their letters. */
@Composable
private fun nameStyle(steps: List<StackStep>, style: TextStyle, sizes: OpeningSizes): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(measurer, steps, style, sizes, density) {
        val room = with(density) { (sizes.m.width - sizes.m.gutter.value * 2 - IndexRoom).dp.toPx() }
        val widest = steps.maxOf { measurer.measure(it.name, style.copy(fontSize = 100.sp), softWrap = false).size.width }
        style.copy(fontSize = minOf(sizes.stepName, 100 * room / widest).sp, lineHeight = 1.14.em)
    }
}

/** What the index takes of the words' room, in dp. */
private const val IndexRoom = 72f

/** The stack again, small, beside the words: which layer they are about, and a way to each of the others. */
@Composable
internal fun BoxScope.LayerIndex(page: ToyPageState, steps: List<StackStep>, places: OpeningPlaces, modifier: Modifier) {
    // In a window of another size it is the one before until the words are laid out: the index stays, and the keyboard on it.
    var known by remember { mutableStateOf(places.track) }
    val track = places.track ?: known ?: return
    SideEffect { known = track }
    val now by remember(page, track) {
        derivedStateOf { track.run { layer(at((page.scroll.value - page.topOf(ToySection.Top)).toFloat())) } }
    }
    val fade = remember { Animatable(0f) }
    val reduced = LocalReducedMotion.current
    LaunchedEffect(Unit) { if (reduced) fade.snapTo(1f) else fade.animateTo(1f, tween(300, easing = CssEase)) }
    Column(
        modifier
            .align(Alignment.TopEnd)
            .offset { IntOffset(0, track.captionTop.roundToInt()) }
            .padding(end = LocalToyMetrics.current.gutter - 6.dp, top = 8.dp)
            .graphicsLayer { alpha = fade.value }
            .selectableGroup(),
    ) {
        steps.forEachIndexed { i, step ->
            val source = remember { MutableInteractionSource() }
            val on = i == now
            val color = LayerColors[i % LayerColors.size].let { if (it == Toy.Ink) lit(it, Night.KeyOnSheet) else it }
            Box(
                Modifier
                    .focusRing(source, corner = 8.dp)
                    .press(source, { page.glideTo((page.topOf(ToySection.Top) + track.rest(i)).roundToInt()) }, role = Role.RadioButton)
                    .picked(on)
                    .semantics { contentDescription = ToyCopy.showLayer(step.name) }
                    .size(66.dp, 26.dp)
                    .drawBehind {
                        val bar = Size(44.dp.toPx(), 17.dp.toPx())
                        val out = track.run { share(i, at((page.scroll.value - page.topOf(ToySection.Top)).toFloat())) }
                        val at = Offset(size.width - bar.width - (6 + 14 * out).dp.toPx(), 2.dp.toPx())
                        val corner = CornerRadius(6.dp.toPx())
                        drawRoundRect(mix(color, Color.Black, 0.32f), at + Offset(0f, 4.dp.toPx()), bar, corner)
                        drawRoundRect(color, at, bar, corner)
                    },
            )
        }
    }
}

/** The plastics of the layers, as in the scene. */
private val LayerColors = listOf(Toy.Ink, Toy.Lilac, Toy.Butter, Toy.White, Toy.Sky)
