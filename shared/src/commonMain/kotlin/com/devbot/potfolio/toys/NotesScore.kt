package com.devbot.potfolio.toys

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.content.CodingProfile
import com.devbot.potfolio.content.NotesCopy
import com.devbot.potfolio.content.Portfolio
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The numbers: a key for every problem solved on LeetCode, and a card with those from GeeksforGeeks. */
@Composable
internal fun NotesScore(portfolio: Portfolio) {
    val m = LocalToyMetrics.current
    val sizes = remember(m) { NotesScoreSizes(m) }
    val (leetCode, geeks) = portfolio.practice.profiles
    Layout(
        content = {
            LeetCode(leetCode, sizes)
            Geeks(geeks, sizes)
        },
        Modifier.fillMaxWidth().padding(top = sizes.above.dp, start = m.inset),
    ) { (wall, card), constraints ->
        val left = wall.measure(wide(sizes.wall))
        if (sizes.stacked) {
            val under = card.measure(wide(sizes.card))
            layout(constraints.maxWidth, left.height + px(sizes.gap) + under.height) {
                left.place(0, 0)
                under.place(0, left.height + px(sizes.gap))
            }
        } else {
            // Both are as tall as the taller one.
            val tall = max(left.height, card.maxIntrinsicHeight(px(sizes.card)))
            val beside = card.measure(Constraints.fixed(px(sizes.card), tall))
            layout(constraints.maxWidth, tall) {
                left.place(0, 0)
                beside.place(px(sizes.wall + sizes.gap), 0)
            }
        }
    }
}

@Composable
private fun LeetCode(profile: CodingProfile, sizes: NotesScoreSizes) {
    val type = LocalToyType.current
    val solved = remember(profile) { NotesCopy.solved(profile) }
    Column {
        Total(solved.all, solved.words, sizes)
        val wall = remember(sizes, solved) { NotesKeyWall(sizes.wall, solved.kinds.map { it.first }) }
        Labels(solved.kinds, wall, sizes)
        Caps(wall)
        val small = type.body.copy(fontSize = sizes.small.sp)
        // At either end of a line, or under each other where they don't fit.
        Layout(
            content = {
                Figure(solved.rating.first, solved.rating.second, type.h2.copy(fontSize = sizes.rate.sp), small, apart = 0.12f)
                Handle(profile, sizes.small)
            },
            Modifier.fillMaxWidth().padding(top = sizes.rateTop.dp),
        ) { (rating, link), constraints ->
            val one = rating.measure(Constraints())
            val other = link.measure(Constraints())
            if (one.width + px(24f) + other.width <= constraints.maxWidth) {
                val tall = max(one.height, other.height)
                layout(constraints.maxWidth, tall) {
                    one.place(0, (tall - one.height) / 2)
                    other.place(constraints.maxWidth - other.width, (tall - other.height) / 2)
                }
            } else {
                layout(constraints.maxWidth, one.height + px(4f) + other.height) {
                    one.place(0, 0)
                    other.place(0, one.height + px(4f))
                }
            }
        }
    }
}

/** How many, very large, and [words] for it at their foot, or under them. */
@Composable
private fun Total(count: String, words: String, sizes: NotesScoreSizes) {
    val type = LocalToyType.current
    val large = type.h2.copy(fontSize = sizes.all.sp, lineHeight = 0.76.em)
    val small = type.body.copy(fontSize = sizes.words.sp, lineHeight = 1.3.em)
    val measurer = rememberTextMeasurer()
    val wide = remember(measurer, count, large) { measurer.ems(count, large) * sizes.all }
    // The wide letters start a little in from their own edge.
    val out = sizes.all * 0.03f
    val left = if (sizes.narrow) 0f else wide - out + 24f
    val room = if (sizes.narrow) sizes.wall else minOf(sizes.wall - left, sizes.words * 13f)
    Layout(
        content = {
            ToyText(count, large, room = wide + 1f)
            ToyText(words, small, balance = true, room = room)
        },
    ) { (number, text), _ ->
        val one = number.measure(wide(wide + 1f))
        val other = text.measure(wide(room))
        val under = if (sizes.narrow) one.height + px(14f) else 0
        val tall = max(one.height, other.height)
        layout(px(sizes.wall), if (sizes.narrow) under + other.height else tall) {
            one.place(px(-out), if (sizes.narrow) 0 else tall - one.height)
            other.place(px(left), if (sizes.narrow) under else tall - other.height)
        }
    }
}

