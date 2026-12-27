package app.katari.entry.interactions.download

import io.kotest.matchers.collections.shouldContainExactly
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EntryDownloadStatusesTest {
    @Test
    fun `a download that ends as it leaves the queue is told of, and so is one queued again in its place`() = runTest {
        val first = Download(chapterId = 1)
        val again = Download(chapterId = 1)
        val queue = MutableStateFlow(listOf(first))
        val seen = mutableListOf<Pair<Download, String>>()
        backgroundScope.launch {
            observeEntryDownloadStatuses(queue, Download::chapterId, Download::status)
                .collect { seen += it to it.status.value }
        }
        runCurrent()

        first.status.value = "cancelled"
        queue.value = emptyList()
        runCurrent()
        queue.value = listOf(first)
        runCurrent()
        queue.value = listOf(again)
        runCurrent()
        again.status.value = "downloading"
        runCurrent()

        seen shouldContainExactly listOf(
            first to "queued",
            first to "cancelled",
            first to "cancelled",
            again to "queued",
            again to "downloading",
        )
    }

    private class Download(val chapterId: Long) {
        val status = MutableStateFlow("queued")
    }
}
