package app.katari.sync.client.kind.addedsubtitle

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.file.local.FileOwner
import app.katari.sync.client.run.SyncOutcome
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class AddedSubtitleTest {

    @TempDir
    lateinit var directory: File

    // The app writes the subtitle's file only after its row, so the record first goes out without it and the file
    // follows as an edit of it; the other device needs both to show the subtitle.
    @Test
    fun `an added subtitle reaches the other device with its file, and removing it removes it everywhere`(): Unit =
        runBlocking {
            TestSyncServer(directory).use { server ->
                val account = server.account("reader")
                SyncingTestDevice(directory.resolve("a.db")).use { a ->
                    SyncingTestDevice(directory.resolve("b.db")).use { b ->
                        a.local.sql(
                            """
                            INSERT INTO source_identities(local_key, id_scheme, external_id)
                            VALUES (-2, 'aniyomi', 777)
                            """,
                            """
                            INSERT INTO entries(_id, source, url, title, favorite, type)
                            VALUES (1, -2, '/show', 'Show', 1, 'anime')
                            """,
                            "INSERT INTO chapters(_id, entry_id, url, name) VALUES (10, 1, '/show/1', 'Episode 1')",
                        )
                        a.join(server, account)
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.join(server, account)
                        b.sync() shouldBe SyncOutcome.SYNCED

                        val subtitle = "1\n00:00:01,000 --> 00:00:02,000\nHello\n".toByteArray()
                        a.local.sql(
                            """
                            INSERT INTO episode_added_subtitles(
                                _id, chapter_id, service, service_file_id, release, language, format, added_at
                            )
                            VALUES (5, 10, 'opensubtitles', '123', 'Show.S01E01.WEB', 'en', 'srt', 1000)
                            """,
                        )
                        a.sync() shouldBe SyncOutcome.SYNCED
                        val source = File(directory, "downloaded.srt").apply { writeBytes(subtitle) }
                        a.local.files.put(FileOwner.AddedSubtitle(5), source)
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.sync() shouldBe SyncOutcome.SYNCED
                        val arrived = b.subtitleIds().single()
                        b.local.files.file(FileOwner.AddedSubtitle(arrived))?.readBytes() shouldBe subtitle

                        b.local.sql("DELETE FROM episode_added_subtitles")
                        b.local.files.remove(FileOwner.AddedSubtitle(arrived))
                        b.sync() shouldBe SyncOutcome.SYNCED
                        a.sync() shouldBe SyncOutcome.SYNCED
                        a.subtitleIds().shouldBeEmpty()
                        a.local.files.file(FileOwner.AddedSubtitle(5)).shouldBeNull()

                        server.removeUnreferencedFilesAfterGrace()
                        server.storedFiles() shouldBe emptyList()
                    }
                }
            }
        }

    private suspend fun SyncingTestDevice.subtitleIds(): List<Long> =
        local.database.episode_added_subtitlesQueries.ids().awaitAsList()
}
