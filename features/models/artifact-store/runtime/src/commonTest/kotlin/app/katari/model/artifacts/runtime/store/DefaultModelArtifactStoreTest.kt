package app.katari.model.artifacts.runtime.store

import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.api.preparation.ModelArtifactPreparer
import app.katari.model.artifacts.api.state.ModelArtifactFailure
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.model.artifacts.runtime.ConcatenatingPreparer
import app.katari.model.artifacts.runtime.artifactDescriptor
import app.katari.model.artifacts.runtime.artifactFile
import app.katari.model.artifacts.runtime.artifactHttpClient
import app.katari.model.artifacts.runtime.download.ModelArtifactFileDownloader
import app.katari.model.artifacts.runtime.network.ModelArtifactNetworkPolicy
import app.katari.model.artifacts.runtime.storage.ModelArtifactStorage
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okio.Buffer
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DefaultModelArtifactStoreTest {

    @TempDir
    lateinit var root: File

    private val descriptor = artifactDescriptor(artifactFile("encoder.bin", "encoder".toByteArray()))

    @Test
    fun `metered networks are not used unless the approval allows them`() = runTest {
        MockWebServer().apply { start() }.use { server ->
            val store = store(server, metered = true)

            store.download(ModelArtifactDownloadApproval(descriptor, allowMeteredNetwork = false))

            store.observe(descriptor).first { it is ModelArtifactState.Failed } shouldBe
                ModelArtifactState.Failed(ModelArtifactFailure.MeteredNetwork)
            server.requestCount shouldBe 0
        }
    }

    @Test
    fun `retrying a failed preparation reuses the downloads`() = runTest {
        MockWebServer().apply { start() }.use { server ->
            val content = "encoder".toByteArray()
            server.enqueue(MockResponse.Builder().body(Buffer().write(content)).build())
            val preparer = ConcatenatingPreparer(listOf("encoder.bin"), failures = 1)
            val prepared = artifactDescriptor(artifactFile("encoder.bin", content), preparation = preparer.preparation)
            val store = store(server, metered = false, preparers = setOf(preparer))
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

    private fun TestScope.store(
        server: MockWebServer,
        metered: Boolean,
        preparers: Set<ModelArtifactPreparer> = emptySet(),
    ): DefaultModelArtifactStore {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return DefaultModelArtifactStore(
            storage = ModelArtifactStorage(preparers) { root },
            downloader = ModelArtifactFileDownloader { server.artifactHttpClient() },
            networkPolicy = ModelArtifactNetworkPolicy { metered },
            scope = backgroundScope,
            ioDispatcher = dispatcher,
        )
    }
}
