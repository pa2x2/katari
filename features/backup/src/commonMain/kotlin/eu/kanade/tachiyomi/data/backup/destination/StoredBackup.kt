package eu.kanade.tachiyomi.data.backup.destination

/**
 * A backup a destination holds. [id] is the destination's own name for it. [madeAt] is in epoch milliseconds and
 * [size] in bytes. [profiles] and [kind] are null where the destination doesn't know them. [device] is null for a
 * destination that only holds this device's backups, and for one no device made ([Kind.UPLOADED]).
 */
data class StoredBackup(
    val id: String,
    val madeAt: Long,
    val size: Long,
    val profiles: Int? = null,
    val kind: Kind? = null,
    val device: Device? = null,
) {
    /** Whether this device made it, which is what a destination's keep setting counts. */
    val isOwn: Boolean get() = device?.isThisDevice ?: (kind != Kind.UPLOADED)

    enum class Kind { AUTOMATIC, MANUAL, UPLOADED }

    /** The device that made it; [isRemoved] when it was removed from the account since. */
    data class Device(val name: String, val isThisDevice: Boolean, val isRemoved: Boolean)
}