/** What the wall's colours stand for, each over where its keys begin. */
@Composable
private fun Labels(kinds: List<Pair<Int, String>>, wall: NotesKeyWall, sizes: NotesScoreSizes) {
    val type = LocalToyType.current
    val large = type.h2.copy(fontSize = sizes.count.sp, lineHeight = 1.em, letterSpacing = (-0.02).em)
    val small = type.body.copy(fontSize = sizes.label.sp, lineHeight = 1.em)
    Layout(
        content = { for ((count, kind) in kinds) Figure("$count", kind, large, small, apart = 0.1f, under = if (sizes.narrow) 3f else null) },
        Modifier.padding(top = sizes.wallTop.dp, bottom = 12.dp),
    ) { labels, _ ->
        val placed = labels.map { it.measure(Constraints()) }
        layout(px(sizes.wall), placed.maxOf { it.height }) {
            placed.forEachIndexed { i, label -> label.place(px(wall.label(i)), 0) }
        }
    }
}

/**
 * A number in the wide face with a word after it, on one line, [apart] in the number's own letter heights besides the space
 * between them. Or the word is so far [under] it.
 */
@Composable
private fun Figure(number: String, word: String, large: TextStyle, small: TextStyle, apart: Float, under: Float? = null) {
    val measurer = rememberTextMeasurer()
    val one = remember(measurer, number, large) { measurer.measure(number, large, softWrap = false) }
    val other = remember(measurer, word, small) { measurer.measure(word, small, softWrap = false) }
    val space = remember(measurer, small) { measurer.ems(" ", small) }
    Layout(
        {},
        Modifier.semantics { text = AnnotatedString("$number $word") }.outlined(words = true).drawBehind {
            val size = large.fontSize.toPx()
            val top = size * large.lineHeight.value
            // The line's height is shared above and below the letters.
            val base = top / 2 + size * WideBase
            drawText(one, topLeft = Offset(0f, base - one.firstBaseline))
            val at = if (under == null) {
                Offset(one.size.width + size * apart + small.fontSize.toPx() * space, base)
            } else {
                Offset(0f, top + under.dp.toPx() + small.fontSize.toPx() * (small.lineHeight.value / 2 + Middle))
            }
            drawText(other, topLeft = at - Offset(0f, other.firstBaseline))
        },
    ) { _, _ ->
        val size = large.fontSize.toPx()
        val top = size * large.lineHeight.value
        val line = small.fontSize.toPx() * small.lineHeight.value
        val width = if (under == null) one.size.width + size * apart + small.fontSize.toPx() * space + other.size.width else max(one.size.width, other.size.width).toFloat()
        // The word's line may reach below the number's.
        val foot = top / 2 + size * WideBase + line / 2 - small.fontSize.toPx() * Middle
        val height = if (under == null) max(top, foot) else top + px(under) + line
        layout(width.roundToInt(), height.roundToInt()) { }
    }
}

/** From the middle of a line in the wide face down to its baseline, in letter heights. */
private const val WideBase = 0.355f

@Composable
private fun Handle(profile: CodingProfile, size: Float) {
    val style = LocalToyType.current.body.copy(LocalGround.current.ink, size.sp, FontWeight.Bold)
    ShelfLink(NotesCopy.handle(profile), profile.url, style, Modifier.height(44.dp))
}

/* ---- The wall -------------------------------------------------------------------------- */

private val EasyCap = Toy.Sky
private val MediumCap = Color(0xFF3D5DFF)
private val HardCap = Toy.Persimmon
private val CapSide = Color(0xFF0B1030)

/** The keys of the wall that have been touched: how far down each is, from 0 to 1. The others don't move. */
@Stable
private class NotesTouched(private val scope: CoroutineScope, private val still: Boolean) {
    val keys = mutableStateMapOf<Int, Animatable<Float, *>>()
    private var on: Int? = null

    /** The mouse has gone to [key], or off all of them. The one it leaves springs back, so a sweep leaves a trail. */
    fun touch(key: Int?) {
        if (key == on) return
        on?.let { last -> scope.launch { up(last) } }
        on = key
        if (key != null) {
            val down = keys.getOrPut(key) { Animatable(0f) }
            scope.launch { if (still) down.snapTo(1f) else down.animateTo(1f, tween(50)) }
        }
    }

    private suspend fun up(key: Int) {
        val down = keys[key] ?: return
        if (still) down.snapTo(0f) else down.animateTo(0f, tween(350, easing = Back))
        if (on != key) keys.remove(key)
    }

    private companion object {
        val Back = CubicBezierEasing(0.3f, 1.8f, 0.5f, 1f)
    }
}

