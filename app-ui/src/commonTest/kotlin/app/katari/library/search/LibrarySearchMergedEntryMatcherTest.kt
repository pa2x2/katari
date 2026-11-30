package app.katari.library.search

import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.service.EntryLibraryProgressResolution
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.library.model.LibraryItemKey
import tachiyomi.domain.library.model.LibraryItemSource

class LibrarySearchMergedEntryMatcherTest {

    @Test
    fun `source and language terms must describe the same title of a merged entry`() {
        val english = Entry.create().copy(id = 1L, source = 10L, title = "Night Signal", profileId = 42L)
        val japanese = Entry.create().copy(
            id = 2L,
            source = 20L,
            title = "Yoru no Shingou",
            author = "Aoki",
            profileId = 42L,
        )
        val merged = LibraryItem(
            entry = english,
            categories = emptyList(),
            sources = listOf(
                LibraryItemSource(english.source, "Comic Shelf", "en"),
                LibraryItemSource(japanese.source, "Manga Port", "ja"),
            ),
            sourceItemOrientation = EntryItemOrientation.VERTICAL,
            isLocal = false,
            isMerged = true,
            memberEntryIds = listOf(english, japanese).map { LibraryItemKey(EntryType.BOOK, it.id) },
            memberEntries = listOf(english, japanese),
            progressSummary = EntryLibraryProgressResolution.Inapplicable(EntryType.BOOK),
            latestUpload = 0L,
            downloadCount = 0,
        )

        fun matches(query: String) = LibrarySearchMatcher(query, emptyMap()).matches(merged)

        matches("shingou") shouldBe true
        matches("author:aoki") shouldBe true
        matches("source:comic language:ja") shouldBe false
        matches("source:port language:ja") shouldBe true
        matches("-language:ja") shouldBe false
    }
}
