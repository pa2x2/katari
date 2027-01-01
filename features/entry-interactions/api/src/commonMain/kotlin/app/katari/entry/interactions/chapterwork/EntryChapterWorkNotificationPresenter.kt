package app.katari.entry.interactions.chapterwork

/**
 * Shows background chapter work's notifications: its progress while it runs, replaced in place, and for each kind a
 * notice while it is paused with chapters left and one of the chapters that failed. The app implements it, as
 * notifications are posted from there.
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

    /** Tells of all of [kind]'s [failures] together, in place of what it told before. */
    suspend fun showFailures(kind: EntryChapterWorkKind, failures: List<EntryChapterWorkFailureNotificationChapter>)

    fun withdrawFailures(kind: EntryChapterWorkKind)

    companion object {
        /**
         * The background work that shows its progress here. Work queued under this name stays queued across app
         * updates, so it keeps the name translation's work had.
         */
        const val WORK_NAME = "EntryTranslator"
    }
}

data class EntryChapterWorkNotificationChapter(
    val profileId: Long,
    val entryTitle: String,
    /** Null for a title that is always one chapter. */
    val chapterName: String?,
    val progress: EntryChapterWorkProgress,
)

/** @property entryId the entry the library shows, which the chapter's own title may be merged into. */
data class EntryChapterWorkFailureNotificationChapter(
    val profileId: Long,
    val entryId: Long,
    val entryTitle: String,
    /** Null for a title that is always one chapter. */
    val chapterName: String?,
    val failure: EntryChapterWorkFailure,
)
