package app.katari.entry.ui.extension

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.tachiyomi.extension.model.Extension
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/** Asks before [extension], which nobody trusted yet, may run; either answer closes it through [onDismissRequest]. */
@Composable
fun ExtensionTrustDialog(
    extension: Extension.NotLoaded,
    onTrust: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.ext_trust_named_title, extension.name),
        confirm = DialogAction(stringResource(MR.strings.ext_trust), {
            onTrust()
            onDismissRequest()
        }),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
            Column {
                Text(joinToLine(extension.name, extension.versionName))
                Text(extension.pkgName, role = TextRole.Supporting, tone = ContentTone.Secondary)
            }
            Text(stringResource(MR.strings.untrusted_extension_message))
        }
    }
}
