package com.devbot.potfolio.toys

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.content.ShelfCopy
import com.devbot.potfolio.content.ShelfItem
import kotlin.math.roundToInt

/*
 * The words on the Shelf's 3D ticket. While it lies still the page writes them, so that they are as sharp as all its others.
 * While it turns over they are part of the scene, which prints them on the paper just where the page had them.
 */

/** Something printed on the ticket, in dp from the paper's top left. */
internal sealed interface Printed {
    /** A line of words, whose letters stand on [at]. */
    class Words(val set: TextLayoutResult, val at: Offset, val size: Float, val weight: FontWeight) : Printed

    class Box(val at: Rect, val color: Color, val corner: Float = 0f) : Printed
}

/** All that is on the ticket, and where its [link] is. */
internal class TicketWords(val things: List<Printed>, val link: Rect) {
    /**
     * For the scene: whose ticket it is, and a line for each word and each box. See scenes/shelf.js. A browser sets a whole line
     * a little wider than Compose does, so every word has a place of its own.
     */
    fun print(project: Int): String = things.joinToString("\n", prefix = "$project\n") { thing ->
        when (thing) {
            is Printed.Words -> with(thing) {
                Word.findAll(set.layoutInput.text.text).joinToString("\n") {
                    val x = set.getHorizontalPosition(it.range.first, usePrimaryDirection = true)
                    printed(at + Offset(x / set.layoutInput.density.density, 0f), size, weight, it.value)
                }
            }
            is Printed.Box -> with(thing.at) {
                val color = (thing.color.toArgb() and 0xFFFFFF).toString(16).padStart(6, '0')
                "R ${fixed(left, 2)} ${fixed(top, 2)} ${fixed(width, 2)} ${fixed(height, 2)} ${fixed(thing.corner, 2)} #$color"
            }
        }
    }

    fun DrawScope.draw() {
        for (thing in things) {
            when (thing) {
                is Printed.Words -> {
                    // Skia sets them on a whole pixel. firstBaseline is up to one off, as it follows from a rounded height.
                    val down = (Ascent * thing.size * density).roundToInt().toFloat()
                    drawText(thing.set, topLeft = thing.at * density - Offset(0f, down))
                }
                is Printed.Box -> with(thing.at) {
                    drawRoundRect(thing.color, topLeft * density, size * density, CornerRadius(thing.corner * density))
                }
            }
        }
    }
}

/** The tags' pink on paper that no lamp shines on. */
private val TagByNight = Color(0xFFB7929D)

private val Word = Regex("\\S+")

/** A [word] whose letters stand on [at], as the scene reads it. */
internal fun printed(at: Offset, size: Float, weight: FontWeight, word: String): String =
    "T ${fixed(at.x, 2)} ${fixed(at.y, 2)} ${fixed(size, 2)} ${weight.weight} $word"

@Composable
internal fun rememberTicket(item: ShelfItem, sizes: ShelfSizes): TicketWords {
    val measurer = rememberTextMeasurer()
    // It is paper, by night too, with ink on it: the scene prints the same.
    val type = LocalDayType.current
    val card = lit(LocalGround.current.card, TagByNight)
    val density = LocalDensity.current.density
    // Each is set once: turned to and fro, the ticket shows the same few again and again.
    val done = remember(measurer, type, card, sizes, density) { mutableMapOf<String, TicketWords>() }
    return done.getOrPut(item.key) { measurer.ticket(item, sizes, type, card, density) }
}

/** Sets the words of [item] as large as the paper takes them: the few of one project and the many of another both fill it. */
private fun TextMeasurer.ticket(item: ShelfItem, sizes: ShelfSizes, type: ToyType, card: Color, density: Float): TicketWords {
    val sides = sizes.ticketSides
    val room = sizes.ticket.width - sides * 2
    val foot = sizes.ticket.height - Bottom - FootHeight / 2

    // Without a line height, or it couldn't be told where Skia puts the letters.
    val face = type.body.copy(lineHeight = TextUnit.Unspecified)
    fun style(size: Float, weight: FontWeight) = face.copy(fontSize = size.sp, fontWeight = weight)

    // Letters stand on whole pixels here, wherever they are told to. The scene has to know which.
    fun whole(y: Float) = (y * density).roundToInt() / density
    fun set(text: String, size: Float, weight: FontWeight): Printed.Words {
        val line = measure(text, style(size, weight), softWrap = false)
        return Printed.Words(line, Offset(0f, whole(foot + Middle * size)), size, weight)
    }
    fun Printed.Words.wide() = set.size.width / density
    fun Printed.Words.to(x: Float) = Printed.Words(set, Offset(x, at.y), size, weight)

    // The small print, down to 12 until it fits in its line.
    var link: Printed.Words
    var facts: List<Printed>
    var small = 16f
    while (true) {
        val gap = small * 0.8f
        val chip = small * 0.9f
        val date = set(item.year, small, FontWeight.SemiBold)
        var x = sides + date.wide() + gap
        facts = listOf(date.to(sides)) + item.tags.flatMap { tag ->
            val words = set(tag, chip, FontWeight.SemiBold)
            val height = maxOf(30f, chip * 2.14f)
            val box = Rect(Offset(x, foot - height / 2), Size(words.wide() + chip * 1.6f, height))
            x = box.right + 6f
            listOf(Printed.Box(box, card, height / 2), words.to(box.left + chip * 0.8f))
        }
        link = set(ShelfCopy.link(item, sizes.shortLink), small, FontWeight.Bold)
        if (x - 6f + gap + link.wide() <= sides + room || small <= 12f) break
        small -= 0.5f
    }
    link = link.to(sides + room - link.wide())
    val under = Printed.Box(Rect(link.at.x, link.at.y + 4f, sides + room, link.at.y + 6f), Toy.Ink)

    val high = sizes.ticket.height - Top - Bottom - FootHeight - 4f
    fun lines(size: Float) = lines(item.words, style(size, FontWeight.Medium), room * density, balance = false).lines
    val size = largest(sizes.ticketWords, least = 13f) {
        lines(it).size * LinePitch * it <= high
    }
    val words = lines(size).mapIndexed { i, line ->
        Printed.Words(line, Offset(sides, whole(Top + size * (LinePitch * (i + 0.5f) + Middle))), size, FontWeight.Medium)
    }
    val around = Rect(link.at.x - 4f, foot - FootHeight / 2, sides + room + 4f, foot + FootHeight / 2)
    return TicketWords(words + facts + link + under, around)
}

