package app.katari.entry.interactions.host

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.async.coroutines.awaitCreate
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.katari.entry.interactions.merge.host.EntryMergeMembershipSnapshot
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.data.Database
import tachiyomi.data.createDatabase
import tachiyomi.data.entry.EntryMapper

class EntryMergeOwnDataHostTest {

    @Test
    fun `splitting a merge whose main title changed gives each title its own back`() = runTest {
        withDatabase { database ->
            val merged = database.changed(EntryMergeMembershipSnapshot(1, CARROT, listOf(CARROT, ALICE)), ALICE)
            database.ownData(ALICE) shouldBe SERIES
            // Changed twice, it is still the first main title that gets the merged entry's data
            val again = database.changed(merged.copy(orderedEntryIds = listOf(CARROT, ALICE, TIME)), TIME)
            database.ownData(TIME) shouldBe SERIES
            database.ownData(ALICE) shouldBe ALICES_OWN

            database.handOverMergedEntryOwnData(again, next = null) shouldBe null

            database.ownData(CARROT) shouldBe SERIES
            database.ownData(ALICE) shouldBe ALICES_OWN
            database.ownData(TIME) shouldBe NOTHING
        }
    }

    @Test
    fun `the first main title leaving takes its data, and the others go on with a copy that replaces none of theirs`() =
        runTest {
            withDatabase { database ->
                val three = listOf(CARROT, ALICE, TIME)
                val merged = database.changed(EntryMergeMembershipSnapshot(1, CARROT, three), TIME)

                val left = EntryMergeMembershipSnapshot(1, TIME, listOf(ALICE, TIME))
                database.handOverMergedEntryOwnData(merged, left) shouldBe null
                database.ownData(CARROT) shouldBe SERIES
                database.ownData(TIME) shouldBe SERIES

                // Alice has a name of her own, which the copy leaves
                database.handOverMergedEntryOwnData(
                    left.copy(orderedEntryIds = three),
                    EntryMergeMembershipSnapshot(1, ALICE, listOf(CARROT, ALICE)),
                ) shouldBe null
                database.ownData(ALICE) shouldBe SERIES.copy(displayName = ALICES_OWN.displayName)
            }
        }

    private suspend fun Database.changed(
        merge: EntryMergeMembershipSnapshot,
        mainId: Long,
    ): EntryMergeMembershipSnapshot {
        val next = merge.copy(targetEntryId = mainId, swappedEntryId = null)
        return next.copy(swappedEntryId = handOverMergedEntryOwnData(merge, next))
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
                        (2, 1, 2, '/alice', 'Alice in Wonderland', 'Alice', '', 0, 1, 0, 'manga'),
                        (3, 1, 2, '/time', 'The Time Machine', NULL, '', 0, 1, 0, 'manga')
                """.trimIndent(),
                parameters = 0,
            )
            driver.await(null, "INSERT INTO entry_update_modes(entry_id, mode) VALUES (1, 'never')", 0)
            block(
                createDatabase(driver),
            )
        } finally {
            driver.close()
        }
    }

    private companion object {
        const val CARROT = 1L
        const val ALICE = 2L
        const val TIME = 3L

        /** Carrot's data, which a merge under it goes by. */
        val SERIES = OwnData("Pepper&Carrot", "Read on Sundays", 3L, true, "never")
        val ALICES_OWN = OwnData("Alice", "", 0L, false, null)
        val NOTHING = OwnData(null, "", 0L, false, null)
    }
}
