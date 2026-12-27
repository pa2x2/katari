package app.katari.sync.ui.page

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Sync
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.list.ToggleRow
import app.katari.sync.client.localsource.LocalTitlesSize
import app.katari.sync.client.localsource.send.LocalSending
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.status.SyncStatus
import app.katari.sync.ui.choice.icon
import app.katari.sync.ui.choice.title
import app.katari.sync.ui.status.SyncHeadline
import app.katari.sync.ui.status.icon
import app.katari.sync.ui.status.stopsSync
import app.katari.sync.ui.status.syncHeadlineText
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationRow
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationState
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What a signed-in device uses its server for (D017): whether it syncs, and the server as one of its backup
 * destinations, [backups], null until its state is read. [changing] while syncing is being turned on or off.
 * [localSource] is null while the device doesn't sync, which the local source needs.
 */
internal class ServerUse(
    val syncs: Boolean,
    val backups: BackupDestinationState?,
    val changing: Boolean,
    val localSource: LocalSourceUse?,
)

/** Whether the local source's titles sync here, how many of them the server has, and how far sending them got. */
internal class LocalSourceUse(val syncs: Boolean, val onServer: LocalTitlesSize?, val sending: LocalSending?)

/**
 * The Sync page's switches for syncing, for backups and for the local source, each of which can be turned off while the
 * others stay.
 */
@Composable
internal fun serverUseGroup(use: ServerUse, actions: SyncPageActions): Preference.PreferenceGroup {
    val syncTitle = stringResource(MR.strings.sync_title)
    val backupsTitle = stringResource(MR.strings.backups)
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
            use.localSource?.let { localSourceRow(it, actions) },
        ),
    )
}

@Composable
private fun localSourceRow(use: LocalSourceUse, actions: SyncPageActions): Preference.PreferenceItem.CustomPreference {
    val title = DataGroup.LOCAL_SOURCE.title()
    val sending = use.sending?.titles ?: 0
    val onServer = use.onServer?.titles ?: 0
    return Preference.PreferenceItem.CustomPreference(title = title) {
        ToggleRow(
            title = title,
            checked = use.syncs,
            onCheckedChange = actions.setLocalSource,
            subtitle = when {
                !use.syncs -> stringResource(MR.strings.sync_use_local_source_off)
                sending > 0 -> pluralStringResource(MR.plurals.sync_local_source_sending, sending, sending)
                else -> pluralStringResource(MR.plurals.title_count, onServer, onServer)
            },
            icon = DataGroup.LOCAL_SOURCE.icon,
            onOpen = actions.openLocalSource,
        )
    }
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
                        "$account · ${link.server.host}"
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
