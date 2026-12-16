package app.katari.model.artifacts.api

import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.api.state.InstalledModelArtifact
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.model.artifacts.api.state.StoredModelArtifact
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Application-wide owner of downloadable model artifacts.
 *
 * Consumers describe the artifacts they need; the store never downloads anything without a
 * [ModelArtifactDownloadApproval] that a host created from an explicit user decision.
 */
interface ModelArtifactStore {
    /** Observes the installation state of exactly this artifact revision. */
    fun observe(descriptor: ModelArtifactDescriptor): Flow<ModelArtifactState>

    /** Returns the verified installation of exactly this artifact revision, or `null` when it is not installed. */
    suspend fun installed(descriptor: ModelArtifactDescriptor): InstalledModelArtifact?

    /**
     * Starts or resumes an approved download. Progress and completion are published through [observe].
     * The download continues when the requesting surface goes away and can be stopped with [cancel].
     */
    fun download(approval: ModelArtifactDownloadApproval)

    fun cancel(artifact: ModelArtifactDescriptor)

    /** Removes every stored revision of [artifact], including partial downloads. */
    suspend fun delete(artifact: ModelArtifactId)

    /** Every artifact revision that currently occupies storage, for storage management surfaces. */
    fun observeStored(): Flow<List<StoredModelArtifact>>
}

/** The states of [models] together, which change when any one of theirs does. */
fun ModelArtifactStore.observe(
    models: List<ModelArtifactDescriptor>,
): Flow<Map<ModelArtifactDescriptor, ModelArtifactState>> =
    if (models.isEmpty()) {
        flowOf(emptyMap())
    } else {
        combine(models.map { model -> observe(model).map { model to it } }) { it.toMap() }
    }
