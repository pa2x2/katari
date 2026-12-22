package tachiyomi.domain.chapter.model

import app.katari.core.common.extensions.EMPTY
import kotlinx.serialization.json.JsonObject
import tachiyomi.domain.entry.model.joinedScanlators

data class Chapter(
    val id: Long,
    val mangaId: Long,
    val read: Boolean,
    val bookmark: Boolean,
    val dateFetch: Long,
    val sourceOrder: Long,
    val url: String,
    val name: String,
    val dateUpload: Long,
    val chapterNumber: Double,
    /** See [tachiyomi.domain.entry.model.EntryChapter.numberText]. */
    val numberText: String?,
    val scanlators: List<String>,
    val language: String?,
    val memo: JsonObject,
) {
    val isRecognizedNumber: Boolean
        get() = chapterNumber >= 0f

    val scanlator: String?
        get() = scanlators.joinedScanlators()

    fun copyFrom(other: Chapter): Chapter {
        return copy(
            name = other.name,
            url = other.url,
            dateUpload = other.dateUpload,
            chapterNumber = other.chapterNumber,
            numberText = other.numberText,
            scanlators = other.scanlators,
            language = other.language,
        )
    }

    companion object {
        fun create() = Chapter(
            id = -1,
            mangaId = -1,
            read = false,
            bookmark = false,
            dateFetch = 0,
            sourceOrder = 0,
            url = "",
            name = "",
            dateUpload = -1,
            chapterNumber = -1.0,
            numberText = null,
            scanlators = emptyList(),
            language = null,
            memo = JsonObject.EMPTY,
        )
    }
}
