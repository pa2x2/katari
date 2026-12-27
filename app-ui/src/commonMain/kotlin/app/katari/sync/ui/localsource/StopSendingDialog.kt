package app.katari.sync.ui.localsource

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
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.client.localsource.LocalTypeOnServer
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** Asks, as this device stops sending titles of [type], whether those it sent leave the server too. */
@Composable
internal fun StopSendingDialog(
    type: EntryType,
    /** Null once none of them is there any more. */
    onServer: LocalTypeOnServer?,
    onStop: (takesOff: Boolean) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var takesOff by rememberSaveable { mutableStateOf(false) }
    val titles = onServer?.following?.size ?: 0
    val goes = takesOff && titles > 0
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(
            MR.strings.sync_local_source_stop_title,
            stringResource(type.entryTypePresentation().titlesLabel),
        ),
        confirm = DialogAction(stringResource(MR.strings.action_disable), { onStop(goes) }, destructive = goes),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
            Text(stringResource(MR.strings.sync_local_source_stop_text))
            if (titles > 0) {
                CheckRow(
                    title = pluralStringResource(MR.plurals.sync_local_source_take_type_off, titles, titles),
                    subtitle = stringResource(MR.strings.sync_local_source_take_type_off_text),
                    checked = takesOff,
                    onCheckedChange = { takesOff = it },
                )
            }
            if (goes) FilesNotHereWarning(onServer?.filesNotHere ?: 0)
        }
    }
}
