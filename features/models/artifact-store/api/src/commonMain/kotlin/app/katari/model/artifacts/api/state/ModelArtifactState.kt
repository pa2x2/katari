package app.katari.model.artifacts.api.state

import app.katari.core.platform.network.ConnectionProblem
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import java.io.File

sealed interface ModelArtifactState {
    data object NotInstalled : ModelArtifactState

    /** An install the store is working on, which needs no approval or retry from the user. */
    sealed interface InProgress : ModelArtifactState

    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : InProgress {
        init {
            require(downloadedBytes in 0..totalBytes)
        }
    }

    /**
     * The download waits for a network its approval allows, and goes on by itself once there is one: one that reaches
     * the internet and, when [unmeteredOnly], one the system doesn't call metered.
     */
    data class WaitingForNetwork(
        val unmeteredOnly: Boolean,
    ) : InProgress

    /** The downloads are complete and the store is writing the descriptor's prepared files from them. */
    data object Preparing : InProgress

    data class Installed(
        val artifact: InstalledModelArtifact,
    ) : ModelArtifactState

    data class Failed(
        val failure: ModelArtifactFailure,
    ) : ModelArtifactState
}

sealed interface ModelArtifactFailure {
    data class InsufficientStorage(
        val requiredBytes: Long,
        val availableBytes: Long,
    ) : ModelArtifactFailure

    data class ChecksumMismatch(
        val fileName: String,
    ) : ModelArtifactFailure

    /** @property connection why the site gave no answer; null when it did and [message] says what went wrong. */
    data class Network(
        val message: String?,
        val connection: ConnectionProblem?,
    ) : ModelArtifactFailure

    data class Storage(
        val message: String?,
    ) : ModelArtifactFailure

    /** The downloads could not be turned into the prepared files; they stay, so a retry doesn't download again. */
    data class Preparation(
        val message: String?,
    ) : ModelArtifactFailure
}

/** A verified, completely installed artifact revision: its downloads, or its prepared files when it has a preparation. */
data class InstalledModelArtifact(
    val descriptor: ModelArtifactDescriptor,
    private val directory: File,
) {
    fun file(name: String): File {
        val names = descriptor.preparation?.outputs ?: descriptor.files.map { it.name }
        require(name in names) {
            "Model artifact ${descriptor.id.value} has no file '$name'"
        }
        return File(directory, name)
    }
}

/** Storage occupied by one artifact revision, complete or partial. */
data class StoredModelArtifact(
    val descriptor: ModelArtifactDescriptor,
    val storedBytes: Long,
    val complete: Boolean,
)
