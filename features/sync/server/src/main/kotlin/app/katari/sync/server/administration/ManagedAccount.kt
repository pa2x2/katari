package app.katari.sync.server.administration

import app.katari.sync.protocol.device.LinkedDevice
import app.katari.sync.server.account.AccountStorage
import app.katari.sync.server.account.AccountSummary

/** One account as an admin manages it. */
data class ManagedAccount(
    val summary: AccountSummary,
    val storage: AccountStorage,
    /** Then it can't be demoted, disabled or deleted. */
    val isLastEnabledAdmin: Boolean,
    /** Linked and not revoked, oldest first. */
    val devices: List<LinkedDevice>,
)
