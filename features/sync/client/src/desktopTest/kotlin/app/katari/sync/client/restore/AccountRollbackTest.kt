package app.katari.sync.client.restore

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.rows
import app.katari.sync.client.run.SyncOutcome
import eu.kanade.tachiyomi.data.backup.restore.RollbackScope
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class AccountRollbackTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `after a rollback every device has the backup's data, and what the backup doesn't hold stays`(): Unit =
        runBlocking {
            changedOnBSinceTheBackup { a, b ->
                a.restoreStamping.rollBack(scope.copy(history = false)) { a.writeBackup() }
                a.sync() shouldBe SyncOutcome.SYNCED
                b.sync() shouldBe SyncOutcome.SYNCED

                a.library() shouldContainExactlyInAnyOrder b.library()
                b.position() shouldBe "100"
                b.library().filterNot { it.startsWith("[\"profile\"") } shouldContainExactlyInAnyOrder listOf(
                    """["entry","default","aniyomi",777,"/show","anime",1,0,null,"",0,0,0]""",
                    """["entry","default","aniyomi",777,"/other","anime",0,0,null,"",0,0,0]""",
                    """["chapter","/show","/show/1",0,1]""",
                    """["history","/show/1",5000,60]""",
                    """["progress","/show","","/show/1",100,0]""",
                    """["category","default","Old",1,0]""",
                    """["in category","/show","Old"]""",
                )
            }
        }

    @Test
    fun `a rollback that doesn't get through leaves every device as it was`(): Unit = runBlocking {
        changedOnBSinceTheBackup { a, b ->
            val before = a.library()
            val positionBefore = a.position()
            shouldThrow<IllegalStateException> {
                a.restoreStamping.rollBack(scope) {
                    a.writeBackup()
                    a.sql(
                        "INSERT INTO profiles(uuid, name, color_seed, position) VALUES ('work', 'Work', 1, 1)",
                        // Takes the id a category of the default profile had
                        "INSERT INTO categories(profile_id, name, sort, flags) " +
                            "SELECT _id, 'Work reading', 1, 0 FROM profiles WHERE uuid = 'work'",
                    )
                    error("The backup ends early")
                }
            }
            a.library() shouldContainExactlyInAnyOrder before

            // The process stops in the middle of it, and the next one syncs before anything else
            a.local.handler.await(inTransaction = true) {
                sync_stateQueries.startRestore(backupCreatedAt = null)
                a.local.rollback.empty(this, scope)
            }
            b.sql("UPDATE entries SET notes = 'Meanwhile' WHERE url = '/other'")
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            b.sync() shouldBe SyncOutcome.SYNCED

            a.position() shouldBe positionBefore
            a.library() shouldContainExactlyInAnyOrder
                before.map { if ("\"/other\",\"anime\"" in it) it.replace("null,\"\"", "null,\"Meanwhile\"") else it }
            b.library() shouldContainExactlyInAnyOrder a.library()
        }
    }

    private val scope =
        RollbackScope(setOf("default", "work"), library = true, chapters = true, history = true, categories = true)

    /**
     * A holds what the backup does, the show in the library and in category Old, its episode bookmarked and watched a
     * little; since then B watched on, added another show and moved the show to category New.
     */
    private suspend fun changedOnBSinceTheBackup(test: suspend (a: SyncingTestDevice, b: SyncingTestDevice) -> Unit) {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("a.db")).use { a ->
                SyncingTestDevice(directory.resolve("b.db")).use { b ->
                    a.sql(
                        "INSERT INTO source_identities(local_key, id_scheme, external_id) VALUES (-2, 'aniyomi', 777)",
                        """
                        INSERT INTO entries(_id, source, url, title, favorite, type)
                        VALUES (1, -2, '/show', 'Show', 1, 'anime')
                        """,
                        """
                        INSERT INTO chapters(_id, entry_id, url, name, chapter_number, bookmark)
                        VALUES (10, 1, '/show/1', 'Ep 1', 1, 1)
                        """,
                        INSERT_POSITION,
                        "INSERT INTO categories(_id, name, sort, flags) VALUES (5, 'Old', 1, 0)",
                        "INSERT INTO entries_categories(profile_id, entry_id, category_id) VALUES (1, 1, 5)",
                    )
                    a.join(server, account)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.join(server, account)
                    b.sync() shouldBe SyncOutcome.SYNCED
                    b.sql(
                        "UPDATE chapters SET read = 1",
                        "UPDATE entry_progress_state SET position = 900, locator_updated_at = 2000",
                        """
                        INSERT INTO history(entry_id, chapter_id, last_read, time_read)
                        SELECT entry_id, _id, 5000, 60 FROM chapters
                        """,
                        """
                        INSERT INTO entries(source, url, title, favorite, type)
                        SELECT local_key, '/other', 'Other', 1, 'anime' FROM source_identities WHERE external_id = 777
                        """,
                        "DELETE FROM entries_categories",
                        "DELETE FROM categories WHERE _id != 0",
                        "INSERT INTO categories(name, sort, flags) VALUES ('New', 1, 0)",
                        """
                        INSERT INTO entries_categories(profile_id, entry_id, category_id)
                        SELECT 1, E._id, C._id FROM entries E, categories C WHERE E.url = '/show' AND C.name = 'New'
                        """,
                    )
                    b.sync() shouldBe SyncOutcome.SYNCED
                    a.sync() shouldBe SyncOutcome.SYNCED
                    a.position() shouldBe "900"
                    test(a, b)
                }
            }
        }
    }

    /** Writes what the backup holds, as backup restore does. */
    private suspend fun SyncingTestDevice.writeBackup() = sql(
        "UPDATE entries SET favorite = 1 WHERE url = '/show'",
        "UPDATE chapters SET bookmark = 1",
        INSERT_POSITION,
        "INSERT INTO categories(name, sort, flags) VALUES ('Old', 1, 0)",
        """
        INSERT INTO entries_categories(profile_id, entry_id, category_id)
        SELECT 1, E._id, C._id FROM entries E, categories C WHERE E.url = '/show' AND C.name = 'Old'
        """,
    )

    private suspend fun SyncingTestDevice.position() =
        local.rows("SELECT position FROM entry_progress_state").singleOrNull()

    private companion object {
        const val INSERT_POSITION = """
            INSERT INTO entry_progress_state(entry_id, chapter_id, resource_key, locator_kind, position,
                locator_updated_at)
            SELECT entry_id, _id, url, 'time', 100, 1000 FROM chapters
        """
    }
}
