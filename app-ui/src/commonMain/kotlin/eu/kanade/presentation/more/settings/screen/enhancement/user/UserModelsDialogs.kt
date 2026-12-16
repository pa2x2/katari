package eu.kanade.presentation.more.settings.screen.enhancement.user

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.enhancement.api.preset.ImageSteps
import app.katari.enhancement.api.preset.PlayerShaders
import app.katari.enhancement.api.user.UserUpscaler
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.field.TextField
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** The open upscaler's dialog, and the question removing one in use asks. */
@Composable
internal fun UserModelsDialogs(model: UserModelsViewModel) {
    val models by model.upscalers.models.collectAsState()
    val opened by model.opened.collectAsState()
    models.firstOrNull { it.preset == opened }?.let { upscaler ->
        UserModelDialog(
            model = upscaler,
            onRename = { model.rename(upscaler, it) },
            onRemove = { model.remove(upscaler) },
            onDismissRequest = model::close,
        )
    }
    val removing by model.removing.collectAsState()
    removing?.let { removal ->
        ConfirmDialog(
            title = stringResource(MR.strings.remove_named_title, removal.model.description.name),
            text = removalText(removal),
            confirmLabel = stringResource(MR.strings.action_remove),
            onConfirm = model::confirmRemoval,
            onDismissRequest = model::cancelRemoval,
            destructive = true,
        )
    }
}

@Composable
private fun UserModelDialog(
    model: UserUpscaler,
    onRename: (String) -> Unit,
    onRemove: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    var name by rememberSaveable(model.preset.value) { mutableStateOf(model.description.name) }
    Dialog(
        onDismissRequest = onDismissRequest,
        title = model.description.name,
        confirm = DialogAction(
            stringResource(MR.strings.action_save),
            onClick = { onRename(name) },
            enabled = name.isNotBlank() && name.trim() != model.description.name,
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onClick = onDismissRequest),
        neutral = DialogAction(stringResource(MR.strings.action_remove), onClick = onRemove, destructive = true),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
            TextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(MR.strings.name),
            )
            Text(userModelFacts(model))
            Text(
                stringResource(MR.strings.enhancement_added_from, model.description.fileName),
                role = TextRole.Supporting,
            )
        }
    }
}

/** What a series that picks the removed upscaler shows from then on, in its viewer's words. */
@Composable
private fun removalText(removal: ModelRemoval): String = when (removal.work) {
    is ImageSteps -> if (removal.startsEverySeries) {
        stringResource(MR.strings.image_enhancement_remove_model_default)
    } else {
        pluralStringResource(MR.plurals.image_enhancement_remove_model_series, removal.series, removal.series)
    }
    is PlayerShaders -> if (removal.startsEverySeries) {
        stringResource(MR.strings.video_enhancement_remove_shader_default)
    } else {
        pluralStringResource(MR.plurals.video_enhancement_remove_shader_series, removal.series, removal.series)
    }
}
