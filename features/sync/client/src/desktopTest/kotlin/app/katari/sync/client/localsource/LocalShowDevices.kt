package app.katari.sync.client.localsource

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.run.SyncOutcome
import io.kotest.matchers.shouldBe
import java.io.File

/** The folder and the name of the only title of the local source these devices have. */
internal const val SHOW = "Show"

/** Runs [test] with two devices of one account, which sync but leave the local source out until each is told to. */
internal suspend fun withLocalDevices(
    directory: File,
    test: suspend (TestSyncServer, accountId: Long, a: SyncingTestDevice, b: SyncingTestDevice) -> Unit,
) {
    TestSyncServer(directory).use { server ->
        val account = server.account("reader")
        SyncingTestDevice(directory.resolve("a.db")).use { a ->
            SyncingTestDevice(directory.resolve("b.db")).use { b ->
                a.join(server, account)
                a.sync() shouldBe SyncOutcome.SYNCED
                b.join(server, account)
                b.sync() shouldBe SyncOutcome.SYNCED
                test(server, account, a, b)
            }
        }
    }
}

internal suspend fun SyncingTestDevice.syncLocalSource() = choiceChanges.syncData(DataGroup.LOCAL_SOURCE, on = true)

/** [SHOW] in the library, with [episodes] as its folder lists them. */
internal fun localShow(vararg episodes: String): Array<String> = arrayOf(
    "INSERT INTO entries(source, url, title, favorite, type) VALUES (0, '$SHOW', '$SHOW', 1, 'anime')",
    *episodes.map { episode ->
        "INSERT INTO chapters(entry_id, url, name) SELECT _id, '$SHOW/$episode', '$episode' FROM entries"
    }.toTypedArray(),
)
