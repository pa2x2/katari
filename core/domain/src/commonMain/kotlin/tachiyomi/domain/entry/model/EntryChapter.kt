package tachiyomi.domain.entry.model

import app.katari.core.common.extensions.EMPTY
import eu.kanade.tachiyomi.source.entry.ChapterKind
import kotlinx.serialization.json.JsonObject

data class EntryChapter(
    val id: Long,
    val entryId: Long,
    val url: String,
    val name: String,
    val read: Boolean,
    val bookmark: Boolean,
    val chapterNumber: Double,
    /** Each scanlator credited for the chapter, in its source's order; empty when unknown. */
    val scanlators: List<String>,
    val dateUpload: Long,
    val dateFetch: Long,
    val sourceOrder: Long,
    val memo: JsonObject,
    val summary: String?,
    val previewUrl: String?,
    val kind: ChapterKind,
    /** Key of the entry's [EntryChapterGroup] this chapter belongs to; null when it belongs to none. */
    val groupKey: String?,
    /** That group's [EntryChapterGroup.position], copied so lists sort group by group without looking groups up. */
    val groupPosition: Int?,
    /** The release time as the source shows it, when it couldn't give a date; [dateUpload] is then an estimate. */
    val dateText: String?,
    /** Whether some of the chapter's pages play music, as its source says. */
    val hasMusic: Boolean,
) {
    val isRecognizedNumber: Boolean
        get() = chapterNumber >= 0f

    /**
     * The [scanlators] as one name, as a chapter credited them before it could list them: what the chapter's rows show
     * and part of the name its download is kept under. Null when there are none.
     */
    val scanlator: String?
        get() = scanlators.joinedScanlators()

    fun copyFrom(other: EntryChapter): EntryChapter {
        return copy(
            name = other.name,
            url = other.url,
            dateUpload = other.dateUpload,
            chapterNumber = other.chapterNumber,
            scanlators = other.scanlators,
            memo = other.memo,
            summary = other.summary,
            previewUrl = other.previewUrl,
            kind = other.kind,
            groupKey = other.groupKey,
            groupPosition = other.groupPosition,
            dateText = other.dateText,
            hasMusic = other.hasMusic,
        )
    }

    companion object {
        fun create() = EntryChapter(
            id = -1,
            entryId = -1,
            url = "",
            name = "",
            read = false,
            bookmark = false,
            chapterNumber = -1.0,
            scanlators = emptyList(),
            dateUpload = -1,
            dateFetch = 0,
            sourceOrder = 0,
            memo = JsonObject.EMPTY,
            summary = null,
            previewUrl = null,
            kind = ChapterKind.REGULAR,
            groupKey = null,
            groupPosition = null,
            dateText = null,
            hasMusic = false,
        )
    }
}

/** Scanlators joined into one name, the way sources credited several before they could list them. */
fun List<String>.joinedScanlators(): String? = joinToString().ifEmpty { null }

val EntryChapter.progressResourceKey: String
    get() = url.ifBlank { "legacy-chapter:$id" }
