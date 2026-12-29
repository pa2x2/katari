package app.katari.sync.client.server

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.connection.AccountServer
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.showRows
import app.katari.sync.protocol.error.SyncError
import app.katari.sync.protocol.error.SyncErrorCode
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.http.SyncHttp
import app.katari.sync.protocol.version.ProtocolVersionRange
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class OlderServerTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `an app newer than its server syncs all but what the server can't take`(): Unit = runBlocking {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            val http = OkHttpClient.Builder().addInterceptor(OlderServer).build()
            SyncingTestDevice(directory.resolve("a.db"), http).use { a ->
                a.sql(*showRows("/one"))
                a.local.setCustomCover("/one", "cover".toByteArray())
                a.join(server, account)

                a.sync() shouldBe SyncOutcome.SYNCED
                a.connection.state().stopped shouldBe null
                a.local.pending.count() shouldBe 0
                server.storedFiles() shouldHaveSize 1

                val client = checkNotNull(AccountServer(a.connection, a.clients).client())
                client.takes(FileCategory.COVER) shouldBe true
                client.takes(FileCategory.LOCAL_TITLE) shouldBe false
            }
        }
    }

    /** Answers as a server does that speaks no version newer than [NEWEST], which took files only whole. */
    private object OlderServer : Interceptor {
        const val NEWEST = 5

        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val version = request.header(SyncHttp.PROTOCOL_VERSION_HEADER)?.toInt()
            val answer = Response.Builder().request(request).protocol(Protocol.HTTP_1_1).message("")
            return when {
                version != null && version > NEWEST -> {
                    val error = SyncError(
                        SyncErrorCode.PROTOCOL_VERSION_UNSUPPORTED,
                        supportedVersions = ProtocolVersionRange(oldest = 1, newest = NEWEST),
                    )
                    answer.code(426).body(
                        ProtoBuf.encodeToByteArray(error).toResponseBody(SyncHttp.CONTENT_TYPE.toMediaType()),
                    ).build()
                }
                request.url.encodedPath.endsWith("/parts") -> answer.code(404).body("".toResponseBody()).build()
                else -> chain.proceed(request)
            }
        }
    }
}
