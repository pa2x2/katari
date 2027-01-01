package app.katari.entry.interactions.anime.media

import app.katari.entry.interactions.media.EntryMediaCacheArtifact
import app.katari.entry.interactions.media.EntryMediaCacheAutoClearPreference
import app.katari.entry.interactions.media.EntryMediaCacheId
import app.katari.entry.interactions.media.EntryMediaCacheProvider
import app.katari.entry.interactions.runtime.EntryPlayerCache
import tachiyomi.i18n.*

/** Anime's media caches: the one the platform's engine keeps, if it keeps one. */
internal class AnimeMediaCacheProvider(
    playerCaches: Set<EntryPlayerCache>,
) : EntryMediaCacheProvider {
    override val artifacts: List<EntryMediaCacheArtifact> =
        playerCaches.map(::AnimePlaybackCacheArtifact)
}

private class AnimePlaybackCacheArtifact(
    private val cache: EntryPlayerCache,
) : EntryMediaCacheArtifact {
    override val id = EntryMediaCacheId("anime.playback")
    override val name = MR.strings.playback_cache
    override val shortName = MR.strings.playback_cache_short
    override val autoClearPreference = EntryMediaCacheAutoClearPreference(
        key = "auto_clear_anime_playback_cache",
        seedFromKeyWhenAbsent = "auto_clear_chapter_cache",
    )
    override val sizeBytes: Long get() = cache.sizeBytes
    override fun clear(): Int = cache.clear()
}
