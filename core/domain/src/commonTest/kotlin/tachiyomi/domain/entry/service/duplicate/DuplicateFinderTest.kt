package tachiyomi.domain.entry.service.duplicate

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.DuplicateMatchReason
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.service.DuplicateTitleExclusions

class DuplicateFinderTest {

    private val finder = DuplicateFinder(
        config = DuplicateConfig(
            comparesDetails = false,
            ignoredInTitles = DuplicateTitleExclusions.compilePatterns(DuplicateTitleExclusions.defaultPatterns)
                .map { it.regex },
        ),
        sourceName = { "Site" },
    )

    @Test
    fun `a title listed as another name in either page's description is found, a word of its story is not`() {
        val listedInMarkdown = entry(
            id = 1,
            title = "The Witch of the Blue Flame",
            description = "A girl meets Monster.\n\n**Alternative Titles:**\n- Aoi Homura no Majo\n- 蒼い焔の魔女\n\nLinks",
        )
        val listedOnOneLine = entry(
            id = 2,
            title = "Ведьма синего пламени",
            description = "Альтернативные названия:\nBlue Flame Witch / Aoi Homura no Majo\n\nИстория: Monster",
        )

        finder.reasonsFor(entry(id = 3, title = "Aoi Homura no Majo"), listedInMarkdown, listedOnOneLine) shouldBe
            mapOf(
                1L to listOf(DuplicateMatchReason.OtherName("Aoi Homura no Majo")),
                2L to listOf(DuplicateMatchReason.OtherName("Aoi Homura no Majo")),
            )
        finder.reasonsFor(listedInMarkdown, listedOnOneLine) shouldBe
            mapOf(2L to listOf(DuplicateMatchReason.OtherName("Aoi Homura no Majo")))
        finder.reasonsFor(entry(id = 4, title = "Monster"), listedInMarkdown, listedOnOneLine) shouldBe emptyMap()
    }

    @Test
    fun `seasons told apart by a number in brackets are not the same title, while other brackets are ignored`() {
        val firstSeason = entry(id = 1, title = "Hunter [TV-1]")

        finder.reasonsFor(entry(id = 2, title = "Hunter [TV-2]"), firstSeason) shouldBe emptyMap()
        finder.reasonsFor(entry(id = 3, title = "[Group] Hunter"), firstSeason) shouldBe
            mapOf(1L to listOf(DuplicateMatchReason.Title))
    }

    private fun DuplicateFinder.reasonsFor(entry: Entry, vararg library: Entry) =
        find(entry, library.map { LibraryTitle(entry = it, members = listOf(it), count = 0L) })
            .associate { it.entry.id to it.reasons }

    private fun entry(id: Long, title: String, description: String? = null) =
        Entry.create().copy(id = id, source = id, url = "/$id", title = title, description = description)
}
