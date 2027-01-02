package com.devbot.potfolio.toys

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.ToySection

/** What a chapter paints with by [day] and by [night], and what [draw]s it: null until it is built. */
internal class Chapter(
    val day: ToyGround,
    val night: ToyGround,
    val draw: (@Composable (page: ToyPageState, portfolio: Portfolio) -> Unit)? = null,
) {
    fun ground(night: Boolean): ToyGround = if (night) this.night else day
}

/** A chapter's own colours with the light off: near black, with a trace of what it is by day, and [lamp] for what glows there. */
private fun night(ground: Long, card: Long, soft: Long, lamp: Color) = ToyGround(Color(ground), Night.Moon, Color(soft), Color(card), lamp)

/** Every chapter of the page. To add one, give its line here what draws it; the rest of the page follows. */
internal fun chapterOf(section: ToySection): Chapter = Chapters.getValue(section)

private val Chapters: Map<ToySection, Chapter> = ToySection.entries.associateWith { section ->
    when (section) {
        ToySection.Top -> Chapter(
            ToyGround(Toy.Persimmon, Toy.Ink, Color(0xFF4A1507), Color(0xFFFF7B5C)),
            night(0xFF111011, 0xFF222022, 0xFFA19D9A, Toy.Persimmon),
        ) { page, portfolio -> Opening(page, portfolio) }
        ToySection.Pair -> Chapter(
            ToyGround(Toy.Sky, Toy.Ink, Color(0xFF33475E), Color(0xFFE3F1FF)),
            night(0xFF0A1218, 0xFF18232A, 0xFF98A0A5, Toy.Sky),
        ) { page, portfolio -> PairChapter(page, portfolio) }
        ToySection.Apps -> Chapter(
            ToyGround(Toy.Cobalt, Toy.White, Color(0xFFD5DDFF), Color(0xFF1A38CF)),
            night(0xFF0C111D, 0xFF1B2130, 0xFF9B9EA6, Color(0xFF8EA2FF)),
        ) { page, portfolio -> AppsChapter(page, portfolio) }
        ToySection.Beacon -> Chapter(
            ToyGround(Toy.Butter, Toy.Ink, Color(0xFF553C00), Color(0xFFFFE08A)),
            night(0xFF14100B, 0xFF25201A, 0xFFA39D96, Toy.Butter),
        ) { page, portfolio -> BeaconChapter(page, portfolio) }
        ToySection.Frames -> Chapter(
            ToyGround(Color(0xFF15161A), Color(0xFFF5F5F1), Color(0xFFAEB3BB), Color(0xFF23252B)),
            night(0xFF101113, 0xFF202123, 0xFF9B9EA6, Color(0xFFECE9E2)),
        ) { page, portfolio -> FramesChapter(page, portfolio) }
        ToySection.Shelf -> Chapter(
            ToyGround(Color(0xFFFFB5CC), Toy.Ink, Color(0xFF6A1F3C), Color(0xFFFFD3E0)),
            night(0xFF160F11, 0xFF281E21, 0xFFA59B9F, Color(0xFFFFB5CC)),
        ) { page, portfolio -> ShelfChapter(page, portfolio) }
        ToySection.Story -> Chapter(
            ToyGround(Color(0xFFF5F5F1), Toy.Ink, Toy.Slate, Color(0xFFE9EAE6)),
            night(0xFF121110, 0xFF22211F, 0xFFA19E96, Color(0xFFF2EFE8)),
        ) { page, portfolio -> StoryChapter(page, portfolio) }
        ToySection.Modules -> Chapter(
            ToyGround(Color(0xFFCDBDFF), Toy.Ink, Color(0xFF41346B), Color(0xFFE2D8FF)),
            night(0xFF121018, 0xFF221F2A, 0xFF9F9DA5, Toy.Lilac),
        ) { page, portfolio -> ModulesChapter(page, portfolio) }
        ToySection.Notes -> Chapter(
            ToyGround(Toy.White, Toy.Ink, Color(0xFF565A61), Color(0xFFEFF0F2)),
            night(0xFF101113, 0xFF202124, 0xFF9A9FA6, Color(0xFFF2EFE8)),
        ) { page, portfolio -> NotesChapter(page, portfolio) }
        ToySection.Contact -> Chapter(
            ToyGround(Toy.Persimmon, Toy.Ink, Color(0xFF4A1507), Color(0xFFFF7B5C)),
            night(0xFF141010, 0xFF251E1D, 0xFFA39B98, Toy.Persimmon),
        ) { page, portfolio -> ContactChapter(page, portfolio) }
    }
}

/** The first chapter that isn't built. A stand-in keeps its place on the page, and links to any that isn't built go there. */
internal val nextChapter: ToySection? get() = ToySection.entries.firstOrNull { chapterOf(it).draw == null }
