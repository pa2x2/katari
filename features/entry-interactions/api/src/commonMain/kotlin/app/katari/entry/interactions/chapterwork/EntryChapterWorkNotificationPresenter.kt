package app.katari.entry.interactions.chapterwork

/**
 * Shows background chapter work's notifications: its progress while the worker runs, replaced in place, and a notice
 * for each kind paused with chapters left. The app implements it, as notifications are posted from there.
 */
interface EntryChapterWorkNotificationPresenter {
    /**
     * @param kind the kind of the chapter being worked on, or else of the chapters that wait or are next.
     * @param chapter the chapter being worked on; null while none is yet.
     * @param waiting what [kind]'s chapters wait for; null while the rules let them be worked on.
     */
    fun showProgress(
        kind: EntryChapterWorkKind,
        chapter: EntryChapterWorkNotificationChapter?,
        waiting: EntryChapterWorkWaiting?,
    )

    /** Takes the progress away, as the run has ended. */
    fun withdrawProgress()

    fun showPaused(kind: EntryChapterWorkKind)

    fun withdrawPaused(kind: EntryChapterWorkKind)
}

data class EntryChapterWorkNotificationChapter(
    val profileId: Long,
    val entryTitle: String,
    /** Null for a title that is always one chapter. */
    val chapterName: String?,
    val progress: EntryChapterWorkProgress,
)
