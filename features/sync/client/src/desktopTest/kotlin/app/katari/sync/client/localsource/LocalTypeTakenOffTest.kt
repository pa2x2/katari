package app.katari.sync.client.localsource

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.records.localtitle.LocalTitleId
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class LocalTypeTakenOffTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a type taken off the server stays off as its folders are still read, and is sent whole once on again`(): Unit =
        runBlocking {
            withLocalDevices(directory) { server, account, a, _ ->
                fun onServer() = server.localTitleChapters(account)
                a.folders.put(SHOW, "Episode 1.mkv", "episode")
                a.sql(*localShow("Episode 1.mkv"))
                a.syncLocalSource()
                a.titleChoices.sendType(EntryType.ANIME)
                a.sendLocalTitles()
                onServer() shouldBe listOf(1)

                a.titleChoices.takeTypeOff(EntryType.ANIME)
                a.folders.put(SHOW, "Episode 2.mkv", "added meanwhile")
                a.checks(TITLE)
                a.sync() shouldBe SyncOutcome.SYNCED
                onServer().shouldBeEmpty()

                a.titleChoices.sendType(EntryType.ANIME)
                a.sendLocalTitles()
                onServer() shouldBe listOf(2)
            }
        }

    private suspend fun SyncingTestDevice.checks(title: LocalTitleId) {
        val _ = titleCheck.check(title, deviceId(), onRecorded = {})
    }

    private companion object {
        val TITLE = LocalTitleId("anime", SHOW)
    }
}
