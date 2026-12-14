package app.katari.entry.interactions.chapterwork

/**
 * Shows background chapter work's notifications: its progress while the worker runs, replaced in place, and a notice
 * for each kind paused with chapters left. The app implements it, as notifications are posted from there.
 */
interface EntryChapterWorkNotificationPresenter {
    /**
     * @param chapter the chapter being worked on; null while none is yet.
     * @param waiting what the queue waits for, with the kind it holds; null while the rules let the work run.
     */
    fun showProgress(chapter: EntryChapterWorkNotificationChapter?, waiting: EntryChapterWorkHold?)

    /** Takes the progress away, as the run has ended. */
    fun withdrawProgress()

    fun showPaused(kind: EntryChapterWorkKind)

    fun withdrawPaused(kind: EntryChapterWorkKind)
}

data class EntryChapterWorkNotificationChapter(
    val kind: EntryChapterWorkKind,
    val entryTitle: String,
    val chapterName: String,
    val progress: EntryChapterWorkProgress,
)

/** The [kind] whose queued chapters wait for [waiting]. */
data class EntryChapterWorkHold(
    val kind: EntryChapterWorkKind,
    val waiting: EntryChapterWorkWaiting,
)
