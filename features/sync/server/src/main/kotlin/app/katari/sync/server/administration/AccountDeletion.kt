package app.katari.sync.server.administration

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.server.account.Account
import app.katari.sync.server.account.PasswordCheck
import app.katari.sync.server.account.PasswordCheckOutcome
import app.katari.sync.server.file.FileContentStore
import app.katari.sync.server.live.AccountChanges
import app.katari.sync.server.storage.ServerStorage
import io.ktor.util.logging.KtorSimpleLogger
import kotlin.time.Duration

/**
 * Removing an account with its records, files and devices, whether an admin deletes it or its owner does (D012). Its
 * devices are answered as revoked from then on, so they carry on standalone with everything they hold. The only
 * enabled admin is never deleted, so the server can still be managed.
 */
class AccountDeletion(
    private val storage: ServerStorage,
    private val passwordCheck: PasswordCheck,
    private val content: FileContentStore,
    private val changes: AccountChanges,
) {
    private val log = KtorSimpleLogger("app.katari.sync.server.administration")

    /** The owner's own deletion, confirmed by their [password]. */
    fun deleteOwn(account: Account, password: String, remoteAddress: String): OwnDeletionOutcome {
        when (val check = passwordCheck.check(account.username, password, remoteAddress)) {
            is PasswordCheckOutcome.Matched -> if (check.account.id !=
                account.id
            ) {
                return OwnDeletionOutcome.WrongPassword
            }
            PasswordCheckOutcome.Wrong -> return OwnDeletionOutcome.WrongPassword
            is PasswordCheckOutcome.Throttled -> return OwnDeletionOutcome.Throttled(check.retryAfter)
        }
        var devices = emptyList<DeviceId>()
        val outcome = storage.transaction {
            val current = storage.accounts.byId(account.id) ?: return@transaction OwnDeletionOutcome.Deleted
            if (storage.isLastEnabledAdmin(current)) return@transaction OwnDeletionOutcome.LastAdmin
            devices = remove(current)
            log.info("${current.username} deleted their own account with its synced data")
            OwnDeletionOutcome.Deleted
        }
        if (outcome == OwnDeletionOutcome.Deleted) finish(account.id, devices)
        return outcome
    }

    /** Removes [account] and its devices from storage, returning the devices to tell. Must run inside a transaction. */
    internal fun remove(account: Account): List<DeviceId> {
        val devices = storage.devices.activeIn(account.id).map { it.id }
        storage.devices.retireAll(account.id)
        storage.accounts.delete(account.id)
        return devices
    }

    /** After the transaction that removed [accountId] committed: its files go, and its [devices] hear of it. */
    internal fun finish(accountId: Long, devices: List<DeviceId>) {
        // After the commit: the account's id is never given out again, so a crash before this leaves only an orphaned
        // folder, never one another account would read.
        content.deleteAccount(accountId)
        content.deleteAccountBackups(accountId)
        devices.forEach(changes::announceRevoked)
    }
}

sealed interface OwnDeletionOutcome {
    data object Deleted : OwnDeletionOutcome

    data object WrongPassword : OwnDeletionOutcome

    data class Throttled(val retryAfter: Duration) : OwnDeletionOutcome

    /** The account is the only enabled admin; another account must be made one first. */
    data object LastAdmin : OwnDeletionOutcome
}
