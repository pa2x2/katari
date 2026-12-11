package app.katari.entry.interactions.translate

/**
 * Shows background translation's notifications: its progress while the queue runs, replaced in place, and a notice
 * while the queue is paused with chapters left. The app implements it, as notifications are posted from there.
 */
interface EntryTranslateNotificationPresenter {
    /**
     * @param chapter the chapter being translated; null while none is yet.
     * @param waiting what the queue waits for under the charging and Wi-Fi rules; null while they let it run.
     */
    fun showProgress(chapter: EntryTranslateNotificationChapter?, waiting: EntryTranslateWaiting?)

    /** Takes the progress away, as the run has ended. */
    fun withdrawProgress()

    fun showPaused()

    fun withdrawPaused()
}

data class EntryTranslateNotificationChapter(
    val entryTitle: String,
    val chapterName: String,
    val progress: EntryTranslateProgress,
)
