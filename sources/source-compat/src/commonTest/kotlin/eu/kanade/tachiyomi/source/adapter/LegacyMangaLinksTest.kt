package eu.kanade.tachiyomi.source.adapter

import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.entry.EntryUriType
import eu.kanade.tachiyomi.source.entry.ResolvableSource
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.source.online.UriType
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import eu.kanade.tachiyomi.source.ResolvableSource as UrlResolvingSource
import eu.kanade.tachiyomi.source.online.ResolvableSource as UriTypeResolvingSource

class LegacyMangaLinksTest {

    @Test
    fun `a chapter link opens its chapter through either library's interface`() = runTest {
        listOf(UrlSource(), UriTypeSource()).forEach { source ->
            val adapted = (source as Source).asUnifiedSource() as ResolvableSource

            adapted.getUriType("https://elsewhere.invalid/chapter/1") shouldBe EntryUriType.Unknown
            adapted.getUriType(CHAPTER_LINK) shouldNotBe EntryUriType.Unknown
            val resolved = adapted.resolveUri(CHAPTER_LINK)
            resolved?.entry?.url shouldBe "/manga"
            resolved?.chapter?.url shouldBe "/chapter/1"
        }
    }
}

private const val CHAPTER_LINK = "https://example.invalid/chapter/1"

private abstract class LinkSource : HttpSource() {
    override val name = "Link source"
    override val lang = "en"
    override val baseUrl = "https://example.invalid"
    override val supportsLatest = false

    protected val manga = SManga.create().apply {
        url = "/manga"
        title = "Manga"
    }
    protected val chapter = SChapter.create().apply {
        url = "/chapter/1"
        name = "Chapter 1"
    }
}

private class UrlSource : LinkSource(), UrlResolvingSource {
    override fun isResolvable(url: String) = url.startsWith(baseUrl)
    override suspend fun resolve(url: String) = UrlResolvingSource.Resource.Manga(manga, chapter)
}

private class UriTypeSource : LinkSource(), UriTypeResolvingSource {
    override fun getUriType(uri: String) = if (uri.startsWith(baseUrl)) UriType.Chapter else UriType.Unknown
    override suspend fun getManga(uri: String) = manga
    override suspend fun getChapter(uri: String) = chapter
}
