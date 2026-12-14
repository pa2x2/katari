package app.katari.entry.interactions.chapterwork

/** How working on one chapter ended. */
sealed interface EntryChapterWorkResult {
    data object Done : EntryChapterWorkResult

    data class Failed(val failure: EntryChapterWorkFailure) : EntryChapterWorkResult
}
