package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLocale
import app.katari.entry.viewer.chrome.ui.lock.chapterLock
import app.katari.presentation.kit.list.ChapterLock
import app.katari.ui.di.LocalAppUiGraph
import coil3.compose.AsyncImage
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.util.rememberTimeFormatter
import eu.kanade.tachiyomi.data.coil.SourceImage
import eu.kanade.tachiyomi.source.entry.ChapterKind
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.ChapterHeadline
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.headline
import tachiyomi.domain.entry.model.numberLabel
import tachiyomi.presentation.core.i18n.stringResource

/** The title a chapter shows under the entry's display mode: its name, or its number when it has one. */
@Composable
fun entryChapterTitle(entry: Entry, chapter: EntryChapter): String {
    val number = chapter.numberLabel.takeIf { entry.displayMode == Entry.CHAPTER_DISPLAY_NUMBER } ?: return chapter.name
    return stringResource(entry.type.entryTypePresentation().childNumberDisplayLabel, number)
}

/** How a chapter shows in the entry's list: its title under the entry's display mode, with its number apart. */
@Composable
fun entryChapterHeadline(entry: Entry, chapter: EntryChapter): ChapterHeadline {
    val title = entryChapterTitle(entry, chapter)
    return remember(chapter, title) {
        if (title == chapter.name) chapter.headline else ChapterHeadline(title, number = null)
    }
}

/** A chapter's number in short, such as "Ch. 39", which says how far a title reaches; null without one. */
@Composable
fun entryChapterShortNumber(entryType: EntryType, chapter: EntryChapter): String? = chapter.numberLabel?.let { number ->
    stringResource(entryType.entryTypePresentation().childNumberShortLabel, number)
}

/** When the chapter came out: the source's own wording when it gave no date, since the stored date is then a guess. */
@Composable
fun entryChapterDate(chapter: EntryChapter): String = chapter.dateText ?: relativeDateText(chapter.dateUpload)

/** What [chapter]'s lock at its source says at [now], in the app's date style; null when it can be read. */
@Composable
fun entryChapterLock(chapter: EntryChapter, now: Long): ChapterLock? {
    val preferences = LocalAppUiGraph.current.uiPreferences
    val locale = LocalLocale.current.platformLocale
    val relative = remember { preferences.relativeTime.get() }
    val dateFormat = remember(locale) { UiPreferences.dateFormat(preferences.dateFormat.get(), locale) }
    return chapterLock(
        access = chapter.access,
        now = now,
        relative = relative,
        dateFormat = dateFormat,
        timeFormat = rememberTimeFormatter(),
    )
}

/** The tag naming a chapter outside the main story, such as "Filler"; null for a regular one. */
@Composable
fun entryChapterKindLabel(entryType: EntryType, chapter: EntryChapter): String? {
    return when (chapter.kind) {
        ChapterKind.REGULAR -> null
        ChapterKind.FILLER -> stringResource(entryType.entryTypePresentation().fillerChildLabel)
    }
}

/** Draws a chapter's still from its source, which may only serve it with its own headers; null without one. */
fun chapterPreview(sourceId: Long, url: String?): (@Composable (Modifier) -> Unit)? {
    if (url == null) return null
    return { modifier ->
        AsyncImage(
            model = SourceImage(sourceId, url),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop,
        )
    }
}
