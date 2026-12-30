package app.katari.sync.client.part

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.kind.merge.MergeRepair
import app.katari.sync.client.kind.profile.ProfileKind
import app.katari.sync.client.question.Question
import app.katari.sync.client.rows
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.showRows
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class ProfileChoiceTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a profile switched off stays here with its merges, and merges what both sides changed once on again`(): Unit =
        withWorkProfile { a, b ->
            val library = b.library()
            b.choiceChanges.syncProfile("work", on = false)
            b.library() shouldBe library
            b.merges() shouldBe listOf("/one: /one /two")

            b.read("/one/2")
            b.merge("/three", "/three", "/four")
            a.read("/two/2")
            a.unmerge("/one")
            a.sync() shouldBe SyncOutcome.SYNCED
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            a.readChapters() shouldBe listOf("/two/2")
            a.merges() shouldBe emptyList()
            b.readChapters() shouldBe listOf("/one/2")
            b.merges() shouldBe listOf("/one: /one /two", "/three: /three /four")

            b.choiceChanges.syncProfile("work", on = true)
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            b.readChapters() shouldBe listOf("/one/2", "/two/2")
            b.merges() shouldBe listOf("/three: /three /four")
            a.library() shouldBe b.library()
            a.merges() shouldBe b.merges()
        }

    @Test
    fun `a profile taken off this device stays in the account, and comes back whole though cut off on the way`(): Unit =
        withWorkProfile { a, b ->
            val library = a.library()
            b.choiceChanges.syncProfile("work", on = false)
            b.read("/one/2")
            b.local.setCustomCover("/one", "only here".toByteArray())
            b.choiceChanges.removeProfileHere("work")
            b.local.rows("SELECT uuid FROM profiles") shouldBe listOf("default")
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            a.library() shouldBe library
            a.merges() shouldBe listOf("/one: /one /two")

            // Closed right after the choice was saved, before any record followed it
            b.preferences.profilesArriving.set(setOf("work"))
            b.preferences.profilesOff.set(emptySet())
            a.read("/two/2")
            a.sync() shouldBe SyncOutcome.SYNCED
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            b.readChapters() shouldBe listOf("/one/2", "/two/2")
            b.library() shouldBe a.library()
            b.merges() shouldBe listOf("/one: /one /two")
            listOf(a, b).forEach { it.local.customCover("/one")?.decodeToString() shouldBe "only here" }
        }

    @Test
    fun `a profile restored after it was taken off this device is deleted everywhere once deleted`(): Unit =
        withWorkProfile { a, b ->
            b.choiceChanges.removeProfileHere("work")
            val _ = b.restoreStamping.restoreOnThisDevice(backupCreatedAt = 0, bringBackRemoved = false) {
                b.sql("INSERT INTO profiles(uuid, name, color_seed, position) VALUES ('work', 'Work', 1, 1)")
            }
            b.choiceChanges.syncProfile("work", on = true)
            b.sync() shouldBe SyncOutcome.SYNCED
            b.sql("DELETE FROM merged_entries", "DELETE FROM profiles WHERE uuid = 'work'")
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            a.local.rows("SELECT uuid FROM profiles") shouldBe listOf("default")
        }

    @Test
    fun `a profile back on this device takes in what changed meanwhile, and its categories once they sync again`():
        Unit = withWorkProfile { a, b ->
        a.sql("INSERT INTO categories(profile_id, name, sort, flags) VALUES (2, 'Later', 1, 0)")
        a.sync() shouldBe SyncOutcome.SYNCED
        b.sync() shouldBe SyncOutcome.SYNCED
        b.choiceChanges.syncData(DataGroup.CATEGORIES, on = false)
        b.choiceChanges.removeProfileHere("work")
        // The chapter comes first, and brings its title back before the title's own change is taken in
        a.read("/three/1")
        a.sync() shouldBe SyncOutcome.SYNCED
        b.sync() shouldBe SyncOutcome.SYNCED
        a.sql("UPDATE entries SET favorite = 0 WHERE url = '/three'")
        a.sync() shouldBe SyncOutcome.SYNCED
        b.sync() shouldBe SyncOutcome.SYNCED

        b.choiceChanges.syncProfile("work", on = true)
        b.local.rows("SELECT favorite FROM entries WHERE url = '/three'") shouldBe listOf("0")
        b.choiceChanges.syncData(DataGroup.CATEGORIES, on = true)
        b.local.rows("SELECT name FROM categories WHERE profile_id != 1 AND _id != 0") shouldBe listOf("Later")
        b.library() shouldBe a.library()
    }

    @Test
    fun `a profile switched on during a sync comes back whole, though the sync brings some of it first`(): Unit =
        withWorkProfile { a, b ->
            b.choiceChanges.removeProfileHere("work")
            b.profileArrivals.bring("work") {
                b.preferences.profilesOff.set(emptySet())
                runBlocking { b.local.writing.write { it.reapply(ProfileKind.key("work")) } }
            }
            b.library() shouldBe a.library()
            b.merges() shouldBe listOf("/one: /one /two")
        }

    @Test
    fun `an update brings back what an earlier version lost as a profile was switched off and on`(): Unit =
        withWorkProfile { a, b ->
            // As that version left it: gone from here, then on again with nothing taken in but what changed since
            b.choiceChanges.removeProfileHere("work")
            b.sync() shouldBe SyncOutcome.SYNCED
            b.preferences.profilesOff.set(emptySet())
            a.read("/two/2")
            a.sync() shouldBe SyncOutcome.SYNCED
            b.sync() shouldBe SyncOutcome.SYNCED
            b.local.rows("SELECT url FROM entries WHERE profile_id != 1") shouldBe listOf("/two")

            MergeRepair(b.local.handler, b.local.writing).repair()
            b.profileArrivals.noteIncomplete()
            b.sync() shouldBe SyncOutcome.SYNCED
            b.library() shouldBe a.library()
            b.merges() shouldBe listOf("/one: /one /two")
        }

    @Test
    fun `a profile deleted elsewhere while off here is asked about once switched on, and stays until then`(): Unit =
        withWorkProfile { a, b ->
            val library = b.library()
            b.choiceChanges.syncProfile("work", on = false)
            a.sql("DELETE FROM merged_entries", "DELETE FROM profiles WHERE uuid = 'work'")
            a.sync() shouldBe SyncOutcome.SYNCED
            b.sync() shouldBe SyncOutcome.SYNCED
            // Not the account's any more, so taking it off this device would delete it
            b.choiceChanges.removeProfileHere("work")
            b.library() shouldBe library

            b.choiceChanges.syncProfile("work", on = true)
            b.sync() shouldBe SyncOutcome.SYNCED
            b.library() shouldBe library
            a.sync() shouldBe SyncOutcome.SYNCED
            a.library() shouldBe library
            a.local.questions.open().first().single().shouldBeInstanceOf<Question.ProfileDeletion>()
        }

    @Test
    fun `a profile made on another device waits for the person's answer, and comes here whole once added`(): Unit =
        runBlocking {
            TestSyncServer(directory).use { server ->
                val account = server.account("reader")
                SyncingTestDevice(directory.resolve("a.db")).use { a ->
                    SyncingTestDevice(directory.resolve("b.db")).use { b ->
                        a.join(server, account)
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.join(server, account)
                        b.sync() shouldBe SyncOutcome.SYNCED
                        b.preferences.askBeforeNewProfiles.set(true)

                        a.addWorkProfile("/work")
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.sync() shouldBe SyncOutcome.SYNCED
                        b.preferences.profilesAsking.get() shouldBe setOf("work")
                        b.local.rows("SELECT uuid FROM profiles") shouldBe listOf("default")

                        b.choiceChanges.syncProfile("work", on = true)
                        b.preferences.profilesAsking.get() shouldBe emptySet()
                        b.library() shouldBe a.library()
                    }
                }
            }
        }

    @Test
    fun `a profile kept here stays off a server that started over, and joins it whole once on again`(): Unit =
        runBlocking {
            TestSyncServer(directory).use { server ->
                SyncingTestDevice(directory.resolve("a.db")).use { a ->
                    SyncingTestDevice(directory.resolve("b.db")).use { b ->
                        a.addWorkProfile("/one", "/two")
                        a.join(server, server.account("reader"))
                        a.sync() shouldBe SyncOutcome.SYNCED
                        a.choiceChanges.syncProfile("work", on = false)
                        a.read("/one/2")
                        a.local.setCustomCover("/one", COVER)

                        server.replaceWithEmpty()
                        a.sync() shouldBe SyncOutcome.IDLE
                        val account = server.account("reader")
                        a.join(server, account)
                        a.sync() shouldBe SyncOutcome.SYNCED
                        a.preferences.profilesOff.get() shouldBe setOf("work")
                        server.storedFiles() shouldBe emptyList()
                        b.join(server, account)
                        b.sync() shouldBe SyncOutcome.SYNCED
                        b.local.rows("SELECT uuid FROM profiles") shouldBe listOf("default")

                        a.choiceChanges.syncProfile("work", on = true)
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.sync() shouldBe SyncOutcome.SYNCED
                        b.library() shouldBe a.library()
                        b.readChapters() shouldBe listOf("/one/2")
                        b.local.customCover("/one") shouldBe COVER
                    }
                }
            }
        }

    /** Devices A and B, both with a second profile of four titles, the first two of them merged. */
    private fun withWorkProfile(test: suspend (SyncingTestDevice, SyncingTestDevice) -> Unit) = runBlocking {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("a.db")).use { a ->
                SyncingTestDevice(directory.resolve("b.db")).use { b ->
                    a.addWorkProfile("/one", "/two", "/three", "/four")
                    a.merge("/one", "/one", "/two")
                    a.join(server, account)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.join(server, account)
                    b.sync() shouldBe SyncOutcome.SYNCED
                    b.library() shouldBe a.library()
                    b.merges() shouldBe listOf("/one: /one /two")
                    test(a, b)
                }
            }
        }
    }

    private suspend fun SyncingTestDevice.addWorkProfile(vararg titles: String) = sql(
        "INSERT INTO profiles(_id, uuid, name, color_seed, position) VALUES (2, 'work', 'Work', 1, 1)",
        *titles.flatMap { showRows(it, episodes = 2, profileId = 2).toList() }.toTypedArray(),
    )

    private suspend fun SyncingTestDevice.read(chapter: String) =
        sql("UPDATE chapters SET read = 1 WHERE url = '$chapter'")

    private suspend fun SyncingTestDevice.readChapters() =
        local.rows("SELECT url FROM chapters WHERE read = 1 ORDER BY url")

    private suspend fun SyncingTestDevice.merge(main: String, vararg titles: String) = titles
        .forEachIndexed { position, url ->
            sql(
                """
                INSERT INTO merged_entries(profile_id, target_entry_id, entry_id, position)
                SELECT profile_id, (SELECT _id FROM entries WHERE url = '$main'), _id, $position
                FROM entries WHERE url = '$url'
                """,
            )
        }

    private suspend fun SyncingTestDevice.unmerge(main: String) =
        sql("DELETE FROM merged_entries WHERE target_entry_id = (SELECT _id FROM entries WHERE url = '$main')")

    private suspend fun SyncingTestDevice.merges(): List<String> = local.rows(
        """
        SELECT T.url || ': ' || group_concat(E.url, ' ' ORDER BY M.position)
        FROM merged_entries M JOIN entries E ON E._id = M.entry_id JOIN entries T ON T._id = M.target_entry_id
        GROUP BY M.target_entry_id ORDER BY T.url
        """,
    )

    private companion object {
        val COVER = byteArrayOf(1, 2, 3)
    }
}
