package tachiyomi.domain.entry.adapter

import eu.kanade.domain.source.language.statedLanguage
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
        alternativeTitles = alternativeTitles.otherThan(title),
        language = statedLanguage(language),
        originalLanguage = statedLanguage(originalLanguage),
        updateStrategy = updateStrategy ?: EntryUpdateStrategy.ALWAYS_UPDATE,
        initialized = initialized,
        memo = memo,
        type = type,
        mergedBySource = merged,
        singleChapter = singleChapter,
        length = length,
        rating = rating?.asStored(),
        counts = counts.asStored(),
        facts = facts.storedFacts(),
        links = links.storedLinks(),
    )
}

/** The names a source gives an entry titled [title], without blank ones, repeats and [title] itself. */
fun List<String>.otherThan(title: String): List<String> =
    map(String::trim)
        .filter { it.isNotEmpty() && !it.equals(title.trim(), ignoreCase = true) }
        .distinctBy(String::lowercase)
