package eu.kanade.tachiyomi.source.entry

import kotlinx.serialization.json.JsonObject

/**
 * Source-level representation of a chapter.
 */
interface SEntryChapter {

    /** Stable child-item identity within the source. */
    var url: String

    /** User-visible child-item label. */
    var name: String

    /** Upload timestamp in Unix epoch milliseconds, or zero when unknown. */
    var dateUpload: Long

    /**
     * The release time as the site shows it, such as "3 days ago" or "Spring 2024", for a chapter whose time can't be
     * given as [dateUpload]. Shown in place of the date; leave it null whenever [dateUpload] is set.
     */
    var dateText: String?

    /** Parsed child number, or `-1.0` when unknown. */
    var chapterNumber: Double

    /**
     * Scanlator, release group, or another provider attribution, when known: the [scanlators] joined into one name.
     * Kept for chapters implemented before SDK 5.2; set [scanlators] instead.
     */
    var scanlator: String?

    /**
     * Each scanlator, translator or release group credited for the chapter, in the source's order; empty when unknown.
     *
     * Chapters implemented before SDK 5.2 keep only [scanlator], so by default the list is that one name, and setting
     * it joins the names into it.
     */
    var scanlators: List<String>
        get() = listOfNotNull(scanlator?.trim()?.ifEmpty { null })
        set(value) {
            scanlator = value.joinToString().ifEmpty { null }
        }

    /** Short synopsis of this chapter or episode, when the source has one. */
    var summary: String?

    /** Still or preview image URL for this chapter or episode, loaded with the source's headers. */
    var previewUrl: String?

    /**
     * The shape of the [previewUrl] still, its width divided by its height, such as `5f / 7f`; null when unknown, which
     * the host shows in a 16:9 frame. Lets the host lay the still out before it loads. The host holds it between `0.5`
     * and `2.0`.
     *
     * Chapters implemented before SDK 5.2 have nowhere to keep it, so by default it stays null.
     */
    var previewAspectRatio: Float?
        get() = null
        set(_) {}

    /** Whether this chapter belongs to the main story; [ChapterKind.REGULAR] unless the source knows otherwise. */
    var kind: ChapterKind

    /**
     * Key of the [SEntryChapterGroup] in [EntryRefresh.chapterGroups] this chapter belongs to, or null when it belongs
     * to none. A key the refresh doesn't declare counts as none.
     */
    var group: String?

    /**
     * Whether the chapter plays music while it is read: the [EntryImagePage.musicKey] of some of its pages. Lets the
     * host mark the chapter before its pages are loaded.
     *
     * Chapters implemented before SDK 5.2 have nowhere to keep it, so by default it stays `false`.
     */
    var hasMusic: Boolean
        get() = false
        set(_) {}

    /**
     * Whether the chapter can be read now. The host shows a [ChapterAccess.Locked] or [ChapterAccess.Scheduled] chapter
     * with a lock, opens its page in WebView instead of reading it, and leaves it out of unread counts and downloads
     * until a refresh finds it open; it then arrives as a new chapter.
     *
     * Chapters implemented before SDK 5.2 have nowhere to keep it, so by default it stays [ChapterAccess.Open].
     */
    var access: ChapterAccess
        get() = ChapterAccess.Open
        set(_) {}

    /**
     * A short note the source shows with the chapter, such as its price or "Fast Pass"; null for none. Shown on a line
     * of its own under the chapter's details.
     *
     * Chapters implemented before SDK 5.2 have nowhere to keep it, so by default it stays null.
     */
    var note: String?
        get() = null
        set(_) {}

    /**
     * Extra metadata associated with the chapter.
     *
     * The JSON object is not visible to users and is intended for internal or
     * source-specific purposes. Apps may define their own namespaced keys
     * (e.g. `"katari.*"`) for sources to populate.
     */
    var memo: JsonObject

    /** Copies every public field from [other] into this instance. */
    fun copyFrom(other: SEntryChapter) {
        name = other.name
        url = other.url
        dateUpload = other.dateUpload
        chapterNumber = other.chapterNumber
        scanlators = other.scanlators
        summary = other.summary
        previewUrl = other.previewUrl
        previewAspectRatio = other.previewAspectRatio
        kind = other.kind
        group = other.group
        hasMusic = other.hasMusic
        access = other.access
        note = other.note
        dateText = other.dateText
        memo = other.memo
    }

    /** Creates a detached mutable copy preserving all current fields. */
    fun copy() = create().also {
        it.url = url
        it.name = name
        it.dateUpload = dateUpload
        it.chapterNumber = chapterNumber
        it.scanlators = scanlators
        it.summary = summary
        it.previewUrl = previewUrl
        it.previewAspectRatio = previewAspectRatio
        it.kind = kind
        it.group = group
        it.hasMusic = hasMusic
        it.access = access
        it.note = note
        it.dateText = dateText
        it.memo = memo
    }

    /** Factory for [SEntryChapter]. */
    companion object {
        /** Creates an empty mutable source child item. */
        fun create(): SEntryChapter = SEntryChapterImpl()
    }
}
