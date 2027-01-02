package com.devbot.potfolio.toys

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.devbot.potfolio.content.BeaconCopy
import com.devbot.potfolio.content.ChapterText
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.Sdk
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.SceneStatus
import com.devbot.potfolio.stage.WordsBehind
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.Font
import potfolio.shared.generated.resources.Res
import potfolio.shared.generated.resources.lighthouse_browser
import potfolio.shared.generated.resources.lighthouse_phone
import potfolio.shared.generated.resources.lighthouse_tower
import potfolio.shared.generated.resources.spline_sans_mono

private const val FirstTag = "toy-lighthouse-first"
private const val SceneTag = "toy-lighthouse-scene"
private const val BoxTag = "toy-lighthouse-box"

/**
 * The fourth chapter: a toy lighthouse the visitor sends messages from, to three devices on its sea,
 * and a gull who hates all of it. Then the morning it was built for, drawn to scale; why it was
 * built; and its three parts.
 */
@Composable
internal fun BeaconChapter(page: ToyPageState, portfolio: Portfolio) {
    val m = LocalToyMetrics.current
    val room = minOf(m.width, 1400f) - m.gutter.value * 2
    val near = isNear(page)
    ToyChapter(page, ToySection.Beacon) {
        Column(Modifier.fillMaxWidth().padding(bottom = m.space + m.lap)) {
            FirstScreen(page, portfolio.featuredSdk)
            Box(Modifier.fillMaxWidth()) {
                Wrap(Modifier.padding(top = m.fluid(48f, 5f, 72f).dp)) {
                    val sizes = remember(m, room) { BeaconPartsSizes(m, room) }
                    val chapter = portfolio.chapter(PageSection.UnderTheUi)
                    Column(verticalArrangement = Arrangement.spacedBy(m.fluid(52f, 6.2f, 92f).dp)) {
                        BeaconWallCard(chapter, room, near)
                        Why(chapter, sizes)
                        Parts(listOf(portfolio.featuredSdk) + portfolio.otherSdks, sizes, near)
                    }
                }
            }
        }
    }
}

/** True from when the visitor has come within two windows of the chapter: time to fetch its pictures. */
@Composable
private fun isNear(page: ToyPageState): Boolean {
    var near by remember { mutableStateOf(false) }
    val window = LocalToyMetrics.current.height * LocalDensity.current.density
    LaunchedEffect(page, window) {
        snapshotFlow { page.topOf(ToySection.Beacon).let { it > 0 && page.scroll.value + window * 3 > it } }.first { it }
        near = true
    }
    return near
}

private enum class BeaconPart { Word, Lead, Box, Scene }

/** What a message lands on may come closer to the nav than what the keyboard lands on, for which see BelowNav. */
private const val UnderNav = 76f

