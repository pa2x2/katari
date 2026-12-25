package eu.kanade.tachiyomi.source.adapter

import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
import eu.kanade.tachiyomi.source.online.HttpSource
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class LegacyChapterStillShapeTest {

    @Test
    fun `a still a tachiyomix source leaves at its default 1-1 has no known shape`() = runTest {
        val entry = SEntry.create().apply {
            url = "/manga"
            title = "Legacy manga"
            type = EntryType.MANGA
        }

        val chapters = StillsHttpSource().asUnifiedSource()
            .refresh(entry, existingChapters = emptyList(), fetchDetails = false, fetchChapters = true)
            .chapters

        chapters.map { it.previewUrl to it.previewAspectRatio } shouldBe listOf(
            "/unsaid.jpg" to null,
            "/portrait.jpg" to 5f / 7f,
        )
    }
}

private class StillsHttpSource : HttpSource() {
    override val name = "Stills source"
    override val lang = "en"
    override val baseUrl = "https://example.invalid"
    override val supportsLatest = false

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ) = SMangaUpdate(
        manga,
        listOf(
            chapter("/1", SChapter.Thumbnail("/unsaid.jpg")),
            chapter("/2", SChapter.Thumbnail("/portrait.jpg", aspectRatio = 5.0 / 7.0)),
        ),
    )

    private fun chapter(url: String, still: SChapter.Thumbnail) = SChapter.create().apply {
        this.url = url
        name = url
        thumbnail = still
    }
}
