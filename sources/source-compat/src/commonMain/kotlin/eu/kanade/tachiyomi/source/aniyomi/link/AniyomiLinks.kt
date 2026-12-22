package eu.kanade.tachiyomi.source.aniyomi.link

import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.online.ResolvableAnimeSource
import eu.kanade.tachiyomi.animesource.online.UriType
import eu.kanade.tachiyomi.source.aniyomi.entry.toSEntry
import eu.kanade.tachiyomi.source.aniyomi.entry.toSEntryChapter
import eu.kanade.tachiyomi.source.entry.EntryUriType
import eu.kanade.tachiyomi.source.entry.ResolvedUri

internal fun AnimeSource.entryUriType(uri: String): EntryUriType =
    when ((this as? ResolvableAnimeSource)?.getUriType(uri)) {
        UriType.Anime -> EntryUriType.Entry
        UriType.Episode -> EntryUriType.Chapter
        UriType.Unknown, null -> EntryUriType.Unknown
    }

internal suspend fun AnimeSource.resolveEntryUri(uri: String): ResolvedUri? {
    if (this !is ResolvableAnimeSource) return null
    val anime = getAnime(uri) ?: return null
    val episode = if (getUriType(uri) == UriType.Episode) getEpisode(uri) else null
    return ResolvedUri(anime.toSEntry(), episode?.toSEntryChapter())
}
