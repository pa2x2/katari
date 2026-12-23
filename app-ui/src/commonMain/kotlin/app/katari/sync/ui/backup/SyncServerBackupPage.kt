package app.katari.sync.ui.backup

import androidx.compose.runtime.Composable
import app.katari.sync.client.backup.SyncServerDestination
import app.katari.sync.ui.page.SyncScreen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationPage
import eu.kanade.presentation.more.settings.screen.data.destination.placeItem
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace
import eu.kanade.tachiyomi.ui.setting.LocalSettingsNavigator
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import tachiyomi.i18n.*

/** The account's sync server, which the person signs in to and changes on the Sync page. */
@Inject
@ContributesIntoSet(AppScope::class)
class SyncServerBackupPage : BackupDestinationPage {
    override val destinationId: String = SyncServerDestination.ID
    override val note = MR.strings.backup_sync_server_note
    override val backupsNote = null

    @Composable
    override fun placeItems(place: BackupDestinationPlace?) = listOf(
        placeItem(
            MR.strings.server,
            place,
            MR.strings.backup_open_on_web,
            opensPage = true,
            onClick = rememberOpenPlace(),
        ),
    )

    @Composable
    override fun rememberOpenPlace(): () -> Unit {
        val settingsNavigator = LocalSettingsNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        // The setup guide lists the backups to restore outside Settings
        return { settingsNavigator?.push(SyncScreen()) ?: navigator.push(SettingsScreen(SyncScreen())) }
    }
}
