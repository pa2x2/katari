package app.katari.subtitlesearch.provider.opensubtitles.account

import app.katari.subtitlesearch.api.account.SubtitleAccount
import app.katari.subtitlesearch.api.account.SubtitleAccountState
import app.katari.subtitlesearch.api.account.SubtitleSignInResult
import app.katari.subtitlesearch.api.service.DailyDownloads
import app.katari.subtitlesearch.provider.opensubtitles.protocol.LoginOutcome
import app.katari.subtitlesearch.provider.opensubtitles.protocol.OpenSubtitlesClient
import app.katari.subtitlesearch.provider.opensubtitles.protocol.OpenSubtitlesSession
import app.katari.translation.provider.server.SecretStore
import app.katari.translation.provider.server.ServerConnectionId
import app.katari.translation.provider.server.ServerConnectionPreferenceStores
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import logcat.LogPriority
import logcat.asLog
import logcat.logcat
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * The OpenSubtitles account downloads are counted against, and how many are left today. A sign-in lasts a day, so the
 * password is kept in the platform's store for secrets and the account signs in again by itself when one is needed;
 * the username is kept beside the store, so the account can be named without unlocking it.
 */
@Inject
@SingleIn(AppScope::class)
internal class OpenSubtitlesAccount(
    private val client: OpenSubtitlesClient,
    private val secrets: SecretStore,
    preferenceStores: ServerConnectionPreferenceStores,
) : SubtitleAccount {
    private val username = preferenceStores.store(SIGN_IN).getString("username")

    private val mutableState = MutableStateFlow(stateNow())
    override val state: StateFlow<SubtitleAccountState> = mutableState.asStateFlow()

    private val mutableDownloads = MutableStateFlow(downloadsWhenSignedIn(null))
    val downloads: StateFlow<DailyDownloads?> = mutableDownloads.asStateFlow()

    override val createAccountUrl = "https://www.opensubtitles.com/users/sign_up"

    override val passwordNote = secrets.texts.passwordNote
    override val unavailableNote = secrets.texts.unavailableNote

    // One sign-in at a time: OpenSubtitles allows 10 a minute and 30 an hour.
    private val signing = Mutex()
    private var signedIn: SignedIn? = null

    override suspend fun signIn(username: String, password: String): SubtitleSignInResult = signing.withLock {
        val name = username.trim()
        val outcome = try {
            client.login(name, password)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN) { "Couldn't sign in to OpenSubtitles\n${e.asLog()}" }
            return@withLock SubtitleSignInResult.Failed(reached = e !is IOException)
        }
        when (outcome) {
            is LoginOutcome.SignedIn -> {
                try {
                    secrets.write(SIGN_IN, password)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logcat(LogPriority.WARN) { "Couldn't keep the OpenSubtitles password\n${e.asLog()}" }
                    return@withLock SubtitleSignInResult.PasswordNotKept
                }
                this.username.set(name)
                keep(outcome)
                mutableState.value = SubtitleAccountState.SignedIn(name)
                SubtitleSignInResult.SignedIn
            }
            LoginOutcome.WrongCredentials -> SubtitleSignInResult.WrongCredentials
            is LoginOutcome.TooManyAttempts -> SubtitleSignInResult.TooManyAttempts(
                retryAt = outcome.retryAfterSeconds?.let { Clock.System.now() + it.seconds },
            )
        }
    }

    override suspend fun signOut() {
        val session = signing.withLock {
            val session = signedIn?.session
            forget()
            session
        }
        // Ending the sign-in at OpenSubtitles only spares its token; it lapses within a day anyway.
        session?.let {
            try {
                client.logout(it)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN) { "Couldn't sign out of OpenSubtitles\n${e.asLog()}" }
            }
        }
    }

    /**
     * The sign-in calls are made with, signing in again when the last is about to lapse; null while signed out, and
     * when the password can't be read now, such as from a locked keyring, which leaves calls counted as anonymous.
     * Throws when OpenSubtitles can't be asked.
     */
    suspend fun session(): OpenSubtitlesSession? = signing.withLock {
        val name = username.get().ifEmpty { return@withLock null }
        signedIn?.takeIf { Clock.System.now() - it.at < SESSION_LIFETIME }?.let { return@withLock it.session }
        val password = try {
            secrets.read(SIGN_IN)
        } catch (e: IOException) {
            logcat(LogPriority.WARN) { "Couldn't read the OpenSubtitles password\n${e.asLog()}" }
            null
        } ?: return@withLock null
        when (val outcome = client.login(name, password)) {
            is LoginOutcome.SignedIn -> {
                keep(outcome)
                outcome.session
            }
            // The password was changed on the site: asking again with it would only use up sign-ins.
            LoginOutcome.WrongCredentials -> {
                forget()
                null
            }
            is LoginOutcome.TooManyAttempts -> null
        }
    }

    /** Drops [session] after OpenSubtitles turned it down, so the next call signs in again. */
    fun lapsed(session: OpenSubtitlesSession) {
        if (signedIn?.session == session) signedIn = null
    }

    /** What a download or OpenSubtitles' account page said is left today. */
    fun counted(left: Int, perDay: Int?, resetsAt: Instant?) {
        val known = mutableDownloads.value
        mutableDownloads.value = DailyDownloads(
            perDay = perDay ?: known?.perDay ?: signedIn?.allowedDownloads ?: ANONYMOUS_DOWNLOADS,
            left = left.coerceAtLeast(0),
            resetsAt = resetsAt ?: known?.resetsAt,
        )
    }

    private fun keep(outcome: LoginOutcome.SignedIn) {
        if (signedIn == null) mutableDownloads.value = downloadsWhenSignedIn(outcome.allowedDownloads)
        signedIn = SignedIn(outcome.session, outcome.allowedDownloads, Clock.System.now())
    }

    private fun forget() {
        try {
            secrets.write(SIGN_IN, "")
        } catch (e: Exception) {
            logcat(LogPriority.WARN) { "Couldn't remove the OpenSubtitles password\n${e.asLog()}" }
        }
        username.delete()
        signedIn = null
        mutableState.value = stateNow()
        mutableDownloads.value = downloadsWhenSignedIn(null)
    }

    private fun stateNow(): SubtitleAccountState = when {
        !secrets.isAvailable -> SubtitleAccountState.Unavailable
        else -> username.get().ifEmpty { null }?.let(SubtitleAccountState::SignedIn) ?: SubtitleAccountState.SignedOut
    }

    // Before the first download of the day only the allowance is known; an account's is known once signed in.
    private fun downloadsWhenSignedIn(allowedDownloads: Int?): DailyDownloads? = when {
        allowedDownloads != null -> DailyDownloads(perDay = allowedDownloads, left = null, resetsAt = null)
        username.get().isEmpty() -> DailyDownloads(perDay = ANONYMOUS_DOWNLOADS, left = null, resetsAt = null)
        else -> null
    }

    private class SignedIn(val session: OpenSubtitlesSession, val allowedDownloads: Int, val at: Instant)

    private companion object {
        val SIGN_IN = ServerConnectionId(
            preferencesName = "opensubtitles.sign-in",
            apiKeyAlias = "katari_opensubtitles_password",
            apiKeyLabel = "Katari OpenSubtitles password",
        )

        /** OpenSubtitles' tokens last 24 hours; one is replaced an hour early so a call never carries a lapsed one. */
        val SESSION_LIFETIME = 23.hours

        /** What OpenSubtitles allows a network without an account. */
        const val ANONYMOUS_DOWNLOADS = 5
    }
}
