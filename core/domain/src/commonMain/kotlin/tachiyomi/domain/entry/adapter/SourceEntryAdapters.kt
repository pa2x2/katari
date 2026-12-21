package tachiyomi.domain.entry.adapter

import eu.kanade.tachiyomi.source.entry.EntryUpdateStrategy
import eu.kanade.tachiyomi.source.entry.SEntry
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryStatus

fun SEntry.toEntry(sourceId: Long): Entry {
    return Entry.create().copy(
        source = sourceId,
        url = url,
        title = title,
        artist = artist,
        author = author,
        description = description,
        genre = genre,
        status = EntryStatus.from(status),
        thumbnailUrl = thumbnailUrl,
        backgroundUrl = backgroundUrl?.ifBlank { null },
        contentRating = contentRating,
        suggestedReadingMode = readingMode,
        updateStrategy = updateStrategy ?: EntryUpdateStrategy.ALWAYS_UPDATE,
        initialized = initialized,
        memo = memo,
        type = type,
        mergedBySource = merged,
    )
}
