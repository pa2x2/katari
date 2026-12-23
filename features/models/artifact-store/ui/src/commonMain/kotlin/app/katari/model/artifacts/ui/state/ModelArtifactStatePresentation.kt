package app.katari.model.artifacts.ui.state

import androidx.compose.runtime.Composable
import app.katari.core.platform.currentPlatformContext
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.state.ModelArtifactFailure
import app.katari.model.artifacts.api.state.ModelArtifactState
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.connectionProblemMessage
import tachiyomi.presentation.core.i18n.stringResource

/** One-line description of where [descriptor] stands, including its size. */
@Composable
fun modelArtifactStateLabel(descriptor: ModelArtifactDescriptor, state: ModelArtifactState): String = when (state) {
    ModelArtifactState.NotInstalled -> stringResource(
        MR.strings.model_artifacts_state_not_installed,
        formatModelArtifactSize(descriptor.sizeBytes),
    )
    is ModelArtifactState.Downloading -> stringResource(
        MR.strings.downloading_amount_of_total,
        formatModelArtifactSize(state.downloadedBytes),
        formatModelArtifactSize(state.totalBytes),
    )
    is ModelArtifactState.WaitingForNetwork -> stringResource(
        if (state.unmeteredOnly) {
            MR.strings.model_artifacts_state_waiting_unmetered
        } else {
            MR.strings.model_artifacts_state_waiting_network
        },
    )
    ModelArtifactState.Preparing -> stringResource(MR.strings.model_artifacts_state_preparing)
    is ModelArtifactState.Installed -> stringResource(
        MR.strings.model_artifacts_state_installed,
        formatModelArtifactSize(descriptor.sizeBytes),
    )
    is ModelArtifactState.Failed -> modelArtifactFailureLabel(state.failure)
}

@Composable
fun modelArtifactFailureLabel(failure: ModelArtifactFailure): String = when (failure) {
    is ModelArtifactFailure.InsufficientStorage -> stringResource(
        MR.strings.model_artifacts_failure_storage_space,
        formatModelArtifactSize(failure.requiredBytes),
        formatModelArtifactSize(failure.availableBytes),
    )
    is ModelArtifactFailure.ChecksumMismatch -> stringResource(MR.strings.model_artifacts_failure_checksum)
    is ModelArtifactFailure.Network -> stringResource(
        MR.strings.model_artifacts_failure_network,
        failure.connection?.let { currentPlatformContext().connectionProblemMessage(it) }
            ?: failure.message
            ?: stringResource(MR.strings.model_artifacts_failure_unknown),
    )
    is ModelArtifactFailure.Storage -> stringResource(
        MR.strings.model_artifacts_failure_storage,
        failure.message ?: stringResource(MR.strings.model_artifacts_failure_unknown),
    )
    is ModelArtifactFailure.Preparation -> stringResource(
        MR.strings.model_artifacts_failure_preparation,
        failure.message ?: stringResource(MR.strings.model_artifacts_failure_unknown),
    )
}
