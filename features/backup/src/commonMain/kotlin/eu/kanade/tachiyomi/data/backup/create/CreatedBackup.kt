package eu.kanade.tachiyomi.data.backup.create

import tachiyomi.domain.storage.DocumentUri

/** A backup just written to [uri]: [createdAt] is in epoch milliseconds, [profiles] how many profiles it holds. */
data class CreatedBackup(val uri: DocumentUri, val createdAt: Long, val profiles: Int)
