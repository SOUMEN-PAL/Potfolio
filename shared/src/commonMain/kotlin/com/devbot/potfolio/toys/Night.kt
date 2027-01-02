package com.devbot.potfolio.toys

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import com.devbot.potfolio.content.ToySection

/**
 * The page with the light off. What is large, such as a card, goes dark in its own colour and carries light words. What is small,
 * such as a key, keeps its colour: that is what one sees by. The day knows nothing of all this, and looks as it always did.
 */
internal object Night {
    /** The big words. */
    val Moon = Color(0xFFF8F2E8)

    /** All others, and the small print under them. */
    val Print = Color(0xFFD3D0CC)
    val Faint = Color(0xFFA19D9A)

    /** A white key, its side, and one on a sheet. */
    val Key = Color(0xFF35363C)
    val KeySide = Color(0xFF0B0B0D)
    val KeyOnSheet = Color(0xFF3F4047)

    /** A line on a card, or the edge of a field. */
    val Line = Color(0xFF3A3B41)

    /** What a card of one of the toys' plastics is with the light off, and what is written on it. */
    fun card(plastic: Color): Color = when (plastic) {
        Toy.Ink -> Color(0xFF1C1D22)
        Toy.Persimmon -> Color(0xFF3D1A10)
        Toy.Butter -> Color(0xFF35290E)
        Toy.Cobalt -> Color(0xFF172363)
        Toy.Sky -> Color(0xFF1A2A38)
        Toy.Lilac -> Color(0xFF282240)
        Pink -> Color(0xFF391E28)
        else -> Color(0xFF232428)
    }

    fun on(plastic: Color): Color = when (plastic) {
        Toy.Persimmon -> Color(0xFFFFD0C1)
        Toy.Butter -> Color(0xFFFFE2A0)
        Toy.Cobalt -> Color(0xFFE0E5FF)
        Toy.Sky -> Color(0xFFD2E7FB)
        Toy.Lilac -> Color(0xFFE4DBFF)
        Pink -> Color(0xFFFFD5E1)
        else -> Moon
    }
}

/** The pink of the shelf. */
internal val Pink = Color(0xFFFFB5CC)

/** Whether the light is off here. It is read where something looks different then, so only that is drawn again. */
internal val LocalNight = compositionLocalOf { false }

/** One colour while the light is on, and another while it is off. */
@Composable
@ReadOnlyComposable
internal fun lit(day: Color, night: Color): Color = if (LocalNight.current) night else day

@Composable
@ReadOnlyComposable
internal fun lit(day: Float, night: Float): Float = if (LocalNight.current) night else day

/** For pictures that were taken by day: null while the light is on. */
@Composable
@ReadOnlyComposable
internal fun dimmed(): ColorFilter? = if (LocalNight.current) Dimmed else null

private val Dimmed by lazy { ColorFilter.tint(Color(0xFFB4B2BC), BlendMode.Modulate) }

/** A large card of [plastic] with [ink] on it, and [soft] for its small print. */
@Composable
internal fun sheetOf(plastic: Color, ink: Color = Toy.Ink, soft: Color = ink): ToyGround {
    val night = LocalNight.current
    return remember(night, plastic, ink, soft) {
        if (night) {
            val on = Night.on(plastic)
            val card = Night.card(plastic)
            ToyGround(card, on, if (soft == ink) on else mix(on, card, 0.3f), mix(card, on, 0.1f), lamp = plastic)
        } else {
            ToyGround(plastic, ink, soft)
        }
    }
}

/**
 * The light over the page. Every chapter is told of it by itself: all of them at once would hold the page up for a moment, and
 * nobody sees more than the one that is on screen.
 */
@Stable
internal class Lights(night: Boolean = false) {
    /** How the visitor left the switch. */
    var night by mutableStateOf(night)
        private set

    /** The light is on its way in the opening, and that is all there is to see. */
    var turning by mutableStateOf(false)

    /** Pip does it, or is about to: nothing of the page is to stand before him. */
    var shown by mutableStateOf(false)

    /** Goes up each time the scene wants a picture of the page as it is: it takes that from the page's canvas, right after it was drawn. */
    var pictures by mutableIntStateOf(0)

    /** The last of them that the scene was told of. */
    var taken = 0

    private val told = mutableStateMapOf<ToySection, Boolean>()
    private val first = night

    fun nightIn(section: ToySection): Boolean = told[section] ?: first

    /** The switch, seen from the chapter [here], which goes along at once. */
    fun turn(night: Boolean, here: ToySection) {
        this.night = night
        told[here] = night
    }

    /** Those that don't know yet, the ones next to [here] first. */
    fun waiting(here: ToySection): List<ToySection> =
        ToySection.entries.filter { nightIn(it) != night }.sortedBy { (it.ordinal - here.ordinal).let { by -> if (by < 0) 100 - by else by } }

    fun tell(section: ToySection) {
        told[section] = night
    }
}

/** The switch in the bar. Where the opening's cord hangs it pulls that, for Pip to see to it. Elsewhere the light has changed at once. */
internal fun Lights.press(page: ToyPageState) {
    page.pullCord?.let { return it() }
    turn(!night, here = page.under)
    keepNight(night)
}

/** Whether the visitor left the light off the last time. */
internal expect fun keptNight(): Boolean

/** Remembers how they leave it. index.html and stage/host.js go by it before the page is there. */
internal expect fun keepNight(night: Boolean)

/** What [content] draws, it draws with the light on or off. */
@Composable
internal fun Lit(night: Boolean, content: @Composable () -> Unit) {
    val day = LocalDayType.current
    val type = remember(day, night) { if (night) day.byNight() else day }
    CompositionLocalProvider(LocalNight provides night, LocalToyType provides type, content = content)
}
