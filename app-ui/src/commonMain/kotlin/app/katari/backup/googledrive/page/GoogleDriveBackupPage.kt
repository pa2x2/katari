package app.katari.backup.googledrive.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.backup.googledrive.GoogleDriveDestination
import app.katari.backup.googledrive.account.GoogleDriveState
import app.katari.backup.googledrive.setup.GoogleDriveSetupScreen
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.theme.ContentTone
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationPage
import eu.kanade.presentation.more.settings.screen.data.destination.placeItem
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Google Drive on its backup page (D008, D010): the Google account, signed out of from its row, and the Katari folder
 * with this device's folder inside, renamed from its row and opened in Drive. Signed out, one row sets it up.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class GoogleDriveBackupPage : BackupDestinationPage {
    override val destinationId: String = GoogleDriveDestination.ID
    override val note = null
    override val backupsNote = MR.strings.google_drive_backups_note

    @Composable
    override fun placeItems(place: BackupDestinationPlace?): List<Preference.PreferenceItem<*, *>> {
        val model = metroViewModel<GoogleDrivePageViewModel>()
        val state by model.state.collectAsState()
        val openSetup = rememberOpenPlace()
        val messages = rememberScreenMessages()
        val context = currentPlatformContext()
        LaunchedEffect(model) {
            model.renameFailures.collect {
                messages.show(context.stringResource(MR.strings.google_drive_rename_failed, it))
            }
        }
        return when (val drive = state) {
            is GoogleDriveState.SignedIn -> listOf(
                accountItem(drive.account, onSignOut = model::signOut),
                folderItem(drive, onRename = model::rename),
            )
            is GoogleDriveState.AccessRemoved -> listOf(accessRemovedItem(drive.account, openSetup))
            GoogleDriveState.SignedOut, null -> listOf(placeItem(MR.strings.google_drive_account, place, openSetup))
        }
    }

    @Composable
    override fun rememberOpenPlace(): () -> Unit {
        val navigator = LocalNavigator.currentOrThrow
        return { navigator.push(GoogleDriveSetupScreen()) }
    }
}

@Composable
private fun accountItem(account: String, onSignOut: () -> Unit) =
    Preference.PreferenceItem.CustomPreference(title = stringResource(MR.strings.google_drive_account)) {
        var confirming by rememberSaveable { mutableStateOf(false) }
        TextPreferenceWidget(
            title = stringResource(MR.strings.google_drive_account),
            subtitle = account,
            widget = {
                Button(
                    label = stringResource(MR.strings.google_drive_action_sign_out),
                    onClick = { confirming = true },
                    style = ButtonStyle.Tonal,
                    size = ButtonSize.Small,
                )
            },
        )
        if (confirming) {
            ConfirmDialog(
                title = stringResource(MR.strings.google_drive_sign_out_title),
                text = stringResource(MR.strings.google_drive_sign_out_text),
                confirmLabel = stringResource(MR.strings.google_drive_action_sign_out),
                onConfirm = {
                    confirming = false
                    onSignOut()
                },
                onDismissRequest = { confirming = false },
                destructive = true,
            )
        }
    }

/** Google stopped taking the sign-in, so the row asks to sign in again (D010). */
@Composable
private fun accessRemovedItem(account: String, openSetup: () -> Unit) =
    Preference.PreferenceItem.CustomPreference(title = stringResource(MR.strings.google_drive_account)) {
        TextPreferenceWidget(
            title = account,
            subtitle = stringResource(MR.strings.google_drive_access_removed),
            subtitleTone = ContentTone.Error,
            iconAlert = true,
            widget = {
                Button(
                    label = stringResource(MR.strings.google_drive_action_sign_in),
                    onClick = openSetup,
                    style = ButtonStyle.Tonal,
                    size = ButtonSize.Small,
                )
            },
            onPreferenceClick = openSetup,
        )
    }

/** Where backups go, which renames the Katari folder on a press and opens this device's folder in Drive (D011, D013). */
@Composable
private fun folderItem(drive: GoogleDriveState.SignedIn, onRename: (String) -> Unit) =
    Preference.PreferenceItem.CustomPreference(title = stringResource(MR.strings.backup_place_folder)) {
        var renaming by rememberSaveable { mutableStateOf(false) }
        val uriHandler = LocalUriHandler.current
        TextPreferenceWidget(
            title = stringResource(MR.strings.backup_place_folder),
            subtitle = stringResource(MR.strings.google_drive_path, drive.folderName, drive.deviceFolderName),
            widget = drive.deviceFolderId.takeIf { it.isNotEmpty() }?.let { id ->
                {
                    Button(
                        label = stringResource(MR.strings.google_drive_open_in_drive),
                        onClick = { uriHandler.openUri("https://drive.google.com/drive/folders/$id") },
                        style = ButtonStyle.Tonal,
                        size = ButtonSize.Small,
                    )
                }
            },
            onPreferenceClick = { renaming = true },
        )
        if (renaming) {
            RenameFolderDialog(
                name = drive.folderName,
                onRename = {
                    renaming = false
                    onRename(it)
                },
                onDismissRequest = { renaming = false },
            )
        }
    }
