package app.katari.entry.interactions.manga.download

import app.katari.entry.interactions.manga.download.model.DownloadState
import app.katari.entry.interactions.manga.download.model.MangaDownload
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

class DownloaderRetryTest {

    @Test
    fun `a failed chapter is tried again while another source downloads and other failed ones stay failed`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            runBlocking {
                withTimeout(20.seconds) {
                    val attempts = mutableListOf<String>()
                    val retried = CompletableDeferred<Unit>()
                    val failing = source(id = 1)
                    coEvery { failing.getMedia(any(), any()) } coAnswers {
                        attempts += firstArg<SEntryChapter>().name
                        if (attempts.size == 3) retried.complete(Unit)
                        throw IOException("HTTP error 403")
                    }
                    val busyStarted = CompletableDeferred<Unit>()
                    val busy = source(id = 2)
                    coEvery { busy.getMedia(any(), any()) } coAnswers {
                        busyStarted.complete(Unit)
                        awaitCancellation()
                    }
                    val picked = download(failing, id = 1)
                    val other = download(failing, id = 2)
                    val provider = mockk<DownloadProvider>(relaxed = true) {
                        every { getEntryDir(any(), any()) } returns Result.success(
                            mockk(relaxed = true) {
                                every { availableBytes() } returns -1L
                                every { findFile(any()) } returns null
                            },
                        )
                    }
                    val downloader = downloader(scope, provider, listOf(picked, other, download(busy, id = 3)))
                    downloader.awaitInitialized()

                    val _ = downloader.start()
                    busyStarted.await()
                    listOf(picked, other).forEach { download ->
                        val _ = download.statusFlow.first { it == DownloadState.ERROR }
                    }
                    downloader.requeueFailed(listOf(picked.chapter.id))
                    retried.await()

                    assertEquals(listOf("Chapter 1", "Chapter 2", "Chapter 1"), attempts)
                    assertEquals(DownloadState.ERROR, other.status)
                }
            }
        } finally {
            scope.cancel()
        }
    }

    private fun source(id: Long) = mockk<UnifiedSource>(relaxed = true) {
        every { this@mockk.id } returns id
    }

    private fun download(source: UnifiedSource, id: Long) = MangaDownload(
        source = source,
        entry = Entry.create().copy(id = id, source = source.id, title = "Entry $id"),
        chapter = EntryChapter.create().copy(id = id, entryId = id, name = "Chapter $id"),
    )

    private fun downloader(scope: CoroutineScope, provider: DownloadProvider, queue: List<MangaDownload>) = Downloader(
        context = mockk(relaxed = true),
        provider = provider,
        cache = mockk(relaxed = true),
        sourceManager = mockk(relaxed = true),
        pageImageCache = mockk(relaxed = true),
        mediaScanner = mockk(relaxed = true),
        downloadPreferences = mockk(relaxed = true) {
            every { parallelSourceLimit.changes() } returns flowOf(5)
            every { parallelPageLimit.get() } returns 5
        },
        xml = mockk(relaxed = true),
        getCategories = mockk(relaxed = true),
        scope = scope,
        store = mockk(relaxed = true) { coEvery { restore() } returns queue },
    )
}
