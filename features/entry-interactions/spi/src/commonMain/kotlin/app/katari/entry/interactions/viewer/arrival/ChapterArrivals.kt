package app.katari.entry.interactions.viewer.arrival

import app.katari.core.platform.network.NetworkConnectivity
import app.katari.entry.interactions.runtime.usage.waitingOnSource
import dev.zacsweers.metro.Inject
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.nameOf
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.source.local.download.ChapterDownloadProgress
import tachiyomi.source.local.download.LocalChapterDownloads
import tachiyomi.source.local.server.FilePlace
import tachiyomi.source.local.server.LocalTitlePlaces
import tachiyomi.source.local.server.ServerFileException

/**
 * Brings the file of a chapter here before a viewer opens it, where only the sync server has it. Only chapters of local
 * titles can be away.
 */
@Inject
class ChapterArrivals(
    private val downloads: LocalChapterDownloads,
    private val places: LocalTitlePlaces,
    private val network: NetworkConnectivity,
) {
    /**
     * Returns once [chapter] of [owner] can open. [consent] decides whether it may come on a network where the download
     * costs the person, and [onArrival] hears how far it got.
     *
     * @throws ChapterDownloadNeededException where [consent] says no.
     * @throws ServerFileException where the server can't give it.
     */
    suspend fun await(
        owner: Entry,
        chapter: EntryChapter,
        consent: ChapterDownloadConsent,
        onArrival: (ChapterArrival) -> Unit = {},
    ) {
        if (owner.source != LOCAL_SOURCE_ID) return
        val missing = downloads.missing(owner.type, chapter.url) ?: return
        waitingOnSource {
            val request = ChapterDownloadRequest(
                name = owner.nameOf(chapter) ?: owner.displayTitle,
                isWholeTitle = owner.singleChapter,
                size = missing.size,
            )
            val network = network.current()
            // Without a network it fails and says so, which nobody has to agree to
            if (network.hasNetwork && network.isMetered && !consent.isGiven(request)) {
                throw ChapterDownloadNeededException(request)
            }
            downloads.download(owner.type, chapter.url) { progress ->
                onArrival(ChapterArrival(request.name, progress))
            }
        }
    }

    /** Whether the chapter of the local title [owner] at [chapterUrl] opens without a download. */
    fun isHere(owner: Entry, chapterUrl: String): Boolean =
        places.chapter(owner.type, chapterUrl) !is FilePlace.OnServer
}

/** How far the download of a chapter a viewer waits for has got; [name] is the chapter's, or a single title's. */
data class ChapterArrival(val name: String, val progress: ChapterDownloadProgress)
