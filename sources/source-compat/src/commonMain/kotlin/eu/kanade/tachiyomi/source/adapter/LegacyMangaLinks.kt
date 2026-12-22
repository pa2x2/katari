package eu.kanade.tachiyomi.source.adapter

import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.entry.EntryUriType
import eu.kanade.tachiyomi.source.entry.ResolvedUri
import eu.kanade.tachiyomi.source.online.UriType
import eu.kanade.tachiyomi.source.ResolvableSource as UrlResolvingSource
import eu.kanade.tachiyomi.source.online.ResolvableSource as UriTypeResolvingSource

/*
 * The site links a Tachiyomi extension opens, through either interface its library has had for them: extensions-lib
 * 1.5's, which tells manga from chapters up front, and tachiyomix 1.7's, which says only that it knows the URL.
 */

internal fun Source.entryUriType(uri: String): EntryUriType = when (this) {
    is UrlResolvingSource -> if (isResolvable(uri)) EntryUriType.Entry else EntryUriType.Unknown
    is UriTypeResolvingSource -> when (getUriType(uri)) {
        UriType.Manga -> EntryUriType.Entry
        UriType.Chapter -> EntryUriType.Chapter
        UriType.Unknown -> EntryUriType.Unknown
    }
    else -> EntryUriType.Unknown
}

internal suspend fun Source.resolveEntryUri(uri: String): ResolvedUri? = when (this) {
    is UrlResolvingSource -> when (val resource = resolve(uri)) {
        is UrlResolvingSource.Resource.Manga ->
            ResolvedUri(resource.manga.toSEntry(fallback = null), resource.chapter?.toSEntryChapter())
    }
    is UriTypeResolvingSource -> getManga(uri)?.let { manga ->
        val chapter = if (getUriType(uri) == UriType.Chapter) getChapter(uri) else null
        ResolvedUri(manga.toSEntry(fallback = null), chapter?.toSEntryChapter())
    }
    else -> null
}
