package app.katari.sync.server.resetcode

import app.katari.sync.protocol.account.AccountCredentials
import app.katari.sync.protocol.device.DeviceDescription
import app.katari.sync.protocol.device.RegisterDeviceResponse
import app.katari.sync.server.account.Account
import app.katari.sync.server.account.PasswordHasher
import app.katari.sync.server.attemptlimit.AttemptLimiter
import app.katari.sync.server.device.DeviceRegistration
import app.katari.sync.server.onetimecode.OneTimeCode
import app.katari.sync.server.storage.ServerStorage
import io.ktor.util.logging.KtorSimpleLogger
import java.security.SecureRandom
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

/**
 * Password reset codes (D009): an admin makes one on the web page for someone who forgot their password, and whoever
 * enters it, in the app's code entry or on the web page's sign-in, picks the account's new password. Until then the
 * old password keeps working, so making a code takes nothing away. The server keeps only a code's hash, and at most
 * one per account: a new code replaces the earlier one.
 *
 * Codes are invites' strength, 8 characters of Crockford Base32 that live [LIFETIME], and their guesses count toward
 * the same per-address limit ([AttemptLimiter.codesFrom]).
 */
class ResetCodes(
    private val storage: ServerStorage,
    private val passwords: PasswordHasher,
    private val registration: DeviceRegistration,
    private val clock: Clock,
    private val random: SecureRandom,
    private val attempts: AttemptLimiter,
) {
    private val log = KtorSimpleLogger("app.katari.sync.server.resetcode")

    /** A new code for [account], to be shown once. Must run inside a transaction of [storage]. */
    fun issue(account: Account): String {
        val code = OneTimeCode.generate(CODE_LENGTH, random)
        val expiresAt = clock.now().plus(LIFETIME).toEpochMilliseconds()
        storage.resetCodes.replace(account.id, OneTimeCode.hash(code), expiresAt)
        return code
    }

    /** The account whose unexpired reset code [codeHash] is. Must run inside a transaction or read of [storage]. */
    private fun accountOf(codeHash: ByteArray, nowMillis: Long): Account? =
        storage.resetCodes.accountOf(codeHash, nowMillis)?.let(storage.accounts::byId)

    /**
     * Sets the password of [code]'s account to [password], ending its web sign-ins, and links [device] to it when
     * given, as the app redeems a code; the web page signs the browser in instead.
     */
    fun redeem(code: String, password: String, device: DeviceDescription?, remoteAddress: String): ResetOutcome {
        val keys = listOf(AttemptLimiter.codesFrom(remoteAddress))
        attempts.blockedFor(keys)?.let { return ResetOutcome.Throttled(it) }
        val codeHash = OneTimeCode.hash(code)
        val found = storage.read { accountOf(codeHash, clock.now().toEpochMilliseconds()) }
        if (found == null) {
            attempts.failed(keys)
            return ResetOutcome.Refused
        }
        // Checked after the code, as invites do, so the rules can't be probed without one.
        if (!AccountCredentials.isValidPassword(password)) return ResetOutcome.InvalidPassword
        // Kept for when it is enabled again, which the person can't tell from a refused code.
        if (found.isDisabled) return ResetOutcome.Disabled
        // Hashing is slow, so it runs before the transaction rather than holding the database's write lock.
        val hash = passwords.hash(password)
        return storage.transaction {
            // Taken again under the write lock: the same code may have been redeemed since it was checked.
            val account = accountOf(codeHash, clock.now().toEpochMilliseconds())
                ?.takeUnless(Account::isDisabled)
                ?: return@transaction ResetOutcome.Refused
            storage.resetCodes.delete(codeHash)
            storage.accounts.setPasswordHash(account.id, hash)
            storage.webSessions.deleteForAccount(account.id)
            log.info("${account.username} chose a new password with a reset code")
            ResetOutcome.Reset(account, device?.let { registration.link(account, it) })
        }
    }

    fun forgetExpired() {
        storage.resetCodes.deleteExpired(clock.now().toEpochMilliseconds())
    }

    companion object {
        val LIFETIME: Duration = 1.days

        private const val CODE_LENGTH = 8
    }
}

sealed interface ResetOutcome {
    /** The password is set; [registered] is the device linked with it, null when none was asked for. */
    data class Reset(val account: Account, val registered: RegisterDeviceResponse?) : ResetOutcome

    /** No unexpired reset code is this one. */
    data object Refused : ResetOutcome

    /** Too many wrong codes from this address; the code was not checked. */
    data class Throttled(val retryAfter: Duration) : ResetOutcome

    /** The password breaks [AccountCredentials], which apps and the page check before sending; the code stays unused. */
    data object InvalidPassword : ResetOutcome

    /** The account is disabled; the code stays for when an admin enables it. */
    data object Disabled : ResetOutcome
}
