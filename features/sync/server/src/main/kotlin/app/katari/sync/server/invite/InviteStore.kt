package app.katari.sync.server.invite

interface InviteStore {
    fun insert(codeHash: ByteArray, expiresAtMillis: Long, note: String?)

    fun isUnexpired(codeHash: ByteArray, nowMillis: Long): Boolean

    /** The invites not used or expired yet, the soonest to expire first. */
    fun unexpired(nowMillis: Long): List<PendingInvite>

    /** Removes the invite and returns whether there was an unexpired one with [codeHash]. */
    fun take(codeHash: ByteArray, nowMillis: Long): Boolean

    /** Removes the invite and returns whether there was an unexpired one with [id]. */
    fun cancel(id: Long, nowMillis: Long): Boolean

    fun deleteExpired(nowMillis: Long)
}

/** An invite waiting to be used; its code isn't kept, so it is known by [id] and the admin's [note]. */
data class PendingInvite(val id: Long, val expiresAtMillis: Long, val note: String?)
