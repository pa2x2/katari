package tachiyomi.domain.entry.service

import app.katari.core.common.platform.PlatformFacility

/** Starts reading the older parts of chapter lists in the background, for every entry whose walk goes on. */
@PlatformFacility
fun interface ChapterListWalkScheduler {
    /**
     * [restart] stops a run waiting to retry, as the user's Retry does; otherwise the reading starts after any current
     * run, so a walk started while one runs is never missed.
     */
    fun schedule(restart: Boolean)

    companion object {
        // Work queued under this name stays queued across app updates, so it never changes
        const val WORK_NAME = "ChapterListWalk"
    }
}
