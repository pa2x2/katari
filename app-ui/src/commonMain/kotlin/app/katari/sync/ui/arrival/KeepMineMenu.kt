package app.katari.sync.ui.arrival

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuItem
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Keep mine's menu, asking where this device's value of the [count] settings it keeps goes back: here alone, which
 * stops syncing them on this device, or on every device ([onKeep]'s `everywhere`).
 */
@Composable
internal fun KeepMineMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    count: Int,
    onKeep: (everywhere: Boolean) -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest, wide = true) {
        DropdownMenuItem(
            label = stringResource(MR.strings.sync_keep_only_here),
            supportingLabel = pluralStringResource(MR.plurals.sync_keep_only_here_detail, count),
            onClick = {
                onDismissRequest()
                onKeep(false)
            },
        )
        DropdownMenuItem(
            label = stringResource(MR.strings.sync_keep_everywhere),
            supportingLabel = pluralStringResource(MR.plurals.sync_keep_everywhere_detail, count),
            onClick = {
                onDismissRequest()
                onKeep(true)
            },
        )
    }
}
