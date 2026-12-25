package com.devbot.potfolio.toys

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/*
 * Where everything in the Bluetooth chapter goes, in dp. The heights of its words come in, and
 * places come out, so all of it can be checked without a window.
 */

/** The chapter's sizes in one window. [flat] is without 3D, where only the words are left. */
@Immutable
internal data class PairSizes(val m: ToyMetrics, val flat: Boolean) {
    /**
     * The scene has the whole first screen, and the words stand on it at the left. Narrower, it has a
     * place of its own under them.
     */
    val poster: Boolean = m.width >= 1000f

    /** The steps and the keys are next to each other, under the scene. */
    val beside: Boolean = !poster && m.width >= 640f

    /** The words' column, from side to side. */
    val room: Float = m.width - m.inset.value * 2
    val headline: Float = if (poster) minOf(m.width * 0.06f, m.height * 0.096f, 100f) else m.fluid(38f, 8f, 72f)
    val lead: Float = if (poster) minOf(m.width * 0.0142f, m.height * 0.022f).coerceIn(16f, 22f) else m.fluid(18f, 1.55f, 23f)
    val row: Float = if (poster) high(24f, 3.5f, 40f) else if (beside) 38f else 36f
    val cardEdge: Float = if (poster) high(6f, 0.9f, 10f) else 8f
    val mainKey: Float = if (poster) high(54f, 7.4f, 72f) else 68f
    val keyGap: Float = if (poster) high(12f, 1.7f, 18f) else 16f

    val top: Float = if (poster) high(88f, 12f, 112f) else 104f
    private val foot: Float = if (poster) high(20f, 2.8f, 34f) else 0f

    /** How wide the lead, the steps and the keys are. */
    val column: Float = if (poster) minOf(m.width * 0.314f, 430f) else room
    val half: Float = room / 2
    val leadWidth: Float = if (poster) column else room
    val stepsWidth: Float = if (beside) half else column
    val keysWidth: Float = if (beside) half - BesideGap else column

    /** Places the first screen's parts, given how tall its words are. */
    fun first(headline: Float, lead: Float, steps: Float, keys: Float): FirstScreen {
        val left = m.inset.value
        val leadTop = top + headline + if (poster) high(12f, 2.1f, 26f) else 18f
        val below = leadTop + lead
        if (flat) {
            val list = Offset(left, below + 28f)
            return FirstScreen(Offset(left, top), Offset(left, leadTop), Rect.Zero, list, null, list.y + steps)
        }
        if (poster) {
            val gap = high(4f, 1.4f, 16f)
            val height = maxOf(m.height.coerceIn(720f, 1080f), below + 18f + steps + gap + keys + foot)
            val keysTop = height - foot - keys
            return FirstScreen(
                headline = Offset(left, top),
                lead = Offset(left, leadTop),
                scene = Rect(0f, 0f, m.width, height + 64f),
                steps = Offset(left, keysTop - gap - steps),
                keys = Offset(left, keysTop),
                height = height,
            )
        }
        val scene = Rect(Offset(0f, below), Size(m.width, m.fluid(470f, 80f, 680f)))
        val under = scene.bottom - 8f
        if (beside) {
            val height = 8f + maxOf(steps, keys)
            return FirstScreen(
                Offset(left, top), Offset(left, leadTop), scene,
                steps = Offset(left, under + height - steps),
                keys = Offset(left + half + BesideGap, under + height - keys),
                height = under + height,
            )
        }
        return FirstScreen(
            Offset(left, top), Offset(left, leadTop), scene,
            steps = Offset(left, under + keys + 26f),
            keys = Offset(left, under),
            height = under + keys + 26f + steps,
        )
    }

    /** CSS's `clamp(min, svh, max)`. */
    private fun high(min: Float, vh: Float, max: Float): Float = (m.height * vh / 100f).coerceIn(min, max)
}

private const val BesideGap = 28f

/** The first screen's places. Without 3D there is no [scene], and no [keys] to play it with. */
internal data class FirstScreen(
    val headline: Offset,
    val lead: Offset,
    val scene: Rect,
    val steps: Offset,
    val keys: Offset?,
    val height: Float,
)

/**
 * The statement, the two rules and the five notes, each with a toy: [toys] are where those stand, the
 * statement's first. Sizes that need no words are here; [place] puts them all where they go.
 */
