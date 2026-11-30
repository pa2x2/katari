package app.katari.sync.ui.link

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import app.katari.presentation.kit.button.Button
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
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.client.account.CodeLookup
import app.katari.sync.client.account.ServerCheck
import app.katari.sync.protocol.link.LinkCodeLink
import app.katari.sync.ui.address.AddressCheck
import app.katari.sync.ui.signin.ChooseNewPasswordScreen
import app.katari.sync.ui.signin.CreateAccountScreen
import app.katari.sync.ui.signin.JoinPath
import app.katari.sync.ui.signin.JoinProblemNote
import app.katari.sync.ui.signin.OneTimeCodeField
import app.katari.sync.ui.signin.ServerCheckProblemNote
import app.katari.sync.ui.signin.SyncJoinViewModel
import app.katari.sync.ui.signin.joinProblemText
import app.katari.sync.ui.signin.leaveJoined
import app.katari.sync.ui.signin.oneTimeCodeText
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.util.Screen
import kotlinx.coroutines.flow.drop
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.showSoftKeyboard

/**
 * Typing a linked device's code, an invite or a reset code (D027, D051, D009): on desktop in place of scanning, and on
 * a phone whose camera can't read it. A typed code doesn't carry the server, so its address is typed beside it and
 * checked like at sign-in, and doesn't say what it is, so Join looks it up first: a link code asks about joining its
 * account, an invite goes on to creating one, and a reset code to choosing a new password. A `katari-sync:` link a camera app read or someone sent opens it with [givenAddress]
 * and [givenCode] filled in, still asking before joining.
 */
class EnterCodeScreen(private val givenAddress: String? = null, private val givenCode: String? = null) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val model = metroViewModel<SyncJoinViewModel>()
        val check by model.check.collectAsState()
        val join by model.join.collectAsState()
        val lookUp by model.lookUp.collectAsState()
        val address = rememberTextFieldState(givenAddress.orEmpty())
        val code = rememberTextFieldState(givenCode?.let(::oneTimeCodeText).orEmpty())
        LaunchedEffect(address) { snapshotFlow { address.text.toString() }.collect(model::addressChanged) }
        LaunchedEffect(address, code) {
            snapshotFlow { address.text.toString() to code.text.toString() }
                .drop(1)
                .collect { model.forgetFailedLookUp() }
        }
        LaunchedEffect(join) {
            (join as? SyncJoinViewModel.JoinState.Joined)?.let(navigator::leaveJoined)
        }
        val found = (lookUp as? SyncJoinViewModel.LookUpState.Done)?.lookup
        LaunchedEffect(found) {
            when (found) {
                CodeLookup.Invite -> {
                    model.forgetLookUp()
                    navigator.push(CreateAccountScreen(address.text.toString(), code.text.toString().trim()))
                }
                is CodeLookup.ResetCode -> {
                    model.forgetLookUp()
                    navigator.push(
                        ChooseNewPasswordScreen(
                            address.text.toString(),
                            code.text.toString().trim(),
                            found.accountName,
                        ),
                    )
                }
                else -> Unit
            }
        }
        val server = ((check as? AddressCheck.Checked)?.check as? ServerCheck.Ready)?.server

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.sync_enter_code_title),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
            actions = run {
                val lookingUp = lookUp == SyncJoinViewModel.LookUpState.LookingUp
                listOf(
                    ScreenAction(
                        label = stringResource(
                            if (lookingUp) MR.strings.sync_link_code_checking else MR.strings.sync_action_join,
                        ),
                        onClick = {
                            model.clearResult()
                            model.lookUpCode(address.text.toString(), code.text.toString())
                        },
                        enabled = server != null && code.text.isNotBlank() && !lookingUp,
                        loading = lookingUp,
                    ),
                )
            },
        ) { contentPadding ->
            RowList(contentPadding = contentPadding) {
                item { RowGroupNote(stringResource(MR.strings.sync_enter_code_hint)) }
                item {
                    RowGroupItem(RowGroupPosition.Alone) {
                        ControlRow {
                            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
                                TextField(
                                    state = address,
                                    modifier = Modifier.fillMaxWidth().showSoftKeyboard(givenAddress.isNullOrEmpty()),
                                    label = stringResource(MR.strings.sync_server_address),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Next,
                                    ),
                                )
                                OneTimeCodeField(
                                    state = code,
                                    label = stringResource(MR.strings.sync_link_code),
                                    modifier = Modifier.fillMaxWidth().showSoftKeyboard(!givenAddress.isNullOrEmpty()),
                                )
                            }
                        }
                    }
                }
                (found as? CodeLookup.Failed)?.let { failed ->
                    item { JoinProblemNote(failed.result, JoinPath.CODE) }
                }
                item {
                    when (val shown = check) {
                        is AddressCheck.Checked -> {
                            val result = shown.check
                            if (result is ServerCheck.Ready && result.isPlainHttp) {
                                RowGroupNote(
                                    stringResource(MR.strings.sync_server_plain_http_local),
                                    tone = ContentTone.Warning,
                                )
                            } else {
                                ServerCheckProblemNote(result)
                            }
                        }
                        AddressCheck.Checking ->
                            RowGroupNote(stringResource(MR.strings.sync_server_checking))
                        AddressCheck.Empty -> Unit
                    }
                }
            }
        }

        if (found is CodeLookup.LinkCode && server != null) {
            val failed = join as? SyncJoinViewModel.JoinState.Failed
            JoinConfirmDialog(
                link = LinkCodeLink(
                    server.toString(),
                    code.text.toString().trim(),
                    found.accountName,
                    found.fromDevice,
                    found.fromWebPage,
                ),
                joining = join == SyncJoinViewModel.JoinState.Joining,
                problem = failed?.let { joinProblemText(it.result, it.path) },
                onJoin = { model.redeemLinkCode(address.text.toString(), code.text.toString()) },
                onDismissRequest = model::forgetLookUp,
            )
        }
    }
}
