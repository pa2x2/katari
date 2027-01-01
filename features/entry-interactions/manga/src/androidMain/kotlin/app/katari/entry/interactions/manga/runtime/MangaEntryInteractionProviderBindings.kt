package app.katari.entry.interactions.manga.runtime

import app.katari.entry.interactions.manga.navigation.MangaOpenProcessor
import app.katari.entry.interactions.navigation.EntryOpenProcessor
import app.katari.entry.interactions.runtime.EntryTypeKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provides
import eu.kanade.tachiyomi.source.entry.EntryType

/** Manga's one contribution that needs Android: opening chapters in the reader activity. */
@ContributesTo(AppScope::class)
@BindingContainer
object MangaEntryInteractionProviderBindings {
    @Provides
    @IntoMap
    @EntryTypeKey(EntryType.MANGA)
    internal fun open(): EntryOpenProcessor = MangaOpenProcessor()
}
