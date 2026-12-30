package tachiyomi.data.entry

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.async.coroutines.awaitCreate
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.data.AndroidDatabaseHandler
import tachiyomi.data.Database
import tachiyomi.data.createDatabase
import kotlin.time.Duration.Companion.hours

class LibraryScheduledUnlocksTest {

    // A series whose check changes nothing stays due, so it would be checked again without end or, counted as done, never
    // again: one its source opens late, one whose check failed, and one that is never updated, as a season is by the
    // choice made for its show.
    @Test
    fun `a series is checked again less and less often until its chapter opens`() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            Database.Schema.awaitCreate(driver)
            suspend fun execute(sql: String) = driver.await(identifier = null, sql = sql, parameters = 0)
            val unlockAt = 100.hours.inWholeMilliseconds
            fun hour(hour: Int) = hour.hours.inWholeMilliseconds
            listOf(
                "untried" to 1,
                "checked before" to 1,
                "just late" to 1,
                "long late" to 1,
                "failed" to 1,
                "never" to 1,
                "season of never" to 1,
                "outside the library" to 0,
            ).forEachIndexed { index, (title, favorite) ->
                val id = index + 1
                execute(
                    "INSERT INTO entries(_id, profile_id, source, url, title, favorite, date_added, type) " +
                        "VALUES ($id, 1, 1, '/$id', '$title', $favorite, 0, 'anime');",
                )
                execute(
                    "INSERT INTO chapters(_id, entry_id, url, name, date_fetch, access, unlock_at) " +
                        "VALUES ($id, $id, '/$id', 'Episode', 10, 3, $unlockAt);",
                )
            }
            execute("INSERT INTO entry_update_modes(entry_id, mode) VALUES (6, 'never');")
            execute(
                "INSERT INTO merged_entries(profile_id, target_entry_id, entry_id, position) " +
                    "VALUES (1, 6, 6, 0), (1, 6, 7, 1);",
            )
            execute(
                "INSERT INTO entry_update_status(entry_id, decided_at, outcome, last_checked_at) VALUES " +
                    // An update that skipped the series since then didn't look for the chapter
                    "(2, ${hour(105)}, 'skipped', ${hour(90)}), " +
                    "(3, ${hour(100)}, 'no_new_chapters', ${hour(100)}), " +
                    "(4, ${hour(108)}, 'no_new_chapters', ${hour(108)}), " +
                    "(5, ${hour(104)}, 'failed', ${hour(90)});",
            )
            val chapters = EntryChapterRepositoryImpl(
                AndroidDatabaseHandler(createDatabase(driver), driver),
                mockk(relaxed = true),
            )

            chapters.subscribeLibraryScheduledUnlocks().first().associate { it.entryId to it.checkAt } shouldBe mapOf(
                1L to hour(100),
                2L to hour(100),
                3L to hour(101),
                4L to hour(116),
                5L to hour(108),
            )
        } finally {
            driver.close()
        }
    }
}