/** The word behind the lighthouse, what it stands for, and the box to play it with. */
@Composable
private fun FirstScreen(page: ToyPageState, sdk: Sdk) {
    val stage = page.stage
    val m = LocalToyMetrics.current
    val type = LocalToyType.current
    val ground = LocalGround.current
    val status = stage.status(BeaconScene)
    val sizes = remember(m, status == SceneStatus.Off) { BeaconSizes(m, flat = status == SceneStatus.Off) }
    val state = remember(stage) { BeaconState(stage) }
    val told = remember(stage) { Told(stage, BeaconScene) }
    var fleet by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var foot by remember { mutableStateOf(0f) }
    var gull by remember { mutableStateOf<Offset?>(null) }
    // The tower sends too when it is pressed, so the scene always knows the words.
    LaunchedEffect(state) {
        snapshotFlow { state.title.text.toString() to state.message.text.toString() }.collect { state.tell() }
    }
    LaunchedEffect(state, status) { if (status == SceneStatus.Ready) state.sceneIsThere() }
    // Should the page ever be put up anew, it starts from the beginning, and so must the scene.
    DisposableEffect(state) { onDispose(state::forget) }

    /** Sends it, and brings what it lands on into the window, for a visitor who would otherwise see nothing happen. */
    fun send() {
        state.send()
        val (top, bottom) = fleet ?: return
        val chapter = page.topOf(ToySection.Beacon) / page.density
        val from = page.scroll.value / page.density
        val to = beaconScrollTo(chapter, chapter + foot, chapter + top, chapter + bottom, from, m.height, nav = UnderNav)
        if (to != from) page.glideTo((to * page.density).roundToInt())
    }
    // The scene is drawn first, under the word. What it shows is read after the words, and the box that works it last.
    ReadLast(FirstTag, last = "$SceneTag $BoxTag")
    Layout(
        content = {
            // Before the scene for the keyboard, and drawn over it. ReadLast makes it so for screen readers.
            val over = Modifier.zIndex(1f)
            val word = type.h2.copy(
                color = ground.ink,
                fontSize = sizes.word.sp,
                lineHeight = BeaconSizes.WordLine.em,
                letterSpacing = (-0.03).em,
            )
            WordsBehind(stage, BeaconScene, "word", sdk.wordmark, word, over.layoutId(BeaconPart.Word).outlined(words = true))
            val lead = type.lead.copy(
                color = ground.ink,
                fontSize = sizes.lead.sp,
                lineHeight = sizes.leadLine.em,
                fontWeight = FontWeight.Medium,
            )
            ToyText(
                BeaconCopy.lead(sdk),
                lead,
                over.layoutId(BeaconPart.Lead),
                balance = sizes.leadBalanced,
                room = sizes.leadWidth,
            )
            if (!sizes.flat) {
                SceneWindow(
                    stage,
                    BeaconScene,
                    Modifier.layoutId(BeaconPart.Scene).testTag(SceneTag),
                    BeaconCopy.Scene,
                    onEvent = { name, value ->
                        val at = value.split(',').mapNotNull { it.toFloatOrNull() }
                        when (name) {
                            "fleet" -> if (at.size == 2) fleet = at[0] to at[1]
                            "gull" -> if (at.size == 2) gull = Offset(at[0], at[1])
                            else -> state.report(name, value)
                        }
                    },
                ) {
                    val here = gull
                    if (here != null && status == SceneStatus.Ready) {
                        SceneKey(
                            BeaconCopy.Gull,
                            corner = 48.dp,
                            { stage.set(BeaconScene, "stare", 1f) },
                            Modifier.placed { Rect(here - Offset(48f, 48f), Size(96f, 96f)) },
                        )
                    }
                    HiddenPip(page, ToySection.Beacon)
                }
                BeaconControlBox(state, sizes, over.layoutId(BeaconPart.Box).testTag(BoxTag), ::send)
            }
        },
        Modifier.fillMaxWidth().testTag(FirstTag),
    ) { measurables, constraints ->
        val parts = measurables.associateBy { it.layoutId }
        val word = parts.getValue(BeaconPart.Word).measure(Constraints())
        val lead = parts.getValue(BeaconPart.Lead).measure(wide(sizes.leadWidth))
        val box = parts[BeaconPart.Box]?.measure(wide(sizes.boxWidth))
        val at = sizes.place(inDp(lead.height), inDp(box?.height ?: 0))
        val scene = at.scene?.let { parts[BeaconPart.Scene]?.measure(it.fixed(this)) }
        layout(constraints.maxWidth, px(at.height)) {
            put(word, at.word)
            put(lead, at.lead)
            if (scene == null || box == null || at.box == null) return@layout
            put(scene, at.scene.topLeft)
            foot = at.scene.bottom
            put(box, at.box)

            // The scene keeps clear of the words and the box, and its cable comes out from under that.
            told.set("stacked", if (sizes.stacked) 1f else 0f)
            told.set("foot", at.foot)
            told.set("word", places(listOf(sizes.wordBox)))
            told.set("lead", places(listOf(Rect(at.lead, Size(sizes.leadWidth, inDp(lead.height))))))
            told.set("box", places(listOf(Rect(at.box, Size(sizes.boxWidth, inDp(box.height))))))
        }
    }
}

