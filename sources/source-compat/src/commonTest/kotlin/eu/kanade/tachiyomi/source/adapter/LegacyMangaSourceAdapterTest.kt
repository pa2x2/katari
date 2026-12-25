package eu.kanade.tachiyomi.source.adapter

import eu.kanade.tachiyomi.source.entry.EntryImagePage
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.RelatedEntriesSource
import eu.kanade.tachiyomi.source.entry.ResumableEntryImageSource
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
import eu.kanade.tachiyomi.source.online.HttpSource
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Headers
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test

class LegacyMangaSourceAdapterTest {

    @Test
    fun `only a directly implemented and enabled related manga method exposes related entries`() = runTest {
        (InheritedRelatedHttpSource().asUnifiedSource() is RelatedEntriesSource) shouldBe false
        (DisabledRelatedHttpSource().asUnifiedSource() is RelatedEntriesSource) shouldBe false

        val adapted = DirectRelatedHttpSource().asUnifiedSource() as RelatedEntriesSource

        val related = adapted.getRelatedEntries(entry()).single().entries.single()

        related.url shouldBe "/related"
        related.type shouldBe EntryType.MANGA
    }

    @Test
    fun `a source built for 1_7 gives the related manga of its updates`() = runTest {
        val source = InheritedRelatedHttpSource(related = listOf(relatedManga()))

        val adapted = source.asUnifiedSource(relatesInUpdates = true) as RelatedEntriesSource

        adapted.getRelatedEntries(entry()).single().entries.single().url shouldBe "/related"
    }

    @Test
    fun `dropped and upcoming keep their meaning though the two SDKs number them the other way round`() {
        val manga = relatedManga().apply { status = SManga.DROPPED }

        val entry = manga.toSEntry(fallback = null)

        entry.status shouldBe SEntry.DROPPED
        entry.toSManga().status shouldBe SManga.DROPPED
        relatedManga().apply { status = SManga.UPCOMING }.toSEntry(fallback = null).status shouldBe SEntry.UPCOMING
    }

    @Test
    fun `legacy image adapter forwards partial file size`() = runTest {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse.Builder()
                    .code(206)
                    .body("remaining")
                    .build(),
            )
            server.start()
            val adapted = ResumableLegacyHttpSource(server.url("/").toString()).asUnifiedSource()
                as ResumableEntryImageSource

            adapted.getImage(
                page = EntryImagePage(
                    index = 0,
                    imageUrl = server.url("/page.jpg").toString(),
                ),
                progress = null,
                existingSize = 23L,
            ).close()

            server.takeRequest().headers["Range"] shouldBe "bytes=23-"
        }
    }
}

private fun entry() = SEntry.create().apply {
    url = "/manga"
    title = "Legacy manga"
    type = EntryType.MANGA
}

private fun relatedManga() = SManga.create().apply {
    url = "/related"
    title = "Related manga"
}

private open class InheritedRelatedHttpSource(private val related: List<SManga>? = null) : HttpSource() {
    override val name = "Related source"
    override val lang = "en"
    override val baseUrl = "https://example.invalid"
    override val supportsLatest = false

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ) = SMangaUpdate(manga, chapters, related)
}

private open class DirectRelatedHttpSource : InheritedRelatedHttpSource() {
    override suspend fun fetchRelatedMangaList(manga: SManga): List<SManga> {
        return listOf(relatedManga())
    }
}

private class DisabledRelatedHttpSource : DirectRelatedHttpSource() {
    override val disableRelatedMangas = true
}

private class ResumableLegacyHttpSource(
    override val baseUrl: String,
) : InheritedRelatedHttpSource() {
    override val client = OkHttpClient()

    override fun headersBuilder(): Headers.Builder = Headers.Builder()
}
