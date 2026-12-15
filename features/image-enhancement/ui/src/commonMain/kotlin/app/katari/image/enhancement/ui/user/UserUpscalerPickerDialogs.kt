package app.katari.image.enhancement.ui.user

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.image.enhancement.api.user.UserUpscalerAdding
import app.katari.image.enhancement.api.user.UserUpscalerFailure
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What [picker] asks while it adds a model: an ncnn model's `.bin`, and why a file couldn't be added. */
@Composable
fun UserUpscalerPickerDialogs(picker: UserUpscalerPicker) {
    val graph = picker.graph
    if (picker.askingWeights && graph != null) {
        ConfirmDialog(
            title = stringResource(MR.strings.image_enhancement_choose_weights_title),
            text = stringResource(MR.strings.image_enhancement_choose_weights_text, graph.name),
            confirmLabel = stringResource(MR.strings.action_choose),
            onConfirm = picker::chooseWeights,
            onDismissRequest = picker::stop,
        )
    }
    val adding by picker.upscalers.adding.collectAsState()
    val failed = adding.firstOrNull { it.failure != null } ?: return
    FailureDialog(failed, onDismissRequest = { picker.upscalers.dismiss(failed) })
}

@Composable
private fun FailureDialog(adding: UserUpscalerAdding, onDismissRequest: () -> Unit) {
    val name = adding.fileName
    val reason = when (val failure = adding.failure ?: return) {
        UserUpscalerFailure.Unreadable -> stringResource(MR.strings.image_enhancement_model_unreadable, name)
        UserUpscalerFailure.UnknownArchitecture -> stringResource(MR.strings.image_enhancement_model_unknown_kind, name)
        UserUpscalerFailure.Unbuildable -> stringResource(MR.strings.image_enhancement_model_unbuildable, name)
        is UserUpscalerFailure.UnsupportedScale -> stringResource(
            MR.strings.image_enhancement_model_scale_unsupported,
            name,
            "×${failure.scale}",
            "×${failure.largest}",
        )
        UserUpscalerFailure.NotColour -> stringResource(MR.strings.image_enhancement_model_not_colour, name)
        UserUpscalerFailure.Storage -> stringResource(MR.strings.image_enhancement_model_not_saved, name)
    }
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.image_enhancement_model_unusable_title),
        confirm = DialogAction(stringResource(MR.strings.action_ok), onClick = onDismissRequest),
    ) {
        Text(reason)
    }
}
