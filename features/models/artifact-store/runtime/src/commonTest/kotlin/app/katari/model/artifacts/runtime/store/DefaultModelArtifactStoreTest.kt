package app.katari.model.artifacts.runtime.store

import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.network.NetworkState
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.api.preparation.ModelArtifactPreparer
import app.katari.model.artifacts.api.state.ModelArtifactFailure
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.model.artifacts.runtime.ConcatenatingPreparer
import app.katari.model.artifacts.runtime.artifactDescriptor
import app.katari.model.artifacts.runtime.artifactFile
import app.katari.model.artifacts.runtime.artifactHttpClient
import app.katari.model.artifacts.runtime.download.ModelArtifactFileDownloader
import app.katari.model.artifacts.runtime.storage.ModelArtifactStorage
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okio.Buffer
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultModelArtifactStoreTest {

    @TempDir
    lateinit var root: File

    private val descriptor = artifactDescriptor(artifactFile("encoder.bin", "encoder".toByteArray()))

    @Test
    fun `a download approved without a network it may use waits for one and then completes`() = runTest {
        MockWebServer().apply { start() }.use { server ->
            server.enqueue(MockResponse.Builder().body(Buffer().write("encoder".toByteArray())).build())
            val network = FakeNetwork(OFFLINE)
            val store = store(server, network)

            store.download(ModelArtifactDownloadApproval(descriptor, allowMeteredNetwork = false))
            store.observe(descriptor).first { it is ModelArtifactState.WaitingForNetwork } shouldBe
                ModelArtifactState.WaitingForNetwork(unmeteredOnly = true)
            network.state.value = OFFLINE.copy(hasNetwork = true, isOnline = true)
            runCurrent()
            server.requestCount shouldBe 0

            network.state.value = OFFLINE.copy(hasNetwork = true, isOnline = true, isMetered = false)
            store.observe(descriptor).first { it is ModelArtifactState.Installed }
            server.requestCount shouldBe 1
        }
    }

    @Test
    fun `retrying a failed preparation reuses the downloads`() = runTest {
        MockWebServer().apply { start() }.use { server ->
            val content = "encoder".toByteArray()
            server.enqueue(MockResponse.Builder().body(Buffer().write(content)).build())
            val preparer = ConcatenatingPreparer(listOf("encoder.bin"), failures = 1)
            val prepared = artifactDescriptor(artifactFile("encoder.bin", content), preparation = preparer.preparation)
            val store = store(server, preparers = setOf(preparer))
            val approval = ModelArtifactDownloadApproval(prepared, allowMeteredNetwork = false)

            store.download(approval)
            store.observe(prepared).first { it is ModelArtifactState.Failed } shouldBe
                ModelArtifactState.Failed(ModelArtifactFailure.Preparation("Unsupported model"))

            store.download(approval)
            val installed = store.observe(prepared).first { it is ModelArtifactState.Installed }
            (installed as ModelArtifactState.Installed).artifact.file("prepared.bin").readBytes() shouldBe content
            server.requestCount shouldBe 1
        }
    }

    @Test
    fun `an install the app was closed during finishes from its downloads when next observed`() = runTest {
        MockWebServer().apply { start() }.use { server ->
            val content = "encoder".toByteArray()
            server.enqueue(MockResponse.Builder().body(Buffer().write(content)).build())
            val preparer = ConcatenatingPreparer(listOf("encoder.bin"), failures = 1)
            val prepared = artifactDescriptor(artifactFile("encoder.bin", content), preparation = preparer.preparation)
            store(server, preparers = setOf(preparer)).run {
                download(ModelArtifactDownloadApproval(prepared, allowMeteredNetwork = false))
                observe(prepared).first { it is ModelArtifactState.Failed }
            }

            val nextRun = store(server, FakeNetwork(OFFLINE), preparers = setOf(preparer))

            val installed = nextRun.observe(prepared).first { it is ModelArtifactState.Installed }
            (installed as ModelArtifactState.Installed).artifact.file("prepared.bin").readBytes() shouldBe content
            server.requestCount shouldBe 1
        }
    }

    private fun TestScope.store(
        server: MockWebServer,
        network: NetworkConnectivity = FakeNetwork(OFFLINE.copy(hasNetwork = true, isOnline = true, isMetered = false)),
        preparers: Set<ModelArtifactPreparer> = emptySet(),
    ): DefaultModelArtifactStore {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return DefaultModelArtifactStore(
            storage = ModelArtifactStorage(preparers) { root },
            downloader = ModelArtifactFileDownloader { server.artifactHttpClient() },
            network = network,
            scope = backgroundScope,
            ioDispatcher = dispatcher,
        )
    }

    private class FakeNetwork(initial: NetworkState) : NetworkConnectivity {
        val state = MutableStateFlow(initial)

        override fun state() = state

        override fun switches() = emptyFlow<Unit>()

        override fun current() = state.value

        override val tellsWifiApart = true
    }

    private companion object {
        // As Android reports no network: it calls a missing network metered.
        val OFFLINE = NetworkState(hasNetwork = false, isOnline = false, isMetered = true, countsAsWifi = false)
    }
}
