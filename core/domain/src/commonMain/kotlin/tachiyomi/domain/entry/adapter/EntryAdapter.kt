package tachiyomi.domain.entry.adapter

import eu.kanade.domain.source.language.statedLanguage
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import tachiyomi.domain.entry.model.ChapterNumber
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryStatus
import tachiyomi.domain.entry.model.chapterPreviewAspectRatio
import tachiyomi.domain.entry.model.chapterSourceNumber

fun Entry.toSEntry(): SEntry {
    return SEntry.create().also {
        it.url = url
        it.title = title
        it.artist = artist
        it.author = author
        it.description = description
        it.genre = genre
        it.status = status.value
        it.thumbnailUrl = thumbnailUrl
        it.backgroundUrl = backgroundUrl
        it.contentRating = contentRating
        it.readingMode = suggestedReadingMode
        it.alternativeTitles = alternativeTitles
        it.language = language
        it.originalLanguage = originalLanguage
        it.updateStrategy = updateStrategy
        it.initialized = initialized
        it.memo = memo
        it.type = type
        it.merged = mergedBySource
        it.singleChapter = singleChapter
        it.length = length
        it.rating = rating
        it.counts = counts
        it.facts = facts
        it.links = links
    }
}

fun SEntryChapter.toDomainChapter(
    entryId: Long,
    sourceOrder: Long = 0L,
    dateFetch: Long = 0L,
): EntryChapter {
    val number = ChapterNumber.of(number)
    return EntryChapter.create().copy(
        entryId = entryId,
        url = url,
        name = name.ifBlank { url },
        dateUpload = dateUpload,
        chapterNumber = number.decimal,
        numberText = number.text,
        scanlators = creditedScanlators(),
        language = statedLanguage(language),
        sourceOrder = sourceOrder,
        dateFetch = dateFetch,
        memo = memo,
        summary = summary?.ifBlank { null },
        previewUrl = previewUrl?.ifBlank { null },
        previewAspectRatio = chapterPreviewAspectRatio(previewAspectRatio),
        kind = kind,
        groupKey = group,
        dateText = dateText?.ifBlank { null },
        hasMusic = hasMusic,
        access = access,
        note = note?.trim()?.ifEmpty { null },
        counts = counts.asStored(),
    )
}

fun EntryChapter.toSEntryChapter(): SEntryChapter {
    return SEntryChapter.create().also {
        it.url = url
        it.name = name
        it.dateUpload = dateUpload
        it.number = chapterSourceNumber(chapterNumber, numberText)
        it.scanlators = scanlators
        it.language = language
        it.summary = summary
        it.previewUrl = previewUrl
        it.previewAspectRatio = previewAspectRatio
        it.kind = kind
        it.group = groupKey
        it.dateText = dateText
        it.hasMusic = hasMusic
        it.access = access
        it.note = note
        it.counts = counts
        it.memo = memo
    }
}

fun EntryChapter.copyFrom(sourceChapter: SEntryChapter, sourceOrder: Long): EntryChapter {
    val number = ChapterNumber.of(sourceChapter.number)
    return copy(
        url = sourceChapter.url,
        name = sourceChapter.name.ifBlank { sourceChapter.url },
        dateUpload = sourceChapter.dateUpload,
        chapterNumber = number.decimal,
        numberText = number.text,
        sourceOrder = sourceOrder,
        scanlators = sourceChapter.creditedScanlators(),
        language = statedLanguage(sourceChapter.language),
        memo = sourceChapter.memo,
        summary = sourceChapter.summary?.ifBlank { null },
        previewUrl = sourceChapter.previewUrl?.ifBlank { null },
        previewAspectRatio = chapterPreviewAspectRatio(sourceChapter.previewAspectRatio),
        kind = sourceChapter.kind,
        groupKey = sourceChapter.group,
        dateText = sourceChapter.dateText?.ifBlank { null },
        hasMusic = sourceChapter.hasMusic,
        access = sourceChapter.access,
        note = sourceChapter.note?.trim()?.ifEmpty { null },
        counts = sourceChapter.counts.asStored(),
    )
}

/** The chapter's scanlators as stored: trimmed, without blanks or repeats. */
private fun SEntryChapter.creditedScanlators(): List<String> =
    scanlators.map(String::trim).filter(String::isNotEmpty).distinct()
