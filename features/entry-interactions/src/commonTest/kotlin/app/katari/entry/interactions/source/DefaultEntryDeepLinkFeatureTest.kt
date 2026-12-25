package app.katari.entry.interactions.source

import eu.kanade.tachiyomi.source.entry.EntryUriType
import eu.kanade.tachiyomi.source.entry.ResolvableSource
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.source.service.SourceManager

class DefaultEntryDeepLinkFeatureTest {

    @Test
    fun `a source that fails to classify a link doesn't keep the others from opening it`() = runTest {
        val failing = source(1L).also { every { it.getUriType(any()) } throws IllegalArgumentException("not a URL") }
        val recognising = source(2L).also { every { it.getUriType(any()) } returns EntryUriType.Entry }
        val sources = mockk<SourceManager> {
            every { isInitialized } returns MutableStateFlow(true)
            every { getAll() } returns listOf(failing, recognising)
        }
        val feature = DefaultEntryDeepLinkFeature(sources, mockk(), mockk(), mockk(), mockk(), mockk())

        feature.sourcesFor("https://example.invalid/title") shouldBe setOf(2L)
    }

    private fun source(sourceId: Long): ResolvableSource = mockk {
        every { id } returns sourceId
        every { name } returns "Source $sourceId"
    }
}