@Immutable
internal data class NotesSizes(val m: ToyMetrics, val flat: Boolean, val room: Float) {
    val wide: Boolean = m.width >= 900f
    val top: Float = m.fluid(56f, 6f, 92f)
    val once: Float = minOf(m.width * 0.046f, 16f + m.width * 0.026f).coerceIn(28f, 54f)
    val edge: Float = m.fluid(22f, 2.6f, 40f)
    val corner: Float = if (wide) 36f else 28f

    /** Above a note's title: beside its toy it is centred, and under it the toy keeps the distance. */
    val edgeTop: Float = if (wide) edge else 6f
    val rulesAcross: Boolean = m.width >= 560f
    val onceWidth: Float = if (wide) (room - Gap) * 7 / 12 else room

    private val twelfth = (room - Gap * 11) / 12
    private val left = twelfth * 5 + Gap * 4
    private val right = twelfth * 7 + Gap * 6

    /** How wide the words of each note are, its edges included. */
    val words: List<Float> = if (wide) listOf(room * 0.4f, left, right, right * 0.5f, left) else List(5) { room }

    fun title(note: Int): Float = if (wide && (note == 0 || note == 2)) m.fluid(34f, 3.9f, 58f) else m.fluid(25f, 2.5f, 38f)
    fun body(note: Int): Float = if (wide && note == 2) m.fluid(16f, 1.4f, 20f) else m.fluid(16f, 1.25f, 18f)

    fun place(once: Float, rules: Float, notes: List<Float>): NotesPlaces =
        if (wide) across(once, rules, notes) else down(once, rules, notes)

    private fun across(once: Float, rules: Float, notes: List<Float>): NotesPlaces {
        val gap = m.fluid(24f, 3f, 44f)
        val made = maxOf(once + gap + rules, if (flat) 0f else 380f - 36f)
        val radios = Rect(onceWidth + Gap, top - 24f, room, top + made + 12f)
        val start = top + made + m.fluid(20f, 3f, 44f) + Gap
        val first = Rect(Offset(0f, start), Size(room, maxOf(m.fluid(380f, 33f, 480f), notes[0])))

        // Two columns that share three rows: the second note's, a step, and the fourth's.
        fun toy(tall: Float) = if (flat) 0f else tall
        val step = m.fluid(20f, 3.4f, 50f)
        val upper = maxOf(notes[1] + toy(m.fluid(210f, 21f, 300f)), notes[2] + toy(240f - 28f) - Gap - step)
        val lower = maxOf(notes[3], toy(m.fluid(330f, 28f, 400f) - 16f), notes[4] + toy(m.fluid(240f, 23f, 330f)) - Gap - step)
        val row = first.bottom + Gap
        val x = left + Gap
        val second = Rect(0f, row, left, row + upper)
        val third = Rect(x, row, room, second.bottom + Gap + step)
        val fourth = Rect(x, third.bottom + Gap, room, third.bottom + Gap + lower)
        val fifth = Rect(0f, second.bottom + Gap, left, fourth.bottom)

        // Words under a toy stand on their card's foot. Without the toy that would leave a gap above them.
        fun under(card: Rect, tall: Float) = Offset(0f, if (flat) card.top else card.bottom - tall)
        val beside = fourth.left + fourth.width / 2
        val tight = m.width <= 1180f
        return NotesPlaces(
            once = Offset(0f, top),
            rules = Offset(0f, top + made - rules),
            cards = listOf(first, second, third, fourth, fifth),
            words = listOf(
                Offset(0f, first.top + (first.height - notes[0]) / 2),
                under(second, notes[1]),
                third.topLeft,
                Offset(fourth.left, fourth.top + (fourth.height - notes[3]) / 2),
                under(fifth, notes[4]),
            ),
            toys = listOf(
                radios,
                Rect(words[0] - 16f, first.top - 26f, room, first.bottom - 20f),
                Rect(0f, second.top, left, second.bottom - notes[1]),
                Rect(third.left - 14f, third.top + notes[2] - 34f, room + 14f, third.bottom - 6f),
                Rect(beside - if (tight) 2f else 26f, fourth.top - 22f, room + if (tight) 16f else 10f, fourth.bottom - 6f),
                Rect(0f, fifth.top, left, fifth.bottom - notes[4]),
            ),
            height = fifth.bottom,
        )
    }