/** A key for every problem: easy, medium and hard ones. One drawing, and nothing for the keyboard or a screen reader. */
@Composable
private fun Caps(wall: NotesKeyWall) {
    val scope = rememberCoroutineScope()
    val still = LocalReducedMotion.current
    val touched = remember(scope, still) { NotesTouched(scope, still) }
    val ends = wall.ends
    fun colour(key: Int) = if (key < ends[0]) EasyCap else if (key < ends[1]) MediumCap else HardCap
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(wall.height.dp)
            .pointerInput(wall, touched) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: continue
                        if (change.type != PointerType.Mouse) continue
                        val at = if (event.type == PointerEventType.Exit) null else wall.under(change.position / density)
                        touched.touch(at)
                    }
                }
            }
            .drawWithCache {
                // Those at rest are three shapes for each colour, made anew only when others are touched.
                val moving = touched.keys.keys.toSet()
                val shapes = listOf(0 until ends[0], ends[0] until ends[1], ends[1] until ends[2]).map { range ->
                    val side = Path()
                    val light = Path()
                    val cap = Path()
                    for (key in range) if (key !in moving) wall.add(key, density, side, light, cap)
                    Triple(side, light, cap) to colour(range.first)
                }
                onDrawBehind {
                    for ((paths, color) in shapes) {
                        drawPath(paths.first, mix(CapSide, color, 0.66f))
                        drawPath(paths.second, mix(color, Color.White, 0.4f))
                        drawPath(paths.third, color)
                    }
                    for (key in moving) touched.keys[key]?.let { cap(wall, key, it.value, colour(key)) }
                }
            },
    )
}

/** Adds [key] at rest to the paths of its side, of the light along its top edge, and of its cap. */
private fun NotesKeyWall.add(key: Int, density: Float, side: Path, light: Path, cap: Path) {
    val at = at(key) * density
    val wide = this.key * density
    val round = CornerRadius(wide * 0.27f)
    val edge = max(density, wide * 0.045f)
    side.addRoundRect(RoundRect(Rect(at + Offset(0f, wide * 0.12f), Size(wide, wide)), round))
    light.addRoundRect(RoundRect(Rect(at, Size(wide, wide)), round))
    cap.addRoundRect(RoundRect(Rect(at.x, at.y + edge, at.x + wide, at.y + wide), round))
}

/** One that is [down] so far, which can be a little less than nothing. */
private fun DrawScope.cap(wall: NotesKeyWall, key: Int, down: Float, color: Color) {
    val wide = wall.key * density
    val at = wall.at(key) * density + Offset(0f, wide * 0.1f * down)
    val round = CornerRadius(wide * 0.27f)
    drawRoundRect(mix(CapSide, color, 0.66f), at + Offset(0f, wide * (0.12f - 0.1f * down)), Size(wide, wide), round)
    drawRoundRect(mix(color, Color.White, (0.4f - 0.2f * down).coerceIn(0f, 1f)), at, Size(wide, wide), round)
    val edge = max(density, wide * 0.045f)
    drawRoundRect(color, at + Offset(0f, edge), Size(wide, wide - edge), round)
}

/* ---- The card -------------------------------------------------------------------------- */

@Composable
private fun Geeks(profile: CodingProfile, sizes: NotesScoreSizes) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    val (all, first, second) = profile.stats
    val sheet = sheetOf(Toy.Butter, ground.ink, ground.soft)
    val words = type.body.copy(fontSize = sizes.words.sp, lineHeight = 1.3.em)
    CompositionLocalProvider(LocalGround provides sheet) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(sheet.ground, RoundedCornerShape(sizes.corner.dp))
                .outlined(corner = sizes.corner.dp)
                .padding(sizes.edge.dp),
            Arrangement.SpaceBetween,
        ) {
            Column(Modifier.padding(bottom = 28.dp)) {
                val large = type.h2.copy(fontSize = sizes.other.sp, lineHeight = 0.76.em)
                ToyText(all.first, large, Modifier.offset(x = (-sizes.other * 0.03f).dp))
                ToyText(NotesCopy.on(profile, all), words, Modifier.padding(top = 18.dp), room = minOf(sizes.words * 11f, sizes.card - sizes.edge * 2))
            }
            Stats(listOf(first, second), sizes)
            Handle(profile, type.body.fontSize.value)
        }
    }
}

/** Under each other, or beside each other where the card is as wide as the window. */
@Composable
private fun Stats(stats: List<Pair<String, String>>, sizes: NotesScoreSizes) {
    val type = LocalToyType.current
    val large = type.h2.copy(fontSize = sizes.stat.sp, lineHeight = 1.em)
    val small = type.body.copy(fontSize = sizes.small.sp)
    Layout(
        content = { for ((number, word) in stats) Figure(number, word, large, small, apart = 0f, under = 4f) },
        Modifier.padding(bottom = 28.dp),
    ) { figures, constraints ->
        val placed = figures.map { it.measure(Constraints()) }
        if (sizes.stacked) {
            layout(constraints.maxWidth, placed.maxOf { it.height }) {
                placed[0].place(0, 0)
                placed[1].place(placed[0].width + px(40f), 0)
            }
        } else {
            layout(constraints.maxWidth, placed.sumOf { it.height } + px(18f)) {
                placed[0].place(0, 0)
                placed[1].place(0, placed[0].height + px(18f))
            }
        }
    }
}