/** Why there is a Beacon, beside what I wrote about it. */
@Composable
private fun Why(chapter: ChapterText, sizes: BeaconPartsSizes) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    Layout(
        content = {
            val story = type.body.copy(color = ground.ink, fontSize = sizes.storySize.sp, lineHeight = 1.42.em)
            for (paragraph in BeaconCopy.why(chapter)) ToyText(paragraph, story, room = sizes.storyWidth)
            val quote = type.lead.copy(
                color = ground.ink,
                fontSize = sizes.quoteSize.sp,
                lineHeight = 1.06.em,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.022).em,
            )
            ToyText(chapter.quote.orEmpty(), quote, balance = true, room = sizes.quoteWidth)
            ToyText(chapter.quoteSource, type.body.copy(color = ground.soft, fontSize = 16.sp), room = sizes.quoteWidth)
        },
    ) { parts, constraints ->
        val story = parts.take(2).map { it.measure(wide(sizes.storyWidth)) }
        val (quote, source) = parts.drop(2).map { it.measure(wide(sizes.quoteWidth)) }
        val gap = sizes.storySize * 0.95f
        val beside = !sizes.wide && !sizes.narrow
        val second = if (beside) 0f else inDp(story[0].height) + gap
        val storyFoot = second + inDp(story[1].height)
        val quoteTop = when {
            sizes.wide -> -0.12f * sizes.quoteSize
            sizes.narrow -> storyFoot + 34f
            else -> maxOf(storyFoot, inDp(story[0].height)) + 40f
        }
        val sourceTop = quoteTop + inDp(quote.height) + 18f
        layout(constraints.maxWidth, px(maxOf(storyFoot, sourceTop + inDp(source.height)))) {
            put(story[0], Offset.Zero)
            put(story[1], Offset(if (beside) sizes.storyWidth + 32f else 0f, second))
            put(quote, Offset(sizes.quoteX, quoteTop))
            put(source, Offset(sizes.quoteX, sourceTop))
        }
    }
}

/** What it is made of: the SDK, its Compose parts and the one for the web, each a card with the toy it stands for. */
@Composable
private fun Parts(sdks: List<Sdk>, sizes: BeaconPartsSizes, near: Boolean) {
    val m = LocalToyMetrics.current
    val ground = LocalGround.current
    Layout(
        content = {
            CompositionLocalProvider(LocalGround provides sheetOf(Toy.Cobalt, Toy.White)) {
                SdkCard(sdks[0], sizes, near)
            }
            CompositionLocalProvider(LocalGround provides sheetOf(Pink, soft = ground.soft)) {
                SmallCard(sdks[1], sizes, Res.drawable.lighthouse_phone, near) { beaconFlatPhone(it) }
            }
            CompositionLocalProvider(LocalGround provides sheetOf(Toy.Persimmon, soft = ground.soft)) {
                SmallCard(sdks[2], sizes, Res.drawable.lighthouse_browser, near) { beaconFlatBrowser(it) }
            }
        },
        Modifier
            // More room than between the others, as the toys stand out of their cards.
            .padding(top = m.fluid(34f, 4f, 58f).dp)
            .semantics { collectionInfo = CollectionInfo(rowCount = sdks.size, columnCount = 1) },
    ) { cards, constraints ->
        fun tall(i: Int) = cards[i].minIntrinsicHeight(px(sizes.cards[i]))
        val small = maxOf(tall(1), tall(2))
        val heights = when {
            sizes.wide -> maxOf(tall(0), small).let { listOf(it, it, it) }
            sizes.narrow -> List(3) { tall(it) }
            else -> listOf(tall(0), small, small)
        }
        val placed = cards.mapIndexed { i, card -> card.measure(Constraints.fixed(px(sizes.cards[i]), heights[i])) }
        val gap = BeaconPartsSizes.Gap
        val under = inDp(heights[0])
        val at = when {
            sizes.wide -> (0..2).map { Offset(sizes.cards.take(it).sum() + gap * it, 0f) }
            sizes.narrow -> listOf(Offset.Zero, Offset(0f, under + 64f), Offset(0f, under + inDp(heights[1]) + 128f))
            else -> listOf(Offset.Zero, Offset(0f, under + 60f), Offset(sizes.cards[1] + gap, under + 60f))
        }
        layout(constraints.maxWidth, px(at[2].y) + placed[2].height) {
            // The later ones lie under the earlier ones' pictures.
            placed.forEachIndexed { i, card -> put(card, at[i]) }
        }
    }
}

