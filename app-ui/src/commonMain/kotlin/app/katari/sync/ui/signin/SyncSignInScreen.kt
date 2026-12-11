package app.katari.sync.ui.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.field.PasswordField
import app.katari.presentation.kit.field.TextField
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.RowGroupAction
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.ScreenAction
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.client.account.JoinResult
import app.katari.sync.client.account.ServerCheck
import app.katari.sync.client.connection.SyncStop
import app.katari.sync.client.server.Refusal
import app.katari.sync.client.server.shownAddress
import app.katari.sync.client.status.SyncStatus
import app.katari.sync.ui.address.AddressCheck
import app.katari.sync.ui.guide.ServerFixAction
import app.katari.sync.ui.link.linkCodeEntryIcon
import app.katari.sync.ui.link.linkCodeEntryLabel
import app.katari.sync.ui.link.linkCodeEntryScreen
import app.katari.sync.ui.status.rememberSyncStatus
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.util.Screen
import okhttp3.HttpUrl
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.showSoftKeyboard

/**
 * Signing in with a server address (D027): the address is checked as it is typed, then a username and password.
 * [server] and [account] fill the address and username in, such as when signing in again to the server the device was
 * removed from. An invite is entered where a linked device's code is, which leads on to [CreateAccountScreen].
 */
class SyncSignInScreen(
    private val server: String? = null,
    private val account: String? = null,
) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val model = metroViewModel<SyncJoinViewModel>()
        val check by model.check.collectAsState()
        val join by model.join.collectAsState()

        val address = rememberTextFieldState(server.orEmpty())
        val username = rememberTextFieldState(account.orEmpty())
        val password = rememberTextFieldState()

        LaunchedEffect(address) {
            snapshotFlow { address.text.toString() }.collect {
                model.addressChanged(it)
                model.clearResult()
            }
        }
        LaunchedEffect(join) {
            (join as? SyncJoinViewModel.JoinState.Joined)?.let(navigator::leaveJoined)
        }
        // Back from the server's web page, where an empty server's admin account is made, the server can sign in now
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.recheckAddress() }

        val joining = join == SyncJoinViewModel.JoinState.Joining
        val serverReady = (check as? AddressCheck.Checked)?.check is ServerCheck.Ready
        val canSubmit = !joining && serverReady && username.text.isNotBlank() && password.text.isNotEmpty()
        val submit = { model.signIn(address.text.toString(), username.text.toString(), password.text.toString()) }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.sync_sign_in_title),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
            actions = listOf(
                ScreenAction(
                    label = stringResource(MR.strings.sync_action_sign_in),
                    onClick = submit,
                    enabled = canSubmit,
                    loading = joining,
                ),
            ),
        ) { contentPadding ->
            RowList(contentPadding = contentPadding) {
                item {
                    RowGroupItem(RowGroupPosition.Alone) {
                        ControlRow {
                            TextField(
                                state = address,
                                // The first field to fill takes the typing, once
                                modifier = Modifier.fillMaxWidth().showSoftKeyboard(server.isNullOrEmpty()),
                                label = stringResource(MR.strings.sync_server_address),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Next,
                                ),
                            )
                        }
                    }
                }
                item { AddressNote(check, resetServer = rememberResetServer()) }
                item { RowGroupGap() }
                item {
                    RowGroupItem(RowGroupPosition.Alone) {
                        ControlRow {
                            CredentialFields(
                                username,
                                password,
                                focused = when {
                                    server.isNullOrEmpty() -> null
                                    account.isNullOrEmpty() -> username
                                    else -> password
                                },
                            )
                        }
                    }
                }
                (join as? SyncJoinViewModel.JoinState.Failed)?.let { failed ->
                    item { JoinProblemNote(failed.result, failed.path) }
                    // A refused password is the moment someone who forgot theirs learns what to do (D010)
                    if ((failed.result as? JoinResult.Refused)?.reason == Refusal.NotAccepted) {
                        item { RowGroupNote(stringResource(MR.strings.sync_forgot_password_hint)) }
                        item {
                            RowGroupAction(
                                label = stringResource(linkCodeEntryLabel),
                                onClick = { navigator.push(linkCodeEntryScreen(address.text.toString())) },
                                icon = linkCodeEntryIcon,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * What checking the address found, under the address: a warning, a refusal, or that it is being checked. An empty
 * server at [resetServer], the one this device synced with before it was reset, says so.
 */
@Composable
private fun AddressNote(check: AddressCheck, resetServer: HttpUrl?) {
    when (check) {
        AddressCheck.Empty -> Unit
        AddressCheck.Checking -> RowGroupNote(stringResource(MR.strings.sync_server_checking))
        is AddressCheck.Checked -> when (val result = check.check) {
            is ServerCheck.Ready -> if (result.isPlainHttp) {
                RowGroupNote(stringResource(MR.strings.sync_server_plain_http_local), tone = ContentTone.Warning)
            }
            is ServerCheck.NeedsSetup -> {
                val uriHandler = LocalUriHandler.current
                if (!result.webPage.isHttps) {
                    RowGroupNote(stringResource(MR.strings.sync_server_plain_http_local), tone = ContentTone.Warning)
                }
                val setUp = if (result.webPage == resetServer) {
                    stringResource(MR.strings.sync_server_reset_needs_setup, result.webPage.shownAddress)
                } else {
                    serverCheckProblemText(result)
                }
                setUp?.let { RowGroupNote(it, showIcon = true) }
                RowGroupAction(
                    label = stringResource(MR.strings.action_open_in_browser),
                    onClick = { uriHandler.openUri(result.webPage.toString()) },
                )
                serverCheckFix(result)?.let { ServerFixAction(it) }
            }
            else -> ServerCheckProblemNote(result)
        }
    }
}

/** The server this device synced with, while it waits to sign in again because that server was reset. */
@Composable
private fun rememberResetServer(): HttpUrl? =
    (rememberSyncStatus()?.link as? SyncStatus.Link.Linked)?.takeIf { it.stopped == SyncStop.SERVER_RESET }?.server

/** The username and password, with the typing in [focused] when it is one of them. */
@Composable
private fun CredentialFields(username: TextFieldState, password: TextFieldState, focused: TextFieldState?) {
    Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
        TextField(
            state = username,
            modifier = Modifier
                .fillMaxWidth()
                .showSoftKeyboard(focused == username)
                .semantics { contentType = ContentType.Username },
            label = stringResource(MR.strings.username),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        PasswordField(
            state = password,
            label = stringResource(MR.strings.password),
            contentType = ContentType.Password,
            modifier = Modifier.showSoftKeyboard(focused == password),
        )
    }
}
