package app.katari.sync.ui.localsource

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Whether a title of the local source is kept on the server or only on this device, and choosing the other. */
class TitleServerChoice(
    val keepsOnServer: Boolean,
    val onKeepOnServer: () -> Unit,
    /** Asks first when the title is on the server, where the other devices would miss it. */
    val onKeepHere: () -> Unit,
)

/** The choice for the entry [entryId]; null for one that isn't a title of a local source that syncs here. */
@Composable
fun rememberTitleServerChoice(entryId: Long): TitleServerChoice? {
    val model = assistedMetroViewModel<TitleServerChoiceViewModel, TitleServerChoiceViewModel.Factory>(
        key = "sync-title-server-choice-$entryId",
    ) { create(entryId) }
    val place by model.place.collectAsStateWithLifecycle()
    var askingToTakeOff by rememberSaveable { mutableStateOf(false) }
    val shown = place ?: return null
    if (askingToTakeOff) {
        TakeOffServerDialog(
            title = shown.title.folder,
            onTakeOff = {
                askingToTakeOff = false
                model.keepHere(shown.title)
            },
            onDismissRequest = { askingToTakeOff = false },
        )
    }
    return TitleServerChoice(
        keepsOnServer = shown.isSent,
        onKeepOnServer = { model.keepOnServer(shown.title) },
        onKeepHere = { if (shown.isOnServer) askingToTakeOff = true else model.keepHere(shown.title) },
    )
}

@Composable
private fun TakeOffServerDialog(title: String, onTakeOff: () -> Unit, onDismissRequest: () -> Unit) {
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.sync_local_title_take_off_title, title),
        confirm = DialogAction(stringResource(MR.strings.sync_local_title_take_off), onTakeOff, destructive = true),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        Text(stringResource(MR.strings.sync_local_title_take_off_text))
    }
}
