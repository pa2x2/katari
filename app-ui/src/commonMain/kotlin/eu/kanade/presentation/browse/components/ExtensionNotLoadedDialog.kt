package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.util.platformGapExtensionMessage
import eu.kanade.tachiyomi.extension.kind.UnsupportedSdk
import eu.kanade.tachiyomi.extension.model.Extension
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun ExtensionNotLoadedDialog(
    extensionName: String,
    reason: Extension.NotLoaded.Reason,
    sdk: UnsupportedSdk?,
    onClickUninstall: () -> Unit,
    onClickReinstall: () -> Unit,
    onShowCompatibility: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(
            if (reason == Extension.NotLoaded.Reason.Torrent) {
                MR.strings.ext_torrent_dialog
            } else {
                MR.strings.ext_not_loaded_dialog
            },
        ),
        confirm = DialogAction(stringResource(MR.strings.action_ok), onDismissRequest),
        dismiss = DialogAction(stringResource(MR.strings.action_uninstall), onClickUninstall),
        neutral = when (reason) {
            is Extension.NotLoaded.Reason.UnsupportedLibVersion ->
                DialogAction(stringResource(MR.strings.ext_compatibility_action), onShowCompatibility)
            Extension.NotLoaded.Reason.Damaged -> DialogAction(
                stringResource(MR.strings.ext_reinstall),
                onClickReinstall,
            )
            else -> null
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
            Text(text = reason.description(extensionName, sdk))

            when (reason) {
                is Extension.NotLoaded.Reason.Failed ->
                    ExtensionFailureDetails(message = reason.message, stackTrace = reason.stackTrace)
                is Extension.NotLoaded.Reason.SourceConflicts ->
                    sourceConflictLines(reason.conflicts).forEach { Text(text = it) }
                is Extension.NotLoaded.Reason.UnsupportedLibVersion ->
                    sdk?.let { unsupportedSdkAdvice(it, installed = true) }?.let { Text(text = it) }
                else -> Unit
            }
        }
    }
}

/** Why [extensionName] isn't loaded, and what to do about it where something can be done. */
@Composable
internal fun Extension.NotLoaded.Reason.description(extensionName: String, sdk: UnsupportedSdk?): String = when (this) {
    is Extension.NotLoaded.Reason.Untrusted -> stringResource(MR.strings.untrusted_extension_message)
    Extension.NotLoaded.Reason.Filtered -> stringResource(MR.strings.ext_filtered_message)
    Extension.NotLoaded.Reason.Unsigned -> stringResource(MR.strings.ext_unsigned_message)
    is Extension.NotLoaded.Reason.UnsupportedLibVersion -> sdk?.let { unsupportedSdkMessage(extensionName, it) }
        ?: stringResource(MR.strings.ext_compatibility_other)
    Extension.NotLoaded.Reason.Torrent -> stringResource(MR.strings.ext_torrent_message, extensionName)
    Extension.NotLoaded.Reason.Malformed -> stringResource(MR.strings.ext_malformed_message)
    Extension.NotLoaded.Reason.Unreadable -> stringResource(MR.strings.ext_unreadable_message)
    Extension.NotLoaded.Reason.Damaged -> stringResource(MR.strings.ext_damaged_message)
    is Extension.NotLoaded.Reason.Failed ->
        missingPlatformMember
            ?.let { currentPlatformContext().platformGapExtensionMessage(extensionName, it) }
            ?: stringResource(MR.strings.ext_load_failed_message)
    is Extension.NotLoaded.Reason.SourceConflicts -> stringResource(MR.strings.ext_source_conflict_message)
}
