package app.katari.sync.server.administration

import app.katari.sync.protocol.account.AccountCredentials
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.server.account.Account
import app.katari.sync.server.account.AccountSummary
import app.katari.sync.server.account.PasswordHasher
import app.katari.sync.server.activity.DeviceRemover
import app.katari.sync.server.device.AccountDevices
import app.katari.sync.server.live.AccountChanges
import app.katari.sync.server.resetcode.ResetCodes
import app.katari.sync.server.storage.ServerStorage
import io.ktor.util.logging.KtorSimpleLogger
import kotlin.time.Clock

/**
 * What admins do to accounts on the web page. Every action names the acting account, which must be an enabled admin
 * when the action runs ([enabledAdmin]), and none may leave the server without an enabled admin: the last one cannot be
 * demoted, disabled or deleted. Actions that take away a sign-in end the account's web sessions; disabling keeps its
 * devices linked but refused, and their live channels closed, until it is enabled again.
 */
class AccountAdministration(
    private val storage: ServerStorage,
    private val passwords: PasswordHasher,
    private val changes: AccountChanges,
    private val deletion: AccountDeletion,
    private val resetCodes: ResetCodes,
    private val devices: AccountDevices,
    private val clock: Clock,
) {
    private val log = KtorSimpleLogger("app.katari.sync.server.administration")

    fun accounts(actorId: Long): AdminOutcome<List<AccountSummary>> = storage.transaction {
        storage.enabledAdmin(actorId) ?: return@transaction AdminOutcome.NotAllowed
        AdminOutcome.Done(storage.accounts.summaries())
    }

    fun account(actorId: Long, accountId: Long): AdminOutcome<ManagedAccount> = storage.transaction {
        storage.enabledAdmin(actorId) ?: return@transaction AdminOutcome.NotAllowed
        val summary = storage.accounts.summary(accountId) ?: return@transaction AdminOutcome.NoSuchAccount
        val isLastEnabledAdmin = storage.accounts.byId(accountId)?.let(storage::isLastEnabledAdmin) == true
        AdminOutcome.Done(
            ManagedAccount(
                summary,
                storage.accounts.storage(accountId),
                isLastEnabledAdmin,
                devices.list(accountId).devices,
            ),
        )
    }

    fun add(actorId: Long, username: String, password: String): AdminOutcome<Account> {
        val name = username.trim()
        if (!AccountCredentials.isValidUsername(name)) return AdminOutcome.InvalidUsername
        if (!AccountCredentials.isValidPassword(password)) return AdminOutcome.InvalidPassword
        // Hashing is slow, so it runs before the transaction rather than holding the database's write lock.
        val hash = passwords.hash(password)
        return storage.transaction {
            val actor = storage.enabledAdmin(actorId) ?: return@transaction AdminOutcome.NotAllowed
            if (storage.accounts.byUsername(name) != null) return@transaction AdminOutcome.UsernameTaken
            val created = storage.accounts.create(
                name,
                hash,
                isAdmin = false,
                createdAtMillis = clock.now().toEpochMilliseconds(),
            )
            log.info("${actor.username} added the account $name")
            AdminOutcome.Done(created)
        }
    }

    /**
     * A reset code for the account (D009), returned to be shown once, with which its owner picks a new password
     * ([ResetCodes]). Their password works until then.
     */
    fun makeResetCode(
        actorId: Long,
        accountId: Long,
    ): AdminOutcome<String> = change(actorId, accountId) { actor, account ->
        val code = resetCodes.issue(account)
        log.info("${actor.username} made a password reset code for ${account.username}")
        AdminOutcome.Done(code)
    }

    fun setAdmin(actorId: Long, accountId: Long, admin: Boolean): AdminOutcome<Unit> =
        change(actorId, accountId) { actor, account ->
            if (!admin && storage.isLastEnabledAdmin(account)) return@change AdminOutcome.LastAdmin
            storage.accounts.setAdmin(account.id, admin)
            val change = if (admin) "made ${account.username} an admin" else "took admin from ${account.username}"
            log.info("${actor.username} $change")
            AdminOutcome.Done(Unit)
        }

    /** The most bytes the account can store, null for no limit. What it already holds past the limit stays. */
    fun setStorageLimit(actorId: Long, accountId: Long, bytes: Long?): AdminOutcome<Unit> =
        change(actorId, accountId) { actor, account ->
            storage.accounts.setStorageLimit(account.id, bytes)
            val change = if (bytes == null) "lifted the storage limit of" else "set a storage limit of $bytes bytes for"
            log.info("${actor.username} $change ${account.username}")
            AdminOutcome.Done(Unit)
        }

    fun setDisabled(actorId: Long, accountId: Long, disabled: Boolean): AdminOutcome<Unit> {
        val outcome = change(actorId, accountId) { actor, account ->
            if (disabled && storage.isLastEnabledAdmin(account)) return@change AdminOutcome.LastAdmin
            storage.accounts.setDisabled(account.id, disabled)
            if (disabled) storage.webSessions.deleteForAccount(account.id)
            log.info("${actor.username} ${if (disabled) "disabled" else "enabled"} the account ${account.username}")
            AdminOutcome.Done(Unit)
        }
        // After the commit, so a device that reconnects at once is already refused.
        if (disabled && outcome is AdminOutcome.Done) changes.announceDisabled(accountId)
        return outcome
    }

    /**
     * Removes the account with its records, files and devices once [typedUsername] confirms which account it is. Its
     * devices are answered as revoked from then on, so they carry on standalone with everything they hold.
     */
    fun delete(actorId: Long, accountId: Long, typedUsername: String): AdminOutcome<Unit> {
        var linked = emptyList<DeviceId>()
        val outcome = change(actorId, accountId) { actor, account ->
            if (!typedUsername.trim().equals(account.username, ignoreCase = true)) {
                return@change AdminOutcome.NotConfirmed
            }
            if (storage.isLastEnabledAdmin(account)) return@change AdminOutcome.LastAdmin
            linked = deletion.remove(account)
            log.info("${actor.username} deleted the account ${account.username} with its synced data")
            AdminOutcome.Done(Unit)
        }
        if (outcome is AdminOutcome.Done) deletion.finish(accountId, linked)
        return outcome
    }

    /**
     * Removes [device] from the account (D011), as for someone whose device was lost; [AdminOutcome.Done] with false
     * when the account has no such device left.
     */
    fun removeDevice(actorId: Long, accountId: Long, device: DeviceId): AdminOutcome<Boolean> {
        var actor: Account? = null
        val refused = storage.transaction {
            actor = storage.enabledAdmin(actorId)
            when {
                actor == null -> AdminOutcome.NotAllowed
                storage.accounts.byId(accountId) == null -> AdminOutcome.NoSuchAccount
                else -> null
            }
        }
        // Outside the check's transaction, so the device hears of its removal only once the removal is committed.
        return refused
            ?: AdminOutcome.Done(devices.revoke(accountId, device, DeviceRemover.OnWeb(checkNotNull(actor).username)))
    }

    private inline fun <T> change(
        actorId: Long,
        accountId: Long,
        crossinline action: (actor: Account, account: Account) -> AdminOutcome<T>,
    ): AdminOutcome<T> = storage.transaction {
        val actor = storage.enabledAdmin(actorId) ?: return@transaction AdminOutcome.NotAllowed
        val account = storage.accounts.byId(accountId) ?: return@transaction AdminOutcome.NoSuchAccount
        action(actor, account)
    }
}
