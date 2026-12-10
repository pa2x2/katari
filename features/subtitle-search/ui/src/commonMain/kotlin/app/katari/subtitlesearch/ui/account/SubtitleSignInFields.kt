package app.katari.subtitlesearch.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.content.LinkText
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.field.PasswordField
import app.katari.presentation.kit.field.TextField
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.subtitlesearch.api.account.SubtitleSignInResult
import app.katari.subtitlesearch.api.service.SubtitleService
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.toJavaInstant

/**
 * The username and password of [service]'s account, what went wrong with the last attempt of [signIn], where the
 * password is kept so the app signs in again each day, and the way to create an account: in the player's sign-in page
 * and the Settings sign-in dialog alike.
 */
@Composable
fun SubtitleSignInFields(
    service: SubtitleService,
    signIn: SubtitleSignIn,
    username: TextFieldState,
    password: TextFieldState,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val problem = signIn.result?.let { signInProblem(service, it) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
        TextField(
            state = username,
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(MR.strings.username),
            enabled = !signIn.working,
        )
        PasswordField(
            state = password,
            label = stringResource(MR.strings.password),
            contentType = ContentType.Password,
            supportingText = problem,
            isError = problem != null,
        )
        Text(stringResource(platformPresentation.subtitleAccountPasswordNote), role = TextRole.Supporting)
        LinkText(
            text = stringResource(MR.strings.subtitle_search_create_account),
            onClick = { uriHandler.openUri(signIn.account.createAccountUrl) },
        )
    }
}

/** Whether [username] and [password] hold something to sign in with. */
fun signInFilled(username: TextFieldState, password: TextFieldState): Boolean =
    username.text.isNotBlank() && password.text.isNotEmpty()

/** What went wrong with a sign-in; null when it went through. */
@Composable
private fun signInProblem(service: SubtitleService, result: SubtitleSignInResult): String? = when (result) {
    SubtitleSignInResult.SignedIn -> null
    SubtitleSignInResult.WrongCredentials -> stringResource(MR.strings.subtitle_search_wrong_credentials)
    is SubtitleSignInResult.TooManyAttempts -> result.retryAt?.let { retryAt ->
        stringResource(
            MR.strings.subtitle_search_too_many_attempts_until,
            DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
                .format(retryAt.toJavaInstant().atZone(ZoneId.systemDefault())),
        )
    } ?: stringResource(MR.strings.subtitle_search_too_many_attempts)
    SubtitleSignInResult.PasswordNotKept -> stringResource(MR.strings.subtitle_search_password_not_kept)
    is SubtitleSignInResult.Failed -> if (result.reached) {
        stringResource(MR.strings.subtitle_search_service_failing, service.name)
    } else {
        stringResource(MR.strings.subtitle_search_sign_in_unreachable)
    }
}
