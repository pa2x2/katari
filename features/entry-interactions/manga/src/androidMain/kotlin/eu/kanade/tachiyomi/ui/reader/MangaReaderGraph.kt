package eu.kanade.tachiyomi.ui.reader

import app.katari.entry.interactions.reader.window.MangaReader
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo

/** Graph entry point of the manga reader's activity, which Android constructs. */
@ContributesTo(AppScope::class)
interface MangaReaderGraph {
    val mangaReader: MangaReader
}