/** The picture of the tower is so much taller and wider than the frame it was cut for. */
private const val TowerAir = 1.0804f

/** How much of its foot the box of code hides. */
private const val TowerFoot = 27f

/** The tower with its lower right corner at [corner] dp from this element's, on a card that ends [edge] dp right of it. */
private fun DrawScope.tower(image: ImageBitmap?, sizes: BeaconPartsSizes, corner: Offset, edge: Float, dim: ColorFilter?) {
    val foot = Offset(size.width + corner.x.dp.toPx(), corner.y.dp.toPx())
    val wide = sizes.tower.dp.toPx()
    val tall = wide * 4 / 3
    val frame = Rect(foot.x - wide, foot.y - tall, foot.x, foot.y)
    if (image == null) return beaconFlatTower(frame)
    // The picture has more air than its frame over the ball, and at the right for the shadow.
    clipRect(left = -size.width * 2, top = frame.top * 2 - foot.y, right = size.width + edge.dp.toPx(), bottom = foot.y) {
        beaconPicture(image, Rect(frame.left, foot.y - tall * TowerAir, frame.left + wide * TowerAir, foot.y), dim)
    }
}

private fun Modifier.card(color: Color): Modifier = drawBehind { drawRoundRect(color, cornerRadius = CornerRadius(34.dp.toPx())) }

@Composable
private fun SdkCard(sdk: Sdk, sizes: BeaconPartsSizes, near: Boolean) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    val dim = dimmed()
    val tower = rememberPicture(Res.drawable.lighthouse_tower, near)
    // On a phone it stands on the words, and else on the box of code, behind its edge.
    val onWords = sizes.towerTop + sizes.tower * 4 / 3
    val behind = if (sizes.narrow) Modifier.drawBehind { tower(tower, sizes, Offset(0f, onWords), edge = 0f, dim) } else Modifier
    val right = if (sizes.wide) sizes.edge else sizes.edge - 10f
    Column(Modifier.card(ground.ground).then(behind).padding(sizes.edge.dp)) {
        if (sizes.narrow) Spacer(Modifier.height((onWords - sizes.edge).dp))
        val title = type.h2.copy(color = ground.ink, fontSize = sizes.sdkTitle.sp, letterSpacing = (-0.022).em)
        ToyText(sdk.name, title, heading = true, room = sizes.sdkWords)
        Tags(sdk, sizes.sdkWords)
        val size = if (sizes.wide || sizes.narrow) 17.sp else 18.sp
        val words = type.body.copy(color = ground.ink, fontSize = size, lineHeight = 1.42.em)
        ToyText(BeaconCopy.mirrors(sdk), words, Modifier.padding(bottom = 24.dp), balance = true, room = sizes.sdkWords)
        Spacer(Modifier.weight(1f))
        val onBox = Modifier.drawBehind { tower(tower, sizes, Offset(right, TowerFoot), sizes.edge, dim) }
        sdk.install?.let { Install(it, sizes, if (sizes.narrow) Modifier else onBox) }
    }
}