    private fun down(once: Float, rules: Float, notes: List<Float>): NotesPlaces {
        val gap = m.fluid(24f, 3f, 44f)
        fun centred(y: Float, most: Float, ratio: Float): Rect {
            val width = minOf(room, most)
            return Rect(Offset((room - width) / 2, y), Size(width, width / ratio))
        }
        val radios = centred(top + once + gap, most = 560f, ratio = 1.42f)
        val rulesTop = if (flat) top + once + gap else radios.bottom + gap
        var y = rulesTop + rules + m.fluid(20f, 3f, 44f) + Gap
        val cards = mutableListOf<Rect>()
        val words = mutableListOf<Offset>()
        val toys = mutableListOf(radios)
        notes.forEachIndexed { i, tall ->
            val most = if (i == 0) room else if (i == 2) 640f else 520f
            val toy = centred(y + 14f, most, ratio = if (i == 0 || i == 2) 2.05f else 1.5f)
            val under = if (flat) y + edge - edgeTop else toy.bottom + if (i == 3) 32f else 0f
            toys += toy
            words += Offset(0f, under)
            cards += Rect(0f, y, room, under + tall)
            y = under + tall + Gap
        }
        return NotesPlaces(Offset(0f, top), Offset(0f, rulesTop), cards, words, toys, height = y - Gap)
    }

    companion object {
        const val Gap = 20f

        /** Where the scene starts. Any higher, and its window would cut the side off the keys above it. */
        const val Head = 16f

        /** How far the scene goes on under the last note, for what the toys drop. */
        const val Foot = 30f
    }
}

/** Where the notes and all that goes with them are, from the top left of their column. */
internal data class NotesPlaces(
    val once: Offset,
    val rules: Offset,
    val cards: List<Rect>,
    val words: List<Offset>,
    val toys: List<Rect>,
    val height: Float,
)

/** The two roads with five stops each: across the page, or down it with the stops in a list. */
@Immutable
internal data class RoadsSizes(val m: ToyMetrics, val flat: Boolean, val room: Float) {
    val wide: Boolean = m.width >= 900f
    val pair: Boolean = !wide && m.width >= 680f
    val top: Float = m.fluid(64f, 7f, 108f)
    val gap: Float = if (pair) 28f else m.fluid(44f, 5f, 76f)
    val title: Float = m.fluid(28f, 3.9f, 58f)
    private val titleGap: Float = if (wide) m.fluid(12f, 1.9f, 30f) else 10f
    val roadWidth: Float = if (pair) (room - gap) / 2 else room
    private val fifth: Float = (room - 80f) / 5

    /** A stop's words, with the edges their key has around them. */
    val stopWidth: Float = if (wide) fifth + 22f else if (flat) roadWidth else roadWidth - Prop - 6f

    /** Places one road, [x] and [y] from the top left of them both, given how tall its title and each stop's words are. */
    fun road(x: Float, y: Float, title: Float, stops: List<Float>): RoadPlaces {
        val under = y + title + titleGap
        if (wide) {
            val prop = if (flat) 0f else fifth * 0.84f
            val words = under + if (flat) 0f else prop + 14f
            return RoadPlaces(
                title = Offset(x, y),
                props = List(5) { Rect(Offset(x + it * (fifth + 20f), under), Size(fifth, prop)) },
                stops = List(5) { Offset(x + it * (fifth + 20f) - 14f, words) },
                bottom = words + stops.max(),
            )
        }
        val props = mutableListOf<Rect>()
        val words = mutableListOf<Offset>()
        var at = under
        for (stop in stops) {
            val tall = if (flat) stop else maxOf(112f, stop)
            props += Rect(Offset(x, at + (tall - Prop) / 2), Size(Prop, Prop))
            words += Offset(if (flat) x else x + Prop + 6f, at + (tall - stop) / 2)
            at += tall
        }
        return RoadPlaces(Offset(x, y), props, words, bottom = at)
    }

    companion object {
        /** A prop in the list is this wide and tall. */
        const val Prop = 104f

        /** How far the scene goes on under the last road. */
        const val Foot = 20f
    }
}

internal data class RoadPlaces(val title: Offset, val props: List<Rect>, val stops: List<Offset>, val bottom: Float)
