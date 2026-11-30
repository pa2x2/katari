package app.katari.sync.ui.page

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Sync
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.list.ToggleRow
import app.katari.sync.client.status.SyncStatus
import app.katari.sync.ui.status.SyncHeadline
import app.katari.sync.ui.status.icon
import app.katari.sync.ui.status.stopsSync
import app.katari.sync.ui.status.syncHeadlineText
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationRow
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationState
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What a signed-in device uses its server for (D017): whether it syncs, and the server as one of its backup
 * destinations, [backups], null until its state is read. [changing] while syncing is being turned on or off.
 */
internal class ServerUse(val syncs: Boolean, val backups: BackupDestinationState?, val changing: Boolean)

/** The Sync page's switches for syncing and for backups, each of which can be turned off while the other stays. */
@Composable
internal fun serverUseGroup(use: ServerUse, actions: SyncPageActions): Preference.PreferenceGroup {
    val syncTitle = stringResource(MR.strings.sync_use_sync_switch)
    val backupsTitle = stringResource(MR.strings.sync_use_backups_switch)
    return Preference.PreferenceGroup(
        title = stringResource(MR.strings.sync_use_title),
        preferenceItems = listOfNotNull(
            Preference.PreferenceItem.CustomPreference(title = syncTitle) {
                ToggleRow(
                    title = syncTitle,
                    checked = use.syncs,
                    onCheckedChange = actions.setSyncing,
                    subtitle = stringResource(
                        if (use.syncs) MR.strings.sync_use_sync_on else MR.strings.sync_use_sync_off,
                    ),
                    icon = MaterialSymbols.Rounded.Sync,
                    enabled = !use.changing,
                )
            },
            use.backups?.let { state ->
                Preference.PreferenceItem.CustomPreference(title = backupsTitle) {
                    BackupDestinationRow(
                        state = state,
                        onAutomaticChange = actions.setBackups,
                        onOpen = actions.openBackups,
                        onSetUp = actions.openBackups,
                        title = backupsTitle,
                    )
                }
            },
        ),
    )
}

/**
 * The page of a device signed in without syncing (D017): how that stands, what waits for the person, the switches that
 * turn syncing and backups on, the server's address and account page, and Disconnect.
 */
@Composable
internal fun notSyncingPreferences(
    link: SyncStatus.Link.NotSyncing,
    headline: SyncHeadline?,
    canCheckAgain: Boolean,
    use: ServerUse,
    actions: SyncPageActions,
): List<Preference> = buildList {
    add(
        Preference.PreferenceItem.CustomPreference(title = "status") {
            TextPreferenceWidget(
                title = headline?.let { syncHeadlineText(it) }.orEmpty(),
                // A headline that names the server leaves the account alone under it
                subtitle = when (val account = link.accountName) {
                    null -> link.server.host
                    else -> if (headline is SyncHeadline.NotSyncing && headline.backsUp) {
                        account
                    } else {
                        stringResource(MR.strings.sync_account_on_server, account, link.server.host)
                    }
                },
                icon = headline?.icon(),
                iconAlert = headline?.stopsSync() == true,
                widget = if (link.stopped?.checksAgain == true) {
                    {
                        Button(
                            label = stringResource(MR.strings.sync_action_check_again),
                            onClick = actions.syncNow,
                            style = ButtonStyle.Tonal,
                            size = ButtonSize.Small,
                            enabled = canCheckAgain,
                        )
                    }
                } else {
                    null
                },
            )
        },
    )
    addAll(attentionRows(headline, link.server, link.accountName, actions))
    add(serverUseGroup(use, actions))
    add(serverAddressRow(link.server, actions))
    add(accountPageRow(link.server))
    add(disconnectRow(actions))
}
