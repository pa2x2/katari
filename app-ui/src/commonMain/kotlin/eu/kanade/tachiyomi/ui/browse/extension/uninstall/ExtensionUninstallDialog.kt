package eu.kanade.tachiyomi.ui.browse.extension.uninstall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun ExtensionUninstallDialog(
    question: UninstallQuestion,
    onUninstall: (everywhere: Boolean) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var everywhere by rememberSaveable { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.ext_confirm_remove),
        icon = MaterialSymbols.Rounded.Delete,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_remove),
            onClick = { onUninstall(everywhere) },
            destructive = true,
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
            Text(stringResource(MR.strings.remove_private_extension_message, question.extension.name))
            if (question.otherDevices.isNotEmpty()) {
                CheckRow(
                    title = stringResource(MR.strings.ext_remove_other_devices),
                    checked = everywhere,
                    onCheckedChange = { everywhere = it },
                    subtitle = question.otherDevices.joinToString(),
                )
            }
        }
    }
}
