package app.katari.sync.client.localsource

import app.katari.sync.client.localsource.download.LocalFileDeletions
import app.katari.sync.client.localsource.download.LocalFileUpdates
import app.katari.sync.client.localsource.holding.LocalTitleHoldings
import app.katari.sync.client.localsource.keep.KeptTitlesJoining
import app.katari.sync.client.localsource.news.LocalTitleNews
import app.katari.sync.client.localsource.request.LocalLibraryRequests
import app.katari.sync.client.localsource.send.LocalTitleSending
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * What goes on beside the sync runs while a device syncs its local titles. It sends the files of those here
 * ([LocalTitleSending]), brings what other devices changed of them ([LocalFileUpdates]) and deletes what is to go
 * ([LocalFileDeletions]). The app hears of the titles that changed ([LocalTitleNews]), its library gets every title
 * while this device keeps them all ([KeptTitlesJoining]) and those the server's page put there
 * ([LocalLibraryRequests]), and the account hears what is here ([LocalTitleHoldings]).
 */
@Inject
class LocalTitleUpkeep(
    private val sending: LocalTitleSending,
    private val updates: LocalFileUpdates,
    private val deletions: LocalFileDeletions,
    private val news: LocalTitleNews,
    private val joining: KeptTitlesJoining,
    private val requests: LocalLibraryRequests,
    private val holdings: LocalTitleHoldings,
) {
    /** Goes on until cancelled. */
    suspend fun follow() = coroutineScope {
        listOf<suspend () -> Unit>(
            sending::follow,
            updates::follow,
            deletions::follow,
            news::follow,
            joining::follow,
            requests::follow,
            holdings::follow,
        ).forEach { launch { it() } }
    }
}
