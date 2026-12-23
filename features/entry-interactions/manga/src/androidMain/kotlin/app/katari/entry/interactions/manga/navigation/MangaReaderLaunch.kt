package app.katari.entry.interactions.manga.navigation

import android.content.Context
import android.content.Intent
import app.katari.entry.interactions.manga.runtime.requireManga
import app.katari.entry.interactions.navigation.EntryOpenOptions
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

internal fun mangaReaderIntent(
    context: Context,
    entry: Entry,
    chapter: EntryChapter,
    options: EntryOpenOptions = EntryOpenOptions(),
): Intent {
    entry.requireManga()
    return ReaderActivity.newIntent(context, entry, chapter, options.pageIndex)
}

internal fun openMangaChapter(
    context: Context,
    entry: Entry,
    chapter: EntryChapter,
    options: EntryOpenOptions = EntryOpenOptions(),
) {
    context.startActivity(mangaReaderIntent(context, entry, chapter, options))
}
