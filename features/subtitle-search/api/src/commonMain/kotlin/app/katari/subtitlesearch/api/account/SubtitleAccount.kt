package app.katari.subtitlesearch.api.account

import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Instant

/** An account at a subtitle service, signed in with a username and password the platform's store for secrets keeps. */
interface SubtitleAccount {
    val state: StateFlow<SubtitleAccountState>

    /** The service's page for creating an account, opened in the browser. */
    val createAccountUrl: String

    suspend fun signIn(username: String, password: String): SubtitleSignInResult

    suspend fun signOut()
}

sealed interface SubtitleAccountState {
    /** The platform has no store for the password, such as a Linux desktop without a keyring. */
    data object Unavailable : SubtitleAccountState
    data object SignedOut : SubtitleAccountState
    data class SignedIn(val username: String) : SubtitleAccountState
}

sealed interface SubtitleSignInResult {
    data object SignedIn : SubtitleSignInResult
    data object WrongCredentials : SubtitleSignInResult

    /** The service turned the attempt down for being one too many; [retryAt] is null when it didn't say until when. */
    data class TooManyAttempts(val retryAt: Instant?) : SubtitleSignInResult

    /** The password couldn't be kept in the platform's store for secrets, such as a keyring that stayed locked. */
    data object PasswordNotKept : SubtitleSignInResult

    /** [reached] is false when the service couldn't be connected to, true when it answered with an error. */
    data class Failed(val reached: Boolean) : SubtitleSignInResult
}
