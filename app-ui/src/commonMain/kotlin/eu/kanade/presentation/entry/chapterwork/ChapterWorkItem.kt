package eu.kanade.presentation.entry.chapterwork

import app.katari.entry.interactions.download.EntryDownloadState
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** A chapter a work action applies to, with the download state it is shown with. */
data class ChapterWorkItem(
    val entry: Entry,
    val chapter: EntryChapter,
    val downloadState: EntryDownloadState,
) {
    val id: Long
        get() = chapter.id
}
