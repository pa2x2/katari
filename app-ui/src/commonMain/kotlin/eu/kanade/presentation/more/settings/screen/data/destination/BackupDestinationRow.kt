package eu.kanade.presentation.more.settings.screen.data.destination

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.ToggleRow
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A destination on the Automatic backups page (D016), or the Sync page's Backups row, which [title] names: its switch
 * picks it for automatic backups and the rest of the row opens its page. One that isn't set up offers Set up, or what its
 * place names to set it up again, in place of the switch.
 */
@Composable
fun BackupDestinationRow(
    state: BackupDestinationState,
    onAutomaticChange: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onSetUp: () -> Unit,
    title: String = stringResource(state.destination.name),
) {
    val summary = backupDestinationSummary(state)
    if (state.place == null || state.isSetUp) {
        ToggleRow(
            title = title,
            checked = state.isAutomatic,
            onCheckedChange = onAutomaticChange,
            subtitle = summary.text,
            subtitleTone = summary.tone,
            icon = state.destination.icon,
            iconAlert = summary.isProblem,
            onOpen = onOpen,
        )
    } else {
        val setUp = state.place as? BackupDestinationPlace.NeedsSetup
        SettingsRow(
            title = title,
            subtitle = summary.text,
            subtitleTone = summary.tone,
            icon = state.destination.icon,
            iconAlert = summary.isProblem,
            trailing = {
                Button(
                    label = stringResource(setUp?.action ?: MR.strings.action_set_up),
                    onClick = onSetUp,
                    style = ButtonStyle.Tonal,
                    size = ButtonSize.Small,
                )
            },
            onClick = onOpen,
        )
    }
}
