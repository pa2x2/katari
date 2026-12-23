package eu.kanade.tachiyomi.ui.download

import app.katari.entry.interactions.download.EntryDownloadIdentity
import app.katari.entry.interactions.download.EntryDownloadQueueItem
import app.katari.entry.interactions.download.EntryDownloadState
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DownloadQueueReorderingTest {
    // The queue is replaced by what is submitted, so one left out would silently lose the locked profile's download
    @Test
    fun `reordering keeps the downloads of a locked profile where they are`() {
        val locked = item(childId = 2, profileId = 9)
        val queue = listOf(item(1), locked, item(3), item(4))
        val finishedSince = item(5)

        queue.withReordered(listOf(item(4), finishedSince, item(1), item(3))) shouldBe
            listOf(item(4), locked, item(1), item(3))
    }

    private fun item(childId: Long, profileId: Long = 1) = EntryDownloadQueueItem(
        identity = EntryDownloadIdentity(profileId, EntryType.MANGA, entryId = 1, sourceId = 1, childId = childId),
        state = EntryDownloadState.QUEUE,
        title = "Title",
        subtitle = "Chapter $childId",
        dateUpload = 0,
        chapterNumber = childId.toDouble(),
        progress = 0,
        progressMax = 1,
    )
}
