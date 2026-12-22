@file:Suppress("PropertyName")

package eu.kanade.tachiyomi.data.database.models

import eu.kanade.tachiyomi.source.model.SChapter
import tachiyomi.domain.entry.model.ChapterNumber
import tachiyomi.domain.entry.model.chapterNumberLabel
import java.io.Serializable
import tachiyomi.domain.chapter.model.Chapter as DomainChapter

internal interface Chapter : SChapter, Serializable {

    var id: Long?

    var manga_id: Long?

    var read: Boolean

    var bookmark: Boolean

    var date_fetch: Long

    var source_order: Int
}

internal val Chapter.decimalNumber: Double
    get() = ChapterNumber.of(number).decimal

internal val Chapter.numberLabel: String?
    get() = ChapterNumber.of(number).let { chapterNumberLabel(it.decimal, it.text) }

internal fun Chapter.toDomainChapter(): DomainChapter? {
    if (id == null || manga_id == null) return null
    val number = ChapterNumber.of(number)
    return DomainChapter(
        id = id!!,
        mangaId = manga_id!!,
        read = read,
        bookmark = bookmark,
        dateFetch = date_fetch,
        sourceOrder = source_order.toLong(),
        url = url,
        name = name,
        dateUpload = date_upload,
        chapterNumber = number.decimal,
        numberText = number.text,
        scanlators = scanlators,
        language = language,
        memo = memo,
    )
}
