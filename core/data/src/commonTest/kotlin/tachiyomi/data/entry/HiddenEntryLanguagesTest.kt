package tachiyomi.data.entry

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.async.coroutines.awaitCreate
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.data.AndroidDatabaseHandler
import tachiyomi.data.Database
import tachiyomi.data.createDatabase

class HiddenEntryLanguagesTest {

    @Test
    fun `a series lists the languages of its sources until one is chosen, and is never left empty`() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            Database.Schema.awaitCreate(driver)
            suspend fun execute(sql: String) = driver.await(identifier = null, sql = sql, parameters = 0)
            execute(
                """
                    INSERT INTO entries(_id, profile_id, source, url, title, favorite, date_added, type)
                    VALUES (1, 1, 1, '/entry', 'Entry', 1, 0, 'manga');
                """.trimIndent(),
            )
            suspend fun addChapter(id: Long, language: String?) = execute(
                "INSERT INTO chapters(_id, entry_id, url, name, date_fetch, language) " +
                    "VALUES ($id, 1, '/$id', 'Chapter', 10, ${language?.let { "'$it'" }});",
            )
            val database = createDatabase(driver)
            val chapters = EntryChapterRepositoryImpl(AndroidDatabaseHandler(database, driver), mockk(relaxed = true))
            suspend fun shown() = chapters.getChaptersByEntryIdAwait(1, leaveOutHidden = true).map { it.id }
            suspend fun turnOn(language: String) {
                database.source_languagesQueries.insert(profileId = 1, language = language)
                database.source_languagesQueries.refreshHiddenOfProfile(1).await()
            }

            turnOn("en")
            addChapter(1, null)
            addChapter(2, "fr")
            addChapter(3, "de")
            // None of its languages is turned on, so all of them show
            shown() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)

            addChapter(4, "en")
            shown() shouldContainExactlyInAnyOrder listOf(1L, 4L)
            chapters.getChapterCountsByEntryIds(listOf(1)).first()[1L]?.total shouldBe 2

            turnOn("de")
            shown() shouldContainExactlyInAnyOrder listOf(1L, 3L, 4L)

            database.entry_language_choicesQueries.upsert(entryId = 1, language = "fr", hidden = false)
            database.entry_language_choicesQueries.upsert(entryId = 1, language = "en", hidden = true)
            // A language that comes after the choice follows the sources' languages
            addChapter(5, "it")
            shown() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)

            database.entry_language_choicesQueries.deleteByEntryId(1)
            shown() shouldContainExactlyInAnyOrder listOf(1L, 3L, 4L)
            execute("DELETE FROM chapters WHERE _id IN (3, 4);")
            shown() shouldContainExactlyInAnyOrder listOf(1L, 2L, 5L)
        } finally {
            driver.close()
        }
    }
}
