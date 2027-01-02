package app.katari.entry.interactions.anime.runtime

import app.katari.entry.interactions.anime.media.AnimeMediaCacheProvider
import app.katari.entry.interactions.media.EntryMediaCacheProvider
import app.katari.entry.interactions.runtime.EntryPlayerCache
import app.katari.entry.interactions.runtime.EntryTypeKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metro.Provides
import eu.kanade.tachiyomi.source.entry.EntryType

@ContributesTo(AppScope::class)
@BindingContainer
interface AnimeMediaCacheBindings {
    @Multibinds(allowEmpty = true)
    fun playerCaches(): Set<EntryPlayerCache>

    companion object {
        @Provides
        @IntoMap
        @EntryTypeKey(EntryType.ANIME)
        internal fun mediaCache(playerCaches: Set<EntryPlayerCache>): EntryMediaCacheProvider =
            AnimeMediaCacheProvider(playerCaches)
    }
}
