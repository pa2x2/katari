package eu.kanade.tachiyomi.ui.download.chapterwork

import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** A chapter in one kind's queue with the series it belongs to. */
@Immutable
data class ChapterWorkQueueRow(
    val entry: Entry,
    val chapter: EntryChapter,
    val status: EntryChapterWorkStatus,
)
