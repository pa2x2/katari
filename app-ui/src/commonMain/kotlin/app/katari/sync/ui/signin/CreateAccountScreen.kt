package app.katari.sync.ui.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import app.katari.presentation.kit.field.TextField
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.ScreenAction
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.protocol.account.AccountCredentials
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.util.Screen
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Creating an account with an invite (D027): a code entered or scanned where a linked device's code is turned out to
 * be an invite to [server], so the person picks the username and password they will sign in with. The rules show
 * under the fields and are checked as they type, so the server's refusal of them is never what teaches them.
 */
class CreateAccountScreen(private val server: String, private val inviteCode: String) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val model = metroViewModel<SyncJoinViewModel>()
        val join by model.join.collectAsState()
        val username = rememberTextFieldState()
        val password = rememberTextFieldState()
        LaunchedEffect(username, password) {
            snapshotFlow { username.text.toString() to password.text.toString() }.collect { model.clearResult() }
        }
        LaunchedEffect(join) {
            (join as? SyncJoinViewModel.JoinState.Joined)?.let(navigator::leaveJoined)
        }
        val usernameFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { usernameFocus.requestFocus() }

        val usernameValid = AccountCredentials.isValidUsername(username.text.trim().toString())
        val passwordValid = AccountCredentials.isValidPassword(password.text.toString())
        val joining = join == SyncJoinViewModel.JoinState.Joining
        val host = server.toHttpUrlOrNull()?.host ?: server

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.sync_create_account_title),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
            actions = listOf(
                ScreenAction(
                    label = stringResource(MR.strings.sync_action_create_account),
                    onClick = {
                        model.redeemInvite(server, inviteCode, username.text.toString(), password.text.toString())
                    },
                    enabled = !joining && usernameValid && passwordValid,
                    loading = joining,
                ),
            ),
        ) { contentPadding ->
            RowList(contentPadding = contentPadding) {
                item { RowGroupNote(stringResource(MR.strings.sync_invite_for, host)) }
                item {
                    RowGroupItem(RowGroupPosition.Alone) {
                        ControlRow {
                            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
                                TextField(
                                    state = username,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(usernameFocus)
                                        .semantics { contentType = ContentType.NewUsername },
                                    label = stringResource(MR.strings.sync_choose_username),
                                    supportingText = stringResource(MR.strings.sync_username_rule),
                                    isError = username.text.isNotEmpty() && !usernameValid,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                )
                                PasswordField(
                                    state = password,
                                    label = stringResource(MR.strings.sync_choose_password),
                                    contentType = ContentType.NewPassword,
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
                }
                (join as? SyncJoinViewModel.JoinState.Failed)?.let { failed ->
                    item { JoinProblemNote(failed.result, failed.path) }
                }
            }
        }
    }
}
