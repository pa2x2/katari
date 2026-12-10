package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.sheet.ViewerSettingsSubpage
import app.katari.subtitlesearch.api.account.SubtitleAccount
import app.katari.subtitlesearch.api.account.SubtitleAccountState
import app.katari.subtitlesearch.api.account.SubtitleSignInResult
import app.katari.subtitlesearch.api.service.SubtitleService
import app.katari.subtitlesearch.ui.account.SubtitleSignInFields
import app.katari.subtitlesearch.ui.account.rememberSubtitleSignIn
import app.katari.subtitlesearch.ui.account.signInFilled
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The page of the player's settings for [service]'s account: signed in, who as, with Sign out; signed out, the sign-in
 * form, which returns to the search once it signs in.
 */
@Composable
internal fun videoPlayerSubtitleAccountPage(
    service: SubtitleService,
    account: SubtitleAccount,
    onBack: () -> Unit,
): ViewerSettingsSubpage = ViewerSettingsSubpage(
    title = stringResource(MR.strings.subtitle_search_sign_in_title, service.name),
    onBack = onBack,
) {
    val signIn = rememberSubtitleSignIn(account)
    val username = rememberTextFieldState()
    val password = rememberTextFieldState()
    val signedIn = account.state.collectAsState().value as? SubtitleAccountState.SignedIn
    LaunchedEffect(signIn.result) {
        if (signIn.result == SubtitleSignInResult.SignedIn) onBack()
    }
    VideoPlayerMatchList {
        if (signedIn != null) {
            item(key = ACCOUNT_ITEM) {
                RowGroupItem(position = RowGroupPosition.of(0, 1)) {
                    SettingsRow(
                        title = stringResource(MR.strings.subtitle_search_signed_in_as, signedIn.username),
                        trailing = {
                            VideoPlayerRowButton(stringResource(MR.strings.subtitle_search_sign_out), signIn::signOut)
                        },
                    )
                }
            }
            return@VideoPlayerMatchList
        }
        item(key = FIELDS_ITEM) {
            ControlRow { SubtitleSignInFields(service, signIn, username, password) }
        }
        item(key = SIGN_IN_ITEM) {
            ControlRow {
                Button(
                    label = stringResource(MR.strings.subtitle_search_sign_in),
                    onClick = { signIn.signIn(username.text.toString().trim(), password.text.toString()) },
                    enabled = !signIn.working && signInFilled(username, password),
                    loading = signIn.working,
                )
            }
        }
    }
}

private const val ACCOUNT_ITEM = "account"
private const val FIELDS_ITEM = "fields"
private const val SIGN_IN_ITEM = "sign-in"
