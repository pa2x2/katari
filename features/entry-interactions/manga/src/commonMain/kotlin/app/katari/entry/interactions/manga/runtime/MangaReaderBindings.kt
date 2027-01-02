package app.katari.entry.interactions.manga.runtime

import app.katari.entry.interactions.manga.navigation.MangaOpenProcessor
import app.katari.entry.interactions.navigation.EntryOpenProcessor
import app.katari.entry.interactions.reader.window.MangaReader
import app.katari.entry.interactions.reader.window.MangaReaderDestination
import app.katari.entry.interactions.runtime.EntryTypeKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provides
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.reader.window.MangaReaderHost

/** The manga reader: chapters open where the app's [MangaReaderDestination] shows it. */
@ContributesTo(AppScope::class)
@BindingContainer
object MangaReaderBindings {
    @Provides
    @IntoMap
    @EntryTypeKey(EntryType.MANGA)
    internal fun open(destination: MangaReaderDestination): EntryOpenProcessor = MangaOpenProcessor(destination)

    @Provides
    internal fun reader(reader: MangaReaderHost): MangaReader = reader
}
