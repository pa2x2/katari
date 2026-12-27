package eu.kanade.tachiyomi.ui.reader.model

import eu.kanade.tachiyomi.source.entry.ChapterAccess
import eu.kanade.tachiyomi.source.entry.ChapterCounts
import eu.kanade.tachiyomi.source.entry.ChapterKind
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.entry.model.EntryChapter

fun EntryChapter.toReaderChapter(): Chapter {
    return Chapter(
        id = id,
        mangaId = entryId,
        read = read,
        bookmark = bookmark,
        dateFetch = dateFetch,
        sourceOrder = sourceOrder,
        url = url,
        name = name,
        dateUpload = dateUpload,
        chapterNumber = chapterNumber,
        numberText = numberText,
        scanlators = scanlators,
        language = language,
        memo = memo,
    )
}

internal fun Chapter.toEntryChapter(): EntryChapter {
    return EntryChapter(
        id = id,
        entryId = mangaId,
        url = url,
        name = name,
        read = read,
        bookmark = bookmark,
        chapterNumber = chapterNumber,
        numberText = numberText,
        scanlators = scanlators,
        language = language,
        dateUpload = dateUpload,
        dateFetch = dateFetch,
        sourceOrder = sourceOrder,
        memo = memo,
        // The legacy chapter doesn't carry them; repository state writes leave the stored ones alone
        summary = null,
        previewUrl = null,
        previewAspectRatio = null,
        kind = ChapterKind.REGULAR,
        groupKey = null,
        groupPosition = null,
        dateText = null,
        hasMusic = false,
        access = ChapterAccess.Open,
        note = null,
        counts = ChapterCounts(),
    )
}
