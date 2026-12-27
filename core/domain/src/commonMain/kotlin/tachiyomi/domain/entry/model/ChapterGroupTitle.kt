package tachiyomi.domain.entry.model

import app.katari.core.common.chapter.chapterVolume

/** What heads a chapter group: the title its source gave it, or its volume, which the app words in its own language. */
sealed interface ChapterGroupTitle {

    data class Named(val title: String) : ChapterGroupTitle

    data class Volume(val volume: String) : ChapterGroupTitle

    companion object {
        /** The heading of the group kept under [key] with [title]. */
        fun of(key: String, title: String): ChapterGroupTitle = chapterVolume(key)?.let(::Volume) ?: Named(title)

        /** [of], for a chapter that may belong to no group. */
        fun ofNullable(key: String?, title: String?): ChapterGroupTitle? =
            if (key == null || title == null) null else of(key, title)
    }
}

val EntryChapterGroup.heading: ChapterGroupTitle
    get() = ChapterGroupTitle.of(key, title)
