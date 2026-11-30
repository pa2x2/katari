package app.katari.sync.ui.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.sync.client.account.AccountDevice
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Asks before removing another device of the account, [name]d as the list showed it. While the list still has it
 * ([device]), its platform, app version and last sync tell it apart from a device with a similar name.
 */
@Composable
internal fun RemoveDeviceDialog(
    name: String,
    device: AccountDevice?,
    onRemove: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.sync_remove_device_title, name),
        confirm = DialogAction(stringResource(MR.strings.action_remove), onRemove, destructive = true),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
            device?.let { Text(deviceSummary(it), role = TextRole.Supporting) }
            Text(stringResource(MR.strings.sync_remove_device_text, name))
        }
    }
}
