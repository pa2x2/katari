package tachiyomi.domain.entry.model

import app.katari.core.common.extensions.EMPTY
import eu.kanade.tachiyomi.source.entry.ChapterAccess
import eu.kanade.tachiyomi.source.entry.ChapterCounts
import eu.kanade.tachiyomi.source.entry.ChapterKind
import kotlinx.serialization.json.JsonObject

data class EntryChapter(
    val id: Long,
    val entryId: Long,
    val url: String,
    val name: String,
    val read: Boolean,
    val bookmark: Boolean,
    /** Its number as a decimal, which it is sorted, compared and counted by; -1 without one. */
    val chapterNumber: Double,
    /** Its number as its source writes it, where [chapterNumber] can't say it, such as 12a for 12.1; null otherwise. */
    val numberText: String?,
    /** Each scanlator credited for the chapter, in its source's order; empty when unknown. */
    val scanlators: List<String>,
    /**
     * The language it is in as a [eu.kanade.domain.source.language.sourceLanguageKey], from its source or else its
     * entry's; null when neither says, or it is in several.
     */
    val language: String?,
    val dateUpload: Long,
    val dateFetch: Long,
    val sourceOrder: Long,
    val memo: JsonObject,
    val summary: String?,
    val previewUrl: String?,
    /** The [previewUrl] still's width divided by its height, held between 1:2 and 2:1; null when its source didn't say. */
    val previewAspectRatio: Float?,
    val kind: ChapterKind,
    /** Key of the entry's [EntryChapterGroup] this chapter belongs to; null when it belongs to none. */
    val groupKey: String?,
    /** That group's [EntryChapterGroup.position], copied so lists sort group by group without looking groups up. */
    val groupPosition: Int?,
    /** The release time as the source shows it, when it couldn't give a date; [dateUpload] is then an estimate. */
    val dateText: String?,
    /** Whether some of the chapter's pages play music, as its source says. */
    val hasMusic: Boolean,
    /** Whether the chapter can be read now, as its source last said; see [isLockedAt]. */
    val access: ChapterAccess,
    /** A short note its source shows with the chapter, such as its price; null for none. */
    val note: String?,
    /** How many people read and like the chapter at its source. */
    val counts: ChapterCounts,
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
            numberText = other.numberText,
            scanlators = other.scanlators,
            language = other.language,
            memo = other.memo,
            summary = other.summary,
            previewUrl = other.previewUrl,
            previewAspectRatio = other.previewAspectRatio,
            kind = other.kind,
            groupKey = other.groupKey,
            groupPosition = other.groupPosition,
            dateText = other.dateText,
            hasMusic = other.hasMusic,
            access = other.access,
            note = other.note,
            counts = other.counts,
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
            numberText = null,
            scanlators = emptyList(),
            language = null,
            dateUpload = -1,
            dateFetch = 0,
            sourceOrder = 0,
            memo = JsonObject.EMPTY,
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
}

/**
 * Whether the chapter can't be opened at [now], in epoch milliseconds: locked, or scheduled to unlock after it. Such a
 * chapter stays out of unread counts, Continue and downloads; a scheduled one reads as open from its time on, before a
 * refresh confirms it.
 */
fun EntryChapter.isLockedAt(now: Long): Boolean = access.isLockedAt(now)

/** Whether the chapter counts as unread at [now]; see [isLockedAt]. */
fun EntryChapter.isUnreadAt(now: Long): Boolean = !read && !isLockedAt(now)

/**
 * Whether its source last said the chapter is open, a scheduled time aside: until a refresh finds a locked chapter
 * open, it isn't new.
 */
val ChapterAccess.isOpen: Boolean
    get() = this == ChapterAccess.Open || this == ChapterAccess.Unlocked

/** See [EntryChapter.isLockedAt]. */
fun ChapterAccess.isLockedAt(now: Long): Boolean =
    this == ChapterAccess.Locked || (this is ChapterAccess.Scheduled && unlockAt > now)

/**
 * A still's shape as a source or a backup gives it, made one a chapter keeps: null when it isn't a shape at all, and
 * held between 1:2 and 2:1, past which a row's still would be a sliver or a strip.
 */
fun chapterPreviewAspectRatio(ratio: Float?): Float? =
    ratio?.takeIf { it.isFinite() && it > 0f }?.coerceIn(MIN_PREVIEW_ASPECT_RATIO, MAX_PREVIEW_ASPECT_RATIO)

private const val MIN_PREVIEW_ASPECT_RATIO = 0.5f
private const val MAX_PREVIEW_ASPECT_RATIO = 2f

/** Scanlators joined into one name, the way sources credited several before they could list them. */
fun List<String>.joinedScanlators(): String? = joinToString().ifEmpty { null }

val EntryChapter.progressResourceKey: String
    get() = url.ifBlank { "legacy-chapter:$id" }
