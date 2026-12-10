package app.katari.sync.ui.signin

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import app.katari.presentation.kit.field.PasswordField
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.ScreenAction
import app.katari.sync.protocol.account.AccountCredentials
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.util.Screen
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.showSoftKeyboard

/**
 * Choosing a new password with an admin's reset code (D009): a code entered or scanned where a linked device's code is
 * turned out to reset [accountName]'s password on [server], so the person picks the password they'll sign in with,
 * and this device signs in with it. The rule shows under the field, so the server's refusal of it is never what
 * teaches them.
 */
class ChooseNewPasswordScreen(
    private val server: String,
    private val resetCode: String,
    private val accountName: String,
) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val model = metroViewModel<SyncJoinViewModel>()
        val join by model.join.collectAsState()
        val password = rememberTextFieldState()
        LaunchedEffect(password) {
            snapshotFlow { password.text.toString() }.collect { model.clearResult() }
        }
        LaunchedEffect(join) {
            (join as? SyncJoinViewModel.JoinState.Joined)?.let(navigator::leaveJoined)
        }

        val passwordValid = AccountCredentials.isValidPassword(password.text.toString())
        val joining = join == SyncJoinViewModel.JoinState.Joining
        val host = server.toHttpUrlOrNull()?.host ?: server

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.sync_choose_new_password_title),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
            actions = listOf(
                ScreenAction(
                    label = stringResource(MR.strings.sync_action_save_and_sign_in),
                    onClick = { model.redeemResetCode(server, resetCode, password.text.toString()) },
                    enabled = !joining && passwordValid,
                    loading = joining,
                ),
            ),
        ) { contentPadding ->
            RowList(contentPadding = contentPadding) {
                item { RowGroupNote(stringResource(MR.strings.sync_reset_code_for, accountName, host)) }
                item {
                    RowGroupItem(RowGroupPosition.Alone) {
                        ControlRow {
                            PasswordField(
                                state = password,
                                label = stringResource(MR.strings.sync_new_password),
                                contentType = ContentType.NewPassword,
                                modifier = Modifier.showSoftKeyboard(true),
                                supportingText = stringResource(
                                    MR.strings.sync_password_rule,
                                    AccountCredentials.MIN_PASSWORD_LENGTH,
                                ),
                                // Short while it is being typed: the rule under it and the disabled button say so
                                isError = password.text.length > AccountCredentials.MAX_PASSWORD_LENGTH,
                            )
                        }
                    }
                }
                (join as? SyncJoinViewModel.JoinState.Failed)?.let { failed ->
                    item { JoinProblemNote(failed.result, failed.path) }
                }
            }
        }
    }
}
