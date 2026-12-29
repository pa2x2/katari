package app.katari.entry.interactions.viewer.arrival

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.source.local.server.ServerFileException

/**
 * Brings the file of the chapter after the one a viewer shows while that one is read or watched, where only the sync
 * server has it: a whole video or archive can take minutes, which the last pages or seconds are too late for. It comes
 * only where that costs nothing, whatever the viewer prepares of other chapters, and a chapter opened before all of it
 * came goes on from there.
 */
class ChapterAhead(private val scope: CoroutineScope, private val arrivals: ChapterArrivals) {
    private var chapterId: Long? = null
    private var job: Job? = null

    /** Called as often as the viewer likes: it does nothing while [chapter] comes, and tries again if it couldn't. */
    fun bring(chapter: EntryChapter, ownerOf: suspend () -> Entry?) {
        if (chapter.id == chapterId && job?.isActive == true) return
        job?.cancel()
        chapterId = chapter.id
        job = scope.launch {
            val owner = ownerOf() ?: return@launch
            try {
                withIOContext { arrivals.await(owner, chapter, ChapterDownloadConsent.NOT_ASKED) }
            } catch (_: ChapterDownloadNeededException) {
                // It comes once it is opened and the person agrees, or on another network
            } catch (e: ServerFileException) {
                logcat(LogPriority.INFO, e) { "Next chapter not downloaded ahead" }
            }
        }
    }

    /** Leaves the connection to the chapter with [openedId], which the person opened instead. */
    fun giveWayTo(openedId: Long) {
        if (openedId != chapterId) job?.cancel()
    }
}
