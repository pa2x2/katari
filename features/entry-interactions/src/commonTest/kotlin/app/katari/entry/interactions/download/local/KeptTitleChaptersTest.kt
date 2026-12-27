package app.katari.entry.interactions.download.local

import app.katari.localtitle.chapter.chapterAddress
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.QueuedLocalDownload
import tachiyomi.domain.entry.repository.LocalDownloadQueueRepository
import tachiyomi.source.local.server.LocalTitleKey
import tachiyomi.source.local.server.LocalTitlePlaces

@OptIn(ExperimentalCoroutinesApi::class)
class KeptTitleChaptersTest {
    private val key = LocalTitleKey(EntryType.BOOK, "Title")
    private val missingFiles = MutableStateFlow(emptyMap<LocalTitleKey, Set<String>>())
    private val listed = MutableStateFlow(emptyList<String>())

    @Test
    fun `a chapter is asked for once it is listed, and not again after it was taken out of the queue`() = runTest {
        val asked = mutableListOf<List<String>>()
        backgroundScope.launch {
            keptTitleChapters().missing.collect { downloads -> asked += downloads.map { it.chapter.name } }
        }

        listed.value = listOf("1.epub")
        missingFiles.value = mapOf(key to setOf("1.epub", "2.epub"))
        runCurrent()
        asked shouldBe listOf(listOf("1.epub"))

        // Its file is known before a refresh of the title lists it
        listed.value = listOf("1.epub", "2.epub")
        runCurrent()
        asked shouldBe listOf(listOf("1.epub"), listOf("2.epub"))

        // The first came and the second was cancelled, while another device adds a third
        missingFiles.value = mapOf(key to setOf("2.epub", "3.epub"))
        runCurrent()
        listed.value = listOf("1.epub", "2.epub", "3.epub")
        runCurrent()
        asked shouldBe listOf(listOf("1.epub"), listOf("2.epub"), listOf("3.epub"))

        // Its file was deleted from the folder, so it is missing once more
        missingFiles.value = mapOf(key to setOf("1.epub", "2.epub", "3.epub"))
        runCurrent()
        asked.last() shouldBe listOf("1.epub")
    }

    private fun keptTitleChapters(): KeptTitleChapters {
        val places = mockk<LocalTitlePlaces> { every { missingOfKept } returns missingFiles }
        val stored = object : LocalDownloadQueueRepository by mockk() {
            override suspend fun getChaptersOf(type: EntryType, folder: String) =
                listed.value.indices.map { QueuedLocalDownload(profileId = 1, entryId = 1, chapterId = it.toLong()) }

            override fun subscribeChapterCounts() =
                listed.map { mapOf((key.type to key.folder) to it.size.toLong()) }
        }
        val loader = mockk<LocalDownloadLoader> {
            coEvery { load(any()) } answers {
                firstArg<List<QueuedLocalDownload>>().map { queued ->
                    val name = listed.value[queued.chapterId.toInt()]
                    val url = chapterAddress(key.type, key.folder, name)
                    val chapter = EntryChapter.create().copy(id = queued.chapterId, url = url, name = name)
                    LocalDownload(Entry.create().copy(id = 1, type = key.type, url = key.folder), chapter)
                }
            }
        }
        return KeptTitleChapters(places, stored, loader)
    }
}
