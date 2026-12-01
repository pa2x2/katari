package eu.kanade.tachiyomi.data.backup.destination

import kotlinx.serialization.Serializable
import java.io.File

/**
 * A backup on its way to a destination: [createdAt] is in epoch milliseconds, [profiles] how many profiles it holds,
 * and [isManual] whether the person made it, rather than the automatic backups.
 */
data class OutgoingBackup(val file: File, val details: Details) {
    @Serializable
    data class Details(val createdAt: Long, val profiles: Int, val isManual: Boolean)
}
