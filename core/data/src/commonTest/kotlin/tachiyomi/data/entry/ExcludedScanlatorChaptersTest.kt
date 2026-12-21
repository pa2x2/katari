package tachiyomi.data.entry

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitCreate
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.data.AndroidDatabaseHandler
import tachiyomi.data.Database
import tachiyomi.data.createDatabase

class ExcludedScanlatorChaptersTest {

    @Test
    fun `only a chapter whose every scanlator is excluded leaves its list, Updates and Continue`() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            Database.Schema.awaitCreate(driver)
            driver.await(
                identifier = null,
                sql = """
                    INSERT INTO entries(_id, profile_id, source, url, title, favorite, date_added, type)
                    VALUES (1, 1, 1, '/entry', 'Entry', 1, 0, 'manga');
                """.trimIndent(),
                parameters = 0,
            )
            driver.await(
                identifier = null,
                sql = """
                    INSERT INTO chapters(_id, entry_id, url, name, date_fetch, scanlators)
                    VALUES (2, 1, '/moonlit', 'Moonlit only', 10, '["Moonlit"]'),
                        (3, 1, '/both-excluded', 'Both excluded', 10, '["Moonlit","Lantern"]'),
                        (4, 1, '/joint', 'Joint', 10, '["Moonlit","Hoshi"]'),
                        (5, 1, '/uncredited', 'Uncredited', 10, '[]'),
                        (6, 1, '/joined-name', 'Joined name', 10, '["Moonlit, Hoshi"]');
                """.trimIndent(),
                parameters = 0,
            )
            driver.await(
                identifier = null,
                sql = """
                    INSERT INTO excluded_scanlators(profile_id, entry_id, scanlator)
                    VALUES (1, 1, 'Moonlit'), (1, 1, 'Lantern');
                """.trimIndent(),
                parameters = 0,
            )
            val database = createDatabase(driver)
            val chapters = EntryChapterRepositoryImpl(AndroidDatabaseHandler(database, driver), mockk(relaxed = true))

            chapters.getChaptersByEntryIdAwait(1, applyScanlatorFilter = true).map { it.id }
                .shouldContainExactlyInAnyOrder(4L, 5L, 6L)
            chapters.getContinueCandidatesByEntryIds(listOf(1L)).map { it.id }
                .shouldContainExactlyInAnyOrder(4L, 5L, 6L)
            // Continue's first unread chapter is the first one shown, not the lowest hidden one
            chapters.getContinueAvailabilityCandidatesByEntryIds(listOf(1L)).map { it.id }
                .shouldContainExactlyInAnyOrder(4L)
            database.updatesViewQueries.getUpdatesByReadStatus(profileId = 1, read = false, after = -1, limit = 10)
                .awaitAsList()
                .map { it.chapterId }
                .shouldContainExactlyInAnyOrder(4L, 5L, 6L)
        } finally {
            driver.close()
        }
    }
}
