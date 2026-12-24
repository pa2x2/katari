package app.katari.entry.interactions.manga.reader.image.enhancement

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.katari.enhancement.ui.preset.EnhancementPresetStatus
import app.katari.model.artifacts.ui.approval.ModelArtifactDownloadApprovalDialog
import app.katari.model.artifacts.ui.state.formatModelArtifactSize
import app.katari.presentation.kit.feedback.MessageAction
import app.katari.presentation.kit.feedback.ScreenMessages
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Tells, with a way to download them, when the series opened needs models its upscaling hasn't downloaded. */
@Composable
internal fun MissingModelsMessage(enhancement: ReaderPageEnhancement, messages: ScreenMessages) {
    val missing by enhancement.missingModels.collectAsState(null)
    var approving by remember { mutableStateOf<EnhancementPresetStatus.Models?>(null) }
    missing?.let { models ->
        val message = stringResource(
            MR.strings.image_enhancement_needs_download,
            formatModelArtifactSize(models.toDownload.sumOf { it.sizeBytes }),
        )
        val download = stringResource(MR.strings.action_download)
        LaunchedEffect(models) {
            messages.show(message, long = true, action = MessageAction(download) { approving = models })
        }
    }
    approving?.let { models ->
        ModelArtifactDownloadApprovalDialog(
            artifacts = models.toDownload,
            purpose = MR.strings.models_enhance_pictures,
            onApprove = {
                approving = null
                enhancement.download(it)
            },
            onDismiss = { approving = null },
        )
    }
}
