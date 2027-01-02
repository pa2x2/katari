package app.katari.entry.interactions.manga.media

import app.katari.entry.interactions.media.EntryMediaCacheArtifact
import app.katari.entry.interactions.media.EntryMediaCacheAutoClearPreference
import app.katari.entry.interactions.media.EntryMediaCacheId
import app.katari.entry.interactions.media.EntryMediaCacheProvider
import app.katari.entry.interactions.runtime.EntryPageImageCache
import tachiyomi.i18n.*

/** Manga's media caches: the chapter page images the reader, previews and the immersive feed fill. */
internal class MangaMediaCacheProvider(
    cache: () -> EntryPageImageCache,
) : EntryMediaCacheProvider {
    override val artifacts: List<EntryMediaCacheArtifact> = listOf(MangaPageImageCacheArtifact(cache))
}

private class MangaPageImageCacheArtifact(
    cache: () -> EntryPageImageCache,
) : EntryMediaCacheArtifact {
    private val delegate by lazy(cache)

    override val id = EntryMediaCacheId("manga.page-images")
    override val name = MR.strings.page_cache
    override val shortName = MR.strings.page_cache_short
    override val autoClearPreference = EntryMediaCacheAutoClearPreference("auto_clear_chapter_cache")
    override val sizeBytes: Long get() = delegate.sizeBytes
    override fun clear(): Int = delegate.clear()
}
