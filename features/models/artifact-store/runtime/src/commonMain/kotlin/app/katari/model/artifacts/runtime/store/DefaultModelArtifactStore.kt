package app.katari.model.artifacts.runtime.store

import app.katari.core.platform.network.ConnectionProblem
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.network.NetworkState
import app.katari.core.platform.network.connectionProblem
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.descriptor.ModelArtifactFile
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.api.state.InstalledModelArtifact
import app.katari.model.artifacts.api.state.ModelArtifactFailure
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.model.artifacts.api.state.StoredModelArtifact
import app.katari.model.artifacts.runtime.download.ModelArtifactFileDownloadResult
import app.katari.model.artifacts.runtime.download.ModelArtifactFileDownloader
import app.katari.model.artifacts.runtime.storage.ModelArtifactStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

internal class DefaultModelArtifactStore(
    private val storage: ModelArtifactStorage,
    private val downloader: ModelArtifactFileDownloader,
    private val network: NetworkConnectivity,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) : ModelArtifactStore {
    /** Download activity that disk state cannot express: progress and the last failure. */
    private val activity = MutableStateFlow<Map<RevisionKey, ModelArtifactState>>(emptyMap())
    private val storageVersion = MutableStateFlow(0L)
    private val jobs = ConcurrentHashMap<RevisionKey, Job>()

    override fun observe(descriptor: ModelArtifactDescriptor): Flow<ModelArtifactState> {
        val key = RevisionKey(descriptor)
        return combine(activity.map { it[key] }.distinctUntilChanged(), storageVersion) { transient, _ ->
            transient ?: storedState(descriptor)
        }
            .onStart { finishInterruptedInstall(descriptor) }
            .distinctUntilChanged()
            .flowOn(ioDispatcher)
    }

    override suspend fun installed(descriptor: ModelArtifactDescriptor): InstalledModelArtifact? =
        withContext(ioDispatcher) { storage.installed(descriptor) }

    override fun download(approval: ModelArtifactDownloadApproval) {
        val key = RevisionKey(approval.artifact)
        jobs.compute(key) { _, running ->
            running?.takeIf(Job::isActive) ?: run {
                // Before the call returns, so an observer never takes the failure of the attempt before for this one's
                publish(key, ModelArtifactState.Downloading(0, approval.artifact.sizeBytes))
                launchInstall(key, approval.artifact, approval.allowMeteredNetwork)
            }
        }
    }

    /**
     * An install the app was closed during, once every file was downloaded, needs neither the network nor a new
     * approval to finish, so it finishes as soon as anything looks at the artifact. A failure in this run of the app
     * stays until the user retries.
     */
    private fun finishInterruptedInstall(descriptor: ModelArtifactDescriptor) {
        val key = RevisionKey(descriptor)
        if (key in activity.value || storage.installed(descriptor) != null || !storage.downloaded(descriptor)) return
        jobs.compute(key) { _, running ->
            running?.takeIf(Job::isActive) ?: launchInstall(key, descriptor, allowMeteredNetwork = false)
        }
    }

    private fun launchInstall(
        key: RevisionKey,
        descriptor: ModelArtifactDescriptor,
        allowMeteredNetwork: Boolean,
    ): Job = scope.launch(ioDispatcher) {
        try {
            install(key, descriptor, allowMeteredNetwork)
        } finally {
            jobs.remove(key, coroutineContext[Job])
        }
    }

    override fun cancel(artifact: ModelArtifactDescriptor) {
        jobs[RevisionKey(artifact)]?.cancel()
    }

    override suspend fun delete(artifact: ModelArtifactId) {
        jobs.filterKeys { it.id == artifact }.values.forEach { it.cancelAndJoin() }
        withContext(ioDispatcher) { storage.delete(artifact) }
        activity.update { states -> states.filterKeys { it.id != artifact } }
        storageVersion.update { it + 1 }
    }

    override fun observeStored(): Flow<List<StoredModelArtifact>> =
        storageVersion.map { storage.stored() }.flowOn(ioDispatcher)

    private suspend fun install(key: RevisionKey, descriptor: ModelArtifactDescriptor, allowMeteredNetwork: Boolean) {
        if (storage.installed(descriptor) != null) {
            settle(key)
            return
        }
        try {
            storage.begin(descriptor)
            // Prepared files are written beside the downloads; they are taken to be no larger than the downloads.
            val preparedBytes = if (descriptor.preparation != null) descriptor.sizeBytes else 0L
            val requiredBytes = descriptor.sizeBytes - storage.storedBytes(descriptor) + preparedBytes
            val availableBytes = storage.usableBytes()
            if (requiredBytes > availableBytes) {
                fail(key, ModelArtifactFailure.InsufficientStorage(requiredBytes, availableBytes))
                return
            }

            var completedBytes = 0L
            descriptor.files.forEach { file ->
                val result = if (storage.downloaded(descriptor, file)) {
                    ModelArtifactFileDownloadResult.Completed
                } else {
                    downloadOverAllowedNetwork(key, descriptor, file, completedBytes, allowMeteredNetwork)
                }
                when (result) {
                    ModelArtifactFileDownloadResult.Completed -> completedBytes += file.sizeBytes
                    ModelArtifactFileDownloadResult.ChecksumMismatch ->
                        return fail(key, ModelArtifactFailure.ChecksumMismatch(file.name))
                    is ModelArtifactFileDownloadResult.NetworkFailed ->
                        return fail(key, ModelArtifactFailure.Network(result.message, connectionProblem(file, result)))
                    is ModelArtifactFileDownloadResult.StorageFailed ->
                        return fail(key, ModelArtifactFailure.Storage(result.message))
                }
            }
            if (descriptor.preparation != null) {
                publish(key, ModelArtifactState.Preparing)
                try {
                    storage.prepare(descriptor)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    return fail(key, ModelArtifactFailure.Preparation(error.message))
                }
            }
            storage.commit(descriptor)
            settle(key)
        } catch (error: CancellationException) {
            settle(key)
            throw error
        } catch (error: IOException) {
            fail(key, ModelArtifactFailure.Storage(error.message))
        } catch (error: IllegalStateException) {
            fail(key, ModelArtifactFailure.Storage(error.message))
        }
    }

    /**
     * Downloads [file] while the device is on a network [allowMeteredNetwork] permits, and waits while it isn't. A
     * transfer that fails because the device left the network waits the same way and goes on from what it stored.
     */
    private suspend fun downloadOverAllowedNetwork(
        key: RevisionKey,
        descriptor: ModelArtifactDescriptor,
        file: ModelArtifactFile,
        completedBytes: Long,
        allowMeteredNetwork: Boolean,
    ): ModelArtifactFileDownloadResult {
        var fileBytes = 0L
        while (true) {
            if (!allows(network.state().first(), allowMeteredNetwork)) {
                publish(key, ModelArtifactState.WaitingForNetwork(unmeteredOnly = !allowMeteredNetwork))
                network.state().first { allows(it, allowMeteredNetwork) }
                publish(key, ModelArtifactState.Downloading(completedBytes + fileBytes, descriptor.sizeBytes))
            }
            val result = downloader.download(file, storage.target(descriptor, file)) { downloaded ->
                fileBytes = downloaded
                publish(key, ModelArtifactState.Downloading(completedBytes + downloaded, descriptor.sizeBytes))
            }
            val networkLeft = result is ModelArtifactFileDownloadResult.NetworkFailed &&
                !allows(network.state().first(), allowMeteredNetwork)
            if (!networkLeft) return result
        }
    }

    private fun connectionProblem(
        file: ModelArtifactFile,
        failure: ModelArtifactFileDownloadResult.NetworkFailed,
    ): ConnectionProblem? =
        failure.error?.let { network.connectionProblem(it, requestedHost = file.url.toHttpUrlOrNull()?.host) }

    // Being on a network is enough to try: some that reach the internet never pass the system's check for it.
    private fun allows(state: NetworkState, allowMeteredNetwork: Boolean): Boolean =
        state.hasNetwork && (allowMeteredNetwork || !state.isMetered)

    private fun publish(key: RevisionKey, state: ModelArtifactState) {
        activity.update { it + (key to state) }
    }

    private fun fail(key: RevisionKey, failure: ModelArtifactFailure) {
        publish(key, ModelArtifactState.Failed(failure))
        storageVersion.update { it + 1 }
    }

    /** Clears transient activity so observers fall back to what storage now holds. */
    private fun settle(key: RevisionKey) {
        activity.update { it - key }
        storageVersion.update { it + 1 }
    }

    private fun storedState(descriptor: ModelArtifactDescriptor): ModelArtifactState =
        storage.installed(descriptor)?.let(ModelArtifactState::Installed) ?: ModelArtifactState.NotInstalled

    private data class RevisionKey(
        val id: ModelArtifactId,
        val revision: String,
    ) {
        constructor(descriptor: ModelArtifactDescriptor) : this(descriptor.id, descriptor.revision)
    }
}
