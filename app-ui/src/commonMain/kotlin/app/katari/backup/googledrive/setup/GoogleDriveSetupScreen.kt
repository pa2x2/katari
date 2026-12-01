package app.katari.backup.googledrive.setup

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.katari.backup.googledrive.setup.GoogleDriveSetupViewModel.SignInProblem
import app.katari.backup.googledrive.setup.GoogleDriveSetupViewModel.SignInState
import app.katari.presentation.kit.field.TextField
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.ScreenAction
import app.katari.presentation.kit.theme.ContentTone
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.util.Screen
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Setting Google Drive up, or signing in again: the name of the Katari folder, made in My Drive with a folder for each
 * device inside (D011), and Sign in to Google, which shows the code to enter on Google's page (D007).
 */
class GoogleDriveSetupScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val model = metroViewModel<GoogleDriveSetupViewModel>()
        val signIn by model.signIn.collectAsState()
        val deviceFolder by model.deviceFolderName.collectAsState()
        val folderName = rememberTextFieldState(model.folderName)

        LaunchedEffect(signIn) {
            if (signIn == SignInState.Done) navigator.pop()
        }
        // Back from Google's page, where the person may have just allowed access
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.checkNow() }

        val busy = signIn is SignInState.Requesting || signIn is SignInState.Code
        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.backup_destination_google_drive),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
            actions = listOf(
                ScreenAction(
                    label = stringResource(MR.strings.google_drive_sign_in),
                    onClick = { model.start(folderName.text.toString()) },
                    enabled = model.canSignIn && folderName.text.isNotBlank() && !busy,
                    loading = busy,
                ),
            ),
        ) { contentPadding ->
            RowList(contentPadding = contentPadding) {
                item {
                    RowGroupItem(RowGroupPosition.Alone) {
                        ControlRow {
                            TextField(
                                state = folderName,
                                modifier = Modifier.fillMaxWidth(),
                                label = stringResource(MR.strings.google_drive_folder_name),
                                supportingText = stringResource(MR.strings.google_drive_folder_note),
                                enabled = !busy,
                            )
                        }
                    }
                }
                item {
                    RowGroupNote(
                        stringResource(
                            MR.strings.google_drive_path,
                            folderName.text.toString().trim(),
                            deviceFolder,
                        ),
                    )
                }
                if (!model.canSignIn) {
                    item {
                        RowGroupNote(stringResource(MR.strings.google_drive_no_secret_store), tone = ContentTone.Error)
                    }
                }
                (signIn as? SignInState.Failed)?.let { failed ->
                    item { RowGroupNote(problemText(failed.problem), tone = ContentTone.Error) }
                }
            }
        }

        (signIn as? SignInState.Code)?.let { code ->
            SignInCodeDialog(code = code.code, onDismissRequest = model::cancel)
        }
    }
}

@Composable
private fun problemText(problem: SignInProblem): String = when (problem) {
    SignInProblem.Declined -> stringResource(MR.strings.google_drive_declined)
    SignInProblem.Expired -> stringResource(MR.strings.google_drive_expired)
    is SignInProblem.Other -> stringResource(MR.strings.google_drive_sign_in_failed, problem.message)
}
