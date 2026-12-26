package app.katari.sync.server.web.page

import app.katari.sync.protocol.account.AccountCredentials
import kotlin.time.Duration

/** What forms say when their fields break a rule every account follows, worded once for every form. */
internal object FormMessages {
    val USERNAME_RULE = "Use up to ${AccountCredentials.MAX_USERNAME_LENGTH} letters, digits, dots, dashes or " +
        "underscores, without spaces."
    val PASSWORD_RULE = "Use at least ${AccountCredentials.MIN_PASSWORD_LENGTH} characters."
    const val PASSWORDS_DIFFER = "The two passwords are not the same."
    const val USERNAME_TAKEN = "Another account already has this username."
    const val WRONG_PASSWORD = "That password isn't right."
    const val ACCOUNT_DISABLED = "This account is disabled. Ask the server's admin."
    const val RESET_CODE_REFUSED = "That reset code isn't right, or it was used or expired. Ask your server's admin " +
        "for a new one."

    const val NO_BACKUP_FILE = "Choose a backup file to upload."

    fun backupTooLarge(maxBytes: Long): String = "This server takes backups up to ${byteSizeText(maxBytes)}, so " +
        "nothing was uploaded. Its admin can raise the limit with KATARI_SYNC_MAX_BACKUP_BYTES."

    const val STORAGE_FULL =
        "This backup doesn't fit in what your account can store, so nothing was uploaded. Delete " +
            "backups you don't need, or ask the server's admin for more."

    const val STORAGE_LIMIT_RULE = "Enter a size in GB, or leave it empty for no limit."

    fun tooManyAttempts(retryAfter: Duration): String {
        val minutes = retryAfter.inWholeMinutes + 1
        return "Too many failed attempts. Try again in ${plural(minutes, "minute")}."
    }
}