@Composable
private fun SmallCard(
    sdk: Sdk,
    sizes: BeaconPartsSizes,
    resource: DrawableResource,
    near: Boolean,
    flat: DrawScope.(Rect) -> Unit,
) {
    val type = LocalToyType.current
    val ground = LocalGround.current
    val dim = dimmed()
    val image = rememberPicture(resource, near)
    val room = sizes.cards[1] - sizes.edge * 2
    Column(
        Modifier
            .card(ground.ground)
            .drawBehind {
                val at = Rect(Offset(0f, -(sizes.rise + 4f).dp.toPx()), Size(size.width, size.width))
                if (image == null) flat(at) else beaconPicture(image, at, dim)
            }
            .padding(start = sizes.edge.dp, end = sizes.edge.dp, bottom = sizes.edge.dp),
    ) {
        Spacer(Modifier.height((sizes.cards[1] - sizes.rise - 4f - sizes.pictureFoot).dp))
        val title = type.h2.copy(color = ground.ink, fontSize = sizes.title.sp, lineHeight = 1.em, letterSpacing = (-0.022).em)
        ToyText(sdk.name, title, heading = true, room = room)
        Tags(sdk, room)
        ToyText(BeaconCopy.about(sdk), type.body.copy(color = ground.ink, fontSize = 17.sp, lineHeight = 1.42.em), room = room)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tags(sdk: Sdk, room: Float) {
    val ink = LocalGround.current.ink
    val style = LocalToyType.current.nav.copy(color = ink, fontSize = 14.sp)
    FlowRow(
        Modifier.padding(vertical = 16.dp).heightIn(min = 30.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (tag in BeaconCopy.tags(sdk)) {
            Box(
                Modifier
                    .height(30.dp)
                    .drawBehind { drawRoundRect(ink.copy(alpha = 0.11f), cornerRadius = CornerRadius(15.dp.toPx())) }
                    .padding(horizontal = 12.dp),
                Alignment.Center,
            ) {
                BasicText(tag, Modifier.raised(), style, softWrap = false)
            }
        }
    }
}

/** The line that adds it to a build, and the key that copies it. */
@Composable
private fun Install(line: String, sizes: BeaconPartsSizes, modifier: Modifier) {
    val screen = LocalDensity.current
    val measurer = rememberTextMeasurer()
    // Lighter than the page's small print: white letters on the dark blue seem bolder than they are.
    val regular = FontVariation.Settings(FontWeight.Normal, FontStyle.Normal)
    val light = Font(Res.font.spline_sans_mono, FontWeight.Normal, FontStyle.Normal, regular)
    val mono = LocalToyType.current.mono.copy(
        color = Toy.White,
        fontFamily = remember(light) { FontFamily(light) },
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 1.45.em,
    )
    val start = if (sizes.narrow) 18f else 20f
    val room = sizes.cards[0] - sizes.edge * 2 - start - 14f - 14f - CopyKeyWidth
    val (code, size) = remember(measurer, mono, line, room, screen) {
        fun wide(text: String) = measurer.measure(text, mono, softWrap = false).size.width / screen.density
        val lines = beaconCodeLines(BeaconCopy.codeParts(line)) { wide(it) <= room }
        lines.joinToString("\n") to 15f * minOf(1f, room / lines.maxOf(::wide))
    }
    var copied by remember { mutableStateOf<String?>(null) }
    var times by remember { mutableIntStateOf(0) }
    LaunchedEffect(times) {
        if (copied == null) return@LaunchedEffect
        delay(if (copied == BeaconCopy.Copied) 1_600 else 6_000)
        copied = null
    }
    val sunk = lit(Color(0xFF0F2494), Color(0xFF0C1440))
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind { drawRoundRect(sunk, cornerRadius = CornerRadius(22.dp.toPx())) }
            .padding(start = start.dp, end = 14.dp, top = if (sizes.narrow) 16.dp else 14.dp, bottom = 19.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        BasicText(code, style = mono.copy(fontSize = size.sp), softWrap = false)
        ToyKey(
            copied ?: BeaconCopy.Copy,
            {
                copyLine(line) { done ->
                    copied = when {
                        done -> BeaconCopy.Copied
                        else -> when (byHand()) {
                            ByHand.Touch -> BeaconCopy.SelectedByTouch
                            ByHand.Mac -> BeaconCopy.SelectedOnMac
                            ByHand.Keys -> BeaconCopy.SelectedForKeys
                        }
                    }
                    times++
                }
            },
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            Plastic.White,
            sides = if (copied == null || copied == BeaconCopy.Copied) 18.dp else 8.dp,
        )
    }
}

private const val CopyKeyWidth = 76f

/** [parts] in as few lines as each of them [fits] in one: all of it, or the first and the rest, or one for each. */
internal fun beaconCodeLines(parts: List<String>, fits: (String) -> Boolean): List<String> {
    val whole = parts.joinToString("")
    val rest = parts.drop(1).joinToString("")
    return if (fits(whole)) listOf(whole) else if (fits(rest)) listOf(parts[0], rest) else parts
}
