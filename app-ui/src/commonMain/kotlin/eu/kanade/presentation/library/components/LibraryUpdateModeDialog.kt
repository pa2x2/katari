package eu.kanade.presentation.library.components

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.ChoiceRow
import tachiyomi.domain.library.update.model.EntryUpdateMode
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** Sets how library updates treat every selected entry; picking a mode applies it. */
@Composable
fun LibraryUpdateModeDialog(
    entryCount: Int,
    currentMode: EntryUpdateMode?,
    onDismissRequest: () -> Unit,
    onModeSelected: (EntryUpdateMode) -> Unit,
) {
    val labels = EntryUpdateMode.entries.associateWith { mode ->
        stringResource(
            when (mode) {
                EntryUpdateMode.FOLLOW_RULES -> MR.strings.entry_updates_mode_follow
                EntryUpdateMode.ALWAYS -> MR.strings.entry_updates_mode_always
                EntryUpdateMode.NEVER -> MR.strings.entry_updates_mode_never
            },
        )
    }
    ChoiceDialog(
        title = pluralStringResource(MR.plurals.library_update_mode_title, entryCount, entryCount),
        options = EntryUpdateMode.entries,
        optionLabel = { labels.getValue(it) },
        onDismissRequest = onDismissRequest,
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) { mode ->
        ChoiceRow(
            title = labels.getValue(mode),
            selected = mode == currentMode,
            onClick = {
                onModeSelected(mode)
                onDismissRequest()
            },
        )
    }
}
