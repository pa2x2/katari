package app.katari.sourcemigration.extension

import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.SourceMigrator
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry

class SourceMigratorChainTest {
    private val entry = Entry.create().copy(
        id = 1L,
        source = 10L,
        url = "/old",
        title = "Series",
        type = EntryType.ANIME,
    )

    /**
     * Offered in the order the extension lists them, or as the library has it, an entry several versions behind would
     * skip the later step, and what a migrator leaves out would turn the series into an untitled manga.
     */
    @Test
    fun `an entry goes through every missed migrator in order, as the earlier ones left it`() = runTest {
        val chain = chain(
            migrator(version = 3, sourceId = 30L, from = setOf(20L)) { url -> "$url/3" },
            migrator(version = 1, sourceId = 10L) { url -> "$url/1" },
            migrator(version = 2, sourceId = 20L, from = setOf(10L)) { url -> "$url/2" },
        )

        val (behind, current) = chain.run(listOf(entry to 1, entry.copy(id = 2L) to 3))

        listOf(behind.sourceId, behind.series.url, behind.version) shouldBe listOf(30L, "/old/2/3", 3)
        listOf(behind.series.title, behind.series.type) shouldBe listOf("Series", EntryType.ANIME)
        current.isMoved shouldBe false
    }

    /** Counted as done, an entry whose migrator failed once, such as while its site was down, would never move. */
    @Test
    fun `an entry stops before the migrator that failed`() = runTest {
        val chain = chain(
            migrator(version = 1, sourceId = 10L) { null },
            migrator(version = 2, sourceId = 10L) { error("The site is down") },
            migrator(version = 3, sourceId = 10L) { url -> "$url/3" },
        )

        val result = chain.run(listOf(entry to 0)).single()

        listOf(result.isMoved, result.version) shouldBe listOf(false, 1)
    }

    private fun chain(vararg migrators: SourceMigrator) = SourceMigratorChain(
        migrators = migrators.toList(),
        ownSourceIds = setOf(10L, 20L, 30L),
        providedElsewhere = emptySet(),
    )

    private fun migrator(version: Int, sourceId: Long, from: Set<Long> = emptySet(), move: (String) -> String?) =
        object : SourceMigrator {
            override val version = version
            override val sourceId = sourceId
            override val fromSourceIds = from

            override suspend fun migrate(entries: List<SourceMigrator.Entry>): List<SEntry?> = entries.map { offered ->
                move(offered.entry.url)?.let { moved -> SEntry.create().apply { url = moved } }
            }
        }
}
