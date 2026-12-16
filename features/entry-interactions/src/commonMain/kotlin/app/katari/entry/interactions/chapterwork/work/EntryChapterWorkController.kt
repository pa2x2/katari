package app.katari.entry.interactions.chapterwork.work

import app.katari.core.common.platform.PlatformFacility

/** Starts the platform's background work that drains the chapter work queue with [EntryChapterWorkRun]. */
@PlatformFacility
interface EntryChapterWorkController {
    fun start()

    companion object {
        // Work queued under this name stays queued across app updates, so it keeps the name translation's work had
        const val WORK_NAME = "EntryTranslator"
    }
}
