package eu.kanade.presentation.more.settings.screen.advanced

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.theme.KatariTheme
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What a row that clears something for good does: asks [question], says in [loss] what would be gone, and runs
 * [onConfirm] once [confirmLabel] is pressed. [onLinkedDevices] adds that sync carries it to the other devices.
 */
@Composable
internal fun rememberConfirmedReset(
    question: StringResource,
    loss: StringResource,
    confirmLabel: StringResource,
    onLinkedDevices: Boolean = false,
    onConfirm: () -> Unit,
): () -> Unit {
    var asking by rememberSaveable { mutableStateOf(false) }
    if (asking) {
        Dialog(
            onDismissRequest = { asking = false },
            title = stringResource(question),
            confirm = DialogAction(
                label = stringResource(confirmLabel),
                onClick = {
                    asking = false
                    onConfirm()
                },
                destructive = true,
            ),
            dismiss = DialogAction(stringResource(MR.strings.action_cancel), onClick = { asking = false }),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                Text(stringResource(loss))
                if (onLinkedDevices) Text(stringResource(MR.strings.happens_on_linked_devices))
            }
        }
    }
    return { asking = true }
}