/** The largest of [most] and every half less, down to [least], that [fits]. If one does, all smaller ones do. */
internal fun largest(most: Float, least: Float, fits: (Float) -> Boolean): Float {
    var low = 0
    var high = ((most - least) * 2).toInt()
    // How many halves to take off.
    while (low < high) {
        val middle = (low + high) / 2
        if (fits(most - middle / 2f)) high = middle else low = middle + 1
    }
    return most - low / 2f
}

private const val Top = 13f
private const val Bottom = 3f
private const val FootHeight = 44f
private const val LinePitch = 1.22f

/** From the middle of a line to what its letters stand on, in ems of the page's plain face. */
internal const val Middle = 0.355f

/** How far that face reaches up from there. */
private const val Ascent = 1.005f

/** What stands on the ticket. While it isn't [shown], the scene has it. */
@Composable
internal fun Ticket(item: ShelfItem, words: TicketWords, shown: () -> Boolean) {
    Box(Modifier.outlined().drawBehind { if (shown()) with(words) { draw() } }) {
        Spacer(Modifier.matchParentSize().semantics { text = AnnotatedString(item.words) })
        Spacer(Modifier.matchParentSize().semantics { text = AnnotatedString(item.year + ", " + ShelfCopy.rowTags(item)) })
        val source = remember { MutableInteractionSource() }
        Spacer(
            Modifier
                .placed { words.link }
                .semantics { contentDescription = ShelfCopy.link(item) }
                .press(source, opens(item.url))
                .focusRing(source, corner = 8.dp),
        )
    }
}

/** Opens [url] in a tab of its own. */
@Composable
internal fun opens(url: String): () -> Unit {
    val uri = LocalUriHandler.current
    return { runCatching { uri.openUri(url) } }
}

/**
 * Underlined words that open [url], [label] being what they are called where they are read out of place. The keyboard's ring
 * keeps [clear] of what stands before them.
 */
@Composable
internal fun ShelfLink(
    text: String,
    url: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    label: String? = null,
    align: Alignment = Alignment.CenterStart,
    clear: Dp = 0.dp,
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
            .press(source, opens(url))
            .padding(start = clear)
            .focusRing(source, corner = 8.dp),
        align,
    ) {
        BasicText(text, Modifier.raised().underlined(style), style, softWrap = false)
    }
}

/** A line under a line of words set in [style], as CSS draws one 2 px thick and 4 px down. */
internal fun Modifier.underlined(style: TextStyle): Modifier = drawBehind {
    val size = style.fontSize.toPx()
    val base = size * (style.lineHeight.value / 2 + Middle)
    drawRect(style.color, Offset(0f, base + 4.dp.toPx()), Size(this.size.width, 2.dp.toPx()))
}

/** How wide [text] is in [style], in letter heights. */
internal fun TextMeasurer.ems(text: String, style: TextStyle): Float {
    val set = measure(text, style.copy(fontSize = 100.sp), softWrap = false)
    return set.size.width / set.layoutInput.density.density / 100f
}

/** How wide the date, the tags and the link of [item] are in one line, in dp. */
internal fun TextMeasurer.smallPrint(item: ShelfItem, type: ToyType): Float {
    val size = type.body.fontSize.value
    val semi = type.body.copy(fontWeight = FontWeight.SemiBold)
    val tags = item.tags.sumOf { (ems(it, semi) * 14f + 24f).toDouble() }.toFloat() + 6f * (item.tags.size - 1)
    val link = ems(ShelfCopy.link(item), type.body.copy(fontWeight = FontWeight.Bold)) * size
    return ems(item.year, semi) * size + 14f + tags + 14f + link
}
