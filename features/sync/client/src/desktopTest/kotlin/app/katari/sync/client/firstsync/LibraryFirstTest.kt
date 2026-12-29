package app.katari.sync.client.firstsync

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.rows
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.showRows
import app.katari.sync.protocol.http.SyncHttp
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException

class LibraryFirstTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a first download cut off after its first page has every title and its categories`(): Unit = runBlocking {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("a.db")).use { a ->
                a.sql(*showRows("/one", episodes = 5, read = 5), *showRows("/two", episodes = 5, read = 5))
                a.join(server, account)
                a.sync() shouldBe SyncOutcome.SYNCED
                // Categorized last, so in the order of changes they come after every episode
                a.sql(
                    "INSERT INTO categories(name, sort, flags, profile_id) VALUES ('Weekly', 1, 0, 1)",
                    """
                    INSERT INTO entries_categories(profile_id, entry_id, category_id)
                    SELECT 1, entries._id, categories._id FROM entries, categories WHERE categories.name = 'Weekly'
                    """,
                )
                a.sync() shouldBe SyncOutcome.SYNCED
            }

            val oneAnswer = FailingPulls(answered = 1)
            SyncingTestDevice(directory.resolve("b.db"), oneAnswer.client).use { b ->
                b.join(server, account)
                b.sync() shouldBe SyncOutcome.UNREACHABLE

                b.local.rows(
                    """
                    SELECT entries.url || ' ' || categories.name FROM entries_categories
                    JOIN entries ON entries._id = entry_id JOIN categories ON categories._id = category_id
                    ORDER BY entries.url
                    """,
                ) shouldBe listOf("/one Weekly", "/two Weekly")

                oneAnswer.failing = false
                b.sync() shouldBe SyncOutcome.SYNCED
                b.local.rows("SELECT count(*) FROM chapters WHERE read = 1") shouldBe listOf("10")
            }
        }
    }

    /** Lets [answered] pulls through and drops those after them, as a connection lost midway. */
    private class FailingPulls(private var answered: Int) : Interceptor {
        @Volatile
        var failing = true

        val client: OkHttpClient = OkHttpClient.Builder().addInterceptor(this).build()

        @Synchronized
        private fun drops(): Boolean = failing && answered-- <= 0

        override fun intercept(chain: Interceptor.Chain): Response {
            if (chain.request().url.encodedPath.endsWith(SyncHttp.PULL) && drops()) throw IOException("Connection lost")
            return chain.proceed(chain.request())
        }
    }
}
