package eu.kanade.domain.chapter.model

import eu.kanade.tachiyomi.data.database.models.ChapterImpl
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.entry.model.chapterSourceNumber
import eu.kanade.tachiyomi.data.database.models.Chapter as DbChapter

internal fun Chapter.toDbChapter(): DbChapter = ChapterImpl().also {
    it.id = id
    it.manga_id = mangaId
    it.url = url
    it.name = name
    it.scanlators = scanlators
    it.language = language
    it.read = read
    it.bookmark = bookmark
    it.date_fetch = dateFetch
    it.date_upload = dateUpload
    it.number = chapterSourceNumber(chapterNumber, numberText)
    it.source_order = sourceOrder.toInt()
    it.memo = memo
}
