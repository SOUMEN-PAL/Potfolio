package com.devbot.potfolio.toys

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.devbot.potfolio.content.Portfolio
import com.devbot.potfolio.content.ToySection

/** What a chapter paints with, and what [draw]s it: null until it is built. */
internal class Chapter(val ground: ToyGround, val draw: (@Composable (page: ToyPageState, portfolio: Portfolio) -> Unit)? = null)

/** Every chapter of the page. To add one, give its line here what draws it; the rest of the page follows. */
internal fun chapterOf(section: ToySection): Chapter = Chapters.getValue(section)

private val Chapters: Map<ToySection, Chapter> = ToySection.entries.associateWith { section ->
    when (section) {
        ToySection.Top -> Chapter(ToyGround(Toy.Persimmon, Toy.Ink, Color(0xFF4A1507), Color(0xFFFF7B5C))) { page, portfolio ->
            Opening(page, portfolio)
        }
        ToySection.Pair -> Chapter(ToyGround(Toy.Sky, Toy.Ink, Color(0xFF33475E), Color(0xFFE3F1FF))) { page, portfolio ->
            PairChapter(page, portfolio)
        }
        ToySection.Apps -> Chapter(ToyGround(Toy.Cobalt, Toy.White, Color(0xFFD5DDFF), Color(0xFF1A38CF))) { page, portfolio ->
            AppsChapter(page, portfolio)
        }
        ToySection.Beacon -> Chapter(ToyGround(Toy.Butter, Toy.Ink, Color(0xFF553C00), Color(0xFFFFE08A))) { page, portfolio ->
            BeaconChapter(page, portfolio)
        }
        ToySection.Frames -> Chapter(ToyGround(Color(0xFF15161A), Color(0xFFF5F5F1), Color(0xFFAEB3BB), Color(0xFF23252B))) { page, portfolio ->
            FramesChapter(page, portfolio)
        }
        ToySection.Shelf -> Chapter(ToyGround(Color(0xFFFFB5CC), Toy.Ink, Color(0xFF6A1F3C), Color(0xFFFFD3E0))) { page, portfolio ->
            ShelfChapter(page, portfolio)
        }
        ToySection.Story -> Chapter(ToyGround(Color(0xFFF5F5F1), Toy.Ink, Toy.Slate, Color(0xFFE9EAE6))) { page, portfolio ->
            StoryChapter(page, portfolio)
        }
        ToySection.Modules -> Chapter(ToyGround(Color(0xFFCDBDFF), Toy.Ink, Color(0xFF41346B), Color(0xFFE2D8FF))) { page, portfolio ->
            ModulesChapter(page, portfolio)
        }
        ToySection.Notes -> Chapter(ToyGround(Toy.White, Toy.Ink, Color(0xFF565A61), Color(0xFFEFF0F2))) { page, portfolio ->
            NotesChapter(page, portfolio)
        }
        ToySection.Contact -> Chapter(ToyGround(Toy.Persimmon, Toy.Ink, Color(0xFF4A1507), Color(0xFFFF7B5C))) { page, portfolio ->
            ContactChapter(page, portfolio)
        }
    }
}

/** The first chapter that isn't built. A stand-in keeps its place on the page, and links to any that isn't built go there. */
internal val nextChapter: ToySection? get() = ToySection.entries.firstOrNull { chapterOf(it).draw == null }
