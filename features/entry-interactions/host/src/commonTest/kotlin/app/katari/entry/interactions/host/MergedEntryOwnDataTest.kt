package app.katari.entry.interactions.host

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.async.coroutines.awaitCreate
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.data.Chapters
import tachiyomi.data.Database
import tachiyomi.data.DateColumnAdapter
import tachiyomi.data.Entries
import tachiyomi.data.History
import tachiyomi.data.MemoColumnAdapter
import tachiyomi.data.StringListColumnAdapter
import tachiyomi.data.UpdateStrategyColumnAdapter
import tachiyomi.data.entry.EntryMapper

class MergedEntryOwnDataTest {

    @Test
    fun `a new main title takes the merged entry's own data, and the old one gets it back`() =
        runTest {
            withDatabase { database ->
                database.swapMergedEntryOwnData(profileId = 1, previousMainId = 1, mainId = 2)

                database.ownData(2) shouldBe OwnData("Pepper&Carrot", "Read on Sundays", 3L, true, "never")
                database.ownData(1) shouldBe OwnData(null, "", 0L, false, null)

                database.swapMergedEntryOwnData(profileId = 1, previousMainId = 2, mainId = 1)

                database.ownData(1) shouldBe OwnData("Pepper&Carrot", "Read on Sundays", 3L, true, "never")
                database.ownData(2) shouldBe OwnData(null, "", 0L, false, null)
            }
        }

    private data class OwnData(
        val displayName: String?,
        val notes: String,
        val chapterFlags: Long,
        val pinned: Boolean,
        val updateMode: String?,
    )

    private suspend fun Database.ownData(entryId: Long): OwnData {
        val entry = entriesQueries.getEntryById(entryId, 1, EntryMapper::mapEntry).awaitAsOne()
        return OwnData(
            displayName = entry.displayName,
            notes = entry.notes,
            chapterFlags = entry.chapterFlags,
            pinned = entry.libraryPinned,
            updateMode = entry_update_modesQueries.getByEntryId(entryId).awaitAsOneOrNull(),
        )
    }

    private suspend fun withDatabase(block: suspend (Database) -> Unit) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            Database.Schema.awaitCreate(driver)
            driver.await(null, "PRAGMA foreign_keys = ON", 0)
            driver.await(
                identifier = null,
                sql = """
                    INSERT INTO entries(_id, profile_id, source, url, title, display_name, notes, chapter_flags,
                        favorite, library_pinned, type)
                    VALUES
                        (1, 1, 1, '/en', 'Pepper and Carrot', 'Pepper&Carrot', 'Read on Sundays', 3, 1, 1, 'manga'),
                        (2, 1, 2, '/ja', 'Pepper to Carrot', NULL, '', 0, 1, 0, 'manga')
                """.trimIndent(),
                parameters = 0,
            )
            driver.await(null, "INSERT INTO entry_update_modes(entry_id, mode) VALUES (1, 'never')", 0)
            block(
                Database(
                    driver = driver,
                    entriesAdapter = Entries.Adapter(
                        genreAdapter = StringListColumnAdapter,
                        update_strategyAdapter = UpdateStrategyColumnAdapter,
                        memoAdapter = MemoColumnAdapter,
                    ),
                    chaptersAdapter = Chapters.Adapter(memoAdapter = MemoColumnAdapter),
                    historyAdapter = History.Adapter(last_readAdapter = DateColumnAdapter),
                ),
            )
        } finally {
            driver.close()
        }
    }
}
