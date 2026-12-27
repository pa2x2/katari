package app.katari.entry.interactions.manga.runtime

import app.katari.core.platform.power.ScreenIdleInhibitor
import app.katari.entry.interactions.manga.media.MangaPageImageCache
import app.katari.entry.interactions.manga.media.MangaPreviews
import app.katari.entry.interactions.manga.media.immersive.MangaImmersiveChapters
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.runtime.EntryPageImageCache
import app.katari.entry.interactions.runtime.EntryPreviewConfigurationProvider
import app.katari.entry.interactions.runtime.EntryPreviewProcessor
import app.katari.entry.interactions.runtime.EntryTypeKey
import app.katari.entry.interactions.settings.EntryInteractionPreferences
import app.katari.entry.viewer.settings.ViewerSettingBinder
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.reader.loader.ReaderPageSessionLoader
import tachiyomi.domain.entry.repository.EntryProgressRepository

/**
 * Manga's pages outside the reader, alike on every platform: previews of a chapter's first pages, chapters in the
 * immersive feed and the page cache they fill. The processors the app looks the feed's chapters and the cache up through
 * are platform facilities, so each platform binds its own over these.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object MangaMediaBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun previews(
        entryInteractionPreferences: EntryInteractionPreferences,
        pageSessionLoader: Lazy<ReaderPageSessionLoader>,
    ): MangaPreviews = MangaPreviews(entryInteractionPreferences, pageSessionLoader)

    @Provides
    @IntoMap
    @EntryTypeKey(EntryType.MANGA)
    internal fun preview(previews: MangaPreviews): EntryPreviewProcessor = previews

    @Provides
    @IntoMap
    @EntryTypeKey(EntryType.MANGA)
    internal fun previewConfiguration(previews: MangaPreviews): EntryPreviewConfigurationProvider = previews

    @Provides
    @SingleIn(AppScope::class)
    internal fun immersiveChapters(
        entryProgressRepository: EntryProgressRepository,
        pageSessionLoader: Lazy<ReaderPageSessionLoader>,
        readerSettings: MangaReaderSettings,
        viewerSettingBinder: ViewerSettingBinder,
        screenIdleInhibitor: ScreenIdleInhibitor,
    ): MangaImmersiveChapters = MangaImmersiveChapters(
        entryProgressRepository = entryProgressRepository,
        loadPageSession = { context, entry, chapter -> pageSessionLoader.value.load(context, entry, chapter) },
        bindKeepScreenOn = { entryId ->
            viewerSettingBinder.initializeEntry(entryId).bind(readerSettings.display.keepScreenOn)
        },
        screenIdleInhibitor = screenIdleInhibitor,
    )

    @Provides
    @SingleIn(AppScope::class)
    internal fun pageImageCache(cache: () -> EntryPageImageCache): MangaPageImageCache = MangaPageImageCache(cache)
}
